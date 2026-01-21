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
 * Extractor for Inform A Person steps
 */
public class InformAPersonExtractor extends StepInformationExtractor {

    public InformAPersonExtractor(Gson gson, Map<String, Object> options) {
        super(gson, options);
    }

    @Override
    public void extractInformation(KristaConversationStep step, Map<String, Object> stepsContext) {
        JsonObject jsonObject = createBaseStepObject(step);
        populateCommonStepFields(step, jsonObject);

        String rolesFromStep = getRolesFromStep(step.getAttributes());
        if (!rolesFromStep.isEmpty()) {
            jsonObject.addProperty("roles", rolesFromStep);
        }

        String peoplesFromStep = getPeoplesFromStep(step.getAttributes());
        if (!peoplesFromStep.isEmpty()) {
            jsonObject.addProperty("people", peoplesFromStep);
        }

        stepsContext.put("Inform A Person", jsonObject);
    }

}