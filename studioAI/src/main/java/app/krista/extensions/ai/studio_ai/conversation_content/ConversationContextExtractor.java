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

package app.krista.extensions.ai.studio_ai.conversation_content;

import app.krista.extensions.ai.studio_ai.constants.StepType;
import app.krista.extensions.ai.studio_ai.dto.KristaConversationStep;
import com.google.gson.Gson;

import java.util.*;

/**
 * Responsible for extracting context information from conversation steps
 */
public class ConversationContextExtractor {
    private final StepExtractorFactory extractorFactory;

    public ConversationContextExtractor(Gson gson, Map<String, Object> options) {
        this.extractorFactory = new StepExtractorFactory(gson, options);
    }

    /**
     * Extract context information from a list of steps
     * @param steps List of conversation steps
     * @return Map containing context information
     */
    public Map<String, Object> extractContext(List<KristaConversationStep> steps) {
        Map<String, Object> stepsContext = new LinkedHashMap<>();
        Map<String, KristaConversationStep> stepMap = new HashMap<>();

        // Build step map
        for (KristaConversationStep step : steps) {
            stepMap.put(step.getId().id(), step);
        }

        String firstStepId = findFirstStepId(stepMap);
        if (firstStepId == null) {
            throw new IllegalStateException("No valid starting step found in the conversation.");
        }

        // Traverse steps in order using nextId
        processStepsInOrder(stepMap, firstStepId, stepsContext);

        return stepsContext;
    }

    /**
     * Find the ID of the first step in the conversation
     * @param stepMap Map of step IDs to steps
     * @return ID of the first step
     */
    private String findFirstStepId(Map<String, KristaConversationStep> stepMap) {
        return stepMap.entrySet().stream()
                .filter(entry -> {
                    String stepTypeId = entry.getValue().getType().id();
                    return stepTypeId.equals(StepType.PERSON_MAKES_A_REQUEST.toString()) ||
                            stepTypeId.equals(StepType.SYSTEM_TRIGGER.toString());
                })
                .map(Map.Entry::getKey)
                .findFirst()
                .orElse(null);
    }

    /**
     * Process steps in sequence, extracting information from each
     * @param stepMap Map of step IDs to steps
     * @param startStepId ID of the first step
     * @param stepsContext Context map to populate
     */
    private void processStepsInOrder(Map<String, KristaConversationStep> stepMap,
                                     String startStepId,
                                     Map<String, Object> stepsContext) {
        String currentStepId = startStepId;
        while (currentStepId != null) {
            KristaConversationStep step = stepMap.get(currentStepId);
            if (step != null) {
                extractStepInformation(step, stepsContext);
                currentStepId = step.getNextStepId() != null ? step.getNextStepId().id() : null;
            } else {
                break; // End when no more steps
            }
        }
    }

    /**
     * Extract information from a specific step using appropriate extractor
     * @param step The step to extract information from
     * @param stepsContext Context map to populate
     */
    private void extractStepInformation(KristaConversationStep step, Map<String, Object> stepsContext) {
        String stepTypeId = step.getType().id();
        StepInformationExtractor extractor = extractorFactory.getExtractorForStepType(stepTypeId);

        if (extractor != null) {
            extractor.extractInformation(step, stepsContext);
        }
    }
}