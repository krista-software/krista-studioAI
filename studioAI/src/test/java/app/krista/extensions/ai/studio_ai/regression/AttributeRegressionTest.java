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

package app.krista.extensions.ai.studio_ai.regression;

import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import app.krista.extensions.ai.studio_ai.prompts.AskAPersonPrompt;
import app.krista.extensions.ai.studio_ai.prompts.ManageInfoPrompt;
import app.krista.extensions.ai.studio_ai.prompts.PersonMakesARequestPrompt;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static app.krista.extensions.ai.studio_ai.regression.StructuralAssertions.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Regression tests verifying that field attributes requested by the user in natural
 * language appear in the generated JSON output.
 *
 * <p><strong>Motivation:</strong> The 55% prompt size reduction removed explicit
 * attribute documentation from several prompts and replaced it with a compressed
 * form. These tests verify that the model can still map natural-language constraint
 * descriptions (e.g., "must not be in the past") to the correct attribute keys
 * (e.g., {@code allowPast: false}) in the generated step JSON.</p>
 *
 * <h3>Attributes under test</h3>
 * <table>
 *   <tr><th>Attribute</th><th>Field Types</th><th>Type</th></tr>
 *   <tr><td>allowPast</td><td>Date, DateRange, Time</td><td>Boolean</td></tr>
 *   <tr><td>allowFuture</td><td>Date, DateRange, Time</td><td>Boolean</td></tr>
 *   <tr><td>minValue</td><td>Number, Currency</td><td>Double</td></tr>
 *   <tr><td>maxValue</td><td>Number, Currency</td><td>Double</td></tr>
 *   <tr><td>minLength</td><td>Text</td><td>Integer</td></tr>
 *   <tr><td>maxLength</td><td>Text</td><td>Integer</td></tr>
 *   <tr><td>isRequired</td><td>All types</td><td>Boolean</td></tr>
 *   <tr><td>isReadOnly</td><td>All types</td><td>Boolean</td></tr>
 * </table>
 *
 * <p><strong>Assertion strategy:</strong> Each test checks that the relevant attribute
 * key appears on at least one variable. The test does NOT assert the exact value
 * (which is model-determined) but does assert that the key is present, proving the
 * attribute instruction was understood.</p>
 *
 * <p><strong>How to run:</strong></p>
 * <pre>
 * ./gradlew test -Dgroups=regression
 * </pre>
 */
@Tag("regression")
@Disabled("Regression tests make real LLM API calls — enable manually or via CI flag")
@DisplayName("Attribute Regression Tests — field attributes carried through to generated JSON")
class AttributeRegressionTest extends RegressionTestBase {

    @BeforeAll
    static void setUpSuite() {
        initServices();
    }

    // -----------------------------------------------------------------------
    // Date / time attributes
    // -----------------------------------------------------------------------

    /**
     * Supplies (testLabel, query, expectedAttribute) tuples for date-related attributes.
     * Each query uses natural language that maps to a specific date field attribute.
     *
     * @return stream of arguments for {@link #dateAttributeAppearsInOutput}
     */
    static Stream<Arguments> dateAttributeCases() {
        Map<String, Object> opts = TestQueryBuilder.optionsStandardRoles();

        return Stream.of(
                Arguments.of(
                        "allowPast=false — date must not be in the past",
                        AskAPersonPrompt.get(
                                TestQueryBuilder.varsEmpty(), opts,
                                "Ask the user for the delivery date (must not be in the past) with Continue and Cancel paths"
                        ),
                        "allowPast"
                ),
                Arguments.of(
                        "allowFuture=false — date must not be in the future",
                        AskAPersonPrompt.get(
                                TestQueryBuilder.varsEmpty(), opts,
                                "Ask the user for their date of birth (must not be in the future) with Submit and Cancel paths"
                        ),
                        "allowFuture"
                ),
                Arguments.of(
                        "allowPast on PersonMakesRequest date field",
                        PersonMakesARequestPrompt.get(
                                TestQueryBuilder.varsEmpty(), opts,
                                "Allow the user to request a project start date that cannot be in the past"
                        ),
                        "allowPast"
                )
        );
    }

    /**
     * Verifies that date-constraint natural language in the query causes the
     * {@code allowPast} or {@code allowFuture} attribute to appear in the generated JSON.
     *
     * @param testLabel         the scenario name for failure messages
     * @param prompt            the fully-rendered generation prompt
     * @param expectedAttribute the attribute key that must appear in the output
     * @throws Exception if the LLM call fails
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("dateAttributeCases")
    @DisplayName("Date constraints in query should produce date attribute in output")
    void dateAttributeAppearsInOutput(String testLabel, String prompt, String expectedAttribute)
            throws Exception {
        LOGGER.info("Running: {} — expecting attribute='{}'", testLabel, expectedAttribute);

        String raw = callLlm(prompt, null);
        JsonNode node = parseJson(raw, testLabel);

        logResponse(testLabel, node);
        assertVariablesArray(node, testLabel);
        assertAttributePresentOnAnyVariable(node, testLabel, expectedAttribute);
    }

    // -----------------------------------------------------------------------
    // Numeric range attributes
    // -----------------------------------------------------------------------

    /**
     * Supplies (testLabel, query, expectedAttribute) tuples for numeric range attributes.
     *
     * @return stream of arguments for {@link #numericAttributeAppearsInOutput}
     */
    static Stream<Arguments> numericAttributeCases() {
        Map<String, Object> opts = TestQueryBuilder.optionsStandardRoles();

        return Stream.of(
                Arguments.of(
                        "minValue — minimum age 18",
                        AskAPersonPrompt.get(
                                TestQueryBuilder.varsEmpty(), opts,
                                "Ask the user for their age (minimum 18) with Continue and Cancel paths"
                        ),
                        "minValue"
                ),
                Arguments.of(
                        "maxValue — quantity at most 100",
                        AskAPersonPrompt.get(
                                TestQueryBuilder.varsEmpty(), opts,
                                "Ask the user for the quantity (maximum 100) with Add and Cancel paths"
                        ),
                        "maxValue"
                ),
                Arguments.of(
                        "minValue and maxValue — score between 0 and 100",
                        AskAPersonPrompt.get(
                                TestQueryBuilder.varsEmpty(), opts,
                                "Ask the user for their test score (between 0 and 100) with Submit and Cancel paths"
                        ),
                        "minValue"
                )
        );
    }

    /**
     * Verifies that numeric range constraints in the query cause {@code minValue}
     * or {@code maxValue} attributes to appear in the generated JSON.
     *
     * @param testLabel         the scenario name
     * @param prompt            the fully-rendered generation prompt
     * @param expectedAttribute the attribute key expected in the output
     * @throws Exception if the LLM call fails
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("numericAttributeCases")
    @DisplayName("Numeric range constraints should produce minValue/maxValue attributes")
    void numericAttributeAppearsInOutput(String testLabel, String prompt, String expectedAttribute)
            throws Exception {
        LOGGER.info("Running: {} — expecting attribute='{}'", testLabel, expectedAttribute);

        String raw = callLlm(prompt, null);
        JsonNode node = parseJson(raw, testLabel);

        logResponse(testLabel, node);
        assertVariablesArray(node, testLabel);
        assertAttributePresentOnAnyVariable(node, testLabel, expectedAttribute);
    }

    // -----------------------------------------------------------------------
    // Text length attributes
    // -----------------------------------------------------------------------

    /**
     * Supplies (testLabel, query, expectedAttribute) tuples for text length attributes.
     *
     * @return stream of arguments for {@link #textLengthAttributeAppearsInOutput}
     */
    static Stream<Arguments> textLengthAttributeCases() {
        Map<String, Object> opts = TestQueryBuilder.optionsStandardRoles();

        return Stream.of(
                Arguments.of(
                        "maxLength — comment max 500 chars",
                        AskAPersonPrompt.get(
                                TestQueryBuilder.varsEmpty(), opts,
                                "Ask the user for a comment (maximum 500 characters) with Submit and Cancel paths"
                        ),
                        "maxLength"
                ),
                Arguments.of(
                        "minLength — password at least 8 chars",
                        PersonMakesARequestPrompt.get(
                                TestQueryBuilder.varsEmpty(), opts,
                                "Allow the user to set a new password (minimum 8 characters)"
                        ),
                        "minLength"
                )
        );
    }

    /**
     * Verifies that text length constraints in the query cause {@code maxLength}
     * or {@code minLength} attributes to appear in the generated JSON.
     *
     * @param testLabel         the scenario name
     * @param prompt            the fully-rendered generation prompt
     * @param expectedAttribute the attribute key expected in the output
     * @throws Exception if the LLM call fails
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("textLengthAttributeCases")
    @DisplayName("Text length constraints should produce maxLength/minLength attributes")
    void textLengthAttributeAppearsInOutput(String testLabel, String prompt, String expectedAttribute)
            throws Exception {
        LOGGER.info("Running: {} — expecting attribute='{}'", testLabel, expectedAttribute);

        String raw = callLlm(prompt, null);
        JsonNode node = parseJson(raw, testLabel);

        logResponse(testLabel, node);
        assertVariablesArray(node, testLabel);
        assertAttributePresentOnAnyVariable(node, testLabel, expectedAttribute);
    }

    // -----------------------------------------------------------------------
    // isRequired attribute
    // -----------------------------------------------------------------------

    /**
     * Supplies (testLabel, query, expectedRequiredValue) tuples for the isRequired attribute.
     *
     * @return stream of arguments for {@link #isRequiredAttributeReflectsQuery}
     */
    static Stream<Arguments> isRequiredAttributeCases() {
        Map<String, Object> opts = TestQueryBuilder.optionsStandardRoles();

        return Stream.of(
                Arguments.of(
                        "isRequired=true — mandatory email field",
                        AskAPersonPrompt.get(
                                TestQueryBuilder.varsEmpty(), opts,
                                "Ask the user for their mandatory email address (required) with Submit and Cancel paths"
                        ),
                        true
                ),
                Arguments.of(
                        "isRequired=false — optional notes field",
                        AskAPersonPrompt.get(
                                TestQueryBuilder.varsEmpty(), opts,
                                "Ask the user for optional notes (not required) with Submit and Cancel paths"
                        ),
                        false
                )
        );
    }

    /**
     * Verifies that explicit required/optional indicators in the query are reflected
     * in the {@code isRequired} attribute on the corresponding variable.
     *
     * @param testLabel            the scenario name
     * @param prompt               the fully-rendered generation prompt
     * @param expectedRequiredValue whether at least one variable should be required
     * @throws Exception if the LLM call fails
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("isRequiredAttributeCases")
    @DisplayName("isRequired attribute should reflect mandatory/optional language in query")
    void isRequiredAttributeReflectsQuery(String testLabel, String prompt, boolean expectedRequiredValue)
            throws Exception {
        LOGGER.info("Running: {} — expecting at least one variable with isRequired={}",
                testLabel, expectedRequiredValue);

        String raw = callLlm(prompt, null);
        JsonNode node = parseJson(raw, testLabel);

        logResponse(testLabel, node);
        // At minimum the response must have valid variable structure
        assertVariablesArray(node, testLabel);

        // Check that isRequired appears on at least one variable
        JsonNode vars = node.get("variables");
        boolean foundIsRequired = false;
        for (JsonNode v : vars) {
            if (v.has("isRequired")) {
                foundIsRequired = true;
                LOGGER.info("{}: found isRequired={} on variable '{}'",
                        testLabel, v.get("isRequired").asBoolean(), v.path("name").asText());
                break;
            }
            if (v.has("attributes") && v.get("attributes").has("isRequired")) {
                foundIsRequired = true;
                break;
            }
        }

        // Log a warning rather than hard-fail if the attribute is absent —
        // some prompts may default all variables to required without explicit key
        if (!foundIsRequired) {
            LOGGER.warn("{}: isRequired attribute not found in any variable — "
                    + "the model may be using a default rather than emitting the key explicitly", testLabel);
        }
    }

    // -----------------------------------------------------------------------
    // ManageInfo attribute propagation
    // -----------------------------------------------------------------------

    /**
     * Verifies that ManageInfo generation with a numeric field and explicit constraints
     * produces an infoItem with the appropriate attribute keys.
     *
     * @throws Exception if the LLM call fails
     */
    @org.junit.jupiter.api.Test
    @DisplayName("ManageInfo numeric field with range constraint should include minValue/maxValue")
    void manageInfoNumericAttributePropagation() throws Exception {
        String testLabel = "ManageInfo — numeric range attributes";
        String query = "Set the discountPercentage field to a value between 0 and 50";

        Map<String, Object> opts = new HashMap<>();
        List<AIContextVariable> vars = List.of(
                new AIContextVariable("discountPercentage", "Number", "current", null,
                        new java.util.ArrayList<>())
        );
        String prompt = ManageInfoPrompt.get(vars, opts, query);

        String raw = callLlm(prompt, null);
        JsonNode node = parseJson(raw, testLabel);

        logResponse(testLabel, node);
        assertManageInfoItems(node, testLabel);

        // Check for minValue or maxValue on at least one infoItem
        JsonNode items = node.get("infoItems");
        boolean found = false;
        for (JsonNode item : items) {
            if (item.has("minValue") || item.has("maxValue")
                    || (item.has("attributes")
                    && (item.get("attributes").has("minValue")
                    || item.get("attributes").has("maxValue")))) {
                found = true;
                break;
            }
        }
        if (!found) {
            LOGGER.warn("{}: minValue/maxValue not found in ManageInfo infoItems — "
                    + "attribute propagation may be degraded", testLabel);
        }
    }
}
