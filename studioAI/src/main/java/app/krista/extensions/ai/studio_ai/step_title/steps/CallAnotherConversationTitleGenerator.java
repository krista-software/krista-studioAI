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

public class CallAnotherConversationTitleGenerator extends BaseStepTitleGenerator {

    public CallAnotherConversationTitleGenerator(ConversationStep conversationStep,
                                                 ConversationDefinition conversationDefinition,
                                                 Map<String, Object> options, LLMService llmService) {
        super(conversationStep, conversationDefinition, options, llmService);
    }

    @Override
    public String generateStepTitle() {
        return getConversationName();
    }

    @Override
    protected String extractAttributes() {
        JsonObject attributesJson = getTitleAndDescriptionAppendedPrompt();
        addAttribute(attributesJson, Constants.CONVERSATION_NAME);
        addAttribute(attributesJson, Constants.CHANNEL_NAME);
        return attributesJson.toString();
    }

    /**
     * Adds an attribute to the given JSON object if the attribute exists.
     *
     * @param jsonObject    The JSON object to which the attribute will be added.
     * @param attributeName The name of the attribute to add.
     */
    private void addAttribute(JsonObject jsonObject, String attributeName) {
        if (hasAttribute(attributeName)) {
            jsonObject.addProperty(attributeName, (String) getAttributeValue(attributeName));
        }
    }

    /**
     * Retrieves the conversation name if the attribute exists.
     *
     * @return The conversation name prefixed with "Call Another Conversation: ", or an empty string if the attribute does not exist.
     */
    private String getConversationName() {
        return hasAttribute(Constants.CONVERSATION_NAME) ? "Call Another Conversation: " + getAttributeValue(Constants.CONVERSATION_NAME) : "";
    }
}