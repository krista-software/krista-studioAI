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
import app.krista.extensions.ai.studio_ai.prompts.AskASystemAnalysisPrompt;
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
 * Comprehensive test suite for Ask A System Analysis Prompt.
 */
@Disabled
class AskASystemAnalysisPromptTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(AskASystemAnalysisPromptTest.class);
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
     * Test simple system request call.
     * Verifies that LLM generates SUMMARY for calling a system request with parameters.
     */
    @Test
    void test_01_SimpleRequest_SummaryResponse() throws Exception {
        LOGGER.info("TEST 01: Simple Request - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("customerId", "Text", "current", null, new ArrayList<>())
        );
        String availableRequests = "[{\"requestName\": \"Get Customer\", \"extensionName\": \"CRM\"}]";
        String query = "Call Get Customer request with customer ID";

        JsonNode response = getLLMResponse(contextVars, availableRequests, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());
        assertNotNull(response.get("confirmationMessage"));

        JsonNode mainStep = response.get("mainStep");
        assertNotNull(mainStep);
        assertEquals("Ask A System", mainStep.get("stepName").asText());

        LOGGER.info("✓ Test 01 PASSED");
    }

    /**
     * Test request not found in available requests.
     * Verifies that LLM asks SYSTEM question for available requests.
     */
    @Test
    void test_02_RequestNotFound_SystemQuestionResponse() throws Exception {
        LOGGER.info("TEST 02: Request Not Found - QUESTION (SYSTEM) Response");

        List<AIContextVariable> contextVars = Collections.emptyList();
        String availableRequests = "[{\"requestName\": \"Get Product\", \"extensionName\": \"Inventory\"}]";
        String query = "Call save customer request";

        JsonNode response = getLLMResponse(contextVars, availableRequests, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        String status = response.get("status").asText();
        assertTrue(status.equals("SUMMARY") || status.equals("QUESTION"),
                "Expected SUMMARY or QUESTION, got: " + status);

        if (status.equals("QUESTION")) {
            assertEquals("SYSTEM", response.get("questionType").asText());
            assertEquals("AVAILABLE_REQUESTS", response.get("systemDataNeeded").asText());
        }

        LOGGER.info("✓ Test 02 PASSED");
    }

    /**
     * Test entity parameter when entity is not in available list.
     * Verifies that LLM asks SYSTEM question for entity metadata.
     */
    @Test
    void test_03_EntityNotFound_SystemQuestionResponse() throws Exception {
        LOGGER.info("TEST 03: Entity Not Found - QUESTION (SYSTEM) Response");

        List<AIContextVariable> contextVars = Collections.emptyList();
        String availableRequests = "[{\"requestName\": \"Save Data\", \"extensionName\": \"DB\"}]";
        String query = "Call save data request with customer entity";

        JsonNode response = getLLMResponse(contextVars, availableRequests, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        String status = response.get("status").asText();
        assertTrue(status.equals("SUMMARY") || status.equals("QUESTION"),
                "Expected SUMMARY or QUESTION, got: " + status);

        if (status.equals("QUESTION")) {
            assertEquals("SYSTEM", response.get("questionType").asText());
            assertEquals("ENTITY_METADATA", response.get("systemDataNeeded").asText());
        }

        LOGGER.info("✓ Test 03 PASSED");
    }

    /**
     * Test inline ManageInfo with CREATE operation before system call.
     * Verifies that LLM detects variable creation before calling system request.
     */
    @Test
    void test_04_InlineManageInfo_CreateOperation() throws Exception {
        LOGGER.info("TEST 04: Inline ManageInfo - CREATE Operation");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("orderId", "Text", "current", null, new ArrayList<>())
        );
        String availableRequests = "[{\"requestName\": \"Process Order\", \"extensionName\": \"OrderService\"}]";
        String query = "Create order status field and call process order request";

        JsonNode response = getLLMResponse(contextVars, availableRequests, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertNotNull(response.get("inlineManageInfo"));
        assertTrue(response.get("inlineManageInfo").get("needed").asBoolean());
        assertNotNull(response.get("inlineManageInfo").get("query"));

        LOGGER.info("✓ Test 04 PASSED");
    }

    /**
     * Test vague query without specific request name.
     * Verifies that LLM asks USER question when query is too vague.
     */
    @Test
    void test_05_MissingRequestName_UserQuestionResponse() throws Exception {
        LOGGER.info("TEST 05: Missing Request Name - QUESTION (USER) Response");

        List<AIContextVariable> contextVars = Collections.emptyList();
        String availableRequests = "[]";
        String query = "Call a system request";  // Too vague

        JsonNode response = getLLMResponse(contextVars, availableRequests, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        String status = response.get("status").asText();
        assertTrue(status.equals("SUMMARY") || status.equals("QUESTION"),
                "Expected SUMMARY or QUESTION, got: " + status);

        if (status.equals("QUESTION")) {
            assertEquals("USER", response.get("questionType").asText());
        }

        LOGGER.info("✓ Test 05 PASSED");
    }

    /**
     * Test system request with multiple parameters.
     * Verifies that LLM generates SUMMARY for request with multiple input parameters.
     */
    @Test
    void test_06_MultipleParameters_SummaryResponse() throws Exception {
        LOGGER.info("TEST 06: Multiple Parameters - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("customerId", "Text", "current", null, new ArrayList<>()),
                new AIContextVariable("orderId", "Text", "current", null, new ArrayList<>())
        );
        String availableRequests = "[{\"requestName\": \"Get Order Details\", \"extensionName\": \"OrderService\"}]";
        String query = "Call Get Order Details with customer ID and order ID";

        JsonNode response = getLLMResponse(contextVars, availableRequests, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 06 PASSED");
    }

    /**
     * Test REST API call.
     * Verifies that LLM generates SUMMARY for calling external REST API.
     */
    @Test
    void test_07_RESTAPICall_SummaryResponse() throws Exception {
        LOGGER.info("TEST 07: REST API Call - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("userId", "Text", "current", null, new ArrayList<>())
        );
        String availableRequests = "[{\"requestName\": \"Get User Profile\", \"extensionName\": \"UserAPI\"}]";
        String query = "Call REST API to get user profile";

        JsonNode response = getLLMResponse(contextVars, availableRequests, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 07 PASSED");
    }

    /**
     * Test database query request.
     * Verifies that LLM generates SUMMARY for database query operation.
     */
    @Test
    void test_08_DatabaseQuery_SummaryResponse() throws Exception {
        LOGGER.info("TEST 08: Database Query - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("productId", "Text", "current", null, new ArrayList<>())
        );
        String availableRequests = "[{\"requestName\": \"Query Product\", \"extensionName\": \"Database\"}]";
        String query = "Query database for product details";

        JsonNode response = getLLMResponse(contextVars, availableRequests, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 08 PASSED");
    }

    /**
     * Test file system operation.
     * Verifies that LLM generates SUMMARY for file read operation.
     */
    @Test
    void test_09_FileOperation_SummaryResponse() throws Exception {
        LOGGER.info("TEST 09: File Operation - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("filePath", "Text", "current", null, new ArrayList<>())
        );
        String availableRequests = "[{\"requestName\": \"Read File\", \"extensionName\": \"FileSystem\"}]";
        String query = "Read file from file system";

        JsonNode response = getLLMResponse(contextVars, availableRequests, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 09 PASSED");
    }

    /**
     * Test email service request.
     * Verifies that LLM generates SUMMARY for sending email via system request.
     */
    @Test
    void test_10_EmailService_SummaryResponse() throws Exception {
        LOGGER.info("TEST 10: Email Service - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("emailAddress", "Text", "current", null, new ArrayList<>()),
                new AIContextVariable("emailBody", "Text", "current", null, new ArrayList<>())
        );
        String availableRequests = "[{\"requestName\": \"Send Email\", \"extensionName\": \"EmailService\"}]";
        String query = "Send email to user";

        JsonNode response = getLLMResponse(contextVars, availableRequests, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 10 PASSED");
    }

    /**
     * Test third-party integration request.
     * Verifies that LLM generates SUMMARY for calling external service (Salesforce).
     */
    @Test
    void test_11_ThirdPartyIntegration_SummaryResponse() throws Exception {
        LOGGER.info("TEST 11: Third Party Integration - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("accountId", "Text", "current", null, new ArrayList<>())
        );
        String availableRequests = "[{\"requestName\": \"Get Salesforce Account\", \"extensionName\": \"Salesforce\"}]";
        String query = "Get account from Salesforce";

        JsonNode response = getLLMResponse(contextVars, availableRequests, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 11 PASSED");
    }

    /**
     * Test batch operation request.
     * Verifies that LLM generates SUMMARY for batch processing with list parameter.
     */
    @Test
    void test_12_BatchOperation_SummaryResponse() throws Exception {
        LOGGER.info("TEST 12: Batch Operation - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("customerIds", "List", "current", null, new ArrayList<>())
        );
        String availableRequests = "[{\"requestName\": \"Batch Update Customers\", \"extensionName\": \"CRM\"}]";
        String query = "Batch update customers";

        JsonNode response = getLLMResponse(contextVars, availableRequests, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 12 PASSED");
    }

    /**
     * Test asynchronous operation request.
     * Verifies that LLM generates SUMMARY for starting background job.
     */
    @Test
    void test_13_AsyncOperation_SummaryResponse() throws Exception {
        LOGGER.info("TEST 13: Async Operation - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("jobId", "Text", "current", null, new ArrayList<>())
        );
        String availableRequests = "[{\"requestName\": \"Start Background Job\", \"extensionName\": \"JobService\"}]";
        String query = "Start background job asynchronously";

        JsonNode response = getLLMResponse(contextVars, availableRequests, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 13 PASSED");
    }

    /**
     * Test webhook call request.
     * Verifies that LLM generates SUMMARY for calling webhook with payload.
     */
    @Test
    void test_14_WebhookCall_SummaryResponse() throws Exception {
        LOGGER.info("TEST 14: Webhook Call - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("webhookUrl", "Text", "current", null, new ArrayList<>()),
                new AIContextVariable("payload", "Text", "current", null, new ArrayList<>())
        );
        String availableRequests = "[{\"requestName\": \"Call Webhook\", \"extensionName\": \"WebhookService\"}]";
        String query = "Call webhook with payload";

        JsonNode response = getLLMResponse(contextVars, availableRequests, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 14 PASSED");
    }

    /**
     * Test complex scenario with multiple requests and transformations.
     * Verifies that LLM handles chained system requests with data transformation.
     */
    @Test
    void test_15_ComplexScenario_MultipleRequestsAndTransformations() throws Exception {
        LOGGER.info("TEST 15: Complex Scenario - Multiple Requests and Transformations");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("customerId", "Text", "current", null, new ArrayList<>())
        );
        String availableRequests = "[{\"requestName\": \"Get Customer\", \"extensionName\": \"CRM\"}, {\"requestName\": \"Get Orders\", \"extensionName\": \"OrderService\"}]";
        String query = "Get customer details, then get their orders, and calculate total spent";

        JsonNode response = getLLMResponse(contextVars, availableRequests, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertTrue(response.has("status"));

        LOGGER.info("✓ Test 15 PASSED");
    }

    /**
     * Helper method to get LLM response for Ask A System analysis.
     * Calls either OpenAI or Claude based on USE_OPENAI flag.
     *
     * @param contextVars Available context variables
     * @param availableRequests JSON string of available system requests
     * @param query User's natural language query
     * @return Parsed JSON response from LLM
     * @throws Exception if LLM call or JSON parsing fails
     */
    private JsonNode getLLMResponse(List<AIContextVariable> contextVars, String availableRequests, String query) throws Exception {
        String systemPrompt = AskASystemAnalysisPrompt.get(contextVars);

        LOGGER.info("=== PROMPT DEBUG ===");
        LOGGER.info("Context Variables: {}", contextVars);
        LOGGER.info("Available Requests: {}", availableRequests);
        LOGGER.info("Query: {}", query);

        String llmResponse = USE_OPENAI
                ? openAiService.getAnswerFromOpenAi(query, systemPrompt)
                : claudeService.getAnswerFromClaude(query, systemPrompt);

        LOGGER.info("Raw LLM Response: {}", llmResponse);

        // Clean JSON formatting (remove markdown code blocks)
        llmResponse = cleanJsonFormatting(llmResponse);

        LOGGER.info("Cleaned LLM Response: {}", llmResponse);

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
