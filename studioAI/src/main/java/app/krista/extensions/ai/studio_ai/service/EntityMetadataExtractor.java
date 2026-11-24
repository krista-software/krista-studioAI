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

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.Constants.*;

/**
 * Utility class for extracting and building entity metadata from workspaceEntitiesMetaData.
 */
public class EntityMetadataExtractor {

    private static final Logger LOGGER = LoggerFactory.getLogger(EntityMetadataExtractor.class);

    private EntityMetadataExtractor() {
        // Utility class - prevent instantiation
    }

    /**
     * Extracts entity metadata from optionsSettings by entity name.
     * Falls back to name-only matching (no entityId).
     */
    public static Map<String, Object> extractEntityMetadata(String entityName, Map<String, Object> optionsSettings) {

        return extractEntityMetadata(entityName, null, optionsSettings);
    }

    /**
     * Extracts entity metadata from optionsSettings by entityId (precise) or entity name (fallback).
     * When entityId is provided, matches by entityId first for precise disambiguation
     * when multiple entities share the same name across different ecosystems/domains.
     */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> extractEntityMetadata(String entityName, String entityId, Map<String, Object> optionsSettings) {

        if (entityName == null || optionsSettings == null) {
            return null;
        }

        try {
            Object metadataObj = optionsSettings.get(WORKSPACE_ENTITIES_METADATA);
            if (metadataObj == null) {
                LOGGER.warn("{} not found in optionsSettings", WORKSPACE_ENTITIES_METADATA);
                return null;
            }

            // workspaceEntitiesMetaData is directly a List, not wrapped in a Map
            List<Map<String, Object>> entities = (List<Map<String, Object>>) metadataObj;

            if (entities.isEmpty()) {
                LOGGER.warn("No entities found in {}", WORKSPACE_ENTITIES_METADATA);
                return null;
            }

            LOGGER.info("[ENTITY-LOOKUP] Searching for entity '{}' (entityId: '{}') in {} entities", entityName, entityId, entities.size());

            // Log all available entity names for debugging
            StringBuilder availableEntities = new StringBuilder("[ENTITY-LOOKUP] Available entities: ");
            for (Map<String, Object> entity : entities) {
                String currentEntityName = (String) entity.get(ENTITY_NAME);
                String currentEntityId = (String) entity.get(ENTITY_ID);
                availableEntities.append("'").append(currentEntityName).append("' (").append(currentEntityId).append("), ");
            }
            LOGGER.info(availableEntities.toString());

            // Pass 1: If entityId is available, match by entityId first (precise match)
            if (entityId != null && !entityId.trim().isEmpty()) {
                String trimmedEntityId = entityId.trim();
                for (Map<String, Object> entity : entities) {
                    String currentEntityId = (String) entity.get(ENTITY_ID);
                    if (trimmedEntityId.equals(currentEntityId)) {
                        LOGGER.info("[ENTITY-LOOKUP] Found entity '{}' by entityId: {}", entityName, trimmedEntityId);
                        return buildEntityMetadataFromWorkspaceEntitiesMetaData(entity);
                    }
                }
                LOGGER.warn("[ENTITY-LOOKUP] Entity with entityId '{}' not found, falling back to name match", trimmedEntityId);
            }

            // Pass 2: Fallback - find matching entity by name (case-insensitive)
            for (Map<String, Object> entity : entities) {
                String currentEntityName = (String) entity.get(ENTITY_NAME);
                LOGGER.debug("[ENTITY-LOOKUP] Comparing '{}' with '{}'", entityName, currentEntityName);
                if (entityName.equalsIgnoreCase(currentEntityName)) {
                    LOGGER.info("[ENTITY-LOOKUP] Found entity '{}' by name match in {}", entityName, WORKSPACE_ENTITIES_METADATA);
                    return buildEntityMetadataFromWorkspaceEntitiesMetaData(entity);
                }
            }

            LOGGER.warn("[ENTITY-LOOKUP] Entity '{}' not found in workspaceEntitiesMetaData", entityName);
            return null;

        } catch (Exception e) {
            LOGGER.error("Error extracting entity metadata from workspaceEntitiesMetaData: {}", e.getMessage(), e);
            return null;
        }
    }

    /**
     * Finds matching entity in workspaceEntitiesMetaData by name, ecosystem, and domain.
     */
    public static Map<String, Object> findMatchingEntity(List<Map<String, Object>> entities, String entityName, String ecosystemName, String domainName) {
        for (Map<String, Object> entity : entities) {
            String currentEntityName = (String) entity.get(ENTITY_NAME);
            String currentEcosystemName = (String) entity.get(ECOSYSTEM_NAME);
            String currentDomainName = (String) entity.get(DOMAIN_NAME);

            if (entityName.equalsIgnoreCase(currentEntityName) && ecosystemName.equalsIgnoreCase(currentEcosystemName) && domainName.equalsIgnoreCase(currentDomainName)) {
                LOGGER.info("Found matching entity: {} in ecosystem: {}, domain: {}", entityName, ecosystemName, domainName);
                return entity;
            }
        }

        LOGGER.warn("No matching entity found for: {} (ecosystem: {}, domain: {})", entityName, ecosystemName, domainName);
        LOGGER.warn("Available entities in workspaceEntitiesMetaData:");
        for (Map<String, Object> entity : entities) {
            LOGGER.warn("  - {} (ecosystem: {}, domain: {})", entity.get("entityName"), entity.get("ecosystemName"), entity.get("domainName"));
        }
        return null;
    }

    /**
     * Builds entity metadata (fields + registry) from workspaceEntitiesMetaData.
     */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> buildEntityMetadataFromWorkspaceEntitiesMetaData(Map<String, Object> entity) {
        Map<String, Object> metadata = new HashMap<>();

        String entityName = (String) entity.get(ENTITY_NAME);
        String entityId = (String) entity.get(ENTITY_ID);
        String catalogId = (String) entity.get(CATALOG_ID);
        String catalogType = (String) entity.get(CATALOG_TYPE);
        String domainId = (String) entity.get(DOMAIN_ID);
        String domainName = (String) entity.get(DOMAIN_NAME);
        String ecosystemId = (String) entity.get(ECOSYSTEM_ID);
        String ecosystemName = (String) entity.get(ECOSYSTEM_NAME);

        metadata.put(ENTITY_ID, entityId);
        metadata.put(ENTITY_NAME, entityName);
        metadata.put(CATALOG_TYPE, catalogType);
        metadata.put(CATALOG_ID, catalogId);
        metadata.put(DOMAIN_NAME, domainName);
        metadata.put(ECOSYSTEM_NAME, ecosystemName);

        // Check if this is a workspace entity (has invokers) or catalog entity (no invokers)
        List<Map<String, Object>> invokers = (List<Map<String, Object>>) entity.get(INVOKERS);
        boolean isWorkspaceEntity = invokers != null && !invokers.isEmpty();

        // Build registry
        Map<String, Object> registry = new HashMap<>();
        registry.put(ECOSYSTEM_ID, ecosystemId);
        registry.put(DOMAIN_ID, domainId);

        if (isWorkspaceEntity) {
            // Workspace entity - use invokerId from first invoker
            Map<String, Object> firstInvoker = invokers.get(0);
            String invokerId = (String) firstInvoker.get(INVOKER_ID);
            registry.put(INVOKER_ID, invokerId);
            metadata.put(INVOKER_ID, invokerId);
            metadata.put(SOURCE, SOURCE_WORKSPACE_ENTITIES);
        } else {
            // Catalog entity - use catalogId
            registry.put(CATALOG_ID, catalogId);
            metadata.put(SOURCE, SOURCE_ENTITIES);
        }



        // Always store catalogId in metadata (needed for List of Entity workspace entities)
        metadata.put(CATALOG_ID, catalogId);

        metadata.put(REGISTRY, registry);

        // Extract fields from fieldsProperties
        List<Map<String, Object>> fieldsProperties = (List<Map<String, Object>>) entity.get(FIELDS_PROPERTIES);
        List<Map<String, Object>> fields = new ArrayList<>();

        if (fieldsProperties != null) {
            for (Map<String, Object> fieldProperty : fieldsProperties) {
                String fieldName = (String) fieldProperty.get(FIELD_NAME);
                Map<String, Object> field = (Map<String, Object>) fieldProperty.get(FIELD);

                if (fieldName != null && field != null) {
                    String fieldType = (String) field.get(FIELD_TYPE);
                    String simpleFieldType = fieldType != null && fieldType.contains(".") ? fieldType.substring(fieldType.lastIndexOf('.') + 1) : fieldType;

                    Map<String, Object> fieldInfo = new HashMap<>();
                    fieldInfo.put(NAME, fieldName);
                    fieldInfo.put(FIELD_TYPE, simpleFieldType);
                    fields.add(fieldInfo);
                }
            }
        }

        metadata.put(FIELDS, fields);

        return metadata;
    }

    /**
     * Finds an entity by name in the identified list (case-insensitive, normalized).
     */
    public static Map<String, String> findEntityInIdentifiedList(String entityName, List<Map<String, String>> identifiedEntities) {
        if (entityName == null || entityName.isEmpty()) {
            LOGGER.warn("Entity name is null or empty");
            return null;
        }

        if (identifiedEntities == null || identifiedEntities.isEmpty()) {
            LOGGER.warn("No identified entities provided");
            return null;
        }

        // Normalize search name: remove spaces and convert to lowercase
        String normalizedSearchName = normalizeEntityName(entityName);

        for (Map<String, String> entity : identifiedEntities) {
            String name = entity.get(ENTITY_NAME);
            if (name != null) {
                String normalizedName = normalizeEntityName(name);
                if (normalizedSearchName.equals(normalizedName)) {
                    LOGGER.info("Found entity in identified list: {} (matched with {})", entityName, name);
                    return entity;
                }
            }
        }

        LOGGER.warn("Entity not found in identified entities list: {}", entityName);
        return null;
    }

    /**
     * Normalizes entity name by removing spaces and lowercasing.
     */
    private static String normalizeEntityName(String name) {
        if (name == null) {
            return "";
        }
        return name.replaceAll("\\s+", "").toLowerCase();
    }
}
