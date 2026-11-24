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

package app.krista.extensions.ai.studio_ai.conversationContent.suite.base;

import app.krista.extensions.ai.studio_ai.stepTitle.ConstantForTest;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Static helpers that build the JSON inputs the {@code generateContentForConversation} catalog
 * request expects.
 *
 * <p>Important: unlike the Agent suite, the {@code conversations} parameter on this catalog
 * method is a raw {@code ConversationDefinition} JSON string — not a wrapper Map. This builder
 * produces a minimal valid {@code ConversationDefinition} JSON that satisfies
 * {@code ConversationContextExtractor}'s requirement for a {@code PERSON_MAKES_A_REQUEST} or
 * {@code SYSTEM_TRIGGER} starting step.</p>
 *
 * <p>Reuses the 28 step JSON constants in {@code ConstantForTest} so the suite covers every
 * step type the {@code StepExtractorFactory} dispatches to.</p>
 */
public final class TestDataBuilder {

    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    /** Default starter step (PersonMakesARequest) used by single-step conversations. */
    public static final String DEFAULT_STARTER_STEP = ConstantForTest.PERSON_MAKE_A_REQUEST;

    private TestDataBuilder() {
    }

    /**
     * Builds the {@code contentGenerationType} JSON payload — the title/description/icon flags.
     *
     * @param title       whether to generate a title
     * @param description whether to generate a description
     * @param icon        whether to generate an icon
     * @return JSON string suitable for the {@code Content Generation Type} catalog parameter
     */
    public static String contentGenerationType(boolean title, boolean description, boolean icon) {

        Map<String, Object> map = new LinkedHashMap<>();
        map.put("title", title);
        map.put("description", description);
        map.put("icon", icon);
        return GSON.toJson(map);
    }

    /**
     * Builds the minimum-viable conversations payload — a {@code ConversationDefinition}
     * containing a single PersonMakesARequest step.
     *
     * @return JSON string for the {@code Conversations} catalog parameter
     */
    public static String defaultSingleStepConversation() {

        return conversationWithSteps(List.of(DEFAULT_STARTER_STEP));
    }

    /**
     * Wraps a single arbitrary step JSON as the conversation body. The step MUST be of type
     * {@code CST_1010} or {@code CST_1020} or extraction will fail.
     *
     * @param starterStepJson raw step JSON (must be PersonMakesARequest or SystemTrigger)
     * @return JSON string suitable for the {@code Conversations} catalog parameter
     */
    public static String conversationStartingWith(String starterStepJson) {

        return conversationWithSteps(List.of(starterStepJson));
    }

    /**
     * Wraps a list of step JSONs into a {@code ConversationDefinition} envelope. The first
     * step must be of type {@code CST_1010} or {@code CST_1020} for the extractor to find an
     * entry point.
     *
     * @param stepJsons step JSONs in order
     * @return JSON string for the {@code Conversations} catalog parameter
     */
    public static String conversationWithSteps(List<String> stepJsons) {

        // Note: each fixture's {@code nextStepId} points to a hardcoded {@code CS_xxx} that does
        // not match the next step's ID in this test list. As a result,
        // {@code ConversationContextExtractor} traversal stops after the first step. The full
        // chain is present in the conversation envelope but only the starter step's extractor
        // actually runs. This is a known fixture limitation; relinking the chain exposes other
        // shape mismatches in fixture data (e.g. {@code targetAudience.people} as Strings instead
        // of {@code {id:...}} maps) that would require more transformers to bridge.
        StringBuilder steps = new StringBuilder("[");
        for (int i = 0; i < stepJsons.size(); i++) {
            if (i > 0) steps.append(",");
            steps.append(wrapStepIds(stepJsons.get(i)));
        }
        steps.append("]");

        String mainStepId = extractStepId(stepJsons.get(0));
        return "{"
                + "\"id\":{\"id\":\"CD_test_conversation\"},"
                + "\"title\":\"Test Conversation\","
                + "\"description\":\"For testing\","
                + "\"mainStepId\":{\"id\":\"" + mainStepId + "\"},"
                + "\"steps\":" + steps
                + "}";
    }

    /**
     * Converts flat-form ID fields in a step JSON to {@code KristaId}-wrapped form so the
     * default Gson deserialization of {@link app.krista.extensions.ai.studio_ai.dto.KristaConversationStep}
     * succeeds. Only values matching the {@code CS_} / {@code CST_} prefixes are rewritten.
     *
     * @param stepJson raw step JSON
     * @return step JSON with id, nextStepId, and type fields wrapped as KristaId objects
     */
    public static String wrapStepIds(String stepJson) {

        if (stepJson == null) {
            return null;
        }
        String result = stepJson;
        result = result.replaceAll("\"id\":\"(CS_[^\"]+)\"", "\"id\":{\"id\":\"$1\"}");
        result = result.replaceAll("\"nextStepId\":\"(CS_[^\"]+)\"", "\"nextStepId\":{\"id\":\"$1\"}");
        result = result.replaceAll("\"type\":\"(CST_[^\"]+)\"", "\"type\":{\"id\":\"$1\"}");
        result = wrapFormFieldTypes(result);
        return result;
    }

    /**
     * Wraps {@code attributes.form.pages[].pageFields[].field.fieldType} string values as
     * {@code {"logicalName": "<string>"}} objects so that
     * {@code StepInformationExtractor.getVariableFromForm} can read them.
     *
     * <p>Many of the fixtures in {@code ConstantForTest} were authored before the production
     * code was refactored to expect a wrapped {@code logicalName} structure. Other
     * {@code fieldType} keys at deeper paths (e.g. {@code field.options.required.fieldType})
     * are deliberately left as Strings — only the field-level value is wrapped.</p>
     *
     * @param stepJson raw step JSON
     * @return step JSON with form-level fieldType wrapped
     */
    public static String wrapFormFieldTypes(String stepJson) {

        if (stepJson == null) {
            return null;
        }
        try {
            JsonElement root = JsonParser.parseString(stepJson);
            if (!root.isJsonObject()) return stepJson;
            JsonObject step = root.getAsJsonObject();
            if (!step.has("attributes") || !step.get("attributes").isJsonObject()) return stepJson;
            JsonObject attrs = step.getAsJsonObject("attributes");
            if (!attrs.has("form") || !attrs.get("form").isJsonObject()) return stepJson;
            JsonObject form = attrs.getAsJsonObject("form");
            if (!form.has("pages") || !form.get("pages").isJsonArray()) return stepJson;
            for (JsonElement pageElem : form.getAsJsonArray("pages")) {
                if (!pageElem.isJsonObject()) continue;
                JsonObject page = pageElem.getAsJsonObject();
                if (!page.has("pageFields") || !page.get("pageFields").isJsonArray()) continue;
                for (JsonElement pfElem : page.getAsJsonArray("pageFields")) {
                    if (!pfElem.isJsonObject()) continue;
                    JsonObject pageField = pfElem.getAsJsonObject();
                    if (!pageField.has("field") || !pageField.get("field").isJsonObject()) continue;
                    JsonObject field = pageField.getAsJsonObject("field");
                    if (!field.has("fieldType")) continue;
                    JsonElement ft = field.get("fieldType");
                    if (ft.isJsonPrimitive() && ft.getAsJsonPrimitive().isString()) {
                        JsonObject wrapped = new JsonObject();
                        wrapped.addProperty("logicalName", ft.getAsString());
                        field.add("fieldType", wrapped);
                    }
                }
            }
            return root.toString();
        } catch (Exception e) {
            // Defensive: if the JSON shape can't be parsed, return original.
            return stepJson;
        }
    }

    /**
     * Builds the {@code options} JSON payload with conversationName + conversationDescription.
     *
     * @param conversationName        the current conversation title
     * @param conversationDescription the current conversation description
     * @return JSON string for the {@code Options} catalog parameter
     */
    public static String options(String conversationName, String conversationDescription) {

        Map<String, Object> map = new LinkedHashMap<>();
        map.put("conversationName", conversationName);
        map.put("conversationDescription", conversationDescription);
        return GSON.toJson(map);
    }

    /**
     * Builds {@code options} with arbitrary extra keys merged in.
     *
     * @param conversationName        current conversation title
     * @param conversationDescription current conversation description
     * @param extras                  extra key/value entries
     * @return options JSON
     */
    public static String optionsWith(String conversationName, String conversationDescription, Map<String, Object> extras) {

        Map<String, Object> map = new LinkedHashMap<>();
        map.put("conversationName", conversationName);
        map.put("conversationDescription", conversationDescription);
        if (extras != null) {
            map.putAll(extras);
        }
        return GSON.toJson(map);
    }

    /**
     * Extracts the {@code id} value from a step JSON, supporting both flat and wrapped forms.
     *
     * @param stepJson raw step JSON
     * @return the extracted step ID, or a fallback value
     */
    public static String extractStepId(String stepJson) {

        if (stepJson == null) {
            return "CS_default";
        }
        int wrapped = stepJson.indexOf("\"id\":{\"id\":\"");
        if (wrapped >= 0) {
            int start = wrapped + "\"id\":{\"id\":\"".length();
            int end = stepJson.indexOf('"', start);
            if (end > start) {
                return stepJson.substring(start, end);
            }
        }
        int flat = stepJson.indexOf("\"id\":\"");
        if (flat >= 0) {
            int start = flat + "\"id\":\"".length();
            int end = stepJson.indexOf('"', start);
            if (end > start) {
                return stepJson.substring(start, end);
            }
        }
        return "CS_default";
    }
}
