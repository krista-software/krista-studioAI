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

import com.google.gson.Gson;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

/**
 * Handles merging of entity metadata and full definitions into optionsSettings.
 * Extracted from StepJSONService to reduce file size.
 */
public class EntityDataMerger {

    private static final Logger LOGGER = LoggerFactory.getLogger(EntityDataMerger.class);

    /**
     * Merges ENTITY_METADATA into optionsSettings.workspaceEntitiesMetaData.
     * Returns true if data was updated.
     */
    @SuppressWarnings("unchecked")
    public static boolean mergeEntityMetadata(Gson gson, String systemData, Map<String, Object> optionsSettings) {
        try {
            List<Map<String, Object>> newEntities = gson.fromJson(systemData, List.class);

            // Get existing entities (may include enriched entities with fieldsProperties)
            Object existingObj = optionsSettings.get("workspaceEntitiesMetaData");
            List<Map<String, Object>> existingEntities = new ArrayList<>();
            if (existingObj instanceof List) {
                existingEntities = (List<Map<String, Object>>) existingObj;
            }

            // Merge: Add new entities, but preserve existing enriched entities
            // Use a map to track entities by unique key (entityName + ecosystemName + domainName)
            Map<String, Map<String, Object>> entityMap = new LinkedHashMap<>();

            // First, add all existing entities (these may have fieldsProperties from ENTITY_FULL_DEFINITION)
            for (Map<String, Object> entity : existingEntities) {
                String key = buildEntityKey(entity);
                entityMap.put(key, entity);
            }

            // Then, add new entities (only if not already present)
            // If entity exists, keep the existing one (which may have enriched fields)
            for (Map<String, Object> newEntity : newEntities) {
                String key = buildEntityKey(newEntity);
                if (!entityMap.containsKey(key)) {
                    entityMap.put(key, newEntity);
                } else {
                    LOGGER.debug("Entity '{}' already exists in workspaceEntitiesMetaData, keeping existing (possibly enriched) version",
                            newEntity.get("entityName"));
                }
            }

            // Update optionsSettings with merged list
            List<Map<String, Object>> mergedEntities = new ArrayList<>(entityMap.values());
            optionsSettings.put("workspaceEntitiesMetaData", mergedEntities);
            LOGGER.info("Merged workspaceEntitiesMetaData: {} existing + {} new = {} total entities",
                    existingEntities.size(), newEntities.size(), mergedEntities.size());
            return true;
        } catch (Exception e) {
            LOGGER.warn("Failed to parse entity metadata for storage: {}", e.getMessage());
            return false;
        }
    }

    /**
     * Merges ENTITY_FULL_DEFINITION into optionsSettings.enrichedEntities.
     * Returns true if data was updated.
     */
    @SuppressWarnings("unchecked")
    public static boolean mergeEntityFullDefinition(Gson gson, String systemData,
                                                     Map<String, Object> optionsSettings,
                                                     app.krista.ksdk.entities.Entities registry) {
        try {
            List<Map<String, Object>> enrichedEntities = gson.fromJson(systemData, List.class);
            LOGGER.info("Received {} enriched entities from ENTITY_FULL_DEFINITION", enrichedEntities.size());

            // Convert enriched entities to workspaceEntitiesMetaData format
            List<Map<String, Object>> convertedEntities = convertEnrichedEntities(gson, enrichedEntities);

            // Get existing enriched entities (if any from previous ENTITY_FULL_DEFINITION calls)
            Object existingEnrichedObj = optionsSettings.get("enrichedEntities");
            List<Map<String, Object>> existingEnriched = new ArrayList<>();
            if (existingEnrichedObj instanceof List) {
                existingEnriched = (List<Map<String, Object>>) existingEnrichedObj;
            }

            // Get existing ORIGINAL enriched entities (for summary generation)
            Object existingOriginalObj = optionsSettings.get("originalEnrichedEntities");
            List<Map<String, Object>> existingOriginal = new ArrayList<>();
            if (existingOriginalObj instanceof List) {
                existingOriginal = (List<Map<String, Object>>) existingOriginalObj;
            }

            // Merge: Replace existing enriched entities with new versions, keep others
            Map<String, Map<String, Object>> enrichedMap = new LinkedHashMap<>();
            Map<String, Map<String, Object>> originalMap = new LinkedHashMap<>();

            // First, add all existing enriched entities (converted format)
            for (Map<String, Object> entity : existingEnriched) {
                String key = buildEntityKey(entity);
                enrichedMap.put(key, entity);
            }

            // First, add all existing ORIGINAL enriched entities (original format with "fields" JSON)
            for (Map<String, Object> entity : existingOriginal) {
                String key = buildEntityKey(entity);
                originalMap.put(key, entity);
            }

            // Then, add/replace with newly enriched entities (converted format)
            for (Map<String, Object> enrichedEntity : convertedEntities) {
                String key = buildEntityKey(enrichedEntity);
                enrichedMap.put(key, enrichedEntity);
                LOGGER.debug("Enriched entity '{}' with {} fields, {} definition sources",
                        enrichedEntity.get("entityName"),
                        enrichedEntity.get("fieldsProperties") instanceof List ?
                                ((List<?>) enrichedEntity.get("fieldsProperties")).size() : 0,
                        (enrichedEntity.containsKey("supportedCatalogs") ? "catalogs" : "") +
                                (enrichedEntity.containsKey("invokers") ? " invokers" : ""));
            }

            // Then, add/replace with newly enriched entities (ORIGINAL format with "fields" JSON)
            for (Map<String, Object> originalEntity : enrichedEntities) {
                String key = buildEntityKey(originalEntity);
                originalMap.put(key, originalEntity);
            }

            // Store enriched entities as single source of truth for Phase 2
            List<Map<String, Object>> allEnrichedEntities = new ArrayList<>(enrichedMap.values());
            optionsSettings.put("enrichedEntities", allEnrichedEntities);
            LOGGER.info("Stored {} enriched entities for Phase 2 (single source of truth)",
                    allEnrichedEntities.size());

            // Store ORIGINAL enriched entities (with "fields" JSON) for summary generation
            List<Map<String, Object>> allOriginalEnrichedEntities = new ArrayList<>(originalMap.values());
            optionsSettings.put("originalEnrichedEntities", allOriginalEnrichedEntities);
            LOGGER.info("Stored {} ORIGINAL enriched entities for summary generation",
                    allOriginalEnrichedEntities.size());

            // Build entity metadata summary for Phase 2 (human-readable text)
            // FIX: Use allOriginalEnrichedEntities (with "fields" JSON) instead of allEnrichedEntities (with "fieldsProperties" List)
            buildAndStoreEntityMetadataSummary(allOriginalEnrichedEntities, optionsSettings, registry);

            return true;
        } catch (Exception e) {
            LOGGER.error("Failed to process enriched entities: {}", e.getMessage(), e);
            return false;
        }
    }

    /**
     * Converts enriched entities from ENTITY_FULL_DEFINITION format to workspaceEntitiesMetaData format.
     */
    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> convertEnrichedEntities(Gson gson, List<Map<String, Object>> enrichedEntities) {
        List<Map<String, Object>> convertedEntities = new ArrayList<>();

        for (Map<String, Object> enrichedEntity : enrichedEntities) {
            Map<String, Object> convertedEntity = new HashMap<>(enrichedEntity);

            // Convert "fields" (JSON string) to "fieldsProperties" (List)
            convertFieldsToFieldsProperties(gson, enrichedEntity, convertedEntity);

            // Process supportedCatalogs, invokers, and storeInvokerIds
            processCatalogsAndInvokers(enrichedEntity, convertedEntity);

            convertedEntities.add(convertedEntity);
        }

        return convertedEntities;
    }

    /**
     * Converts "fields" (JSON string) to "fieldsProperties" (List).
     */
    @SuppressWarnings("unchecked")
    private static void convertFieldsToFieldsProperties(Gson gson, Map<String, Object> enrichedEntity,
                                                         Map<String, Object> convertedEntity) {
        Object fieldsObj = enrichedEntity.get("fields");
        if (fieldsObj instanceof String) {
            try {
                List<Map<String, Object>> fieldsList = gson.fromJson((String) fieldsObj, List.class);
                List<Map<String, Object>> fieldsProperties = new ArrayList<>();

                for (Map<String, Object> field : fieldsList) {
                    Map<String, Object> fieldProperty = new HashMap<>();
                    fieldProperty.put("fieldName", field.get("name"));

                    Map<String, Object> fieldDef = new HashMap<>();
                    String fieldType = (String) field.get("fieldType");
                    // Convert simple fieldType to full class name
                    if (fieldType != null && !fieldType.contains(".")) {
                        fieldDef.put("fieldType", "com.krista.fields." + fieldType);
                    } else {
                        fieldDef.put("fieldType", fieldType);
                    }

                    fieldProperty.put("field", fieldDef);
                    fieldsProperties.add(fieldProperty);
                }

                convertedEntity.put("fieldsProperties", fieldsProperties);
                convertedEntity.remove("fields"); // Remove the JSON string version
                LOGGER.debug("Converted {} fields for entity: {}", fieldsProperties.size(), enrichedEntity.get("entityName"));
            } catch (Exception e) {
                LOGGER.warn("Failed to parse fields JSON for entity: {} - {}", enrichedEntity.get("entityName"), e.getMessage());
            }
        }
    }

    /**
     * Processes supportedCatalogs, invokers, and storeInvokerIds arrays.
     */
    @SuppressWarnings("unchecked")
    private static void processCatalogsAndInvokers(Map<String, Object> enrichedEntity, Map<String, Object> convertedEntity) {
        // Process supportedCatalogs array (if present) from ENTITY_FULL_DEFINITION response
        Object supportedCatalogsObj = enrichedEntity.get("supportedCatalogs");
        if (supportedCatalogsObj instanceof List) {
            List<Map<String, Object>> catalogs = (List<Map<String, Object>>) supportedCatalogsObj;
            convertedEntity.put("supportedCatalogs", catalogs);
            LOGGER.info("Entity '{}' has {} supported catalogs (definition sources) from ENTITY_FULL_DEFINITION",
                    enrichedEntity.get("entityName"), catalogs.size());
        } else {
            LOGGER.debug("Entity '{}' has no supportedCatalogs", enrichedEntity.get("entityName"));
        }

        // Process invokers array (if present) from ENTITY_FULL_DEFINITION response
        Object invokersObj = enrichedEntity.get("invokers");
        if (invokersObj instanceof List) {
            List<Map<String, Object>> invokers = (List<Map<String, Object>>) invokersObj;
            convertedEntity.put("invokers", invokers);
            LOGGER.info("Entity '{}' has {} invokers (definition sources) from ENTITY_FULL_DEFINITION",
                    enrichedEntity.get("entityName"), invokers.size());
        } else {
            LOGGER.debug("Entity '{}' has no invokers", enrichedEntity.get("entityName"));
        }

        // Process storeInvokerIds array (if present) from ENTITY_FULL_DEFINITION response
        Object storeInvokerIdsObj = enrichedEntity.get("storeInvokerIds");
        if (storeInvokerIdsObj instanceof List) {
            List<String> storeIds = (List<String>) storeInvokerIdsObj;
            convertedEntity.put("storeInvokerIds", storeIds);
            LOGGER.info("Entity '{}' has {} store invoker IDs (store sources) from ENTITY_FULL_DEFINITION",
                    enrichedEntity.get("entityName"), storeIds.size());
        } else {
            LOGGER.debug("Entity '{}' has no storeInvokerIds", enrichedEntity.get("entityName"));
        }
    }

    /**
     * Builds and stores entity metadata summary for Phase 2.
     */
    private static void buildAndStoreEntityMetadataSummary(List<Map<String, Object>> enrichedEntities,
                                                            Map<String, Object> optionsSettings,
                                                            app.krista.ksdk.entities.Entities registry) {
        List<Map<String, String>> entityList = new ArrayList<>();
        for (Map<String, Object> entity : enrichedEntities) {
            Map<String, String> entityStringMap = new HashMap<>();
            for (Map.Entry<String, Object> entry : entity.entrySet()) {
                entityStringMap.put(entry.getKey(), entry.getValue() != null ? entry.getValue().toString() : null);
            }
            entityList.add(entityStringMap);
        }

        EntityService entityService = new EntityService(registry);
        String entityMetadataSummary = entityService.buildEntityMetadataSummary(entityList, optionsSettings);

        if (entityMetadataSummary != null && !entityMetadataSummary.isEmpty()) {
            optionsSettings.put("entityMetadataSummary", entityMetadataSummary);
            optionsSettings.put("hasEntityReference", true);
            LOGGER.info("Stored entity metadata summary for Phase 2 (length: {})", entityMetadataSummary.length());
        } else {
            LOGGER.warn("Entity metadata summary is NULL or empty after ENTITY_FULL_DEFINITION!");
        }
    }

    /**
     * Builds a unique key for an entity. Uses entityId + catalogId (same entity can exist in
     * multiple catalogs). Falls back to name|ecosystem|domain for backward compatibility.
     */
    private static String buildEntityKey(Map<String, Object> entity) {

        String entityId = (String) entity.get("entityId");
        String catalogId = (String) entity.get("catalogId");
        if (entityId != null && !entityId.isEmpty()) {
            return entityId + "|" + (catalogId != null ? catalogId : "");
        }

        String entityName = (String) entity.get("entityName");
        String ecosystemName = (String) entity.get("ecosystemName");
        String domainName = (String) entity.get("domainName");

        entityName = entityName != null ? entityName.toLowerCase() : "";
        ecosystemName = ecosystemName != null ? ecosystemName.toLowerCase() : "";
        domainName = domainName != null ? domainName.toLowerCase() : "";

        return entityName + "|" + ecosystemName + "|" + domainName;
    }
}

