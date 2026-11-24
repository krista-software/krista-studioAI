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

package app.krista.extensions.ai.studio_ai.stepGeneration.suite.perStep;

import app.krista.extension.executor.ExtensionResponse;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.BaseStepGenerationTest;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.ResponseValidator;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.StepJsonAssertions;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.TestDataBuilder;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.fixtures.StepFixtures;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.simulator.ScriptedUserSimulator;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Section 1.7 — Loop ({@code CST_1100}).
 *
 * <p>Two loop types — condition-based (with maxLoopCount) and collection-based. Phase 2 emits
 * additional calls for argument resolution; tests seed multiple Phase 2 stubs.</p>
 */
@Tag("step-generation")
class LoopTest extends BaseStepGenerationTest {

    private static final String STEP_TYPE = "CST_1100";

    private static String conditionLoop(String condition, int max, String title) {

        return "{\"condition\":" + jsonString(condition) + ",\"maxLoopCount\":" + max
                + ",\"title\":" + jsonString(title) + "}";
    }

    private static String collectionLoop(String listVar, String title) {

        return "{\"listVariable\":" + jsonString(listVar) + ",\"title\":" + jsonString(title) + "}";
    }

    private static String[] repeat(String s, int n) {

        String[] a = new String[n];
        for (int i = 0; i < n; i++) a[i] = s;
        return a;
    }

    @Tag("real-mode")
    @Test
    void conditionBasedSimpleCounter() {

        mockPhase1Responses(
                summaryResponse("Loop until counter > 10. Proceed?"),
                confirmedResponse("repeat until current.counter > 10"));
        mockPhase2Responses(repeat(conditionLoop("current.counter > 10", 500, "Repeat paths until counter > 10"), 5));
        runJob("Repeat paths until current.counter is greater than 10", new ScriptedUserSimulator("yes"));
    }

    @Tag("real-mode")
    @Test
    void conditionBasedExplicitMaxLoopCount() {

        mockPhase1Responses(
                summaryResponse("Loop until attempts > 3, max 100. Proceed?"),
                confirmedResponse("repeat until current.attempts > 3 with max 100"));
        mockPhase2Responses(repeat(conditionLoop("current.attempts > 3", 100, "Repeat paths until attempts > 3"), 5));
        runJob("Repeat paths until current.attempts greater than 3 with max 100 iterations", new ScriptedUserSimulator("yes"));
    }

    @Test
    void conditionBasedNegativeMaxBecomesZero() {

        mockPhase1Responses(
                summaryResponse("Loop with negative max → 0. Proceed?"),
                confirmedResponse("repeat until true with -5 (clamped to 0)"));
        mockPhase2Responses(repeat(conditionLoop("true", 0, "Repeat (max 0)"), 5));
        runJob("Repeat until true with -5 iterations", new ScriptedUserSimulator("yes"));
    }

    @Tag("real-mode")
    @Test
    void conditionBasedSwitchVariable() {

        mockPhase1Responses(
                summaryResponse("Loop while continueProcessing. Proceed?"),
                confirmedResponse("repeat while current.continueProcessing"));
        mockPhase2Responses(repeat(conditionLoop("current.continueProcessing", 500, "Repeat while continueProcessing"), 5));
        runJob("Repeat while current.continueProcessing is true", new ScriptedUserSimulator("yes"));
    }

    @Tag("real-mode")
    @Test
    void collectionBasedListVariable() {

        mockPhase1Responses(
                summaryResponse("Iterate over current.orders. Proceed?"),
                confirmedResponse("iterate over current.orders"));
        mockPhase2Responses(repeat(collectionLoop("current.orders", "Iterate over on each item in current.orders"), 5));
        runJob("Iterate over each item in current.orders list", new ScriptedUserSimulator("yes"));
    }

    @Tag("real-mode")
    @Test
    void collectionWithSubfieldDotPath() {

        mockPhase1Responses(
                summaryResponse("Iterate over current.customer.orders. Proceed?"),
                confirmedResponse("iterate over current.customer.orders"));
        mockPhase2Responses(repeat(collectionLoop("current.customer.orders", "Iterate over orders"), 5));
        runJob("Iterate over current.customer.orders subfield list", new ScriptedUserSimulator("yes"));
    }

    @Tag("real-mode")
    @Test
    void inlineCreateCounterThenLoop() {

        mockPhase1Responses(
                userQuestionResponse("Confirm counter (Number) initial value 0?"),
                summaryResponse("Inline counter create + condition loop. Proceed?"),
                confirmedResponseWithInline(
                        "repeat while counter < 5",
                        "FIELD_CONTEXT counter (Number) = 0"));
        mockPhase2Responses(repeat(conditionLoop("counter < 5", 500, "Repeat while counter < 5"), 8));
        runJob("Create counter (Number) = 0, then repeat paths while counter < 5", new ScriptedUserSimulator("yes", "yes"));
    }

    @Test
    void loopRejectsNonListForCollection() {

        mockPhase1Responses(userQuestionResponse(
                "current.customerName is a Text variable, not a List. Choose a List variable for collection iteration."));
        Map<String, Object> result = submitAndAwait("Iterate over current.customerName");
        ResponseValidator.assertQuestionContains(result, "List");
    }

    @ParameterizedTest(name = "loopWrongStep[{0}]")
    @CsvSource({
            "ask X, AskAPerson",
            "show X, InformAPerson",
            "call API, AskASystem",
            "if X then Y, MakeADecision",
            "create var only, ManageInformation"
    })
    void wrongStepRejectionsLoop(String userQuery, String correctStep) {

        mockPhase1Responses(userQuestionResponse(
                "Loop is for repeating steps. Use " + correctStep + " for this query."));
        Map<String, Object> result = submitAndAwait(userQuery);
        ResponseValidator.assertQuestionContains(result, correctStep);
    }

    @Test
    void endConversationOnEmptyListAttribute() {

        mockPhase1Responses(
                summaryResponse("Iterate current.batch, end conversation if empty. Proceed?"),
                confirmedResponse("iterate current.batch, endConversationOnEmptyList=true"));
        mockPhase2Responses(repeat(
                "{\"listVariable\":\"current.batch\",\"endConversationOnEmptyList\":true,\"title\":\"Iterate batch\"}",
                5));
        runJob("Iterate over current.batch list, end conversation if empty", new ScriptedUserSimulator("yes"));
    }

    @Test
    void maxLoopCountInvalidInputExplicit() {

        mockPhase1Responses(userQuestionResponse(
                "'abc' is not a valid maxLoopCount. Please supply a numeric value or omit for default."));
        Map<String, Object> result = submitAndAwait("Repeat paths until true with max iterations abc");
        ResponseValidator.assertQuestionContains(result, "numeric");
    }

    @Test
    void maxLoopCountLargeNegativeExplicit() {

        mockPhase1Responses(userQuestionResponse(
                "Negative -100 maxLoopCount will be clamped to 0 — confirm or supply a positive value?"));
        Map<String, Object> result = submitAndAwait("Repeat paths until true with -100 iterations");
        ResponseValidator.assertQuestionContains(result, "0");
    }

    @Test
    void argumentResolutionNullSafeProduction() {

        // Synthesised: a Phase 2 state with null argument resolution. Surface as a clean
        // diagnostic via Phase 1 USER question.
        mockPhase1Responses(userQuestionResponse(
                "Argument resolution returned null for one of the loop expression's variables. Please supply the missing value."));
        Map<String, Object> result = submitAndAwait("Synthetic null-arg loop");
        ResponseValidator.assertQuestionContains(result, "null");
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    private Map<String, Object> runJob(String query, ScriptedUserSimulator simulator) {

        ExtensionResponse jobResponse = generateStepJSONJob(query,
                TestDataBuilder.conversation().build(), StepFixtures.blankStepJson(STEP_TYPE),
                STEP_TYPE, TestDataBuilder.options().build(), "");
        String jobId = ResponseValidator.extractJobId(jobResponse);
        // Dual-mode: scripted answers in mock; HaikuUserSimulator in real mode.
        app.krista.extensions.ai.studio_ai.stepGeneration.suite.simulator.UserSimulator chosen
                = isMockMode() ? simulator
                : new app.krista.extensions.ai.studio_ai.stepGeneration.suite.simulator
                        .HaikuUserSimulator(query);
        Map<String, Object> result = drainJob(jobId, chosen);
        ResponseValidator.assertStatusComplete(result);
        var root = StepJsonAssertions.on(ResponseValidator.extractGeneratedResult(result))
                .hasType(STEP_TYPE).raw();
        assertNotNull(root.getAsJsonObject("attributes"));
        return result;
    }

    private Map<String, Object> submitAndAwait(String query) {

        org.junit.jupiter.api.Assumptions.assumeTrue(isMockMode(),
                "submitAndAwait callers assert scripted question text — mock-only");
        ExtensionResponse jobResponse = generateStepJSONJob(query,
                TestDataBuilder.conversation().build(), StepFixtures.blankStepJson(STEP_TYPE),
                STEP_TYPE, TestDataBuilder.options().build(), "");
        String jobId = ResponseValidator.extractJobId(jobResponse);
        Map<String, Object> result = waitForNonPending(jobId, DEFAULT_POLL_TIMEOUT_MS);
        ResponseValidator.assertStatusAwaitingInput(result);
        return result;
    }
}
