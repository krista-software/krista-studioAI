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

import app.krista.extensions.ai.studio_ai.solveAProblem.suite.base.BaseSolveAProblemTest;
import app.krista.extensions.ai.studio_ai.solveAProblem.suite.base.TestDataBuilder;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Tag;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * <b>Flake Check Tests</b>
 *
 * <p>Runs non-deterministic real-mode tests multiple times to detect LLM flakiness.
 * If any iteration fails, the test is flagged as flaky — investigate whether the
 * assertion is too strict or the LLM is genuinely unreliable for that scenario.</p>
 *
 * <p><b>Run:</b> {@code gradle solveAProblemFlakeCheck}
 * (requires {@code test.llm.mode=real} in test.properties)</p>
 *
 * <p><b>What to look for:</b> 1 run out of 3 failing suggests the LLM is flaky.
 * 3 out of 3 failing means our assertion is broken or the LLM reliably gets it wrong.</p>
 *
 * <p><b>Tagged {@code solve-a-problem-flake}</b> — excluded from the regular suite runs.
 * Also tagged {@code solve-a-problem} so it shows in the full suite run.</p>
 */
@Tag("solve-a-problem")
@Tag("solve-a-problem-flake")
class FlakeCheckTest extends BaseSolveAProblemTest {

    /**
     * Sentiment analysis: run 3 times. All 3 must correctly classify
     * "Amazing!" as Positive and "Terrible" as Negative.
     */
    @RepeatedTest(value = 3, name = "sentiment_flake [run {currentRepetition}/{totalRepetitions}]")
    void flake_sentimentAnalysis() {

        List<Map<String, Object>> reviews = List.of(
                Map.of("text", "Amazing! Best product ever!", "id", "A"),
                Map.of("text", "Terrible quality. Awful experience.", "id", "B"));
        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.listInputVariable("reviews", "MultiField",
                        List.<String[]>of(new String[]{"text", "Text"}, new String[]{"id", "Text"}), reviews));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.listExpectedOutput("classified", "MultiField",
                        List.<String[]>of(new String[]{"id", "Text"}, new String[]{"sentiment", "Text"})));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("classified", "List", List.of(
                            Map.of("id", "A", "sentiment", "Positive"),
                            Map.of("id", "B", "sentiment", "Negative")))), 90, "Classified."));
        }

        JsonObject json = getResponseJson(solve(
                "Classify each review as exactly one of: Positive, Negative, Neutral.",
                input, expected));

        Map<String, String> sentiments = new java.util.HashMap<>();
        for (com.google.gson.JsonElement el : getOutputValue(json, "classified").getAsJsonArray()) {
            JsonObject obj = el.getAsJsonObject();
            sentiments.put(obj.get("id").getAsString(),
                    obj.get("sentiment").getAsString().toLowerCase());
        }

        assertTrue(sentiments.get("A").contains("positive"),
                "Amazing review must be Positive. Got: " + sentiments.get("A"));
        assertTrue(sentiments.get("B").contains("negative"),
                "Terrible review must be Negative. Got: " + sentiments.get("B"));
    }

    /**
     * Simple math: 40 + 40 = 80. Run 3 times. Must be exact every time.
     */
    @RepeatedTest(value = 3, name = "math_flake [run {currentRepetition}/{totalRepetitions}]")
    void flake_simpleMath() {

        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.inputVariable("a", "Number", 40),
                TestDataBuilder.inputVariable("b", "Number", 40));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.expectedOutput("sum", "Number"));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("sum", "Number", 80)), 100, "80"));
        }

        JsonObject json = getResponseJson(solve(
                "What is <variable>a</variable> + <variable>b</variable>?", input, expected));
        assertEquals(80, Math.round(getOutputValue(json, "sum").getAsDouble()),
                "40 + 40 must equal 80 — deterministic math, LLM must be exact every time");
    }

    /**
     * Filter: employees with salary > 50000. Must return exactly 3 correct names every time.
     */
    @RepeatedTest(value = 3, name = "filter_flake [run {currentRepetition}/{totalRepetitions}]")
    void flake_filtering() {

        List<Map<String, Object>> emps = List.of(
                Map.of("name", "Alice", "salary", 60000),
                Map.of("name", "Bob", "salary", 30000),
                Map.of("name", "Carol", "salary", 80000),
                Map.of("name", "Dave", "salary", 45000),
                Map.of("name", "Eve", "salary", 90000));
        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.listInputVariable("employees", "MultiField",
                        List.<String[]>of(new String[]{"name", "Text"}, new String[]{"salary", "Number"}), emps));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.listExpectedOutput("highEarners", "MultiField",
                        List.<String[]>of(new String[]{"name", "Text"}, new String[]{"salary", "Number"})));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("highEarners", "List", List.of(
                            Map.of("name", "Alice", "salary", 60000),
                            Map.of("name", "Carol", "salary", 80000),
                            Map.of("name", "Eve", "salary", 90000)))), 100, "Filtered."));
        }

        JsonObject json = getResponseJson(solve(
                "Return ONLY employees with salary strictly above 50000.", input, expected));

        java.util.Set<String> names = new java.util.HashSet<>();
        for (com.google.gson.JsonElement el : getOutputValue(json, "highEarners").getAsJsonArray()) {
            names.add(el.getAsJsonObject().get("name").getAsString());
        }

        assertEquals(3, names.size(), "Must have exactly 3 high earners every run. Got: " + names);
        assertTrue(names.contains("Alice"), "Alice (60K) must be present");
        assertTrue(names.contains("Carol"), "Carol (80K) must be present");
        assertTrue(names.contains("Eve"), "Eve (90K) must be present");
        assertFalse(names.contains("Bob"), "Bob (30K) must NOT be present");
        assertFalse(names.contains("Dave"), "Dave (45K) must NOT be present");
    }
}
