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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.Constants.*;
import static app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.ManageInfoUtils.getStringValue;

/**
 * Utility class for building entity metadata structures.
 * Extracted from ManageInfoUtils to reduce file size.
 */
public final class EntityMetadataBuilder {
    private static final Logger LOGGER = LoggerFactory.getLogger(EntityMetadataBuilder.class);

    private EntityMetadataBuilder() {
        // Utility class - prevent instantiation
    }

    /**
     * Extracts field definitions from subVariables of a context variable.
     * Used for MultiField and Entity field types.
     *
     * @param contextVar The context variable containing subVariables
     * @return List of field definition maps (name, fieldType, innerFieldType for List fields)
     */
    public static List<Map<String, Object>> extractFieldDefinitionsFromSubVariables(AIContextVariable contextVar) {
        List<Map<String, Object>> fields = new ArrayList<>();

        if (contextVar == null) {
            return fields;
        }

        if (contextVar.getSubAIContextVariables() != null && !contextVar.getSubAIContextVariables().isEmpty()) {
            for (AIContextVariable subVar : contextVar.getSubAIContextVariables()) {
                Map<String, Object> fieldDef = new HashMap<>();
                fieldDef.put("name", subVar.getName());
                fieldDef.put("fieldType", subVar.getFieldType());

                if ("List".equals(subVar.getFieldType()) &&
                        subVar.getSubAIContextVariables() != null &&
                        !subVar.getSubAIContextVariables().isEmpty()) {

                    // Get the first nested subVariable (List inner type)
                    AIContextVariable innerVar = subVar.getSubAIContextVariables().get(0);
                    if (innerVar != null && innerVar.getFieldType() != null) {
                        String innerFieldType = innerVar.getFieldType();
                        fieldDef.put("innerFieldType", innerFieldType);
                        LOGGER.debug("Extracted innerFieldType '{}' for List field '{}'", innerFieldType, subVar.getName());
                    }
                }

                fields.add(fieldDef);
            }
        }

        return fields;
    }

    /**
     * Extracts entity metadata list from optionsSettings.
     * MERGED APPROACH: Combines enrichedEntities (entities with full field definitions)
     * and workspaceEntitiesMetaData (all available entities), with enriched entities taking priority.
     * This ensures all available entities are accessible, including newly added ones from ENTITY_METADATA.
     *
     * @param optionsSettings The optionsSettings map containing enrichedEntities or workspaceEntitiesMetaData
     * @return List of entity metadata maps (enriched + non-enriched), or null if both are empty
     */
    @SuppressWarnings("unchecked")
    public static List<Map<String, Object>> extractWorkspaceEntitiesMetaData(Map<String, Object> optionsSettings) {
        if (optionsSettings == null) {
            return null;
        }

        // Get enriched entities (entities with full field definitions from ENTITY_FULL_DEFINITION)
        Object enrichedEntitiesObj = optionsSettings.get("enrichedEntities");
        List<Map<String, Object>> enrichedEntities = new ArrayList<>();
        if (enrichedEntitiesObj instanceof List) {
            enrichedEntities = (List<Map<String, Object>>) enrichedEntitiesObj;
        }

        // Get all entities from workspaceEntitiesMetaData (includes both enriched and non-enriched)
        Object metadataObj = optionsSettings.get(WORKSPACE_ENTITIES_METADATA);
        List<Map<String, Object>> workspaceEntities = new ArrayList<>();
        if (metadataObj instanceof List) {
            workspaceEntities = (List<Map<String, Object>>) metadataObj;
        }

        // If both are empty, return null
        if (enrichedEntities.isEmpty() && workspaceEntities.isEmpty()) {
            return null;
        }

        // Build a map to merge entities (key = entityId, unique per entity)
        Map<String, Map<String, Object>> entityMap = new java.util.LinkedHashMap<>();

        // First, add all entities from workspaceEntitiesMetaData (base list)
        for (Map<String, Object> entity : workspaceEntities) {
            String key = buildMergeKey(entity);
            if (key != null) {
                entityMap.put(key, entity);
            }
        }

        // Then, add/replace with enriched entities (they have priority and full field definitions)
        for (Map<String, Object> entity : enrichedEntities) {
            String key = buildMergeKey(entity);
            if (key != null) {
                entityMap.put(key, entity); // Replace workspace entity with enriched version
            }
        }

        // Return merged list (enriched entities take priority over workspace entities)
        return new ArrayList<>(entityMap.values());
    }

    /**
     * Builds a merge key for an entity. Uses entityId + catalogId (same entity can exist in
     * multiple catalogs). Falls back to name|ecosystem|domain for backward compatibility.
     */
    private static String buildMergeKey(Map<String, Object> entity) {

        String entityId = (String) entity.get(ENTITY_ID);
        String catalogId = (String) entity.get(CATALOG_ID);
        if (entityId != null && !entityId.isEmpty()) {
            return entityId + "|" + (catalogId != null ? catalogId : "");
        }
        String entityName = (String) entity.get(ENTITY_NAME);
        String ecosystemName = (String) entity.get(ECOSYSTEM_NAME);
        String domainName = (String) entity.get(DOMAIN_NAME);
        if (entityName == null) return null;
        return entityName + "|" + (ecosystemName != null ? ecosystemName : "") + "|" + (domainName != null ? domainName : "");
    }

    /**
     * Builds entityTypeDomain and registry structures within an attributes node.
     * This is a reusable utility method to eliminate duplicate code across multiple builders.
     *
     * @param attributesNode         The attributes ObjectNode to add entityTypeDomain to
     * @param entityMetadata         Entity metadata containing entityId, entityName, registry, and optionally storeInvokerId
     * @param includeStoreInvokerId  Whether to add storeInvokerId to outer attributes (true for List of Entity, false for regular Entity)
     */
    @SuppressWarnings("unchecked")
    public static void buildEntityTypeDomainAndRegistry(ObjectNode attributesNode, Map<String, Object> entityMetadata, boolean includeStoreInvokerId) {
        // Build entityTypeDomain
        ObjectNode entityTypeDomainNode = attributesNode.putObject(ENTITY_TYPE_DOMAIN);
        entityTypeDomainNode.put("type", "EntityType");
        entityTypeDomainNode.put(ENTITY_ID, getStringValue(entityMetadata, ENTITY_ID));
        entityTypeDomainNode.put(ENTITY_NAME, getStringValue(entityMetadata, ENTITY_NAME));

        // Build registry
        Map<String, Object> registry = (Map<String, Object>) entityMetadata.get(REGISTRY);
        if (registry != null) {
            ObjectNode registryNode = entityTypeDomainNode.putObject(REGISTRY);
            registryNode.put(ECOSYSTEM_ID, getStringValue(registry, ECOSYSTEM_ID));
            registryNode.put(DOMAIN_ID, getStringValue(registry, DOMAIN_ID));

            // Definition source: invokerId OR catalogId (mutually exclusive)
            if (registry.containsKey(INVOKER_ID)) {
                registryNode.put(INVOKER_ID, getStringValue(registry, INVOKER_ID));
            } else {
                registryNode.put(CATALOG_ID, getStringValue(registry, CATALOG_ID));
            }
        }

        // Store source: outer invokerId (optional)
        if (includeStoreInvokerId) {
            String storeInvokerId = getStringValue(entityMetadata, STORE_INVOKER_ID);
            if (storeInvokerId != null) {
                attributesNode.put(INVOKER_ID, storeInvokerId);
                String entityName = getStringValue(entityMetadata, ENTITY_NAME);
                LOGGER.info("Added store source invokerId: {} for entity: {}", storeInvokerId, entityName);
            } else {
                String entityName = getStringValue(entityMetadata, ENTITY_NAME);
                LOGGER.debug("No store source specified for entity: {}, outer invokerId not set", entityName);
            }
        }
    }
}

