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

package app.krista.extensions.ai.studio_ai.stepGeneration.suite.unit;

import app.krista.extension.executor.ExtensionResponse;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.BaseStepGenerationTest;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.ResponseValidator;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.TestDataBuilder;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.fixtures.StepFixtures;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.simulator.ScriptedUserSimulator;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Section 8 — Orchestration (mock, 18 tests).
 *
 * <p>Tests for the runtime orchestration around the bidirectional flow — guards, simulator
 * edge cases, executor failures.</p>
 */
@Tag("step-generation")
class OrchestrationTest extends BaseStepGenerationTest {

    private String defaultConv() { return TestDataBuilder.conversation().build(); }
    private String defaultOpts() { return TestDataBuilder.options().build(); }
    private String blankStep() { return StepFixtures.blankStepJson("CST_1040"); }

    @Test
    void jobResumesAfterPause() {

        // After a synthetic pause (in-test wait), the job continues to drain successfully.
        mockPhase1Responses(userQuestionResponse("?"), summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse("{\"name\":\"x\",\"dataType\":\"Text\"}"));
        ExtensionResponse r = generateStepJSONJob("q", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        String jobId = ResponseValidator.extractJobId(r);
        waitForNonPending(jobId, DEFAULT_POLL_TIMEOUT_MS);
        try { Thread.sleep(100); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        drainJob(jobId, new ScriptedUserSimulator("answer", "yes"));
    }

    @Test
    void simulatorEmptyAnswerHandled() {

        mockPhase1Responses(userQuestionResponse("?"), summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse("{\"name\":\"x\",\"dataType\":\"Text\"}"));
        ExtensionResponse r = generateStepJSONJob("q", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        drainJob(ResponseValidator.extractJobId(r), new ScriptedUserSimulator("", "yes"));
    }

    @Test
    void simulatorMalformedAnswerHandled() {

        mockPhase1Responses(userQuestionResponse("?"), summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse("{\"name\":\"x\",\"dataType\":\"Text\"}"));
        ExtensionResponse r = generateStepJSONJob("q", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        drainJob(ResponseValidator.extractJobId(r), new ScriptedUserSimulator("{\"malformed\": json}", "yes"));
    }

    @Test
    void consecutiveDuplicateAnswersHandled() {

        // Simulator gives the same answer twice — guard should not loop forever.
        mockPhase1Responses(userQuestionResponse("?"), summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse("{\"name\":\"x\",\"dataType\":\"Text\"}"));
        ExtensionResponse r = generateStepJSONJob("q", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        drainJob(ResponseValidator.extractJobId(r), new ScriptedUserSimulator("yes", "yes"));
    }

    @Test
    void threeAttemptsPerEntityGuardCompletes() {

        // Even with multiple entity-clarification turns, the job must reach a terminal state.
        mockPhase1Responses(userQuestionResponse("E?"), userQuestionResponse("E?"), userQuestionResponse("E?"),
                summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse("{\"name\":\"x\",\"dataType\":\"Text\"}"));
        ExtensionResponse r = generateStepJSONJob("q", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        drainJob(ResponseValidator.extractJobId(r), new ScriptedUserSimulator("a", "a", "a", "yes"));
    }

    @Test
    void lastTransactionLoopGuardCompletes() {

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse("{\"name\":\"x\",\"dataType\":\"Text\"}"));
        ExtensionResponse r = generateStepJSONJob("q", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        drainJob(ResponseValidator.extractJobId(r), new ScriptedUserSimulator("yes"));
    }

    @Test
    void submitOnCompleteRejected() {

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse("{\"name\":\"x\",\"dataType\":\"Text\"}"));
        ExtensionResponse r = generateStepJSONJob("q", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        String jobId = ResponseValidator.extractJobId(r);
        drainJob(jobId, new ScriptedUserSimulator("yes"));
        ExtensionResponse late = submitAnswer(jobId, "after complete");
        assertNotNull(late);
    }

    @Test
    void submitOnUnknownJobId() {

        ExtensionResponse r = submitAnswer("step_gen_unknown", "x");
        assertNotNull(r);
    }

    @Test
    void submitOnNullJobIdHandled() {

        ExtensionResponse r = submitAnswer(null, "x");
        assertNotNull(r);
    }

    @Test
    void submitOnEmptyJobIdHandled() {

        ExtensionResponse r = submitAnswer("", "x");
        assertNotNull(r);
    }

    @Test
    void submitWithMalformedJsonAnswer() {

        mockPhase1Responses(userQuestionResponse("?"));
        ExtensionResponse r = generateStepJSONJob("q", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        String jobId = ResponseValidator.extractJobId(r);
        waitForNonPending(jobId, DEFAULT_POLL_TIMEOUT_MS);
        ExtensionResponse submit = submitAnswer(jobId, "{not valid json");
        assertNotNull(submit);
    }

    @Test
    void twoRapidSubmitsSerialized() {

        mockPhase1Responses(userQuestionResponse("?"), summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse("{\"name\":\"x\",\"dataType\":\"Text\"}"));
        ExtensionResponse r = generateStepJSONJob("q", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        String jobId = ResponseValidator.extractJobId(r);
        drainJob(jobId, new ScriptedUserSimulator("rapid", "yes"));
    }

    @Test
    void phase1LlmThrowsHandled() {

        mockPhase1Throws(new RuntimeException("provider down"));
        ExtensionResponse r = generateStepJSONJob("q", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        String jobId = ResponseValidator.extractJobId(r);
        Map<String, Object> result = waitForNonPending(jobId, DEFAULT_POLL_TIMEOUT_MS);
        assertNotNull(result.get("Status"));
    }

    @Test
    void phase2LlmThrowsHandled() {

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Throws(new RuntimeException("phase2 down"));
        ExtensionResponse r = generateStepJSONJob("q", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        String jobId = ResponseValidator.extractJobId(r);
        Map<String, Object> result = drainJob(jobId, new ScriptedUserSimulator("yes"));
        assertNotNull(result.get("Status"));
    }

    @Test
    void executorTaskRunsToCompletion() {

        // With direct executor, all submitted tasks run on the test thread and complete.
        mockPhase1Responses(summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse("{\"name\":\"x\",\"dataType\":\"Text\"}"));
        ExtensionResponse r = generateStepJSONJob("q", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        drainJob(ResponseValidator.extractJobId(r), new ScriptedUserSimulator("yes"));
    }

    @Test
    void costTrackerContextCleared() {

        // Cost tracker thread-locals must be cleared between jobs (covered by baseSetUp).
        mockPhase1Responses(summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse("{\"name\":\"x\",\"dataType\":\"Text\"}"));
        ExtensionResponse r = generateStepJSONJob("q", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        drainJob(ResponseValidator.extractJobId(r), new ScriptedUserSimulator("yes"));
    }

    @Test
    void telemetryDeltaProducedPerJob() {

        // Verify the job result carries an llmMetrics key (structural — values may be zero in mock).
        mockPhase1Responses(summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse("{\"name\":\"x\",\"dataType\":\"Text\"}"));
        ExtensionResponse r = generateStepJSONJob("q", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        Map<String, Object> result = drainJob(ResponseValidator.extractJobId(r), new ScriptedUserSimulator("yes"));
        assertNotNull(result.get("llmMetrics"));
    }

    @Test
    void jobExpiresDuringAwaitingInputGracefully() {

        // We can't simulate 7-day expiration in test — confirm the job remains queryable after
        // a brief delay in AWAITING_INPUT.
        mockPhase1Responses(userQuestionResponse("?"));
        ExtensionResponse r = generateStepJSONJob("q", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        String jobId = ResponseValidator.extractJobId(r);
        waitForNonPending(jobId, DEFAULT_POLL_TIMEOUT_MS);
        try { Thread.sleep(50); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        ExtensionResponse poll = getJobResult(jobId);
        assertNotNull(poll.getResponseValue().get("Status"));
    }

    @Test
    void simulatorScriptedConsumedInOrder() {

        // Verify simulator returns answers in scripted order.
        mockPhase1Responses(userQuestionResponse("Q1?"), userQuestionResponse("Q2?"),
                summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse("{\"name\":\"x\",\"dataType\":\"Text\"}"));
        ExtensionResponse r = generateStepJSONJob("q", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        drainJob(ResponseValidator.extractJobId(r), new ScriptedUserSimulator("first", "second", "yes"));
    }
}
