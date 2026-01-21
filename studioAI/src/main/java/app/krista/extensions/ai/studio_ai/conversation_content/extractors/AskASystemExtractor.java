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

import app.krista.extensions.ai.studio_ai.conversation_content.StepInformationExtractor;
import app.krista.extensions.ai.studio_ai.dto.KristaConversationStep;
import com.google.gson.Gson;
import com.google.gson.JsonObject;

import java.util.Map;

/**
 * Extractor for Ask A System steps
 */
public class AskASystemExtractor extends StepInformationExtractor {

    public AskASystemExtractor(Gson gson, Map<String, Object> options) {
        super(gson, options);
    }

    @SuppressWarnings("unchecked")
    @Override
    public void extractInformation(KristaConversationStep step, Map<String, Object> stepsContext) {
        Map<String, Object> request = getAttributeValue(step, "request");
        if (request != null) {
            JsonObject jsonObject = createBaseStepObject(step);
            jsonObject.addProperty("requestName", request.get("name") + " (a request which executes the step)");

            Map<String, String> invokerId = getAttributeValue(step, "extensionInvoker");
            if (invokerId != null && invokerId.get("id") != null && options.containsKey("invoker")) {
                Map<String, String> invoker = (Map<String, String>) options.get("invoker");
                invoker.forEach((key, value) -> {
                    if (value.equals(invokerId.get("id"))) {
                        jsonObject.addProperty("invokerName",
                                key + " (an extension invoker whose requests are being used)");
                    }
                });
            }

            stepsContext.put("Ask A System", jsonObject);
        }
    }
}