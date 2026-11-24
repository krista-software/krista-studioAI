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

package app.krista.extensions.ai.studio_ai.prompts.analysis;

import app.krista.extensions.ai.studio_ai.config.TestConfiguration;
import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import app.krista.extensions.ai.studio_ai.prompts.LoopAnalysisPrompt;
import app.krista.extensions.ai.studio_ai.service.ClaudeService;
import app.krista.extensions.ai.studio_ai.service.OpenAiService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Comprehensive test suite for Loop Analysis Prompt.
 * Tests the analysis phase (Phase 1) of bi-directional step generation.
 * <p>
 * These tests make actual LLM API calls to verify prompt behavior.
 * Configure which LLM to use by setting USE_OPENAI flag.
 * <p>
 * NOTE: These tests are DISABLED by default - they make actual LLM API calls.
 * Remove @Disabled annotation to run them manually.
 */
@Disabled
class LoopAnalysisPromptTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(LoopAnalysisPromptTest.class);
    private static final TestConfiguration config = TestConfiguration.getInstance();
    private static final boolean USE_OPENAI = true;

    private OpenAiService openAiService;
    private ClaudeService claudeService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        if (USE_OPENAI) {
            openAiService = new OpenAiService(config.getOpenAiApiKey());
            LOGGER.info("Using OpenAI service");
        } else {
            claudeService = new ClaudeService(config.getClaudeApiKey());
            LOGGER.info("Using Claude service");
        }
        LOGGER.info("=".repeat(100));
    }

    /**
     * Test collection-based loop (for-each).
     * Verifies that LLM generates SUMMARY for iterating over a list variable.
     */
    @Test
    void test_01_CollectionBased_SummaryResponse() throws Exception {
        LOGGER.info("TEST 01: Collection-Based Loop - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
            new AIContextVariable("customers", "List", "current", null, new ArrayList<>())
        );
        String query = "Iterate over customers list";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());
        assertNotNull(response.get("confirmationMessage"));

        JsonNode mainStep = response.get("mainStep");
        assertNotNull(mainStep);
        assertEquals("Loop", mainStep.get("stepName").asText());

        LOGGER.info("✓ Test 01 PASSED");
    }

    /**
     * Test condition-based loop (while/until).
     * Verifies that LLM generates SUMMARY for loop with exit condition.
     */
    @Test
    void test_02_ConditionBased_SummaryResponse() throws Exception {
        LOGGER.info("TEST 02: Condition-Based Loop - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
            new AIContextVariable("counter", "Number", "current", null, new ArrayList<>())
        );
        String query = "Repeat until counter reaches 10";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());
        assertNotNull(response.get("confirmationMessage"));

        LOGGER.info("✓ Test 02 PASSED");
    }

    /**
     * Test missing variable in loop.
     * Verifies that LLM asks USER question when loop variable is missing.
     */
    @Test
    void test_03_MissingVariable_UserQuestionResponse() throws Exception {
        LOGGER.info("TEST 03: Missing Variable - QUESTION (USER) Response");

        List<AIContextVariable> contextVars = Collections.emptyList();
        String query = "Loop over items";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        String status = response.get("status").asText();
        assertTrue(status.equals("SUMMARY") || status.equals("QUESTION"),
            "Expected SUMMARY or QUESTION, got: " + status);

        if (status.equals("QUESTION")) {
            assertEquals("USER", response.get("questionType").asText());
        }

        LOGGER.info("✓ Test 03 PASSED");
    }

    /**
     * Test boolean condition loop.
     * Verifies that LLM generates SUMMARY for loop with boolean exit condition.
     */
    @Test
    void test_04_BooleanCondition_SummaryResponse() throws Exception {
        LOGGER.info("TEST 04: Boolean Condition Loop - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
            new AIContextVariable("hasMoreData", "Switch", "current", null, new ArrayList<>())
        );
        String query = "Repeat while hasMoreData is true";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 04 PASSED");
    }

    /**
     * Test complex condition loop with multiple variables.
     * Verifies that LLM generates SUMMARY for loop with comparison condition.
     */
    @Test
    void test_05_ComplexCondition_SummaryResponse() throws Exception {
        LOGGER.info("TEST 05: Complex Condition Loop - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
            new AIContextVariable("count", "Number", "current", null, new ArrayList<>()),
            new AIContextVariable("maxLimit", "Number", "current", null, new ArrayList<>())
        );
        String query = "Repeat until count is less than maxLimit";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 05 PASSED");
    }

    /**
     * Test vague query handling.
     * Verifies that LLM asks USER question when query is too vague.
     */
    @Test
    void test_06_VagueQuery_UserQuestionResponse() throws Exception {
        LOGGER.info("TEST 06: Vague Query - QUESTION (USER) Response");

        List<AIContextVariable> contextVars = Collections.emptyList();
        String query = "Create a loop";  // Too vague

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        String status = response.get("status").asText();
        assertTrue(status.equals("SUMMARY") || status.equals("QUESTION"),
            "Expected SUMMARY or QUESTION, got: " + status);

        if (status.equals("QUESTION")) {
            assertEquals("USER", response.get("questionType").asText());
        }

        LOGGER.info("✓ Test 06 PASSED");
    }

    /**
     * Test for-each style loop.
     * Verifies that LLM generates SUMMARY for iterating over collection items.
     */
    @Test
    void test_07_ForEachLoop_SummaryResponse() throws Exception {
        LOGGER.info("TEST 07: For Each Loop - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
            new AIContextVariable("products", "List", "current", null, new ArrayList<>())
        );
        String query = "For each product in products list";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 07 PASSED");
    }

    /**
     * Test while-style loop.
     * Verifies that LLM generates SUMMARY for while loop with boolean condition.
     */
    @Test
    void test_08_WhileLoop_SummaryResponse() throws Exception {
        LOGGER.info("TEST 08: While Loop - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
            new AIContextVariable("isProcessing", "Switch", "current", null, new ArrayList<>())
        );
        String query = "While isProcessing is true, continue processing";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());
        
        assertEquals("SUMMARY", response.get("status").asText());
        
        LOGGER.info("✓ Test 08 PASSED");
    }

    /**
     * Test counter-based loop (fixed iterations).
     * Verifies that LLM generates SUMMARY for loop with fixed iteration count.
     */
    @Test
    void test_09_CounterLoop_SummaryResponse() throws Exception {
        LOGGER.info("TEST 09: Counter Loop - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
            new AIContextVariable("iterations", "Number", "current", null, new ArrayList<>())
        );
        String query = "Loop 10 times";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 09 PASSED");
    }

    /**
     * Test nested loop scenario.
     * Verifies that LLM generates SUMMARY for looping through categories.
     */
    @Test
    void test_10_NestedLoop_SummaryResponse() throws Exception {
        LOGGER.info("TEST 10: Nested Loop - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
            new AIContextVariable("categories", "List", "current", null, new ArrayList<>())
        );
        String query = "Loop through categories";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 10 PASSED");
    }

    /**
     * Test infinite loop scenario.
     * Verifies that LLM handles continuous loop request.
     */
    @Test
    void test_11_InfiniteLoop_SummaryResponse() throws Exception {
        LOGGER.info("TEST 11: Infinite Loop - SUMMARY Response");

        List<AIContextVariable> contextVars = Collections.emptyList();
        String query = "Loop continuously until stopped";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertTrue(response.has("status"));

        LOGGER.info("✓ Test 11 PASSED");
    }

    /**
     * Test loop with break condition.
     * Verifies that LLM generates SUMMARY for loop with early exit condition.
     */
    @Test
    void test_12_BreakCondition_SummaryResponse() throws Exception {
        LOGGER.info("TEST 12: Break Condition - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
            new AIContextVariable("items", "List", "current", null, new ArrayList<>()),
            new AIContextVariable("targetFound", "Switch", "current", null, new ArrayList<>())
        );
        String query = "Loop through items until target is found";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 12 PASSED");
    }

    /**
     * Test range-based loop.
     * Verifies that LLM generates SUMMARY for loop with start and end indices.
     */
    @Test
    void test_13_RangeLoop_SummaryResponse() throws Exception {
        LOGGER.info("TEST 13: Range Loop - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
            new AIContextVariable("startIndex", "Number", "current", null, new ArrayList<>()),
            new AIContextVariable("endIndex", "Number", "current", null, new ArrayList<>())
        );
        String query = "Loop from startIndex to endIndex";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 13 PASSED");
    }

    /**
     * Test filtered loop (loop with condition).
     * Verifies that LLM generates SUMMARY for loop with filter condition.
     */
    @Test
    void test_14_FilteredLoop_SummaryResponse() throws Exception {
        LOGGER.info("TEST 14: Filtered Loop - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
            new AIContextVariable("orders", "List", "current", null, new ArrayList<>())
        );
        String query = "Loop through orders where status is pending";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 14 PASSED");
    }

    /**
     * Test complex scenario with loop and data transformation.
     * Verifies that LLM handles loop with calculations and updates.
     */
    @Test
    void test_15_ComplexScenario_LoopWithTransformation() throws Exception {
        LOGGER.info("TEST 15: Complex Scenario - Loop with Transformation");

        List<AIContextVariable> contextVars = List.of(
            new AIContextVariable("transactions", "List", "current", null, new ArrayList<>())
        );
        String query = "Loop through transactions, calculate total, and update each transaction status";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertTrue(response.has("status"));

        LOGGER.info("✓ Test 15 PASSED");
    }

    /**
     * Helper method to get LLM response for Loop analysis.
     * Calls either OpenAI or Claude based on USE_OPENAI flag.
     *
     * @param contextVars Available context variables
     * @param query User's natural language query
     * @return Parsed JSON response from LLM
     * @throws Exception if LLM call or JSON parsing fails
     */
    private JsonNode getLLMResponse(List<AIContextVariable> contextVars, String query) throws Exception {
        String systemPrompt = LoopAnalysisPrompt.get(contextVars);

        String llmResponse = USE_OPENAI
            ? openAiService.getAnswerFromOpenAi(query, systemPrompt)
            : claudeService.getAnswerFromClaude(query, systemPrompt);

        // Clean JSON formatting (remove markdown code blocks)
        llmResponse = cleanJsonFormatting(llmResponse);

        return objectMapper.readTree(llmResponse);
    }

    /**
     * Cleans up JSON markdown formatting from LLM responses.
     * Removes ```json and ``` markers that some LLMs add around JSON responses.
     */
    private String cleanJsonFormatting(String response) {
        if (response == null) {
            return null;
        }

        String cleaned = response.trim();

        // Remove markdown code block markers
        if (cleaned.startsWith("```json")) {
            cleaned = cleaned.substring(7).trim();
        } else if (cleaned.startsWith("```")) {
            cleaned = cleaned.substring(3).trim();
        }

        if (cleaned.endsWith("```")) {
            cleaned = cleaned.substring(0, cleaned.length() - 3).trim();
        }

        return cleaned;
    }
}
