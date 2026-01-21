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

package app.krista.extensions.ai.studio_ai.step_json_builder.manage_info;

import org.apache.commons.text.similarity.LevenshteinDistance;

import java.util.Set;

/**
 * Utility class for detecting entity references in user queries.
 * Handles exact matching and fuzzy matching with typo tolerance.
 */
public final class EntityDetectionUtils {

    // Blacklist of words that are similar to "entity" but should not trigger entity detection
    private static final Set<String> ENTITY_KEYWORD_BLACKLIST = Set.of(
            "entry", "entries", "entire", "entirely", "empty", "twenty", "gently", "plenty",
            "density", "entice", "entitle", "entitled", "entity's", "equity", "identity",
            "tensity", "enmity", "unity"
    );

    // Levenshtein distance threshold for fuzzy matching (2 = allows up to 2 character typos)
    private static final int FUZZY_MATCH_THRESHOLD = 2;

    private EntityDetectionUtils() {
        // Utility class - prevent instantiation
    }

    /**
     * Detects whether the user query mentions entity or entities.
     * Uses exact matching first for performance, then falls back to fuzzy matching
     * with typo tolerance (Levenshtein distance <= 2).
     *
     * @param query The user's natural language query
     * @return true if entity reference is detected, false otherwise
     */
    public static boolean containsEntityReference(String query) {
        if (query == null || query.trim().isEmpty()) {
            return false;
        }

        String normalized = query.toLowerCase().trim();

        // Fast path - exact match
        if (normalized.contains("entity") || normalized.contains("entities")) {
            return true;
        }

        // Fuzzy match with strict validation
        return hasFuzzyEntityMatch(normalized);
    }

    /**
     * Performs fuzzy matching to detect entity keywords with typo tolerance.
     * Uses Levenshtein distance to allow minor typos (e.g., "entty", "entiy")
     * while filtering out false positives using a blacklist.
     *
     * @param normalizedQuery The lowercase, trimmed query string
     * @return true if a fuzzy match is found, false otherwise
     */
    private static boolean hasFuzzyEntityMatch(String normalizedQuery) {
        LevenshteinDistance levenshtein = LevenshteinDistance.getDefaultInstance();
        String[] words = normalizedQuery.split("\\s+");

        for (String word : words) {
            // Skip blacklisted words to avoid false positives
            if (ENTITY_KEYWORD_BLACKLIST.contains(word)) {
                continue;
            }

            // Check fuzzy match with threshold = 2
            int distanceFromEntity = levenshtein.apply(word, "entity");
            int distanceFromEntities = levenshtein.apply(word, "entities");

            if (distanceFromEntity <= FUZZY_MATCH_THRESHOLD ||
                    distanceFromEntities <= FUZZY_MATCH_THRESHOLD) {
                return true;
            }
        }

        return false;
    }

    /**
     * Estimates token count for a given text.
     * Uses rough approximation: 1 token ≈ 4 characters (standard for English text).
     *
     * @param text Text to estimate tokens for
     * @return Estimated token count
     */
    public static int estimateTokens(String text) {
        if (text == null || text.isEmpty()) {
            return 0;
        }
        // Rough approximation: 1 token ≈ 4 characters
        return (int) Math.ceil(text.length() / 4.0);
    }
}

