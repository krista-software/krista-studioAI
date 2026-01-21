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
 * Builder for itemField structures in List fields.
 * Handles itemField generation for List of MultiField, simple List, and List of Entity.
 */
public class ItemFieldBuilder {

    private static final Logger LOGGER = LoggerFactory.getLogger(ItemFieldBuilder.class);

    /**
     * Callback interface for delegating to ManageInfoStepBuilder methods.
     */
    public interface ItemFieldCallback {
        void buildMultiFieldStructure(ObjectNode fieldObj, Map<String, Object> fieldDef);
        void addPickOptionsToAttributes(ObjectNode attributesNode, Map<String, Object> fieldDef);
        void addFieldOptions(ObjectNode fieldObj);
    }

    private final ItemFieldCallback callback;

    public ItemFieldBuilder(ItemFieldCallback callback) {
        this.callback = callback;
    }

    /**
     * Builds itemField for List of MultiField.
     *
     * @param jsonNode         The root JSON node
     * @param fieldDefinitions The field definitions for the MultiField
     */
    @SuppressWarnings("unchecked")
    public void buildItemField(ObjectNode jsonNode, List<Map<String, Object>> fieldDefinitions) {
        ObjectNode itemField = jsonNode.putObject("itemField");
        itemField.put("name", "MultiField");
        itemField.put("fieldType", "com.krista.fields.MultiField");

        ObjectNode attributesNode = itemField.putObject("attributes");
        ArrayNode fieldsArray = attributesNode.putArray("fields");

        for (Map<String, Object> fieldDef : fieldDefinitions) {
            ObjectNode fieldObj = fieldsArray.addObject();
            String fieldName = getStringValue(fieldDef, "name");
            String fieldType = getStringValue(fieldDef, "fieldType");

            fieldObj.put("name", fieldName);
            fieldObj.put("fieldType", KRISTA_FIELD_MAP.get(fieldType));

            // Check if this is a nested MultiField
            if ("MultiField".equalsIgnoreCase(fieldType)) {
                // Handle MultiField with recursive nesting support
                LOGGER.info("Starting recursive MultiField processing for itemField '{}' of type '{}'", fieldName, fieldType);
                callback.buildMultiFieldStructure(fieldObj, fieldDef);
                LOGGER.info("Completed recursive MultiField processing for itemField '{}'", fieldName);
            } else {
                // Regular field - add simple attributes
                ObjectNode fieldAttributesNode = fieldObj.putObject("attributes");
                fieldAttributesNode.put("visualWidth", "S");
                if (fieldType.equalsIgnoreCase("Text") || fieldType.equalsIgnoreCase("Paragraph")) {
                    fieldAttributesNode.put("trim", true);
                }
                // Add options array for PickOne/PickList/Checkboxes fields
                if (fieldType.equalsIgnoreCase("PickOne") ||
                        fieldType.equalsIgnoreCase("PickList") ||
                        fieldType.equalsIgnoreCase("Checkboxes")) {
                    callback.addPickOptionsToAttributes(fieldAttributesNode, fieldDef);
                }
            }

            callback.addFieldOptions(fieldObj);
        }

        callback.addFieldOptions(itemField);
    }

    /**
     * Builds itemField for simple List (List of Text, Number, etc.).
     *
     * @param jsonNode       The root JSON node
     * @param innerFieldType The inner field type of the List
     */
    public void buildItemFieldForSimpleList(ObjectNode jsonNode, String innerFieldType) {
        ObjectNode itemField = jsonNode.putObject("itemField");
        itemField.put("name", innerFieldType != null ? innerFieldType : "Text");
        itemField.put("fieldType", innerFieldType != null ? KRISTA_FIELD_MAP.get(innerFieldType) : "com.krista.fields.Text");

        ObjectNode attributesNode = itemField.putObject("attributes");
        attributesNode.put("visualWidth", "S");
        if ("Text".equalsIgnoreCase(innerFieldType) || "Paragraph".equalsIgnoreCase(innerFieldType)) {
            attributesNode.put("trim", true);
        }

        callback.addFieldOptions(itemField);
    }

    /**
     * Builds itemField for List of Entity.
     * Creates an EntityReference field with entity metadata.
     *
     * @param jsonNode        The root JSON node
     * @param entityName      The entity name
     * @param entitySubFields The entity subfield definitions
     * @param entityMetadata  The entity metadata containing entityId and registry info
     */
    @SuppressWarnings("unchecked")
    public void buildItemFieldForEntity(ObjectNode jsonNode, String entityName, List<Map<String, Object>> entitySubFields, Map<String, Object> entityMetadata) {
        ObjectNode itemField = jsonNode.putObject("itemField");
        itemField.put("name", "EntityReference");
        itemField.put("fieldType", "com.krista.fields.EntityReference");

        // Build EntityReference attributes with entity metadata
        ObjectNode attributesNode = itemField.putObject("attributes");
        attributesNode.put(INVOKE_AS_USER, true);
        attributesNode.put(ALWAYS_SYNTHESIZE_IN_TEST_MODE, true);
        attributesNode.put("visualWidth", "M");

        // Add entityTypeDomain from metadata
        ObjectNode entityTypeDomainNode = attributesNode.putObject(ENTITY_TYPE_DOMAIN);
        entityTypeDomainNode.put(ENTITY_ID, getStringValue(entityMetadata, ENTITY_ID));
        entityTypeDomainNode.put(ENTITY_NAME, entityName);

        // Add registry information
        ObjectNode registryNode = entityTypeDomainNode.putObject(REGISTRY);
        Map<String, Object> registry = (Map<String, Object>) entityMetadata.get(REGISTRY);
        if (registry != null) {
            registryNode.put(ECOSYSTEM_ID, getStringValue(registry, ECOSYSTEM_ID));
            registryNode.put(DOMAIN_ID, getStringValue(registry, DOMAIN_ID));
            // Use invokerId for workspaceEntities, catalogId for entities
            if (registry.containsKey(INVOKER_ID)) {
                registryNode.put(INVOKER_ID, getStringValue(registry, INVOKER_ID));
            } else {
                registryNode.put(CATALOG_ID, getStringValue(registry, CATALOG_ID));
            }
        }

        // Outer invokerId = STORE SOURCE (where to store the entity)
        // ONLY add if user explicitly asked to store in a specific extension (storeInvokerId is set)
        String storeInvokerId = getStringValue(entityMetadata, STORE_INVOKER_ID);
        if (storeInvokerId != null) {
            attributesNode.put(INVOKER_ID, storeInvokerId);
            LOGGER.info("Added store source invokerId: {} for itemField Entity: {}", storeInvokerId, entityName);
        } else {
            LOGGER.debug("No store source specified for itemField Entity: {}, outer invokerId not set", entityName);
        }

        // Build options
        callback.addFieldOptions(itemField);
    }
}

