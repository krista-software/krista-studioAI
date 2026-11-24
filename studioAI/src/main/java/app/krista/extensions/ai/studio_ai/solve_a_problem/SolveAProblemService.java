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
import app.krista.extensions.ai.studio_ai.cost.SolveAProblemOutcome;
import app.krista.extensions.ai.studio_ai.dto.ExpectedOutput;
import app.krista.extensions.ai.studio_ai.dto.InputVariable;
import app.krista.extensions.ai.studio_ai.prompts.SolveAProblemPrompt;
import app.krista.extensions.ai.studio_ai.service.LLMService;
import app.krista.extensions.ai.studio_ai.utils.ExtensionUtils;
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
    // Hard output-token cap sent to the LLM. The system prompt (solve_a_problem_system.txt)
    // also tells the model to keep its response within roughly this budget — if you change
    // MAX_TOKEN, update the "approximately N tokens" nudge in that prompt to match.
    public static final int MAX_TOKEN = 4098;

    // Thresholds for data size classification (based on ~3-4 chars per token):
    private static final int SMALL_DATA_THRESHOLD_CHARS = 6000;   // ~1500 tokens - always use direct data
    private static final int LARGE_DATA_THRESHOLD_CHARS = 12000;  // ~3000 tokens - strongly recommend script

    private final InputProcessor preprocessor;
    private final LLMService llmService;
    private final SolveAProblemScriptProcessor scriptProcessor;
    private final LargeInputHandler largeInputHandler;

    public SolveAProblemService(FileRepository fileRepository, LLMService llmService) {
        this.llmService = llmService;
        String llmType = llmService.getPrimaryLLMType();
        this.preprocessor = new InputProcessor(fileRepository, llmType);
        this.scriptProcessor = new SolveAProblemScriptProcessor(preprocessor, llmService, TEMPERATURE, TOP_K, MAX_TOKEN);
        this.largeInputHandler = new LargeInputHandler(llmService, scriptProcessor);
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

        return solveWithOutcome(query, inputVariables, expectedOutputsJson).response();
    }

    /**
     * Same as {@link #solve(String, String, String)} but returns a {@link SolveAProblemOutcome}
     * that also carries the execution path taken and the confidence score parsed from the
     * LLM response. Used by the telemetry-aware caller path; callers that only need the
     * platform response should prefer {@link #solve(String, String, String)}.
     *
     * @param query               The problem statement.
     * @param inputVariables      JSON string of input variables.
     * @param expectedOutputsJson JSON string of expected outputs.
     * @return SolveAProblemOutcome wrapping the response and telemetry-only fields.
     */
    public SolveAProblemOutcome solveWithOutcome(String query, String inputVariables, String expectedOutputsJson) {

        // Tracks the path actually taken so a failure is not mislabelled as NORMAL
        String executionPath = SolveAProblemOutcome.PATH_NORMAL;
        try {
            Result result = getResult(query, inputVariables, expectedOutputsJson);
            if (result.largestPart() != null) {
                executionPath = SolveAProblemOutcome.PATH_LARGE_INPUT;
                return solveLargeInput(query, result);
            }
            return solveNormalInput(result, inputVariables);
        } catch (Exception cause) {
            LOGGER.error("LLM service failed: {}", cause.getMessage(), cause);
            String userMessage = cause.getMessage();
            ExtensionResponse errorResponse = createErrorResponse(
                    userMessage,
                    ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR,
                    Arrays.toString(cause.getStackTrace()),
                    Map.of(Constants.ERROR_MESSAGE, userMessage));
            return new SolveAProblemOutcome(errorResponse, executionPath, 0.0, null, rootCauseMessage(cause));
        }
    }

    /**
     * Walks to the deepest cause and returns its message, for telemetry only.
     *
     * <p>{@code LLMService} replaces provider errors with a generic user-facing message and keeps
     * the real exception only as the cause, so this is the only way the actual reason — an HTTP 400,
     * an auth failure, a rejected model name — reaches SigNoz.
     *
     * @param cause the exception caught at the top of the solve
     * @return the deepest cause's message, or its class name when the message is absent
     */
    private static String rootCauseMessage(Throwable cause) {

        Throwable root = cause;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        return root.getMessage() != null ? root.getMessage() : root.getClass().getSimpleName();
    }

    /**
     * Handles the large-input path: delegates to {@link LargeInputHandler} and returns
     * a success outcome, or falls back to {@link #buildInputErrorResponse} when no
     * large list variable is present.
     */
    private SolveAProblemOutcome solveLargeInput(String query, Result result) {

        String largeInputResponse;
        try {
            largeInputResponse = largeInputHandler.handle(
                    query,
                    result.inputVariableList(),
                    result.inputVariableMap(),
                    result.expectedOutputs(),
                    result.ignoredFileMap(),
                    llmService.getPrimaryLLMType()
            );
        } catch (RuntimeException e) {
            // Expected cases: AI judgment not supported, script generation failed after retries
            LOGGER.info("Large input handling: {}", e.getMessage());
            ExtensionResponse error = createErrorResponse(
                    e.getMessage(),
                    ExtensionResponse.Error.ExceptionType.INPUT_ERROR,
                    null,
                    Map.of(Constants.ERROR_MESSAGE, e.getMessage()));
            return new SolveAProblemOutcome(error, SolveAProblemOutcome.PATH_LARGE_INPUT, 0.0);
        }

        if (largeInputResponse == null) {
            return new SolveAProblemOutcome(
                    buildInputErrorResponse(result.largestPart()),
                    SolveAProblemOutcome.PATH_LARGE_INPUT, 0.0);
        }

        String processedResponse = preprocessor.convertLlmOutputDatesToEpochs(
                largeInputResponse, result.expectedOutputs(), DEFAULT_ZONE
        );
        String prettyPrintedResponse = prettyPrintJson(processedResponse);
        LOGGER.info("Large-input processed LLM Response:\n{}", prettyPrintedResponse);
        ExtensionResponse response = new ExtensionResponse(
                ExtensionResponse.Result.SUCCESS,
                Map.of("Generated response", processedResponse),
                null, null, null
        );
        return new SolveAProblemOutcome(response, SolveAProblemOutcome.PATH_LARGE_INPUT,
                extractConfidenceScore(processedResponse), largeInputResponse);
    }

    /**
     * Handles the normal path: calls the LLM directly (or via image endpoint),
     * processes scripts, validates JSON, and converts date outputs.
     */
    private SolveAProblemOutcome solveNormalInput(Result result, String inputVariables) {

        List<Map<String, String>> base64FileMap = preprocessor.getBase64FileMap();
        boolean usesImages = !base64FileMap.isEmpty() || !result.ignoredFileMap().isEmpty();
        String executionPath = usesImages ? SolveAProblemOutcome.PATH_NORMAL_WITH_IMAGES : SolveAProblemOutcome.PATH_NORMAL;

        String rawLlmResponse = usesImages
                ? llmService.getAnswerFromImages(base64FileMap, List.of(result.systemPrompt() + result.userPrompt()), "Provide JSON only", TEMPERATURE, null, TOP_K, MAX_TOKEN)
                : llmService.getAnswerFromLLMForSolveAProblem(List.of(result.systemPrompt()), result.userPrompt(), TEMPERATURE, null, TOP_K, MAX_TOKEN);

        String scriptProcessedResponse = scriptProcessor.processResponseWithScripts(rawLlmResponse, inputVariables);

        // Validate the processed response
        ExtensionResponse validationError = validateLlmResponse(scriptProcessedResponse);
        if (validationError != null) {
            return new SolveAProblemOutcome(validationError, executionPath, 0.0);
        }

        String processedLlmResponse = preprocessor.convertLlmOutputDatesToEpochs(scriptProcessedResponse, result.expectedOutputs(), DEFAULT_ZONE);
        String prettyPrintedResponse = prettyPrintJson(processedLlmResponse);
        LOGGER.info("Processed LLM Response:\n{}", prettyPrintedResponse);
        ExtensionResponse response = new ExtensionResponse(
                ExtensionResponse.Result.SUCCESS,
                Map.of("Generated response", processedLlmResponse),
                null, null, null);
        return new SolveAProblemOutcome(response, executionPath, extractConfidenceScore(processedLlmResponse), rawLlmResponse);
    }

    /**
     * Builds an INPUT_ERROR response when the input exceeds the context limit and no
     * large-list variable is present to trigger the automatic handling path.
     */
    private ExtensionResponse buildInputErrorResponse(String largestPart) {
        String llmType = llmService.getPrimaryLLMType();
        int contextLimit = TokenCounter.getContextLimit(llmType);
        String technicalMessage = String.format(
                "Input size exceeds the maximum limit (%,d tokens for %s). The largest component is: %s",
                contextLimit, llmType != null ? llmType : "default model", largestPart
        );
        LOGGER.error("Failing request: {}", technicalMessage);
        String userMessage = String.format(
                "Input size exceeds the maximum limit. The largest component is: %s. "
                        + "Please reduce the size by simplifying the query, removing unnecessary "
                        + "input variables, or splitting into multiple requests",
                largestPart
        );
        return createErrorResponse(
                userMessage,
                ExtensionResponse.Error.ExceptionType.INPUT_ERROR,
                null,
                Map.of(Constants.ERROR_MESSAGE, userMessage)
        );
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
        String ignoredFiles = ExtensionUtils.buildIgnoredFilesExplanation(ignoredFileMap);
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
        return new Result(expectedOutputs, ignoredFileMap, systemPrompt, userPrompt, largestPart, inputVariableList, inputVariableMap, problemStatement);
    }

    public record Result(
            List<ExpectedOutput> expectedOutputs,
            Map<String, String> ignoredFileMap,
            String systemPrompt,
            String userPrompt,
            String largestPart,
            List<InputVariable> inputVariableList,
            Map<String, Object> inputVariableMap,
            String query
    ) {
    }

    /**
     * Generate guidance for the LLM based on input data size.
     * Helps LLM decide when to use scripts vs direct data.
     *
     * @param inputDataSize Size of input JSON in characters
     * @return Guidance string to add to the prompt
     */
    private String generateDataSizeGuidance(int inputDataSize, String query) {

        // Script mode should be used for ANY computation (sums, counts, aggregations,
        // calculations, transformations) regardless of data size — LLMs make math mistakes.
        // Direct data only for tasks requiring AI judgment (sentiment, categorization, analysis).

        if (inputDataSize < SMALL_DATA_THRESHOLD_CHARS) {

            return """
                    
                    INPUT DATA SIZE: SMALL (%d chars)
                    
                    Use script if task involves ANY computation:
                       • Math (sum/count/average/min/max/percentage)
                       • Aggregation (group by/roll up/totals)
                       • Transformation (extract/map/clean/format/normalize)
                    
                    Use direct data ONLY if:
                       • Needs AI judgment (sentiment/categorization/analysis/classification)
                       • Pure text generation (no computation)
                    """.formatted(inputDataSize);
        } else {

            return """
                    
                    INPUT DATA SIZE: %s (%d chars)
                    
                    ALWAYS use script for computation tasks:
                       • Math (sum/count/average/min/max/percentage)
                       • Aggregation (group by/roll up/totals per employee/section/code)
                       • Transformation (extract/map/clean/format/normalize)
                       • Any task where numeric accuracy matters
                    
                    Use direct data ONLY if:
                       • Needs AI judgment (sentiment/categorization/analysis)
                       • Pure text generation (no computation)
                    """.formatted(
                    inputDataSize < LARGE_DATA_THRESHOLD_CHARS ? "MEDIUM" : "LARGE",
                    inputDataSize);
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
     * @return ExtensionResponse with error if validation fails, null if valid
     */
    private ExtensionResponse validateLlmResponse(String llmResponse) {

        if (llmResponse == null || llmResponse.trim().isEmpty()) {
            LOGGER.error("LLM response is null or empty");
            return createErrorResponse(
                    "The AI was unable to generate a valid response. Try with fewer items or simplify your request.",
                    ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR,
                    null,
                    Map.of(Constants.ERROR_MESSAGE, "The AI was unable to generate a valid response.")
            );
        }

        try {
            Constants.LENIENT_OBJECT_MAPPER.readValue(llmResponse, Map.class);
            return null;
        } catch (Exception e) {

            // Detect truncated response — output token limit was exceeded
            boolean isTruncated = isTruncatedJson(llmResponse);
            String userMessage = isTruncated
                    ? "The AI response was cut off because the output was too large. Try with fewer items, simplify your request, or split into smaller batches."
                    : "The AI was unable to generate a valid response. Try with fewer items or simplify your request.";

            LOGGER.error("Failed to parse LLM response as JSON (truncated={}): {}", isTruncated, e.getMessage());
            return createErrorResponse(
                    userMessage,
                    ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR,
                    null,
                    Map.of(Constants.ERROR_MESSAGE, userMessage)
            );
        }
    }

    /**
     * Detects if a JSON response was truncated mid-stream (output token limit hit).
     * Truncated JSON typically has unmatched brackets/braces.
     */
    private boolean isTruncatedJson(String json) {

        if (json == null || json.isEmpty()) {
            return false;
        }
        String trimmed = json.trim();
        // Valid JSON ends with } or ] — if it doesn't, it was likely truncated
        char lastChar = trimmed.charAt(trimmed.length() - 1);
        return lastChar != '}' && lastChar != ']';
    }

    /**
     * Parses the {@code confidenceScore} field from the LLM JSON response, returning
     * 0.0 when the field is absent, non-numeric, or the response is unparseable.
     * Used for telemetry only — never affects the platform-facing response.
     */
    @SuppressWarnings("unchecked")
    private double extractConfidenceScore(String responseJson) {

        if (responseJson == null || responseJson.isBlank()) {
            return 0.0;
        }
        try {
            Map<String, Object> parsed = Constants.LENIENT_OBJECT_MAPPER.readValue(responseJson, Map.class);
            Object score = parsed.get("confidenceScore");
            if (score instanceof Number n) {
                return n.doubleValue();
            }
            return 0.0;
        } catch (Exception e) {
            LOGGER.debug("Could not parse confidenceScore from LLM response for telemetry: {}", e.getMessage());
            return 0.0;
        }
    }

}
