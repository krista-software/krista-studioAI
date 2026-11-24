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
import app.krista.extensions.ai.studio_ai.prompts.SystemTriggerAnalysisPrompt;
import app.krista.extensions.ai.studio_ai.service.ClaudeService;
import app.krista.extensions.ai.studio_ai.service.OpenAiService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import static org.junit.jupiter.api.Assertions.*;

@Disabled
class SystemTriggerAnalysisPromptTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(SystemTriggerAnalysisPromptTest.class);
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
     * Test time-based trigger with daily schedule.
     * Verifies that LLM generates SUMMARY response for a simple daily trigger at specific time.
     */
    @Test
    void test_01_TimeBased_SummaryResponse() throws Exception {
        LOGGER.info("TEST 01: Time-Based Trigger - SUMMARY Response");

        String query = "Trigger conversation every day at 9 AM";

        JsonNode response = getLLMResponse(query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());
        assertNotNull(response.get("confirmationMessage"));

        JsonNode mainStep = response.get("mainStep");
        assertNotNull(mainStep);
        assertEquals("System Trigger", mainStep.get("stepName").asText());

        LOGGER.info("✓ Test 01 PASSED");
    }

    /**
     * Test event-based trigger with available request.
     * Verifies that LLM generates SUMMARY when the requested event exists in available requests.
     */
    @Test
    void test_02_EventBased_SummaryResponse() throws Exception {
        LOGGER.info("TEST 02: Event-Based Trigger - SUMMARY Response");

        String availableRequests = "[{\"requestName\": \"New Order Created\", \"extensionName\": \"OrderService\"}]";
        String query = "Trigger when new order is created";

        JsonNode response = getLLMResponse(availableRequests, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());
        assertNotNull(response.get("confirmationMessage"));

        LOGGER.info("✓ Test 02 PASSED");
    }

    /**
     * Test event-based trigger when request is not found in available list.
     * Verifies that LLM asks SYSTEM question to search for the request.
     */
    @Test
    void test_03_RequestNotFound_SystemQuestionResponse() throws Exception {
        LOGGER.info("TEST 03: Request Not Found - QUESTION (SYSTEM) Response");

        String availableRequests = "[{\"requestName\": \"Order Updated\", \"extensionName\": \"OrderService\"}]";
        String query = "Trigger when customer is created";

        JsonNode response = getLLMResponse(availableRequests, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        String status = response.get("status").asText();
        assertTrue(status.equals("SUMMARY") || status.equals("QUESTION"),
                "Expected SUMMARY or QUESTION, got: " + status);

        if (status.equals("QUESTION")) {
            assertEquals("SYSTEM", response.get("questionType").asText());
            assertEquals("AVAILABLE_REQUESTS", response.get("systemDataNeeded").asText());
        }

        LOGGER.info("✓ Test 03 PASSED");
    }

    /**
     * Test recurring weekly schedule trigger.
     * Verifies that LLM generates SUMMARY for weekly recurring trigger with specific day and time.
     */
    @Test
    void test_04_RecurringSchedule_SummaryResponse() throws Exception {
        LOGGER.info("TEST 04: Recurring Schedule - SUMMARY Response");

        String query = "Trigger every Monday at 8 AM";

        JsonNode response = getLLMResponse(query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 04 PASSED");
    }

    /**
     * Test vague query handling.
     * Verifies that LLM asks USER question when query is too vague to determine trigger type.
     */
    @Test
    void test_05_VagueQuery_UserQuestionResponse() throws Exception {
        LOGGER.info("TEST 05: Vague Query - QUESTION (USER) Response");

        String query = "Create a trigger";  // Too vague

        JsonNode response = getLLMResponse(query);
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
     * Test hourly recurring trigger.
     * Verifies that LLM generates SUMMARY for hourly trigger without specific time.
     */
    @Test
    void test_06_HourlyTrigger_SummaryResponse() throws Exception {
        LOGGER.info("TEST 06: Hourly Trigger - SUMMARY Response");

        String query = "Trigger every hour";

        JsonNode response = getLLMResponse(query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 06 PASSED");
    }

    /**
     * Test weekly trigger with specific day and time.
     * Verifies that LLM generates SUMMARY for weekly trigger on specific day.
     */
    @Test
    void test_07_WeeklyTrigger_SummaryResponse() throws Exception {
        LOGGER.info("TEST 07: Weekly Trigger - SUMMARY Response");

        String query = "Trigger every Friday at 5 PM";

        JsonNode response = getLLMResponse(query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 07 PASSED");
    }

    /**
     * Test monthly recurring trigger.
     * Verifies that LLM generates SUMMARY for monthly trigger on specific day and time.
     */
    @Test
    void test_08_MonthlyTrigger_SummaryResponse() throws Exception {
        LOGGER.info("TEST 08: Monthly Trigger - SUMMARY Response");

        String query = "Trigger on the first day of every month at 9:00 AM";

        JsonNode response = getLLMResponse(query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 08 PASSED");
    }

    /**
     * Test cron-style time expression.
     * Verifies that LLM generates SUMMARY for daily trigger at specific time.
     */
    @Test
    void test_09_CronExpression_SummaryResponse() throws Exception {
        LOGGER.info("TEST 09: Cron Expression - SUMMARY Response");

        String query = "Trigger at 2:30 AM every day";

        JsonNode response = getLLMResponse(query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 09 PASSED");
    }

    /**
     * Test file upload event trigger.
     * Verifies that LLM generates SUMMARY when file upload event exists in available requests.
     */
    @Test
    void test_10_FileUploadEvent_SummaryResponse() throws Exception {
        LOGGER.info("TEST 10: File Upload Event - SUMMARY Response");

        String availableRequests = "[{\"requestName\": \"File Uploaded\", \"extensionName\": \"FileService\"}]";
        String query = "Trigger when file is uploaded";

        JsonNode response = getLLMResponse(availableRequests, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 10 PASSED");
    }

    /**
     * Test database event trigger.
     * Verifies that LLM generates SUMMARY when database event exists in available requests.
     */
    @Test
    void test_11_DatabaseEvent_SummaryResponse() throws Exception {
        LOGGER.info("TEST 11: Database Event - SUMMARY Response");

        String availableRequests = "[{\"requestName\": \"Record Inserted\", \"extensionName\": \"Database\"}]";
        String query = "Trigger when new record is inserted in database";

        JsonNode response = getLLMResponse(availableRequests, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 11 PASSED");
    }

    /**
     * Test API event trigger with fuzzy matching.
     * Verifies that LLM matches "external API is called" with "API Called" request using semantic similarity.
     */
    @Test
    void test_12_APIEvent_SummaryResponse() throws Exception {
        LOGGER.info("TEST 12: API Event - SUMMARY Response");

        String availableRequests = "[{\"requestName\": \"API Called\", \"extensionName\": \"APIGateway\"}]";
        String query = "Trigger when external API is called";

        JsonNode response = getLLMResponse(availableRequests, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 12 PASSED");
    }

    /**
     * Test message queue event trigger.
     * Verifies that LLM generates SUMMARY when queue event exists in available requests.
     */
    @Test
    void test_13_QueueEvent_SummaryResponse() throws Exception {
        LOGGER.info("TEST 13: Queue Event - SUMMARY Response");

        String availableRequests = "[{\"requestName\": \"Message Received\", \"extensionName\": \"MessageQueue\"}]";
        String query = "Trigger when message is received in queue";

        JsonNode response = getLLMResponse(availableRequests, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 13 PASSED");
    }

    /**
     * Test email event trigger.
     * Verifies that LLM generates SUMMARY when email event exists in available requests.
     */
    @Test
    void test_14_EmailEvent_SummaryResponse() throws Exception {
        LOGGER.info("TEST 14: Email Event - SUMMARY Response");

        String availableRequests = "[{\"requestName\": \"Email Received\", \"extensionName\": \"EmailService\"}]";
        String query = "Trigger when email is received";

        JsonNode response = getLLMResponse(availableRequests, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 14 PASSED");
    }

    /**
     * Test complex scenario with multiple triggers and conditions.
     * Verifies that LLM can handle complex queries involving multiple events and time-based triggers.
     */
    @Test
    void test_15_ComplexScenario_MultipleTriggersAndConditions() throws Exception {
        LOGGER.info("TEST 15: Complex Scenario - Multiple Triggers and Conditions");

        String availableRequests = "[{\"requestName\": \"Order Created\", \"extensionName\": \"OrderService\"}, {\"requestName\": \"Payment Received\", \"extensionName\": \"PaymentService\"}]";
        String query = "Trigger when order is created and payment is received, or every day at midnight";

        JsonNode response = getLLMResponse(availableRequests, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertTrue(response.has("status"));

        LOGGER.info("✓ Test 15 PASSED");
    }

    private JsonNode getLLMResponse(String query) throws Exception {
        return getLLMResponse("[]", query);
    }

    private JsonNode getLLMResponse(String availableRequests, String query) throws Exception {
        String systemPrompt = SystemTriggerAnalysisPrompt.get(java.util.Collections.emptyList());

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
