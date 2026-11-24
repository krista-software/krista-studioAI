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

package app.krista.extensions.ai.studio_ai.solveAProblem.suite;

import app.krista.extension.executor.ExtensionResponse;
import app.krista.extensions.ai.studio_ai.solveAProblem.suite.base.BaseSolveAProblemTest;
import app.krista.extensions.ai.studio_ai.solveAProblem.suite.base.TestDataBuilder;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * <b>Performance Baseline Tests</b>
 *
 * <p>Pins current performance characteristics. If a code change makes the feature
 * 2x+ slower, these tests fail.</p>
 *
 * <p><b>Baselines are set generously</b> — the goal is catching major regressions,
 * not fine-grained micro-optimization.</p>
 *
 * <p><b>Note:</b> Real-mode timing varies with LLM load; baselines are liberal.</p>
 */
@Tag("solve-a-problem")
class PerformanceBaselineTest extends BaseSolveAProblemTest {

    private static final long MOCK_SIMPLE_QUERY_MAX_MS = 1000;    // should be ~50-200ms
    private static final long MOCK_LARGE_INPUT_MAX_MS  = 3000;    // should be ~200-500ms
    private static final long REAL_SIMPLE_QUERY_MAX_MS = 15000;   // LLM can be slow but not 15s for 2+2

    /** Mock mode baseline: simple query must complete in under 1 second. */
    @Test
    void performance_mockMode_simpleQueryUnderOneSecond() {

        if (!isMockMode()) return;

        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.inputVariable("a", "Number", 2),
                TestDataBuilder.inputVariable("b", "Number", 2));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.expectedOutput("sum", "Number"));

        mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                List.of(TestDataBuilder.directOutput("sum", "Number", 4)), 100, "2+2=4"));

        long start = System.currentTimeMillis();
        ExtensionResponse response = solve(
                "What is <variable>a</variable> + <variable>b</variable>?", input, expected);
        long duration = System.currentTimeMillis() - start;

        assertSuccess(response);
        assertTrue(duration < MOCK_SIMPLE_QUERY_MAX_MS,
                "Simple mock query must complete in < " + MOCK_SIMPLE_QUERY_MAX_MS + "ms. Took: " + duration + "ms");
    }

    /** Mock mode baseline: 40K char input must complete in under 3 seconds. */
    @Test
    void performance_mockMode_largeInputUnderThreeSeconds() {

        if (!isMockMode()) return;

        // ~40K chars — exercises token counting, prompt building, parsing, etc.
        String longText = "This is a test sentence. ".repeat(1600);
        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.inputVariable("text", "Text", longText));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.expectedOutput("firstWord", "Text"));

        mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                List.of(TestDataBuilder.directOutput("firstWord", "Text", "This")), 90, "First word."));

        long start = System.currentTimeMillis();
        ExtensionResponse response = solve(
                "What is the first word of <variable>text</variable>?", input, expected);
        long duration = System.currentTimeMillis() - start;

        assertSuccess(response);
        assertTrue(duration < MOCK_LARGE_INPUT_MAX_MS,
                "Large input mock query must complete in < " + MOCK_LARGE_INPUT_MAX_MS + "ms. Took: " + duration + "ms");
    }

    /** Real mode baseline: simple query must complete in under 15 seconds. */
    @Test
    void performance_realMode_simpleQueryUnderFifteenSeconds() {

        if (isMockMode()) return;

        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.inputVariable("a", "Number", 2),
                TestDataBuilder.inputVariable("b", "Number", 2));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.expectedOutput("sum", "Number"));

        long start = System.currentTimeMillis();
        ExtensionResponse response = solve(
                "What is <variable>a</variable> + <variable>b</variable>?", input, expected);
        long duration = System.currentTimeMillis() - start;

        assertSuccess(response);
        assertTrue(duration < REAL_SIMPLE_QUERY_MAX_MS,
                "Real LLM simple query must complete in < " + REAL_SIMPLE_QUERY_MAX_MS + "ms. Took: " + duration + "ms. " +
                        "If this consistently fails, LLM is slow or we have a regression.");
    }
}
