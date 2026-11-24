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
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static app.krista.extensions.ai.studio_ai.regression.StructuralAssertions.*;

/**
 * Regression tests verifying that all supported field types produce correct JSON
 * {@code dataType} values in generation (Phase 2) responses.
 *
 * <p><strong>Motivation:</strong> A 55% prompt size reduction risks collapsing
 * field-type vocabulary — e.g., the model may start emitting "String" instead of
 * "Text" or omitting the dataType entirely. These tests assert that each field type
 * continues to appear with the correct name in the generated JSON.</p>
 *
 * <h3>Field types under test</h3>
 * <ul>
 *   <li>Simple: Text, Number, Email, Phone, Date, Switch (boolean), Pick One</li>
 *   <li>Complex: List, MultiField, Address, DateRange, Location</li>
 *   <li>Special: File, Currency, Time, Entity (tested separately in EntityRegressionTest)</li>
 * </ul>
 *
 * <p><strong>Assertion strategy:</strong> For each field type the test sends a query
 * that explicitly names the field type (e.g., "Ask the user for a Phone number field")
 * and then asserts that the {@code dataType} in at least one variable matches the
 * expected value (case-insensitive). This is structural, not wording-based.</p>
 *
 * <p><strong>How to run:</strong></p>
 * <pre>
 * ./gradlew test -Dgroups=regression
 * </pre>
 */
@Tag("regression")
@Disabled("Regression tests make real LLM API calls — enable manually or via CI flag")
@DisplayName("Field Type Regression Tests — all supported field types produce correct dataType")
class FieldTypeRegressionTest extends RegressionTestBase {

    @BeforeAll
    static void setUpSuite() {
        initServices();
    }

    // -----------------------------------------------------------------------
    // Simple field types via Ask A Person
    // -----------------------------------------------------------------------

    /**
     * Supplies (testLabel, query, expectedDataType) tuples for each simple field type.
     * Each query explicitly requests a single field of the named type to remove ambiguity.
     *
     * @return stream of arguments for {@link #simpleFieldTypeInAskAPerson}
     */
    static Stream<Arguments> simpleFieldTypeCases() {
        return Stream.of(
                Arguments.of("Text field", "Ask the user for their name as a Text field with Submit and Cancel paths", "Text"),
                Arguments.of("Number field", "Ask the user for their age as a Number field with Continue and Cancel paths", "Number"),
                Arguments.of("Email field", "Ask the user for their email address as an Email field with Submit and Cancel paths", "Email"),
                Arguments.of("Phone field", "Ask the user for their phone number as a Phone field with Submit and Cancel paths", "Phone"),
                Arguments.of("Date field", "Ask the user for the appointment date as a Date field with Book and Cancel paths", "Date"),
                Arguments.of("Switch field (boolean)", "Ask the user to confirm their newsletter subscription as a Switch (yes/no) field with Save and Cancel paths", "Switch"),
                Arguments.of("Pick One field", "Ask the user to select their account type from the options using a Pick One field with Continue and Cancel paths", "Pick One")
        );
    }

    /**
     * Verifies that each simple field type requested by name appears in the
     * Ask A Person generation output with the correct {@code dataType} value.
     *
     * <p>The test uses a single-turn generation call (not bidirectional) to isolate
     * the generation prompt from any Phase 1 behaviour changes.</p>
     *
     * @param testLabel        human-readable scenario name
     * @param query            the query that explicitly names the field type
     * @param expectedDataType the exact dataType value expected in the output
     * @throws Exception if the LLM call fails
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("simpleFieldTypeCases")
    @DisplayName("Simple field types should produce correct dataType in Ask A Person output")
    void simpleFieldTypeInAskAPerson(String testLabel, String query, String expectedDataType)
            throws Exception {
        LOGGER.info("Running: {} — expecting dataType='{}'", testLabel, expectedDataType);

        Map<String, Object> opts = TestQueryBuilder.optionsStandardRoles();
        String prompt = AskAPersonPrompt.get(TestQueryBuilder.varsEmpty(), opts, query);

        String raw = callLlm(prompt, null);
        JsonNode node = parseJson(raw, testLabel);

        logResponse(testLabel, node);
        assertVariablesNonEmpty(node, testLabel);
        assertVariableDataTypePresent(node, testLabel, expectedDataType);
    }

    // -----------------------------------------------------------------------
    // Complex field types via ManageInfo
    // -----------------------------------------------------------------------

    /**
     * Supplies (testLabel, query, expectedDataType) tuples for complex field types.
     * ManageInfo is used because it gives the LLM more latitude to produce complex
     * field structures without the restrictions of the form-filling context.
     *
     * @return stream of arguments for {@link #complexFieldTypeInManageInfo}
     */
    static Stream<Arguments> complexFieldTypeCases() {
        return Stream.of(
                Arguments.of(
                        "List field",
                        "Create a List variable called orderItems to hold a collection of items",
                        "List"
                ),
                Arguments.of(
                        "MultiField — grouped fields",
                        "Create a MultiField variable called shippingAddress containing street, city, and zip code sub-fields",
                        "MultiField"
                ),
                Arguments.of(
                        "Address field",
                        "Create an Address variable called deliveryAddress for storing the full delivery location",
                        "Address"
                ),
                Arguments.of(
                        "DateRange field",
                        "Create a Date range variable called projectTimeline to capture the project start and end dates",
                        "Date range"
                ),
                Arguments.of(
                        "Currency field",
                        "Create a Currency variable called invoiceTotal to store the monetary amount",
                        "Currency"
                ),
                Arguments.of(
                        "File field",
                        "Create a File variable called attachedDocument to allow file upload",
                        "File"
                )
        );
    }

    /**
     * Verifies that each complex field type requested by name appears in the
     * ManageInfo generation output with the correct {@code fieldType} or {@code dataType} value.
     *
     * @param testLabel        human-readable scenario name
     * @param query            the query that explicitly names the field type
     * @param expectedDataType the field type value expected in the output
     * @throws Exception if the LLM call fails
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("complexFieldTypeCases")
    @DisplayName("Complex field types should produce correct fieldType in ManageInfo output")
    void complexFieldTypeInManageInfo(String testLabel, String query, String expectedDataType)
            throws Exception {
        LOGGER.info("Running: {} — expecting fieldType/dataType='{}'", testLabel, expectedDataType);

        Map<String, Object> opts = new HashMap<>();
        String prompt = ManageInfoPrompt.get(TestQueryBuilder.varsEmpty(), opts, query);

        String raw = callLlm(prompt, null);
        JsonNode node = parseJson(raw, testLabel);

        logResponse(testLabel, node);
        assertManageInfoItems(node, testLabel);

        // Check that the expected type appears in at least one infoItem
        JsonNode items = node.get("infoItems");
        boolean found = false;
        for (JsonNode item : items) {
            String ft = item.path("fieldType").asText("").toLowerCase();
            String dt = item.path("dataType").asText("").toLowerCase();
            String expected = expectedDataType.toLowerCase().replaceAll("\\s+", "");
            if (ft.replaceAll("\\s+", "").equals(expected)
                    || dt.replaceAll("\\s+", "").equals(expected)) {
                found = true;
                break;
            }
        }
        assertTrue(found,
                testLabel + ": no infoItem with fieldType/dataType='" + expectedDataType + "' found in response");
    }

    // -----------------------------------------------------------------------
    // Field type consistency across step types
    // -----------------------------------------------------------------------

    /**
     * Supplies (testLabel, prompt, query, expectedDataType) tuples that verify the
     * same field type name is used consistently across Ask A Person and ManageInfo.
     *
     * @return stream of arguments for {@link #fieldTypeNameConsistentAcrossStepTypes}
     */
    static Stream<Arguments> crossStepTypeConsistencyCases() {
        return Stream.of(
                Arguments.of(
                        "Text — Ask A Person vs ManageInfo",
                        AskAPersonPrompt.get(
                                TestQueryBuilder.varsEmpty(),
                                TestQueryBuilder.optionsStandardRoles(),
                                "Ask the user for a Text field called description with Submit and Cancel paths"
                        ),
                        ManageInfoPrompt.get(
                                TestQueryBuilder.varsEmpty(),
                                new HashMap<>(),
                                "Create a Text variable called description"
                        ),
                        "Text"
                ),
                Arguments.of(
                        "Number — Ask A Person vs ManageInfo",
                        AskAPersonPrompt.get(
                                TestQueryBuilder.varsEmpty(),
                                TestQueryBuilder.optionsStandardRoles(),
                                "Ask the user for a Number field called quantity with Continue and Cancel paths"
                        ),
                        ManageInfoPrompt.get(
                                TestQueryBuilder.varsEmpty(),
                                new HashMap<>(),
                                "Create a Number variable called quantity"
                        ),
                        "Number"
                )
        );
    }

    /**
     * Verifies that a field type name requested by the user appears identically in
     * both Ask A Person and ManageInfo generation outputs.
     * This guards against prompt changes that rename types in one step but not another.
     *
     * @param testLabel          human-readable scenario name
     * @param askAPersonPrompt   the Ask A Person generation prompt
     * @param manageInfoPrompt   the ManageInfo generation prompt
     * @param expectedDataType   the expected type name (must match in both outputs)
     * @throws Exception if either LLM call fails
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("crossStepTypeConsistencyCases")
    @DisplayName("Field type names should be consistent between Ask A Person and ManageInfo")
    void fieldTypeNameConsistentAcrossStepTypes(
            String testLabel,
            String askAPersonPrompt,
            String manageInfoPrompt,
            String expectedDataType) throws Exception {

        LOGGER.info("Running: {} — expecting '{}' in both step types", testLabel, expectedDataType);

        // Check Ask A Person
        String rawAap = callLlm(askAPersonPrompt, null);
        JsonNode aapNode = parseJson(rawAap, testLabel + " AskAPerson");
        logResponse(testLabel + " AskAPerson", aapNode);
        assertVariablesNonEmpty(aapNode, testLabel + " AskAPerson");
        assertVariableDataTypePresent(aapNode, testLabel + " AskAPerson", expectedDataType);

        // Check ManageInfo
        String rawMi = callLlm(manageInfoPrompt, null);
        JsonNode miNode = parseJson(rawMi, testLabel + " ManageInfo");
        logResponse(testLabel + " ManageInfo", miNode);
        assertManageInfoItems(miNode, testLabel + " ManageInfo");

        JsonNode items = miNode.get("infoItems");
        boolean found = false;
        for (JsonNode item : items) {
            String ft = item.path("fieldType").asText("").toLowerCase();
            String dt = item.path("dataType").asText("").toLowerCase();
            if (ft.equals(expectedDataType.toLowerCase()) || dt.equals(expectedDataType.toLowerCase())) {
                found = true;
                break;
            }
        }
        assertTrue(found,
                testLabel + " ManageInfo: no infoItem with type '" + expectedDataType + "' found");
    }

    // -----------------------------------------------------------------------
    // Private helper
    // -----------------------------------------------------------------------

    private static void assertTrue(boolean condition, String message) {
        org.junit.jupiter.api.Assertions.assertTrue(condition, message);
    }
}
