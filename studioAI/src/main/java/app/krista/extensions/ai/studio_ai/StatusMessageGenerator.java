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

package app.krista.extensions.ai.studio_ai;

import app.krista.extensions.ai.studio_ai.exceptions.ConfigurationException;
import app.krista.extensions.ai.studio_ai.service.LLMService;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.jetbrains.annotations.NotNull;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.Constants.GSON;

public class StatusMessageGenerator {
    private static final org.slf4j.Logger LOGGER = LoggerFactory.getLogger(StatusMessageGenerator.class);

    public StatusMessageGenerator() {
    }

    /**
     * From given a fieldType and fieldName, generates test data
     *
     * @param totalCount    Total number of required data
     * @param stepType      Type of step
     * @param statusMessage Message to generated
     * @param context       Context: Extra information to generate date
     * @return List of generated examples
     */
    @SuppressWarnings("unchecked")
    public List<String> generate(int totalCount,
                                 String stepType,
                                 String statusMessage,
                                 String context,
                                 LLMService llmService)
            throws ConfigurationException {

        if (llmService == null) {
            throw new ConfigurationException("LLM service is not available. Please ensure the Text-Centric LLM is configured correctly in the extension setup page");
        }

        String prompt = getPrompt(stepType, statusMessage, context, totalCount);
        String sampleJson = fetchSamplesList(prompt, llmService);

        if (sampleJson == null || sampleJson.trim().isEmpty()) {
            LOGGER.warn("Received empty response from LLM service for prompt [{}]", prompt);
            return List.of();
        }

        try {
            JsonObject jsonObject = GSON.fromJson(sampleJson, JsonObject.class);
            JsonElement samplesElt = jsonObject.get("samples");
            if (samplesElt != null && samplesElt.isJsonArray()) {
                return GSON.fromJson(samplesElt, List.class);
            } else {
                LOGGER.warn("Response did not contain expected 'samples' field: {}", sampleJson);
                return List.of();
            }
        } catch (Exception e) {
            LOGGER.error("Failed to parse JSON response: {}", sampleJson, e);
            throw new ConfigurationException("Failed to parse LLM response: " + e.getMessage(), e);
        }
    }

    @SuppressWarnings("unchecked")
    @NotNull
    public static String getPrompt(
            String stepType,
            String statusMessage,
            String context,
            int totalSamples
    ) {
        Map<String, String> contextMap = GSON.fromJson(context, Map.class);

        // Check if statusMessage contains placeholders
        String placeholderInstruction = getPlaceholderInstruction(statusMessage);

        // Base instruction for generation
        String baseMessage =
                "Generate " + totalSamples +
                        " new and unique status messages based on the message '" + statusMessage +
                        "' to be used in a user interface during an '" + stepType + "' step. " +
                        "The messages should be concise, friendly, and must not duplicate any existing messages listed below.\n\n" +
                        "**Note:** Use the existing messages ONLY to avoid duplicates. Do NOT use them as a reference for style, content, or variables.\n\n" +
                        "The response must be a single JSON object formatted as follows: " +
                        "{ \"samples\": [list of unique strings] }. " +
                        "Do not include additional text, explanations, headings, or metadata.";

        // Build the final prompt
        StringBuilder builder = new StringBuilder()
                .append(placeholderInstruction)
                .append(baseMessage);

        // Append context entries (excluding Existing Messages)
        for (Map.Entry<String, String> entry : contextMap.entrySet()) {
            String key = entry.getKey();
            if (!key.equals("Existing Messages")) {
                builder.append("\n\n").append(key).append(": ").append(entry.getValue());
            }
        }

        // Append existing messages for duplicate checking
        if (contextMap.containsKey("Existing Messages")) {
            String existingMessagesJson = contextMap.get("Existing Messages");
            List<String> existingMessages = GSON.fromJson(existingMessagesJson, List.class);
            if (!existingMessages.isEmpty()) {
                builder.append("\n\nExisting messages to avoid duplicating:\n");
                for (String msg : existingMessages) {
                    builder.append("- ").append(msg).append("\n");
                }
            }
        }

        return builder.toString();
    }

    private static String getPlaceholderInstruction(String statusMessage) {
        boolean hasPlaceholders = statusMessage.contains("[[") && statusMessage.contains("]]");

        // Conditional instruction based on placeholders
        String placeholderInstruction;
        if (hasPlaceholders) {
            placeholderInstruction =
                    """
                            **IMPORTANT – PRESERVE AND INCLUDE PLACEHOLDERS**
                            1. **Do NOT** modify, rename, remove, or fill in any placeholder tokens (e.g., `[[variable]]`). \s
                               - A placeholder is the entire substring from `[[` to `]]`, including spaces.
                               - Treat each `[[…]]` as an unbreakable unit. \s
                            2. **You MUST include every placeholder** from the original `statusMessage` in each generated message. \s
                               - Samples missing any original `[[…]]` tokens will be rejected. \s
                            3. You may add new text _around_ the placeholders, but do not change the text inside them. \s
                            """;
        } else {
            placeholderInstruction =
                    """
                            **IMPORTANT – NO PLACEHOLDERS PRESENT**
                            1. The original `statusMessage` has no placeholders (no `[[ ]]`). \s
                            2. **Do NOT** add any placeholders (e.g., `[[variable]]`) to the generated messages. \s
                            3. Generate messages similar in style and tone to the `statusMessage`, but unique in content. \s
                            """;
        }
        return placeholderInstruction;
    }

    private String fetchSamplesList(String message, LLMService llmService) {
        return llmService.getAnswerFromLLM(List.of(message), "Provide only the JSON object");
    }
}
