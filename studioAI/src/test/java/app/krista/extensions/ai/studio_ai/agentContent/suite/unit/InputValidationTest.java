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

package app.krista.extensions.ai.studio_ai.agentContent.suite.unit;

import app.krista.extension.executor.ExtensionResponse;
import app.krista.extensions.ai.studio_ai.agentContent.suite.base.BaseAgentContentTest;
import app.krista.extensions.ai.studio_ai.agentContent.suite.base.ResponseValidator;
import app.krista.extensions.ai.studio_ai.agentContent.suite.base.TestDataBuilder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Validation tests for malformed or missing inputs at the {@code generateContentForTopic}
 * entry point.
 *
 * <p>The catalog method wraps every code path in a try/catch and converts thrown exceptions
 * into FAILURE responses with SYSTEM_ERROR type.</p>
 */
@Tag("agent-content")
@DisplayName("Input Validation")
class InputValidationTest extends BaseAgentContentTest {

    @Test
    @DisplayName("validation_malformedContentGenerationTypeJson_failsWithSystemError")
    void validation_malformedContentGenerationTypeJson_failsWithSystemError() {

        String convs = TestDataBuilder.singleConversation("Sales", "Sales pipeline");
        String opts = TestDataBuilder.options("Sales", "desc");

        ExtensionResponse response = generateContentForTopic("{ broken: json", convs, opts);

        ResponseValidator.assertFailure(response, ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR);
    }

    @Test
    @DisplayName("validation_malformedConversationsJson_failsWithSystemError")
    void validation_malformedConversationsJson_failsWithSystemError() {

        String type = TestDataBuilder.contentGenerationType(true, true, false);
        String opts = TestDataBuilder.options("Sales", "desc");

        ExtensionResponse response = generateContentForTopic(type, "{not valid", opts);

        ResponseValidator.assertFailure(response, ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR);
    }

    @Test
    @DisplayName("validation_malformedOptionsJson_failsWithSystemError")
    void validation_malformedOptionsJson_failsWithSystemError() {

        String type = TestDataBuilder.contentGenerationType(true, true, false);
        String convs = TestDataBuilder.singleConversation("Sales", "desc");

        ExtensionResponse response = generateContentForTopic(type, convs, "{ broken json:");

        ResponseValidator.assertFailure(response, ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR);
    }

    @Test
    @DisplayName("validation_missingTopicNameKey_failsBecauseToStringNullPointer")
    void validation_missingTopicNameKey_failsBecauseToStringNullPointer() {

        // TopicContentGenerator.getTitleTopic calls options.get(TOPIC_NAME).toString() —
        // missing key triggers NPE which is caught and surfaced as SYSTEM_ERROR.
        String type = TestDataBuilder.contentGenerationType(true, false, false);
        String convs = TestDataBuilder.singleConversation("Sales", "desc");
        String opts = "{}"; // No topicName

        ExtensionResponse response = generateContentForTopic(type, convs, opts);

        ResponseValidator.assertFailure(response, ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR);
    }

    @Test
    @DisplayName("validation_missingConversationsKey_failsWithSystemError")
    void validation_missingConversationsKey_failsWithSystemError() {

        // Conversations payload without the "conversations" key returns null when service
        // tries to extract the list — NPE during context flattening.
        String type = TestDataBuilder.contentGenerationType(true, true, false);
        String opts = TestDataBuilder.options("Sales", "desc");

        ExtensionResponse response = generateContentForTopic(type, "{}", opts);

        ResponseValidator.assertFailure(response, ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR);
    }

    @Test
    @DisplayName("validation_emptyConversationsList_stillGeneratesTitleFromOptions")
    void validation_emptyConversationsList_stillGeneratesTitleFromOptions() {

        // Empty conversations array still produces a usable context string (just an empty quoted
        // block); the LLM call proceeds using the topicName from options. Catalog returns SUCCESS.
        String type = TestDataBuilder.contentGenerationType(true, false, false);
        String convs = "{\"conversations\":[]}";
        String opts = TestDataBuilder.options("Sales", "desc");

        ExtensionResponse response = generateContentForTopic(type, convs, opts);

        ResponseValidator.assertHasTitle(response);
    }

    @Test
    @DisplayName("validation_missingTitleFlagKey_failsWithSystemError")
    void validation_missingTitleFlagKey_failsWithSystemError() {

        // contentGenerationTypeMap.get(TITLE) returns null and the (boolean) cast NPEs.
        String convs = TestDataBuilder.singleConversation("Sales", "desc");
        String opts = TestDataBuilder.options("Sales", "desc");

        ExtensionResponse response = generateContentForTopic("{\"description\":true,\"icon\":false}", convs, opts);

        ResponseValidator.assertFailure(response, ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR);
    }

    @Test
    @DisplayName("validation_titleFlagAsString_failsWithSystemError")
    void validation_titleFlagAsString_failsWithSystemError() {

        // Boolean flags as strings cause ClassCastException at the (boolean) cast.
        String type = "{\"title\":\"true\",\"description\":false,\"icon\":false}";
        String convs = TestDataBuilder.singleConversation("Sales", "desc");
        String opts = TestDataBuilder.options("Sales", "desc");

        ExtensionResponse response = generateContentForTopic(type, convs, opts);

        ResponseValidator.assertFailure(response, ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR);
    }
}
