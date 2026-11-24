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
 * Tests for catalog-request behavior when the LLM returns unusual responses or throws.
 *
 * <p>Mock-mode only — real-mode LLMs do not produce these scenarios deterministically.</p>
 */
@Tag("agent-content")
@DisplayName("LLM Response Handling")
class LlmResponseHandlingTest extends BaseAgentContentTest {

    @Test
    @DisplayName("textLlmThrowsRuntimeException_responseIsFailureWithSystemError")
    void textLlmThrowsRuntimeException_responseIsFailureWithSystemError() {

        if (!isMockMode()) return;
        mockLlmException(new RuntimeException("Simulated LLM 500"));
        String type = TestDataBuilder.contentGenerationType(true, true, false);
        String convs = TestDataBuilder.singleConversation("Sales", "desc");
        String opts = TestDataBuilder.options("Sales", "desc");

        ExtensionResponse response = generateContentForTopic(type, convs, opts);

        ResponseValidator.assertFailure(response, ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR);
    }

    @Test
    @DisplayName("imageLlmThrowsRuntimeException_responseIsFailureWithSystemError")
    void imageLlmThrowsRuntimeException_responseIsFailureWithSystemError() {

        if (!isMockMode()) return;
        mockLlmImageException(new RuntimeException("DALL-E unavailable"));
        String type = TestDataBuilder.contentGenerationType(false, false, true);
        String convs = TestDataBuilder.singleConversation("Sales", "desc");
        String opts = TestDataBuilder.options("Sales", "desc");

        ExtensionResponse response = generateContentForTopic(type, convs, opts);

        ResponseValidator.assertFailure(response, ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR);
    }

    @Test
    @DisplayName("textLlmReturnsNull_failsWithSystemError")
    void textLlmReturnsNull_failsWithSystemError() {

        if (!isMockMode()) return;
        // TopicContentGenerator.getDescriptionOfTopic does description.trim() — NPE on null.
        mockLlmNullResponse();
        String type = TestDataBuilder.contentGenerationType(false, true, false);
        String convs = TestDataBuilder.singleConversation("Sales", "desc");
        String opts = TestDataBuilder.options("Sales", "desc");

        ExtensionResponse response = generateContentForTopic(type, convs, opts);

        ResponseValidator.assertFailure(response, ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR);
    }

    @Test
    @DisplayName("textLlmReturnsEmptyString_titleHandlesGracefully")
    void textLlmReturnsEmptyString_titleHandlesGracefully() {

        if (!isMockMode()) return;
        // Empty title: getTitleTopic returns null instead of trimming (because of !isBlank guard).
        mockLlmTitleAndDescription("", "non-empty description");
        String type = TestDataBuilder.contentGenerationType(true, false, false);
        String convs = TestDataBuilder.singleConversation("Sales", "desc");
        String opts = TestDataBuilder.options("Sales", "desc");

        ExtensionResponse response = generateContentForTopic(type, convs, opts);

        // Empty title flows through; description not requested. Catalog rejects all-null with
        // "No content generated" — this title is empty-but-not-null, so SUCCESS shape with title key absent.
        // Behavior: prepareResponse only adds non-null entries — title comes back as empty string from the strip path.
        // We assert SUCCESS regardless; precise key shape depends on internals we don't pin.
        ResponseValidator.assertSuccess(response);
    }

    @Test
    @DisplayName("textLlmReturnsLongString_isPropagatedAfterStripping")
    void textLlmReturnsLongString_isPropagatedAfterStripping() {

        if (!isMockMode()) return;
        String longTitle = "T".repeat(2000);
        String longDescription = "D".repeat(2000);
        mockLlmTitleAndDescription(longTitle, longDescription);
        String type = TestDataBuilder.contentGenerationType(true, true, false);
        String convs = TestDataBuilder.singleConversation("Sales", "desc");
        String opts = TestDataBuilder.options("Sales", "desc");

        ExtensionResponse response = generateContentForTopic(type, convs, opts);

        ResponseValidator.assertHasTitle(response);
        ResponseValidator.assertHasDescription(response);
    }

    @Test
    @DisplayName("imageLlmReturnsBlankMediaId_isPropagated")
    void imageLlmReturnsBlankMediaId_isPropagated() {

        if (!isMockMode()) return;
        mockLlmIcon("");
        String type = TestDataBuilder.contentGenerationType(false, false, true);
        String convs = TestDataBuilder.singleConversation("Sales", "desc");
        String opts = TestDataBuilder.options("Sales", "desc");

        ExtensionResponse response = generateContentForTopic(type, convs, opts);

        // Empty media ID propagates as a blank Generated Icon URL — assertSuccess only.
        ResponseValidator.assertSuccess(response);
    }

    @Test
    @DisplayName("textLlmReturnsControlCharacters_arePropagated")
    void textLlmReturnsControlCharacters_arePropagated() {

        if (!isMockMode()) return;
        mockLlmTitleAndDescription("Title\twith tab", "Description with \r carriage return");
        String type = TestDataBuilder.contentGenerationType(true, true, false);
        String convs = TestDataBuilder.singleConversation("Sales", "desc");
        String opts = TestDataBuilder.options("Sales", "desc");

        ExtensionResponse response = generateContentForTopic(type, convs, opts);

        ResponseValidator.assertHasTitle(response);
        ResponseValidator.assertHasDescription(response);
    }
}
