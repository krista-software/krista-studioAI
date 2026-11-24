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

package app.krista.extensions.ai.studio_ai.service;

import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import app.krista.extensions.ai.studio_ai.utils.InfoItemProcessor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

/**
 * Utility class for extracting AIContextVariable objects from processed infoItems.
 * Handles both regular infoItems (FIELD type) and AI_Assist infoItems.
 * Supports complex types with nested structures (Entity, MultiField, List, DateTimeRange, etc.).
 */
public class VariableExtractor {

    private static final Logger LOGGER = LoggerFactory.getLogger(VariableExtractor.class);

    /**
     * Extracts new variables from processed infoItems and builds their context variable structure.
     * Handles both regular infoItems (FIELD type) and AI_Assist infoItems.
     * For complex types, this method builds the nested subAIContextVariables structure
     * enabling proper variable resolution for nested fields (e.g., orderInfo.Products, order.products).
     *
     * @param processedInfoItems List of processed infoItems from ManageInfo
     * @return List of AIContextVariable objects with nested structure for complex types
     */
    @SuppressWarnings("unchecked")
    public static List<AIContextVariable> extractVariableInfoFromInfoItems(List<Map<String, Object>> processedInfoItems) {
        List<AIContextVariable> newVariables = new ArrayList<>();

        if (processedInfoItems == null || processedInfoItems.isEmpty()) {
            LOGGER.debug("[INLINE-EXTRACT] No processed infoItems to extract variables from");
            return newVariables;
        }

        LOGGER.info("[INLINE-EXTRACT] Processing {} infoItems to extract new variables", processedInfoItems.size());

        // STEP 1: Process AI_Assist infoItems separately
        for (Map<String, Object> infoItem : processedInfoItems) {
            String infoType = (String) infoItem.get("infoType");
            if ("AI_Assist".equals(infoType)) {
                LOGGER.info("[INLINE-EXTRACT] Detected AI_Assist infoItem, extracting variables...");
                List<AIContextVariable> aiAssistVars = extractVariablesFromAIAssistInfoItem(infoItem);
                newVariables.addAll(aiAssistVars);
                LOGGER.info("[INLINE-EXTRACT] ✓ Extracted {} variables from AI_Assist infoItem", aiAssistVars.size());
            }
        }

        // STEP 2: Process regular infoItems using InfoItemProcessor (EXISTING LOGIC - UNCHANGED)
        for (Map<String, Object> infoItem : processedInfoItems) {
            InfoItemProcessor.processInfoItem(infoItem, processedField -> {
                String operationType = processedField.getOperationType();
                String fieldName = processedField.getFieldName();
                String fieldType = processedField.getFieldType();

                LOGGER.debug("[INLINE-EXTRACT] Found field: name={}, type={}, operation={}",
                    fieldName, fieldType, operationType);

                // Only add variables from Add operations (newly created fields)
                // Note: LLM returns "ADD", but after processing it becomes "Add"
                if ("Add".equalsIgnoreCase(operationType)) {
                    if (fieldName != null && fieldType != null) {
                        // Convert fully qualified class name to simple type name
                        // e.g., "com.krista.fields.Text" -> "Text"
                        String simpleFieldType = extractSimpleFieldType(fieldType);

                        AIContextVariable variable;

                        // Check if this is a complex type that needs nested structure
                        // Complex types: Entity, EntityReference, MultiField, List, DateTimeRange
                        if (isComplexFieldType(simpleFieldType)) {
                            LOGGER.info("[INLINE-EXTRACT] Detected complex type '{}' for field '{}', building nested structure...",
                                    simpleFieldType, fieldName);

                            // Special handling for List fields - data is in actions[].itemSubFieldValues
                            if ("List".equalsIgnoreCase(simpleFieldType)) {
                                variable = buildVariableFromListField(infoItem, fieldName);
                            } else {
                                // For other complex types (Entity, MultiField, DateRange, DateTimeRange)
                                // Extract subFieldValues from infoItem
                                Map<String, Object> subFieldValues = (Map<String, Object>) infoItem.get("subFieldValues");

                                if (subFieldValues != null && !subFieldValues.isEmpty()) {
                                    LOGGER.debug("[INLINE-EXTRACT] Field '{}' ({}) has {} subFieldValues entries",
                                            fieldName, simpleFieldType, subFieldValues.size());

                                    // Build subAIContextVariables from subFieldValues
                                    List<AIContextVariable> subVars = buildSubAIContextVariablesFromSubFieldValues(
                                            subFieldValues, fieldName, simpleFieldType);

                                    // Create variable with nested structure
                                    variable = new AIContextVariable(fieldName, simpleFieldType, subVars);
                                    LOGGER.info("[INLINE-EXTRACT] ✓ Built {} top-level subfields for {} '{}'",
                                            subVars.size(), simpleFieldType, fieldName);
                                } else {
                                    LOGGER.warn("[INLINE-EXTRACT] Complex type '{}' field '{}' has no subFieldValues, creating simple variable",
                                            simpleFieldType, fieldName);
                                    variable = new AIContextVariable(fieldName, simpleFieldType);
                                }
                            }
                        } else {
                            // Simple field type - create simple variable
                            variable = new AIContextVariable(fieldName, simpleFieldType);
                        }

                        newVariables.add(variable);
                        LOGGER.info("[INLINE-EXTRACT] ✓ Extracted new variable: {} ({})", fieldName, simpleFieldType);
                    } else {
                        LOGGER.warn("[INLINE-EXTRACT] ✗ Skipped Add operation with null field: name={}, type={}",
                            fieldName, fieldType);
                    }
                } else {
                    LOGGER.debug("[INLINE-EXTRACT] Skipped non-Add operation: {} for field {}",
                        operationType, fieldName);
                }
            });
        }

        LOGGER.info("[INLINE-EXTRACT] Extraction complete: {} new variables added to context", newVariables.size());
        return newVariables;
    }

    /**
     * Checks if a field type is complex and requires nested structure.
     * Complex types include: Entity, EntityReference, MultiField, List, DateRange, DateTimeRange.
     *
     * @param fieldType The field type to check
     * @return true if the field type is complex, false otherwise
     */
    public static boolean isComplexFieldType(String fieldType) {
        if (fieldType == null) {
            return false;
        }

        return "EntityReference".equalsIgnoreCase(fieldType) ||
               "Entity".equalsIgnoreCase(fieldType) ||
               "MultiField".equalsIgnoreCase(fieldType) ||
               "List".equalsIgnoreCase(fieldType) ||
               "DateRange".equalsIgnoreCase(fieldType) ||
               "DateTimeRange".equalsIgnoreCase(fieldType);
    }

    /**
     * Extracts variables from AI_Assist infoItem.
     * AI_Assist infoItems have a different structure than regular infoItems:
     * - Field info is in aiAssist.predictionFieldList[].field
     * - Nested fields are in field.attributes.fields[]
     * - List inner type is in field.attributes.field
     *
     * @param infoItem AI_Assist infoItem map
     * @return List of AIContextVariable objects extracted from the infoItem
     */
    @SuppressWarnings("unchecked")
    public static List<AIContextVariable> extractVariablesFromAIAssistInfoItem(Map<String, Object> infoItem) {
        List<AIContextVariable> variables = new ArrayList<>();

        try {
            // Extract aiAssist map
            Map<String, Object> aiAssist = (Map<String, Object>) infoItem.get("aiAssist");
            if (aiAssist == null) {
                LOGGER.warn("[INLINE-EXTRACT] AI_Assist infoItem has no 'aiAssist' property");
                return variables;
            }

            // Extract predictionFieldList
            List<Map<String, Object>> predictionFieldList = (List<Map<String, Object>>) aiAssist.get("predictionFieldList");
            if (predictionFieldList == null || predictionFieldList.isEmpty()) {
                LOGGER.warn("[INLINE-EXTRACT] AI_Assist infoItem has no 'predictionFieldList'");
                return variables;
            }

            LOGGER.debug("[INLINE-EXTRACT] Processing {} prediction fields from AI_Assist", predictionFieldList.size());

            // Process each prediction field
            for (Map<String, Object> prediction : predictionFieldList) {
                String operationType = (String) prediction.get("operationType");

                // Only process Create operations (newly created fields)
                if (!"Create".equalsIgnoreCase(operationType)) {
                    LOGGER.debug("[INLINE-EXTRACT] Skipping non-Create operation: {}", operationType);
                    continue;
                }

                // Extract field map
                Map<String, Object> field = (Map<String, Object>) prediction.get("field");
                if (field == null) {
                    LOGGER.warn("[INLINE-EXTRACT] Prediction has no 'field' property");
                    continue;
                }

                String fieldName = (String) field.get("name");
                String fieldType = (String) field.get("fieldType");

                if (fieldName == null || fieldType == null) {
                    LOGGER.warn("[INLINE-EXTRACT] Field has null name or type: name={}, type={}", fieldName, fieldType);
                    continue;
                }

                // Convert fully qualified class name to simple type
                String simpleFieldType = extractSimpleFieldType(fieldType);
                LOGGER.info("[INLINE-EXTRACT] Processing AI_Assist field: name={}, type={}", fieldName, simpleFieldType);

                AIContextVariable variable;

                // Check if complex type that needs nested structure
                if (isComplexFieldType(simpleFieldType)) {
                    LOGGER.info("[INLINE-EXTRACT] Building nested structure for complex type '{}'", simpleFieldType);
                    List<AIContextVariable> subVars = buildSubAIContextVariablesFromAIAssistField(field, simpleFieldType);
                    variable = new AIContextVariable(fieldName, simpleFieldType, subVars);
                    LOGGER.info("[INLINE-EXTRACT] ✓ Built {} subfields for {} '{}'", subVars.size(), simpleFieldType, fieldName);
                } else {
                    variable = new AIContextVariable(fieldName, simpleFieldType);
                }

                variables.add(variable);
                LOGGER.info("[INLINE-EXTRACT] ✓ Extracted AI_Assist variable: {} ({})", fieldName, simpleFieldType);
            }

        } catch (Exception e) {
            LOGGER.error("[INLINE-EXTRACT] Error extracting variables from AI_Assist infoItem: {}", e.getMessage(), e);
        }

        return variables;
    }

    /**
     * Builds subAIContextVariables from AI_Assist field's attributes.
     * Handles different complex types:
     * - MultiField: Extract from attributes.fields[]
     * - List: Extract inner type from attributes.field, if MultiField extract its fields
     * - DateTimeRange: Use built-in subfields (from, to)
     *
     * @param fieldMap The field map from AI_Assist prediction
     * @param parentFieldType Type of the parent field
     * @return List of nested AIContextVariable objects
     */
    @SuppressWarnings("unchecked")
    public static List<AIContextVariable> buildSubAIContextVariablesFromAIAssistField(
            Map<String, Object> fieldMap, String parentFieldType) {

        List<AIContextVariable> subVars = new ArrayList<>();

        try {
            Map<String, Object> attributes = (Map<String, Object>) fieldMap.get("attributes");
            if (attributes == null) {
                LOGGER.debug("[INLINE-EXTRACT] Field has no attributes, returning empty subfields");
                return subVars;
            }

            if ("MultiField".equalsIgnoreCase(parentFieldType)) {
                // Extract fields from attributes.fields[]
                List<Map<String, Object>> fields = (List<Map<String, Object>>) attributes.get("fields");
                if (fields != null && !fields.isEmpty()) {
                    LOGGER.debug("[INLINE-EXTRACT] MultiField has {} nested fields", fields.size());
                    for (Map<String, Object> nestedField : fields) {
                        String nestedName = (String) nestedField.get("name");
                        String nestedType = (String) nestedField.get("fieldType");

                        if (nestedName != null && nestedType != null) {
                            String simpleNestedType = extractSimpleFieldType(nestedType);
                            AIContextVariable nestedVar = new AIContextVariable(nestedName, simpleNestedType);
                            subVars.add(nestedVar);
                            LOGGER.debug("[INLINE-EXTRACT]   Added nested field: {} ({})", nestedName, simpleNestedType);
                        }
                    }
                }
            } else if ("List".equalsIgnoreCase(parentFieldType)) {
                // For List, check if inner type is MultiField
                Map<String, Object> innerField = (Map<String, Object>) attributes.get("field");
                if (innerField != null) {
                    String innerFieldType = (String) innerField.get("fieldType");
                    if (innerFieldType != null) {
                        String simpleInnerType = extractSimpleFieldType(innerFieldType);
                        LOGGER.debug("[INLINE-EXTRACT] List inner type: {}", simpleInnerType);

                        // If inner type is MultiField, we don't add its fields as direct children of the List
                        // The List itself is the variable, and its items will have the MultiField structure
                        // No subfields needed for List in context
                    }
                }
            } else if ("DateTimeRange".equalsIgnoreCase(parentFieldType)) {
                // DateTimeRange has built-in subfields: from, to
                subVars.add(new AIContextVariable("from", "DateTime"));
                subVars.add(new AIContextVariable("to", "DateTime"));
                LOGGER.debug("[INLINE-EXTRACT] Added DateTimeRange subfields: from, to");
            }

        } catch (Exception e) {
            LOGGER.error("[INLINE-EXTRACT] Error building subfields from AI_Assist field: {}", e.getMessage(), e);
        }

        return subVars;
    }
    /**
     * Builds subAIContextVariables list from complex field's subFieldValues map.
     * Handles dot notation (e.g., "customer info.Name") to create nested structures.
     * Supports recursive nesting for complex types like MultiField and DateTimeRange.
     *
     * @param subFieldValues Map of field paths to field data from infoItem
     * @param fieldName Name of the parent field (for logging)
     * @param fieldType Type of the parent field (for logging)
     * @return List of AIContextVariable objects representing field's nested structure
     */
    @SuppressWarnings("unchecked")
    public static List<AIContextVariable> buildSubAIContextVariablesFromSubFieldValues(
            Map<String, Object> subFieldValues, String fieldName, String fieldType) {

        List<AIContextVariable> subVars = new ArrayList<>();
        Map<String, AIContextVariable> processedFields = new LinkedHashMap<>();

        LOGGER.debug("[INLINE-EXTRACT] Building subAIContextVariables for {} '{}' from {} subFieldValues entries",
                fieldType, fieldName, subFieldValues.size());

        // Process all entries in subFieldValues
        for (Map.Entry<String, Object> entry : subFieldValues.entrySet()) {
            String fieldPath = entry.getKey();
            Map<String, Object> fieldData = (Map<String, Object>) entry.getValue();

            LOGGER.debug("[INLINE-EXTRACT]   Processing field path: '{}'", fieldPath);

            // Handle dot notation: "customer info.Name" → parent: "customer info", child: "Name"
            if (fieldPath.contains(".")) {
                String[] parts = fieldPath.split("\\.", 2);
                String parentName = parts[0];
                String childName = parts[1];

                // Get or create parent variable
                AIContextVariable parent = processedFields.get(parentName);
                if (parent == null) {
                    // Detect parent field type
                    String parentType = detectParentFieldType(parentName, subFieldValues);
                    parent = new AIContextVariable(parentName, parentType, new ArrayList<>());
                    processedFields.put(parentName, parent);
                    LOGGER.debug("[INLINE-EXTRACT]     Created parent field: '{}' (type: {})", parentName, parentType);
                } else {
                    // Parent exists but might not have subAIContextVariables initialized
                    // Since there's no setter, we need to recreate the parent with the list
                    if (parent.getSubAIContextVariables() == null) {
                        parent = new AIContextVariable(parent.getName(), parent.getFieldType(), new ArrayList<>());
                        processedFields.put(parentName, parent);
                        LOGGER.debug("[INLINE-EXTRACT]     Recreated parent with subAIContextVariables: '{}'", parentName);
                    }
                }

                // Add child to parent's subAIContextVariables (only if it's a direct child, not nested deeper)
                if (!childName.contains(".")) {
                    String childType = detectFieldTypeFromFieldData(fieldData);
                    AIContextVariable child = new AIContextVariable(childName, childType);
                    parent.getSubAIContextVariables().add(child);
                    LOGGER.debug("[INLINE-EXTRACT]       Added child field: '{}.{}' (type: {})", parentName, childName, childType);
                }
                // If childName contains ".", it will be processed in another iteration
            } else {
                // Top-level field (no dot notation)
                if (!processedFields.containsKey(fieldPath)) {
                    String detectedFieldType = detectFieldTypeFromFieldData(fieldData);
                    AIContextVariable field = new AIContextVariable(fieldPath, detectedFieldType);
                    processedFields.put(fieldPath, field);
                    LOGGER.debug("[INLINE-EXTRACT]     Created top-level field: '{}' (type: {})", fieldPath, detectedFieldType);
                }
            }
        }

        subVars.addAll(processedFields.values());
        LOGGER.info("[INLINE-EXTRACT] Built {} top-level subfields for {} '{}'", subVars.size(), fieldType, fieldName);

        return subVars;
    }

    /**
     * Detects field type from field data in subFieldValues.
     * Uses the yieldValue property to determine the field type.
     *
     * @param fieldData Field data map containing yieldValue
     * @return Simple field type name
     */
    @SuppressWarnings("unchecked")
    public static String detectFieldTypeFromFieldData(Map<String, Object> fieldData) {
        if (fieldData == null) {
            LOGGER.debug("[INLINE-EXTRACT] Field data is null, defaulting to Text");
            return "Text";
        }

        String yieldValue = (String) fieldData.get("yieldValue");
        if (yieldValue != null) {
            LOGGER.debug("[INLINE-EXTRACT] Detected yieldValue: '{}'", yieldValue);

            // Convert yieldValue to simple field type
            if ("?[]".equals(yieldValue)) {
                return "List";
            }
            if (yieldValue.contains("[]")) {
                return "List";
            }
            return extractSimpleFieldType(yieldValue);
        }

        LOGGER.debug("[INLINE-EXTRACT] No yieldValue found, defaulting to Text");
        return "Text"; // Default fallback
    }

    /**
     * Detects parent field type by looking for entries in subFieldValues.
     * Checks if the parent has its own entry to determine its type.
     *
     * @param parentName Name of the parent field
     * @param subFieldValues Map of all subFieldValues
     * @return Field type for the parent
     */
    @SuppressWarnings("unchecked")
    public static String detectParentFieldType(String parentName, Map<String, Object> subFieldValues) {
        // Check if parent has its own entry (e.g., "customer info" or "Delivery Timeline")
        if (subFieldValues.containsKey(parentName)) {
            Map<String, Object> parentData = (Map<String, Object>) subFieldValues.get(parentName);
            String detectedType = detectFieldTypeFromFieldData(parentData);
            LOGGER.debug("[INLINE-EXTRACT] Parent '{}' has own entry, detected type: {}", parentName, detectedType);
            return detectedType;
        }

        // Default to MultiField for parents without their own entry
        LOGGER.debug("[INLINE-EXTRACT] Parent '{}' has no own entry, defaulting to MultiField", parentName);
        return "MultiField";
    }
    /**
     * Builds AIContextVariable for List fields with complex inner types.
     * Extracts nested structure from actions[].itemSubFieldValues for complex inner types
     * like DateTimeRange, DateRange, Entity, or MultiField.
     *
     * @param infoItem The infoItem containing List field data
     * @param fieldName Name of the List field
     * @return AIContextVariable with nested structure for complex inner types
     */
    @SuppressWarnings("unchecked")
    public static AIContextVariable buildVariableFromListField(Map<String, Object> infoItem, String fieldName) {
        LOGGER.info("[INLINE-EXTRACT-LIST] Processing List field '{}' for variable extraction", fieldName);

        // Extract inner field type from field.attributes.field.fieldType
        Map<String, Object> field = (Map<String, Object>) infoItem.get("field");
        if (field == null) {
            LOGGER.warn("[INLINE-EXTRACT-LIST] No field structure found for List '{}', creating simple variable", fieldName);
            return new AIContextVariable(fieldName, "List");
        }

        Map<String, Object> attributes = (Map<String, Object>) field.get("attributes");
        if (attributes == null) {
            LOGGER.warn("[INLINE-EXTRACT-LIST] No attributes found for List '{}', creating simple variable", fieldName);
            return new AIContextVariable(fieldName, "List");
        }

        Map<String, Object> innerField = (Map<String, Object>) attributes.get("field");
        if (innerField == null) {
            LOGGER.warn("[INLINE-EXTRACT-LIST] No inner field found for List '{}', creating simple variable", fieldName);
            return new AIContextVariable(fieldName, "List");
        }

        String innerFieldType = (String) innerField.get("fieldType");
        if (innerFieldType == null) {
            LOGGER.warn("[INLINE-EXTRACT-LIST] No inner fieldType found for List '{}', creating simple variable", fieldName);
            return new AIContextVariable(fieldName, "List");
        }

        // Extract simple type name (e.g., "com.krista.fields.DateTimeRange" -> "DateTimeRange")
        String simpleInnerType = extractSimpleFieldType(innerFieldType);
        LOGGER.info("[INLINE-EXTRACT-LIST] List '{}' has inner type: {}", fieldName, simpleInnerType);

        // Check if inner type is complex (DateTimeRange, DateRange, Entity, MultiField)
        if (!isComplexFieldType(simpleInnerType)) {
            LOGGER.info("[INLINE-EXTRACT-LIST] Inner type '{}' is simple, creating List variable without nested structure", simpleInnerType);
            return new AIContextVariable(fieldName, "List");
        }

        LOGGER.info("[INLINE-EXTRACT-LIST] Inner type '{}' is complex, extracting nested structure from actions", simpleInnerType);

        // Extract structure from first action's itemSubFieldValues
        List<Map<String, Object>> actions = (List<Map<String, Object>>) infoItem.get("actions");
        if (actions == null || actions.isEmpty()) {
            LOGGER.warn("[INLINE-EXTRACT-LIST] No actions found for List '{}', creating simple variable", fieldName);
            return new AIContextVariable(fieldName, "List");
        }

        Map<String, Object> firstAction = actions.get(0);
        Map<String, Object> itemSubFieldValues = (Map<String, Object>) firstAction.get("itemSubFieldValues");

        if (itemSubFieldValues == null || itemSubFieldValues.isEmpty()) {
            LOGGER.warn("[INLINE-EXTRACT-LIST] No itemSubFieldValues in first action for List '{}', creating simple variable", fieldName);
            return new AIContextVariable(fieldName, "List");
        }

        LOGGER.info("[INLINE-EXTRACT-LIST] Found {} subfields in first action for List '{}'", itemSubFieldValues.size(), fieldName);

        // Build subAIContextVariables for the inner complex type's subfields (e.g., from/to for DateTimeRange)
        List<AIContextVariable> innerTypeSubVars = buildSubAIContextVariablesFromSubFieldValues(
                itemSubFieldValues, simpleInnerType, simpleInnerType);

        // Create the inner type variable (e.g., DateTimeRange) with its subfields
        // This creates the proper nested structure: List → DateTimeRange → {from, to}
        AIContextVariable innerTypeVar = new AIContextVariable(simpleInnerType, simpleInnerType, innerTypeSubVars);

        // Create the List variable with the inner type as its single subfield
        List<AIContextVariable> listSubVars = new ArrayList<>();
        listSubVars.add(innerTypeVar);

        LOGGER.info("[INLINE-EXTRACT-LIST] ✓ Built nested structure: List '{}' → {} → {} subfields",
                fieldName, simpleInnerType, innerTypeSubVars.size());

        return new AIContextVariable(fieldName, "List", listSubVars);
    }

    /**
     * Extracts simple field type name from fully qualified class name.
     * Example: "com.krista.fields.Text" → "Text"
     *
     * @param fieldType Fully qualified or simple field type name
     * @return Simple field type name
     */
    public static String extractSimpleFieldType(String fieldType) {
        if (fieldType == null) {
            return null;
        }

        // If it's a fully qualified class name (contains dots), extract the simple name
        if (fieldType.contains(".")) {
            int lastDotIndex = fieldType.lastIndexOf('.');
            return fieldType.substring(lastDotIndex + 1);
        }

        // Already a simple name
        return fieldType;
    }
}

