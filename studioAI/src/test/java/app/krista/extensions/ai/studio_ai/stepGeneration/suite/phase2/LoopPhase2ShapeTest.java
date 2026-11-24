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

package app.krista.extensions.ai.studio_ai.stepGeneration.suite.phase2;

import app.krista.extension.executor.ExtensionResponse;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.BaseStepGenerationTest;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.ResponseValidator;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.TestDataBuilder;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.fixtures.StepFixtures;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.simulator.ScriptedUserSimulator;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Section 2.7 — Loop ({@code CST_1100}) Phase 2 shape verification.
 *
 * <p>Two loop modes — condition-based and collection-based.</p>
 */
@Tag("step-generation")
@Tag("real-mode")
class LoopPhase2ShapeTest extends BaseStepGenerationTest {

    private static final String STEP_TYPE = "CST_1100";

    private static String conditionLoop(String condition, int maxLoopCount, String title) {

        return "{\"condition\":" + jsonString(condition)
                + ",\"maxLoopCount\":" + maxLoopCount
                + ",\"title\":" + jsonString(title) + "}";
    }

    private static String listLoop(String listVariable, String title) {

        return "{\"listVariable\":" + jsonString(listVariable)
                + ",\"title\":" + jsonString(title) + "}";
    }

    private static String[] repeat(String response, int times) {

        String[] arr = new String[times];
        for (int i = 0; i < times; i++) {
            arr[i] = response;
        }
        return arr;
    }

    @Test
    void loopingTypeAndMaxLoopCountInAttributes() {

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("loop"));
        mockPhase2Responses(repeat(conditionLoop(
                "current.counter > 10", 500, "Repeat"), 5));

        Map<String, Object> result = runShape("Loop");
        String generated = ResponseValidator.extractGeneratedResult(result);
        assertTrue(generated.contains("loopingType"),
                "Loop attributes must include loopingType key");
        assertTrue(generated.contains("maxLoopCount"),
                "Loop attributes must include maxLoopCount key");
    }

    @Test
    void defaultMaxLoopCountIs500() {

        // Mock-only: asserts that the builder round-trips the 500 maxLoopCount from the mock Phase 2
        // stub. In real mode the real LLM may emit a different value.
        Assumptions.assumeTrue(isMockMode(),
                "Asserts on builder round-trip of mock Phase 2 stub values — mock-only.");

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("loop"));
        mockPhase2Responses(repeat(conditionLoop("true", 500, "Default loop"), 5));

        Map<String, Object> result = runShape("Loop with default max");
        String generated = ResponseValidator.extractGeneratedResult(result);
        assertTrue(generated.contains("500"),
                "Default maxLoopCount value 500 must be present in step JSON");
    }

    @Test
    void titlePreservedAtTopLevel() {

        // Mock-only: asserts that the builder round-trips the specific title from the mock Phase 2
        // stub. In real mode the real LLM generates its own title.
        Assumptions.assumeTrue(isMockMode(),
                "Asserts on builder round-trip of mock Phase 2 stub values — mock-only.");

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("iterate"));
        mockPhase2Responses(repeat(listLoop("current.batch", "Process Batch Items"), 5));

        Map<String, Object> result = runShape("Iterate batch list");
        String generated = ResponseValidator.extractGeneratedResult(result);
        assertTrue(generated.contains("Process Batch Items"),
                "Loop title from Phase 2 LLM must round-trip to the top-level title");
    }

    @Test
    void branchingGroupsTasksKeyPresent() {

        // Loop step has a special branchingGroups.tasks structure for iteration tasks.
        mockPhase1Responses(summaryResponse("F"), confirmedResponse("iterate"));
        mockPhase2Responses(repeat(listLoop("current.items", "Iterate items"), 5));

        Map<String, Object> result = runShape("Iterate items");
        String generated = ResponseValidator.extractGeneratedResult(result);
        assertTrue(generated.contains("branchingGroups"),
                "Loop step JSON must carry branchingGroups for sub-tasks");
        assertTrue(generated.contains("\"tasks\""),
                "Loop branchingGroups must carry the 'tasks' key");
    }

    private Map<String, Object> runShape(String query) {

        ExtensionResponse r = generateStepJSONJob(query, TestDataBuilder.conversation().build(),
                StepFixtures.blankStepJson(STEP_TYPE), STEP_TYPE,
                TestDataBuilder.options().build(), "");
        String jobId = ResponseValidator.extractJobId(r);
        app.krista.extensions.ai.studio_ai.stepGeneration.suite.simulator.UserSimulator chosen
                = isMockMode() ? new ScriptedUserSimulator("yes")
                : new app.krista.extensions.ai.studio_ai.stepGeneration.suite.simulator.HaikuUserSimulator(query);
        Map<String, Object> result = drainJob(jobId, chosen);
        ResponseValidator.assertStatusComplete(result);
        return result;
    }
}
