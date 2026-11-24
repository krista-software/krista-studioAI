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

import java.util.Map;

/**
 * Utility class for safely extracting values from Gson-deserialized objects.
 * Handles LinkedTreeMap (KristaId) conversions to String.
 */
public class GsonSafeUtils {

    /**
     * Extracts string value from an object that could be a String, KristaId, or LinkedTreeMap.
     * Handles GSON's representation of KristaId objects as LinkedTreeMap with "id" key.
     *
     * @param value The value to extract string from
     * @return Extracted string value or null if value is null
     */
    @SuppressWarnings("unchecked")
    public static String extractString(Object value) {
        if (value == null) {
            return null;
        }

        // If it's already a string, return it
        if (value instanceof String) {
            return (String) value;
        }

        // If it's a Map (LinkedTreeMap from GSON representing KristaId), extract "id" field
        if (value instanceof Map) {
            Map<String, Object> map = (Map<String, Object>) value;
            if (map.containsKey("id")) {
                Object idValue = map.get("id");
                if (idValue instanceof String) {
                    return (String) idValue;
                }
            }
        }

        // Fallback to toString()
        return value.toString();
    }

    /**
     * Extracts a String value from a Map by key, safely handling LinkedTreeMap.
     *
     * @param map The map to extract from
     * @param key The key to look up
     * @return The String value, or null if not found or map is null
     */
    public static String getString(Map<?, ?> map, String key) {
        if (map == null || key == null) {
            return null;
        }
        return extractString(map.get(key));
    }

    /**
     * Extracts a nested String value from a chain of Maps.
     * Example: getNestedString(aiAssist, "problemStatement", "message")
     *
     * @param map  The root map
     * @param keys The chain of keys to traverse
     * @return The String value at the end of the chain, or null if any step fails
     */
    @SuppressWarnings("unchecked")
    public static String getNestedString(Map<?, ?> map, String... keys) {
        if (map == null || keys == null || keys.length == 0) {
            return null;
        }

        Object current = map;
        for (int i = 0; i < keys.length - 1; i++) {
            if (current instanceof Map) {
                current = ((Map<?, ?>) current).get(keys[i]);
            } else {
                return null;
            }
        }

        if (current instanceof Map) {
            return extractString(((Map<?, ?>) current).get(keys[keys.length - 1]));
        }
        return null;
    }
}
