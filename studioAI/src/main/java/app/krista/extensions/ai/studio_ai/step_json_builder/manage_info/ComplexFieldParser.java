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

import com.google.gson.Gson;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Utility class for parsing complex field values from various formats.
 * Handles parsing of Address, Location, DateRange, DateTimeRange field values.
 */
public class ComplexFieldParser {

    private static final Logger LOGGER = LoggerFactory.getLogger(ComplexFieldParser.class);
    private static final Gson GSON = new Gson();

    private ComplexFieldParser() {
        // Utility class - prevent instantiation
    }

    /**
     * Parse complex field value from various formats.
     *
     * @param valueObj The value object to parse
     * @return List of subfield maps with name/value pairs
     */
    @SuppressWarnings("unchecked")
    public static List<Map<String, Object>> parseComplexFieldValue(Object valueObj) {
        if (valueObj == null) {
            return null;
        }

        if (valueObj instanceof List) {
            LOGGER.debug("Complex field value is already a List");
            return (List<Map<String, Object>>) valueObj;
        }

        String valueStr = valueObj.toString();
        if (valueStr.trim().isEmpty()) {
            return null;
        }

        LOGGER.debug("Parsing Complex field value from String: {}", valueStr);

        if (valueStr.startsWith("[") && valueStr.endsWith("]")) {
            try {
                return GSON.fromJson(valueStr, List.class);
            } catch (Exception e) {
                LOGGER.debug("Failed to parse as JSON array, trying alternative format: {}", e.getMessage());
            }
        }

        List<Map<String, Object>> result = new ArrayList<>();
        try {
            String content = valueStr.trim();
            if (content.startsWith("[") && content.endsWith("]")) {
                content = content.substring(1, content.length() - 1);
            }

            String[] entries = content.split("\\},\\s*\\{");

            for (String entry : entries) {
                entry = entry.trim();
                if (entry.startsWith("{")) entry = entry.substring(1);
                if (entry.endsWith("}")) entry = entry.substring(0, entry.length() - 1);

                Map<String, Object> subfieldMap = new HashMap<>();

                String[] pairs = entry.split(",\\s*(?=\\w+=)");
                for (String pair : pairs) {
                    int equalsIndex = pair.indexOf('=');
                    if (equalsIndex > 0) {
                        String key = pair.substring(0, equalsIndex).trim();
                        String value = pair.substring(equalsIndex + 1).trim();
                        subfieldMap.put(key, value);
                    }
                }

                if (!subfieldMap.isEmpty()) {
                    result.add(subfieldMap);
                }
            }

            LOGGER.debug("Parsed {} subfields from String representation", result.size());
        } catch (Exception e) {
            LOGGER.error("Error parsing Complex field value string: {}. Value: {}", e.getMessage(), valueStr);
        }

        return result;
    }
}

