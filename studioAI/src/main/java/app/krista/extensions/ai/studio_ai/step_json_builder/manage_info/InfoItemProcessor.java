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

import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import app.krista.extensions.ai.studio_ai.service.EntityService;
import app.krista.extensions.ai.studio_ai.service.LLMService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.gson.Gson;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.ManageInfoUtils.getStringValue;

/**
 * Processes info items from LLM responses, handling both Entity and regular field types.
 * Coordinates between EntityInfoItemBuilder for Entity fields and regular field processing.
 */
public class InfoItemProcessor {

    private static final Logger LOGGER = LoggerFactory.getLogger(InfoItemProcessor.class);
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private static final String INFO_TYPE = "infoType";
    private static final String AI_ASSIST = "AI_Assist";
    private static final String HAS_ENTITY_REFERENCE = "hasEntityReference";
    private static final String ENTITY_NAME = "entityName";

    /**
     * Callback interface for processing individual info items.
     */
    public interface InfoItemCallback {
        /**
         * Processes a regular (non-Entity) info item.
         */
        String processInfoItem(Map<String, Object> infoItem, String query, List<AIContextVariable> contextVariables,
                               Map<String, Object> optionsSettings, LLMService llmService,
                               List<Map<String, Object>> identifiedEntities);
    }

    private final InfoItemCallback callback;

    public InfoItemProcessor(InfoItemCallback callback) {
        this.callback = callback;
    }

    /**
     * Processes a list of info items, routing Entity fields to EntityInfoItemBuilder
     * and regular fields to the callback.
     *
     * @param infoItems          List of info items from LLM
     * @param contextVariables   Context variables
     * @param optionsSettings    Options settings
     * @param llmService         LLM service
     * @param query              Original query
     * @param identifiedEntities List of identified entities
     * @param entityBuilder      Entity info item builder
     * @return List of processed info items
     */
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> processInfoItems(
            List<Map<String, Object>> infoItems,
            List<AIContextVariable> contextVariables,
            Map<String, Object> optionsSettings,
            LLMService llmService,
            String query,
            List<Map<String, String>> identifiedEntities,
            EntityInfoItemBuilder entityBuilder) {

        List<Map<String, Object>> processedInfoItems = new ArrayList<>();

        for (Map<String, Object> infoItem : infoItems) {
            // Normalize: if LLM returned "defaultValue" instead of "fieldValue", treat it as fieldValue
            if (infoItem.containsKey("defaultValue") && !infoItem.containsKey("fieldValue")) {
                Object defaultValue = infoItem.remove("defaultValue");
                infoItem.put("fieldValue", defaultValue);
                LOGGER.info("Normalized defaultValue to fieldValue: {}", defaultValue);
            }

            // CRITICAL VALIDATION: Detect and ignore dot notation with List variables
            String variableName = getStringValue(infoItem, "variableName");
            if (variableName != null && variableName.contains(".")) {
                // Extract base variable name (before the dot)
                String baseVariableName = variableName.substring(0, variableName.indexOf('.'));

                // Check if base variable is a List type
                if (contextVariables != null) {
                    boolean isListDotNotation = false;
                    for (AIContextVariable contextVar : contextVariables) {
                        if (baseVariableName.equals(contextVar.getName()) && "List".equals(contextVar.getFieldType())) {
                            isListDotNotation = true;
                            break;
                        }
                    }

                    if (isListDotNotation) {
                        LOGGER.warn("️ IGNORING INVALID LLM RESPONSE: Dot notation used with List variable!");
                        continue;
                    }
                }
            }

            String infoType = getStringValue(infoItem, INFO_TYPE);

            if (AI_ASSIST.equals(infoType)) {
                LOGGER.info("AI_Assist InfoItem (already complete): {}", infoItem);
                processedInfoItems.add(infoItem);
            } else {
                // Check if this is an Entity field AND we actually have identified entities.
                String fieldType = getStringValue(infoItem, "fieldType");
                boolean hasIdentifiedEntities = identifiedEntities != null && !identifiedEntities.isEmpty();

                LOGGER.info("Processing infoItem - fieldType: {}, hasIdentifiedEntities: {}, identifiedEntities: {}",
                        fieldType, hasIdentifiedEntities, identifiedEntities);

                boolean hasEntityReferenceFlag = false;
                if (optionsSettings != null) {
                    Object flag = optionsSettings.get(HAS_ENTITY_REFERENCE);
                    if (flag instanceof Boolean) {
                        hasEntityReferenceFlag = (Boolean) flag;
                    } else if (flag instanceof String) {
                        hasEntityReferenceFlag = Boolean.parseBoolean((String) flag);
                    }
                }

                // Get operation type to check if this is a subfield operation
                // Note: variableName is already declared at line 75
                String operationType = getStringValue(infoItem, "operationType");
                boolean isUpdateOrDeleteOperation = "UPDATE".equalsIgnoreCase(operationType) || "DELETE".equalsIgnoreCase(operationType);
                boolean isSubfieldOperation = variableName != null && variableName.contains(".");

                Object innerFieldType = infoItem.get("innerFieldType");
                boolean isMultiFieldStructure = innerFieldType instanceof List;

                boolean treatAsEntity =
                        // Entity/EntityReference UPDATE/DELETE operations (metadata from context)
                        // This includes both standalone Entity operations AND EntityReference subfield operations
                        (isUpdateOrDeleteOperation && ("Entity".equalsIgnoreCase(fieldType) || "EntityReference".equalsIgnoreCase(fieldType))) ||
                                // CREATE operations or Entity fieldType (need identifiedEntities)
                                (hasIdentifiedEntities &&
                                        ("Entity".equalsIgnoreCase(fieldType) ||
                                                "EntityReference".equalsIgnoreCase(fieldType) ||
                                                ("MultiField".equalsIgnoreCase(fieldType) && hasEntityReferenceFlag && !isMultiFieldStructure)));

                LOGGER.info("treatAsEntity decision: {} (operationType: {}, hasIdentifiedEntities: {}, fieldType: {}, isEntity: {}, isEntityReference: {}, isSubfieldOperation: {})",
                        treatAsEntity, operationType, hasIdentifiedEntities, fieldType,
                        "Entity".equalsIgnoreCase(fieldType),
                        "EntityReference".equalsIgnoreCase(fieldType),
                        isSubfieldOperation);

                if (treatAsEntity) {
                    Map<String, Object> entityInfoItem = infoItem;
                    if (!"Entity".equalsIgnoreCase(fieldType) && !"EntityReference".equalsIgnoreCase(fieldType)) {
                        entityInfoItem = new HashMap<>(infoItem);
                        entityInfoItem.put("fieldType", "Entity");
                    }

                    LOGGER.info("Processing Entity field with identified entities: {}", entityInfoItem);
                    String processedJson = processEntityInfoItem(entityInfoItem, identifiedEntities, entityBuilder, optionsSettings, contextVariables, query);

                    if (processedJson != null && !processedJson.isEmpty() && !processedJson.equals("{}")) {
                        try {
                            // Use ObjectMapper instead of GSON to preserve integer types (avoid 0 -> 0.0 conversion)
                            Map<String, Object> processedMap = OBJECT_MAPPER.readValue(processedJson, Map.class);
                            LOGGER.info("Processed Entity info item: {}", processedMap);
                            processedInfoItems.add(processedMap);
                        } catch (Exception e) {
                            LOGGER.error("Failed to parse Entity infoItem JSON: {}", e.getMessage(), e);
                        }
                    } else {
                        LOGGER.warn("Failed to process Entity infoItem, skipping");
                    }
                } else {
                    // If LLM returned fieldType "Entity" but we have NO identified entities,
                    // treat this as a regular MultiField to preserve pre-Entity behavior.
                    Map<String, Object> effectiveInfoItem = infoItem;
                    if ("Entity".equalsIgnoreCase(fieldType) && !hasIdentifiedEntities) {
                        LOGGER.info("No identified entities found; treating Entity field as MultiField: {}", infoItem);
                        effectiveInfoItem = new HashMap<>(infoItem);
                        effectiveInfoItem.put("fieldType", "MultiField");
                    }

                    // Process regular Field/Context using callback
                    String processedJson = callback.processInfoItem(effectiveInfoItem, query, contextVariables, optionsSettings, llmService,
                            (List<Map<String, Object>>) (List<?>) identifiedEntities);
                    LOGGER.info("Processed Field Operations info item: {}", processedJson);
                    try {
                        // Use ObjectMapper instead of GSON to preserve integer types (avoid 0 -> 0.0 conversion)
                        Map<String, Object> processedMap = OBJECT_MAPPER.readValue(processedJson, Map.class);
                        LOGGER.info("Processed info map: {}", processedMap);
                        processedInfoItems.add(processedMap);
                    } catch (Exception e) {
                        LOGGER.error("Failed to parse Field Operations infoItem JSON: {}", e.getMessage(), e);
                    }
                }
            }
        }
        return processedInfoItems;
    }

    /**
     * Processes Entity infoItem using EntityInfoItemBuilder.
     */
    private String processEntityInfoItem(
            Map<String, Object> infoItem,
            List<Map<String, String>> identifiedEntities,
            EntityInfoItemBuilder entityBuilder,
            Map<String, Object> optionsSettings,
            List<AIContextVariable> contextVariables,
            String query) {

        try {
            String operationType = getStringValue(infoItem, "operationType");

            // For UPDATE/DELETE operations: Entity metadata comes from context variable, not identifiedEntities
            // So we can skip entityName extraction and pass empty map for identifiedEntity
            if ("UPDATE".equalsIgnoreCase(operationType) || "DELETE".equalsIgnoreCase(operationType)) {
                LOGGER.info("{} operation: Passing to EntityInfoItemBuilder (metadata from context variable)", operationType);
                // Pass empty map as identifiedEntity - buildEntityInfoItem will extract from context
                String result = entityBuilder.buildEntityInfoItem(infoItem, new HashMap<>(), optionsSettings, contextVariables);

                if (result == null || result.isEmpty() || result.equals("{}")) {
                    LOGGER.error("Failed to build entity infoItem for {} operation", operationType);
                    return "{}";
                }

                return result;
            }

            // BI-DIRECTIONAL APPROACH: For CREATE operations, get entityName from LLM response
            // LLM in Phase 2 returns entity name, we extract metadata from optionsSettings
            String entityName = getStringValue(infoItem, ENTITY_NAME);

            if (entityName == null || entityName.isEmpty()) {
                LOGGER.warn("No entityName in LLM response for {} operation: {}", operationType, infoItem);
                return "{}";
            }

            // Use entityId from LLM response for precise matching when multiple entities share the same name
            String entityId = getStringValue(infoItem, "entityId");

            // Fallback: if LLM didn't return entityId, extract it from the query string
            // Query format: "CREATE <EntityName> entity (<entityId>) with fields: ..."
            if ((entityId == null || entityId.isEmpty()) && query != null) {
                entityId = extractEntityIdFromQuery(query);
                if (entityId != null) {
                    LOGGER.info("LLM did not return entityId, extracted from query: {}", entityId);
                }
            }

            // Build matchedEntity map from optionsSettings.workspaceEntitiesMetaData
            Map<String, String> matchedEntity = buildEntityMapFromOptionsSettings(entityName, entityId, optionsSettings);

            if (matchedEntity == null) {
                LOGGER.warn("Entity '{}' not found in workspaceEntitiesMetaData - skipping this Entity infoItem.", entityName);
                return "{}";
            }

            String result = entityBuilder.buildEntityInfoItem(infoItem, matchedEntity, optionsSettings, contextVariables);

            if (result == null || result.isEmpty()) {
                LOGGER.error("Failed to build entity infoItem for: {}", entityName);
                return "{}";
            }

            return result;

        } catch (Exception e) {
            LOGGER.error("Error processing entity infoItem: {}", e.getMessage(), e);
            return "{}";
        }
    }

    /**
     * Builds entity map from optionsSettings.workspaceEntitiesMetaData by entity ID or name.
     * Uses entityId for precise matching when available (critical for disambiguation when
     * multiple entities share the same name across different ecosystems/domains).
     * Falls back to name-based matching when entityId is not provided.
     *
     * @param entityName Entity name from LLM response
     * @param entityId   Entity ID from LLM response (extracted from query), may be null
     * @param optionsSettings Options settings containing workspaceEntitiesMetaData
     * @return Map with entity metadata (entityName, catalogType, ecosystemName, domainName, etc.)
     */
    @SuppressWarnings("unchecked")
    private static Map<String, String> buildEntityMapFromOptionsSettings(String entityName, String entityId, Map<String, Object> optionsSettings) {

        if (entityName == null || optionsSettings == null) {
            return null;
        }

        try {
            List<Map<String, Object>> entities = ManageInfoUtils.extractWorkspaceEntitiesMetaData(optionsSettings);
            if (entities == null || entities.isEmpty()) {
                LOGGER.warn("No workspaceEntitiesMetaData found in optionsSettings");
                return null;
            }

            // Pass 1: If entityId is available, match by entityId first (precise match)
            if (entityId != null && !entityId.trim().isEmpty()) {
                String trimmedEntityId = entityId.trim();
                for (Map<String, Object> entity : entities) {
                    String currentEntityId = (String) entity.get("entityId");
                    if (trimmedEntityId.equals(currentEntityId)) {
                        LOGGER.info("Found entity '{}' in workspaceEntitiesMetaData by entityId: {}", entityName, trimmedEntityId);
                        return buildEntityMap(entity);
                    }
                }

                LOGGER.warn("Entity with entityId '{}' not found in workspaceEntitiesMetaData, falling back to name match", trimmedEntityId);
            }

            // Pass 2: Fallback - find matching entity by name (case-insensitive, trim whitespace)
            String trimmedEntityName = entityName.trim();
            for (Map<String, Object> entity : entities) {
                String currentEntityName = (String) entity.get("entityName");
                if (currentEntityName != null && trimmedEntityName.equalsIgnoreCase(currentEntityName.trim())) {
                    LOGGER.info("Found entity '{}' in workspaceEntitiesMetaData by name (matched '{}')", entityName, currentEntityName);
                    return buildEntityMap(entity);
                }
            }

            LOGGER.warn("Entity '{}' not found in workspaceEntitiesMetaData", entityName);
            return null;

        } catch (Exception e) {
            LOGGER.error("Error building entity map from optionsSettings: {}", e.getMessage(), e);
            return null;
        }
    }

    /**
     * Builds entity map with required and optional fields from workspace entity metadata.
     */
    private static Map<String, String> buildEntityMap(Map<String, Object> entity) {
        Map<String, String> entityMap = new HashMap<>();
        entityMap.put("entityName", (String) entity.get("entityName"));
        entityMap.put("catalogType", (String) entity.get("catalogType"));
        entityMap.put("ecosystemName", (String) entity.get("ecosystemName"));
        entityMap.put("domainName", (String) entity.get("domainName"));

        if (entity.get("entityId") != null) {
            entityMap.put("entityId", (String) entity.get("entityId"));
        }
        if (entity.get("catalogId") != null) {
            entityMap.put("catalogId", (String) entity.get("catalogId"));
        }

        return entityMap;
    }

    /**
     * Extracts entityId from the query string as a fallback when LLM doesn't return it.
     * Looks for pattern: "entity (localDomainEntity_...)" in the query.
     *
     * @param query The original query string from Phase 1
     * @return The entityId if found, null otherwise
     */
    private static String extractEntityIdFromQuery(String query) {

        if (query == null || query.isEmpty()) {
            return null;
        }

        // Pattern: "entity (<entityId>)" where entityId starts with "localDomainEntity_"
        Pattern pattern = Pattern.compile("entity\\s*\\((localDomainEntity_[a-f0-9\\-]+)\\)", Pattern.CASE_INSENSITIVE);
        Matcher matcher = pattern.matcher(query);

        if (matcher.find()) {
            String entityId = matcher.group(1);
            LOGGER.info("Extracted entityId from query: {}", entityId);
            return entityId;
        }

        LOGGER.debug("No entityId found in query: {}", query);
        return null;
    }

}

