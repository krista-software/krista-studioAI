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

package app.krista.extensions.ai.studio_ai.step_json_builder;

import app.krista.extensions.ai.studio_ai.deserializers.ConversationStepDeserializer;
import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import app.krista.extensions.ai.studio_ai.dto.ConversationStep;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.Constants.*;
import static app.krista.extensions.ai.studio_ai.step_json_builder.AskASystemEntityExpressionBuilder.*;

/**
 * Builds entity create and entity search JSON for Ask A System steps.
 * Called from StepJSONService via buildFromLLMOutput() — NOT a StepJSONBuilder implementation.
 * Phase 2 LLM resolves field values/filters. Entity IDs are resolved from enrichedEntities in optionsSettings.
 *
 * Expression building, entity resolution, and utility methods are in AskASystemEntityExpressionBuilder.
 */
public final class AskASystemEntityBuilder {

    private static final Logger LOGGER = LoggerFactory.getLogger(AskASystemEntityBuilder.class);
    private static final Gson METADATA_GSON = new Gson();

    private static final String OP_ENTITY_CREATE = "entityCreate";
    private static final String OP_ENTITY_SEARCH = "entitySearch";
    private static final String ENTITY_OP_ADD = "Add";
    private static final String ENTITY_OP_QUERY = "Query";
    private static final String SOURCE_TYPE_INVOKER = "invoker";
    private static final String SOURCE_TYPE_CATALOG = "catalog";

    private AskASystemEntityBuilder() {
    }

    /**
     * Entry point for Phase 2 LLM output: builds entity step JSON.
     * Entity IDs are resolved from enrichedEntities in optionsSettings (stored during Phase 1 enrichment),
     * NOT from the LLM output. This avoids ID mismatch bugs.
     *
     * @param entityIdFromQuery entityId extracted from the CONFIRMED query — used as primary matching key
     * @param invokerIdFromQuery invokerId extracted from the CONFIRMED query — user's extension selection
     */
    public static String buildFromLLMOutput(String stepJSON, String operationType, Map<String, Object> llmOutput,
                                            List<AIContextVariable> contextVariables, Map<String, Object> optionsSettings,
                                            String entityIdFromQuery, String invokerIdFromQuery) {

        LOGGER.info("[ENTITY-BUILDER] Building entity step from Phase 2 LLM output: operationType={}, entityId={}, invokerId={}",
                operationType, entityIdFromQuery, invokerIdFromQuery);

        if (llmOutput == null || llmOutput.isEmpty()) {
            LOGGER.error("[ENTITY-BUILDER] LLM output is null or empty — cannot build entity step");
            return stepJSON;
        }

        String entityName = (String) llmOutput.get("entityName");
        Map<String, Object> enrichedEntity = findEnrichedEntity(entityName, entityIdFromQuery, optionsSettings);

        if (enrichedEntity == null) {
            LOGGER.error("[ENTITY-BUILDER] No enriched entity found for '{}' (entityId={}) — cannot build entity step. " +
                    "Phase 1 enrichment may have failed.", entityName, entityIdFromQuery);
            return stepJSON;
        }

        LOGGER.info("[ENTITY-BUILDER] Found enriched entity '{}' (entityId={}) — resolving IDs from system data",
                entityName, enrichedEntity.get(ENTITY_ID));
        Map<String, Object> mergedConfig = new HashMap<>(llmOutput);
        mergedConfig.put("entityName", entityName);
        if (entityIdFromQuery != null) {
            mergedConfig.put("entityId", entityIdFromQuery);
        }

        resolveSourceIdsFromEnrichedEntity(mergedConfig, enrichedEntity);

        // Override with user's extension selection from CONFIRMED query (Phase 1 user choice takes priority)
        if (invokerIdFromQuery != null && !invokerIdFromQuery.isEmpty()) {
            LOGGER.info("[ENTITY-BUILDER] Overriding storeInvokerId with user-selected extension: {}", invokerIdFromQuery);
            mergedConfig.put("storeInvokerId", invokerIdFromQuery);
        }

        return build(stepJSON, operationType, mergedConfig, contextVariables, optionsSettings);
    }

    /**
     * Finds the enriched entity from optionsSettings.
     * Matches by entityId first (exact, unique), falls back to name match if entityId is null.
     */
    @SuppressWarnings("unchecked")
    private static Map<String, Object> findEnrichedEntity(String entityName, String entityId,
                                                           Map<String, Object> optionsSettings) {

        if (optionsSettings == null) return null;

        List<Map<String, Object>> enrichedEntities =
                (List<Map<String, Object>>) optionsSettings.get("enrichedEntities");
        if (enrichedEntities == null || enrichedEntities.isEmpty()) {
            LOGGER.warn("[ENTITY-BUILDER] No enrichedEntities in optionsSettings");
            return null;
        }

        // Primary: match by entityId (exact, unique)
        if (entityId != null && !entityId.isEmpty()) {
            for (Map<String, Object> entity : enrichedEntities) {
                if (entityId.equals(entity.get(ENTITY_ID))) {
                    LOGGER.info("[ENTITY-BUILDER] Matched enriched entity by entityId: name='{}', entityId='{}'",
                            entity.get(ENTITY_NAME), entityId);
                    return entity;
                }
            }
            LOGGER.warn("[ENTITY-BUILDER] EntityId '{}' not found in enrichedEntities — falling back to name match", entityId);
        }

        // Fallback: match by name
        if (entityName != null) {
            for (Map<String, Object> entity : enrichedEntities) {
                String name = (String) entity.get(ENTITY_NAME);
                if (entityName.equalsIgnoreCase(name)) {
                    LOGGER.info("[ENTITY-BUILDER] Matched enriched entity by name: name='{}', entityId='{}'",
                            name, entity.get(ENTITY_ID));
                    return entity;
                }
            }
        }

        LOGGER.warn("[ENTITY-BUILDER] Entity '{}' (entityId={}) not found in enrichedEntities (count={})",
                entityName, entityId, enrichedEntities.size());
        return null;
    }

    /**
     * Resolves definitionSourceId, definitionSourceType, and storeInvokerId
     * from enriched entity metadata — system data, not LLM-produced.
     */
    @SuppressWarnings("unchecked")
    private static void resolveSourceIdsFromEnrichedEntity(Map<String, Object> config, Map<String, Object> enrichedEntity) {

        Object metadataObj = enrichedEntity.get("metadata");
        if (metadataObj instanceof String metadataStr && !metadataStr.isEmpty()) {
            try {
                Map<String, Object> metadata = METADATA_GSON.fromJson(metadataStr, Map.class);

                List<Map<String, Object>> storeSources = (List<Map<String, Object>>) metadata.get("storeSources");
                String storeInvoker = extractFirstInvokerIdFromSources(storeSources);
                if (storeInvoker != null) {
                    config.put("storeInvokerId", storeInvoker);
                    LOGGER.info("[ENTITY-BUILDER] Resolved storeInvokerId from enriched metadata: {}", storeInvoker);
                }

                List<Map<String, Object>> defSources = (List<Map<String, Object>>) metadata.get("definitionSources");
                if (defSources != null && !defSources.isEmpty()) {
                    Map<String, Object> firstSource = defSources.get(0);
                    String type = (String) firstSource.get("type");
                    Map<String, Object> info = (Map<String, Object>) firstSource.get("info");
                    if (info != null) {
                        String id = (String) info.get("id");
                        config.put("definitionSourceId", id);
                        config.put("definitionSourceType", type);
                        LOGGER.info("[ENTITY-BUILDER] Resolved definitionSourceId from enriched metadata: {} ({})", id, type);
                    }
                }
            } catch (Exception e) {
                LOGGER.warn("[ENTITY-BUILDER] Failed to parse enriched entity metadata: {}", e.getMessage());
            }
        }

        // Fallback: try direct invokers list
        if (!config.containsKey("storeInvokerId") && !config.containsKey("definitionSourceId")) {
            List<Map<String, Object>> invokers = (List<Map<String, Object>>) enrichedEntity.get(INVOKERS);
            if (invokers != null && !invokers.isEmpty()) {
                String invokerId = (String) invokers.get(0).get(INVOKER_ID);
                if (invokerId != null) {
                    config.put("definitionSourceId", invokerId);
                    config.put("definitionSourceType", SOURCE_TYPE_INVOKER);
                    config.put("storeInvokerId", invokerId);
                    LOGGER.info("[ENTITY-BUILDER] Resolved IDs from direct invokers list: {}", invokerId);
                }
            }
        }

        // Fallback: try catalogId
        if (!config.containsKey("definitionSourceId")) {
            String catalogId = (String) enrichedEntity.get(CATALOG_ID);
            if (catalogId != null) {
                config.put("definitionSourceId", catalogId);
                config.put("definitionSourceType", SOURCE_TYPE_CATALOG);
                LOGGER.info("[ENTITY-BUILDER] Resolved definitionSourceId from catalogId: {}", catalogId);
            }
        }
    }

    /**
     * Builds entity step JSON from config (estimatedConfig or merged LLM output + enriched IDs).
     */
    public static String build(String stepJSON, String operationType, Map<String, Object> estimatedConfig,
                               List<AIContextVariable> contextVariables, Map<String, Object> optionsSettings) {

        LOGGER.info("[ENTITY-BUILDER] Building entity step: operationType={}", operationType);

        if (estimatedConfig == null || estimatedConfig.isEmpty()) {
            LOGGER.error("[ENTITY-BUILDER] estimatedConfig is null or empty — cannot build entity step");
            return stepJSON;
        }

        Gson gson = new GsonBuilder()
                .registerTypeAdapter(ConversationStep.class, new ConversationStepDeserializer())
                .create();
        ConversationStep step = gson.fromJson(stepJSON, ConversationStep.class);

        try {
            step.removeRequest();
            step.clearRequestInputExpressions();

            String entityName = (String) estimatedConfig.get("entityName");
            String entityId = (String) estimatedConfig.get("entityId");
            String defSourceId = (String) estimatedConfig.get("definitionSourceId");
            String defSourceType = (String) estimatedConfig.get("definitionSourceType");

            // Primary: match by entityId (exact). Fallback: name + definitionSourceId
            Map<String, Object> rawEntity = null;
            if (entityId != null) {
                rawEntity = findRawEntityByEntityId(entityId, optionsSettings);

            }
            if (rawEntity == null) {
                rawEntity = findRawEntity(entityName, defSourceId, defSourceType, optionsSettings);

            }
            String resolvedInvokerId = resolveInvokerId(estimatedConfig, rawEntity);

            Map<String, Object> entityRequest;
            if (OP_ENTITY_CREATE.equals(operationType)) {
                entityRequest = buildEntityCreate(estimatedConfig, contextVariables, optionsSettings, rawEntity, resolvedInvokerId);
            } else {
                entityRequest = buildEntitySearch(estimatedConfig, contextVariables, optionsSettings, rawEntity, resolvedInvokerId);
            }

            step.setEntityRequest(entityRequest);

            if (resolvedInvokerId != null) {
                step.setInvokerId(resolvedInvokerId);
                LOGGER.info("[ENTITY-BUILDER] Set extensionInvoker: {}", resolvedInvokerId);
            } else {
                LOGGER.warn("[ENTITY-BUILDER] No invokerId resolved — extensionInvoker not set");
            }

            String titlePrefix = OP_ENTITY_CREATE.equals(operationType) ? "Create" : "Search";
            step.setNewTitle(titlePrefix + " " + entityName);

        } catch (Exception e) {
            LOGGER.error("[ENTITY-BUILDER] Error building entity step: {}", e.getMessage(), e);
        }

        return gson.toJson(step);
    }

    /**
     * Builds entityRequest for entity create (Add) operations.
     */
    @SuppressWarnings("unchecked")
    private static Map<String, Object> buildEntityCreate(Map<String, Object> estimatedConfig,
                                                          List<AIContextVariable> contextVariables,
                                                          Map<String, Object> optionsSettings,
                                                          Map<String, Object> rawEntity,
                                                          String resolvedInvokerId) {

        LOGGER.info("[ENTITY-CREATE] Building entity create request");

        Map<String, Object> entityRequest = new LinkedHashMap<>();
        entityRequest.put("infoType", "Entity");
        entityRequest.put("operationType", ENTITY_OP_ADD);

        String fieldName = getStringOrDefault(estimatedConfig, "fieldName", "Response");
        Map<String, Object> field = buildField(fieldName, "com.krista.fields.EntityReference",
                estimatedConfig, optionsSettings, rawEntity, resolvedInvokerId);
        entityRequest.put("field", field);

        entityRequest.put("parentMap", new HashMap<>());

        Map<String, Object> subFieldValues = buildSubFieldValues(estimatedConfig, contextVariables, optionsSettings);
        entityRequest.put("subFieldValues", subFieldValues);

        LOGGER.info("[ENTITY-CREATE] Built entityRequest with {} subFieldValues", subFieldValues.size());
        return entityRequest;
    }

    /**
     * Builds entityRequest for entity search (Query) operations.
     */
    @SuppressWarnings("unchecked")
    private static Map<String, Object> buildEntitySearch(Map<String, Object> estimatedConfig,
                                                          List<AIContextVariable> contextVariables,
                                                          Map<String, Object> optionsSettings,
                                                          Map<String, Object> rawEntity,
                                                          String resolvedInvokerId) {

        LOGGER.info("[ENTITY-SEARCH] Building entity search request");

        Map<String, Object> entityRequest = new LinkedHashMap<>();
        entityRequest.put("infoType", "Entity");
        entityRequest.put("operationType", ENTITY_OP_QUERY);

        String fieldName = getStringOrDefault(estimatedConfig, "fieldName", "Response");
        Map<String, Object> field = buildField(fieldName, "com.krista.fields.Entity",
                estimatedConfig, optionsSettings, rawEntity, resolvedInvokerId);

        Map<String, Object> attributes = (Map<String, Object>) field.get("attributes");
        String selectionSize = getStringOrDefault(estimatedConfig, "selectionSize", "N");
        attributes.put("selectionSize", selectionSize);

        boolean allowDefaultSearch = getBooleanOrDefault(estimatedConfig, "allowDefaultSearch", false);
        attributes.put("allowDefaultSearch", allowDefaultSearch);

        field.put("attributes", attributes);
        entityRequest.put("field", field);

        entityRequest.put("parentMap", new HashMap<>());

        Map<String, String> fieldTypeMap = resolveFieldTypes(estimatedConfig, optionsSettings);
        List<Map<String, Object>> filters = buildFilters(estimatedConfig, contextVariables, fieldTypeMap, optionsSettings);
        entityRequest.put("filters", filters);

        List<Map<String, Object>> clauses = buildClauses(estimatedConfig);
        entityRequest.put("clauses", clauses);

        boolean allowMultipleResults = getBooleanOrDefault(estimatedConfig, "allowMultipleResults", true);
        entityRequest.put("allowMultipleResults", allowMultipleResults);

        int maxNumberOfResults = getIntOrDefault(estimatedConfig, "maxNumberOfResults", 10);
        entityRequest.put("maxNumberOfResults", maxNumberOfResults);

        boolean mustFindAtLeastOneResult = getBooleanOrDefault(estimatedConfig, "mustFindAtLeastOneResult", false);
        entityRequest.put("mustFindAtLeastOneResult", mustFindAtLeastOneResult);

        entityRequest.put("subFieldValues", new HashMap<>());

        LOGGER.info("[ENTITY-SEARCH] Built entityRequest with {} filters, {} clauses", filters.size(), clauses.size());
        return entityRequest;
    }

    /**
     * Builds the field structure with entityTypeDomain.
     */
    private static Map<String, Object> buildField(String fieldName, String fieldType,
                                                    Map<String, Object> estimatedConfig,
                                                    Map<String, Object> optionsSettings,
                                                    Map<String, Object> rawEntity,
                                                    String resolvedInvokerId) {

        Map<String, Object> field = new LinkedHashMap<>();
        field.put("name", fieldName);
        field.put("fieldType", fieldType);

        Map<String, Object> attributes = new LinkedHashMap<>();
        attributes.put("invokeAsUser", false);
        attributes.put("alwaysSynthesizeInTestMode", true);

        String visualWidth = "com.krista.fields.Entity".equals(fieldType) ? "L" : "M";
        attributes.put("visualWidth", visualWidth);

        Map<String, Object> entityTypeDomain = buildEntityTypeDomain(estimatedConfig, optionsSettings, rawEntity, resolvedInvokerId);
        attributes.put("entityTypeDomain", entityTypeDomain);

        if (resolvedInvokerId != null) {
            attributes.put(INVOKER_ID, resolvedInvokerId);
        }

        field.put("attributes", attributes);

        Map<String, Object> options = new LinkedHashMap<>();
        Map<String, Object> required = new LinkedHashMap<>();
        required.put("fieldType", "Boolean");
        required.put("value", true);
        options.put("required", required);

        Map<String, Object> nlpHints = new LinkedHashMap<>();
        nlpHints.put("fieldType", "TypedValue[]");
        nlpHints.put("value", new ArrayList<>());
        options.put("nlpHints", nlpHints);

        field.put("options", options);

        return field;
    }

    /**
     * Builds entityTypeDomain with registry.
     */
    @SuppressWarnings("unchecked")
    private static Map<String, Object> buildEntityTypeDomain(Map<String, Object> estimatedConfig,
                                                               Map<String, Object> optionsSettings,
                                                               Map<String, Object> rawEntity,
                                                               String resolvedInvokerId) {

        String entityName = (String) estimatedConfig.get("entityName");
        String entityId = (String) estimatedConfig.get("entityId");
        String definitionSourceId = (String) estimatedConfig.get("definitionSourceId");
        String definitionSourceType = (String) estimatedConfig.get("definitionSourceType");

        Map<String, Object> entityMetadata = resolveEntityMetadata(
                entityName, definitionSourceId, definitionSourceType, optionsSettings, entityId);


        Map<String, Object> entityTypeDomain = new LinkedHashMap<>();

        if (entityMetadata != null) {
            entityTypeDomain.put("entityId", entityMetadata.get(ENTITY_ID));
            entityTypeDomain.put("entityName", entityMetadata.get(ENTITY_NAME));

            Map<String, Object> metadataRegistry = (Map<String, Object>) entityMetadata.get(REGISTRY);
            if (metadataRegistry != null) {
                Map<String, Object> registry = new LinkedHashMap<>(metadataRegistry);
                if (rawEntity != null) {
                    registry.putIfAbsent(ECOSYSTEM_NAME, rawEntity.get(ECOSYSTEM_NAME));
                    registry.putIfAbsent(DOMAIN_NAME, rawEntity.get(DOMAIN_NAME));
                }
                if (!registry.containsKey(INVOKER_ID) && resolvedInvokerId != null) {
                    registry.put(INVOKER_ID, resolvedInvokerId);
                    registry.remove(CATALOG_ID);
                }
                entityTypeDomain.put("registry", registry);
            }
        } else {
            LOGGER.warn("[ENTITY-BUILDER] Could not resolve entity metadata for '{}' — using minimal fallback", entityName);
            entityTypeDomain.put("entityId", null);
            entityTypeDomain.put("entityName", entityName);

            Map<String, Object> registry = new LinkedHashMap<>();
            if (resolvedInvokerId != null) {
                registry.put(INVOKER_ID, resolvedInvokerId);
            } else if (definitionSourceId != null) {
                if (SOURCE_TYPE_INVOKER.equals(definitionSourceType)) {
                    registry.put(INVOKER_ID, definitionSourceId);
                } else {
                    registry.put(CATALOG_ID, definitionSourceId);
                }
            }
            entityTypeDomain.put("registry", registry);
        }

        return entityTypeDomain;
    }
}
