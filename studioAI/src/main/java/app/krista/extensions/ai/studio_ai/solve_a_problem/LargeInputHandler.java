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
import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import app.krista.extensions.ai.studio_ai.dto.ExpectedOutput;
import app.krista.extensions.ai.studio_ai.dto.InputVariable;
import app.krista.extensions.ai.studio_ai.prompts.SolveAProblemPrompt;
import app.krista.extensions.ai.studio_ai.service.LLMService;
import app.krista.extensions.ai.studio_ai.utils.ExtensionUtils;
import app.krista.extensions.ai.studio_ai.utils.TokenCounter;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectWriter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;

/**
 * Orchestrates the large-input processing path for Solve-a-Problem.
 *
 * <p>When the full input variable map exceeds the LLM context window, this class:
 * <ol>
 *   <li>Detects whether any list/table variable is large enough to trigger the path.</li>
 *   <li>Creates a representative sample via {@link InputSampler}.</li>
 *   <li>Calls the LLM with a force-script system prompt so it emits JavaScript
 *       scripts rather than trying to process all data inline.</li>
 *   <li>If the response contains scripts, executes them against the <em>full</em>
 *       dataset via {@link SolveAProblemScriptProcessor}.</li>
 *   <li>If script fails: retries with same sample + error, then with different sample.</li>
 *   <li>If task requires AI judgment (no script returned): returns error.</li>
 * </ol>
 *
 * <p>This class is stateless aside from its injected collaborators; concurrent
 * invocations of {@link #handle} are safe.
 */
public class LargeInputHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(LargeInputHandler.class);

    /** Lower temperature for deterministic code generation. */
    private static final Double FORCE_SCRIPT_TEMPERATURE = 0.3;

    private static final int LARGE_LIST_THRESHOLD = 10;

    private final LLMService llmService;
    private final SolveAProblemScriptProcessor scriptProcessor;
    private final ObjectWriter prettyPrinter;

    // -------------------------------------------------------------------------
    // Constructor
    // -------------------------------------------------------------------------

    public LargeInputHandler(
            LLMService llmService,
            SolveAProblemScriptProcessor scriptProcessor
    ) {

        this.llmService = llmService;
        this.scriptProcessor = scriptProcessor;
        this.prettyPrinter = Constants.LENIENT_OBJECT_MAPPER.writerWithDefaultPrettyPrinter();
    }

    // -------------------------------------------------------------------------
    // Public API
    // -------------------------------------------------------------------------

    /**
     * Handles a Solve-a-Problem request where input exceeds the context limit.
     *
     * @param query              the problem statement
     * @param inputVariableList  variable descriptors carrying field-type metadata
     * @param inputVariableMap   the full processed input variable map
     * @param expectedOutputs    expected output definitions
     * @param ignoredFileMap     files that were skipped during preprocessing, keyed by filename
     * @param llmType            LLM provider constant (e.g. {@code Constants.CLAUDE})
     * @return the JSON result string, or {@code null} if no large list variables exist
     *         (signals the caller to return {@code INPUT_ERROR} as before)
     */
    public String handle(
            String query,
            List<InputVariable> inputVariableList,
            Map<String, Object> inputVariableMap,
            List<ExpectedOutput> expectedOutputs,
            Map<String, String> ignoredFileMap,
            String llmType
    ) {
        if (!hasLargeListVariable(inputVariableList, inputVariableMap, llmType)) {
            LOGGER.debug("LargeInputHandler: no chunkable large list variable found, returning null");
            return null;
        }

        int tokenBudget = calculateTokenBudget(query, expectedOutputs, llmType);
        InputSampler.SampleResult sample = InputSampler.createSample(
                inputVariableMap, inputVariableList, tokenBudget, llmType, 0
        );

        LOGGER.info(
                "LargeInputHandler: sample created — sampleSize={} totalItemCounts={}",
                sample.sampleSize(), sample.totalItemCounts()
        );

        String ignoredFilesStr = ExtensionUtils.buildIgnoredFilesExplanation(ignoredFileMap);
        String rawLlmResponse = callForceScriptLlm(query, sample, expectedOutputs, ignoredFilesStr);

        return resolveResult(rawLlmResponse, inputVariableMap, query, sample,
                inputVariableList, expectedOutputs, ignoredFileMap, llmType);
    }

    // -------------------------------------------------------------------------
    // Large-list detection
    // -------------------------------------------------------------------------

    /**
     * Checks whether large-input handling can help. Returns true only when:
     * 1. At least one list/table variable has more than {@link #LARGE_LIST_THRESHOLD} items, AND
     * 2. Non-list variables alone fit within the token budget.
     *
     * If non-list variables already exceed the budget, chunking the list won't help —
     * every chunk would still contain the oversized non-list data.
     */
    private boolean hasLargeListVariable(
            List<InputVariable> inputVariableList,
            Map<String, Object> inputVariableMap,
            String llmType
    ) {

        boolean hasLargeList = inputVariableList.stream().anyMatch(iv -> {

            String type = iv.getAiContextVariable() != null
                    ? iv.getAiContextVariable().getFieldType()
                    : null;
            return ("list".equalsIgnoreCase(type) || "table".equalsIgnoreCase(type))
                    && !containsFileOrCameraSubType(iv.getAiContextVariable())
                    && iv.getValue() instanceof List<?> list
                    && list.size() > LARGE_LIST_THRESHOLD;
        });

        if (!hasLargeList) {
            return false;
        }

        // Check that non-list variables fit in budget — if they don't, chunking won't help
        int nonListTokens = estimateNonListTokens(inputVariableList, inputVariableMap, llmType);
        int contextLimit = TokenCounter.getContextLimit(llmType);

        if (nonListTokens > contextLimit) {
            LOGGER.warn(
                    "LargeInputHandler: non-list variables alone exceed context limit ({} > {}). Chunking cannot help.",
                    nonListTokens, contextLimit
            );
            return false;
        }

        return true;
    }

    /**
     * Estimates tokens for all non-list variables (scalars, small lists, text blobs).
     * If this total alone exceeds the context limit, chunking cannot solve the problem.
     */
    private int estimateNonListTokens(
            List<InputVariable> inputVariableList,
            Map<String, Object> inputVariableMap,
            String llmType
    ) {

        int total = 0;
        for (InputVariable iv : inputVariableList) {

            String type = iv.getAiContextVariable() != null
                    ? iv.getAiContextVariable().getFieldType()
                    : null;
            boolean isLargeList = ("list".equalsIgnoreCase(type) || "table".equalsIgnoreCase(type))
                    && !containsFileOrCameraSubType(iv.getAiContextVariable())
                    && iv.getValue() instanceof List<?> list
                    && list.size() > LARGE_LIST_THRESHOLD;

            if (!isLargeList) {
                String name = iv.getAiContextVariable() != null
                        ? iv.getAiContextVariable().getName()
                        : null;
                Object value = (name != null) ? inputVariableMap.get(name) : null;
                total += TokenCounter.estimateTokensForItem(value, llmType);
            }
        }
        return total;
    }

    /**
     * Returns true if the variable's sub-types include file or camera.
     * Image lists cannot be sampled (scripts can't process images) or chunked
     * meaningfully (each image is ~500K+ tokens as base64).
     */
    private static boolean containsFileOrCameraSubType(AIContextVariable contextVar) {

        if (contextVar == null || contextVar.getSubAIContextVariables() == null) {
            return false;
        }
        return contextVar.getSubAIContextVariables().stream().anyMatch(sub -> {

            String subType = sub.getFieldType();
            return "file".equalsIgnoreCase(subType) || "camera".equalsIgnoreCase(subType);
        });
    }

    // -------------------------------------------------------------------------
    // Token budget calculation
    // -------------------------------------------------------------------------

    /**
     * Calculates how many tokens are available for the sampled input variable payload.
     * No extra margins are applied — 50% context limit from {@link TokenCounter} IS the margin.
     */
    private int calculateTokenBudget(String query, List<ExpectedOutput> expectedOutputs, String llmType) {
        int contextLimit = TokenCounter.getContextLimit(llmType);
        int systemTokens = TokenCounter.estimateTokens(
                SolveAProblemPrompt.getForceScriptSystemPrompt(Map.of(), 0), llmType
        );
        int queryTokens = TokenCounter.estimateTokens(query, llmType);
        int expectedOutputTokens = TokenCounter.estimateTokens(expectedOutputs.toString(), llmType);
        // No output token reserve subtracted — the 50% context limit already covers output space
        int budget = contextLimit - systemTokens - queryTokens - expectedOutputTokens;

        LOGGER.info(
                "LargeInputHandler: tokenBudget={} (contextLimit={} systemTokens={} queryTokens={} expectedOutputTokens={})",
                budget, contextLimit, systemTokens, queryTokens, expectedOutputTokens
        );
        return budget;
    }

    // -------------------------------------------------------------------------
    // Force-script LLM call
    // -------------------------------------------------------------------------

    /**
     * Serialises the sampled map, builds prompts, and invokes the LLM with the
     * force-script system prompt.
     */
    private String callForceScriptLlm(
            String query,
            InputSampler.SampleResult sample,
            List<ExpectedOutput> expectedOutputs,
            String ignoredFilesStr
    ) {
        String sampledInputJson = serializeSampledInput(sample.sampledInputVariableMap());
        String systemPrompt = SolveAProblemPrompt.getForceScriptSystemPrompt(sample.totalItemCounts(), sample.sampleSize());
        String userPrompt = SolveAProblemPrompt.getForceScriptUserPrompt(
                query, sampledInputJson, ignoredFilesStr, expectedOutputs
        );

        LOGGER.info("LargeInputHandler: invoking force-script LLM call");
        return llmService.getAnswerFromLLMForSolveAProblem(
                List.of(systemPrompt),
                userPrompt,
                FORCE_SCRIPT_TEMPERATURE,
                null,
                SolveAProblemService.TOP_K,
                SolveAProblemService.MAX_TOKEN
        );
    }

    private String serializeSampledInput(Map<String, Object> sampledMap) {
        try {
            return prettyPrinter.writeValueAsString(sampledMap);
        } catch (Exception e) {
            LOGGER.warn("LargeInputHandler: failed to pretty-print sampled input, using toString(): {}", e.getMessage());
            return sampledMap.toString();
        }
    }

    // -------------------------------------------------------------------------
    // Script detection
    // -------------------------------------------------------------------------

    /**
     * Returns {@code true} if at least one entry in {@code outputVariables} has
     * {@code "responseType": "script"}.
     */
    private boolean responseContainsScripts(String rawLlmResponse) {
        try {
            JsonNode root = Constants.LENIENT_OBJECT_MAPPER.readTree(rawLlmResponse);
            JsonNode outputs = root.get("outputVariables");
            if (outputs == null || !outputs.isArray()) {
                return false;
            }
            for (JsonNode output : outputs) {
                if (output.has("responseType")
                        && "script".equals(output.get("responseType").asText())) {
                    return true;
                }
            }
            return false;
        } catch (Exception e) {
            LOGGER.warn("LargeInputHandler: failed to parse LLM response for script detection: {}", e.getMessage());
            return false;
        }
    }

    /**
     * Checks if the LLM explicitly signaled that script generation is not possible.
     * The force-script prompt instructs the LLM to return { "scriptNotPossible": true }
     * instead of wasting tokens on direct data output.
     */
    private boolean isScriptNotPossible(String rawLlmResponse) {

        try {
            JsonNode root = Constants.LENIENT_OBJECT_MAPPER.readTree(rawLlmResponse);
            return root.has("scriptNotPossible")
                    && root.get("scriptNotPossible").asBoolean(false);
        } catch (Exception e) {
            return false;
        }
    }

    // -------------------------------------------------------------------------
    // Result resolution (script path or chunking fallback)
    // -------------------------------------------------------------------------

    /**
     * Attempts script execution on the full dataset with up to 3 attempts:
     * 1. Execute script from initial LLM call
     * 2. Retry with same sample + error message
     * 3. Retry with DIFFERENT sample (offset=1) + error + failed script
     */
    private String resolveResult(
            String rawLlmResponse,
            Map<String, Object> inputVariableMap,
            String query,
            InputSampler.SampleResult sample,
            List<InputVariable> inputVariableList,
            List<ExpectedOutput> expectedOutputs,
            Map<String, String> ignoredFileMap,
            String llmType
    ) {
        // Check if LLM explicitly said "can't script this" — saves wasted retries
        if (isScriptNotPossible(rawLlmResponse)) {

            String explanation = "";
            try {
                JsonNode root = Constants.LENIENT_OBJECT_MAPPER.readTree(rawLlmResponse);
                explanation = root.has("explanation") ? root.get("explanation").asText() : "";
            } catch (Exception ignored) {
            }
            LOGGER.info("LargeInputHandler: LLM signaled scriptNotPossible. Reason: {}", explanation);

            throw new RuntimeException(
                    "This task requires AI analysis on each item and cannot be processed automatically "
                            + "for large datasets. Please reduce the number of items or simplify your request. "
                            + "For data transformation tasks (extract, clean, format, calculate), the system can "
                            + "handle large datasets automatically."
            );
        }

        if (responseContainsScripts(rawLlmResponse)) {

            // Attempt 1: execute script on full data
            String scriptResult = tryScriptExecution(rawLlmResponse, inputVariableMap);
            if (scriptResult != null) {
                return scriptResult;
            }

            // Attempt 2: retry with same sample + error message
            String ignoredFilesStr = ExtensionUtils.buildIgnoredFilesExplanation(ignoredFileMap);
            String retryResult = retryScriptWithSample(query, sample, expectedOutputs,
                    ignoredFilesStr, inputVariableMap);
            if (retryResult != null) {
                return retryResult;
            }

            // Attempt 3: retry with DIFFERENT sample + error + failed script
            String differentResult = retryWithDifferentSample(query, inputVariableList,
                    inputVariableMap, expectedOutputs, ignoredFileMap, rawLlmResponse, llmType);
            if (differentResult != null) {
                return differentResult;
            }

            // All attempts failed
            throw new RuntimeException(
                    "Script generation failed after multiple attempts with different data samples. "
                            + "Please simplify your request or reduce the number of items."
            );
        }

        // No script returned — task requires AI judgment
        LOGGER.info("LargeInputHandler: task requires AI judgment — cannot process large dataset");
        throw new RuntimeException(
                "This task requires AI analysis on each item and cannot be processed automatically "
                        + "for large datasets. Please reduce the number of items or simplify your request. "
                        + "For data transformation tasks (extract, clean, format, calculate), the system can "
                        + "handle large datasets automatically."
        );
    }

    /**
     * Retries script generation using the SAMPLE data (not full data) with an error-aware prompt.
     * The retry prompt tells the LLM what went wrong so it can generate a corrected script.
     * Returns null if retry also fails, so the caller falls through to chunking.
     */
    private String retryScriptWithSample(
            String query,
            InputSampler.SampleResult sample,
            List<ExpectedOutput> expectedOutputs,
            String ignoredFilesStr,
            Map<String, Object> inputVariableMap
    ) {
        LOGGER.info("LargeInputHandler: retrying script generation with sample data");
        try {
            String sampledInputJson = serializeSampledInput(sample.sampledInputVariableMap());
            String retryGuidance = """
                    
                    INPUT DATA SIZE: SAMPLE (script required — RETRY after failure)
                    PREVIOUS SCRIPT FAILED. Common causes: regex usage, syntax errors.
                    ABSOLUTE RULES FOR THIS RETRY:
                    - NO regex (.match, .replace(/pattern/), .test, new RegExp) — will crash
                    - Use ONLY: split, join, indexOf, substring, parseInt, parseFloat
                    - Use var instead of const/let for maximum compatibility
                    - Use function() {} instead of arrow functions
                    """;

            String userPrompt = SolveAProblemPrompt.getUserPrompt(
                    query, sampledInputJson, ignoredFilesStr, expectedOutputs, retryGuidance
            );
            String systemPrompt = SolveAProblemPrompt.getForceScriptSystemPrompt(
                    sample.totalItemCounts(), sample.sampleSize()
            );

            String retryResponse = llmService.getAnswerFromLLMForSolveAProblem(
                    List.of(systemPrompt), userPrompt,
                    FORCE_SCRIPT_TEMPERATURE, null, SolveAProblemService.TOP_K, SolveAProblemService.MAX_TOKEN
            );

            if (!responseContainsScripts(retryResponse)) {
                LOGGER.info("LargeInputHandler: retry did not produce a script");
                return null;
            }

            String retryResult = tryScriptExecution(retryResponse, inputVariableMap);
            if (retryResult != null) {
                LOGGER.info("LargeInputHandler: retry script succeeded on full data");
            }
            return retryResult;

        } catch (Exception e) {
            LOGGER.warn("LargeInputHandler: retry script generation failed: {}", e.getMessage());
            return null;
        }
    }

    /**
     * Retries with a DIFFERENT sample (offset=1) so the LLM sees different data patterns.
     * Also passes the failed script code so the LLM can fix it rather than rewriting from scratch.
     */
    private String retryWithDifferentSample(
            String query,
            List<InputVariable> inputVariableList,
            Map<String, Object> inputVariableMap,
            List<ExpectedOutput> expectedOutputs,
            Map<String, String> ignoredFileMap,
            String failedLlmResponse,
            String llmType
    ) {
        LOGGER.info("LargeInputHandler: retrying with different sample data (offset=1)");
        try {
            int tokenBudget = calculateTokenBudget(query, expectedOutputs, llmType);
            InputSampler.SampleResult newSample = InputSampler.createSample(
                    inputVariableMap, inputVariableList, tokenBudget, llmType, 1
            );

            String failedScript = extractScriptFromResponse(failedLlmResponse);
            String ignoredFilesStr = ExtensionUtils.buildIgnoredFilesExplanation(ignoredFileMap);
            String sampledInputJson = serializeSampledInput(newSample.sampledInputVariableMap());

            String retryGuidance = """
                    
                    INPUT DATA SIZE: SAMPLE (script required — RETRY with DIFFERENT sample data)
                    Previous script failed on full dataset. Different sample provided.
                    Data structure is THE SAME — same field names, same types. Only sample items differ.
                    Fix the specific issue, do NOT rewrite from scratch.
                    NO regex — use split/join/indexOf only.
                    """ + (failedScript != null ? "\nFailed script:\n" + failedScript + "\n" : "");

            String userPrompt = SolveAProblemPrompt.getUserPrompt(
                    query, sampledInputJson, ignoredFilesStr, expectedOutputs, retryGuidance
            );
            String systemPrompt = SolveAProblemPrompt.getForceScriptSystemPrompt(newSample.totalItemCounts(), newSample.sampleSize());

            String retryResponse = llmService.getAnswerFromLLMForSolveAProblem(
                    List.of(systemPrompt), userPrompt,
                    FORCE_SCRIPT_TEMPERATURE, null, SolveAProblemService.TOP_K, SolveAProblemService.MAX_TOKEN
            );

            if (!responseContainsScripts(retryResponse)) {
                LOGGER.info("LargeInputHandler: different sample retry did not produce a script");
                return null;
            }

            return tryScriptExecution(retryResponse, inputVariableMap);

        } catch (Exception e) {
            LOGGER.warn("LargeInputHandler: different sample retry failed: {}", e.getMessage());
            return null;
        }
    }

    /**
     * Extracts the script code from an LLM response for inclusion in retry prompts.
     */
    private String extractScriptFromResponse(String llmResponse) {
        try {
            JsonNode root = Constants.LENIENT_OBJECT_MAPPER.readTree(llmResponse);
            JsonNode outputs = root.get("outputVariables");
            if (outputs != null && outputs.isArray()) {
                for (JsonNode output : outputs) {
                    if (output.has("script")) {
                        return output.get("script").asText();
                    }
                }
            }
        } catch (Exception e) {
            LOGGER.debug("Could not extract script from response: {}", e.getMessage());
        }
        return null;
    }

    /**
     * Runs the script against the full dataset, validates the result is parseable
     * JSON. Returns {@code null} on any failure.
     */
    private String tryScriptExecution(String rawLlmResponse, Map<String, Object> inputVariableMap) {
        try {
            String result = scriptProcessor.processResponseWithScripts(rawLlmResponse, inputVariableMap);
            JsonNode root = Constants.LENIENT_OBJECT_MAPPER.readTree(result);

            // Validate the result actually has data — not just valid JSON with empty arrays
            if (hasEmptyOutput(root)) {
                LOGGER.warn("LargeInputHandler: script produced empty output");
                return null;
            }

            LOGGER.info("LargeInputHandler: script execution on full data succeeded");
            return result;
        } catch (Exception e) {
            LOGGER.warn("LargeInputHandler: script execution failed on full data: {}", e.getMessage());
            return null;
        }
    }

    /**
     * Returns true if the script output is empty or failed.
     * Catches: empty arrays, null values, and explicitly FAILED status
     * (set by ScriptFallbackHandler when both primary and fallback scripts fail).
     */
    private boolean hasEmptyOutput(JsonNode root) {
        JsonNode outputs = root.get("outputVariables");
        if (outputs == null || !outputs.isArray() || outputs.isEmpty()) {
            return true;
        }
        for (JsonNode output : outputs) {
            // Explicitly failed script — fallback handler sets status: "FAILED"
            if (output.has("status") && "FAILED".equals(output.get("status").asText())) {
                return true;
            }
            JsonNode value = output.get("value");
            if (value != null && !value.isNull()) {
                if (value.isArray() && !value.isEmpty()) {
                    return false;
                }
                if (!value.isArray()) {
                    return false;
                }
            }
        }
        return true;
    }
}
