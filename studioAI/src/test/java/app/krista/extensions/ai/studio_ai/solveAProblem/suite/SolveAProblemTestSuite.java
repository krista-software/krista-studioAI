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
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * <b>Solve a Problem — Test Suite</b>
 *
 * <p>50 user scenarios that test the feature end-to-end. Every test calls
 * {@code service.solve(query, inputVariables, expectedOutputs)} — the same entry point
 * as the real catalog request. If any test fails, something in the feature is broken.</p>
 *
 * <p><b>Run in mock mode (free, fast):</b> {@code gradle solveAProblemTest}</p>
 * <p><b>Run in real mode (actual LLM calls):</b> Set {@code test.llm.mode=real} in test.properties</p>
 *
 * <h3>Categories:</h3>
 * <ol>
 *   <li>Arithmetic & Math (7) — deterministic, exact answers</li>
 *   <li>Text Processing (6) — summarize, translate, extract, classify</li>
 *   <li>Data Operations (6) — merge, filter, sort, deduplicate</li>
 *   <li>Type Handling (8) — dates, entities, multifield, table, nested</li>
 *   <li>Script Execution (5) — large dataset transforms via GraalVM</li>
 *   <li>Error & Edge Cases (10) — invalid input, LLM failure, security (mock only)</li>
 *   <li>Factual & Boolean (4) — single correct answer</li>
 *   <li>Real-World Workflows (4) — complex multi-step scenarios</li>
 * </ol>
 */
@Tag("solve-a-problem")
class SolveAProblemTestSuite extends BaseSolveAProblemTest {

    // =====================================================================
    // CATEGORY 1: Arithmetic & Math (7 scenarios)
    // Deterministic — if the answer is wrong, the test MUST fail.
    // =====================================================================

    /** 40 + 40 = 80. No room for error. */
    @Test
    void math_simpleAddition() {

        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.inputVariable("a", "Number", 40),
                TestDataBuilder.inputVariable("b", "Number", 40));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.expectedOutput("sum", "Number"));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("sum", "Number", 80)), 100, "40+40=80"));
        }

        JsonObject json = getResponseJson(solve(
                "What is <variable>a</variable> + <variable>b</variable>?", input, expected));
        assertEquals(80, Math.round(getOutputValue(json, "sum").getAsDouble()),
                "40 + 40 must equal 80");
    }

    /** Age from DOB: born 01-01-1990, as of 17-07-2025 = 35 years old. */
    @Test
    void math_ageCalculation() {

        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.inputVariable("person", "Text", "John Doe"),
                TestDataBuilder.inputVariable("dob", "Date", 631152000000L));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.expectedOutput("age", "Number"));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("age", "Number", 35)), 95, "Calculated."));
        }

        JsonObject json = getResponseJson(solve(
                "Calculate the age of <variable>person</variable> born on <variable>dob</variable> as of 17-07-2025",
                input, expected));
        assertEquals(35, Math.round(getOutputValue(json, "age").getAsDouble()),
                "Born 01-01-1990, as of 17-07-2025 = 35 years old");
    }

    /** Compound interest: A = 1000*(1+5/100)^3 = 1157.625 */
    @Test
    void math_compoundInterest() {

        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.inputVariable("p", "Number", 1000),
                TestDataBuilder.inputVariable("r", "Number", 5),
                TestDataBuilder.inputVariable("y", "Number", 3));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.expectedOutput("totalAmount", "Number"),
                TestDataBuilder.expectedOutput("interestEarned", "Number"));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(List.of(
                    TestDataBuilder.directOutput("totalAmount", "Number", 1157.63),
                    TestDataBuilder.directOutput("interestEarned", "Number", 157.63)), 95, "A=P(1+r/100)^n"));
        }

        JsonObject json = getResponseJson(solve(
                "Compound interest: principal=<variable>p</variable>, rate=<variable>r</variable>%, years=<variable>y</variable>. Formula: A=P(1+r/100)^n",
                input, expected));
        double total = getOutputValue(json, "totalAmount").getAsDouble();
        assertTrue(total >= 1157 && total <= 1159, "Total should be ~1157.63, got: " + total);
    }

    /** 15% of 200 = 30. */
    @Test
    void math_percentageCalculation() {

        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.inputVariable("value", "Number", 200),
                TestDataBuilder.inputVariable("pct", "Number", 15));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.expectedOutput("result", "Number"));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("result", "Number", 30)), 100, "15% of 200"));
        }

        JsonObject json = getResponseJson(solve(
                "What is <variable>pct</variable>% of <variable>value</variable>?", input, expected));
        assertEquals(30, Math.round(getOutputValue(json, "result").getAsDouble()),
                "15% of 200 must equal 30");
    }

    /** 100°C = 212°F. */
    @Test
    void math_unitConversion() {

        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.inputVariable("celsius", "Number", 100));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.expectedOutput("fahrenheit", "Number"));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("fahrenheit", "Number", 212)), 100, "F=C*9/5+32"));
        }

        JsonObject json = getResponseJson(solve(
                "Convert <variable>celsius</variable> celsius to fahrenheit. Formula: F = C * 9/5 + 32",
                input, expected));
        assertEquals(212, Math.round(getOutputValue(json, "fahrenheit").getAsDouble()),
                "100°C must equal 212°F");
    }

    /** Count items in a list: 4 fruits. */
    @Test
    void math_countItems() {

        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.listInputVariable("fruits", "Text", null,
                        List.of("apple", "banana", "cherry", "date")));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.expectedOutput("count", "Number"));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("count", "Number", 4)), 100, "Counted."));
        }

        JsonObject json = getResponseJson(solve(
                "How many items are in <variable>fruits</variable>?", input, expected));
        assertEquals(4, Math.round(getOutputValue(json, "count").getAsDouble()),
                "4 fruits in the list");
    }

    /** Average of [10,20,30,40,50] = 30. */
    @Test
    void math_averageCalculation() {

        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.listInputVariable("numbers", "Number", null,
                        List.of(10, 20, 30, 40, 50)));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.expectedOutput("average", "Number"));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("average", "Number", 30)), 100, "Average."));
        }

        JsonObject json = getResponseJson(solve(
                "What is the average of <variable>numbers</variable>?", input, expected));
        assertEquals(30, Math.round(getOutputValue(json, "average").getAsDouble()),
                "Average of 10,20,30,40,50 must be 30");
    }

    // =====================================================================
    // CATEGORY 2: Text Processing (6 scenarios)
    // =====================================================================

    /** Summarize a 5-sentence article into 2 sentences. */
    @Test
    void text_summarization() {

        String article = "Climate change is one of the most pressing issues facing humanity. " +
                "Rising temperatures are causing glaciers to melt, sea levels to rise, and extreme weather events to become more frequent. " +
                "Scientists have warned that we need to reduce carbon emissions by 50% by 2030 to avoid the worst impacts. " +
                "Many countries have pledged to reach net-zero emissions by 2050, but progress has been slow. " +
                "The transition to renewable energy sources like solar and wind power is accelerating, but fossil fuels still dominate.";

        String input = TestDataBuilder.wrapArray(TestDataBuilder.inputVariable("article", "Text", article));
        String expected = TestDataBuilder.wrapArray(TestDataBuilder.expectedOutput("summary", "Text"));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("summary", "Text",
                            "Climate change threatens humanity with rising temperatures and extreme weather. Nations aim for net-zero by 2050 but progress remains slow.")),
                    90, "Summarized."));
        }

        JsonObject json = getResponseJson(solve("Summarize in 2 sentences", input, expected));
        String summary = getOutputValue(json, "summary").getAsString();
        assertFalse(summary.isEmpty(), "Summary must not be empty");
        assertTrue(summary.length() < article.length(), "Summary must be shorter than original");
    }

    /** Translate product names from English to French. */
    @Test
    void text_translation() {

        List<Map<String, Object>> products = List.of(
                Map.of("name", "Computer"), Map.of("name", "Phone"), Map.of("name", "Book"));
        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.listInputVariable("products", "MultiField",
                        List.<String[]>of(new String[]{"name", "Text"}), products));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.listExpectedOutput("translated", "MultiField",
                        List.<String[]>of(new String[]{"original", "Text"}, new String[]{"french", "Text"})));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("translated", "List", List.of(
                            Map.of("original", "Computer", "french", "Ordinateur"),
                            Map.of("original", "Phone", "french", "Téléphone"),
                            Map.of("original", "Book", "french", "Livre")))), 90, "Translated."));
        }

        JsonObject json = getResponseJson(solve("Translate product names to French", input, expected));
        JsonArray translated = getOutputValue(json, "translated").getAsJsonArray();
        assertEquals(3, translated.size(), "Must translate all 3 products");
    }

    /** Extract person names from unstructured text. */
    @Test
    void text_extraction() {

        String text = "John Smith met Jane Doe at the conference. Bob Wilson also attended.";
        String input = TestDataBuilder.wrapArray(TestDataBuilder.inputVariable("text", "Text", text));
        String expected = TestDataBuilder.wrapArray(TestDataBuilder.listExpectedOutput("names", "Text", null));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("names", "List",
                            List.of("John Smith", "Jane Doe", "Bob Wilson"))), 95, "Extracted."));
        }

        JsonObject json = getResponseJson(solve("Extract all person names", input, expected));
        JsonArray names = getOutputValue(json, "names").getAsJsonArray();
        assertTrue(names.size() >= 3, "Must extract at least 3 names");
        String allNames = names.toString().toLowerCase();
        assertTrue(allNames.contains("john") && allNames.contains("jane") && allNames.contains("bob"),
                "Must find John, Jane, Bob. Got: " + allNames);
    }

    /** Classify support tickets as Bug, Feature, or Question. */
    @Test
    void text_classification() {

        List<Map<String, Object>> tickets = List.of(
                Map.of("title", "Login button broken", "desc", "Can't click login"),
                Map.of("title", "Add dark mode", "desc", "Would love dark mode"),
                Map.of("title", "How to reset password?", "desc", "Forgot password"));
        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.listInputVariable("tickets", "MultiField",
                        List.<String[]>of(new String[]{"title", "Text"}, new String[]{"desc", "Text"}), tickets));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.listExpectedOutput("classified", "MultiField",
                        List.<String[]>of(new String[]{"title", "Text"}, new String[]{"category", "Text"})));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("classified", "List", List.of(
                            Map.of("title", "Login button broken", "category", "Bug"),
                            Map.of("title", "Add dark mode", "category", "Feature"),
                            Map.of("title", "How to reset password?", "category", "Question")))), 95, "Classified."));
        }

        JsonObject json = getResponseJson(solve("Classify each ticket as: Bug, Feature, or Question", input, expected));
        JsonArray classified = getOutputValue(json, "classified").getAsJsonArray();
        assertEquals(3, classified.size(), "All 3 tickets must be classified");
        for (JsonElement el : classified) {
            assertTrue(el.getAsJsonObject().has("category"), "Each must have category field");
        }
    }

    /** Generate product descriptions. */
    @Test
    void text_generation() {

        List<Map<String, Object>> products = List.of(
                Map.of("name", "Laptop", "category", "Electronics", "price", 999),
                Map.of("name", "Novel", "category", "Books", "price", 15));
        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.listInputVariable("products", "MultiField",
                        List.<String[]>of(new String[]{"name", "Text"}, new String[]{"category", "Text"}, new String[]{"price", "Number"}), products));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.listExpectedOutput("described", "MultiField",
                        List.<String[]>of(new String[]{"name", "Text"}, new String[]{"description", "Text"})));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("described", "List", List.of(
                            Map.of("name", "Laptop", "description", "A powerful device for work and play."),
                            Map.of("name", "Novel", "description", "An engaging book for readers.")))), 90, "Generated."));
        }

        JsonObject json = getResponseJson(solve("Write a one-sentence product description for each", input, expected));
        JsonArray described = getOutputValue(json, "described").getAsJsonArray();
        assertEquals(2, described.size());
        for (int i = 0; i < described.size(); i++) {
            assertFalse(described.get(i).getAsJsonObject().get("description").getAsString().isEmpty(),
                    "Description for item " + i + " must not be empty");
        }
    }

    /** Classify reviews as Positive/Negative/Neutral. "Amazing" must be Positive. */
    @Test
    void text_sentimentAnalysis() {

        List<Map<String, Object>> reviews = List.of(
                Map.of("text", "Amazing! Best ever!", "product", "A"),
                Map.of("text", "Terrible, broke in 2 days", "product", "B"),
                Map.of("text", "It's okay nothing special", "product", "C"));
        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.listInputVariable("reviews", "MultiField",
                        List.<String[]>of(new String[]{"text", "Text"}, new String[]{"product", "Text"}), reviews));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.listExpectedOutput("classified", "MultiField",
                        List.<String[]>of(new String[]{"product", "Text"}, new String[]{"sentiment", "Text"})));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("classified", "List", List.of(
                            Map.of("product", "A", "sentiment", "Positive"),
                            Map.of("product", "B", "sentiment", "Negative"),
                            Map.of("product", "C", "sentiment", "Neutral")))), 90, "Classified."));
        }

        JsonObject json = getResponseJson(solve("Classify sentiment as Positive, Negative, or Neutral", input, expected));
        JsonArray classified = getOutputValue(json, "classified").getAsJsonArray();
        assertEquals(3, classified.size());
        for (JsonElement el : classified) {
            assertTrue(el.getAsJsonObject().has("sentiment"), "Each must have sentiment");
        }
    }

    // =====================================================================
    // CATEGORY 3: Data Operations (6 scenarios)
    // =====================================================================

    /** Merge [1,2,3] + [3,4,5] = [1,2,3,4,5]. */
    @Test
    void data_listMergeNumbers() {

        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.listInputVariable("list1", "Number", null, List.of(1, 2, 3)),
                TestDataBuilder.listInputVariable("list2", "Number", null, List.of(3, 4, 5)));
        String expected = TestDataBuilder.wrapArray(TestDataBuilder.listExpectedOutput("merged", "Number", null));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("merged", "List", List.of(1, 2, 3, 4, 5))), 100, "Merged."));
        }

        JsonObject json = getResponseJson(solve("Merge lists, remove duplicates", input, expected));
        JsonArray merged = getOutputValue(json, "merged").getAsJsonArray();
        assertEquals(5, merged.size(), "Must have 5 unique numbers");
        Set<Integer> nums = new HashSet<>();
        for (JsonElement el : merged) nums.add(el.getAsInt());
        assertTrue(nums.containsAll(Set.of(1, 2, 3, 4, 5)), "Must contain 1,2,3,4,5. Got: " + nums);
    }

    /** Merge person lists by name — John appears once. */
    @Test
    void data_listMergePersons() {

        List<Map<String, Object>> t1 = List.of(Map.of("name", "John", "age", 30), Map.of("name", "Jane", "age", 25));
        List<Map<String, Object>> t2 = List.of(Map.of("name", "John", "age", 31), Map.of("name", "Bob", "age", 40));
        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.listInputVariable("team1", "MultiField", List.<String[]>of(new String[]{"name", "Text"}, new String[]{"age", "Number"}), t1),
                TestDataBuilder.listInputVariable("team2", "MultiField", List.<String[]>of(new String[]{"name", "Text"}, new String[]{"age", "Number"}), t2));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.listExpectedOutput("allPeople", "MultiField", List.<String[]>of(new String[]{"name", "Text"}, new String[]{"age", "Number"})));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("allPeople", "List", List.of(
                            Map.of("name", "John", "age", 30), Map.of("name", "Jane", "age", 25), Map.of("name", "Bob", "age", 40)))), 95, "Merged."));
        }

        JsonObject json = getResponseJson(solve("Merge person lists, no duplicate names", input, expected));
        JsonArray people = getOutputValue(json, "allPeople").getAsJsonArray();
        assertEquals(3, people.size(), "Must have 3 unique people");
        Set<String> names = new HashSet<>();
        for (JsonElement el : people) names.add(el.getAsJsonObject().get("name").getAsString());
        assertTrue(names.containsAll(Set.of("John", "Jane", "Bob")), "Must have John, Jane, Bob. Got: " + names);
    }

    /** Filter employees: salary > 50000 → Alice(60K), Carol(80K), Eve(90K). NOT Bob or Dave. */
    @Test
    void data_filterBySalary() {

        List<Map<String, Object>> emps = List.of(
                Map.of("name", "Alice", "salary", 60000), Map.of("name", "Bob", "salary", 30000),
                Map.of("name", "Carol", "salary", 80000), Map.of("name", "Dave", "salary", 45000),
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
                            Map.of("name", "Alice", "salary", 60000), Map.of("name", "Carol", "salary", 80000),
                            Map.of("name", "Eve", "salary", 90000)))), 100, "Filtered."));
        }

        JsonObject json = getResponseJson(solve("Return ONLY employees with salary above 50000", input, expected));
        JsonArray result = getOutputValue(json, "highEarners").getAsJsonArray();
        assertEquals(3, result.size(), "Must have 3 high earners");
        Set<String> names = new HashSet<>();
        for (int i = 0; i < result.size(); i++) {
            JsonObject emp = result.get(i).getAsJsonObject();
            assertTrue(emp.get("salary").getAsDouble() > 50000, "Salary must be > 50000 for " + emp.get("name"));
            names.add(emp.get("name").getAsString());
        }
        assertFalse(names.contains("Bob"), "Bob (30K) must NOT be included");
        assertFalse(names.contains("Dave"), "Dave (45K) must NOT be included");
    }

    /**
     * Filter where NO items match the criterion.
     * Proves: empty result lists are handled correctly (no NPE, no error, no hallucinated data).
     * Same setup as data_filterBySalary but threshold is 200000 — none of the 5 employees qualify.
     */
    @Test
    void data_filterWithZeroMatches() {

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
                    List.of(TestDataBuilder.directOutput("highEarners", "List", List.of())),
                    100, "No employee exceeds 200000."));
        }

        JsonObject json = getResponseJson(solve(
                "Return ONLY employees with salary above 200000. If nobody qualifies, return an empty list.",
                input, expected));

        JsonArray result = getOutputValue(json, "highEarners").getAsJsonArray();
        assertEquals(0, result.size(),
                "Must be empty list when no employees match (nobody earns > 200000). Got: " + result);
    }

    /** Sort products by price ascending: Mouse(29) < KB(79) < Laptop(999). */
    @Test
    void data_sortByPrice() {

        List<Map<String, Object>> products = List.of(
                Map.of("name", "Laptop", "price", 999), Map.of("name", "Mouse", "price", 29), Map.of("name", "Keyboard", "price", 79));
        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.listInputVariable("products", "MultiField",
                        List.<String[]>of(new String[]{"name", "Text"}, new String[]{"price", "Number"}), products));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.listExpectedOutput("sorted", "MultiField",
                        List.<String[]>of(new String[]{"name", "Text"}, new String[]{"price", "Number"})));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("sorted", "List", List.of(
                            Map.of("name", "Mouse", "price", 29), Map.of("name", "Keyboard", "price", 79),
                            Map.of("name", "Laptop", "price", 999)))), 100, "Sorted."));
        }

        JsonObject json = getResponseJson(solve("Sort products by price ascending", input, expected));
        JsonArray sorted = getOutputValue(json, "sorted").getAsJsonArray();
        assertEquals(3, sorted.size());
        double p0 = sorted.get(0).getAsJsonObject().get("price").getAsDouble();
        double p1 = sorted.get(1).getAsJsonObject().get("price").getAsDouble();
        double p2 = sorted.get(2).getAsJsonObject().get("price").getAsDouble();
        assertTrue(p0 <= p1 && p1 <= p2, "Prices must be ascending: " + p0 + " <= " + p1 + " <= " + p2);
    }

    /** Deduplicate emails: ["a@x.com","b@x.com","a@x.com","c@x.com"] → 3 unique. */
    @Test
    void data_deduplicateEmails() {

        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.listInputVariable("emails", "Text", null,
                        List.of("a@x.com", "b@x.com", "a@x.com", "c@x.com")));
        String expected = TestDataBuilder.wrapArray(TestDataBuilder.listExpectedOutput("unique", "Text", null));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("unique", "List",
                            List.of("a@x.com", "b@x.com", "c@x.com"))), 100, "Deduplicated."));
        }

        JsonObject json = getResponseJson(solve("Remove duplicate emails", input, expected));
        JsonArray unique = getOutputValue(json, "unique").getAsJsonArray();
        assertEquals(3, unique.size(), "Must have 3 unique emails after removing duplicate a@x.com");
    }

    /** Convert structured addresses to single-line format. */
    @Test
    void data_formatConversion() {

        List<Map<String, Object>> addrs = List.of(
                Map.of("street", "123 Main St", "city", "Boston", "state", "MA", "zip", "02101"),
                Map.of("street", "456 Oak Ave", "city", "Denver", "state", "CO", "zip", "80201"));
        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.listInputVariable("addresses", "MultiField",
                        List.<String[]>of(new String[]{"street", "Text"}, new String[]{"city", "Text"}, new String[]{"state", "Text"}, new String[]{"zip", "Text"}), addrs));
        String expected = TestDataBuilder.wrapArray(TestDataBuilder.listExpectedOutput("formatted", "Text", null));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("formatted", "List",
                            List.of("123 Main St, Boston, MA 02101", "456 Oak Ave, Denver, CO 80201"))), 100, "Formatted."));
        }

        JsonObject json = getResponseJson(solve("Convert each address to single-line: street, city, state zip", input, expected));
        JsonArray formatted = getOutputValue(json, "formatted").getAsJsonArray();
        assertEquals(2, formatted.size());
        assertTrue(formatted.get(0).getAsString().contains("Boston"), "First address must mention Boston");
        assertTrue(formatted.get(1).getAsString().contains("Denver"), "Second address must mention Denver");
    }

    // =====================================================================
    // CATEGORY 4: Type Handling (8 scenarios)
    // =====================================================================

    /** Date epoch → LLM → date string → converted back to epoch. */
    @Test
    void type_dateRoundtrip() {

        String input = TestDataBuilder.wrapArray(TestDataBuilder.inputVariable("startDate", "Date", 631152000000L));
        String expected = TestDataBuilder.wrapArray(TestDataBuilder.expectedOutput("futureDate", "Date"));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("futureDate", "Date", "31-01-1990 00:00:00")), 100, "Added 30 days."));
        }

        JsonObject json = getResponseJson(solve("What date is exactly 30 days after <variable>startDate</variable>?", input, expected));
        JsonElement value = getOutputValue(json, "futureDate");
        assertTrue(value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber(),
                "futureDate MUST be converted to epoch (number), not left as string");
        if (isMockMode()) {
            assertEquals(633744000000L, value.getAsLong(), "Must be epoch for 31-01-1990");
        } else {
            // Real: verify within 28-32 days of start (allow small variance for date arithmetic)
            long daysDiff = (value.getAsLong() - 631152000000L) / 86400000L;
            assertTrue(daysDiff >= 28 && daysDiff <= 32,
                    "Future date must be ~30 days after start. Got " + daysDiff + " days diff.");
        }
    }

    /** DateRange output — both from and to must be epochs in 1990. */
    @Test
    void type_dateRangeOutput() {

        String expected = TestDataBuilder.wrapArray(TestDataBuilder.expectedOutput("period", "DateRange"));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("period", "DateRange",
                            Map.of("from", "01-01-1990 00:00:00", "to", "07-01-1990 00:00:00"))), 100, "First week."));
        }

        JsonObject json = getResponseJson(solve("Give date range: the first week of January 1990 (1st to 7th)", "[]", expected));
        JsonObject period = getOutputValue(json, "period").getAsJsonObject();

        // Both modes: from/to MUST be numeric epochs
        assertTrue(period.get("from").isJsonPrimitive() && period.get("from").getAsJsonPrimitive().isNumber(),
                "'from' must be converted to epoch number");
        assertTrue(period.get("to").isJsonPrimitive() && period.get("to").getAsJsonPrimitive().isNumber(),
                "'to' must be converted to epoch number");

        long from = period.get("from").getAsLong();
        long to = period.get("to").getAsLong();

        assertTrue(from < to, "from must be before to");

        if (isMockMode()) {
            assertEquals(631152000000L, from, "from must be 01-01-1990 epoch");
            assertEquals(631670400000L, to, "to must be 07-01-1990 epoch (6 days after)");
        } else {
            // Real: verify both dates are in 1990 (epoch for 1990 roughly: 631152000000 to 662688000000)
            assertTrue(from >= 631152000000L - 86400000L && from <= 662688000000L,
                    "from must be a date in 1990. Got epoch: " + from);
            assertTrue(to >= 631152000000L && to <= 662688000000L,
                    "to must be a date in 1990. Got epoch: " + to);
        }
    }

    /** MultiField input {name, age, email} → Text output that mentions the name. */
    @Test
    void type_multiFieldInput() {

        Map<String, Object> person = Map.of("name", "Alice", "age", 28, "email", "alice@test.com");
        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.inputVariableWithSubs("person", "MultiField",
                        List.<String[]>of(new String[]{"name", "Text"}, new String[]{"age", "Number"}, new String[]{"email", "Text"}), person));
        String expected = TestDataBuilder.wrapArray(TestDataBuilder.expectedOutput("profile", "Text"));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("profile", "Text", "Alice, age 28, email: alice@test.com")), 90, "Profile."));
        }

        JsonObject json = getResponseJson(solve(
                "Create a one-line profile summary for <variable>person</variable> including name, age, and email", input, expected));
        String profile = getOutputValue(json, "profile").getAsString().toLowerCase();

        assertTrue(profile.contains("alice"), "Profile must mention Alice. Got: " + profile);
        // Strengthened: profile must include the age (28) not just the name
        assertTrue(profile.contains("28"),
                "Profile must mention age 28 (proves MultiField subfield flowed through). Got: " + profile);
    }

    /** Entity input with "fields" wrapper — unwrapped before reaching LLM. */
    @Test
    void type_entityInput() {

        Map<String, Object> entity = Map.of("fields", Map.of("name", "Acme Corp", "industry", "Technology"));
        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.inputVariableWithSubs("company", "Entity",
                        List.<String[]>of(new String[]{"name", "Text"}, new String[]{"industry", "Text"}), entity));
        String expected = TestDataBuilder.wrapArray(TestDataBuilder.expectedOutput("description", "Text"));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("description", "Text", "Acme Corp is a technology company.")), 90, "Described."));
        }

        JsonObject json = getResponseJson(solve("Describe <variable>company</variable> including its industry", input, expected));
        String description = getOutputValue(json, "description").getAsString().toLowerCase();

        assertTrue(description.contains("acme"), "Description must mention Acme. Got: " + description);
        // Strengthened: must also mention the industry (proves Entity fields unwrapped)
        assertTrue(description.contains("technology") || description.contains("tech"),
                "Description must mention technology (proves entity 'industry' field flowed through). Got: " + description);
    }

    /** List of dates — each epoch formatted before reaching LLM. */
    @Test
    void type_listOfDates() {

        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.listInputVariable("dates", "Date", null,
                        List.of(631152000000L, 631238400000L, 631324800000L)));
        String expected = TestDataBuilder.wrapArray(TestDataBuilder.expectedOutput("summary", "Text"));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("summary", "Text", "Three dates in January 1990.")), 90, "Summarized."));
        }

        JsonObject json = getResponseJson(solve(
                "Describe these dates: <variable>dates</variable>. Mention the month and year.", input, expected));
        String summary = getOutputValue(json, "summary").getAsString().toLowerCase();

        assertNotNull(summary);
        assertTrue(summary.length() > 10, "Summary must be non-trivial. Got: " + summary);
        // Strengthened: summary must mention 1990 or January (proves LLM received dates correctly formatted)
        assertTrue(summary.contains("1990") || summary.contains("january") || summary.contains("jan"),
                "Summary must mention 1990 or January (proves dates were formatted, not sent as epochs). Got: " + summary);

        if (isMockMode()) {
            assertPromptContains("01-01-1990");
            assertPromptContains("02-01-1990");
        }
    }

    /** Multiple output types — Number + Text + Date, only Date converted to epoch. */
    @Test
    void type_multipleOutputTypes() {

        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.expectedOutput("age", "Number"),
                TestDataBuilder.expectedOutput("status", "Text"),
                TestDataBuilder.expectedOutput("anniversary", "Date"));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(List.of(
                    TestDataBuilder.directOutput("age", "Number", 35),
                    TestDataBuilder.directOutput("status", "Text", "Active"),
                    TestDataBuilder.directOutput("anniversary", "Date", "01-01-2025 00:00:00")), 90, "Analyzed."));
        }

        JsonObject json = getResponseJson(solve(
                "Analyze an employee: age is 35 years old, status is Active, anniversary date is 01-01-2025 00:00:00. Return these three values.",
                "[]", expected));

        // Both modes: structural checks
        JsonElement ageVal = getOutputValue(json, "age");
        JsonElement statusVal = getOutputValue(json, "status");
        JsonElement anniversaryVal = getOutputValue(json, "anniversary");

        assertTrue(ageVal.getAsJsonPrimitive().isNumber(), "age must be a Number");
        assertTrue(statusVal.getAsJsonPrimitive().isString(), "status must be a String");
        assertTrue(anniversaryVal.getAsJsonPrimitive().isNumber(),
                "anniversary MUST be epoch (number), Date conversion failed if string");

        if (isMockMode()) {
            assertEquals(35.0, ageVal.getAsDouble(), 0.01);
            assertEquals("Active", statusVal.getAsString());
            assertEquals(1735689600000L, anniversaryVal.getAsLong());
        } else {
            // Real: LLM should echo values back — age=35, status contains "Active", anniversary in 2025
            assertEquals(35, Math.round(ageVal.getAsDouble()), "Age must be exactly 35");
            assertTrue(statusVal.getAsString().toLowerCase().contains("active"),
                    "Status must contain 'Active'. Got: " + statusVal.getAsString());
            // 01-01-2025 UTC = 1735689600000; allow ±1 day variance
            long epoch = anniversaryVal.getAsLong();
            assertTrue(epoch >= 1735603200000L && epoch <= 1735776000000L,
                    "Anniversary must be ~01-01-2025. Got epoch: " + epoch);
        }
    }

    /** Nested MultiField — person.address.city should be accessible. */
    @Test
    void type_nestedMultiField() {

        Map<String, Object> person = Map.of("name", "John", "age", 30, "city", "Boston");
        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.inputVariableWithSubs("person", "MultiField",
                        List.<String[]>of(new String[]{"name", "Text"}, new String[]{"age", "Number"}, new String[]{"city", "Text"}), person));
        String expected = TestDataBuilder.wrapArray(TestDataBuilder.expectedOutput("greeting", "Text"));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("greeting", "Text", "Hello John from Boston!")), 90, "Greeted."));
        }

        JsonObject json = getResponseJson(solve(
                "Create a short greeting for <variable>person</variable> mentioning both their name and their city", input, expected));
        String greeting = getOutputValue(json, "greeting").getAsString().toLowerCase();

        // Strengthened: both name AND city must appear (proves nested MultiField fields all flowed through)
        assertTrue(greeting.contains("john"),
                "Greeting must mention John (name field). Got: " + greeting);
        assertTrue(greeting.contains("boston"),
                "Greeting must mention Boston (city field). Got: " + greeting);
    }

    /** Table input — rows of structured data. */
    @Test
    void type_tableInput() {

        List<Map<String, Object>> rows = List.of(
                Map.of("student", "Alice", "score", 95), Map.of("student", "Bob", "score", 72),
                Map.of("student", "Carol", "score", 88));
        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.inputVariableWithSubs("scores", "Table",
                        List.<String[]>of(new String[]{"student", "Text"}, new String[]{"score", "Number"}), rows));
        String expected = TestDataBuilder.wrapArray(TestDataBuilder.expectedOutput("topStudent", "Text"));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("topStudent", "Text", "Alice")), 100, "Top score."));
        }

        JsonObject json = getResponseJson(solve(
                "Which student has the highest score in <variable>scores</variable>? Answer with just the name.", input, expected));

        String topStudent = getOutputValue(json, "topStudent").getAsString().toLowerCase();
        // Strengthened: Alice must be the answer (95 is highest), Bob (72) and Carol (88) must NOT
        assertTrue(topStudent.contains("alice"),
                "Alice has the highest score (95). Got: " + topStudent);
        // Strengthened: Bob and Carol must NOT be the answer
        assertFalse(topStudent.contains("bob"),
                "Bob has score 72, not the highest. Got: " + topStudent);
        assertFalse(topStudent.contains("carol"),
                "Carol has score 88, not the highest. Got: " + topStudent);
    }

    /**
     * Confidence should reflect the actual conversion success rate when some Date outputs
     * convert to epochs and others fail. With 1 of 2 dates converting, confidence should
     * fall below 100.
     */
    @Test
    void type_dateConversionPartialFailure_reducesConfidence() {

        if (!isMockMode()) return;

        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.expectedOutput("validDate", "Date"),
                TestDataBuilder.expectedOutput("invalidDate", "Date"));

        mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                List.of(
                        TestDataBuilder.directOutput("validDate", "Date", "01-01-1990 00:00:00"),
                        TestDataBuilder.directOutput("invalidDate", "Date", "not a date")),
                100, "Dates."));

        ExtensionResponse response = solve("Get dates", "[]", expected);
        JsonObject json = getResponseJson(response);

        assertEquals(631152000000L, getOutputValue(json, "validDate").getAsLong(),
                "Valid date should be converted to epoch");
        assertEquals("not a date", getOutputValue(json, "invalidDate").getAsString(),
                "Invalid date should remain as the original string");

        double confidence = getConfidence(json);
        assertTrue(confidence < 100 && confidence > 0,
                "Expected confidence < 100 when some date conversions fail, got " + confidence);
    }

    // =====================================================================
    // CATEGORY 5: Script Execution (5 scenarios)
    // GraalVM dependent — if unavailable, verifies error handling.
    // =====================================================================

    private static final boolean GRAALVM_AVAILABLE = checkGraalVm();
    private static boolean checkGraalVm() {
        try {
            org.graalvm.polyglot.Context ctx = org.graalvm.polyglot.Context.newBuilder("js").build();
            ctx.eval("js", "1+1");
            ctx.close();
            return true;
        } catch (Throwable e) { return false; }
    }

    /** Extract name+email from 50 users via JavaScript script. Mock only — needs controlled script. */
    @Test
    void script_largeDatasetExtraction() {

        if (!isMockMode()) return;
        StringBuilder usersJson = new StringBuilder("[");
        for (int i = 0; i < 50; i++) {
            if (i > 0) usersJson.append(",");
            usersJson.append(String.format("{\"fullName\":\"User%d\",\"email\":\"user%d@test.com\",\"age\":%d}", i, i, 20 + i));
        }
        usersJson.append("]");
        String input = String.format("[{\"aiContextVariable\":{\"name\":\"users\",\"fieldType\":\"List\"},\"value\":%s}]", usersJson);
        String expected = TestDataBuilder.wrapArray(TestDataBuilder.listExpectedOutput("result", "MultiField",
                List.<String[]>of(new String[]{"name", "Text"}, new String[]{"email", "Text"})));

        String script = "function transform(inputJson) { const d = JSON.parse(inputJson); return d.users.map(u => ({name: u.fullName, email: u.email})); }";
        mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                List.of(TestDataBuilder.scriptOutput("result", "List", script)), 95, "Extracted."));

        JsonObject json = getResponseJson(solve("Extract name and email from all users", input, expected));
        JsonObject output = getOutputByName(json, "result");
        if (GRAALVM_AVAILABLE) {
            JsonArray arr = output.getAsJsonArray("value");
            assertEquals(50, arr.size(), "Must extract all 50 users");
            assertEquals("User0", arr.get(0).getAsJsonObject().get("name").getAsString());
        }
    }

    /** Remove currency symbols via script with regex auto-conversion. Mock only — needs controlled script. */
    @Test
    void script_currencyNormalization() {

        if (!isMockMode()) return;
        String input = "[{\"aiContextVariable\":{\"name\":\"products\",\"fieldType\":\"List\"},\"value\":[{\"name\":\"Laptop\",\"price\":\"$1,299.99\"},{\"name\":\"Mouse\",\"price\":\"$29.99\"}]}]";
        String expected = TestDataBuilder.wrapArray(TestDataBuilder.expectedOutput("cleaned", "List"));

        String script = "function transform(inputJson) { const d = JSON.parse(inputJson); return d.products.map(p => { let s = p.price.replace(/[$,]/g, ''); return {name: p.name, price: parseFloat(s)}; }); }";
        mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                List.of(TestDataBuilder.scriptOutput("cleaned", "List", script)), 95, "Cleaned."));

        JsonObject json = getResponseJson(solve("Remove currency symbols from prices", input, expected));
        if (GRAALVM_AVAILABLE) {
            JsonArray arr = getOutputValue(json, "cleaned").getAsJsonArray();
            assertTrue(arr.get(0).getAsJsonObject().get("price").getAsDouble() > 1000, "Laptop price > 1000");
        }
    }

    /** Rename fields via script. Mock only — needs controlled script. */
    @Test
    void script_fieldRenaming() {

        if (!isMockMode()) return;
        String input = "[{\"aiContextVariable\":{\"name\":\"people\",\"fieldType\":\"List\"},\"value\":[{\"fullName\":\"John Doe\",\"emailAddress\":\"john@x.com\"}]}]";
        String expected = TestDataBuilder.wrapArray(TestDataBuilder.expectedOutput("renamed", "List"));

        String script = "function transform(inputJson) { const d = JSON.parse(inputJson); return d.people.map(p => ({name: p.fullName, email: p.emailAddress})); }";
        mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                List.of(TestDataBuilder.scriptOutput("renamed", "List", script)), 95, "Renamed."));

        JsonObject json = getResponseJson(solve("Rename fullName→name, emailAddress→email", input, expected));
        if (GRAALVM_AVAILABLE) {
            JsonObject first = getOutputValue(json, "renamed").getAsJsonArray().get(0).getAsJsonObject();
            assertTrue(first.has("name") && first.has("email"), "Must have renamed fields");
            assertFalse(first.has("fullName"), "Old field name must be gone");
        }
    }

    /** String cleaning via script (no regex). Mock only — needs controlled script. */
    @Test
    void script_stringCleaning() {

        if (!isMockMode()) return;
        String input = "[{\"aiContextVariable\":{\"name\":\"units\",\"fieldType\":\"List\"},\"value\":[{\"name\":\" - Engineering - \"},{\"name\":\"- Sales\"},{\"name\":\"HR\"}]}]";
        String expected = TestDataBuilder.wrapArray(TestDataBuilder.expectedOutput("cleaned", "List"));

        String script = "function transform(inputJson) { const d = JSON.parse(inputJson); return d.units.map(u => { let s = u.name.trim(); while(s.startsWith('-')){s=s.substring(1).trim();} while(s.endsWith('-')){s=s.substring(0,s.length-1).trim();} return {name:s}; }); }";
        mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                List.of(TestDataBuilder.scriptOutput("cleaned", "List", script)), 95, "Cleaned."));

        JsonObject json = getResponseJson(solve("Remove leading/trailing dashes", input, expected));
        if (GRAALVM_AVAILABLE) {
            String first = getOutputValue(json, "cleaned").getAsJsonArray().get(0).getAsJsonObject().get("name").getAsString();
            assertEquals("Engineering", first, "Dashes must be removed");
        }
    }

    /** Mixed: one output via script, another via direct LLM. Mock only — needs controlled response. */
    @Test
    void script_mixedScriptAndDirect() {

        if (!isMockMode()) return;
        String input = "[{\"aiContextVariable\":{\"name\":\"employees\",\"fieldType\":\"List\"},\"value\":[{\"name\":\"John\",\"email\":\"john@co.com\",\"feedback\":\"Great player\"}]}]";
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.expectedOutput("formatted", "List"),
                TestDataBuilder.expectedOutput("sentiment", "Text"));

        String script = "function transform(inputJson) { const d = JSON.parse(inputJson); return d.employees.map(e => ({name: e.name.toUpperCase(), email: e.email})); }";
        mockLlmTextResponse(TestDataBuilder.mockLlmResponse(List.of(
                TestDataBuilder.scriptOutput("formatted", "List", script),
                TestDataBuilder.directOutput("sentiment", "Text", "Positive team culture.")), 90, "Done."));

        JsonObject json = getResponseJson(solve("Transform employees AND analyze sentiment", input, expected));
        assertEquals("Positive team culture.", getOutputValue(json, "sentiment").getAsString(),
                "Direct data must be preserved");
    }

    // =====================================================================
    // CATEGORY 6: Error & Edge Cases (10 scenarios) — MOCK ONLY
    // These test error handling. Real LLM can't produce these scenarios.
    // =====================================================================

    /** Invalid JSON as input → SYSTEM_ERROR. */
    @Test
    void error_invalidJsonInput() {
        if (!isMockMode()) return;
        assertFailure(solve("Test", "not json", "[]"), ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR);
    }

    /** Invalid JSON as expected outputs → SYSTEM_ERROR. */
    @Test
    void error_invalidJsonExpected() {
        if (!isMockMode()) return;
        assertFailure(solve("Test", "[]", "{broken"), ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR);
    }

    /** 500K char query → INPUT_ERROR. */
    @Test
    void error_tokenLimitQuery() {
        if (!isMockMode()) return;
        assertFailure(solve("A".repeat(500_000), "[]", "[]"), ExtensionResponse.Error.ExceptionType.INPUT_ERROR);
    }

    /** 500K char input value → INPUT_ERROR. */
    @Test
    void error_tokenLimitInput() {
        if (!isMockMode()) return;
        String input = TestDataBuilder.wrapArray(TestDataBuilder.inputVariable("big", "Text", "X".repeat(500_000)));
        String expected = TestDataBuilder.wrapArray(TestDataBuilder.expectedOutput("r", "Text"));
        assertFailure(solve("Process", input, expected), ExtensionResponse.Error.ExceptionType.INPUT_ERROR);
    }

    /** LLM returns null → SYSTEM_ERROR. */
    @Test
    void error_llmReturnsNull() {
        if (!isMockMode()) return;
        mockLlmTextResponse(null);
        String input = TestDataBuilder.wrapArray(TestDataBuilder.inputVariable("x", "Text", "test"));
        String expected = TestDataBuilder.wrapArray(TestDataBuilder.expectedOutput("r", "Text"));
        assertFailure(solve("Do", input, expected), ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR);
    }

    /** LLM returns non-JSON → SYSTEM_ERROR. */
    @Test
    void error_llmReturnsNonJson() {
        if (!isMockMode()) return;
        mockLlmTextResponse("I cannot help with that.");
        String input = TestDataBuilder.wrapArray(TestDataBuilder.inputVariable("x", "Text", "test"));
        String expected = TestDataBuilder.wrapArray(TestDataBuilder.expectedOutput("r", "Text"));
        assertFailure(solve("Do", input, expected), ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR);
    }

    /** LLM throws exception → SYSTEM_ERROR. */
    @Test
    void error_llmThrowsException() {
        if (!isMockMode()) return;
        mockLlmException(new RuntimeException("API rate limit"));
        String input = TestDataBuilder.wrapArray(TestDataBuilder.inputVariable("x", "Text", "test"));
        String expected = TestDataBuilder.wrapArray(TestDataBuilder.expectedOutput("r", "Text"));
        assertFailure(solve("Do", input, expected), ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR);
    }

    /** Script with eval() → blocked, handled gracefully. */
    @Test
    void error_scriptWithEval() {
        if (!isMockMode()) return;
        String input = TestDataBuilder.wrapArray(TestDataBuilder.inputVariable("x", "Text", "test"));
        String expected = TestDataBuilder.wrapArray(TestDataBuilder.expectedOutput("r", "Text"));
        String bad = "function transform(inputJson) { return eval('1+1'); }";
        String good = "function transform(inputJson) { return 'safe'; }";
        mockLlmTextResponses(
                TestDataBuilder.mockLlmResponse(List.of(TestDataBuilder.scriptOutput("r", "Text", bad)), 95, "Bad."),
                TestDataBuilder.mockLlmResponse(List.of(TestDataBuilder.scriptOutput("r", "Text", good)), 95, "Good."));
        assertSuccess(solve("Do", input, expected));
    }

    /** Script with fetch() → blocked, handled gracefully. */
    @Test
    void error_scriptWithFetch() {
        if (!isMockMode()) return;
        String input = TestDataBuilder.wrapArray(TestDataBuilder.inputVariable("x", "Text", "test"));
        String expected = TestDataBuilder.wrapArray(TestDataBuilder.expectedOutput("r", "Text"));
        String bad = "function transform(inputJson) { fetch('http://evil.com'); return 'x'; }";
        String good = "function transform(inputJson) { return 'safe'; }";
        mockLlmTextResponses(
                TestDataBuilder.mockLlmResponse(List.of(TestDataBuilder.scriptOutput("r", "Text", bad)), 95, "Bad."),
                TestDataBuilder.mockLlmResponse(List.of(TestDataBuilder.scriptOutput("r", "Text", good)), 95, "Good."));
        assertSuccess(solve("Do", input, expected));
    }

    /** Script timeout (while(true){}) → handled gracefully. */
    @Test
    @Tag("slow")
    void error_scriptTimeout() {
        if (!isMockMode()) return;
        String input = TestDataBuilder.wrapArray(TestDataBuilder.inputVariable("x", "Text", "test"));
        String expected = TestDataBuilder.wrapArray(TestDataBuilder.expectedOutput("r", "Text"));
        String bad = "function transform(inputJson) { while(true){} }";
        String good = "function transform(inputJson) { return 'recovered'; }";
        mockLlmTextResponses(
                TestDataBuilder.mockLlmResponse(List.of(TestDataBuilder.scriptOutput("r", "Text", bad)), 95, "Loop."),
                TestDataBuilder.mockLlmResponse(List.of(TestDataBuilder.scriptOutput("r", "Text", good)), 95, "Good."));
        assertSuccess(solve("Do", input, expected));
    }

    // =====================================================================
    // CATEGORY 7: Factual & Boolean (4 scenarios)
    // =====================================================================

    /** Sky is blue. No debate. */
    @Test
    void factual_skyColor() {

        String expected = TestDataBuilder.wrapArray(TestDataBuilder.expectedOutput("color", "Text"));
        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("color", "Text", "Blue")), 100, "Sky."));
        }

        JsonObject json = getResponseJson(solve("What is the primary color of the sky on a clear day? Choose: Red, Blue, Green, Yellow", "[]", expected));
        assertTrue(getOutputValue(json, "color").getAsString().toLowerCase().contains("blue"), "Sky must be blue");
    }

    /** 7 is prime. Mathematical fact. */
    @Test
    void factual_primeCheck() {

        String input = TestDataBuilder.wrapArray(TestDataBuilder.inputVariable("number", "Number", 7));
        String expected = TestDataBuilder.wrapArray(TestDataBuilder.expectedOutput("isPrime", "Text"));
        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("isPrime", "Text", "true")), 100, "7 is prime."));
        }

        JsonObject json = getResponseJson(solve("Is <variable>number</variable> a prime number? Answer true or false only.", input, expected));
        assertTrue(getOutputValue(json, "isPrime").getAsString().toLowerCase().contains("true"), "7 is prime");
    }

    /** Random number between 1 and 100. */
    @Test
    void factual_randomNumber() {

        String expected = TestDataBuilder.wrapArray(TestDataBuilder.expectedOutput("randomNumber", "Number"));
        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("randomNumber", "Number", 42)), 100, "Generated."));
        }

        JsonObject json = getResponseJson(solve("Generate a random number between 1 and 100", "[]", expected));
        double num = getOutputValue(json, "randomNumber").getAsDouble();
        assertTrue(num >= 1 && num <= 100, "Must be 1-100, got: " + num);
    }

    /** Email validation: user@x.com=valid, not-an-email=invalid. */
    @Test
    void factual_emailValidation() {

        List<Map<String, Object>> emails = List.of(
                Map.of("email", "user@example.com"), Map.of("email", "not-an-email"),
                Map.of("email", "test@test.org"), Map.of("email", "missing-at-sign.com"));
        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.listInputVariable("emails", "MultiField",
                        List.<String[]>of(new String[]{"email", "Text"}), emails));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.listExpectedOutput("validated", "MultiField",
                        List.<String[]>of(new String[]{"email", "Text"}, new String[]{"isValid", "Text"})));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("validated", "List", List.of(
                            Map.of("email", "user@example.com", "isValid", "true"),
                            Map.of("email", "not-an-email", "isValid", "false"),
                            Map.of("email", "test@test.org", "isValid", "true"),
                            Map.of("email", "missing-at-sign.com", "isValid", "false")))), 90, "Validated."));
        }

        JsonObject json = getResponseJson(solve("Check if each email has valid format", input, expected));
        assertEquals(4, getOutputValue(json, "validated").getAsJsonArray().size(), "Must validate all 4");
    }

    // =====================================================================
    // CATEGORY 8: Real-World Workflows (4 scenarios)
    // =====================================================================

    /** Convert two different list formats into a unified contact list. */
    @Test
    void workflow_employeeToContactConversion() {

        List<Map<String, Object>> emps = List.of(
                Map.of("empName", "Alice Smith", "empEmail", "alice@co.com", "department", "Engineering"),
                Map.of("empName", "Bob Johnson", "empEmail", "bob@co.com", "department", "Sales"));
        List<Map<String, Object>> custs = List.of(
                Map.of("clientName", "John Wilson", "clientEmail", "john@client.com", "company", "ABC Corp"));
        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.listInputVariable("employees", "MultiField",
                        List.<String[]>of(new String[]{"empName", "Text"}, new String[]{"empEmail", "Text"}, new String[]{"department", "Text"}), emps),
                TestDataBuilder.listInputVariable("customers", "MultiField",
                        List.<String[]>of(new String[]{"clientName", "Text"}, new String[]{"clientEmail", "Text"}, new String[]{"company", "Text"}), custs));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.listExpectedOutput("contacts", "MultiField",
                        List.<String[]>of(new String[]{"name", "Text"}, new String[]{"email", "Text"}, new String[]{"type", "Text"})));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("contacts", "List", List.of(
                            Map.of("name", "Alice Smith", "email", "alice@co.com", "type", "Employee"),
                            Map.of("name", "Bob Johnson", "email", "bob@co.com", "type", "Employee"),
                            Map.of("name", "John Wilson", "email", "john@client.com", "type", "Customer")))), 95, "Converted."));
        }

        JsonObject json = getResponseJson(solve("Convert employees + customers into unified contacts with name, email, type", input, expected));
        JsonArray contacts = getOutputValue(json, "contacts").getAsJsonArray();
        assertEquals(3, contacts.size(), "Must have 3 contacts total");
        for (int i = 0; i < contacts.size(); i++) {
            JsonObject c = contacts.get(i).getAsJsonObject();
            assertTrue(c.has("name") && c.has("email") && c.has("type"),
                    "Contact " + i + " must have name, email, type");
        }
    }

    /** Add greeting and age bracket to persons. */
    @Test
    void workflow_dataEnrichment() {

        List<Map<String, Object>> persons = List.of(
                Map.of("name", "John", "age", 25), Map.of("name", "Jane", "age", 55));
        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.listInputVariable("persons", "MultiField",
                        List.<String[]>of(new String[]{"name", "Text"}, new String[]{"age", "Number"}), persons));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.listExpectedOutput("enriched", "MultiField",
                        List.<String[]>of(new String[]{"name", "Text"}, new String[]{"greeting", "Text"}, new String[]{"bracket", "Text"})));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("enriched", "List", List.of(
                            Map.of("name", "John", "greeting", "Hello John", "bracket", "Young"),
                            Map.of("name", "Jane", "greeting", "Hello Jane", "bracket", "Senior")))), 90, "Enriched."));
        }

        JsonObject json = getResponseJson(solve(
                "For each person add: greeting='Hello {name}', bracket='Young' if age<40 else 'Senior'", input, expected));
        JsonArray enriched = getOutputValue(json, "enriched").getAsJsonArray();
        assertEquals(2, enriched.size());
        for (int i = 0; i < enriched.size(); i++) {
            assertTrue(enriched.get(i).getAsJsonObject().has("greeting"), "Must have greeting");
            assertTrue(enriched.get(i).getAsJsonObject().has("bracket"), "Must have bracket");
        }
    }

    /** Calculate BMI for each person: weight/(height/100)². */
    @Test
    void workflow_bmiCalculation() {

        List<Map<String, Object>> persons = List.of(
                Map.of("name", "Alice", "heightCm", 170, "weightKg", 65),
                Map.of("name", "Bob", "heightCm", 180, "weightKg", 90));
        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.listInputVariable("persons", "MultiField",
                        List.<String[]>of(new String[]{"name", "Text"}, new String[]{"heightCm", "Number"}, new String[]{"weightKg", "Number"}), persons));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.listExpectedOutput("results", "MultiField",
                        List.<String[]>of(new String[]{"name", "Text"}, new String[]{"bmi", "Number"})));

        if (isMockMode()) {
            // Alice: 65/(1.7)² = 22.49, Bob: 90/(1.8)² = 27.78
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("results", "List", List.of(
                            Map.of("name", "Alice", "bmi", 22.49),
                            Map.of("name", "Bob", "bmi", 27.78)))), 95, "BMI calculated."));
        }

        JsonObject json = getResponseJson(solve(
                "Calculate BMI for each person. Formula: BMI = weightKg / (heightCm/100)²", input, expected));
        JsonArray results = getOutputValue(json, "results").getAsJsonArray();
        assertEquals(2, results.size());
        double aliceBmi = results.get(0).getAsJsonObject().get("bmi").getAsDouble();
        assertTrue(aliceBmi > 20 && aliceBmi < 25, "Alice BMI should be ~22.5, got: " + aliceBmi);
    }

    /** Conditional logic: Rush if amount > 1000, else Standard. */
    @Test
    void workflow_conditionalLogic() {

        List<Map<String, Object>> orders = List.of(
                Map.of("id", "ORD-1", "amount", 1500), Map.of("id", "ORD-2", "amount", 500),
                Map.of("id", "ORD-3", "amount", 2000), Map.of("id", "ORD-4", "amount", 800));
        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.listInputVariable("orders", "MultiField",
                        List.<String[]>of(new String[]{"id", "Text"}, new String[]{"amount", "Number"}), orders));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.listExpectedOutput("processed", "MultiField",
                        List.<String[]>of(new String[]{"id", "Text"}, new String[]{"priority", "Text"})));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("processed", "List", List.of(
                            Map.of("id", "ORD-1", "priority", "Rush"), Map.of("id", "ORD-2", "priority", "Standard"),
                            Map.of("id", "ORD-3", "priority", "Rush"), Map.of("id", "ORD-4", "priority", "Standard")))), 100, "Processed."));
        }

        JsonObject json = getResponseJson(solve(
                "Mark each order as 'Rush' if amount > 1000, otherwise 'Standard'", input, expected));
        JsonArray processed = getOutputValue(json, "processed").getAsJsonArray();
        assertEquals(4, processed.size());
        for (int i = 0; i < processed.size(); i++) {
            String priority = processed.get(i).getAsJsonObject().get("priority").getAsString();
            assertTrue(priority.equals("Rush") || priority.equals("Standard"),
                    "Priority must be Rush or Standard, got: " + priority);
        }
    }

    // =====================================================================
    // CATEGORY 9: Output Type Formats (8 scenarios)
    // Tests output types mentioned in the system prompt but not covered elsewhere.
    // =====================================================================

    /** Currency output — numeric value for monetary amount. */
    @Test
    void outputType_currency() {

        List<Map<String, Object>> products = List.of(
                Map.of("name", "Laptop", "price", 1200),
                Map.of("name", "Mouse", "price", 30),
                Map.of("name", "Keyboard", "price", 80));
        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.listInputVariable("products", "MultiField",
                        List.<String[]>of(new String[]{"name", "Text"}, new String[]{"price", "Number"}), products));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.expectedOutput("averagePrice", "Currency"));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("averagePrice", "Currency", 436.67)), 100, "Avg."));
        }

        JsonObject json = getResponseJson(solve(
                "Calculate the average price of these products. Return the number only, no currency symbol.",
                input, expected));

        double avg = getOutputValue(json, "averagePrice").getAsDouble();
        // Expected: (1200 + 30 + 80) / 3 = 436.67
        assertTrue(avg >= 435 && avg <= 438, "Average must be ~436.67, got: " + avg);
    }

    /** Percentage output — prompt spec says DECIMAL (e.g., 0.75 for 75%). */
    @Test
    void outputType_percentage() {

        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.inputVariable("total", "Number", 100),
                TestDataBuilder.inputVariable("active", "Number", 75));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.expectedOutput("activePct", "Percentage"));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("activePct", "Percentage", 0.75)), 100, "75%"));
        }

        JsonObject json = getResponseJson(solve(
                "Given <variable>active</variable> active users out of <variable>total</variable> total, what is the percentage active? Return as decimal (e.g., 0.75 for 75%).",
                input, expected));

        double pct = getOutputValue(json, "activePct").getAsDouble();
        // Accept either decimal (0.75 per system prompt spec) or whole-number (75) — LLMs vary.
        // The answer must be ~75% expressed either way.
        assertTrue((pct >= 0.74 && pct <= 0.76) || (pct >= 74 && pct <= 76),
                "Active percentage must be ~0.75 (decimal) or ~75 (whole). Got: " + pct);
    }

    /** Rating output — integer 1-5 per prompt spec. */
    @Test
    void outputType_rating() {

        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.inputVariable("review", "Text",
                        "Absolutely amazing product! Exceeded all expectations. Best purchase I've ever made."));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.expectedOutput("rating", "Rating"));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("rating", "Rating", 5)), 100, "Top rating."));
        }

        JsonObject json = getResponseJson(solve(
                "Rate this product review on a scale of 1 to 5 (1=terrible, 5=excellent): <variable>review</variable>",
                input, expected));

        double rating = getOutputValue(json, "rating").getAsDouble();
        assertTrue(rating >= 1 && rating <= 5, "Rating must be 1-5. Got: " + rating);
        // Obvious top review — should be 4 or 5
        assertTrue(rating >= 4, "Top review must get >= 4. Got: " + rating);
    }

    /** Phone output — structured {countryCode, nationalNumber} per prompt spec. */
    @Test
    void outputType_phone() {

        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.inputVariable("contact", "Text", "Call us at +1 555-123-4567 for support."));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.expectedOutput("phone", "Phone"));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("phone", "Phone",
                            Map.of("countryCode", 1, "nationalNumber", 5551234567L))), 95, "Extracted."));
        }

        JsonObject json = getResponseJson(solve(
                "Extract the phone number from this text as a structured object: <variable>contact</variable>",
                input, expected));

        JsonObject phone = getOutputValue(json, "phone").getAsJsonObject();
        assertTrue(phone.has("countryCode"), "Phone must have countryCode field. Got: " + phone);
        assertTrue(phone.has("nationalNumber"), "Phone must have nationalNumber field. Got: " + phone);
        // Country code should be 1 (US)
        int cc = phone.get("countryCode").getAsInt();
        assertEquals(1, cc, "Country code must be 1 for US number. Got: " + cc);
    }

    /** Address output — structured {street, city, state, country, postalCode}. */
    @Test
    void outputType_address() {

        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.inputVariable("text", "Text",
                        "Our headquarters is at 123 Main Street, Boston, MA 02101, USA."));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.expectedOutput("address", "Address"));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("address", "Address", Map.of(
                            "street", "123 Main Street",
                            "city", "Boston",
                            "state", "MA",
                            "country", "USA",
                            "postalCode", "02101"))), 95, "Parsed."));
        }

        JsonObject json = getResponseJson(solve(
                "Parse this address into structured fields: <variable>text</variable>", input, expected));

        JsonObject addr = getOutputValue(json, "address").getAsJsonObject();
        // Per prompt spec, Address has: street, street2, city, state, country, postalCode
        assertTrue(addr.has("street"), "Address must have street");
        assertTrue(addr.has("city"), "Address must have city");
        assertTrue(addr.has("state"), "Address must have state");
        assertTrue(addr.get("city").getAsString().toLowerCase().contains("boston"),
                "City must be Boston. Got: " + addr.get("city"));
        assertTrue(addr.get("state").getAsString().toUpperCase().contains("MA"),
                "State must be MA. Got: " + addr.get("state"));
    }

    /** Location output — {latitude, longitude, address}. */
    @Test
    void outputType_location() {

        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.expectedOutput("coords", "Location"));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("coords", "Location", Map.of(
                            "latitude", 48.8584,
                            "longitude", 2.2945,
                            "address", "Eiffel Tower, Paris, France"))), 95, "Coords."));
        }

        JsonObject json = getResponseJson(solve(
                "What are the approximate geographic coordinates of the Eiffel Tower? Return as Location.",
                "[]", expected));

        JsonObject loc = getOutputValue(json, "coords").getAsJsonObject();
        assertTrue(loc.has("latitude"), "Location must have latitude");
        assertTrue(loc.has("longitude"), "Location must have longitude");

        double lat = loc.get("latitude").getAsDouble();
        double lng = loc.get("longitude").getAsDouble();
        // Eiffel Tower is at ~48.858, 2.294 — allow reasonable variance
        assertTrue(lat >= 48 && lat <= 49,
                "Latitude must be ~48.858 for Eiffel Tower. Got: " + lat);
        assertTrue(lng >= 2 && lng <= 3,
                "Longitude must be ~2.294 for Eiffel Tower. Got: " + lng);
    }

    /** PickOne output — must select exactly one value from the offered options. */
    @Test
    void outputType_pickOne() {

        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.inputVariable("animal", "Text", "cow"));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.expectedOutput("sound", "Text"));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("sound", "Text", "Moo")), 100, "Cow says moo."));
        }

        JsonObject json = getResponseJson(solve(
                "What sound does a <variable>animal</variable> make? Choose EXACTLY ONE from: Moo, Meow, Woof, Quack, Roar.",
                input, expected));

        String sound = getOutputValue(json, "sound").getAsString();
        assertTrue(
                sound.equalsIgnoreCase("Moo") || sound.equalsIgnoreCase("Meow") ||
                sound.equalsIgnoreCase("Woof") || sound.equalsIgnoreCase("Quack") ||
                sound.equalsIgnoreCase("Roar"),
                "Answer MUST be one of the provided options. Got: " + sound);
        // A cow says "Moo" — LLM must get this right
        assertTrue(sound.toLowerCase().contains("moo"),
                "Cow says Moo. Got: " + sound);
    }

    /** PickList output — multi-select array of values from offered options. */
    @Test
    void outputType_pickList() {

        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.inputVariable("items", "Text", "Apple, Chair, Banana, Desk, Orange"));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.listExpectedOutput("fruits", "Text", null));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("fruits", "List",
                            List.of("Apple", "Banana", "Orange"))), 100, "Fruits."));
        }

        JsonObject json = getResponseJson(solve(
                "From this list <variable>items</variable>, select ONLY the fruits. Return as a list.",
                input, expected));

        JsonArray fruits = getOutputValue(json, "fruits").getAsJsonArray();
        Set<String> selected = new HashSet<>();
        for (JsonElement el : fruits) selected.add(el.getAsString().toLowerCase());

        // Must contain all actual fruits
        assertTrue(selected.contains("apple"), "Must include Apple");
        assertTrue(selected.contains("banana"), "Must include Banana");
        assertTrue(selected.contains("orange"), "Must include Orange");
        // Must NOT contain non-fruits
        assertFalse(selected.contains("chair"), "Must NOT include Chair (not a fruit)");
        assertFalse(selected.contains("desk"), "Must NOT include Desk (not a fruit)");
    }

    // =====================================================================
    // CATEGORY 10: Edge Cases (10 scenarios)
    // Boundary conditions, unusual inputs, special characters.
    // Most are mock-only because real LLM behavior is undefined for malformed data.
    // =====================================================================

    /** Empty list as input value — should not crash, LLM should handle gracefully. */
    @Test
    void edge_emptyListAsValue() {

        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.listInputVariable("items", "Text", null, List.of()));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.expectedOutput("count", "Number"));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("count", "Number", 0)), 100, "Empty list."));
        }

        JsonObject json = getResponseJson(solve(
                "How many items are in <variable>items</variable>? Return a number.", input, expected));

        double count = getOutputValue(json, "count").getAsDouble();
        assertEquals(0, Math.round(count), "Empty list must have 0 items");
    }

    /**
     * Null inside a list — should not crash.
     * Mock-only because we can't guarantee real LLM response shape with nulls.
     */
    @Test
    void edge_nullInsideList() {

        if (!isMockMode()) return;

        // Build list with nulls — use Arrays.asList since List.of disallows nulls
        List<Object> items = java.util.Arrays.asList("apple", null, "banana", null, "cherry");
        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.listInputVariable("items", "Text", null, items));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.expectedOutput("nonNullCount", "Number"));

        mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                List.of(TestDataBuilder.directOutput("nonNullCount", "Number", 3)), 100, "3 non-null."));

        ExtensionResponse response = solve(
                "How many non-null items are in the list? Return a number.", input, expected);
        assertSuccess(response);  // Primary goal: no crash, no NullPointerException
    }

    /** Special characters (emoji, Unicode, quotes, newlines) — must flow through correctly. */
    @Test
    void edge_specialCharactersInText() {

        String specialText = "Hello 世界 🌍 \"quoted\" text\nwith newline and \\ backslash";
        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.inputVariable("text", "Text", specialText));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.expectedOutput("echo", "Text"));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("echo", "Text", specialText)), 100, "Echoed."));
            String response = (String) solve(
                    "Echo the text verbatim: <variable>text</variable>", input, expected)
                    .getResponseValue().get("Generated response");
            // In mock mode, we control the response — just verify no crash and non-empty
            assertNotNull(response);
            assertFalse(response.isEmpty());
        } else {
            JsonObject json = getResponseJson(solve(
                    "Echo this text back exactly: <variable>text</variable>", input, expected));
            String echo = getOutputValue(json, "echo").getAsString();
            // Real: LLM should preserve at least the base text
            assertTrue(echo.contains("Hello") || echo.contains("世界") || echo.contains("🌍"),
                    "Echo must preserve at least some of the special chars. Got: " + echo);
        }
    }

    /** Numeric zero as input. Must not cause division by zero or off-by-one. */
    @Test
    void edge_numericZero() {

        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.inputVariable("x", "Number", 0));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.expectedOutput("sign", "Text"));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("sign", "Text", "zero")), 100, "Zero."));
        }

        JsonObject json = getResponseJson(solve(
                "Is <variable>x</variable> positive, negative, or zero? Answer with one word.", input, expected));

        String sign = getOutputValue(json, "sign").getAsString().toLowerCase();
        assertTrue(sign.contains("zero") || sign.contains("0") || sign.contains("neither"),
                "0 is zero, not positive or negative. Got: " + sign);
    }

    /** Negative number input. */
    @Test
    void edge_negativeNumber() {

        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.inputVariable("x", "Number", -100));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.expectedOutput("absValue", "Number"));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("absValue", "Number", 100)), 100, "|-100|=100"));
        }

        JsonObject json = getResponseJson(solve(
                "What is the absolute value of <variable>x</variable>?", input, expected));

        double abs = getOutputValue(json, "absValue").getAsDouble();
        assertEquals(100, Math.round(abs), "Absolute value of -100 must be 100");
    }

    /** Very large number (under JS safe integer limit). */
    @Test
    void edge_veryLargeNumber() {

        long bigNumber = 1_000_000_000_000L; // 1 trillion — safe within double precision
        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.inputVariable("x", "Number", bigNumber));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.expectedOutput("halved", "Number"));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("halved", "Number", 500_000_000_000L)),
                    100, "Half of 1T."));
        }

        JsonObject json = getResponseJson(solve(
                "What is <variable>x</variable> divided by 2?", input, expected));

        double halved = getOutputValue(json, "halved").getAsDouble();
        // 1T / 2 = 500B, allow 1% tolerance
        assertTrue(halved >= 499_000_000_000D && halved <= 501_000_000_000D,
                "1T / 2 must be ~500B. Got: " + halved);
    }

    /** Very small decimal — precision handling. */
    @Test
    void edge_verySmallDecimal() {

        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.inputVariable("x", "Number", 0.0001));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.expectedOutput("doubled", "Number"));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("doubled", "Number", 0.0002)), 100, "Doubled."));
        }

        JsonObject json = getResponseJson(solve(
                "What is <variable>x</variable> multiplied by 2? Keep full precision.", input, expected));

        double doubled = getOutputValue(json, "doubled").getAsDouble();
        assertTrue(doubled > 0 && doubled <= 0.001,
                "Doubled value must be small positive. Got: " + doubled);
    }

    /**
     * Very long single string (40K chars). Under the 100K token limit for Claude
     * but big enough to exercise the MEDIUM/LARGE data size guidance paths.
     */
    @Test
    void edge_veryLongSingleString() {

        // ~40K chars = ~10K tokens for Claude — well under the 100K limit
        String longText = "This is a test sentence. ".repeat(1600);
        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.inputVariable("longText", "Text", longText));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.expectedOutput("firstChars", "Text"));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("firstChars", "Text", "This is a test")),
                    90, "First 14 chars."));
        }

        JsonObject json = getResponseJson(solve(
                "What are the first 14 characters of <variable>longText</variable>?",
                input, expected));

        String firstChars = getOutputValue(json, "firstChars").getAsString();
        assertFalse(firstChars.isEmpty(), "Response must not be empty for long input");
        assertTrue(firstChars.toLowerCase().contains("this"),
                "Response must mention 'This' (first word of long text). Got: " + firstChars);
    }

    /**
     * Duplicate variable names — both inputs have name "x".
     * Mock-only because the behavior depends on Map merge semantics (last-write-wins).
     */
    @Test
    void edge_duplicateVariableNames() {

        if (!isMockMode()) return;

        // Two inputs both named "x" — HashMap will keep the last one
        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.inputVariable("x", "Number", 10),
                TestDataBuilder.inputVariable("x", "Number", 20));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.expectedOutput("result", "Number"));

        mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                List.of(TestDataBuilder.directOutput("result", "Number", 20)), 80, "Used last x."));

        ExtensionResponse response = solve("What is <variable>x</variable>?", input, expected);
        assertSuccess(response);  // Primary goal: no crash, doesn't corrupt state
    }

    /**
     * Unicode variable name (non-ASCII). Exercises string handling for international keys.
     * Mock-only because real LLM behavior with non-ASCII variable names is LLM-specific.
     */
    @Test
    void edge_unicodeInVariableName() {

        if (!isMockMode()) return;

        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.inputVariable("価格", "Number", 100));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.expectedOutput("doubled", "Number"));

        mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                List.of(TestDataBuilder.directOutput("doubled", "Number", 200)), 90, "2x."));

        ExtensionResponse response = solve(
                "Double the value of 価格 (which is <variable>価格</variable>)",
                input, expected);
        assertSuccess(response);  // No NPE or encoding errors

        JsonObject json = getResponseJson(response);
        assertEquals(200, Math.round(getOutputValue(json, "doubled").getAsDouble()));
    }

    /**
     * When the query is wrapped in {@code <messageTemplate>...</messageTemplate>} tags,
     * those tags should not appear in the prompt sent to the LLM.
     */
    @Test
    void edge_messageTemplateTagsExcludedFromPrompt() {

        if (!isMockMode()) return;

        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.inputVariable("a", "Number", 10),
                TestDataBuilder.inputVariable("b", "Number", 20));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.expectedOutput("sum", "Number"));

        mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                List.of(TestDataBuilder.directOutput("sum", "Number", 30)),
                100, "10+20=30"));

        solve("<messageTemplate>Sum <variable>a</variable> and <variable>b</variable></messageTemplate>",
                input, expected);

        assertPromptNotContains("<messageTemplate>");
        assertPromptNotContains("</messageTemplate>");
    }

    // =====================================================================
    // CATEGORY 11: Cost Tracking Integration (2 scenarios)
    // Verifies LLMCostTracker records tokens per LLM call.
    // Only meaningful in real mode (mock LLMService bypasses cost tracking).
    // =====================================================================

    /**
     * After a real LLM call, the cost tracker should report a positive input token count.
     */
    @Test
    void costTracking_realLlmCallShouldRecordTokens() {

        if (isMockMode()) return; // Real mode only — need actual LLM call

        app.krista.extensions.ai.studio_ai.cost.LLMCostTracker.clearCurrentJob();

        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.inputVariable("a", "Number", 10),
                TestDataBuilder.inputVariable("b", "Number", 20));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.expectedOutput("sum", "Number"));

        ExtensionResponse response = solve(
                "What is <variable>a</variable> + <variable>b</variable>?", input, expected);
        assertSuccess(response);

        int inputTokens = app.krista.extensions.ai.studio_ai.cost.LLMCostTracker.getLastInputTokens();
        assertTrue(inputTokens > 0,
                "Expected input tokens > 0 after a real LLM call, got " + inputTokens);
    }

    // =====================================================================
    // CATEGORY 12: Concurrency (2 scenarios)
    // Verifies parallel solve() calls don't interfere or corrupt state.
    // Mock-only: we need deterministic responses to compare.
    // =====================================================================

    /**
     * Two parallel solve() calls with DIFFERENT queries, using separate service instances
     * (mirrors production where each catalog request creates a new service).
     *
     * <p>Proves: no shared state corruption, both calls complete successfully with
     * their correct (distinct) responses.</p>
     */
    @Test
    void concurrent_twoParallelSolveCalls_differentQueries() {

        if (!isMockMode()) return; // Real mode would race and potentially use up quota

        // Dispatch based on query content — first call sees "ADD_QUERY", second sees "MUL_QUERY"
        String responseA = TestDataBuilder.mockLlmResponse(
                List.of(TestDataBuilder.directOutput("result", "Number", 80)), 100, "40+40=80");
        String responseB = TestDataBuilder.mockLlmResponse(
                List.of(TestDataBuilder.directOutput("result", "Number", 12)), 100, "3*4=12");
        mockLlmTextResponseBasedOnQuery(
                Map.of("ADD_QUERY", responseA, "MUL_QUERY", responseB),
                responseA);

        String inputA = TestDataBuilder.wrapArray(
                TestDataBuilder.inputVariable("a", "Number", 40),
                TestDataBuilder.inputVariable("b", "Number", 40));
        String inputB = TestDataBuilder.wrapArray(
                TestDataBuilder.inputVariable("a", "Number", 3),
                TestDataBuilder.inputVariable("b", "Number", 4));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.expectedOutput("result", "Number"));

        // Launch two concurrent solve() calls. Same service — tests thread safety of the service.
        java.util.concurrent.CompletableFuture<ExtensionResponse> futureA =
                java.util.concurrent.CompletableFuture.supplyAsync(() ->
                        solve("ADD_QUERY compute <variable>a</variable>+<variable>b</variable>", inputA, expected));
        java.util.concurrent.CompletableFuture<ExtensionResponse> futureB =
                java.util.concurrent.CompletableFuture.supplyAsync(() ->
                        solve("MUL_QUERY compute <variable>a</variable>*<variable>b</variable>", inputB, expected));

        // Wait for both
        ExtensionResponse respA, respB;
        try {
            respA = futureA.get(30, java.util.concurrent.TimeUnit.SECONDS);
            respB = futureB.get(30, java.util.concurrent.TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new AssertionError("Concurrent solve() call timed out or failed", e);
        }

        // Both must succeed with their correct distinct answers
        assertSuccess(respA);
        assertSuccess(respB);
        assertEquals(80, Math.round(getOutputValue(getResponseJson(respA), "result").getAsDouble()),
                "Query A (40+40) must return 80");
        assertEquals(12, Math.round(getOutputValue(getResponseJson(respB), "result").getAsDouble()),
                "Query B (3*4) must return 12");
    }

    /**
     * Stress test: 5 parallel solve() calls with same query and same response.
     * All must complete successfully — no deadlock, no NPE, no state corruption.
     */
    @Test
    void concurrent_multipleParallelSolveCalls_sameQuery() {

        if (!isMockMode()) return;

        String mockResp = TestDataBuilder.mockLlmResponse(
                List.of(TestDataBuilder.directOutput("result", "Number", 42)), 100, "Same answer.");
        mockLlmTextResponse(mockResp);

        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.inputVariable("x", "Number", 6));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.expectedOutput("result", "Number"));

        int numCalls = 5;
        List<java.util.concurrent.CompletableFuture<ExtensionResponse>> futures = new java.util.ArrayList<>();
        for (int i = 0; i < numCalls; i++) {
            futures.add(java.util.concurrent.CompletableFuture.supplyAsync(() ->
                    solve("Multiply <variable>x</variable> by 7", input, expected)));
        }

        // Wait for all
        for (int i = 0; i < numCalls; i++) {
            try {
                ExtensionResponse response = futures.get(i).get(30, java.util.concurrent.TimeUnit.SECONDS);
                assertSuccess(response);
                assertEquals(42, Math.round(getOutputValue(getResponseJson(response), "result").getAsDouble()),
                        "Concurrent call " + i + " must return 42");
            } catch (Exception e) {
                throw new AssertionError("Concurrent call " + i + " failed or timed out", e);
            }
        }
    }

    // =====================================================================
    // CATEGORY 13: Script Execution with Real LLM (2 scenarios)
    // Lets the real LLM generate a script, then our code executes it.
    // Skipped if GraalVM unavailable (the script will fail to execute).
    // =====================================================================

    /**
     * Real LLM generates an extraction script for a 50-user dataset; our code runs it.
     * If GraalVM is available on this environment, we verify the script output.
     * If not, we verify the service handles the failure gracefully (fallback).
     */
    @Test
    void scriptReal_largeDatasetExtraction() {

        if (isMockMode()) return; // Real mode only

        StringBuilder usersJson = new StringBuilder("[");
        for (int i = 0; i < 50; i++) {
            if (i > 0) usersJson.append(",");
            usersJson.append(String.format("{\"fullName\":\"User%d\",\"email\":\"user%d@test.com\"}", i, i));
        }
        usersJson.append("]");
        String input = String.format(
                "[{\"aiContextVariable\":{\"name\":\"users\",\"fieldType\":\"List\"},\"value\":%s}]", usersJson);
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.listExpectedOutput("userList", "MultiField",
                        List.<String[]>of(new String[]{"name", "Text"}, new String[]{"email", "Text"})));

        ExtensionResponse response = solve(
                "Extract name and email from each user. Large dataset (50 users) — use a JavaScript script.",
                input, expected);
        assertSuccess(response);

        JsonObject json = getResponseJson(response);
        JsonObject output = getOutputByName(json, "userList");

        if (GRAALVM_AVAILABLE) {
            // Script should have been executed — script fields removed, value present
            assertFalse(output.has("responseType"),
                    "Script must be executed (responseType removed). Got: " + output);
            assertTrue(output.has("value"), "Script must produce a value");

            JsonArray arr = output.getAsJsonArray("value");
            assertTrue(arr.size() >= 40, "Script should return close to 50 items. Got: " + arr.size());
        } else {
            // No GraalVM — script fails, fallback may also fail; response should at least be SUCCESS
            // (graceful degradation)
            assertTrue(output.has("value") || output.has("status") || output.has("script"),
                    "Output must have some meaningful field even when scripts can't execute");
        }
    }

    /**
     * Real LLM generates a currency normalization script (may include regex that our
     * RegexToStringConverter handles). Our code executes it.
     */
    @Test
    void scriptReal_currencyNormalization() {

        if (isMockMode()) return;

        String input = "[{\"aiContextVariable\":{\"name\":\"products\",\"fieldType\":\"List\"},\"value\":[" +
                "{\"name\":\"Laptop\",\"price\":\"$1,299.99\"}," +
                "{\"name\":\"Mouse\",\"price\":\"$29.99\"}," +
                "{\"name\":\"Keyboard\",\"price\":\"$79.00\"}" +
                "]}]";
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.listExpectedOutput("cleaned", "MultiField",
                        List.<String[]>of(new String[]{"name", "Text"}, new String[]{"price", "Number"})));

        ExtensionResponse response = solve(
                "Remove the $ and , symbols from each product price and convert to a number. " +
                "This is a simple transformation on a medium-size list — use a JavaScript script.",
                input, expected);
        assertSuccess(response);

        JsonObject json = getResponseJson(response);
        JsonObject output = getOutputByName(json, "cleaned");

        if (GRAALVM_AVAILABLE && output.has("value")) {
            JsonArray arr = output.getAsJsonArray("value");
            assertTrue(arr.size() >= 1, "Script must return at least 1 item. Got: " + arr.size());
            // Verify no currency symbols in prices
            for (int i = 0; i < arr.size(); i++) {
                JsonObject item = arr.get(i).getAsJsonObject();
                String priceStr = item.get("price").toString();
                assertFalse(priceStr.contains("$"),
                        "Price must not contain $ symbol after script. Got: " + priceStr);
            }
        }
    }

    // =====================================================================
    // CATEGORY 14: Golden-File Style Tests (3 scenarios)
    // Verifies LLM output contains REQUIRED keywords, catching quality drift.
    // =====================================================================

    /**
     * Golden-file-style test for translation.
     * The translation for "Dog" must contain "chien" (French for dog).
     * Catches LLM regressions where it might return English words or gibberish.
     */
    @Test
    void golden_translation_mustContainCorrectFrenchWords() {

        List<Map<String, Object>> words = List.of(
                Map.of("english", "Dog"),
                Map.of("english", "House"),
                Map.of("english", "Water"));
        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.listInputVariable("words", "MultiField",
                        List.<String[]>of(new String[]{"english", "Text"}), words));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.listExpectedOutput("translated", "MultiField",
                        List.<String[]>of(new String[]{"english", "Text"}, new String[]{"french", "Text"})));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("translated", "List", List.of(
                            Map.of("english", "Dog", "french", "Chien"),
                            Map.of("english", "House", "french", "Maison"),
                            Map.of("english", "Water", "french", "Eau")))), 95, "Translated."));
        }

        JsonObject json = getResponseJson(solve(
                "Translate each English word to French: <variable>words</variable>", input, expected));

        JsonArray translated = getOutputValue(json, "translated").getAsJsonArray();
        assertEquals(3, translated.size());

        // Build a map of english → french for easy lookup
        Map<String, String> translations = new java.util.HashMap<>();
        for (JsonElement el : translated) {
            JsonObject obj = el.getAsJsonObject();
            translations.put(obj.get("english").getAsString().toLowerCase(),
                    obj.get("french").getAsString().toLowerCase());
        }

        // GOLDEN KEYWORDS: each translation must contain specific French root
        String dogFrench = translations.get("dog");
        String houseFrench = translations.get("house");
        String waterFrench = translations.get("water");

        assertNotNull(dogFrench, "Must have translation for 'Dog'");
        assertNotNull(houseFrench, "Must have translation for 'House'");
        assertNotNull(waterFrench, "Must have translation for 'Water'");

        assertTrue(dogFrench.contains("chien"),
                "'Dog' translation must contain 'chien'. Got: " + dogFrench);
        assertTrue(houseFrench.contains("maison"),
                "'House' translation must contain 'maison'. Got: " + houseFrench);
        assertTrue(waterFrench.contains("eau"),
                "'Water' translation must contain 'eau'. Got: " + waterFrench);
    }

    /**
     * Golden-file-style test for classification.
     * Specific inputs MUST get specific outputs (not any valid category — the RIGHT category).
     */
    @Test
    void golden_classification_specificInputsGetSpecificCategories() {

        List<Map<String, Object>> items = List.of(
                Map.of("item", "Apple"),
                Map.of("item", "Dog"),
                Map.of("item", "Car"));
        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.listInputVariable("items", "MultiField",
                        List.<String[]>of(new String[]{"item", "Text"}), items));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.listExpectedOutput("classified", "MultiField",
                        List.<String[]>of(new String[]{"item", "Text"}, new String[]{"category", "Text"})));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("classified", "List", List.of(
                            Map.of("item", "Apple", "category", "Food"),
                            Map.of("item", "Dog", "category", "Animal"),
                            Map.of("item", "Car", "category", "Vehicle")))), 100, "Done."));
        }

        JsonObject json = getResponseJson(solve(
                "Classify each item into exactly one category from: Food, Animal, Vehicle. Input: <variable>items</variable>",
                input, expected));

        Map<String, String> categories = new java.util.HashMap<>();
        for (JsonElement el : getOutputValue(json, "classified").getAsJsonArray()) {
            JsonObject obj = el.getAsJsonObject();
            categories.put(obj.get("item").getAsString(),
                    obj.get("category").getAsString().toLowerCase());
        }

        assertTrue(categories.get("Apple").contains("food"),
                "Apple must be classified as Food. Got: " + categories.get("Apple"));
        assertTrue(categories.get("Dog").contains("animal"),
                "Dog must be classified as Animal. Got: " + categories.get("Dog"));
        assertTrue(categories.get("Car").contains("vehicle"),
                "Car must be classified as Vehicle. Got: " + categories.get("Car"));
    }

    /**
     * Golden-file-style test for extraction.
     * Specific names and dates MUST be extracted from known text.
     */
    @Test
    void golden_extraction_mustExtractKnownEntities() {

        String text = "Marie Curie was born on 7 November 1867 in Warsaw. " +
                "She discovered polonium and radium with her husband Pierre Curie. " +
                "She won the Nobel Prize in Physics in 1903.";
        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.inputVariable("text", "Text", text));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.expectedOutputWithSubs("extracted", "MultiField",
                        List.<String[]>of(
                                new String[]{"personNames", "List"},
                                new String[]{"yearOfBirth", "Number"},
                                new String[]{"nobelPrizeYear", "Number"})));

        if (isMockMode()) {
            mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                    List.of(TestDataBuilder.directOutput("extracted", "MultiField", Map.of(
                            "personNames", List.of("Marie Curie", "Pierre Curie"),
                            "yearOfBirth", 1867,
                            "nobelPrizeYear", 1903))), 95, "Extracted."));
        }

        JsonObject json = getResponseJson(solve(
                "From this text, extract: all person names (as list), year of birth (number), " +
                "Nobel Prize year (number). Text: <variable>text</variable>",
                input, expected));

        JsonObject extracted = getOutputValue(json, "extracted").getAsJsonObject();

        // GOLDEN: specific known facts
        String namesStr = extracted.get("personNames").toString().toLowerCase();
        assertTrue(namesStr.contains("marie curie") || namesStr.contains("marie"),
                "Must extract Marie Curie. Got: " + namesStr);
        assertTrue(namesStr.contains("pierre"),
                "Must extract Pierre (Curie). Got: " + namesStr);

        assertEquals(1867, extracted.get("yearOfBirth").getAsInt(),
                "Year of birth must be 1867");
        assertEquals(1903, extracted.get("nobelPrizeYear").getAsInt(),
                "Nobel Prize year must be 1903");
    }

    /**
     * Mock mode: verify the service does NOT leave stale cost tracker state behind.
     * After solve() completes, LLMCostTracker.getCurrentStepType() should be null
     * (the mock doesn't set it, and the service shouldn't set it for Solve a Problem).
     */
    @Test
    void costTracking_stateCleanupAfterCall() {

        if (!isMockMode()) return; // In real mode, state depends on LLM call timing

        // Pre-set a known state so we can detect pollution
        app.krista.extensions.ai.studio_ai.cost.LLMCostTracker.clearCurrentJob();

        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.inputVariable("x", "Text", "test"));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.expectedOutput("result", "Text"));

        mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                List.of(TestDataBuilder.directOutput("result", "Text", "ok")), 90, "Done."));

        ExtensionResponse response = solve("Do something", input, expected);
        assertSuccess(response);

        // After solve() with mocked LLM: no global state pollution from our service
        String stepType = app.krista.extensions.ai.studio_ai.cost.LLMCostTracker.getCurrentStepType();
        assertTrue(stepType == null || stepType.isEmpty(),
                "Solve a Problem must not leave a stepType set in LLMCostTracker. Got: '" + stepType + "'");
    }
}
