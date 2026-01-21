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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.KristaFieldTypeMap.YIELD_MAP;
import static app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.ManageInfoUtils.*;
import static app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.ExpressionFormatUtils.*;

/**
 * Processes subfield values for MultiField structures.
 * Handles Entity, nested MultiField, List, PickList, and simple field value processing.
 */
public class MultiFieldSubFieldValueProcessor {

    private static final Logger LOGGER = LoggerFactory.getLogger(MultiFieldSubFieldValueProcessor.class);

    private MultiFieldSubFieldValueProcessor() {
        // Utility class - prevent instantiation
    }

    /**
     * Processes Entity subfield values recursively.
     */
    @SuppressWarnings("unchecked")
    public static void processEntitySubFieldValues(ObjectNode subFieldValuesNode, Map<String, Object> fieldDef,
                                                    String fieldPath, int depth,
                                                    SubFieldValueCallback callback) {
        Object nestedInnerFieldTypeObj = fieldDef.get("innerFieldType");
        if (nestedInnerFieldTypeObj instanceof List) {
            List<Map<String, Object>> entityFields = (List<Map<String, Object>>) nestedInnerFieldTypeObj;
            LOGGER.debug("Processing Entity '{}' with {} subfields", fieldPath, entityFields.size());

            for (Map<String, Object> entityFieldDef : entityFields) {
                callback.buildMultiFieldSubFieldValues(subFieldValuesNode, entityFieldDef, fieldPath, depth + 1);
            }
        }
    }

    /**
     * Processes nested MultiField subfield values recursively.
     */
    @SuppressWarnings("unchecked")
    public static void processNestedMultiFieldSubFieldValues(ObjectNode subFieldValuesNode, Map<String, Object> fieldDef,
                                                              String fieldPath, int depth,
                                                              SubFieldValueCallback callback) {
        Object nestedInnerFieldTypeObj = fieldDef.get("innerFieldType");
        if (nestedInnerFieldTypeObj instanceof List) {
            List<Map<String, Object>> nestedFields = (List<Map<String, Object>>) nestedInnerFieldTypeObj;
            LOGGER.debug("Recursing into nested MultiField '{}' with {} subfields", fieldPath, nestedFields.size());

            for (Map<String, Object> nestedFieldDef : nestedFields) {
                callback.buildMultiFieldSubFieldValues(subFieldValuesNode, nestedFieldDef, fieldPath, depth + 1);
            }
        }
    }

    /**
     * Processes List subfield values.
     */
    @SuppressWarnings("unchecked")
    public static void processListSubFieldValues(ObjectNode subFieldValuesNode, Map<String, Object> fieldDef,
                                                  String fieldPath, Object fieldValueObj) {
        Object actionsObj = fieldDef.get("actions");
        if (actionsObj != null) {
            LOGGER.debug("Processing List field '{}' with actions", fieldPath);

            List<String> values = new ArrayList<>();
            if (actionsObj instanceof List) {
                List<Map<String, Object>> actionsList = (List<Map<String, Object>>) actionsObj;
                for (Map<String, Object> action : actionsList) {
                    Object valueObj = action.get("value");
                    if (valueObj != null) {
                        values.add(valueObj.toString());
                    }
                }
            }

            if (!values.isEmpty()) {
                String listExpression = formatListExpressionFromValues(values);

                ObjectNode fieldValueNode = subFieldValuesNode.putObject(fieldPath);
                fieldValueNode.put("expression", listExpression);
                fieldValueNode.put("yieldValue", "?[]");
                fieldValueNode.put("language", "Constant");
                fieldValueNode.putArray("consumedVariables");

                LOGGER.debug("Added subFieldValue for List '{}': {}", fieldPath, listExpression);
            }
        } else if (fieldValueObj != null) {
            LOGGER.debug("Processing List field '{}' with fieldValue", fieldPath);

            ObjectNode fieldValueNode = subFieldValuesNode.putObject(fieldPath);
            String listExpression = formatListExpression(fieldValueObj);
            fieldValueNode.put("expression", listExpression);
            fieldValueNode.put("yieldValue", "?[]");
            fieldValueNode.put("language", "Constant");
            fieldValueNode.putArray("consumedVariables");

            LOGGER.debug("Added subFieldValue for List '{}': {}", fieldPath, listExpression);
        } else {
            LOGGER.debug("Skipping List field '{}' - no actions or fieldValue", fieldPath);
        }
    }

    /**
     * Processes complex field (Address, Location, DateRange, DateTimeRange) subfield values.
     * Creates parent entry with empty expression and dot-notation subfield entries.
     */
    @SuppressWarnings("unchecked")
    public static void processComplexFieldSubFieldValues(ObjectNode subFieldValuesNode, Map<String, Object> fieldDef,
                                                          String fieldPath, int depth,
                                                          SubFieldValueCallback callback) {
        String fieldType = getStringValue(fieldDef, "fieldType");
        LOGGER.debug("Processing Complex field '{}' of type '{}'", fieldPath, fieldType);

        // 1. Create parent entry with empty expression
        ObjectNode parentFieldValue = subFieldValuesNode.putObject(fieldPath);
        parentFieldValue.put("expression", "");
        parentFieldValue.put("yieldValue", getComplexFieldYieldValue(fieldType));
        parentFieldValue.put("language", "Constant");
        parentFieldValue.putArray("consumedVariables");
        LOGGER.debug("Created parent entry for Complex field '{}'", fieldPath);

        // 2. Process subfields from innerFieldType
        Object innerFieldTypeObj = fieldDef.get("innerFieldType");
        if (innerFieldTypeObj instanceof List) {
            List<Map<String, Object>> subfields = (List<Map<String, Object>>) innerFieldTypeObj;
            LOGGER.debug("Processing {} subfields for Complex field '{}'", subfields.size(), fieldPath);

            for (Map<String, Object> subfieldDef : subfields) {
                callback.buildMultiFieldSubFieldValues(subFieldValuesNode, subfieldDef, fieldPath, depth + 1);
            }
        } else {
            LOGGER.debug("No innerFieldType found for Complex field '{}' - only parent entry created", fieldPath);
        }
    }

    /**
     * Processes PickList/Checkboxes subfield values.
     */
    public static void processPickListSubFieldValues(ObjectNode subFieldValuesNode, String fieldPath, Object fieldValueObj) {
        LOGGER.debug("Processing PickList/Checkboxes field '{}' with value '{}'", fieldPath, fieldValueObj);

        ObjectNode fieldValueNode = subFieldValuesNode.putObject(fieldPath);
        String rawValue = fieldValueObj.toString();
        String expression = formatPickListExpression(rawValue);

        fieldValueNode.put("expression", expression);
        fieldValueNode.put("yieldValue", "Text[]");
        fieldValueNode.put("language", "Constant");
        fieldValueNode.putArray("consumedVariables");

        LOGGER.debug("Added subFieldValue for PickList/Checkboxes '{}': {}", fieldPath, expression);
    }

    /**
     * Processes simple field subfield values.
     */
    public static void processSimpleSubFieldValues(ObjectNode subFieldValuesNode, String fieldPath, String fieldType,
                                                    Object fieldValueObj, String fieldValueType) {
        if (fieldValueType == null) {
            fieldValueType = "CONSTANT";
            LOGGER.debug("fieldValueType is null for '{}', defaulting to CONSTANT", fieldPath);
        }

        LOGGER.debug("Adding subFieldValue for '{}' with value '{}'", fieldPath, fieldValueObj);

        ObjectNode fieldValueNode = subFieldValuesNode.putObject(fieldPath);

        String expression;
        String language;

        if ("context_variable".equalsIgnoreCase(fieldValueType)) {
            expression = getScopeVariable(fieldValueObj.toString());
            language = "Variable";
        } else {
            String rawValue = fieldValueObj.toString();

            if ("Text".equalsIgnoreCase(fieldType) || "Paragraph".equalsIgnoreCase(fieldType) ||
                    "RichText".equalsIgnoreCase(fieldType) || "Label".equalsIgnoreCase(fieldType)) {
                language = "RichText";
                expression = rawValue;
            } else {
                language = "Constant";
                if (needsQuotesForConstant(fieldType)) {
                    expression = "\"" + rawValue + "\"";
                } else {
                    expression = rawValue;
                }
            }
        }

        fieldValueNode.put("expression", expression);
        fieldValueNode.put("yieldValue", YIELD_MAP.getOrDefault(fieldType, "Text"));
        fieldValueNode.put("language", language);
        fieldValueNode.putArray("consumedVariables");

        LOGGER.debug("Added subFieldValue: {} = {}", fieldPath, fieldValueNode.get("expression"));
    }

    /**
     * Callback interface for recursive subfield value building.
     */
    public interface SubFieldValueCallback {
        void buildMultiFieldSubFieldValues(ObjectNode subFieldValuesNode, Map<String, Object> fieldDef,
                                           String parentPath, int depth);
    }
}

