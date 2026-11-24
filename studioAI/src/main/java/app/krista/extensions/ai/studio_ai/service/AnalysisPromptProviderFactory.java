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

import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import app.krista.extensions.ai.studio_ai.prompts.*;
import app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.EntityMetadataUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.StepType.*;
import static app.krista.extensions.ai.studio_ai.utils.StepUtils.getLeanRequests;

/**
 * Factory to provide analysis prompts based on step type.
 * Analysis prompts are used in PHASE 1 (Analysis) to validate requirements
 * and generate summary for user confirmation.
 */
public class AnalysisPromptProviderFactory {
    private static final Logger LOGGER = LoggerFactory.getLogger(AnalysisPromptProviderFactory.class);


    private AnalysisPromptProviderFactory() {
        // Private constructor to prevent instantiation of utility class.
    }

    /**
     * Get the analysis prompt for a given step type.
     *
     * @param stepType         The step type (e.g., CST_1040 for Ask A Person)
     * @param contextVariables List of available context variables
     * @param optionsSettings  Options containing workspace entities metadata
     * @param query            User query to analyze
     * @param registry         Entities registry for fetching entity definitions (optional, can be null)
     * @return PromptBuilder containing the analysis prompt
     * @throws IllegalArgumentException if step type is not supported
     */
    @SuppressWarnings("unchecked")
    public static PromptBuilder get(String stepType, List<AIContextVariable> contextVariables,
                                    Map<String, Object> optionsSettings, String query, app.krista.ksdk.entities.Entities registry) {

        LOGGER.info("Available Context Variables:,{}", contextVariables);
        // Extract available entity names for LLM to check
        String availableEntities = buildAvailableEntitiesList(optionsSettings);
        LOGGER.info("availableEntities: {}", availableEntities);

        String enrichedEntitiesSummary = "";
        // Check if we have enriched entity data in optionsSettings (from previous ENTITY_FULL_DEFINITION call)
        Boolean hasEntityReference = (Boolean) optionsSettings.get("hasEntityReference");
        String entityMetadataSummary = (String) optionsSettings.get("entityMetadataSummary");

        // Load enriched entities if:
        // 1. We have enriched entity data from previous ENTITY_FULL_DEFINITION call (USE pre-built summary), OR
        // 2. Current query mentions "entity" keyword (BUILD from workspaceEntitiesMetaData if available)
        if (Boolean.TRUE.equals(hasEntityReference) && entityMetadataSummary != null && !entityMetadataSummary.isEmpty()) {
            // We have enriched entity data from previous turn - USE IT DIRECTLY (already formatted by EntityService)
            enrichedEntitiesSummary = entityMetadataSummary;
            LOGGER.info("Enriched entities loaded (from previous ENTITY_FULL_DEFINITION): {} characters", enrichedEntitiesSummary.length());
        } else if (queryMentionsEntities(query)) {
            // Current query mentions "entity" keyword - try to build from workspaceEntitiesMetaData
            enrichedEntitiesSummary = buildEnrichedEntitiesSummary(optionsSettings);
            if (enrichedEntitiesSummary.isEmpty()) {
                enrichedEntitiesSummary = "No enriched entities loaded yet. Request ENTITY_FULL_DEFINITION if needed.";
                LOGGER.info("Enriched entities NOT loaded (query mentions entities but no enriched data available)");
            } else {
                LOGGER.info("Enriched entities loaded (query mentions entities): {} characters", enrichedEntitiesSummary.length());
            }
        } else {
            // No enriched data and query doesn't mention entities - save tokens
            enrichedEntitiesSummary = "No enriched entities loaded yet. Request ENTITY_FULL_DEFINITION if needed.";
            LOGGER.info("Enriched entities NOT loaded (query doesn't mention entities) - saved tokens");
        }

        // Extract context roles for steps that need them
        Map<String, String> contextRoles = (Map<String, String>) optionsSettings.get("roles");

        // Build dynamic context (entities, requests) - separated from static system prompt for caching
        String dynamicContext;
        String staticPrompt;
        String enrichedRequestsSummary = buildEnrichedRequestsBlock(optionsSettings);

        if (ASK_A_PERSON.equalsName(stepType)) {
            staticPrompt = AskAPersonAnalysisPrompt.get(contextVariables, contextRoles);
            dynamicContext = buildDynamicContext(availableEntities, enrichedEntitiesSummary, null, null);
        } else if (INFORM_A_PERSON.equalsName(stepType)) {
            staticPrompt = InformAPersonAnalysisPrompt.get(contextVariables, contextRoles);
            dynamicContext = buildDynamicContext(availableEntities, enrichedEntitiesSummary, null, null);
        } else if (ASK_A_SYSTEM.equalsName(stepType)) {
            String availableRequests = buildLeanAvailableRequestsList(optionsSettings);
            LOGGER.info("availableRequests (lean): {}", availableRequests);
            staticPrompt = AskASystemAnalysisPrompt.get(contextVariables);
            dynamicContext = buildDynamicContext(availableEntities, enrichedEntitiesSummary, availableRequests, enrichedRequestsSummary);
        } else if (PERSON_MAKES_A_REQUEST.equalsName(stepType)) {
            staticPrompt = PersonMakesRequestAnalysisPrompt.get(contextVariables, contextRoles);
            dynamicContext = buildDynamicContext(availableEntities, enrichedEntitiesSummary, null, null);
        } else if (MAKE_A_DECISION.equalsName(stepType)) {
            staticPrompt = MakeADecisionAnalysisPrompt.get(contextVariables);
            dynamicContext = buildDynamicContext(availableEntities, enrichedEntitiesSummary, null, null);
        } else if (LOOP.equalsName(stepType)) {
            staticPrompt = LoopAnalysisPrompt.get(contextVariables);
            dynamicContext = buildDynamicContext(availableEntities, enrichedEntitiesSummary, null, null);
        } else if (MANAGE_INFORMATION.equalsName(stepType)) {
            staticPrompt = ManageInfoAnalysisPrompt.get(contextVariables);
            dynamicContext = buildDynamicContext(availableEntities, enrichedEntitiesSummary, null, null);
        } else if (SYSTEM_TRIGGER.equalsName(stepType)) {
            String availableRequests = buildLeanAvailableRequestsList(optionsSettings);
            LOGGER.info("availableRequests (lean): {}", availableRequests);
            staticPrompt = SystemTriggerAnalysisPrompt.get(contextVariables);
            dynamicContext = buildDynamicContext(null, null, availableRequests, enrichedRequestsSummary);
        } else if (CALL_ANOTHER_CONVERSATION.equalsName(stepType)) {
            staticPrompt = CallAnotherConvAnalysisPrompt.get(contextVariables);
            String conversationsSummary = buildConversationsSummary(optionsSettings);
            dynamicContext = buildDynamicContext(availableEntities, enrichedEntitiesSummary, null, null)
                    + conversationsSummary;
        } else {
            throw new IllegalArgumentException("Analysis prompt not yet implemented for step type: " + stepType);
        }

        return new PromptBuilderImpl(staticPrompt, dynamicContext);
    }

    /**
     * Builds the dynamic context string containing entities and requests data.
     * This is placed in a separate (non-cached) system block so the static prompt can be cached.
     *
     * @param availableEntities      Available entity names list (JSON), or null
     * @param enrichedEntitiesSummary Enriched entity field definitions, or null
     * @param availableRequests      Available extension requests (lean JSON), or null
     * @param enrichedRequestsSummary Enriched request input schemas keyed by requestId, or null
     * @return Dynamic context string with XML-tagged sections
     */
    private static String buildDynamicContext(String availableEntities, String enrichedEntitiesSummary,
                                              String availableRequests, String enrichedRequestsSummary) {
        StringBuilder sb = new StringBuilder();

        if (availableEntities != null && !availableEntities.equals("[]")) {
            sb.append("<available_entities>\n").append(availableEntities).append("\n</available_entities>\n\n");
        } else {
            sb.append("<available_entities>[]\n</available_entities>\n\n");
        }

        if (enrichedEntitiesSummary != null && !enrichedEntitiesSummary.isEmpty()) {
            sb.append("<enriched_entities>\n").append(enrichedEntitiesSummary).append("\n</enriched_entities>\n\n");
        } else {
            sb.append("<enriched_entities>\nNo enriched entities available yet. Request ENTITY_FULL_DEFINITION to get field details.\n</enriched_entities>\n\n");
        }

        if (availableRequests != null) {
            sb.append("<available_requests>\n").append(availableRequests).append("\n</available_requests>\n\n");
        }

        if (availableRequests != null) {
            String enrichedBody = (enrichedRequestsSummary != null && !enrichedRequestsSummary.isEmpty())
                    ? enrichedRequestsSummary
                    : "No enriched requests yet. Request REQUEST_FULL_DEFINITION to get input parameter schemas.";
            sb.append("<enriched_requests>\n").append(enrichedBody).append("\n</enriched_requests>\n\n");
        }

        return sb.toString();
    }

    /**
     * Lean JSON list of {@code optionsSettings.requests} for prompt injection.
     */
    @SuppressWarnings("unchecked")
    private static String buildLeanAvailableRequestsList(Map<String, Object> optionsSettings) {
        if (optionsSettings == null || !optionsSettings.containsKey("requests")) {
            return "[]";
        }
        Map<String, Map<String, Object>> requests = (Map<String, Map<String, Object>>) optionsSettings.get("requests");
        return getLeanRequests(requests);
    }

    /**
     * JSON serialization of {@code optionsSettings.enrichedRequests} for prompt
     * injection, or empty string when none are loaded.
     */
    @SuppressWarnings("unchecked")
    private static String buildEnrichedRequestsBlock(Map<String, Object> optionsSettings) {
        if (optionsSettings == null) {
            return "";
        }
        Object enriched = optionsSettings.get("enrichedRequests");
        if (!(enriched instanceof Map<?, ?> map) || map.isEmpty()) {
            return "";
        }
        try {
            return app.krista.extensions.ai.studio_ai.constants.Constants.OBJECT_MAPPER.writeValueAsString(map);
        } catch (Exception e) {
            LOGGER.warn("Failed to serialize enrichedRequests: {}", e.getMessage());
            return "";
        }
    }

    /**
     * Builds a compact summary of pre-loaded conversations grouped by topic.
     * Injected into the system prompt so the LLM always has real data and cannot hallucinate
     * conversation names. IDs are intentionally excluded to save tokens — the Phase 2 builder
     * resolves IDs from conversation names using optionsSettings.
     *
     * @param optionsSettings map containing "conversations" key with pre-loaded conversation list
     * @return XML-tagged conversation summary, or a "no conversations" message
     */
    @SuppressWarnings("unchecked")
    private static String buildConversationsSummary(Map<String, Object> optionsSettings) {

        Object cached = optionsSettings.get("conversations");
        if (!(cached instanceof List<?> cachedList) || cachedList.isEmpty()) {
            return "<available_conversations>\nNo conversations available in this workspace.\n</available_conversations>\n\n";
        }

        List<Map<String, Object>> conversations = (List<Map<String, Object>>) cachedList;

        // Pre-fetched child input/output variables, keyed by conversation name. Populated by
        // BiDirectionalStepGenerationHandler.executeAnalysisPhase when conversations are pre-loaded.
        // Empty map (not null) if no pre-fetch happened.
        Map<String, String> childVarsByConvName;
        Object childVarsObj = optionsSettings.get("childVariablesByConvName");
        if (childVarsObj instanceof Map<?, ?> map) {
            childVarsByConvName = (Map<String, String>) map;
        } else {
            childVarsByConvName = java.util.Collections.emptyMap();
        }

        // Group conversations by topic for readable presentation
        java.util.LinkedHashMap<String, List<Map<String, Object>>> byTopic = new java.util.LinkedHashMap<>();
        for (Map<String, Object> conv : conversations) {
            String topicName = conv.get("topicName") != null ? (String) conv.get("topicName") : "No Topic";
            byTopic.computeIfAbsent(topicName, k -> new ArrayList<>()).add(conv);
        }

        StringBuilder sb = new StringBuilder();
        sb.append("<available_conversations>\n");
        for (java.util.Map.Entry<String, List<Map<String, Object>>> entry : byTopic.entrySet()) {

            String topicName = entry.getKey();
            List<Map<String, Object>> topicConvs = entry.getValue();
            String topicId = topicConvs.isEmpty() || topicConvs.get(0).get("topicId") == null
                    ? "" : (String) topicConvs.get(0).get("topicId");

            sb.append("Topic: ").append(topicName).append(" [").append(topicId).append("]\n");
            for (Map<String, Object> conv : topicConvs) {
                String convName = conv.get("conversationName") != null
                        ? conv.get("conversationName").toString() : null;
                sb.append("- ").append(convName)
                        .append(" (").append(conv.get("mode")).append(")\n");
                // Inject the pre-fetched inputs/outputs directly under each conversation so the
                // analysis LLM can classify child-input references without a SYSTEM fetch.
                String childVars = convName != null ? childVarsByConvName.get(convName) : null;
                if (childVars != null && !childVars.isBlank()) {
                    for (String line : childVars.split("\n")) {
                        if (!line.isBlank()) {
                            sb.append("  ").append(line).append("\n");
                        }
                    }
                }
            }
            sb.append("\n");
        }
        sb.append("</available_conversations>\n\n");

        LOGGER.info("Built conversations summary for prompt: {} conversations, {} topics",
                conversations.size(), byTopic.size());
        return sb.toString();
    }

    /**
     * Builds a list of available entities from optionsSettings for LLM to check.
     * Returns minimal entity metadata to save tokens:
     * - entityId (for later lookup)
     * - entityName, ecosystemName, domainName (for LLM understanding)
     * - catalogType (WORKSPACE vs GLOBAL)
     * - fieldCount (if enriched)
     *
     * @param optionsSettings Options containing workspaceEntitiesMetaData
     * @return JSON array string with minimal entity metadata for LLM
     */
    private static String buildAvailableEntitiesList(Map<String, Object> optionsSettings) {
        if (optionsSettings == null) {
            return "[]";
        }

        List<Map<String, Object>> entities = EntityMetadataUtils.extractFullEntityData(optionsSettings);
        if (entities == null || entities.isEmpty()) {
            return "[]";
        }

        // Build minimal entity list for LLM (save tokens by excluding catalogId, domainId, ecosystemId, invokerId, invokers)
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < entities.size(); i++) {
            Map<String, Object> entity = entities.get(i);
            String entityId = (String) entity.get("entityId");
            String entityName = (String) entity.get("entityName");
            String ecosystemName = (String) entity.get("ecosystemName");
            String domainName = (String) entity.get("domainName");
            String catalogType = (String) entity.get("catalogType");

            if (entityName != null) {
                sb.append("{");

                // entityId - for later lookup when LLM requests full definition
                if (entityId != null) {
                    sb.append("\"entityId\": \"").append(entityId).append("\"");
                    sb.append(", \"entityName\": \"").append(entityName).append("\"");
                } else {
                    sb.append("\"entityName\": \"").append(entityName).append("\"");
                }

                if (ecosystemName != null) {
                    sb.append(", \"ecosystemName\": \"").append(ecosystemName).append("\"");
                }

                if (domainName != null) {
                    sb.append(", \"domainName\": \"").append(domainName).append("\"");
                }

                if (catalogType != null) {
                    sb.append(", \"catalogType\": \"").append(catalogType).append("\"");
                }

                // Include field count if entity has been enriched with fieldsProperties
                Object fieldsPropertiesObj = entity.get("fieldsProperties");
                if (fieldsPropertiesObj instanceof List) {
                    int fieldCount = ((List<?>) fieldsPropertiesObj).size();
                    sb.append(", \"fieldCount\": ").append(fieldCount);
                }

                sb.append("}");

                if (i < entities.size() - 1) {
                    sb.append(", ");
                }
            }
        }
        sb.append("]");
        return sb.toString();
    }

    /**
     * Builds a summary of enriched entities (entities with field definitions) from optionsSettings.
     * This summary includes field names and types for entities that have been enriched via ENTITY_FULL_DEFINITION.
     *
     * @param optionsSettings Options containing workspaceEntitiesMetaData
     * @return Human-readable summary of enriched entities with field details, or empty string if none
     */
    @SuppressWarnings("unchecked")
    private static String buildEnrichedEntitiesSummary(Map<String, Object> optionsSettings) {
        if (optionsSettings == null) {
            return "";
        }

        List<Map<String, Object>> entities = EntityMetadataUtils.extractFullEntityData(optionsSettings);
        if (entities == null || entities.isEmpty()) {
            return "";
        }

        StringBuilder summary = new StringBuilder();
        int enrichedCount = 0;

        for (Map<String, Object> entity : entities) {
            // Only include entities that have fieldsProperties (enriched entities)
            Object fieldsPropertiesObj = entity.get("fieldsProperties");
            if (!(fieldsPropertiesObj instanceof List)) {
                continue; // Skip entities without field definitions
            }

            List<Map<String, Object>> fieldsProperties = (List<Map<String, Object>>) fieldsPropertiesObj;
            if (fieldsProperties.isEmpty()) {
                continue; // Skip entities with empty fields
            }

            enrichedCount++;
            String entityName = (String) entity.get("entityName");
            String entityId = (String) entity.get("entityId");
            summary.append(entityName);
            if (entityId != null && !entityId.isEmpty()) {
                summary.append(" [entityId: ").append(entityId).append("]");
            }
            summary.append("\n");
            summary.append("  Fields: ");

            List<String> fieldNames = new ArrayList<>();
            for (int i = 0; i < fieldsProperties.size(); i++) {
                Map<String, Object> fieldProperty = fieldsProperties.get(i);
                String fieldName = (String) fieldProperty.get("fieldName");
                Map<String, Object> field = (Map<String, Object>) fieldProperty.get("field");

                if (fieldName != null && field != null) {
                    String fieldType = (String) field.get("fieldType");
                    // Extract simple type name (e.g., "Text" from "com.krista.fields.Text")
                    String simpleType = fieldType != null && fieldType.contains(".")
                            ? fieldType.substring(fieldType.lastIndexOf('.') + 1)
                            : fieldType;

                    summary.append(fieldName).append(" (").append(simpleType).append(")");
                    if (i < fieldsProperties.size() - 1) {
                        summary.append(", ");
                    }
                    fieldNames.add(fieldName);
                }
            }

            summary.append("\n  Allowed field names (exact): ").append(fieldNames).append("\n\n");
        }

        if (enrichedCount == 0) {
            return "";
        }

        return summary.toString();
    }


    /**
     * Checks if the query mentions entity operations.
     * Uses case-insensitive matching and handles minor spelling variations.
     * <p>
     * OPTIMIZATION: This method is used to lazy-load enriched entities only when needed,
     * saving 5,000-15,000 tokens when entities are not mentioned in the query.
     * <p>
     * Only checks for "entity" or "entities" keywords (case-insensitive).
     * Handles minor spelling mistakes like "entiti", "entitie", "entites".
     *
     * @param query User query to check
     * @return true if query mentions entities, false otherwise
     */
    private static boolean queryMentionsEntities(String query) {
        if (query == null || query.isEmpty()) {
            return false;
        }

        String lowerQuery = query.toLowerCase();

        // Check for "entity"/"entities"/"record"/"records" keywords (case-insensitive)
        // Also handles minor spelling variations: entiti, entitie, entites, entiy, entitiy
        String[] entityKeywords = {
                "entity",     // Exact match
                "entities",   // Plural
                "entit",      // Catches: entity, entities, entiti (typo)
                "entiy",      // Common typo
                "entitiy",    // Common typo
                "record",     // Alternative keyword
                "records"     // Alternative keyword plural
        };

        for (String keyword : entityKeywords) {
            if (lowerQuery.contains(keyword)) {
                return true;
            }
        }

        return false;
    }
}

