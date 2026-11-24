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

package app.krista.extensions.ai.studio_ai.utils;

import app.krista.extensions.ai.studio_ai.constants.Constants;
import com.knuddels.jtokkit.Encodings;
import com.knuddels.jtokkit.api.Encoding;
import com.knuddels.jtokkit.api.EncodingRegistry;
import com.knuddels.jtokkit.api.EncodingType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import static app.krista.extensions.ai.studio_ai.constants.Constants.CLAUDE;
import static app.krista.extensions.ai.studio_ai.constants.Constants.OPENAI;

/**
 * Utility class for counting tokens in text based on the LLM model type.
 * <p>
 * For OpenAI models: Uses JTokkit library for accurate token counting with o200k_base encoding (GPT-4o and newer)
 * For Claude models: Uses character-based estimation (~4 characters per token)
 * <p>
 * Safe limits are set to 50% of actual context windows to leave room for:
 * - System prompts and instructions
 * - Output tokens
 * - Safety margin for token estimation variance
 */
public class TokenCounter {

    private static final Logger LOGGER = LoggerFactory.getLogger(TokenCounter.class);

    // Character-to-token ratio for estimation (conservative estimate for Claude)
    private static final int CHARS_PER_TOKEN = 4;

    // Safe limit percentage (50% of actual context window)
    private static final double SAFE_LIMIT_PERCENTAGE = 0.50;

    // JTokkit encoding registry for OpenAI token counting
    private static final EncodingRegistry ENCODING_REGISTRY = Encodings.newDefaultEncodingRegistry();

    // Use o200k_base encoding for GPT-4o and newer models (including gpt-4.1)
    private static final Encoding OPENAI_ENCODING = ENCODING_REGISTRY.getEncoding(EncodingType.O200K_BASE);

    /**
     * Estimates the number of tokens in the given text.
     * <p>
     * For OpenAI models: Uses JTokkit library for accurate token counting with o200k_base encoding
     * For Claude models: Uses character-based estimation (~4 characters per token)
     *
     * @param text    the text to count tokens for
     * @param llmType the LLM type (OPENAI or CLAUDE)
     * @return the estimated number of tokens
     */
    public static int estimateTokens(String text, String llmType) {
        if (text == null || text.isEmpty()) {
            return 0;
        }

        // Use JTokkit for OpenAI, character-based estimation for Claude
        if (OPENAI.equals(llmType)) {
            return estimateTokensWithJTokkit(text);
        } else {
            return estimateTokensByCharacters(text);
        }
    }

    /**
     * Estimates tokens using JTokkit library for accurate OpenAI token counting.
     * Uses o200k_base encoding which is used by GPT-4o and newer models (including gpt-4.1).
     *
     * @param text the text to estimate tokens for
     * @return the accurate number of tokens
     */
    private static int estimateTokensWithJTokkit(String text) {
        try {
            return OPENAI_ENCODING.countTokens(text);
        } catch (Exception e) {
            LOGGER.warn("Failed to count tokens with JTokkit, falling back to character-based estimation", e);
            return estimateTokensByCharacters(text);
        }
    }

    /**
     * Estimates tokens using character count (conservative approach).
     * Uses ~4 characters per token as a reasonable estimate for Claude models.
     * Also used as a fallback for OpenAI if JTokkit fails.
     *
     * @param text the text to estimate tokens for
     * @return the estimated number of tokens
     */
    private static int estimateTokensByCharacters(String text) {
        return text.length() / CHARS_PER_TOKEN;
    }

    /**
     * Estimates the number of tokens for a single input item (e.g., one element of a list).
     * Converts the item to its JSON string representation, then estimates tokens.
     *
     * @param item    the item to estimate tokens for (Map, List, String, or primitive)
     * @param llmType the LLM type (OPENAI or CLAUDE)
     * @return the estimated number of tokens, or 0 if item is null
     */
    public static int estimateTokensForItem(Object item, String llmType) {
        if (item == null) {
            return 0;
        }
        try {
            String jsonString = Constants.LENIENT_OBJECT_MAPPER.writeValueAsString(item);
            return estimateTokens(jsonString, llmType);
        } catch (Exception e) {
            LOGGER.warn("Failed to serialize item for token estimation, using toString(): {}", e.getMessage());
            return estimateTokens(item.toString(), llmType);
        }
    }

    /**
     * Gets the safe context window limit for the specified LLM type.
     * Returns 50% of the actual context window to leave room for:
     * - System prompts and instructions
     * - Output tokens
     * - Safety margin for token estimation variance
     *
     * @param llmType the LLM type (OPENAI or CLAUDE)
     * @return the safe context window limit in tokens (50% of actual)
     */
    public static int getContextLimit(String llmType) {
        int actualLimit;

        if (OPENAI.equals(llmType)) {
            actualLimit = 1_000_000; // GPT-4.1: 1M tokens
        } else if (CLAUDE.equals(llmType)) {
            actualLimit = 200_000; // Claude Sonnet 4.5: 200K tokens (standard)
        } else {
            // Default to the smaller limit for safety
            actualLimit = 200_000;
        }

        // Return 50% of actual limit as safe limit
        return (int) (actualLimit * SAFE_LIMIT_PERCENTAGE);
    }
}

