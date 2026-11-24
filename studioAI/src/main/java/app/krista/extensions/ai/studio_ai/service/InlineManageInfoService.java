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

import app.krista.extensions.ai.studio_ai.cost.LLMCallType;
import app.krista.extensions.ai.studio_ai.cost.LLMCostTracker;
import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import app.krista.extensions.ai.studio_ai.prompts.ManageInfoRouterPrompt;
import app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.EntityInfoItemBuilder;
import app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.ManageInfoStepBuilder;
import app.krista.extensions.ai.studio_ai.utils.InfoItemProcessor;
import com.google.gson.Gson;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

/**
 * Service for handling Inline Manage Info operations.
 * Detects if a query needs inline manage info and processes it using existing ManageInfo infrastructure.
 */
public class InlineManageInfoService {

    private static final Logger LOGGER = LoggerFactory.getLogger(InlineManageInfoService.class);
    private static final String MANAGE_INFO_CONFIG_TYPE = "com.krista.net.model.conv.ManageInfoConfig";

    private final LLMService llmService;
    private final List<AIContextVariable> contextVariables;
    private final Map<String, Object> optionsSettings;
    private final Gson gson = new Gson();
    private final ManageInfoStepBuilder manageInfoStepBuilder;

    public InlineManageInfoService(LLMService llmService, List<AIContextVariable> contextVariables,
                                   Map<String, Object> optionsSettings) {
        this.llmService = llmService;
        this.contextVariables = contextVariables;
        this.optionsSettings = optionsSettings;
        // Create ManageInfoStepBuilder for processing raw infoItems into proper structure
        this.manageInfoStepBuilder = new ManageInfoStepBuilder("{}");
    }


    /**
     * Processes the manage info query and returns ManageInfoConfig structure.
     *
     * @param manageInfoQuery The extracted manage info query
     * @return Map representing ManageInfoConfig with preProcessingItems
     */
    public Map<String, Object> processManageInfoQuery(String manageInfoQuery) {
        LOGGER.debug("processManageInfoQuery - query: '{}'", manageInfoQuery);

        try {
            // BI-DIRECTIONAL APPROACH: Extract entity metadata from optionsSettings.workspaceEntitiesMetaData
            // Entity metadata is provided by platform in optionsSettings.workspaceEntitiesMetaData
            // Convert it to identifiedEntities format for processing

            EntityInfoItemBuilder entityBuilder = new EntityInfoItemBuilder();

            Map<String, Object> effectiveOptionsSettings = optionsSettings != null
                    ? new HashMap<>(optionsSettings)
                    : new HashMap<>();

            // Extract identifiedEntities from workspaceEntitiesMetaData
            List<Map<String, String>> identifiedEntities = new ArrayList<>();
            Object workspaceEntitiesObj = effectiveOptionsSettings.get("workspaceEntitiesMetaData");
            if (workspaceEntitiesObj instanceof List) {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> workspaceEntities = (List<Map<String, Object>>) workspaceEntitiesObj;

                // Convert workspaceEntitiesMetaData to identifiedEntities format (Map<String, String>)
                for (Map<String, Object> entity : workspaceEntities) {
                    Map<String, String> identifiedEntity = new HashMap<>();
                    // Copy all fields as strings
                    for (Map.Entry<String, Object> entry : entity.entrySet()) {
                        if (entry.getValue() != null) {
                            identifiedEntity.put(entry.getKey(), entry.getValue().toString());
                        }
                    }
                    identifiedEntities.add(identifiedEntity);
                }
                LOGGER.info("[INLINE] Converted {} entities from workspaceEntitiesMetaData to identifiedEntities", identifiedEntities.size());
            } else {
                LOGGER.info("[INLINE] No workspaceEntitiesMetaData found in optionsSettings, identifiedEntities will be empty");
            }

            // Get router response — tag the LLM call as STEP_GENERATION
            LLMCostTracker.setCallType(LLMCallType.STEP_GENERATION);
            String routerPrompt = ManageInfoRouterPrompt.get(contextVariables, manageInfoQuery, effectiveOptionsSettings);
            String routerResponse = llmService.getAnswerFromLLM(Collections.singletonList(routerPrompt), "Route the query and return the JSON response.");
            LOGGER.debug("Router response: {}", routerResponse);

            // Step 4: Get raw infoItems using ManageInfoIntegration
            // Subsequent field-operation LLM calls are tagged as STEP_GENERATION
            LLMCostTracker.setCallType(LLMCallType.STEP_GENERATION);
            List<Map<String, Object>> rawInfoItems = ManageInfoIntegration.getInfoItems(
                    contextVariables, manageInfoQuery, llmService, routerResponse, identifiedEntities, effectiveOptionsSettings);
            LOGGER.debug("Generated {} raw infoItems", rawInfoItems.size());

            // Step 5: Process raw infoItems into proper structure
            // AI-assist calls inside processRawInfoItems are tagged as STEP_GENERATION
            LLMCostTracker.setCallType(LLMCallType.STEP_GENERATION);
            List<Map<String, Object>> processedInfoItems = manageInfoStepBuilder.processRawInfoItems(
                    rawInfoItems, contextVariables, effectiveOptionsSettings, llmService, manageInfoQuery,
                    identifiedEntities, entityBuilder);
            LOGGER.debug("Processed {} infoItems", processedInfoItems.size());

            // Step 6: Build ManageInfoConfig structure
            Map<String, Object> config = buildManageInfoConfig(processedInfoItems);
            return config;

        } catch (Exception e) {
            LOGGER.error("Error in processManageInfoQuery: {}", e.getMessage(), e);
            return buildManageInfoConfig(Collections.emptyList());
        }
    }

    // NOTE: Entity identification methods removed - no longer needed with bi-directional approach
    // Entity metadata is now extracted on-demand from optionsSettings.workspaceEntitiesMetaData
    // using EntityService.extractEntityMetadata() when processing infoItems

    /**
     * Builds the ManageInfoConfig structure with preProcessingItems.
     */
    private Map<String, Object> buildManageInfoConfig(List<Map<String, Object>> infoItems) {
        Map<String, Object> config = new LinkedHashMap<>();
        config.put("type", MANAGE_INFO_CONFIG_TYPE);
        config.put("preProcessingItems", infoItems);
        config.put("postProcessingItems", Collections.emptyList());
        return config;
    }

    /**
     * Extracts variable information from processed infoItems.
     * Only extracts variables from Add operations (newly created fields),
     * as these are the new variables that should be added to context for the main step to use.
     *
     * @param processedInfoItems List of processed infoItems from manage info processing
     * @return List of AIContextVariable objects representing newly created variables
     */
    public static List<AIContextVariable> extractVariableInfoFromInfoItems(List<Map<String, Object>> processedInfoItems) {
        List<AIContextVariable> newVariables = new ArrayList<>();

        if (processedInfoItems == null || processedInfoItems.isEmpty()) {
            LOGGER.debug("[INLINE-EXTRACT] No processed infoItems to extract variables from");
            return newVariables;
        }

        LOGGER.info("[INLINE-EXTRACT] Processing {} infoItems to extract new variables", processedInfoItems.size());

        for (int i = 0; i < processedInfoItems.size(); i++) {
            Map<String, Object> infoItem = processedInfoItems.get(i);
            LOGGER.info("[INLINE-EXTRACT] InfoItem[{}] infoType: {}", i, infoItem.get("infoType"));
            LOGGER.info("[INLINE-EXTRACT] InfoItem[{}] keys: {}", i, infoItem.keySet());

            InfoItemProcessor.processInfoItem(infoItem, processedField -> {
                String operationType = processedField.getOperationType();
                String fieldName = processedField.getFieldName();
                String fieldType = processedField.getFieldType();

                LOGGER.info("[INLINE-EXTRACT] ✓ Callback invoked: field={}, type={}, operation={}",
                        fieldName, fieldType, operationType);

                // Only add variables from Add/Create operations (newly created fields)
                // Note: Field Operations returns "Add", AI_Assist returns "Create"
                if ("Add".equalsIgnoreCase(operationType) || "Create".equalsIgnoreCase(operationType)) {
                    if (fieldName != null && fieldType != null) {
                        // Convert fully qualified class name to simple type name
                        // e.g., "com.krista.fields.Text" -> "Text"
                        String simpleFieldType = extractSimpleFieldType(fieldType);

                        AIContextVariable variable;

                        // Special handling for Entity fields - extract subAIContextVariables and metaData
                        if ("EntityReference".equalsIgnoreCase(simpleFieldType)) {
                            LOGGER.info("[INLINE-EXTRACT] Entity field detected: '{}', extracting subfields and metadata", fieldName);
                            variable = buildEntityVariable(infoItem, fieldName, simpleFieldType);
                        } else {
                            // Regular field - create simple variable
                            variable = new AIContextVariable(fieldName, simpleFieldType);
                        }

                        newVariables.add(variable);
                        LOGGER.info("[INLINE-EXTRACT] ✓ Extracted new variable: {} ({})", fieldName, simpleFieldType);
                    } else {
                        LOGGER.warn("[INLINE-EXTRACT] ✗ Skipped Add/Create operation with null field: name={}, type={}",
                                fieldName, fieldType);
                    }
                } else {
                    LOGGER.debug("[INLINE-EXTRACT] Skipped non-Add/Create operation: {} for field {}",
                            operationType, fieldName);
                }
            });
        }

        LOGGER.info("[INLINE-EXTRACT] Extraction complete: {} new variables added to context", newVariables.size());
        return newVariables;
    }

    /**
     * Builds AIContextVariable for Entity fields with subAIContextVariables and metaData.
     * Extracts entity metadata and field structure from the Entity infoItem to enable
     * proper variable resolution for nested entity fields (e.g., order_Info.Products).
     *
     * @param infoItem The Entity infoItem containing field and metadata
     * @param fieldName Name of the entity field
     * @param simpleFieldType Field type (should be "EntityReference")
     * @return AIContextVariable with complete entity structure
     */
    @SuppressWarnings("unchecked")
    private static AIContextVariable buildEntityVariable(Map<String, Object> infoItem, String fieldName, String simpleFieldType) {
        try {
            // Extract subFieldValues from Entity infoItem
            Map<String, Object> subFieldValues = (Map<String, Object>) infoItem.get("subFieldValues");
            if (subFieldValues == null || subFieldValues.isEmpty()) {
                LOGGER.warn("[INLINE-EXTRACT] Entity '{}' has no subFieldValues, creating simple variable", fieldName);
                return new AIContextVariable(fieldName, simpleFieldType);
            }

            // Build subAIContextVariables from subFieldValues
            List<AIContextVariable> subVars = VariableExtractor.buildSubAIContextVariablesFromSubFieldValues(
                    subFieldValues, fieldName, simpleFieldType);

            // Extract metaData from Entity infoItem
            Map<String, Object> metaData = extractEntityMetaData(infoItem);

            // Create AIContextVariable with full structure
            AIContextVariable variable = new AIContextVariable(fieldName, simpleFieldType, "current", metaData, subVars);

            LOGGER.info("[INLINE-EXTRACT] ✓ Built Entity variable '{}' with {} subfields and metadata",
                    fieldName, subVars.size());

            return variable;

        } catch (Exception e) {
            LOGGER.error("[INLINE-EXTRACT] Error building Entity variable '{}': {}", fieldName, e.getMessage(), e);
            // Fallback to simple variable
            return new AIContextVariable(fieldName, simpleFieldType);
        }
    }

    /**
     * Extracts entity metadata (entityTypeDomain) from Entity infoItem.
     * The metadata is needed for proper entity variable structure in context.
     *
     * @param infoItem The Entity infoItem
     * @return Map containing entityTypeDomain structure, or empty map if not found
     */
    @SuppressWarnings("unchecked")
    private static Map<String, Object> extractEntityMetaData(Map<String, Object> infoItem) {
        Map<String, Object> metaData = new HashMap<>();

        try {
            // Navigate to field.attributes.entityTypeDomain
            Map<String, Object> field = (Map<String, Object>) infoItem.get("field");
            if (field == null) {
                LOGGER.warn("[INLINE-EXTRACT] Entity infoItem has no 'field' key");
                return metaData;
            }

            Map<String, Object> attributes = (Map<String, Object>) field.get("attributes");
            if (attributes == null) {
                LOGGER.warn("[INLINE-EXTRACT] Entity field has no 'attributes' key");
                return metaData;
            }

            Map<String, Object> entityTypeDomain = (Map<String, Object>) attributes.get("entityTypeDomain");
            if (entityTypeDomain == null) {
                LOGGER.warn("[INLINE-EXTRACT] Entity attributes have no 'entityTypeDomain' key");
                return metaData;
            }

            // Build metaData structure matching the expected format
            metaData.put("entityTypeDomain", entityTypeDomain);

            LOGGER.debug("[INLINE-EXTRACT] Extracted entityTypeDomain: entityId={}, entityName={}",
                    entityTypeDomain.get("entityId"), entityTypeDomain.get("entityName"));

            return metaData;

        } catch (Exception e) {
            LOGGER.error("[INLINE-EXTRACT] Error extracting entity metadata: {}", e.getMessage(), e);
            return metaData;
        }
    }

    /**
     * Extracts simple field type name from fully qualified class name.
     * Handles both simple names (e.g., "Text") and fully qualified names (e.g., "com.krista.fields.Text").
     *
     * @param fieldType The field type (may be simple or fully qualified)
     * @return Simple field type name
     */
    private static String extractSimpleFieldType(String fieldType) {
        if (fieldType == null) {
            return null;
        }

        // If it's a fully qualified class name (contains dots), extract the simple name
        if (fieldType.contains(".")) {
            int lastDotIndex = fieldType.lastIndexOf('.');
            return fieldType.substring(lastDotIndex + 1);
        }

        // Already a simple name
        return fieldType;
    }

    /**
     * Result class for detection operation.
     */
    public static class DetectionResult {
        public final boolean needsInlineManageInfo;
        public final String manageInfoQuery;
        public final String mainStepQuery;
        public final String reason;

        public DetectionResult(boolean needsInlineManageInfo, String manageInfoQuery,
                               String mainStepQuery, String reason) {
            this.needsInlineManageInfo = needsInlineManageInfo;
            this.manageInfoQuery = manageInfoQuery;
            this.mainStepQuery = mainStepQuery;
            this.reason = reason;
        }
    }
}

