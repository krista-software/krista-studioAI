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

package app.krista.extensions.ai.studio_ai.stepGeneration.suite.base;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Fluent assertions for the step JSON produced by Phase 2.
 *
 * <p>Per-step entry points return a typed assertion handle that exposes only the assertions that
 * make sense for that step type. Generic JSON-tree navigation is also exposed for tests that
 * need to walk into uncommon sub-trees.</p>
 *
 * <p>All matchers operate on a {@link JsonObject} parsed from the {@code Generated result} field
 * of the COMPLETE response. The handle is reusable — every chained call returns the same handle
 * so tests can express several assertions as one expression.</p>
 */
public final class StepJsonAssertions {

    private static final Gson GSON = new Gson();
    private static final String TYPE_KEY = "type";
    private static final String ATTRIBUTES_KEY = "attributes";

    private StepJsonAssertions() {

    }

    /**
     * Parses the supplied step JSON string into a navigable handle.
     *
     * @param stepJson the JSON string returned in the {@code Generated result} field
     * @return a navigation handle
     */
    public static StepHandle on(String stepJson) {

        assertNotNull(stepJson, "stepJson must not be null");
        try {
            JsonElement parsed = JsonParser.parseString(stepJson);
            assertTrue(parsed.isJsonObject(), "stepJson must be a JSON object");
            return new StepHandle(parsed.getAsJsonObject());
        } catch (Exception e) {
            fail("Could not parse step JSON: " + e.getMessage() + " — content: " + stepJson);
            return null;
        }
    }

    /** Navigation handle over a parsed step JSON object. */
    public static final class StepHandle {

        private final JsonObject root;

        private StepHandle(JsonObject root) {

            this.root = root;
        }

        /**
         * Asserts the top-level {@code type} field equals the expected step type code.
         *
         * @param stepType the CST_xxxx code
         * @return this handle
         */
        public StepHandle hasType(String stepType) {

            JsonElement type = root.get(TYPE_KEY);
            assertNotNull(type, "Step JSON missing 'type' field. Keys: " + root.keySet());
            assertEquals(stepType, type.getAsString(),
                    "Step JSON 'type' did not match expected " + stepType);
            return this;
        }

        /**
         * Asserts the top-level object contains the supplied key.
         *
         * @param key key expected to be present
         * @return this handle
         */
        public StepHandle hasKey(String key) {

            assertTrue(root.has(key), "Step JSON missing key '" + key + "'. Keys: " + root.keySet());
            return this;
        }

        /**
         * Asserts the top-level object does NOT contain the supplied key.
         *
         * @param key key expected to be absent
         * @return this handle
         */
        public StepHandle doesNotHaveKey(String key) {

            assertFalse(root.has(key), "Step JSON unexpectedly contains key '" + key + "'");
            return this;
        }

        /**
         * Returns a handle into the {@code attributes} object. Fails if attributes is missing.
         *
         * @return a sub-handle
         */
        public StepHandle attributes() {

            assertTrue(root.has(ATTRIBUTES_KEY),
                    "Step JSON missing 'attributes'. Keys: " + root.keySet());
            return new StepHandle(root.getAsJsonObject(ATTRIBUTES_KEY));
        }

        /**
         * Returns a handle into a named sub-object.
         *
         * @param key sub-object key
         * @return a sub-handle
         */
        public StepHandle into(String key) {

            assertTrue(root.has(key), "Step JSON missing '" + key + "'. Keys: " + root.keySet());
            JsonElement element = root.get(key);
            assertTrue(element.isJsonObject(),
                    "Expected '" + key + "' to be an object but it was " + element.getClass().getSimpleName());
            return new StepHandle(element.getAsJsonObject());
        }

        /**
         * Asserts the named field equals the expected primitive value (compared as a string).
         *
         * @param key      field key
         * @param expected expected value
         * @return this handle
         */
        public StepHandle fieldEquals(String key, Object expected) {

            assertTrue(root.has(key), "Step JSON missing field '" + key + "'");
            String actual = root.get(key).isJsonNull() ? null : root.get(key).getAsString();
            assertEquals(String.valueOf(expected), actual,
                    "Field '" + key + "' did not match expected value");
            return this;
        }

        /**
         * Asserts the named field is a non-empty string.
         *
         * @param key field key
         * @return this handle
         */
        public StepHandle fieldNonBlank(String key) {

            assertTrue(root.has(key), "Step JSON missing field '" + key + "'");
            String value = root.get(key).getAsString();
            assertFalse(value == null || value.isBlank(),
                    "Field '" + key + "' was blank");
            return this;
        }

        /**
         * Asserts the named array contains exactly the supplied values, in order.
         *
         * @param key      array key
         * @param expected expected values, in order
         * @return this handle
         */
        public StepHandle arrayEquals(String key, List<String> expected) {

            assertTrue(root.has(key), "Step JSON missing array '" + key + "'");
            JsonElement element = root.get(key);
            assertTrue(element.isJsonArray(), "'" + key + "' is not an array");
            List<String> actual = new ArrayList<>();
            for (JsonElement item : element.getAsJsonArray()) {
                actual.add(item.isJsonNull() ? null : item.getAsString());
            }
            assertEquals(expected, actual, "Array '" + key + "' content mismatch");
            return this;
        }

        /**
         * Asserts the named array has the expected size.
         *
         * @param key  array key
         * @param size expected size
         * @return this handle
         */
        public StepHandle arraySize(String key, int size) {

            assertTrue(root.has(key), "Step JSON missing array '" + key + "'");
            JsonArray array = root.get(key).getAsJsonArray();
            assertEquals(size, array.size(),
                    "Array '" + key + "' had " + array.size() + " elements, expected " + size);
            return this;
        }

        /**
         * Returns the underlying {@link JsonObject} for tests that need free-form navigation.
         *
         * @return the root object
         */
        public JsonObject raw() {

            return root;
        }

        /**
         * Returns the JSON string at the named key, or fails the test if absent.
         *
         * @param key key
         * @return the string value
         */
        public String stringAt(String key) {

            assertTrue(root.has(key), "Step JSON missing field '" + key + "'");
            return root.get(key).getAsString();
        }
    }

    /**
     * Convenience entry that asserts the step JSON parses, has the expected type, and returns a
     * handle into its {@code attributes} object — the most common starting point for per-step
     * tests.
     *
     * @param stepJson the generated step JSON string
     * @param stepType the CST_xxxx code expected
     * @return a handle pointing at the {@code attributes} object
     */
    public static StepHandle assertStepTypeAndAttributes(String stepJson, String stepType) {

        return on(stepJson).hasType(stepType).attributes();
    }
}
