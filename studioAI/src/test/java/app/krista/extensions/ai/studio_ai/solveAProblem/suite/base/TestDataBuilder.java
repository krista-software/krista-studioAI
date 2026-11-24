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

package app.krista.extensions.ai.studio_ai.solveAProblem.suite.base;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.util.*;

/**
 * Builds JSON strings for test inputs, expected outputs, and mock LLM responses.
 * Eliminates raw JSON in test methods — reducing typo risk and improving readability.
 */
public final class TestDataBuilder {

    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    private TestDataBuilder() {
    }

    // -----------------------------------------------------------------------
    // Input Variable builders
    // -----------------------------------------------------------------------

    /**
     * Builds a single InputVariable JSON object.
     */
    public static String inputVariable(String name, String fieldType, Object value) {

        Map<String, Object> contextVar = new LinkedHashMap<>();
        contextVar.put("name", name);
        contextVar.put("fieldType", fieldType);

        Map<String, Object> input = new LinkedHashMap<>();
        input.put("aiContextVariable", contextVar);
        input.put("value", value);
        return GSON.toJson(input);
    }

    /**
     * Builds an InputVariable with subAIContextVariables (for List, MultiField, Entity, Table).
     *
     * @param subVars list of [name, fieldType] pairs
     */
    public static String inputVariableWithSubs(String name, String fieldType,
                                                List<String[]> subVars, Object value) {

        Map<String, Object> contextVar = buildContextVarWithSubs(name, fieldType, subVars);

        Map<String, Object> input = new LinkedHashMap<>();
        input.put("aiContextVariable", contextVar);
        input.put("value", value);
        return GSON.toJson(input);
    }

    /**
     * Builds an InputVariable for List type with a nested item type.
     * For List(MultiField(...)) or List(Number), etc.
     *
     * @param itemType   the type of items in the list (e.g., "Number", "MultiField")
     * @param itemSubVars sub-vars of the item type (null for simple types)
     */
    public static String listInputVariable(String name, String itemType,
                                            List<String[]> itemSubVars, Object value) {

        Map<String, Object> itemContextVar = new LinkedHashMap<>();
        itemContextVar.put("name", "");
        itemContextVar.put("fieldType", itemType);
        if (itemSubVars != null && !itemSubVars.isEmpty()) {
            itemContextVar.put("subAIContextVariables", buildSubVarList(itemSubVars));
        }

        Map<String, Object> contextVar = new LinkedHashMap<>();
        contextVar.put("name", name);
        contextVar.put("fieldType", "List");
        contextVar.put("subAIContextVariables", List.of(itemContextVar));

        Map<String, Object> input = new LinkedHashMap<>();
        input.put("aiContextVariable", contextVar);
        input.put("value", value);
        return GSON.toJson(input);
    }

    // -----------------------------------------------------------------------
    // Expected Output builders
    // -----------------------------------------------------------------------

    /**
     * Builds a single ExpectedOutput JSON object.
     */
    public static String expectedOutput(String name, String fieldType) {

        Map<String, Object> contextVar = new LinkedHashMap<>();
        contextVar.put("name", name);
        contextVar.put("fieldType", fieldType);

        Map<String, Object> output = new LinkedHashMap<>();
        output.put("aiContextVariable", contextVar);
        return GSON.toJson(output);
    }

    /**
     * Builds ExpectedOutput with subAIContextVariables.
     */
    public static String expectedOutputWithSubs(String name, String fieldType, List<String[]> subVars) {

        Map<String, Object> contextVar = buildContextVarWithSubs(name, fieldType, subVars);

        Map<String, Object> output = new LinkedHashMap<>();
        output.put("aiContextVariable", contextVar);
        return GSON.toJson(output);
    }

    /**
     * Builds ExpectedOutput for List type with a nested item type.
     */
    public static String listExpectedOutput(String name, String itemType, List<String[]> itemSubVars) {

        Map<String, Object> itemContextVar = new LinkedHashMap<>();
        itemContextVar.put("name", "");
        itemContextVar.put("fieldType", itemType);
        if (itemSubVars != null && !itemSubVars.isEmpty()) {
            itemContextVar.put("subAIContextVariables", buildSubVarList(itemSubVars));
        }

        Map<String, Object> contextVar = new LinkedHashMap<>();
        contextVar.put("name", name);
        contextVar.put("fieldType", "List");
        contextVar.put("subAIContextVariables", List.of(itemContextVar));

        Map<String, Object> output = new LinkedHashMap<>();
        output.put("aiContextVariable", contextVar);
        return GSON.toJson(output);
    }

    /**
     * Builds ExpectedOutput with instruction and operationType.
     */
    public static String expectedOutputWithInstruction(String name, String fieldType,
                                                        String instruction, String operationType) {

        Map<String, Object> contextVar = new LinkedHashMap<>();
        contextVar.put("name", name);
        contextVar.put("fieldType", fieldType);

        Map<String, Object> output = new LinkedHashMap<>();
        output.put("aiContextVariable", contextVar);
        if (instruction != null) {
            output.put("instruction", instruction);
        }
        if (operationType != null) {
            output.put("operationType", operationType);
        }
        return GSON.toJson(output);
    }

    // -----------------------------------------------------------------------
    // Array wrappers
    // -----------------------------------------------------------------------

    /**
     * Wraps multiple JSON objects into a JSON array string.
     */
    public static String wrapArray(String... jsonObjects) {

        return "[" + String.join(",", jsonObjects) + "]";
    }

    /**
     * Returns an empty JSON array.
     */
    public static String emptyArray() {

        return "[]";
    }

    // -----------------------------------------------------------------------
    // Mock LLM Response builders
    // -----------------------------------------------------------------------

    /**
     * Builds a complete mock LLM response JSON.
     */
    public static String mockLlmResponse(List<Map<String, Object>> outputVars,
                                          int confidence, String explanation) {

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("outputVariables", outputVars);
        response.put("confidenceScore", confidence);
        response.put("explanation", explanation);
        return GSON.toJson(response);
    }

    /**
     * Builds a mock LLM response with suggestion field.
     */
    public static String mockLlmResponseWithSuggestion(List<Map<String, Object>> outputVars,
                                                        int confidence, String explanation,
                                                        String suggestion) {

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("outputVariables", outputVars);
        response.put("confidenceScore", confidence);
        response.put("explanation", explanation);
        response.put("suggestion", suggestion);
        return GSON.toJson(response);
    }

    /**
     * Builds a single direct-data output variable map.
     */
    public static Map<String, Object> directOutput(String name, String type, Object value) {

        Map<String, Object> output = new LinkedHashMap<>();
        output.put("name", name);
        output.put("type", type);
        output.put("value", value);
        return output;
    }

    /**
     * Builds a script output variable map.
     */
    public static Map<String, Object> scriptOutput(String name, String type, String script) {

        Map<String, Object> output = new LinkedHashMap<>();
        output.put("name", name);
        output.put("type", type);
        output.put("responseType", "script");
        output.put("scriptLanguage", "javascript");
        output.put("script", script);
        return output;
    }

    // -----------------------------------------------------------------------
    // Private helpers
    // -----------------------------------------------------------------------

    private static Map<String, Object> buildContextVarWithSubs(String name, String fieldType,
                                                                List<String[]> subVars) {

        Map<String, Object> contextVar = new LinkedHashMap<>();
        contextVar.put("name", name);
        contextVar.put("fieldType", fieldType);
        if (subVars != null && !subVars.isEmpty()) {
            contextVar.put("subAIContextVariables", buildSubVarList(subVars));
        }
        return contextVar;
    }

    private static List<Map<String, Object>> buildSubVarList(List<String[]> subVars) {

        List<Map<String, Object>> list = new ArrayList<>();
        for (String[] sv : subVars) {
            Map<String, Object> sub = new LinkedHashMap<>();
            sub.put("name", sv[0]);
            sub.put("fieldType", sv[1]);
            list.add(sub);
        }
        return list;
    }
}
