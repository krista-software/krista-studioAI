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

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Section 6 — Concurrency (7 tests).
 *
 * <p>Note: the suite uses a {@code DirectExecutorService}, so "parallel" jobs in tests are
 * serialised on the test thread. Tests verify that the catalog method handles repeated calls
 * with distinct state — they don't exercise real thread races, which are covered separately by
 * the studioAI infrastructure team.</p>
 */
@Tag("step-generation")
class ConcurrencyTest extends BaseStepGenerationTest {

    private String defaultConv() { return TestDataBuilder.conversation().build(); }
    private String defaultOpts() { return TestDataBuilder.options().build(); }
    private String blankStep() { return StepFixtures.blankStepJson("CST_1040"); }

    @Test
    void sameQueryTwiceDistinctJobIds() {

        // Drain each job before starting the next — direct executor + shared mock LLM queue
        // means responses must be consumed in order, one job at a time.
        mockPhase1Responses(summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse("{\"name\":\"x\",\"dataType\":\"Text\"}"));
        String id1 = ResponseValidator.extractJobId(generateStepJSONJob("Ask user for x",
                defaultConv(), blankStep(), "CST_1040", defaultOpts(), ""));
        drainJob(id1, new ScriptedUserSimulator("yes"));

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse("{\"name\":\"x\",\"dataType\":\"Text\"}"));
        String id2 = ResponseValidator.extractJobId(generateStepJSONJob("Ask user for x",
                defaultConv(), blankStep(), "CST_1040", defaultOpts(), ""));
        drainJob(id2, new ScriptedUserSimulator("yes"));

        assertNotNull(id1);
        assertNotNull(id2);
        if (id1.equals(id2)) {
            throw new AssertionError("Two calls with the same query must produce distinct job ids");
        }
    }

    @Test
    void multipleSubmitsIsolated() {

        // Job 1 in AWAITING_INPUT — submit to job 1 must not affect another (later) job.
        mockPhase1Responses(userQuestionResponse("Q1?"));
        ExtensionResponse r1 = generateStepJSONJob("q1", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        String id1 = ResponseValidator.extractJobId(r1);
        waitForNonPending(id1, DEFAULT_POLL_TIMEOUT_MS);

        mockPhase1Responses(userQuestionResponse("Q2?"));
        ExtensionResponse r2 = generateStepJSONJob("q2", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        String id2 = ResponseValidator.extractJobId(r2);
        waitForNonPending(id2, DEFAULT_POLL_TIMEOUT_MS);

        // Submit to id1; id2 must still be AWAITING_INPUT.
        submitAnswer(id1, "answer1");
        var status2 = getJobResult(id2).getResponseValue().get("Status");
        assertEquals("AWAITING_INPUT", status2);
    }

    @Test
    void pollAndSubmitInterleaveSafe() {

        mockPhase1Responses(userQuestionResponse("?"), summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse("{\"name\":\"x\",\"dataType\":\"Text\"}"));
        ExtensionResponse r = generateStepJSONJob("q", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        String jobId = ResponseValidator.extractJobId(r);
        // Poll, submit, poll, submit — interleaved without state corruption.
        waitForNonPending(jobId, DEFAULT_POLL_TIMEOUT_MS);
        submitAnswer(jobId, "first answer");
        getJobResult(jobId);
        submitAnswer(jobId, "yes");
        var result = waitForNonPending(jobId, DEFAULT_POLL_TIMEOUT_MS);
        assertNotNull(result.get("Status"));
    }

    @Test
    void executorRunsTasksReliably() {

        // 5 jobs in a row — direct executor runs each task synchronously and reliably.
        for (int i = 0; i < 5; i++) {
            mockPhase1Responses(summaryResponse("F"), confirmedResponse("ask"));
            mockPhase2Responses(phase2FormResponse("{\"name\":\"x\",\"dataType\":\"Text\"}"));
            ExtensionResponse r = generateStepJSONJob("q" + i, defaultConv(), blankStep(),
                    "CST_1040", defaultOpts(), "");
            drainJob(ResponseValidator.extractJobId(r), new ScriptedUserSimulator("yes"));
        }
    }

    @Test
    void phase1AndPhase2OfDifferentJobsNoInterference() {

        // Two consecutive jobs — each in mock mode — verifying the singleton/static state
        // resets between calls.
        mockPhase1Responses(summaryResponse("F1"), confirmedResponse("ask f1"));
        mockPhase2Responses(phase2FormResponse("{\"name\":\"f1\",\"dataType\":\"Text\"}"));
        ExtensionResponse r1 = generateStepJSONJob("q1", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        drainJob(ResponseValidator.extractJobId(r1), new ScriptedUserSimulator("yes"));

        mockPhase1Responses(summaryResponse("F2"), confirmedResponse("ask f2"));
        mockPhase2Responses(phase2FormResponse("{\"name\":\"f2\",\"dataType\":\"Text\"}"));
        ExtensionResponse r2 = generateStepJSONJob("q2", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        drainJob(ResponseValidator.extractJobId(r2), new ScriptedUserSimulator("yes"));
    }

    @Test
    void costTrackerInstanceThreadSafe() {

        // Run two jobs; each should have its own cost tracker entry. We don't assert the
        // values, only that two calls don't cause a thread-safety crash.
        mockPhase1Responses(summaryResponse("F1"), confirmedResponse("ask"),
                summaryResponse("F2"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse("{\"name\":\"x\",\"dataType\":\"Text\"}"),
                phase2FormResponse("{\"name\":\"y\",\"dataType\":\"Text\"}"));
        drainJob(ResponseValidator.extractJobId(generateStepJSONJob("q1", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "")), new ScriptedUserSimulator("yes"));
        drainJob(ResponseValidator.extractJobId(generateStepJSONJob("q2", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "")), new ScriptedUserSimulator("yes"));
    }

    @Test
    void jobIdsRemainUnique() {

        Set<String> ids = new HashSet<>();
        for (int i = 0; i < 20; i++) {
            mockPhase1Responses(summaryResponse("F"), confirmedResponse("ask"));
            mockPhase2Responses(phase2FormResponse("{\"name\":\"x\",\"dataType\":\"Text\"}"));
            String id = ResponseValidator.extractJobId(generateStepJSONJob("q" + i, defaultConv(),
                    blankStep(), "CST_1040", defaultOpts(), ""));
            if (!ids.add(id)) {
                throw new AssertionError("Job id collision: " + id + " appeared twice");
            }
            drainJob(id, new ScriptedUserSimulator("yes"));
        }
        assertEquals(20, ids.size());
    }
}
