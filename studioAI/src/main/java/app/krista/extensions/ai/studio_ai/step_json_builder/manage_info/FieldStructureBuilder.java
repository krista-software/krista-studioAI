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

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.KristaFieldTypeMap.KRISTA_FIELD_MAP;

/**
 * Utility class for building field structures (List, MultiField, Entity) in AI Assist mode.
 * Extracts common field building logic to reduce code duplication across builders.
 */
public final class FieldStructureBuilder {

    private static final Logger LOGGER = LoggerFactory.getLogger(FieldStructureBuilder.class);

    private FieldStructureBuilder() {
        throw new UnsupportedOperationException("Utility class - cannot be instantiated");
    }

    /**
     * Get Krista field type from simple field type name.
     * Maps simple names like "Text" to full Krista field types like "com.krista.fields.Text".
     *
     * @param simpleType Simple field type (e.g., "Text", "Number")
     * @return Full Krista field type, or default if not found
     */
    public static String getKristaFieldType(String simpleType) {
        if (simpleType == null || simpleType.isEmpty()) {
            LOGGER.warn("simpleType is null or empty, defaulting to Text");
            return KRISTA_FIELD_MAP.getOrDefault("Text", "com.krista.fields.Text");
        }

        String kristaType = KRISTA_FIELD_MAP.get(simpleType);
        if (kristaType == null) {
            LOGGER.warn("Unknown field type '{}', defaulting to Text", simpleType);
            return KRISTA_FIELD_MAP.getOrDefault("Text", "com.krista.fields.Text");
        }

        return kristaType;
    }

    /**
     * Safely get string value from map.
     *
     * @param map Map to get value from
     * @param key Key to look up
     * @return String value or null
     */
    public static String getStringValue(Map<String, Object> map, String key) {
        if (map == null || key == null) {
            return null;
        }
        Object value = map.get(key);
        return value != null ? value.toString() : null;
    }

    /**
     * Safely get list value from map.
     *
     * @param map Map to get value from
     * @param key Key to look up
     * @return List value or null
     */
    @SuppressWarnings("unchecked")
    public static <T> List<T> getListValue(Map<String, Object> map, String key) {
        if (map == null || key == null) {
            return null;
        }
        Object value = map.get(key);
        if (value instanceof List) {
            return (List<T>) value;
        }
        return null;
    }

    /**
     * Check if a string is null or empty.
     *
     * @param str String to check
     * @return true if null or empty
     */
    public static boolean isNullOrEmpty(String str) {
        return str == null || str.trim().isEmpty();
    }

    /**
     * Get value with default if null or empty.
     *
     * @param value        Value to check
     * @param defaultValue Default value
     * @return value if not null/empty, otherwise defaultValue
     */
    public static String getOrDefault(String value, String defaultValue) {
        return isNullOrEmpty(value) ? defaultValue : value;
    }
}

