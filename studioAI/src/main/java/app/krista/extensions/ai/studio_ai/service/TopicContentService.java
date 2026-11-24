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
import app.krista.extensions.ai.studio_ai.cost.ContentGenerationContext;
import app.krista.extensions.ai.studio_ai.cost.ContentGenerationTelemetryHelper;
import app.krista.extensions.ai.studio_ai.topic_content.TopicContentGenerator;
import app.krista.extensions.ai.studio_ai.utils.StepUtils;

import java.util.List;
import java.util.Map;

@SuppressWarnings("unchecked")
public class TopicContentService {

    /**
     * Generates topic content (title, description, and/or icon) and emits one
     * telemetry event per individual generation call.
     *
     * @param contentGenerationTypeMap flags indicating which content types to generate
     * @param conversationsMap         map containing conversation data
     * @param optionsSettings          additional generation options
     * @param llmService               LLM service instance
     * @param ctx                      workspace/invoker identity for telemetry; may be {@code null}
     * @return map with keys "Generated Title", "Generated Description", "Generated Icon URL"
     */
    public Map<String, Object> generateTopicContent(Map<String, Object> contentGenerationTypeMap,
                                                    Map<String, Object> conversationsMap,
                                                    Map<String, Object> optionsSettings,
                                                    LLMService llmService,
                                                    ContentGenerationContext ctx) {

        TopicContentGenerator generator = new TopicContentGenerator(
                (List<Map<String, Object>>) conversationsMap.get(Constants.CONVERSATIONS),
                optionsSettings, llmService);

        String conversationContext = generator.getConversationTitleDescriptionContext();

        String title = generateTitle(contentGenerationTypeMap, generator, conversationContext, ctx);
        String description = generateDescription(contentGenerationTypeMap, generator, conversationContext, ctx);
        String iconUrl = generateIcon(contentGenerationTypeMap, generator, ctx);

        return StepUtils.prepareResponse(title, description, iconUrl);
    }

    // ---------------------------------------------------------------------------
    // Private per-item generators with telemetry wrappers
    // ---------------------------------------------------------------------------

    private String generateTitle(Map<String, Object> typeMap,
                                  TopicContentGenerator generator,
                                  String conversationContext,
                                  ContentGenerationContext ctx) {

        if (!(boolean) typeMap.get(Constants.TITLE)) {
            return null;
        }
        return ContentGenerationTelemetryHelper.timed(
                "TOPIC_TITLE",
                ctx,
                conversationContext.length(),
                () -> generator.getTitleTopic(conversationContext));
    }

    private String generateDescription(Map<String, Object> typeMap,
                                        TopicContentGenerator generator,
                                        String conversationContext,
                                        ContentGenerationContext ctx) {

        if (!(boolean) typeMap.get(Constants.DESCRIPTION)) {
            return null;
        }
        return ContentGenerationTelemetryHelper.timed(
                "TOPIC_DESCRIPTION",
                ctx,
                conversationContext.length(),
                () -> generator.getDescriptionOfTopic(conversationContext));
    }

    private String generateIcon(Map<String, Object> typeMap,
                                 TopicContentGenerator generator,
                                 ContentGenerationContext ctx) {

        if (!(boolean) typeMap.get(Constants.ICON)) {
            return null;
        }
        // Prompt length for the icon is approximated as the topic name / description chars
        // since the exact prompt is assembled inside the generator.
        int approxPromptLength = 250;
        return ContentGenerationTelemetryHelper.timedIcon(
                "TOPIC_ICON",
                ctx,
                approxPromptLength,
                generator::getIconOfTopic);
    }
}


