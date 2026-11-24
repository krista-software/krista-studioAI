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
 * Immutable data carrier for a single content-generation telemetry event.
 *
 * <p>One instance is created for each individual LLM call: title, description, or icon.
 * Use {@link Builder} to construct instances.
 *
 * <p>Token and cost fields are 0 for icon (DALL-E) generation because the DALL-E API
 * does not return token counts. {@code imageCost} is 0 for text generation calls.
 *
 * @param contentType      one of CONVERSATION_TITLE, CONVERSATION_DESCRIPTION, CONVERSATION_ICON,
 *                         TOPIC_TITLE, TOPIC_DESCRIPTION, TOPIC_ICON, STEP_TITLE, STEP_DESCRIPTION
 * @param workspaceId      workspace identifier
 * @param workspaceName    workspace display name
 * @param invokerId        extension invoker identifier
 * @param invokerName      extension invoker display name
 * @param provider         "CLAUDE", "OPENAI", or "DALL-E-3"
 * @param status           "COMPLETE" or "FAILED"
 * @param errorMessage     error description when status is FAILED, null otherwise
 * @param durationMs       wall-clock elapsed time for this call
 * @param inputTokens      LLM input tokens (0 for icons)
 * @param outputTokens     LLM output tokens (0 for icons)
 * @param cacheReadTokens  cached input tokens read (0 for icons or providers that do not cache)
 * @param cacheWriteTokens new cached input tokens written (0 for icons)
 * @param inputCost        estimated cost of input tokens in USD (0 for icons)
 * @param outputCost       estimated cost of output tokens in USD (0 for icons)
 * @param imageCost        DALL-E image generation cost in USD (0 for text calls)
 * @param totalCost        sum of inputCost + outputCost + imageCost
 * @param inputCharacters  character length of the prompt / context sent to the LLM
 * @param outputCharacters character length of the generated output (0 for icons)
 * @param eventTime        {@link System#currentTimeMillis()} at the time the event was recorded
 */
public record ContentGenerationEvent(
        String contentType,
        String workspaceId,
        String workspaceName,
        String invokerId,
        String invokerName,
        String provider,
        String status,
        String errorMessage,
        long durationMs,
        long inputTokens,
        long outputTokens,
        long cacheReadTokens,
        long cacheWriteTokens,
        double inputCost,
        double outputCost,
        double imageCost,
        double totalCost,
        long inputCharacters,
        long outputCharacters,
        long eventTime
) {

    /**
     * Creates a builder pre-populated with zero / null defaults.
     * Call the fluent setters then {@link Builder#build()}.
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Fluent builder for {@link ContentGenerationEvent}.
     */
    public static final class Builder {

        private String contentType;
        private String workspaceId;
        private String workspaceName;
        private String invokerId;
        private String invokerName;
        private String provider;
        private String status = "COMPLETE";
        private String errorMessage;
        private long durationMs;
        private long inputTokens;
        private long outputTokens;
        private long cacheReadTokens;
        private long cacheWriteTokens;
        private double inputCost;
        private double outputCost;
        private double imageCost;
        private double totalCost;
        private long inputCharacters;
        private long outputCharacters;
        private long eventTime = System.currentTimeMillis();

        private Builder() {
        }

        public Builder contentType(String val) {
            this.contentType = val;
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

        public Builder provider(String val) {
            this.provider = val;
            return this;
        }

        public Builder status(String val) {
            this.status = val;
            return this;
        }

        public Builder errorMessage(String val) {
            this.errorMessage = val;
            return this;
        }

        public Builder durationMs(long val) {
            this.durationMs = val;
            return this;
        }

        public Builder inputTokens(long val) {
            this.inputTokens = val;
            return this;
        }

        public Builder outputTokens(long val) {
            this.outputTokens = val;
            return this;
        }

        public Builder cacheReadTokens(long val) {
            this.cacheReadTokens = val;
            return this;
        }

        public Builder cacheWriteTokens(long val) {
            this.cacheWriteTokens = val;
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

        public Builder imageCost(double val) {
            this.imageCost = val;
            return this;
        }

        public Builder totalCost(double val) {
            this.totalCost = val;
            return this;
        }

        public Builder inputCharacters(long val) {
            this.inputCharacters = val;
            return this;
        }

        public Builder outputCharacters(long val) {
            this.outputCharacters = val;
            return this;
        }

        public Builder eventTime(long val) {
            this.eventTime = val;
            return this;
        }

        public ContentGenerationEvent build() {
            double computedTotal = inputCost + outputCost + imageCost;
            double resolvedTotal = (totalCost > 0) ? totalCost : computedTotal;
            return new ContentGenerationEvent(
                    contentType, workspaceId, workspaceName, invokerId, invokerName,
                    provider, status, errorMessage,
                    durationMs, inputTokens, outputTokens, cacheReadTokens, cacheWriteTokens,
                    inputCost, outputCost, imageCost, resolvedTotal,
                    inputCharacters, outputCharacters, eventTime);
        }
    }
}
