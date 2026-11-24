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

package app.krista.extensions.ai.studio_ai.evaluation;

/**
 * Immutable snapshot of all measurements captured for a single LLM analysis call
 * within the prompt evaluation framework.
 *
 * <p>Instances are produced by {@link PromptEvaluationTest} after each parameterised
 * test case executes a live Claude API call. The collected metrics feed directly into
 * {@link EvaluationReportGenerator} to produce the v1-vs-v2 comparison report.</p>
 *
 * <h3>Cost fields</h3>
 * <p>All {@code cost*} fields are in USD. Pricing at time of writing (Claude 3.5 Sonnet):</p>
 * <ul>
 *   <li>Input: $3.00 / M tokens</li>
 *   <li>Output: $15.00 / M tokens</li>
 *   <li>Cache write: $3.75 / M tokens</li>
 *   <li>Cache read: $0.30 / M tokens</li>
 * </ul>
 *
 * @param caseId              the golden-dataset case identifier (e.g. {@code "simple_ask_name"})
 * @param query               the raw user query submitted to the LLM
 * @param stepType            the Krista step type code (e.g. {@code "CST_1040"})
 * @param provider            LLM provider used: {@code "CLAUDE"} or {@code "OPENAI"}
 * @param inputTokens         number of input/prompt tokens consumed
 * @param outputTokens        number of output/completion tokens consumed
 * @param cacheWriteTokens    tokens written to the provider's prompt cache (Claude only; 0 otherwise)
 * @param cacheReadTokens     tokens served from the provider's prompt cache
 * @param totalTokens         {@code inputTokens + outputTokens} — convenience field
 * @param estimatedCostUsd    total estimated cost in USD, computed from provider pricing
 * @param latencyMs           wall-clock time in milliseconds from request dispatch to response
 * @param responseStatus      the {@code status} field from the parsed analysis response
 *                            (e.g. {@code "SUMMARY"}, {@code "QUESTION"}, {@code "CONFIRMED"})
 * @param jsonValid           {@code true} if the raw response parsed as valid JSON
 * @param requiredFieldsOk    {@code true} if all expected fields were present in the response
 * @param fieldTypesOk        {@code true} if the declared field types matched expected types
 * @param inlineManageInfoOk  {@code true} if inline ManageInfo detection matched expectations
 *                            (always {@code true} for cases that don't involve inline ManageInfo)
 * @param rawResponse         the raw LLM response string, used for debugging report entries
 * @param errorMessage        non-null if the call failed or produced an invalid response; null on success
 */
public record EvaluationMetrics(
        String caseId,
        String query,
        String stepType,
        String provider,
        int inputTokens,
        int outputTokens,
        int cacheWriteTokens,
        int cacheReadTokens,
        int totalTokens,
        double estimatedCostUsd,
        long latencyMs,
        String responseStatus,
        boolean jsonValid,
        boolean requiredFieldsOk,
        boolean fieldTypesOk,
        boolean inlineManageInfoOk,
        String rawResponse,
        String errorMessage
) {

    /**
     * Convenience factory for a fully successful evaluation result.
     *
     * @param caseId             the golden-dataset case identifier
     * @param query              the user query
     * @param stepType           the Krista step type code
     * @param provider           LLM provider name
     * @param inputTokens        input token count
     * @param outputTokens       output token count
     * @param cacheWriteTokens   cache-write token count
     * @param cacheReadTokens    cache-read token count
     * @param latencyMs          response latency in milliseconds
     * @param responseStatus     the parsed {@code status} field value
     * @param requiredFieldsOk   whether required fields were present
     * @param fieldTypesOk       whether field types matched expectations
     * @param inlineManageInfoOk whether inline ManageInfo detection was correct
     * @param rawResponse        the raw LLM response string
     * @param costUsd            the estimated cost in USD
     * @return a fully populated EvaluationMetrics with no error
     */
    public static EvaluationMetrics success(
            String caseId,
            String query,
            String stepType,
            String provider,
            int inputTokens,
            int outputTokens,
            int cacheWriteTokens,
            int cacheReadTokens,
            long latencyMs,
            String responseStatus,
            boolean requiredFieldsOk,
            boolean fieldTypesOk,
            boolean inlineManageInfoOk,
            String rawResponse,
            double costUsd) {
        return new EvaluationMetrics(
                caseId,
                query,
                stepType,
                provider,
                inputTokens,
                outputTokens,
                cacheWriteTokens,
                cacheReadTokens,
                inputTokens + outputTokens,
                costUsd,
                latencyMs,
                responseStatus,
                true,
                requiredFieldsOk,
                fieldTypesOk,
                inlineManageInfoOk,
                rawResponse,
                null
        );
    }

    /**
     * Convenience factory for a failed evaluation — captures the failure context without
     * requiring the caller to supply zeroed-out token and quality fields.
     *
     * @param caseId       the golden-dataset case identifier
     * @param query        the user query
     * @param stepType     the Krista step type code
     * @param provider     LLM provider name
     * @param errorMessage a description of the failure
     * @param latencyMs    elapsed time before the failure (may be 0 if no call was made)
     * @param rawResponse  the raw response if one was received before the failure; otherwise empty
     * @return a metrics instance with all quality and token fields zeroed/false
     */
    public static EvaluationMetrics failure(
            String caseId,
            String query,
            String stepType,
            String provider,
            String errorMessage,
            long latencyMs,
            String rawResponse) {
        return new EvaluationMetrics(
                caseId,
                query,
                stepType,
                provider,
                0,
                0,
                0,
                0,
                0,
                0.0,
                latencyMs,
                "ERROR",
                false,
                false,
                false,
                false,
                rawResponse,
                errorMessage
        );
    }

    /**
     * Returns {@code true} if this result represents a fully passing evaluation:
     * valid JSON, required fields present, field types matched, and inline ManageInfo correct.
     *
     * @return whether all quality gates passed
     */
    public boolean allQualityGatesPassed() {
        return jsonValid && requiredFieldsOk && fieldTypesOk && inlineManageInfoOk;
    }

    /**
     * Returns {@code true} if this result represents a failed LLM call or parse error.
     *
     * @return whether an error occurred during evaluation
     */
    public boolean hasError() {
        return errorMessage != null;
    }
}
