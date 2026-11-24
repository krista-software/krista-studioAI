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

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;

/**
 * Parses LLM-generated JSON strings into {@code Map<String, Object>} tolerantly.
 *
 * <p>Gson's default {@code MapTypeAdapter} throws {@link JsonSyntaxException} on duplicate
 * keys (e.g. {@code {"title":"A","title":"B"}}). LLMs occasionally emit such output
 * non-deterministically, causing phase-2 step generation failures.
 *
 * <p>This parser uses {@link JsonParser#parseString} → {@link JsonObject}, which silently
 * keeps the <em>last</em> occurrence of a duplicate key (the JSON-standard lenient
 * behaviour), then converts back to a {@code Map} via Gson's tree-to-map conversion.
 * Well-formed JSON produces exactly the same result as regular Gson parsing.
 *
 * <p>Only use this helper for LLM-response strings that are expected to be JSON objects
 * ({@code { … }}). Do NOT use it for strings that could be arrays or primitives.
 *
 * <p>Thread-safe: stateless utility class.
 */
public final class LenientJsonParser {

    private static final Logger LOGGER = LoggerFactory.getLogger(LenientJsonParser.class);
    private static final Gson GSON = new Gson();

    private LenientJsonParser() {
    }

    /**
     * Parses an LLM JSON response string into a {@code Map<String, Object>}.
     *
     * <p>Duplicate keys are handled leniently: the last value wins. This matches the
     * behaviour specified by RFC 8259 §4 ("names SHOULD be unique") and is consistent
     * with how most JSON consumers behave in practice.
     *
     * @param json the raw JSON string from the LLM; must represent a JSON object
     * @return a mutable {@code Map<String, Object>} — never null
     * @throws JsonSyntaxException  if the string is not syntactically valid JSON
     * @throws IllegalStateException if the string is valid JSON but not a JSON object
     */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> parseLenientJsonToMap(String json) {

        if (json == null || json.isBlank()) {
            throw new IllegalArgumentException("Cannot parse null or blank JSON string");
        }

        JsonObject jsonObject;
        try {
            jsonObject = JsonParser.parseString(json).getAsJsonObject();
        } catch (JsonSyntaxException e) {
            LOGGER.error("[LENIENT-PARSE] JSON parse error: {}", e.getMessage());
            throw e;
        } catch (IllegalStateException e) {
            LOGGER.error("[LENIENT-PARSE] JSON is not an object: {}", e.getMessage());
            throw e;
        }

        // fromJsonTree on a JsonObject never throws on duplicate keys because duplicates
        // were already resolved (last-wins) by JsonParser.parseString above.
        Map<String, Object> result = GSON.fromJson(jsonObject, Map.class);
        LOGGER.debug("[LENIENT-PARSE] Parsed JSON object with {} top-level keys", result.size());
        return result;
    }
}
