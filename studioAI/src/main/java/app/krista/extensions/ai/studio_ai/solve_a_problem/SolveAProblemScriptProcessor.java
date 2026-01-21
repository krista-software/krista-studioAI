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
import app.krista.extensions.ai.studio_ai.dto.InputVariable;
import app.krista.extensions.ai.studio_ai.prompts.SolveAProblemPrompt;
import app.krista.extensions.ai.studio_ai.service.LLMService;
import app.krista.extensions.ai.studio_ai.utils.InputProcessor;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.graalvm.polyglot.Context;
import org.graalvm.polyglot.EnvironmentAccess;
import org.graalvm.polyglot.HostAccess;
import org.graalvm.polyglot.PolyglotAccess;
import org.graalvm.polyglot.PolyglotException;
import org.graalvm.polyglot.ResourceLimits;
import org.graalvm.polyglot.Value;
import org.graalvm.polyglot.io.IOAccess;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.script.ScriptException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.ExecutionException;

/**
 * Handles JavaScript script execution for large dataset processing in Solve A Problem.
 * Provides secure sandboxed execution using GraalVM with timeout, resource limits, and security validation.
 * Also handles regex-to-string-method conversion and fallback script regeneration.
 */
public class SolveAProblemScriptProcessor {

    private static final Logger LOGGER = LoggerFactory.getLogger(SolveAProblemScriptProcessor.class);

    // Security: Script execution limits
    private static final long SCRIPT_TIMEOUT_MS = 30_000; // 30 seconds maximum execution time
    private static final int MAX_SCRIPT_SIZE_BYTES = 100_000; // 100KB maximum script size
    private static final long MAX_SCRIPT_STATEMENTS = 1_000_000; // 1M statements maximum
    private static final double MAX_MEMORY_USAGE_PERCENT = 90.0; // 90% maximum memory usage

    private final InputProcessor preprocessor;
    private final LLMService llmService;
    private final RegexToStringConverter regexConverter;
    private final Double temperature;
    private final Double topK;
    private final int maxToken;

    /**
     * Creates a new script processor with the given dependencies.
     *
     * @param preprocessor The input processor for building variable maps
     * @param llmService   The LLM service for fallback script regeneration
     * @param temperature  LLM temperature setting
     * @param topK         LLM top-k setting
     * @param maxToken     LLM max token setting
     */
    public SolveAProblemScriptProcessor(InputProcessor preprocessor, LLMService llmService,
                                        Double temperature, Double topK, int maxToken) {
        this.preprocessor = preprocessor;
        this.llmService = llmService;
        this.temperature = temperature;
        this.topK = topK;
        this.maxToken = maxToken;
        this.regexConverter = new RegexToStringConverter();
    }

    /**
     * Processes LLM response to detect and execute JavaScript scripts for large datasets.
     *
     * @param rawLlmResponse The raw JSON response from LLM
     * @param inputVariables The original input variables JSON string
     * @return Processed JSON with scripts executed and replaced with actual data
     */
    public String processResponseWithScripts(String rawLlmResponse, String inputVariables) {
        long totalStartTime = System.currentTimeMillis();
        int scriptsExecuted = 0;
        int scriptsFailed = 0;
        int fallbackAttempts = 0;
        int fallbackSuccesses = 0;
        long totalScriptExecutionTime = 0;
        long totalFallbackTime = 0;

        try {
            // Parse the LLM response
            JsonNode rootNode = Constants.LENIENT_OBJECT_MAPPER.readTree(rawLlmResponse);

            if (!rootNode.has("outputVariables")) {
                LOGGER.warn("No outputVariables found in LLM response");
                return rawLlmResponse;
            }

            JsonNode outputVarsNode = rootNode.get("outputVariables");
            if (!outputVarsNode.isArray()) {
                LOGGER.warn("outputVariables is not an array");
                return rawLlmResponse;
            }

            ArrayNode outputVarsArray = (ArrayNode) outputVarsNode;
            boolean hasScripts = false;

            // Check if any output variable has a script
            for (int i = 0; i < outputVarsArray.size(); i++) {
                JsonNode varNode = outputVarsArray.get(i);
                if (varNode.has("responseType") && "script".equals(varNode.get("responseType").asText())) {
                    hasScripts = true;
                    break;
                }
            }

            // If no scripts, return original response
            if (!hasScripts) {
                LOGGER.info("No scripts detected in LLM response");
                return rawLlmResponse;
            }

            LOGGER.info("Scripts detected in LLM response. Processing...");

            // Convert inputVariables to map format for script execution
            List<InputVariable> inputVariableList = Constants.LENIENT_OBJECT_MAPPER.readValue(
                    inputVariables,
                    new TypeReference<List<InputVariable>>() {}
            );
            Map<String, Object> inputVariableMap = preprocessor.buildInputVariableMap(inputVariableList, 0);
            String inputVariablesJson = Constants.LENIENT_OBJECT_MAPPER.writeValueAsString(inputVariableMap);

            // Process each output variable
            for (int i = 0; i < outputVarsArray.size(); i++) {
                JsonNode varNode = outputVarsArray.get(i);

                if (varNode.has("responseType") && "script".equals(varNode.get("responseType").asText())) {
                    ScriptExecutionResult result = processScriptVariable(
                            varNode, inputVariablesJson, scriptsExecuted, scriptsFailed,
                            fallbackAttempts, fallbackSuccesses, totalScriptExecutionTime, totalFallbackTime
                    );
                    scriptsExecuted = result.scriptsExecuted;
                    scriptsFailed = result.scriptsFailed;
                    fallbackAttempts = result.fallbackAttempts;
                    fallbackSuccesses = result.fallbackSuccesses;
                    totalScriptExecutionTime = result.totalScriptExecutionTime;
                    totalFallbackTime = result.totalFallbackTime;
                }
            }

            // Log performance summary
            logPerformanceSummary(scriptsExecuted, scriptsFailed, fallbackAttempts, fallbackSuccesses,
                    totalScriptExecutionTime, totalFallbackTime, totalStartTime);

            return Constants.LENIENT_OBJECT_MAPPER.writeValueAsString(rootNode);

        } catch (Exception e) {
            LOGGER.error("Failed to process response with scripts: {}", e.getMessage(), e);
            return rawLlmResponse;
        }
    }

    // Record to hold script execution metrics
    private record ScriptExecutionResult(int scriptsExecuted, int scriptsFailed, int fallbackAttempts,
                                         int fallbackSuccesses, long totalScriptExecutionTime, long totalFallbackTime) {}

    /**
     * Processes a single script variable, executing the script and handling fallback if needed.
     */
    private ScriptExecutionResult processScriptVariable(JsonNode varNode, String inputVariablesJson,
                                                        int scriptsExecuted, int scriptsFailed,
                                                        int fallbackAttempts, int fallbackSuccesses,
                                                        long totalScriptExecutionTime, long totalFallbackTime) {
        String varName = varNode.get("name").asText();
        String script = varNode.get("script").asText();
        String scriptLanguage = varNode.has("scriptLanguage") ? varNode.get("scriptLanguage").asText() : "javascript";

        LOGGER.info("Executing {} script for variable: {}", scriptLanguage, varName);
        LOGGER.debug("Script content: {}", script);

        long scriptStartTime = System.currentTimeMillis();

        try {
            Object result = executeJavaScript(script, inputVariablesJson);
            long scriptExecutionTime = System.currentTimeMillis() - scriptStartTime;
            totalScriptExecutionTime += scriptExecutionTime;
            scriptsExecuted++;

            // Replace the script with the actual value
            ObjectNode varObjectNode = (ObjectNode) varNode;
            varObjectNode.remove("responseType");
            varObjectNode.remove("scriptLanguage");
            varObjectNode.remove("script");
            varObjectNode.set("value", Constants.LENIENT_OBJECT_MAPPER.valueToTree(result));

            LOGGER.info("Successfully executed script for variable '{}' in {}ms", varName, scriptExecutionTime);

        } catch (Exception e) {
            long scriptExecutionTime = System.currentTimeMillis() - scriptStartTime;
            LOGGER.warn("Script execution failed for variable '{}' after {}ms: {}", varName, scriptExecutionTime, e.getMessage());

            // Attempt fallback
            FallbackResult fallbackResult = attemptFallback(varNode, varName, inputVariablesJson, e.getMessage());
            fallbackAttempts++;
            totalFallbackTime += fallbackResult.fallbackTime;

            if (fallbackResult.success) {
                fallbackSuccesses++;
            } else {
                scriptsFailed++;
            }
        }

        return new ScriptExecutionResult(scriptsExecuted, scriptsFailed, fallbackAttempts,
                fallbackSuccesses, totalScriptExecutionTime, totalFallbackTime);
    }

    private record FallbackResult(boolean success, long fallbackTime) {}

    /**
     * Attempts to regenerate and execute a simpler script when the original fails.
     */
    private FallbackResult attemptFallback(JsonNode varNode, String varName, String inputVariablesJson, String originalError) {
        LOGGER.info("Attempting to regenerate simpler script for variable '{}'...", varName);
        long fallbackStartTime = System.currentTimeMillis();

        try {
            String expectedOutput = varNode.has("description")
                    ? varNode.get("description").asText()
                    : "Transform the input data as needed";

            String simplerScript = regenerateSimplerScript(varName, inputVariablesJson, expectedOutput, originalError);
            Object result = executeJavaScript(simplerScript, inputVariablesJson);

            long fallbackTime = System.currentTimeMillis() - fallbackStartTime;

            ObjectNode varObjectNode = (ObjectNode) varNode;
            varObjectNode.remove("responseType");
            varObjectNode.remove("scriptLanguage");
            varObjectNode.remove("script");
            varObjectNode.set("value", Constants.LENIENT_OBJECT_MAPPER.valueToTree(result));
            varObjectNode.put("fallbackUsed", "SIMPLER_SCRIPT");
            varObjectNode.put("originalError", originalError);
            varObjectNode.put("fallbackTime", fallbackTime);

            LOGGER.info("✅ Fallback successful for variable '{}' in {}ms", varName, fallbackTime);
            return new FallbackResult(true, fallbackTime);

        } catch (Exception fallbackError) {
            long fallbackTime = System.currentTimeMillis() - fallbackStartTime;
            LOGGER.error("❌ Fallback failed for variable '{}' after {}ms: {}", varName, fallbackTime, fallbackError.getMessage());

            ObjectNode varObjectNode = (ObjectNode) varNode;
            varObjectNode.put("scriptExecutionError", originalError);
            varObjectNode.put("fallbackError", fallbackError.getMessage());
            varObjectNode.put("status", "FAILED");
            varObjectNode.put("fallbackTime", fallbackTime);

            return new FallbackResult(false, fallbackTime);
        }
    }

    /**
     * Logs performance summary for script processing.
     */
    private void logPerformanceSummary(int scriptsExecuted, int scriptsFailed, int fallbackAttempts,
                                       int fallbackSuccesses, long totalScriptExecutionTime,
                                       long totalFallbackTime, long totalStartTime) {
        long totalTime = System.currentTimeMillis() - totalStartTime;
        if (scriptsExecuted > 0 || scriptsFailed > 0 || fallbackAttempts > 0) {
            long avgScriptTime = scriptsExecuted > 0 ? totalScriptExecutionTime / scriptsExecuted : 0;
            long avgFallbackTime = fallbackAttempts > 0 ? totalFallbackTime / fallbackAttempts : 0;

            LOGGER.info("Script Summary: success={}, failed={}, fallback={}/{}, time={}ms, avgScript={}ms{}",
                    scriptsExecuted, scriptsFailed, fallbackSuccesses, fallbackAttempts, totalTime, avgScriptTime,
                    fallbackAttempts > 0 ? ", avgFallback=" + avgFallbackTime + "ms" : "");
        }
    }

    /**
     * Regenerates a simpler script when the original script fails.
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
        LOGGER.info("Successfully regenerated simpler script for variable '{}'", varName);
        return simplerScript;
    }

    /**
     * Executes a JavaScript function using GraalVM JavaScript engine with security measures.
     */
    public Object executeJavaScript(String script, String inputJson) throws ScriptException {
        validateScript(script);
        checkMemoryUsage();

        ExecutorService executor = Executors.newSingleThreadExecutor();
        Future<Object> future = executor.submit(() -> executeJavaScriptSecure(script, inputJson));

        try {
            Object result = future.get(SCRIPT_TIMEOUT_MS, TimeUnit.MILLISECONDS);
            LOGGER.info("Script execution completed successfully within timeout");
            return result;

        } catch (TimeoutException e) {
            future.cancel(true);
            executor.shutdownNow();
            LOGGER.error("Script execution timeout after {}ms", SCRIPT_TIMEOUT_MS);
            throw new ScriptException("Script execution timeout - exceeded " + SCRIPT_TIMEOUT_MS + "ms");

        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
            throw new ScriptException("Script execution interrupted: " + e.getMessage());

        } catch (ExecutionException e) {
            executor.shutdownNow();
            Throwable cause = e.getCause();
            throw new ScriptException("Script execution failed: " + (cause != null ? cause.getMessage() : e.getMessage()));

        } finally {
            executor.shutdown();
            try {
                if (!executor.awaitTermination(5, TimeUnit.SECONDS)) {
                    executor.shutdownNow();
                }
            } catch (InterruptedException e) {
                executor.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
    }

    /**
     * Secure script execution with sandboxing and resource limits.
     */
    private Object executeJavaScriptSecure(String script, String inputJson) throws ScriptException {
        long totalStartTime = System.currentTimeMillis();
        Context context = null;

        try {
            // Convert regex patterns to GraalVM-compatible string methods
            long regexStartTime = System.currentTimeMillis();
            String convertedScript = regexConverter.convert(script);
            long regexConversionTime = System.currentTimeMillis() - regexStartTime;

            if (!convertedScript.equals(script)) {
                LOGGER.warn("Script contained regex patterns. Converted in {}ms", regexConversionTime);
            }

            // Create secure sandboxed context
            long contextStartTime = System.currentTimeMillis();
            context = Context.newBuilder("js")
                    .allowIO(IOAccess.NONE)
                    .allowNativeAccess(false)
                    .allowCreateThread(false)
                    .allowCreateProcess(false)
                    .allowEnvironmentAccess(EnvironmentAccess.NONE)
                    .allowHostAccess(HostAccess.NONE)
                    .allowHostClassLookup(s -> false)
                    .allowPolyglotAccess(PolyglotAccess.NONE)
                    .resourceLimits(ResourceLimits.newBuilder()
                            .statementLimit(MAX_SCRIPT_STATEMENTS, null)
                            .build())
                    .allowExperimentalOptions(true)
                    .option("js.ecmascript-version", "2022")
                    .option("js.syntax-extensions", "true")
                    .option("js.strict", "false")
                    .build();
            long contextCreationTime = System.currentTimeMillis() - contextStartTime;

            // Evaluate script
            long evalStartTime = System.currentTimeMillis();
            context.eval("js", convertedScript);
            long scriptEvaluationTime = System.currentTimeMillis() - evalStartTime;

            Value transformFunction = context.getBindings("js").getMember("transform");
            if (transformFunction == null || !transformFunction.canExecute()) {
                throw new ScriptException("Script must define a function named 'transform'");
            }

            // Execute function
            long execStartTime = System.currentTimeMillis();
            Value result = transformFunction.execute(inputJson);
            long functionExecutionTime = System.currentTimeMillis() - execStartTime;

            // Convert result to JSON
            Value jsonStringify = context.eval("js", "JSON.stringify");
            String resultJson = jsonStringify.execute(result).asString();

            long totalTime = System.currentTimeMillis() - totalStartTime;
            LOGGER.info("Script timing - Total: {}ms (Regex: {}ms, Context: {}ms, Eval: {}ms, Exec: {}ms)",
                    totalTime, regexConversionTime, contextCreationTime, scriptEvaluationTime, functionExecutionTime);

            return Constants.LENIENT_OBJECT_MAPPER.readValue(resultJson, Object.class);

        } catch (PolyglotException e) {
            if (e.isCancelled()) {
                throw new ScriptException("Script execution was cancelled");
            } else if (e.isResourceExhausted()) {
                throw new ScriptException("Script exceeded resource limits");
            } else {
                throw new ScriptException("Script execution error: " + e.getMessage());
            }
        } catch (Exception e) {
            throw new ScriptException("Script execution failed: " + e.getMessage());
        } finally {
            if (context != null) {
                try {
                    context.close();
                } catch (Exception e) {
                    LOGGER.warn("Error closing GraalVM context: {}", e.getMessage());
                }
            }
        }
    }

    /**
     * Validates script for security issues before execution.
     */
    private void validateScript(String script) throws ScriptException {
        if (script == null || script.trim().isEmpty()) {
            throw new ScriptException("Script cannot be null or empty");
        }

        if (script.length() > MAX_SCRIPT_SIZE_BYTES) {
            throw new ScriptException("Script too large: " + script.length() + " bytes (max: " + MAX_SCRIPT_SIZE_BYTES + ")");
        }

        List<String> disallowedPatterns = Arrays.asList(
                "eval(", "Function(", "require(", "import(", "fetch(",
                "XMLHttpRequest", "WebSocket", "Worker(", "SharedWorker(",
                "importScripts(", "setTimeout(", "setInterval("
        );

        for (String pattern : disallowedPatterns) {
            if (script.contains(pattern)) {
                throw new ScriptException("Script contains disallowed pattern: " + pattern);
            }
        }

        LOGGER.debug("Script validation passed: {} bytes", script.length());
    }

    /**
     * Checks current memory usage to prevent memory exhaustion.
     */
    private void checkMemoryUsage() {
        Runtime runtime = Runtime.getRuntime();
        long usedMemory = runtime.totalMemory() - runtime.freeMemory();
        long maxMemory = runtime.maxMemory();
        double usagePercent = (double) usedMemory / maxMemory * 100.0;

        if (usagePercent > MAX_MEMORY_USAGE_PERCENT) {
            throw new RuntimeException("Memory usage too high: " + String.format("%.2f", usagePercent) + "%");
        }
    }
}

