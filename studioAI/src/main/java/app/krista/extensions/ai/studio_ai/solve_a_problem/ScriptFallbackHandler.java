/*
 * Studioai Extension for Krista
 * Copyright (C) 2025 Krista Software
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package app.krista.extensions.ai.studio_ai.solve_a_problem;

import app.krista.extensions.ai.studio_ai.constants.Constants;
import app.krista.extensions.ai.studio_ai.prompts.SolveAProblemPrompt;
import app.krista.extensions.ai.studio_ai.service.LLMService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * Handles fallback script regeneration and execution when the primary script fails.
 * Extracted from {@link SolveAProblemScriptProcessor} to keep class size bounded.
 *
 * <p>Thread-safety: instances are stateless beyond the injected dependencies and are safe
 * for concurrent use provided {@link ScriptExecutor} is also thread-safe.</p>
 */
class ScriptFallbackHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(ScriptFallbackHandler.class);

    /**
     * Functional interface for executing a JavaScript script against an input JSON string.
     * Decouples this handler from {@link SolveAProblemScriptProcessor} to avoid a circular dependency.
     */
    @FunctionalInterface
    interface ScriptExecutor {

        Object execute(String script, String inputJson) throws Exception;
    }

    record FallbackResult(boolean success, long fallbackTime) {}

    private final LLMService llmService;
    private final Double temperature;
    private final Double topK;
    private final int maxToken;
    private final ScriptExecutor scriptExecutor;

    ScriptFallbackHandler(LLMService llmService, Double temperature, Double topK, int maxToken,
                          ScriptExecutor scriptExecutor) {
        this.llmService = llmService;
        this.temperature = temperature;
        this.topK = topK;
        this.maxToken = maxToken;
        this.scriptExecutor = scriptExecutor;
    }

    /**
     * Attempts to regenerate and execute a simpler script when the original fails.
     *
     * @param varNode          the output variable JSON node (mutated on success)
     * @param varName          the variable name (for logging)
     * @param inputVariablesJson the serialised input variable map
     * @param originalError    the error message from the failed primary script
     * @return a {@link FallbackResult} describing whether regeneration succeeded
     */
    FallbackResult attemptFallback(JsonNode varNode, String varName,
                                   String inputVariablesJson, String originalError) {
        LOGGER.info("Attempting to regenerate simpler script for variable '{}'...", varName);
        long fallbackStartTime = System.currentTimeMillis();

        try {
            String expectedOutput = varNode.has("description")
                    ? varNode.get("description").asText()
                    : "Transform the input data as needed";

            String simplerScript = regenerateSimplerScript(varName, inputVariablesJson, expectedOutput, originalError);
            Object result = scriptExecutor.execute(simplerScript, inputVariablesJson);
            long fallbackTime = System.currentTimeMillis() - fallbackStartTime;

            applySuccessfulFallback((ObjectNode) varNode, result, originalError, fallbackTime);

            LOGGER.info("Fallback successful for variable '{}' in {}ms", varName, fallbackTime);
            return new FallbackResult(true, fallbackTime);

        } catch (Exception fallbackError) {
            long fallbackTime = System.currentTimeMillis() - fallbackStartTime;
            LOGGER.error("Fallback failed for variable '{}' after {}ms: {}", varName, fallbackTime,
                    fallbackError.getMessage());

            applyFailedFallback((ObjectNode) varNode, originalError, fallbackError.getMessage(), fallbackTime);
            return new FallbackResult(false, fallbackTime);
        }
    }

    private void applySuccessfulFallback(ObjectNode varNode, Object result,
                                          String originalError, long fallbackTime) {
        varNode.remove("responseType");
        varNode.remove("scriptLanguage");
        varNode.remove("script");
        varNode.set("value", Constants.LENIENT_OBJECT_MAPPER.valueToTree(result));
        varNode.put("fallbackUsed", "SIMPLER_SCRIPT");
        varNode.put("originalError", originalError);
        varNode.put("fallbackTime", fallbackTime);
    }

    private void applyFailedFallback(ObjectNode varNode, String originalError,
                                      String fallbackErrorMessage, long fallbackTime) {
        varNode.put("scriptExecutionError", originalError);
        varNode.put("fallbackError", fallbackErrorMessage);
        varNode.put("status", "FAILED");
        varNode.put("fallbackTime", fallbackTime);
    }

    /**
     * Calls the LLM to produce a simpler replacement script for a failed variable.
     *
     * @param varName            the variable name
     * @param inputVariablesJson the serialised input variable map
     * @param expectedOutput     human-readable description of the expected output
     * @param errorMessage       the error from the failed original script
     * @return the regenerated script body
     * @throws Exception if the LLM response is malformed or missing required fields
     */
    private String regenerateSimplerScript(String varName, String inputVariablesJson,
                                            String expectedOutput, String errorMessage) throws Exception {
        LOGGER.info("Regenerating simpler script for variable '{}' due to error: {}", varName, errorMessage);

        String fallbackPrompt = String.format("""
                Script for '%s' failed: %s
                Generate SIMPLER script. NO regex - use indexOf/substring/split only.
                Handle null/undefined/empty. Function named 'transform' taking JSON string.
                Input: %s
                Expected: %s
                Return: {"outputVariables":[{"name":"%s","responseType":"script","scriptLanguage":"javascript","script":"..."}]}
                """, varName, errorMessage, inputVariablesJson, expectedOutput, varName);

        String llmResponse = llmService.getAnswerFromLLMForSolveAProblem(
                List.of(SolveAProblemPrompt.getSystemPrompt()),
                fallbackPrompt, temperature, null, topK, maxToken
        );

        return extractScriptFromLlmResponse(llmResponse);
    }

    private String extractScriptFromLlmResponse(String llmResponse) throws Exception {
        JsonNode responseNode = Constants.LENIENT_OBJECT_MAPPER.readTree(llmResponse);

        if (!responseNode.has("outputVariables")) {
            throw new Exception("LLM fallback response missing 'outputVariables'");
        }

        JsonNode outputVars = responseNode.get("outputVariables");
        if (!outputVars.isArray() || outputVars.isEmpty()) {
            throw new Exception("LLM fallback response has empty 'outputVariables'");
        }

        JsonNode firstVar = outputVars.get(0);
        if (!firstVar.has("script")) {
            throw new Exception("LLM fallback response missing 'script' field");
        }

        String simplerScript = firstVar.get("script").asText();
        LOGGER.info("Successfully regenerated simpler script from LLM response");
        return simplerScript;
    }
}
