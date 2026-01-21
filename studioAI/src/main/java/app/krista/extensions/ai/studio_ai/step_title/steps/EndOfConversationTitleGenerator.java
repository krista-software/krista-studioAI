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

import app.krista.extensions.ai.studio_ai.dto.ConversationDefinition;
import app.krista.extensions.ai.studio_ai.dto.ConversationStep;
import app.krista.extensions.ai.studio_ai.service.LLMService;
import com.google.gson.JsonObject;

import java.util.Map;

public class EndOfConversationTitleGenerator extends BaseStepTitleGenerator {

    private static final String MESSAGE_TEMPLATE = "messageTemplate";
    public static final String MESSAGE = "message";

    public EndOfConversationTitleGenerator(ConversationStep conversationStep,
                                           ConversationDefinition conversationDefinition,
                                           Map<String, Object> options, LLMService llmService) {
        super(conversationStep, conversationDefinition, options, llmService);
    }

    @Override
    public String generateStepTitle() {
        return getTitleForEndConversation();
    }

    @Override
    public String extractAttributes() {
        JsonObject attributesJson = getTitleAndDescriptionAppendedPrompt();
        if (hasAttribute(MESSAGE_TEMPLATE)) {
            attributesJson.addProperty(MESSAGE, MESSAGE);
        }
        return attributesJson.toString();
    }

    private String getTitleForEndConversation() {
        int size = conversationStep.getBranch().size();
        if (size == 1) {
            return "End " + conversationDefinition.getTitle();
        }
        return "End " + conversationStep.getBranch().get(size - 1);
    }
}
