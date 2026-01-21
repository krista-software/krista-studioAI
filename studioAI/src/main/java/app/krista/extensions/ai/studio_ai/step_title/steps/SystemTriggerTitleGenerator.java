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
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.util.List;
import java.util.Map;

public class SystemTriggerTitleGenerator extends BaseStepTitleGenerator {

    public SystemTriggerTitleGenerator(ConversationStep conversationStep,
                                       ConversationDefinition conversationDefinition,
                                       Map<String, Object> options,
                                       LLMService llmService) {
        super(conversationStep, conversationDefinition, options, llmService);
    }

    @Override
    public String generateStepTitle() {
        return getResponseFromLLM();
    }

    @SuppressWarnings("unchecked")
    @Override
    public String extractAttributes() {
        String scheduleType = getAttributeValue(Constants.SCHEDULE_TYPE);

        if (scheduleType == null) {
            return "";
        }

        return switch (scheduleType) {
            case "Time" -> handleTimeBasedTrigger();
            case "SystemEvent" -> handleSystemEventBasedTrigger();
            default -> "";
        };
    }

    /**
     * Handles the time-based trigger by creating a JSON object with the schedule details.
     *
     * @return A string containing the response format and the attributes JSON.
     */
    private String handleTimeBasedTrigger() {
        JsonObject attributesJson = createBaseAttributesJson();
        JsonArray scheduleArray = getScheduleArray();

        attributesJson.addProperty("schedule at", scheduleArray.toString());

        String responseFormat = "Response should be like \" Trigger at <schedule from comprehending cron expression, startDate(if present) and endDate(if present) in <timezone> timezone from given list>.\" While comprehending the cron expression always consider sunday as the first day of the week i.e: Ensure accurate interpretation of the cron expression, particularly the mapping of days of the week, where 1 represents Sunday, 2 represents Monday, 3 represents Tuesday, 4 represents Wednesday, 5 represents Thursday, 6 represents Friday  and 7 represents Saturday." +
                "Response should not contain any extra words. If there are multiple schedules in the list, consider all of them. If the schedule name is meaningful, consider the schedule name in the response.\n";
        return responseFormat + attributesJson;
    }

    /**
     * Handles the system event-based trigger by creating a JSON object with the event details.
     *
     * @return A string containing the attributes JSON.
     */
    private String handleSystemEventBasedTrigger() {
        JsonObject attributesJson = getTitleAndDescriptionAppendedPrompt();
        attributesJson.remove("description");
        attributesJson.addProperty(Constants.SCHEDULE_TYPE, "System event based trigger");

        Map<String, Object> request = getAttributeValue("request");
        if (request != null) {
            attributesJson.addProperty("requestName", request.get("name").toString() + " (a request which executes the step)");
        }

        String invokerId = getAttributeValue("extensionInvoker");
        if (invokerId != null && options.containsKey("invoker")) {
            addInvokerName(attributesJson, invokerId);
        }

        return attributesJson.toString();
    }

    /**
     * Creates a base JSON object for attributes with the schedule type set to "Time based trigger".
     *
     * @return A JSON object with the base attributes.
     */
    private JsonObject createBaseAttributesJson() {
        JsonObject attributesJson = new JsonObject();
        attributesJson.addProperty(Constants.SCHEDULE_TYPE, "Time based trigger");
        return attributesJson;
    }

    /**
     * Retrieves the schedule array from the attributes.
     *
     * @return A JSON array containing the schedule details.
     */
    private JsonArray getScheduleArray() {
        JsonArray scheduleArray = new JsonArray();
        List<Map<String, Object>> schedules = getAttributeValue("schedules");
        for (Map<String, Object> schedule : schedules) {
            scheduleArray.add(Constants.GSON.toJsonTree(schedule));
        }
        return scheduleArray;
    }

    /**
     * Adds the invoker name to the attributes JSON based on the invoker ID.
     *
     * @param attributesJson The JSON object to which the invoker name will be added.
     * @param invokerId      The ID of the invoker.
     */
    @SuppressWarnings("unchecked")
    private void addInvokerName(JsonObject attributesJson, String invokerId) {
        Map<String, String> invoker = (Map<String, String>) options.get("invoker");
        invoker.forEach((key, value) -> {
            if (value.equals(invokerId)) {
                attributesJson.addProperty("invokerName", key + " (an extension invoker whose requests are being used)");
            }
        });
    }
}
