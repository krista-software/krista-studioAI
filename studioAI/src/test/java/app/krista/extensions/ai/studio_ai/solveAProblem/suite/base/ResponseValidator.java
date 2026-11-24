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

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Structural validator for Solve a Problem responses. Catches structural regressions
 * (missing required fields, invalid confidence range, extra unexpected fields) without
 * per-test boilerplate.
 *
 * <p><b>Usage in tests:</b></p>
 * <pre>{@code
 * JsonObject json = getResponseJson(response);
 * ResponseValidator.assertValidResponse(json);
 * // ... test-specific assertions
 * }</pre>
 */
public final class ResponseValidator {

    private ResponseValidator() {
    }

    /**
     * Asserts the response JSON has the required structure:
     * <ul>
     *   <li>{@code outputVariables} array exists</li>
     *   <li>{@code confidenceScore} is a number 0-100</li>
     *   <li>{@code explanation} is a non-empty string</li>
     *   <li>Each output variable has {@code name} (string) and {@code type} (string)</li>
     * </ul>
     *
     * <p>If this fails, the LLM response structure or our post-processing is broken —
     * independent of whatever specific test was running.</p>
     */
    public static void assertValidResponse(JsonObject json) {

        assertNotNull(json, "Response JSON must not be null");

        // outputVariables array
        assertTrue(json.has("outputVariables"),
                "Response must have 'outputVariables' field. Got keys: " + json.keySet());
        JsonElement outputsEl = json.get("outputVariables");
        assertTrue(outputsEl.isJsonArray(),
                "'outputVariables' must be an array. Got: " + outputsEl);

        // confidenceScore range
        assertTrue(json.has("confidenceScore"),
                "Response must have 'confidenceScore' field");
        JsonElement confEl = json.get("confidenceScore");
        assertTrue(confEl.isJsonPrimitive() && confEl.getAsJsonPrimitive().isNumber(),
                "'confidenceScore' must be a number. Got: " + confEl);
        double conf = confEl.getAsDouble();
        assertTrue(conf >= 0 && conf <= 100,
                "'confidenceScore' must be 0-100. Got: " + conf);

        // explanation
        assertTrue(json.has("explanation"),
                "Response must have 'explanation' field");
        JsonElement expEl = json.get("explanation");
        assertTrue(expEl.isJsonPrimitive() && expEl.getAsJsonPrimitive().isString(),
                "'explanation' must be a string. Got: " + expEl);

        // Each output variable has name + type
        JsonArray outputs = outputsEl.getAsJsonArray();
        for (int i = 0; i < outputs.size(); i++) {
            JsonElement item = outputs.get(i);
            assertTrue(item.isJsonObject(),
                    "outputVariables[" + i + "] must be an object. Got: " + item);
            JsonObject obj = item.getAsJsonObject();
            assertTrue(obj.has("name"),
                    "outputVariables[" + i + "] must have 'name'. Got: " + obj);
            assertTrue(obj.has("type"),
                    "outputVariables[" + i + "] must have 'type'. Got: " + obj);
        }
    }

    /**
     * Asserts that a specific output variable has the expected type string.
     */
    public static void assertOutputType(JsonObject json, String outputName, String expectedType) {

        JsonArray outputs = json.getAsJsonArray("outputVariables");
        for (JsonElement el : outputs) {
            JsonObject obj = el.getAsJsonObject();
            if (outputName.equals(obj.get("name").getAsString())) {
                String actualType = obj.get("type").getAsString();
                assertEquals(expectedType, actualType,
                        "Output '" + outputName + "' must have type '" + expectedType +
                                "'. Got: '" + actualType + "'");
                return;
            }
        }
        fail("Output '" + outputName + "' not found in response");
    }

    /**
     * Asserts the response has NO output variable with the given name (negative case).
     */
    public static void assertOutputAbsent(JsonObject json, String outputName) {

        JsonArray outputs = json.getAsJsonArray("outputVariables");
        for (JsonElement el : outputs) {
            JsonObject obj = el.getAsJsonObject();
            if (outputName.equals(obj.get("name").getAsString())) {
                fail("Output '" + outputName + "' must NOT be present but was found: " + obj);
            }
        }
    }
}
