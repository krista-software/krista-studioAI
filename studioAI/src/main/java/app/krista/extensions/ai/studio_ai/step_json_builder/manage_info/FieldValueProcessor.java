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

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.google.gson.Gson;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.KristaFieldTypeMap.YIELD_MAP;
import static app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.ManageInfoUtils.*;

/**
 * Processor for field values in ManageInfo step building.
 * Handles List, Regular, and Complex field value processing.
 */
public class FieldValueProcessor {

    private static final Logger LOGGER = LoggerFactory.getLogger(FieldValueProcessor.class);
    private static final Gson GSON = new Gson();

    /**
     * Process List field value and add to itemSubFieldValues.
     *
     * @param itemSubFieldValues The ObjectNode to add the field value to
     * @param fieldName          The name of the field
     * @param value              The value to process
     */
    public void processListFieldValue(ObjectNode itemSubFieldValues, String fieldName, String value) {
        LOGGER.debug("Processing List field '{}' with value '{}'", fieldName, value);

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
            if (shouldFormatAsList(value, fieldName, "List")) {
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
        // Null safety checks
        if (itemSubFieldValues == null) {
            LOGGER.warn("Null itemSubFieldValues in processRegularFieldValue");
            return;
        }

        if (fieldName == null) {
            LOGGER.warn("Null fieldName in processRegularFieldValue");
            return;
        }

        LOGGER.debug("Processing regular field '{}' with value '{}' and type '{}'", fieldName, value, type);

        ObjectNode subFieldValue = itemSubFieldValues.putObject(fieldName);

        try {
            String expression = value;
            String yieldValue = YIELD_MAP.getOrDefault(type, "Text");
            String language = "RichText";

            if (shouldFormatAsList(value, fieldName, type)) {
                expression = ExpressionFormatUtils.formatListExpression(value);
                yieldValue = "?[]";
                language = "Constant";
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

        List<Map<String, Object>> subfields = parseComplexFieldValue(valueObj);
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
                String expression;
                String yieldValue;

                if (subfieldValue == null || subfieldValue.isEmpty()) {
                    expression = "\"\"";
                    yieldValue = "Text";
                } else if (needsQuotesForConstant(subfieldType)) {
                    expression = "\"" + subfieldValue + "\"";
                    yieldValue = YIELD_MAP.getOrDefault(subfieldType, "Text");
                } else {
                    expression = subfieldValue;
                    yieldValue = YIELD_MAP.getOrDefault(subfieldType, "Text");
                }

                subfieldValueNode.put("expression", expression);
                subfieldValueNode.put("yieldValue", yieldValue);
                subfieldValueNode.put("language", "Constant");
                subfieldValueNode.putArray("consumedVariables");

                LOGGER.debug("Created subfield entry: '{}' = '{}'", dotNotationFieldName, expression);

            } catch (Exception e) {
                LOGGER.error("Error processing subfield in Complex field '{}': {}. Skipping this subfield.",
                        fieldName, e.getMessage(), e);
            }
        }
    }

    /**
     * Parse complex field value from various formats.
     *
     * @param valueObj The value object to parse
     * @return List of subfield maps with name/value pairs
     */
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> parseComplexFieldValue(Object valueObj) {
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

    /**
     * Builds a Complex field (e.g., Address) with subFieldValues.
     *
     * @param fieldNode The field node to add standard field options to
     * @param jsonNode  The parent JSON node to add subFieldValues to
     * @param infoItem  The info item containing innerFieldType with subfield values
     */
    public static void buildComplexField(com.fasterxml.jackson.databind.node.ObjectNode fieldNode,
                                         com.fasterxml.jackson.databind.node.ObjectNode jsonNode,
                                         Map<String, Object> infoItem) {
        // Add standard field options
        ManageInfoUtils.buildStandardField(fieldNode);

        // Build subFieldValues for Complex fields
        com.fasterxml.jackson.databind.node.ObjectNode subFieldValuesNode = jsonNode.putObject("subFieldValues");

        // Get innerFieldType array containing subfield values
        Object innerFieldTypeObj = infoItem.get("innerFieldType");
        if (innerFieldTypeObj instanceof java.util.List) {
            java.util.List<Map<String, Object>> innerFields = (java.util.List<Map<String, Object>>) innerFieldTypeObj;
            LOGGER.debug("Processing {} subfields for Complex field", innerFields.size());

            for (Map<String, Object> innerField : innerFields) {
                String subFieldName = ManageInfoUtils.getStringValue(innerField, "name");
                String subFieldValue = ManageInfoUtils.getStringValue(innerField, "fieldValue");
                String subFieldValueType = ManageInfoUtils.getStringValue(innerField, "fieldValueType");

                if (subFieldName != null && subFieldValue != null) {
                    // ADDRESS FIX: Convert field name to camelCase (lowercase first letter)
                    // LLM returns "Street", "City", etc. but expected format is "street", "city", etc.
                    String camelCaseFieldName = ManageInfoUtils.toCamelCase(subFieldName);
                    com.fasterxml.jackson.databind.node.ObjectNode subFieldValueNode = subFieldValuesNode.putObject(camelCaseFieldName);

                    // Get the subfield type to determine if quotes are needed and correct yieldValue
                    String subFieldType = ManageInfoUtils.getStringValue(innerField, "fieldType");

                    // Determine expression and language based on fieldValueType
                    String expression;
                    String language;
                    String yieldValue;

                    if ("CONTEXT_VARIABLE".equalsIgnoreCase(subFieldValueType)) {
                        expression = "vars.inScope(\"current\").get(\"" + subFieldValue + "\")";
                        language = "Variable";
                        yieldValue = YIELD_MAP.getOrDefault(subFieldType, "Text");
                    } else {
                        language = "Constant";
                        if (ManageInfoUtils.needsQuotesForConstant(subFieldType)) {
                            expression = "\"" + subFieldValue + "\"";
                        } else {
                            expression = subFieldValue;
                        }
                        yieldValue = YIELD_MAP.getOrDefault(subFieldType, "Text");
                    }

                    subFieldValueNode.put("expression", expression);
                    subFieldValueNode.put("yieldValue", yieldValue);
                    subFieldValueNode.put("language", language);
                    subFieldValueNode.putArray("consumedVariables");
                }
            }
        } else {
            LOGGER.debug("No innerFieldType found for Complex field - creating empty subFieldValues");
        }
    }
}

