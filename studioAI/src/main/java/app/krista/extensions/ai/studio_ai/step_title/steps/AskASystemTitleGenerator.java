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
import com.google.gson.JsonObject;

import java.util.Map;

/**
 * The `AskASystemTitleGenerator` class is responsible for generating step titles
 * by interacting with a language model. It extends the `BaseStepTitleGenerator` class.
 */
@SuppressWarnings("unchecked")
public class AskASystemTitleGenerator extends BaseStepTitleGenerator {

    /**
     * Constructs an `AskASystemTitleGenerator` instance.
     *
     * @param conversationStep       The conversation step.
     * @param conversationDefinition The conversation definition.
     * @param options                Additional options for the title generator.
     * @param llmService             The service used for interacting with the language model (LLM).
     */
    public AskASystemTitleGenerator(ConversationStep conversationStep, ConversationDefinition conversationDefinition,
                                    Map<String, Object> options, LLMService llmService) {
        super(conversationStep, conversationDefinition, options, llmService);
    }

    /**
     * Generates a step title by interacting with the language model.
     *
     * @return The generated step title.
     */
    @Override
    public String generateStepTitle() {
        return getResponseFromLLM();
    }

    /**
     * Extracts attributes from the conversation step and constructs a JSON object.
     *
     * @return A JSON string containing the extracted attributes.
     */
    @SuppressWarnings("unchecked")
    @Override
    public String extractAttributes() {
        JsonObject attributesJson = getTitleAndDescriptionAppendedPrompt();
        attributesJson.remove("description");
        if (hasAttribute(Constants.REQUEST)) {
            extractedForRequestType(attributesJson);
        }
        if (hasAttribute(Constants.ENTITY_REQUEST)) {
            extractedForEntityRequestType(attributesJson);
        }
        if (hasAttribute(Constants.EXTENSION_INVOKER)) {
            extractInvokerName(attributesJson);
        }
        return "If invoker name exist, generated title must contain invoker name.\n" + attributesJson;
    }

    /**
     * Extracts the invoker name from the options and adds it to the JSON object.
     *
     * @param attributesJson The JSON object to which the invoker name will be added.
     */
    private void extractInvokerName(JsonObject attributesJson) {
        String invokerId = getAttributeValue(Constants.EXTENSION_INVOKER);
        if (options.containsKey("invoker")) {
            Map<String, String> invoker = (Map<String, String>) options.get("invoker");
            invoker.forEach((key, value) -> {
                if (value.equals(invokerId)) {
                    attributesJson.addProperty("invokerName", key + "(this value is invoker name of the extension)");
                }
            });
        }
    }

    /**
     * Extracts attributes specific to entity requests and adds them to the JSON object.
     *
     * @param attributesJson The JSON object to which the entity request attributes will be added.
     */
    private void extractedForEntityRequestType(JsonObject attributesJson) {
        Map<String, Object> entityRequest = getAttributeValue(Constants.ENTITY_REQUEST);
        attributesJson.addProperty("operation", entityRequest.get("operationType").toString() +
                " (if value is Query, then it is a search operation on entity, if value is Add, then it is a create operation on entity)");

        Map<String, Object> field = (Map<String, Object>) entityRequest.get("field");
        Map<String, Object> fieldAttributes = (Map<String, Object>) field.get("attributes");
        Map<String, Object> entityTypeDomain = (Map<String, Object>) fieldAttributes.get("entityTypeDomain");

        attributesJson.addProperty(Constants.ENTITY_NAME, entityTypeDomain.get(Constants.ENTITY_NAME).toString());
    }

    /**
     * Extracts attributes specific to requests and adds them to the JSON object.
     *
     * @param attributesJson The JSON object to which the request attributes will be added.
     */
    private void extractedForRequestType(JsonObject attributesJson) {
        Map<String, Object> request = getAttributeValue(Constants.REQUEST);
        attributesJson.addProperty("requestName", request.get("name").toString());
        attributesJson.addProperty("requestDescription", request.get("description").toString());
    }

}