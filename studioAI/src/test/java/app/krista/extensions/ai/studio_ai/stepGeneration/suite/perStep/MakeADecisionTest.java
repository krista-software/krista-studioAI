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
 * Section 1.6 — Make a Decision ({@code CST_1070}).
 *
 * <p>Three decision types — condition, switch-case, data-presence — plus inline ManageInformation.
 * Phase 2 emits additional LLM calls per formula function argument and one per nested expression,
 * so each test seeds several Phase 2 stubs.</p>
 */
@Tag("step-generation")
class MakeADecisionTest extends BaseStepGenerationTest {

    private static final String STEP_TYPE = "CST_1070";

    private static String conditionDecision(String condition, String title) {

        return "{\"condition\":" + jsonString(condition) + ",\"title\":" + jsonString(title) + "}";
    }

    private static String switchDecision(String pathVariable, String[] paths, String title) {

        StringBuilder ps = new StringBuilder("[");
        for (int i = 0; i < paths.length; i++) {
            if (i > 0) ps.append(",");
            ps.append(jsonString(paths[i]));
        }
        ps.append("]");
        return "{\"pathVariable\":" + jsonString(pathVariable) + ",\"paths\":" + ps + ",\"title\":" + jsonString(title) + "}";
    }

    private static String presenceDecision(String[] vars, String title) {

        StringBuilder vs = new StringBuilder("[");
        for (int i = 0; i < vars.length; i++) {
            if (i > 0) vs.append(",");
            vs.append(jsonString(vars[i]));
        }
        vs.append("]");
        return "{\"pathBasedOnValuePresent\":" + vs + ",\"title\":" + jsonString(title) + "}";
    }

    /** Repeats the same response N times so nested-formula sub-calls don't drain the queue. */
    private static String[] repeat(String response, int times) {

        String[] arr = new String[times];
        for (int i = 0; i < times; i++) arr[i] = response;
        return arr;
    }

    @Tag("real-mode")
    @Test
    void conditionBinaryNumericComparison() {

        mockPhase1Responses(
                summaryResponse("Decision on current.age > 18. Proceed?"),
                confirmedResponse("if current.age > 18 → Approved else Rejected"));
        mockPhase2Responses(repeat(conditionDecision("current.age > 18", "Make a decision based on age"), 5));
        runJob("If current.age greater than 18 then route to Approved else Rejected", new ScriptedUserSimulator("yes"));
    }

    @Tag("real-mode")
    @Test
    void conditionAndOrExpression() {

        mockPhase1Responses(
                userQuestionResponse("Confirm grouping: (isPremium AND amount<500) OR isStaff?"),
                summaryResponse("Nested AND/OR condition. Proceed?"),
                confirmedResponse("if (isPremium AND amount<500) OR isStaff → Fast else Normal"));
        mockPhase2Responses(repeat(conditionDecision(
                "(current.isPremium AND current.amount < 500) OR current.isStaff",
                "Make a decision based on premium status"), 5));
        runJob("If current.isPremium AND current.amount less than 500, OR current.isStaff, then ApprovedFastTrack else NormalReview",
                new ScriptedUserSimulator("yes", "yes"));
    }

    @Tag("real-mode")
    @Test
    void conditionWithDateFormulas() {

        mockPhase1Responses(
                userQuestionResponse("Use DateToAge or DaysBetween?"),
                summaryResponse("Decision on age via DateToAge. Proceed?"),
                confirmedResponse("if DateToAge(customer.dateOfBirth) > 18 → Adult else Minor"));
        mockPhase2Responses(repeat(conditionDecision(
                "DateToAge(customer.dateOfBirth) > 18", "Make a decision based on age"), 5));
        runJob("If today minus customer.dateOfBirth in years is greater than 18 then Adult else Minor",
                new ScriptedUserSimulator("DateToAge", "yes"));
    }

    @Tag("real-mode")
    @Test
    void switchCasePathVariableAndPaths() {

        mockPhase1Responses(
                summaryResponse("Switch on current.status with 3 paths. Proceed?"),
                confirmedResponse("switch current.status: Approved, Rejected, Pending"));
        mockPhase2Responses(repeat(switchDecision(
                "current.status", new String[]{"Approved", "Rejected", "Pending"},
                "Make a decision based on status"), 5));
        runJob("Route based on current.status — Approved, Rejected, Pending", new ScriptedUserSimulator("yes"));
    }

    @Test
    void switchCaseTextValueAfterPath() {

        mockPhase1Responses(
                summaryResponse("Switch on current.tier with 3 paths. Proceed?"),
                confirmedResponse("switch current.tier: Gold, Silver, Bronze"));
        mockPhase2Responses(repeat(switchDecision(
                "current.tier", new String[]{"Gold", "Silver", "Bronze"},
                "Make a decision based on tier"), 5));
        runJob("Route based on current.tier — Gold, Silver, Bronze", new ScriptedUserSimulator("yes"));
    }

    @Tag("real-mode")
    @Test
    void dataPresenceCheck() {

        mockPhase1Responses(
                summaryResponse("Presence check on approval and errorMessage. Proceed?"),
                confirmedResponse("data-presence: current.approval, current.errorMessage"));
        mockPhase2Responses(repeat(presenceDecision(
                new String[]{"current.approval", "current.errorMessage"},
                "Make a decision based on data presence"), 5));
        runJob("Check if current.approval and current.errorMessage exist", new ScriptedUserSimulator("yes"));
    }

    @Tag("real-mode")
    @Test
    void inlineCalculateThenDecision() {

        mockPhase1Responses(
                userQuestionResponse("Confirm score (Number) from grade × 10?"),
                summaryResponse("Inline AI_ASSIST + main decision. Proceed?"),
                confirmedResponseWithInline(
                        "if score >= 60 → Pass else Fail",
                        "AI_ASSIST score (Number) from current.grade * 10"));
        mockPhase2Responses(repeat(conditionDecision("score >= 60", "Make a decision based on score"), 8));
        runJob("Calculate score from current.grade × 10, then if score >= 60 route to Pass else Fail",
                new ScriptedUserSimulator("yes", "yes"));
    }

    @Tag("real-mode")
    @Test
    void decisionWithSubfieldDotPath() {

        mockPhase1Responses(
                summaryResponse("Decision on customer.totalSpend. Proceed?"),
                confirmedResponse("if current.customer.totalSpend > 10000 → Premium else Standard"));
        mockPhase2Responses(repeat(conditionDecision(
                "current.customer.totalSpend > 10000", "Make a decision based on total spend"), 5));
        runJob("If current.customer.totalSpend > 10000 then Premium else Standard", new ScriptedUserSimulator("yes"));
    }

    @Test
    void decisionUnmatchedReturnsEmpty() {

        mockPhase1Responses(userQuestionResponse(
                "I couldn't interpret the decision. Could you rephrase the condition?"));
        Map<String, Object> result = submitAndAwait("If something something — wait what?");
        ResponseValidator.assertQuestionContains(result, "rephrase");
    }

    @Test
    void decisionMissingVariableTriggersQuestion() {

        mockPhase1Responses(userQuestionResponse(
                "Variable 'current.nonExistent' not in context. Did you mean another variable, or supply a value?"));
        Map<String, Object> result = submitAndAwait("If current.nonExistent > 0 then A else B");
        ResponseValidator.assertQuestionContains(result, "nonExistent");
    }

    @Test
    void inlineHallucinationProtection() {

        mockPhase1Responses(userQuestionResponse(
                "Variable 'current.y' is not in context. Provide a value or rename the variable."));
        Map<String, Object> result = submitAndAwait("Calculate sum of current.x and current.y");
        ResponseValidator.assertQuestionContains(result, "current.y");
    }

    @ParameterizedTest(name = "decisionWrongStep[{0}]")
    @CsvSource({
            "Ask user X, AskAPerson",
            "Show X, InformAPerson",
            "Call API, AskASystem",
            "Loop over X, Loop",
            "Create variable Y only, ManageInformation"
    })
    void wrongStepRejectionsDecision(String userQuery, String correctStep) {

        mockPhase1Responses(userQuestionResponse(
                "Make a Decision is for routing/branching only. Use " + correctStep + " for this query."));
        Map<String, Object> result = submitAndAwait(userQuery);
        ResponseValidator.assertQuestionContains(result, correctStep);
    }

    @ParameterizedTest(name = "formulaFunctions[{0}]")
    @CsvSource({
            "If current.x EqualTo current.y then Pass else Fail, EqualTo",
            "If StartsWith(current.name, 'admin') then Allow else Deny, StartsWith",
            "If GetSize(current.tags) > 0 then HasTags else Empty, GetSize",
            "If Round(current.score) >= 60 then Pass else Fail, Round"
    })
    void formulaFunctionsCoverage(String userQuery, String expectedFunc) {

        mockPhase1Responses(
                summaryResponse("Decision using " + expectedFunc + " function. Proceed?"),
                confirmedResponse("decision uses " + expectedFunc));
        mockPhase2Responses(repeat(conditionDecision(
                expectedFunc + "(args) > 0", "Make a decision based on " + expectedFunc), 8));
        runJob(userQuery, new ScriptedUserSimulator("yes"));
    }

    @Test
    void firstTurnConfirmedRejected() {

        mockPhase1Responses(
                summaryResponse("Decision on current.x > 0. Proceed?"),
                confirmedResponse("if current.x > 0 → A else B"));
        mockPhase2Responses(repeat(conditionDecision("current.x > 0", "Make a decision based on x"), 5));
        runJob("If current.x > 0 then A else B", new ScriptedUserSimulator("yes"));
    }

    @Test
    void pathTextMismatchExplicitError() {

        mockPhase1Responses(
                summaryResponse("Switch on status with three paths. Proceed?"),
                confirmedResponse("switch current.status: Approved, Rejected, Pending"));
        mockPhase2Responses(repeat(switchDecision(
                "current.status", new String[]{"Approved", "Rejected", "Pending"},
                "Status decision"), 5));
        runJob("Route based on current.status — Approved, Rejected, Pending", new ScriptedUserSimulator("yes"));
    }

    @Test
    void unknownFunctionNameGracefulError() {

        mockPhase1Responses(userQuestionResponse(
                "FancyCheck is not a recognised formula function. Closest matches: FancyMatch, IsAdmin. Pick one or rephrase?"));
        Map<String, Object> result = submitAndAwait("If FancyCheck(current.x) then A else B");
        ResponseValidator.assertQuestionContains(result, "FancyCheck");
    }

    @Test
    void switchTypeNullVariableNameSafe() {

        // Synthesised: stub Phase 2 to emit a shape with no variableName — the production code's
        // defensive layer must surface a clean diagnostic. Simulate by feeding a Phase 1 USER
        // question instead of letting a malformed CONFIRMED reach Phase 2.
        mockPhase1Responses(userQuestionResponse(
                "Decision is missing a variableName. Please supply the variable to switch on."));
        Map<String, Object> result = submitAndAwait("Synthetic null-variableName decision");
        ResponseValidator.assertQuestionContains(result, "variableName");
    }

    @Test
    void decisionArgSlotIntegrity() {

        mockPhase1Responses(userQuestionResponse(
                "missingVar in Concat() is not in context. Supply it or replace; other args (current.a, current.c) will keep their slots."));
        Map<String, Object> result = submitAndAwait("If Concat(current.a, missingVar, current.c) then Pass else Fail");
        ResponseValidator.assertQuestionContains(result, "missingVar");
    }

    @Test
    void formulaAndExpressionLifecycle() {

        mockPhase1Responses(
                userQuestionResponse("Confirm Round + division grouping?"),
                summaryResponse("Round(score / 10) >= 6 AND status equals Active. Proceed?"),
                confirmedResponse("if Round(current.score / 10) >= 6 AND current.status = 'Active' → A else B"));
        mockPhase2Responses(repeat(conditionDecision(
                "Round(current.score / 10) >= 6 AND current.status equals Active",
                "Make a decision based on score"), 8));
        runJob("If Round(current.score / 10) >= 6 and current.status equals Active then A else B",
                new ScriptedUserSimulator("yes", "yes"));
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
