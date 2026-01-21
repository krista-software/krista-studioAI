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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;

/**
 * Integration layer for ManageInfo step.
 * ALWAYS uses three-prompt architecture (Router + Field Operations + AI Assist).
 */
public class ManageInfoIntegration {

    private static final Logger LOGGER = LoggerFactory.getLogger(ManageInfoIntegration.class);

    /**
     * Get InfoItems for ManageInfo step using three-prompt architecture.
     *
     * Flow:
     * 1. Router response is already obtained from StepJSONService
     * 2. Parse Router decision
     * 3. Call Field Operations if FIELD_CONTEXT
     * 4. Call AI Assist if AI_ASSIST
     * 5. Combine and return InfoItems
     *
     * @param contextVariables Available context variables
     * @param query User query
     * @param llmService LLM service
     * @param routerResponse Router LLM response (already obtained)
     * @param identifiedEntities List of identified entities (from entity detection/identification)
     * @param optionsSettings Options settings containing entity metadata
     * @return List of InfoItems
     */
    public static List<Map<String, Object>> getInfoItems(
            List<AIContextVariable> contextVariables,
            String query,
            LLMService llmService,
            String routerResponse,
            List<Map<String, String>> identifiedEntities,
            Map<String, Object> optionsSettings) {

        LOGGER.info("Using three-prompt architecture for ManageInfo with Router response");
        return ManageInfoOrchestrator.execute(
            contextVariables, query, llmService, routerResponse, identifiedEntities, optionsSettings);
    }
}

