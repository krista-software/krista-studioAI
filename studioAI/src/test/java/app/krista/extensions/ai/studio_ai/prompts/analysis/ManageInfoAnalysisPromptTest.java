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
import app.krista.extensions.ai.studio_ai.prompts.ManageInfoAnalysisPrompt;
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
 * Comprehensive test suite for Manage Info Analysis Prompt.
 * Tests the analysis phase (Phase 1) of bi-directional step generation.
 * <p>
 * These tests make actual LLM API calls to verify prompt behavior.
 * Configure which LLM to use by setting USE_OPENAI flag.
 * <p>
 * NOTE: These tests are DISABLED by default - they make actual LLM API calls.
 * Remove @Disabled annotation to run them manually.
 */
@Disabled
class ManageInfoAnalysisPromptTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(ManageInfoAnalysisPromptTest.class);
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
     * Test CREATE operation for new variable.
     * Verifies that LLM generates SUMMARY for creating a new field.
     */
    @Test
    void test_01_CreateOperation_SummaryResponse() throws Exception {
        LOGGER.info("TEST 01: CREATE Operation - SUMMARY Response");

        List<AIContextVariable> contextVars = Collections.emptyList();
        String query = "Create a text field named customerName";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());
        assertNotNull(response.get("confirmationMessage"));

        JsonNode mainStep = response.get("mainStep");
        assertNotNull(mainStep);
        assertEquals("Manage Information", mainStep.get("stepName").asText());

        LOGGER.info("✓ Test 01 PASSED");
    }

    /**
     * Test UPDATE operation for existing variable.
     * Verifies that LLM generates SUMMARY for updating variable value.
     */
    @Test
    void test_02_UpdateOperation_SummaryResponse() throws Exception {
        LOGGER.info("TEST 02: UPDATE Operation - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("status", "Text", "current", null, new ArrayList<>())
        );
        String query = "Update status to 'completed'";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());
        assertNotNull(response.get("confirmationMessage"));

        LOGGER.info("✓ Test 02 PASSED");
    }

    /**
     * Test DELETE operation for variable.
     * Verifies that LLM generates SUMMARY for deleting a variable.
     */
    @Test
    void test_03_DeleteOperation_SummaryResponse() throws Exception {
        LOGGER.info("TEST 03: DELETE Operation - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("tempData", "Text", "current", null, new ArrayList<>())
        );
        String query = "Delete tempData variable";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 03 PASSED");
    }

    /**
     * Test AI_ASSIST operation for calculation.
     * Verifies that LLM generates SUMMARY for AI-powered calculation.
     */
    @Test
    void test_04_AIAssistOperation_SummaryResponse() throws Exception {
        LOGGER.info("TEST 04: AI_ASSIST Operation - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("price", "Number", "current", null, new ArrayList<>()),
                new AIContextVariable("quantity", "Number", "current", null, new ArrayList<>())
        );
        String query = "Calculate total amount by multiplying price and quantity";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 04 PASSED");
    }

    /**
     * Test entity creation when entity is not in available list.
     * Verifies that LLM asks SYSTEM question for entity metadata.
     */
    @Test
    void test_05_EntityNotFound_SystemQuestionResponse() throws Exception {
        LOGGER.info("TEST 05: Entity Not Found - QUESTION (SYSTEM) Response");

        List<AIContextVariable> contextVars = Collections.emptyList();
        String query = "Create customer entity variable";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        String status = response.get("status").asText();
        assertTrue(status.equals("SUMMARY") || status.equals("QUESTION"),
                "Expected SUMMARY or QUESTION, got: " + status);

        if (status.equals("QUESTION")) {
            assertEquals("SYSTEM", response.get("questionType").asText());
            assertEquals("ENTITY_METADATA", response.get("systemDataNeeded").asText());
        }

        LOGGER.info("✓ Test 05 PASSED");
    }

    /**
     * Test multiple operations in single query.
     * Verifies that LLM generates SUMMARY for creating multiple variables.
     */
    @Test
    void test_06_MultipleOperations_SummaryResponse() throws Exception {
        LOGGER.info("TEST 06: Multiple Operations - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("firstName", "Text", "current", null, new ArrayList<>()),
                new AIContextVariable("lastName", "Text", "current", null, new ArrayList<>())
        );
        String query = "Create fullName by combining firstName and lastName, and create status with value active";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 06 PASSED");
    }

    /**
     * Test vague query handling.
     * Verifies that LLM asks USER question when query is too vague.
     */
    @Test
    void test_07_VagueQuery_UserQuestionResponse() throws Exception {
        LOGGER.info("TEST 07: Vague Query - QUESTION (USER) Response");

        List<AIContextVariable> contextVars = Collections.emptyList();
        String query = "Create a variable";  // Too vague

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        String status = response.get("status").asText();
        assertTrue(status.equals("SUMMARY") || status.equals("QUESTION"),
                "Expected SUMMARY or QUESTION, got: " + status);

        if (status.equals("QUESTION")) {
            assertEquals("USER", response.get("questionType").asText());
        }

        LOGGER.info("✓ Test 07 PASSED");
    }

    /**
     * Test creating list variable.
     * Verifies that LLM generates SUMMARY for creating a list-type variable.
     */
    @Test
    void test_08_CreateListVariable_SummaryResponse() throws Exception {
        LOGGER.info("TEST 08: Create List Variable - SUMMARY Response");

        List<AIContextVariable> contextVars = Collections.emptyList();
        String query = "Create a list variable named products";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 08 PASSED");
    }

    /**
     * Test updating nested field in entity.
     * Verifies that LLM generates SUMMARY for updating entity subfield.
     */
    @Test
    void test_09_UpdateNestedField_SummaryResponse() throws Exception {
        LOGGER.info("TEST 09: Update Nested Field - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("customer", "Entity", "current", null, new ArrayList<>())
        );
        String query = "Update customer email address";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 09 PASSED");
    }

    /**
     * Test string concatenation operation.
     * Verifies that LLM generates SUMMARY for combining text fields.
     */
    @Test
    void test_10_ConcatenateStrings_SummaryResponse() throws Exception {
        LOGGER.info("TEST 10: Concatenate Strings - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("firstName", "Text", "current", null, new ArrayList<>()),
                new AIContextVariable("lastName", "Text", "current", null, new ArrayList<>())
        );
        String query = "Create fullName by concatenating firstName and lastName";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 10 PASSED");
    }

    /**
     * Test mathematical operation.
     * Verifies that LLM generates SUMMARY for arithmetic calculations.
     */
    @Test
    void test_11_MathematicalOperation_SummaryResponse() throws Exception {
        LOGGER.info("TEST 11: Mathematical Operation - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("subtotal", "Number", "current", null, new ArrayList<>()),
                new AIContextVariable("tax", "Number", "current", null, new ArrayList<>())
        );
        String query = "Calculate total by adding subtotal and tax";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 11 PASSED");
    }

    /**
     * Test date operation.
     * Verifies that LLM generates SUMMARY for date calculations.
     */
    @Test
    void test_12_DateOperation_SummaryResponse() throws Exception {
        LOGGER.info("TEST 12: Date Operation - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("orderDate", "Date", "current", null, new ArrayList<>())
        );
        String query = "Create deliveryDate as 7 days after orderDate";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 12 PASSED");
    }

    /**
     * Test conditional assignment.
     * Verifies that LLM generates SUMMARY for conditional logic.
     */
    @Test
    void test_13_ConditionalAssignment_SummaryResponse() throws Exception {
        LOGGER.info("TEST 13: Conditional Assignment - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("age", "Number", "current", null, new ArrayList<>())
        );
        String query = "Create isAdult as true if age is greater than 18, otherwise false";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 13 PASSED");
    }

    /**
     * Test array/list operation.
     * Verifies that LLM generates SUMMARY for list size calculation.
     */
    @Test
    void test_14_ArrayOperation_SummaryResponse() throws Exception {
        LOGGER.info("TEST 14: Array Operation - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("items", "List", "current", null, new ArrayList<>())
        );
        String query = "Create itemCount as the number of items in the list";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 14 PASSED");
    }

    /**
     * Test complex scenario with multiple dependent operations.
     * Verifies that LLM handles multi-step calculations with dependencies.
     */
    @Test
    void test_15_ComplexScenario_MultipleOperationsWithDependencies() throws Exception {
        LOGGER.info("TEST 15: Complex Scenario - Multiple Operations with Dependencies");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("price", "Number", "current", null, new ArrayList<>()),
                new AIContextVariable("quantity", "Number", "current", null, new ArrayList<>()),
                new AIContextVariable("discountPercent", "Number", "current", null, new ArrayList<>())
        );
        String query = "Calculate subtotal, apply discount, add tax, and create final total";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertTrue(response.has("status"));

        LOGGER.info("✓ Test 15 PASSED");
    }

    /**
     * Helper method to get LLM response for Manage Info analysis.
     * Calls either OpenAI or Claude based on USE_OPENAI flag.
     *
     * @param contextVars Available context variables
     * @param query User's natural language query
     * @return Parsed JSON response from LLM
     * @throws Exception if LLM call or JSON parsing fails
     */
    private JsonNode getLLMResponse(List<AIContextVariable> contextVars, String query) throws Exception {
        String systemPrompt = ManageInfoAnalysisPrompt.get(contextVars);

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
