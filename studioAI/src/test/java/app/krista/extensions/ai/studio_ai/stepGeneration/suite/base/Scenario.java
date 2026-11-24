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

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Captures one end-to-end scenario for dual-mode step-generation tests.
 *
 * <p>A {@code Scenario} is the pinned description of what the user wants generated and what the
 * resulting step JSON must satisfy. The same instance is used in both mock and real mode: mock
 * mode applies strict assertions ({@link DualModeAssertions#assertExactFields(java.util.Map, Scenario, String)});
 * real mode applies the bounded form ({@link DualModeAssertions#assertBoundedFields(java.util.Map, Scenario, String)}).</p>
 *
 * <p>This is the single source of truth for a test. Mock-mode and real-mode branches read the
 * same fields — if a contract changes, only the Scenario is updated.</p>
 *
 * <p>Use the chainable setters to declare what the LLM must produce. Unused fields are simply
 * ignored by the assertion helpers, so a Scenario stays small for simple checks and grows for
 * richer ones.</p>
 */
public final class Scenario {

    private final String goal;
    private String stepType;
    private final List<String> expectedDataTypes = new ArrayList<>();
    private final List<String> requiredKeySubstrings = new ArrayList<>();
    private final List<String> forbiddenKeySubstrings = new ArrayList<>();
    private final List<String> requiredDataValues = new ArrayList<>();
    private final List<String> requiredAttributesKeys = new ArrayList<>();
    private final Map<String, String> mockPhase1Responses = new LinkedHashMap<>();
    private final List<String> mockPhase2Responses = new ArrayList<>();
    private final List<String> userSimulatorAnswers = new ArrayList<>();
    private int expectedFieldCount = -1;
    private int realModeFieldCountTolerance = 1;
    private int realModeMaxTurns = -1;

    /**
     * Constructs a scenario with the user-facing goal (the natural-language query the test sends).
     *
     * @param goal one-sentence description of what the user wants
     */
    public Scenario(String goal) {

        this.goal = goal;
    }

    /**
     * Returns the user-facing goal.
     *
     * @return the goal string
     */
    public String goal() {

        return goal;
    }

    /**
     * Sets the step type code (CST_xxxx) the result must carry.
     *
     * @param stepType the CST_xxxx code
     * @return this scenario
     */
    public Scenario forStepType(String stepType) {

        this.stepType = stepType;
        return this;
    }

    /**
     * Returns the configured step type code.
     *
     * @return the CST_xxxx code, or {@code null} when not set
     */
    public String stepType() {

        return stepType;
    }

    /**
     * Pins the exact expected number of pageFields in the resulting step JSON. Real-mode tolerance
     * is configurable via {@link #withRealModeFieldCountTolerance(int)}.
     *
     * @param count expected count in mock mode
     * @return this scenario
     */
    public Scenario expectFieldCount(int count) {

        this.expectedFieldCount = count;
        return this;
    }

    /**
     * Returns the expected exact field count for mock mode.
     *
     * @return the expected count, or {@code -1} when not set
     */
    public int expectedFieldCount() {

        return expectedFieldCount;
    }

    /**
     * Sets the real-mode tolerance window on the field count. Real LLM may produce
     * {@code expectedCount ± tolerance} fields and still pass.
     *
     * @param tolerance allowed deviation (default 1)
     * @return this scenario
     */
    public Scenario withRealModeFieldCountTolerance(int tolerance) {

        this.realModeFieldCountTolerance = Math.max(0, tolerance);
        return this;
    }

    /**
     * Returns the configured real-mode count tolerance.
     *
     * @return the tolerance value
     */
    public int realModeFieldCountTolerance() {

        return realModeFieldCountTolerance;
    }

    /**
     * Adds dataType strings expected to appear in the pageFields. Mock mode asserts exact
     * positional match; real mode asserts each appears at any position.
     *
     * @param dataTypes ordered list of expected dataType strings
     * @return this scenario
     */
    public Scenario expectFieldTypes(String... dataTypes) {

        Collections.addAll(expectedDataTypes, dataTypes);
        return this;
    }

    /**
     * Returns the expected field dataTypes in order.
     *
     * @return immutable list of expected dataType strings
     */
    public List<String> expectedDataTypes() {

        return Collections.unmodifiableList(expectedDataTypes);
    }

    /**
     * Adds substrings that MUST appear somewhere in the generated step JSON. Used for data-level
     * assertions (variable names, condition strings, IDs).
     *
     * @param substrings substrings expected to appear
     * @return this scenario
     */
    public Scenario requireGeneratedContains(String... substrings) {

        Collections.addAll(requiredKeySubstrings, substrings);
        return this;
    }

    /**
     * Returns substrings that must be present in the generated step JSON.
     *
     * @return immutable list of required substrings
     */
    public List<String> requiredKeySubstrings() {

        return Collections.unmodifiableList(requiredKeySubstrings);
    }

    /**
     * Adds substrings that must NOT appear in the generated step JSON.
     *
     * @param substrings substrings that must be absent
     * @return this scenario
     */
    public Scenario forbidGeneratedContains(String... substrings) {

        Collections.addAll(forbiddenKeySubstrings, substrings);
        return this;
    }

    /**
     * Returns substrings that must NOT appear in the generated step JSON.
     *
     * @return immutable list of forbidden substrings
     */
    public List<String> forbiddenKeySubstrings() {

        return Collections.unmodifiableList(forbiddenKeySubstrings);
    }

    /**
     * Adds data values (e.g., variable names from the user query) that must round-trip through
     * the generation pipeline. Real mode applies case-insensitive substring matching.
     *
     * @param values data values expected in the generated result
     * @return this scenario
     */
    public Scenario requireDataValues(String... values) {

        Collections.addAll(requiredDataValues, values);
        return this;
    }

    /**
     * Returns the data values expected to round-trip.
     *
     * @return immutable list of required data values
     */
    public List<String> requiredDataValues() {

        return Collections.unmodifiableList(requiredDataValues);
    }

    /**
     * Adds attribute keys that must appear in the step JSON's {@code attributes} object.
     *
     * @param keys attribute keys expected
     * @return this scenario
     */
    public Scenario requireAttributesKeys(String... keys) {

        Collections.addAll(requiredAttributesKeys, keys);
        return this;
    }

    /**
     * Returns attribute keys expected in the {@code attributes} object.
     *
     * @return immutable list of required attribute keys
     */
    public List<String> requiredAttributesKeys() {

        return Collections.unmodifiableList(requiredAttributesKeys);
    }

    /**
     * Adds an ordered Phase 1 LLM mock response. Mock mode only.
     *
     * @param label   a short label for documentation
     * @param response the JSON response from the Phase 1 LLM
     * @return this scenario
     */
    public Scenario withMockPhase1(String label, String response) {

        mockPhase1Responses.put(label, response);
        return this;
    }

    /**
     * Returns the ordered Phase 1 LLM mock responses.
     *
     * @return immutable list of mock responses
     */
    public List<String> mockPhase1Responses() {

        return Collections.unmodifiableList(new ArrayList<>(mockPhase1Responses.values()));
    }

    /**
     * Adds Phase 2 LLM mock responses (ordered). Mock mode only.
     *
     * @param responses ordered Phase 2 responses
     * @return this scenario
     */
    public Scenario withMockPhase2(String... responses) {

        Collections.addAll(mockPhase2Responses, responses);
        return this;
    }

    /**
     * Returns the ordered Phase 2 LLM mock responses.
     *
     * @return immutable list of mock Phase 2 responses
     */
    public List<String> mockPhase2Responses() {

        return Collections.unmodifiableList(mockPhase2Responses);
    }

    /**
     * Adds scripted user-simulator answers, in the order they should be supplied to
     * {@code AWAITING_INPUT} rounds. Used in mock mode by {@code ScriptedUserSimulator}.
     *
     * @param answers ordered scripted answers
     * @return this scenario
     */
    public Scenario withScriptedAnswers(String... answers) {

        Collections.addAll(userSimulatorAnswers, answers);
        return this;
    }

    /**
     * Returns the scripted answers for mock mode.
     *
     * @return immutable list of scripted answers
     */
    public List<String> scriptedAnswers() {

        return Collections.unmodifiableList(userSimulatorAnswers);
    }

    /**
     * Caps the number of multi-turn rounds the real-mode simulator may consume. When set, the
     * real-mode dispatcher will fail the test if the bound is exceeded — useful for scenarios
     * where the real LLM is expected to converge quickly.
     *
     * @param turns maximum allowed turns
     * @return this scenario
     */
    public Scenario withRealModeMaxTurns(int turns) {

        this.realModeMaxTurns = turns;
        return this;
    }

    /**
     * Returns the real-mode max-turn override, or {@code -1} when unset.
     *
     * @return the configured cap
     */
    public int realModeMaxTurns() {

        return realModeMaxTurns;
    }
}
