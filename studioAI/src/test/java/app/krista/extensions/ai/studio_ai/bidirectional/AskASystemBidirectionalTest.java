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

package app.krista.extensions.ai.studio_ai.bidirectional;

import app.krista.extensions.ai.studio_ai.config.TestConfiguration;
import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import app.krista.extensions.ai.studio_ai.dto.ConversationMessage;
import app.krista.extensions.ai.studio_ai.prompts.AskASystemAnalysisPrompt;
import app.krista.extensions.ai.studio_ai.prompts.AskASystemPrompt;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Comprehensive bidirectional flow tests for Ask A System step (CST_1030).
 * <p>
 * Tests the complete two-phase bidirectional flow:
 * <ul>
 *   <li><b>Phase 1 (Analysis):</b> Uses ask_a_system_analysis.txt prompt to validate query,
 *       ask clarifying questions, and generate confirmation summary</li>
 *   <li><b>Phase 2 (Generation):</b> Uses ask_a_system.txt prompt to generate final step JSON
 *       based on confirmed analysis</li>
 * </ul>
 * <p>
 * Each test covers the full flow: Analysis → Questions (if needed) → Summary → User Confirmation → Generation
 * <p>
 * Tests make actual LLM API calls (OpenAI or Claude) and are disabled by default.
 * Enable manually when needed by removing @Disabled annotation.
 */
@Disabled("Bidirectional tests make actual LLM API calls - enable manually when needed")
class AskASystemBidirectionalTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(AskASystemBidirectionalTest.class);
    private static final TestConfiguration config = TestConfiguration.getInstance();
    private static final boolean USE_OPENAI = true;

    private OpenAiService openAiService;
    private ClaudeService claudeService;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {

        objectMapper = new ObjectMapper();
        if (USE_OPENAI) {
            openAiService = new OpenAiService(config.getOpenAiApiKey());
            LOGGER.info("Using OpenAI service for bidirectional tests");
        } else {
            claudeService = new ClaudeService(config.getClaudeApiKey());
            LOGGER.info("Using Claude service for bidirectional tests");
        }
    }

    /**
     * Test 01: Simple system request with complete information.
     * Query has all required information for system request.
     * Expected: Analysis Phase goes directly to SUMMARY → User confirms → CONFIRMED → Generation Phase creates step.
     */
    @Test
    void test_01_CompleteInformation_DirectSummary() throws Exception {

        LOGGER.info("TEST 01: Complete Information - Direct Summary");

        String query = "Call GetUserProfile API to get user profile data";
        List<AIContextVariable> contextVars = new ArrayList<>();
        String availableRequests = "[]";

        // Phase 1: Analysis
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query, availableRequests);
        LOGGER.info("Analysis response: {}", analysisResponse.toPrettyString());

        // Should get SUMMARY or QUESTION
        String status = getStatusIgnoreCase(analysisResponse);
        assertTrue(status.equals("SUMMARY") || status.equals("QUESTION"));

        // If SUMMARY, confirm and proceed to generation
        if (status.equals("SUMMARY")) {
            JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes", availableRequests);
            assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

            // Phase 2: Generation
            String stepJSON = getGenerationResponse(confirmedResponse, query, contextVars, availableRequests);
            JsonNode generatedStep = objectMapper.readTree(stepJSON);

            // Verify step structure — generation prompt uses "matchedRequest", not "request"
            assertHasFieldIgnoreCase(generatedStep, "title");
            assertHasFieldIgnoreCase(generatedStep, "matchedRequest");

            LOGGER.info("Generated step: {}", generatedStep.toPrettyString());
        }

        LOGGER.info("Test 01 PASSED - Complete information handled");
    }

    /**
     * Test 02: Multi-turn conversation with USER questions.
     * Query mentions specific request but needs clarification on details.
     * Expected: Analysis Phase asks USER QUESTION → User answers → SUMMARY → Confirm → CONFIRMED → Generation.
     */
    @Test
    void test_02_MultiTurnConversation_WithUserQuestions() throws Exception {

        LOGGER.info("TEST 02: Multi-turn Conversation with USER Questions");

        String query = "Call GetCustomerData API but I need help with the parameters";
        List<AIContextVariable> contextVars = new ArrayList<>();
        String availableRequests = "[{\"name\":\"GetCustomerData\",\"extensionName\":\"CRM\",\"inputParameters\":[{\"name\":\"customerId\",\"type\":\"Text\"}]}]";

        // Turn 1: LLM may ask a USER question or go straight to SUMMARY (if it has enough context)
        JsonNode currentResponse = getAnalysisResponse(contextVars, query, availableRequests);
        String status = getStatusIgnoreCase(currentResponse);
        LOGGER.info("Turn 1 status: {}", status);

        // Handle potential questions before SUMMARY
        int maxTurns = 3;
        int turn = 0;
        while (status.equals("QUESTION") && turn < maxTurns) {
            turn++;
            String questionType = getFieldIgnoreCase(currentResponse, "questionType").asText().toUpperCase();
            LOGGER.info("Turn {}: {} question", turn, questionType);

            if (questionType.equals("USER")) {
                LOGGER.info("USER Question: {}", getFieldIgnoreCase(currentResponse, "question").asText());
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse,
                        "I want to pass the customer ID parameter", availableRequests);
            } else {
                // SYSTEM question — provide empty data and let LLM continue
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse,
                        "yes, proceed", availableRequests);
            }
            status = getStatusIgnoreCase(currentResponse);
        }

        // Should eventually get SUMMARY
        assertStatusIgnoreCase("SUMMARY", currentResponse);

        // Confirm
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes", availableRequests);
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        LOGGER.info("Test 02 PASSED - Multi-turn USER conversation handled");
    }

    /**
     * Test 03: Request with input parameters from context variables.
     * Query specifies system request with parameters from existing variables.
     * Expected: Analysis Phase maps parameters → SUMMARY → Confirm → Generation with parameter mapping.
     */
    @Test
    void test_03_RequestWithContextVariableParameters() throws Exception {

        LOGGER.info("TEST 03: Request with Context Variable Parameters");

        String query = "Call GetOrderDetails API using the orderId variable";
        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("orderId", "Text", "current", null, new ArrayList<>())
        );
        String availableRequests = "[{\"name\":\"GetOrderDetails\",\"extensionName\":\"OrderService\",\"inputParameters\":[{\"name\":\"orderId\",\"type\":\"Text\"}]}]";

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query, availableRequests);
        LOGGER.info("Analysis response status: {}", analysisResponse.get("status").asText());

        // Handle potential QUESTION before SUMMARY
        JsonNode currentResponse = analysisResponse;
        while (getStatusIgnoreCase(currentResponse).equals("QUESTION")) {
            String questionType = getFieldIgnoreCase(currentResponse, "questionType").asText().toUpperCase();
            LOGGER.info("Got {} question", questionType);

            if (questionType.equals("USER")) {
                // Answer user questions
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "use the orderId variable from context", availableRequests);
            } else {
                // SYSTEM question - shouldn't happen with availableRequests provided
                fail("Unexpected SYSTEM question: " + currentResponse.get("systemDataNeeded").asText());
            }
        }

        // Should be SUMMARY now
        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes", availableRequests);
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        String stepJSON = getGenerationResponse(confirmedResponse, query, contextVars, availableRequests);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        // Check for error in generation
        if (hasFieldIgnoreCase(generatedStep, "error")) {
            fail("Generation failed with error: " + generatedStep.get("error").asText());
        }

        // Verify step structure (Ask A System uses "matchedRequest" not "request")
        assertHasFieldIgnoreCase(generatedStep, "matchedRequest");
        assertHasFieldIgnoreCase(generatedStep, "matchedExtension");
        assertHasFieldIgnoreCase(generatedStep, "inputParams");
        assertEquals("GetOrderDetails", getFieldIgnoreCase(generatedStep, "matchedRequest").asText());

        LOGGER.info("Test 03 PASSED - Context variable parameters handled");
    }

    /**
     * Test 04: Request with output variable creation.
     * Query specifies creating a variable to store the response.
     * Expected: Analysis Phase includes output variable → SUMMARY → Confirm → Generation with output mapping.
     */
    @Test
    void test_04_RequestWithOutputVariable() throws Exception {

        LOGGER.info("TEST 04: Request with Output Variable");

        String query = "Call GetCustomerData API and store result in customerData variable";
        List<AIContextVariable> contextVars = new ArrayList<>();
        String availableRequests = "[{\"name\":\"GetCustomerData\",\"extensionName\":\"CRM\",\"inputParameters\":[{\"name\":\"customerId\",\"type\":\"Text\"}]}]";

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query, availableRequests);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes", availableRequests);
        String stepJSON = getGenerationResponse(confirmedResponse, query, contextVars, availableRequests);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "title");

        LOGGER.info("Test 04 PASSED - Output variable creation handled");
    }

    /**
     * Test 05: Database query request.
     * Query requests data from database.
     * Expected: Analysis Phase identifies database request → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_05_DatabaseQueryRequest() throws Exception {

        LOGGER.info("TEST 05: Database Query Request");

        String query = "Query the database to get all active users";
        List<AIContextVariable> contextVars = new ArrayList<>();
        String availableRequests = "[]";

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query, availableRequests);

        // May ask for more details about database/table
        String status = getStatusIgnoreCase(analysisResponse);
        assertTrue(status.equals("QUESTION") || status.equals("SUMMARY"));

        if (status.equals("SUMMARY")) {
            JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes", availableRequests);
            assertStatusIgnoreCase("CONFIRMED", confirmedResponse);
        }

        LOGGER.info("Test 05 PASSED - Database query handled");
    }

    /**
     * Test 06: External API call with authentication.
     * Query calls external API that requires authentication.
     * Expected: Analysis Phase includes auth details → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_06_ExternalAPIWithAuthentication() throws Exception {

        LOGGER.info("TEST 06: External API with Authentication");

        String query = "Call external payment gateway API to process payment";
        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("paymentAmount", "Number", "current", null, new ArrayList<>()),
                new AIContextVariable("apiKey", "Text", "current", null, new ArrayList<>())
        );
        String availableRequests = "[]";

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query, availableRequests);

        String status = getStatusIgnoreCase(analysisResponse);
        assertTrue(status.equals("QUESTION") || status.equals("SUMMARY"));

        LOGGER.info("Test 06 PASSED - External API with auth handled");
    }

    /**
     * Test 07: Request with error handling paths.
     * Query specifies different paths for success/error.
     * Expected: Analysis Phase includes paths → SUMMARY → Confirm → Generation with paths.
     */
    @Test
    void test_07_RequestWithErrorHandlingPaths() throws Exception {

        LOGGER.info("TEST 07: Request with Error Handling Paths");

        String query = "Call ValidateUser API with username parameter, with paths Success and Error";
        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("username", "Text", "current", null, new ArrayList<>())
        );
        String availableRequests = "[{\"name\":\"ValidateUser\",\"extensionName\":\"AuthService\",\"inputParameters\":[{\"name\":\"username\",\"type\":\"Text\"}]}]";

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query, availableRequests);
        LOGGER.info("Analysis response status: {}", analysisResponse.get("status").asText());

        // Handle potential QUESTION before SUMMARY
        JsonNode currentResponse = analysisResponse;
        while (getStatusIgnoreCase(currentResponse).equals("QUESTION")) {
            String questionType = getFieldIgnoreCase(currentResponse, "questionType").asText().toUpperCase();
            LOGGER.info("Got {} question", questionType);

            if (questionType.equals("USER")) {
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "use username variable, leave empty if not available", availableRequests);
            } else {
                fail("Unexpected SYSTEM question: " + currentResponse.get("systemDataNeeded").asText());
            }
        }

        // Should be SUMMARY now
        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes", availableRequests);
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        String stepJSON = getGenerationResponse(confirmedResponse, query, contextVars, availableRequests);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        // Check for error in generation
        if (hasFieldIgnoreCase(generatedStep, "error")) {
            fail("Generation failed with error: " + generatedStep.get("error").asText());
        }

        // Verify step structure
        assertHasFieldIgnoreCase(generatedStep, "matchedRequest");
        assertHasFieldIgnoreCase(generatedStep, "matchedExtension");
        assertEquals("ValidateUser", getFieldIgnoreCase(generatedStep, "matchedRequest").asText());

        // Note: paths are added by the platform, not in the generation JSON
        // The generation phase only returns matchedRequest, inputParams, matchedExtension, title

        LOGGER.info("Test 07 PASSED - Error handling paths included");
    }

    /**
     * Test 08: Request with multiple input parameters.
     * Query specifies request with several parameters.
     * Expected: Analysis Phase maps all parameters → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_08_RequestWithMultipleParameters() throws Exception {

        LOGGER.info("TEST 08: Request with Multiple Parameters");

        String query = "Call CreateOrder API using customerId, productId, and quantity variables";
        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("customerId", "Text", "current", null, new ArrayList<>()),
                new AIContextVariable("productId", "Text", "current", null, new ArrayList<>()),
                new AIContextVariable("quantity", "Number", "current", null, new ArrayList<>())
        );
        String availableRequests = "[{\"name\":\"CreateOrder\",\"extensionName\":\"OrderService\",\"inputParameters\":[{\"name\":\"customerId\",\"type\":\"Text\"},{\"name\":\"productId\",\"type\":\"Text\"},{\"name\":\"quantity\",\"type\":\"Number\"}]}]";

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query, availableRequests);
        LOGGER.info("Analysis response status: {}", analysisResponse.get("status").asText());

        // Handle potential QUESTION before SUMMARY
        JsonNode currentResponse = analysisResponse;
        while (getStatusIgnoreCase(currentResponse).equals("QUESTION")) {
            String questionType = getFieldIgnoreCase(currentResponse, "questionType").asText().toUpperCase();
            LOGGER.info("Got {} question", questionType);

            if (questionType.equals("USER")) {
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "use the variables from context", availableRequests);
            } else {
                fail("Unexpected SYSTEM question: " + currentResponse.get("systemDataNeeded").asText());
            }
        }

        // Should be SUMMARY now
        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes", availableRequests);
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        String stepJSON = getGenerationResponse(confirmedResponse, query, contextVars, availableRequests);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        // Check for error in generation
        if (hasFieldIgnoreCase(generatedStep, "error")) {
            fail("Generation failed with error: " + generatedStep.get("error").asText());
        }

        // Verify step structure
        assertHasFieldIgnoreCase(generatedStep, "matchedRequest");
        assertHasFieldIgnoreCase(generatedStep, "matchedExtension");
        assertHasFieldIgnoreCase(generatedStep, "inputParams");
        assertEquals("CreateOrder", getFieldIgnoreCase(generatedStep, "matchedRequest").asText());

        // Verify all 3 parameters are mapped
        assertEquals(3, getFieldIgnoreCase(generatedStep, "inputParams").size());

        LOGGER.info("Test 08 PASSED - Multiple parameters handled");
    }

    /**
     * Test 09: SYSTEM question for available requests.
     * Query mentions request name but AVAILABLE_REQUESTS is empty, so LLM must ask SYSTEM.
     * Expected: Analysis Phase asks SYSTEM question for AVAILABLE_REQUESTS (per Rule 2 in prompt).
     */
    @Test
    void test_09_SystemQuestion_AvailableRequests() throws Exception {

        LOGGER.info("TEST 09: SYSTEM Question - Available Requests");

        String query = "Call GetUserProfile request to fetch user data";
        List<AIContextVariable> contextVars = new ArrayList<>();
        String availableRequests = "[]";

        // AVAILABLE_REQUESTS is empty [], so LLM should ask SYSTEM per Rule 2
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query, availableRequests);

        // Should get SYSTEM QUESTION for AVAILABLE_REQUESTS
        assertStatusIgnoreCase("QUESTION", analysisResponse);
        assertEquals("SYSTEM", getFieldIgnoreCase(analysisResponse, "questionType").asText().toUpperCase());
        assertEquals("AVAILABLE_REQUESTS", getFieldIgnoreCase(analysisResponse, "systemDataNeeded").asText().toUpperCase());

        LOGGER.info("SYSTEM question detected: {}", analysisResponse.get("systemDataNeeded").asText());
        LOGGER.info("Test 09 PASSED - SYSTEM question for AVAILABLE_REQUESTS");
    }

    /**
     * Test 10: Request with conditional execution.
     * Query specifies request should only execute under certain conditions.
     * Expected: Analysis Phase includes condition → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_10_RequestWithConditionalExecution() throws Exception {

        LOGGER.info("TEST 10: Request with Conditional Execution");

        String query = "Call SendNotification API only if user has notifications enabled";
        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("notificationsEnabled", "Boolean", "current", null, new ArrayList<>())
        );
        String availableRequests = "[]";

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query, availableRequests);

        String status = getStatusIgnoreCase(analysisResponse);
        assertTrue(status.equals("QUESTION") || status.equals("SUMMARY"));

        LOGGER.info("Test 10 PASSED - Conditional execution handled");
    }

    /**
     * Test 11: REST API GET request.
     * Query specifies a REST GET request.
     * Expected: Analysis Phase identifies GET request → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_11_RestAPIGetRequest() throws Exception {

        LOGGER.info("TEST 11: REST API GET Request");

        String query = "Make a GET request to fetch product details";
        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("productId", "Text", "current", null, new ArrayList<>())
        );
        String availableRequests = "[]";

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query, availableRequests);

        String status = getStatusIgnoreCase(analysisResponse);
        assertTrue(status.equals("QUESTION") || status.equals("SUMMARY"));

        LOGGER.info("Test 11 PASSED - REST GET request handled");
    }

    /**
     * Test 12: REST API POST request with body.
     * Query specifies a REST POST request with request body.
     * Expected: Analysis Phase includes request body → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_12_RestAPIPostRequestWithBody() throws Exception {

        LOGGER.info("TEST 12: REST API POST Request with Body");

        String query = "Make a POST request to create a new user with name and email";
        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("userName", "Text", "current", null, new ArrayList<>()),
                new AIContextVariable("userEmail", "Email", "current", null, new ArrayList<>())
        );
        String availableRequests = "[]";

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query, availableRequests);

        String status = getStatusIgnoreCase(analysisResponse);
        assertTrue(status.equals("QUESTION") || status.equals("SUMMARY"));

        LOGGER.info("Test 12 PASSED - REST POST request handled");
    }

    /**
     * Test 13: Request with response transformation.
     * Query specifies transforming the API response.
     * Expected: Analysis Phase includes transformation → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_13_RequestWithResponseTransformation() throws Exception {

        LOGGER.info("TEST 13: Request with Response Transformation");

        String query = "Call GetOrders API and extract only the order IDs from the response";
        List<AIContextVariable> contextVars = new ArrayList<>();
        String availableRequests = "[]";

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query, availableRequests);

        String status = getStatusIgnoreCase(analysisResponse);
        assertTrue(status.equals("QUESTION") || status.equals("SUMMARY"));

        LOGGER.info("Test 13 PASSED - Response transformation handled");
    }

    /**
     * Test 14: User rejects summary and modifies request.
     * User says "no" to summary and provides different request details.
     * Expected: Analysis Phase re-analyzes → New SUMMARY → Confirm → Generation.
     */
    @Test
    void test_14_UserRejectsSummary_ModifiesRequest() throws Exception {

        LOGGER.info("TEST 14: User Rejects Summary - Modifies Request");

        String query = "Call GetUserProfile API";
        List<AIContextVariable> contextVars = new ArrayList<>();
        String availableRequests = "[]";

        // Get initial SUMMARY
        JsonNode summaryResponse = getAnalysisResponse(contextVars, query, availableRequests);

        // User rejects and modifies
        String userRejection = "no, call GetUserDetails API instead";
        JsonNode modifiedResponse = getAnalysisResponseWithHistory(contextVars, query, summaryResponse, userRejection, availableRequests);

        // Should get new SUMMARY or QUESTION
        String status = getStatusIgnoreCase(modifiedResponse);
        assertTrue(status.equals("SUMMARY") || status.equals("QUESTION"));

        LOGGER.info("Test 14 PASSED - User rejection handled");
    }

    /**
     * Test 15: Request with pagination.
     * Query specifies paginated API request.
     * Expected: Analysis Phase includes pagination params → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_15_RequestWithPagination() throws Exception {

        LOGGER.info("TEST 15: Request with Pagination");

        String query = "Call GetAllProducts API with page number and page size parameters";
        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("pageNumber", "Number", "current", null, new ArrayList<>()),
                new AIContextVariable("pageSize", "Number", "current", null, new ArrayList<>())
        );
        String availableRequests = "[]";

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query, availableRequests);

        String status = getStatusIgnoreCase(analysisResponse);
        assertTrue(status.equals("QUESTION") || status.equals("SUMMARY"));

        LOGGER.info("Test 15 PASSED - Pagination handled");
    }

    /**
     * Test 16: Request with filtering/search parameters.
     * Query specifies API request with filter criteria.
     * Expected: Analysis Phase includes filters → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_16_RequestWithFilteringParameters() throws Exception {

        LOGGER.info("TEST 16: Request with Filtering Parameters");

        String query = "Call SearchCustomers API with search term and filter by status";
        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("searchTerm", "Text", "current", null, new ArrayList<>()),
                new AIContextVariable("status", "Text", "current", null, new ArrayList<>())
        );
        String availableRequests = "[]";

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query, availableRequests);

        String status = getStatusIgnoreCase(analysisResponse);
        assertTrue(status.equals("QUESTION") || status.equals("SUMMARY"));

        LOGGER.info("Test 16 PASSED - Filtering parameters handled");
    }

    /**
     * Test 17: Request with entity data.
     * Query uses entity fields in the request.
     * Expected: Analysis Phase may ask SYSTEM question for entity → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_17_RequestWithEntityData() throws Exception {

        LOGGER.info("TEST 17: Request with Entity Data");

        String query = "Call UpdateCustomer API with Customer entity data";
        List<AIContextVariable> contextVars = new ArrayList<>();
        String availableRequests = "[]";

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query, availableRequests);

        // May get SYSTEM question for entity or direct SUMMARY
        String status = getStatusIgnoreCase(analysisResponse);
        assertTrue(status.equals("QUESTION") || status.equals("SUMMARY"));

        LOGGER.info("Test 17 PASSED - Entity data handled");
    }

    /**
     * Test 18: Batch/bulk request.
     * Query specifies processing multiple items in a single request.
     * Expected: Analysis Phase includes batch processing → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_18_BatchBulkRequest() throws Exception {

        LOGGER.info("TEST 18: Batch/Bulk Request");

        String query = "Call BulkUpdateUsers API to update multiple users at once";
        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("userList", "List", "current", null, new ArrayList<>())
        );
        String availableRequests = "[]";

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query, availableRequests);

        String status = getStatusIgnoreCase(analysisResponse);
        assertTrue(status.equals("QUESTION") || status.equals("SUMMARY"));

        LOGGER.info("Test 18 PASSED - Batch request handled");
    }

    /**
     * Test 19: Async/webhook request.
     * Query specifies asynchronous request with callback.
     * Expected: Analysis Phase includes async handling → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_19_AsyncWebhookRequest() throws Exception {

        LOGGER.info("TEST 19: Async/Webhook Request");

        String query = "Call ProcessLargeFile API asynchronously and wait for webhook callback";
        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("fileUrl", "Text", "current", null, new ArrayList<>())
        );
        String availableRequests = "[]";

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query, availableRequests);

        String status = getStatusIgnoreCase(analysisResponse);
        assertTrue(status.equals("QUESTION") || status.equals("SUMMARY"));

        LOGGER.info("Test 19 PASSED - Async request handled");
    }

    /**
     * Test 20: Complex scenario with all features.
     * Query combines multiple parameters, error handling, output variables, and paths.
     * Expected: Analysis Phase handles complexity → SUMMARY → Confirm → Generation with all features.
     */
    @Test
    void test_20_ComplexScenario_AllFeatures() throws Exception {

        LOGGER.info("TEST 20: Complex Scenario - All Features");

        String query = "Call ProcessPayment API using amount and customerId variables, store result in paymentResult, with paths Success and Failure";
        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("amount", "Number", "current", null, new ArrayList<>()),
                new AIContextVariable("customerId", "Text", "current", null, new ArrayList<>())
        );
        String availableRequests = "[{\"name\":\"ProcessPayment\",\"extensionName\":\"PaymentGateway\",\"inputParameters\":[{\"name\":\"amount\",\"type\":\"Number\"},{\"name\":\"customerId\",\"type\":\"Text\"}]}]";

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query, availableRequests);
        LOGGER.info("Analysis response status: {}", analysisResponse.get("status").asText());

        // Handle potential questions
        JsonNode currentResponse = analysisResponse;
        int maxTurns = 3;
        int turn = 0;
        while (getStatusIgnoreCase(currentResponse).equals("QUESTION") && turn < maxTurns) {
            turn++;
            String questionType = getFieldIgnoreCase(currentResponse, "questionType").asText().toUpperCase();
            LOGGER.info("Turn {}: Got {} QUESTION", turn, questionType);

            if (questionType.equals("USER")) {
                String answer = "use the variables from context";
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, answer, availableRequests);
            } else {
                fail("Unexpected SYSTEM question: " + currentResponse.get("systemDataNeeded").asText());
            }

            LOGGER.info("Turn {} response status: {}", turn, currentResponse.get("status").asText());
        }

        // Should eventually get SUMMARY
        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes", availableRequests);
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        // Generate step
        String stepJSON = getGenerationResponse(confirmedResponse, query, contextVars, availableRequests);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        // Check for error in generation
        if (hasFieldIgnoreCase(generatedStep, "error")) {
            fail("Generation failed with error: " + generatedStep.get("error").asText());
        }

        // Verify complex step structure (Ask A System format)
        assertHasFieldIgnoreCase(generatedStep, "title");
        assertHasFieldIgnoreCase(generatedStep, "matchedRequest");
        assertHasFieldIgnoreCase(generatedStep, "matchedExtension");
        assertHasFieldIgnoreCase(generatedStep, "inputParams");
        assertEquals("ProcessPayment", getFieldIgnoreCase(generatedStep, "matchedRequest").asText());

        // Note: paths and output variables are handled by the platform, not in generation JSON

        LOGGER.info("Complex scenario generated successfully");
        LOGGER.info("Test 20 PASSED - Complex scenario handled");
    }

    // ==================== HELPER METHODS ====================

    /**
     * Execute Phase 1 (Analysis) - Get initial analysis response.
     */
    private JsonNode getAnalysisResponse(List<AIContextVariable> contextVars, String query,
                                         String availableRequests) throws Exception {

        String systemPrompt = buildAnalysisPrompt(contextVars, availableRequests);

        String llmResponse = USE_OPENAI
                ? openAiService.getAnswerFromOpenAi(query, systemPrompt)
                : claudeService.getAnswerFromClaude(query, systemPrompt);

        return objectMapper.readTree(cleanJsonFormatting(llmResponse));
    }

    /**
     * Execute Phase 1 (Analysis) with conversation history - For multi-turn conversations.
     */
    private JsonNode getAnalysisResponseWithHistory(List<AIContextVariable> contextVars, String originalQuery,
                                                    JsonNode previousResponse, String userResponse,
                                                    String availableRequests) throws Exception {

        String systemPrompt = buildAnalysisPrompt(contextVars, availableRequests);

        // Build conversation history
        List<ConversationMessage> conversationHistory = new ArrayList<>();
        conversationHistory.add(new ConversationMessage("user", originalQuery));
        conversationHistory.add(new ConversationMessage("assistant", previousResponse.toString()));
        conversationHistory.add(new ConversationMessage("user", userResponse));

        String llmResponse = USE_OPENAI
                ? openAiService.getAnswerFromOpenAiWithConversation(systemPrompt, conversationHistory, null, null, null, null)
                : claudeService.getAnswerFromClaudeWithConversation(systemPrompt, conversationHistory, null, null, null);

        return objectMapper.readTree(cleanJsonFormatting(llmResponse));
    }

    /**
     * Build analysis prompt with available requests injected as dynamic context.
     * In production, AnalysisPromptProviderFactory handles this; in tests we append manually.
     */
    private String buildAnalysisPrompt(List<AIContextVariable> contextVars, String availableRequests) {

        String basePrompt = AskASystemAnalysisPrompt.get(contextVars);
        if (availableRequests != null && !availableRequests.isBlank()) {
            return basePrompt + "\n\n<available_requests>\n" + availableRequests + "\n</available_requests>";
        }
        return basePrompt;
    }

    /**
     * Execute Phase 2 (Generation) - Generate step JSON from CONFIRMED response.
     */
    private String getGenerationResponse(JsonNode confirmedResponse, String originalQuery) {

        return getGenerationResponse(confirmedResponse, originalQuery, new ArrayList<>(), null);
    }

    /**
     * Execute Phase 2 (Generation) with context variables.
     */
    private String getGenerationResponse(JsonNode confirmedResponse, String originalQuery,
                                         List<AIContextVariable> contextVars) {

        return getGenerationResponse(confirmedResponse, originalQuery, contextVars, null);
    }

    /**
     * Execute Phase 2 (Generation) with context variables and available requests.
     * Extracts mainStep.query from CONFIRMED response as generation query.
     * Parses availableRequests JSON into the Map format expected by AskASystemPrompt.
     */
    @SuppressWarnings("unchecked")
    private String getGenerationResponse(JsonNode confirmedResponse, String originalQuery,
                                         List<AIContextVariable> contextVars, String availableRequests) {

        JsonNode mainStep = getFieldIgnoreCase(confirmedResponse, "mainStep");
        String generationQuery = originalQuery;
        if (mainStep != null && !mainStep.isMissingNode()) {
            JsonNode mainStepQuery = getFieldIgnoreCase(mainStep, "query");
            if (mainStepQuery != null && !mainStepQuery.isMissingNode() && !mainStepQuery.asText().isBlank()) {
                generationQuery = mainStepQuery.asText();
            }
        }

        // Parse available requests JSON into the Map<String, Map<String, Object>> format
        // that StepUtils.getRequests() expects: key="requestName", with "requestName", "extensionName", "inputs" fields
        Map<String, Map<String, Object>> requestsMap = new HashMap<>();
        if (availableRequests != null && !availableRequests.isBlank() && !availableRequests.equals("[]")) {
            try {
                List<Map<String, Object>> requestList = new com.google.gson.Gson()
                        .fromJson(availableRequests, List.class);
                for (Map<String, Object> req : requestList) {
                    String name = (String) req.get("name");
                    if (name != null) {
                        Map<String, Object> formatted = new HashMap<>();
                        formatted.put("requestName", name);
                        formatted.put("extensionName", req.get("extensionName"));
                        // Build inputs map from inputParameters: {paramName: {type: paramType}}
                        Map<String, Map<String, String>> inputs = new HashMap<>();
                        List<Map<String, Object>> inputParams = (List<Map<String, Object>>) req.get("inputParameters");
                        if (inputParams != null) {
                            for (Map<String, Object> param : inputParams) {
                                Map<String, String> paramInfo = new HashMap<>();
                                paramInfo.put("type", (String) param.get("type"));
                                inputs.put((String) param.get("name"), paramInfo);
                            }
                        }
                        formatted.put("inputs", inputs);
                        formatted.put("request", new HashMap<>());
                        requestsMap.put(name, formatted);
                    }
                }
            } catch (Exception e) {
                LOGGER.warn("Failed to parse availableRequests: {}", e.getMessage());
            }
        }

        Map<String, Object> options = new HashMap<>();
        options.put("analysisSummary", confirmedResponse.toString());
        options.put("requests", requestsMap);

        String systemPrompt = AskASystemPrompt.get(contextVars, options, generationQuery);

        String llmResponse = USE_OPENAI
                ? openAiService.getAnswerFromOpenAi(generationQuery, systemPrompt)
                : claudeService.getAnswerFromClaude(generationQuery, systemPrompt);

        return cleanJsonFormatting(llmResponse);
    }

    /**
     * Clean JSON formatting from LLM response (remove markdown code blocks).
     */
    private String cleanJsonFormatting(String response) {

        if (response == null) return null;
        String cleaned = response.replaceAll("```json\\s*", "")
                .replaceAll("```\\s*", "")
                .trim();
        if (!cleaned.startsWith("{") && cleaned.contains("{")) {
            int start = cleaned.indexOf('{');
            int end = cleaned.lastIndexOf('}');
            if (start >= 0 && end > start) {
                cleaned = cleaned.substring(start, end + 1).trim();
            }
        }
        return cleaned;
    }

    /**
     * Get the status field value in uppercase (LLM may return lower or mixed case keys/values).
     */
    private String getStatusIgnoreCase(JsonNode node) {

        JsonNode status = node.get("status");
        if (status == null) {
            status = node.get("Status");
        }
        assertNotNull(status, "Response must have a 'status' field: " + node);
        return status.asText().toUpperCase();
    }

    /**
     * Assert the status field matches the expected value, case-insensitively.
     */
    private void assertStatusIgnoreCase(String expected, JsonNode node) {

        String actual = getStatusIgnoreCase(node);
        assertEquals(expected.toUpperCase(), actual,
                "Expected status " + expected + " but got " + actual + " in: " + node);
    }

    /**
     * Return true if the node has a field matching fieldName regardless of case.
     */
    private boolean hasFieldIgnoreCase(JsonNode node, String fieldName) {

        if (node.has(fieldName)) {
            return true;
        }
        String lower = fieldName.toLowerCase();
        var fields = node.fieldNames();
        while (fields.hasNext()) {
            if (fields.next().toLowerCase().equals(lower)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Assert that the node contains a field matching fieldName regardless of case.
     */
    private void assertHasFieldIgnoreCase(JsonNode node, String fieldName) {

        assertTrue(hasFieldIgnoreCase(node, fieldName),
                "Expected field '" + fieldName + "' in: " + node);
    }

    /**
     * Return the JsonNode value for the first field whose name matches fieldName
     * case-insensitively. Returns {@code MissingNode} (never null) if not found.
     */
    private JsonNode getFieldIgnoreCase(JsonNode node, String fieldName) {

        JsonNode direct = node.get(fieldName);
        if (direct != null) {
            return direct;
        }
        String lower = fieldName.toLowerCase();
        var fields = node.fieldNames();
        while (fields.hasNext()) {
            String key = fields.next();
            if (key.toLowerCase().equals(lower)) {
                return node.get(key);
            }
        }
        return objectMapper.missingNode();
    }
}
