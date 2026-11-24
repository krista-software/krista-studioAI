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
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.ZoneId;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.Constants.DEFAULT_ZONE;
import static app.krista.extensions.ai.studio_ai.constants.KristaFieldTypeMap.YIELD_MAP;
import static app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.DateTimeListConverter.isDateTimeField;

/**
 * Builder for Complex field subFieldValues (Address, DateRange, DateTimeRange, Location).
 * Handles both CREATE and UPDATE operations.
 */
public class ComplexFieldSubFieldBuilder {

    private static final Logger LOGGER = LoggerFactory.getLogger(ComplexFieldSubFieldBuilder.class);

    private ComplexFieldSubFieldBuilder() {
        // Utility class - prevent instantiation
    }

    /**
     * Builds a Complex field (e.g., Address, DateRange, DateTimeRange) with subFieldValues.
     * Handles three scenarios:
     * 1. UPDATE operations: Uses subFieldValues map directly from LLM response
     * 2. CREATE operations with innerFieldType: Uses innerFieldType array with subfield values
     * 3. CREATE operations with fieldValue: Parses fieldValue JSON string for DateRange/DateTimeRange
     *
     * @param fieldNode The field node to add standard field options to
     * @param jsonNode  The parent JSON node to add subFieldValues to
     * @param infoItem  The info item containing either innerFieldType, subFieldValues, or fieldValue
     * @param optionsSettings Options settings containing timezone (can be null, will use system default)
     */
    @SuppressWarnings("unchecked")
    public static void buildComplexField(ObjectNode fieldNode,
                                         ObjectNode jsonNode,
                                         Map<String, Object> infoItem,
                                         Map<String, Object> optionsSettings) {
        // Add standard field options (pass infoItem and fieldType so attributes are extracted)
        String fieldType = ManageInfoUtils.getStringValue(infoItem, "fieldType");
        ManageInfoUtils.buildStandardField(fieldNode, infoItem, fieldType);

        // Build subFieldValues for Complex fields
        ObjectNode subFieldValuesNode = jsonNode.putObject("subFieldValues");

        // SCENARIO 1: Check if LLM returned subFieldValues directly (UPDATE operations)
        Object subFieldValuesObj = infoItem.get("subFieldValues");
        if (subFieldValuesObj instanceof Map) {
            buildFromLLMSubFieldValues(subFieldValuesNode, (Map<String, Object>) subFieldValuesObj, optionsSettings);
            return;
        }

        // SCENARIO 2: Get innerFieldType array containing subfield values (CREATE operations)
        Object innerFieldTypeObj = infoItem.get("innerFieldType");
        if (innerFieldTypeObj instanceof java.util.List) {
            buildFromInnerFieldType(subFieldValuesNode, (java.util.List<Map<String, Object>>) innerFieldTypeObj, infoItem, optionsSettings);
            return;
        }

        // SCENARIO 3: Parse fieldValue JSON string for DateRange/DateTimeRange (CREATE operations)
        String fieldValue = ManageInfoUtils.getStringValue(infoItem, "fieldValue");
        if (isDateRangeField(fieldType) && fieldValue != null && !fieldValue.trim().isEmpty()) {
            buildFromFieldValueJson(subFieldValuesNode, fieldValue, fieldType, optionsSettings);
            return;
        }

        LOGGER.debug("No innerFieldType, subFieldValues, or fieldValue found for Complex field - creating empty subFieldValues");
    }

    /**
     * Build subFieldValues from LLM response (UPDATE operations).
     */
    @SuppressWarnings("unchecked")
    private static void buildFromLLMSubFieldValues(ObjectNode subFieldValuesNode,
                                                   Map<String, Object> subFieldValuesMap,
                                                   Map<String, Object> optionsSettings) {
        LOGGER.info("[COMPLEX-UPDATE] Processing subFieldValues from LLM response for UPDATE operation");

        for (Map.Entry<String, Object> entry : subFieldValuesMap.entrySet()) {
            String subFieldName = entry.getKey();
            Object subFieldValueObj = entry.getValue();

            if (subFieldValueObj instanceof Map) {
                Map<String, Object> subFieldValue = (Map<String, Object>) subFieldValueObj;
                String expression = ManageInfoUtils.getStringValue(subFieldValue, "expression");
                String yieldValue = ManageInfoUtils.getStringValue(subFieldValue, "yieldValue");
                String language = ManageInfoUtils.getStringValue(subFieldValue, "language");

                if (expression != null) {
                    // Convert field name to camelCase
                    String camelCaseFieldName = ManageInfoUtils.toCamelCase(subFieldName);
                    ObjectNode subFieldValueNode = subFieldValuesNode.putObject(camelCaseFieldName);

                    // DATE CONVERSION: For DateTime/Date fields, convert date string to timestamp
                    // LLM returns expressions like "05-05-2026 00:00:00" with yieldValue "DateTime"
                    if ("DateTime".equalsIgnoreCase(yieldValue) || "Date".equalsIgnoreCase(yieldValue)) {
                        LOGGER.info("[DATE-CONVERSION] Converting {} subfield '{}' value: '{}'", yieldValue, camelCaseFieldName, expression);
                        Long timestamp = convertDateStringToTimestamp(expression, yieldValue, optionsSettings);
                        if (timestamp != null) {
                            expression = String.valueOf(timestamp);
                            yieldValue = "Long";  // Timestamps are Long type
                            LOGGER.info("[DATE-CONVERSION] ✓ Converted '{}' → {} (yieldValue: {})", subFieldValue.get("expression"), expression, yieldValue);
                        } else {
                            LOGGER.error("[DATE-CONVERSION] ✗ FAILED to convert '{}' - using as-is", expression);
                        }
                    }

                    subFieldValueNode.put("expression", expression);
                    subFieldValueNode.put("yieldValue", yieldValue != null ? yieldValue : "Text");
                    subFieldValueNode.put("language", language != null ? language : "Constant");
                    subFieldValueNode.putArray("consumedVariables");

                    LOGGER.debug("[COMPLEX-UPDATE] Added subfield '{}': expression='{}', yieldValue='{}', language='{}'",
                            camelCaseFieldName, expression, yieldValue, language);
                }
            }
        }
        LOGGER.info("[COMPLEX-UPDATE] ✓ Processed {} subfields from LLM subFieldValues", subFieldValuesMap.size());
    }

    /**
     * Build subFieldValues from innerFieldType array (CREATE operations).
     */
    private static void buildFromInnerFieldType(ObjectNode subFieldValuesNode,
                                                java.util.List<Map<String, Object>> innerFields,
                                                Map<String, Object> infoItem,
                                                Map<String, Object> optionsSettings) {
        LOGGER.debug("Processing {} subfields for Complex field from innerFieldType", innerFields.size());

        // Get the parent field type to determine language for subfields
        String parentFieldType = ManageInfoUtils.getStringValue(infoItem, "fieldType");
        LOGGER.debug("Parent field type: {}", parentFieldType);

        for (Map<String, Object> innerField : innerFields) {
            String subFieldName = ManageInfoUtils.getStringValue(innerField, "name");
            String subFieldValue = ManageInfoUtils.getStringValue(innerField, "fieldValue");
            String subFieldValueType = ManageInfoUtils.getStringValue(innerField, "fieldValueType");

            if (subFieldName != null && subFieldValue != null) {
                // ADDRESS FIX: Convert field name to camelCase (lowercase first letter)
                // LLM returns "Street", "City", etc. but expected format is "street", "city", etc.
                String camelCaseFieldName = ManageInfoUtils.toCamelCase(subFieldName);
                ObjectNode subFieldValueNode = subFieldValuesNode.putObject(camelCaseFieldName);

                // Get the subfield type to determine if quotes are needed and correct yieldValue
                String subFieldType = ManageInfoUtils.getStringValue(innerField, "fieldType");

                // Determine expression and language based on fieldValueType
                String expression;
                String language;
                String yieldValue;



                if ("CONTEXT_VARIABLE".equalsIgnoreCase(subFieldValueType)) {
                    expression = ManageInfoUtils.getScopeVariable(subFieldValue);
                    language = "Variable";
                    yieldValue = subFieldType != null ? YIELD_MAP.getOrDefault(subFieldType, "Text") : "Text";
                } else {
                    // DATE CONVERSION: For Date/DateTime/Time fields, convert to timestamp
                    if (isDateTimeField(subFieldType)) {
                        LOGGER.info("[DATE-CONVERSION] Converting {} subfield '{}' value: '{}'", subFieldType, camelCaseFieldName, subFieldValue);
                        Long timestamp = convertDateStringToTimestamp(subFieldValue, subFieldType, optionsSettings);
                        if (timestamp != null) {
                            expression = String.valueOf(timestamp);
                            language = "Constant";
                            LOGGER.info("[DATE-CONVERSION] ✓ Converted '{}' → {}", subFieldValue, expression);
                        } else {
                            LOGGER.error("[DATE-CONVERSION] ✗ FAILED to convert '{}' - using as-is", subFieldValue);
                            expression = subFieldValue;
                            language = "Constant";
                        }
                    } else if (parentFieldType != null && parentFieldType.toLowerCase().contains("location")) {
                        // ALL Location subfields: no quotes, RichText language
                        expression = subFieldValue;
                        language = "RichText";
                        LOGGER.debug("Location subfield '{}': using RichText language", camelCaseFieldName);
                    } else if (ManageInfoUtils.needsQuotesForConstant(subFieldType)) {
                        expression = "\"" + subFieldValue + "\"";
                        language = "Constant";
                    } else {
                        expression = subFieldValue;
                        language = "Constant";
                    }
                    yieldValue = subFieldType != null ? YIELD_MAP.getOrDefault(subFieldType, "Text") : "Text";
                }

                subFieldValueNode.put("expression", expression);
                subFieldValueNode.put("yieldValue", yieldValue);
                subFieldValueNode.put("language", language);
                subFieldValueNode.putArray("consumedVariables");
            }
        }
    }

    /**
     * Build subFieldValues from fieldValue JSON string for DateRange/DateTimeRange (SCENARIO 3).
     * Parses JSON like {"from":"15-02-2026 09:00:00","to":"16-02-2026 17:00:00"}
     * and creates subFieldValues entries for "from" and "to" with epoch millisecond timestamps.
     *
     * <p><b>Refactored:</b> Uses DateRangeParser utility to eliminate code duplication.</p>
     *
     * @param subFieldValuesNode The node to add subfield values to
     * @param fieldValue The JSON string containing from/to values
     * @param fieldType The field type (DateRange or DateTimeRange)
     * @param optionsSettings Options settings containing timezone (can be null, will use system default)
     */
    private static void buildFromFieldValueJson(ObjectNode subFieldValuesNode,
                                                String fieldValue,
                                                String fieldType,
                                                Map<String, Object> optionsSettings) {
        LOGGER.info("[COMPLEX-FIELD-VALUE] Parsing fieldValue JSON for {}: {}", fieldType, fieldValue);

        // Use DateRangeParser to parse and convert (eliminates duplication)
        DateRangeParser.DateRangeResult result = DateRangeParser.parseAndConvertToTimestamps(fieldValue, optionsSettings);

        // Create "from" subfield entry
        if (result.hasFromValue() && result.getFromTimestamp() != null) {
            ObjectNode fromNode = subFieldValuesNode.putObject("from");
            fromNode.put("expression", String.valueOf(result.getFromTimestamp()));
            fromNode.put("yieldValue", "Long");
            fromNode.put("language", "Constant");
            fromNode.putArray("consumedVariables");
            LOGGER.info("[COMPLEX-FIELD-VALUE] ✓ Created 'from' subfield: {}", result.getFromTimestamp());
        } else if (result.hasFromValue()) {
            LOGGER.error("[COMPLEX-FIELD-VALUE] ✗ FAILED to convert 'from' value: {}", result.getFromValue());
        }

        // Create "to" subfield entry
        if (result.hasToValue() && result.getToTimestamp() != null) {
            ObjectNode toNode = subFieldValuesNode.putObject("to");
            toNode.put("expression", String.valueOf(result.getToTimestamp()));
            toNode.put("yieldValue", "Long");
            toNode.put("language", "Constant");
            toNode.putArray("consumedVariables");
            LOGGER.info("[COMPLEX-FIELD-VALUE] ✓ Created 'to' subfield: {}", result.getToTimestamp());
        } else if (result.hasToValue()) {
            LOGGER.error("[COMPLEX-FIELD-VALUE] ✗ FAILED to convert 'to' value: {}", result.getToValue());
        }

        LOGGER.info("[COMPLEX-FIELD-VALUE] ✓ Successfully built subFieldValues from fieldValue JSON");
    }

    /**
     * Check if a field type is a date range field (DateRange or DateTimeRange).
     *
     * @param fieldType The field type to check
     * @return true if the field type is DateRange or DateTimeRange
     */
    private static boolean isDateRangeField(String fieldType) {
        if (fieldType == null) {
            return false;
        }
        return "DateRange".equalsIgnoreCase(fieldType) || "DateTimeRange".equalsIgnoreCase(fieldType);
    }

    /**
     * Convert a date string using timezone from optionsSettings.
     *
     * @param dateStr the date string from LLM
     * @param fieldType the field type (Date, DateTime, Time)
     * @param optionsSettings Options settings containing timezone (can be null, will use system default)
     * @return Unix timestamp in milliseconds, or null if conversion fails
     */
    private static Long convertDateStringToTimestamp(String dateStr, String fieldType, Map<String, Object> optionsSettings) {
        if (dateStr == null || dateStr.isBlank()) {
            LOGGER.warn("[DATE-CONVERSION] Empty date string provided for field type '{}'", fieldType);
            return null;
        }

        // Extract timezone from optionsSettings
        String zone = optionsSettings != null ? (String) optionsSettings.get("KristaTimeZone") : null;
        ZoneId zoneId = zone == null ? DEFAULT_ZONE : ZoneId.of(zone);

        LOGGER.info("[DATE-CONVERSION] Converting date string '{}' using timezone: {}", dateStr, zoneId);

        try {
            Long timestamp = DateUtils.parseToEpochMillis(dateStr, zoneId);
            if (timestamp != null) {
                LOGGER.info("[DATE-CONVERSION] DateUtils.parseToEpochMillis('{}', {}) → {}",
                        dateStr, zoneId, timestamp);
                return timestamp;
            } else {
                LOGGER.error("[DATE-CONVERSION] DateUtils.parseToEpochMillis returned NULL for: '{}' with timezone: {}",
                        dateStr, zoneId);
                return null;
            }
        } catch (Exception e) {
            LOGGER.error("[DATE-CONVERSION] Exception converting date string '{}' to timestamp: {}",
                    dateStr, e.getMessage(), e);
            return null;
        }
    }
}
