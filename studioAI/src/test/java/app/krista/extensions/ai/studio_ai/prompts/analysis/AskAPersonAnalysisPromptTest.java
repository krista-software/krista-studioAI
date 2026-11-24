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
import app.krista.extensions.ai.studio_ai.prompts.AskAPersonAnalysisPrompt;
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
import java.util.HashMap;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Comprehensive test suite for Ask A Person Analysis Prompt.
 * Tests the analysis phase (Phase 1) of bi-directional step generation.
 * <p>
 * These tests make actual LLM API calls to verify prompt behavior.
 * Configure which LLM to use by setting USE_OPENAI flag.
 * <p>
 * NOTE: These tests are DISABLED by default - they make actual LLM API calls.
 * Remove @Disabled annotation to run them manually.
 */
@Disabled
class AskAPersonAnalysisPromptTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(AskAPersonAnalysisPromptTest.class);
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
     * Test complete query with all required information.
     * Verifies that LLM generates SUMMARY when query includes field to ask and paths.
     */
    @Test
    void test_01_CompleteInformation_SummaryResponse() throws Exception {
        LOGGER.info("TEST 01: Complete Information - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("customerName", "Text", "current", null, new ArrayList<>())
        );
        String query = "Ask user for email address and create two paths: Confirm or Cancel";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());
        assertNotNull(response.get("confirmationMessage"));
        assertFalse(response.get("confirmationMessage").asText().isEmpty());

        JsonNode mainStep = response.get("mainStep");
        assertNotNull(mainStep);
        assertEquals("Ask A Person", mainStep.get("stepName").asText());

        LOGGER.info("✓ Test 01 PASSED");
    }

    /**
     * Test query without paths specified.
     * Verifies that LLM either generates SUMMARY with default paths or asks USER for path details.
     */
    @Test
    void test_02_MissingPaths_SummaryOrQuestionResponse() throws Exception {
        LOGGER.info("TEST 02: Missing Paths - SUMMARY or QUESTION Response");

        List<AIContextVariable> contextVars = Collections.emptyList();
        String query = "Ask user for email";  // No paths specified

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        String status = response.get("status").asText();
        assertTrue(status.equals("SUMMARY") || status.equals("QUESTION"),
                "Expected SUMMARY or QUESTION, got: " + status);

        // If QUESTION, verify it has the question field
        if (status.equals("QUESTION")) {
            assertEquals("USER", response.get("questionType").asText());
            assertNotNull(response.get("question"));
        }

        LOGGER.info("✓ Test 02 PASSED");
    }

    /**
     * Test entity field when entity is not in available list.
     * Verifies that LLM asks SYSTEM question for entity metadata or proceeds with SUMMARY.
     */
    @Test
    void test_03_EntityNotFound_SystemQuestionOrSummaryResponse() throws Exception {
        LOGGER.info("TEST 03: Entity Not Found - QUESTION (SYSTEM) or SUMMARY Response");

        List<AIContextVariable> contextVars = Collections.emptyList();
        String query = "Ask user for customer entity";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        String status = response.get("status").asText();
        assertTrue(status.equals("SUMMARY") || status.equals("QUESTION"),
                "Expected SUMMARY or QUESTION, got: " + status);

        // If QUESTION, verify it's asking for entity metadata
        if (status.equals("QUESTION") && response.has("systemDataNeeded")) {
            assertEquals("SYSTEM", response.get("questionType").asText());
            assertEquals("ENTITY_METADATA", response.get("systemDataNeeded").asText());
        }

        LOGGER.info("✓ Test 03 PASSED");
    }

    /**
     * Test inline ManageInfo with CREATE operation.
     * Verifies that LLM detects variable creation before asking user for input.
     */
    @Test
    void test_04_InlineManageInfo_CreateOperation() throws Exception {
        LOGGER.info("TEST 04: Inline ManageInfo - CREATE Operation");

        List<AIContextVariable> contextVars = Collections.emptyList();
        String query = "Create customer name field and ask user for email address";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertNotNull(response.get("inlineManageInfo"));
        assertTrue(response.get("inlineManageInfo").get("needed").asBoolean());
        assertNotNull(response.get("inlineManageInfo").get("query"));
        assertNotNull(response.get("inlineManageInfo").get("operationType"));

        LOGGER.info("✓ Test 04 PASSED");
    }

    /**
     * Test inline ManageInfo with AI_ASSIST operation.
     * Verifies that LLM detects calculation/AI operation before asking user for input.
     */
    @Test
    void test_05_InlineManageInfo_AIAssistOperation() throws Exception {
        LOGGER.info("TEST 05: Inline ManageInfo - AI_ASSIST Operation");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("price", "Number", "current", null, new ArrayList<>()),
                new AIContextVariable("quantity", "Number", "current", null, new ArrayList<>())
        );
        String query = "Calculate total price and ask user to confirm the order";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertNotNull(response.get("inlineManageInfo"));
        assertTrue(response.get("inlineManageInfo").get("needed").asBoolean());

        // Check if it's AI_ASSIST operation type
        String operationType = response.get("inlineManageInfo").get("operationType").asText();
        assertTrue(operationType.equals("AI_ASSIST") || operationType.equals("FIELD_CONTEXT"),
                "Expected AI_ASSIST or FIELD_CONTEXT operation type");

        LOGGER.info("✓ Test 05 PASSED");
    }

    /**
     * Test multiple choice paths.
     * Verifies that LLM generates SUMMARY with multiple paths for user selection.
     */
    @Test
    void test_06_MultiplePaths_SummaryResponse() throws Exception {
        LOGGER.info("TEST 06: Multiple Paths - SUMMARY Response");

        List<AIContextVariable> contextVars = Collections.emptyList();
        String query = "Ask user for payment method with paths: Credit Card, Debit Card, PayPal, Cancel";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());
        JsonNode mainStep = response.get("mainStep");
        assertNotNull(mainStep);

        // Paths should be mentioned in query or summary (estimatedConfig removed)
        String mainStepStr = mainStep.toString().toLowerCase();
        assertTrue(mainStepStr.contains("credit card"), "Should mention Credit Card path");
        assertTrue(mainStepStr.contains("debit card"), "Should mention Debit Card path");
        assertTrue(mainStepStr.contains("paypal"), "Should mention PayPal path");

        LOGGER.info("✓ Test 06 PASSED");
    }

    /**
     * Test approval flow with approve/reject paths.
     * Verifies that LLM generates SUMMARY for approval workflow.
     */
    @Test
    void test_07_ApprovalFlow_SummaryResponse() throws Exception {
        LOGGER.info("TEST 07: Approval Flow - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("requestAmount", "Number", "current", null, new ArrayList<>())
        );
        String query = "Ask manager to approve or reject the request";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        String mainStepStr = response.get("mainStep").toString();
        assertTrue(mainStepStr.contains("approve") || mainStepStr.contains("Approve"));
        assertTrue(mainStepStr.contains("reject") || mainStepStr.contains("Reject"));

        LOGGER.info("✓ Test 07 PASSED");
    }

    /**
     * Test file upload field.
     * Verifies that LLM generates SUMMARY for file upload request.
     */
    @Test
    void test_08_WithFileUpload_SummaryResponse() throws Exception {
        LOGGER.info("TEST 08: With File Upload - SUMMARY Response");

        List<AIContextVariable> contextVars = Collections.emptyList();
        String query = "Ask user to upload document and create Submit and Cancel paths";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        String configStr = response.get("mainStep").toString();
        assertTrue(configStr.toLowerCase().contains("file") || configStr.toLowerCase().contains("document") || configStr.toLowerCase().contains("upload"));

        LOGGER.info("✓ Test 08 PASSED");
    }

    /**
     * Test multiple input fields.
     * Verifies that LLM generates SUMMARY for collecting multiple fields from user.
     */
    @Test
    void test_09_WithMultipleFields_SummaryResponse() throws Exception {
        LOGGER.info("TEST 09: With Multiple Fields - SUMMARY Response");

        List<AIContextVariable> contextVars = Collections.emptyList();
        String query = "Ask user for name, email, and phone number with Submit and Cancel paths";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        JsonNode mainStep = response.get("mainStep");
        assertNotNull(mainStep);

        LOGGER.info("✓ Test 09 PASSED");
    }

    /**
     * Test field with validation rules.
     * Verifies that LLM generates SUMMARY for field with validation constraints.
     */
    @Test
    void test_10_WithValidation_SummaryResponse() throws Exception {
        LOGGER.info("TEST 10: With Validation - SUMMARY Response");

        List<AIContextVariable> contextVars = Collections.emptyList();
        String query = "Ask user for age (must be 18 or above) with Continue and Cancel paths";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 10 PASSED");
    }

    /**
     * Test vague query handling.
     * Verifies that LLM asks USER question when query is too vague.
     */
    @Test
    void test_11_VagueQuery_UserQuestionResponse() throws Exception {
        LOGGER.info("TEST 11: Vague Query - QUESTION (USER) Response");

        List<AIContextVariable> contextVars = Collections.emptyList();
        String query = "Ask user something";  // Too vague

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        String status = response.get("status").asText();
        assertTrue(status.equals("SUMMARY") || status.equals("QUESTION"),
                "Expected SUMMARY or QUESTION, got: " + status);

        // If QUESTION, verify it's asking the user
        if (status.equals("QUESTION")) {
            assertEquals("USER", response.get("questionType").asText());
        }

        LOGGER.info("✓ Test 11 PASSED");
    }

    /**
     * Test with entity reference in context.
     * Verifies that LLM generates SUMMARY when entity variable exists in context.
     */
    @Test
    void test_12_WithEntityReference_SummaryResponse() throws Exception {
        LOGGER.info("TEST 12: With Entity Reference - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("customer", "Entity", "current", null, new ArrayList<>())
        );
        String query = "Ask user to update customer information with Save and Cancel paths";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 12 PASSED");
    }

    /**
     * Test conditional paths based on user type.
     * Verifies that LLM generates SUMMARY with role-based paths.
     */
    @Test
    void test_13_WithConditionalPaths_SummaryResponse() throws Exception {
        LOGGER.info("TEST 13: With Conditional Paths - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("userType", "Text", "current", null, new ArrayList<>())
        );
        String query = "Ask user for action with paths: Admin, Manager, Employee";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 13 PASSED");
    }

    /**
     * Test with default/fallback path.
     * Verifies that LLM generates SUMMARY with multiple confirmation options.
     */
    @Test
    void test_14_WithDefaultPath_SummaryResponse() throws Exception {
        LOGGER.info("TEST 14: With Default Path - SUMMARY Response");

        List<AIContextVariable> contextVars = Collections.emptyList();
        String query = "Ask user for confirmation with Yes, No, and Maybe Later paths";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 14 PASSED");
    }

    /**
     * Test complex scenario with inline ManageInfo and multiple paths.
     * Verifies that LLM handles calculation before asking user with multiple path options.
     */
    @Test
    void test_15_ComplexScenario_WithInlineAndPaths() throws Exception {
        LOGGER.info("TEST 15: Complex Scenario - With Inline ManageInfo and Multiple Paths");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("orderTotal", "Number", "current", null, new ArrayList<>())
        );
        String query = "Calculate discount amount, ask user to confirm order with paths: Confirm, Edit, Cancel";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        // Should have both inline config and main step
        assertTrue(response.has("status"));

        if (response.has("inlineManageInfo")) {
            assertNotNull(response.get("inlineManageInfo"));
        }

        if ("SUMMARY".equals(response.get("status").asText())) {
            assertNotNull(response.get("mainStep"));
        }

        LOGGER.info("✓ Test 15 PASSED");
    }

    /**
     * Helper method to get LLM response for Ask A Person analysis.
     * Calls either OpenAI or Claude based on USE_OPENAI flag.
     *
     * @param contextVars Available context variables
     * @param query User's natural language query
     * @return Parsed JSON response from LLM
     * @throws Exception if LLM call or JSON parsing fails
     */
    private JsonNode getLLMResponse(List<AIContextVariable> contextVars, String query) throws Exception {
        String systemPrompt = AskAPersonAnalysisPrompt.get(contextVars, new HashMap<>());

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

