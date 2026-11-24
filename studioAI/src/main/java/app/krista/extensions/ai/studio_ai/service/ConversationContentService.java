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
import app.krista.extensions.ai.studio_ai.cost.ContentGenerationContext;
import app.krista.extensions.ai.studio_ai.cost.ContentGenerationTelemetryHelper;
import app.krista.extensions.ai.studio_ai.dto.ConversationDefinition;
import app.krista.extensions.ai.studio_ai.utils.StepUtils;
import com.google.gson.Gson;

import java.util.Map;

public class ConversationContentService {

    /**
     * Generates conversation content (title, description, and/or icon) and emits one
     * telemetry event per individual generation call.
     *
     * @param gson                    Gson instance for deserialisation
     * @param contentGenerationTypeMap flags indicating which content types to generate
     * @param conversationsMap        serialised conversation JSON
     * @param optionsSettings         additional generation options
     * @param llmService              LLM service instance
     * @param ctx                     workspace/invoker identity for telemetry; may be {@code null}
     * @return map with keys "Generated Title", "Generated Description", "Generated Icon URL"
     */
    public Map<String, Object> generateConversationContent(Gson gson,
                                                           Map<String, Object> contentGenerationTypeMap,
                                                           String conversationsMap,
                                                           Map<String, Object> optionsSettings,
                                                           LLMService llmService,
                                                           ContentGenerationContext ctx) {

        ConversationDefinition conversationDefinition = gson.fromJson(conversationsMap, ConversationDefinition.class);

        ConversationContentGenerator generator =
                new ConversationContentGenerator(conversationDefinition, optionsSettings, llmService, gson);

        String title = generateTitle(contentGenerationTypeMap, generator, ctx);
        String description = generateDescription(contentGenerationTypeMap, generator, ctx);
        String iconUrl = generateIcon(contentGenerationTypeMap, generator, ctx);

        return StepUtils.prepareResponse(title, description, iconUrl);
    }

    // ---------------------------------------------------------------------------
    // Private per-item generators with telemetry wrappers
    // ---------------------------------------------------------------------------

    private String generateTitle(Map<String, Object> typeMap,
                                  ConversationContentGenerator generator,
                                  ContentGenerationContext ctx) {

        if (!(boolean) typeMap.get(Constants.TITLE)) {
            return null;
        }
        String systemPrompt = generator.getSystemPromptForDescriptionAndTitle();
        return ContentGenerationTelemetryHelper.timed(
                "CONVERSATION_TITLE",
                ctx,
                systemPrompt.length(),
                generator::generateConversationTitle);
    }

    private String generateDescription(Map<String, Object> typeMap,
                                        ConversationContentGenerator generator,
                                        ContentGenerationContext ctx) {

        if (!(boolean) typeMap.get(Constants.DESCRIPTION)) {
            return null;
        }
        String systemPrompt = generator.getSystemPromptForDescriptionAndTitle();
        return ContentGenerationTelemetryHelper.timed(
                "CONVERSATION_DESCRIPTION",
                ctx,
                systemPrompt.length(),
                generator::generateConversationDescription);
    }

    private String generateIcon(Map<String, Object> typeMap,
                                 ConversationContentGenerator generator,
                                 ContentGenerationContext ctx) {

        if (!(boolean) typeMap.get(Constants.ICON)) {
            return null;
        }
        // Prompt length for the icon is the IMAGE_BASE_PROMPT + conversation name — approximate
        // with a representative constant since the exact prompt is assembled inside the generator.
        int approxPromptLength = 300;
        return ContentGenerationTelemetryHelper.timedIcon(
                "CONVERSATION_ICON",
                ctx,
                approxPromptLength,
                generator::generateConversationIcon);
    }
}
