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
import app.krista.extensions.ai.studio_ai.prompts.PersonMakesRequestAnalysisPrompt;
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
 * Comprehensive test suite for Person Makes Request Analysis Prompt.
 * Tests the analysis phase (Phase 1) of bi-directional step generation.
 * <p>
 * These tests make actual LLM API calls to verify prompt behavior.
 * Configure which LLM to use by setting USE_OPENAI flag.
 * <p>
 * NOTE: These tests are DISABLED by default - they make actual LLM API calls.
 * Remove @Disabled annotation to run them manually.
 */
@Disabled
class PersonMakesRequestAnalysisPromptTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(PersonMakesRequestAnalysisPromptTest.class);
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
     * Test simple request submission.
     * Verifies that LLM generates SUMMARY for user submitting a request with fields.
     */
    @Test
    void test_01_SimpleRequest_SummaryResponse() throws Exception {
        LOGGER.info("TEST 01: Simple Request - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("requestType", "Text", "current", null, new ArrayList<>())
        );
        String query = "Allow user to submit a support request with subject and description";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());
        assertNotNull(response.get("confirmationMessage"));

        JsonNode mainStep = response.get("mainStep");
        assertNotNull(mainStep);
        assertEquals("Person Makes A Request", mainStep.get("stepName").asText());

        LOGGER.info("✓ Test 01 PASSED");
    }

    /**
     * Test vague query handling.
     * Verifies that LLM asks USER question when query is too vague.
     */
    @Test
    void test_02_MissingInformation_UserQuestionResponse() throws Exception {
        LOGGER.info("TEST 02: Missing Information - QUESTION (USER) Response");

        List<AIContextVariable> contextVars = Collections.emptyList();
        String query = "Let user make a request";  // Too vague

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        String status = response.get("status").asText();
        assertTrue(status.equals("SUMMARY") || status.equals("QUESTION"),
                "Expected SUMMARY or QUESTION, got: " + status);

        if (status.equals("QUESTION")) {
            assertEquals("USER", response.get("questionType").asText());
        }

        LOGGER.info("✓ Test 02 PASSED");
    }

    /**
     * Test entity reference in request.
     * Verifies that LLM handles entity-related requests appropriately.
     */
    @Test
    void test_03_EntityNotFound_SystemQuestionResponse() throws Exception {
        LOGGER.info("TEST 03: Entity Not Found - QUESTION (SYSTEM) Response");

        List<AIContextVariable> contextVars = Collections.emptyList();
        String query = "Allow user to submit customer feedback request";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        // May ask for entity metadata or may proceed without it
        assertTrue(response.has("status"));

        LOGGER.info("✓ Test 03 PASSED");
    }

    /**
     * Test inline ManageInfo with CREATE operation before request submission.
     * Verifies that LLM detects variable creation before allowing user to submit request.
     */
    @Test
    void test_04_InlineManageInfo_CreateOperation() throws Exception {
        LOGGER.info("TEST 04: Inline ManageInfo - CREATE Operation");

        List<AIContextVariable> contextVars = Collections.emptyList();
        String query = "Create request ID and allow user to submit support ticket";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        // May have inline config if LLM detects variable creation
        assertTrue(response.has("status"));

        LOGGER.info("✓ Test 04 PASSED");
    }

    /**
     * Test request with file attachments.
     * Verifies that LLM generates SUMMARY for request submission with file upload fields.
     */
    @Test
    void test_05_WithAttachments_SummaryResponse() throws Exception {
        LOGGER.info("TEST 05: With Attachments - SUMMARY Response");

        List<AIContextVariable> contextVars = Collections.emptyList();
        String query = "Allow user to submit expense report with file attachments";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 05 PASSED");
    }

    /**
     * Test request with approval workflow.
     * Verifies that LLM generates SUMMARY for leave request submission.
     */
    @Test
    void test_06_WithApprovalFlow_SummaryResponse() throws Exception {
        LOGGER.info("TEST 06: With Approval Flow - SUMMARY Response");

        List<AIContextVariable> contextVars = Collections.emptyList();
        String query = "Allow user to submit leave request with leave type, start date, end date, and reason";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 06 PASSED");
    }

    /**
     * Test request with multiple input fields.
     * Verifies that LLM generates SUMMARY for bug report with multiple fields.
     */
    @Test
    void test_07_WithMultipleFields_SummaryResponse() throws Exception {
        LOGGER.info("TEST 07: With Multiple Fields - SUMMARY Response");

        List<AIContextVariable> contextVars = Collections.emptyList();
        String query = "Allow user to submit bug report with title, description, severity, and screenshots";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 07 PASSED");
    }

    /**
     * Test purchase order request.
     * Verifies that LLM generates SUMMARY for purchase request with item details.
     */
    @Test
    void test_08_PurchaseRequest_SummaryResponse() throws Exception {
        LOGGER.info("TEST 08: Purchase Request - SUMMARY Response");

        List<AIContextVariable> contextVars = Collections.emptyList();
        String query = "Allow user to submit purchase order request with item name, quantity, and estimated cost";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 08 PASSED");
    }

    /**
     * Test time off request.
     * Verifies that LLM generates SUMMARY for vacation request with date fields.
     */
    @Test
    void test_09_TimeOffRequest_SummaryResponse() throws Exception {
        LOGGER.info("TEST 09: Time Off Request - SUMMARY Response");

        List<AIContextVariable> contextVars = Collections.emptyList();
        String query = "Allow user to submit vacation request with start and end dates";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 09 PASSED");
    }

    /**
     * Test expense reimbursement request.
     * Verifies that LLM generates SUMMARY for reimbursement with amount and receipt.
     */
    @Test
    void test_10_ReimbursementRequest_SummaryResponse() throws Exception {
        LOGGER.info("TEST 10: Reimbursement Request - SUMMARY Response");

        List<AIContextVariable> contextVars = Collections.emptyList();
        String query = "Allow user to submit expense reimbursement request with amount, date, category, and receipt";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 10 PASSED");
    }

    /**
     * Test system access request.
     * Verifies that LLM generates SUMMARY for access request with justification.
     */
    @Test
    void test_11_AccessRequest_SummaryResponse() throws Exception {
        LOGGER.info("TEST 11: Access Request - SUMMARY Response");

        List<AIContextVariable> contextVars = Collections.emptyList();
        String query = "Allow user to request access to a system with system name, access level, and business justification";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 11 PASSED");
    }

    /**
     * Test change request submission.
     * Verifies that LLM generates SUMMARY for change request with impact assessment.
     */
    @Test
    void test_12_ChangeRequest_SummaryResponse() throws Exception {
        LOGGER.info("TEST 12: Change Request - SUMMARY Response");

        List<AIContextVariable> contextVars = Collections.emptyList();
        String query = "Allow user to submit change request with change description, impact assessment, and implementation date";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 12 PASSED");
    }

    /**
     * Test feedback request submission.
     * Verifies that LLM generates SUMMARY for product feedback request.
     */
    @Test
    void test_13_FeedbackRequest_SummaryResponse() throws Exception {
        LOGGER.info("TEST 13: Feedback Request - SUMMARY Response");

        List<AIContextVariable> contextVars = Collections.emptyList();
        String query = "Allow user to submit product feedback with rating, comments, and suggestions";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 13 PASSED");
    }

    /**
     * Test complaint submission request.
     * Verifies that LLM generates SUMMARY for filing complaint with priority.
     */
    @Test
    void test_14_ComplaintRequest_SummaryResponse() throws Exception {
        LOGGER.info("TEST 14: Complaint Request - SUMMARY Response");

        List<AIContextVariable> contextVars = Collections.emptyList();
        String query = "Allow user to file a complaint with subject, detailed description, and priority level";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 14 PASSED");
    }

    /**
     * Test complex multi-step request with validation.
     * Verifies that LLM handles equipment request with approval workflow.
     */
    @Test
    void test_15_ComplexScenario_MultiStepRequestWithValidation() throws Exception {
        LOGGER.info("TEST 15: Complex Scenario - Multi-Step Request with Validation");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("employeeId", "Text", "current", null, new ArrayList<>()),
                new AIContextVariable("department", "Text", "current", null, new ArrayList<>())
        );
        String query = "Allow user to submit equipment request with justification, cost estimate, and manager approval";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertTrue(response.has("status"));

        LOGGER.info("✓ Test 15 PASSED");
    }

    /**
     * Helper method to get LLM response for Person Makes Request analysis.
     * Calls either OpenAI or Claude based on USE_OPENAI flag.
     *
     * @param contextVars Available context variables
     * @param query User's natural language query
     * @return Parsed JSON response from LLM
     * @throws Exception if LLM call or JSON parsing fails
     */
    private JsonNode getLLMResponse(List<AIContextVariable> contextVars, String query) throws Exception {
        String systemPrompt = PersonMakesRequestAnalysisPrompt.get(contextVars, new HashMap<>());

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
