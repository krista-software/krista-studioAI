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

import app.krista.extensions.ai.studio_ai.constants.Constants;
import app.krista.extensions.ai.studio_ai.constants.StepNameAndDescription;
import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import app.krista.extensions.ai.studio_ai.dto.ConversationDefinition;
import app.krista.extensions.ai.studio_ai.dto.ConversationStep;
import app.krista.extensions.ai.studio_ai.prompts.PromptBuilder;
import app.krista.extensions.ai.studio_ai.step_json_builder.StepJSONBuilder;
import app.krista.extensions.ai.studio_ai.step_json_builder.StepJSONBuilderProvider;
import app.krista.extensions.ai.studio_ai.step_title.StepTitleGeneratorFactory;
import app.krista.extensions.ai.studio_ai.step_title.steps.BaseStepTitleGenerator;
import app.krista.extensions.ai.studio_ai.utils.StepUtils;
import app.krista.ksdk.entities.Entities;
import com.fasterxml.jackson.core.type.TypeReference;
import com.google.gson.Gson;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;

/**
 * Service class for generating Step JSON using ChatGPT.
 */
@SuppressWarnings("unchecked")
public class StepJSONService {

    private static final Logger LOGGER = LoggerFactory.getLogger(StepJSONService.class);
    private final Gson gson;
    private final LLMService llmService;
    private final String query;
    private final String conversationDefinition;
    private final String stepJSON;
    private final String stepType;
    private final String options;
    private final String previousStepID;
    private final Entities registry;

    public StepJSONService(Gson gson, LLMService llmService, String query, String conversationDefinition,
                           String stepJSON, String stepType, String options, String previousStepID, Entities registry) {
        this.gson = gson;
        this.llmService = llmService;
        this.query = query;
        this.conversationDefinition = conversationDefinition;
        this.stepJSON = stepJSON;
        this.stepType = stepType;
        this.options = options;
        this.previousStepID = previousStepID;
        this.registry = registry;
    }

    /**
     * Generates Step JSON based on the provided query, conversation definition, step JSON, step type, and options.
     * Extracts context variables, builds appropriate prompts, queries the LLM, and constructs the final step JSON.
     *
     * @return the generated step JSON as a string, or null if generation fails
     * @throws IllegalArgumentException if the step type is invalid
     */
    public String generateStepJSON() {
        // Extract context variables
        ConversationDefinition conversationDef = gson.fromJson(conversationDefinition, ConversationDefinition.class);
        Map<String, Object> optionsSettings = gson.fromJson(options, Map.class);

        List<AIContextVariable> variables;
        Object contextVariable = optionsSettings.get("ContextVariable");
        if (contextVariable != null && !"null".equals(contextVariable.toString().trim())) {
            try {
                variables = Constants.LENIENT_OBJECT_MAPPER.readValue(contextVariable.toString(), new TypeReference<>() {
                });
            } catch (Exception e) {
                LOGGER.error("Error parsing ContextVariable, using extracted context instead: {}", e.getMessage(), e);
                variables = StepUtils.buildContextVariables(new ConversationContextExtractor(conversationDef).extract(previousStepID));
            }
        } else {
            variables = StepUtils.buildContextVariables(new ConversationContextExtractor(conversationDef).extract(previousStepID));
        }

        LOGGER.info("variables: {}", variables);
        // Generate prompt
        PromptBuilder promptBuilder = PromptProviderFactory.get(stepType, variables, optionsSettings, query);
        if (promptBuilder == null) {
            LOGGER.error("Invalid step type: {}", stepType);
            throw new IllegalArgumentException("Invalid step type: " + stepType);
        }
        String prompt = promptBuilder.build();

        // Get LLM response
        String answer = llmService.getAnswerFromLLM(List.of(prompt), query);
        if (answer == null) {
            return null;
        }

        // Build final Step JSON
        StepJSONBuilder stepJSONBuilder = StepJSONBuilderProvider.get(stepType, stepJSON);
        return stepJSONBuilder != null ? stepJSONBuilder.get(gson.fromJson(answer, Map.class), variables, optionsSettings, query, llmService, registry) : null;
    }

    /**
     * Generates or updates the step title using the LLM based on the conversation context.
     * Validates all required inputs before processing.
     *
     * @param conversationStepJson the conversation step JSON to update with a generated title
     * @return the updated conversation step JSON with the new title
     * @throws IllegalArgumentException if any required input is null or empty
     */
    public String handleStepTitle(String conversationStepJson) {
        // Validate input parameters
        validateInput(conversationDefinition, conversationStepJson, options, stepType);

        Map<String, Object> optionsSettings = gson.fromJson(options, Map.class);
        ConversationStep step = gson.fromJson(conversationStepJson, ConversationStep.class);
        ConversationDefinition conversationDef = gson.fromJson(conversationDefinition, ConversationDefinition.class);
        optionsSettings.putAll(StepNameAndDescription.STEP_NAME_AND_DESCRIPTION.get(stepType));
        BaseStepTitleGenerator titleGenerator =
                StepTitleGeneratorFactory.getStepTitleGenerator(step, conversationDef, optionsSettings, llmService);
        step = step.setTitle(titleGenerator.generateStepTitle());
        return gson.toJson(step);
    }

    /**
     * Validates that all required input parameters are non-null and non-empty.
     *
     * @param conversationDefinition the conversation definition JSON
     * @param conversationStepJson   the conversation step JSON
     * @param options                the options JSON
     * @param stepType               the step type identifier
     * @throws IllegalArgumentException if any parameter is null or empty
     */
    private void validateInput(String conversationDefinition, String conversationStepJson,
                               String options, String stepType) {
        if (conversationDefinition == null || conversationDefinition.isEmpty()) {
            throw new IllegalArgumentException("conversationDefinition must not be null or empty");
        }
        if (conversationStepJson == null || conversationStepJson.isEmpty()) {
            throw new IllegalArgumentException("conversationStepJson must not be null or empty");
        }
        if (options == null || options.isEmpty()) {
            throw new IllegalArgumentException("options must not be null or empty");
        }
        if (stepType == null || stepType.isEmpty()) {
            throw new IllegalArgumentException("stepType must not be null or empty");
        }
    }

}

