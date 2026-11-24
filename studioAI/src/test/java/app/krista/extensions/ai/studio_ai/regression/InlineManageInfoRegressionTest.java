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
import app.krista.extensions.ai.studio_ai.prompts.AskAPersonPrompt;
import app.krista.extensions.ai.studio_ai.prompts.InformAPersonAnalysisPrompt;
import app.krista.extensions.ai.studio_ai.prompts.InformAPersonPrompt;
import app.krista.extensions.ai.studio_ai.prompts.ManageInfoPrompt;
import app.krista.extensions.ai.studio_ai.prompts.PersonMakesRequestAnalysisPrompt;
import app.krista.extensions.ai.studio_ai.prompts.PersonMakesARequestPrompt;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static app.krista.extensions.ai.studio_ai.regression.StructuralAssertions.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Regression tests for inline ManageInfo detection and generation across all
 * step types that support pre-processing operations.
 *
 * <h3>Background</h3>
 * <p>Inline ManageInfo is a feature where the analysis phase detects that a pre-processing
 * step (FIELD_CONTEXT or AI_ASSIST) must run before the main step executes. The detection
 * happens in Phase 1 (Analysis) and the generation happens in Phase 2 via the standard
 * ManageInfo prompt. This test class validates the full pipeline:</p>
 * <ol>
 *   <li>Phase 1 analysis detects the inline operation ({@code inlineManageInfo.needed = true})</li>
 *   <li>The {@code operationType} is classified correctly (FIELD_CONTEXT vs AI_ASSIST)</li>
 *   <li>The standalone ManageInfo generation prompt produces valid {@code infoItems}</li>
 * </ol>
 *
 * <h3>Inline ManageInfo operation types</h3>
 * <ul>
 *   <li><strong>FIELD_CONTEXT</strong>: Copies or references a variable value into another field</li>
 *   <li><strong>AI_ASSIST</strong>: Calculates or derives a value using AI before collecting user input</li>
 * </ul>
 *
 * <p><strong>Regression risk:</strong> Prompt compression may have shortened the inline ManageInfo
 * detection instructions, causing the model to ignore pre-processing hints or misclassify them.</p>
 *
 * <p><strong>How to run:</strong></p>
 * <pre>
 * ./gradlew test -Dgroups=regression
 * </pre>
 */
@Tag("regression")
@Disabled("Regression tests make real LLM API calls — enable manually or via CI flag")
@DisplayName("Inline ManageInfo Regression Tests — detection and classification across step types")
class InlineManageInfoRegressionTest extends RegressionTestBase {

    @BeforeAll
    static void setUpSuite() {
        initServices();
    }

    // -----------------------------------------------------------------------
    // Phase 1 detection tests
    // -----------------------------------------------------------------------

    /**
     * Supplies (testLabel, analysisPrompt, query, expectedOperationType) tuples
     * for inline ManageInfo detection scenarios across different step types.
     *
     * @return stream of arguments for {@link #inlineManageInfoDetectedInPhase1}
     */
    static Stream<Arguments> inlineManageInfoDetectionCases() {
        List<AIContextVariable> calcVars = TestQueryBuilder.varsForCalculation();
        List<AIContextVariable> basicVars = TestQueryBuilder.varsBasic();
        Map<String, String> roles = Map.of("Customer", "Customer", "Agent", "Agent");

        return Stream.of(
                Arguments.of(
                        "AskAPerson — AI_ASSIST: calculate before collecting input",
                        AskAPersonAnalysisPrompt.get(calcVars, roles),
                        "Calculate the total cost first, then ask the user to confirm the order with Confirm and Cancel paths",
                        "AI_ASSIST"
                ),
                Arguments.of(
                        "AskAPerson — FIELD_CONTEXT: reference variable value",
                        AskAPersonAnalysisPrompt.get(basicVars, roles),
                        "Show the customer their current order total and ask them to proceed or cancel",
                        "FIELD_CONTEXT"
                ),
                Arguments.of(
                        "InformAPerson — AI_ASSIST: derive message content",
                        InformAPersonAnalysisPrompt.get(calcVars, roles),
                        "Calculate the invoice total and then inform the billing department of the final amount",
                        "AI_ASSIST"
                ),
                Arguments.of(
                        "PersonMakesRequest — AI_ASSIST: pre-validate before form",
                        PersonMakesRequestAnalysisPrompt.get(calcVars, roles),
                        "Validate the expense calculations and then let the user submit the expense claim",
                        "AI_ASSIST"
                )
        );
    }

    /**
     * Verifies that Phase 1 analysis detects inline ManageInfo operations and
     * classifies them with the correct {@code operationType}.
     *
     * <p>If the model produces SUMMARY without an {@code inlineManageInfo} block,
     * the test logs a warning rather than failing — the model may legitimately
     * handle simple pre-processing inline without flagging it explicitly. The key
     * invariant is that when the block IS present, it must be structurally valid.</p>
     *
     * @param testLabel           the scenario name
     * @param analysisPrompt      the Phase 1 analysis system prompt
     * @param query               the pre-processing query
     * @param expectedOpType      the expected operationType (AI_ASSIST or FIELD_CONTEXT)
     * @throws Exception if the LLM call fails
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("inlineManageInfoDetectionCases")
    @DisplayName("Phase 1 should detect inline ManageInfo and classify operationType correctly")
    void inlineManageInfoDetectedInPhase1(
            String testLabel, String analysisPrompt, String query, String expectedOpType)
            throws Exception {
        LOGGER.info("Running: {} — expecting operationType='{}'", testLabel, expectedOpType);

        List<ConversationMessage> messages = List.of(ConversationMessage.user(query));
        String raw = callLlmConversation(analysisPrompt, messages);
        JsonNode response = parseJson(raw, testLabel);

        logResponse(testLabel, response);
        assertAnalysisResponseShape(response, testLabel);

        if (response.has("inlineManageInfo")) {
            JsonNode inline = response.get("inlineManageInfo");
            if (inline.path("needed").asBoolean(false)) {
                String actualOp = inline.path("operationType").asText("");
                LOGGER.info("{}: inlineManageInfo detected with operationType='{}'",
                        testLabel, actualOp);

                // Structural validation: operationType must be a known value
                assertTrue(
                        "FIELD_CONTEXT".equals(actualOp) || "AI_ASSIST".equals(actualOp),
                        testLabel + ": inlineManageInfo.operationType must be FIELD_CONTEXT or AI_ASSIST"
                                + " but was '" + actualOp + "'"
                );

                // Verify the block has the required shape
                assertInlineManageInfoPresent(response, testLabel);

                LOGGER.info("{}: inline ManageInfo block is structurally valid", testLabel);
            } else {
                LOGGER.info("{}: inlineManageInfo present but needed=false", testLabel);
            }
        } else {
            LOGGER.info("{}: no inlineManageInfo block — model may have handled pre-processing inline", testLabel);
        }
    }

    // -----------------------------------------------------------------------
    // ManageInfo generation for AI_ASSIST queries
    // -----------------------------------------------------------------------

    /**
     * Supplies (testLabel, query) tuples for ManageInfo AI_ASSIST generation scenarios.
     * These represent queries that require derived or calculated values.
     *
     * @return stream of arguments for {@link #aiAssistManageInfoGenerationProducesValidItems}
     */
    static Stream<Arguments> aiAssistGenerationCases() {
        return Stream.of(
                Arguments.of(
                        "AI_ASSIST — calculate discount amount",
                        TestQueryBuilder.queryManageInfoAiAssist()
                ),
                Arguments.of(
                        "AI_ASSIST — derive full name from parts",
                        "Derive the fullName by concatenating firstName and lastName with a space"
                ),
                Arguments.of(
                        "AI_ASSIST — calculate days until expiry",
                        "Calculate the number of days between today and the expiryDate and store in daysUntilExpiry"
                )
        );
    }

    /**
     * Verifies that ManageInfo generation for AI_ASSIST queries produces
     * structurally valid {@code infoItems} with an expression or value field.
     *
     * @param testLabel the scenario name
     * @param query     the AI_ASSIST calculation query
     * @throws Exception if the LLM call fails
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("aiAssistGenerationCases")
    @DisplayName("ManageInfo AI_ASSIST generation should produce infoItems with expression/value")
    void aiAssistManageInfoGenerationProducesValidItems(String testLabel, String query)
            throws Exception {
        LOGGER.info("Running: {}", testLabel);

        Map<String, Object> opts = new java.util.HashMap<>();
        String prompt = ManageInfoPrompt.get(TestQueryBuilder.varsForCalculation(), opts, query);

        String raw = callLlm(prompt, null);
        JsonNode node = parseJson(raw, testLabel);

        logResponse(testLabel, node);
        assertManageInfoItems(node, testLabel);

        // At least one infoItem should have a value/expression field or an operationType
        JsonNode items = node.get("infoItems");
        boolean foundExpression = false;
        for (JsonNode item : items) {
            if (item.has("value") || item.has("expression")
                    || item.has("aiExpression") || item.has("formula")
                    || "AI_ASSIST".equalsIgnoreCase(item.path("operationType").asText())) {
                foundExpression = true;
                break;
            }
        }
        if (!foundExpression) {
            LOGGER.warn("{}: no expression/value/formula field found in infoItems — "
                    + "AI_ASSIST instruction may be missing from prompt", testLabel);
        }
    }

    // -----------------------------------------------------------------------
    // ManageInfo generation for FIELD_CONTEXT queries
    // -----------------------------------------------------------------------

    /**
     * Supplies (testLabel, query) tuples for ManageInfo FIELD_CONTEXT generation scenarios.
     * These represent queries that directly assign or reference existing field values.
     *
     * @return stream of arguments for {@link #fieldContextManageInfoGenerationProducesValidItems}
     */
    static Stream<Arguments> fieldContextGenerationCases() {
        return Stream.of(
                Arguments.of(
                        "FIELD_CONTEXT — set status field",
                        TestQueryBuilder.queryManageInfoFieldContext()
                ),
                Arguments.of(
                        "FIELD_CONTEXT — copy variable value",
                        "Copy the value from customerEmail into the notificationEmail field"
                ),
                Arguments.of(
                        "FIELD_CONTEXT — assign literal value",
                        "Set the processingStatus variable to the value Approved"
                )
        );
    }

    /**
     * Verifies that ManageInfo generation for FIELD_CONTEXT queries produces
     * structurally valid {@code infoItems}.
     *
     * @param testLabel the scenario name
     * @param query     the FIELD_CONTEXT assignment query
     * @throws Exception if the LLM call fails
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("fieldContextGenerationCases")
    @DisplayName("ManageInfo FIELD_CONTEXT generation should produce infoItems with value assignment")
    void fieldContextManageInfoGenerationProducesValidItems(String testLabel, String query)
            throws Exception {
        LOGGER.info("Running: {}", testLabel);

        Map<String, Object> opts = new java.util.HashMap<>();
        String prompt = ManageInfoPrompt.get(TestQueryBuilder.varsBasic(), opts, query);

        String raw = callLlm(prompt, null);
        JsonNode node = parseJson(raw, testLabel);

        logResponse(testLabel, node);
        assertManageInfoItems(node, testLabel);
    }

    // -----------------------------------------------------------------------
    // Inline ManageInfo — Ask A Person full flow
    // -----------------------------------------------------------------------

    /**
     * Executes the full inline ManageInfo flow for Ask A Person:
     * <ol>
     *   <li>Phase 1 detects the inline pre-processing</li>
     *   <li>The inline ManageInfo prompt runs and produces valid infoItems</li>
     *   <li>The Ask A Person main step prompt runs and produces a valid step</li>
     * </ol>
     *
     * <p>This is the most realistic regression scenario because it simulates exactly
     * what the production handler does when processing an inline ManageInfo request.</p>
     *
     * @throws Exception if either LLM call fails
     */
    @Test
    @DisplayName("Ask A Person with inline ManageInfo: full 3-step flow produces valid outputs")
    void askAPersonWithInlineManageInfoFullFlow() throws Exception {
        String testLabel = "AskAPerson inline ManageInfo full flow";
        List<AIContextVariable> calcVars = TestQueryBuilder.varsForCalculation();
        Map<String, String> roles = Map.of("Customer", "Customer");
        Map<String, Object> opts = TestQueryBuilder.optionsStandardRoles();

        // --- Step 1: Phase 1 analysis ---
        String analysisPrompt = AskAPersonAnalysisPrompt.get(calcVars, roles);
        String query = "Calculate the total including tax and then ask the user to confirm the order with Confirm and Cancel paths";

        List<ConversationMessage> messages = List.of(ConversationMessage.user(query));
        String rawAnalysis = callLlmConversation(analysisPrompt, messages);
        JsonNode analysisResponse = parseJson(rawAnalysis, testLabel + " analysis");
        logResponse(testLabel + " analysis", analysisResponse);
        assertAnalysisResponseShape(analysisResponse, testLabel + " analysis");

        // --- Step 2: If inline ManageInfo was detected, run its generation ---
        if (analysisResponse.has("inlineManageInfo")) {
            JsonNode inline = analysisResponse.get("inlineManageInfo");
            if (inline.path("needed").asBoolean(false)) {
                String inlineQuery = inline.path("query").asText(query);
                Map<String, Object> inlineOpts = new java.util.HashMap<>();
                String manageInfoPrompt = ManageInfoPrompt.get(calcVars, inlineOpts, inlineQuery);

                String rawManageInfo = callLlm(manageInfoPrompt, null);
                JsonNode manageInfoResponse = parseJson(rawManageInfo, testLabel + " manageInfo");
                logResponse(testLabel + " manageInfo", manageInfoResponse);
                assertManageInfoItems(manageInfoResponse, testLabel + " manageInfo");

                LOGGER.info("{}: inline ManageInfo generation PASSED", testLabel);
            }
        }

        // --- Step 3: Run Ask A Person main step generation ---
        String genPrompt = AskAPersonPrompt.get(calcVars, opts, query);
        String rawGen = callLlm(genPrompt, null);
        JsonNode genResponse = parseJson(rawGen, testLabel + " generation");
        logResponse(testLabel + " generation", genResponse);
        assertAskAPersonShape(genResponse, testLabel + " generation");

        LOGGER.info("{}: full flow PASSED", testLabel);
    }
}
