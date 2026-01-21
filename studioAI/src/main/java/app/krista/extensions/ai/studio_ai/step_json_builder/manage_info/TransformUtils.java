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

import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.ManageInfoUtils.getStringValue;
import static app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.ManageInfoUtils.findContextVariable;

/**
 * Utility class for transforming infoItems between different structures.
 * Handles transformation of simple field updates to MultiField updates.
 */
public class TransformUtils {

    private static final Logger LOGGER = LoggerFactory.getLogger(TransformUtils.class);

    private TransformUtils() {
        // Utility class - prevent instantiation
    }

    /**
     * Transforms a simple field update into a MultiField update structure.
     * This handles the case where the LLM returns an update for a subfield (e.g., "personDetails.age")
     * but treats it as a simple field update instead of a MultiField update.
     * <p>
     * Supports both simple and nested updates:
     * - Simple: "personDetails.age" -> Update age in personDetails MultiField
     * - Nested: "Multi field1.MultiField1.Text1" -> Update Text1 in nested MultiField1 within Multi field1
     *
     * @param infoItem         The original infoItem from the LLM
     * @param contextVariables The context variables to find the parent MultiField structure
     * @return A transformed infoItem with MultiField structure
     */
    public static Map<String, Object> transformToMultiFieldUpdate(Map<String, Object> infoItem, List<AIContextVariable> contextVariables) {
        // Null safety checks
        if (infoItem == null) {
            LOGGER.warn("Null infoItem in transformToMultiFieldUpdate");
            return new HashMap<>();
        }

        if (contextVariables == null) {
            LOGGER.warn("Null contextVariables in transformToMultiFieldUpdate, returning original infoItem");
            return infoItem;
        }

        String variableName = getStringValue(infoItem, "variableName");
        String fieldType = getStringValue(infoItem, "fieldType");
        String fieldValue = getStringValue(infoItem, "fieldValue");
        String fieldValueType = getStringValue(infoItem, "fieldValueType");

        // Check if variableName is null or empty
        if (variableName == null || variableName.trim().isEmpty()) {
            LOGGER.warn("Null or empty variableName in transformToMultiFieldUpdate");
            return infoItem;
        }

        // Parse the variableName to extract parent and subfield path
        String[] parts = variableName.split("\\.", 2);
        if (parts.length != 2) {
            LOGGER.warn("Cannot transform - variableName '{}' does not contain a dot", variableName);
            return infoItem;
        }

        String parentFieldName = parts[0];
        String subFieldPath = parts[1];

        LOGGER.info("Transforming simple field update to MultiField update: parent='{}', subfieldPath='{}', type='{}', value='{}'",
                parentFieldName, subFieldPath, fieldType, fieldValue);

        AIContextVariable parentVar = findContextVariable(contextVariables, parentFieldName);

        Map<String, Object> transformedItem = new HashMap<>();
        transformedItem.put("infoType", "Field");
        transformedItem.put("operationType", "Update");
        transformedItem.put("fieldName", parentFieldName);
        transformedItem.put("fieldType", "MultiField");
        transformedItem.put("variableName", parentFieldName);

        List<Map<String, Object>> innerFields = new ArrayList<>();

        if (parentVar != null && parentVar.getSubAIContextVariables() != null) {
            LOGGER.info("Found parent MultiField '{}' in context with {} subfields",
                    parentFieldName, parentVar.getSubAIContextVariables().size());

            for (AIContextVariable subVar : parentVar.getSubAIContextVariables()) {
                Map<String, Object> subField = buildSubFieldWithValue(subVar, subFieldPath, fieldType, fieldValue, fieldValueType);
                innerFields.add(subField);
            }
        } else {
            LOGGER.warn("Parent MultiField '{}' not found in context variables - creating minimal structure", parentFieldName);

            if (subFieldPath.contains(".")) {
                Map<String, Object> nestedField = buildNestedFieldStructure(subFieldPath, fieldType, fieldValue, fieldValueType);
                innerFields.add(nestedField);
            } else {
                Map<String, Object> subField = new HashMap<>();
                subField.put("name", subFieldPath);
                subField.put("fieldType", fieldType);
                subField.put("fieldValue", fieldValue);
                subField.put("fieldValueType", fieldValueType != null ? fieldValueType : "CONSTANT");
                innerFields.add(subField);
            }
        }

        transformedItem.put("innerFieldType", innerFields);

        LOGGER.info("Transformed infoItem: {}", transformedItem);
        return transformedItem;
    }

    /**
     * Builds a subfield structure, handling both simple and nested field updates.
     */
    private static Map<String, Object> buildSubFieldWithValue(AIContextVariable subVar, String subFieldPath,
                                                               String targetFieldType, String fieldValue, String fieldValueType) {
        Map<String, Object> subField = new HashMap<>();
        subField.put("name", subVar.getName());
        subField.put("fieldType", subVar.getFieldType());

        if (subVar.getName().equals(subFieldPath)) {
            subField.put("fieldValue", fieldValue);
            subField.put("fieldValueType", fieldValueType != null ? fieldValueType : "CONSTANT");
            LOGGER.info("Adding value to subfield '{}': value='{}', valueType='{}'",
                    subFieldPath, fieldValue, fieldValueType);
        } else if (subFieldPath.startsWith(subVar.getName() + ".")) {
            if ("MultiField".equalsIgnoreCase(subVar.getFieldType())) {
                String remainingPath = subFieldPath.substring(subVar.getName().length() + 1);
                LOGGER.info("Nested update detected: field='{}', remainingPath='{}'", subVar.getName(), remainingPath);

                List<Map<String, Object>> nestedInnerFields = new ArrayList<>();

                if (subVar.getSubAIContextVariables() != null) {
                    for (AIContextVariable nestedSubVar : subVar.getSubAIContextVariables()) {
                        Map<String, Object> nestedField = buildSubFieldWithValue(nestedSubVar, remainingPath,
                                targetFieldType, fieldValue, fieldValueType);
                        nestedInnerFields.add(nestedField);
                    }
                } else {
                    if (remainingPath.contains(".")) {
                        Map<String, Object> nestedField = buildNestedFieldStructure(remainingPath, targetFieldType, fieldValue, fieldValueType);
                        nestedInnerFields.add(nestedField);
                    } else {
                        Map<String, Object> nestedField = new HashMap<>();
                        nestedField.put("name", remainingPath);
                        nestedField.put("fieldType", targetFieldType);
                        nestedField.put("fieldValue", fieldValue);
                        nestedField.put("fieldValueType", fieldValueType != null ? fieldValueType : "CONSTANT");
                        nestedInnerFields.add(nestedField);
                    }
                }

                subField.put("innerFieldType", nestedInnerFields);
            } else {
                LOGGER.warn("Field '{}' is not a MultiField but subFieldPath '{}' suggests nesting",
                        subVar.getName(), subFieldPath);
                subField.put("fieldValue", null);
            }
        } else {
            subField.put("fieldValue", null);
        }

        return subField;
    }

    /**
     * Builds a nested field structure when context variables are not available.
     * Recursively creates MultiField structures for nested paths.
     *
     * @param fieldPath      The path to the field (may contain dots)
     * @param fieldType      The type of the final field
     * @param fieldValue     The value to set
     * @param fieldValueType The type of the value
     * @return A map representing the nested field structure
     */
    public static Map<String, Object> buildNestedFieldStructure(String fieldPath, String fieldType,
                                                                 String fieldValue, String fieldValueType) {
        String[] pathParts = fieldPath.split("\\.", 2);

        if (pathParts.length == 1) {
            // Leaf field - create simple field with value
            Map<String, Object> field = new HashMap<>();
            field.put("name", fieldPath);
            field.put("fieldType", fieldType);
            field.put("fieldValue", fieldValue);
            field.put("fieldValueType", fieldValueType != null ? fieldValueType : "CONSTANT");
            return field;
        } else {
            // Nested field - create MultiField container
            String currentFieldName = pathParts[0];
            String remainingPath = pathParts[1];

            Map<String, Object> multiField = new HashMap<>();
            multiField.put("name", currentFieldName);
            multiField.put("fieldType", "MultiField");
            multiField.put("fieldValue", null); // MultiField itself has no value

            // Recursively build the nested structure
            List<Map<String, Object>> innerFields = new ArrayList<>();
            innerFields.add(buildNestedFieldStructure(remainingPath, fieldType, fieldValue, fieldValueType));
            multiField.put("innerFieldType", innerFields);

            return multiField;
        }
    }
}

