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

package app.krista.extensions.ai.studio_ai.step_json_builder;

import app.krista.extensions.ai.studio_ai.utils.DateUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Parser and validator for field attribute values.
 *
 * <p>Converts raw attribute values from LLM responses into properly typed values
 * based on the expected attribute type from {@link AttributeRegistry}.</p>
 *
 * <p><b>Supported Types:</b></p>
 * <ul>
 *   <li><b>Integer:</b> Whole numbers (e.g., maxLength, minValue)</li>
 *   <li><b>Double:</b> Decimal numbers (e.g., typicalMinValue)</li>
 *   <li><b>Boolean:</b> true/false values (e.g., trim, isSecured)</li>
 *   <li><b>Text:</b> String values (e.g., toolTip, formatPattern)</li>
 *   <li><b>Text[]:</b> Array of strings (e.g., testSamples, options)</li>
 *   <li><b>DateRange:</b> Object with "from" and "to" epoch-ms timestamps (e.g., allowedRange, typicalRange)</li>
 * </ul>
 *
 * <p>Complex types (Expression, Filters, EntityType, etc.) are logged and skipped.</p>
 */
public final class AttributeValueParser {

    private static final Logger LOGGER = LoggerFactory.getLogger(AttributeValueParser.class);

    private AttributeValueParser() {
        // Utility class - prevent instantiation
    }

    /**
     * Parses and validates an attribute value based on its expected type.
     *
     * @param attributeName The attribute name (for logging)
     * @param rawValue      The raw value from LLM response
     * @param expectedType  The expected type (e.g., "Integer", "Boolean", "Text", "Text[]")
     * @return The parsed and validated value, or null if parsing fails
     */
    public static Object parseAttributeValue(String attributeName, Object rawValue, String expectedType) {
        if (rawValue == null || expectedType == null) {
            return null;
        }

        // Special handling for timezone attribute
        if ("timezone".equalsIgnoreCase(attributeName) && "Text".equals(expectedType)) {
            return validateTimezone(rawValue);
        }

        try {
            return switch (expectedType) {
                case "Integer" -> validateInteger(rawValue);
                case "Double" -> validateDouble(rawValue);
                case "Boolean" -> validateBoolean(rawValue);
                case "Text" -> validateText(rawValue);
                case "Text[]" -> validateTextArray(rawValue);
                case "DateRange" -> validateDateRangeObject(rawValue);
                default -> handleComplexType(attributeName, expectedType, rawValue);
            };
        } catch (Exception e) {
            LOGGER.warn("Failed to parse attribute '{}' with type '{}' and value '{}': {}",
                       attributeName, expectedType, rawValue, e.getMessage());
            return null;
        }
    }

    /**
     * Validates and converts a value to Integer.
     *
     * @param value The raw value
     * @return Integer value
     * @throws IllegalArgumentException if conversion fails
     */
    public static Integer validateInteger(Object value) {
        if (value == null) {
            return null;
        }

        if (value instanceof Integer) {
            return (Integer) value;
        }

        if (value instanceof Number) {
            return ((Number) value).intValue();
        }

        if (value instanceof String) {
            try {
                return Integer.parseInt(((String) value).trim());
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Cannot convert '" + value + "' to Integer");
            }
        }

        throw new IllegalArgumentException("Cannot convert " + value.getClass().getSimpleName() + " to Integer");
    }

    /**
     * Validates and converts a value to Double.
     *
     * @param value The raw value
     * @return Double value
     * @throws IllegalArgumentException if conversion fails
     */
    public static Double validateDouble(Object value) {
        if (value == null) {
            return null;
        }

        if (value instanceof Double) {
            return (Double) value;
        }

        if (value instanceof Number) {
            return ((Number) value).doubleValue();
        }

        if (value instanceof String) {
            try {
                return Double.parseDouble(((String) value).trim());
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Cannot convert '" + value + "' to Double");
            }
        }

        throw new IllegalArgumentException("Cannot convert " + value.getClass().getSimpleName() + " to Double");
    }

    /**
     * Validates and converts a value to Boolean.
     *
     * @param value The raw value
     * @return Boolean value
     * @throws IllegalArgumentException if conversion fails
     */
    public static Boolean validateBoolean(Object value) {
        if (value == null) {
            return null;
        }

        if (value instanceof Boolean) {
            return (Boolean) value;
        }

        if (value instanceof String) {
            String str = ((String) value).trim().toLowerCase();
            if ("true".equals(str)) return true;
            if ("false".equals(str)) return false;
            throw new IllegalArgumentException("Cannot convert '" + value + "' to Boolean");
        }

        throw new IllegalArgumentException("Cannot convert " + value.getClass().getSimpleName() + " to Boolean");
    }

    /**
     * Validates and converts a value to String.
     *
     * @param value The raw value
     * @return String value
     */
    public static String validateText(Object value) {
        if (value == null) {
            return null;
        }
        return value.toString();
    }

    /**
     * Validates and converts a value to List of Strings.
     *
     * @param value The raw value (can be List or comma-separated String)
     * @return List of String values
     * @throws IllegalArgumentException if conversion fails
     */
    @SuppressWarnings("unchecked")
    public static List<String> validateTextArray(Object value) {
        if (value == null) {
            return null;
        }

        if (value instanceof List<?>) {
            List<String> result = new ArrayList<>();
            for (Object item : (List<?>) value) {
                if (item != null) {
                    result.add(item.toString());
                }
            }
            return result;
        }

        if (value instanceof String) {
            String str = (String) value;
            List<String> result = new ArrayList<>();
            for (String item : str.split(",")) {
                String trimmed = item.trim();
                if (!trimmed.isEmpty()) {
                    result.add(trimmed);
                }
            }
            return result;
        }

        throw new IllegalArgumentException("Cannot convert " + value.getClass().getSimpleName() + " to Text[]");
    }

    /**
     * Validates and converts a value to a DateRange object ({from, to} epoch-ms).
     * Used for attributes like allowedRange and typicalRange on DateRange/DateTimeRange fields.
     *
     * <p>Accepts a Map with "from" and "to" keys containing epoch-millisecond values
     * (Number or String). The LLM may return these as Doubles (e.g., 1.777632E12),
     * which are converted to Long.</p>
     *
     * @param value The raw value (expected to be a Map with "from" and "to")
     * @return Map&lt;String, Long&gt; with "from" and "to" epoch-ms values, or null if invalid
     */
    @SuppressWarnings("unchecked")
    public static Map<String, Long> validateDateRangeObject(Object value) {
        if (value == null) {
            return null;
        }

        if (!(value instanceof Map)) {
            LOGGER.warn("Cannot convert {} to DateRange object - expected Map with 'from'/'to'",
                    value.getClass().getSimpleName());
            return null;
        }

        Map<?, ?> map = (Map<?, ?>) value;
        Object fromRaw = map.get("from");
        Object toRaw = map.get("to");

        if (fromRaw == null || toRaw == null) {
            LOGGER.warn("DateRange object missing 'from' or 'to' field: {}", value);
            return null;
        }

        try {
            Long from = toEpochMs(fromRaw);
            Long to   = toEpochMs(toRaw);
            if (from == null || to == null) {
                LOGGER.warn("Failed to convert DateRange from/to values in: {}", value);
                return null;
            }
            Map<String, Long> result = new HashMap<>();
            result.put("from", from);
            result.put("to", to);
            return result;
        } catch (Exception e) {
            LOGGER.warn("Failed to parse DateRange object from '{}': {}", value, e.getMessage());
            return null;
        }
    }

    /**
     * Converts a date value to epoch milliseconds.
     * Accepts Number (already epoch-ms) or String in dd-MM-yyyy HH:mm:ss format.
     */
    private static Long toEpochMs(Object value) {
        if (value instanceof Number n) {
            return n.longValue();
        }
        if (value instanceof String s && !s.isBlank()) {
            Long result = DateUtils.parseToEpochMillis(s.trim(), ZoneOffset.UTC);
            if (result == null) {
                LOGGER.warn("Could not parse date string '{}' to epoch-ms", s);
            }
            return result;
        }
        return null;
    }

    /**
     * Handles complex attribute types that are not yet supported.
     * Logs a warning and returns null to skip the attribute.
     *
     * @param attributeName The attribute name
     * @param expectedType  The complex type (e.g., "Expression", "Filters")
     * @param rawValue      The raw value
     * @return null (complex types are skipped)
     */
    private static Object handleComplexType(String attributeName, String expectedType, Object rawValue) {
        LOGGER.debug("Skipping complex attribute '{}' of type '{}' - not yet supported",
                    attributeName, expectedType);
        return null;
    }

    /**
     * Validates timezone attribute value against moment.js timezone list.
     * Uses fuzzy matching to handle case-insensitivity and common typos.
     *
     * @param value The raw timezone value
     * @return Valid timezone string or null if invalid
     */
    private static String validateTimezone(Object value) {
        if (value == null) {
            return null;
        }

        String userTimezone = value.toString().trim();

        // Try to find best matching timezone (handles case-insensitivity and typos)
        String matchedTimezone = TimezoneValidator.findBestMatch(userTimezone);

        if (matchedTimezone != null) {
            if (!matchedTimezone.equals(userTimezone)) {
                LOGGER.info("Timezone '{}' matched to valid timezone: '{}'", userTimezone, matchedTimezone);
            } else {
                LOGGER.debug("Validated timezone: {}", matchedTimezone);
            }
            return matchedTimezone;
        }

        LOGGER.warn("Invalid timezone '{}' - no matching timezone found in moment.js timezone list", userTimezone);
        return null;
    }
}
