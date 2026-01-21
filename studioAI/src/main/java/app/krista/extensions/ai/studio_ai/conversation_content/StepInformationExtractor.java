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

import app.krista.extensions.ai.studio_ai.constants.Constants;
import app.krista.extensions.ai.studio_ai.dto.KristaConversationStep;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;

/**
 * Base class for extractors that pull information from specific step types
 */
public abstract class StepInformationExtractor {
    protected final Gson gson;
    protected final Map<String, Object> options;
    private static final org.slf4j.Logger LOGGER = LoggerFactory.getLogger(StepInformationExtractor.class);

    public StepInformationExtractor(Gson gson, Map<String, Object> options) {
        this.gson = gson;
        this.options = options;
    }

    /**
     * Extract information from a step and add it to the context
     *
     * @param step         The step to extract information from
     * @param stepsContext The context map to populate
     */
    public abstract void extractInformation(KristaConversationStep step, Map<String, Object> stepsContext);

    /**
     * Create a base JSON object with step title
     *
     * @param step The step
     * @return JsonObject with basic step information
     */
    protected JsonObject createBaseStepObject(KristaConversationStep step) {
        JsonObject jsonObject = new JsonObject();
        jsonObject.addProperty("step_title", step.getTitle());
        return jsonObject;
    }

    /**
     * Get an attribute value from a step with type casting
     *
     * @param step          The step
     * @param attributeName Name of the attribute
     * @param <T>           Type to cast the value to
     * @return The attribute value
     */
    @SuppressWarnings("unchecked")
    protected <T> T getAttributeValue(KristaConversationStep step, String attributeName) {
        if (step == null || step.getAttributes() == null) {
            return null;
        }
        return (T) step.getAttributes().get(attributeName);
    }

    /**
     * Check if a step has a specific attribute
     *
     * @param step          The step
     * @param attributeName Name of the attribute
     * @return True if the attribute exists
     */
    protected boolean hasAttribute(KristaConversationStep step, String attributeName) {
        return step != null && step.getAttributes() != null &&
                step.getAttributes().containsKey(attributeName);
    }

    /**
     * Add invoker information to a JSON object
     *
     * @param jsonObject The JSON object
     * @param invokerId  The invoker ID
     */
    @SuppressWarnings("unchecked")
    protected void addInvokerName(JsonObject jsonObject, String invokerId) {
        Map<String, String> invoker = (Map<String, String>) options.get("invoker");
        if (invoker != null) {
            invoker.forEach((key, value) -> {
                if (value.equals(invokerId)) {
                    jsonObject.addProperty("invokerName",
                            key + " (an extension invoker whose requests are being used)");
                }
            });
        }
    }

    /**
     * Extract variables from a form
     *
     * @param step The step containing a form
     * @return JsonObject with form variables
     */
    @SuppressWarnings("unchecked")
    protected JsonObject getVariableFromForm(KristaConversationStep step) {
        JsonObject variables = new JsonObject();
        Map<String, Object> form = getAttributeValue(step, "form");

        if (form != null) {
            List<Map<String, Object>> pages = (List<Map<String, Object>>) form.get("pages");
            if (pages != null) {
                pages.forEach(page ->
                        ((List<Map<String, Object>>) page.get("pageFields")).forEach(pageField -> {
                            Map<String, Object> field = (Map<String, Object>) pageField.get("field");
                            Map<String, Object> fieldType = (Map<String, Object>) field.get("fieldType");
                            variables.addProperty(
                                    (String) pageField.get("label"),
                                    (String) fieldType.get("logicalName")
                            );
                        })
                );
            }
        }

        return variables;
    }

    /**
     * Extract path information from a step
     *
     * @param step The step
     * @return Path information as a string
     */
    protected String extractPathsFromStep(KristaConversationStep step) {
        JsonArray paths = new JsonArray();
        Map<String, Object> branchingGroups = step.getBranchingGroups();

        if (branchingGroups != null && !branchingGroups.isEmpty()) {
            branchingGroups.keySet().forEach(paths::add);
        }

        return paths.toString();
    }

    /**
     * Add common fields to step JSON
     */
    protected void populateCommonStepFields(KristaConversationStep step, JsonObject jsonObject) {
        jsonObject.add("variables", getVariableFromForm(step));
        Map<String, String> messageTemplate = getAttributeValue(step, "messageTemplate");
        if (messageTemplate != null) {
            jsonObject.addProperty("message", getTextFromMessageTemplate(messageTemplate.get("message")));
        }
        jsonObject.addProperty("paths", extractPathsFromStep(step));
    }

    private String getTextFromMessageTemplate(String message) {
        try {
            message = message.replaceAll("<img[^>]*?>", "");

            // Replace <krista-field> and <krista-button> with name value
            String fieldButtonRegex = "<(krista-(field|button))[^>]*?name\\s*=\\s*\"([^\"]+)\"[^>]*?>.*?</\\1>";
            message = message.replaceAll(fieldButtonRegex, "$3");

            //  Replace <krista-link> with title value
            String linkRegex = "<(krista-link)[^>]*?title\\s*=\\s*\"([^\"]+)\"[^>]*?>.*?</\\1>";
            message = message.replaceAll(linkRegex, "$2");
        } catch (Exception e) {
            LOGGER.warn("Not able to parse message template: {}", e.getMessage());
            return "";
        }
        return message;
    }

    /**
     * Extract roles information
     */
    @SuppressWarnings("unchecked")
    protected String getRolesFromStep(Map<String, Object> attributes) {
        if (attributes.containsKey(Constants.TARGET_AUDIENCE)) {
            Map<String, Object> targetAudience = getFirstTargetAudience(attributes);
            String role = extractRole(targetAudience);
            if (!role.isEmpty()) {
                return role;
            }
        }
        return "";
    }

    /**
     * Extract people information
     */
    @SuppressWarnings("unchecked")
    protected String getPeoplesFromStep(Map<String, Object> attributes) {
        if (attributes.containsKey(Constants.TARGET_AUDIENCE)) {
            Map<String, Object> targetAudience = getFirstTargetAudience(attributes);
            String person = extractPerson(targetAudience);
            if (!person.isEmpty()) {
                return person;
            }
        }
        return "";
    }

    /**
     * Get the first target audience from attributes
     */
    @SuppressWarnings("unchecked")
    protected Map<String, Object> getFirstTargetAudience(Map<String, Object> attributes) {
        List<Map<String, Object>> targetAudiences = (List<Map<String, Object>>) attributes.get(Constants.TARGET_AUDIENCE);
        if (targetAudiences == null || targetAudiences.isEmpty()) {
            return Map.of();
        }
        return targetAudiences.getFirst();
    }

    /**
     * Extract role information from target audience
     */
    @SuppressWarnings("unchecked")
    protected String extractRole(Map<String, Object> targetAudience) {
        List<Map<String, String>> roleIDs =
                (List<Map<String, String>>) targetAudience.getOrDefault(Constants.ROLES, List.of());

        if (roleIDs.size() == 1) {
            Map<String, String> roleID = roleIDs.getFirst();
            Map<String, String> roles = (Map<String, String>) options.get(Constants.ROLES);
            return roles.entrySet().stream()
                    .filter(entry -> entry.getValue().equals(roleID.get("id")))
                    .map(Map.Entry::getKey)
                    .findFirst()
                    .orElse("");
        } else if (roleIDs.size() > 1) {
            return "multiple roles user";
        }
        return "";
    }

    /**
     * Extract person information from target audience
     */
    @SuppressWarnings("unchecked")
    protected String extractPerson(Map<String, Object> targetAudience) {
        List<Map<String, String>> peopleIDs = (List<Map<String, String>>) targetAudience.getOrDefault(Constants.PEOPLE,
                List.of());

        if (peopleIDs.size() == 1) {
            Map<String, String> personID = peopleIDs.getFirst();
            Map<String, String> people = (Map<String, String>) options.get(Constants.PEOPLE);
            return people.entrySet().stream()
                    .filter(entry -> entry.getValue().equals(personID.get("id")))
                    .map(Map.Entry::getKey)
                    .findFirst()
                    .orElse("");
        } else if (peopleIDs.size() > 1) {
            return "multiple users";
        }
        return "";
    }
}