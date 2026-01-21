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

import app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.EntityInfoItemBuilder;
import app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.EntityDetectionUtils;
import app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.EntityMetadataUtils;
import app.krista.ksdk.entities.Entities;
import app.krista.model.entity.EntityAttributeField;
import app.krista.model.entity.EntityDefinition;
import app.krista.model.entity.EntityType;
import app.krista.model.entity.impl.RegistryReferences;
import com.google.gson.Gson;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

import static app.krista.extensions.ai.studio_ai.constants.Constants.*;

/**
 * Common entity operations used across step builders (detect, extract, identify, enrich, summarize).
 */
public class EntityService {

    private static final Logger LOGGER = LoggerFactory.getLogger(EntityService.class);
    private static final Gson GSON = new Gson();

    private final EntityInfoItemBuilder entityInfoItemBuilder;
    private final Entities entitiesRegistry;

    /** Constructor.
     * @param entitiesRegistry KSDK Entities registry
     */
    public EntityService(Entities entitiesRegistry) {
        this.entitiesRegistry = entitiesRegistry;
        this.entityInfoItemBuilder = new EntityInfoItemBuilder();
    }

    /** Returns true if the query mentions "entity"/"entities". */
    public boolean detectEntityReference(String query) {
        boolean hasEntityReference = EntityDetectionUtils.containsEntityReference(query);
        LOGGER.info("Entity reference detected in query: {}", hasEntityReference);
        return hasEntityReference;
    }

    /** Extracts full entity data from optionsSettings for LLM identification. */
    public List<Map<String, Object>> extractFullEntityData(Map<String, Object> optionsSettings) {
        LOGGER.info("Extracting full entity data for LLM identification");
        return EntityMetadataUtils.extractFullEntityData(optionsSettings);
    }

    /** Identifies specific entities mentioned in the query via LLM. */
    public List<Map<String, String>> identifyEntitiesInQuery(String query, List<Map<String, Object>> fullEntityData, LLMService llmService) {
        LOGGER.info("Identifying entities in query via LLM");
        List<Map<String, String>> identifiedEntities = EntityMetadataUtils.identifyEntitiesInQuery(query, fullEntityData, llmService);
        LOGGER.info("LLM identified {} entities: {}", identifiedEntities.size(), identifiedEntities);
        return identifiedEntities;
    }

    /** Enriches identified entities with field definitions via Entities.entityDefinition(). */
    public List<Map<String, String>> enrichEntitiesWithDefinitions(
            List<Map<String, String>> llmIdentifiedEntities,
            Map<String, Object> optionsSettings) {

        if (llmIdentifiedEntities == null || llmIdentifiedEntities.isEmpty()) {
            LOGGER.debug("No entities to enrich");
            return new ArrayList<>();
        }

        if (optionsSettings == null || !optionsSettings.containsKey(WORKSPACE_ENTITIES_METADATA)) {
            LOGGER.warn("{} not found in optionsSettings - cannot enrich entities", WORKSPACE_ENTITIES_METADATA);
            return llmIdentifiedEntities;
        }

        List<Map<String, String>> enrichedEntities = new ArrayList<>();

        // Extract workspaceEntitiesMetaData - it's directly a List, not wrapped in a Map
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> entities = (List<Map<String, Object>>) optionsSettings.get(WORKSPACE_ENTITIES_METADATA);

        if (entities == null || entities.isEmpty()) {
            LOGGER.warn("No entities found in {}", WORKSPACE_ENTITIES_METADATA);
            return llmIdentifiedEntities;
        }

        // For each LLM-identified entity, find matching metadata and call entityDefinition
        for (Map<String, String> identifiedEntity : llmIdentifiedEntities) {
            String entityName = identifiedEntity.get(ENTITY_NAME);
            String ecosystemName = identifiedEntity.get(ECOSYSTEM_NAME);
            String domainName = identifiedEntity.get(DOMAIN_NAME);
            String llmInvokerId = identifiedEntity.get(INVOKER_ID);
            String llmCatalogId = identifiedEntity.get(CATALOG_ID);

            LOGGER.info("=== Enriching entity: {} (ecosystem: {}, domain: {}) ===", entityName, ecosystemName, domainName);
            LOGGER.info("LLM provided - invokerId: {}, catalogId: {}", llmInvokerId, llmCatalogId);

            // Find matching entity in workspaceEntitiesMetaData
            Map<String, Object> matchingEntity = findMatchingEntity(entities, entityName, ecosystemName, domainName);

            if (matchingEntity == null) {
                LOGGER.warn("No matching entity found in workspaceEntitiesMetaData for: {} (ecosystem: {}, domain: {})",
                        entityName, ecosystemName, domainName);
                enrichedEntities.add(identifiedEntity);
                continue;
            }

            // Extract entity metadata for entityDefinition call
            String entityId = (String) matchingEntity.get(ENTITY_ID);
            String catalogId = (String) matchingEntity.get(CATALOG_ID);
            String domainId = (String) matchingEntity.get(DOMAIN_ID);
            String ecosystemId = (String) matchingEntity.get(ECOSYSTEM_ID);

            LOGGER.info("Matched entity metadata - entityId: {}, catalogId: {}", entityId, catalogId);

            // Build registry for entityDefinition call
            Map<String, String> registry = new HashMap<>();
            registry.put(ECOSYSTEM_ID, ecosystemId);
            registry.put(DOMAIN_ID, domainId);

            // Determine which invokerId/catalogId to use
            String invokerId = determineInvokerOrCatalogId(matchingEntity, llmInvokerId, llmCatalogId, catalogId, registry);

            try {
                // Call Entities.entityDefinition() to get complete field definitions
                LOGGER.info("Calling Entities.entityDefinition() for entity: {} (id: {})", entityName, entityId);

                EntityType entityType = new EntityType(entityName, entityId, RegistryReferences.wrap(registry));
                EntityDefinition entityDefinition = entitiesRegistry.getEntityDefinition(entityType);
                
                if (entityDefinition != null) {
                    Map<String, String> enrichedEntity = enrichEntityWithFields(identifiedEntity, entityDefinition, entityId, ecosystemId, domainId, catalogId);
                    enrichedEntities.add(enrichedEntity);
                    LOGGER.info("Successfully enriched entity {}", entityName);
                } else {
                    LOGGER.warn("entityDefinition returned no fields for entity: {}", entityName);
                    enrichedEntities.add(identifiedEntity);
                }
            } catch (Exception e) {
                LOGGER.error("Error calling Entities.entityDefinition() for entity: {} - {}", entityName, e.getMessage(), e);
                enrichedEntities.add(identifiedEntity);
            }
        }

        return enrichedEntities;
    }

    /** Builds a human-readable summary of identified entity metadata for LLM prompts. */
    public String buildEntityMetadataSummary(List<Map<String, String>> identifiedEntities, Map<String, Object> optionsSettings) {
        if (identifiedEntities == null || identifiedEntities.isEmpty()) {
            return "";
        }

        StringBuilder summary = new StringBuilder();
        summary.append("The following entities were identified in your query:\n\n");

        for (Map<String, String> entity : identifiedEntities) {
            String entityName = entity.get(ENTITY_NAME);
            String catalogType = entity.get(CATALOG_TYPE);
            String ecosystemName = entity.get(ECOSYSTEM_NAME);
            String domainName = entity.get(DOMAIN_NAME);
            String fieldsJson = entity.get(FIELDS);

            summary.append("- ").append(entityName);
            summary.append(" (").append(catalogType).append(":").append(ecosystemName).append(":").append(domainName).append(")");

            // Parse and display fields
            if (fieldsJson != null && !fieldsJson.isEmpty()) {
                try {
                    @SuppressWarnings("unchecked")
                    List<Map<String, Object>> fields = GSON.fromJson(fieldsJson, List.class);
                    if (fields != null && !fields.isEmpty()) {
                        summary.append("\n  Fields: ");
                        // Collect canonical field names to emit a machine-copyable JSON list as well
                        List<String> canonicalFieldNames = new ArrayList<>();
                        for (int i = 0; i < fields.size(); i++) {
                            Map<String, Object> field = fields.get(i);
                            String fieldName = (String) field.get(NAME);
                            String fieldType = (String) field.get(FIELD_TYPE);
                            if (fieldName != null) {
                                canonicalFieldNames.add(fieldName);
                            }
                            summary.append(fieldName).append(" (").append(fieldType).append(")");
                            if (i < fields.size() - 1) {
                                summary.append(", ");
                            }
                        }
                        // Add a JSON array of exact field names for the model to copy verbatim (helps enforce case)
                        try {
                            String allowedJson = GSON.toJson(canonicalFieldNames);
                            summary.append("\n  Allowed subfields (JSON exact names): ").append(allowedJson);
                        } catch (Exception ignore) {
                            // Non-fatal; keep summary readable
                        }
                    } else {
                        summary.append("\n  Fields: (no fields)");
                    }
                } catch (Exception e) {
                    LOGGER.warn("Failed to parse fields JSON for entity {}: {}", entityName, e.getMessage());
                    summary.append("\n  Fields: (error parsing fields)");
                }
            } else {
                summary.append("\n  Fields: (no fields)");
            }

            summary.append("\n");
        }

        return summary.toString();
    }

    /** Extracts entity metadata from optionsSettings by entity name. */
    @SuppressWarnings("unchecked")
    public Map<String, Object> extractEntityMetadata(String entityName, Map<String, Object> optionsSettings) {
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

            if (entities == null || entities.isEmpty()) {
                LOGGER.warn("No entities found in {}", WORKSPACE_ENTITIES_METADATA);
                return null;
            }

            // Find matching entity by name (case-insensitive)
            for (Map<String, Object> entity : entities) {
                String currentEntityName = (String) entity.get(ENTITY_NAME);
                if (entityName.equalsIgnoreCase(currentEntityName)) {
                    LOGGER.info("Found entity '{}' in {}", entityName, WORKSPACE_ENTITIES_METADATA);
                    return buildEntityMetadataFromWorkspaceEntitiesMetaData(entity);
                }
            }

            LOGGER.warn("Entity '{}' not found in workspaceEntitiesMetaData", entityName);
            return null;

        } catch (Exception e) {
            LOGGER.error("Error extracting entity metadata from workspaceEntitiesMetaData: {}", e.getMessage(), e);
            return null;
        }
    }

    // Helper methods

    /** Finds matching entity in workspaceEntitiesMetaData by name, ecosystem, and domain. */
    public Map<String, Object> findMatchingEntity(List<Map<String, Object>> entities,
                                                    String entityName,
                                                    String ecosystemName,
                                                    String domainName) {
        for (Map<String, Object> entity : entities) {
            String currentEntityName = (String) entity.get(ENTITY_NAME);
            String currentEcosystemName = (String) entity.get(ECOSYSTEM_NAME);
            String currentDomainName = (String) entity.get(DOMAIN_NAME);

            if (entityName.equalsIgnoreCase(currentEntityName) &&
                    ecosystemName.equalsIgnoreCase(currentEcosystemName) &&
                    domainName.equalsIgnoreCase(currentDomainName)) {
                LOGGER.info("Found matching entity: {} in ecosystem: {}, domain: {}", entityName, ecosystemName, domainName);
                return entity;
            }
        }

        LOGGER.warn("No matching entity found for: {} (ecosystem: {}, domain: {})", entityName, ecosystemName, domainName);
        return null;
    }

    /** Builds entity metadata (fields + registry) from workspaceEntitiesMetaData. */
    @SuppressWarnings("unchecked")
    public Map<String, Object> buildEntityMetadataFromWorkspaceEntitiesMetaData(Map<String, Object> entity) {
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
                    String simpleFieldType = fieldType != null && fieldType.contains(".")
                            ? fieldType.substring(fieldType.lastIndexOf('.') + 1)
                            : fieldType;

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

    /** Determines which invokerId or catalogId to use for entity enrichment (LLM over metadata). */
    @SuppressWarnings("unchecked")
    private String determineInvokerOrCatalogId(Map<String, Object> matchingEntity, String llmInvokerId,
                                                String llmCatalogId, String catalogId, Map<String, String> registry) {
        String invokerId = null;
        List<Map<String, Object>> invokers = (List<Map<String, Object>>) matchingEntity.get(INVOKERS);

        // Log available invokers
        if (invokers != null && !invokers.isEmpty()) {
            LOGGER.info("Entity has {} invokers", invokers.size());
        } else {
            LOGGER.info("Entity has no invokers (catalog entity)");
        }

        // Priority 1: Use invokerId/catalogId from LLM response if present
        if (llmInvokerId != null) {
            // Validate that the LLM-provided invokerId exists in the entity's invokers list
            boolean invokerFound = false;
            if (invokers != null && !invokers.isEmpty()) {
                for (Map<String, Object> invoker : invokers) {
                    String invokerIdFromMetadata = (String) invoker.get(INVOKER_ID);
                    if (llmInvokerId.equals(invokerIdFromMetadata)) {
                        invokerFound = true;
                        break;
                    }
                }
            }

            if (invokerFound || invokers == null || invokers.isEmpty()) {
                invokerId = llmInvokerId;
                registry.put(INVOKER_ID, invokerId);
            } else {
                LOGGER.warn("LLM provided invokerId {} not found in entity's invokers list", llmInvokerId);
                invokerId = (String) invokers.get(0).get(INVOKER_ID);
                registry.put(INVOKER_ID, invokerId);
                LOGGER.warn("Falling back to first invokerId from metadata: {}", invokerId);
            }
        } else if (llmCatalogId != null) {
            registry.put(CATALOG_ID, llmCatalogId);
            LOGGER.info("Using catalogId from LLM response: {}", llmCatalogId);
        } else {
            // Priority 2: Fallback to metadata if LLM didn't provide invokerId/catalogId
            if (invokers != null && !invokers.isEmpty()) {
                invokerId = (String) invokers.get(0).get(INVOKER_ID);
                registry.put(INVOKER_ID, invokerId);
                LOGGER.debug("Using first invokerId from metadata: {}", invokerId);
            } else {
                registry.put(CATALOG_ID, catalogId);
                LOGGER.debug("Using catalogId from metadata: {}", catalogId);
            }
        }

        return invokerId;
    }

    /** Adds field definitions from EntityDefinition to the identified entity. */
    private Map<String, String> enrichEntityWithFields(Map<String, String> identifiedEntity,
                                                        EntityDefinition entityDefinition,
                                                        String entityId, String ecosystemId,
                                                        String domainId, String catalogId) {
        Map<String, String> enrichedEntity = new HashMap<>(identifiedEntity);
        Map<String, EntityAttributeField> attributeFields = entityDefinition.getAttributeFields();

        // Convert attributeFields map to a list of field definitions
        List<Map<String, Object>> fieldsList = new ArrayList<>();
        if (attributeFields != null && !attributeFields.isEmpty()) {
            for (Map.Entry<String, EntityAttributeField> entry : attributeFields.entrySet()) {
                String fieldName = entry.getKey();
                EntityAttributeField field = entry.getValue();

                Map<String, Object> fieldDef = new HashMap<>();
                fieldDef.put(NAME, fieldName);
                fieldDef.put(FIELD_TYPE, field.getFieldType());
                fieldsList.add(fieldDef);

                LOGGER.debug("Added field: {} (type: {})", fieldName, field.getFieldType());
            }
        }

        enrichedEntity.put(ENTITY_ID, entityId);
        enrichedEntity.put(ECOSYSTEM_ID, ecosystemId);
        enrichedEntity.put(DOMAIN_ID, domainId);
        enrichedEntity.put(CATALOG_ID, catalogId);
        enrichedEntity.put(FIELDS, GSON.toJson(fieldsList));

        LOGGER.info("Successfully enriched entity with {} fields", fieldsList.size());
        return enrichedEntity;
    }

    // ==================== COMMON UTILITY METHODS ====================

    /** Finds an entity by name in the identified list (case-insensitive, normalized). */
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

    /** Normalizes entity name by removing spaces and lowercasing. */
    private static String normalizeEntityName(String name) {
        if (name == null) {
            return "";
        }
        return name.replaceAll("\\s+", "").toLowerCase();
    }

}

