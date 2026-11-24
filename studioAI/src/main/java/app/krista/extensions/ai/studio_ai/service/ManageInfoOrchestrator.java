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
import app.krista.extensions.ai.studio_ai.dto.RouterDecision;
import app.krista.extensions.ai.studio_ai.prompts.ManageInfoAIAssistPrompt;
import app.krista.extensions.ai.studio_ai.prompts.ManageInfoPrompt;
import app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.ManageInfoAIAssistBuilder;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Orchestrator for ManageInfo three-prompt architecture.
 * Coordinates Router → Field Operations / AI Assist prompts.
 * This is a utility class with only static methods.
 */
public final class ManageInfoOrchestrator {

    private static final Logger LOGGER = LoggerFactory.getLogger(ManageInfoOrchestrator.class);
    private static final Gson GSON = new Gson();

    /**
     * Private constructor to prevent instantiation of utility class.
     */
    private ManageInfoOrchestrator() {
        throw new UnsupportedOperationException("Utility class - cannot be instantiated");
    }

    /**
     * Execute the three-prompt architecture for ManageInfo
     *
     * @param contextVariables   Available context variables
     * @param query              User query
     * @param llmService         LLM service for making calls
     * @param routerResponse     Router LLM response (already obtained from StepJSONService)
     * @param identifiedEntities List of identified entities (from entity detection/identification)
     * @param optionsSettings    Options settings containing entity metadata
     * @return List of InfoItems (combined from all prompts)
     */
    public static List<Map<String, Object>> execute(
            List<AIContextVariable> contextVariables,
            String query,
            LLMService llmService,
            String routerResponse,
            List<Map<String, String>> identifiedEntities,
            Map<String, Object> optionsSettings) {

        List<Map<String, Object>> allInfoItems = new ArrayList<>();

        try {
            // Step 1: Parse Router response (already obtained from StepJSONService)
            LOGGER.info("Step 1: Parsing Router response");
            LOGGER.info("Router response: {}", routerResponse);

            RouterDecision routerDecision = GSON.fromJson(routerResponse, RouterDecision.class);
            LOGGER.info("Router decision: {}", routerDecision);

            if (routerDecision == null || routerDecision.getOperations() == null) {
                LOGGER.error("Router returned null decision");
                return allInfoItems;
            }

            // If router returns empty operations (e.g., unsupported delete/share), return empty
            if (routerDecision.getOperations().isEmpty()) {
                LOGGER.info("Router returned empty operations array - returning empty InfoItems (unsupported operation)");
                return allInfoItems; // Return empty list
            }

            // Step 2: Call appropriate prompts based on router decision
            if (routerDecision.hasFieldContextOperation()) {
                LOGGER.info("Step 2a: Calling Field Operations prompt");
                List<Map<String, Object>> fieldInfoItems = callFieldOperations(
                        contextVariables, query, llmService, optionsSettings);
                allInfoItems.addAll(fieldInfoItems);
            }

            if (routerDecision.hasAIAssistOperation()) {
                LOGGER.info("Step 2b: Calling AI Assist prompt");
                List<Map<String, Object>> aiAssistInfoItems = callAIAssist(
                        contextVariables, query, llmService, identifiedEntities, optionsSettings);
                allInfoItems.addAll(aiAssistInfoItems);
            }

            LOGGER.info("Total InfoItems generated: {}", allInfoItems.size());
            return allInfoItems;

        } catch (Exception e) {
            LOGGER.error("Error in ManageInfo orchestration", e);
            return allInfoItems;
        }
    }


    /**
     * Call Field Operations prompt (uses EXISTING manage_info.txt prompt).
     * Note: optionsSettings should already be enriched with hasEntityReference and entityMetadataSummary
     * by the caller (ManageInfoStepBuilder or InlineManageInfoService).
     */
    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> callFieldOperations(
            List<AIContextVariable> contextVariables,
            String query,
            LLMService llmService,
            Map<String, Object> optionsSettings) {

        try {
            // Build field operations prompt using EXISTING ManageInfoPrompt
            // optionsSettings should already contain hasEntityReference and entityMetadataSummary if needed
            LOGGER.info("Field Operations - optionsSettings keys: {}", optionsSettings != null ? optionsSettings.keySet() : "null");
            if (optionsSettings != null) {
                LOGGER.info("Field Operations - hasEntityReference: {}", optionsSettings.get("hasEntityReference"));
                String summary = (String) optionsSettings.get("entityMetadataSummary");
                if (summary != null) {
                    LOGGER.info("Field Operations - entityMetadataSummary length: {} chars", summary.length());
                    LOGGER.info("Field Operations - entityMetadataSummary preview: {}",
                            summary.length() > 200 ? summary.substring(0, 200) + "..." : summary);
                } else {
                    LOGGER.warn("Field Operations - entityMetadataSummary is NULL!");
                }
            }


            // Log entity metadata summary if present
            if (optionsSettings != null) {
                Object hasEntityRef = optionsSettings.get("hasEntityReference");
                Object entityMetadata = optionsSettings.get("entityMetadataSummary");
                LOGGER.info("[FIELD-OPS] hasEntityReference: {}", hasEntityRef);
                if (entityMetadata != null) {
                    LOGGER.info("[FIELD-OPS] Entity metadata summary present in optionsSettings:\n{}", entityMetadata);
                } else {
                    LOGGER.warn("[FIELD-OPS] Entity metadata summary is NULL in optionsSettings - LLM won't see entity structure!");
                }
            }

            String fieldOpsPrompt = ManageInfoPrompt.get(contextVariables, optionsSettings, query);
            LOGGER.debug("Field Operations prompt (existing manage_info.txt): {}", fieldOpsPrompt);

            // Call LLM
            String llmResponse = llmService.getAnswerFromLLM(List.of(fieldOpsPrompt), query);
            LOGGER.info("Field Operations LLM response received");

            // Parse response
            Type responseType = new TypeToken<Map<String, Object>>() {
            }.getType();
            Map<String, Object> response = GSON.fromJson(llmResponse, responseType);

            // Extract infoItems
            Object infoItemsObj = response.get("infoItems");
            if (infoItemsObj instanceof List) {
                return (List<Map<String, Object>>) infoItemsObj;
            }

            LOGGER.warn("Field Operations response does not contain infoItems list");
            return new ArrayList<>();

        } catch (Exception e) {
            LOGGER.error("Error calling field operations", e);
            return new ArrayList<>();
        }
    }

    /**
     * Call AI Assist prompt and build complete InfoItems
     */
    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> callAIAssist(
            List<AIContextVariable> contextVariables,
            String query,
            LLMService llmService,
            List<Map<String, String>> identifiedEntities,
            Map<String, Object> optionsSettings) {

        try {
            // Build AI Assist prompt with entity metadata (if available)
            String aiAssistPrompt = ManageInfoAIAssistPrompt.get(contextVariables, query, optionsSettings);
            LOGGER.debug("AI Assist prompt: {}", aiAssistPrompt);

            // Call LLM
            String llmResponse = llmService.getAnswerFromLLM(List.of(aiAssistPrompt), query);
            LOGGER.info("AI Assist LLM response received");

            // Parse response
            Type responseType = new TypeToken<Map<String, Object>>() {
            }.getType();
            Map<String, Object> response = GSON.fromJson(llmResponse, responseType);

            // Extract infoItems
            Object infoItemsObj = response.get("infoItems");
            if (!(infoItemsObj instanceof List)) {
                LOGGER.warn("AI Assist response does not contain infoItems list");
                return new ArrayList<>();
            }

            List<Map<String, Object>> llmInfoItems = (List<Map<String, Object>>) infoItemsObj;
            List<Map<String, Object>> builtInfoItems = new ArrayList<>();

            // Build complete InfoItems using AI Assist Builder
            for (Map<String, Object> llmInfoItem : llmInfoItems) {
                Map<String, Object> builtInfoItem = ManageInfoAIAssistBuilder.buildInfoItem(
                        llmInfoItem, contextVariables, identifiedEntities, optionsSettings);
                builtInfoItems.add(builtInfoItem);
            }

            return builtInfoItems;

        } catch (Exception e) {
            LOGGER.error("Error calling AI Assist", e);
            return new ArrayList<>();
        }
    }
}

