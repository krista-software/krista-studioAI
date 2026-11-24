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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static app.krista.extensions.ai.studio_ai.constants.Constants.DEFAULT_ZONE;
import static app.krista.extensions.ai.studio_ai.constants.KristaFieldTypeMap.YIELD_MAP;
import static app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.DateTimeListConverter.*;
import static app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.ManageInfoUtils.*;

/**
 * Processor for field values in ManageInfo step building.
 * Handles List, Regular, and Complex field value processing.
 */
public class FieldValueProcessor {

    private static final Logger LOGGER = LoggerFactory.getLogger(FieldValueProcessor.class);

    private ZoneId zoneId = DEFAULT_ZONE;

    /**
     * Set the timezone for date/time parsing.
     */
    public void setZoneId(ZoneId zoneId) {
        this.zoneId = zoneId != null ? zoneId : DEFAULT_ZONE;
        LOGGER.info("[DATE-CONVERSION] Timezone set to: {}", this.zoneId);
    }

    /**
     * Process List field value and add to itemSubFieldValues.
     *
     * @param itemSubFieldValues The ObjectNode to add the field value to
     * @param fieldName          The name of the field
     * @param value              The value to process
     */
    public void processListFieldValue(ObjectNode itemSubFieldValues, String fieldName, String value) {
        processListFieldValue(itemSubFieldValues, fieldName, value, null);
    }

    /**
     * Process a List field value with inner field type for date/time conversion.
     */
    public void processListFieldValue(ObjectNode itemSubFieldValues, String fieldName, String value, String innerFieldType) {
        LOGGER.debug("Processing List field '{}' with value '{}' and inner type '{}'", fieldName, value, innerFieldType);

        // Null safety checks
        if (itemSubFieldValues == null) {
            LOGGER.warn("Null itemSubFieldValues in processListFieldValue");
            return;
        }

        if (fieldName == null) {
            LOGGER.warn("Null fieldName in processListFieldValue");
            return;
        }

        ObjectNode subFieldValue = itemSubFieldValues.putObject(fieldName);

        String expression = value != null ? value : "";
        String yieldValue = "?[]";
        String language = "Constant";

        try {
            // CRITICAL FIX: Handle date/time conversion for List of Date/DateTime/Time
            if (innerFieldType != null && isDateTimeField(innerFieldType)) {
                expression = convertListOfDateTimeToExpression(value, innerFieldType);
                LOGGER.debug("List field '{}': Converted date/time values to epoch milliseconds", fieldName);
            } else if (innerFieldType != null && isDateRangeField(innerFieldType)) {
                // CRITICAL FIX: Handle date/time range conversion for List of DateRange/DateTimeRange
                expression = convertListOfDateRangeToExpression(value, innerFieldType);
                LOGGER.debug("List field '{}': Converted date/time range values to epoch milliseconds", fieldName);
            } else if (shouldFormatAsList(value, fieldName, "List")) {
                expression = ExpressionFormatUtils.formatListExpression(value);
                LOGGER.debug("List field '{}': Formatted using ExpressionFormatUtils", fieldName);
            } else if (value != null && !value.isEmpty()) {
                expression = "([\"" + value.trim() + "\"])";
                LOGGER.debug("List field '{}': Fallback - treated as single-item list", fieldName);
            } else {
                expression = "([])";
                LOGGER.debug("List field '{}': Empty value - generated empty list expression", fieldName);
            }
        } catch (Exception e) {
            LOGGER.error("Error processing List field '{}' with value '{}': {}. Using fallback.",
                    fieldName, value, e.getMessage());
            expression = value != null && !value.isEmpty() ? "([\"" + value.trim() + "\"])" : "([])";
        }

        subFieldValue.put("expression", expression);
        subFieldValue.put("yieldValue", yieldValue);
        subFieldValue.put("language", language);
        subFieldValue.putArray("consumedVariables");

        LOGGER.debug("Created List field entry: '{}' = '{}' in MultiField", fieldName, expression);
    }

    /**
     * Process List field from JSON array format.
     *
     * @param itemSubFieldValues The ObjectNode to add the field value to
     * @param fieldName          The name of the field
     * @param listValue          The list value to process
     */
    public void processListFieldFromJsonArray(ObjectNode itemSubFieldValues, String fieldName, List<?> listValue) {
        // Null safety checks
        if (itemSubFieldValues == null) {
            LOGGER.warn("Null itemSubFieldValues in processListFieldFromJsonArray");
            return;
        }

        if (fieldName == null) {
            LOGGER.warn("Null fieldName in processListFieldFromJsonArray");
            return;
        }

        if (listValue == null) {
            LOGGER.warn("Null listValue in processListFieldFromJsonArray for field '{}'", fieldName);
            listValue = new ArrayList<>();
        }

        LOGGER.debug("Processing List field '{}' from JSON array with {} items", fieldName, listValue.size());

        ObjectNode subFieldValue = itemSubFieldValues.putObject(fieldName);

        try {
            // Convert List<Object> to List<String>
            List<String> stringValues = new ArrayList<>();
            for (Object item : listValue) {
                stringValues.add(item != null ? item.toString() : "");
            }

            String expression = ExpressionFormatUtils.formatListExpressionFromValues(stringValues);

            subFieldValue.put("expression", expression);
            subFieldValue.put("yieldValue", "?[]");
            subFieldValue.put("language", "Constant");
            subFieldValue.putArray("consumedVariables");

            LOGGER.debug("Created List field entry from JSON array: '{}' = '{}'", fieldName, expression);
        } catch (Exception e) {
            LOGGER.error("Error processing List field '{}' from JSON array: {}. Using empty list.",
                    fieldName, e.getMessage());
            subFieldValue.put("expression", "([])");
            subFieldValue.put("yieldValue", "?[]");
            subFieldValue.put("language", "Constant");
            subFieldValue.putArray("consumedVariables");
        }
    }

    /**
     * Process regular field values (non-List, non-MultiField).
     *
     * @param itemSubFieldValues The ObjectNode to add the field value to
     * @param fieldName          The name of the field
     * @param value              The value to process
     * @param type               The field type
     */
    public void processRegularFieldValue(ObjectNode itemSubFieldValues, String fieldName, String value, String type) {
        processRegularFieldValue(itemSubFieldValues, fieldName, value, type, null);
    }

    /**
     * Process regular field values with fieldValueType support for CONTEXT_VARIABLE detection.
     *
     * @param itemSubFieldValues The ObjectNode to add the field value to
     * @param fieldName          The name of the field
     * @param value              The value to process
     * @param type               The field type
     * @param fieldValueType     The value type (CONTEXT_VARIABLE, Variable, CONSTANT, etc.) — can be null
     */
    public void processRegularFieldValue(ObjectNode itemSubFieldValues, String fieldName, String value, String type, String fieldValueType) {
        // Null safety checks
        if (itemSubFieldValues == null) {
            LOGGER.warn("Null itemSubFieldValues in processRegularFieldValue");
            return;
        }

        if (fieldName == null) {
            LOGGER.warn("Null fieldName in processRegularFieldValue");
            return;
        }

        LOGGER.info("[FIELD-PROCESSING] Processing regular field '{}' with value '{}', type '{}', fieldValueType '{}'", fieldName, value, type, fieldValueType);

        ObjectNode subFieldValue = itemSubFieldValues.putObject(fieldName);

        // CONTEXT_VARIABLE / Variable: build scope variable reference expression
        if (value != null && !value.isEmpty() &&
                ("CONTEXT_VARIABLE".equalsIgnoreCase(fieldValueType) || "Variable".equalsIgnoreCase(fieldValueType))) {
            String expression = ManageInfoUtils.getScopeVariable(value);
            String yieldValue = type != null ? YIELD_MAP.getOrDefault(type, "Text") : "Text";
            subFieldValue.put("expression", expression);
            subFieldValue.put("yieldValue", yieldValue);
            subFieldValue.put("language", "Variable");
            subFieldValue.putArray("consumedVariables");
            LOGGER.info("[FIELD-PROCESSING] ✓ Created CONTEXT_VARIABLE entry: '{}' = '{}' (Variable)", fieldName, expression);
            return;
        }

        try {
            String expression = value;
            String yieldValue = type != null ? YIELD_MAP.getOrDefault(type, "Text") : "Text";
            String language = "RichText";

            if (shouldFormatAsList(value, fieldName, type)) {
                expression = ExpressionFormatUtils.formatListExpression(value);
                yieldValue = "?[]";
                language = "Constant";
            } else if (isDateTimeField(type)) {
                // Convert date string to timestamp for Date/DateTime/Time fields
                LOGGER.info("[DATE-CONVERSION] Detected date/time field '{}' of type '{}' with value '{}'",
                        fieldName, type, value);
                Long timestamp = convertDateStringToTimestampInstance(value, type);
                if (timestamp != null) {
                    expression = String.valueOf(timestamp);
                    yieldValue = YIELD_MAP.getOrDefault(type, "Long");
                    language = "Constant";
                    LOGGER.info("[DATE-CONVERSION] ✓ Successfully converted '{}' → {} for field '{}'",
                            value, timestamp, fieldName);
                } else {
                    // Fallback if conversion fails
                    LOGGER.error("[DATE-CONVERSION] ✗ FAILED to convert date string '{}' to timestamp for field '{}' - using as-is",
                            value, fieldName);
                    expression = value;
                    yieldValue = YIELD_MAP.getOrDefault(type, "Text");
                    language = "Constant";
                }
            } else if ("Latitude".equalsIgnoreCase(type) || "Longitude".equalsIgnoreCase(type)) {
                // Location latitude/longitude: no quotes, RichText language
                expression = value;
                language = "RichText";
                LOGGER.debug("Latitude/Longitude field '{}': using RichText language", fieldName);
            } else {
                if (type != null && (type.equalsIgnoreCase("Text") ||
                        type.equalsIgnoreCase("Paragraph") ||
                        type.equalsIgnoreCase("RichText") ||
                        type.equalsIgnoreCase("Label"))) {
                    language = "RichText";
                } else {
                    language = "Constant";
                    if (value != null && !value.startsWith("\"") && needsQuotesForConstant(type)) {
                        expression = "\"" + value + "\"";
                    }
                }
            }

            subFieldValue.put("expression", expression);
            subFieldValue.put("yieldValue", yieldValue);
            subFieldValue.put("language", language);
            subFieldValue.putArray("consumedVariables");

            LOGGER.debug("Created regular field entry: '{}' = '{}' ({})", fieldName, expression, type);
        } catch (Exception e) {
            LOGGER.error("Error processing regular field '{}': {}. Using default values.", fieldName, e.getMessage());
            String fallbackExpression = value != null ? value : "";
            String fallbackLanguage = "RichText";

            if (type != null && !type.equalsIgnoreCase("Text") &&
                    !type.equalsIgnoreCase("Paragraph") &&
                    !type.equalsIgnoreCase("RichText") &&
                    !type.equalsIgnoreCase("Label")) {
                fallbackLanguage = "Constant";
                if (!fallbackExpression.isEmpty() && !fallbackExpression.startsWith("\"") && needsQuotesForConstant(type)) {
                    fallbackExpression = "\"" + fallbackExpression + "\"";
                }
            }

            subFieldValue.put("expression", fallbackExpression);
            subFieldValue.put("yieldValue", "Text");
            subFieldValue.put("language", fallbackLanguage);
            subFieldValue.putArray("consumedVariables");
        }
    }

    /**
     * Process Complex field values (Address, DateRange, DateTimeRange, Location).
     * Expands the complex field into dot notation format.
     *
     * @param itemSubFieldValues The ObjectNode to add the field values to
     * @param fieldName          The name of the complex field
     * @param valueObj           The value object containing subfield data
     * @param type               The complex field type
     */
    public void processComplexFieldValue(ObjectNode itemSubFieldValues, String fieldName, Object valueObj, String type) {
        LOGGER.debug("Processing Complex field '{}' of type '{}' with value: {}", fieldName, type, valueObj);

        // 1. Create parent entry with empty expression
        ObjectNode parentFieldValue = itemSubFieldValues.putObject(fieldName);
        parentFieldValue.put("expression", "");
        parentFieldValue.put("yieldValue", getComplexFieldYieldValue(type));
        parentFieldValue.put("language", "Constant");
        parentFieldValue.putArray("consumedVariables");
        LOGGER.debug("Created parent entry for Complex field '{}'", fieldName);

        // 2. Parse and create subfield entries with dot notation
        if (valueObj == null) {
            LOGGER.debug("No value provided for Complex field '{}' - only parent entry created", fieldName);
            return;
        }

        List<Map<String, Object>> subfields = ComplexFieldParser.parseComplexFieldValue(valueObj);
        if (subfields == null || subfields.isEmpty()) {
            LOGGER.debug("No subfields parsed for Complex field '{}' - only parent entry created", fieldName);
            return;
        }

        LOGGER.debug("Processing {} subfields for Complex field '{}'", subfields.size(), fieldName);

        for (Map<String, Object> subfield : subfields) {
            try {
                String subfieldName = getStringValue(subfield, "name");
                if (subfieldName == null) {
                    subfieldName = getStringValue(subfield, "type");
                }
                String subfieldValue = getStringValue(subfield, "value");

                if (subfieldName == null || subfieldName.trim().isEmpty()) {
                    LOGGER.warn("Skipping subfield with null or empty name in Complex field '{}'", fieldName);
                    continue;
                }

                String camelCaseSubfieldName = toCamelCase(subfieldName);
                String dotNotationFieldName = fieldName + "." + camelCaseSubfieldName;

                ObjectNode subfieldValueNode = itemSubFieldValues.putObject(dotNotationFieldName);

                // Get the subfield type to determine if quotes are needed
                String subfieldType = getStringValue(subfield, "fieldType");
                if (subfieldType == null || subfieldType.trim().isEmpty()) {
                    subfieldType = getStringValue(subfield, "type");
                }
                String expression;
                String yieldValue;
                String language;

                if (subfieldValue == null || subfieldValue.isEmpty()) {
                    expression = "\"\"";
                    yieldValue = "Text";
                    language = "Constant";
                } else if (isDateTimeField(subfieldType)) {
                    // Convert date string to timestamp for Date/DateTime fields
                    LOGGER.info("[DATE-CONVERSION] Detected date/time subfield '{}' of type '{}' with value '{}'",
                            dotNotationFieldName, subfieldType, subfieldValue);
                    Long timestamp = convertDateStringToTimestampInstance(subfieldValue, subfieldType);
                    if (timestamp != null) {
                        expression = String.valueOf(timestamp);
                        yieldValue = YIELD_MAP.getOrDefault(subfieldType, "Long");
                        language = "Constant";
                        LOGGER.info("[DATE-CONVERSION] ✓ Successfully converted '{}' → {} for subfield '{}'",
                                subfieldValue, timestamp, dotNotationFieldName);
                    } else {
                        // Fallback if conversion fails
                        LOGGER.error("[DATE-CONVERSION] ✗ FAILED to convert date string '{}' to timestamp for subfield '{}' - using as-is",
                                subfieldValue, dotNotationFieldName);
                        expression = subfieldValue;
                        yieldValue = YIELD_MAP.getOrDefault(subfieldType, "Text");
                        language = "Constant";
                    }
                } else if ("Location".equalsIgnoreCase(type)) {
                    // ALL Location subfields: no quotes, RichText language
                    expression = subfieldValue;
                    yieldValue = "Text";
                    language = "RichText";
                    LOGGER.debug("Location subfield '{}': using RichText language", dotNotationFieldName);
                } else if (needsQuotesForConstant(subfieldType)) {
                    expression = "\"" + subfieldValue + "\"";
                    yieldValue = subfieldType != null ? YIELD_MAP.getOrDefault(subfieldType, "Text") : "Text";
                    language = "Constant";
                } else {
                    expression = subfieldValue;
                    yieldValue = subfieldType != null ? YIELD_MAP.getOrDefault(subfieldType, "Text") : "Text";
                    language = "Constant";
                }

                subfieldValueNode.put("expression", expression);
                subfieldValueNode.put("yieldValue", yieldValue);
                subfieldValueNode.put("language", language);
                subfieldValueNode.putArray("consumedVariables");

                LOGGER.debug("Created subfield entry: '{}' = '{}'", dotNotationFieldName, expression);

            } catch (Exception e) {
                LOGGER.error("Error processing subfield in Complex field '{}': {}. Skipping this subfield.",
                        fieldName, e.getMessage(), e);
            }
        }
    }



    /**
     * Builds a Complex field (e.g., Address, DateRange, DateTimeRange) with subFieldValues.
     * Delegates to ComplexFieldSubFieldBuilder.
     *
     * @param fieldNode The field node to add standard field options to
     * @param jsonNode  The parent JSON node to add subFieldValues to
     * @param infoItem  The info item containing either innerFieldType or subFieldValues
     * @param optionsSettings Options settings containing timezone (can be null, will use system default)
     */
    public static void buildComplexField(com.fasterxml.jackson.databind.node.ObjectNode fieldNode,
                                         com.fasterxml.jackson.databind.node.ObjectNode jsonNode,
                                         Map<String, Object> infoItem,
                                         Map<String, Object> optionsSettings) {
        ComplexFieldSubFieldBuilder.buildComplexField(fieldNode, jsonNode, infoItem, optionsSettings);
    }

    /**
     * Instance method version: Convert a date string using the instance's zoneId.
     *
     * @param dateStr the date string from LLM
     * @param fieldType the field type (Date, DateTime, Time)
     * @return Unix timestamp in milliseconds, or null if conversion fails
     */
    private Long convertDateStringToTimestampInstance(String dateStr, String fieldType) {
        if (dateStr == null || dateStr.isBlank()) {
            LOGGER.warn("[DATE-CONVERSION] Empty date string provided for field type '{}'", fieldType);
            return null;
        }

        LOGGER.info("[DATE-CONVERSION] Converting date string '{}' using timezone: {}", dateStr, zoneId);

        try {
            Long timestamp = DateUtils.parseToEpochMillis(dateStr, zoneId);
            if (timestamp != null) {
                LOGGER.info("[DATE-CONVERSION] DateUtils.parseToEpochMillis('{}', {}) → {}", dateStr, zoneId, timestamp);
                return timestamp;
            } else {
                LOGGER.error("[DATE-CONVERSION] DateUtils.parseToEpochMillis returned NULL for: '{}' with timezone: {}", dateStr, zoneId);
                return null;
            }
        } catch (Exception e) {
            LOGGER.error("[DATE-CONVERSION] Exception converting date string '{}' to timestamp: {}",
                    dateStr, e.getMessage(), e);
            return null;
        }
    }

    /**
     * Converts a list of date/time strings to an array expression with epoch milliseconds.
     * Delegates to DateTimeListConverter.
     */
    private String convertListOfDateTimeToExpression(String value, String innerFieldType) {
        return DateTimeListConverter.convertListOfDateTimeToExpression(value, innerFieldType, this.zoneId);
    }

    /**
     * Converts a list of DateRange/DateTimeRange values to an array expression with epoch milliseconds.
     * Delegates to DateTimeListConverter.
     */
    private String convertListOfDateRangeToExpression(String value, String innerFieldType) {
        return DateTimeListConverter.convertListOfDateRangeToExpression(value, innerFieldType, this.zoneId);
    }
}

