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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class ResponseReceivedTitleGenerator extends BaseStepTitleGenerator {

    public ResponseReceivedTitleGenerator(ConversationStep conversationStep, ConversationDefinition conversationDefinition,
                                          Map<String, Object> options, LLMService llmService) {
        super(conversationStep, conversationDefinition, options, llmService);
    }

    @Override
    public String generateStepTitle() {
        return getResponseFromLLM();
    }

    @Override
    public String extractAttributes() {
        JsonObject attributesJson = getTitleAndDescriptionAppendedPrompt();
        attributesJson.remove("description");

        if (hasAttribute(Constants.GENERIC_ENTITIES_MAPPING)) {
            addGenericEntitiesMapping(attributesJson);
        } else if (hasAttribute(Constants.RESPONSE_OUTPUT_MAPPING)) {
            addResponseOutputMapping(attributesJson);
        }

        return attributesJson.toString();
    }

    /**
     * Adds the generic entities mapping to the given JSON object.
     *
     * @param attributesJson The JSON object to which the generic entities mapping will be added.
     */
    private void addGenericEntitiesMapping(JsonObject attributesJson) {
        Map<String, List<Map<String, Object>>> genericEntitiesMapping = getAttributeValue(Constants.GENERIC_ENTITIES_MAPPING);
        String responseOutput = genericEntitiesMapping.keySet().stream().findFirst().orElse(null);
        if (responseOutput == null) return;

        attributesJson.addProperty(Constants.RESPONSE_OUTPUT, responseOutput + "(This value received from the system)");
        List<Map<String, String>> genericEntityValueMapList = new ArrayList<>();
        for (Map<String, Object> genericEntityValueMap : genericEntitiesMapping.get(responseOutput)) {
            genericEntityValueMapList.add(Map.of(
                    "Name", genericEntityValueMap.get("name").toString(),
                    "Description", genericEntityValueMap.get("description").toString()
            ));
        }
        attributesJson.addProperty(Constants.GENERIC_ENTITIES_MAPPING, genericEntityValueMapList.toString());
    }

    /**
     * Adds the response output mapping to the given JSON object.
     *
     * @param attributesJson The JSON object to which the response output mapping will be added.
     */
    private void addResponseOutputMapping(JsonObject attributesJson) {
        Map<String, String> responseOutputMapping = getAttributeValue(Constants.RESPONSE_OUTPUT_MAPPING);
        for (Map.Entry<String, String> entry : responseOutputMapping.entrySet()) {
            String key = entry.getKey();
            String value = entry.getValue();
            attributesJson.addProperty(removePrefix(key), removePrefix(value));
        }
    }
}