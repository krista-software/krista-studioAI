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
import app.krista.extensions.ai.studio_ai.service.EntityService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

import static app.krista.extensions.ai.studio_ai.constants.Constants.*;
import static app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.ManageInfoUtils.findContextVariable;

/**
 * Resolver for entity metadata in ManageInfo step building.
 * Handles finding, extracting, and matching entity metadata from various sources.
 */
public class EntityMetadataResolver {

    private static final Logger LOGGER = LoggerFactory.getLogger(EntityMetadataResolver.class);

    /**
     * Extracts entity metadata directly from optionsSettings using workspaceEntitiesMetaData.
     *
     * @param entityName      The entity name to find
     * @param optionsSettings Options settings containing workspaceEntitiesMetaData
     * @return Entity metadata map or null if not found
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> extractEntityMetadataFromOptionsSettings(String entityName, Map<String, Object> optionsSettings) {
        if (entityName == null || optionsSettings == null) {
            return null;
        }

        try {
            // Extract workspaceEntitiesMetaData using utility method
            List<Map<String, Object>> entities = ManageInfoUtils.extractWorkspaceEntitiesMetaData(optionsSettings);
            if (entities == null) {
                LOGGER.warn("No workspaceEntitiesMetaData found in optionsSettings");
                return null;
            }

            for (Map<String, Object> entity : entities) {
                String currentEntityName = (String) entity.get(ENTITY_NAME);
                if (entityName.equalsIgnoreCase(currentEntityName)) {
                    LOGGER.info("Found entity '{}' in workspaceEntitiesMetaData", entityName);
                    EntityService entityService = new EntityService(null);
                    return entityService.buildEntityMetadataFromWorkspaceEntitiesMetaData(entity);
                }
            }

            LOGGER.warn("Entity '{}' not found in workspaceEntitiesMetaData", entityName);
            return null;

        } catch (Exception e) {
            LOGGER.error("Error extracting entity metadata from workspaceEntitiesMetaData: {}", e.getMessage(), e);
            return null;
        }
    }

    /**
     * Extracts entity metadata from a context variable that is a List of Entity.
     *
     * @param variableName     The name of the List variable
     * @param contextVariables List of context variables to search
     * @return Entity metadata map, or null if not found
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> extractEntityMetadataFromContextVariable(String variableName, List<AIContextVariable> contextVariables) {
        if (variableName == null || contextVariables == null || contextVariables.isEmpty()) {
            LOGGER.warn("Cannot extract entity metadata: variableName={}, contextVariables={}",
                    variableName, contextVariables != null ? contextVariables.size() : "null");
            return null;
        }

        AIContextVariable listVar = findContextVariable(contextVariables, variableName);
        if (listVar == null) {
            LOGGER.warn("Context variable not found: {}", variableName);
            return null;
        }

        if (!"List".equalsIgnoreCase(listVar.getFieldType())) {
            LOGGER.warn("Context variable {} is not a List type: {}", variableName, listVar.getFieldType());
            return null;
        }

        List<AIContextVariable> subVars = listVar.getSubAIContextVariables();
        if (subVars == null || subVars.isEmpty()) {
            LOGGER.warn("List variable {} has no subAIContextVariables", variableName);
            return null;
        }

        AIContextVariable innerVar = subVars.get(0);
        if (!"EntityReference".equalsIgnoreCase(innerVar.getFieldType())) {
            LOGGER.warn("List variable {} inner type is not EntityReference: {}", variableName, innerVar.getFieldType());
            return null;
        }

        Map<String, Object> metaData = innerVar.getMetaData();
        if (metaData == null || metaData.isEmpty()) {
            LOGGER.warn("No metadata found in inner EntityReference of List variable: {}", variableName);
            return null;
        }

        if (!metaData.containsKey(ENTITY_TYPE_DOMAIN)) {
            LOGGER.warn("No entityTypeDomain found in inner EntityReference metadata: {}", variableName);
            return null;
        }

        Map<String, Object> entityTypeDomain = (Map<String, Object>) metaData.get(ENTITY_TYPE_DOMAIN);

        Map<String, Object> entityMetadata = new HashMap<>();
        entityMetadata.put(ENTITY_ID, entityTypeDomain.get(ENTITY_ID));
        entityMetadata.put(ENTITY_NAME, entityTypeDomain.get(ENTITY_NAME));
        entityMetadata.put(REGISTRY, entityTypeDomain.get(REGISTRY));

        Map<String, Object> registry = (Map<String, Object>) entityTypeDomain.get(REGISTRY);
        if (registry != null && registry.containsKey(INVOKER_ID)) {
            entityMetadata.put(INVOKER_ID, registry.get(INVOKER_ID));
        }

        // Add fields if available (from subAIContextVariables) using utility method
        List<Map<String, Object>> fields = ManageInfoUtils.extractFieldDefinitionsFromSubVariables(innerVar);
        if (!fields.isEmpty()) {
            entityMetadata.put("fields", fields);
        }

        LOGGER.info("Successfully extracted entity metadata from context variable: {} -> entity: {}",
                variableName, entityMetadata.get(ENTITY_NAME));
        return entityMetadata;
    }

    /**
     * Detects entity name by matching context variable's inner EntityReference fields against entities in optionsSettings.
     * Used when entity identification step was skipped (query doesn't mention "entity" keyword).
     *
     * @param variableName     The name of the List variable
     * @param contextVariables List of context variables
     * @param optionsSettings  Options settings containing entity definitions
     * @return Entity name if matched, null otherwise
     */
    @SuppressWarnings("unchecked")
    public String detectEntityFromContextVariable(String variableName, List<AIContextVariable> contextVariables,
                                                  Map<String, Object> optionsSettings) {
        LOGGER.info("detectEntityFromContextVariable: variableName={}", variableName);

        if (variableName == null || contextVariables == null || optionsSettings == null) {
            LOGGER.warn("detectEntityFromContextVariable: null inputs");
            return null;
        }

        AIContextVariable listVar = findContextVariable(contextVariables, variableName);
        if (listVar == null || !"List".equalsIgnoreCase(listVar.getFieldType())) {
            LOGGER.warn("detectEntityFromContextVariable: List variable '{}' not found or wrong type", variableName);
            return null;
        }

        List<AIContextVariable> subVars = listVar.getSubAIContextVariables();
        if (subVars == null || subVars.isEmpty()) {
            LOGGER.warn("detectEntityFromContextVariable: No subAIContextVariables");
            return null;
        }

        AIContextVariable innerVar = subVars.get(0);
        if (!"EntityReference".equalsIgnoreCase(innerVar.getFieldType())) {
            LOGGER.warn("detectEntityFromContextVariable: Inner type is not EntityReference: {}", innerVar.getFieldType());
            return null;
        }

        // STRATEGY 1: Check metaData of inner EntityReference for entity name
        Map<String, Object> innerMetaData = innerVar.getMetaData();
        LOGGER.info("detectEntityFromContextVariable: Inner EntityReference metaData: {}", innerMetaData);
        if (innerMetaData != null && !innerMetaData.isEmpty()) {
            Object entityTypeDomain = innerMetaData.get(ENTITY_TYPE_DOMAIN);
            if (entityTypeDomain instanceof Map) {
                Map<String, Object> etd = (Map<String, Object>) entityTypeDomain;
                // Try "entityName" key first (correct key in entityTypeDomain)
                String entityName = (String) etd.get(ENTITY_NAME);
                if (entityName != null && !entityName.isEmpty()) {
                    LOGGER.info("detectEntityFromContextVariable: Found entity name from metaData.entityTypeDomain.entityName: {}", entityName);
                    return entityName;
                }
                // Fallback to "name" key for backward compatibility
                entityName = (String) etd.get("name");
                if (entityName != null && !entityName.isEmpty()) {
                    LOGGER.info("detectEntityFromContextVariable: Found entity name from metaData.entityTypeDomain.name: {}", entityName);
                    return entityName;
                }
            }
            String entityName = (String) innerMetaData.get(ENTITY_NAME);
            if (entityName != null && !entityName.isEmpty()) {
                LOGGER.info("detectEntityFromContextVariable: Found entity name from metaData.entityName: {}", entityName);
                return entityName;
            }
        }

        // STRATEGY 2: Check metaData of the List variable itself
        Map<String, Object> listMetaData = listVar.getMetaData();
        LOGGER.info("detectEntityFromContextVariable: List variable metaData: {}", listMetaData);
        if (listMetaData != null && !listMetaData.isEmpty()) {
            Object entityTypeDomain = listMetaData.get(ENTITY_TYPE_DOMAIN);
            if (entityTypeDomain instanceof Map) {
                Map<String, Object> etd = (Map<String, Object>) entityTypeDomain;
                // Try "entityName" key first (correct key in entityTypeDomain)
                String entityName = (String) etd.get(ENTITY_NAME);
                if (entityName != null && !entityName.isEmpty()) {
                    LOGGER.info("detectEntityFromContextVariable: Found entity name from List metaData.entityTypeDomain.entityName: {}", entityName);
                    return entityName;
                }
                // Fallback to "name" key for backward compatibility
                entityName = (String) etd.get("name");
                if (entityName != null && !entityName.isEmpty()) {
                    LOGGER.info("detectEntityFromContextVariable: Found entity name from List metaData.entityTypeDomain.name: {}", entityName);
                    return entityName;
                }
            }
        }

        // STRATEGY 3: Fall back to field matching
        LOGGER.info("detectEntityFromContextVariable: No entity name in metaData, falling back to field matching");
        List<AIContextVariable> entityFields = innerVar.getSubAIContextVariables();
        if (entityFields == null || entityFields.isEmpty()) {
            LOGGER.warn("detectEntityFromContextVariable: No subfields for field matching");
            return null;
        }

        Set<String> contextFieldNames = new HashSet<>();
        for (AIContextVariable field : entityFields) {
            if (field.getName() != null && !field.getName().isEmpty()) {
                contextFieldNames.add(field.getName().toLowerCase());
            }
        }
        LOGGER.info("detectEntityFromContextVariable: Context field names for matching: {}", contextFieldNames);

        String matchedEntity = findMatchingEntityByFields(contextFieldNames, optionsSettings);
        LOGGER.info("detectEntityFromContextVariable: Matched entity by fields: {}", matchedEntity);
        return matchedEntity;
    }

    /**
     * Finds an entity in optionsSettings whose fields match the given field names.
     * Smart matching: if only one entity exists, use it directly; otherwise match by fields.
     */
    @SuppressWarnings("unchecked")
    public String findMatchingEntityByFields(Set<String> contextFieldNames, Map<String, Object> optionsSettings) {
        LOGGER.debug("findMatchingEntityByFields: Looking for entity with context fields: {}", contextFieldNames);

        List<String> allEntityNames = new ArrayList<>();

        Object entitiesObj = optionsSettings.get("entities");
        if (entitiesObj instanceof Map) {
            Map<String, Object> entities = (Map<String, Object>) entitiesObj;
            List<Map<String, Object>> searchResults = (List<Map<String, Object>>) entities.get("searchResult");
            if (searchResults != null) {
                for (Map<String, Object> result : searchResults) {
                    Map<String, Object> item = (Map<String, Object>) result.get("item");
                    if (item != null) {
                        Map<String, Object> entity = (Map<String, Object>) item.get("entity");
                        if (entity != null) {
                            String entityName = (String) entity.get("name");
                            if (entityName != null && !entityName.isEmpty()) {
                                allEntityNames.add(entityName);
                            }
                        }
                    }
                }
            }
        }

        Object workspaceEntitiesObj = optionsSettings.get(SOURCE_WORKSPACE_ENTITIES);
        if (workspaceEntitiesObj instanceof Map) {
            Map<String, Object> workspaceEntities = (Map<String, Object>) workspaceEntitiesObj;
            for (Map.Entry<String, Object> entry : workspaceEntities.entrySet()) {
                Object value = entry.getValue();
                if (value instanceof List) {
                    for (Object entityObj : (List<?>) value) {
                        if (entityObj instanceof Map) {
                            String entityName = (String) ((Map<String, Object>) entityObj).get("name");
                            if (entityName != null && !entityName.isEmpty()) {
                                allEntityNames.add(entityName);
                            }
                        }
                    }
                }
            }
        }

        LOGGER.debug("findMatchingEntityByFields: Total entities available: {}", allEntityNames.size());

        if (allEntityNames.size() == 1) {
            String entityName = allEntityNames.get(0);
            LOGGER.info("findMatchingEntityByFields: Only one entity available '{}' - using directly", entityName);
            return entityName;
        }

        LOGGER.debug("findMatchingEntityByFields: Multiple entities {} - matching by fields", allEntityNames);

        if (entitiesObj instanceof Map) {
            Map<String, Object> entities = (Map<String, Object>) entitiesObj;
            List<Map<String, Object>> searchResults = (List<Map<String, Object>>) entities.get("searchResult");
            if (searchResults != null) {
                for (Map<String, Object> result : searchResults) {
                    Map<String, Object> item = (Map<String, Object>) result.get("item");
                    if (item != null) {
                        Map<String, Object> entity = (Map<String, Object>) item.get("entity");
                        if (entity != null) {
                            String entityName = (String) entity.get("name");
                            List<Map<String, Object>> fieldsProps = (List<Map<String, Object>>) entity.get(FIELDS_PROPERTIES);
                            if (fieldsProps != null && matchesFields(contextFieldNames, fieldsProps)) {
                                LOGGER.info("findMatchingEntityByFields: Matched '{}' from entities by field names", entityName);
                                return entityName;
                            }
                        }
                    }
                }
            }
        }

        if (workspaceEntitiesObj instanceof Map) {
            Map<String, Object> workspaceEntities = (Map<String, Object>) workspaceEntitiesObj;
            for (Map.Entry<String, Object> entry : workspaceEntities.entrySet()) {
                Object value = entry.getValue();
                if (value instanceof List) {
                    for (Object entityObj : (List<?>) value) {
                        if (entityObj instanceof Map) {
                            Map<String, Object> entity = (Map<String, Object>) entityObj;
                            String entityName = (String) entity.get("name");
                            List<Map<String, Object>> fieldsProps = (List<Map<String, Object>>) entity.get(FIELDS_PROPERTIES);
                            if (fieldsProps != null && matchesFields(contextFieldNames, fieldsProps)) {
                                LOGGER.info("findMatchingEntityByFields: Matched '{}' from workspaceEntities by field names", entityName);
                                return entityName;
                            }
                        }
                    }
                }
            }
        }

        if (!allEntityNames.isEmpty()) {
            String fallbackEntity = allEntityNames.get(0);
            LOGGER.warn("findMatchingEntityByFields: No field match found, using fallback entity '{}'", fallbackEntity);
            return fallbackEntity;
        }

        LOGGER.warn("findMatchingEntityByFields: No entities found in optionsSettings");
        return null;
    }

    /**
     * Checks if entity fields match the context variable field names.
     */
    @SuppressWarnings("unchecked")
    public boolean matchesFields(Set<String> contextFieldNames, List<Map<String, Object>> entityFieldsProps) {
        Set<String> entityFieldNames = new HashSet<>();
        for (Map<String, Object> fieldProp : entityFieldsProps) {
            String fieldName = (String) fieldProp.get("fieldName");
            if (fieldName != null) {
                entityFieldNames.add(fieldName.toLowerCase());
            }
        }
        boolean matches = entityFieldNames.containsAll(contextFieldNames);
        if (matches) {
            LOGGER.info("matchesFields: MATCH FOUND! Entity fields {} contains all context fields {}", entityFieldNames, contextFieldNames);
        }
        return matches;
    }
}

