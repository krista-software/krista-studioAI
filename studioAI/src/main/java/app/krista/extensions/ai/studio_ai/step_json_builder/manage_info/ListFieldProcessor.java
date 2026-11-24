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
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Type;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.FieldTypeUtils.extractSimpleFieldType;

/**
 * Processor for List field operations in ManageInfo step builder.
 * Handles conversion of actions arrays to list expressions, including special handling
 * for Phone, Email, Percentage, and Date/DateTime/Time fields.
 *
 */
public class ListFieldProcessor {

    private static final Logger LOGGER = LoggerFactory.getLogger(ListFieldProcessor.class);
    private static final Gson GSON = new Gson();
    private static final Type LIST_STRING_TYPE = new TypeToken<List<String>>() {}.getType();

    /**
     * Gets the inner field type for a List field.
     * Priority: 1) LLM cache (from innerFieldType in LLM response), 2) Entity metadata (attributeValues.field.fieldType)
     *
     * @param fieldName The field name to look up
     * @param fieldValuesMap The field values map from LLM response
     * @param currentEntityFields The current entity fields metadata
     * @return The inner field type (e.g., "Text", "Number", "Phone"), or null if not found
     */
    @SuppressWarnings("unchecked")
    public String getListInnerFieldType(String fieldName, Map<String, Map<String, String>> fieldValuesMap, List<Map<String, Object>> currentEntityFields) {
        // Priority 1: Check LLM cache (from innerFieldType in LLM response)
        Map<String, String> fieldData = fieldValuesMap.get(fieldName);
        if (fieldData != null) {
            String innerType = fieldData.get("innerFieldType");
            if (innerType != null && !innerType.isEmpty()) {
                LOGGER.debug("[LIST-INNER-TYPE] Found in LLM cache for '{}': {}", fieldName, innerType);
                return extractSimpleFieldType(innerType);
            }
        }

        // Priority 2: Check entity metadata
        // EntityService stores innerFieldType directly in field map (same pattern as options, subFields)
        if (currentEntityFields != null) {
            for (Map<String, Object> field : currentEntityFields) {
                String name = (String) field.get("name");
                if (fieldName.equals(name)) {
                    // Check direct innerFieldType first (stored by EntityService)
                    Object innerFieldTypeObj = field.get("innerFieldType");
                    if (innerFieldTypeObj != null) {
                        String simpleType = extractSimpleFieldType(innerFieldTypeObj.toString());
                        LOGGER.debug("[LIST-INNER-TYPE] Found in entity metadata (direct) for '{}': {}", fieldName, simpleType);
                        return simpleType;
                    }

                    // Fallback: Check attributeValues.field.fieldType (old structure)
                    Object attrValues = field.get("attributeValues");
                    if (attrValues instanceof Map) {
                        Object innerFieldObj = ((Map<String, Object>) attrValues).get("field");
                        if (innerFieldObj instanceof Map) {
                            String innerFieldType = (String) ((Map<String, Object>) innerFieldObj).get("fieldType");
                            if (innerFieldType != null) {
                                String simpleType = extractSimpleFieldType(innerFieldType);
                                LOGGER.debug("[LIST-INNER-TYPE] Found in entity metadata (attributeValues) for '{}': {}", fieldName, simpleType);
                                return simpleType;
                            }
                        }
                    }
                    break;
                }
            }
        }

        LOGGER.warn("[LIST-INNER-TYPE] Could not determine inner type for List field '{}'", fieldName);
        return null;
    }

    /**
     * Converts a List expression containing date strings to timestamps.
     * Input: (["13-02-2026 13:01:22","14-02-2026 09:00:00","15-02-2026 12:30:00"])
     * Output: (["1770987597000","1771073997000","1771160397000"])
     *
     * @param expression The list expression with date strings
     * @param innerFieldType The inner field type (Date, DateTime, Time)
     * @param zoneId The timezone to use for date conversions
     * @return Converted expression with timestamps, or null if conversion fails
     */
    public String convertListDateExpression(String expression, String innerFieldType, ZoneId zoneId) {
        if (expression == null || expression.isEmpty()) {
            return null;
        }

        try {
            // Parse the list expression to extract individual date strings
            // Format: (["date1","date2","date3"]) or ["date1","date2","date3"]
            String trimmed = expression.trim();

            // Remove outer parentheses if present
            if (trimmed.startsWith("(") && trimmed.endsWith(")")) {
                trimmed = trimmed.substring(1, trimmed.length() - 1);
            }

            // Parse as JSON array
            List<String> dateStrings = GSON.fromJson(trimmed, LIST_STRING_TYPE);
            if (dateStrings == null || dateStrings.isEmpty()) {
                LOGGER.warn("[LIST-DATE-CONVERSION] Failed to parse list expression as JSON array: {}", expression);
                return null;
            }

            // Convert each date string to timestamp
            List<String> timestamps = new ArrayList<>();
            for (String dateStr : dateStrings) {
                Long timestamp = DateConversionUtils.convertWithZone(dateStr, zoneId);
                if (timestamp != null) {
                    timestamps.add(String.valueOf(timestamp));
                } else {
                    LOGGER.error("[LIST-DATE-CONVERSION] Failed to convert date '{}' - aborting conversion", dateStr);
                    return null; // If any conversion fails, return null to use original expression
                }
            }

            // Build the converted expression
            String timestampArray = GSON.toJson(timestamps);
            String result = "(" + timestampArray + ")";
            LOGGER.info("[LIST-DATE-CONVERSION] Converted {} date values to timestamps", timestamps.size());
            return result;

        } catch (Exception e) {
            LOGGER.error("[LIST-DATE-CONVERSION] Exception converting list expression: {}", e.getMessage(), e);
            return null;
        }
    }


    /**
     * Processes date value - converts date strings to timestamps.
     *
     * @param value The value string to process
     * @param valueObj The original value object (for logging)
     * @param innerFieldType The field type (Date/DateTime/Time)
     * @param zoneId The zone ID for conversion
     * @return Processed value string (timestamp or original)
     */
    private String processDateValue(String value, Object valueObj, String innerFieldType, ZoneId zoneId) {
        try {
            Long timestamp = DateUtils.parseToEpochMillis(value, zoneId);
            if (timestamp != null) {
                value = String.valueOf(timestamp);
                LOGGER.debug("Converted {} value '{}' to timestamp {}", innerFieldType, valueObj, value);
            } else {
                LOGGER.warn("Failed to convert {} value '{}' - using as-is", innerFieldType, value);
            }
        } catch (Exception e) {
            LOGGER.warn("Error converting {} value '{}': {} - using as-is", innerFieldType, value, e.getMessage());
        }
        return value;
    }

    /**
     * Builds JSON array for Phone list values.
     * Converts "({countryCode:1,nationalNumber:123})" to {"countryCode":1,"nationalNumber":123}.
     *
     * @param values List of phone value strings
     * @return JSON array string
     */
    private String buildPhoneJsonArray(List<String> values) {
        LOGGER.debug("Detected List of Phone - building JSON array format");
        StringBuilder jsonArray = new StringBuilder("[");
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) jsonArray.append(",");
            // Convert "({countryCode:1,nationalNumber:123})" to {"countryCode":1,"nationalNumber":123}
            String phoneValue = values.get(i)
                    .replace("({", "{")
                    .replace("})", "}")
                    .replace("countryCode:", "\"countryCode\":")
                    .replace(",nationalNumber:", ",\"nationalNumber\":");
            jsonArray.append(phoneValue);
        }
        jsonArray.append("]");
        LOGGER.debug("Built Phone JSON array: {}", jsonArray.toString());
        return jsonArray.toString();
    }

    /**
     * Builds JSON array for Email list values.
     * Creates format: ["email1@example.com","email2@example.com"].
     *
     * @param values List of email value strings
     * @return JSON array string
     */
    private String buildEmailJsonArray(List<String> values) {
        LOGGER.debug("Detected List of Email - building JSON array format");
        StringBuilder jsonArray = new StringBuilder("[");
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) jsonArray.append(",");
            jsonArray.append("\"").append(values.get(i)).append("\"");
        }
        jsonArray.append("]");
        LOGGER.debug("Built Email JSON array: {}", jsonArray.toString());
        return jsonArray.toString();
    }
}
