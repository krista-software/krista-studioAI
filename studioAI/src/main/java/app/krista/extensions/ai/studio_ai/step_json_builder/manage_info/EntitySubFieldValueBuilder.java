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

import java.util.*;

import static app.krista.extensions.ai.studio_ai.constants.KristaFieldTypeMap.YIELD_MAP;
import static app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.ExpressionFormatUtils.*;

/**
 * Builds subFieldValues for Entity infoItems.
 * Handles expression generation for different field types within entities.
 */
public class EntitySubFieldValueBuilder {

    private static final Logger LOGGER = LoggerFactory.getLogger(EntitySubFieldValueBuilder.class);
    private static final String DEFAULT_LIST_EXPRESSION = "([\"a\",\"b\",\"c\"])";
    private static final String DEFAULT_PHONE_EXPRESSION = "({countryCode:0,nationalNumber:0})";
    private static final String DEFAULT_EMPTY_LIST_EXPRESSION = "([])";

    /**
     * Builds subFieldValues for entity infoItem.
     * For Add operations: includes all entity fields (with or without values)
     * For Update operations: includes only fields that are being updated
     */
    @SuppressWarnings("unchecked")
    public void buildSubFieldValues(ObjectNode jsonNode, Map<String, Object> infoItem,
                                    Map<String, Object> entityMetadata, String operationType) {
        ObjectNode subFieldValues = jsonNode.putObject("subFieldValues");

        if ("Delete".equals(operationType)) {
            return;
        }

        List<Map<String, Object>> entityFields = (List<Map<String, Object>>) entityMetadata.get("fields");
        if (entityFields == null || entityFields.isEmpty()) {
            LOGGER.warn("No fields found in entity metadata");
            return;
        }

        Map<String, Map<String, String>> fieldValuesMap = extractFieldValuesFromLLM(infoItem);
        fieldValuesMap = normalizeFieldNames(fieldValuesMap, entityFields);

        boolean isUpdateOperation = "Update".equals(operationType);

        for (Map<String, Object> entityField : entityFields) {
            String fieldName = (String) entityField.get("name");
            String fieldType = (String) entityField.get("fieldType");

            if (fieldName == null || fieldType == null) continue;

            Map<String, String> fieldValueData = fieldValuesMap.get(fieldName);

            if (isUpdateOperation && fieldValueData == null) {
                LOGGER.debug("Skipping field '{}' for Update - not in innerFieldType", fieldName);
                continue;
            }

            @SuppressWarnings("unchecked")
            List<String> fieldOptions = (List<String>) entityField.get("options");

            ObjectNode subFieldValue = subFieldValues.putObject(fieldName);
            buildSingleSubFieldValue(subFieldValue, fieldType, fieldValueData, fieldOptions);
        }
    }

    private void buildSingleSubFieldValue(ObjectNode subFieldValue, String fieldType,
                                          Map<String, String> fieldValueData, List<String> fieldOptions) {
        String expression;
        String language;
        String yieldValue = YIELD_MAP.getOrDefault(fieldType, "Text");

        if (fieldValueData != null) {
            String value = fieldValueData.get("fieldValue");
            String valueType = fieldValueData.get("fieldValueType");
            String llmFieldType = fieldValueData.get("fieldType");

            if (value != null && !value.isEmpty()) {
                if ("CONTEXT_VARIABLE".equalsIgnoreCase(valueType)) {
                    expression = "vars.inScope(\"current\").get(\"" + value + "\")";
                    language = "Variable";
                } else if ("Phone".equalsIgnoreCase(fieldType)) {
                    expression = formatPhoneExpression(value);
                    language = "Constant";
                } else if ("PickOne".equalsIgnoreCase(fieldType)) {
                    expression = formatPickOneExpression(value, fieldOptions);
                    language = "Constant";
                } else if ("PickList".equalsIgnoreCase(fieldType) || "Checkboxes".equalsIgnoreCase(fieldType)) {
                    expression = formatPickListExpression(value, fieldOptions);
                    language = "Constant";
                } else if ("List".equalsIgnoreCase(llmFieldType) || isListFieldType(fieldType)) {
                    expression = formatListExpression(value);
                    language = "Constant";
                } else if ("Text".equalsIgnoreCase(fieldType) || "Paragraph".equalsIgnoreCase(fieldType) ||
                        "RichText".equalsIgnoreCase(fieldType)) {
                    expression = value;
                    language = "RichText";
                } else {
                    expression = value;
                    language = "Constant";
                }
            } else {
                if ("List".equalsIgnoreCase(llmFieldType)) {
                    expression = DEFAULT_LIST_EXPRESSION;
                } else {
                    expression = getDefaultExpression(fieldType, fieldOptions);
                }
                language = "Constant";
            }
        } else {
            expression = isListFieldType(fieldType) ? DEFAULT_LIST_EXPRESSION : getDefaultExpression(fieldType, fieldOptions);
            language = "Constant";
        }

        subFieldValue.put("expression", expression);
        subFieldValue.put("yieldValue", yieldValue);
        subFieldValue.put("language", language);
        subFieldValue.putArray("consumedVariables");
    }

    private Map<String, Map<String, String>> normalizeFieldNames(Map<String, Map<String, String>> fieldValuesMap,
                                                                  List<Map<String, Object>> entityFields) {
        try {
            Map<String, String> canonicalMap = new HashMap<>();
            for (Map<String, Object> ef : entityFields) {
                String n = (String) ef.get("name");
                if (n != null) canonicalMap.put(n.toLowerCase(), n);
            }
            Map<String, Map<String, String>> normalized = new LinkedHashMap<>();
            for (Map.Entry<String, Map<String, String>> e : fieldValuesMap.entrySet()) {
                String key = e.getKey();
                String canonical = key != null ? canonicalMap.getOrDefault(key.toLowerCase(), key) : key;
                if (!normalized.containsKey(canonical)) {
                    normalized.put(canonical, e.getValue());
                }
            }
            return normalized;
        } catch (Exception e) {
            LOGGER.warn("Field name normalization failed: {}", e.getMessage());
            return fieldValuesMap;
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Map<String, String>> extractFieldValuesFromLLM(Map<String, Object> infoItem) {
        Map<String, Map<String, String>> fieldValuesMap = new HashMap<>();
        try {
            Object innerFieldTypeObj = infoItem.get("innerFieldType");
            if (innerFieldTypeObj instanceof List) {
                List<Map<String, Object>> innerFields = (List<Map<String, Object>>) innerFieldTypeObj;
                for (Map<String, Object> field : innerFields) {
                    String name = (String) field.get("name");
                    String fieldValue = (String) field.get("fieldValue");
                    String fieldValueType = (String) field.get("fieldValueType");
                    String fieldType = (String) field.get("fieldType");
                    Object innerFieldTypeValue = field.get("innerFieldType");

                    if (name != null) {
                        Map<String, String> valueData = new HashMap<>();
                        valueData.put("fieldValue", fieldValue);
                        valueData.put("fieldValueType", fieldValueType != null ? fieldValueType : "CONSTANT");
                        valueData.put("fieldType", fieldType);
                        // Store innerFieldType for List fields
                        if (innerFieldTypeValue != null) {
                            valueData.put("innerFieldType", innerFieldTypeValue.toString());
                        }
                        fieldValuesMap.put(name, valueData);
                    }
                }
            }
        } catch (Exception e) {
            LOGGER.warn("Error extracting field values: {}", e.getMessage());
        }
        return fieldValuesMap;
    }

    private String getDefaultExpression(String fieldType, List<String> options) {
        if ("Phone".equalsIgnoreCase(fieldType)) return DEFAULT_PHONE_EXPRESSION;
        if ("PickOne".equalsIgnoreCase(fieldType)) {
            return (options != null && !options.isEmpty()) ? "\"" + escapeQuotes(options.get(0)) + "\"" : "\"\"";
        }
        if ("PickList".equalsIgnoreCase(fieldType) || "Checkboxes".equalsIgnoreCase(fieldType)) {
            return (options != null && !options.isEmpty()) ? "([\"" + escapeQuotes(options.get(0)) + "\"])" : DEFAULT_EMPTY_LIST_EXPRESSION;
        }
        return "";
    }

    private boolean isListFieldType(String fieldType) {
        if (fieldType == null) return false;
        return fieldType.equalsIgnoreCase("List") || fieldType.endsWith("[]") || fieldType.contains("List<");
    }
}
