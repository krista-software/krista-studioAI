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

package app.krista.extensions.ai.studio_ai.stepInfo.suite.base;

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
 * Static helpers for assembling the inputs the {@code generateStepInfo} catalog request expects.
 *
 * <p>The catalog request takes five string parameters plus a checkbox list. This builder shapes
 * a {@link ConversationDefinition} JSON wrapper around an arbitrary step JSON, builds the
 * options JSON, and produces the requested-types list.</p>
 *
 * <p>All builders are static; this class is not instantiable.</p>
 */
public final class TestDataBuilder {

    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    /** Default step ID used when fixtures don't already encode one. */
    public static final String DEFAULT_STEP_ID = "CS_5168b965-9368-49c5-9944-89e3b70f4e7d";

    /** Default conversation ID used by {@link #conversationDefinitionFor(String)}. */
    public static final String DEFAULT_CONVERSATION_ID = "CD_test_conversation_id";

    private TestDataBuilder() {
    }

    /**
     * Wraps a single step JSON inside a minimal {@link ConversationDefinition} JSON envelope so
     * the catalog request can locate the step via its {@code stepId}.
     *
     * <p>The envelope mirrors the shape produced by Krista's deserializers — id wrapped as
     * {@code {"id":"..."}}, mainStepId pointing at the step, and a single-element {@code steps}
     * array containing the supplied step JSON.</p>
     *
     * @param stepJSON raw step JSON (any of the constants in {@code ConstantForTest})
     * @return a JSON string that {@link app.krista.extensions.ai.studio_ai.dto.ConversationDefinition}
     *         can deserialize
     */
    public static String conversationDefinitionFor(String stepJSON) {

        String wrapped = wrapStepIds(stepJSON);
        String stepId = extractStepId(stepJSON);
        return "{"
                + "\"id\":{\"id\":\"" + DEFAULT_CONVERSATION_ID + "\"},"
                + "\"title\":\"Test Conversation\","
                + "\"description\":\"Test conversation for step info generation\","
                + "\"mainStepId\":{\"id\":\"" + stepId + "\"},"
                + "\"steps\":[" + wrapped + "]"
                + "}";
    }

    /**
     * Converts flat-form ID fields in a step JSON to {@code KristaId}-wrapped form.
     *
     * <p>The deserializer chain used by the catalog request expects {@code KristaConversationStep}
     * fields {@code id}, {@code nextStepId}, and {@code type} as JSON objects ({@code {"id": "..."}}).
     * Many of the fixtures in {@code ConstantForTest} use the flat string form because they were
     * authored for direct DTO construction; this helper bridges the two formats.</p>
     *
     * <p>Only fields whose values match the {@code CS_} or {@code CST_} prefix are rewritten,
     * which avoids accidentally touching other identifier-shaped values (e.g. role IDs).</p>
     *
     * @param stepJson raw step JSON
     * @return step JSON with id/nextStepId/type wrapped as KristaId objects
     */
    public static String wrapStepIds(String stepJson) {

        if (stepJson == null) {
            return null;
        }
        String result = stepJson;
        result = result.replaceAll("\"id\":\"(CS_[^\"]+)\"", "\"id\":{\"id\":\"$1\"}");
        result = result.replaceAll("\"nextStepId\":\"(CS_[^\"]+)\"", "\"nextStepId\":{\"id\":\"$1\"}");
        result = result.replaceAll("\"type\":\"(CST_[^\"]+)\"", "\"type\":{\"id\":\"$1\"}");
        result = wrapProblemStatement(result);
        result = convertAiAssistInputVariablesMapToList(result);
        return result;
    }

    /**
     * Converts {@code attributes.aiAssistField.inputVariablesTypeMap} from a name-keyed Map to a
     * List of values, matching what {@code AskKristaAiTitleGenerator.extractInputVariables} casts to.
     *
     * <p>The {@code ConstantForTest.ASK_KRISTA_AI_SOLVE_A_PROBLEM} fixture stores
     * {@code inputVariablesTypeMap} as a Map keyed by variable name; the production code expects
     * a {@code List<Map<String, Object>>}. Each map value already contains its own {@code name}
     * field, so flattening to a list is lossless.</p>
     *
     * @param stepJson raw step JSON
     * @return step JSON with the inputVariablesTypeMap converted to a list, or the original
     *         input if the path is not present
     */
    public static String convertAiAssistInputVariablesMapToList(String stepJson) {

        if (stepJson == null) {
            return null;
        }
        try {
            JsonElement root = JsonParser.parseString(stepJson);
            if (!root.isJsonObject()) return stepJson;
            JsonObject step = root.getAsJsonObject();
            if (!step.has("attributes") || !step.get("attributes").isJsonObject()) return stepJson;
            JsonObject attrs = step.getAsJsonObject("attributes");
            if (!attrs.has("aiAssist") || !attrs.get("aiAssist").isJsonObject()) return stepJson;
            JsonObject aiAssist = attrs.getAsJsonObject("aiAssist");
            if (!aiAssist.has("inputVariablesTypeMap")) return stepJson;
            JsonElement ivtm = aiAssist.get("inputVariablesTypeMap");
            if (!ivtm.isJsonObject()) return stepJson;
            JsonArray asList = new JsonArray();
            for (Map.Entry<String, JsonElement> entry : ivtm.getAsJsonObject().entrySet()) {
                asList.add(entry.getValue());
            }
            aiAssist.add("inputVariablesTypeMap", asList);
            return root.toString();
        } catch (Exception e) {
            // Defensive: if the JSON shape can't be parsed, return the original so other
            // transformers / the deserializer can produce a meaningful error.
            return stepJson;
        }
    }

    /**
     * Wraps {@code "problemStatement":"<text>"} as {@code "problemStatement":{"message":"<text>"}}.
     *
     * <p>The production {@code AskKristaAiTitleGenerator.extractProblemStatement} expects
     * {@code aiAssistField.problemStatement} to be a Map containing a {@code message} key,
     * but the SOLVE_A_PROBLEM fixture in {@code ConstantForTest} stores it as a flat String.
     * This bridges the two formats.</p>
     *
     * @param stepJson raw step JSON
     * @return step JSON with problemStatement wrapped in a {@code message} object
     */
    public static String wrapProblemStatement(String stepJson) {

        if (stepJson == null) {
            return null;
        }
        // Match "problemStatement":"...non-quote chars..." and wrap. Skip already-wrapped form.
        return stepJson.replaceAll(
                "\"problemStatement\":\"((?:\\\\\"|[^\"])+)\"",
                "\"problemStatement\":{\"message\":\"$1\"}");
    }

    /**
     * Wraps a step JSON inside a conversation definition that also includes an
     * {@code conversationDependency.invokers} block, exercising the
     * {@code addInvokerMappingToOptions} branch of the catalog request.
     *
     * @param stepJSON      raw step JSON
     * @param invokers      map of synthetic invoker entries keyed by invoker ID
     * @return JSON string with invokers block populated
     */
    public static String conversationDefinitionWithInvokers(String stepJSON, Map<String, Map<String, Object>> invokers) {

        String wrapped = wrapStepIds(stepJSON);
        String stepId = extractStepId(stepJSON);
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("id", Map.of("id", DEFAULT_CONVERSATION_ID));
        envelope.put("title", "Test Conversation");
        envelope.put("description", "With invokers");
        envelope.put("mainStepId", Map.of("id", stepId));

        Map<String, Object> dependency = new LinkedHashMap<>();
        dependency.put("invokers", invokers);
        envelope.put("conversationDependency", dependency);

        // steps must remain raw JSON, not double-encoded — splice it in.
        String envelopeJson = GSON.toJson(envelope);
        // Insert "steps":[stepJSON] before the closing brace.
        int closing = envelopeJson.lastIndexOf('}');
        return envelopeJson.substring(0, closing) + ",\"steps\":[" + wrapped + "]}";
    }

    /**
     * Builds a minimal options JSON containing only step name + step description.
     *
     * @param stepName        current step title (becomes "stepName" key)
     * @param stepDescription current step description
     * @return options JSON string
     */
    public static String options(String stepName, String stepDescription) {

        Map<String, Object> opts = new LinkedHashMap<>();
        opts.put("stepName", stepName);
        opts.put("stepDescription", stepDescription);
        return GSON.toJson(opts);
    }

    /**
     * Builds an options JSON with arbitrary additional keys merged in (e.g. {@code roles},
     * {@code workspaceName}). Useful when a particular step type's title generator reads
     * extra option keys.
     *
     * @param stepName        current step title
     * @param stepDescription current step description
     * @param extras          additional key/value entries
     * @return options JSON string
     */
    public static String optionsWith(String stepName, String stepDescription, Map<String, Object> extras) {

        Map<String, Object> opts = new LinkedHashMap<>();
        opts.put("stepName", stepName);
        opts.put("stepDescription", stepDescription);
        if (extras != null) {
            opts.putAll(extras);
        }
        return GSON.toJson(opts);
    }

    /**
     * Returns a list with both "Title" and "Description" — the most common request shape.
     *
     * @return mutable list containing both type strings
     */
    public static List<String> bothTypes() {

        return List.of("Title", "Description");
    }

    /**
     * Returns a single-element list with only {@code "Title"}.
     *
     * @return list with one entry
     */
    public static List<String> titleOnly() {

        return List.of("Title");
    }

    /**
     * Returns a single-element list with only {@code "Description"}.
     *
     * @return list with one entry
     */
    public static List<String> descriptionOnly() {

        return List.of("Description");
    }

    /**
     * Extracts the {@code id} value from a step JSON.
     *
     * <p>Step JSONs in fixtures use either flat string IDs ({@code "id":"CS_..."}) or wrapped
     * forms ({@code "id":{"id":"CS_..."}}). This helper handles both.</p>
     *
     * @param stepJSON raw step JSON
     * @return extracted step ID, or {@link #DEFAULT_STEP_ID} if it cannot be extracted
     */
    public static String extractStepId(String stepJSON) {

        if (stepJSON == null) {
            return DEFAULT_STEP_ID;
        }
        // Try wrapped form first: "id":{"id":"CS_..."}
        int wrapped = stepJSON.indexOf("\"id\":{\"id\":\"");
        if (wrapped >= 0) {
            int start = wrapped + "\"id\":{\"id\":\"".length();
            int end = stepJSON.indexOf('"', start);
            if (end > start) {
                return stepJSON.substring(start, end);
            }
        }
        // Try flat form: "id":"CS_..."
        int flat = stepJSON.indexOf("\"id\":\"");
        if (flat >= 0) {
            int start = flat + "\"id\":\"".length();
            int end = stepJSON.indexOf('"', start);
            if (end > start) {
                return stepJSON.substring(start, end);
            }
        }
        return DEFAULT_STEP_ID;
    }
}
