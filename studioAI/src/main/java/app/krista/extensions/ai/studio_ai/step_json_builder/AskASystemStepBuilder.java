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
import app.krista.ksdk.entities.Entities;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.Constants.TITLE;

public class AskASystemStepBuilder implements StepJSONBuilder {

    private final String stepJSON;

    public AskASystemStepBuilder(String stepJSON) {
        this.stepJSON = stepJSON;
    }

    private static final String MATCHED_REQUEST = "matchedRequest";
    private static final String INPUT_PARAMS = "inputParams";
    private static final Logger LOGGER = LoggerFactory.getLogger(AskASystemStepBuilder.class);
    private static final String MATCHED_EXTENSION = "matchedExtension";

    @SuppressWarnings("unchecked")
    @Override
    public String get(Map<String, Object> context, List<AIContextVariable> contextVariables, Map<String, Object> optionsSettings, String query, LLMService llmService, Entities registry) {
        Gson gson = new GsonBuilder()
                .registerTypeAdapter(ConversationStep.class, new ConversationStepDeserializer())
                .create();
        ConversationStep step = gson.fromJson(stepJSON, ConversationStep.class);
        try {
            String requestName = (String) context.get(MATCHED_REQUEST);
            String matchedExtension = (String) context.get(MATCHED_EXTENSION);
            List<Map<String, String>> inputs = (List<Map<String, String>>) context.get(INPUT_PARAMS);
            step.setRequestInputExpressions(contextVariables, inputs);
            Map<String, Object> request = findRequest(requestName, (Map<String, Object>) optionsSettings.get("requests"), matchedExtension);

            if (request != null) {
                step.setRequest((Map<String, Object>) request.get("request"));
                step.setInvokerId((String) request.get("invokerId"));
                LOGGER.info("Set request and invokerId from matched request.");
            } else {
                LOGGER.error("No matching request found for request name: {}", requestName);
            }
            String title = (String) context.get(TITLE);
            step.setNewTitle(title);
        } catch (Exception cause) {
            LOGGER.error("Error processing ConversationStep: {}", cause.getMessage(), cause);
        }
        return gson.toJson(step);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> findRequest(String requestName, Map<String, Object> requests, String matchedExtension) {
        for (Object entry : requests.values()) {
            Map<String, Object> map = (Map<String, Object>) entry;
            if (((Map<?, ?>) entry).get("requestName").equals(requestName) && ((Map<?, ?>) entry).get("extensionName").equals(matchedExtension)) {
                return map;
            }
        }
        LOGGER.error("Request not found with name: {}", requestName);
        return null;
    }

}
