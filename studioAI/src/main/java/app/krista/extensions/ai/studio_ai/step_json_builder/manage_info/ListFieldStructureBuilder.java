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
import app.krista.extensions.ai.studio_ai.step_json_builder.AttributeRegistry;
import app.krista.extensions.ai.studio_ai.step_json_builder.AttributeValueParser;
import app.krista.extensions.ai.studio_ai.utils.StepUtils;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.utils.StepUtils.findVariableInContext;

/**
 * Utility class for building List field structures in AI Assist mode.
 * Handles nested Lists, Lists of MultiField, Lists of Entity, etc.
 */
public final class ListFieldStructureBuilder {

    private static final Logger LOGGER = LoggerFactory.getLogger(ListFieldStructureBuilder.class);

    private ListFieldStructureBuilder() {
        throw new UnsupportedOperationException("Utility class - cannot be instantiated");
    }

    /**
     * Build List field structure from field definition (fully recursive - handles any nested type).
     *
     * @param field              The field node to populate
     * @param fieldDef           Field definition from LLM
     * @param contextVariables   Available context variables
     * @param identifiedEntities List of identified entities
     * @param optionsSettings    Options settings containing entity metadata
     */
    public static void buildListFieldStructure(
            ObjectNode field,
            Map<String, Object> fieldDef,
            List<AIContextVariable> contextVariables,
            List<Map<String, String>> identifiedEntities,
            Map<String, Object> optionsSettings) {

        if (field == null || fieldDef == null) {
            LOGGER.warn("Null field or fieldDef provided to buildListFieldStructure");
            return;
        }

        String listItemType = FieldStructureBuilder.getStringValue(fieldDef, "listItemType");
        List<Map<String, Object>> listItemFields = FieldStructureBuilder.getListValue(fieldDef, "listItemFields");

        LOGGER.info("buildListFieldStructure: listItemType={}, listItemFields={}",
                listItemType, listItemFields != null ? listItemFields.size() : "null");

        // CRITICAL FIX: For Update operations, if listItemType/listItemFields are not provided,
        // look up the existing context variable structure and use that
        if (FieldStructureBuilder.isNullOrEmpty(listItemType) &&
                (listItemFields == null || listItemFields.isEmpty())) {

            String variableName = FieldStructureBuilder.getStringValue(fieldDef, "variableName");
            if (variableName == null) {
                variableName = FieldStructureBuilder.getStringValue(fieldDef, "fieldName");
            }

            if (variableName != null) {
                LOGGER.info("Looking up context variable '{}' for List field structure", variableName);
                AIContextVariable contextVar = findVariableInContext(variableName, contextVariables);

                if (contextVar != null && "List".equalsIgnoreCase(contextVar.getFieldType())) {
                    LOGGER.info("Found List context variable '{}' - extracting structure from context", variableName);
                    // Extract the inner type from the context variable's subAIContextVariables
                    List<AIContextVariable> subVars = contextVar.getSubAIContextVariables();
                    if (subVars != null && !subVars.isEmpty()) {
                        AIContextVariable innerTypeVar = subVars.get(0);
                        listItemType = innerTypeVar.getFieldType();
                        LOGGER.info("Extracted listItemType '{}' from context variable", listItemType);

                        // For Entity/EntityReference, extract full entity metadata from context and store in fieldDef
                        if (("Entity".equalsIgnoreCase(listItemType) || "EntityReference".equalsIgnoreCase(listItemType))
                                && innerTypeVar.getMetaData() != null) {
                            // Extract full entity metadata using the utility method
                            Map<String, Object> entityMetadata = EntityInfoItemAIAssistBuilder.extractEntityMetadataFromContext(innerTypeVar);
                            if (entityMetadata != null) {
                                // Store the full metadata in fieldDef for later use
                                fieldDef.put("entityMetadata", entityMetadata);
                                Object entityNameObj = entityMetadata.get("entityName");
                                if (entityNameObj != null) {
                                    fieldDef.put("entityName", entityNameObj.toString());
                                    LOGGER.info("Extracted entityName '{}' and full metadata from context variable", entityNameObj);
                                }
                            }
                        }
                    } else {
                        LOGGER.warn("List context variable '{}' has no subAIContextVariables", variableName);
                    }
                }
            }
        }

        // Default to Text if listItemType is still not available
        if (FieldStructureBuilder.isNullOrEmpty(listItemType)) {
            if (listItemFields != null && !listItemFields.isEmpty()) {
                listItemType = "MultiField";
                LOGGER.info("Defaulting listItemType to MultiField (listItemFields present)");
            } else {
                LOGGER.warn("listItemType is null or empty for List field, defaulting to Text");
                listItemType = "Text";
            }
        }

        ObjectNode attributesNode = field.putObject("attributes");
        ObjectNode innerFieldNode = attributesNode.putObject("field");

        // Set basic properties
        innerFieldNode.put("fieldType", FieldStructureBuilder.getKristaFieldType(listItemType));
        innerFieldNode.put("required", listItemFields != null && !listItemFields.isEmpty());
        innerFieldNode.putArray("nlpHints");

        // Apply inner field attributes for simple types (non-Entity, non-MultiField, non-List)
        // Complex types (Entity, MultiField, List) build their own attributes in handleComplexListItemType
        if (!isComplexListItemType(listItemType)) {
            applySimpleInnerFieldAttributes(innerFieldNode, listItemType, fieldDef);
        }

        // For UPDATE operations with MultiField items, extract listItemFields from context if not provided
        if ("MultiField".equalsIgnoreCase(listItemType) && (listItemFields == null || listItemFields.isEmpty())) {
            String variableName = (String) fieldDef.get("variableName");
            if (variableName != null) {
                AIContextVariable listContextVar = StepUtils.findVariableInContext(variableName, contextVariables);
                if (listContextVar != null && listContextVar.getSubAIContextVariables() != null && !listContextVar.getSubAIContextVariables().isEmpty()) {
                    AIContextVariable innerTypeVar = listContextVar.getSubAIContextVariables().get(0);
                    if (innerTypeVar.getSubAIContextVariables() != null && !innerTypeVar.getSubAIContextVariables().isEmpty()) {
                        LOGGER.info("UPDATE operation on List of MultiField '{}', extracting listItemFields from context variable", variableName);
                        listItemFields = PredictionFieldBuilder.convertSubAIContextVariablesToFieldsList(innerTypeVar.getSubAIContextVariables());
                        fieldDef.put("fields", listItemFields); // Store for handleListOfMultiField
                    }
                }
            }
        }

        // Handle complex types recursively
        handleComplexListItemType(innerFieldNode, listItemType, fieldDef, listItemFields,
                contextVariables, identifiedEntities, optionsSettings);
    }

    /**
     * Handle complex list item types (Entity, MultiField, nested List).
     */
    private static void handleComplexListItemType(
            ObjectNode innerFieldNode,
            String listItemType,
            Map<String, Object> fieldDef,
            List<Map<String, Object>> listItemFields,
            List<AIContextVariable> contextVariables,
            List<Map<String, String>> identifiedEntities,
            Map<String, Object> optionsSettings) {

        if ("Entity".equalsIgnoreCase(listItemType) || "EntityReference".equalsIgnoreCase(listItemType)) {
            handleListOfEntity(innerFieldNode, fieldDef, identifiedEntities, optionsSettings);
        } else if ("MultiField".equalsIgnoreCase(listItemType) && listItemFields != null && !listItemFields.isEmpty()) {
            handleListOfMultiField(innerFieldNode, fieldDef, contextVariables, identifiedEntities, optionsSettings);
        } else if ("List".equalsIgnoreCase(listItemType)) {
            handleNestedList(innerFieldNode, listItemFields, contextVariables, identifiedEntities, optionsSettings);
        }
    }

    /**
     * Handle List of Entity.
     */
    @SuppressWarnings("unchecked")
    private static void handleListOfEntity(
            ObjectNode innerFieldNode,
            Map<String, Object> fieldDef,
            List<Map<String, String>> identifiedEntities,
            Map<String, Object> optionsSettings) {

        LOGGER.info("List of Entity detected - enriching with entity metadata");

        // First, check if we have full entity metadata from context variable (UPDATE operations)
        Object entityMetadataObj = fieldDef.get("entityMetadata");
        if (entityMetadataObj instanceof Map) {
            Map<String, Object> entityMetadata = (Map<String, Object>) entityMetadataObj;
            LOGGER.info("Using entity metadata from context variable for UPDATE operation");

            // Build attributes directly using the metadata from context
            ObjectNode attributes = innerFieldNode.putObject("attributes");
            EntityInfoItemAIAssistBuilder.buildEntityAttributes(attributes, entityMetadata);
            return;
        }

        // Fallback: Try to enrich from identifiedEntities (CREATE operations)
        String entityName = FieldStructureBuilder.getStringValue(fieldDef, "entityName");
        if (!FieldStructureBuilder.isNullOrEmpty(entityName)) {
            // Extract invokerId/catalogId/storeInvokerId from LLM response (fieldDef)
            String llmInvokerId = FieldStructureBuilder.getStringValue(fieldDef, "invokerId");
            String llmCatalogId = FieldStructureBuilder.getStringValue(fieldDef, "catalogId");
            String llmStoreInvokerId = FieldStructureBuilder.getStringValue(fieldDef, "storeInvokerId");

            EntityInfoItemAIAssistBuilder.enrichEntityField(innerFieldNode, entityName, identifiedEntities, optionsSettings,
                    llmInvokerId, llmCatalogId, llmStoreInvokerId);
        } else {
            LOGGER.warn("List of Entity missing entityName in fieldDef");
        }
    }

    /**
     * Handle List of MultiField - delegates to PredictionFieldBuilder.buildMultiFieldStructure.
     */
    private static void handleListOfMultiField(
            ObjectNode innerFieldNode,
            Map<String, Object> fieldDef,
            List<AIContextVariable> contextVariables,
            List<Map<String, String>> identifiedEntities,
            Map<String, Object> optionsSettings) {

        LOGGER.info("List of MultiField detected - delegating to PredictionFieldBuilder.buildMultiFieldStructure");
        // Delegate to PredictionFieldBuilder.buildMultiFieldStructure which handles recursive MultiField structures
        PredictionFieldBuilder.buildMultiFieldStructure(innerFieldNode, fieldDef, contextVariables, identifiedEntities, optionsSettings);
    }

    /**
     * Handle nested List (List of List).
     */
    private static void handleNestedList(
            ObjectNode innerFieldNode,
            List<Map<String, Object>> listItemFields,
            List<AIContextVariable> contextVariables,
            List<Map<String, String>> identifiedEntities,
            Map<String, Object> optionsSettings) {

        if (listItemFields == null || listItemFields.isEmpty()) {
            LOGGER.warn("List of List without listItemFields - defaulting inner list to Text");
            Map<String, Object> innerListDef = new java.util.HashMap<>();
            innerListDef.put("listItemType", "Text");
            innerListDef.put("listItemFields", null);
            buildListFieldStructure(innerFieldNode, innerListDef, contextVariables, identifiedEntities, optionsSettings);
            return;
        }

        Map<String, Object> firstField = listItemFields.get(0);
        String innerListItemType = FieldStructureBuilder.getStringValue(firstField, "fieldType");
        Map<String, Object> innerListDef = new java.util.HashMap<>();

        if ("List".equalsIgnoreCase(innerListItemType)) {
            handleNestedListOfList(firstField, innerListDef);
        } else if ("MultiField".equalsIgnoreCase(innerListItemType)) {
            handleNestedListOfMultiField(firstField, innerListDef);
        } else if ("Entity".equalsIgnoreCase(innerListItemType) || "EntityReference".equalsIgnoreCase(innerListItemType)) {
            handleNestedListOfEntity(firstField, innerListDef, innerListItemType);
        } else {
            handleNestedListOfSimpleType(firstField, innerListDef, innerListItemType);
        }

        buildListFieldStructure(innerFieldNode, innerListDef, contextVariables, identifiedEntities, optionsSettings);
    }

    private static void handleNestedListOfList(Map<String, Object> firstField, Map<String, Object> innerListDef) {
        String nestedListItemType = FieldStructureBuilder.getStringValue(firstField, "listItemType");
        if (!FieldStructureBuilder.isNullOrEmpty(nestedListItemType)) {
            innerListDef.put("listItemType", nestedListItemType);
            LOGGER.info("Nested List has listItemType: {}", nestedListItemType);
        } else {
            innerListDef.put("listItemType", "List");
            LOGGER.warn("Nested List missing listItemType - using 'List'");
        }

        List<Map<String, Object>> nestedListItemFields = FieldStructureBuilder.getListValue(firstField, "listItemFields");
        if (nestedListItemFields != null && !nestedListItemFields.isEmpty()) {
            innerListDef.put("listItemFields", nestedListItemFields);
            LOGGER.info("Propagating nested listItemFields: {} items", nestedListItemFields.size());
        } else {
            innerListDef.put("listItemFields", null);
            LOGGER.warn("Nested List has no listItemFields - will default to Text");
        }

        String nestedEntityName = FieldStructureBuilder.getStringValue(firstField, "entityName");
        if (!FieldStructureBuilder.isNullOrEmpty(nestedEntityName)) {
            innerListDef.put("entityName", nestedEntityName);
            LOGGER.info("Propagating entityName for nested List of Entity: {}", nestedEntityName);

            // Also propagate invokerId/catalogId/storeInvokerId for nested List of Entity
            String invokerId = FieldStructureBuilder.getStringValue(firstField, "invokerId");
            String catalogId = FieldStructureBuilder.getStringValue(firstField, "catalogId");
            String storeInvokerId = FieldStructureBuilder.getStringValue(firstField, "storeInvokerId");

            if (!FieldStructureBuilder.isNullOrEmpty(invokerId)) {
                innerListDef.put("invokerId", invokerId);
            }
            if (!FieldStructureBuilder.isNullOrEmpty(catalogId)) {
                innerListDef.put("catalogId", catalogId);
            }
            if (!FieldStructureBuilder.isNullOrEmpty(storeInvokerId)) {
                innerListDef.put("storeInvokerId", storeInvokerId);
            }
        }
    }

    private static void handleNestedListOfMultiField(Map<String, Object> firstField, Map<String, Object> innerListDef) {
        innerListDef.put("listItemType", "MultiField");
        List<Map<String, Object>> nestedFields = FieldStructureBuilder.getListValue(firstField, "fields");
        if (nestedFields == null) {
            nestedFields = FieldStructureBuilder.getListValue(firstField, "listItemFields");
        }
        if (nestedFields != null && !nestedFields.isEmpty()) {
            innerListDef.put("listItemFields", nestedFields);
            LOGGER.info("Propagating nested fields for MultiField: {} items", nestedFields.size());
        } else {
            innerListDef.put("listItemFields", null);
        }
    }

    private static void handleNestedListOfEntity(Map<String, Object> firstField, Map<String, Object> innerListDef, String innerListItemType) {
        innerListDef.put("listItemType", innerListItemType);
        String nestedEntityName = FieldStructureBuilder.getStringValue(firstField, "entityName");
        if (!FieldStructureBuilder.isNullOrEmpty(nestedEntityName)) {
            innerListDef.put("entityName", nestedEntityName);
            LOGGER.info("Propagating entityName for List of Entity: {}", nestedEntityName);
        } else {
            LOGGER.warn("Entity item missing entityName in nested List");
        }

        // Propagate invokerId/catalogId/storeInvokerId from LLM response
        String invokerId = FieldStructureBuilder.getStringValue(firstField, "invokerId");
        String catalogId = FieldStructureBuilder.getStringValue(firstField, "catalogId");
        String storeInvokerId = FieldStructureBuilder.getStringValue(firstField, "storeInvokerId");

        if (!FieldStructureBuilder.isNullOrEmpty(invokerId)) {
            innerListDef.put("invokerId", invokerId);
            LOGGER.info("Propagating invokerId for List of Entity: {}", invokerId);
        }
        if (!FieldStructureBuilder.isNullOrEmpty(catalogId)) {
            innerListDef.put("catalogId", catalogId);
            LOGGER.info("Propagating catalogId for List of Entity: {}", catalogId);
        }
        if (!FieldStructureBuilder.isNullOrEmpty(storeInvokerId)) {
            innerListDef.put("storeInvokerId", storeInvokerId);
            LOGGER.info("Propagating storeInvokerId for List of Entity: {}", storeInvokerId);
        }

        innerListDef.put("listItemFields", null);
    }

    private static void handleNestedListOfSimpleType(Map<String, Object> firstField, Map<String, Object> innerListDef, String innerListItemType) {
        innerListDef.put("listItemType", innerListItemType);
        innerListDef.put("listItemFields", null);

        if ("PickOne".equalsIgnoreCase(innerListItemType) ||
                "PickList".equalsIgnoreCase(innerListItemType) ||
                "Checkboxes".equalsIgnoreCase(innerListItemType)) {
            Object options = firstField.get("options");
            if (options != null) {
                innerListDef.put("options", options);
                LOGGER.info("Propagating options for nested {} field", innerListItemType);
            }
        }
    }

    /**
     * Checks if the list item type is a complex type that builds its own attributes.
     */
    private static boolean isComplexListItemType(String listItemType) {
        return "Entity".equalsIgnoreCase(listItemType) ||
                "EntityReference".equalsIgnoreCase(listItemType) ||
                "MultiField".equalsIgnoreCase(listItemType) ||
                "List".equalsIgnoreCase(listItemType);
    }

    /**
     * Applies attributes for simple List inner field types (Text, Number, Date, etc.).
     * Follows the same pattern as PredictionFieldBuilder.buildSimpleField() and
     * ListFieldBuilder.buildRegularListField() in FIELD_CONTEXT mode.
     */
    @SuppressWarnings("unchecked")
    private static void applySimpleInnerFieldAttributes(ObjectNode innerFieldNode, String listItemType,
                                                         Map<String, Object> fieldDef) {
        ObjectNode innerAttributes = innerFieldNode.putObject("attributes");

        // 1. Type-specific defaults
        innerAttributes.put("visualWidth", "S");
        if ("Text".equalsIgnoreCase(listItemType) || "Paragraph".equalsIgnoreCase(listItemType)) {
            innerAttributes.put("trim", true);
        }

        // Date-related type defaults
        if (listItemType != null) {
            switch (listItemType) {
                case "Date":
                    innerAttributes.put("includeTimeOfDay", true);
                    innerAttributes.put("allowPast", true);
                    innerAttributes.put("allowToday", true);
                    innerAttributes.put("allowFuture", true);
                    break;
                case "DateRange":
                    innerAttributes.put("allowPast", true);
                    innerAttributes.put("allowToday", true);
                    innerAttributes.put("allowFuture", true);
                    innerAttributes.put("defaultTimeSpan", 1);
                    break;
                case "DateTimeRange":
                    innerAttributes.put("allowPast", true);
                    innerAttributes.put("allowFuture", true);
                    innerAttributes.put("defaultTimeSpan", 1);
                    break;
                default:
                    break;
            }
        }

        // 2. Extract and apply LLM-provided inner-field attributes
        Object attrsObj = fieldDef.get("attributes");
        if (attrsObj instanceof Map) {
            Map<String, Object> customAttrs = (Map<String, Object>) attrsObj;
            AttributeRegistry registry = AttributeRegistry.getInstance();
            for (Map.Entry<String, Object> entry : customAttrs.entrySet()) {
                if (registry.isAttributeSupported(listItemType, entry.getKey())) {
                    String expectedType = registry.getAttributeType(listItemType, entry.getKey());
                    Object parsed = AttributeValueParser.parseAttributeValue(entry.getKey(), entry.getValue(), expectedType);
                    if (parsed != null) {
                        innerAttributes.putPOJO(entry.getKey(), parsed);
                        LOGGER.info("Applied inner-field attribute '{}' = {} for List inner type '{}'",
                                entry.getKey(), parsed, listItemType);
                    }
                } else {
                    LOGGER.warn("Inner-field attribute '{}' not supported for type '{}' - skipping",
                            entry.getKey(), listItemType);
                }
            }
        }

        // 3. Apply tooltip and visualWidth overrides
        String tooltip = FieldStructureBuilder.getStringValue(fieldDef, "tooltip");
        if (tooltip != null && !tooltip.isBlank()) {
            innerAttributes.put("toolTip", tooltip);
        }
        String visualWidth = FieldStructureBuilder.getStringValue(fieldDef, "visualWidth");
        if (visualWidth != null && !visualWidth.isBlank()) {
            innerAttributes.put("visualWidth", visualWidth);
        }

        // 4. Add pick options for PickOne/PickList/Checkboxes
        if ("PickOne".equalsIgnoreCase(listItemType) ||
                "PickList".equalsIgnoreCase(listItemType) ||
                "Checkboxes".equalsIgnoreCase(listItemType)) {
            Object options = fieldDef.get("options");
            if (options instanceof List) {
                com.fasterxml.jackson.databind.node.ArrayNode optionsArray = innerAttributes.putArray("options");
                for (Object opt : (List<?>) options) {
                    optionsArray.add(opt.toString());
                }
            }
        }
    }
}

