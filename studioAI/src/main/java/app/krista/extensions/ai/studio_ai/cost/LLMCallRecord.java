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
 * Immutable record capturing the complete token and timing data for a single LLM API call.
 *
 * <p>Fields that are provider-specific (e.g. {@code cacheWriteTokens} for Claude only) are
 * always present but will be {@code 0} when not applicable to the provider.</p>
 *
 * @param callType          the semantic call type within the step-generation pipeline
 * @param provider          the LLM provider name: {@code "CLAUDE"} or {@code "OPENAI"}
 * @param model             the exact model string returned by or configured for the provider
 * @param inputTokens       number of input/prompt tokens consumed
 * @param outputTokens      number of output/completion tokens consumed
 * @param cacheWriteTokens  tokens written to the provider's prompt cache (Claude only; 0 for OpenAI)
 * @param cacheReadTokens   tokens read from the provider's prompt cache (Claude cache-read tokens
 *                          or OpenAI cached-input tokens)
 * @param durationMs        wall-clock time in milliseconds from request dispatch to response receipt
 * @param timestamp         epoch milliseconds ({@link System#currentTimeMillis()}) at call completion
 * @param stepType          the step type being generated (e.g. {@code "CST_1040"})
 * @param callIndex         monotonically increasing call index within the owning job
 */
public record LLMCallRecord(
        LLMCallType callType,
        String provider,
        String model,
        int inputTokens,
        int outputTokens,
        int cacheWriteTokens,
        int cacheReadTokens,
        long durationMs,
        long timestamp,
        String stepType,
        int callIndex
) {
}
