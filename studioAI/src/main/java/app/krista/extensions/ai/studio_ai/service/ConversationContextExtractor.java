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

import app.krista.extensions.ai.studio_ai.dto.ConversationDefinition;
import app.krista.extensions.ai.studio_ai.dto.KristaConversationStep;
import app.krista.extensions.ai.studio_ai.dto.KristaId;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ConversationContextExtractor {

    private final ConversationDefinition conversation;

    public ConversationContextExtractor(ConversationDefinition conversation) {
        this.conversation = conversation;
    }

    public Map<String, String> extract(String previousStepID) {
        Map<String, String> extractedValues = new HashMap<>();

        for (KristaConversationStep step : conversation.getSteps()) {
            extractPreProcessingItems(step, extractedValues);
            extractFormFields(step, extractedValues);
            extractInfoItems(step, extractedValues);
            extractRequestOutputParameters(step, extractedValues);
            extractDecisionTableOutputs(step, extractedValues);
            extractPredictionFields(step, extractedValues);
            if (step.getId().id().equals(previousStepID)) {
                break;
            }
        }
        return extractedValues;
    }

    @SuppressWarnings("unchecked")
    private void extractPreProcessingItems(KristaConversationStep step, Map<String, String> extractedValues) {
        List<Map<String, Object>> preProcessingItems = (List<Map<String, Object>>) step.getManageInfoConfig().get("preProcessingItems");
        if (preProcessingItems != null && !preProcessingItems.isEmpty()) {
            extractFromManageInfo(preProcessingItems, extractedValues);
        }
    }

    @SuppressWarnings("unchecked")
    private void extractFormFields(KristaConversationStep step, Map<String, String> extractedValues) {
        Map<String, Object> form = (Map<String, Object>) step.getAttributes().get("form");
        if (form != null) {
            List<Map<String, Object>> pages = (List<Map<String, Object>>) form.get("pages");
            for (Map<String, Object> page : pages) {
                for (Map<String, Object> pageField : (List<Map<String, Object>>) page.get("pageFields")) {
                    Map<String, Object> fieldTypeMap = (Map<String, Object>) ((Map<String, Object>) pageField.get("field")).get("fieldType");
                    extractedValues.put((String) pageField.get("label"), (String) fieldTypeMap.get("logicalName"));
                }
            }
        }
    }

    @SuppressWarnings("unchecked")
    private void extractInfoItems(KristaConversationStep step, Map<String, String> extractedValues) {
        List<Map<String, Object>> infoItems = (List<Map<String, Object>>) step.getAttributes().get("infoItems");
        if (infoItems != null) {
            extractFromManageInfo(infoItems, extractedValues);
        }
    }

    @SuppressWarnings("unchecked")
    private void extractRequestOutputParameters(KristaConversationStep step, Map<String, String> extractedValues) {
        Map<String, Object> request = (Map<String, Object>) step.getAttributes().get("request");
        if (request != null) {
            List<Map<String, Object>> outputParameters = (List<Map<String, Object>>) request.get("outputParameters");
            for (Map<String, Object> outputParameter : outputParameters) {
                String variableName = extractVariableNameFromResponseReceived((String) outputParameter.get("name"),
                        step.getNextStepId());
                extractedValues.put(variableName,
                        (String) ((Map<String, Object>) outputParameter.get("valueType")).get("logicalName"));
            }
        }
    }

    @SuppressWarnings("unchecked")
    private String extractVariableNameFromResponseReceived(String outputParameterName, KristaId nextStepId) {
        try {
            KristaConversationStep nextStep = getStep(nextStepId);
            Map<String, Object> responseReceived = (Map<String, Object>) nextStep.getAttributes().get("responseOutputMapping");
            if (responseReceived != null) {
                List<String> responseVariableName = (List<String>) ((Map<String, Object>) responseReceived.get(outputParameterName)).get("parts");
                if (responseVariableName != null && !responseVariableName.isEmpty()) {
                    return responseVariableName.getLast();
                }
            }
            return String.valueOf(outputParameterName);
        } catch (Exception e) {
            return String.valueOf(outputParameterName);
        }
    }

    private KristaConversationStep getStep(KristaId nextStepId) {
        for (KristaConversationStep step : conversation.getSteps()) {
            if (step.getId().id().equals(nextStepId.id())) {
                return step;
            }
        }
        throw new IllegalArgumentException("Step with ID " + nextStepId + " not found");
    }

    @SuppressWarnings("unchecked")
    private void extractDecisionTableOutputs(KristaConversationStep step, Map<String, String> extractedValues) {
        Map<String, Object> decisionTable = (Map<String, Object>) step.getAttributes().get("decisionTable");
        if (decisionTable != null) {
            List<Map<String, Object>> decisionTableColumns = (List<Map<String, Object>>) decisionTable.get("outputs");
            for (Map<String, Object> decisionTableColumn : decisionTableColumns) {
                extractedValues.put((String) decisionTableColumn.get("name"), (String) ((Map<String, Object>) decisionTableColumn.get("fieldType")).get("logicalName"));
            }
        }
    }

    @SuppressWarnings("unchecked")
    private void extractPredictionFields(KristaConversationStep step, Map<String, String> extractedValues) {
        String predictionName = (String) step.getAttributes().get("predictionName");
        Map<String, Object> predictionField = (Map<String, Object>) step.getAttributes().get("predictionField");
        if (predictionName != null && predictionField != null) {
            extractedValues.put(predictionName, (String) ((Map<String, Object>) predictionField.get("fieldType")).get("logicalName"));
        }
    }

    @SuppressWarnings("unchecked")
    private void extractFromManageInfo(List<Map<String, Object>> infoItems, Map<String, String> extractedValues) {
        for (Map<String, Object> infoItem : infoItems) {
            if ("Add".equals(infoItem.get("operationType"))) {
                Map<String, String> field = (Map<String, String>) infoItem.get("field");
                extractedValues.put(field.get("name"), field.get("fieldType"));
            }
        }
    }
}
