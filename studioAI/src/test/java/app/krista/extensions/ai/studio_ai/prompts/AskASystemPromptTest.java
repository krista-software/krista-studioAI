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

package app.krista.extensions.ai.studio_ai.prompts;

import app.krista.extensions.ai.studio_ai.config.TestConfiguration;
import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import app.krista.extensions.ai.studio_ai.service.ClaudeService;
import app.krista.extensions.ai.studio_ai.service.OpenAiService;
import app.krista.extensions.ai.studio_ai.service.PromptProviderFactory;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.Constants.GSON;
import static app.krista.extensions.ai.studio_ai.constants.StepType.ASK_A_SYSTEM;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Test cases for Ask a System prompt.
 * <p>
 * These tests make actual LLM API calls to verify prompt generation.
 * Configure which LLM to use by setting USE_OPENAI flag.
 * <p>
 * NOTE: These tests are DISABLED by default - they make actual LLM API calls.
 * Remove @Disabled annotation to run them manually.
 */
@SuppressWarnings("unchecked")
@Disabled
class AskASystemPromptTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(AskASystemPromptTest.class);
    private static final TestConfiguration config = TestConfiguration.getInstance();

    // Configure which LLM to use: true for OpenAI, false for Claude
    private static final boolean USE_OPENAI = true;

    private OpenAiService openAiService;
    private ClaudeService claudeService;

    @BeforeEach
    void setUp() {
        if (USE_OPENAI) {
            String apiKey = config.getOpenAiApiKey();
            if (apiKey == null || apiKey.trim().isEmpty()) {
                throw new IllegalStateException("OpenAI API key not configured in test.properties");
            }
            openAiService = new OpenAiService(apiKey);
            LOGGER.info("Using OpenAI for tests");
        } else {
            String apiKey = config.getClaudeApiKey();
            if (apiKey == null || apiKey.trim().isEmpty()) {
                throw new IllegalStateException("Claude API key not configured in test.properties");
            }
            claudeService = new ClaudeService(apiKey);
            LOGGER.info("Using Claude for tests");
        }
    }

    @SuppressWarnings("unchecked")
    @Test
    void testGetSessionForActiveUser() throws Exception {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Customer Id", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Years as customer", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Annual spend", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Number of devices", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Device type", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Payment history", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Discount decision", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Discount decision Confidence score", "Number", "current", Map.of(), new ArrayList<>())
        );

        String requestJson1 = "{\"requestName\":\"Get Session for active user\",\"inputs\":{},\"extensionName\":\"Active SessionManager\"}";
        String requestJson2 = "{\"requestName\":\"Get Session inbox id\",\"inputs\":{\"first\":{\"name\":\"AccountId\",\"type\":\"Text\"}},\"extensionName\":\"Active SessionManager\"}";
        String requestJson3 = "{\"requestName\":\"Get Session inbox id for active user\",\"inputs\":{\"first\":{\"name\":\"SessionId\",\"type\":\"Text\"}},\"extensionName\":\"Active SessionManager\"}";

        Map<?, ?> map1 = GSON.fromJson(requestJson1, Map.class);
        Map<String, Object> map2 = GSON.fromJson(requestJson2, Map.class);
        Map<String, Object> map3 = GSON.fromJson(requestJson3, Map.class);

        Map<String, Object> requests = new HashMap<>();
        requests.put("Get Session for active user", map1);
        requests.put("Get Session inbox id", map2);
        requests.put("Get Session inbox id for active user", map3);

        String query = "I need session for active user";

        Map<String, Object> request2 = new HashMap<>();
        request2.put("requests", requests);
        String answer = getResponseFromChatGPT(query, variables, request2);
        validateAskASystemResponse(answer, "Test 1", "Get Session for active user");
    }

    @SuppressWarnings("unchecked")
    @Test
    void testGetSessionInboxIdForCustomerId() throws Exception {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Customer Id", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Years as customer", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Annual spend", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Number of devices", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Device type", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Payment history", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Discount decision", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Discount decision Confidence score", "Number", "current", Map.of(), new ArrayList<>())
        );

        String requestJson1 = "{\"requestName\":\"Get Session for active user\",\"inputs\":{},\"extensionName\":\"Active SessionManager\"}";
        String requestJson2 = "{\"requestName\":\"Get Session inbox id\",\"inputs\":{\"first\":{\"name\":\"AccountId\",\"type\":\"Text\"}},\"extensionName\":\"Active SessionManager\"}";
        String requestJson3 = "{\"requestName\":\"Get Session inbox id for active user\",\"inputs\":{\"first\":{\"name\":\"SessionId\",\"type\":\"Text\"}},\"extensionName\":\"Active SessionManager\"}";

        Map<?, ?> map1 = GSON.fromJson(requestJson1, Map.class);
        Map<String, Object> map2 = GSON.fromJson(requestJson2, Map.class);
        Map<String, Object> map3 = GSON.fromJson(requestJson3, Map.class);

        Map<String, Object> requests = new HashMap<>();
        requests.put("Get Session for active user", map1);
        requests.put("Get Session inbox id", map2);
        requests.put("Get Session inbox id for active user", map3);

        String query = "I need session inbox id for customer id";

        Map<String, Object> request2 = new HashMap<>();
        request2.put("requests", requests);
        String answer = getResponseFromChatGPT(query, variables, request2);
        validateAskASystemResponse(answer, "Test 2", "Get Session inbox id");
    }

    @SuppressWarnings("unchecked")
    @Test
    void testGetSessionInboxIdForActiveUserWithSessionId() throws Exception {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Customer Id", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Years as customer", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Annual spend", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Number of devices", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Device type", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Payment history", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Discount decision", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Discount decision Confidence score", "Number", "current", Map.of(), new ArrayList<>())
        );

        String requestJson1 = "{\"requestName\":\"Get Session for active user\",\"inputs\":{},\"extensionName\":\"Active SessionManager\"}";
        String requestJson2 = "{\"requestName\":\"Get Session inbox id\",\"inputs\":{\"first\":{\"name\":\"AccountId\",\"type\":\"Text\"}},\"extensionName\":\"Active SessionManager\"}";
        String requestJson3 = "{\"requestName\":\"Get Session inbox id for active user\",\"inputs\":{\"first\":{\"name\":\"SessionId\",\"type\":\"Text\"}},\"extensionName\":\"Active SessionManager\"}";

        Map<?, ?> map1 = GSON.fromJson(requestJson1, Map.class);
        Map<String, Object> map2 = GSON.fromJson(requestJson2, Map.class);
        Map<String, Object> map3 = GSON.fromJson(requestJson3, Map.class);

        Map<String, Object> requests = new HashMap<>();
        requests.put("Get Session for active user", map1);
        requests.put("Get Session inbox id", map2);
        requests.put("Get Session inbox id for active user", map3);

        String query = "I need session inbox id for active user whose session is SESSION_ID_23fwhb23f23f3";

        Map<String, Object> request2 = new HashMap<>();
        request2.put("requests", requests);
        String answer = getResponseFromChatGPT(query, variables, request2);
        validateAskASystemResponse(answer, "Test 3", "Get Session inbox id for active user");
    }

    @SuppressWarnings("unchecked")
    @Test
    void testGenerateSpreadsheetWithFileType() throws Exception {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Sheet Id", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Sheet Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Annual spend", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Account details", "List", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Device type", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Payment history", "Text", "current", Map.of(), new ArrayList<>())
        );

        String requestJson1 = "{\"requestName\":\"Generate Spreadsheet\",\"inputs\":{\"first\":{\"name\":\"Data\",\"type\":\"File\"},\"second\":{\"name\":\"File type\",\"type\":\"Text\"}},\"extensionName\":\"Outlook Extension\"}";
        String requestJson2 = "{\"requestName\":\"Parse Spreadsheet\",\"inputs\":{\"first\":{\"name\":\"File\",\"type\":\"File\"},\"second\":{\"name\":\"Sheet Name\",\"type\":\"Text\"},\"third\":{\"name\":\"Has Header\",\"type\":\"Boolean\"}},\"extensionName\":\"Outlook Extension\"}";

        Map<?, ?> map1 = GSON.fromJson(requestJson1, Map.class);
        Map<String, Object> map2 = GSON.fromJson(requestJson2, Map.class);

        Map<String, Object> requests = new HashMap<>();
        requests.put("Generate Spreadsheet", map1);
        requests.put("Parse Spreadsheet", map2);

        String query = "generate a spread sheet with name 'Accounts data' and type of csv";

        Map<String, Object> request2 = new HashMap<>();
        request2.put("requests", requests);
        String answer = getResponseFromChatGPT(query, variables, request2);
        validateAskASystemResponse(answer, "Test 4", "Generate Spreadsheet");
    }

    @SuppressWarnings("unchecked")
    @Test
    void testGenerateSpreadsheetWithSheetNameAndFileType() throws Exception {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Sheet Id", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Sheet Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Annual spend", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Account details", "List", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Device type", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Payment history", "Text", "current", Map.of(), new ArrayList<>())
        );

        String requestJson1 = "{\"requestName\":\"Generate Spreadsheet\",\"inputs\":{\"first\":{\"name\":\"Data\",\"type\":\"File\"},\"second\":{\"name\":\"File type\",\"type\":\"Text\"}},\"extensionName\":\"Outlook Extension\"}";
        String requestJson2 = "{\"requestName\":\"Parse Spreadsheet\",\"inputs\":{\"first\":{\"name\":\"File\",\"type\":\"File\"},\"second\":{\"name\":\"Sheet Name\",\"type\":\"Text\"},\"third\":{\"name\":\"Has Header\",\"type\":\"Boolean\"}},\"extensionName\":\"Outlook Extension\"}";

        Map<?, ?> map1 = GSON.fromJson(requestJson1, Map.class);
        Map<String, Object> map2 = GSON.fromJson(requestJson2, Map.class);

        Map<String, Object> requests = new HashMap<>();
        requests.put("Generate Spreadsheet", map1);
        requests.put("Parse Spreadsheet", map2);

        String query = "generate a spread sheet with name sheet name and type of xlsx";
        Map<String, Object> request2 = new HashMap<>();
        request2.put("requests", requests);
        String answer = getResponseFromChatGPT(query, variables, request2);
        validateAskASystemResponse(answer, "Test 5", "Generate Spreadsheet");
    }


    @SuppressWarnings("unchecked")
    @Test
    void testParseSpreadsheetWithoutHeader() throws Exception {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Sheet Id", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Sheet Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Annual spend", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Finance Sheet", "File", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Account details", "List", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Device type", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Payment history", "Text", "current", Map.of(), new ArrayList<>())
        );

        String requestJson1 = "{\"requestName\":\"Generate Spreadsheet\",\"inputs\":{\"first\":{\"name\":\"Data\",\"type\":\"File\"},\"second\":{\"name\":\"File type\",\"type\":\"Text\"}},\"extensionName\":\"Spreadsheet Generator\"}";
        String requestJson2 = "{\"requestName\":\"Parse Spreadsheet\",\"inputs\":{\"first\":{\"name\":\"File\",\"type\":\"File\"},\"second\":{\"name\":\"Sheet Name\",\"type\":\"Text\"},\"third\":{\"name\":\"Has Header\",\"type\":\"Boolean\"}},\"extensionName\":\"Spreadsheet Parser\"}";

        Map<String, Object> map1 = GSON.fromJson(requestJson1, Map.class);
        Map<String, Object> map2 = GSON.fromJson(requestJson2, Map.class);

        Map<String, Object> requests = new HashMap<>();
        requests.put("Generate Spreadsheet", map1);
        requests.put("Parse Spreadsheet", map2);

        String query = "parse a finance spread sheet with name sheet name and type of xlsx without headers";

        Map<String, Object> options = new HashMap<>();
        options.put("requests", requests);
        String answer = getResponseFromChatGPT(query, variables, options);
        validateAskASystemResponse(answer, "Test 6", "Parse Spreadsheet");
    }

    /**
     * Helper method to get response from LLM (OpenAI or Claude based on configuration)
     */
    String getResponseFromChatGPT(String query, List<AIContextVariable> variables, Map<String, Object> requests) {
        PromptBuilder promptBuilder = PromptProviderFactory.get(ASK_A_SYSTEM.toString(), variables, requests, query);
        assert promptBuilder != null;
        String prompt = promptBuilder.build();

        LOGGER.info("Generated prompt: {}", prompt);

        String response;
        if (USE_OPENAI) {
            response = openAiService.getAnswerFromOpenAi(prompt, null);
        } else {
            response = claudeService.getAnswerFromClaude(prompt,  null, null, null, null);
        }

        LOGGER.info("LLM raw response: {}", response);
        return response;
    }

    /**
     * Helper method to validate Ask a System response structure
     * Expected JSON structure:
     * {
     * "matchedRequest": "...",
     * "inputParams": [...],
     * "matchedExtension": "...",
     * "title": "..."
     * }
     */
    void validateAskASystemResponse(String answer, String testName, String expectedRequest) throws Exception {
        assertNotNull(answer, testName + ": Response should not be null");
        LOGGER.info("{} - Response: {}", testName, answer);

        ObjectMapper objectMapper = new ObjectMapper();
        Map<String, Object> map = objectMapper.readValue(answer, Map.class);

        // Validate required fields
        assertNotNull(map.get("matchedRequest"), testName + ": 'matchedRequest' field should be present");
        assertNotNull(map.get("inputParams"), testName + ": 'inputParams' field should be present");

        if (expectedRequest != null) {
            Assertions.assertEquals(expectedRequest, map.get("matchedRequest"));
        }

        LOGGER.info("{} - Validation successful. Matched Request: {}, Input Params: {}",
                testName, map.get("matchedRequest"), map.get("inputParams"));
    }

    @SuppressWarnings("unchecked")
    @Test
    void testSendEmailWithAttachment() throws Exception {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Recipient Email", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Email Subject", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Email Body", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Attachment File", "File", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("CC Recipients", "List", "current", Map.of(), new ArrayList<>())
        );

        String requestJson1 = "{\"requestName\":\"Send Email\",\"inputs\":{\"first\":{\"name\":\"To\",\"type\":\"Text\"},\"second\":{\"name\":\"Subject\",\"type\":\"Text\"},\"third\":{\"name\":\"Body\",\"type\":\"Text\"}},\"extensionName\":\"Email Service\"}";
        String requestJson2 = "{\"requestName\":\"Send Email with Attachment\",\"inputs\":{\"first\":{\"name\":\"To\",\"type\":\"Text\"},\"second\":{\"name\":\"Subject\",\"type\":\"Text\"},\"third\":{\"name\":\"Body\",\"type\":\"Text\"},\"fourth\":{\"name\":\"Attachment\",\"type\":\"File\"}},\"extensionName\":\"Email Service\"}";

        Map<String, Object> map1 = GSON.fromJson(requestJson1, Map.class);
        Map<String, Object> map2 = GSON.fromJson(requestJson2, Map.class);

        Map<String, Object> requests = new HashMap<>();
        requests.put("Send Email", map1);
        requests.put("Send Email with Attachment", map2);

        String query = "Send an email to recipient email with subject and body, and attach the attachment file";

        Map<String, Object> request2 = new HashMap<>();
        request2.put("requests", requests);
        String answer = getResponseFromChatGPT(query, variables, request2);
        validateAskASystemResponse(answer, "Test 7", "Send Email with Attachment");
    }

    @SuppressWarnings("unchecked")
    @Test
    void testCreateDatabaseRecord() throws Exception {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Customer Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Customer Email", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Customer Phone", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Account Type", "Text", "current", Map.of(), new ArrayList<>())
        );

        String requestJson1 = "{\"requestName\":\"Create Customer Record\",\"inputs\":{\"first\":{\"name\":\"Name\",\"type\":\"Text\"},\"second\":{\"name\":\"Email\",\"type\":\"Text\"},\"third\":{\"name\":\"Phone\",\"type\":\"Text\"}},\"extensionName\":\"Database Service\"}";
        String requestJson2 = "{\"requestName\":\"Update Customer Record\",\"inputs\":{\"first\":{\"name\":\"CustomerId\",\"type\":\"Text\"},\"second\":{\"name\":\"Name\",\"type\":\"Text\"}},\"extensionName\":\"Database Service\"}";

        Map<String, Object> map1 = GSON.fromJson(requestJson1, Map.class);
        Map<String, Object> map2 = GSON.fromJson(requestJson2, Map.class);

        Map<String, Object> requests = new HashMap<>();
        requests.put("Create Customer Record", map1);
        requests.put("Update Customer Record", map2);

        String query = "Create a new customer record with name, email, and phone";

        Map<String, Object> request2 = new HashMap<>();
        request2.put("requests", requests);
        String answer = getResponseFromChatGPT(query, variables, request2);
        validateAskASystemResponse(answer, "Test 8", "Create Customer Record");
    }

    @SuppressWarnings("unchecked")
    @Test
    void testFetchWeatherData() throws Exception {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("City Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Country Code", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Temperature Unit", "Text", "current", Map.of(), new ArrayList<>())
        );

        String requestJson1 = "{\"requestName\":\"Get Current Weather\",\"inputs\":{\"first\":{\"name\":\"City\",\"type\":\"Text\"}},\"extensionName\":\"Weather API\"}";
        String requestJson2 = "{\"requestName\":\"Get Weather Forecast\",\"inputs\":{\"first\":{\"name\":\"City\",\"type\":\"Text\"},\"second\":{\"name\":\"Days\",\"type\":\"Number\"}},\"extensionName\":\"Weather API\"}";

        Map<String, Object> map1 = GSON.fromJson(requestJson1, Map.class);
        Map<String, Object> map2 = GSON.fromJson(requestJson2, Map.class);

        Map<String, Object> requests = new HashMap<>();
        requests.put("Get Current Weather", map1);
        requests.put("Get Weather Forecast", map2);

        String query = "Get the current weather for city name";

        Map<String, Object> request2 = new HashMap<>();
        request2.put("requests", requests);
        String answer = getResponseFromChatGPT(query, variables, request2);
        validateAskASystemResponse(answer, "Test 9", "Get Current Weather");
    }

    @SuppressWarnings("unchecked")
    @Test
    void testUploadFileToStorage() throws Exception {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("File Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("File Content", "File", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Storage Path", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("File Size", "Number", "current", Map.of(), new ArrayList<>())
        );

        String requestJson1 = "{\"requestName\":\"Upload File\",\"inputs\":{\"first\":{\"name\":\"File\",\"type\":\"File\"},\"second\":{\"name\":\"Path\",\"type\":\"Text\"}},\"extensionName\":\"Storage Service\"}";
        String requestJson2 = "{\"requestName\":\"Download File\",\"inputs\":{\"first\":{\"name\":\"Path\",\"type\":\"Text\"}},\"extensionName\":\"Storage Service\"}";

        Map<String, Object> map1 = GSON.fromJson(requestJson1, Map.class);
        Map<String, Object> map2 = GSON.fromJson(requestJson2, Map.class);

        Map<String, Object> requests = new HashMap<>();
        requests.put("Upload File", map1);
        requests.put("Download File", map2);

        String query = "Upload file content to storage path";

        Map<String, Object> request2 = new HashMap<>();
        request2.put("requests", requests);
        String answer = getResponseFromChatGPT(query, variables, request2);
        validateAskASystemResponse(answer, "Test 10", "Upload File");
    }

    @SuppressWarnings("unchecked")
    @Test
    void testProcessPayment() throws Exception {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Payment Amount", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Payment Method", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Customer ID", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Transaction ID", "Text", "current", Map.of(), new ArrayList<>())
        );

        String requestJson1 = "{\"requestName\":\"Process Payment\",\"inputs\":{\"first\":{\"name\":\"Amount\",\"type\":\"Number\"},\"second\":{\"name\":\"Method\",\"type\":\"Text\"},\"third\":{\"name\":\"CustomerId\",\"type\":\"Text\"}},\"extensionName\":\"Payment Gateway\"}";
        String requestJson2 = "{\"requestName\":\"Refund Payment\",\"inputs\":{\"first\":{\"name\":\"TransactionId\",\"type\":\"Text\"},\"second\":{\"name\":\"Amount\",\"type\":\"Number\"}},\"extensionName\":\"Payment Gateway\"}";

        Map<String, Object> map1 = GSON.fromJson(requestJson1, Map.class);
        Map<String, Object> map2 = GSON.fromJson(requestJson2, Map.class);

        Map<String, Object> requests = new HashMap<>();
        requests.put("Process Payment", map1);
        requests.put("Refund Payment", map2);

        String query = "Process a payment of payment amount using payment method for customer ID";

        Map<String, Object> request2 = new HashMap<>();
        request2.put("requests", requests);
        String answer = getResponseFromChatGPT(query, variables, request2);
        validateAskASystemResponse(answer, "Test 11", "Process Payment");
    }

    @SuppressWarnings("unchecked")
    @Test
    void testGenerateReport() throws Exception {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Report Type", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Start Date", "Date", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("End Date", "Date", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Report Data", "List", "current", Map.of(), new ArrayList<>())
        );

        String requestJson1 = "{\"requestName\":\"Generate Sales Report\",\"inputs\":{\"first\":{\"name\":\"StartDate\",\"type\":\"Date\"},\"second\":{\"name\":\"EndDate\",\"type\":\"Date\"}},\"extensionName\":\"Reporting Service\"}";
        String requestJson2 = "{\"requestName\":\"Generate Custom Report\",\"inputs\":{\"first\":{\"name\":\"ReportType\",\"type\":\"Text\"},\"second\":{\"name\":\"Data\",\"type\":\"List\"}},\"extensionName\":\"Reporting Service\"}";

        Map<String, Object> map1 = GSON.fromJson(requestJson1, Map.class);
        Map<String, Object> map2 = GSON.fromJson(requestJson2, Map.class);

        Map<String, Object> requests = new HashMap<>();
        requests.put("Generate Sales Report", map1);
        requests.put("Generate Custom Report", map2);

        String query = "Generate a sales report from start date to end date";

        Map<String, Object> request2 = new HashMap<>();
        request2.put("requests", requests);
        String answer = getResponseFromChatGPT(query, variables, request2);
        validateAskASystemResponse(answer, "Test 12", "Generate Sales Report");
    }

    @SuppressWarnings("unchecked")
    @Test
    void testScheduleAppointment() throws Exception {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Appointment Date", "Date", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Appointment Time", "Time", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Patient Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Doctor Name", "Text", "current", Map.of(), new ArrayList<>())
        );

        String requestJson1 = "{\"requestName\":\"Schedule Appointment\",\"inputs\":{\"first\":{\"name\":\"Date\",\"type\":\"Date\"},\"second\":{\"name\":\"Time\",\"type\":\"Time\"},\"third\":{\"name\":\"PatientName\",\"type\":\"Text\"}},\"extensionName\":\"Appointment Service\"}";
        String requestJson2 = "{\"requestName\":\"Cancel Appointment\",\"inputs\":{\"first\":{\"name\":\"AppointmentId\",\"type\":\"Text\"}},\"extensionName\":\"Appointment Service\"}";

        Map<String, Object> map1 = GSON.fromJson(requestJson1, Map.class);
        Map<String, Object> map2 = GSON.fromJson(requestJson2, Map.class);

        Map<String, Object> requests = new HashMap<>();
        requests.put("Schedule Appointment", map1);
        requests.put("Cancel Appointment", map2);

        String query = "Schedule an appointment for patient name on appointment date at appointment time";

        Map<String, Object> request2 = new HashMap<>();
        request2.put("requests", requests);
        String answer = getResponseFromChatGPT(query, variables, request2);
        validateAskASystemResponse(answer, "Test 13", "Schedule Appointment");
    }

    @SuppressWarnings("unchecked")
    @Test
    void testSendSMSNotification() throws Exception {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Phone Number", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Message Text", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Sender Name", "Text", "current", Map.of(), new ArrayList<>())
        );

        String requestJson1 = "{\"requestName\":\"Send SMS\",\"inputs\":{\"first\":{\"name\":\"PhoneNumber\",\"type\":\"Text\"},\"second\":{\"name\":\"Message\",\"type\":\"Text\"}},\"extensionName\":\"SMS Service\"}";
        String requestJson2 = "{\"requestName\":\"Send Bulk SMS\",\"inputs\":{\"first\":{\"name\":\"PhoneNumbers\",\"type\":\"List\"},\"second\":{\"name\":\"Message\",\"type\":\"Text\"}},\"extensionName\":\"SMS Service\"}";

        Map<String, Object> map1 = GSON.fromJson(requestJson1, Map.class);
        Map<String, Object> map2 = GSON.fromJson(requestJson2, Map.class);

        Map<String, Object> requests = new HashMap<>();
        requests.put("Send SMS", map1);
        requests.put("Send Bulk SMS", map2);

        String query = "Send an SMS to phone number with message text";

        Map<String, Object> request2 = new HashMap<>();
        request2.put("requests", requests);
        String answer = getResponseFromChatGPT(query, variables, request2);
        validateAskASystemResponse(answer, "Test 14", "Send SMS");
    }

    @SuppressWarnings("unchecked")
    @Test
    void testCreateTicket() throws Exception {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Ticket Title", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Ticket Description", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Priority Level", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Assigned To", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Category", "Text", "current", Map.of(), new ArrayList<>())
        );

        String requestJson1 = "{\"requestName\":\"Create Support Ticket\",\"inputs\":{\"first\":{\"name\":\"Title\",\"type\":\"Text\"},\"second\":{\"name\":\"Description\",\"type\":\"Text\"},\"third\":{\"name\":\"Priority\",\"type\":\"Text\"}},\"extensionName\":\"Ticketing System\"}";
        String requestJson2 = "{\"requestName\":\"Update Ticket Status\",\"inputs\":{\"first\":{\"name\":\"TicketId\",\"type\":\"Text\"},\"second\":{\"name\":\"Status\",\"type\":\"Text\"}},\"extensionName\":\"Ticketing System\"}";

        Map<String, Object> map1 = GSON.fromJson(requestJson1, Map.class);
        Map<String, Object> map2 = GSON.fromJson(requestJson2, Map.class);

        Map<String, Object> requests = new HashMap<>();
        requests.put("Create Support Ticket", map1);
        requests.put("Update Ticket Status", map2);

        String query = "Create a support ticket with title, description, and priority level";

        Map<String, Object> request2 = new HashMap<>();
        request2.put("requests", requests);
        String answer = getResponseFromChatGPT(query, variables, request2);
        validateAskASystemResponse(answer, "Test 15", "Create Support Ticket");
    }
}
