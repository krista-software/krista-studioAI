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

package app.krista.extensions.ai.studio_ai.stepGeneration.suite;

import app.krista.extension.executor.ExtensionResponse;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.BaseStepGenerationTest;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.ResponseValidator;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.TestDataBuilder;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.fixtures.StepFixtures;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.simulator.ScriptedUserSimulator;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Section 13 — Performance baseline (4 tests).
 *
 * <p>Single-shot timing thresholds in mock mode. The thresholds are deliberately generous so
 * legitimate variance does not cause false alarms; the goal is to surface multi-order regressions.</p>
 */
@Tag("step-generation")
class PerformanceBaselineTest extends BaseStepGenerationTest {

    private String defaultConv() { return TestDataBuilder.conversation().build(); }
    private String defaultOpts() { return TestDataBuilder.options().build(); }
    private String blankStep() { return StepFixtures.blankStepJson("CST_1040"); }

    @Test
    void phase1OnlyUnder1500ms() {

        mockPhase1Responses(userQuestionResponse("?"));
        long start = System.currentTimeMillis();
        ExtensionResponse r = generateStepJSONJob("q", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        String jobId = ResponseValidator.extractJobId(r);
        waitForNonPending(jobId, DEFAULT_POLL_TIMEOUT_MS);
        long elapsed = System.currentTimeMillis() - start;
        assertTrue(elapsed < 1500, "Phase 1 only must complete under 1.5s. Got: " + elapsed + "ms");
    }

    @Test
    void phase2OnlyUnder1500ms() {

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse("{\"name\":\"x\",\"dataType\":\"Text\"}"));
        ExtensionResponse r = generateStepJSONJob("q", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        String jobId = ResponseValidator.extractJobId(r);
        waitForNonPending(jobId, DEFAULT_POLL_TIMEOUT_MS);
        long start = System.currentTimeMillis();
        submitAnswer(jobId, "yes");
        Map<String, Object> result = waitForNonPending(jobId, DEFAULT_POLL_TIMEOUT_MS);
        long elapsed = System.currentTimeMillis() - start;
        ResponseValidator.assertStatusComplete(result);
        assertTrue(elapsed < 1500, "Phase 2 portion must complete under 1.5s. Got: " + elapsed + "ms");
    }

    @Test
    void fullSingleTurnUnder3s() {

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse("{\"name\":\"x\",\"dataType\":\"Text\"}"));
        long start = System.currentTimeMillis();
        ExtensionResponse r = generateStepJSONJob("q", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        drainJob(ResponseValidator.extractJobId(r), new ScriptedUserSimulator("yes"));
        long elapsed = System.currentTimeMillis() - start;
        assertTrue(elapsed < 3000, "Full single-turn flow must complete under 3s. Got: " + elapsed + "ms");
    }

    @Test
    void fiveTurnOrchestrationUnder5s() {

        mockPhase1Responses(
                userQuestionResponse("?"), userQuestionResponse("?"),
                userQuestionResponse("?"), summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse("{\"name\":\"x\",\"dataType\":\"Text\"}"));
        long start = System.currentTimeMillis();
        ExtensionResponse r = generateStepJSONJob("q", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        drainJob(ResponseValidator.extractJobId(r), new ScriptedUserSimulator("a1", "a2", "a3", "yes"));
        long elapsed = System.currentTimeMillis() - start;
        assertTrue(elapsed < 5000, "Five-turn orchestration must complete under 5s. Got: " + elapsed + "ms");
    }
}
