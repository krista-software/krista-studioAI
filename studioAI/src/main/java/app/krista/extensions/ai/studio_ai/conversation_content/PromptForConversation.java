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

package app.krista.extensions.ai.studio_ai.conversation_content;

import app.krista.extensions.ai.studio_ai.dto.ConversationDefinition;
import com.google.gson.Gson;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Main class responsible for generating conversation description prompts
 */
public class PromptForConversation {
    private static final String INIT_PROMPT_TEMPLATE =
            "A conversation consists of multiple steps that form a chatbot or automation. " +
                    "Here are the available steps with their parameter used to build a conversation: \n";

    private final ConversationDefinition conversations;
    private final Gson gson;
    private final Map<String, Object> options;
    private final ConversationContextExtractor contextExtractor;

    public PromptForConversation(ConversationDefinition conversations, Gson gson, Map<String, Object> options) {
        this.conversations = Objects.requireNonNull(conversations, "Conversations cannot be null");
        this.gson = Objects.requireNonNull(gson, "Gson cannot be null");
        this.options = new HashMap<>(Objects.requireNonNull(options, "Options cannot be null"));
        this.contextExtractor = new ConversationContextExtractor(this.gson, this.options);
    }

    /**
     * Generates a prompt string describing the conversation's structure and steps
     *
     * @return The formatted prompt string
     */
    public String getPromptForConversationDescription() {
        Map<String, Object> context = getContextFromConversation();
        StringBuilder prompt = new StringBuilder(INIT_PROMPT_TEMPLATE);

        context.forEach((key, value) ->
                prompt.append(key)
                        .append(": ")
                        .append(value.toString())
                        .append("\n")
        );
        return prompt.toString();
    }

    /**
     * Extract context information from the conversation
     *
     * @return Map containing context information
     */
    private Map<String, Object> getContextFromConversation() {
        return contextExtractor.extractContext(conversations.getSteps());
    }
}