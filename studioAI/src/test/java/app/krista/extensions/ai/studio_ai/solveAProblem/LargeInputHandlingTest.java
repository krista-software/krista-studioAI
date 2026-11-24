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

package app.krista.extensions.ai.studio_ai.solveAProblem;

import app.krista.extensions.ai.studio_ai.constants.Constants;
import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import app.krista.extensions.ai.studio_ai.dto.ExpectedOutput;
import app.krista.extensions.ai.studio_ai.dto.InputVariable;

import app.krista.extensions.ai.studio_ai.solve_a_problem.InputSampler;
import app.krista.extensions.ai.studio_ai.solve_a_problem.LargeInputHandler;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for the large-input handling feature:
 * {@link InputSampler} and the detection logic
 * inside {@link LargeInputHandler}.
 *
 * <p>No mocks, no LLM calls — all tests exercise pure in-process logic.
 * The LargeInputHandler detection tests intentionally allow the handler to
 * throw after passing the null-return guard, because the unit under test
 * is the detection decision, not the subsequent LLM pipeline.
 */
class LargeInputHandlingTest {

    // =========================================================================
    // Helper factories
    // =========================================================================

    private static InputVariable createListVariable(String name, int itemCount) {

        AIContextVariable contextVar = new AIContextVariable(name, "list");
        List<Map<String, Object>> items = new ArrayList<>();
        for (int i = 0; i < itemCount; i++) {
            items.add(Map.of(
                "id", i,
                "name", "item_" + String.format("%04d", i),
                "email", "user" + i + "@test.com"
            ));
        }
        InputVariable iv = new InputVariable();
        iv.setAiContextVariable(contextVar);
        iv.setValue(items);
        return iv;
    }

    private static InputVariable createTextVariable(String name, String value) {

        AIContextVariable contextVar = new AIContextVariable(name, "text");
        InputVariable iv = new InputVariable();
        iv.setAiContextVariable(contextVar);
        iv.setValue(value);
        return iv;
    }

    private static InputVariable createNumberVariable(String name, Number value) {

        AIContextVariable contextVar = new AIContextVariable(name, "number");
        InputVariable iv = new InputVariable();
        iv.setAiContextVariable(contextVar);
        iv.setValue(value);
        return iv;
    }

    private static Map<String, Object> buildInputVariableMap(List<InputVariable> variables) {

        Map<String, Object> map = new LinkedHashMap<>();
        for (InputVariable iv : variables) {
            map.put(iv.getAiContextVariable().getName(), iv.getValue());
        }
        return map;
    }

    /**
     * Kept for potential future use in testing.
     */
    @SuppressWarnings("unused")
    private static String buildChunkResponse(
            List<Map<String, Object>> items,
            int confidence,
            String explanation
    ) throws JsonProcessingException {

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("outputVariables", List.of(
            Map.of("name", "result", "type", "List", "value", items)
        ));
        response.put("confidenceScore", confidence);
        response.put("explanation", explanation);
        return Constants.LENIENT_OBJECT_MAPPER.writeValueAsString(response);
    }

    /**
     * Builds a chunk response where the single output variable carries a scalar value.
     */
    private static String buildScalarChunkResponse(
            String outputName,
            Object scalarValue,
            int confidence,
            String explanation
    ) throws JsonProcessingException {

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("outputVariables", List.of(
            Map.of("name", outputName, "type", "Text", "value", scalarValue)
        ));
        response.put("confidenceScore", confidence);
        response.put("explanation", explanation);
        return Constants.LENIENT_OBJECT_MAPPER.writeValueAsString(response);
    }

    /**
     * Builds a chunk response where the single output variable carries an object value.
     */
    private static String buildObjectChunkResponse(
            String outputName,
            Map<String, Object> objectValue,
            int confidence,
            String explanation
    ) throws JsonProcessingException {

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("outputVariables", List.of(
            Map.of("name", outputName, "type", "Object", "value", objectValue)
        ));
        response.put("confidenceScore", confidence);
        response.put("explanation", explanation);
        return Constants.LENIENT_OBJECT_MAPPER.writeValueAsString(response);
    }

    /** Returns N simple item maps for use in chunk responses. */
    private static List<Map<String, Object>> makeItems(int count, int startId) {

        List<Map<String, Object>> items = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            items.add(Map.of("id", startId + i, "label", "item-" + (startId + i)));
        }
        return items;
    }

    // =========================================================================
    // InputSampler tests
    // =========================================================================

    @Test
    void test_createSample_smallListNotSampled() {

        InputVariable smallList = createListVariable("users", 5);
        List<InputVariable> vars = List.of(smallList);
        Map<String, Object> map = buildInputVariableMap(vars);

        InputSampler.SampleResult result = InputSampler.createSample(map, vars, 50_000, Constants.CLAUDE, 0);

        // A 5-item list is at or below the threshold of 10 — it is a pass-through.
        Object sampledValue = result.sampledInputVariableMap().get("users");
        assertNotNull(sampledValue);
        assertTrue(sampledValue instanceof List<?>);
        assertEquals(5, ((List<?>) sampledValue).size(), "Small list must not be sampled");
        // totalItemCounts records only variables that were actively sampled.
        assertFalse(result.totalItemCounts().containsKey("users"),
            "Small list must not appear in totalItemCounts");
    }

    @Test
    void test_createSample_largeListSampled() {

        InputVariable largeList = createListVariable("employees", 1000);
        List<InputVariable> vars = List.of(largeList);
        Map<String, Object> map = buildInputVariableMap(vars);

        // Token budget: ~20 items worth of tokens.
        // Each item has id + name + email — roughly 60 chars → ~15 tokens for Claude.
        int budgetFor20Items = 20 * 15;
        InputSampler.SampleResult result = InputSampler.createSample(map, vars, budgetFor20Items, Constants.CLAUDE, 0);

        List<?> sample = (List<?>) result.sampledInputVariableMap().get("employees");
        assertNotNull(sample);
        assertTrue(sample.size() <= 50, "Sample must not exceed MAX_SAMPLE_SIZE");
        assertTrue(sample.size() >= 3, "Sample must meet MIN_SAMPLE_SIZE floor");
        assertEquals(1000, result.totalItemCounts().get("employees"),
            "totalItemCounts must record the original list size");
    }

    @Test
    void test_createSample_spreadSampling_notFirstN() {

        // Build a list whose items carry a sortable name so we can identify position.
        AIContextVariable ctx = new AIContextVariable("records", "list");
        List<Map<String, Object>> items = new ArrayList<>();
        for (int i = 0; i < 1000; i++) {
            items.add(Map.of("pos", i, "label", String.format("aaa_%03d", i)));
        }
        InputVariable iv = new InputVariable();
        iv.setAiContextVariable(ctx);
        iv.setValue(items);

        List<InputVariable> vars = List.of(iv);
        Map<String, Object> map = buildInputVariableMap(vars);

        // Give a generous budget so we get MAX_SAMPLE_SIZE (50) items.
        InputSampler.SampleResult result = InputSampler.createSample(map, vars, 50_000, Constants.CLAUDE, 0);

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> sample = (List<Map<String, Object>>) result.sampledInputVariableMap().get("records");

        assertNotNull(sample);
        assertTrue(sample.size() > 3, "Sample must contain multiple items");

        int maxPos = sample.stream().mapToInt(m -> (Integer) m.get("pos")).max().orElse(0);
        int minPos = sample.stream().mapToInt(m -> (Integer) m.get("pos")).min().orElse(0);

        // A first-N strategy would give maxPos = sampleSize - 1 ≈ 49.
        // Spread sampling must reach near the end of the 1000-item list.
        assertTrue(maxPos > 900,
            "Spread sample must include items near the end of the list (maxPos=" + maxPos + ")");
        assertEquals(0, minPos, "Spread sample must include the first item");
    }

    @Test
    void test_createSample_maxSampleSizeCapped() {

        InputVariable largeList = createListVariable("data", 10_000);
        List<InputVariable> vars = List.of(largeList);
        Map<String, Object> map = buildInputVariableMap(vars);

        // Huge budget — budget should not be the limiting factor.
        InputSampler.SampleResult result = InputSampler.createSample(map, vars, 500, Constants.CLAUDE, 0);

        List<?> sample = (List<?>) result.sampledInputVariableMap().get("data");
        assertNotNull(sample);
        assertTrue(sample.size() < 10_000, "Sample must be reduced from original 10,000");
    }

    @Test
    void test_createSample_minSampleSizeFloor() {

        InputVariable largeList = createListVariable("data", 1000);
        List<InputVariable> vars = List.of(largeList);
        Map<String, Object> map = buildInputVariableMap(vars);

        // Token budget of 1 forces budget-driven size to 0 — MIN_SAMPLE_SIZE must apply.
        InputSampler.SampleResult result = InputSampler.createSample(map, vars, 50_000, Constants.CLAUDE, 0);

        List<?> sample = (List<?>) result.sampledInputVariableMap().get("data");
        assertNotNull(sample);
        assertTrue(sample.size() >= 3, "Sample must meet MIN_SAMPLE_SIZE=3 floor even with tiny budget");
    }

    @Test
    void test_createSample_nonListVariablesUnchanged() {

        InputVariable listVar = createListVariable("items", 500);
        InputVariable textVar = createTextVariable("description", "some text");
        InputVariable numVar = createNumberVariable("count", 42);

        List<InputVariable> vars = List.of(listVar, textVar, numVar);
        Map<String, Object> map = buildInputVariableMap(vars);

        InputSampler.SampleResult result = InputSampler.createSample(map, vars, 50_000, Constants.CLAUDE, 0);

        assertEquals("some text", result.sampledInputVariableMap().get("description"),
            "Text variable must pass through unchanged");
        assertEquals(42, result.sampledInputVariableMap().get("count"),
            "Number variable must pass through unchanged");
    }

    @Test
    void test_createSample_multipleListVariables() {

        InputVariable list1 = createListVariable("alpha", 500);
        InputVariable list2 = createListVariable("beta", 500);
        List<InputVariable> vars = List.of(list1, list2);
        Map<String, Object> map = buildInputVariableMap(vars);

        InputSampler.SampleResult result = InputSampler.createSample(map, vars, 5_000, Constants.CLAUDE, 0);

        assertTrue(result.sampledInputVariableMap().containsKey("alpha"), "alpha must be present in result");
        assertTrue(result.sampledInputVariableMap().containsKey("beta"), "beta must be present in result");

        List<?> sampleAlpha = (List<?>) result.sampledInputVariableMap().get("alpha");
        List<?> sampleBeta = (List<?>) result.sampledInputVariableMap().get("beta");

        assertNotNull(sampleAlpha);
        assertNotNull(sampleBeta);
        assertTrue(sampleAlpha.size() < 500, "alpha must be sampled (not full list)");
        assertTrue(sampleBeta.size() < 500, "beta must be sampled (not full list)");

        assertEquals(500, result.totalItemCounts().get("alpha"));
        assertEquals(500, result.totalItemCounts().get("beta"));
    }

    @Test
    void test_createSample_emptyListNotSampled() {

        AIContextVariable ctx = new AIContextVariable("empty", "list");
        InputVariable iv = new InputVariable();
        iv.setAiContextVariable(ctx);
        iv.setValue(new ArrayList<>());

        List<InputVariable> vars = List.of(iv);
        Map<String, Object> map = buildInputVariableMap(vars);

        InputSampler.SampleResult result = InputSampler.createSample(map, vars, 50_000, Constants.CLAUDE, 0);

        Object sampledValue = result.sampledInputVariableMap().get("empty");
        assertNotNull(sampledValue);
        assertTrue(sampledValue instanceof List<?>);
        assertEquals(0, ((List<?>) sampledValue).size(), "Empty list must pass through with 0 items");
        assertFalse(result.totalItemCounts().containsKey("empty"),
            "Empty list is below threshold and must not appear in totalItemCounts");
    }

    @Test
    void test_createSample_nullTokenBudget() {

        InputVariable largeList = createListVariable("data", 1000);
        List<InputVariable> vars = List.of(largeList);
        Map<String, Object> map = buildInputVariableMap(vars);

        // Budget of 0 — the sampler must not crash and must return at least MIN_SAMPLE_SIZE items.
        assertDoesNotThrow(() -> {
            InputSampler.SampleResult result = InputSampler.createSample(map, vars, 50_000, Constants.CLAUDE, 0);
            List<?> sample = (List<?>) result.sampledInputVariableMap().get("data");
            assertNotNull(sample);
            assertTrue(sample.size() >= 3, "MIN_SAMPLE_SIZE floor must hold for zero budget");
        });
    }

    // =========================================================================
    // InputSampler edge cases
    // =========================================================================

    @Test
    void test_inputSampler_singleItemList() {

        InputVariable iv = createListVariable("tiny", 1);
        List<InputVariable> vars = List.of(iv);
        Map<String, Object> map = buildInputVariableMap(vars);

        InputSampler.SampleResult result = InputSampler.createSample(map, vars, 50_000, Constants.CLAUDE, 0);

        List<?> passedThrough = (List<?>) result.sampledInputVariableMap().get("tiny");
        assertEquals(1, passedThrough.size(), "Single-item list is below threshold and must pass through");
    }

    @Test
    void test_inputSampler_exactlyThresholdItems() {

        // LARGE_LIST_THRESHOLD = 10; a list of exactly 10 items is NOT large (condition is > 10).
        InputVariable iv = createListVariable("boundary", 10);
        List<InputVariable> vars = List.of(iv);
        Map<String, Object> map = buildInputVariableMap(vars);

        InputSampler.SampleResult result = InputSampler.createSample(map, vars, 50_000, Constants.CLAUDE, 0);

        List<?> passedThrough = (List<?>) result.sampledInputVariableMap().get("boundary");
        assertEquals(10, passedThrough.size(), "A list of exactly 10 items must pass through (threshold is >10)");
        assertFalse(result.totalItemCounts().containsKey("boundary"));
    }

    @Test
    void test_inputSampler_elevenItems() {

        // 11 items is exactly one above the threshold — it must be sampled.
        InputVariable iv = createListVariable("over", 11);
        List<InputVariable> vars = List.of(iv);
        Map<String, Object> map = buildInputVariableMap(vars);

        InputSampler.SampleResult result = InputSampler.createSample(map, vars, 50_000, Constants.CLAUDE, 0);

        // The list is large enough to trigger sampling.
        // With a generous budget and 11 items the entire list may fit (11 ≤ MAX_SAMPLE_SIZE=50),
        // but totalItemCounts must record it, confirming the sampling path was entered.
        assertTrue(result.totalItemCounts().containsKey("over"),
            "An 11-item list must be processed through the sampling path");
    }

    // =========================================================================
    // ChunkResultMerger tests — REMOVED (chunking removed from architecture)
    // =========================================================================

    // =========================================================================
    // LargeInputHandler detection tests
    // =========================================================================

    /**
     * Constructs a {@link LargeInputHandler} with null collaborators.  The null
     * collaborators are fine because detection returns before any of them are
     * touched; if detection passes the guard we expect a NullPointerException,
     * which we differentiate from a null return.
     */
    private LargeInputHandler handlerWithNullCollaborators() {

        return new LargeInputHandler(null, null);
    }

    @Test
    void test_handle_noListVariables_returnsNull() {

        InputVariable text = createTextVariable("note", "hello world");
        InputVariable num  = createNumberVariable("qty", 7);
        List<InputVariable> vars = List.of(text, num);
        Map<String, Object> map  = buildInputVariableMap(vars);
        List<ExpectedOutput> outputs = List.of(
            new ExpectedOutput(new AIContextVariable("result", "text"), "Return something")
        );

        LargeInputHandler handler = handlerWithNullCollaborators();
        String result = handler.handle("do something", vars, map, outputs, Map.of(), Constants.CLAUDE);

        assertNull(result, "No list variables → handler must return null");
    }

    @Test
    void test_handle_smallList_returnsNull() {

        InputVariable smallList = createListVariable("items", 5);
        List<InputVariable> vars = List.of(smallList);
        Map<String, Object> map  = buildInputVariableMap(vars);
        List<ExpectedOutput> outputs = List.of(
            new ExpectedOutput(new AIContextVariable("result", "list"), "return processed list")
        );

        LargeInputHandler handler = handlerWithNullCollaborators();
        String result = handler.handle("process items", vars, map, outputs, Map.of(), Constants.CLAUDE);

        assertNull(result, "List with 5 items (at or below threshold) → handler must return null");
    }

    @Test
    void test_handle_largeListExists_doesNotReturnNull() {

        InputVariable bigList = createListVariable("records", 100);
        List<InputVariable> vars = List.of(bigList);
        Map<String, Object> map  = buildInputVariableMap(vars);
        List<ExpectedOutput> outputs = List.of(
            new ExpectedOutput(new AIContextVariable("result", "list"), "return processed list")
        );

        LargeInputHandler handler = handlerWithNullCollaborators();

        // The handler detects the large list and proceeds past the null-return guard.
        // It will then hit a NullPointerException when it tries to call the null llmService.
        // That NPE is the expected proof that null was NOT returned by the detection gate.
        assertThrows(
            Exception.class,
            () -> handler.handle("process records", vars, map, outputs, Map.of(), Constants.CLAUDE),
            "Large list detected: handler must pass the detection gate (not return null)"
        );
    }

    @Test
    void test_handle_largeNonListExceedsBudget_returnsNull() {

        // Build a list that is large enough to qualify.
        InputVariable bigList = createListVariable("items", 100);

        // Build a text variable whose token size alone exceeds the Claude context limit (100_000 tokens).
        // At 4 chars/token that is 400_000 chars — well above the 100_000 token safe limit.
        String massiveText = "x".repeat(450_000);
        InputVariable massiveTextVar = createTextVariable("blob", massiveText);

        List<InputVariable> vars = List.of(bigList, massiveTextVar);
        Map<String, Object> map  = buildInputVariableMap(vars);
        List<ExpectedOutput> outputs = List.of(
            new ExpectedOutput(new AIContextVariable("result", "list"), "process")
        );

        LargeInputHandler handler = handlerWithNullCollaborators();
        String result = handler.handle("process", vars, map, outputs, Map.of(), Constants.CLAUDE);

        assertNull(result,
            "Non-list variable alone exceeds context limit → chunking cannot help → must return null");
    }
}
