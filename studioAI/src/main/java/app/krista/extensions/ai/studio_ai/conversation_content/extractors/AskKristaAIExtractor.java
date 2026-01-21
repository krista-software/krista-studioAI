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

package app.krista.extensions.ai.studio_ai.conversation_content.extractors;

import app.krista.extensions.ai.studio_ai.constants.Constants;
import app.krista.extensions.ai.studio_ai.conversation_content.StepInformationExtractor;
import app.krista.extensions.ai.studio_ai.dto.KristaConversationStep;
import app.krista.extensions.ai.studio_ai.utils.InfoItemProcessor;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;

/**
 * Extractor for Ask Krista AI steps.
 * Handles both traditional ML models (PICK_ONE, NUMBER, ANOMALY) and SOLVE_A_PROBLEM type with AI_Assist.
 */
public class AskKristaAIExtractor extends StepInformationExtractor {

    private static final Logger LOGGER = LoggerFactory.getLogger(AskKristaAIExtractor.class);
    private static final String SOLVE_A_PROBLEM = "SOLVE_A_PROBLEM";

    public AskKristaAIExtractor(Gson gson, Map<String, Object> options) {
        super(gson, options);
    }

    @SuppressWarnings("unchecked")
    @Override
    public void extractInformation(KristaConversationStep step, Map<String, Object> stepsContext) {
        JsonObject jsonObject = createBaseStepObject(step);
        String predictionType = getAttributeValue(step, "predictionType");

        jsonObject.addProperty("predictionType", predictionType);
        jsonObject.addProperty("predictionName", (String) getAttributeValue(step, "predictionName"));

        // If prediction type is SOLVE_A_PROBLEM, extract AI_Assist information
        if (SOLVE_A_PROBLEM.equals(predictionType)) {
            extractAIAssistInformation(step, jsonObject);
        }

        stepsContext.put("Ask Krista AI", jsonObject);
    }

    /**
     * Extract AI_Assist information for SOLVE_A_PROBLEM prediction type
     */
    @SuppressWarnings("unchecked")
    private void extractAIAssistInformation(KristaConversationStep step, JsonObject jsonObject) {
        Map<String, Object> aiAssist = getAttributeValue(step, Constants.AI_ASSIST_FIELD);
        if (aiAssist == null) {
            LOGGER.warn("aiAssist attribute is null for SOLVE_A_PROBLEM prediction type");
            return;
        }

        // Extract problem statement
        try {
            extractProblemStatement(aiAssist, jsonObject);
        } catch (Exception e) {
            LOGGER.warn("Failed to extract problem statement for conversation content: {}", e.getMessage(), e);
        }

        // Extract input variables
        try {
            extractInputVariables(aiAssist, jsonObject);
        } catch (Exception e) {
            LOGGER.warn("Failed to extract input variables for conversation content: {}", e.getMessage(), e);
        }

        // Extract prediction fields
        try {
            extractPredictionFields(aiAssist, jsonObject);
        } catch (Exception e) {
            LOGGER.warn("Failed to extract prediction fields for conversation content: {}", e.getMessage(), e);
        }

    }

    /**
     * Extract problem statement from aiAssist
     */
    @SuppressWarnings("unchecked")
    private void extractProblemStatement(Map<String, Object> aiAssist, JsonObject jsonObject) {
        Map<String, Object> problemStatement = (Map<String, Object>) aiAssist.get("problemStatement");
        if (problemStatement != null) {
            String message = (String) problemStatement.get("message");
            if (message != null) {
                jsonObject.addProperty("problemStatement", extractTextFromMessageTemplate(message));
            }
        }
    }

    /**
     * Extract input variables from aiAssist
     */
    @SuppressWarnings("unchecked")
    private void extractInputVariables(Map<String, Object> aiAssist, JsonObject jsonObject) {
        List<Map<String, Object>> inputVariablesTypeMap =
                (List<Map<String, Object>>) aiAssist.get("inputVariablesTypeMap");
        if (inputVariablesTypeMap != null && !inputVariablesTypeMap.isEmpty()) {
            JsonArray inputVars = new JsonArray();
            for (Map<String, Object> inputVar : inputVariablesTypeMap) {
                try {
                    JsonObject varObj = new JsonObject();
                    varObj.addProperty("name", (String) inputVar.get("name"));
                    varObj.addProperty("fieldType", (String) inputVar.get("fieldType"));
                    inputVars.add(varObj);
                } catch (Exception e) {
                    LOGGER.warn("Failed to process individual input variable: {}", e.getMessage(), e);
                }
            }
            if (inputVars.size() > 0) {
                jsonObject.add("inputVariables", inputVars);
            }
        }
    }

    /**
     * Extract prediction fields from aiAssist
     */
    @SuppressWarnings("unchecked")
    private void extractPredictionFields(Map<String, Object> aiAssist, JsonObject jsonObject) {
        List<Map<String, Object>> predictionFieldList =
                (List<Map<String, Object>>) aiAssist.get(Constants.PREDICTION_FIELD_LIST);
        if (predictionFieldList != null && !predictionFieldList.isEmpty()) {
            JsonArray predictionFields = new JsonArray();
            for (Map<String, Object> predictionField : predictionFieldList) {
                try {
                    InfoItemProcessor.processInfoItem(
                            predictionField,
                            processedField -> {
                                JsonObject fieldObj = new JsonObject();
                                fieldObj.addProperty(Constants.OPERATION_TYPE, processedField.getOperationType());
                                fieldObj.addProperty("fieldName", processedField.getFieldName());
                                fieldObj.addProperty("fieldType", processedField.getFieldType());
                                predictionFields.add(fieldObj);
                            }
                    );
                } catch (Exception e) {
                    LOGGER.warn("Failed to process individual prediction field: {}", e.getMessage(), e);
                }
            }
            if (predictionFields.size() > 0) {
                jsonObject.add("predictionFields", predictionFields);
            }
        }
    }


    /**
     * Extract text from message template by removing XML tags
     */
    private String extractTextFromMessageTemplate(String messageTemplate) {
        if (messageTemplate == null) {
            return "";
        }
        // Remove <messageTemplate> tags and extract content
        return messageTemplate
                .replaceAll("<messageTemplate>", "")
                .replaceAll("</messageTemplate>", "")
                .trim();
    }
}