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
import app.krista.extensions.ai.studio_ai.prompts.AskASystemPrompt;
import app.krista.extensions.ai.studio_ai.prompts.InformAPersonPrompt;
import app.krista.extensions.ai.studio_ai.prompts.LoopPrompt;
import app.krista.extensions.ai.studio_ai.prompts.MakeADecisionPrompt;
import app.krista.extensions.ai.studio_ai.prompts.ManageInfoPrompt;
import app.krista.extensions.ai.studio_ai.prompts.PersonMakesARequestPrompt;
import app.krista.extensions.ai.studio_ai.prompts.SystemTriggerPrompt;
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
 * Regression tests for Phase 2 (Generation) prompts across all 8 step types.
 *
 * <p><strong>What is tested:</strong></p>
 * <ul>
 *   <li>Every step type's generation prompt produces valid, parseable JSON</li>
 *   <li>Step-type-specific required keys are present in the output</li>
 *   <li>Variable arrays contain entries with {@code name} and {@code dataType} fields</li>
 *   <li>ManageInfo responses contain a non-empty {@code infoItems} array</li>
 *   <li>Make A Decision and Loop responses contain branching/iteration structures</li>
 *   <li>Ask A System and System Trigger carry request-related fields</li>
 * </ul>
 *
 * <p>Tests use the generation prompts directly (not via PromptProviderFactory) so
 * that a regression in prompt building is caught independently of the factory routing.</p>
 *
 * <p><strong>How to run:</strong></p>
 * <pre>
 * ./gradlew test -Dgroups=regression
 * </pre>
 */
@Tag("regression")
@Disabled("Regression tests make real LLM API calls — enable manually or via CI flag")
@DisplayName("Generation Regression Tests — Phase 2 across all step types")
class GenerationRegressionTest extends RegressionTestBase {

    @BeforeAll
    static void setUpSuite() {
        initServices();
    }

    // -----------------------------------------------------------------------
    // Ask A Person — generation
    // -----------------------------------------------------------------------

    /**
     * Supplies (testLabel, prompt, query) tuples for Ask A Person generation scenarios.
     * Each entry exercises a distinct aspect of the generation prompt.
     *
     * @return stream of arguments for {@link #askAPersonGenerationShape}
     */
    static Stream<Arguments> askAPersonGenerationCases() {
        List<AIContextVariable> vars = TestQueryBuilder.varsBasic();
        Map<String, Object> roles = TestQueryBuilder.optionsStandardRoles();

        return Stream.of(
                Arguments.of(
                        "AskAPerson — simple text field",
                        AskAPersonPrompt.get(vars, roles, TestQueryBuilder.queryAskAPersonGenText()),
                        TestQueryBuilder.queryAskAPersonGenText()
                ),
                Arguments.of(
                        "AskAPerson — number with min value",
                        AskAPersonPrompt.get(vars, roles, TestQueryBuilder.queryAskAPersonGenNumberWithMin()),
                        TestQueryBuilder.queryAskAPersonGenNumberWithMin()
                ),
                Arguments.of(
                        "AskAPerson — multiple field types",
                        AskAPersonPrompt.get(TestQueryBuilder.varsDiverseTypes(), roles,
                                "Ask the user for their name, email, phone, birth date, and preference (Pick One) with Submit and Cancel paths"),
                        "Ask the user for their name, email, phone, birth date, and preference (Pick One) with Submit and Cancel paths"
                ),
                Arguments.of(
                        "AskAPerson — approval flow",
                        AskAPersonPrompt.get(vars, roles,
                                "Ask the manager to approve or reject this expense report"),
                        "Ask the manager to approve or reject this expense report"
                )
        );
    }

    /**
     * Verifies that Ask A Person generation produces JSON with the required structural
     * shape: {@code variables}, {@code message}, {@code roles}, {@code paths}, and {@code title}.
     *
     * @param testLabel the scenario name for failure messages
     * @param prompt    the fully-rendered generation prompt (user message for single-turn call)
     * @param query     the query embedded in the prompt (used for logging context)
     * @throws Exception if the LLM call fails
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("askAPersonGenerationCases")
    @DisplayName("Ask A Person generation should produce correct JSON structure")
    void askAPersonGenerationShape(String testLabel, String prompt, String query) throws Exception {
        LOGGER.info("Running: {}", testLabel);

        String raw = callLlm(prompt, null);
        JsonNode node = parseJson(raw, testLabel);

        logResponse(testLabel, node);
        assertAskAPersonShape(node, testLabel);
        assertVariablesArray(node, testLabel);
    }

    // -----------------------------------------------------------------------
    // Inform A Person — generation
    // -----------------------------------------------------------------------

    /**
     * Supplies (testLabel, prompt, query) tuples for Inform A Person generation scenarios.
     *
     * @return stream of arguments for {@link #informAPersonGenerationShape}
     */
    static Stream<Arguments> informAPersonGenerationCases() {
        List<AIContextVariable> vars = TestQueryBuilder.varsBasic();
        Map<String, Object> roles = TestQueryBuilder.optionsStandardRoles();

        return Stream.of(
                Arguments.of(
                        "InformAPerson — simple notification",
                        InformAPersonPrompt.get(vars, roles, "Inform the customer that their order has been shipped"),
                        "Inform the customer that their order has been shipped"
                ),
                Arguments.of(
                        "InformAPerson — multi-variable notification",
                        InformAPersonPrompt.get(TestQueryBuilder.varsDiverseTypes(), roles,
                                "Inform the agent of the customer name, contact email, and order total"),
                        "Inform the agent of the customer name, contact email, and order total"
                )
        );
    }

    /**
     * Verifies that Inform A Person generation produces JSON with the required
     * structural shape: {@code message}, {@code roles}, and {@code title}.
     *
     * @param testLabel the scenario name
     * @param prompt    the fully-rendered generation prompt
     * @param query     the query for logging
     * @throws Exception if the LLM call fails
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("informAPersonGenerationCases")
    @DisplayName("Inform A Person generation should produce correct JSON structure")
    void informAPersonGenerationShape(String testLabel, String prompt, String query) throws Exception {
        LOGGER.info("Running: {}", testLabel);

        String raw = callLlm(prompt, null);
        JsonNode node = parseJson(raw, testLabel);

        logResponse(testLabel, node);
        assertInformAPersonShape(node, testLabel);
    }

    // -----------------------------------------------------------------------
    // Manage Information — generation
    // -----------------------------------------------------------------------

    /**
     * Supplies (testLabel, prompt) tuples for ManageInfo generation scenarios.
     * Covers FIELD_CONTEXT, AI_ASSIST, and entity creation cases.
     *
     * @return stream of arguments for {@link #manageInfoGenerationShape}
     */
    static Stream<Arguments> manageInfoGenerationCases() {
        List<AIContextVariable> vars = TestQueryBuilder.varsBasic();
        List<AIContextVariable> calcVars = TestQueryBuilder.varsForCalculation();
        Map<String, Object> emptyOptions = new HashMap<>();

        return Stream.of(
                Arguments.of(
                        "ManageInfo — FIELD_CONTEXT: set status",
                        ManageInfoPrompt.get(vars, emptyOptions, TestQueryBuilder.queryManageInfoCreate()),
                        TestQueryBuilder.queryManageInfoCreate()
                ),
                Arguments.of(
                        "ManageInfo — AI_ASSIST: calculate discount",
                        ManageInfoPrompt.get(calcVars, emptyOptions, TestQueryBuilder.queryManageInfoAiAssist()),
                        TestQueryBuilder.queryManageInfoAiAssist()
                ),
                Arguments.of(
                        "ManageInfo — multiple variables",
                        ManageInfoPrompt.get(TestQueryBuilder.varsDiverseTypes(), emptyOptions,
                                "Set fullName to the concatenation of firstName and lastName, set isActive to true"),
                        "Set fullName to the concatenation of firstName and lastName, set isActive to true"
                )
        );
    }

    /**
     * Verifies that ManageInfo generation produces JSON with a non-empty
     * {@code infoItems} array where each item has at least a type field.
     *
     * @param testLabel the scenario name
     * @param prompt    the fully-rendered generation prompt
     * @param query     the query for logging
     * @throws Exception if the LLM call fails
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("manageInfoGenerationCases")
    @DisplayName("ManageInfo generation should produce infoItems array")
    void manageInfoGenerationShape(String testLabel, String prompt, String query) throws Exception {
        LOGGER.info("Running: {}", testLabel);

        String raw = callLlm(prompt, null);
        JsonNode node = parseJson(raw, testLabel);

        logResponse(testLabel, node);
        assertManageInfoItems(node, testLabel);
    }

    // -----------------------------------------------------------------------
    // Make A Decision — generation
    // -----------------------------------------------------------------------

    /**
     * Supplies (testLabel, prompt) tuples for Make A Decision generation scenarios.
     *
     * @return stream of arguments for {@link #makeADecisionGenerationShape}
     */
    static Stream<Arguments> makeADecisionGenerationCases() {
        List<AIContextVariable> vars = TestQueryBuilder.varsBasic();
        Map<String, Object> options = new HashMap<>();

        return Stream.of(
                Arguments.of(
                        "MakeADecision — simple boolean branch",
                        MakeADecisionPrompt.get(vars, options,
                                "If isActive equals true go to Active path, otherwise go to Inactive path"),
                        "If isActive equals true go to Active path, otherwise go to Inactive path"
                ),
                Arguments.of(
                        "MakeADecision — numeric threshold",
                        MakeADecisionPrompt.get(vars, options,
                                TestQueryBuilder.queryMakeADecisionSimple()),
                        TestQueryBuilder.queryMakeADecisionSimple()
                ),
                Arguments.of(
                        "MakeADecision — three-way branch",
                        MakeADecisionPrompt.get(vars, options,
                                "If priority is High go to Urgent, if Medium go to Standard, otherwise go to Backlog"),
                        "If priority is High go to Urgent, if Medium go to Standard, otherwise go to Backlog"
                )
        );
    }

    /**
     * Verifies that Make A Decision generation produces valid JSON with a
     * branching/conditions structure.
     *
     * @param testLabel the scenario name
     * @param prompt    the fully-rendered generation prompt
     * @param query     the query for logging
     * @throws Exception if the LLM call fails
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("makeADecisionGenerationCases")
    @DisplayName("Make A Decision generation should produce branching structure")
    void makeADecisionGenerationShape(String testLabel, String prompt, String query) throws Exception {
        LOGGER.info("Running: {}", testLabel);

        String raw = callLlm(prompt, null);
        JsonNode node = parseJson(raw, testLabel);

        logResponse(testLabel, node);
        assertMakeADecisionShape(node, testLabel);
    }

    // -----------------------------------------------------------------------
    // Loop — generation
    // -----------------------------------------------------------------------

    /**
     * Supplies (testLabel, prompt) tuples for Loop generation scenarios.
     *
     * @return stream of arguments for {@link #loopGenerationShape}
     */
    static Stream<Arguments> loopGenerationCases() {
        List<AIContextVariable> vars = TestQueryBuilder.varsWithList();
        Map<String, Object> options = new HashMap<>();

        return Stream.of(
                Arguments.of(
                        "Loop — iterate over list",
                        LoopPrompt.get(vars, options, TestQueryBuilder.queryLoopSimple()),
                        TestQueryBuilder.queryLoopSimple()
                ),
                Arguments.of(
                        "Loop — count-based loop",
                        LoopPrompt.get(vars, options,
                                "Loop 10 times and execute the processing step on each iteration"),
                        "Loop 10 times and execute the processing step on each iteration"
                )
        );
    }

    /**
     * Verifies that Loop generation produces valid JSON with iteration-related fields.
     *
     * @param testLabel the scenario name
     * @param prompt    the fully-rendered generation prompt
     * @param query     the query for logging
     * @throws Exception if the LLM call fails
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("loopGenerationCases")
    @DisplayName("Loop generation should produce iteration structure")
    void loopGenerationShape(String testLabel, String prompt, String query) throws Exception {
        LOGGER.info("Running: {}", testLabel);

        String raw = callLlm(prompt, null);
        JsonNode node = parseJson(raw, testLabel);

        logResponse(testLabel, node);
        assertLoopShape(node, testLabel);
    }

    // -----------------------------------------------------------------------
    // Ask A System — generation
    // -----------------------------------------------------------------------

    /**
     * Supplies (testLabel, prompt) tuples for Ask A System generation scenarios.
     *
     * @return stream of arguments for {@link #askASystemGenerationShape}
     */
    static Stream<Arguments> askASystemGenerationCases() {
        List<AIContextVariable> vars = TestQueryBuilder.varsBasic();
        Map<String, Object> options = TestQueryBuilder.optionsEmptyRequests();

        return Stream.of(
                Arguments.of(
                        "AskASystem — basic CRM lookup",
                        AskASystemPrompt.get(vars, options, TestQueryBuilder.queryAskASystemSimple()),
                        TestQueryBuilder.queryAskASystemSimple()
                ),
                Arguments.of(
                        "AskASystem — multi-field response",
                        AskASystemPrompt.get(vars, options,
                                "Retrieve the customer record including name, email, tier, and last order date"),
                        "Retrieve the customer record including name, email, tier, and last order date"
                )
        );
    }

    /**
     * Verifies that Ask A System generation produces valid JSON with request-related fields.
     *
     * @param testLabel the scenario name
     * @param prompt    the fully-rendered generation prompt
     * @param query     the query for logging
     * @throws Exception if the LLM call fails
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("askASystemGenerationCases")
    @DisplayName("Ask A System generation should produce request structure")
    void askASystemGenerationShape(String testLabel, String prompt, String query) throws Exception {
        LOGGER.info("Running: {}", testLabel);

        String raw = callLlm(prompt, null);
        JsonNode node = parseJson(raw, testLabel);

        logResponse(testLabel, node);
        assertAskASystemShape(node, testLabel);
    }

    // -----------------------------------------------------------------------
    // System Trigger — generation
    // -----------------------------------------------------------------------

    /**
     * Supplies (testLabel, prompt) tuples for System Trigger generation scenarios.
     *
     * @return stream of arguments for {@link #systemTriggerGenerationShape}
     */
    static Stream<Arguments> systemTriggerGenerationCases() {
        List<AIContextVariable> vars = TestQueryBuilder.varsEmpty();
        Map<String, Object> options = TestQueryBuilder.optionsEmptyRequests();

        return Stream.of(
                Arguments.of(
                        "SystemTrigger — order received",
                        SystemTriggerPrompt.get(vars, options, TestQueryBuilder.querySystemTriggerSimple()),
                        TestQueryBuilder.querySystemTriggerSimple()
                ),
                Arguments.of(
                        "SystemTrigger — scheduled trigger",
                        SystemTriggerPrompt.get(vars, options,
                                "Trigger every Monday at 8 AM to run the weekly report"),
                        "Trigger every Monday at 8 AM to run the weekly report"
                )
        );
    }

    /**
     * Verifies that System Trigger generation produces valid JSON with trigger-related fields.
     *
     * @param testLabel the scenario name
     * @param prompt    the fully-rendered generation prompt
     * @param query     the query for logging
     * @throws Exception if the LLM call fails
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("systemTriggerGenerationCases")
    @DisplayName("System Trigger generation should produce trigger structure")
    void systemTriggerGenerationShape(String testLabel, String prompt, String query) throws Exception {
        LOGGER.info("Running: {}", testLabel);

        String raw = callLlm(prompt, null);
        JsonNode node = parseJson(raw, testLabel);

        logResponse(testLabel, node);
        assertSystemTriggerShape(node, testLabel);
    }

    // -----------------------------------------------------------------------
    // Person Makes A Request — generation
    // -----------------------------------------------------------------------

    /**
     * Supplies (testLabel, prompt) tuples for Person Makes A Request generation scenarios.
     *
     * @return stream of arguments for {@link #personMakesRequestGenerationShape}
     */
    static Stream<Arguments> personMakesRequestGenerationCases() {
        List<AIContextVariable> vars = TestQueryBuilder.varsBasic();
        Map<String, Object> options = TestQueryBuilder.optionsStandardRoles();

        return Stream.of(
                Arguments.of(
                        "PersonMakesRequest — vacation request",
                        PersonMakesARequestPrompt.get(vars, options,
                                TestQueryBuilder.queryPersonMakesRequestSimple()),
                        TestQueryBuilder.queryPersonMakesRequestSimple()
                ),
                Arguments.of(
                        "PersonMakesRequest — expense report",
                        PersonMakesARequestPrompt.get(TestQueryBuilder.varsDiverseTypes(), options,
                                "Allow the user to submit an expense report with date, amount, and description"),
                        "Allow the user to submit an expense report with date, amount, and description"
                )
        );
    }

    /**
     * Verifies that Person Makes A Request generation produces valid JSON with
     * a variables array and title.
     *
     * @param testLabel the scenario name
     * @param prompt    the fully-rendered generation prompt
     * @param query     the query for logging
     * @throws Exception if the LLM call fails
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("personMakesRequestGenerationCases")
    @DisplayName("Person Makes A Request generation should produce correct structure")
    void personMakesRequestGenerationShape(String testLabel, String prompt, String query) throws Exception {
        LOGGER.info("Running: {}", testLabel);

        String raw = callLlm(prompt, null);
        JsonNode node = parseJson(raw, testLabel);

        logResponse(testLabel, node);
        assertPersonMakesRequestShape(node, testLabel);
    }
}
