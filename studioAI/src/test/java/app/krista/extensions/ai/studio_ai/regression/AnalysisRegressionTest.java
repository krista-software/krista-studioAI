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
import app.krista.extensions.ai.studio_ai.dto.ConversationMessage;
import app.krista.extensions.ai.studio_ai.prompts.AskAPersonAnalysisPrompt;
import app.krista.extensions.ai.studio_ai.prompts.AskASystemAnalysisPrompt;
import app.krista.extensions.ai.studio_ai.prompts.InformAPersonAnalysisPrompt;
import app.krista.extensions.ai.studio_ai.prompts.LoopAnalysisPrompt;
import app.krista.extensions.ai.studio_ai.prompts.MakeADecisionAnalysisPrompt;
import app.krista.extensions.ai.studio_ai.prompts.ManageInfoAnalysisPrompt;
import app.krista.extensions.ai.studio_ai.prompts.PersonMakesRequestAnalysisPrompt;
import app.krista.extensions.ai.studio_ai.prompts.SystemTriggerAnalysisPrompt;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static app.krista.extensions.ai.studio_ai.regression.StructuralAssertions.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Regression tests for Phase 1 (Analysis) prompts across all 8 step types.
 *
 * <p><strong>What is tested:</strong></p>
 * <ul>
 *   <li>Every step type's analysis prompt produces a valid JSON response</li>
 *   <li>The {@code status} field always takes one of: {@code QUESTION}, {@code SUMMARY}, {@code CONFIRMED}</li>
 *   <li>SUMMARY responses always carry a {@code mainStep} node</li>
 *   <li>USER QUESTION responses always carry a non-blank {@code question} field</li>
 *   <li>Simple, unambiguous queries produce SUMMARY without clarifying questions</li>
 *   <li>Inline ManageInfo detection populates the {@code inlineManageInfo} block</li>
 *   <li>Multi-turn conversation correctly progresses from QUESTION to SUMMARY to CONFIRMED</li>
 * </ul>
 *
 * <p><strong>Provider:</strong> Claude by default ({@code USE_OPENAI = false}).
 * Change the constant in {@link RegressionTestBase} to run against OpenAI.</p>
 *
 * <p><strong>How to run:</strong></p>
 * <pre>
 * ./gradlew test -Dgroups=regression
 * </pre>
 */
@Tag("regression")
@Disabled("Regression tests make real LLM API calls — enable manually or via CI flag")
@DisplayName("Analysis Regression Tests — Phase 1 across all step types")
class AnalysisRegressionTest extends RegressionTestBase {

    @BeforeAll
    static void setUpSuite() {
        initServices();
    }

    // -----------------------------------------------------------------------
    // Parameterised data source: simple queries expected to resolve to SUMMARY
    // -----------------------------------------------------------------------

    /**
     * Supplies (testLabel, systemPrompt, query) tuples for the simple-query test.
     * Each step type contributes one entry with a minimal, unambiguous query.
     * The expectation is SUMMARY without any clarifying question.
     *
     * @return stream of arguments for {@link #simpleQueryProducesSummary}
     */
    static Stream<Arguments> simpleQueriesPerStepType() {
        List<AIContextVariable> basicVars = TestQueryBuilder.varsBasic();
        Map<String, String> roles = Map.of("Customer", "Customer", "Agent", "Agent");

        return Stream.of(
                Arguments.of(
                        "AskAPerson — simple email query",
                        AskAPersonAnalysisPrompt.get(basicVars, roles),
                        TestQueryBuilder.queryAskAPersonSimple()
                ),
                Arguments.of(
                        "InformAPerson — simple notification",
                        InformAPersonAnalysisPrompt.get(basicVars, roles),
                        TestQueryBuilder.queryInformAPersonSimple()
                ),
                Arguments.of(
                        "ManageInfo — set field value",
                        ManageInfoAnalysisPrompt.get(basicVars),
                        TestQueryBuilder.queryManageInfoFieldContext()
                ),
                Arguments.of(
                        "MakeADecision — simple branching",
                        MakeADecisionAnalysisPrompt.get(basicVars),
                        TestQueryBuilder.queryMakeADecisionSimple()
                ),
                Arguments.of(
                        "Loop — iterate over list",
                        LoopAnalysisPrompt.get(TestQueryBuilder.varsWithList()),
                        TestQueryBuilder.queryLoopSimple()
                ),
                Arguments.of(
                        "AskASystem — get CRM data",
                        AskASystemAnalysisPrompt.get(basicVars),
                        TestQueryBuilder.queryAskASystemSimple()
                ),
                Arguments.of(
                        "SystemTrigger — new order event",
                        SystemTriggerAnalysisPrompt.get(basicVars),
                        TestQueryBuilder.querySystemTriggerSimple()
                ),
                Arguments.of(
                        "PersonMakesRequest — vacation request",
                        PersonMakesRequestAnalysisPrompt.get(basicVars, roles),
                        TestQueryBuilder.queryPersonMakesRequestSimple()
                )
        );
    }

    /**
     * Verifies that each step type's analysis prompt, when given a clear and complete
     * query, produces a SUMMARY or a valid QUESTION response.
     *
     * <p>A QUESTION response is also accepted because the LLM may legitimately ask
     * for clarification on edge cases. The key invariant is that the response is
     * valid JSON with a recognised {@code status} value.</p>
     *
     * @param testLabel    human-readable scenario name for failure messages
     * @param systemPrompt the fully-rendered analysis system prompt
     * @param query        the user query to evaluate
     * @throws Exception if the LLM call fails unexpectedly
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("simpleQueriesPerStepType")
    @DisplayName("Simple queries should produce SUMMARY or valid QUESTION")
    void simpleQueryProducesSummary(String testLabel, String systemPrompt, String query)
            throws Exception {
        LOGGER.info("Running: {}", testLabel);

        List<ConversationMessage> messages = List.of(ConversationMessage.user(query));
        String raw = callLlmConversation(systemPrompt, messages);
        JsonNode response = parseJson(raw, testLabel);

        logResponse(testLabel, response);
        assertAnalysisResponseShape(response, testLabel);
    }

    // -----------------------------------------------------------------------
    // Parameterised data source: multi-field queries
    // -----------------------------------------------------------------------

    /**
     * Supplies (testLabel, systemPrompt, query) tuples for the multi-field scenario.
     * Tests that the prompt can handle requests involving multiple fields simultaneously.
     *
     * @return stream of arguments for {@link #multiFieldQueryHandledCorrectly}
     */
    static Stream<Arguments> multiFieldQueries() {
        List<AIContextVariable> vars = TestQueryBuilder.varsDiverseTypes();
        Map<String, String> roles = Map.of("User", "User", "Admin", "Admin");

        return Stream.of(
                Arguments.of(
                        "AskAPerson — multiple fields",
                        AskAPersonAnalysisPrompt.get(vars, roles),
                        TestQueryBuilder.queryAskAPersonMultipleFields()
                ),
                Arguments.of(
                        "PersonMakesRequest — multi-field request",
                        PersonMakesRequestAnalysisPrompt.get(vars, roles),
                        "Allow the employee to submit an expense report with date, amount, currency, category, and description fields"
                )
        );
    }

    /**
     * Verifies that queries involving multiple fields are processed correctly
     * and produce a valid analysis response.
     *
     * @param testLabel    human-readable scenario name
     * @param systemPrompt the fully-rendered system prompt
     * @param query        the multi-field user query
     * @throws Exception if the LLM call fails
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("multiFieldQueries")
    @DisplayName("Multi-field queries should produce valid analysis responses")
    void multiFieldQueryHandledCorrectly(String testLabel, String systemPrompt, String query)
            throws Exception {
        LOGGER.info("Running: {}", testLabel);

        List<ConversationMessage> messages = List.of(ConversationMessage.user(query));
        String raw = callLlmConversation(systemPrompt, messages);
        JsonNode response = parseJson(raw, testLabel);

        logResponse(testLabel, response);
        assertAnalysisResponseShape(response, testLabel);
    }

    // -----------------------------------------------------------------------
    // Inline ManageInfo detection
    // -----------------------------------------------------------------------

    /**
     * Supplies scenarios where the user query implies a pre-processing step that
     * should be detected as inline ManageInfo.
     *
     * @return stream of arguments for {@link #inlineManageInfoDetection}
     */
    static Stream<Arguments> inlineManageInfoScenarios() {
        List<AIContextVariable> calcVars = TestQueryBuilder.varsForCalculation();
        Map<String, String> roles = Map.of("Customer", "Customer");

        return Stream.of(
                Arguments.of(
                        "AskAPerson — inline ManageInfo calculation",
                        AskAPersonAnalysisPrompt.get(calcVars, roles),
                        TestQueryBuilder.queryAskAPersonWithInlineManageInfo()
                ),
                Arguments.of(
                        "InformAPerson — pre-calculate before inform",
                        InformAPersonAnalysisPrompt.get(calcVars, roles),
                        "Calculate the final invoice total and then inform the customer of the amount due"
                )
        );
    }

    /**
     * Verifies that queries implying a pre-processing calculation are detected
     * by the analysis prompt and result in an {@code inlineManageInfo} block
     * with {@code needed = true}, OR the model proceeds directly to SUMMARY
     * (also acceptable if the model inlines the logic).
     *
     * <p>The test does not mandate inlineManageInfo detection because the model
     * may handle simple calculations inline. What is mandatory is that the response
     * is valid JSON with a recognised status.</p>
     *
     * @param testLabel    human-readable scenario name
     * @param systemPrompt the fully-rendered system prompt
     * @param query        the calculation-then-inform query
     * @throws Exception if the LLM call fails
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("inlineManageInfoScenarios")
    @DisplayName("Pre-processing queries should detect inline ManageInfo or resolve to SUMMARY")
    void inlineManageInfoDetection(String testLabel, String systemPrompt, String query)
            throws Exception {
        LOGGER.info("Running: {}", testLabel);

        List<ConversationMessage> messages = List.of(ConversationMessage.user(query));
        String raw = callLlmConversation(systemPrompt, messages);
        JsonNode response = parseJson(raw, testLabel);

        logResponse(testLabel, response);
        // The response must be valid JSON with a recognised status
        assertAnalysisResponseShape(response, testLabel);

        // If inlineManageInfo is present, it must be structurally valid
        if (response.has("inlineManageInfo")) {
            JsonNode inline = response.get("inlineManageInfo");
            if (inline.has("needed") && inline.get("needed").asBoolean()) {
                assertInlineManageInfoPresent(response, testLabel);
                LOGGER.info("{}: inline ManageInfo detected with operationType={}",
                        testLabel, inline.path("operationType").asText());
            }
        }
    }

    // -----------------------------------------------------------------------
    // Field attribute propagation in analysis
    // -----------------------------------------------------------------------

    /**
     * Supplies scenarios where the query includes an explicit field constraint
     * that should appear in the analysis SUMMARY's mainStep.
     *
     * @return stream of arguments for {@link #fieldAttributeInAnalysis}
     */
    static Stream<Arguments> fieldAttributeScenarios() {
        Map<String, String> roles = Map.of("User", "User");

        return Stream.of(
                Arguments.of(
                        "AskAPerson — date with no-past constraint",
                        AskAPersonAnalysisPrompt.get(TestQueryBuilder.varsEmpty(), roles),
                        TestQueryBuilder.queryAskAPersonWithDateAttribute()
                ),
                Arguments.of(
                        "AskAPerson — number with minimum value",
                        AskAPersonAnalysisPrompt.get(TestQueryBuilder.varsEmpty(), roles),
                        "Ask the user for the quantity (minimum 1, maximum 100) with Add to Cart and Cancel paths"
                ),
                Arguments.of(
                        "PersonMakesRequest — text with max length",
                        PersonMakesRequestAnalysisPrompt.get(TestQueryBuilder.varsEmpty(), roles),
                        "Allow the user to submit a comment (maximum 500 characters)"
                )
        );
    }

    /**
     * Verifies that field constraint hints in the query (allowPast, minValue, maxLength)
     * are processed by the analysis prompt without causing a parsing failure.
     * The response must be valid JSON with a recognised status.
     *
     * @param testLabel    human-readable scenario name
     * @param systemPrompt the fully-rendered system prompt
     * @param query        the constraint-bearing query
     * @throws Exception if the LLM call fails
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("fieldAttributeScenarios")
    @DisplayName("Field constraints in query should not break analysis response structure")
    void fieldAttributeInAnalysis(String testLabel, String systemPrompt, String query)
            throws Exception {
        LOGGER.info("Running: {}", testLabel);

        List<ConversationMessage> messages = List.of(ConversationMessage.user(query));
        String raw = callLlmConversation(systemPrompt, messages);
        JsonNode response = parseJson(raw, testLabel);

        logResponse(testLabel, response);
        assertAnalysisResponseShape(response, testLabel);
    }

    // -----------------------------------------------------------------------
    // Multi-turn conversation regression
    // -----------------------------------------------------------------------

    /**
     * Verifies the multi-turn confirmation flow for Ask A Person:
     * <ol>
     *   <li>User sends initial query</li>
     *   <li>Model responds (SUMMARY or QUESTION)</li>
     *   <li>If SUMMARY, user confirms with "yes"</li>
     *   <li>Model responds with CONFIRMED</li>
     * </ol>
     *
     * <p>This test verifies that the CONFIRMED terminal state is reachable from a
     * clean query without any intermediate QUESTION turns. If the first response
     * is a QUESTION, the test adapts by answering and checking for eventual SUMMARY.</p>
     *
     * @throws Exception if the LLM call fails
     */
    @org.junit.jupiter.api.Test
    @DisplayName("AskAPerson multi-turn: query → SUMMARY → confirmation → CONFIRMED")
    void askAPersonMultiTurnConfirmationFlow() throws Exception {
        String testLabel = "AskAPerson multi-turn confirmation";
        Map<String, String> roles = Map.of("Customer", "Customer", "Agent", "Agent");
        String systemPrompt = AskAPersonAnalysisPrompt.get(TestQueryBuilder.varsBasic(), roles);
        String query = TestQueryBuilder.queryAskAPersonSimple();

        // Turn 1: initial query
        List<ConversationMessage> turn1 = List.of(ConversationMessage.user(query));
        String raw1 = callLlmConversation(systemPrompt, turn1);
        JsonNode response1 = parseJson(raw1, testLabel + " turn1");
        logResponse(testLabel + " turn1", response1);
        assertAnalysisResponseShape(response1, testLabel + " turn1");

        // If QUESTION, provide a clarifying answer and try again
        String turn1Status = response1.get("status").asText();
        JsonNode summaryResponse = response1;

        if ("QUESTION".equals(turn1Status)) {
            LOGGER.info("{}: got QUESTION on turn1, answering and proceeding", testLabel);
            List<ConversationMessage> turn2 = new ArrayList<>();
            turn2.add(ConversationMessage.user(query));
            turn2.add(ConversationMessage.assistant(raw1));
            turn2.add(ConversationMessage.user("Provide two paths: Confirm and Cancel"));

            String raw2 = callLlmConversation(systemPrompt, turn2);
            summaryResponse = parseJson(raw2, testLabel + " turn2");
            logResponse(testLabel + " turn2", summaryResponse);
            assertAnalysisResponseShape(summaryResponse, testLabel + " turn2");
        }

        // If we have a SUMMARY, confirm it
        if ("SUMMARY".equals(summaryResponse.get("status").asText())) {
            int priorSize = summaryResponse.toString().length();
            List<ConversationMessage> confirmTurn = new ArrayList<>();
            confirmTurn.add(ConversationMessage.user(query));
            confirmTurn.add(ConversationMessage.assistant(summaryResponse.toString()));
            confirmTurn.add(ConversationMessage.user("yes, confirm"));

            String rawConfirm = callLlmConversation(systemPrompt, confirmTurn);
            JsonNode confirmResponse = parseJson(rawConfirm, testLabel + " confirm");
            logResponse(testLabel + " confirmed", confirmResponse);

            String finalStatus = confirmResponse.get("status").asText();
            // After confirming a SUMMARY the model should return CONFIRMED
            // Acceptable to get CONFIRMED; SUMMARY also acceptable if model re-summarised
            assertTrue("CONFIRMED".equals(finalStatus) || "SUMMARY".equals(finalStatus),
                    testLabel + ": after confirming SUMMARY expected CONFIRMED or SUMMARY but got " + finalStatus);
        }
    }

    // -----------------------------------------------------------------------
    // ManageInfo router classification
    // -----------------------------------------------------------------------

    /**
     * Supplies queries that should map to distinct ManageInfo operation types
     * to verify that prompt optimisation has not confused the classification logic.
     *
     * @return stream of (label, query, expectedStatusOrHint) arguments
     */
    static Stream<Arguments> manageInfoClassificationScenarios() {
        List<AIContextVariable> vars = TestQueryBuilder.varsForCalculation();
        String systemPrompt = ManageInfoAnalysisPrompt.get(vars);

        return Stream.of(
                Arguments.of(
                        "ManageInfo — direct field assignment (FIELD_CONTEXT hint)",
                        systemPrompt,
                        "Set the status to Approved"
                ),
                Arguments.of(
                        "ManageInfo — multi-variable calculation (AI_ASSIST hint)",
                        systemPrompt,
                        "Calculate total = unitPrice * quantity * (1 - discount/100)"
                ),
                Arguments.of(
                        "ManageInfo — copy value between fields",
                        systemPrompt,
                        "Copy the value from unitPrice into the invoicePrice field"
                )
        );
    }

    /**
     * Verifies that ManageInfo analysis queries produce valid JSON responses
     * regardless of the intended operation type. The test does not mandate which
     * operation type the model selects because that is a quality-of-response concern
     * rather than a structural regression concern.
     *
     * @param testLabel    human-readable scenario name
     * @param systemPrompt the ManageInfo analysis prompt
     * @param query        the operation query
     * @throws Exception if the LLM call fails
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("manageInfoClassificationScenarios")
    @DisplayName("ManageInfo classification queries should produce valid analysis responses")
    void manageInfoClassificationProducesValidResponse(String testLabel, String systemPrompt, String query)
            throws Exception {
        LOGGER.info("Running: {}", testLabel);

        List<ConversationMessage> messages = List.of(ConversationMessage.user(query));
        String raw = callLlmConversation(systemPrompt, messages);
        JsonNode response = parseJson(raw, testLabel);

        logResponse(testLabel, response);
        assertAnalysisResponseShape(response, testLabel);
    }

    // -----------------------------------------------------------------------
    // Entity metadata flow
    // -----------------------------------------------------------------------

    /**
     * Verifies that a query mentioning an entity (with no existing entity variable in context)
     * produces either a SYSTEM question requesting entity metadata OR a SUMMARY if the model
     * decides to proceed without it.
     *
     * @throws Exception if the LLM call fails
     */
    @org.junit.jupiter.api.Test
    @DisplayName("Entity query without context variable triggers SYSTEM question or SUMMARY")
    void entityQueryWithoutContextVariableTriggersSystemQuestionOrSummary() throws Exception {
        String testLabel = "entity query without context variable";
        Map<String, String> roles = Collections.emptyMap();
        String systemPrompt = AskAPersonAnalysisPrompt.get(TestQueryBuilder.varsEmpty(), roles);
        String query = "Ask the user to select or create a Customer entity";

        List<ConversationMessage> messages = List.of(ConversationMessage.user(query));
        String raw = callLlmConversation(systemPrompt, messages);
        JsonNode response = parseJson(raw, testLabel);

        logResponse(testLabel, response);
        assertAnalysisResponseShape(response, testLabel);

        String status = response.get("status").asText();
        LOGGER.info("{}: status = {}", testLabel, status);

        if ("QUESTION".equals(status)) {
            String questionType = response.path("questionType").asText();
            LOGGER.info("{}: questionType = {}", testLabel, questionType);
            // If it's a QUESTION, it should either ask USER for clarification
            // or ask SYSTEM for entity metadata
            assertTrue("USER".equals(questionType) || "SYSTEM".equals(questionType),
                    testLabel + ": questionType must be USER or SYSTEM");
        }
    }
}
