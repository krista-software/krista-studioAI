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
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Tag;

/**
 * Repeatedly executes scenarios that exercise LLM non-determinism to catch flake.
 *
 * <p>Picked because they are the most common production paths and the most likely to drift
 * if the prompt is brittle:</p>
 * <ul>
 *   <li>Inform-a-Person form generation (rich attributes, role context)</li>
 *   <li>MakeADecision switch case (sub-type dispatch)</li>
 *   <li>AskKristaAi SOLVE_A_PROBLEM (deeply nested attributes)</li>
 * </ul>
 *
 * <p>Each repeats 3× → 9 runs total. Tagged with {@code step-info-flake} so the
 * {@code stepInfoFlakeCheck} gradle task picks them up. Also tagged with {@code step-info}
 * so the regular task includes them.</p>
 */
@Tag("step-info")
@Tag("step-info-flake")
@DisplayName("Flake Check")
class FlakeCheckTest extends BaseStepInfoTest {

    @RepeatedTest(value = 3, name = "flake_informAPerson [{currentRepetition}/{totalRepetitions}]")
    void flake_informAPerson() {

        String stepJson = ConstantForTest.INFORM_A_PERSON;
        String convDef = TestDataBuilder.conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = TestDataBuilder.options("Inform a Person", "Notify users about updates");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        ResponseValidator.assertHasTitleAndDescription(response);
    }

    @RepeatedTest(value = 3, name = "flake_makeADecisionSwitchCase [{currentRepetition}/{totalRepetitions}]")
    void flake_makeADecisionSwitchCase() {

        String stepJson = ConstantForTest.MAKE_A_DECISION_WITH_SWITCH_CASE;
        String convDef = TestDataBuilder.conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = TestDataBuilder.options("Make a Decision", "Switch on incoming variable");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        ResponseValidator.assertHasTitleAndDescription(response);
    }

    @RepeatedTest(value = 3, name = "flake_askKristaAiSolveAProblem [{currentRepetition}/{totalRepetitions}]")
    void flake_askKristaAiSolveAProblem() {

        String stepJson = ConstantForTest.ASK_KRISTA_AI_SOLVE_A_PROBLEM;
        String convDef = TestDataBuilder.conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = TestDataBuilder.options("Ask Krista AI", "Solve a problem variant");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        ResponseValidator.assertHasTitleAndDescription(response);
    }
}
