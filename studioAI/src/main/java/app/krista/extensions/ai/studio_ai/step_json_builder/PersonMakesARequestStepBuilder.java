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

package app.krista.extensions.ai.studio_ai.step_json_builder;

import app.krista.extensions.ai.studio_ai.deserializers.ConversationStepDeserializer;
import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import app.krista.extensions.ai.studio_ai.dto.ConversationStep;
import app.krista.extensions.ai.studio_ai.service.LLMService;
import app.krista.extensions.ai.studio_ai.utils.StepUtils;
import app.krista.ksdk.entities.Entities;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.Constants.TITLE;

public class PersonMakesARequestStepBuilder implements StepJSONBuilder {

    private final String stepJSON;
    private static final String MESSAGE_KEY = "message";
    private static final String VARIABLES_KEY = "variables";
    private static final String PATHS = "paths";
    private static final Logger LOGGER = LoggerFactory.getLogger(PersonMakesARequestStepBuilder.class);

    public PersonMakesARequestStepBuilder(String stepJSON) {
        this.stepJSON = stepJSON;
    }

    @SuppressWarnings("unchecked")
    @Override
    public String get(Map<String, Object> context, List<AIContextVariable> contextVariables, Map<String, Object> options, String query, LLMService llmService, Entities registry) {
        Gson gson = new GsonBuilder()
                .registerTypeAdapter(ConversationStep.class, new ConversationStepDeserializer())
                .create();
        ConversationStep step = gson.fromJson(stepJSON, ConversationStep.class);

        try {
            handleMessage(context, step, contextVariables);
            handleVariables(context, step);
            handlePaths(context, step);
            String title = (String) context.get(TITLE);
            step.setNewTitle(title);

            LOGGER.info("Successfully built step: {}", step.getTitle());
            return gson.toJson(step);

        } catch (Exception e) {
            LOGGER.error("Error occurred while building ConversationStep for query: {}. Error: {}", query, e.getMessage(), e);
            return gson.toJson(step); // Return the step in its current state if an error occurs
        }
    }

    private void handleMessage(Map<String, Object> context, ConversationStep step, List<AIContextVariable> contextVariables) {
        String message = (String) context.get(MESSAGE_KEY);
        message = StepUtils.processMessage(message, contextVariables);
        step.setMessage(message);
        LOGGER.info("Message set: {}", message);
    }

    @SuppressWarnings("unchecked")
    private void handleVariables(Map<String, Object> context, ConversationStep step) {
        List<Map<String, String>> variableNames = (List<Map<String, String>>) context.get(VARIABLES_KEY);
        if (variableNames != null) {
            LOGGER.info("Processing variables: {}", variableNames);
            for (Map<String, String> variableName : variableNames) {
                String varName = variableName.get("name");
                String varType = variableName.get("dataType");
                Object options = variableName.get("options");
                Object isRequiredObj = variableName.getOrDefault("isRequired", "true");
                boolean isRequired = Boolean.parseBoolean(isRequiredObj.toString().trim());

                if (varName != null && varType != null) {
                    step.createVariable(varName, varType, options, isRequired);
                    LOGGER.info("Added variable: {} of type: {}", varName, varType);
                } else {
                    LOGGER.warn("Invalid variable found: name or dataType is null.");
                }
            }
        } else {
            LOGGER.warn("No variables found in the context for key: {}", VARIABLES_KEY);
        }
    }

    @SuppressWarnings("unchecked")
    private void handlePaths(Map<String, Object> context, ConversationStep step) {
        List<Object> contextPaths = (List<Object>) context.get(PATHS);
        if (contextPaths != null) {
            List<String> paths = new ArrayList<>();
            for (Object path : contextPaths) {
                paths.add(String.valueOf(path));
            }
            step.setPaths(paths);
            LOGGER.info("Paths set: {}", paths);
        } else {
            LOGGER.warn("No paths found in the context for key: {}", PATHS);
        }
    }
}
