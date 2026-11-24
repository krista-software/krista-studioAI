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
import com.google.gson.reflect.TypeToken;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Type;
import java.util.List;
import java.util.Map;

/**
 * Creates compact summaries of system data for conversation history.
 * Extracted from StepJSONService to reduce file size.
 */
public class SystemDataSummaryBuilder {

    private static final Logger LOGGER = LoggerFactory.getLogger(SystemDataSummaryBuilder.class);
    private static final Gson gson = new Gson();

    /**
     * Creates a compact summary of system data instead of including full data in conversation history.
     * This saves tokens while still providing context to the LLM.
     *
     * @param systemDataType the type of system data (e.g., "ENTITY_METADATA", "AVAILABLE_REQUESTS")
     * @param systemData     the full system data as JSON string
     * @return a compact summary of the system data
     */
    @SuppressWarnings("unchecked")
    public static String createSummary(String systemDataType, String systemData) {
        try {
            if (systemData == null || systemData.equals("[]") || systemData.trim().isEmpty()) {
                return "No data found";
            }

            switch (systemDataType) {
                case "ENTITY_METADATA":
                    return createEntitySummary(systemData);

                case "ENTITY_FULL_DEFINITION":
                    return createEntityFullDefinitionSummary(systemData);

                case "AVAILABLE_REQUESTS":
                    return createRequestSummary(systemData);

                case "REQUEST_FULL_DEFINITION":
                    return createRequestFullDefinitionSummary(systemData);

                case "AVAILABLE_CONVERSATIONS":
                    return createConversationSummary(systemData);

                case "CHILD_CONVERSATION_VARIABLES":
                    return systemData;

                default:
                    // For other types, just return a length summary
                    return "Data provided (" + systemData.length() + " characters)";
            }
        } catch (Exception e) {
            LOGGER.warn("Failed to create system data summary: {}", e.getMessage());
            // Fallback: return truncated data
            return systemData.length() > 200
                    ? systemData.substring(0, 200) + "... [" + systemData.length() + " chars total]"
                    : systemData;
        }
    }

    /**
     * Creates summary for ENTITY_FULL_DEFINITION response.
     * Explicitly tells the LLM that entities are now enriched and available in the Enriched Entities section.
     */
    @SuppressWarnings("unchecked")
    private static String createEntityFullDefinitionSummary(String systemData) {
        List<Map<String, Object>> entities = gson.fromJson(systemData, List.class);
        if (entities == null || entities.isEmpty()) {
            return "No entities found";
        }

        StringBuilder summary = new StringBuilder();
        for (int i = 0; i < entities.size(); i++) {
            Map<String, Object> entity = entities.get(i);
            String entityName = (String) entity.get("entityName");
            int fieldCount = getFieldCount(entity);
            if (i > 0) summary.append(", ");
            summary.append(entityName).append(" (").append(fieldCount).append(" fields)");
        }
        return "ENTITY_FULL_DEFINITION complete for: " + summary +
                ". Entity data is now in the Enriched Entities section of the system prompt. Do NOT call ENTITY_FULL_DEFINITION again for these entities. Proceed to SUMMARY.";
    }

    /**
     * Creates summary for entity metadata.
     */
    @SuppressWarnings("unchecked")
    private static String createEntitySummary(String systemData) {
        List<Map<String, Object>> entities = gson.fromJson(systemData, List.class);
        if (entities == null || entities.isEmpty()) {
            return "No entities found";
        }

        StringBuilder entitySummary = new StringBuilder("Found " + entities.size() + " entities: ");
        for (int i = 0; i < Math.min(entities.size(), 5); i++) {
            Map<String, Object> entity = entities.get(i);
            String entityName = (String) entity.get("entityName");

            // Check both "fieldsProperties" (converted format) and "fields" (raw JSON string)
            int fieldCount = getFieldCount(entity);

            entitySummary.append(entityName).append(" (").append(fieldCount).append(" fields)");
            if (i < Math.min(entities.size(), 5) - 1) {
                entitySummary.append(", ");
            }
        }
        if (entities.size() > 5) {
            entitySummary.append(", and ").append(entities.size() - 5).append(" more");
        }
        return entitySummary.toString();
    }

    /**
     * Gets field count from entity metadata.
     */
    @SuppressWarnings("unchecked")
    private static int getFieldCount(Map<String, Object> entity) {
        // Check "fieldsProperties" (converted format)
        Object fieldsPropertiesObj = entity.get("fieldsProperties");
        if (fieldsPropertiesObj instanceof List) {
            return ((List<?>) fieldsPropertiesObj).size();
        }

        // Try "fields" as JSON string (from ENTITY_FULL_DEFINITION before conversion)
        Object fieldsObj = entity.get("fields");
        if (fieldsObj instanceof String) {
            try {
                List<Map<String, Object>> fieldsList = gson.fromJson((String) fieldsObj, List.class);
                return fieldsList != null ? fieldsList.size() : 0;
            } catch (Exception e) {
                LOGGER.debug("Failed to parse fields JSON: {}", e.getMessage());
            }
        }

        return 0;
    }

    /**
     * Creates summary for available conversations.
     * Includes conversation names grouped by topic so the LLM can present them to the user.
     */
    @SuppressWarnings("unchecked")
    private static String createConversationSummary(String systemData) {

        List<Map<String, Object>> conversations = gson.fromJson(systemData, List.class);
        if (conversations == null || conversations.isEmpty()) {
            return "No conversations found";
        }

        // Group by topic. Keys: "TopicName [topicId]", values: "ConvName [convId] (L/T)"
        Map<String, List<String>> byTopic = new java.util.LinkedHashMap<>();
        for (Map<String, Object> conv : conversations) {
            String topicName = (String) conv.get("topicName");
            String topicId = (String) conv.get("topicId");
            String convName = (String) conv.get("conversationName");
            String convId = (String) conv.get("conversationId");
            String mode = (String) conv.get("mode");
            if (topicName == null) topicName = "No Topic";
            if (topicId == null) topicId = "";
            String topicKey = topicName + " [" + topicId + "]";
            String modeIndicator = "LIVE".equals(mode) ? "L" : "T";
            byTopic.computeIfAbsent(topicKey, k -> new java.util.ArrayList<>())
                    .add(convName + " [" + convId + "] (" + modeIndicator + ")");
        }

        String result = gson.toJson(byTopic);
        LOGGER.info("AVAILABLE_CONVERSATIONS summary: {} conversations, {} topics, ~{} tokens",
                conversations.size(), byTopic.size(), result.length() / 4);
        return result;
    }

    /**
     * Creates summary for request metadata.
     */
    @SuppressWarnings("unchecked")
    private static String createRequestSummary(String systemData) {
        // systemData is a Map<String, Map<String, Object>> (same format as optionsSettings.requests)
        Type requestMapType = new TypeToken<Map<String, Map<String, Object>>>() {
        }.getType();
        Map<String, Map<String, Object>> requestMap = gson.fromJson(systemData, requestMapType);
        if (requestMap == null || requestMap.isEmpty()) {
            return "No requests found";
        }

        StringBuilder requestSummary = new StringBuilder("Found " + requestMap.size() + " requests: ");
        int count = 0;
        for (Map<String, Object> request : requestMap.values()) {
            if (count >= 5) break; // Only show first 5
            String requestName = (String) request.get("requestName");
            String extensionName = (String) request.get("extensionName");
            requestSummary.append(requestName).append(" (").append(extensionName).append(")");
            if (count < Math.min(requestMap.size(), 5) - 1) {
                requestSummary.append(", ");
            }
            count++;
        }
        if (requestMap.size() > 5) {
            requestSummary.append(", and ").append(requestMap.size() - 5).append(" more");
        }
        return requestSummary.toString();
    }

    /**
     * Creates summary for REQUEST_FULL_DEFINITION response.
     * Tells the LLM the input schemas are now in the Enriched Requests section.
     */
    @SuppressWarnings("unchecked")
    private static String createRequestFullDefinitionSummary(String systemData) {
        Type definitionMapType = new TypeToken<Map<String, Map<String, Object>>>() {
        }.getType();
        Map<String, Map<String, Object>> definitions = gson.fromJson(systemData, definitionMapType);
        if (definitions == null || definitions.isEmpty()) {
            return "No request definitions found";
        }
        StringBuilder summary = new StringBuilder();
        int count = 0;
        for (Map<String, Object> def : definitions.values()) {
            if (count >= 5) break;
            if (count > 0) summary.append(", ");
            summary.append(def.get("name"));
            count++;
        }
        if (definitions.size() > 5) {
            summary.append(", and ").append(definitions.size() - 5).append(" more");
        }
        return "REQUEST_FULL_DEFINITION complete for: " + summary +
                ". Input schemas are now in the Enriched Requests section. Do NOT call REQUEST_FULL_DEFINITION again for these requests. Proceed to SUMMARY.";
    }
}

