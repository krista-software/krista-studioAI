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

/**
 * Utility class for LLM service validation operations.
 * Provides common validation logic for LLM service configurations.
 */
public class LLMValidationUtils {

    private LLMValidationUtils() {
        // Private constructor to prevent instantiation
        throw new UnsupportedOperationException("Utility class cannot be instantiated");
    }

    /**
     * Validates that an API key is not null or empty.
     * Throws an IllegalStateException with a provider-specific error message if validation fails.
     *
     * @param apiKey       the API key to validate
     * @param providerName the name of the LLM provider (e.g., "OpenAI", "Claude")
     * @throws IllegalStateException if the API key is null or empty
     */
    public static void validateApiKey(String apiKey, String providerName) {
        if (apiKey == null || apiKey.trim().isEmpty()) {
            throw new IllegalStateException(
                    providerName + " API key is not configured. Please provide a valid API key."
            );
        }
    }
}

