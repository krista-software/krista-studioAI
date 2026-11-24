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
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * <b>Provider Parity Test</b>
 *
 * <p>Runs 5 key scenarios against BOTH Claude and OpenAI to verify the feature works
 * identically across providers. This catches provider-specific regressions that would
 * slip through tests using only the default provider.</p>
 *
 * <p><b>Why:</b> Each provider has different tokenization (JTokkit for OpenAI vs
 * char-based for Claude), different context limits, and different API contracts.
 * A change that works for Claude might break for OpenAI.</p>
 *
 * <p><b>Mock mode:</b> Each test runs twice (once per provider). Verifies that the
 * LLMService's {@code getPrimaryLLMType()} returns the correct provider and that
 * the service handles each provider's response correctly.</p>
 *
 * <p><b>Real mode:</b> Each test makes 2 real API calls (one to Claude, one to OpenAI).
 * Verifies both providers actually return correct answers.</p>
 */
@Tag("solve-a-problem")
class LlmProviderParityTest extends BaseSolveAProblemTest {

    /**
     * Simple arithmetic: 40 + 40 = 80.
     * Deterministic — both providers must return exactly 80.
     */
    @ParameterizedTest(name = "math_addition [provider={0}]")
    @ValueSource(strings = {"Claude", "OpenAI"})
    void parity_mathAddition(String provider) {

        reinitializeWithProvider(provider);

        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.inputVariable("a", "Number", 40),
                TestDataBuilder.inputVariable("b", "Number", 40));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.expectedOutput("sum", "Number"));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("sum", "Number", 80)),
                    100, "40+40=80 [" + provider + "]"));
        }

        JsonObject json = getResponseJson(solve(
                "What is <variable>a</variable> + <variable>b</variable>?", input, expected));

        assertEquals(80, Math.round(getOutputValue(json, "sum").getAsDouble()),
                "[" + provider + "] 40 + 40 must equal 80");
    }

    /**
     * Compound interest: principal=1000, rate=5%, years=3. Formula-driven math.
     * Both providers must produce ~1157.63.
     */
    @ParameterizedTest(name = "compound_interest [provider={0}]")
    @ValueSource(strings = {"Claude", "OpenAI"})
    void parity_compoundInterest(String provider) {

        reinitializeWithProvider(provider);

        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.inputVariable("p", "Number", 1000),
                TestDataBuilder.inputVariable("r", "Number", 5),
                TestDataBuilder.inputVariable("y", "Number", 3));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.expectedOutput("totalAmount", "Number"));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("totalAmount", "Number", 1157.63)),
                    95, "Computed [" + provider + "]"));
        }

        JsonObject json = getResponseJson(solve(
                "Compound interest: P=<variable>p</variable>, r=<variable>r</variable>%, n=<variable>y</variable>. Formula: A=P(1+r/100)^n",
                input, expected));

        double total = getOutputValue(json, "totalAmount").getAsDouble();
        assertTrue(total >= 1157 && total <= 1159,
                "[" + provider + "] totalAmount must be ~1157.63, got: " + total);
    }

    /**
     * List merge with dedup. Both providers must produce 5 unique numbers.
     */
    @ParameterizedTest(name = "list_merge [provider={0}]")
    @ValueSource(strings = {"Claude", "OpenAI"})
    void parity_listMerge(String provider) {

        reinitializeWithProvider(provider);

        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.listInputVariable("list1", "Number", null, List.of(1, 2, 3)),
                TestDataBuilder.listInputVariable("list2", "Number", null, List.of(3, 4, 5)));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.listExpectedOutput("merged", "Number", null));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("merged", "List", List.of(1, 2, 3, 4, 5))),
                    100, "Merged [" + provider + "]"));
        }

        JsonObject json = getResponseJson(solve(
                "Merge the two lists, remove duplicates", input, expected));

        JsonArray merged = getOutputValue(json, "merged").getAsJsonArray();
        assertEquals(5, merged.size(),
                "[" + provider + "] merged list must have 5 unique items");

        Set<Integer> nums = new HashSet<>();
        for (JsonElement el : merged) nums.add(el.getAsInt());
        assertTrue(nums.containsAll(Set.of(1, 2, 3, 4, 5)),
                "[" + provider + "] must contain {1,2,3,4,5}. Got: " + nums);
    }

    /**
     * Date epoch roundtrip: input=01-01-1990 as epoch, query "30 days after",
     * output should be an epoch (number), not a date string.
     */
    @ParameterizedTest(name = "date_roundtrip [provider={0}]")
    @ValueSource(strings = {"Claude", "OpenAI"})
    void parity_dateRoundtrip(String provider) {

        reinitializeWithProvider(provider);

        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.inputVariable("startDate", "Date", 631152000000L));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.expectedOutput("futureDate", "Date"));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("futureDate", "Date", "31-01-1990 00:00:00")),
                    100, "30 days [" + provider + "]"));
        }

        JsonObject json = getResponseJson(solve(
                "What date is exactly 30 days after <variable>startDate</variable>?", input, expected));
        JsonElement value = getOutputValue(json, "futureDate");

        // Both modes: output must be a number (epoch), NOT a string
        assertTrue(value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber(),
                "[" + provider + "] futureDate must be converted to epoch number. Got: " + value);

        long future = value.getAsLong();
        long startEpoch = 631152000000L;
        long daysDiff = (future - startEpoch) / 86400000L;
        assertTrue(daysDiff >= 28 && daysDiff <= 32,
                "[" + provider + "] futureDate must be ~30 days after start. Got " + daysDiff + " days.");
    }

    /**
     * Sentiment analysis: obvious cases. Both providers must classify correctly.
     * "Amazing!" → Positive, "Terrible" → Negative.
     */
    @ParameterizedTest(name = "sentiment [provider={0}]")
    @ValueSource(strings = {"Claude", "OpenAI"})
    void parity_sentimentAnalysis(String provider) {

        reinitializeWithProvider(provider);

        List<Map<String, Object>> reviews = List.of(
                Map.of("text", "Amazing! Absolute best product I've ever used!", "id", "A"),
                Map.of("text", "Terrible quality. Broke within 2 days. Awful.", "id", "B"));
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
                            Map.of("id", "B", "sentiment", "Negative")))),
                    90, "Classified [" + provider + "]"));
        }

        JsonObject json = getResponseJson(solve(
                "Classify sentiment of each review. Must be exactly one of: Positive, Negative, Neutral.",
                input, expected));

        JsonArray classified = getOutputValue(json, "classified").getAsJsonArray();
        assertEquals(2, classified.size(), "[" + provider + "] must classify both reviews");

        // Find each review's sentiment and verify
        String sentimentA = null, sentimentB = null;
        for (JsonElement el : classified) {
            JsonObject obj = el.getAsJsonObject();
            String id = obj.get("id").getAsString();
            String sentiment = obj.get("sentiment").getAsString();
            if ("A".equals(id)) sentimentA = sentiment;
            else if ("B".equals(id)) sentimentB = sentiment;
        }

        assertNotNull(sentimentA, "[" + provider + "] review A must have sentiment");
        assertNotNull(sentimentB, "[" + provider + "] review B must have sentiment");
        assertTrue(sentimentA.toLowerCase().contains("positive"),
                "[" + provider + "] 'Amazing! Best ever' must be Positive. Got: " + sentimentA);
        assertTrue(sentimentB.toLowerCase().contains("negative"),
                "[" + provider + "] 'Terrible, broke' must be Negative. Got: " + sentimentB);
    }
}
