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

package app.krista.extensions.ai.studio_ai.deserializers;

import app.krista.extensions.ai.studio_ai.dto.ConversationStep;
import com.google.gson.*;

import java.lang.reflect.Type;
import java.util.List;
import java.util.Map;

public class ConversationStepDeserializer implements JsonDeserializer<ConversationStep> {
    @Override
    public ConversationStep deserialize(JsonElement json, Type typeOfT, JsonDeserializationContext context) throws JsonParseException {
        JsonObject jsonObject = json.getAsJsonObject();

        // Handle both String and KristaId object formats for id, nextStepId, and type
        String id = extractStringValue(jsonObject.get("id"));
        String title = jsonObject.has("title") ? jsonObject.get("title").getAsString() : null;
        List<String> branch = context.deserialize(jsonObject.get("branch"), List.class);
        String nextStepId = extractStringValue(jsonObject.get("nextStepId"));
        String type = extractStringValue(jsonObject.get("type"));
        Map<String, Object> branchingGroups = context.deserialize(jsonObject.get("branchingGroups"), Object.class);
        List<Object> requests = context.deserialize(jsonObject.get("requests"), List.class);
        List<Object> variables = context.deserialize(jsonObject.get("variables"), List.class);

        // Ensure attributes map is never null to avoid NPEs when builders call step.setInfoItems(...)
        Map<String, Object> attributes;
        JsonElement attributesElement = jsonObject.get("attributes");
        if (attributesElement == null || attributesElement.isJsonNull()) {
            attributes = new java.util.HashMap<>();
        } else {
            attributes = context.deserialize(attributesElement, Map.class);
            if (attributes == null) {
                attributes = new java.util.HashMap<>();
            }
        }

        Map<String, Object> translations = context.deserialize(jsonObject.get("translations"), Map.class);
        Map<String, Object> manageInfoConfig = context.deserialize(jsonObject.get("manageInfoConfig"), Map.class);
        return new ConversationStep(id, title, branch, nextStepId, type, attributes, branchingGroups, variables, requests, translations, manageInfoConfig);
    }

    /**
     * Extracts string value from JsonElement, handling both direct strings and KristaId objects.
     * KristaId format: {"id": "value"} → extracts "value"
     * String format: "value" → returns "value"
     *
     * @param element JsonElement to extract from
     * @return String value or null
     */
    private String extractStringValue(JsonElement element) {
        if (element == null || element.isJsonNull()) {
            return null;
        }

        // If it's a string, return directly
        if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()) {
            return element.getAsString();
        }

        // If it's an object (KristaId format), extract the "id" field
        if (element.isJsonObject()) {
            JsonObject obj = element.getAsJsonObject();
            if (obj.has("id")) {
                return obj.get("id").getAsString();
            }
        }

        return null;
    }
}
