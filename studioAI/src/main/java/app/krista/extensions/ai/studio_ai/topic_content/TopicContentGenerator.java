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

package app.krista.extensions.ai.studio_ai.topic_content;

import app.krista.extensions.ai.studio_ai.service.LLMService;

import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

public class TopicContentGenerator {

    private final String CONVERSATION_NAME = "conversationName";
    private final String CONVERSATION_DESCRIPTION = "conversationDescription";
    private final String TOPIC_DESCRIPTION = "topicDescription";
    private final String TOPIC_NAME = "topicName";
    private final List<Map<String, Object>> conversations;
    private final Map<String, Object> options;
    private final LLMService llmService;
    private final String DESCRIPTION_BASE_PROMPT = "Craft a brief description for the provided context that is informative yet concise. Provide only the description in your response and it must be less than 100 characters.";

    public TopicContentGenerator(List<Map<String, Object>> conversations, Map<String, Object> options, LLMService llmService) {
        this.conversations = conversations;
        this.options = options;
        this.llmService = llmService;
    }

    /**
     * Constructs a string containing the conversation titles and descriptions.
     *
     * @return A string with conversation titles and descriptions.
     */
    public String getConversationTitleDescriptionContext() {
        StringBuilder titleDescription = new StringBuilder();
        titleDescription.append("'");
        conversations.forEach(conversation -> titleDescription.append(conversation.get(CONVERSATION_NAME)).
                append(": ").append(conversation.get(CONVERSATION_DESCRIPTION)).append("\n"));
        titleDescription.delete(titleDescription.length() - 1, titleDescription.length());
        titleDescription.append("'");
        return titleDescription.toString();
    }

    /**
     * Generates a title for the topic based on the conversation context or topic description.
     *
     * @param conversationTitleDescriptionContext The context containing conversation titles and descriptions.
     * @return The generated title for the topic.
     */
    public String getTitleTopic(String conversationTitleDescriptionContext) {
        String context = conversationTitleDescriptionContext;
        if (options.get(TOPIC_DESCRIPTION) != null && !((String) options.get(TOPIC_DESCRIPTION)).isBlank()) {
            context = context + " Topic Description: " + options.get(TOPIC_DESCRIPTION);
        }
        String title = llmService.getAnswerFromLLM(List.of(context), getTitleBasePrompt(options.get(TOPIC_NAME).toString()));
        if (title != null && !title.isBlank()) {
            title = title.trim().replaceAll("[\\n'\"]", "");
        }
        return title;
    }

    /**
     * Generates a description for the topic based on the conversation context.
     *
     * @param conversationTitleDescriptionContext The context containing conversation titles and descriptions.
     * @return The generated description for the topic.
     */
    public String getDescriptionOfTopic(String conversationTitleDescriptionContext) {
        String description = llmService.getAnswerFromLLM(List.of(conversationTitleDescriptionContext), DESCRIPTION_BASE_PROMPT);
        description = description.trim().replaceAll("[\\n'\"]", "");
        return description;
    }

    /**
     * Generates an icon URL for the topic using the provided image generator.
     *
     * @return The URL of the generated icon.
     */
    public String getIconOfTopic() {
        StringBuilder promptForImage = createPromptForImageGeneration();
        return llmService.generateImageFromLLM(promptForImage.toString());
    }

    /**
     * Creates a prompt for image generation based on the topic name or description.
     *
     * @return A StringBuilder containing the prompt for image generation.
     */
    private StringBuilder createPromptForImageGeneration() {
        // Initialize the image prompt
        String IMAGE_BASE_PROMPT = "Create a singular clean simple minimalistic colorful symbol that conveys the sentiment of the following context. Make sure that the image must only contain one glyph/symbol and must not contain any text whatsoever. The purpose of this image is to serve as a topic icon which gives the user some kind of idea as to what the topic pertains to. Output icon size should be 256x256. Topic name :";
        StringBuilder imagePrompt = new StringBuilder(IMAGE_BASE_PROMPT);

        // Check if channel name is available
        if (options.get(TOPIC_NAME) != null && !isDefaultName(options.get(TOPIC_NAME).toString())) {
            imagePrompt.append(options.get(TOPIC_NAME)); // If channel name is available, use it in the prompt
        } else { // If not then generate the title based on the channel description
            generateTitleForImageGeneration(imagePrompt);
        }
        return imagePrompt;
    }

    /**
     * Generates a title for image generation based on the topic description or conversation context.
     *
     * @param imagePrompt The StringBuilder to append the generated title to.
     */
    private void generateTitleForImageGeneration(StringBuilder imagePrompt) {
        StringBuilder titlePrompt = new StringBuilder(getTitleBasePrompt(options.get(TOPIC_NAME).toString()));
        String title;
        if (options.get(TOPIC_DESCRIPTION) != null && !((String) options.get(TOPIC_DESCRIPTION)).isBlank()) {
            title = llmService.getAnswerFromLLM(List.of((String) options.get(TOPIC_DESCRIPTION)), titlePrompt.toString());
        } else { // If channel description is not available then generate the description based on the context
            // Generate description prompt
            String description = llmService.getAnswerFromLLM(List.of(getConversationTitleDescriptionContext()), DESCRIPTION_BASE_PROMPT);
            title = llmService.getAnswerFromLLM(List.of(description), titlePrompt.toString());
        }
        // Append the title to the image prompt
        imagePrompt.append(title);
    }

    /**
     * Checks if the provided title is a default name.
     *
     * @param title The title to check.
     * @return True if the title is a default name, false otherwise.
     */
    private boolean isDefaultName(String title) {
        String pattern = "^Topic\\d+$";
        return Pattern.matches(pattern, title) || title == null;
    }

    private String getTitleBasePrompt(String topicName) {
        return "Generate a concise and descriptive title based on the provided topic description and context. Ensure the title encapsulates the core essence of the topic.\n" +
                "Current title: " + topicName + "\n" +
                "Rules:\n" +
                "1. Output only the title text without quotations or special characters.\n" +
                "2. The title must be fewer than 20 characters.\n" +
                "3. The new title must differ from the current one.";
    }
}
