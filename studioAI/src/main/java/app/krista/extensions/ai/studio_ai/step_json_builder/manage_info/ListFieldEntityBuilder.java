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
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.Constants.*;
import static app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.ManageInfoUtils.*;

/**
 * Utility class for building List fields with Entity inner type.
 */
public class ListFieldEntityBuilder {

    private static final Logger LOGGER = LoggerFactory.getLogger(ListFieldEntityBuilder.class);

    private ListFieldEntityBuilder() {
        // Utility class - prevent instantiation
    }

    /**
     * Builds a List of Entity field structure.
     */
    @SuppressWarnings("unchecked")
    public static void buildListOfEntity(ObjectNode fieldNode, ObjectNode jsonNode, Map<String, Object> infoItem,
                                         Map<String, Object> innerFieldTypeObj,
                                         List<Map<String, Object>> identifiedEntities, Map<String, Object> optionsSettings,
                                         List<AIContextVariable> contextVariables,
                                         ListFieldBuilder.ListFieldCallback callback) {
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

            String llmInvokerId = getStringValue(infoItem, INVOKER_ID);
            String llmCatalogId = getStringValue(infoItem, CATALOG_ID);
            String llmStoreInvokerId = getStringValue(infoItem, STORE_INVOKER_ID);

            if (llmInvokerId != null || llmCatalogId != null || llmStoreInvokerId != null) {
                LOGGER.info("LLM provided entity source selection - invokerId: {}, catalogId: {}, storeInvokerId: {}",
                        llmInvokerId, llmCatalogId, llmStoreInvokerId);

                Map<String, Object> registry = (Map<String, Object>) entityMetadata.get(REGISTRY);
                if (registry != null) {
                    if (llmInvokerId != null) {
                        // LLM chose invoker as definition source - use ONLY invokerId
                        registry.put(INVOKER_ID, llmInvokerId);
                        registry.remove(CATALOG_ID); // Remove catalogId to avoid conflict
                        LOGGER.info("Applied LLM-selected invokerId to registry: {}", llmInvokerId);
                    } else if (llmCatalogId != null) {
                        // LLM chose catalog as definition source - use ONLY catalogId
                        registry.put(CATALOG_ID, llmCatalogId);
                        registry.remove(INVOKER_ID); // Remove invokerId to avoid conflict
                        LOGGER.info("Applied LLM-selected catalogId to registry: {}", llmCatalogId);
                    }
                }

                if (llmStoreInvokerId != null) {
                    entityMetadata.put(STORE_INVOKER_ID, llmStoreInvokerId);
                    LOGGER.info("Applied LLM-selected storeInvokerId: {}", llmStoreInvokerId);
                }
            }
        }

        if (entityMetadata == null) {
            LOGGER.error("Entity metadata not found for entity: {} in optionsSettings", entityName);
            throw new IllegalArgumentException("Entity metadata not found for: " + entityName);
        }

        LOGGER.info("Found entity metadata for: {} with entityId: {}",
                entityName, getStringValue(entityMetadata, ENTITY_ID));

        buildEntityReferenceStructure(fieldNode, jsonNode, infoItem, entityName, entitySubFields, entityMetadata, optionsSettings, callback);
    }

    /**
     * Builds the EntityReference structure for List of Entity.
     */
    @SuppressWarnings("unchecked")
    private static void buildEntityReferenceStructure(ObjectNode fieldNode, ObjectNode jsonNode, Map<String, Object> infoItem,
                                                      String entityName, List<Map<String, Object>> entitySubFields,
                                                      Map<String, Object> entityMetadata, Map<String, Object> optionsSettings,
                                                      ListFieldBuilder.ListFieldCallback callback) {
        ObjectNode attributesNode = fieldNode.putObject("attributes");
        ObjectNode innerFieldNode = attributesNode.putObject("field");

        innerFieldNode.put("fieldType", "com.krista.fields.EntityReference");
        innerFieldNode.put("required", true);
        innerFieldNode.putArray("nlpHints");

        ObjectNode innerAttributesNode = innerFieldNode.putObject("attributes");
        innerAttributesNode.put(INVOKE_AS_USER, true);
        innerAttributesNode.put(ALWAYS_SYNTHESIZE_IN_TEST_MODE, true);
        innerAttributesNode.put("visualWidth", "M");

        // Build entityTypeDomain and registry using utility method
        ManageInfoUtils.buildEntityTypeDomainAndRegistry(innerAttributesNode, entityMetadata, true);

        addFieldOptions(innerFieldNode);

        boolean requiredValue = getRequiredValue(infoItem);
        addFieldOptions(fieldNode, requiredValue);

        if (!jsonNode.has("parentMap")) {
            jsonNode.putObject("parentMap");
        }
        jsonNode.put("allowSystemDelete", false);

        callback.buildListOfEntityActions(jsonNode, infoItem, entitySubFields, optionsSettings);
        callback.buildItemFieldForEntity(jsonNode, entityName, entitySubFields, entityMetadata);

        LOGGER.info("Successfully completed List of Entity for: {}", entityName);
    }
}


