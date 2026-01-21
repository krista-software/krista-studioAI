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

import app.krista.extension.executor.ExtensionResponse;
import app.krista.extensions.ai.studio_ai.constants.Constants;
import app.krista.extensions.ai.studio_ai.dto.ExpectedOutput;
import app.krista.extensions.ai.studio_ai.dto.InputVariable;
import app.krista.extensions.ai.studio_ai.prompts.SolveAProblemPrompt;
import app.krista.extensions.ai.studio_ai.service.LLMService;

import app.krista.extensions.ai.studio_ai.utils.InputProcessor;
import app.krista.extensions.ai.studio_ai.utils.TokenCounter;
import app.krista.ksdk.files.FileRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectWriter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.Constants.DEFAULT_ZONE;
import static app.krista.extensions.ai.studio_ai.utils.ExtensionUtils.createErrorResponse;

public class SolveAProblemService {

    private static final Logger LOGGER = LoggerFactory.getLogger(SolveAProblemService.class);
    private final ObjectWriter prettyPrinter = Constants.LENIENT_OBJECT_MAPPER.writerWithDefaultPrettyPrinter();

    public static final Double TEMPERATURE = 0.7;
    public static final Double TOP_K = 10.0;
    public static final Double TOP_P = 0.95;
    public static final int MAX_TOKEN = 4098;

    // Thresholds for data size classification (based on ~4 chars per token)
    // With MAX_TOKEN = 4096, we can handle ~16,384 chars total (input + output)
    // Conservative thresholds to leave room for system prompt, user prompt, and output:
    private static final int SMALL_DATA_THRESHOLD_CHARS = 6000;   // ~1500 tokens - always use direct data
    private static final int LARGE_DATA_THRESHOLD_CHARS = 12000;  // ~3000 tokens - strongly recommend script

    private final InputProcessor preprocessor;
    private final LLMService llmService;
    private final SolveAProblemScriptProcessor scriptProcessor;

    public SolveAProblemService(FileRepository fileRepository, LLMService llmService) {
        this.llmService = llmService;
        // Get LLM type for model-specific token limits
        String llmType = llmService.getPrimaryLLMType();
        this.preprocessor = new InputProcessor(fileRepository, llmType);
        this.scriptProcessor = new SolveAProblemScriptProcessor(preprocessor, llmService, TEMPERATURE, TOP_K, MAX_TOKEN);
    }

    /**
     * Solves a problem using LLM, processing text and image inputs, and formatting outputs.
     *
     * @param query               The problem statement.
     * @param inputVariables      JSON string of input variables.
     * @param expectedOutputsJson JSON string of expected outputs.
     * @return ExtensionResponse with the LLM result or error details.
     */
    public ExtensionResponse solve(String query, String inputVariables, String expectedOutputsJson) {
        try {
            Result result = getResult(query, inputVariables, expectedOutputsJson);
            if (result.largestPart() != null) {
                // Get model-specific context limit for logging
                String llmType = llmService.getPrimaryLLMType();
                int contextLimit = TokenCounter.getContextLimit(llmType);

                // Log technical details including LLM type
                String technicalMessage = String.format("Input size exceeds the maximum limit (%,d tokens for %s). The largest component is: %s",
                        contextLimit, llmType != null ? llmType : "default model", result.largestPart());
                LOGGER.error("Failing request: {}", technicalMessage);

                // User-friendly message without LLM type details
                String userMessage = String.format("Input size exceeds the maximum limit. The largest component is: %s. Please reduce the size by simplifying the query, removing unnecessary input variables, or splitting into multiple requests",
                        result.largestPart());

                return createErrorResponse(
                        userMessage,
                        ExtensionResponse.Error.ExceptionType.INPUT_ERROR,
                        null,
                        Map.of(Constants.ERROR_MESSAGE, userMessage)
                );
            }
            List<Map<String, String>> base64FileMap = preprocessor.getBase64FileMap();
            String rawLlmResponse = (!base64FileMap.isEmpty() || !result.ignoredFileMap().isEmpty())
                    ? llmService.getAnswerFromImages(base64FileMap, List.of(result.systemPrompt() + result.userPrompt()), "Provide JSON only", TEMPERATURE, null, TOP_K, MAX_TOKEN)
                    : llmService.getAnswerFromLLMForSolveAProblem(List.of(result.systemPrompt()), result.userPrompt(), TEMPERATURE, null, TOP_K, MAX_TOKEN);

            // Process scripts if present in the response
            String scriptProcessedResponse = scriptProcessor.processResponseWithScripts(rawLlmResponse, inputVariables);

            // Validate LLM response is valid JSON
            ExtensionResponse validationError = validateLlmResponse(rawLlmResponse);
            if (validationError != null) {
                return validationError;
            }

            String processedLlmResponse = preprocessor.convertLlmOutputDatesToEpochs(scriptProcessedResponse, result.expectedOutputs(), DEFAULT_ZONE);
            String prettyPrintedResponse = prettyPrintJson(processedLlmResponse);
            LOGGER.info("Processed LLM Response:\n{}", prettyPrintedResponse);
            return new ExtensionResponse(
                    ExtensionResponse.Result.SUCCESS,
                    Map.of("Generated response", processedLlmResponse),
                    null, null, null);

        } catch (Exception cause) {
            // Log technical details for debugging
            LOGGER.error("LLM service failed: {}", cause.getMessage(), cause);

            // Return generic user-friendly error message
            String userMessage = "Unable to process your request at this time. " + cause.getMessage();
            return createErrorResponse(
                    userMessage,
                    ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR,
                    Arrays.toString(cause.getStackTrace()),
                    Map.of(Constants.ERROR_MESSAGE, userMessage));
        }
    }

    /**
     * Processes the problem-solving request by parsing inputs, building prompts, and validating token limits.
     * Identifies the largest component if the total prompt exceeds the safe token limit.
     *
     * @param query               the problem statement or query
     * @param inputVariables      JSON string containing input variables with their values
     * @param expectedOutputsJson JSON string containing expected output specifications
     * @return a Result record containing parsed outputs, ignored files, prompts, and largest part if limit exceeded
     */
    public Result getResult(String query, String inputVariables, String expectedOutputsJson) {
        if (query == null) {
            query = "";
        }
        String problemStatement = query
                .replaceAll("(?i)<messageTemplate>", "")
                .replaceAll("(?i)</messageTemplate>", "")
                .trim();

        // Parse inputs
        List<ExpectedOutput> expectedOutputs = parseJson(expectedOutputsJson, new TypeReference<>() {
        });
        List<InputVariable> inputVariableList = parseJson(inputVariables, new TypeReference<>() {
        });

        // Build input variable map
        String inputText = problemStatement + inputVariableList + expectedOutputs.toString();
        Map<String, Object> inputVariableMap = preprocessor.buildInputVariableMap(inputVariableList, estimateTokens(inputText));
        LOGGER.info("Query: {}", problemStatement);
        LOGGER.info("Input Variables : {}", inputVariableMap);
        LOGGER.info("Expected Outputs: {}", expectedOutputs);

        // Check for ignored files
        Map<String, String> ignoredFileMap = preprocessor.getIgnoredFileMap();
        String ignoredFiles = buildIgnoredFilesExplanation(ignoredFileMap);
        LOGGER.info("Ignored File : {}", ignoredFiles);

        // Generate prompt - Convert inputVariableMap to proper JSON format
        String systemPrompt = SolveAProblemPrompt.getSystemPrompt();
        String inputVariablesJson;
        try {
            inputVariablesJson = prettyPrinter.writeValueAsString(inputVariableMap);
        } catch (JsonProcessingException e) {
            LOGGER.warn("Failed to convert input variables to JSON, using toString(): {}", e.getMessage());
            inputVariablesJson = inputVariableMap.toString();
        }

        // Measure input data size and generate guidance for LLM (pass query for classification)
        int inputDataSize = inputVariablesJson.length();
        String dataSizeGuidance = generateDataSizeGuidance(inputDataSize, problemStatement);
        LOGGER.info("Input data size: {} characters. Guidance: {}", inputDataSize, dataSizeGuidance.replaceAll("\n", " "));

        String userPrompt = SolveAProblemPrompt.getUserPrompt(query, inputVariablesJson, ignoredFiles, expectedOutputs, dataSizeGuidance);
        String largestPart = checkPromptAndParts(systemPrompt + userPrompt, problemStatement, inputVariableList, expectedOutputs);
        return new Result(expectedOutputs, ignoredFileMap, systemPrompt, userPrompt, largestPart);
    }

    public record Result(List<ExpectedOutput> expectedOutputs, Map<String, String> ignoredFileMap, String systemPrompt,
                         String userPrompt, String largestPart) {
    }

    /**
     * Generate guidance for the LLM based on input data size.
     * Helps LLM decide when to use scripts vs direct data.
     *
     * @param inputDataSize Size of input JSON in characters
     * @return Guidance string to add to the prompt
     */
    private String generateDataSizeGuidance(int inputDataSize, String query) {
        // Thresholds (based on ~4 chars per token, MAX_TOKEN = 4096):
        // - Small: < 6000 chars (~1500 tokens) - Always use direct data
        // - Medium: 6000-12000 chars (~1500-3000 tokens) - LLM decides based on expected output size
        // - Large: > 12000 chars (> 3000 tokens) - Use script only if output is also large

        if (inputDataSize < SMALL_DATA_THRESHOLD_CHARS) {
            // Small data - direct data is fine
            return """
                    
                    📊 INPUT DATA SIZE: SMALL (%d chars)
                    ✅ Use direct data in "value" field (output will also be small).
                    """.formatted(inputDataSize);
        } else if (inputDataSize < LARGE_DATA_THRESHOLD_CHARS) {
            // Medium data - LLM decides based on expected output size
            return """
                    
                    📊 INPUT DATA SIZE: MEDIUM (%d chars)
                    
                    🔑 Decision depends on EXPECTED OUTPUT SIZE:
                    
                    ✅ Use script ONLY if ALL true:
                       • Output will be LARGE (similar to input size)
                       • Simple transformation (extract/map/clean/format)
                       • Output has similar number of items as input
                    
                    ❌ Use direct data if ANY true:
                       • Output is SMALL (count/summary/top N/filter)
                       • Needs AI judgment (sentiment/categorization)
                       • Output much smaller than input
                    """.formatted(inputDataSize);
        } else {
            // Large data - use script only if output is also large
            return """
                    
                    🚨 INPUT DATA SIZE: LARGE (%d chars)
                    
                    🔑 CRITICAL: Decision depends on EXPECTED OUTPUT SIZE!
                    
                    ✅ Use script if:
                       • Output LARGE (same number of items as input)
                       • Simple transformation (extract/map/clean/format/calculate)
                       • Can be solved with JavaScript (no AI reasoning)
                    
                    ❌ Use direct data if:
                       • Output SMALL (count/summary/top N/filter/aggregation)
                       • Needs AI judgment (sentiment/categorization/analysis)
                       • Output much smaller than input
                    
                    🔑 KEY: If output is small, use direct data even if input is huge!
                    📚 See examples file for detailed scenarios.
                    """.formatted(inputDataSize);
        }
    }


    /**
     * Parses JSON into the specified type, returning an empty list for null/empty input.
     */
    private <T> T parseJson(String json, TypeReference<T> typeRef) {
        try {
            if (json == null || json.trim().isEmpty() || json.trim().equalsIgnoreCase("null")) {
                return Constants.LENIENT_OBJECT_MAPPER.readValue("[]", typeRef);
            }
            return Constants.LENIENT_OBJECT_MAPPER.readValue(json, typeRef);
        } catch (JsonProcessingException e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * Builds an explanation for ignored files.
     */
    private String buildIgnoredFilesExplanation(Map<String, String> ignoredFileMap) {
        if (ignoredFileMap == null || ignoredFileMap.isEmpty()) return "";

        StringBuilder sb = new StringBuilder("\nIgnored files:\n");
        sb.append("\n Some files were ignored due to the following reasons:\n");
        for (Map.Entry<String, String> entry : ignoredFileMap.entrySet()) {
            sb.append("- ").append(entry.getKey()).append("-> ").append(entry.getValue()).append("\n");
        }
        sb.append("Record its filename and reason only in the explanation and reduce confidence score");
        return sb.toString();
    }


    /**
     * Validates that the total prompt size doesn't exceed the safe token limit.
     * Uses model-specific context limits: Claude Sonnet 4.5 (200K tokens), GPT-4.1 (1M tokens).
     * If the limit is exceeded, identifies the largest component (query, input variable, or expected output).
     *
     * @param prompt            the complete prompt string to validate
     * @param query             the problem statement
     * @param inputVariableList list of input variables
     * @param expectedOutputs   list of expected outputs
     * @return the name of the largest component if limit exceeded, null otherwise
     */
    private String checkPromptAndParts(String prompt, String query, List<InputVariable> inputVariableList, List<ExpectedOutput> expectedOutputs) {
        int estimatedTokens = estimateTokens(prompt);

        // Get model-specific context limit
        String llmType = llmService.getPrimaryLLMType();
        int contextLimit = TokenCounter.getContextLimit(llmType);

        if (estimatedTokens <= contextLimit) {
            return null;
        }
        LOGGER.error("Total prompt size exceeds context limit ({} tokens)", estimatedTokens);
        String largestPartName = "Query";
        int largestSize = (query != null) ? query.length() : 0;

        for (InputVariable iv : inputVariableList) {
            int size = (iv.getValue() != null) ? iv.getValue().toString().length() : 0;
            if (size > largestSize) {
                largestSize = size;
                largestPartName = "Input Variable: " + (iv.getAiContextVariable().getName() != null ? iv.getAiContextVariable().getName() : "unknown");
            }
        }

        for (ExpectedOutput eo : expectedOutputs) {
            int size = eo.toString().length();
            if (size > largestSize) {
                largestSize = size;
                largestPartName = "Expected Output: " + eo.getAiContextVariable().getName();
            }
        }
        return largestPartName;
    }

    /**
     * Estimates the number of tokens in a text string using model-specific token counting.
     * <p>
     * For OpenAI models (GPT-4.1): Uses JTokkit library for accurate token counting
     * For Claude models: Uses character-based estimation (~4 chars per token)
     * <p>
     * This is used for token limit validation before sending requests to the LLM.
     *
     * @param text the text to estimate tokens for
     * @return the estimated number of tokens
     */
    private int estimateTokens(String text) {

        if (text == null) {
            return 0;
        }

        // Get the Primary LLM type from LLMService
        String llmType = llmService.getPrimaryLLMType();

        // Use model-specific token counting
        int tokenCount = TokenCounter.estimateTokens(text, llmType);

        // Log token count for debugging
        LOGGER.info("Estimated tokens: {} (text length: {} chars, LLM type: {})",
                tokenCount, text.length(), llmType);

        return tokenCount;
    }

    /**
     * Pretty-prints a JSON string for better readability in logs.
     * If parsing fails, returns the original string.
     *
     * @param json the JSON string to format
     * @return the pretty-printed JSON string, or the original if formatting fails
     */
    private String prettyPrintJson(String json) {
        if (json == null || json.trim().isEmpty()) {
            return json;
        }
        try {
            Object parsedJson = Constants.LENIENT_OBJECT_MAPPER.readValue(json, Object.class);
            return prettyPrinter.writeValueAsString(parsedJson);
        } catch (Exception e) {
            LOGGER.warn("Failed to pretty-print JSON: {}. Returning original string.", e.getMessage());
            return json;
        }
    }

    /**
     * Validates that the LLM response is valid JSON.
     *
     * @param rawLlmResponse the raw response from the LLM
     * @return ExtensionResponse with error if validation fails, null if valid
     */
    private ExtensionResponse validateLlmResponse(String rawLlmResponse) {
        String userMessage = "The AI was unable to generate a valid response. Try with fewer items or simplify your request.";
        if (rawLlmResponse == null || rawLlmResponse.trim().isEmpty()) {
            LOGGER.error("LLM response is null or empty");
            return createErrorResponse(
                    userMessage,
                    ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR,
                    null,
                    Map.of(Constants.ERROR_MESSAGE, userMessage)
            );
        }

        try {
            // Just verify it's valid JSON
            Constants.LENIENT_OBJECT_MAPPER.readValue(rawLlmResponse, Map.class);
            return null; // Valid JSON
        } catch (Exception e) {
            LOGGER.error("Failed to parse LLM response as JSON: {}", e.getMessage());
            LOGGER.error("Raw LLM Response: {}", rawLlmResponse);
            return createErrorResponse(
                    userMessage,
                    ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR,
                    null,
                    Map.of(Constants.ERROR_MESSAGE, userMessage)
            );
        }
    }

}
