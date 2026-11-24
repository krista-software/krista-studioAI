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

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.Constants.*;

/**
 * Utility class for extracting and processing entity metadata.
 * Handles entity identification, metadata extraction, and field processing.
 */
public final class EntityMetadataUtils {

    private static final Logger LOGGER = LoggerFactory.getLogger(EntityMetadataUtils.class);

    private EntityMetadataUtils() {
        // Utility class - prevent instantiation
    }

    /**
     * Extracts full entity metadata for LLM entity identification.
     * MERGED APPROACH: Combines enrichedEntities (entities with full field definitions)
     * and workspaceEntitiesMetaData (all available entities), with enriched entities taking priority.
     * This ensures LLM can see ALL available entities, including newly added ones from ENTITY_METADATA.
     *
     * @param optionsSettings The options settings containing enrichedEntities or workspaceEntitiesMetaData
     * @return List of entity metadata maps (enriched + non-enriched)
     */
    @SuppressWarnings("unchecked")
    public static List<Map<String, Object>> extractFullEntityData(Map<String, Object> optionsSettings) {
        List<Map<String, Object>> entityDataList = new ArrayList<>();

        try {
            // Get enriched entities (entities with full field definitions from ENTITY_FULL_DEFINITION)
            Object enrichedEntitiesObj = optionsSettings.get("enrichedEntities");
            List<Map<String, Object>> enrichedEntities = new ArrayList<>();
            if (enrichedEntitiesObj instanceof List) {
                enrichedEntities = (List<Map<String, Object>>) enrichedEntitiesObj;
            }

            // Get all entities from workspaceEntitiesMetaData (includes both enriched and non-enriched)
            Object workspaceEntitiesObj = optionsSettings.get(WORKSPACE_ENTITIES_METADATA);
            List<Map<String, Object>> workspaceEntities = new ArrayList<>();
            if (workspaceEntitiesObj instanceof List) {
                workspaceEntities = (List<Map<String, Object>>) workspaceEntitiesObj;
            }

            // If both are empty, return empty list
            if (enrichedEntities.isEmpty() && workspaceEntities.isEmpty()) {
                LOGGER.warn("No entities found in enrichedEntities or workspaceEntitiesMetaData");
                return entityDataList;
            }

            // Build a map to merge entities (key = entityName|ecosystemName|domainName)
            Map<String, Map<String, Object>> entityMap = new java.util.LinkedHashMap<>();

            // First, add all entities from workspaceEntitiesMetaData (base list)
            for (Map<String, Object> entity : workspaceEntities) {
                String key = buildEntityKey(entity);
                entityMap.put(key, entity);
            }

            // Then, add/replace with enriched entities (they have priority and full field definitions)
            for (Map<String, Object> entity : enrichedEntities) {
                String key = buildEntityKey(entity);
                entityMap.put(key, entity); // Replace workspace entity with enriched version
            }

            // Convert merged entities to the format expected by LLM
            for (Map<String, Object> entity : entityMap.values()) {
                String entityName = (String) entity.get(ENTITY_NAME);
                String ecosystemName = (String) entity.get(ECOSYSTEM_NAME);
                String domainName = (String) entity.get(DOMAIN_NAME);
                String catalogId = (String) entity.get(CATALOG_ID);
                String entityId = (String) entity.get(ENTITY_ID);
                String catalogType = (String) entity.get(CATALOG_TYPE);
                List<Map<String, Object>> invokers = (List<Map<String, Object>>) entity.get(INVOKERS);

                if (catalogType == null || catalogType.isEmpty()) {
                    catalogType = "UNKNOWN";
                }

                Map<String, Object> entityData = new HashMap<>();
                entityData.put(ENTITY_NAME, entityName);
                entityData.put(CATALOG_TYPE, catalogType);
                entityData.put(ECOSYSTEM_NAME, ecosystemName);
                entityData.put(DOMAIN_NAME, domainName);
                entityData.put(CATALOG_ID, catalogId);
                entityData.put(ENTITY_ID, entityId);

                // Copy fieldsProperties if present (for enriched entities)
                Object fieldsPropertiesObj = entity.get("fieldsProperties");
                if (fieldsPropertiesObj != null) {
                    entityData.put("fieldsProperties", fieldsPropertiesObj);
                }

                if (invokers != null && !invokers.isEmpty()) {
                    List<Map<String, String>> simplifiedInvokers = new ArrayList<>();
                    for (Map<String, Object> invoker : invokers) {
                        Map<String, String> simplifiedInvoker = new HashMap<>();
                        simplifiedInvoker.put(INVOKER_ID, (String) invoker.get(INVOKER_ID));
                        simplifiedInvoker.put("invokerName", (String) invoker.get("invokerName"));
                        simplifiedInvoker.put("extensionName", (String) invoker.get("extensionName"));
                        simplifiedInvokers.add(simplifiedInvoker);
                    }
                    entityData.put(INVOKERS, simplifiedInvokers);
                }

                entityDataList.add(entityData);
            }

            // Log the merge results
            LOGGER.info("Extracted {} total entities (enriched: {}, workspace: {}, merged: {})",
                    entityDataList.size(), enrichedEntities.size(), workspaceEntities.size(), entityDataList.size());

        } catch (Exception e) {
            LOGGER.error("Error extracting full entity data: {}", e.getMessage(), e);
        }
        return entityDataList;
    }

    /**
     * Builds a unique key for an entity. Uses entityId + catalogId (same entity can exist in
     * multiple catalogs). Falls back to name|ecosystem|domain for backward compatibility.
     */
    private static String buildEntityKey(Map<String, Object> entity) {

        String entityId = (String) entity.get(ENTITY_ID);
        String catalogId = (String) entity.get(CATALOG_ID);
        if (entityId != null && !entityId.isEmpty()) {
            return entityId + "|" + (catalogId != null ? catalogId : "");
        }
        String entityName = entity.get(ENTITY_NAME) != null ? entity.get(ENTITY_NAME).toString() : "";
        String ecosystemName = entity.get(ECOSYSTEM_NAME) != null ? entity.get(ECOSYSTEM_NAME).toString() : "";
        String domainName = entity.get(DOMAIN_NAME) != null ? entity.get(DOMAIN_NAME).toString() : "";
        return entityName + "|" + ecosystemName + "|" + domainName;
    }

    /**
     * Extracts available options from a PickOne/PickList field.
     */
    @SuppressWarnings("unchecked")
    public static List<String> extractFieldOptions(Map<String, Object> field) {
        List<String> options = new ArrayList<>();

        try {
            Map<String, Object> fieldOptions = (Map<String, Object>) field.get("options");
            if (fieldOptions != null) {
                Map<String, Object> choices = (Map<String, Object>) fieldOptions.get("choices");
                if (choices != null) {
                    Object value = choices.get("value");
                    if (value instanceof List) {
                        for (Object item : (List<?>) value) {
                            if (item instanceof String) {
                                options.add((String) item);
                            } else if (item instanceof Map) {
                                Map<String, Object> itemMap = (Map<String, Object>) item;
                                String label = (String) itemMap.get("label");
                                if (label != null) {
                                    options.add(label);
                                }
                            }
                        }
                    }
                }
            }

            if (options.isEmpty()) {
                Map<String, Object> attributes = (Map<String, Object>) field.get("attributes");
                if (attributes != null) {
                    Object choices = attributes.get("choices");
                    if (choices instanceof List) {
                        for (Object item : (List<?>) choices) {
                            if (item instanceof String) {
                                options.add((String) item);
                            }
                        }
                    }
                }
            }
        } catch (Exception e) {
            LOGGER.debug("Error extracting field options: {}", e.getMessage());
        }

        return options;
    }

    /**
     * Extracts complete entity metadata from optionsSettings for a specific entity.
     *
     * @param entityName      Entity name to search for
     * @param catalogType     Catalog type (PRIVATE/WORKSPACE/APPLIANCE) - not used, kept for compatibility
     * @param ecosystemName   Ecosystem name
     * @param domainName      Domain name
     * @param optionsSettings Options settings containing workspaceEntitiesMetaData
     * @return Map containing entity metadata, or null if not found
     */
    public static Map<String, Object> extractEntityMetadata(String entityName, String catalogType, String ecosystemName, String domainName, Map<String, Object> optionsSettings) {
        return extractEntityMetadata(entityName, catalogType, ecosystemName, domainName, optionsSettings, null, null);
    }

    /**
     * Extracts complete entity metadata from optionsSettings for a specific entity with optional invokerId preference.
     *
     * @param entityName         Entity name to search for
     * @param catalogType        Catalog type (PRIVATE/WORKSPACE/APPLIANCE) - not used, kept for compatibility
     * @param ecosystemName      Ecosystem name
     * @param domainName         Domain name
     * @param optionsSettings    Options settings containing workspaceEntitiesMetaData
     * @param preferredInvokerId Optional invokerId to use if entity has multiple invokers (null to use first invoker)
     * @return Map containing entity metadata, or null if not found
     */
    public static Map<String, Object> extractEntityMetadata(String entityName, String catalogType, String ecosystemName, String domainName, Map<String, Object> optionsSettings, String preferredInvokerId, String preferredCatalogId) {

        LOGGER.debug("Extracting metadata for entity: {} ({}:{}:{})", entityName, catalogType, ecosystemName, domainName);

        try {
            // Extract workspaceEntitiesMetaData using utility method
            List<Map<String, Object>> entities = ManageInfoUtils.extractWorkspaceEntitiesMetaData(optionsSettings);
            if (entities == null) {
                LOGGER.warn("No workspaceEntitiesMetaData found in optionsSettings");
                return null;
            }

            for (Map<String, Object> entity : entities) {
                String currentEntityName = (String) entity.get(ENTITY_NAME);
                String currentEcosystemName = (String) entity.get(ECOSYSTEM_NAME);
                String currentDomainName = (String) entity.get(DOMAIN_NAME);

                if (entityName.equalsIgnoreCase(currentEntityName) && ecosystemName.equalsIgnoreCase(currentEcosystemName) && domainName.equalsIgnoreCase(currentDomainName)) {

                    LOGGER.debug("Found entity '{}' in workspaceEntitiesMetaData", entityName);
                    if (preferredInvokerId != null) {
                        LOGGER.info("Extracting metadata with preferred invokerId: {}", preferredInvokerId);
                    } else if (preferredCatalogId != null) {
                        LOGGER.info("Extracting metadata with preferred catalogId: {}", preferredCatalogId);
                    }
                    return buildMetadataFromWorkspaceEntitiesMetaData(entity, preferredInvokerId, preferredCatalogId);
                }
            }

            LOGGER.warn("Entity not found in workspaceEntitiesMetaData: {} ({}:{}:{})", entityName, catalogType, ecosystemName, domainName);
            return null;

        } catch (Exception e) {
            LOGGER.error("Error extracting metadata from workspaceEntitiesMetaData: {}", e.getMessage(), e);
            return null;
        }
    }

    /**
     * Builds the metadata map from workspaceEntitiesMetaData.
     * Handles both catalog entities (with catalogId) and workspace entities (with invokers).
     *
     * @param entity             The entity map from workspaceEntitiesMetaData
     * @param preferredInvokerId Optional invokerId to use if entity has multiple invokers
     * @param preferredCatalogId Optional catalogId to use (LLM's choice)
     * @return Map containing entity metadata
     */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> buildMetadataFromWorkspaceEntitiesMetaData(Map<String, Object> entity, String preferredInvokerId, String preferredCatalogId) {
        Map<String, Object> metadata = new HashMap<>();
        String entityName = (String) entity.get(ENTITY_NAME);
        String entityId = (String) entity.get(ENTITY_ID);
        String catalogId = (String) entity.get(CATALOG_ID);
        String domainId = (String) entity.get(DOMAIN_ID);
        String ecosystemId = (String) entity.get(ECOSYSTEM_ID);
        Map<String, String> registry = new HashMap<>();
        registry.put(ECOSYSTEM_ID, ecosystemId);
        registry.put(DOMAIN_ID, domainId);
        metadata.put(ENTITY_ID, entityId);
        metadata.put(ENTITY_NAME, entityName);

        List<Map<String, Object>> invokers = (List<Map<String, Object>>) entity.get(INVOKERS);

        // CRITICAL: Respect LLM's choice of definition source (Phase 1 confirmation)
        // If LLM provided catalogId, use catalog (even if invokers exist)
        // If LLM provided invokerId, use invoker (even if invokers list is empty - validate against definition sources)

        if (preferredCatalogId != null) {
            // LLM explicitly chose catalog as definition source
            registry.put(CATALOG_ID, catalogId);
            metadata.put(SOURCE, "entities");
            LOGGER.info("Using LLM-selected catalogId: {} for entity '{}'", catalogId, entityName);
        } else if (preferredInvokerId != null) {
            // LLM explicitly chose invoker as definition source
            // Validate that this invokerId exists in the entity's definition sources (invokers list OR supportedInvokers)
            String invokerId = null;

            if (invokers != null && !invokers.isEmpty()) {
                for (Map<String, Object> invoker : invokers) {
                    String invokerIdFromList = (String) invoker.get(INVOKER_ID);
                    if (preferredInvokerId.equals(invokerIdFromList)) {
                        invokerId = preferredInvokerId;
                        LOGGER.info("Using LLM-selected invokerId: {} for entity '{}' (found in invokers list)", invokerId, entityName);
                        break;
                    }
                }
            }

            if (invokerId == null) {
                // InvokerId not found in invokers list, but LLM selected it - use it anyway
                // This can happen if entity is catalog entity but LLM wants to use it via invoker
                invokerId = preferredInvokerId;
                LOGGER.warn("LLM-selected invokerId '{}' not found in invokers list for entity '{}', but using it as per LLM's choice", invokerId, entityName);
            }

            registry.put(INVOKER_ID, invokerId);
            metadata.put(INVOKER_ID, invokerId);
            metadata.put(SOURCE, SOURCE_WORKSPACE_ENTITIES);
        } else {
            // No LLM preference - use automatic logic
            boolean isWorkspaceEntity = invokers != null && !invokers.isEmpty();
            if (isWorkspaceEntity) {
                String invokerId = (String) invokers.getFirst().get(INVOKER_ID);
                registry.put(INVOKER_ID, invokerId);
                metadata.put(INVOKER_ID, invokerId);
                metadata.put(SOURCE, SOURCE_WORKSPACE_ENTITIES);
                LOGGER.debug("No LLM preference, using first invoker: {} for entity '{}'", invokerId, entityName);
            } else {
                registry.put(CATALOG_ID, catalogId);
                metadata.put(SOURCE, "entities");
                LOGGER.debug("No LLM preference, using catalogId: {} for entity '{}'", catalogId, entityName);
            }
        }

        metadata.put(REGISTRY, registry);

        List<Map<String, Object>> fieldsProperties = (List<Map<String, Object>>) entity.get(FIELDS_PROPERTIES);
        List<Map<String, Object>> fields = new ArrayList<>();

        if (fieldsProperties != null) {
            for (Map<String, Object> fieldProperty : fieldsProperties) {
                String fieldName = (String) fieldProperty.get("fieldName");
                Map<String, Object> field = (Map<String, Object>) fieldProperty.get("field");

                if (fieldName != null && field != null) {
                    String fieldType = (String) field.get("fieldType");
                    String simpleFieldType = fieldType != null && fieldType.contains(".") ? fieldType.substring(fieldType.lastIndexOf('.') + 1) : fieldType;

                    Map<String, Object> fieldInfo = new HashMap<>();
                    fieldInfo.put("name", fieldName);
                    fieldInfo.put("fieldType", simpleFieldType);

                    if ("PickOne".equals(simpleFieldType) || "PickList".equals(simpleFieldType) || "Checkboxes".equals(simpleFieldType)) {
                        List<String> options = extractFieldOptions(field);
                        if (options != null && !options.isEmpty()) {
                            fieldInfo.put("options", options);
                        }
                    }

                    fields.add(fieldInfo);
                }
            }
        }

        metadata.put("fields", fields);

        LOGGER.info("Successfully extracted metadata for entity '{}' from workspaceEntitiesMetaData", entityName);
        LOGGER.debug("Entity metadata: entityId={}, source={}, fields={}", entityId, metadata.get(SOURCE), fields.size());

        return metadata;
    }
}

