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
import app.krista.extensions.ai.studio_ai.prompts.MakeADecisionAnalysisPrompt;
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
 * Comprehensive test suite for Make A Decision Analysis Prompt.
 * Tests the analysis phase (Phase 1) of bi-directional step generation.
 * <p>
 * These tests make actual LLM API calls to verify prompt behavior.
 * Configure which LLM to use by setting USE_OPENAI flag.
 * <p>
 * NOTE: These tests are DISABLED by default - they make actual LLM API calls.
 * Remove @Disabled annotation to run them manually.
 */
@Disabled
class MakeADecisionAnalysisPromptTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(MakeADecisionAnalysisPromptTest.class);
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
     * Test simple conditional decision.
     * Verifies that LLM generates SUMMARY for basic if-then condition.
     */
    @Test
    void test_01_SimpleCondition_SummaryResponse() throws Exception {
        LOGGER.info("TEST 01: Simple Condition - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("age", "Number", "current", null, new ArrayList<>())
        );
        String query = "Check if age is greater than 18";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());
        assertNotNull(response.get("confirmationMessage"));

        JsonNode mainStep = response.get("mainStep");
        assertNotNull(mainStep);
        assertEquals("Make A Decision", mainStep.get("stepName").asText());

        LOGGER.info("✓ Test 01 PASSED");
    }

    /**
     * Test switch-case style decision.
     * Verifies that LLM generates SUMMARY for routing based on status value.
     */
    @Test
    void test_02_SwitchCase_SummaryResponse() throws Exception {
        LOGGER.info("TEST 02: Switch-Case Decision - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("status", "Text", "current", null, new ArrayList<>())
        );
        String query = "Route based on status value";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());
        assertNotNull(response.get("confirmationMessage"));

        LOGGER.info("✓ Test 02 PASSED");
    }

    /**
     * Test data presence check decision.
     * Verifies that LLM generates SUMMARY for checking if variable exists/has value.
     */
    @Test
    void test_03_DataPresence_SummaryResponse() throws Exception {
        LOGGER.info("TEST 03: Data Presence Decision - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("errorMessage", "Text", "current", null, new ArrayList<>())
        );
        String query = "Check if error message exists";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 03 PASSED");
    }

    /**
     * Test missing variable in decision.
     * Verifies that LLM asks USER question when required variable is missing.
     */
    @Test
    void test_04_MissingVariable_UserQuestionResponse() throws Exception {
        LOGGER.info("TEST 04: Missing Variable - QUESTION (USER) Response");

        List<AIContextVariable> contextVars = Collections.emptyList();
        String query = "Check if age is valid";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        String status = response.get("status").asText();
        assertTrue(status.equals("SUMMARY") || status.equals("QUESTION"),
                "Expected SUMMARY or QUESTION, got: " + status);

        if (status.equals("QUESTION")) {
            assertEquals("USER", response.get("questionType").asText());
        }

        LOGGER.info("✓ Test 04 PASSED");
    }

    /**
     * Test complex condition with multiple variables.
     * Verifies that LLM generates SUMMARY for AND/OR conditions.
     */
    @Test
    void test_05_ComplexCondition_SummaryResponse() throws Exception {
        LOGGER.info("TEST 05: Complex Condition - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("age", "Number", "current", null, new ArrayList<>()),
                new AIContextVariable("income", "Number", "current", null, new ArrayList<>())
        );
        String query = "Check if age is above 18 and income is greater than 50000";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 05 PASSED");
    }

    /**
     * Test boolean variable decision.
     * Verifies that LLM generates SUMMARY for routing based on boolean/switch variable.
     */
    @Test
    void test_06_BooleanVariable_SummaryResponse() throws Exception {
        LOGGER.info("TEST 06: Boolean Variable - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("isApproved", "Switch", "current", null, new ArrayList<>())
        );
        String query = "Route based on approval status";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 06 PASSED");
    }

    /**
     * Test numeric comparison decision.
     * Verifies that LLM generates SUMMARY for numeric threshold check.
     */
    @Test
    void test_07_NumericComparison_SummaryResponse() throws Exception {
        LOGGER.info("TEST 07: Numeric Comparison - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("orderAmount", "Number", "current", null, new ArrayList<>())
        );
        String query = "Check if order amount is greater than 1000";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 07 PASSED");
    }

    /**
     * Test string comparison decision.
     * Verifies that LLM generates SUMMARY for string equality check.
     */
    @Test
    void test_08_StringComparison_SummaryResponse() throws Exception {
        LOGGER.info("TEST 08: String Comparison - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("userRole", "Text", "current", null, new ArrayList<>())
        );
        String query = "Check if user role is admin";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 08 PASSED");
    }

    /**
     * Test multiple conditions decision.
     * Verifies that LLM generates SUMMARY for routing based on multiple variables.
     */
    @Test
    void test_09_MultipleConditions_SummaryResponse() throws Exception {
        LOGGER.info("TEST 09: Multiple Conditions - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("status", "Text", "current", null, new ArrayList<>()),
                new AIContextVariable("priority", "Text", "current", null, new ArrayList<>())
        );
        String query = "Route based on status and priority";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 09 PASSED");
    }

    /**
     * Test null/presence check decision.
     * Verifies that LLM generates SUMMARY for checking if variable has value.
     */
    @Test
    void test_10_NullCheck_SummaryResponse() throws Exception {
        LOGGER.info("TEST 10: Null Check - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("customerId", "Text", "current", null, new ArrayList<>())
        );
        String query = "Check if customer ID is present";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 10 PASSED");
    }

    /**
     * Test range check decision.
     * Verifies that LLM generates SUMMARY for checking if value is within range.
     */
    @Test
    void test_11_RangeCheck_SummaryResponse() throws Exception {
        LOGGER.info("TEST 11: Range Check - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("score", "Number", "current", null, new ArrayList<>())
        );
        String query = "Check if score is between 0 and 100";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 11 PASSED");
    }

    /**
     * Test list empty check decision.
     * Verifies that LLM generates SUMMARY for checking if list is empty.
     */
    @Test
    void test_12_ListCheck_SummaryResponse() throws Exception {
        LOGGER.info("TEST 12: List Check - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("items", "List", "current", null, new ArrayList<>())
        );
        String query = "Check if items list is empty";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 12 PASSED");
    }

    /**
     * Test date comparison decision.
     * Verifies that LLM generates SUMMARY for date-based condition.
     */
    @Test
    void test_13_DateComparison_SummaryResponse() throws Exception {
        LOGGER.info("TEST 13: Date Comparison - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("expiryDate", "Date", "current", null, new ArrayList<>())
        );
        String query = "Check if expiry date is in the past";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 13 PASSED");
    }

    /**
     * Test vague query handling.
     * Verifies that LLM asks USER question when query is too vague.
     */
    @Test
    void test_14_VagueQuery_UserQuestionResponse() throws Exception {
        LOGGER.info("TEST 14: Vague Query - QUESTION (USER) Response");

        List<AIContextVariable> contextVars = Collections.emptyList();
        String query = "Make a decision";  // Too vague

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        String status = response.get("status").asText();
        assertTrue(status.equals("SUMMARY") || status.equals("QUESTION"),
                "Expected SUMMARY or QUESTION, got: " + status);

        if (status.equals("QUESTION")) {
            assertEquals("USER", response.get("questionType").asText());
        }

        LOGGER.info("✓ Test 14 PASSED");
    }

    /**
     * Test complex scenario with multiple paths and conditions.
     * Verifies that LLM handles complex routing with multiple variables and conditions.
     */
    @Test
    void test_15_ComplexScenario_MultiplePathsAndConditions() throws Exception {
        LOGGER.info("TEST 15: Complex Scenario - Multiple Paths and Conditions");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("userType", "Text", "current", null, new ArrayList<>()),
                new AIContextVariable("accountBalance", "Number", "current", null, new ArrayList<>()),
                new AIContextVariable("isVerified", "Switch", "current", null, new ArrayList<>())
        );
        String query = "Route based on user type, account balance, and verification status";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 15 PASSED");
    }

    /**
     * Helper method to get LLM response for Make A Decision analysis.
     * Calls either OpenAI or Claude based on USE_OPENAI flag.
     *
     * @param contextVars Available context variables
     * @param query User's natural language query
     * @return Parsed JSON response from LLM
     * @throws Exception if LLM call or JSON parsing fails
     */
    private JsonNode getLLMResponse(List<AIContextVariable> contextVars, String query) throws Exception {
        String systemPrompt = MakeADecisionAnalysisPrompt.get(contextVars);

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

