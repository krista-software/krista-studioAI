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

package app.krista.extensions.ai.studio_ai.step_title.steps;

import app.krista.extensions.ai.studio_ai.constants.Constants;
import app.krista.extensions.ai.studio_ai.dto.ConversationDefinition;
import app.krista.extensions.ai.studio_ai.dto.ConversationStep;
import app.krista.extensions.ai.studio_ai.service.LLMService;
import app.krista.extensions.ai.studio_ai.utils.InfoItemProcessor;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;

/**
 * Generates titles for Ask Krista AI steps.
 * Handles both traditional ML models (PICK_ONE, NUMBER, ANOMALY) and SOLVE_A_PROBLEM type with AI_Assist.
 */
public class AskKristaAiTitleGenerator extends BaseStepTitleGenerator {

    private static final Logger LOGGER = LoggerFactory.getLogger(AskKristaAiTitleGenerator.class);
    private static final String SOLVE_A_PROBLEM = "SOLVE_A_PROBLEM";

    public AskKristaAiTitleGenerator(ConversationStep conversationStep, ConversationDefinition conversationDefinition, Map<String, Object> options, LLMService llmService) {
        super(conversationStep, conversationDefinition, options, llmService);
    }

    @Override
    public String generateStepTitle() {
        return getResponseFromLLM();
    }

    @SuppressWarnings("unchecked")
    @Override
    public String extractAttributes() {
        StringBuilder extractedAttributes = new StringBuilder();
        String predictionType = (String) getAttributeValue("predictionType");

        if (SOLVE_A_PROBLEM.equals(predictionType)) {
            extractedAttributes.append(getPromptForSolveAProblem());
            extractedAttributes.append(extractAIAssistAttributes());
        } else {
            extractedAttributes.append(getPromptForTraditionalModel());
            extractedAttributes.append(extractTraditionalModelAttributes());
        }

        return extractedAttributes.toString();
    }

    /**
     * Get prompt for traditional ML models (PICK_ONE, NUMBER, ANOMALY)
     */
    private String getPromptForTraditionalModel() {
        return """
                Do not include any descriptive prefixes like 'Step Title', 'model', 'generate,' etc., in the title.\s
                Prediction Name: the variable name of the predicted output from the model.
                Prediction Type: the type of model. If the Prediction Type is "PICK_ONE", it indicates a classification model; if it's "NUMBER", it indicates a regression model; if it's "ANOMALY", it indicates a model for detecting anomalous values in datasets.
                Here is the JSON data:
                """;
    }

    /**
     * Get prompt for SOLVE_A_PROBLEM type with AI_Assist
     */
    private String getPromptForSolveAProblem() {
        return """
                Do not include any descriptive prefixes like 'Step Title', 'model', 'generate,' etc., in the title.\s
                This is a SOLVE_A_PROBLEM type AI step that uses AI to solve problems based on a problem statement and input variables.
                Problem Statement: the query or problem that the AI will solve.
                Input Variables: the context variables available to the AI for solving the problem.
                Prediction Fields: the output fields that the AI will generate.
                Here is the JSON data:
                """;
    }

    /**
     * Extract attributes for traditional ML models
     */
    private String extractTraditionalModelAttributes() {
        JsonObject attributesJson = new JsonObject();
        attributesJson.addProperty("Prediction Name", (String) getAttributeValue("predictionName"));
        attributesJson.addProperty("Prediction Type", (String) getAttributeValue("predictionType"));
        return attributesJson.toString();
    }

    /**
     * Extract attributes for SOLVE_A_PROBLEM type with AI_Assist
     */
    @SuppressWarnings("unchecked")
    private String extractAIAssistAttributes() {
        JsonObject attributesJson = getTitleAndDescriptionAppendedPrompt();

        Map<String, Object> aiAssist = getAttributeValue(Constants.AI_ASSIST_FIELD);
        if (aiAssist == null) {
            LOGGER.warn("aiAssist attribute is null for SOLVE_A_PROBLEM prediction type");
            return attributesJson.toString();
        }

        // Extract problem statement
        try {
            extractProblemStatement(aiAssist, attributesJson);
        } catch (Exception e) {
            LOGGER.warn("Failed to extract problem statement for title generation: {}", e.getMessage(), e);
        }

        // Extract input variables
        try {
            extractInputVariables(aiAssist, attributesJson);
        } catch (Exception e) {
            LOGGER.warn("Failed to extract input variables for title generation: {}", e.getMessage(), e);
        }

        // Extract prediction fields
        try {
            extractPredictionFields(aiAssist, attributesJson);
        } catch (Exception e) {
            LOGGER.warn("Failed to extract prediction fields for title generation: {}", e.getMessage(), e);
        }

        return attributesJson.toString();
    }

    /**
     * Extract problem statement from aiAssist
     */
    @SuppressWarnings("unchecked")
    private void extractProblemStatement(Map<String, Object> aiAssist, JsonObject attributesJson) {
        Map<String, Object> problemStatement = (Map<String, Object>) aiAssist.get("problemStatement");
        if (problemStatement != null) {
            String message = (String) problemStatement.get("message");
            if (message != null) {
                attributesJson.addProperty("Problem Statement", extractTextFromMessageTemplate(message));
            }
        }
    }

    /**
     * Extract input variables from aiAssist
     */
    @SuppressWarnings("unchecked")
    private void extractInputVariables(Map<String, Object> aiAssist, JsonObject attributesJson) {
        List<Map<String, Object>> inputVariablesTypeMap =
                (List<Map<String, Object>>) aiAssist.get("inputVariablesTypeMap");
        if (inputVariablesTypeMap != null && !inputVariablesTypeMap.isEmpty()) {
            JsonArray inputVars = new JsonArray();
            for (Map<String, Object> inputVar : inputVariablesTypeMap) {
                try {
                    JsonObject varObj = new JsonObject();
                    varObj.addProperty("name", (String) inputVar.get("name"));
                    varObj.addProperty("fieldType", (String) inputVar.get("fieldType"));
                    varObj.addProperty("scope", (String) inputVar.get("scope"));
                    inputVars.add(varObj);
                } catch (Exception e) {
                    LOGGER.warn("Failed to process individual input variable: {}", e.getMessage(), e);
                }
            }
            if (inputVars.size() > 0) {
                attributesJson.add("Input Variables", inputVars);
            }
        }
    }

    /**
     * Extract prediction fields from aiAssist
     */
    @SuppressWarnings("unchecked")
    private void extractPredictionFields(Map<String, Object> aiAssist, JsonObject attributesJson) {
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
                attributesJson.add("Prediction Fields", predictionFields);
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
