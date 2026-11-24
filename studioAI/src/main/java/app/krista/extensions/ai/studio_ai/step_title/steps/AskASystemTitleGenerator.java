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
import app.krista.extensions.ai.studio_ai.step_title.InlineManageInfoDetector;
import com.google.gson.JsonObject;

import java.util.List;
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
                                    Map<String, Object> options, LLMService llmService, String pathFilter) {
        super(conversationStep, conversationDefinition, options, llmService, pathFilter);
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
        String invokerId = getStringAttribute(Constants.EXTENSION_INVOKER);
        if (invokerId == null || !options.containsKey("invoker")) return;

        Map<String, Object> invoker = (Map<String, Object>) options.get("invoker");
        if (invoker == null) return;

        invoker.forEach((key, value) -> {
            if (invokerId.equals(extractStringFromObject(value))) {
                attributesJson.addProperty("invokerName", key + "(this value is invoker name of the extension)");
            }
        });
    }

    /**
     * Extracts attributes specific to entity requests and adds them to the JSON object.
     *
     * @param attributesJson The JSON object to which the entity request attributes will be added.
     */
    private void extractedForEntityRequestType(JsonObject attributesJson) {
        Map<String, Object> entityRequest = getAttributeValue(Constants.ENTITY_REQUEST);
        if (entityRequest == null) return;

        Object operationType = entityRequest.get("operationType");
        if (operationType != null) {
            attributesJson.addProperty("operation", String.valueOf(operationType) +
                    " (if value is Query, then it is a search operation on entity, if value is Add, then it is a create operation on entity)");
        }

        Map<String, Object> field = (Map<String, Object>) entityRequest.get("field");
        if (field == null) return;
        Map<String, Object> fieldAttributes = (Map<String, Object>) field.get("attributes");
        if (fieldAttributes == null) return;
        Map<String, Object> entityTypeDomain = (Map<String, Object>) fieldAttributes.get("entityTypeDomain");
        if (entityTypeDomain == null) return;

        Object entityName = entityTypeDomain.get(Constants.ENTITY_NAME);
        if (entityName != null) {
            attributesJson.addProperty(Constants.ENTITY_NAME, String.valueOf(entityName));
        }
    }

    /**
     * Extracts attributes specific to requests and adds them to the JSON object.
     *
     * @param attributesJson The JSON object to which the request attributes will be added.
     */
    private void extractedForRequestType(JsonObject attributesJson) {
        Map<String, Object> request = getAttributeValue(Constants.REQUEST);
        if (request == null) return;

        Object name = request.get("name");
        Object description = request.get("description");
        if (name != null) attributesJson.addProperty("requestName", String.valueOf(name));
        if (description != null) attributesJson.addProperty("requestDescription", String.valueOf(description));
    }

    @Override
    public String generateStepDescription() {
        return getResponseFromLLMForDescription();
    }

    /**
     * Extracts structured description information for Ask A System step.
     * Includes extension name, catalog request/entity details, and inline manage info.
     *
     * @return Structured data string for LLM prompt
     */
    @Override
    protected String extractDescriptionInformation() {
        StringBuilder info = new StringBuilder();
        info.append("Step Type: Ask A System\n");

        String title = getTitle();
        if (!title.isEmpty()) {
            info.append("Title: ").append(title).append("\n");
        }

        // Extract extension/invoker name
        String invokerName = extractInvokerNameForDescription();
        if (!invokerName.isEmpty()) {
            info.append("Extension: ").append(invokerName).append("\n");
        }

        // Extract catalog request details
        if (hasAttribute(Constants.REQUEST)) {
            Map<String, Object> request = getAttributeValue(Constants.REQUEST);
            String requestName = getStringFromMap(request, "name");
            String requestDesc = getStringFromMap(request, "description");

            if (requestName != null && !requestName.isEmpty()) {
                info.append("Catalog Request: ").append(requestName).append("\n");
            }
            if (requestDesc != null && !requestDesc.isEmpty()) {
                info.append("Purpose: ").append(requestDesc).append("\n");
            }
        }

        // Extract entity request details
        if (hasAttribute(Constants.ENTITY_REQUEST)) {
            Map<String, Object> entityRequest = getAttributeValue(Constants.ENTITY_REQUEST);
            String operationType = getStringFromMap(entityRequest, "operationType");

            Map<String, Object> field = (Map<String, Object>) entityRequest.get("field");
            if (field != null) {
                Map<String, Object> fieldAttributes = (Map<String, Object>) field.get("attributes");
                if (fieldAttributes != null) {
                    Map<String, Object> entityTypeDomain = (Map<String, Object>) fieldAttributes.get("entityTypeDomain");
                    if (entityTypeDomain != null) {
                        String entityName = getStringFromMap(entityTypeDomain, Constants.ENTITY_NAME);
                        if (entityName != null && !entityName.isEmpty()) {
                            info.append("Entity: ").append(entityName).append("\n");
                        }
                    }
                }
            }

            if (operationType != null && !operationType.isEmpty()) {
                String operation = operationType.equals("Query") ? "Search" :
                                 operationType.equals("Add") ? "Create" : operationType;
                info.append("Operation: ").append(operation).append("\n");
            }
        }

        // Extract inline manage info operations
        List<String> inlineOps = InlineManageInfoDetector.detectInlineManageInfo(conversationStep);
        if (!inlineOps.isEmpty()) {
            info.append("Also performs: ").append(String.join(", ", inlineOps)).append("\n");
        }

        return info.toString();
    }

    /**
     * Extracts invoker/extension name for description.
     *
     * @return Invoker name or empty string
     */
    private String extractInvokerNameForDescription() {
        if (!hasAttribute(Constants.EXTENSION_INVOKER)) {
            return "";
        }

        String invokerId = getStringAttribute(Constants.EXTENSION_INVOKER);
        if (options.containsKey("invoker")) {
            Map<String, Object> invoker = (Map<String, Object>) options.get("invoker");
            for (Map.Entry<String, Object> entry : invoker.entrySet()) {
                if (invokerId.equals(extractStringFromObject(entry.getValue()))) {
                    return entry.getKey();
                }
            }
        }
        return "";
    }

}