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

import app.krista.extensions.ai.studio_ai.dto.ConversationDefinition;
import app.krista.extensions.ai.studio_ai.dto.KristaConversationStep;
import app.krista.extensions.ai.studio_ai.dto.KristaId;
import com.google.gson.*;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.util.List;

public class ConversationDefinitionDeserializer implements JsonDeserializer<ConversationDefinition> {
    @Override
    public ConversationDefinition deserialize(JsonElement json, Type typeOfT, JsonDeserializationContext context) throws JsonParseException {
        JsonObject jsonObject = json.getAsJsonObject();

        KristaId id = context.deserialize(jsonObject.get("id"), KristaId.class);
        ConversationDefinition.GenerationMeta generationMeta = context.deserialize(jsonObject.get("generationMeta"), ConversationDefinition.GenerationMeta.class);
        String title = jsonObject.has("title") ? jsonObject.get("title").getAsString() : null;
        String description = jsonObject.has("description") ? jsonObject.get("description").getAsString() : null;
        KristaId beforeStepId = context.deserialize(jsonObject.get("beforeStepId"), KristaId.class);
        KristaId mainStepId = context.deserialize(jsonObject.get("mainStepId"), KristaId.class);
        KristaId errorStepId = context.deserialize(jsonObject.get("errorStepId"), KristaId.class);
        KristaId afterStepId = context.deserialize(jsonObject.get("afterStepId"), KristaId.class);
        Type stepListType = new TypeToken<List<KristaConversationStep>>() {}.getType();
        List<KristaConversationStep> steps = context.deserialize(jsonObject.get("steps"), stepListType);
        List<String> approvedLanguages = context.deserialize(jsonObject.get("approvedLanguages"), new TypeToken<List<String>>() {}.getType());

        return new ConversationDefinition(id, generationMeta, title, description, beforeStepId, mainStepId, errorStepId, afterStepId, steps, approvedLanguages);
    }
}
