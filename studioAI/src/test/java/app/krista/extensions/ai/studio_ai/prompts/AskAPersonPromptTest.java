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
import com.fasterxml.jackson.core.type.TypeReference;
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

import static app.krista.extensions.ai.studio_ai.constants.StepType.ASK_A_PERSON;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Test cases for Ask a Person prompt.
 * <p>
 * These tests make actual LLM API calls to verify prompt generation.
 * Configure which LLM to use by setting USE_OPENAI flag.
 * <p>
 * NOTE: These tests are DISABLED by default - they make actual LLM API calls.
 * Remove @Disabled annotation to run them manually.
 */
@Disabled
class AskAPersonPromptTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(AskAPersonPromptTest.class);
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

    @Test
    void testAskAPersonPrompt() throws Exception {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Customer", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Years as customer", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Annual spend", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Number of devices", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Device type", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Payment history", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Discount value", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Discount decision Confidence score", "Number", "current", Map.of(), new ArrayList<>()));

        Map<String, Object> options = new HashMap<>();
        Map<String, String> rolesTemplate = new HashMap<>();
        rolesTemplate.put("Buyer", "Buyer");
        rolesTemplate.put("Seller", "Seller");
        rolesTemplate.put("Contractor", "Contractor");
        options.put("roles", rolesTemplate);

        String query = "I have discount confidence score, please ask user to confirm discount value and inform this to Buyer. Create two paths one for claiming the discount and another to cancel the order.";
        String prompt = getPrompt(query, variables, options);

        String answer = getResponseFromLLM(prompt);
        LOGGER.info("Test 1 - Response: {}", answer);
        validateAskAPersonResponse(answer, "Test 1");
    }

    String getPrompt(String query, List<AIContextVariable> variables, Map<String, Object> options) {
        PromptBuilder promptBuilder = PromptProviderFactory.get(ASK_A_PERSON.toString(), variables, options, query);
        assert promptBuilder != null;
        return promptBuilder.build();
    }

    /**
     * Helper method to get response from LLM (OpenAI or Claude based on configuration)
     */
    String getResponseFromLLM(String prompt) {
        if (USE_OPENAI) {
            return openAiService.getAnswerFromOpenAi(prompt, null);
        } else {
            return claudeService.getAnswerFromClaude(prompt,  null, null, null, null);
        }
    }

    /**
     * Helper method to validate Ask a Person response structure
     * Expected JSON structure:
     * {
     * "variables": [{"name": "...", "dataType": "...", "isRequired": true/false}],
     * "message": "...",
     * "paths": [...],
     * "roles": [...],
     * "title": "..."
     * }
     */
    @SuppressWarnings("unchecked")
    void validateAskAPersonResponse(String answer, String testName) throws Exception {
        assertNotNull(answer, testName + ": Response should not be null");

        ObjectMapper objectMapper = new ObjectMapper();
        Map<String, Object> map = objectMapper.readValue(answer, Map.class);

        // Validate required fields
        assertNotNull(map.get("variables"), testName + ": 'variables' field should be present");
        assertNotNull(map.get("message"), testName + ": 'message' field should be present");
        assertNotNull(map.get("roles"), testName + ": 'roles' field should be present");
        assertNotNull(map.get("paths"), testName + ": 'paths' field should be present");
        assertNotNull(map.get("title"), testName + ": 'title' field should be present");

        // Validate variables structure
        List<Map<String, Object>> variablesList = (List<Map<String, Object>>) map.get("variables");
        if (!variablesList.isEmpty()) {
            for (Map<String, Object> variable : variablesList) {
                assertNotNull(variable.get("name"), testName + ": Variable should have 'name' field");
                assertNotNull(variable.get("dataType"), testName + ": Variable should have 'dataType' field");
                // isRequired is optional with default true
            }
        }

        LOGGER.info("{} - Validation successful. Title: {}, Variables count: {}, Roles: {}, Paths: {}",
                testName, map.get("title"), variablesList.size(), map.get("roles"), map.get("paths"));
    }

    @Test
    void testAskAPersonPrompt1() throws Exception {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Age", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Sex", "Pick One", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("BP", "Pick One", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Cholesterol", "Pick One", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Sodium to Potassium ratio", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Payment history", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Prescription", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Prescription Confidence Score", "Text", "current", Map.of(), new ArrayList<>()));

        Map<String, Object> options = new HashMap<>();
        Map<String, String> rolesTemplate = new HashMap<>();
        rolesTemplate.put("Patient", "Patient");
        rolesTemplate.put("Nurse", "Nurse");
        rolesTemplate.put("Doctor", "Doctor");
        options.put("roles", rolesTemplate);

        String query = "Ask a doctor’s recommendation based on age and BP and create paths to either Change Prescription or Admit the Patient";
        String prompt = getPrompt(query, variables, options);

        String answer = getResponseFromLLM(prompt);
        LOGGER.info("Test 2 - Response: {}", answer);
        validateAskAPersonResponse(answer, "Test 2");
    }

    @Test
    void testAskAPersonPrompt2() throws Exception {
        List<AIContextVariable> variables = List.of(new AIContextVariable("Filename", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Age", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Sex", "Pick One", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("BP", "Pick One", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Cholesterol", "Pick One", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Sodium to Potassium ratio", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Prescription", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Prescription Confidence Score", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Doctor Prescription", "Text", "current", Map.of(), new ArrayList<>()));

        Map<String, Object> options = new HashMap<>();
        Map<String, String> rolesTemplate = new HashMap<>();
        rolesTemplate.put("Buyer", "Buyer");
        rolesTemplate.put("Seller", "Seller");
        rolesTemplate.put("Contractor", "Contractor");
        options.put("roles", rolesTemplate);

        String query = "Ask the user if he wants to order prescription from a pharmacy. Create two paths one to place the order and another to cancel it.";

        String prompt = getPrompt(query, variables, options);

        String answer = getResponseFromLLM(prompt);
        LOGGER.info("Test 3 - Response: {}", answer);
        validateAskAPersonResponse(answer, "Test 3");
    }

    @Test
    void testAskAPersonPrompt3() throws Exception {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Label", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Page Number", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Page Size", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Mails", "List", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("The Request type", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Description", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Email", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Text to Interpret", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Sentiment", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Label", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Emotion", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Priority", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Category", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Category Confidence Score", "Text", "current", Map.of(), new ArrayList<>()));

        Map<String, Object> options = new HashMap<>();
        Map<String, String> rolesTemplate = new HashMap<>();
        rolesTemplate.put("Sender", "Sender");
        rolesTemplate.put("Receiver", "Receiver");
        rolesTemplate.put("Author", "Author");
        rolesTemplate.put("Reader", "Reader");
        options.put("roles", rolesTemplate);

        String query = "inform a user that we got low confidence and ask to confirm a Category";

        String prompt = getPrompt(query, variables, options);

        String answer = getResponseFromLLM(prompt);
        LOGGER.info("Test 4 - Response: {}", answer);
        validateAskAPersonResponse(answer, "Test 4");
    }

    @Test
    void testAskAPersonPrompt4() throws Exception {
        List<AIContextVariable> variables = List.of(new AIContextVariable("Filename", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Input File", "File", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Sheet", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Data", "List", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Email", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Category", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Category Confidence Score", "Number", "current", Map.of(), new ArrayList<>()));

        Map<String, Object> options = new HashMap<>();
        Map<String, String> rolesTemplate = new HashMap<>();
        rolesTemplate.put("Sender", "Sender");
        rolesTemplate.put("Receiver", "Receiver");
        rolesTemplate.put("Author", "Author");
        rolesTemplate.put("Reader", "Reader");
        options.put("roles", rolesTemplate);

        String query = "inform a user that we got moderate confidence and ask to confirm a Category. Create two paths, one to Add more data and another to manually enter Category";

        String prompt = getPrompt(query, variables, options);

        String answer = getResponseFromLLM(prompt);
        LOGGER.info("Test 5 - Response: {}", answer);
        validateAskAPersonResponse(answer, "Test 5");
    }

    @Test
    void testAskAPersonPrompt5() throws Exception {
        List<AIContextVariable> variables = List.of(new AIContextVariable("Filename", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Email", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Predicted Request Form", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Predicted Request type", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Predicted Topic", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Predicted Support Request Owner", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Subject", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Body", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Lowest Prediction Confidence", "Number", "current", Map.of(), new ArrayList<>()));

        Map<String, Object> options = new HashMap<>();
        Map<String, String> rolesTemplate = new HashMap<>();
        rolesTemplate.put("Sender", "Sender");
        rolesTemplate.put("Receiver", "Receiver");
        rolesTemplate.put("Author", "Author");
        rolesTemplate.put("Reader", "Reader");
        options.put("roles", rolesTemplate);

        String query = "inform a user that This Krista conversation is running in AI Collaboration Mode. The lowest prediction confidence score is Lowest Prediction Confidence. And ask, Would you like to review the predictions before creating a ticket in Salesforce? Then, create paths for Reviewing predictions and Proceeding with creating the ticket.";

        String prompt = getPrompt(query, variables, options);

        String answer = getResponseFromLLM(prompt);
        LOGGER.info("Test 6 - Response: {}", answer);
        validateAskAPersonResponse(answer, "Test 6");
    }

    @Test
    void testAskAPersonPrompt6() throws Exception {
        List<AIContextVariable> variables = List.of(new AIContextVariable("Filename", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Email", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Predicted Request Form", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Predicted Request type", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Predicted Topic", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Predicted Support Request Owner", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Subject", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Body", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Lowest Prediction Confidence", "Number", "current", Map.of(), new ArrayList<>()));

        Map<String, Object> options = new HashMap<>();
        Map<String, String> rolesTemplate = new HashMap<>();
        rolesTemplate.put("Sender", "Sender");
        rolesTemplate.put("Receiver", "Receiver");
        rolesTemplate.put("Author", "Author");
        rolesTemplate.put("Reader", "Reader");
        options.put("roles", rolesTemplate);

        String query = "Ask to select a correct topic, and inform predicted value of topic to the receiver and reader";

        String prompt = getPrompt(query, variables, options);
        String answer = getResponseFromLLM(prompt);
        LOGGER.info("Test 7 - Response: {}", answer);
        validateAskAPersonResponse(answer, "Test 7");
    }

    @Test
    void testAskAPersonPrompt7() throws Exception {
        List<AIContextVariable> variables = List.of(new AIContextVariable("Filename", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Customer Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Appointment Date Form", "Date", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Appointment Time", "Time", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Service Type", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Confirmation Number", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Confirmation Confidence Score", "Number", "current", Map.of(), new ArrayList<>()));

        Map<String, Object> options = new HashMap<>();
        Map<String, String> rolesTemplate = new HashMap<>();
        rolesTemplate.put("Customer", "Customer");
        rolesTemplate.put("Service Provider", "Service Provider");
        rolesTemplate.put("Administrator", "Administrator");
        options.put("roles", rolesTemplate);

        String query = "Inform the Customer that their service appointment has been scheduled for Appointment Date at Appointment Time. The confirmation number is Confirmation Number. Ask, “Would you like to confirm your appointment?” Then, create paths for confirming the appointment and rescheduling it.";

        String prompt = getPrompt(query, variables, options);

        String answer = getResponseFromLLM(prompt);
        LOGGER.info("Test 8 - Response: {}", answer);
        validateAskAPersonResponse(answer, "Test 8");
    }

    @Test
    void testAskAPersonPrompt8() throws Exception {
        List<AIContextVariable> variables = List.of(new AIContextVariable("Filename", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Member Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Membership Expiry Date", "Date", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Renewal Fee", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Renewal Discount", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Renewal Confidence Score", "Number", "current", Map.of(), new ArrayList<>()));

        Map<String, Object> options = new HashMap<>();
        Map<String, String> rolesTemplate = new HashMap<>();
        rolesTemplate.put("Member", "Member");
        rolesTemplate.put("Administrator", "Administrator");
        rolesTemplate.put("Support Agent", "Support Agent");
        options.put("roles", rolesTemplate);

        String query = "Inform Member that their membership is set to expire on Membership Expiry Date. The renewal fee is Renewal Fee with a discount of Renewal Discount. Ask, “Would you like to proceed with renewing your membership?” Then, create paths for renewing the membership and contacting support for more information.";

        String prompt = getPrompt(query, variables, options);

        String answer = getResponseFromLLM(prompt);
        LOGGER.info("Test 9 - Response: {}", answer);
        validateAskAPersonResponse(answer, "Test 9");
    }

    @Test
    void testAskAPersonPrompt9() throws Exception {
        List<AIContextVariable> variables = List.of(new AIContextVariable("Filename", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Customer Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Order Number", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Product Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Return Reason", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Return Instructions", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Return Confidence Score", "Number", "current", Map.of(), new ArrayList<>()));

        Map<String, Object> options = new HashMap<>();
        Map<String, String> rolesTemplate = new HashMap<>();
        rolesTemplate.put("Customer", "Customer");
        rolesTemplate.put("Support Agent", "Support Agent");
        rolesTemplate.put("Warehouse Staff", "Warehouse Staff");
        options.put("roles", rolesTemplate);

        String query = "Inform Member that their membership is set to expire on Membership Expiry Date. The renewal fee is Renewal Fee with a discount of Renewal Discount. Ask, “Would you like to proceed with renewing your membership?” Then, create paths for renewing the membership and contacting support for more information.";

        String prompt = getPrompt(query, variables, options);

        String answer = getResponseFromLLM(prompt);
        LOGGER.info("Test 10 - Response: {}", answer);
        validateAskAPersonResponse(answer, "Test 10");
    }

    @Test
    void testAskAPersonPrompt10() throws Exception {
        List<AIContextVariable> variables = List.of(new AIContextVariable("Filename", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Subscriber Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Current Plan", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Proposed Plan", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Upgrade Fee", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Plan Upgrade Confidence Score", "Number", "current", Map.of(), new ArrayList<>()));

        Map<String, Object> options = new HashMap<>();
        Map<String, String> rolesTemplate = new HashMap<>();
        rolesTemplate.put("Subscriber", "Subscriber");
        rolesTemplate.put("Account Manager", "Account Manager");
        rolesTemplate.put("Billing Specialist", "Billing Specialist");
        options.put("roles", rolesTemplate);

        String query = "Inform about the opportunity to upgrade from Current Plan to Proposed Plan. The upgrade fee is Upgrade Fee. Ask, “Would you like to proceed with the plan upgrade?” Then, create paths for proceeding with the upgrade and declining the offer.";

        String prompt = getPrompt(query, variables, options);

        String answer = getResponseFromLLM(prompt);
        LOGGER.info("Test 11 - Response: {}", answer);
        validateAskAPersonResponse(answer, "Test 11");
    }

    @Test
    void testAskAPersonPrompt11() throws Exception {
        List<AIContextVariable> variables = List.of(new AIContextVariable("Filename", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Subscriber Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Current Plan", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Proposed Plan", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Upgrade Fee", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Plan Upgrade Confidence Score", "Number", "current", Map.of(), new ArrayList<>()));

        Map<String, Object> options = new HashMap<>();
        Map<String, String> rolesTemplate = new HashMap<>();
        rolesTemplate.put("Subscriber", "Subscriber");
        rolesTemplate.put("Account Manager", "Account Manager");
        rolesTemplate.put("Billing Specialist", "Billing Specialist");
        options.put("roles", rolesTemplate);

        String query = "I want to ask all developers about their daily status. I want to greet them with a welcome message and ask them the following information:1)What you did the previous day2) What you plan to do today3)Anything you are blocked upon. Everything put in message";

        String prompt = getPrompt(query, variables, options);
        String answer = getResponseFromLLM(prompt);
        LOGGER.info("Test 12 - Response: {}", answer);
        validateAskAPersonResponse(answer, "Test 12");
    }

    @Test
    void testAskAPersonPrompt12() throws Exception {
        List<AIContextVariable> variables = List.of(new AIContextVariable("Entity", "EntityReference", "current", Map.of(),
                List.of(new AIContextVariable("User Name", "Text", "current", Map.of(), new ArrayList<>()),
                        new AIContextVariable("User Age", "Number", "current", Map.of(), new ArrayList<>()))));
        Map<String, Object> options = new HashMap<>();
        Map<String, String> rolesTemplate = new HashMap<>();
        rolesTemplate.put("Manager", "Manager");
        options.put("roles", rolesTemplate);

        String query = "I want to greet entity user name with a welcome message and ask them the following information:1)What you did the previous day2) What you plan to do today3)Anything you are blocked upon. Everything put in message";

        String prompt = getPrompt(query, variables, options);
        String answer = getResponseFromLLM(prompt);
        LOGGER.info("Test 13 - Response: {}", answer);
        assertNotNull(answer);
        // Create ObjectMapper instance
        ObjectMapper objectMapper = new ObjectMapper();

        // Convert JSON string to Object
        Map<?, ?> tempMap = objectMapper.readValue(answer, Map.class);
        Map<String, Object> map = objectMapper.convertValue(tempMap, new TypeReference<>() {
        });

        assertNotNull(map.get("variables"));
        assertNotNull(map.get("message"));
    }

    @Test
    void testAskAPersonPrompt13() throws Exception {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Employee Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Leave Type", "Pick One", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Leave Start Date", "Date", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Leave End Date", "Date", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Leave Days", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Available Leave Balance", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Leave Approval Status", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Leave Confidence Score", "Number", "current", Map.of(), new ArrayList<>()));

        Map<String, Object> options = new HashMap<>();
        Map<String, String> rolesTemplate = new HashMap<>();
        rolesTemplate.put("Employee", "Employee");
        rolesTemplate.put("Manager", "Manager");
        rolesTemplate.put("HR Representative", "HR Representative");
        options.put("roles", rolesTemplate);

        String query = "Inform Employee that their leave request for Leave Type from Leave Start Date to Leave End Date (Leave Days days) has been received. Their current leave balance is Available Leave Balance days. Ask, 'Would you like to proceed with submitting this leave request?' Then, create paths for submitting the request and modifying the dates.";

        String prompt = getPrompt(query, variables, options);

        String answer = getResponseFromLLM(prompt);
        LOGGER.info("Test 14 - Response: {}", answer);
        validateAskAPersonResponse(answer, "Test 14");
    }

    @Test
    void testAskAPersonPrompt14() throws Exception {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Student Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Course Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Instructor Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Assignment Title", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Due Date", "Date", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Submission Status", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Grade", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Feedback", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Grade Confidence Score", "Number", "current", Map.of(), new ArrayList<>()));

        Map<String, Object> options = new HashMap<>();
        Map<String, String> rolesTemplate = new HashMap<>();
        rolesTemplate.put("Student", "Student");
        rolesTemplate.put("Instructor", "Instructor");
        rolesTemplate.put("Teaching Assistant", "Teaching Assistant");
        rolesTemplate.put("Academic Advisor", "Academic Advisor");
        options.put("roles", rolesTemplate);

        String query = "Inform Student that their assignment 'Assignment Title' for Course Name has been graded. The grade is Grade with the following feedback: Feedback. The confidence score for this grade is Grade Confidence Score. Ask, 'Would you like to request a grade review or accept the grade?' Then, create paths for requesting a review, accepting the grade, and scheduling a meeting with the instructor.";

        String prompt = getPrompt(query, variables, options);

        String answer = getResponseFromLLM(prompt);
        LOGGER.info("Test 15 - Response: {}", answer);
        validateAskAPersonResponse(answer, "Test 15");
    }

}