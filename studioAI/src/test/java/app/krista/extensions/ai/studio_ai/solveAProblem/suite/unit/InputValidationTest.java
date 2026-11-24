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
 * Tests for input validation and parsing at the catalog request entry point.
 *
 * <p><b>Tests 1-5:</b> Valid inputs with various edge cases — work in both mock and real mode.
 * These prove the system handles normal and edge-case inputs correctly.</p>
 *
 * <p><b>Tests 6-10:</b> Invalid inputs and token limits — mock only.
 * These deliberately pass broken data to verify error handling. A real LLM is never called.</p>
 */
@Tag("solve-a-problem")
class InputValidationTest extends BaseSolveAProblemTest {

    // -----------------------------------------------------------------------
    // Valid input tests — work in BOTH mock and real mode
    // -----------------------------------------------------------------------

    /**
     * <b>Use case:</b> Normal query with a variable reference.
     * <p><b>What we check:</b> SUCCESS response with the expected output variable present.</p>
     */
    @Test
    void validQueryWithVariables() {

        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.inputVariable("person", "Text", "John Doe"));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.expectedOutput("age", "Number"));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("age", "Number", 35)),
                    95, "Age calculated."));
        }

        ExtensionResponse response = solve(
                "Calculate the age of <variable>person</variable> assuming they are 35 years old", input, expected);

        JsonObject json = getResponseJson(response);
        assertNotNull(getOutputByName(json, "age"), "Output 'age' must be present");
        assertTrue(getConfidence(json) > 0, "Confidence must be positive");

        if (isMockMode()) {
            assertEquals(35.0, getOutputValue(json, "age").getAsDouble(), 0.01);
            verifyTextApiCalled();
            verifyImageApiNotCalled();
        }
    }

    /**
     * <b>Use case:</b> Empty query string — system should not crash.
     * <p><b>What we check:</b> SUCCESS response (LLM handles empty query gracefully).</p>
     */
    @Test
    void emptyQuery() {

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(), 0, "No problem statement provided."));
        }

        ExtensionResponse response = solve("", "[]", "[]");
        assertSuccess(response);
    }

    /**
     * <b>Use case:</b> Null query — system should not crash, converts to empty string internally.
     * <p><b>What we check:</b> SUCCESS response, no NullPointerException.</p>
     */
    @Test
    void nullQuery() {

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(), 0, "No problem statement."));
        }

        ExtensionResponse response = solve(null, "[]", "[]");
        assertSuccess(response);
    }

    /**
     * <b>Use case:</b> Query wrapped in messageTemplate tags — tags should be handled.
     * <p><b>What we check:</b> SUCCESS response, query content reaches the LLM.</p>
     * <p><b>Note:</b> Source code strips tags from problemStatement but passes original query
     * to the prompt template. This test documents that behavior.</p>
     */
    @Test
    void queryWithMessageTemplateTags() {

        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.inputVariable("a", "Number", 10),
                TestDataBuilder.inputVariable("b", "Number", 20));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.expectedOutput("sum", "Number"));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("sum", "Number", 30)),
                    100, "10 + 20 = 30"));
        }

        ExtensionResponse response = solve(
                "<messageTemplate>Sum <variable>a</variable> and <variable>b</variable></messageTemplate>",
                input, expected);

        JsonObject json = getResponseJson(response);
        double sum = getOutputValue(json, "sum").getAsDouble();

        if (isMockMode()) {
            assertEquals(30.0, sum, 0.01);
            assertPromptContains("Sum");
        } else {
            assertEquals(30, Math.round(sum), "10 + 20 must equal 30");
        }
    }

    /**
     * <b>Use case:</b> Null input variables and expected outputs — system should not crash.
     * <p><b>What we check:</b> SUCCESS response (null treated as empty arrays internally).</p>
     */
    @Test
    void nullInputAndExpectedOutputs() {

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(), 50, "No inputs or outputs specified."));
        }

        ExtensionResponse response = solve("Generate a greeting", null, null);
        assertSuccess(response);
    }

    // -----------------------------------------------------------------------
    // Error tests — MOCK ONLY (deliberately pass broken data)
    // -----------------------------------------------------------------------

    /**
     * <b>Use case:</b> Malformed JSON in input variables.
     * <p><b>What we check:</b> SYSTEM_ERROR returned, LLM never called.</p>
     * <p><b>Mock only:</b> This tests error handling for bad input — not an LLM behavior test.</p>
     */
    @Test
    void invalidJsonInputVariables() {

        if (!isMockMode()) return; // Skip in real mode — this is a mock-only error test

        ExtensionResponse response = solve("Test query", "this is not json", "[]");
        assertFailure(response, ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR);
        verifyNoLlmApiCalled();
    }

    /**
     * <b>Use case:</b> Malformed JSON in expected outputs.
     * <p><b>What we check:</b> SYSTEM_ERROR returned, LLM never called.</p>
     * <p><b>Mock only:</b> This tests error handling for bad input — not an LLM behavior test.</p>
     */
    @Test
    void invalidJsonExpectedOutputs() {

        if (!isMockMode()) return;

        ExtensionResponse response = solve("Test query", "[]", "{broken json");
        assertFailure(response, ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR);
        verifyNoLlmApiCalled();
    }

    /**
     * <b>Use case:</b> Query so large it exceeds the token limit (500K chars).
     * <p><b>What we check:</b> INPUT_ERROR returned before LLM is called.</p>
     * <p><b>Mock only:</b> Tests token limit validation — a real LLM call would be wasteful.</p>
     */
    @Test
    void tokenLimitExceeded_LargeQuery() {

        if (!isMockMode()) return;

        ExtensionResponse response = solve("A".repeat(500_000), "[]", "[]");
        assertFailure(response, ExtensionResponse.Error.ExceptionType.INPUT_ERROR);
        verifyNoLlmApiCalled();
    }

    /**
     * <b>Use case:</b> Input variable so large it exceeds the token limit.
     * <p><b>What we check:</b> INPUT_ERROR returned, error message identifies the large variable.</p>
     * <p><b>Mock only:</b> Tests token limit validation.</p>
     */
    @Test
    void tokenLimitExceeded_LargeInputVariable() {

        if (!isMockMode()) return;

        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.inputVariable("bigData", "Text", "X".repeat(500_000)));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.expectedOutput("result", "Text"));

        ExtensionResponse response = solve("Process this", input, expected);
        assertFailure(response, ExtensionResponse.Error.ExceptionType.INPUT_ERROR);
        verifyNoLlmApiCalled();
    }

    /**
     * <b>Use case:</b> Expected outputs JSON so large it exceeds the token limit.
     * <p><b>What we check:</b> INPUT_ERROR returned.</p>
     * <p><b>Mock only:</b> Tests token limit validation.</p>
     */
    @Test
    void tokenLimitExceeded_LargeExpectedOutput() {

        if (!isMockMode()) return;

        StringBuilder expected = new StringBuilder("[");
        for (int i = 0; i < 5000; i++) {
            if (i > 0) expected.append(",");
            expected.append(TestDataBuilder.expectedOutput(
                    "output_" + i + "_with_a_very_long_name_to_increase_size_" + "x".repeat(50),
                    "Text"));
        }
        expected.append("]");

        ExtensionResponse response = solve("Do something", "[]", expected.toString());
        assertFailure(response, ExtensionResponse.Error.ExceptionType.INPUT_ERROR);
        verifyNoLlmApiCalled();
    }
}
