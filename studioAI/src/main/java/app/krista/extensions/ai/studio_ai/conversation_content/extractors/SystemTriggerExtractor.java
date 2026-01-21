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

package app.krista.extensions.ai.studio_ai.conversation_content.extractors;

import app.krista.extensions.ai.studio_ai.constants.Constants;
import app.krista.extensions.ai.studio_ai.conversation_content.StepInformationExtractor;
import app.krista.extensions.ai.studio_ai.dto.KristaConversationStep;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.util.List;
import java.util.Map;

/**
 * Extractor for System Trigger steps
 */
public class SystemTriggerExtractor extends StepInformationExtractor {

    public SystemTriggerExtractor(Gson gson, Map<String, Object> options) {
        super(gson, options);
    }

    @Override
    public void extractInformation(KristaConversationStep step, Map<String, Object> stepsContext) {
        JsonObject jsonObject = createBaseStepObject(step);
        String scheduleType = getAttributeValue(step, Constants.SCHEDULE_TYPE);

        if ("Time".equals(scheduleType)) {
            handleTimeBasedTrigger(step, jsonObject);
        } else if ("SystemEvent".equals(scheduleType)) {
            handleSystemEventTrigger(step, jsonObject);
        }

        stepsContext.put("A System Trigger", jsonObject);
    }

    /**
     * Handle time-based trigger extraction
     */
    private void handleTimeBasedTrigger(KristaConversationStep step, JsonObject jsonObject) {
        jsonObject.addProperty("Schedule_type", "Time based trigger");
        jsonObject.addProperty("schedule at", getScheduleArray(step).toString());
    }

    /**
     * Handle system event trigger extraction
     */
    private void handleSystemEventTrigger(KristaConversationStep step, JsonObject jsonObject) {
        jsonObject.addProperty("Schedule_type", "System event based trigger");
        Map<String, Object> request = getAttributeValue(step, "request");

        if (request != null) {
            jsonObject.addProperty("requestName", request.get("name") + " (a request which executes the step)");
        }

        Map<String, String> invokerId = getAttributeValue(step, "extensionInvoker");
        if (invokerId != null && invokerId.get("id") != null && options.containsKey("invoker")) {
            addInvokerName(jsonObject, invokerId.get("id"));
        }
    }

    /**
     * Get schedule array from step
     */
    @SuppressWarnings("unchecked")
    private JsonArray getScheduleArray(KristaConversationStep step) {
        JsonArray scheduleArray = new JsonArray();
        List<Map<String, Object>> schedules = getAttributeValue(step, "schedules");
        if (schedules != null) {
            schedules.forEach(schedule -> scheduleArray.add(gson.toJsonTree(schedule)));
        }
        return scheduleArray;
    }
}