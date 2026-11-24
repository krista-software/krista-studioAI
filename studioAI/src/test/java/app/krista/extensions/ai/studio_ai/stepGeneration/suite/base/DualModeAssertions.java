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

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Dual-mode assertion helpers that read the same {@link Scenario} and apply mode-aware tolerances.
 *
 * <p>The same scenario is used for both modes. Mock mode applies strict (exact) checks; real mode
 * applies bounded checks that hold across legitimate LLM variation. Whenever the LLM stays
 * inside the prompt-mandated contract, BOTH branches pass — that is the suite's signal that the
 * contract is healthy. If the real branch fails, the prompt or builder regressed in some way that
 * the mock branch can't see.</p>
 *
 * <p>Universal checks (run in both modes): step type code matches, top-level structural keys
 * present, {@code manageInfoConfig} structure present.</p>
 */
public final class DualModeAssertions {

    private DualModeAssertions() {

    }

    /**
     * Strict assertions for mock mode — exact field count, exact dataType order, exact substring
     * presence.
     *
     * @param result   the job result map
     * @param scenario scenario carrying expectations
     * @param stepType step type code (e.g. {@code CST_1040})
     */
    public static void assertExactFields(Map<String, Object> result, Scenario scenario, String stepType) {

        String generated = ResponseValidator.extractGeneratedResult(result);
        JsonObject root = StepJsonAssertions.on(generated).hasType(stepType).raw();
        assertStructuralIntegrity(root, scenario);

        if (scenario.expectedFieldCount() >= 0) {
            JsonArray pageFields = pageFieldsOf(root);
            assertEquals(scenario.expectedFieldCount(), pageFields.size(),
                    "Mock mode: pageFields count must exactly match scenario expectation. Goal: "
                            + scenario.goal());
            for (int i = 0; i < scenario.expectedDataTypes().size(); i++) {
                String expected = scenario.expectedDataTypes().get(i);
                String actual = innerFieldType(pageFields, i);
                assertEquals(expected, actual,
                        "Mock mode: pageField[" + i + "].fieldType must match positional expectation");
            }
        }

        assertRequiredSubstrings(generated, scenario, true);
        assertForbiddenSubstrings(generated, scenario);
        assertRequiredDataValues(generated, scenario, true);
    }

    /**
     * Bounded assertions for real mode — count within tolerance, types present at any position,
     * substrings present (case-insensitive).
     *
     * @param result   the job result map
     * @param scenario scenario carrying expectations
     * @param stepType step type code (e.g. {@code CST_1040})
     */
    public static void assertBoundedFields(Map<String, Object> result, Scenario scenario, String stepType) {

        String generated = ResponseValidator.extractGeneratedResult(result);
        JsonObject root = StepJsonAssertions.on(generated).hasType(stepType).raw();
        assertStructuralIntegrity(root, scenario);

        if (scenario.expectedFieldCount() >= 0 && hasPageFields(root)) {
            JsonArray pageFields = pageFieldsOf(root);
            int min = Math.max(0, scenario.expectedFieldCount() - scenario.realModeFieldCountTolerance());
            int max = scenario.expectedFieldCount() + scenario.realModeFieldCountTolerance();
            assertTrue(pageFields.size() >= min && pageFields.size() <= max,
                    "Real mode: pageFields count " + pageFields.size() + " outside ["
                            + min + ", " + max + "]. Goal: " + scenario.goal());
            Set<String> actualTypes = collectFieldTypes(pageFields);
            for (String expected : scenario.expectedDataTypes()) {
                assertTrue(actualTypes.contains(expected),
                        "Real mode: required dataType '" + expected
                                + "' missing from generated pageFields. Got: " + actualTypes);
            }
        }

        assertRequiredSubstrings(generated, scenario, false);
        assertForbiddenSubstrings(generated, scenario);
        assertRequiredDataValues(generated, scenario, false);
    }

    /**
     * Structural integrity is checked identically in both modes — step JSON must carry the
     * top-level keys consumers depend on.
     */
    private static void assertStructuralIntegrity(JsonObject root, Scenario scenario) {

        assertTrue(root.has("id"), "Step JSON missing 'id'");
        assertTrue(root.has("type"), "Step JSON missing 'type'");
        assertTrue(root.has("attributes"), "Step JSON missing 'attributes'");
        assertTrue(root.has("manageInfoConfig"),
                "Step JSON missing 'manageInfoConfig' — required by downstream consumers");

        if (!scenario.requiredAttributesKeys().isEmpty()) {
            JsonObject attrs = root.getAsJsonObject("attributes");
            for (String key : scenario.requiredAttributesKeys()) {
                assertTrue(attrs.has(key),
                        "attributes." + key + " required but missing. Attribute keys: "
                                + attrs.keySet());
            }
        }
    }

    private static void assertRequiredSubstrings(String generated, Scenario scenario, boolean caseSensitive) {

        for (String substring : scenario.requiredKeySubstrings()) {
            boolean present = caseSensitive
                    ? generated.contains(substring)
                    : generated.toLowerCase(Locale.ROOT).contains(substring.toLowerCase(Locale.ROOT));
            assertTrue(present,
                    "Required substring '" + substring + "' missing from generated step JSON");
        }
    }

    private static void assertForbiddenSubstrings(String generated, Scenario scenario) {

        for (String substring : scenario.forbiddenKeySubstrings()) {
            assertTrue(!generated.contains(substring),
                    "Forbidden substring '" + substring + "' must NOT appear in generated step JSON");
        }
    }

    private static void assertRequiredDataValues(String generated, Scenario scenario, boolean caseSensitive) {

        for (String value : scenario.requiredDataValues()) {
            boolean present = caseSensitive
                    ? generated.contains(value)
                    : generated.toLowerCase(Locale.ROOT).contains(value.toLowerCase(Locale.ROOT));
            assertTrue(present,
                    "Required data value '" + value + "' must round-trip into generated step JSON");
        }
    }

    /**
     * Navigates to {@code attributes.form.pages[0].pageFields}. The form-bearing step types
     * (CST_1040, CST_1010) carry pageFields here; other step types may not have this path.
     *
     * @param root parsed step JSON root
     * @return the pageFields array
     */
    public static JsonArray pageFieldsOf(JsonObject root) {

        return root.getAsJsonObject("attributes")
                .getAsJsonObject("form")
                .getAsJsonArray("pages")
                .get(0).getAsJsonObject()
                .getAsJsonArray("pageFields");
    }

    /**
     * Returns {@code true} when the step JSON carries the form / pageFields path.
     *
     * @param root parsed step JSON root
     * @return whether pageFields is reachable
     */
    public static boolean hasPageFields(JsonObject root) {

        if (!root.has("attributes")) {
            return false;
        }
        JsonObject attrs = root.getAsJsonObject("attributes");
        if (!attrs.has("form")) {
            return false;
        }
        JsonObject form = attrs.getAsJsonObject("form");
        return form.has("pages") && form.getAsJsonArray("pages").size() > 0
                && form.getAsJsonArray("pages").get(0).getAsJsonObject().has("pageFields");
    }

    /**
     * Returns the inner dataType (after the last dot of fieldType) for a positional pageField.
     *
     * @param pageFields the pageFields array
     * @param index      the index to read
     * @return the inner dataType, or {@code null} when absent
     */
    public static String innerFieldType(JsonArray pageFields, int index) {

        com.google.gson.JsonElement entry = pageFields.get(index);
        if (entry == null || entry.isJsonNull() || !entry.isJsonObject()) {
            return null;
        }
        JsonObject field = entry.getAsJsonObject().getAsJsonObject("field");
        if (field == null || !field.has("fieldType")) {
            return null;
        }
        String fullType = field.get("fieldType").getAsString();
        int lastDot = fullType.lastIndexOf('.');
        return lastDot >= 0 ? fullType.substring(lastDot + 1) : fullType;
    }

    /**
     * Returns a set of all inner dataTypes present in the pageFields array.
     *
     * @param pageFields the pageFields array
     * @return set of dataType strings
     */
    public static Set<String> collectFieldTypes(JsonArray pageFields) {

        Set<String> types = new HashSet<>();
        for (int i = 0; i < pageFields.size(); i++) {
            String type = innerFieldType(pageFields, i);
            if (type != null) {
                types.add(type);
            }
        }
        return types;
    }
}
