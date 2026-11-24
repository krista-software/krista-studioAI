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

package app.krista.extensions.ai.studio_ai.solveAProblem.suite.unit;

import app.krista.extension.executor.ExtensionResponse;
import app.krista.extensions.ai.studio_ai.solveAProblem.suite.base.BaseSolveAProblemTest;
import app.krista.extensions.ai.studio_ai.solveAProblem.suite.base.TestDataBuilder;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for LLM response handling: null, empty, non-JSON, whitespace, exceptions, malformed.
 *
 * <p><b>ALL tests in this class are mock-only.</b> They deliberately force the LLM to return
 * broken/invalid responses to verify our error handling code works correctly.
 * A real LLM will never return null or throw RuntimeException on demand — these scenarios
 * can only be tested with mocks.</p>
 *
 * <p><b>What these tests prove:</b> Our code gracefully handles every possible bad response
 * from the LLM without crashing or returning misleading results.</p>
 */
@Tag("solve-a-problem")
class LlmResponseHandlingTest extends BaseSolveAProblemTest {

    private static final String SIMPLE_INPUT = TestDataBuilder.wrapArray(
            TestDataBuilder.inputVariable("x", "Text", "test"));
    private static final String SIMPLE_EXPECTED = TestDataBuilder.wrapArray(
            TestDataBuilder.expectedOutput("result", "Text"));

    /**
     * <b>Scenario:</b> LLM returns null.
     * <p><b>Why mock-only:</b> Real LLM never returns null — it returns a string or throws.</p>
     * <p><b>What we check:</b> SYSTEM_ERROR with meaningful error message, no crash.</p>
     */
    @Test
    void llmReturnsNull() {

        if (!isMockMode()) return;

        mockLlmTextResponse(null);
        ExtensionResponse response = solve("Do something", SIMPLE_INPUT, SIMPLE_EXPECTED);
        assertFailure(response, ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR);
    }

    /**
     * <b>Scenario:</b> LLM returns empty string.
     * <p><b>Why mock-only:</b> Real LLM won't return empty string.</p>
     * <p><b>What we check:</b> SYSTEM_ERROR, not SUCCESS with empty data.</p>
     */
    @Test
    void llmReturnsEmptyString() {

        if (!isMockMode()) return;

        mockLlmTextResponse("");
        ExtensionResponse response = solve("Do something", SIMPLE_INPUT, SIMPLE_EXPECTED);
        assertFailure(response, ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR);
    }

    /**
     * <b>Scenario:</b> LLM returns plain text instead of JSON.
     * <p><b>Why mock-only:</b> Real LLM is prompted to return JSON, but this tests what happens if it doesn't.</p>
     * <p><b>What we check:</b> SYSTEM_ERROR for invalid JSON response.</p>
     */
    @Test
    void llmReturnsPlainText() {

        if (!isMockMode()) return;

        mockLlmTextResponse("I'm sorry, I cannot help with that request.");
        ExtensionResponse response = solve("Do something", SIMPLE_INPUT, SIMPLE_EXPECTED);
        assertFailure(response, ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR);
    }

    /**
     * <b>Scenario:</b> LLM returns valid JSON with extra whitespace around it.
     * <p><b>Why mock-only:</b> Tests JSON parsing robustness with whitespace.</p>
     * <p><b>What we check:</b> SUCCESS — whitespace doesn't break parsing.</p>
     */
    @Test
    void llmReturnsValidJsonWithExtraWhitespace() {

        if (!isMockMode()) return;

        String validJson = "  \n" + TestDataBuilder.mockLlmResponse(
                List.of(TestDataBuilder.directOutput("result", "Text", "hello")),
                90, "Done.") + "\n  ";
        mockLlmTextResponse(validJson);

        ExtensionResponse response = solve("Do something", SIMPLE_INPUT, SIMPLE_EXPECTED);
        JsonObject json = getResponseJson(response);
        assertEquals("hello", getOutputValue(json, "result").getAsString());
    }

    /**
     * <b>Scenario:</b> LLM throws RuntimeException (simulating API failure).
     * <p><b>Why mock-only:</b> We force the mock to throw. Real LLM failure is unpredictable.</p>
     * <p><b>What we check:</b> SYSTEM_ERROR returned, no unhandled exception propagates.</p>
     */
    @Test
    void llmThrowsRuntimeException() {

        if (!isMockMode()) return;

        mockLlmException(new RuntimeException("API rate limit exceeded"));
        ExtensionResponse response = solve("Do something", SIMPLE_INPUT, SIMPLE_EXPECTED);
        assertFailure(response, ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR);
    }

    /**
     * <b>Scenario:</b> LLM returns valid JSON but missing the "outputVariables" key.
     * <p><b>Why mock-only:</b> Real LLM is prompted to include outputVariables, but we test the miss.</p>
     * <p><b>What we check:</b> Response still SUCCESS (valid JSON passes validation), no crash.</p>
     */
    @Test
    void llmResponseMissingOutputVariables() {

        if (!isMockMode()) return;

        mockLlmTextResponse("{\"confidenceScore\":90,\"explanation\":\"No outputs.\"}");
        ExtensionResponse response = solve("Do something", SIMPLE_INPUT, SIMPLE_EXPECTED);
        assertSuccess(response);
    }

    /**
     * <b>Scenario:</b> LLM returns "outputVariables" as a string instead of array.
     * <p><b>Why mock-only:</b> Tests malformed response structure handling.</p>
     * <p><b>What we check:</b> Response still SUCCESS (valid JSON), script processor skips gracefully.</p>
     */
    @Test
    void llmResponseOutputVariablesNotArray() {

        if (!isMockMode()) return;

        mockLlmTextResponse("{\"outputVariables\":\"not an array\",\"confidenceScore\":90}");
        ExtensionResponse response = solve("Do something", SIMPLE_INPUT, SIMPLE_EXPECTED);
        assertSuccess(response);
    }
}
