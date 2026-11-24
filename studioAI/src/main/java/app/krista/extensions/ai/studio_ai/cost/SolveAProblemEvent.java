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

package app.krista.extensions.ai.studio_ai.cost;

/**
 * Immutable data carrier for a single Solve A Problem telemetry event.
 *
 * <p>One instance is created per call to the Solve A Problem catalog request, regardless
 * of whether the call originated from the AI Assist step or the Solve A Problem step
 * in the Krista platform.
 *
 * <p>Use {@link Builder} to construct instances. Token, cost, and breakdown fields are
 * populated from the {@link LLMCostTracker} report after the call completes; CAM context
 * fields ({@code conversationId}, {@code stepId}, {@code activeUser}, etc.) are populated
 * from the {@code Metadata} JSON the platform passes through the catalog request.
 *
 * @param eventId          UUID generated per call, correlates extension log to platform log
 * @param workspaceId      workspace identifier
 * @param workspaceName    workspace display name
 * @param invokerId        extension invoker identifier
 * @param invokerName      extension invoker display name
 * @param activeUser       name of the user whose thread invoked the call (from metadata)
 * @param processingType   "AI Assist" or "Solve A Problem" (from metadata)
 * @param executionPath    extension-side path: NORMAL, NORMAL_WITH_IMAGES, or LARGE_INPUT
 * @param provider         "CLAUDE" or "OPENAI" — primary LLM that handled the call
 * @param model            the model that handled the call, e.g. "gpt-5.4-mini" (as the API
 *                         reported it for OpenAI); {@code null} when no LLM call was recorded
 * @param aiAssist         schema-only JSON of the request (query + variable definitions, no values)
 * @param confidenceScore  confidence score parsed from the LLM response (0.0 if absent)
 * @param status           "SUCCESS", "FAILED", or "INPUT_ERROR"
 * @param explanation      the model's own explanation on success; the error message on failure
 * @param eventTime        {@link System#currentTimeMillis()} at the time the event was recorded
 * @param totalDurationMs  wall-clock elapsed time for the entire solve() call
 * @param totalCalls       number of LLM calls made (1 for normal, more for script/large-input)
 * @param totalInputTokens total input tokens across all LLM calls
 * @param totalOutputTokens total output tokens across all LLM calls
 * @param totalCacheWriteTokens new cached input tokens written across all LLM calls
 * @param totalCacheReadTokens cached input tokens read across all LLM calls
 * @param inputCost        estimated cost of input tokens in USD
 * @param outputCost       estimated cost of output tokens in USD
 * @param cacheWriteCost   estimated cost of cache-write tokens in USD
 * @param cacheReadCost    estimated cost of cache-read tokens in USD
 * @param totalCost        sum of all cost components in USD
 * @param breakdown        per-call breakdown JSON for detailed analysis in SigNoz
 * @param conversationId   conversation identifier (from metadata)
 * @param conversationName conversation display name (from metadata)
 * @param stepId           CAM step identifier (from metadata)
 * @param stepName         CAM step display name (from metadata)
 * @param output           the full raw LLM response JSON — outputVariables, confidenceScore, and
 *                         explanation (no cap); {@code null} when the call failed before a reply
 * @param input            input-variable values sent to the LLM, truncated to a char cap
 * @param inputTruncated   {@code true} if {@code input} was truncated to fit the cap
 */
public record SolveAProblemEvent(
        String eventId,
        String workspaceId,
        String workspaceName,
        String invokerId,
        String invokerName,
        String activeUser,
        String processingType,
        String executionPath,
        String provider,
        String model,
        String aiAssist,
        double confidenceScore,
        String status,
        String explanation,
        long eventTime,
        long totalDurationMs,
        long totalCalls,
        long totalInputTokens,
        long totalOutputTokens,
        long totalCacheWriteTokens,
        long totalCacheReadTokens,
        double inputCost,
        double outputCost,
        double cacheWriteCost,
        double cacheReadCost,
        double totalCost,
        String breakdown,
        String conversationId,
        String conversationName,
        String stepId,
        String stepName,
        String output,
        String input,
        boolean inputTruncated
) {

    /**
     * Creates a builder pre-populated with sensible defaults.
     * Call the fluent setters then {@link Builder#build()}.
     */
    public static Builder builder() {

        return new Builder();
    }

    /**
     * Fluent builder for {@link SolveAProblemEvent}.
     */
    public static final class Builder {

        private String eventId;
        private String workspaceId;
        private String workspaceName;
        private String invokerId;
        private String invokerName;
        private String activeUser;
        private String processingType;
        private String executionPath;
        private String provider;
        private String model;
        private String aiAssist;
        private double confidenceScore;
        private String status = "SUCCESS";
        private String explanation = "";
        private long eventTime = System.currentTimeMillis();
        private long totalDurationMs;
        private long totalCalls;
        private long totalInputTokens;
        private long totalOutputTokens;
        private long totalCacheWriteTokens;
        private long totalCacheReadTokens;
        private double inputCost;
        private double outputCost;
        private double cacheWriteCost;
        private double cacheReadCost;
        private double totalCost;
        private String breakdown;
        private String conversationId;
        private String conversationName;
        private String stepId;
        private String stepName;
        private String output;
        private String input;
        private boolean inputTruncated;

        private Builder() {
        }

        public Builder eventId(String val) {

            this.eventId = val;
            return this;
        }

        public Builder workspaceId(String val) {

            this.workspaceId = val;
            return this;
        }

        public Builder workspaceName(String val) {

            this.workspaceName = val;
            return this;
        }

        public Builder invokerId(String val) {

            this.invokerId = val;
            return this;
        }

        public Builder invokerName(String val) {

            this.invokerName = val;
            return this;
        }

        public Builder activeUser(String val) {

            this.activeUser = val;
            return this;
        }

        public Builder processingType(String val) {

            this.processingType = val;
            return this;
        }

        public Builder executionPath(String val) {

            this.executionPath = val;
            return this;
        }

        public Builder provider(String val) {

            this.provider = val;
            return this;
        }

        public Builder model(String val) {

            this.model = val;
            return this;
        }

        public Builder aiAssist(String val) {

            this.aiAssist = val;
            return this;
        }

        public Builder confidenceScore(double val) {

            this.confidenceScore = val;
            return this;
        }

        public Builder status(String val) {

            this.status = val;
            return this;
        }

        public Builder explanation(String val) {

            this.explanation = val;
            return this;
        }

        public Builder eventTime(long val) {

            this.eventTime = val;
            return this;
        }

        public Builder totalDurationMs(long val) {

            this.totalDurationMs = val;
            return this;
        }

        public Builder totalCalls(long val) {

            this.totalCalls = val;
            return this;
        }

        public Builder totalInputTokens(long val) {

            this.totalInputTokens = val;
            return this;
        }

        public Builder totalOutputTokens(long val) {

            this.totalOutputTokens = val;
            return this;
        }

        public Builder totalCacheWriteTokens(long val) {

            this.totalCacheWriteTokens = val;
            return this;
        }

        public Builder totalCacheReadTokens(long val) {

            this.totalCacheReadTokens = val;
            return this;
        }

        public Builder inputCost(double val) {

            this.inputCost = val;
            return this;
        }

        public Builder outputCost(double val) {

            this.outputCost = val;
            return this;
        }

        public Builder cacheWriteCost(double val) {

            this.cacheWriteCost = val;
            return this;
        }

        public Builder cacheReadCost(double val) {

            this.cacheReadCost = val;
            return this;
        }

        public Builder totalCost(double val) {

            this.totalCost = val;
            return this;
        }

        public Builder breakdown(String val) {

            this.breakdown = val;
            return this;
        }

        public Builder conversationId(String val) {

            this.conversationId = val;
            return this;
        }

        public Builder conversationName(String val) {

            this.conversationName = val;
            return this;
        }

        public Builder stepId(String val) {

            this.stepId = val;
            return this;
        }

        public Builder stepName(String val) {

            this.stepName = val;
            return this;
        }

        public Builder output(String val) {

            this.output = val;
            return this;
        }

        public Builder input(String val) {

            this.input = val;
            return this;
        }

        public Builder inputTruncated(boolean val) {

            this.inputTruncated = val;
            return this;
        }

        public SolveAProblemEvent build() {

            return new SolveAProblemEvent(
                    eventId, workspaceId, workspaceName, invokerId, invokerName, activeUser,
                    processingType, executionPath, provider, model, aiAssist, confidenceScore,
                    status, explanation, eventTime, totalDurationMs,
                    totalCalls, totalInputTokens, totalOutputTokens,
                    totalCacheWriteTokens, totalCacheReadTokens,
                    inputCost, outputCost, cacheWriteCost, cacheReadCost, totalCost,
                    breakdown, conversationId, conversationName, stepId, stepName,
                    output, input, inputTruncated);
        }
    }
}
