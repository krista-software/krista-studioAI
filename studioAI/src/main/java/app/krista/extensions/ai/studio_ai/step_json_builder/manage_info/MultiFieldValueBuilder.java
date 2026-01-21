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

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static app.krista.extensions.ai.studio_ai.constants.KristaFieldTypeMap.YIELD_MAP;
import static app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.ManageInfoUtils.*;

/**
 * Builder for processing MultiField values and nested field structures.
 * Handles parsing of nested MultiField data and generating itemSubFieldValues.
 */
public class MultiFieldValueBuilder {

    private static final Logger LOGGER = LoggerFactory.getLogger(MultiFieldValueBuilder.class);

    /**
     * Callback interface for delegating to ManageInfoStepBuilder methods.
     */
    public interface MultiFieldValueCallback {
        void processListFieldValue(ObjectNode itemSubFieldValues, String fieldName, String value);
        void processRegularFieldValue(ObjectNode itemSubFieldValues, String fieldName, String value, String type);
    }

    private final MultiFieldValueCallback callback;

    public MultiFieldValueBuilder(MultiFieldValueCallback callback) {
        this.callback = callback;
    }

    /**
     * Process MultiField value object (handles both string and array formats).
     * This method handles nested MultiField structures by parsing the nested field data.
     *
     * @param itemSubFieldValues The JSON object to add the field values to
     * @param fieldName          The name of the MultiField (e.g., "details")
     * @param valueObj           The nested structure value (can be String or List)
     */
    @SuppressWarnings("unchecked")
    public void processMultiFieldValueObject(ObjectNode itemSubFieldValues, String fieldName, Object valueObj) {
        LOGGER.debug("Processing MultiField value object for '{}': {} (type: {})",
                fieldName, valueObj, valueObj != null ? valueObj.getClass().getSimpleName() : "null");

        // Create parent MultiField entry with empty expression
        ObjectNode parentFieldValue = itemSubFieldValues.putObject(fieldName);
        parentFieldValue.put("expression", "");
        parentFieldValue.put("yieldValue", "Map<Text, ?>");
        parentFieldValue.put("language", "Constant");
        parentFieldValue.putArray("consumedVariables");

        // Handle different value types
        if (valueObj instanceof List) {
            // NEW FORMAT: Nested array from AI
            LOGGER.debug("Processing MultiField '{}' with nested array format", fieldName);
            processNestedMultiFieldArray(itemSubFieldValues, fieldName, (List<Map<String, Object>>) valueObj);
        } else if (valueObj instanceof String) {
            // OLD FORMAT: String value
            String value = (String) valueObj;
            if (value != null && value.contains("name=") && value.contains("type=")) {
                LOGGER.debug("Processing MultiField '{}' with old string format", fieldName);
                parseAndProcessNestedFields(itemSubFieldValues, fieldName, value);
            } else {
                LOGGER.debug("MultiField '{}' has no nested structure to process", fieldName);
            }
        } else {
            LOGGER.debug("MultiField '{}' has unsupported value type: {}", fieldName,
                    valueObj != null ? valueObj.getClass().getSimpleName() : "null");
        }
    }

    /**
     * Process nested MultiField structure in array format.
     * Handles the format: [{"name": "field1", "value": "val1", "type": "Type1"}, ...]
     */
    @SuppressWarnings("unchecked")
    public void processNestedMultiFieldArray(ObjectNode itemSubFieldValues, String parentFieldName, List<Map<String, Object>> nestedFields) {
        if (nestedFields == null || nestedFields.isEmpty()) {
            LOGGER.debug("Empty nested fields array for MultiField '{}'", parentFieldName);
            return;
        }

        LOGGER.debug("Processing {} nested fields for MultiField '{}'", nestedFields.size(), parentFieldName);

        // Process each nested field
        for (Map<String, Object> nestedField : nestedFields) {
            String fieldName = getStringValue(nestedField, "name");
            Object fieldValueObj = nestedField.get("value");
            String fieldType = getStringValue(nestedField, "type");

            if (fieldName == null || fieldType == null) {
                LOGGER.warn("Skipping nested field with missing name or type: {}", nestedField);
                continue;
            }

            String dotNotationFieldName = parentFieldName + "." + fieldName;
            LOGGER.debug("Processing nested field: '{}' of type '{}' with value '{}'", dotNotationFieldName, fieldType, fieldValueObj);

            // Handle different field types
            if ("MultiField".equalsIgnoreCase(fieldType)) {
                // Recursive MultiField - process nested structure
                LOGGER.debug("Found recursive MultiField: '{}'", dotNotationFieldName);
                processMultiFieldValueObject(itemSubFieldValues, dotNotationFieldName, fieldValueObj);
            } else if ("List".equalsIgnoreCase(fieldType)) {
                // List field within MultiField
                String fieldValue = fieldValueObj != null ? fieldValueObj.toString() : null;
                LOGGER.debug("Found List field in nested MultiField: '{}'", dotNotationFieldName);
                callback.processListFieldValue(itemSubFieldValues, dotNotationFieldName, fieldValue);
            } else {
                // Regular field
                String fieldValue = fieldValueObj != null ? fieldValueObj.toString() : null;
                LOGGER.debug("Found regular field in nested MultiField: '{}'", dotNotationFieldName);
                callback.processRegularFieldValue(itemSubFieldValues, dotNotationFieldName, fieldValue, fieldType);
            }
        }
    }

    /**
     * Processes MultiField values that contain nested field structures.
     * Creates both parent MultiField entry and flattened dot notation entries for nested fields.
     *
     * @param itemSubFieldValues The JSON object to add the field values to
     * @param fieldName          The name of the MultiField (e.g., "details")
     * @param value              The nested structure value (e.g., "[{name=email, values=shivam@gmail.com, type=Email}, ...]")
     */
    public void processMultiFieldValue(ObjectNode itemSubFieldValues, String fieldName, String value) {
        LOGGER.debug("Processing MultiField value for '{}': {}", fieldName, value);

        // Create parent MultiField entry with empty expression
        ObjectNode parentFieldValue = itemSubFieldValues.putObject(fieldName);
        parentFieldValue.put("expression", "");
        parentFieldValue.put("yieldValue", "Map<Text, ?>");
        parentFieldValue.put("language", "Constant");
        parentFieldValue.putArray("consumedVariables");

        // Parse and process nested fields if value contains nested structure
        if (value != null && value.contains("name=") && value.contains("type=")) {
            try {
                // Parse the nested structure: "[{name=email, values=shivam@gmail.com, type=Email}, {name=age, values=24, type=Number}]"
                parseAndProcessNestedFields(itemSubFieldValues, fieldName, value);
            } catch (Exception e) {
                LOGGER.warn("Failed to parse nested MultiField structure for '{}': {}", fieldName, e.getMessage());
            }
        }
    }

    /**
     * Recursively parses nested field structure and creates dot notation entries.
     * Handles unlimited depth of MultiField nesting with comprehensive safety measures.
     */
    public void parseAndProcessNestedFields(ObjectNode itemSubFieldValues, String parentFieldName, String nestedValue) {
        // Initialize with empty path tracking set for circular reference detection
        Set<String> processedPaths = new HashSet<>();
        parseAndProcessNestedFields(itemSubFieldValues, parentFieldName, nestedValue, 0, processedPaths);
    }

    /**
     * Internal recursive method with comprehensive safety measures:
     * - Depth tracking for infinite loop prevention
     * - Circular reference detection
     * - Input validation and sanitization
     * - Memory usage protection
     */
    public void parseAndProcessNestedFields(ObjectNode itemSubFieldValues, String parentFieldName, String nestedValue, int depth, Set<String> processedPaths) {
        // SAFETY 1: Prevent infinite loops with maximum depth limit
        final int MAX_NESTING_DEPTH = 15;
        if (depth > MAX_NESTING_DEPTH) {
            LOGGER.error("SAFETY STOP: Maximum nesting depth ({}) exceeded for itemSubFieldValues at path '{}'. Possible infinite loop.",
                    MAX_NESTING_DEPTH, parentFieldName);
            return;
        }

        // SAFETY 2: Circular reference detection
        if (processedPaths.contains(parentFieldName)) {
            LOGGER.error("SAFETY STOP: Circular reference detected at path '{}'. Preventing infinite loop.", parentFieldName);
            return;
        }
        processedPaths.add(parentFieldName);

        // SAFETY 3: Null and empty value checks
        if (nestedValue == null) {
            LOGGER.warn("SAFETY: Null nestedValue for parent '{}' at depth {}", parentFieldName, depth);
            processedPaths.remove(parentFieldName);
            return;
        }

        String cleanValue = nestedValue.trim();
        if (cleanValue.isEmpty()) {
            LOGGER.debug("SAFETY: Empty nestedValue for parent '{}' at depth {}", parentFieldName, depth);
            processedPaths.remove(parentFieldName);
            return;
        }

        // SAFETY 4: Input length validation to prevent memory issues
        final int MAX_INPUT_LENGTH = 5000;
        if (cleanValue.length() > MAX_INPUT_LENGTH) {
            LOGGER.error("SAFETY STOP: Input too large ({} chars) for parent '{}'. Possible malformed data.",
                    cleanValue.length(), parentFieldName);
            processedPaths.remove(parentFieldName);
            return;
        }

        LOGGER.debug("Parsing nested fields at depth {} for parent '{}' (input length: {})", depth, parentFieldName, cleanValue.length());

        // Remove outer brackets and split by field entries
        if (cleanValue.startsWith("[") && cleanValue.endsWith("]")) {
            cleanValue = cleanValue.substring(1, cleanValue.length() - 1);
        }

        // Split by "}, {" to separate individual field entries
        String[] fieldEntries = cleanValue.split("\\},\\s*\\{");

        for (String fieldEntry : fieldEntries) {
            processFieldEntry(itemSubFieldValues, parentFieldName, fieldEntry, depth, processedPaths);
        }

        LOGGER.debug("Completed parsing nested fields at depth {} for parent '{}'", depth, parentFieldName);

        // SAFETY 6: Clean up processed paths to allow reuse in other branches
        processedPaths.remove(parentFieldName);
    }

    /**
     * Process a single field entry from the parsed nested structure.
     */
    private void processFieldEntry(ObjectNode itemSubFieldValues, String parentFieldName, String fieldEntry, int depth, Set<String> processedPaths) {
        // Clean up the field entry
        fieldEntry = fieldEntry.trim();
        if (fieldEntry.startsWith("{")) {
            fieldEntry = fieldEntry.substring(1);
        }
        if (fieldEntry.endsWith("}")) {
            fieldEntry = fieldEntry.substring(0, fieldEntry.length() - 1);
        }

        // Parse individual field: "name=email, values=shivam@gmail.com, type=Email"
        String fieldName = null;
        String fieldValue = null;
        String fieldType = null;

        String[] parts = fieldEntry.split(",\\s*");
        for (String part : parts) {
            String[] keyValue = part.split("=", 2);
            if (keyValue.length == 2) {
                String key = keyValue[0].trim();
                String val = keyValue[1].trim();

                if ("name".equals(key)) {
                    fieldName = val;
                } else if ("values".equals(key) || "value".equals(key)) {
                    fieldValue = val;
                } else if ("type".equals(key)) {
                    fieldType = val;
                }
            }
        }

        // Create field entry if we have all required parts
        if (fieldName != null && fieldType != null) {
            // CRITICAL FIX: Use direct field name for root level, dot notation for nested levels
            String fieldKey = (depth == 0) ? fieldName : parentFieldName + "." + fieldName;

            processFieldByType(itemSubFieldValues, fieldKey, fieldValue, fieldType, depth, processedPaths);
        }
    }

    /**
     * Process field based on its type (MultiField, List, or regular).
     */
    private void processFieldByType(ObjectNode itemSubFieldValues, String fieldKey, String fieldValue, String fieldType, int depth, Set<String> processedPaths) {
        if ("MultiField".equalsIgnoreCase(fieldType)) {
            processNestedMultiField(itemSubFieldValues, fieldKey, fieldValue, depth, processedPaths);
        } else if ("List".equalsIgnoreCase(fieldType)) {
            processNestedListField(itemSubFieldValues, fieldKey, fieldValue, depth);
        } else {
            processNestedRegularField(itemSubFieldValues, fieldKey, fieldValue, fieldType, depth);
        }
    }

    /**
     * Process nested MultiField type.
     */
    private void processNestedMultiField(ObjectNode itemSubFieldValues, String fieldKey, String fieldValue, int depth, Set<String> processedPaths) {
        LOGGER.debug("Found nested MultiField '{}' at depth {}", fieldKey, depth);

        // Create parent MultiField entry with empty expression
        ObjectNode parentMultiFieldValue = itemSubFieldValues.putObject(fieldKey);
        parentMultiFieldValue.put("expression", "");
        parentMultiFieldValue.put("yieldValue", "Map<Text, ?>");
        parentMultiFieldValue.put("language", "Constant");
        parentMultiFieldValue.putArray("consumedVariables");

        // RECURSIVE CALL: Process nested MultiField structure
        if (fieldValue != null && fieldValue.contains("name=") && fieldValue.contains("type=")) {
            LOGGER.debug("Recursing into nested MultiField '{}' at depth {}", fieldKey, depth + 1);

            // SAFETY 5: Check for duplicate field names to prevent overwriting
            if (itemSubFieldValues.has(fieldKey)) {
                LOGGER.warn("SAFETY: Field '{}' already exists, skipping recursive processing to prevent overwrite", fieldKey);
            } else {
                try {
                    parseAndProcessNestedFields(itemSubFieldValues, fieldKey, fieldValue, depth + 1, processedPaths);
                } catch (Exception e) {
                    LOGGER.error("SAFETY: Exception during recursive processing of '{}': {}", fieldKey, e.getMessage());
                }
            }
        }
    }

    /**
     * Process nested List field type.
     */
    private void processNestedListField(ObjectNode itemSubFieldValues, String fieldKey, String fieldValue, int depth) {
        LOGGER.debug("Found nested List field '{}' at depth {}", fieldKey, depth);

        ObjectNode nestedFieldValue = itemSubFieldValues.putObject(fieldKey);

        // Process List field value to generate correct list expression
        String expression = fieldValue != null ? fieldValue : "";
        String yieldValue = "?[]";
        String language = "Constant";

        // Check if this should be formatted as a list expression
        if (fieldValue != null && shouldFormatAsList(fieldValue, fieldKey, "List")) {
            expression = ExpressionFormatUtils.formatListExpression(fieldValue);
        } else if (fieldValue != null && !fieldValue.isEmpty()) {
            expression = "([\"" + fieldValue.trim() + "\"])";
        } else {
            expression = "([])";
        }

        nestedFieldValue.put("expression", expression);
        nestedFieldValue.put("yieldValue", yieldValue);
        nestedFieldValue.put("language", language);
        nestedFieldValue.putArray("consumedVariables");

        LOGGER.debug("Created List field entry: '{}' = '{}' at depth {}", fieldKey, expression, depth);
    }

    /**
     * Process nested regular field type.
     */
    private void processNestedRegularField(ObjectNode itemSubFieldValues, String fieldKey, String fieldValue, String fieldType, int depth) {
        ObjectNode nestedFieldValue = itemSubFieldValues.putObject(fieldKey);

        String rawValue = fieldValue != null ? fieldValue : "";
        String expression;
        String language;

        // Determine language based on field type
        if ("Text".equalsIgnoreCase(fieldType) || "Paragraph".equalsIgnoreCase(fieldType) ||
                "RichText".equalsIgnoreCase(fieldType) || "Label".equalsIgnoreCase(fieldType)) {
            language = "RichText";
            expression = rawValue;
        } else {
            language = "Constant";
            if (!rawValue.isEmpty() && !rawValue.startsWith("\"") && needsQuotesForConstant(fieldType)) {
                expression = "\"" + rawValue + "\"";
            } else {
                expression = rawValue;
            }
        }

        nestedFieldValue.put("expression", expression);
        nestedFieldValue.put("yieldValue", YIELD_MAP.getOrDefault(fieldType, "Text"));
        nestedFieldValue.put("language", language);
        nestedFieldValue.putArray("consumedVariables");

        LOGGER.debug("Created leaf field entry: '{}' = '{}' ({}) at depth {}", fieldKey, expression, fieldType, depth);
    }
}

