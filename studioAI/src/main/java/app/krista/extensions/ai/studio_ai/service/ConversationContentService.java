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
import app.krista.extensions.ai.studio_ai.conversation_content.ConversationContentGenerator;
import app.krista.extensions.ai.studio_ai.dto.ConversationDefinition;
import app.krista.extensions.ai.studio_ai.utils.StepUtils;
import com.google.gson.Gson;

import java.util.Map;

public class ConversationContentService {


    public Map<String, Object> generateConversationContent(Gson gson, Map<String, Object> contentGenerationTypeMap,
                                                           String conversationsMap, Map<String,
                    Object> optionsSettings, LLMService llmService) {

        ConversationDefinition conversationDefinition = gson.fromJson(conversationsMap, ConversationDefinition.class);

        ConversationContentGenerator conversationContentGenerator =
                new ConversationContentGenerator(conversationDefinition,
                        optionsSettings, llmService, gson);

        String title = (boolean) contentGenerationTypeMap.get(Constants.TITLE) ?
                conversationContentGenerator.generateConversationTitle() : null; //generate title of conversation

        String description = (boolean) contentGenerationTypeMap.get(Constants.DESCRIPTION) ?
                conversationContentGenerator.generateConversationDescription() : null;// generate description of conversation

        String iconUrl = (boolean) contentGenerationTypeMap.get(Constants.ICON) ?
                conversationContentGenerator.generateConversationIcon() : null; // generate icon of conversation

        return StepUtils.prepareResponse(title, description, iconUrl); // prepare response
    }
}
