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

package app.krista.extensions.ai.studio_ai.conversationContent.suite;

import app.krista.extension.executor.ExtensionResponse;
import app.krista.extensions.ai.studio_ai.conversationContent.suite.base.BaseConversationContentTest;
import app.krista.extensions.ai.studio_ai.conversationContent.suite.base.ResponseValidator;
import app.krista.extensions.ai.studio_ai.conversationContent.suite.base.TestDataBuilder;
import app.krista.extensions.ai.studio_ai.stepTitle.ConstantForTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Tag;

import java.util.List;

/**
 * Repeats the highest-variance scenarios to catch flake.
 * 3 methods × 3 reps = 9 runs.
 */
@Tag("conversation-content")
@Tag("conversation-content-flake")
@DisplayName("Flake Check")
class FlakeCheckTest extends BaseConversationContentTest {

    @RepeatedTest(value = 3, name = "flake_titleAndDescription [{currentRepetition}/{totalRepetitions}]")
    void flake_titleAndDescription() {

        String type = TestDataBuilder.contentGenerationType(true, true, false);
        String convs = TestDataBuilder.defaultSingleStepConversation();
        String opts = TestDataBuilder.options("OrderMgmt", "Order management");

        ExtensionResponse response = generateContentForConversation(type, convs, opts);

        ResponseValidator.assertHasTitle(response);
        ResponseValidator.assertHasDescription(response);
    }

    @RepeatedTest(value = 3, name = "flake_multiStepConversation [{currentRepetition}/{totalRepetitions}]")
    void flake_multiStepConversation() {

        String convs = TestDataBuilder.conversationWithSteps(List.of(
                ConstantForTest.PERSON_MAKE_A_REQUEST,
                ConstantForTest.MAKE_A_DECISION_WITH_SWITCH_CASE,
                ConstantForTest.INFORM_A_PERSON,
                ConstantForTest.END_OF_CONVERSATION_MAIN));
        String type = TestDataBuilder.contentGenerationType(true, true, false);
        String opts = TestDataBuilder.options("MultiStep", "Multi-step conversation");

        ExtensionResponse response = generateContentForConversation(type, convs, opts);

        ResponseValidator.assertHasTitle(response);
        ResponseValidator.assertHasDescription(response);
    }

    @RepeatedTest(value = 3, name = "flake_allThree [{currentRepetition}/{totalRepetitions}]")
    void flake_allThree() {

        String type = TestDataBuilder.contentGenerationType(true, true, true);
        String convs = TestDataBuilder.defaultSingleStepConversation();
        String opts = TestDataBuilder.options("Reporting", "Reporting workflows");

        ExtensionResponse response = generateContentForConversation(type, convs, opts);

        ResponseValidator.assertHasTitle(response);
        ResponseValidator.assertHasDescription(response);
        ResponseValidator.assertHasIconUrl(response);
    }
}
