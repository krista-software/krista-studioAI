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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.StepType.INFORM_A_PERSON;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Test cases for InformAPersonPrompt.
 * <p>
 * These tests make actual LLM API calls to verify prompt generation.
 * Configure which LLM to use by setting USE_OPENAI flag.
 * <p>
 * NOTE: These tests are DISABLED by default - they make actual LLM API calls.
 * Remove @Disabled annotation to run them manually.
 */
@Disabled
class InformAPersonPromptTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(InformAPersonPromptTest.class);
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
    void testInformAPersonPrompt() throws Exception {
        List<AIContextVariable> variables = List.of(new AIContextVariable("Filename", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Folder", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Target File name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Target Folder", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Bucket Details", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Files", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("File Id", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Folder Id", "Text", "current", Map.of(), new ArrayList<>()));

        Map<String, Object> options = new HashMap<>();
        Map<String, String> rolesTemplate = new HashMap<>();
        rolesTemplate.put("Reader", "Reader");
        rolesTemplate.put("Writer", "Writer");
        rolesTemplate.put("Owner", "Owner");
        options.put("roles", rolesTemplate);

        String query = "Inform bucket details, files, file id and folder id to reader";

        String answer = getResponseFromChatGPT(query, variables, options);
        validateInformAPersonResponse(answer, "testInformAPersonPrompt");
    }

    @Test
    void testInformUserResourceFileNotFound() throws Exception {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Filename", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Folder", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Target File name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Target Folder", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Bucket Details", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Files", "List", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("File Id", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Folder Id", "Text", "current", Map.of(), new ArrayList<>())
        );

        Map<String, String> rolesTemplate = new HashMap<>();
        rolesTemplate.put("Author", "Author");
        rolesTemplate.put("Editor", "Editor");
        rolesTemplate.put("Reader", "Reader");

        Map<String, Object> options = new HashMap<>();
        options.put("roles", rolesTemplate);

        String query = "Inform the user that resource files not found so we are aborting copy.";

        String answer = getResponseFromChatGPT(query, variables, options);
        validateInformAPersonResponse(answer, "testInformUserResourceFileNotFound");
    }

    @Test
    void testInformPersonAboutTargetFolder() throws Exception {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("File to Upload", "File", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Target Folder", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Replace existing file", "Boolean", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Folder List", "List", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Target Folder", "Text", "current", Map.of(), new ArrayList<>())
        );

        Map<String, String> rolesTemplate = new HashMap<>();
        rolesTemplate.put("Author", "Author");
        rolesTemplate.put("Editor", "Editor");
        rolesTemplate.put("Reader", "Reader");

        Map<String, Object> options = new HashMap<>();
        options.put("roles", rolesTemplate);

        String query = "Inform person about target folder";

        String answer = getResponseFromChatGPT(query, variables, options);
        validateInformAPersonResponse(answer, "testInformPersonAboutTargetFolder");
    }

    @Test
    void testInformCustomersAboutDiscountReview() throws Exception {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Customer", "Text", "current", Map.of(), new ArrayList<>())
        );

        Map<String, String> rolesTemplate = new HashMap<>();
        rolesTemplate.put("Customer", "Customer");
        rolesTemplate.put("Seller", "Seller");
        rolesTemplate.put("Producer", "Producer");
        rolesTemplate.put("Manufacturer", "Manufacturer");

        Map<String, Object> options = new HashMap<>();
        options.put("roles", rolesTemplate);

        String query = "Inform customers I will review background for customer and use AI to determine discount";

        String answer = getResponseFromChatGPT(query, variables, options);
        validateInformAPersonResponse(answer, "testInformCustomersAboutDiscountReview");
    }

    @Test
    void testInformDetailsToNonBuyerRoles() throws Exception {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Customer", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Years as customer", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Annual spend", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Number of devices", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Device type", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Payment history", "Text", "current", Map.of(), new ArrayList<>())
        );

        Map<String, String> rolesTemplate = new HashMap<>();
        rolesTemplate.put("Buyer", "Buyer");
        rolesTemplate.put("Seller", "Seller");
        rolesTemplate.put("Contractor", "Contractor");

        Map<String, Object> options = new HashMap<>();
        options.put("roles", rolesTemplate);

        String query = "Inform all the details we got of customer to everyone except Buyer";

        String answer = getResponseFromChatGPT(query, variables, options);
        validateInformAPersonResponse(answer, "testInformDetailsToNonBuyerRoles");
    }

    @Test
    void testInformDiscountToBuyerAndAiBot() throws Exception {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Customer", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Years as customer", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Annual spend", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Number of devices", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Device type", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Payment history", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Discount decision", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Discount decision Confidence score", "Number", "current", Map.of(), new ArrayList<>())
        );

        Map<String, String> rolesTemplate = new HashMap<>();
        rolesTemplate.put("Buyer", "Buyer");
        rolesTemplate.put("Seller", "Seller");
        rolesTemplate.put("Contractor", "Contractor");
        rolesTemplate.put("Krista AI Bot", "Krista AI Bot");

        Map<String, Object> options = new HashMap<>();
        options.put("roles", rolesTemplate);

        String query = "Inform the results of how much discount we got with how much confidence to buyers and ai bot";

        String answer = getResponseFromChatGPT(query, variables, options);
        validateInformAPersonResponse(answer, "testInformDiscountToBuyerAndAiBot");
    }

    @Test
    void testInformPrescriptionRecommendation() throws Exception {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Age", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Sex", "Pick One", "current", Map.of("Options", "[“Male“, “Female“]"), List.of()),
                new AIContextVariable("BP", "Pick One", "current", Map.of("Options", "[“High“, “Low“]"), List.of()),
                new AIContextVariable("Cholesterol", "Pick One", "current", Map.of("Options", "[“High“, “Low“]"), List.of()),
                new AIContextVariable("Sodium to Potassium ratio", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Prescription", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Prescription Confidence Score", "Text", "current", Map.of(), new ArrayList<>())
        );

        Map<String, String> rolesTemplate = new HashMap<>();
        rolesTemplate.put("Buyer", "Buyer");
        rolesTemplate.put("Seller", "Seller");
        rolesTemplate.put("Medical Expert", "Medical Expert");
        rolesTemplate.put("Doctor", "Doctor");
        rolesTemplate.put("Nurse", "Nurse");

        Map<String, Object> options = new HashMap<>();
        options.put("roles", rolesTemplate);

        String query = "Inform the user that we recommend prescription";

        String answer = getResponseFromChatGPT(query, variables, options);
        validateInformAPersonResponse(answer, "testInformPrescriptionRecommendation");
    }

    @Test
    void testInformDoctorRecommendation() throws Exception {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Age", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Sex", "Pick One", "current", Map.of("Options", "[“Male“, “Female“]"), List.of()),
                new AIContextVariable("BP", "Pick One", "current", Map.of("High", "Low"), List.of()),
                new AIContextVariable("Cholesterol", "Pick One", "current", Map.of("High", "Low"), List.of()),
                new AIContextVariable("Sodium to Potassium ratio", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Prescription", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Prescription Confidence Score", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Doctor Prescription", "Text", "current", Map.of(), new ArrayList<>())
        );

        Map<String, String> rolesTemplate = new HashMap<>();
        rolesTemplate.put("Buyer", "Buyer");
        rolesTemplate.put("Seller", "Seller");
        rolesTemplate.put("Medical Expert", "Medical Expert");
        rolesTemplate.put("Doctor", "Doctor");
        rolesTemplate.put("Nurse", "Nurse");

        Map<String, Object> options = new HashMap<>();
        options.put("roles", rolesTemplate);

        String query = "Inform the user that doctor recommends prescription";

        String answer = getResponseFromChatGPT(query, variables, options);
        validateInformAPersonResponse(answer, "testInformDoctorRecommendation");
    }

    @Test
    void testInformOrderShipment() throws Exception {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Order ID", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Tracking Number", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Estimated Delivery Date", "Date", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Shipping Carrier", "Text", "current", Map.of(), new ArrayList<>())
        );

        Map<String, String> rolesTemplate = new HashMap<>();
        rolesTemplate.put("Customer", "Customer");
        rolesTemplate.put("Support Agent", "Support Agent");
        rolesTemplate.put("Logistics Manager", "Logistics Manager");

        Map<String, Object> options = new HashMap<>();
        options.put("roles", rolesTemplate);

        String query = "Inform the customer that their order has been shipped with tracking number and estimated delivery date";

        String answer = getResponseFromChatGPT(query, variables, options);
        validateInformAPersonResponse(answer, "testInformOrderShipment");
    }

    @Test
    void testInformPaymentConfirmation() throws Exception {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Transaction ID", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Amount", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Payment Method", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Payment Date", "Date", "current", Map.of(), new ArrayList<>())
        );

        Map<String, String> rolesTemplate = new HashMap<>();
        rolesTemplate.put("Customer", "Customer");
        rolesTemplate.put("Billing Specialist", "Billing Specialist");
        rolesTemplate.put("Account Manager", "Account Manager");

        Map<String, Object> options = new HashMap<>();
        options.put("roles", rolesTemplate);

        String query = "Inform the customer that their payment has been successfully processed";

        String answer = getResponseFromChatGPT(query, variables, options);
        validateInformAPersonResponse(answer, "testInformPaymentConfirmation");
    }

    @Test
    void testInformAppointmentReminder() throws Exception {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Appointment Date", "Date", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Appointment Time", "Time", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Doctor Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Location", "Text", "current", Map.of(), new ArrayList<>())
        );

        Map<String, String> rolesTemplate = new HashMap<>();
        rolesTemplate.put("Patient", "Patient");
        rolesTemplate.put("Receptionist", "Receptionist");
        rolesTemplate.put("Healthcare Provider", "Healthcare Provider");

        Map<String, Object> options = new HashMap<>();
        options.put("roles", rolesTemplate);

        String query = "Remind the patient about their upcoming appointment with doctor name at location";

        String answer = getResponseFromChatGPT(query, variables, options);
        validateInformAPersonResponse(answer, "testInformAppointmentReminder");
    }

    @Test
    void testInformAccountActivation() throws Exception {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Username", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Email", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Activation Date", "Date", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Account Type", "Text", "current", Map.of(), new ArrayList<>())
        );

        Map<String, String> rolesTemplate = new HashMap<>();
        rolesTemplate.put("User", "User");
        rolesTemplate.put("System Administrator", "System Administrator");
        rolesTemplate.put("Support Team", "Support Team");

        Map<String, Object> options = new HashMap<>();
        options.put("roles", rolesTemplate);

        String query = "Inform the user that their account has been successfully activated";

        String answer = getResponseFromChatGPT(query, variables, options);
        validateInformAPersonResponse(answer, "testInformAccountActivation");
    }

    @Test
    void testInformLeaveApproval() throws Exception {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Employee Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Leave Type", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Leave Start Date", "Date", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Leave End Date", "Date", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Approval Status", "Text", "current", Map.of(), new ArrayList<>())
        );

        Map<String, String> rolesTemplate = new HashMap<>();
        rolesTemplate.put("Employee", "Employee");
        rolesTemplate.put("Manager", "Manager");
        rolesTemplate.put("HR Representative", "HR Representative");

        Map<String, Object> options = new HashMap<>();
        options.put("roles", rolesTemplate);

        String query = "Inform the employee that their leave request has been approved";

        String answer = getResponseFromChatGPT(query, variables, options);
        validateInformAPersonResponse(answer, "testInformLeaveApproval");
    }

    @Test
    void testInformGradeRelease() throws Exception {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Student Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Course Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Grade", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Feedback", "Text", "current", Map.of(), new ArrayList<>())
        );

        Map<String, String> rolesTemplate = new HashMap<>();
        rolesTemplate.put("Student", "Student");
        rolesTemplate.put("Instructor", "Instructor");
        rolesTemplate.put("Teaching Assistant", "Teaching Assistant");

        Map<String, Object> options = new HashMap<>();
        options.put("roles", rolesTemplate);

        String query = "Inform the student that their grade for the course has been released";

        String answer = getResponseFromChatGPT(query, variables, options);
        validateInformAPersonResponse(answer, "testInformGradeRelease");
    }

    @Test
    void testInformTicketResolution() throws Exception {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Ticket ID", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Issue Description", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Resolution", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Resolved By", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Resolution Date", "Date", "current", Map.of(), new ArrayList<>())
        );

        Map<String, String> rolesTemplate = new HashMap<>();
        rolesTemplate.put("Customer", "Customer");
        rolesTemplate.put("Support Agent", "Support Agent");
        rolesTemplate.put("Technical Specialist", "Technical Specialist");

        Map<String, Object> options = new HashMap<>();
        options.put("roles", rolesTemplate);

        String query = "Inform the customer that their support ticket has been resolved";

        String answer = getResponseFromChatGPT(query, variables, options);
        validateInformAPersonResponse(answer, "testInformTicketResolution");
    }


    /**
     * Helper method to get response from LLM (OpenAI or Claude based on configuration)
     */
    String getResponseFromChatGPT(String query, List<AIContextVariable> variables, Map<String, Object> options) {
        PromptBuilder promptBuilder = PromptProviderFactory.get(INFORM_A_PERSON.toString(), variables, options, query);
        assert promptBuilder != null;
        String prompt = promptBuilder.build();

        LOGGER.info("Generated prompt: {}", prompt);

        String response;
        if (USE_OPENAI) {
            response = openAiService.getAnswerFromOpenAi(prompt, null);
        } else {
            response = claudeService.getAnswerFromClaude(prompt, null, null, null, null);
        }

        LOGGER.info("LLM raw response: {}", response);
        return response;
    }


    @SuppressWarnings("unchecked")
    void validateInformAPersonResponse(String answer, String testName) throws Exception {
        assertNotNull(answer, testName + ": Response should not be null");
        ObjectMapper objectMapper = new ObjectMapper();
        Map<String, Object> map = objectMapper.readValue(answer, Map.class);

        assertNotNull(map.get("variables"), testName + ": 'variables' field should be present");
        assertNotNull(map.get("message"), testName + ": 'message' field should be present");
        assertNotNull(map.get("roles"), testName + ": 'roles' field should be present");
        assertNotNull(map.get("title"), testName + ": 'title' field should be present");

        LOGGER.info("{} - Validation passed: variables={}, message={}, roles={}, title={}",
                testName, map.get("variables"), map.get("message"), map.get("roles"), map.get("title"));
    }
}