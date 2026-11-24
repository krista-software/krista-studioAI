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
import app.krista.extensions.ai.studio_ai.prompts.ManageInfoAnalysisPrompt;
import app.krista.extensions.ai.studio_ai.prompts.ManageInfoPrompt;
import app.krista.extensions.ai.studio_ai.prompts.MakeADecisionAnalysisPrompt;
import app.krista.extensions.ai.studio_ai.prompts.MakeADecisionPrompt;
import app.krista.extensions.ai.studio_ai.prompts.PersonMakesRequestAnalysisPrompt;
import app.krista.extensions.ai.studio_ai.prompts.PersonMakesARequestPrompt;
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
 * End-to-end bidirectional regression tests: Phase 1 (Analysis) → Phase 2 (Generation).
 *
 * <p><strong>What is tested:</strong></p>
 * <ul>
 *   <li>The complete Phase 1 → Phase 2 pipeline produces valid step JSON</li>
 *   <li>Phase 1 SUMMARY responses feed into Phase 2 generation without information loss</li>
 *   <li>ManageInfo bidirectional flow (FIELD_CONTEXT and AI_ASSIST paths)</li>
 *   <li>Ask A Person bidirectional flow with multi-path confirmation</li>
 *   <li>Inform A Person bidirectional flow</li>
 *   <li>Make A Decision bidirectional flow</li>
 *   <li>Person Makes A Request bidirectional flow</li>
 * </ul>
 *
 * <p>These tests consume two LLM API calls per scenario (one for Phase 1, one for Phase 2)
 * and are therefore marked {@code @Disabled} to prevent unintentional cost in CI. They are
 * intended to be run manually or in a dedicated regression stage.</p>
 *
 * <p><strong>How to run:</strong></p>
 * <pre>
 * ./gradlew test -Dgroups=regression
 * </pre>
 */
@Tag("regression")
@Disabled("Regression tests make real LLM API calls — enable manually or via CI flag")
@DisplayName("Bidirectional Regression Tests — Phase 1 → Phase 2 end-to-end")
class BidirectionalRegressionTest extends RegressionTestBase {

    @BeforeAll
    static void setUpSuite() {
        initServices();
    }

    // -----------------------------------------------------------------------
    // Parameterised bidirectional scenarios
    // -----------------------------------------------------------------------

    /**
     * Represents a complete bidirectional test scenario with all inputs needed for
     * both Phase 1 and Phase 2 calls.
     *
     * @param label           human-readable description
     * @param analysisPrompt  Phase 1 system prompt
     * @param query           the original user query
     * @param contextVars     context variables for Phase 2 generation
     * @param generationOpts  options for Phase 2 generation prompt builder
     * @param phase2Validator a functional interface that validates the Phase 2 output
     */
    record BidirectionalScenario(
            String label,
            String analysisPrompt,
            String query,
            List<AIContextVariable> contextVars,
            Map<String, Object> generationOpts,
            Phase2Validator phase2Validator
    ) {
    }

    /**
     * Functional interface for Phase 2 output validation.
     * Implementations call methods from {@link StructuralAssertions}.
     */
    @FunctionalInterface
    interface Phase2Validator {

        /**
         * Validates the Phase 2 generation output.
         *
         * @param node       parsed Phase 2 response JSON
         * @param testLabel  scenario label for failure messages
         * @param genPrompt  the generation prompt used (passed for logging only)
         */
        void validate(JsonNode node, String testLabel, String genPrompt);
    }

    /**
     * Provides the full set of bidirectional scenarios that must all pass for a
     * prompt change to be considered regression-free.
     *
     * @return stream of arguments for {@link #bidirectionalFlowProducesValidStepJson}
     */
    static Stream<Arguments> bidirectionalScenarios() {
        Map<String, String> stdRoles = Map.of("Customer", "Customer", "Agent", "Agent");
        Map<String, Object> stdRolesOpts = TestQueryBuilder.optionsStandardRoles();
        Map<String, Object> emptyOpts = new HashMap<>();

        return Stream.of(
                Arguments.of(new BidirectionalScenario(
                        "AskAPerson — simple text field E2E",
                        AskAPersonAnalysisPrompt.get(TestQueryBuilder.varsBasic(), stdRoles),
                        TestQueryBuilder.queryAskAPersonSimple(),
                        TestQueryBuilder.varsBasic(),
                        stdRolesOpts,
                        (node, label, prompt) -> {
                            assertAskAPersonShape(node, label);
                            assertVariablesNonEmpty(node, label);
                        }
                )),
                Arguments.of(new BidirectionalScenario(
                        "AskAPerson — multi-field with diverse types E2E",
                        AskAPersonAnalysisPrompt.get(TestQueryBuilder.varsDiverseTypes(), stdRoles),
                        TestQueryBuilder.queryAskAPersonMultipleFields(),
                        TestQueryBuilder.varsDiverseTypes(),
                        stdRolesOpts,
                        (node, label, prompt) -> {
                            assertAskAPersonShape(node, label);
                            assertVariablesNonEmpty(node, label);
                        }
                )),
                Arguments.of(new BidirectionalScenario(
                        "InformAPerson — simple notification E2E",
                        InformAPersonAnalysisPrompt.get(TestQueryBuilder.varsBasic(), stdRoles),
                        TestQueryBuilder.queryInformAPersonSimple(),
                        TestQueryBuilder.varsBasic(),
                        stdRolesOpts,
                        (node, label, prompt) -> assertInformAPersonShape(node, label)
                )),
                Arguments.of(new BidirectionalScenario(
                        "ManageInfo — FIELD_CONTEXT E2E",
                        ManageInfoAnalysisPrompt.get(TestQueryBuilder.varsBasic()),
                        TestQueryBuilder.queryManageInfoFieldContext(),
                        TestQueryBuilder.varsBasic(),
                        emptyOpts,
                        (node, label, prompt) -> assertManageInfoItems(node, label)
                )),
                Arguments.of(new BidirectionalScenario(
                        "ManageInfo — AI_ASSIST calculation E2E",
                        ManageInfoAnalysisPrompt.get(TestQueryBuilder.varsForCalculation()),
                        TestQueryBuilder.queryManageInfoAiAssist(),
                        TestQueryBuilder.varsForCalculation(),
                        emptyOpts,
                        (node, label, prompt) -> assertManageInfoItems(node, label)
                )),
                Arguments.of(new BidirectionalScenario(
                        "MakeADecision — simple branch E2E",
                        MakeADecisionAnalysisPrompt.get(TestQueryBuilder.varsBasic()),
                        TestQueryBuilder.queryMakeADecisionSimple(),
                        TestQueryBuilder.varsBasic(),
                        emptyOpts,
                        (node, label, prompt) -> assertMakeADecisionShape(node, label)
                )),
                Arguments.of(new BidirectionalScenario(
                        "PersonMakesRequest — vacation request E2E",
                        PersonMakesRequestAnalysisPrompt.get(TestQueryBuilder.varsBasic(), stdRoles),
                        TestQueryBuilder.queryPersonMakesRequestSimple(),
                        TestQueryBuilder.varsBasic(),
                        stdRolesOpts,
                        (node, label, prompt) -> assertPersonMakesRequestShape(node, label)
                ))
        );
    }

    /**
     * Executes the full bidirectional flow for each scenario:
     * <ol>
     *   <li>Call Phase 1 with the analysis prompt and original query</li>
     *   <li>Assert that Phase 1 produces a valid analysis response</li>
     *   <li>If Phase 1 produces a QUESTION, provide a generic confirmation to force SUMMARY</li>
     *   <li>Build the Phase 2 generation prompt using the scenario's context vars and options</li>
     *   <li>Call Phase 2 with the enriched query (original query + Phase 1 mainStep context)</li>
     *   <li>Assert that Phase 2 output satisfies the scenario-specific validator</li>
     * </ol>
     *
     * @param scenario the complete bidirectional test scenario
     * @throws Exception if either LLM call fails unexpectedly
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("bidirectionalScenarios")
    @DisplayName("Full Phase 1 → Phase 2 should produce valid step JSON")
    void bidirectionalFlowProducesValidStepJson(BidirectionalScenario scenario) throws Exception {
        LOGGER.info("=== BidirectionalRegressionTest: {} ===", scenario.label());

        // --- Phase 1: Analysis ---
        List<ConversationMessage> phase1Messages = List.of(
                ConversationMessage.user(scenario.query())
        );
        String rawPhase1 = callLlmConversation(scenario.analysisPrompt(), phase1Messages);
        JsonNode phase1Response = parseJson(rawPhase1, scenario.label() + " Phase1");
        logResponse(scenario.label() + " Phase1", phase1Response);
        assertAnalysisResponseShape(phase1Response, scenario.label() + " Phase1");

        // If Phase 1 returned a QUESTION, answer generically and re-run to get SUMMARY
        JsonNode summaryNode = phase1Response;
        if ("QUESTION".equals(phase1Response.get("status").asText())) {
            LOGGER.info("{}: Phase 1 returned QUESTION — providing confirmation answer", scenario.label());
            List<ConversationMessage> turn2 = new ArrayList<>();
            turn2.add(ConversationMessage.user(scenario.query()));
            turn2.add(ConversationMessage.assistant(rawPhase1));
            turn2.add(ConversationMessage.user("Yes, proceed with this configuration"));

            String rawTurn2 = callLlmConversation(scenario.analysisPrompt(), turn2);
            summaryNode = parseJson(rawTurn2, scenario.label() + " Phase1 turn2");
            logResponse(scenario.label() + " Phase1 turn2", summaryNode);
            assertAnalysisResponseShape(summaryNode, scenario.label() + " Phase1 turn2");
        }

        // --- Phase 2: Generation ---
        // Construct the Phase 2 query: original query enhanced with summary context
        String phase2Query = buildPhase2Query(scenario.query(), summaryNode);
        String genPrompt = buildGenerationPrompt(scenario, phase2Query);

        LOGGER.info("{}: calling Phase 2 generation", scenario.label());
        String rawPhase2 = callLlm(genPrompt, null);
        JsonNode phase2Response = parseJson(rawPhase2, scenario.label() + " Phase2");
        logResponse(scenario.label() + " Phase2", phase2Response);

        // Apply the scenario-specific validator
        scenario.phase2Validator().validate(phase2Response, scenario.label() + " Phase2", genPrompt);

        LOGGER.info("{}: PASSED", scenario.label());
    }

    // -----------------------------------------------------------------------
    // Private helpers
    // -----------------------------------------------------------------------

    /**
     * Builds the Phase 2 query by combining the original user query with any
     * {@code confirmationMessage} or {@code mainStep} text that Phase 1 produced.
     * This enriches Phase 2 with the context that was synthesised during analysis.
     *
     * @param originalQuery the original user query
     * @param summaryNode   the Phase 1 SUMMARY or QUESTION response
     * @return an enriched query string for Phase 2
     */
    private String buildPhase2Query(String originalQuery, JsonNode summaryNode) {
        StringBuilder sb = new StringBuilder(originalQuery);

        if (summaryNode != null) {
            JsonNode confirmationMsg = summaryNode.path("confirmationMessage");
            if (!confirmationMsg.isMissingNode() && !confirmationMsg.asText().isBlank()) {
                sb.append("\n\nPhase 1 Analysis Summary:\n").append(confirmationMsg.asText());
            }

            JsonNode mainStep = summaryNode.path("mainStep");
            if (!mainStep.isMissingNode() && mainStep.isObject()) {
                sb.append("\n\nStep Configuration from Analysis:\n").append(mainStep.toPrettyString());
            }
        }

        return sb.toString();
    }

    /**
     * Builds the Phase 2 generation prompt for the given scenario using the appropriate
     * prompt builder based on what kind of step is being generated.
     * The selection is made by inspecting the scenario label prefix.
     *
     * @param scenario    the bidirectional test scenario
     * @param phase2Query the enriched query for Phase 2
     * @return the fully-rendered Phase 2 generation prompt
     */
    private String buildGenerationPrompt(BidirectionalScenario scenario, String phase2Query) {
        String label = scenario.label();
        List<AIContextVariable> vars = scenario.contextVars();
        Map<String, Object> opts = scenario.generationOpts();

        if (label.startsWith("AskAPerson")) {
            return AskAPersonPrompt.get(vars, opts, phase2Query);
        } else if (label.startsWith("InformAPerson")) {
            return InformAPersonPrompt.get(vars, opts, phase2Query);
        } else if (label.startsWith("ManageInfo")) {
            return ManageInfoPrompt.get(vars, opts, phase2Query);
        } else if (label.startsWith("MakeADecision")) {
            return MakeADecisionPrompt.get(vars, opts, phase2Query);
        } else if (label.startsWith("PersonMakesRequest")) {
            return PersonMakesARequestPrompt.get(vars, opts, phase2Query);
        }

        // Fallback: treat as generic — return the query itself as the prompt
        LOGGER.warn("No specific prompt builder matched label '{}' — using raw query as prompt", label);
        return phase2Query;
    }
}
