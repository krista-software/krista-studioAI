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

import app.krista.extensions.ai.studio_ai.service.LLMService;
import com.google.gson.JsonObject;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.Constants.GSON;


public class TestDataGenerator {

    private final List<String> result = new ArrayList<>();

    public TestDataGenerator() {
    }

    /**
     * From given a fieldType and fieldName, generates test data
     *
     * @param totalCount Total number of required data
     * @param fieldType  Type of field
     * @param fieldName  Name of field
     * @param context    Context: Extra information to generate date
     * @return List of generated examples
     */
    @SuppressWarnings("unchecked")
    public List<String> generate(int totalCount, String fieldType, String fieldName, String context, LLMService llmService) {
        String builder = getPrompt(fieldType, fieldName, context, totalCount);
        String sampleJson = fetchSamplesList(builder, llmService);
        if (sampleJson != null && !sampleJson.isEmpty()) {
            JsonObject jsonObject = GSON.fromJson(sampleJson, JsonObject.class);
            if (jsonObject.has("samples")) {
                return GSON.fromJson(jsonObject.get("samples"), List.class);
            }
        }
        return List.of();
    }

    @SuppressWarnings("unchecked")
    @NotNull
    public static String getPrompt(String fieldType, String fieldName, String context, int totalSamples) {
        totalSamples += 1;
        Map<String, String> contextMap = GSON.fromJson(context, Map.class);

        String message = "Generate " + totalSamples + " unique " + fieldType + " samples for the field named '" + fieldName + "'." +
                "\nThe response must be a single JSON object formatted as follows: " +
                "{ \"samples\": [list of unique strings] }. " +
                "Do not include any additional text, explanations, headings, or metadata.";
        StringBuilder builder = new StringBuilder(message);
        contextMap.forEach((key, value) -> builder.append(key).append(" = ").append(value).append("."));
        return builder.toString();
    }

    private String fetchSamplesList(String message, LLMService llmService) {
        return llmService.getAnswerFromLLM(List.of(message), "Provide only the JSON object");
    }
}
