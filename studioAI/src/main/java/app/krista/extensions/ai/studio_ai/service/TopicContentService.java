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
import app.krista.extensions.ai.studio_ai.topic_content.TopicContentGenerator;
import app.krista.extensions.ai.studio_ai.utils.StepUtils;

import java.util.List;
import java.util.Map;

@SuppressWarnings("unchecked")
public class TopicContentService {


    /**
     * Generates topic content based on the provided parameters.
     *
     * @param contentGenerationTypeMap A map indicating which content types to generate (title, description, icon).
     * @param conversationsMap         A map containing conversation data.
     * @param optionsSettings          A map containing options settings.
     * @param llmService               The service used for interacting with the language model (LLM).
     * @return A map containing the generated topic content (title, description, icon URL).
     */
    public Map<String, Object> generateTopicContent(Map<String, Object> contentGenerationTypeMap,
                                                    Map<String, Object> conversationsMap, Map<String,
            Object> optionsSettings, LLMService llmService) {
        TopicContentGenerator topicContentGenerator = new TopicContentGenerator((List<Map<String, Object>>) conversationsMap.get(Constants.CONVERSATIONS),
                optionsSettings, llmService);
        String conversationContext = topicContentGenerator.getConversationTitleDescriptionContext();

        String title = (boolean) contentGenerationTypeMap.get(Constants.TITLE) ? topicContentGenerator.getTitleTopic(conversationContext) : null;
        String description = (boolean) contentGenerationTypeMap.get(Constants.DESCRIPTION) ? topicContentGenerator.getDescriptionOfTopic(conversationContext) : null;
        String iconUrl = (boolean) contentGenerationTypeMap.get(Constants.ICON) ? topicContentGenerator.getIconOfTopic() : null;
        return StepUtils.prepareResponse(title, description, iconUrl);
    }
}


