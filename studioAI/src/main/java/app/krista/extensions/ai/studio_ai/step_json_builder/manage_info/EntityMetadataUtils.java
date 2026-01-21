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

import app.krista.extensions.ai.studio_ai.prompts.EntityIdentificationPrompt;
import app.krista.extensions.ai.studio_ai.service.LLMService;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.Constants.*;
import static app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.EntityDetectionUtils.estimateTokens;

/**
 * Utility class for extracting and processing entity metadata.
 * Handles entity identification, metadata extraction, and field processing.
 */
public final class EntityMetadataUtils {

    private static final Logger LOGGER = LoggerFactory.getLogger(EntityMetadataUtils.class);
    private static final Gson GSON = new Gson();

    private EntityMetadataUtils() {
        // Utility class - prevent instantiation
    }

    /**
     * Extracts full entity metadata for LLM entity identification.
     *
     * @param optionsSettings The options settings containing workspaceEntitiesMetaData
     * @return List of entity metadata maps
     */
    @SuppressWarnings("unchecked")
    public static List<Map<String, Object>> extractFullEntityData(Map<String, Object> optionsSettings) {
        List<Map<String, Object>> entityDataList = new ArrayList<>();

        try {
            Object metadataObj = optionsSettings.get(WORKSPACE_ENTITIES_METADATA);
            if (metadataObj == null) {
                LOGGER.warn("No {} found in optionsSettings", WORKSPACE_ENTITIES_METADATA);
                return entityDataList;
            }

            List<Map<String, Object>> entities = (List<Map<String, Object>>) metadataObj;
            if (entities.isEmpty()) {
                LOGGER.warn("No entities found in {}", WORKSPACE_ENTITIES_METADATA);
                return entityDataList;
            }

            for (Map<String, Object> entity : entities) {
                String entityName = (String) entity.get(ENTITY_NAME);
                String ecosystemName = (String) entity.get(ECOSYSTEM_NAME);
                String domainName = (String) entity.get(DOMAIN_NAME);
                String catalogId = (String) entity.get(CATALOG_ID);
                String entityId = (String) entity.get(ENTITY_ID);
                String catalogType = (String) entity.get(CATALOG_TYPE);
                List<Map<String, Object>> invokers = (List<Map<String, Object>>) entity.get(INVOKERS);

                if (entityName == null || ecosystemName == null || domainName == null) {
                    LOGGER.warn("Skipping entity with missing required fields: {}", entity);
                    continue;
                }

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

            LOGGER.info("Extracted {} entities from workspaceEntitiesMetaData", entityDataList.size());

        } catch (Exception e) {
            LOGGER.error("Error extracting full entity data: {}", e.getMessage(), e);
        }
        return entityDataList;
    }

    /**
     * Identifies entities mentioned in the user query by making an LLM call.
     *
     * @param query          User query to analyze
     * @param fullEntityData Full entity metadata list
     * @param llmService     LLM service for making the identification call
     * @return List of identified entities with their metadata
     */
    @SuppressWarnings("unchecked")
    public static List<Map<String, String>> identifyEntitiesInQuery(
            String query,
            List<Map<String, Object>> fullEntityData,
            LLMService llmService) {

        List<Map<String, String>> identifiedEntities = new ArrayList<>();

        try {
            String prompt = EntityIdentificationPrompt.get(fullEntityData, query);
            int promptTokens = estimateTokens(prompt);
            int queryTokens = estimateTokens(query);
            int estimatedInputTokens = promptTokens + queryTokens;

            LOGGER.info("Entity identification LLM call - Estimated input tokens: {} (prompt: {}, query: {})",
                    estimatedInputTokens, promptTokens, queryTokens);

            String llmResponse = llmService.getAnswerFromLLM(List.of(prompt), query);
            int responseTokens = estimateTokens(llmResponse);

            LOGGER.info("Entity identification LLM response - Estimated tokens: {} (input: {}, output: {})",
                    estimatedInputTokens + responseTokens, estimatedInputTokens, responseTokens);
            LOGGER.info("Entity identification LLM response: {}", llmResponse);

            Type responseType = new TypeToken<Map<String, Object>>() {
            }.getType();
            Map<String, Object> response = GSON.fromJson(llmResponse, responseType);

            Object entitiesObj = response.get("entities");
            if (entitiesObj instanceof List) {
                List<Map<String, Object>> entities = (List<Map<String, Object>>) entitiesObj;

                for (Map<String, Object> entity : entities) {
                    String entityName = (String) entity.get(ENTITY_NAME);
                    String catalogType = (String) entity.get(CATALOG_TYPE);
                    String ecosystemName = (String) entity.get(ECOSYSTEM_NAME);
                    String domainName = (String) entity.get(DOMAIN_NAME);
                    String invokerId = (String) entity.get(INVOKER_ID);
                    String catalogId = (String) entity.get(CATALOG_ID);
                    String storeInvokerId = (String) entity.get(STORE_INVOKER_ID);

                    if (entityName != null && catalogType != null && ecosystemName != null && domainName != null) {
                        Map<String, String> identifiedEntity = new HashMap<>();
                        identifiedEntity.put(ENTITY_NAME, entityName);
                        identifiedEntity.put(CATALOG_TYPE, catalogType);
                        identifiedEntity.put(ECOSYSTEM_NAME, ecosystemName);
                        identifiedEntity.put(DOMAIN_NAME, domainName);

                        if (invokerId != null) {
                            identifiedEntity.put(INVOKER_ID, invokerId);
                        } else if (catalogId != null) {
                            identifiedEntity.put(CATALOG_ID, catalogId);
                        }

                        if (storeInvokerId != null) {
                            identifiedEntity.put(STORE_INVOKER_ID, storeInvokerId);
                        }

                        identifiedEntities.add(identifiedEntity);
                    }
                }

                LOGGER.info("Successfully identified {} entities from query", identifiedEntities.size());
            }

        } catch (Exception e) {
            LOGGER.error("Error identifying entities in query: {}", e.getMessage(), e);
        }

        return identifiedEntities;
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
    @SuppressWarnings("unchecked")
    public static Map<String, Object> extractEntityMetadata(
            String entityName,
            String catalogType,
            String ecosystemName,
            String domainName,
            Map<String, Object> optionsSettings) {
        return extractEntityMetadata(entityName, catalogType, ecosystemName, domainName, optionsSettings, null);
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
    @SuppressWarnings("unchecked")
    public static Map<String, Object> extractEntityMetadata(
            String entityName,
            String catalogType,
            String ecosystemName,
            String domainName,
            Map<String, Object> optionsSettings,
            String preferredInvokerId) {

        LOGGER.debug("Extracting metadata for entity: {} ({}:{}:{})",
                entityName, catalogType, ecosystemName, domainName);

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

                if (entityName.equalsIgnoreCase(currentEntityName) &&
                        ecosystemName.equalsIgnoreCase(currentEcosystemName) &&
                        domainName.equalsIgnoreCase(currentDomainName)) {

                    LOGGER.debug("Found entity '{}' in workspaceEntitiesMetaData", entityName);
                    if (preferredInvokerId != null) {
                        LOGGER.info("Extracting metadata with preferred invokerId: {}", preferredInvokerId);
                    }
                    return buildMetadataFromWorkspaceEntitiesMetaData(entity, preferredInvokerId);
                }
            }

            LOGGER.warn("Entity not found in workspaceEntitiesMetaData: {} ({}:{}:{})",
                    entityName, catalogType, ecosystemName, domainName);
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
     * @return Map containing entity metadata
     */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> buildMetadataFromWorkspaceEntitiesMetaData(
            Map<String, Object> entity,
            String preferredInvokerId) {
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
        boolean isWorkspaceEntity = invokers != null && !invokers.isEmpty();
        if (isWorkspaceEntity) {
            String invokerId = null;

            if (preferredInvokerId != null) {
                for (Map<String, Object> invoker : invokers) {
                    String invokerIdFromList = (String) invoker.get(INVOKER_ID);
                    if (preferredInvokerId.equals(invokerIdFromList)) {
                        invokerId = preferredInvokerId;
                        LOGGER.info("Using preferred invokerId: {} for entity '{}'", invokerId, entityName);
                        break;
                    }
                }

                if (invokerId == null) {
                    LOGGER.warn("Preferred invokerId '{}' not found, using first invoker", preferredInvokerId);
                    invokerId = (String) invokers.get(0).get(INVOKER_ID);
                }
            } else {
                invokerId = (String) invokers.get(0).get(INVOKER_ID);
                LOGGER.debug("No preferred invokerId, using first invoker: {}", invokerId);
            }

            registry.put(INVOKER_ID, invokerId);
            metadata.put(INVOKER_ID, invokerId);
            metadata.put(SOURCE, SOURCE_WORKSPACE_ENTITIES);
            LOGGER.debug("Building metadata for workspace entity '{}' with invokerId: {}", entityName, invokerId);
        } else {
            registry.put(CATALOG_ID, catalogId);
            metadata.put(SOURCE, "entities");
            LOGGER.debug("Building metadata for catalog entity '{}' with catalogId: {}", entityName, catalogId);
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
                    String simpleFieldType = fieldType != null && fieldType.contains(".")
                            ? fieldType.substring(fieldType.lastIndexOf('.') + 1)
                            : fieldType;

                    Map<String, Object> fieldInfo = new HashMap<>();
                    fieldInfo.put("name", fieldName);
                    fieldInfo.put("fieldType", simpleFieldType);

                    if ("PickOne".equals(simpleFieldType) || "PickList".equals(simpleFieldType) ||
                            "Checkboxes".equals(simpleFieldType)) {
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

