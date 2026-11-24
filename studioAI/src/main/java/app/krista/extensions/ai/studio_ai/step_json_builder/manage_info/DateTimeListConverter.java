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

import app.krista.extensions.ai.studio_ai.utils.DateUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Utility class for converting date/time lists and ranges to epoch milliseconds expressions.
 * Handles List of Date/DateTime/Time and List of DateRange/DateTimeRange conversions.
 */
public class DateTimeListConverter {

    private static final Logger LOGGER = LoggerFactory.getLogger(DateTimeListConverter.class);

    private DateTimeListConverter() {
        // Utility class - prevent instantiation
    }

    /**
     * Checks if a field type is a date/time field that needs conversion.
     */
    public static boolean isDateTimeField(String fieldType) {
        if (fieldType == null) {
            return false;
        }
        String type = fieldType.toLowerCase();
        return type.equals("date") || type.equals("datetime") || type.equals("time");
    }

    /**
     * Checks if a field type is a date/time range field that needs conversion.
     */
    public static boolean isDateRangeField(String fieldType) {
        if (fieldType == null) {
            return false;
        }
        String type = fieldType.toLowerCase();
        return type.equals("daterange") || type.equals("datetimerange");
    }

    /**
     * Converts a list of date/time strings to an array expression with epoch milliseconds.
     * Input: "15-03-2024, 16-03-2024, 17-03-2024" or "[\"15-03-2024\",\"16-03-2024\",\"17-03-2024\"]"
     * Output: "([1770720755295,1770807155295,1770893555295])"
     */
    public static String convertListOfDateTimeToExpression(String value, String innerFieldType, ZoneId zoneId) {
        if (value == null || value.trim().isEmpty()) {
            return "([])";
        }

        try {
            // Parse the list values
            List<String> dateStrings = new ArrayList<>();

            // Check if already in JSON array format
            if (value.trim().startsWith("[") && value.trim().endsWith("]")) {
                // Remove brackets and parse
                String content = value.trim().substring(1, value.trim().length() - 1);
                if (content.trim().isEmpty()) {
                    return "([])";
                }

                // Split by comma and clean up
                String[] parts = content.split(",");
                for (String part : parts) {
                    String cleaned = part.trim().replaceAll("^\"|\"$", ""); // Remove quotes
                    if (!cleaned.isEmpty()) {
                        dateStrings.add(cleaned);
                    }
                }
            } else {
                // Comma-separated format
                String[] parts = value.split(",");
                for (String part : parts) {
                    String cleaned = part.trim();
                    if (!cleaned.isEmpty()) {
                        dateStrings.add(cleaned);
                    }
                }
            }

            // Convert each date string to epoch milliseconds
            List<Long> timestamps = new ArrayList<>();
            for (String dateStr : dateStrings) {
                try {
                    Long timestamp = DateUtils.parseToEpochMillis(dateStr, zoneId);
                    if (timestamp != null) {
                        timestamps.add(timestamp);
                        LOGGER.debug("Converted date string '{}' to timestamp {}", dateStr, timestamp);
                    } else {
                        LOGGER.warn("Failed to convert date string '{}' to timestamp, skipping", dateStr);
                    }
                } catch (Exception e) {
                    LOGGER.error("Error converting date string '{}': {}", dateStr, e.getMessage());
                }
            }

            // Format as array of numbers (not strings): [1770720755295,1770807155295,1770893555295]
            if (timestamps.isEmpty()) {
                return "([])";
            }

            String timestampsStr = timestamps.stream()
                    .map(String::valueOf)
                    .collect(Collectors.joining(","));

            return "([" + timestampsStr + "])";

        } catch (Exception e) {
            LOGGER.error("Error converting list of date/time values '{}': {}. Using fallback.",
                    value, e.getMessage(), e);
            return "([])";
        }
    }

    /**
     * Converts a list of DateRange/DateTimeRange values to an array expression with epoch milliseconds.
     * Input: "({from:\"15-03-2024 09:00:00\",to:\"15-03-2024 17:00:00\"}),({from:\"16-03-2024 09:00:00\",to:\"18-03-2024 17:00:00\"})"
     * Output: "([{\"from\":1770720915812,\"to\":1770807315812},{\"from\":1770720915812,\"to\":1770980115812}])"
     */
    public static String convertListOfDateRangeToExpression(String value, String innerFieldType, ZoneId zoneId) {
        if (value == null || value.trim().isEmpty()) {
            return "([])";
        }

        try {
            // Parse the list of DateRange/DateTimeRange objects
            List<String> rangeObjects = new ArrayList<>();

            // Check if already in JSON array format
            if (value.trim().startsWith("[") && value.trim().endsWith("]")) {
                // Remove brackets
                String content = value.trim().substring(1, value.trim().length() - 1);
                if (content.trim().isEmpty()) {
                    return "([])";
                }

                // Split by "},{"  to separate range objects
                String[] parts = content.split("\\},\\{");


                for (String part : parts) {
                    String cleaned = part.trim();
                    // Add back braces if removed by split
                    if (!cleaned.startsWith("{")) {
                        cleaned = "{" + cleaned;
                    }
                    if (!cleaned.endsWith("}")) {
                        cleaned = cleaned + "}";
                    }
                    rangeObjects.add(cleaned);
                }
            } else {
                // Format: ({from:"...",to:"..."}),({from:"...",to:"..."})
                // Split by "),(" to separate range objects
                String[] parts = value.split("\\),\\(");
                for (String part : parts) {
                    String cleaned = part.trim();
                    // Remove outer parentheses
                    if (cleaned.startsWith("(")) {
                        cleaned = cleaned.substring(1);
                    }
                    if (cleaned.endsWith(")")) {
                        cleaned = cleaned.substring(0, cleaned.length() - 1);
                    }
                    rangeObjects.add(cleaned);
                }
            }

            // Convert each range object
            List<String> convertedRanges = new ArrayList<>();
            for (String rangeObj : rangeObjects) {
                String convertedRange = convertDateRangeObject(rangeObj, zoneId);
                if (convertedRange != null) {
                    convertedRanges.add(convertedRange);
                }
            }

            if (convertedRanges.isEmpty()) {
                return "([])";
            }

            // Format as array: [{...},{...}]
            String rangesStr = String.join(",", convertedRanges);
            return "([" + rangesStr + "])";

        } catch (Exception e) {
            LOGGER.error("Error converting list of date/time range values '{}': {}. Using fallback.",
                    value, e.getMessage(), e);
            return "([])";
        }
    }

    /**
     * Converts a single DateRange/DateTimeRange object to epoch milliseconds.
     * Input: {from:"15-03-2024 09:00:00",to:"15-03-2024 17:00:00"}
     * Output: {"from":1770720915812,"to":1770807315812}
     */
    public static String convertDateRangeObject(String rangeObj, ZoneId zoneId) {
        try {
            String fromValue = null;
            String toValue = null;

            // Extract from value
            int fromIndex = rangeObj.indexOf("from:");
            if (fromIndex != -1) {
                int fromStart = rangeObj.indexOf("\"", fromIndex) + 1;
                int fromEnd = rangeObj.indexOf("\"", fromStart);
                if (fromStart > 0 && fromEnd > fromStart) {
                    fromValue = rangeObj.substring(fromStart, fromEnd);
                }
            }

            // Extract to value
            int toIndex = rangeObj.indexOf("to:");
            if (toIndex != -1) {
                int toStart = rangeObj.indexOf("\"", toIndex) + 1;
                int toEnd = rangeObj.indexOf("\"", toStart);
                if (toStart > 0 && toEnd > toStart) {
                    toValue = rangeObj.substring(toStart, toEnd);
                }
            }

            if (fromValue == null || toValue == null) {
                LOGGER.warn("Failed to extract from/to values from range object: {}", rangeObj);
                return null;
            }

            // Convert to timestamps
            Long fromTimestamp = null;
            Long toTimestamp = null;

            try {
                fromTimestamp = DateUtils.parseToEpochMillis(fromValue, zoneId);
                toTimestamp = DateUtils.parseToEpochMillis(toValue, zoneId);
            } catch (Exception e) {
                LOGGER.error("Error converting date range values: {}", e.getMessage());
            }

            if (fromTimestamp == null || toTimestamp == null) {
                LOGGER.warn("Failed to convert from/to values to timestamps: from={}, to={}", fromValue, toValue);
                return null;
            }

            // Format as JSON object with numeric values (not strings)
            return "{\"from\":" + fromTimestamp + ",\"to\":" + toTimestamp + "}";

        } catch (Exception e) {
            LOGGER.error("Error converting date range object '{}': {}", rangeObj, e.getMessage(), e);
            return null;
        }
    }
}
