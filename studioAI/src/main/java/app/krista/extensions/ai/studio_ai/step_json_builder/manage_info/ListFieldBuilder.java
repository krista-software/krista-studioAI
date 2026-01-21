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
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.Constants.*;
import static app.krista.extensions.ai.studio_ai.constants.KristaFieldTypeMap.KRISTA_FIELD_MAP;
import static app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.ManageInfoUtils.*;

/**
 * Builder class for handling List field operations in ManageInfo step.
 * Extracts List-related building logic from ManageInfoStepBuilder.
 * 
 * This class handles:
 * - Building regular List field structures
 * - Building List of MultiField structures  
 * - Building List of Entity structures
 */
public class ListFieldBuilder {

    private static final Logger LOGGER = LoggerFactory.getLogger(ListFieldBuilder.class);

    /**
     * Callback interface for methods that need to delegate back to ManageInfoStepBuilder.
     * This allows ListFieldBuilder to call methods that haven't been extracted yet.
     */
    public interface ListFieldCallback {
        void buildMultiFieldStructure(ObjectNode fieldObj, Map<String, Object> fieldDef);
        void buildListOfMultiFieldActions(ObjectNode jsonNode, Map<String, Object> infoItem, List<Map<String, Object>> fieldDefinitions);
        void buildListOfEntityActions(ObjectNode jsonNode, Map<String, Object> infoItem, List<Map<String, Object>> entitySubFields);
        void buildListActions(ObjectNode jsonNode, Map<String, Object> infoItem, String innerFieldType);
        void buildItemField(ObjectNode jsonNode, List<Map<String, Object>> fieldDefinitions);
        void buildItemFieldForSimpleList(ObjectNode jsonNode, String innerFieldType);
        void buildItemFieldForEntity(ObjectNode jsonNode, String entityName, List<Map<String, Object>> entitySubFields, Map<String, Object> entityMetadata);
        String detectEntityFromContextVariable(String fieldName, List<AIContextVariable> contextVariables, Map<String, Object> optionsSettings);
        Map<String, Object> extractEntityMetadataFromOptionsSettings(String entityName, Map<String, Object> optionsSettings);
        Map<String, Object> extractEntityMetadataFromContextVariable(String fieldName, List<AIContextVariable> contextVariables);
    }

    private final ListFieldCallback callback;

    public ListFieldBuilder(ListFieldCallback callback) {
        this.callback = callback;
    }

    /**
     * Main entry point for building List field structures.
     * Routes to appropriate builder based on innerFieldType.
     */
    public void buildListField(ObjectNode fieldNode, ObjectNode jsonNode, Map<String, Object> infoItem,
                               List<Map<String, Object>> identifiedEntities, Map<String, Object> optionsSettings,
                               List<AIContextVariable> contextVariables) {
        String innerFieldType = getStringValue(infoItem, "innerFieldType");
        Object innerFieldTypeObj = infoItem.get("innerFieldType");

        if (innerFieldTypeObj instanceof Map) {
            @SuppressWarnings("unchecked")
            Map<String, Object> innerFieldTypeMap = (Map<String, Object>) innerFieldTypeObj;
            String fieldTypeInMap = getStringValue(innerFieldTypeMap, "fieldType");

            // Check if this is a PickOne/PickList/Checkboxes with options (not a MultiField/Entity)
            if (isPickTypeField(fieldTypeInMap)) {
                LOGGER.info("Detected List of {} with options - routing to buildListWithPickOptions", fieldTypeInMap);
                buildListWithPickOptions(fieldNode, jsonNode, infoItem, innerFieldTypeMap, fieldTypeInMap);
            } else {
                // This is a MultiField or Entity
                buildListOfMultiField(fieldNode, jsonNode, infoItem, innerFieldTypeMap,
                        identifiedEntities, optionsSettings, contextVariables);
            }
        } else {
            buildRegularListField(fieldNode, jsonNode, infoItem, innerFieldType);
        }
    }

    /**
     * Checks if the field type is PickOne, PickList, or Checkboxes.
     */
    private boolean isPickTypeField(String fieldType) {
        if (fieldType == null) {
            return false;
        }
        return "PickOne".equalsIgnoreCase(fieldType) ||
               "PickList".equalsIgnoreCase(fieldType) ||
               "Checkboxes".equalsIgnoreCase(fieldType);
    }

    /**
     * Builds a List field with PickOne/PickList/Checkboxes inner type that has options.
     * Handles LLM responses where innerFieldType is a Map with fieldType and options.
     */
    public void buildListWithPickOptions(ObjectNode fieldNode, ObjectNode jsonNode, Map<String, Object> infoItem,
                                         Map<String, Object> innerFieldTypeMap, String fieldType) {
        LOGGER.info("Building List of {} with options", fieldType);

        ObjectNode attributesNode = fieldNode.putObject("attributes");
        ObjectNode innerFieldNode = attributesNode.putObject("field");

        innerFieldNode.put("fieldType", KRISTA_FIELD_MAP.get(fieldType));
        innerFieldNode.putNull("defaultValue");
        innerFieldNode.put("required", true);
        innerFieldNode.putArray("nlpHints");

        ObjectNode innerAttributesNode = innerFieldNode.putObject("attributes");
        innerAttributesNode.put("visualWidth", "S");

        // Add options array from innerFieldTypeMap
        addPickOptionsToAttributes(innerAttributesNode, innerFieldTypeMap);

        addFieldOptions(innerFieldNode);

        boolean requiredValue = getRequiredValue(infoItem);
        addFieldOptions(fieldNode, requiredValue);

        jsonNode.putObject("parentMap");
        jsonNode.put("allowSystemDelete", false);

        callback.buildListActions(jsonNode, infoItem, fieldType);
        buildItemFieldForPickList(jsonNode, fieldType, innerFieldTypeMap);

        LOGGER.info("Successfully completed List of {} with options", fieldType);
    }

    /**
     * Builds itemField for List of PickOne/PickList/Checkboxes with options.
     */
    private void buildItemFieldForPickList(ObjectNode jsonNode, String fieldType, Map<String, Object> innerFieldTypeMap) {
        ObjectNode itemField = jsonNode.putObject("itemField");

        // Get the Krista field type (e.g., "com.krista.fields.Checkboxes")
        String kristaFieldType = KRISTA_FIELD_MAP.get(fieldType);

        // Extract the simple name from the Krista field type (e.g., "Checkboxes" from "com.krista.fields.Checkboxes")
        String simpleName = kristaFieldType != null && kristaFieldType.contains(".")
            ? kristaFieldType.substring(kristaFieldType.lastIndexOf('.') + 1)
            : fieldType;

        itemField.put("name", simpleName);
        itemField.put("fieldType", kristaFieldType);

        ObjectNode attributesNode = itemField.putObject("attributes");
        attributesNode.put("visualWidth", "S");

        // Add options array from innerFieldTypeMap
        addPickOptionsToAttributes(attributesNode, innerFieldTypeMap);

        addFieldOptions(itemField);
    }

    /**
     * Builds a regular List field with simple inner type (Text, Number, etc.).
     */
    public void buildRegularListField(ObjectNode fieldNode, ObjectNode jsonNode, Map<String, Object> infoItem, String innerFieldType) {
        ObjectNode attributesNode = fieldNode.putObject("attributes");
        ObjectNode innerFieldNode = attributesNode.putObject("field");

        innerFieldNode.put("fieldType", innerFieldType != null ? KRISTA_FIELD_MAP.get(innerFieldType) : "com.krista.fields.Text");
        innerFieldNode.put("required", true);
        innerFieldNode.putArray("nlpHints");

        if ("MultiField".equalsIgnoreCase(innerFieldType)) {
            ObjectNode innerAttributesNode = innerFieldNode.putObject("attributes");
            innerAttributesNode.putArray("fields");
        } else {
            ObjectNode innerAttributesNode = innerFieldNode.putObject("attributes");
            innerAttributesNode.put("visualWidth", "S");
            if ("Text".equalsIgnoreCase(innerFieldType) || "Paragraph".equalsIgnoreCase(innerFieldType)) {
                innerAttributesNode.put("trim", true);
            }

            // Add options array for PickOne/PickList/Checkboxes fields
            if (isPickTypeField(innerFieldType)) {
                addPickOptionsToAttributes(innerAttributesNode, infoItem);
            }
        }

        addFieldOptions(innerFieldNode);

        boolean requiredValue = getRequiredValue(infoItem);
        addFieldOptions(fieldNode, requiredValue);

        jsonNode.putObject("parentMap");
        jsonNode.put("allowSystemDelete", false);

        callback.buildListActions(jsonNode, infoItem, innerFieldType);
        callback.buildItemFieldForSimpleList(jsonNode, innerFieldType);
    }

    /**
     * Builds a List of MultiField structure.
     * Routes to buildListOfEntity if innerFieldType is Entity.
     */
    @SuppressWarnings("unchecked")
    public void buildListOfMultiField(ObjectNode fieldNode, ObjectNode jsonNode, Map<String, Object> infoItem,
                                      Map<String, Object> innerFieldTypeObj,
                                      List<Map<String, Object>> identifiedEntities, Map<String, Object> optionsSettings,
                                      List<AIContextVariable> contextVariables) {
        String innerFieldTypeValue = getStringValue(innerFieldTypeObj, "fieldType");
        if ("Entity".equalsIgnoreCase(innerFieldTypeValue)) {
            LOGGER.info("Detected List of Entity - routing to buildListOfEntity");
            buildListOfEntity(fieldNode, jsonNode, infoItem, innerFieldTypeObj, identifiedEntities, optionsSettings, contextVariables);
            return;
        }

        LOGGER.info("Building List of MultiField structure");

        ObjectNode attributesNode = fieldNode.putObject("attributes");
        ObjectNode innerFieldNode = attributesNode.putObject("field");

        innerFieldNode.put("fieldType", "com.krista.fields.MultiField");
        innerFieldNode.put("required", true);
        innerFieldNode.putArray("nlpHints");

        ObjectNode innerAttributesNode = innerFieldNode.putObject("attributes");
        ArrayNode fieldsArray = innerAttributesNode.putArray("fields");

        List<Map<String, Object>> fieldDefinitions = (List<Map<String, Object>>) innerFieldTypeObj.get("innerFieldType");

        if (fieldDefinitions == null || fieldDefinitions.isEmpty()) {
            LOGGER.warn("No field definitions found for List of MultiField - creating empty structure");
        } else {
            LOGGER.info("Processing {} field definitions for List of MultiField", fieldDefinitions.size());
        }

        processFieldDefinitions(fieldsArray, fieldDefinitions);

        addFieldOptions(innerFieldNode);

        boolean requiredValue = getRequiredValue(infoItem);
        addFieldOptions(fieldNode, requiredValue);

        jsonNode.putObject("parentMap");
        jsonNode.put("allowSystemDelete", false);

        callback.buildListOfMultiFieldActions(jsonNode, infoItem, fieldDefinitions);
        callback.buildItemField(jsonNode, fieldDefinitions);

        LOGGER.info("Successfully completed List of MultiField structure with {} field definitions",
                fieldDefinitions != null ? fieldDefinitions.size() : 0);
    }

    /**
     * Processes field definitions for List of MultiField.
     * Handles nested List, MultiField, and regular field types.
     */
    @SuppressWarnings("unchecked")
    private void processFieldDefinitions(ArrayNode fieldsArray, List<Map<String, Object>> fieldDefinitions) {
        if (fieldDefinitions == null) return;

        for (int i = 0; i < fieldDefinitions.size(); i++) {
            Map<String, Object> fieldDef = fieldDefinitions.get(i);

            if (fieldDef == null) {
                LOGGER.warn("Skipping null field definition at index {} in List of MultiField", i);
                continue;
            }

            ObjectNode fieldObj = fieldsArray.addObject();
            String fieldName = getStringValue(fieldDef, "name");
            String fieldType = getStringValue(fieldDef, "fieldType");

            if (fieldName == null || fieldName.trim().isEmpty()) {
                LOGGER.warn("Field definition at index {} has null/empty name, using default", i);
                fieldName = "field" + i;
            }
            if (fieldType == null || fieldType.trim().isEmpty()) {
                LOGGER.warn("Field definition '{}' at index {} has null/empty fieldType, defaulting to Text", fieldName, i);
                fieldType = "Text";
            }

            LOGGER.debug("Processing field definition [{}/{}]: name='{}', type='{}'", i + 1, fieldDefinitions.size(), fieldName, fieldType);

            fieldObj.put("name", fieldName);
            fieldObj.put("fieldType", KRISTA_FIELD_MAP.get(fieldType));

            if ("List".equalsIgnoreCase(fieldType)) {
                processNestedListField(fieldObj, fieldDef);
            } else if ("MultiField".equalsIgnoreCase(fieldType)) {
                LOGGER.info("Starting recursive MultiField processing for field '{}' of type '{}'", fieldName, fieldType);
                callback.buildMultiFieldStructure(fieldObj, fieldDef);
                LOGGER.info("Completed recursive MultiField processing for field '{}'", fieldName);
            } else {
                processRegularField(fieldObj, fieldType, fieldDef);
            }

            addFieldOptions(fieldObj);
        }
    }

    /**
     * Processes a nested List field within a MultiField.
     */
    @SuppressWarnings("unchecked")
    private void processNestedListField(ObjectNode fieldObj, Map<String, Object> fieldDef) {
        ObjectNode fieldAttributesNode = fieldObj.putObject("attributes");
        ObjectNode nestedInnerFieldNode = fieldAttributesNode.putObject("field");

        Object nestedInnerFieldTypeObj = fieldDef.get("innerFieldType");

        if (nestedInnerFieldTypeObj instanceof Map) {
            Map<String, Object> nestedInnerFieldTypeMap = (Map<String, Object>) nestedInnerFieldTypeObj;
            String nestedFieldType = getStringValue(nestedInnerFieldTypeMap, "fieldType");

            nestedInnerFieldNode.put("fieldType", KRISTA_FIELD_MAP.get(nestedFieldType));
            nestedInnerFieldNode.put("required", true);
            nestedInnerFieldNode.putArray("nlpHints");

            ObjectNode nestedInnerAttributesNode = nestedInnerFieldNode.putObject("attributes");
            ArrayNode nestedFieldsArray = nestedInnerAttributesNode.putArray("fields");

            List<Map<String, Object>> nestedFieldDefinitions = (List<Map<String, Object>>) nestedInnerFieldTypeMap.get("innerFieldType");

            if (nestedFieldDefinitions != null) {
                for (Map<String, Object> nestedFieldDef : nestedFieldDefinitions) {
                    ObjectNode nestedFieldObj = nestedFieldsArray.addObject();
                    String nestedFieldName = getStringValue(nestedFieldDef, "name");
                    String nestedFieldType2 = getStringValue(nestedFieldDef, "fieldType");

                    nestedFieldObj.put("name", nestedFieldName);
                    nestedFieldObj.put("fieldType", KRISTA_FIELD_MAP.get(nestedFieldType2));

                    ObjectNode nestedFieldAttributesNode = nestedFieldObj.putObject("attributes");
                    nestedFieldAttributesNode.put("visualWidth", "S");
                    if (nestedFieldType2.equalsIgnoreCase("Text") || nestedFieldType2.equalsIgnoreCase("Paragraph")) {
                        nestedFieldAttributesNode.put("trim", true);
                    }

                    addFieldOptions(nestedFieldObj);
                }
            }

            addFieldOptions(nestedInnerFieldNode);
        } else {
            String nestedListItemType = getStringValue(fieldDef, "innerFieldType");
            if (nestedListItemType == null || nestedListItemType.trim().isEmpty()) {
                LOGGER.error("CRITICAL: List field '{}' is missing innerFieldType. Defaulting to Text.", getStringValue(fieldDef, "name"));
                nestedListItemType = "Text";
            }
            String kristaFieldType = KRISTA_FIELD_MAP.get(nestedListItemType);
            if (kristaFieldType == null) {
                LOGGER.error("CRITICAL: Unknown field type '{}' for List field '{}'. Defaulting to Text.", nestedListItemType, getStringValue(fieldDef, "name"));
                kristaFieldType = "com.krista.fields.Text";
            }
            nestedInnerFieldNode.put("fieldType", kristaFieldType);
            nestedInnerFieldNode.put("required", false);
            nestedInnerFieldNode.putArray("nlpHints");

            ObjectNode nestedInnerAttributesNode = nestedInnerFieldNode.putObject("attributes");
            nestedInnerAttributesNode.put("visualWidth", "S");
            if ("Text".equalsIgnoreCase(nestedListItemType) || "Paragraph".equalsIgnoreCase(nestedListItemType)) {
                nestedInnerAttributesNode.put("trim", true);
            }

            addFieldOptions(nestedInnerFieldNode, false);
        }
    }

    /**
     * Processes a regular (non-List, non-MultiField) field.
     */
    private void processRegularField(ObjectNode fieldObj, String fieldType, Map<String, Object> fieldDef) {
        ObjectNode fieldAttributesNode = fieldObj.putObject("attributes");
        fieldAttributesNode.put("visualWidth", "S");
        if (fieldType.equalsIgnoreCase("Text") || fieldType.equalsIgnoreCase("Paragraph")) {
            fieldAttributesNode.put("trim", true);
        }
        if (fieldType.equalsIgnoreCase("PickOne") ||
                fieldType.equalsIgnoreCase("PickList") ||
                fieldType.equalsIgnoreCase("Checkboxes")) {
            addPickOptionsToAttributes(fieldAttributesNode, fieldDef);
        }
    }

    /**
     * Builds a List of Entity field structure.
     * Handles LLM responses where innerFieldType is a Map with fieldType="Entity".
     */
    @SuppressWarnings("unchecked")
    public void buildListOfEntity(ObjectNode fieldNode, ObjectNode jsonNode, Map<String, Object> infoItem,
                                  Map<String, Object> innerFieldTypeObj,
                                  List<Map<String, Object>> identifiedEntities, Map<String, Object> optionsSettings,
                                  List<AIContextVariable> contextVariables) {
        LOGGER.info("Building List of Entity structure");

        String entityName = getStringValue(innerFieldTypeObj, ENTITY_NAME);
        if (entityName == null || entityName.trim().isEmpty()) {
            entityName = getStringValue(innerFieldTypeObj, "name");
        }
        List<Map<String, Object>> entitySubFields = (List<Map<String, Object>>) innerFieldTypeObj.get("innerFieldType");

        String operationType = getStringValue(infoItem, "operationType");
        String fieldName = getStringValue(infoItem, "fieldName");
        Map<String, Object> entityMetadata = null;

        if ((entityName == null || entityName.trim().isEmpty()) &&
                ("Update".equalsIgnoreCase(operationType) || "Delete".equalsIgnoreCase(operationType))) {
            LOGGER.info("Entity name not in LLM response for {} operation - attempting to detect entity", operationType);

            if (identifiedEntities != null && !identifiedEntities.isEmpty()) {
                Map<String, Object> identifiedEntity = identifiedEntities.get(0);
                entityName = (String) identifiedEntity.get(ENTITY_NAME);
                LOGGER.info("Extracted entity name from identifiedEntities: {}", entityName);
            }

            if ((entityName == null || entityName.trim().isEmpty()) && contextVariables != null && optionsSettings != null) {
                LOGGER.info("No identifiedEntities - detecting entity from context variable fields");
                entityName = callback.detectEntityFromContextVariable(fieldName, contextVariables, optionsSettings);
                if (entityName != null) {
                    LOGGER.info("Detected entity from context variable field matching: {}", entityName);

                    // For UPDATE/DELETE: Extract entity metadata from context variable's inner EntityReference
                    LOGGER.info("{} operation: Extracting entity metadata from context variable", operationType);
                    entityMetadata = callback.extractEntityMetadataFromContextVariable(fieldName, contextVariables);
                    if (entityMetadata != null) {
                        LOGGER.info("Successfully extracted entity metadata from context variable for {} operation", operationType);
                    } else {
                        LOGGER.warn("Failed to extract entity metadata from context variable, will fall back to optionsSettings");
                    }
                }
            }
        }

        if (entityName == null || entityName.trim().isEmpty()) {
            LOGGER.error("Entity name is null or empty in List of Entity - cannot build structure");
            throw new IllegalArgumentException("Entity name is required for List of Entity");
        }

        LOGGER.info("Building List of Entity for entity: {}, with {} subfields",
                entityName, entitySubFields != null ? entitySubFields.size() : 0);

        // If metadata not extracted from context (UPDATE/DELETE), fall back to optionsSettings (CREATE)
        if (entityMetadata == null && optionsSettings != null) {
            LOGGER.info("Extracting entity metadata from optionsSettings for entity: {}", entityName);
            entityMetadata = callback.extractEntityMetadataFromOptionsSettings(entityName, optionsSettings);
        }

        if (entityMetadata == null) {
            LOGGER.error("Entity metadata not found for entity: {} in optionsSettings", entityName);
            throw new IllegalArgumentException("Entity metadata not found for: " + entityName);
        }

        LOGGER.info("Found entity metadata for: {} with entityId: {}",
                entityName, getStringValue(entityMetadata, ENTITY_ID));

        buildEntityReferenceStructure(fieldNode, jsonNode, infoItem, entityName, entitySubFields, entityMetadata);
    }

    /**
     * Builds the EntityReference structure for List of Entity.
     */
    @SuppressWarnings("unchecked")
    private void buildEntityReferenceStructure(ObjectNode fieldNode, ObjectNode jsonNode, Map<String, Object> infoItem,
                                               String entityName, List<Map<String, Object>> entitySubFields,
                                               Map<String, Object> entityMetadata) {
        ObjectNode attributesNode = fieldNode.putObject("attributes");
        ObjectNode innerFieldNode = attributesNode.putObject("field");

        innerFieldNode.put("fieldType", "com.krista.fields.EntityReference");
        innerFieldNode.put("required", true);
        innerFieldNode.putArray("nlpHints");

        ObjectNode innerAttributesNode = innerFieldNode.putObject("attributes");
        innerAttributesNode.put(INVOKE_AS_USER, true);
        innerAttributesNode.put(ALWAYS_SYNTHESIZE_IN_TEST_MODE, true);
        innerAttributesNode.put("visualWidth", "M");

        ObjectNode entityTypeDomainNode = innerAttributesNode.putObject(ENTITY_TYPE_DOMAIN);
        entityTypeDomainNode.put(ENTITY_ID, getStringValue(entityMetadata, ENTITY_ID));
        entityTypeDomainNode.put(ENTITY_NAME, entityName);

        ObjectNode registryNode = entityTypeDomainNode.putObject(REGISTRY);
        Map<String, Object> registry = (Map<String, Object>) entityMetadata.get(REGISTRY);
        if (registry != null) {
            registryNode.put(ECOSYSTEM_ID, getStringValue(registry, ECOSYSTEM_ID));
            registryNode.put(DOMAIN_ID, getStringValue(registry, DOMAIN_ID));
            if (registry.containsKey(INVOKER_ID)) {
                registryNode.put(INVOKER_ID, getStringValue(registry, INVOKER_ID));
            } else {
                registryNode.put(CATALOG_ID, getStringValue(registry, CATALOG_ID));
            }
        }

        String storeInvokerId = getStringValue(entityMetadata, STORE_INVOKER_ID);
        if (storeInvokerId != null) {
            innerAttributesNode.put(INVOKER_ID, storeInvokerId);
            LOGGER.info("Added store source invokerId: {} for List<Entity>: {}", storeInvokerId, entityName);
        } else {
            LOGGER.debug("No store source specified for List<Entity>: {}, outer invokerId not set", entityName);
        }

        addFieldOptions(innerFieldNode);

        boolean requiredValue = getRequiredValue(infoItem);
        addFieldOptions(fieldNode, requiredValue);

        jsonNode.putObject("parentMap");
        jsonNode.put("allowSystemDelete", false);

        callback.buildListOfEntityActions(jsonNode, infoItem, entitySubFields);
        callback.buildItemFieldForEntity(jsonNode, entityName, entitySubFields, entityMetadata);

        LOGGER.info("Successfully completed List of Entity structure");
    }
}

