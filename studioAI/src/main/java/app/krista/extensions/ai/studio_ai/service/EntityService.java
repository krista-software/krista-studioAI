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

import app.krista.ksdk.entities.Entities;
import app.krista.ksdk.workspace.EntityMetaData;
import app.krista.model.entity.EntityAttributeField;
import app.krista.model.entity.EntityDefinition;
import app.krista.model.entity.EntityType;
import app.krista.model.entity.impl.RegistryReferences;
import com.google.gson.Gson;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.Constants.*;

/**
 * Common entity operations used across step builders (detect, extract, identify, enrich, summarize).
 */
public class EntityService {

    private static final Logger LOGGER = LoggerFactory.getLogger(EntityService.class);
    private static final Gson GSON = new Gson();

    private final Entities entitiesRegistry;

    /**
     * Constructor.
     *
     * @param entitiesRegistry KSDK Entities registry
     */
    public EntityService(Entities entitiesRegistry) {
        this.entitiesRegistry = entitiesRegistry;
    }

    /**
     * Enriches identified entities with field definitions via Entities.entityDefinition().
     */
    public List<Map<String, String>> enrichEntitiesWithDefinitions(List<Map<String, String>> llmIdentifiedEntities, Map<String, Object> optionsSettings, SystemDataProvider systemDataProvider) {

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
        @SuppressWarnings("unchecked") List<Map<String, Object>> entities = (List<Map<String, Object>>) optionsSettings.get(WORKSPACE_ENTITIES_METADATA);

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
                LOGGER.warn("No matching entity found in workspaceEntitiesMetaData for: {} (ecosystem: {}, domain: {})", entityName, ecosystemName, domainName);
                enrichedEntities.add(identifiedEntity);
                continue;
            }

            // Extract entity metadata for entityDefinition call
            String entityId = (String) matchingEntity.get(ENTITY_ID);
            String catalogId = (String) matchingEntity.get(CATALOG_ID);
            String domainId = (String) matchingEntity.get(DOMAIN_ID);
            String ecosystemId = (String) matchingEntity.get(ECOSYSTEM_ID);

            LOGGER.info("Matched entity metadata - entityId: {}, catalogId: {}", entityId, catalogId);

            // Build registry for entityDefinition call — always include catalogId
            Map<String, String> registry = new HashMap<>();
            registry.put(ECOSYSTEM_ID, ecosystemId);
            registry.put(DOMAIN_ID, domainId);
            registry.put(CATALOG_ID, catalogId);

            // Determine which invokerId to use (adds invokerId to registry if available)
            String invokerId = determineInvokerOrCatalogId(matchingEntity, llmInvokerId, llmCatalogId, catalogId, registry);

            try {
                // Log all data being passed to entityDefinition call for debugging
                LOGGER.info("=== entityDefinition() call params for '{}' ===", entityName);
                LOGGER.info("  entityName: '{}'", entityName);
                LOGGER.info("  entityId: '{}'", entityId);
                LOGGER.info("  catalogId: '{}'", catalogId);
                LOGGER.info("  invokerId (resolved): '{}'", invokerId);

                EntityType entityType = new EntityType(entityName, entityId, RegistryReferences.wrap(registry));
                EntityDefinition entityDefinition = entitiesRegistry.getEntityDefinition(entityType);
                LOGGER.info("EntityDefinition result for '{}': {}", entityName, entityDefinition);

                // Call SystemDataProvider.getEntityMetaData() to get invokers and catalogs from CatalogRequestEntityService
                // Use the same EntityType that was used for getEntityDefinition()
                EntityMetaData entityMetaDataObj = systemDataProvider.getEntityMetaData(entityType);

                // Log detailed information about the EntityDefinition result
                if (entityDefinition != null) {
                    Map<String, EntityAttributeField> attributeFields = entityDefinition.getAttributeFields();
                    int fieldCount = (attributeFields != null) ? attributeFields.size() : 0;
                    LOGGER.info("EntityDefinition returned successfully for '{}': {} fields", entityName, fieldCount);

                    if (attributeFields != null && !attributeFields.isEmpty()) {
                        LOGGER.info("Field details for '{}':", entityName);
                        for (Map.Entry<String, EntityAttributeField> entry : attributeFields.entrySet()) {
                            String fieldName = entry.getKey();
                            EntityAttributeField field = entry.getValue();
                            LOGGER.info("  - Field: '{}', Type: '{}'", fieldName, field.getFieldType());
                        }
                    } else {
                        LOGGER.info("EntityDefinition for '{}' has no attribute fields (empty or null)", entityName);
                    }

                    Map<String, String> enrichedEntity = enrichEntityWithFields(identifiedEntity, entityDefinition, entityMetaDataObj, entityId, ecosystemId, domainId, catalogId);
                    enrichedEntities.add(enrichedEntity);
                    LOGGER.info("Successfully enriched entity {}", entityName);
                } else {
                    LOGGER.warn("getEntityDefinition() returned NULL for entity: {}", entityName);
                    // Add error marker to indicate failure
                    Map<String, String> failedEntity = new HashMap<>(identifiedEntity);
                    failedEntity.put("enrichmentError", "Entity definition returned no fields");
                    enrichedEntities.add(failedEntity);
                }
            } catch (Exception e) {
                LOGGER.error("Error calling Entities.entityDefinition() for entity: {} - {}", entityName, e.getMessage(), e);
                // Add error marker to indicate failure
                Map<String, String> failedEntity = new HashMap<>(identifiedEntity);
                failedEntity.put("enrichmentError", e.getMessage());
                enrichedEntities.add(failedEntity);
            }
        }

        return enrichedEntities;
    }

    /**
     * Builds a human-readable summary of identified entity metadata for LLM prompts.
     * Includes entity fields AND metadata (definition sources + store sources).
     */
    @SuppressWarnings("unchecked")
    public String buildEntityMetadataSummary(List<Map<String, String>> identifiedEntities, Map<String, Object> optionsSettings) {
        if (identifiedEntities == null || identifiedEntities.isEmpty()) {
            return "";
        }

        StringBuilder summary = new StringBuilder();
        summary.append("The following entities were identified in your query:\n\n");

        for (Map<String, String> entity : identifiedEntities) {
            String entityName = entity.get(ENTITY_NAME);
            String entityId = entity.get(ENTITY_ID);
            String catalogType = entity.get(CATALOG_TYPE);
            String ecosystemName = entity.get(ECOSYSTEM_NAME);
            String domainName = entity.get(DOMAIN_NAME);
            String fieldsJson = entity.get(FIELDS);
            String metadataJson = entity.get("metadata");

            summary.append("- ").append(entityName);
            if (entityId != null && !entityId.isEmpty()) {
                summary.append(" [entityId: ").append(entityId).append("]");
            }
            summary.append(" (").append(catalogType).append(":").append(ecosystemName).append(":").append(domainName).append(")");

            // Parse and display fields with full subfield structure
            if (fieldsJson != null && !fieldsJson.isEmpty()) {
                try {
                    @SuppressWarnings("unchecked") List<Map<String, Object>> fields = GSON.fromJson(fieldsJson, List.class);
                    if (fields != null && !fields.isEmpty()) {
                        summary.append("\n  Fields:");
                        buildFieldsSummary(summary, fields, "    ");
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

            // Add metadata (definition sources + store sources) - CONCISE format
            if (metadataJson != null && !metadataJson.isEmpty()) {
                try {
                    Map<String, Object> metadata = GSON.fromJson(metadataJson, Map.class);

                    // Definition sources (where entity definition comes from)
                    List<Map<String, Object>> defSources = (List<Map<String, Object>>) metadata.get("definitionSources");
                    if (defSources != null && !defSources.isEmpty()) {
                        // Separate catalogs and invokers for clarity
                        List<String> catalogs = new ArrayList<>();
                        List<String> invokers = new ArrayList<>();

                        for (Map<String, Object> source : defSources) {
                            String type = (String) source.get("type");
                            Map<String, Object> info = (Map<String, Object>) source.get("info");
                            String name = (String) info.get("name");
                            String id = (String) info.get("id");

                            if (name == null || name.trim().isEmpty()) {
                                catalogs.add("Catalog" + " (" + id + ")");
                                continue;
                            }

                            if ("catalog".equals(type)) {
                                catalogs.add(name + " (" + id + ")");
                            } else if ("invoker".equals(type)) {
                                invokers.add(name + " (" + id + ")");
                            }
                        }

                        // Display catalogs first, then invokers (only if at least one exists)
                        if (!catalogs.isEmpty() || !invokers.isEmpty()) {
                            summary.append("\n  Definition sources:");
                            if (!catalogs.isEmpty()) {
                                summary.append("\n    Catalogs: ").append(String.join(", ", catalogs));
                            }
                            if (!invokers.isEmpty()) {
                                summary.append("\n    Invokers: ").append(String.join(", ", invokers));
                            }
                        }
                    }

                    // Store sources (where entity data can be stored)
                    @SuppressWarnings("unchecked")
                    List<Map<String, Object>> storeSources = (List<Map<String, Object>>) metadata.get("storeSources");
                    if (storeSources != null && !storeSources.isEmpty()) {
                        List<String> storeInvokers = new ArrayList<>();

                        for (Map<String, Object> source : storeSources) {
                            @SuppressWarnings("unchecked")
                            Map<String, Object> info = (Map<String, Object>) source.get("info");
                            String name = (String) info.get("name");
                            String id = (String) info.get("id");

                            // Skip empty names
                            if (name == null || name.trim().isEmpty()) {
                                continue;
                            }

                            storeInvokers.add(name + " (" + id + ")");
                        }

                        if (!storeInvokers.isEmpty()) {
                            summary.append("\n  Store sources: ").append(String.join(", ", storeInvokers));
                        } else {
                            summary.append("\n  Store sources: (none available)");
                        }
                    } else {
                        summary.append("\n  Store sources: (none available)");
                    }
                } catch (Exception e) {
                    LOGGER.warn("Failed to parse metadata JSON for entity {}: {}", entityName, e.getMessage());
                }
            }

            summary.append("\n");
        }

        String result = summary.toString();
        LOGGER.info("========== ENTITY METADATA SUMMARY ==========");
        LOGGER.info("Summary length: {} characters", result.length());
        LOGGER.info("Summary content:\n{}", result);
        LOGGER.info("=============================================");
        return result;
    }

    // Built-in subfield definitions for complex types (same as EntitySubFieldValueBuilder)
    // IMPORTANT: These names must match EXACTLY what KSDK expects (camelCase)
    private static final Map<String, List<Map<String, String>>> BUILTIN_SUBFIELDS = Map.of("Address", List.of(Map.of("name", "street", "fieldType", "Street"), Map.of("name", "street2", "fieldType", "Street2"), Map.of("name", "city", "fieldType", "City"), Map.of("name", "state", "fieldType", "State"), Map.of("name", "postalCode", "fieldType", "PostalCode"), Map.of("name", "country", "fieldType", "Country")), "DateRange", List.of(Map.of("name", "from", "fieldType", "Date"), Map.of("name", "to", "fieldType", "Date")), "DateTimeRange", List.of(Map.of("name", "from", "fieldType", "DateTime"), Map.of("name", "to", "fieldType", "DateTime")), "Location", List.of(Map.of("name", "latitude", "fieldType", "Number"), Map.of("name", "longitude", "fieldType", "Number")));

    /**
     * Recursively builds a summary of fields including subfields for MultiField types.
     * This ensures the LLM knows the complete structure of complex fields.
     */
    @SuppressWarnings("unchecked")
    private void buildFieldsSummary(StringBuilder summary, List<Map<String, Object>> fields, String indent) {
        for (Map<String, Object> field : fields) {
            String fieldName = (String) field.get(NAME);
            String fieldType = (String) field.get(FIELD_TYPE);
            String simpleType = extractSimpleFieldType(fieldType);

            summary.append("\n").append(indent).append("- ").append(fieldName).append(" (").append(simpleType).append(")");

            // Show searchable tag — only for searchable fields
            Object searchableObj = field.get("searchable");
            if (Boolean.TRUE.equals(searchableObj)) {
                summary.append(" [searchable]");
            }

            // Check for subFields (MultiField structure from KSDK) - multiple possible locations
            List<Map<String, Object>> subFields = getSubFieldsFromField(field);
            if (subFields != null && !subFields.isEmpty()) {
                summary.append(" with subfields:");
                buildFieldsSummary(summary, subFields, indent + "  ");
            } else {
                // If no KSDK subFields, check for built-in subfield definitions
                List<Map<String, String>> builtinSubFields = BUILTIN_SUBFIELDS.get(simpleType);
                if (builtinSubFields != null && !builtinSubFields.isEmpty()) {
                    summary.append(" with subfields:");
                    for (Map<String, String> subField : builtinSubFields) {
                        String subFieldName = subField.get("name");
                        String subFieldType = subField.get("fieldType");
                        summary.append("\n").append(indent).append("  ").append("- ").append(subFieldName).append(" (").append(subFieldType).append(")");
                    }
                }
            }

            // Check for innerFieldType (List structure)
            Object innerFieldTypeObj = field.get("innerFieldType");
            if (innerFieldTypeObj != null) {
                if (innerFieldTypeObj instanceof String) {
                    summary.append(" of ").append(extractSimpleFieldType((String) innerFieldTypeObj));
                } else if (innerFieldTypeObj instanceof List) {
                    List<Map<String, Object>> innerFields = (List<Map<String, Object>>) innerFieldTypeObj;
                    if (!innerFields.isEmpty()) {
                        summary.append(" containing:");
                        buildFieldsSummary(summary, innerFields, indent + "  ");
                    }
                }
            }

            // Check for choices (PickOne/PickList/Checkboxes)
            List<String> choices = getOptionsFromField(field);
            if (choices != null && !choices.isEmpty()) {
                summary.append(" [choices: ").append(String.join(", ", choices)).append("]");
            }
        }
    }

    /**
     * Extracts subFields from a field, checking multiple possible locations.
     */
    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> getSubFieldsFromField(Map<String, Object> field) {
        // Priority 1: Direct subFields property
        Object subFieldsObj = field.get("subFields");
        if (subFieldsObj instanceof List) {
            return (List<Map<String, Object>>) subFieldsObj;
        }

        // Priority 2: attributeValues.fields (for nested MultiField)
        Object attrValues = field.get("attributeValues");
        if (attrValues instanceof Map) {
            Object nestedFields = ((Map<String, Object>) attrValues).get("fields");
            if (nestedFields instanceof List) {
                return (List<Map<String, Object>>) nestedFields;
            }
        }

        return null;
    }

    /**
     * Extracts options from a field, checking multiple possible locations.
     */
    @SuppressWarnings("unchecked")
    private List<String> getOptionsFromField(Map<String, Object> field) {
        // Priority 1: Direct options property
        Object optionsObj = field.get("options");
        if (optionsObj instanceof List) {
            return (List<String>) optionsObj;
        }

        // Priority 2: attributeValues.options (for PickOne/PickList/Checkboxes)
        Object attrValues = field.get("attributeValues");
        if (attrValues instanceof Map) {
            Object attrOptions = ((Map<String, Object>) attrValues).get("options");
            if (attrOptions instanceof List) {
                return (List<String>) attrOptions;
            }
        }

        return null;
    }

    /** Extracts simple field type from fully qualified class name. */
    private String extractSimpleFieldType(String fieldType) {
        if (fieldType == null) return "Unknown";
        int lastDot = fieldType.lastIndexOf('.');
        return lastDot >= 0 ? fieldType.substring(lastDot + 1) : fieldType;
    }

    /**
     * Extracts entity metadata from optionsSettings by entity name.
     * Delegates to EntityMetadataExtractor utility class.
     */
    public Map<String, Object> extractEntityMetadata(String entityName, Map<String, Object> optionsSettings) {

        return EntityMetadataExtractor.extractEntityMetadata(entityName, optionsSettings);
    }

    /**
     * Extracts entity metadata from optionsSettings by entityId (precise) or entity name (fallback).
     * Uses entityId for precise matching when multiple entities share the same name.
     */
    public Map<String, Object> extractEntityMetadata(String entityName, String entityId, Map<String, Object> optionsSettings) {

        return EntityMetadataExtractor.extractEntityMetadata(entityName, entityId, optionsSettings);
    }

    /**
     * Finds matching entity in workspaceEntitiesMetaData by name, ecosystem, and domain.
     * Delegates to EntityMetadataExtractor utility class.
     */
    public Map<String, Object> findMatchingEntity(List<Map<String, Object>> entities, String entityName, String ecosystemName, String domainName) {
        return EntityMetadataExtractor.findMatchingEntity(entities, entityName, ecosystemName, domainName);
    }

    /**
     * Builds entity metadata (fields + registry) from workspaceEntitiesMetaData.
     * Delegates to EntityMetadataExtractor utility class.
     */
    public Map<String, Object> buildEntityMetadataFromWorkspaceEntitiesMetaData(Map<String, Object> entity) {
        return EntityMetadataExtractor.buildEntityMetadataFromWorkspaceEntitiesMetaData(entity);
    }

    /**
     * Determines which invokerId or catalogId to use for entity enrichment (LLM over metadata).
     */
    @SuppressWarnings("unchecked")
    private String determineInvokerOrCatalogId(Map<String, Object> matchingEntity, String llmInvokerId, String llmCatalogId, String catalogId, Map<String, String> registry) {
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
                invokerId = selectBestInvoker(matchingEntity, invokers);
                registry.put(INVOKER_ID, invokerId);
                LOGGER.warn("Falling back to best invokerId from metadata: {}", invokerId);
            }
        } else if (llmCatalogId != null) {
            registry.put(CATALOG_ID, llmCatalogId);
            LOGGER.info("Using catalogId from LLM response: {}", llmCatalogId);
            // For APPLIANCE entities, catalogId alone is not enough — also need invokerId
            if (invokers != null && !invokers.isEmpty()) {
                invokerId = selectBestInvoker(matchingEntity, invokers);
                registry.put(INVOKER_ID, invokerId);
                LOGGER.info("APPLIANCE entity: also added invokerId to registry: {}", invokerId);
            }
        } else {
            // Priority 2: Fallback to metadata if LLM didn't provide invokerId/catalogId
            if (invokers != null && !invokers.isEmpty()) {
                invokerId = selectBestInvoker(matchingEntity, invokers);
                registry.put(INVOKER_ID, invokerId);
                LOGGER.info("Using invokerId from metadata: {}", invokerId);
            } else {
                registry.put(CATALOG_ID, catalogId);
                LOGGER.debug("Using catalogId from metadata: {}", catalogId);
            }
        }

        return invokerId;
    }

    /**
     * Selects the best invoker for entity definition calls.
     * For APPLIANCE entities with multiple invokers, prefers the non-KME (source system) invoker
     * since entity definitions must be fetched from the original source (e.g., Jira, ServiceNow).
     * KME invokers are local management invokers and don't have the entity definition.
     */
    private String selectBestInvoker(Map<String, Object> matchingEntity, List<Map<String, Object>> invokers) {
        String catalogType = (String) matchingEntity.get(CATALOG_TYPE);

        // For APPLIANCE entities with multiple invokers, prefer non-KME invoker
        if ("APPLIANCE".equalsIgnoreCase(catalogType) && invokers.size() > 1) {
            for (Map<String, Object> invoker : invokers) {
                String extensionName = (String) invoker.get("extensionName");
                if (extensionName != null && !extensionName.startsWith("Krista Managed Entities")) {
                    String selectedId = (String) invoker.get(INVOKER_ID);
                    LOGGER.info("APPLIANCE entity: selected source invoker '{}' (extension: {})", selectedId, extensionName);
                    return selectedId;
                }
            }
        }

        // Default: first invoker
        String defaultId = (String) invokers.get(0).get(INVOKER_ID);
        LOGGER.info("Using first invoker: {}", defaultId);
        return defaultId;
    }

    /**
     * Adds field definitions from EntityDefinition and invokers from EntityMetaData to the identified entity.
     * Delegates to EntityFieldEnricher utility class.
     */
    private Map<String, String> enrichEntityWithFields(Map<String, String> identifiedEntity, EntityDefinition entityDefinition, EntityMetaData entityMetaDataObj, String entityId, String ecosystemId, String domainId, String catalogId) {
        return EntityFieldEnricher.enrichEntityWithFields(identifiedEntity, entityDefinition, entityMetaDataObj, entityId, ecosystemId, domainId, catalogId);
    }

    /** Finds an entity by name in the identified list (case-insensitive, normalized).
     * Delegates to EntityMetadataExtractor utility class.
     */
    public static Map<String, String> findEntityInIdentifiedList(String entityName, List<Map<String, String>> identifiedEntities) {
        return EntityMetadataExtractor.findEntityInIdentifiedList(entityName, identifiedEntities);
    }

}