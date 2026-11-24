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

import static app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.ManageInfoUtils.getStringValue;
import static app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.ManageInfoUtils.isComplexFieldType;

/**
 * Handles nested field structure processing and reconstruction.
 * Provides methods for processing field values lists, reconstructing nested structures,
 * and handling JSON string values for backward compatibility.
 */
public class NestedFieldProcessor {

    private static final Logger LOGGER = LoggerFactory.getLogger(NestedFieldProcessor.class);
    private static final Gson GSON = new Gson();

    private final FieldValueProcessor fieldValueProcessor;
    private final MultiFieldValueBuilder multiFieldValueBuilder;
    private List<Map<String, Object>> fieldDefinitions; // Field definitions for looking up inner types

    /**
     * Creates a new NestedFieldProcessor with required dependencies.
     *
     * @param fieldValueProcessor    Processor for individual field values
     * @param multiFieldValueBuilder Builder for MultiField values
     */
    public NestedFieldProcessor(FieldValueProcessor fieldValueProcessor, MultiFieldValueBuilder multiFieldValueBuilder) {
        // Null safety checks
        if (fieldValueProcessor == null) {
            throw new IllegalArgumentException("fieldValueProcessor cannot be null");
        }
        if (multiFieldValueBuilder == null) {
            throw new IllegalArgumentException("multiFieldValueBuilder cannot be null");
        }

        this.fieldValueProcessor = fieldValueProcessor;
        this.multiFieldValueBuilder = multiFieldValueBuilder;
    }

    /**
     * Process field values in the new expected List format: [{"name": "fruits", "value": "apple, banana", "type": "List"}]
     * This method handles the format specified in the updated AI prompt.
     *
     * @param itemSubFieldValues ObjectNode to populate with processed field values
     * @param fieldValues        List of field value maps from AI response
     */
    public void processFieldValuesList(ObjectNode itemSubFieldValues, List<Map<String, Object>> fieldValues) {
        processFieldValuesList(itemSubFieldValues, fieldValues, null);
    }

    /**
     * Process field values with field definitions for looking up inner types.
     */
    public void processFieldValuesList(ObjectNode itemSubFieldValues, List<Map<String, Object>> fieldValues, List<Map<String, Object>> fieldDefinitions) {
        if (fieldValues == null || fieldValues.isEmpty()) {
            LOGGER.debug("Empty or null field values list");
            return;
        }

        // Store field definitions for looking up inner types of List fields
        this.fieldDefinitions = fieldDefinitions;

        LOGGER.debug("Processing {} field values from List format", fieldValues.size());

        // REGRESSION FIX: Detect if AI is sending flat fields instead of nested structure
        // and reconstruct the proper nested dot notation
        List<Map<String, Object>> processedFieldValues = reconstructNestedStructure(fieldValues);

        for (Map<String, Object> fieldValue : processedFieldValues) {
            try {
                processIndividualFieldValue(itemSubFieldValues, fieldValue);
            } catch (Exception e) {
                LOGGER.error("Error processing individual field value: {}. Skipping this field.", e.getMessage(), e);
                // Continue processing other fields
            }
        }
    }

    /**
     * Process a single field value from the field values list.
     */
    private void processIndividualFieldValue(ObjectNode itemSubFieldValues, Map<String, Object> fieldValue) {
        // Null safety checks
        if (itemSubFieldValues == null) {
            LOGGER.warn("Null itemSubFieldValues in processIndividualFieldValue");
            return;
        }

        if (fieldValue == null) {
            LOGGER.warn("Null fieldValue in processIndividualFieldValue");
            return;
        }

        String fieldName = getStringValue(fieldValue, "name");

        if (fieldName == null || fieldName.trim().isEmpty()) {
            LOGGER.warn("Null or empty fieldName in processIndividualFieldValue");
            return;
        }

        // CRITICAL FIX: Handle both string values and array values for nested MultiField
        Object valueObj = fieldValue.get("value");
        if (valueObj == null) {
            valueObj = fieldValue.get("values");
            if (valueObj != null) {
                LOGGER.debug("Found 'values' key instead of 'value' for field '{}' - using for backward compatibility", fieldName);
            }
        }

        // Handle both "type" and "fieldType" keys for AI response variations
        String type = getStringValue(fieldValue, "type");
        if (type == null) {
            type = getStringValue(fieldValue, "fieldType");
        }

        LOGGER.debug("Processing field: name='{}', value type='{}', type='{}'", fieldName,
                valueObj != null ? valueObj.getClass().getSimpleName() : "null", type);

        if (fieldName == null || fieldName.trim().isEmpty()) {
            LOGGER.warn("Skipping field with null or empty name: {}", fieldValue);
            return;
        }

        // CRITICAL FIX: Handle nested MultiField structures properly
        if ("MultiField".equalsIgnoreCase(type)) {
            LOGGER.debug("Processing nested MultiField: '{}'", fieldName);
            multiFieldValueBuilder.processMultiFieldValueObject(itemSubFieldValues, fieldName, valueObj);
            return;
        }

        // CRITICAL FIX: Handle List fields within MultiField structures
        if ("List".equalsIgnoreCase(type)) {
            String stringValue = valueObj != null ? valueObj.toString() : null;
            LOGGER.debug("Processing List field '{}' with value '{}' in MultiField", fieldName, stringValue);

            // Look up the inner field type from field definitions
            String innerFieldType = lookupInnerFieldType(fieldName);
            LOGGER.debug("Found inner field type '{}' for List field '{}'", innerFieldType, fieldName);

            fieldValueProcessor.processListFieldValue(itemSubFieldValues, fieldName, stringValue, innerFieldType);
            return;
        }

        // CRITICAL FIX: Handle Complex fields (Address, DateRange, DateTimeRange, Location) within MultiField structures
        if (isComplexFieldType(type)) {
            LOGGER.debug("Processing Complex field '{}' of type '{}' in MultiField", fieldName, type);
            fieldValueProcessor.processComplexFieldValue(itemSubFieldValues, fieldName, valueObj, type);
            return;
        }

        // Handle regular fields (non-MultiField, non-List, non-Complex)
        String stringValue = valueObj != null ? valueObj.toString() : null;
        // Extract fieldValueType for CONTEXT_VARIABLE support
        String fieldValueType = getStringValue(fieldValue, "fieldValueType");
        if (fieldValueType == null) {
            fieldValueType = getStringValue(fieldValue, "valueType");
        }
        fieldValueProcessor.processRegularFieldValue(itemSubFieldValues, fieldName, stringValue, type, fieldValueType);
    }

    /**
     * REGRESSION FIX: Reconstruct nested structure from flat fields.
     * <p>
     * This method detects when the AI sends flat fields like:
     * [{"name": "name", "value": "shivam", "type": "Text"},
     * {"name": "details", "value": "", "type": "MultiField"},
     * {"name": "age", "value": "24", "type": "Number"}]
     * <p>
     * And reconstructs them into proper nested structure based on MultiField hierarchy.
     */
    public List<Map<String, Object>> reconstructNestedStructure(List<Map<String, Object>> fieldValues) {
        if (fieldValues == null || fieldValues.size() <= 2) {
            return fieldValues;
        }

        LOGGER.debug("Analyzing {} fields for potential nested structure reconstruction", fieldValues.size());

        // Check if we have the pattern: MultiField with empty value followed by regular fields
        boolean hasEmptyMultiFields = false;
        boolean hasRegularFieldsAfterMultiField = false;

        for (int i = 0; i < fieldValues.size(); i++) {
            Map<String, Object> field = fieldValues.get(i);
            String type = getStringValue(field, "type");
            String value = getStringValue(field, "value");

            if ("MultiField".equalsIgnoreCase(type) && (value == null || value.trim().isEmpty())) {
                hasEmptyMultiFields = true;
                hasRegularFieldsAfterMultiField = checkForRegularFieldsAfter(fieldValues, i);
            }
        }

        if (!hasEmptyMultiFields || !hasRegularFieldsAfterMultiField) {
            LOGGER.debug("No nested structure reconstruction needed - returning original fields");
            return fieldValues;
        }

        LOGGER.debug("Detected flat field pattern - reconstructing nested structure");
        return reconstructNestedFieldHierarchy(fieldValues);
    }

    /**
     * Check if there are regular fields after the specified index.
     */
    private boolean checkForRegularFieldsAfter(List<Map<String, Object>> fieldValues, int startIndex) {
        for (int j = startIndex + 1; j < fieldValues.size(); j++) {
            Map<String, Object> nextField = fieldValues.get(j);
            String nextType = getStringValue(nextField, "type");
            if (!"MultiField".equalsIgnoreCase(nextType) ||
                    (getStringValue(nextField, "value") != null && !getStringValue(nextField, "value").trim().isEmpty())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Reconstruct the nested field hierarchy from flat fields.
     * This creates the proper nested structure that the AI should have generated.
     */
    private List<Map<String, Object>> reconstructNestedFieldHierarchy(List<Map<String, Object>> fieldValues) {
        List<Map<String, Object>> result = new ArrayList<>();
        List<Map<String, Object>> pendingFields = new ArrayList<>();
        String currentMultiFieldName = null;

        for (Map<String, Object> field : fieldValues) {
            String fieldName = getStringValue(field, "name");
            String fieldType = getStringValue(field, "type");
            String fieldValue = getStringValue(field, "value");

            if ("MultiField".equalsIgnoreCase(fieldType) && (fieldValue == null || fieldValue.trim().isEmpty())) {
                if (currentMultiFieldName != null && !pendingFields.isEmpty()) {
                    addNestedMultiField(result, currentMultiFieldName, pendingFields);
                    pendingFields.clear();
                }
                currentMultiFieldName = fieldName;
                LOGGER.debug("Found empty MultiField '{}' - collecting nested fields", fieldName);
            } else {
                if (currentMultiFieldName != null) {
                    pendingFields.add(field);
                    LOGGER.debug("Adding field '{}' to MultiField '{}'", fieldName, currentMultiFieldName);
                } else {
                    result.add(field);
                    LOGGER.debug("Adding top-level field '{}'", fieldName);
                }
            }
        }

        if (currentMultiFieldName != null && !pendingFields.isEmpty()) {
            addNestedMultiField(result, currentMultiFieldName, pendingFields);
        }

        LOGGER.debug("Reconstructed {} top-level fields from {} original fields", result.size(), fieldValues.size());
        return result;
    }

    /**
     * Add a nested MultiField with its child fields to the result.
     */
    private void addNestedMultiField(List<Map<String, Object>> result, String multiFieldName, List<Map<String, Object>> childFields) {
        Map<String, Object> multiField = new HashMap<>();
        multiField.put("name", multiFieldName);
        multiField.put("type", "MultiField");
        multiField.put("value", GSON.toJson(childFields));
        result.add(multiField);
        LOGGER.debug("Created nested MultiField '{}' with {} child fields", multiFieldName, childFields.size());
    }

    /**
     * Process JSON string values with field definitions for type information.
     * Used for List of Complex fields (DateTimeRange, DateRange, etc.) where we need to know field types.
     *
     * @param itemSubFieldValues ObjectNode to populate
     * @param jsonValue JSON string to parse
     * @param fieldDefinitions List of field definitions with name and fieldType (can be null for backward compatibility)
     */
    @SuppressWarnings("unchecked")
    public void processJsonStringValue(ObjectNode itemSubFieldValues, String jsonValue, List<Map<String, Object>> fieldDefinitions) {
        if (jsonValue == null || jsonValue.trim().isEmpty()) {
            LOGGER.debug("Empty or null JSON string value");
            return;
        }

        LOGGER.debug("Processing JSON string value{}: {}",
                fieldDefinitions != null ? " with field definitions" : " (backward compatibility)", jsonValue);

        try {
            Map<String, Object> parsedValue = GSON.fromJson(jsonValue, Map.class);
            if (parsedValue == null || parsedValue.isEmpty()) {
                LOGGER.debug("Parsed JSON resulted in empty map");
                return;
            }

            LOGGER.debug("Successfully parsed JSON string into {} fields", parsedValue.size());

            for (Map.Entry<String, Object> entry : parsedValue.entrySet()) {
                try {
                    processJsonFieldEntry(itemSubFieldValues, entry, fieldDefinitions);
                } catch (Exception e) {
                    LOGGER.error("Error processing JSON field '{}': {}. Skipping this field.",
                            entry.getKey(), e.getMessage(), e);
                }
            }
        } catch (Exception e) {
            LOGGER.error("Failed to parse JSON string value: {}. Error: {}", jsonValue, e.getMessage(), e);
        }
    }

    /**
     * Process a single JSON field entry.
     */
    private void processJsonFieldEntry(ObjectNode itemSubFieldValues, Map.Entry<String, Object> entry, List<Map<String, Object>> fieldDefinitions) {
        String fieldName = entry.getKey();
        Object fieldValue = entry.getValue();

        LOGGER.debug("Processing JSON field '{}' with value '{}' (type: {})",
                fieldName, fieldValue, fieldValue != null ? fieldValue.getClass().getSimpleName() : "null");

        if (fieldName == null || fieldName.trim().isEmpty()) {
            LOGGER.warn("Skipping field with null or empty name from JSON");
            return;
        }

        if (fieldValue instanceof List) {
            LOGGER.debug("Processing List field '{}' from JSON format", fieldName);
            List<?> listValue = (List<?>) fieldValue;
            fieldValueProcessor.processListFieldFromJsonArray(itemSubFieldValues, fieldName, listValue);
        } else {
            String stringValue = fieldValue != null ? fieldValue.toString() : "";

            // Determine field type from field definitions if available
            String fieldType = "Text"; // default
            if (fieldDefinitions != null) {
                for (Map<String, Object> fieldDef : fieldDefinitions) {
                    String defName = getStringValue(fieldDef, "name");
                    if (fieldName.equalsIgnoreCase(defName)) {
                        fieldType = getStringValue(fieldDef, "fieldType");
                        LOGGER.debug("Found field type '{}' for field '{}' from definitions", fieldType, fieldName);
                        break;
                    }
                }
            }

            LOGGER.debug("Processing regular field '{}' from JSON format with type '{}'", fieldName, fieldType);
            fieldValueProcessor.processRegularFieldValue(itemSubFieldValues, fieldName, stringValue, fieldType);
        }
    }

    /**
     * Looks up the inner field type for a List field from field definitions.
     * Returns null if not found or if the field is not a List.
     */
    @SuppressWarnings("unchecked")
    private String lookupInnerFieldType(String fieldName) {
        if (fieldDefinitions == null || fieldName == null) {
            return null;
        }

        for (Map<String, Object> fieldDef : fieldDefinitions) {
            String defName = getStringValue(fieldDef, "name");
            if (fieldName.equalsIgnoreCase(defName)) {
                String fieldType = getStringValue(fieldDef, "fieldType");
                if ("List".equalsIgnoreCase(fieldType)) {
                    // Get the innerFieldType
                    Object innerFieldTypeObj = fieldDef.get("innerFieldType");
                    if (innerFieldTypeObj instanceof Map) {
                        Map<String, Object> innerFieldTypeMap = (Map<String, Object>) innerFieldTypeObj;
                        String innerType = getStringValue(innerFieldTypeMap, "fieldType");
                        LOGGER.debug("Found inner field type '{}' for List field '{}'", innerType, fieldName);
                        return innerType;
                    } else if (innerFieldTypeObj instanceof String) {
                        LOGGER.debug("Found inner field type '{}' for List field '{}'", innerFieldTypeObj, fieldName);
                        return (String) innerFieldTypeObj;
                    }
                }
                break;
            }
        }

        return null;
    }
}

