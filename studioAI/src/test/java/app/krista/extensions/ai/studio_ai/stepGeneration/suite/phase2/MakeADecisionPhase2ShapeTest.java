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
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.StepJsonAssertions;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.TestDataBuilder;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.fixtures.StepFixtures;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.simulator.ScriptedUserSimulator;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Section 2.6 — Make a Decision ({@code CST_1070}) Phase 2 shape verification.
 *
 * <p>Three decision types — {@code condition}, {@code pathVariable} (switch), and
 * {@code pathBasedOnValuePresent}. Each has a different top-level emission key.</p>
 */
@Tag("step-generation")
@Tag("real-mode")
class MakeADecisionPhase2ShapeTest extends BaseStepGenerationTest {

    private static final String STEP_TYPE = "CST_1070";

    private static String conditionDecision(String condition, String title) {

        return "{\"condition\":" + jsonString(condition) + ",\"title\":" + jsonString(title) + "}";
    }

    private static String presenceDecision(String varsJsonArray, String title) {

        return "{\"pathBasedOnValuePresent\":[" + varsJsonArray + "]"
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
    void conditionAttributesStructureExpressionDTO() {

        // The condition flavor of CST_1070 produces attributes.condition as an Expression DTO
        // (type, expression, yieldValue=Boolean, language=Formula, consumedVariables).
        mockPhase1Responses(summaryResponse("F"), confirmedResponse("decide"));
        mockPhase2Responses(repeat(conditionDecision(
                "current.age > 18", "Make a decision based on age"), 5));

        Map<String, Object> result = runShape("If age > 18");
        String generated = ResponseValidator.extractGeneratedResult(result);
        assertTrue(generated.contains("\"condition\""),
                "attributes.condition must be present");
        assertTrue(generated.contains("\"yieldValue\":\"Boolean\"")
                        || generated.contains("\"yieldValue\" : \"Boolean\""),
                "condition.yieldValue must be Boolean");
        assertTrue(generated.contains("\"language\":\"Formula\"")
                        || generated.contains("\"language\" : \"Formula\""),
                "condition.language must be Formula");
    }

    @Test
    void titleAtTopLevel() {

        // Mock-only: asserts that the builder round-trips the specific title from the mock Phase 2
        // stub. In real mode the real LLM generates its own title.
        Assumptions.assumeTrue(isMockMode(),
                "Asserts on builder round-trip of mock Phase 2 stub values — mock-only.");

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("decide"));
        mockPhase2Responses(repeat(conditionDecision(
                "current.x > 0", "Custom Title Here"), 5));

        Map<String, Object> result = runShape("Decide on x");
        String generated = ResponseValidator.extractGeneratedResult(result);
        assertTrue(generated.contains("Custom Title Here"),
                "LLM-supplied title must round-trip to the top-level title field");
    }

    @Test
    void branchingGroupsPathsKeyPresent() {

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("decide"));
        mockPhase2Responses(repeat(conditionDecision(
                "current.x > 0", "Decide"), 5));

        Map<String, Object> result = runShape("Decide");
        String generated = ResponseValidator.extractGeneratedResult(result);
        assertTrue(generated.contains("branchingGroups"),
                "Decision step must carry branchingGroups for path routing");
    }

    @Test
    void presenceDecisionPathReachesCompletion() {

        // Data-presence decision (pathBasedOnValuePresent key) — distinct top-level shape from
        // the condition flavor. Verify it engages the builder and produces CST_1070.
        mockPhase1Responses(summaryResponse("F"), confirmedResponse("presence"));
        mockPhase2Responses(repeat(presenceDecision(
                "\"current.email\",\"current.phone\"", "Route by contact"), 5));

        Map<String, Object> result = runShape("Route by which contact field is present");
        StepJsonAssertions.on(ResponseValidator.extractGeneratedResult(result))
                .hasType(STEP_TYPE);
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
