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
                    String processedJson = processEntityInfoItem(entityInfoItem, identifiedEntities, entityBuilder, optionsSettings, contextVariables);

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
            List<AIContextVariable> contextVariables) {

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

            // For CREATE/DELETE operations: Need entityName from identifiedEntities
            String entityName = getStringValue(infoItem, ENTITY_NAME);

            if (entityName == null || entityName.isEmpty()) {
                LOGGER.info("No entityName in LLM response for {} operation, extracting from identified entities", operationType);

                if (identifiedEntities != null && !identifiedEntities.isEmpty()) {
                    Map<String, String> firstEntity = identifiedEntities.get(0);
                    entityName = firstEntity.get(ENTITY_NAME);
                    LOGGER.info("Extracted entityName from identified entities: {}", entityName);
                }

                if (entityName == null || entityName.isEmpty()) {
                    LOGGER.warn("No entityName found in Entity infoItem and no identified entities: {}", infoItem);
                    return "{}";
                }
            }

            Map<String, String> matchedEntity = EntityService.findEntityInIdentifiedList(entityName, identifiedEntities);

            if (matchedEntity == null) {
                LOGGER.warn("Entity '{}' not found in identified entities list - skipping this Entity infoItem.", entityName);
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
}

