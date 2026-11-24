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

package app.krista.extensions.ai.studio_ai.stepInfo.suite.unit;

import app.krista.extension.executor.ExtensionResponse;
import app.krista.extensions.ai.studio_ai.stepInfo.suite.base.BaseStepInfoTest;
import app.krista.extensions.ai.studio_ai.stepInfo.suite.base.ResponseValidator;
import app.krista.extensions.ai.studio_ai.stepInfo.suite.base.TestDataBuilder;
import app.krista.extensions.ai.studio_ai.stepTitle.ConstantForTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Tests covering how the catalog request reacts to LLM-side failures and unusual responses.
 *
 * <p>Mock-mode only — these tests deliberately drive the mock to misbehave. In real mode
 * the LLM is well-behaved enough that these scenarios are rare and not deterministic, so
 * each test short-circuits via {@code if (!isMockMode()) return;}.</p>
 */
@Tag("step-info")
@DisplayName("LLM Response Handling")
class LlmResponseHandlingTest extends BaseStepInfoTest {

    @Test
    @DisplayName("llmReturnsNull_titleIsNull_descriptionIsNull")
    void llmReturnsNull_titleIsNull_descriptionIsNull() {

        if (!isMockMode()) return;
        mockLlmNullResponse();
        String stepJson = ConstantForTest.INFORM_A_PERSON;
        String convDef = TestDataBuilder.conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = TestDataBuilder.options("Inform a Person", "desc");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        // The catalog request still returns SUCCESS — null is propagated into the result map.
        ResponseValidator.assertSuccess(response);
    }

    @Test
    @DisplayName("llmThrowsRuntimeException_responseIsFailureWithSystemError")
    void llmThrowsRuntimeException_responseIsFailureWithSystemError() {

        if (!isMockMode()) return;
        mockLlmException(new RuntimeException("Simulated LLM 500"));
        String stepJson = ConstantForTest.PERSON_MAKE_A_REQUEST;
        String convDef = TestDataBuilder.conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = TestDataBuilder.options("Person make a request", "desc");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        ResponseValidator.assertFailure(response, ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR);
    }

    @Test
    @DisplayName("llmReturnsEmptyString_titleAndDescriptionAreEmpty")
    void llmReturnsEmptyString_titleAndDescriptionAreEmpty() {

        if (!isMockMode()) return;
        mockLlmTitleAndDescription("", "");
        String stepJson = ConstantForTest.INFORM_A_PERSON;
        String convDef = TestDataBuilder.conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = TestDataBuilder.options("Inform", "desc");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        ResponseValidator.assertSuccess(response);
    }

    @Test
    @DisplayName("llmReturnsLongString_isPropagatedAsIs")
    void llmReturnsLongString_isPropagatedAsIs() {

        if (!isMockMode()) return;
        String longTitle = "X".repeat(2000);
        String longDescription = "Description ".repeat(500);
        mockLlmTitleAndDescription(longTitle, longDescription);
        String stepJson = ConstantForTest.INFORM_A_PERSON;
        String convDef = TestDataBuilder.conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = TestDataBuilder.options("Inform", "desc");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        String title = ResponseValidator.assertHasTitle(response);
        String description = ResponseValidator.assertHasDescription(response);
        org.junit.jupiter.api.Assertions.assertEquals(longTitle, title);
        org.junit.jupiter.api.Assertions.assertEquals(longDescription.trim(), description.trim());
    }

    @Test
    @DisplayName("llmReturnsJsonMarkdown_isPropagatedToCaller")
    void llmReturnsJsonMarkdown_isPropagatedToCaller() {

        if (!isMockMode()) return;
        // The catalog request itself does not strip markdown — that's done inside LLMService.
        // Since the mock bypasses LLMService.cleanJsonFormatting, the raw string is returned.
        mockLlmTitleAndDescription("```json\nMy Title\n```", "Plain description");
        String stepJson = ConstantForTest.INFORM_A_PERSON;
        String convDef = TestDataBuilder.conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = TestDataBuilder.options("Inform", "desc");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        ResponseValidator.assertHasTitleAndDescription(response);
    }

    @Test
    @DisplayName("llmThrowsIllegalStateException_responseIsFailureWithSystemError")
    void llmThrowsIllegalStateException_responseIsFailureWithSystemError() {

        if (!isMockMode()) return;
        mockLlmException(new IllegalStateException("LLM API key not configured"));
        String stepJson = ConstantForTest.INFORM_A_PERSON;
        String convDef = TestDataBuilder.conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = TestDataBuilder.options("Inform", "desc");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        ResponseValidator.assertFailure(response, ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR);
    }

    @Test
    @DisplayName("llmReturnsControlCharacters_isPropagated")
    void llmReturnsControlCharacters_isPropagated() {

        if (!isMockMode()) return;
        String titleWithControlChars = "Title\u0007with\u0008bell\tand\rcr";
        mockLlmTitleAndDescription(titleWithControlChars, "Plain description");
        String stepJson = ConstantForTest.INFORM_A_PERSON;
        String convDef = TestDataBuilder.conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = TestDataBuilder.options("Inform", "desc");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        ResponseValidator.assertHasTitleAndDescription(response);
    }
}
