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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Cross-provider parity tests. Each scenario is run against both Claude and OpenAI.
 *
 * <p>Five representative scenarios covering the breadth of step-info behavior:</p>
 * <ol>
 *   <li>Standard form-based step (PersonMakeARequest)</li>
 *   <li>Decision step with sub-type (MakeADecision with switch case)</li>
 *   <li>Loop step (RepeatLoopCollection)</li>
 *   <li>AI-prediction step (AskKristaAi PICK_ONE)</li>
 *   <li>Manage Information step</li>
 * </ol>
 *
 * <p>5 scenarios × 2 providers = 10 test runs.</p>
 */
@Tag("step-info")
@DisplayName("LLM Provider Parity")
class LlmProviderParityTest extends BaseStepInfoTest {

    @ParameterizedTest(name = "parity_personMakeARequest [{0}]")
    @ValueSource(strings = {"Claude", "OpenAI"})
    void parity_personMakeARequest(String provider) {

        reinitializeWithProvider(provider);
        String stepJson = ConstantForTest.PERSON_MAKE_A_REQUEST;
        String convDef = TestDataBuilder.conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = TestDataBuilder.options("Person make a request", "Obtain user input");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        ResponseValidator.assertHasTitleAndDescription(response);
    }

    @ParameterizedTest(name = "parity_makeADecisionSwitchCase [{0}]")
    @ValueSource(strings = {"Claude", "OpenAI"})
    void parity_makeADecisionSwitchCase(String provider) {

        reinitializeWithProvider(provider);
        String stepJson = ConstantForTest.MAKE_A_DECISION_WITH_SWITCH_CASE;
        String convDef = TestDataBuilder.conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = TestDataBuilder.options("Make a Decision", "Switch on a variable");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        ResponseValidator.assertHasTitleAndDescription(response);
    }

    @ParameterizedTest(name = "parity_repeatLoopCollection [{0}]")
    @ValueSource(strings = {"Claude", "OpenAI"})
    void parity_repeatLoopCollection(String provider) {

        reinitializeWithProvider(provider);
        String stepJson = ConstantForTest.REPEAT_LOOP_COLLECTION;
        String convDef = TestDataBuilder.conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = TestDataBuilder.options("Repeat steps", "Loop over a collection");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        ResponseValidator.assertHasTitleAndDescription(response);
    }

    @ParameterizedTest(name = "parity_askKristaAiPickOne [{0}]")
    @ValueSource(strings = {"Claude", "OpenAI"})
    void parity_askKristaAiPickOne(String provider) {

        reinitializeWithProvider(provider);
        String stepJson = ConstantForTest.ASK_KRISTA_AI_PICK_ONE;
        String convDef = TestDataBuilder.conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = TestDataBuilder.options("Ask Krista AI", "PickOne classification");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        ResponseValidator.assertHasTitleAndDescription(response);
    }

    @ParameterizedTest(name = "parity_manageInformation [{0}]")
    @ValueSource(strings = {"Claude", "OpenAI"})
    void parity_manageInformation(String provider) {

        reinitializeWithProvider(provider);
        String stepJson = ConstantForTest.MANAGE_INFO_MULTIPLE_OPERATIONS;
        String convDef = TestDataBuilder.conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = TestDataBuilder.options("Manage Information", "Multiple operations");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        ResponseValidator.assertHasTitleAndDescription(response);
    }
}
