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
import app.krista.extensions.ai.studio_ai.dto.AnalysisResponse;
import app.krista.extensions.ai.studio_ai.dto.EntityIdentifier;
import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Handles parsing and processing of analysis responses from the LLM.
 * Supports four response types: QUESTION (USER), QUESTION (SYSTEM), SUMMARY, and CONFIRMED.
 */
public class AnalysisResponseHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(AnalysisResponseHandler.class);
    private static final Gson GSON = new Gson();

    // Response status constants
    private static final String STATUS_QUESTION = "QUESTION";
    private static final String STATUS_SUMMARY = "SUMMARY";
    private static final String STATUS_CONFIRMED = "CONFIRMED";

    // Question type constants
    private static final String QUESTION_TYPE_USER = "USER";

    // Max attempts for entity enrichment to prevent infinite loops
    private static final int MAX_ENTITY_ENRICHMENT_ATTEMPTS = 3;
    // Max attempts for request enrichment to prevent infinite loops
    private static final int MAX_REQUEST_ENRICHMENT_ATTEMPTS = 3;
    private static final String QUESTION_TYPE_SYSTEM = "SYSTEM";

    // System data type constants
    private static final String SYSTEM_DATA_ENTITY_METADATA = "ENTITY_METADATA";
    private static final String SYSTEM_DATA_ENTITY_FULL_DEFINITION = "ENTITY_FULL_DEFINITION";
    private static final String SYSTEM_DATA_AVAILABLE_REQUESTS = "AVAILABLE_REQUESTS";
    private static final String SYSTEM_DATA_REQUEST_FULL_DEFINITION = "REQUEST_FULL_DEFINITION";
    private static final String SYSTEM_DATA_AVAILABLE_CONVERSATIONS = "AVAILABLE_CONVERSATIONS";
    private static final String SYSTEM_DATA_AVAILABLE_CONVERSATIONS_BY_TOPIC = "AVAILABLE_CONVERSATIONS_BY_TOPIC";
    private static final String SYSTEM_DATA_CHILD_CONVERSATION_VARIABLES = "CHILD_CONVERSATION_VARIABLES";

    private AnalysisResponseHandler() {
        // Utility class - prevent instantiation
    }

    /**
     * Parses LLM response string into AnalysisResponse DTO.
     *
     * @param llmResponse Raw JSON response from LLM
     * @return Parsed AnalysisResponse object
     * @throws IllegalArgumentException if response is invalid or cannot be parsed
     */
    public static AnalysisResponse parse(String llmResponse) {
        if (llmResponse == null || llmResponse.trim().isEmpty()) {
            throw new IllegalArgumentException("LLM response is null or empty");
        }

        try {
            // Extract JSON from response (safety net for cases where LLM adds prefix/suffix text).
            // 1) Prefer a ```json ... ``` fenced block when present.
            // 2) Otherwise take the LAST balanced {...} object. The real response is at the end;
            //    a plain "first { .. last }" scan is defeated by embedded snippets in the preamble
            //    (e.g. reasoning that quotes inputParams like [{"name":"Text1"}]).
            String cleanedResponse = extractFencedJson(llmResponse.trim());
            if (cleanedResponse == null) {
                cleanedResponse = extractLastJsonObject(llmResponse.trim());
            }
            if (cleanedResponse == null) {
                cleanedResponse = llmResponse.trim();
            }

            AnalysisResponse response = GSON.fromJson(cleanedResponse, AnalysisResponse.class);

            if (response == null) {
                throw new IllegalArgumentException("Failed to parse LLM response into AnalysisResponse");
            }

            // Validate response structure
            validateResponse(response);

            LOGGER.info("Successfully parsed analysis response: status={}, questionType={}",
                    response.getStatus(), response.getQuestionType());

            return response;

        } catch (JsonSyntaxException e) {
            // Recovery: LLM may mimic compressed conversation format "Requested: ENTITY_FULL_DEFINITION for ..."
            // instead of returning proper JSON (caused by ConversationTruncator compression pattern)
            AnalysisResponse recovered = tryRecoverRequestedFormat(llmResponse.trim());
            if (recovered != null) {
                LOGGER.warn("Recovered non-JSON LLM response '{}' as SYSTEM QUESTION: {}", llmResponse.trim(), recovered.getSystemDataNeeded());
                return recovered;
            }
            LOGGER.error("Failed to parse LLM response as JSON: {}", e.getMessage());
            throw new IllegalArgumentException("Invalid JSON in LLM response: " + e.getMessage(), e);
        }
    }

    /**
     * Attempts to recover a non-JSON LLM response that mimics the compressed conversation format.
     * e.g., "Requested: ENTITY_FULL_DEFINITION for Student details" → proper SYSTEM QUESTION response.
     */
    /**
     * Extract a JSON object from a ```json ... ``` (or plain ``` ... ```) fenced block, if present.
     * Returns the inner JSON body, or null if no fenced block is found.
     */
    /**
     * Extract the LAST balanced {...} object from the text by scanning backward from the final '}'.
     * Skips embedded "{...}" snippets that appear earlier in any LLM preamble. Returns null if none.
     */
    private static String extractLastJsonObject(String response) {
        if (response == null) {
            return null;
        }
        int end = response.lastIndexOf('}');
        if (end < 0) {
            return null;
        }
        int depth = 0;
        for (int i = end; i >= 0; i--) {
            char c = response.charAt(i);
            if (c == '}') {
                depth++;
            } else if (c == '{') {
                depth--;
                if (depth == 0) {
                    return response.substring(i, end + 1);
                }
            }
        }
        return null;
    }

    private static String extractFencedJson(String response) {
        if (response == null) {
            return null;
        }
        int fenceStart = response.indexOf("```");
        if (fenceStart < 0) {
            return null;
        }
        int contentStart = response.indexOf('\n', fenceStart);
        if (contentStart < 0) {
            return null;
        }
        int fenceEnd = response.indexOf("```", contentStart + 1);
        if (fenceEnd < 0) {
            return null;
        }
        String inner = response.substring(contentStart + 1, fenceEnd).trim();
        // Strip optional language tag on the opening fence line if it survived (e.g. "json\n{...}")
        if (inner.startsWith("json")) {
            inner = inner.substring(4).trim();
        }
        int objStart = inner.indexOf('{');
        int objEnd = inner.lastIndexOf('}');
        if (objStart >= 0 && objEnd > objStart) {
            return inner.substring(objStart, objEnd + 1);
        }
        return null;
    }

    private static AnalysisResponse tryRecoverRequestedFormat(String response) {
        if (response == null || !response.startsWith("Requested:")) {
            return null;
        }
        String data = response.substring("Requested:".length()).trim();
        String[] knownTypes = {"ENTITY_FULL_DEFINITION", "ENTITY_METADATA", "AVAILABLE_REQUESTS",
                "REQUEST_FULL_DEFINITION",
                "CHILD_CONVERSATION_VARIABLES", "AVAILABLE_CONVERSATIONS_BY_TOPIC", "AVAILABLE_CONVERSATIONS"};
        for (String type : knownTypes) {
            if (data.startsWith(type)) {
                String context = data.substring(type.length()).trim();
                if (context.startsWith("for ")) {
                    context = context.substring(4).trim();
                }
                if (context.isEmpty()) {
                    context = "search";
                }
                String json = String.format(
                        "{\"status\":\"QUESTION\",\"questionType\":\"SYSTEM\",\"systemDataNeeded\":\"%s\",\"context\":\"%s\"}",
                        type, context.replace("\"", "\\\""));
                try {
                    AnalysisResponse recovered = GSON.fromJson(json, AnalysisResponse.class);
                    if (recovered != null) {
                        LOGGER.info("Successfully recovered 'Requested: {}' format to SYSTEM QUESTION", type);
                        return recovered;
                    }
                } catch (Exception ex) {
                    LOGGER.warn("Failed to parse recovered Requested format: {}", ex.getMessage());
                }
            }
        }
        return null;
    }

    /**
     * Validates the structure of the analysis response.
     *
     * @param response The response to validate
     * @throws IllegalArgumentException if response structure is invalid
     */
    private static void validateResponse(AnalysisResponse response) {
        String status = response.getStatus();

        if (status == null || status.trim().isEmpty()) {
            throw new IllegalArgumentException("Response status is missing");
        }

        if (STATUS_QUESTION.equals(status)) {
            String questionType = response.getQuestionType();
            if (questionType == null || questionType.trim().isEmpty()) {
                throw new IllegalArgumentException("Question type is missing for QUESTION status");
            }

            if (QUESTION_TYPE_USER.equals(questionType)) {
                if (response.getQuestion() == null || response.getQuestion().trim().isEmpty()) {
                    throw new IllegalArgumentException("Question text is missing for USER question");
                }
            } else if (QUESTION_TYPE_SYSTEM.equals(questionType)) {
                if (response.getSystemDataNeeded() == null || response.getSystemDataNeeded().trim().isEmpty()) {
                    throw new IllegalArgumentException("systemDataNeeded is missing for SYSTEM question");
                }
            } else {
                throw new IllegalArgumentException("Invalid question type: " + questionType);
            }
        } else if (STATUS_SUMMARY.equals(status)) {
            if (response.getConfirmationMessage() == null || response.getConfirmationMessage().trim().isEmpty()) {
                throw new IllegalArgumentException("Confirmation message is missing for SUMMARY status");
            }
        } else if (STATUS_CONFIRMED.equals(status)) {
            // CONFIRMED status - user approved, ready for Phase 2
            // Validate that we have the necessary data for generation
            if (response.getMainStep() == null) {
                throw new IllegalArgumentException("mainStep is missing for CONFIRMED status");
            }
        } else {
            throw new IllegalArgumentException("Invalid status: " + status);
        }
    }

    /**
     * Handles QUESTION (USER) response.
     * Simply returns the question to be asked to the user.
     *
     * @param response The analysis response
     * @return Question text to ask the user
     */
    public static String handleUserQuestion(AnalysisResponse response) {
        if (response == null || !STATUS_QUESTION.equals(response.getStatus())
                || !QUESTION_TYPE_USER.equals(response.getQuestionType())) {
            throw new IllegalArgumentException("Invalid response for handleUserQuestion");
        }

        String question = response.getQuestion();
        LOGGER.info("Returning USER question: {}", question);
        return question;
    }

    private static final Pattern ENTITY_DISAMBIGUATION_PATTERN =
            Pattern.compile("(\\d+)\\.\\s+.*?(?:\\[entityId:\\s*(localDomainEntity_[a-f0-9-]+)]|<!--entityId:(localDomainEntity_[a-f0-9-]+)-->)");

    /**
     * Patterns to extract entity name from various LLM disambiguation phrasings:
     * "Multiple entities match 'Student'", "Multiple Student entities", "I found multiple Student entities"
     */
    private static final Pattern[] DISAMBIGUATION_NAME_PATTERNS = {
            Pattern.compile("(?:Multiple|multiple) entities match '([^']+)'"),
            Pattern.compile("(?:Multiple|multiple) ([A-Za-z][A-Za-z0-9 ]*?) entit(?:y|ies)"),
            Pattern.compile("(?:found|Found) (?:multiple|several) ([A-Za-z][A-Za-z0-9 ]*?) entit(?:y|ies)")
    };

    /**
     * Ensures the disambiguation list contains ALL same-name entities from workspace.
     * The LLM is unreliable — sometimes lists 4, 5, 6, or 7 out of 7 matching entities.
     * Java rebuilds the complete list from workspaceEntitiesMetaData.
     */
    @SuppressWarnings("unchecked")
    public static String ensureCompleteDisambiguationList(String question, Map<String, Object> optionsSettings) {

        if (question == null || optionsSettings == null) return question;

        // Detect: must be a numbered list (LLM asking user to pick)
        if (!question.contains("1.") || !question.contains("2.")) return question;

        // Extract entity name using multiple patterns (LLM phrasings vary)
        String entityName = null;
        for (Pattern p : DISAMBIGUATION_NAME_PATTERNS) {
            Matcher m = p.matcher(question);
            if (m.find()) {
                entityName = m.group(1).trim();
                break;
            }
        }
        if (entityName == null) return question;

        List<Map<String, Object>> workspaceEntities =
                (List<Map<String, Object>>) optionsSettings.get("workspaceEntitiesMetaData");
        if (workspaceEntities == null) return question;

        // Find ALL entities matching this name (case-insensitive), deduplicate by entityId
        // Same entity in multiple catalogs should appear once — it's the same entity
        Map<String, Map<String, Object>> uniqueMatches = new java.util.LinkedHashMap<>();
        for (Map<String, Object> entity : workspaceEntities) {
            String name = (String) entity.get("entityName");
            if (name != null && name.equalsIgnoreCase(entityName)) {
                String eid = (String) entity.get("entityId");
                if (eid != null && !uniqueMatches.containsKey(eid)) {
                    uniqueMatches.put(eid, entity);
                }
            }
        }
        List<Map<String, Object>> allMatches = new ArrayList<>(uniqueMatches.values());

        if (allMatches.size() < 2) return question;

        // Always rebuild from Java for consistency — LLM output is unreliable
        LOGGER.info("[DISAMBIGUATION] Rebuilding disambiguation list from workspace data: {} matches for '{}'",
                allMatches.size(), entityName);

        String workspaceName = (String) optionsSettings.get("workspaceName");
        String fallbackCatalog = (workspaceName != null && !workspaceName.isEmpty()) ? workspaceName : "Workspace";

        StringBuilder rebuilt = new StringBuilder();
        rebuilt.append("Multiple entities match '").append(entityName).append("'. Which one?");
        int index = 1;
        for (Map<String, Object> entity : allMatches) {
            String name = (String) entity.get("entityName");
            String ecosystem = (String) entity.get("ecosystemName");
            String domain = (String) entity.get("domainName");
            String catalogName = (String) entity.get("catalogName");
            String entityId = (String) entity.get("entityId");
            String displayCatalog = (catalogName != null && !catalogName.isEmpty()) ? catalogName : fallbackCatalog;

            rebuilt.append("\n").append(index).append(". <b>").append(name).append("</b>");
            rebuilt.append(" (Ecosystem: <b>").append(ecosystem != null ? ecosystem : "").append("</b>");
            rebuilt.append(", Domain: <b>").append(domain != null ? domain : "").append("</b>");
            rebuilt.append(", Catalog: <b>").append(displayCatalog).append("</b>");
            rebuilt.append(")");
            // Hidden entityId for Java-side parsing — not visible to user
            rebuilt.append("<!--entityId:").append(entityId).append("-->");
            index++;
        }

        String result = rebuilt.toString();
        LOGGER.info("[DISAMBIGUATION] Rebuilt list with {} entities", allMatches.size());
        return result;
    }

    /**
     * If the question is a disambiguation list (contains [entityId:...] entries),
     * parses the number→entityId mapping and stores it in optionsSettings.
     * This allows Java code to resolve the correct entityId when the user picks a number,
     * instead of relying on the LLM (which is unreliable at number→entityId mapping).
     */
    @SuppressWarnings("unchecked")
    public static void storeEntityDisambiguationMap(String question, Map<String, Object> optionsSettings) {

        if (question == null || optionsSettings == null) return;
        if (!question.contains("[entityId:") && !question.contains("<!--entityId:")) return;

        Map<String, String> disambiguationMap = new HashMap<>();
        Matcher matcher = ENTITY_DISAMBIGUATION_PATTERN.matcher(question);
        while (matcher.find()) {
            String number = matcher.group(1);
            // group(2) = [entityId:...] format, group(3) = <!--entityId:...--> format
            String entityId = matcher.group(2) != null ? matcher.group(2) : matcher.group(3);
            if (entityId != null) {
                disambiguationMap.put(number, entityId);
            }
        }

        if (!disambiguationMap.isEmpty()) {
            optionsSettings.put("entityDisambiguationMap", disambiguationMap);
            LOGGER.info("[DISAMBIGUATION] Stored {} entity options: {}", disambiguationMap.size(), disambiguationMap);
        }
    }

    /**
     * Resolves the user-selected entityId from the stored disambiguation map.
     * Called when the LLM sends ENTITY_FULL_DEFINITION after user picked a number.
     * Returns the correct entityId from the map, or null if no map or no match.
     */
    @SuppressWarnings("unchecked")
    public static String resolveSelectedEntityId(String userResponse, Map<String, Object> optionsSettings) {

        if (userResponse == null || optionsSettings == null) return null;

        Map<String, String> disambiguationMap =
                (Map<String, String>) optionsSettings.get("entityDisambiguationMap");
        if (disambiguationMap == null || disambiguationMap.isEmpty()) return null;

        String trimmed = userResponse.trim();
        String entityId = disambiguationMap.get(trimmed);
        if (entityId != null) {
            LOGGER.info("[DISAMBIGUATION] User selected '{}' → resolved entityId: {}", trimmed, entityId);
        }
        return entityId;
    }

    /**
     * Returns the Java-resolved entityId from disambiguation, if available.
     * Stored by BiDirectionalStepGenerationHandler when user picks a number.
     */
    static String resolveDisambiguatedEntityId(Map<String, Object> optionsSettings) {

        if (optionsSettings == null) return null;
        String entityId = (String) optionsSettings.get("disambiguatedEntityId");
        if (entityId != null) {
            // Clear both after use — prevents stale map from firing on later numbered questions
            // (e.g., extension selection "pick 2" should NOT re-trigger entity disambiguation)
            optionsSettings.remove("disambiguatedEntityId");
            optionsSettings.remove("entityDisambiguationMap");
            LOGGER.info("[DISAMBIGUATION] Using Java-resolved entityId: {} (cleared disambiguation state)", entityId);
        }
        return entityId;
    }

    /**
     * Handles QUESTION (SYSTEM) response.
     * Fetches system data based on the request and returns it formatted for LLM.
     *
     * @param response             The analysis response
     * @param systemDataProvider   Provider for fetching system data (entities, requests)
     * @param optionsSettings      Options containing system data (entities, requests, etc.)
     * @param stepType             Step type (e.g., "CST_1020" for System Trigger, null for other steps)
     * @param conversationProvider Provider for fetching conversation details (may be null for non-CST_1075 steps)
     * @return System data formatted as string, or error message if data not found
     */
    public static String handleSystemQuestion(AnalysisResponse response, SystemDataProvider systemDataProvider,
                                              Map<String, Object> optionsSettings, String stepType,
                                              app.krista.ksdk.workspace.ConversationProvider conversationProvider) {
        if (response == null || !STATUS_QUESTION.equals(response.getStatus())
                || !QUESTION_TYPE_SYSTEM.equals(response.getQuestionType())) {
            throw new IllegalArgumentException("Invalid response for handleSystemQuestion");
        }

        String systemDataNeeded = response.getSystemDataNeeded();
        LOGGER.info("Handling SYSTEM question: systemDataNeeded={}, searchQuery={}, stepType={}",
                systemDataNeeded, response.getContext(), stepType);

        if (SYSTEM_DATA_ENTITY_METADATA.equals(systemDataNeeded)) {
            return handleEntityMetadataRequest(response, systemDataProvider, optionsSettings);
        } else if (SYSTEM_DATA_ENTITY_FULL_DEFINITION.equals(systemDataNeeded)) {
            return handleEntityFullDefinitionRequest(response, systemDataProvider, optionsSettings);
        } else if (SYSTEM_DATA_AVAILABLE_REQUESTS.equals(systemDataNeeded)) {
            return handleAvailableRequestsRequest(response, systemDataProvider, optionsSettings, stepType);
        } else if (SYSTEM_DATA_REQUEST_FULL_DEFINITION.equals(systemDataNeeded)) {
            return handleRequestFullDefinitionRequest(response, systemDataProvider, optionsSettings);
        } else if (SYSTEM_DATA_AVAILABLE_CONVERSATIONS.equals(systemDataNeeded)) {
            return handleAvailableConversationsRequest(response, systemDataProvider, optionsSettings);
        } else if (SYSTEM_DATA_AVAILABLE_CONVERSATIONS_BY_TOPIC.equals(systemDataNeeded)) {
            return handleAvailableConversationsByTopicRequest(response, optionsSettings);
        } else if (SYSTEM_DATA_CHILD_CONVERSATION_VARIABLES.equals(systemDataNeeded)) {
            return handleChildConversationVariablesRequest(response, optionsSettings, conversationProvider, systemDataProvider);
        }

        LOGGER.warn("Unsupported system data type: {}", systemDataNeeded);
        return "System data type not supported: " + systemDataNeeded;
    }

    /**
     * Handles entity metadata request from the system.
     * Performs semantic search to find matching entities.
     * Does NOT use workspaceEntitiesMetaData as it may contain stale/cached entities from previous requests.
     */
    @SuppressWarnings("unchecked")
    private static String handleEntityMetadataRequest(AnalysisResponse response, SystemDataProvider systemDataProvider,
                                                      Map<String, Object> optionsSettings) {
        String searchQuery = response.getContext();

        if (searchQuery == null || searchQuery.trim().isEmpty()) {
            LOGGER.warn("No search query provided for entity metadata request");
            return "[]"; // Return empty list
        }

        LOGGER.info("Handling entity metadata request with query: '{}'", searchQuery);

        List<Map<String, Object>> entities = systemDataProvider.searchEntities(searchQuery, optionsSettings);

        if (entities.isEmpty()) {
            LOGGER.info("No entities found for search query: '{}'", searchQuery);
            return "[]"; // Return empty list
        }

        LOGGER.info("Found {} entities from semantic search", entities.size());
        return GSON.toJson(entities);
    }

    /**
     * Handles entity full definition request from the system.
     * This is Step 2 of entity handling - enriches multiple entities with full field definitions using KSDK.
     * Supports both single and multiple entity enrichment.
     */
    @SuppressWarnings("unchecked")
    private static String handleEntityFullDefinitionRequest(AnalysisResponse response, SystemDataProvider systemDataProvider,
                                                            Map<String, Object> optionsSettings) {
        List<EntityIdentifier> entities = response.getEntities();

        // Override LLM's entityId with the Java-resolved one from disambiguation map.
        // The LLM is unreliable at mapping numbered selections to entityIds.
        String resolvedEntityId = resolveDisambiguatedEntityId(optionsSettings);
        if (resolvedEntityId != null && entities != null && !entities.isEmpty()) {
            String llmEntityId = entities.get(0).getEntityId();
            if (!resolvedEntityId.equals(llmEntityId)) {
                LOGGER.info("[DISAMBIGUATION] Overriding LLM entityId '{}' with Java-resolved '{}'",
                        llmEntityId, resolvedEntityId);
                entities = List.of(new EntityIdentifier(resolvedEntityId, null, null, null, null, null));
            }
        }

        // Get stored entity metadata from optionsSettings
        List<Map<String, Object>> storedEntities =
            (List<Map<String, Object>>) optionsSettings.get("workspaceEntitiesMetaData");

        if (storedEntities == null || storedEntities.isEmpty()) {
            LOGGER.warn("No stored entity metadata found in optionsSettings");
            return "[]"; // Return empty array
        }

        // Fallback: if entities list is empty but context has entity name,
        // try to resolve entity by name from stored metadata (exact match, then fuzzy)
        if ((entities == null || entities.isEmpty()) && response.getContext() != null && !response.getContext().trim().isEmpty()) {
            String contextText = response.getContext().trim();
            // Extract entity name from context - try quoted name first, then use the raw context
            String entityName = extractEntityNameFromContext(contextText);
            LOGGER.info("No entityIds provided, attempting name-based lookup for: '{}' (from context: '{}')", entityName, contextText);

            // First try exact case-insensitive match
            EntityIdentifier resolved = findEntityByName(storedEntities, entityName, false);
            // Then try fuzzy/contains match
            if (resolved == null) {
                resolved = findEntityByName(storedEntities, entityName, true);
            }
            if (resolved != null) {
                LOGGER.info("Resolved entity '{}' to entityId: {}", resolved.getEntityName(), resolved.getEntityId());
                entities = List.of(resolved);
            }
        }

        if (entities == null || entities.isEmpty()) {
            LOGGER.warn("No entities provided for full definition request");
            return "[]"; // Return empty array
        }

        LOGGER.info("Handling entity full definition request for {} entities", entities.size());

        // Track entity enrichment attempts to prevent infinite loops
        Map<String, Integer> entityAttempts = (Map<String, Integer>) optionsSettings.get("entityEnrichmentAttempts");
        if (entityAttempts == null) {
            entityAttempts = new HashMap<>();
            optionsSettings.put("entityEnrichmentAttempts", entityAttempts);
        }

        // Build list of identified entities for EntityService
        List<Map<String, String>> identifiedEntities = new ArrayList<>();
        List<String> failedEntities = new ArrayList<>();

        for (EntityIdentifier entity : entities) {
            String entityId = entity.getEntityId();

            if (entityId == null || entityId.trim().isEmpty()) {
                LOGGER.warn("No entityId provided in LLM response for entity: {}", entity.getEntityName());
                failedEntities.add(entity.getEntityName() + " (missing entityId)");
                continue;
            }

            // Lookup complete metadata using entityId
            Map<String, Object> matchedEntity = storedEntities.stream()
                .filter(e -> entityId.equals(e.get("entityId")))
                .findFirst()
                .orElse(null);

            if (matchedEntity == null) {
                LOGGER.warn("Entity not found in stored list: entityId={}", entityId);
                failedEntities.add(entity.getEntityName() + " (entityId not found: " + entityId + ")");
                continue;
            }

            String entityName = (String) matchedEntity.get("entityName");
            String ecosystemName = (String) matchedEntity.get("ecosystemName");
            String domainName = (String) matchedEntity.get("domainName");

            String entityKey = entityName + "|" + ecosystemName + "|" + domainName;
            int attempts = entityAttempts.getOrDefault(entityKey, 0);

            // Check if max attempts reached
            if (attempts >= MAX_ENTITY_ENRICHMENT_ATTEMPTS) {
                LOGGER.warn("Max enrichment attempts ({}) reached for entity: {}", MAX_ENTITY_ENRICHMENT_ATTEMPTS, entityName);
                failedEntities.add(entityName);
                continue;
            }

            // Increment attempt counter
            entityAttempts.put(entityKey, attempts + 1);
            LOGGER.info("Entity enrichment attempt {} of {} for: {}", attempts + 1, MAX_ENTITY_ENRICHMENT_ATTEMPTS, entityName);

            // Extract all IDs from stored metadata
            Map<String, String> identifiedEntity = new HashMap<>();
            identifiedEntity.put("entityName", entityName);
            identifiedEntity.put("ecosystemName", ecosystemName);
            identifiedEntity.put("domainName", domainName);
            identifiedEntity.put("catalogId", (String) matchedEntity.get("catalogId"));
            identifiedEntity.put("domainId", (String) matchedEntity.get("domainId"));
            identifiedEntity.put("ecosystemId", (String) matchedEntity.get("ecosystemId"));

            // Don't set invokerId here — EntityService.determineInvokerOrCatalogId
            // will select the correct invoker based on catalogType and invoker metadata.
            // Previously this blindly picked invokers.get(0) which was often "KME local"
            // instead of the actual source invoker (e.g., "Jira Project Management").

            identifiedEntities.add(identifiedEntity);
            LOGGER.info("Added entity for enrichment: {} (entityId: {}, ecosystem: {}, domain: {}, catalogId: {}, invokerId: {})",
                    entityName, entityId, ecosystemName, domainName,
                    identifiedEntity.get("catalogId"), identifiedEntity.get("invokerId"));
        }

        // If all entities failed due to max attempts, return error message
        if (!failedEntities.isEmpty() && identifiedEntities.isEmpty()) {
            String errorMessage = "ERROR: Unable to retrieve entity definitions after " + MAX_ENTITY_ENRICHMENT_ATTEMPTS +
                    " attempts for: " + String.join(", ", failedEntities) +
                    ". Please try a different entity or ask the user to verify the entity exists and is accessible.";
            LOGGER.error(errorMessage);
            return errorMessage;
        }

        // Use SystemDataProvider to enrich all entities at once
        List<Map<String, String>> enrichedEntities = systemDataProvider.enrichEntitiesWithFullDefinitions(
                identifiedEntities, optionsSettings);

        if (enrichedEntities == null || enrichedEntities.isEmpty()) {
            LOGGER.warn("Failed to enrich entities");
            return "[]"; // Return empty array
        }

        // Check if any entities failed enrichment (have enrichmentError field)
        List<String> currentFailedEntities = new ArrayList<>();
        for (Map<String, String> entity : enrichedEntities) {
            if (entity.containsKey("enrichmentError")) {
                currentFailedEntities.add(entity.get("entityName") + " (Error: " + entity.get("enrichmentError") + ")");
            }
        }

        // If some entities failed, add them to the failed list for error message
        if (!currentFailedEntities.isEmpty()) {
            failedEntities.addAll(currentFailedEntities);
            LOGGER.warn("Some entities failed enrichment: {}", currentFailedEntities);
        }

        LOGGER.info("Successfully enriched {} entities with full field definitions", enrichedEntities.size());

        // If there were any failures, append error message to help LLM understand
        if (!failedEntities.isEmpty()) {
            String result = GSON.toJson(enrichedEntities);
            String errorNote = "\n\nNOTE: Some entities failed to enrich: " + String.join(", ", failedEntities) +
                    ". If this persists, please ask the user to try a different entity.";
            return result + errorNote;
        }

        return GSON.toJson(enrichedEntities);
    }

    /**
     * Handles available requests search from the system.
     * Uses SystemDataProvider to search for catalog requests using natural language query.
     * Returns the requests in the same format as optionsSettings.requests for direct use in prompts.
     */
    private static String handleAvailableRequestsRequest(AnalysisResponse response, SystemDataProvider systemDataProvider,
                                                         Map<String, Object> optionsSettings, String stepType) {
        String searchQuery = response.getContext();

        if (searchQuery == null || searchQuery.trim().isEmpty()) {
            LOGGER.warn("No search query provided for available requests search");
            return "{}"; // Return empty map
        }

        LOGGER.info("Searching requests with query: '{}', stepType: '{}'", searchQuery, stepType);
        Map<String, Map<String, Object>> requestMap = systemDataProvider.searchRequests(searchQuery, stepType, optionsSettings);

        if (requestMap.isEmpty()) {
            LOGGER.info("No requests found for search query: '{}' with stepType: '{}'", searchQuery, stepType);
            return "{}"; // Return empty map
        }

        LOGGER.info("Found {} requests for search query: '{}' with stepType: '{}'", requestMap.size(), searchQuery, stepType);
        return GSON.toJson(requestMap);
    }

    /**
     * Resolve the input parameter schema for {@code response.requestId} from options
     * and return JSON keyed by requestId. Tracks per-id attempt counts in
     * {@code optionsSettings.requestEnrichmentAttempts} to break loops.
     */
    @SuppressWarnings("unchecked")
    private static String handleRequestFullDefinitionRequest(AnalysisResponse response,
                                                              SystemDataProvider systemDataProvider,
                                                              Map<String, Object> optionsSettings) {
        String requestId = response.getRequestId();
        if (requestId == null || requestId.isEmpty()) {
            LOGGER.warn("REQUEST_FULL_DEFINITION called without 'requestId'");
            return "{}";
        }

        Map<String, Integer> attemptsMap = (Map<String, Integer>) optionsSettings.get("requestEnrichmentAttempts");
        if (attemptsMap == null) {
            attemptsMap = new HashMap<>();
            optionsSettings.put("requestEnrichmentAttempts", attemptsMap);
        }
        int attempts = attemptsMap.getOrDefault(requestId, 0);
        if (attempts >= MAX_REQUEST_ENRICHMENT_ATTEMPTS) {
            String errorMessage = "ERROR: Unable to retrieve request definition after "
                    + MAX_REQUEST_ENRICHMENT_ATTEMPTS + " attempts for requestId: " + requestId
                    + ". Please verify the request exists and proceed with available context.";
            LOGGER.warn("Max enrichment attempts ({}) reached for requestId: {}",
                    MAX_REQUEST_ENRICHMENT_ATTEMPTS, requestId);
            return GSON.toJson(Map.of(requestId, Map.of("error", errorMessage)));
        }
        attemptsMap.put(requestId, attempts + 1);
        LOGGER.info("Request enrichment attempt {} of {} for: {}",
                attempts + 1, MAX_REQUEST_ENRICHMENT_ATTEMPTS, requestId);

        Map<String, Map<String, Object>> definitions =
                systemDataProvider.enrichRequestsWithFullDefinitions(List.of(requestId), optionsSettings);
        return GSON.toJson(definitions);
    }

    /**
     * Handles available conversations request from the LLM.
     * Reads from pre-loaded conversations cache in optionsSettings (populated at session start).
     * Applies simple name filter if a search query is provided.
     */
    @SuppressWarnings("unchecked")
    private static String handleAvailableConversationsRequest(AnalysisResponse response,
                                                               SystemDataProvider systemDataProvider,
                                                               Map<String, Object> optionsSettings) {

        Object cached = optionsSettings.get("conversations");
        if (!(cached instanceof List<?> cachedList) || cachedList.isEmpty()) {

            LOGGER.info("No pre-loaded conversations found in optionsSettings");
            return "[]";
        }

        List<Map<String, Object>> conversations = (List<Map<String, Object>>) cachedList;

        List<Map<String, Object>> matched = ConversationMatcher.filter(response.getContext(), conversations);
        LOGGER.info("Conversation search: query='{}', total={}, matched={}",
                response.getContext(), conversations.size(), matched.size());
        return GSON.toJson(matched);
    }

    /**
     * Handles available conversations by topic request from the LLM.
     * Called when the user explicitly asks for conversations in a specific topic
     * (e.g. "show me all convs in the Bugs topic"). Uses topic-name matching instead
     * of conversation-name matching, and returns ALL conversations from the matched topic.
     */
    @SuppressWarnings("unchecked")
    private static String handleAvailableConversationsByTopicRequest(AnalysisResponse response,
                                                                      Map<String, Object> optionsSettings) {

        Object cached = optionsSettings.get("conversations");
        if (!(cached instanceof List<?> cachedList) || cachedList.isEmpty()) {
            LOGGER.info("No pre-loaded conversations found in optionsSettings (topic search)");
            return "[]";
        }

        List<Map<String, Object>> conversations = (List<Map<String, Object>>) cachedList;

        List<Map<String, Object>> matched = ConversationMatcher.filterByTopic(response.getContext(), conversations);
        LOGGER.info("Topic search: query='{}', total={}, matched={}",
                response.getContext(), conversations.size(), matched.size());
        return GSON.toJson(matched);
    }

    /**
     * Handles child conversation variable extraction request from the LLM.
     * Called when the LLM identifies a conversation for inline mode and needs to know
     * its input/output variables. Looks up the conversation by name, fetches its detail
     * via ConversationProvider, extracts variables, and returns a formatted summary.
     *
     * <p>The extracted variables are also cached in optionsSettings under
     * {@code "childConversationVariables"} for use by the Phase 2 builder.</p>
     */
    private static String handleChildConversationVariablesRequest(AnalysisResponse response,
                                                                   Map<String, Object> optionsSettings,
                                                                   app.krista.ksdk.workspace.ConversationProvider conversationProvider,
                                                                   SystemDataProvider systemDataProvider) {

        String conversationName = response.getContext();
        if (conversationName == null || conversationName.isBlank()) {
            LOGGER.warn("No conversation name provided for child variable extraction");
            return "No conversation name provided.";
        }

        // Look up conversationId from pre-loaded conversations
        String conversationId = resolveConversationId(conversationName, optionsSettings);
        if (conversationId == null) {
            LOGGER.warn("Could not find conversationId for '{}' in pre-loaded conversations", conversationName);
            return "Conversation '" + conversationName + "' not found in workspace.";
        }

        if (conversationProvider == null) {
            LOGGER.error("ConversationProvider not available — cannot fetch conversation detail");
            return "Could not load variables for '" + conversationName + "'. Proceed without variable validation.";
        }

        try {
            LOGGER.info("Fetching conversation detail for '{}' (id={})", conversationName, conversationId);
            app.krista.ksdk.workspace.ConversationDetail detail = conversationProvider.getConversationDetail(conversationId);
            LOGGER.info("ConversationDetail for '{}': steps={}, conversationName='{}'",
                    conversationName,
                    detail != null && detail.getSteps() != null ? detail.getSteps().size() : "null",
                    detail != null ? detail.getConversationName() : "null");

            // Build AIContextVariable list from CST_1010 form fields for Phase 2 value generation
            // This also enriches entity metadata into optionsSettings (cached for later use)
            List<AIContextVariable> childInputAIContext =
                    ChildInputAIContextBuilder.buildFromConversationDetail(detail);
            AIContextEntityEnricher.resolveEntitySubFields(
                    childInputAIContext, optionsSettings, systemDataProvider);
            optionsSettings.put("childInputAIContextVariables", childInputAIContext);
            LOGGER.info("Built {} childInputAIContextVariables for Phase 2", childInputAIContext.size());

            // Extract ChildVariables for Phase 1 display (entity metadata already cached above)
            app.krista.extensions.ai.studio_ai.dto.ChildConversationVariables variables =
                    ChildConversationVariableExtractor.extract(detail);
            optionsSettings.put("childConversationVariables", variables);

            String formatted = ChildVariablePromptFormatter.format(variables);
            LOGGER.info("Extracted child conversation variables for '{}': {} inputs, {} outputs",
                    conversationName, variables.getInputs().size(), variables.getOutputs().size());
            LOGGER.info("Formatted child variables: {}", formatted);
            return formatted;

        } catch (Exception e) {
            LOGGER.error("Failed to fetch conversation detail for '{}': {}", conversationName, e.getMessage());
            return "Could not load variables for '" + conversationName + "'. Proceed without variable validation.";
        }
    }

    /**
     * Resolves a conversation's ID from the pre-loaded conversation list by matching name (case-insensitive).
     *
     * @param conversationName the conversation name to look up
     * @param optionsSettings  contains pre-loaded conversations under "conversations" key
     * @return the conversationId, or null if not found
     */
    private static String resolveConversationId(String conversationName, Map<String, Object> optionsSettings) {

        Object cached = optionsSettings.get("conversations");
        if (!(cached instanceof List<?> list)) {
            return null;
        }

        for (Object item : list) {
            if (!(item instanceof Map<?, ?> conv)) continue;
            Object nameObj = conv.get("conversationName");
            String name = nameObj != null ? nameObj.toString() : null;
            if (name != null && conversationName.equalsIgnoreCase(name)) {
                Object idObj = conv.get("conversationId");
                return idObj != null ? idObj.toString() : null;
            }
        }

        return null;
    }

    /**
     * Handles SUMMARY response.
     * Returns the confirmation message to show the user.
     *
     * @param response The analysis response
     * @return Confirmation message
     */
    public static String handleSummary(AnalysisResponse response) {
        if (response == null || !STATUS_SUMMARY.equals(response.getStatus())) {
            throw new IllegalArgumentException("Invalid response for handleSummary");
        }

        String confirmationMessage = response.getConfirmationMessage();
        LOGGER.info("Returning SUMMARY confirmation message");
        return confirmationMessage;
    }

    /**
     * Checks if the response indicates user confirmation (CONFIRMED status).
     *
     * @param response The analysis response
     * @return true if status is CONFIRMED, false otherwise
     */
    public static boolean isConfirmed(AnalysisResponse response) {
        return response != null && STATUS_CONFIRMED.equals(response.getStatus());
    }

    /**
     * Checks if the response is a user question.
     *
     * @param response The analysis response
     * @return true if status is QUESTION and questionType is USER
     */
    public static boolean isUserQuestion(AnalysisResponse response) {
        return response != null && STATUS_QUESTION.equals(response.getStatus())
                && QUESTION_TYPE_USER.equals(response.getQuestionType());
    }

    /**
     * Checks if the response is a system question.
     *
     * @param response The analysis response
     * @return true if status is QUESTION and questionType is SYSTEM
     */
    public static boolean isSystemQuestion(AnalysisResponse response) {
        return response != null && STATUS_QUESTION.equals(response.getStatus())
                && QUESTION_TYPE_SYSTEM.equals(response.getQuestionType());
    }

    /**
     * Checks if the response is a summary (awaiting user confirmation).
     *
     * @param response The analysis response
     * @return true if status is SUMMARY
     */
    public static boolean isSummary(AnalysisResponse response) {
        return response != null && STATUS_SUMMARY.equals(response.getStatus());
    }

    /**
     * Extracts entity name from LLM context string.
     * Handles formats like: "Enrich 'Student' entity for...", "Student Details", "Student"
     */
    private static String extractEntityNameFromContext(String context) {
        if (context == null || context.trim().isEmpty()) return context;

        // Try to extract quoted name: 'EntityName' or "EntityName"
        java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("['\"]([^'\"]+)['\"]")
                .matcher(context);
        if (matcher.find()) {
            return matcher.group(1).trim();
        }

        // Try to extract from "for <EntityName>" pattern
        matcher = java.util.regex.Pattern
                .compile("(?i)\\bfor\\s+(.+?)(?:\\s+entity|\\s+record|$)")
                .matcher(context);
        if (matcher.find()) {
            return matcher.group(1).trim();
        }

        // Try to extract from "Enrich <EntityName> entity" pattern
        matcher = java.util.regex.Pattern
                .compile("(?i)\\b(?:enrich|get|fetch|find)\\s+(.+?)\\s+(?:entity|record)")
                .matcher(context);
        if (matcher.find()) {
            return matcher.group(1).trim();
        }

        // Fallback: return original context
        return context;
    }

    /**
     * Finds entity in stored metadata by name.
     * @param fuzzy if true, matches when stored name contains the search name or vice versa
     */
    private static EntityIdentifier findEntityByName(List<Map<String, Object>> storedEntities, String entityName, boolean fuzzy) {
        if (storedEntities == null || entityName == null) return null;
        String searchLower = entityName.toLowerCase().trim();

        for (Map<String, Object> stored : storedEntities) {
            String storedName = (String) stored.get("entityName");
            if (storedName == null) continue;
            String storedLower = storedName.toLowerCase().trim();

            boolean match;
            if (fuzzy) {
                // Fuzzy: one contains the other
                match = storedLower.contains(searchLower) || searchLower.contains(storedLower);
            } else {
                match = storedLower.equals(searchLower);
            }

            if (match) {
                String foundId = (String) stored.get("entityId");
                return new EntityIdentifier(foundId, storedName, null, null, null, null);
            }
        }
        return null;
    }
}

