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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Abstract base class for generating step titles by interacting with a language model.
 */
public abstract class BaseStepTitleGenerator {

    private static final Logger LOGGER = LoggerFactory.getLogger(BaseStepTitleGenerator.class);

    protected final ConversationStep conversationStep;
    protected final ConversationDefinition conversationDefinition;
    protected final Map<String, Object> options;
    private final LLMService llmService;
    protected final String pathFilter;


    /**
     * Constructs a BaseStepTitleGenerator instance.
     *
     * @param conversationStep       The conversation step.
     * @param conversationDefinition The conversation definition.
     * @param options                Additional options for the title generator.
     * @param llmService             The service used for interacting with the language model (LLM).
     * @param pathFilter             Optional path name to filter description generation (null for all paths).
     */
    protected BaseStepTitleGenerator(ConversationStep conversationStep, ConversationDefinition conversationDefinition, Map<String, Object> options, LLMService llmService, String pathFilter) {
        this.conversationStep = conversationStep;
        this.conversationDefinition = conversationDefinition;
        this.options = options;
        this.llmService = llmService;
        this.pathFilter = pathFilter;
    }

    /**
     * Constructs the prompt for the language model to generate a title.
     *
     * @return The constructed prompt.
     */
    private String constructPrompt() {
        return "Given the following JSON properties, Each key has a given value; by comprehending this value," +
                " you have to generate a title without any quotation and special character-- \n" + extractAttributes();
    }

    /**
     * Constructs the prompt for the language model to generate a description.
     *
     * @return The constructed prompt for description generation.
     */
    private String constructDescriptionPrompt() {
        String descriptionInfo = extractDescriptionInformation();

        LOGGER.info("Building description prompt: pathFilter={}, infoLength={} chars", pathFilter, descriptionInfo.length());

        String fullPrompt;
        // Different prompt based on whether we're describing a specific path or the entire step
        if (pathFilter != null && !pathFilter.isEmpty()) {
            // Path-specific description
            fullPrompt = "Generate a comprehensive, detailed description of this path's workflow.\n\n" +
                    "Requirements:\n" +
                    "- Write in complete, flowing sentences that read like a proper description\n" +
                    "- Describe EVERY action in sequence with proper narrative flow\n" +
                    "- Include ALL field names, system names, extension names, request names\n" +
                    "- Explain what data is collected, processed, or sent\n" +
                    "- Describe conditions, validations, decision points\n" +
                    "- Mention loops, nested steps, sub-processes\n" +
                    "- Explain the outcome or result\n" +
                    "- Start directly with actions (e.g., 'Asks for...', 'Retrieves data from...', 'The system then...')\n" +
                    "- Use connecting words for flow: 'then', 'next', 'after that', 'finally'\n" +
                    "- Use natural, easy-to-understand language\n" +
                    "- Don't mention the path name or say 'this path'\n" +
                    "- Be thorough and comprehensive - include every important detail\n" +
                    "- ONLY mention things that are actually present - don't say 'no external systems' if there aren't any\n" +
                    "- Make it sound like a description, not a list of bullet points\n\n" +
                    "Path data:\n" + descriptionInfo;
        } else {
            // Full step description
            fullPrompt = "Generate a comprehensive, detailed description that explains everything this step does.\n\n" +
                    "CRITICAL RULES:\n" +
                    "1. DO NOT start with the step type - the frontend already shows that. Start directly with what the step does (e.g., 'Prompts the user to...', 'Retrieves data from...', 'Loops through...')\n" +
                    "2. Write in complete, flowing sentences that read like a proper description - NOT like bullet points or a list\n" +
                    "3. Use connecting words to create flow: 'This step...', 'It then...', 'After that...', 'Next...', 'Finally...'\n" +
                    "4. ONLY describe what is ACTUALLY happening - look at the step data and describe what you see\n" +
                    "5. NEVER mention what is NOT present (don't say 'No fields', 'No systems', 'No variables', etc.)\n" +
                    "6. Be thorough and comprehensive - include ALL important details about what the step does\n" +
                    "7. Avoid filler phrases like 'Here's how it works', 'To summarize', 'This step is designed to', 'from start to finish'\n" +
                    "8. Don't repeat the same information in different words\n" +
                    "9. Make it sound natural and descriptive, like you're explaining it to someone\n\n" +
                    "What to include (ONLY if present in the step data):\n\n" +
                    "- Fields being asked/shown (exact labels, types, defaults, validations)\n" +
                    "- Messages or information being displayed to users\n" +
                    "- Audience/roles involved, who receives notifications\n" +
                    "- Extension names, request names, what data is sent/retrieved\n" +
                    "- Decision criteria, what happens in each branch\n" +
                    "- Variables created/updated/deleted, calculations\n" +
                    "- Path names, what happens in each path, user chooses at runtime\n" +
                    "- Sidebar names, what happens in each sidebar, user can trigger repeatedly\n" +
                    "- Loop collection, what happens in each iteration, conditions/limits\n" +
                    "- Conversation being called, whether it runs separately or inline\n\n" +
                    "Writing Style:\n" +
                    "- Write complete, flowing sentences with proper narrative structure\n" +
                    "- Use specific, precise language (e.g., 'Retrieves customer data from Salesforce using the Get Customer request')\n" +
                    "- Natural, conversational tone - no technical jargon\n" +
                    "- Organize logically (what happens first, then next, finally)\n" +
                    "- Make it comprehensive and detailed, but easy to read\n\n" +
                    "Step data:\n" + descriptionInfo;
        }

        LOGGER.info("Description prompt built: totalLength={} chars", fullPrompt.length());

        return fullPrompt;
    }

    /**
     * Abstract method to generate a step title by interacting with the language model.
     *
     * @return The generated step title.
     */
    public abstract String generateStepTitle();

    /**
     * Abstract method to generate a step description by interacting with the language model.
     *
     * @return The generated step description.
     */
    public abstract String generateStepDescription();

    /**
     * Abstract method to extract attributes from the conversation step for title generation.
     *
     * @return A string containing the extracted attributes.
     */
    protected abstract String extractAttributes();

    /**
     * Abstract method to extract information from the conversation step for description generation.
     *
     * @return A string containing the extracted step information.
     */
    protected abstract String extractDescriptionInformation();

    /**
     * Gets the response from the language model using the constructed prompt for title generation.
     *
     * @return The response from the language model.
     */
    protected String getResponseFromLLM() {
        return getResponseFromLLM(constructPrompt(), Constants.PROMPT);
    }

    /**
     * Gets the response from the language model using the constructed prompt for description generation.
     *
     * @return The response from the language model.
     */
    protected String getResponseFromLLMForDescription() {
        return getResponseFromLLM(constructDescriptionPrompt(), Constants.PROMPT_FOR_DESCRIPTION);
    }

    /**
     * Gets the response from the language model using the provided context and prompt.
     *
     * @param context The context for the language model.
     * @param prompt  The prompt for the language model.
     * @return The response from the language model.
     */
    protected String getResponseFromLLM(String context, String prompt) {
        return llmService.getAnswerFromLLM(List.of(context), prompt);
    }

    /**
     * Constructs a JSON object containing the title and description.
     *
     * @return The JSON object containing the title and description.
     */
    protected JsonObject getTitleAndDescriptionAppendedPrompt() {
        JsonObject jsonObject = new JsonObject();
        jsonObject.addProperty("title", getTitle());
        jsonObject.addProperty("description", getDescription());
        return jsonObject;
    }

    /**
     * Checks if the conversation step has a specific attribute.
     *
     * @param attributeName The name of the attribute.
     * @return True if the attribute exists, false otherwise.
     */
    protected boolean hasAttribute(String attributeName) {
        return conversationStep.getAttributes().containsKey(attributeName);
    }

    /**
     * Gets the value of a specific attribute from the conversation step.
     *
     * @param attributeName The name of the attribute.
     * @param <T>           The type of the attribute value.
     * @return The value of the attribute.
     */
    @SuppressWarnings("unchecked")
    protected <T> T getAttributeValue(String attributeName) {
        return (T) conversationStep.getAttributes().get(attributeName);
    }

    /**
     * Gets a String attribute value, safely handling LinkedTreeMap (KristaId) conversions.
     *
     * @param attributeName The name of the attribute.
     * @return The String value of the attribute, or null if not present.
     */
    protected String getStringAttribute(String attributeName) {
        return extractStringFromObject(getAttributeValue(attributeName));
    }

    /**
     * Extracts a String value from a Map by key, safely handling LinkedTreeMap.
     *
     * @param map The map to extract from.
     * @param key The key to look up.
     * @return The String value, or null if not found.
     */
    protected String getStringFromMap(Map<?, ?> map, String key) {
        if (map == null || key == null) {
            return null;
        }
        return extractStringFromObject(map.get(key));
    }

    /**
     * Gets the title from the options.
     *
     * @return The title.
     */
    protected String getTitle() {
        Object titleObj = options.get(Constants.STEP_NAME);
        if (titleObj == null) {
            return ""; // Default value
        }
        return titleObj.toString();
    }

    /**
     * Gets the description from the options.
     *
     * @return The description.
     */
    protected String getDescription() {
        Object descObj = options.get(Constants.STEP_DESCRIPTION);
        if (descObj == null) {
            return ""; // Default value
        }
        return descObj.toString();
    }

    /**
     * Constructs a JSON prompt for steps with a form.
     *
     * @return The JSON prompt for steps with a form.
     */
    protected String getJsonPromptForStepsWithForm() {
        if (!hasAttribute("form")) {
            return "";
        }
        JsonObject attributesJson = getTitleAndDescriptionAppendedPrompt();
        if (hasAttribute(Constants.MESSAGE_TEMPLATE)) {
            Map<String, Object> messageTemplate = getAttributeValue(Constants.MESSAGE_TEMPLATE);
            if (messageTemplate != null) {
                Object messageObj = messageTemplate.get(Constants.MESSAGE);
                if (messageObj != null) {
                    String message = String.valueOf(messageObj).replaceAll("<[^>]+>", "").trim();
                    attributesJson.addProperty(Constants.MESSAGE, message);
                }
            }
        }
        attributesJson.addProperty("Requesting input from user", extractFormFields().toString());
        return attributesJson.toString();
    }

    /**
     * Extracts form fields from the conversation step.
     *
     * @return A map containing the form fields.
     */
    @SuppressWarnings("unchecked")
    private List<Map<String, String>> extractFormFields() {
        List<Map<String, String>> extractedFields = new ArrayList<>(List.of());
        Map<String, Object> form = getAttributeValue("form");
        if (form == null) return extractedFields;

        List<Map<String, Object>> pages = (List<Map<String, Object>>) form.get(Constants.PAGES);
        if (pages == null) return extractedFields;

        for (Map<String, Object> page : pages) {
            List<Map<String, Object>> pageFields = (List<Map<String, Object>>) page.get("pageFields");
            if (pageFields == null) continue;

            for (Map<String, Object> pageField : pageFields) {
                Map<String, Object> field = (Map<String, Object>) pageField.get(Constants.FIELD);
                String fieldType = field != null ? extractStringFromObject(field.get(Constants.FIELD_TYPE1)) : "";
                Object labelObj = pageField.get("label");
                String label = labelObj != null ? String.valueOf(labelObj) : "";
                extractedFields.add(Map.of(Constants.FIELD_NAME, label, Constants.FIELD_TYPE1, fieldType));
            }
        }
        return extractedFields;
    }

    /**
     * Extracts a string value from a condition.
     *
     * @param condition The condition containing the string value.
     * @return The extracted string value.
     */
    protected String extractStringValue(String condition) {
        Matcher m = Pattern.compile("get\\(\"(.*?)\"\\)").matcher(condition);
        return m.find() ? m.group(1) : "";
    }

    /**
     * Removes the "current." prefix from a string.
     *
     * @param str The string with the prefix.
     * @return The string without the prefix.
     */
    protected String removePrefix(String str) {
        return str.startsWith("current.") ? str.replaceFirst("current.", "") : str;
    }

    /**
     * Extracts string value from an object that could be a String, KristaId, or LinkedTreeMap.
     * Handles GSON's representation of KristaId objects as LinkedTreeMap with "id" key.
     *
     * @param value The value to extract string from
     * @return Extracted string value or null
     */
    @SuppressWarnings("unchecked")
    protected String extractStringFromObject(Object value) {
        if (value == null) {
            return null;
        }

        // If it's already a string, return it
        if (value instanceof String) {
            return (String) value;
        }

        // If it's a Map (LinkedTreeMap from GSON representing KristaId), extract "id" field
        if (value instanceof Map) {
            Map<String, Object> map = (Map<String, Object>) value;
            if (map.containsKey("id")) {
                Object idValue = map.get("id");
                if (idValue instanceof String) {
                    return (String) idValue;
                }
            }
        }

        // Fallback to toString()
        return value.toString();
    }


}