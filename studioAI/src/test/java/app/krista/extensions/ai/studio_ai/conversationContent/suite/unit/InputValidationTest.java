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

package app.krista.extensions.ai.studio_ai.conversationContent.suite.unit;

import app.krista.extension.executor.ExtensionResponse;
import app.krista.extensions.ai.studio_ai.conversationContent.suite.base.BaseConversationContentTest;
import app.krista.extensions.ai.studio_ai.conversationContent.suite.base.ResponseValidator;
import app.krista.extensions.ai.studio_ai.conversationContent.suite.base.TestDataBuilder;
import app.krista.extensions.ai.studio_ai.stepTitle.ConstantForTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Validation tests for malformed or missing inputs at the
 * {@code generateContentForConversation} entry point.
 */
@Tag("conversation-content")
@DisplayName("Input Validation")
class InputValidationTest extends BaseConversationContentTest {

    @Test
    @DisplayName("validation_malformedContentGenerationTypeJson_failsWithSystemError")
    void validation_malformedContentGenerationTypeJson_failsWithSystemError() {

        String convs = TestDataBuilder.defaultSingleStepConversation();
        String opts = TestDataBuilder.options("Sales", "desc");

        ExtensionResponse response = generateContentForConversation("{ broken: json", convs, opts);

        ResponseValidator.assertFailure(response, ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR);
    }

    @Test
    @DisplayName("validation_malformedConversationsJson_failsWithSystemError")
    void validation_malformedConversationsJson_failsWithSystemError() {

        String type = TestDataBuilder.contentGenerationType(true, true, false);
        String opts = TestDataBuilder.options("Sales", "desc");

        ExtensionResponse response = generateContentForConversation(type, "{not valid", opts);

        ResponseValidator.assertFailure(response, ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR);
    }

    @Test
    @DisplayName("validation_malformedOptionsJson_failsWithSystemError")
    void validation_malformedOptionsJson_failsWithSystemError() {

        String type = TestDataBuilder.contentGenerationType(true, true, false);
        String convs = TestDataBuilder.defaultSingleStepConversation();

        ExtensionResponse response = generateContentForConversation(type, convs, "{ broken json:");

        ResponseValidator.assertFailure(response, ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR);
    }

    @Test
    @DisplayName("validation_conversationWithoutStarterStep_failsWithSystemError")
    void validation_conversationWithoutStarterStep_failsWithSystemError() {

        // ConversationContextExtractor requires PersonMakesARequest or SystemTrigger as first step.
        // A conversation containing only InformAPerson throws "No valid starting step found".
        String convs = TestDataBuilder.conversationStartingWith(ConstantForTest.INFORM_A_PERSON);
        String type = TestDataBuilder.contentGenerationType(true, true, false);
        String opts = TestDataBuilder.options("Sales", "desc");

        ExtensionResponse response = generateContentForConversation(type, convs, opts);

        ResponseValidator.assertFailure(response, ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR);
    }

    @Test
    @DisplayName("validation_emptyStepsArray_failsWithSystemError")
    void validation_emptyStepsArray_failsWithSystemError() {

        String convs = "{\"id\":{\"id\":\"CD_x\"},\"title\":\"t\",\"description\":\"d\","
                + "\"mainStepId\":{\"id\":\"CS_x\"},\"steps\":[]}";
        String type = TestDataBuilder.contentGenerationType(true, true, false);
        String opts = TestDataBuilder.options("Sales", "desc");

        ExtensionResponse response = generateContentForConversation(type, convs, opts);

        ResponseValidator.assertFailure(response, ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR);
    }

    @Test
    @DisplayName("validation_missingConversationNameKey_failsWithSystemError")
    void validation_missingConversationNameKey_failsWithSystemError() {

        // ConversationContentGenerator.getSystemPromptForDescriptionAndTitle calls
        // options.get(CONVERSATION_NAME).toString() — missing key NPEs.
        String type = TestDataBuilder.contentGenerationType(true, false, false);
        String convs = TestDataBuilder.defaultSingleStepConversation();

        ExtensionResponse response = generateContentForConversation(type, convs, "{}");

        ResponseValidator.assertFailure(response, ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR);
    }

    @Test
    @DisplayName("validation_missingTitleFlagKey_failsWithSystemError")
    void validation_missingTitleFlagKey_failsWithSystemError() {

        // (boolean) cast on null → NPE.
        String convs = TestDataBuilder.defaultSingleStepConversation();
        String opts = TestDataBuilder.options("Sales", "desc");

        ExtensionResponse response = generateContentForConversation(
                "{\"description\":true,\"icon\":false}", convs, opts);

        ResponseValidator.assertFailure(response, ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR);
    }

    @Test
    @DisplayName("validation_titleFlagAsString_failsWithSystemError")
    void validation_titleFlagAsString_failsWithSystemError() {

        String type = "{\"title\":\"yes\",\"description\":false,\"icon\":false}";
        String convs = TestDataBuilder.defaultSingleStepConversation();
        String opts = TestDataBuilder.options("Sales", "desc");

        ExtensionResponse response = generateContentForConversation(type, convs, opts);

        ResponseValidator.assertFailure(response, ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR);
    }
}
