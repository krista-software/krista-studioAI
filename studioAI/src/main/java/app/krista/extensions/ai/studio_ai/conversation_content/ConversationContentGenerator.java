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
import app.krista.extensions.ai.studio_ai.service.LLMService;
import com.google.gson.Gson;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

public class ConversationContentGenerator {

    private static final org.slf4j.Logger LOGGER = LoggerFactory.getLogger(ConversationContentGenerator.class);

    private static final String CONVERSATION_NAME = "conversationName";
    private static final String CONVERSATION_DESCRIPTION = "conversationDescription";

    /**
     * Base prompt template for generating conversation descriptions.
     * Instructs the LLM to create concise, informative descriptions under 140 characters.
     */
    private static final String DESCRIPTION_BASE_PROMPT = """
            Generate a concise and informative description based on the given context, following these rules:
            1. Keep it under 140 characters.
            2. Provide only the description without extra details or special characters.
            3. The description should be different each time and must not match the current conversation description.""";

    /**
     * Base prompt template for generating conversation titles.
     * Instructs the LLM to create concise, descriptive titles under 40 characters.
     */
    private static final String TITLE_BASE_PROMPT = """
            Generate a concise and descriptive title based on the provided conversation's description and context. Ensure the title encapsulates the core essence of the conversation.
            Rules:
            1. Output only the title text without quotations or special characters.
            2. The title must be less than 40 characters.
            3. The new title must differ from the current one.""";

    /**
     * Base prompt template for generating conversation icons.
     * Instructs the LLM to create a simple, minimalistic symbol representing the conversation.
     */
    private static final String IMAGE_BASE_PROMPT = "Create a singular clean simple minimalistic colorful symbol that conveys the " +
            "sentiment of the following context. Make sure that the image must only contain one glyph/symbol and " +
            "must not contain any text whatsoever. The purpose of this image is to serve as a conversation icon " +
            "which gives the user some kind of idea as to what the topic pertains to. Output icon size should be " +
            "256x256.";

    private final ConversationDefinition conversationDefinition;
    private final Map<String, Object> options;
    private final LLMService llmService;
    private final Gson gson;

    /**
     * Constructs a new ConversationContentGenerator with the specified parameters.
     *
     * @param conversationDefinition The definition of the conversation for which content will be generated
     * @param options                A map containing configuration options for content generation
     * @param llmService             The LLM service to use for generating content
     * @param gson                   The Gson instance for JSON serialization/deserialization
     */
    public ConversationContentGenerator(ConversationDefinition conversationDefinition, Map<String, Object> options, LLMService llmService,
                                        Gson gson) {
        this.conversationDefinition = conversationDefinition;
        this.options = options;
        this.llmService = llmService;
        this.gson = gson;
    }

    /**
     * Generates a title for the conversation based on its context or description.
     * The generated title is cleaned of special characters and newlines.
     *
     * @return A clean, concise title for the conversation
     */
    public String generateConversationTitle() {
        String title = llmService.getAnswerFromLLM(List.of(getSystemPromptForDescriptionAndTitle()
                        + "\n" + TITLE_BASE_PROMPT),
                TITLE_BASE_PROMPT); // Adding the base prompt to the context because Claude is not performing well in this case.
        if (title != null && !title.isBlank()) {
            title = title.trim().replaceAll("[\\n'\"]", "");
        }
        return title;
    }

    /**
     * Generates a description for the conversation based on its context.
     * The generated description is cleaned of special characters and newlines.
     *
     * @return A clean, concise description for the conversation
     */
    public String generateConversationDescription() {
        String description = llmService.getAnswerFromLLM(List.of(getSystemPromptForDescriptionAndTitle()
                + "\n" + DESCRIPTION_BASE_PROMPT), DESCRIPTION_BASE_PROMPT); //Adding the base prompt to the context because Claude is not performing well in this case.
        description = description.trim().replaceAll("[\\n'\"]", "");
        return description;
    }

    /**
     * Generates an icon URL for the conversation using the provided image generator service.
     * The icon is generated based on the conversation name or a dynamically generated title.
     *
     * @return The URL of the generated icon
     */
    public String generateConversationIcon() {
        StringBuilder promptForImage = createPromptForImageGeneration();
        return llmService.generateImageFromLLM(promptForImage.toString());
    }

    /**
     * Creates a system prompt for generating conversation titles and descriptions.
     * This combines the conversation context with current title and description.
     *
     * @return A system prompt string for LLM title/description generation
     */
    public String getSystemPromptForDescriptionAndTitle() {
        String conversationContext = new PromptForConversation(conversationDefinition, gson, options).getPromptForConversationDescription();
        String systemPromptForDescription =
                conversationContext + "\n Current Conversation Title : " + options.get(CONVERSATION_NAME).toString() +
                        "\n Current Conversation Description : " + options.get(CONVERSATION_DESCRIPTION).toString();
        LOGGER.info("Conversation Title Description Context: {}", systemPromptForDescription);
        return systemPromptForDescription;
    }

    /**
     * Creates a prompt for image generation based on the conversation name or description.
     * If the conversation has a non-default name, that is used; otherwise, a title is generated.
     *
     * @return A StringBuilder containing the complete prompt for image generation
     */
    private StringBuilder createPromptForImageGeneration() {
        // Initialize the image prompt
        StringBuilder imagePrompt = new StringBuilder(IMAGE_BASE_PROMPT);

        // Check if conversation name is available and not a default name
        if (options.get(CONVERSATION_NAME) != null && !isDefaultName(options.get(CONVERSATION_NAME).toString())) {
            imagePrompt.append("The conversation name is: ").append(options.get(CONVERSATION_NAME).toString());
        } else {
            // If not then generate the title based on the conversation context
            imagePrompt.append("The conversation name is: ").append(generateConversationTitle());
        }
        return imagePrompt;
    }

    /**
     * Checks if the provided title matches a default naming pattern.
     * Default names are considered to be those matching the pattern "Topic" followed by digits.
     *
     * @param title The title to check
     * @return true if the title is a default name or null, false otherwise
     */
    private boolean isDefaultName(String title) {
        String pattern = "^Conversation\\d+$";
        return Pattern.matches(pattern, title) || title == null;
    }
}