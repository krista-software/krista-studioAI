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
                                          Map<String, Object> options, LLMService llmService, String pathFilter) {
        super(conversationStep, conversationDefinition, options, llmService, pathFilter);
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
    @SuppressWarnings("unchecked")
    private void addGenericEntitiesMapping(JsonObject attributesJson) {
        Map<String, List<Map<String, Object>>> genericEntitiesMapping = getAttributeValue(Constants.GENERIC_ENTITIES_MAPPING);
        if (genericEntitiesMapping == null || genericEntitiesMapping.isEmpty()) return;

        String responseOutput = genericEntitiesMapping.keySet().stream().findFirst().orElse(null);
        if (responseOutput == null) return;

        attributesJson.addProperty(Constants.RESPONSE_OUTPUT, responseOutput + "(This value received from the system)");
        List<Map<String, Object>> mappings = genericEntitiesMapping.get(responseOutput);
        if (mappings == null) return;

        List<Map<String, String>> genericEntityValueMapList = new ArrayList<>();
        for (Map<String, Object> genericEntityValueMap : mappings) {
            Object nameObj = genericEntityValueMap.get("name");
            Object descObj = genericEntityValueMap.get("description");
            genericEntityValueMapList.add(Map.of(
                    "Name", nameObj != null ? String.valueOf(nameObj) : "",
                    "Description", descObj != null ? String.valueOf(descObj) : ""
            ));
        }
        attributesJson.addProperty(Constants.GENERIC_ENTITIES_MAPPING, genericEntityValueMapList.toString());
    }

    /**
     * Adds the response output mapping to the given JSON object.
     *
     * @param attributesJson The JSON object to which the response output mapping will be added.
     */
    @SuppressWarnings("unchecked")
    private void addResponseOutputMapping(JsonObject attributesJson) {
        Map<String, Object> responseOutputMapping = getAttributeValue(Constants.RESPONSE_OUTPUT_MAPPING);
        if (responseOutputMapping == null) return;

        for (Map.Entry<String, Object> entry : responseOutputMapping.entrySet()) {
            String key = entry.getKey();
            String value = extractStringFromObject(entry.getValue());
            attributesJson.addProperty(removePrefix(key), removePrefix(value));
        }
    }

    @Override
    public String generateStepDescription() {
        return getResponseFromLLMForDescription();
    }

    /**
     * Extracts structured description information for Response Received step.
     * Includes mapping information (generic entities or response output mapping).
     *
     * @return Structured data string for LLM prompt
     */
    @SuppressWarnings("unchecked")
    @Override
    protected String extractDescriptionInformation() {
        StringBuilder info = new StringBuilder();
        info.append("Step Type: Response Received\n");

        String title = getTitle();
        if (!title.isEmpty()) {
            info.append("Title: ").append(title).append("\n");
        }

        // Extract mapping information
        if (hasAttribute(Constants.GENERIC_ENTITIES_MAPPING)) {
            extractGenericEntitiesMappingDetails(info);
        } else if (hasAttribute(Constants.RESPONSE_OUTPUT_MAPPING)) {
            extractResponseOutputMappingDetails(info);
        }

        return info.toString();
    }

    /**
     * Extracts details for generic entities mapping.
     *
     * @param info StringBuilder to append details to
     */
    @SuppressWarnings("unchecked")
    private void extractGenericEntitiesMappingDetails(StringBuilder info) {
        Map<String, List<Map<String, Object>>> genericEntitiesMapping =
                getAttributeValue(Constants.GENERIC_ENTITIES_MAPPING);
        if (genericEntitiesMapping == null || genericEntitiesMapping.isEmpty()) return;
        String responseOutput = genericEntitiesMapping.keySet().stream().findFirst().orElse(null);

        if (responseOutput != null) {
            info.append("Response Output: ").append(responseOutput).append("\n");

            List<Map<String, Object>> mappings = genericEntitiesMapping.get(responseOutput);
            if (mappings != null && !mappings.isEmpty()) {
                List<String> entityNames = new ArrayList<>();
                for (Map<String, Object> mapping : mappings) {
                    String name = getStringFromMap(mapping, "name");
                    if (name != null) {
                        entityNames.add(name);
                    }
                }
                if (!entityNames.isEmpty()) {
                    info.append("Maps to entities: ").append(String.join(", ", entityNames)).append("\n");
                }
            }
        }
    }

    /**
     * Extracts details for response output mapping.
     *
     * @param info StringBuilder to append details to
     */
    @SuppressWarnings("unchecked")
    private void extractResponseOutputMappingDetails(StringBuilder info) {
        Map<String, Object> responseOutputMapping = getAttributeValue(Constants.RESPONSE_OUTPUT_MAPPING);
        if (responseOutputMapping != null && !responseOutputMapping.isEmpty()) {
            List<String> mappings = new ArrayList<>();
            for (Map.Entry<String, Object> entry : responseOutputMapping.entrySet()) {
                String from = removePrefix(entry.getKey());
                String to = removePrefix(extractStringFromObject(entry.getValue()));
                mappings.add(from + " → " + to);
            }
            if (!mappings.isEmpty()) {
                info.append("Mappings: ").append(String.join(", ", mappings)).append("\n");
            }
        }
    }
}