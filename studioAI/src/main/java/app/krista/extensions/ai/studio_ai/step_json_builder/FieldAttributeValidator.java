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

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;

/**
 * Validates and parses field attributes from LLM responses.
 *
 * <p>Uses {@link AttributeRegistry} to check if attributes are supported for a field type,
 * and {@link AttributeValueParser} to validate and convert attribute values to correct types.</p>
 *
 * <p>Extracted from {@link AskAPersonStepBuilder} and {@link PersonMakesARequestStepBuilder}
 * to eliminate duplication. All methods are static.</p>
 *
 * <p>This is a utility class — it cannot be instantiated.</p>
 */
public final class FieldAttributeValidator {

    private static final Logger LOGGER = LoggerFactory.getLogger(FieldAttributeValidator.class);

    private FieldAttributeValidator() {
        // Utility class – do not instantiate
    }

    /**
     * Validates and parses attributes from an LLM response.
     *
     * <p>Uses {@link AttributeRegistry} to check if attributes are supported for the field type,
     * and {@link AttributeValueParser} to validate and convert attribute values to correct types.</p>
     *
     * <p>Date/DateTime/Time fields receive platform-default attribute values (all booleans true)
     * before any LLM-provided overrides are applied.</p>
     *
     * @param fieldType     the field type (e.g., "Text", "Number", "Email")
     * @param rawAttributes raw attributes map from LLM response; may be {@code null}
     * @return map of validated attributes, or {@code null} if no valid attributes resulted
     */
    public static Map<String, Object> validate(String fieldType, Map<String, Object> rawAttributes) {
        if (fieldType == null) {
            return null;
        }

        AttributeRegistry registry = AttributeRegistry.getInstance();
        Map<String, Object> validatedAttributes = new HashMap<>();

        // Add default values for Date/DateTime/Time fields FIRST
        if (isDateFieldType(fieldType)) {
            addDateFieldDefaults(validatedAttributes);
        }

        // If no raw attributes provided, return defaults (if any were added)
        if (rawAttributes == null || rawAttributes.isEmpty()) {
            return validatedAttributes.isEmpty() ? null : validatedAttributes;
        }

        for (Map.Entry<String, Object> entry : rawAttributes.entrySet()) {
            String attributeName = entry.getKey();
            Object rawValue = entry.getValue();

            // Special handling for allowedDomains on Email (not in DefaultFieldTypeRegistry)
            if ("allowedDomains".equals(attributeName) && "Email".equals(fieldType)) {
                Object parsedValue = AttributeValueParser.parseAttributeValue(attributeName, rawValue, "Text[]");
                if (parsedValue != null) {
                    validatedAttributes.put(attributeName, parsedValue);
                    LOGGER.info("Validated special attribute '{}' = {} for field type '{}'",
                            attributeName, parsedValue, fieldType);
                } else {
                    LOGGER.warn("Failed to parse special attribute '{}' with value '{}' for field type '{}'",
                            attributeName, rawValue, fieldType);
                }
                continue;
            }

            // Special handling for Date/DateTime/Time field attributes not in registry
            if (isDateFieldType(fieldType)) {
                Object parsedValue = handleDateFieldAttribute(attributeName, rawValue, fieldType);
                if (parsedValue != null) {
                    validatedAttributes.put(attributeName, parsedValue);
                    LOGGER.info("Validated Date field attribute '{}' = {} for field type '{}'",
                            attributeName, parsedValue, fieldType);
                } else if (isKnownDateAttribute(attributeName)) {
                    LOGGER.warn("Failed to parse Date field attribute '{}' with value '{}' for field type '{}'",
                            attributeName, rawValue, fieldType);
                }
                continue;
            }

            // Check if attribute is supported for this field type
            if (!registry.isAttributeSupported(fieldType, attributeName)) {
                LOGGER.warn("Attribute '{}' is not supported for field type '{}' - skipping",
                        attributeName, fieldType);
                continue;
            }

            // Get expected type and parse value
            String expectedType = registry.getAttributeType(fieldType, attributeName);
            Object parsedValue = AttributeValueParser.parseAttributeValue(attributeName, rawValue, expectedType);

            if (parsedValue != null) {
                validatedAttributes.put(attributeName, parsedValue);
                LOGGER.info("Validated attribute '{}' = {} for field type '{}'",
                        attributeName, parsedValue, fieldType);
            } else {
                LOGGER.warn("Failed to parse attribute '{}' with value '{}' for field type '{}'",
                        attributeName, rawValue, fieldType);
            }
        }

        return validatedAttributes.isEmpty() ? null : validatedAttributes;
    }

    /**
     * Checks if the field type is a Date/DateTime/Time field.
     *
     * @param fieldType the field type to check
     * @return true if it's a date-related field type
     */
    private static boolean isDateFieldType(String fieldType) {
        return "Date".equals(fieldType) || "DateTime".equals(fieldType) || "Time".equals(fieldType);
    }

    /**
     * Adds default attribute values for Date/DateTime/Time fields.
     * These defaults match the Krista platform's default behavior.
     *
     * @param attributes the attributes map to populate with defaults
     */
    private static void addDateFieldDefaults(Map<String, Object> attributes) {
        attributes.put("includeTimeOfDay", true);
        attributes.put("allowPast", true);
        attributes.put("allowToday", true);
        attributes.put("allowFuture", true);
        LOGGER.info("Added default Date field attributes: includeTimeOfDay=true, allowPast=true, allowToday=true, allowFuture=true");
    }

    /**
     * Checks if the attribute name is a known Date field attribute.
     *
     * @param attributeName the attribute name to check
     * @return true if it's a known Date field attribute
     */
    private static boolean isKnownDateAttribute(String attributeName) {
        return "includeTimeOfDay".equals(attributeName) ||
                "allowPast".equals(attributeName) ||
                "allowToday".equals(attributeName) ||
                "allowFuture".equals(attributeName) ||
                "timezone".equals(attributeName) ||
                "dateFormat".equals(attributeName);
    }

    /**
     * Handles validation and parsing of Date/DateTime/Time field attributes.
     *
     * @param attributeName the attribute name
     * @param rawValue      the raw value from the LLM
     * @param fieldType     the field type (Date/DateTime/Time)
     * @return parsed value, or {@code null} if the attribute is not a known date attribute
     */
    private static Object handleDateFieldAttribute(String attributeName, Object rawValue, String fieldType) {
        if (!isKnownDateAttribute(attributeName)) {
            return null;
        }
        if ("includeTimeOfDay".equals(attributeName) ||
                "allowPast".equals(attributeName) ||
                "allowToday".equals(attributeName) ||
                "allowFuture".equals(attributeName)) {
            return AttributeValueParser.parseAttributeValue(attributeName, rawValue, "Boolean");
        }
        if ("timezone".equals(attributeName) || "dateFormat".equals(attributeName)) {
            return AttributeValueParser.parseAttributeValue(attributeName, rawValue, "Text");
        }
        return null;
    }
}
