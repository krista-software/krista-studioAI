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

package app.krista.extensions.ai.studio_ai.stepInfo.suite;

import app.krista.extension.executor.ExtensionResponse;
import app.krista.extensions.ai.studio_ai.stepInfo.suite.base.BaseStepInfoTest;
import app.krista.extensions.ai.studio_ai.stepInfo.suite.base.ResponseValidator;
import app.krista.extensions.ai.studio_ai.stepInfo.suite.base.TestDataBuilder;
import app.krista.extensions.ai.studio_ai.stepTitle.ConstantForTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Performance baselines for the {@code generateStepInfo} pipeline.
 *
 * <p>Mock-mode only — real-mode timing is dominated by network round-trips to the LLM provider
 * and is not a useful regression signal. The thresholds below capture the cost of
 * deserialization, factory dispatch, attribute extraction, and prompt construction.</p>
 *
 * <p>Thresholds err on the generous side to avoid false alarms on slow CI runners; tighten
 * if a regression is suspected.</p>
 */
@Tag("step-info")
@DisplayName("Performance Baseline")
class PerformanceBaselineTest extends BaseStepInfoTest {

    /** Threshold for a small, simple step (PersonMakeARequest). */
    private static final long SMALL_STEP_THRESHOLD_MS = 2_000L;

    /** Threshold for a medium-complexity step (MakeADecision with switch case). */
    private static final long MEDIUM_STEP_THRESHOLD_MS = 3_000L;

    /** Threshold for the heaviest step (AskKristaAi SOLVE_A_PROBLEM, deep attribute trees). */
    private static final long LARGE_STEP_THRESHOLD_MS = 4_000L;

    @Test
    @DisplayName("performance_smallStep_personMakeARequest_underThreshold")
    void performance_smallStep_personMakeARequest_underThreshold() {

        if (!isMockMode()) return;
        String stepJson = ConstantForTest.PERSON_MAKE_A_REQUEST;
        String convDef = TestDataBuilder.conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = TestDataBuilder.options("Person make a request", "desc");

        long start = System.currentTimeMillis();
        ExtensionResponse response = generateBoth(convDef, stepId, opts);
        long duration = System.currentTimeMillis() - start;

        ResponseValidator.assertHasTitleAndDescription(response);
        assertTrue(duration < SMALL_STEP_THRESHOLD_MS,
                "Expected small-step generation under " + SMALL_STEP_THRESHOLD_MS + "ms, took " + duration + "ms");
    }

    @Test
    @DisplayName("performance_mediumStep_makeADecisionSwitchCase_underThreshold")
    void performance_mediumStep_makeADecisionSwitchCase_underThreshold() {

        if (!isMockMode()) return;
        String stepJson = ConstantForTest.MAKE_A_DECISION_WITH_SWITCH_CASE;
        String convDef = TestDataBuilder.conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = TestDataBuilder.options("Make a Decision", "Switch case on variable");

        long start = System.currentTimeMillis();
        ExtensionResponse response = generateBoth(convDef, stepId, opts);
        long duration = System.currentTimeMillis() - start;

        ResponseValidator.assertHasTitleAndDescription(response);
        assertTrue(duration < MEDIUM_STEP_THRESHOLD_MS,
                "Expected medium-step generation under " + MEDIUM_STEP_THRESHOLD_MS + "ms, took " + duration + "ms");
    }

    @Test
    @DisplayName("performance_largeStep_askKristaAiSolveAProblem_underThreshold")
    void performance_largeStep_askKristaAiSolveAProblem_underThreshold() {

        if (!isMockMode()) return;
        String stepJson = ConstantForTest.ASK_KRISTA_AI_SOLVE_A_PROBLEM;
        String convDef = TestDataBuilder.conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = TestDataBuilder.options("Ask Krista AI", "Solve a problem");

        long start = System.currentTimeMillis();
        ExtensionResponse response = generateBoth(convDef, stepId, opts);
        long duration = System.currentTimeMillis() - start;

        ResponseValidator.assertHasTitleAndDescription(response);
        assertTrue(duration < LARGE_STEP_THRESHOLD_MS,
                "Expected large-step generation under " + LARGE_STEP_THRESHOLD_MS + "ms, took " + duration + "ms");
    }
}
