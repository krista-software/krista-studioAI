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
import app.krista.extensions.ai.studio_ai.deserializers.ConversationStepDeserializer;
import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import app.krista.extensions.ai.studio_ai.dto.ConversationStep;
import app.krista.extensions.ai.studio_ai.service.ClaudeService;
import app.krista.extensions.ai.studio_ai.service.LLMService;
import app.krista.extensions.ai.studio_ai.service.OpenAiService;
import app.krista.extensions.ai.studio_ai.service.PromptProviderFactory;
import app.krista.extensions.ai.studio_ai.step_json_builder.StepJSONBuilder;
import app.krista.extensions.ai.studio_ai.step_json_builder.StepJSONBuilderProvider;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.StepType.MAKE_A_DECISION;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Test cases for MakeADecisionPrompt.
 * <p>
 * These tests make actual LLM API calls to verify prompt generation.
 * Configure which LLM to use by setting USE_OPENAI flag.
 * <p>
 * NOTE: These tests are DISABLED by default - they make actual LLM API calls.
 * Remove @Disabled annotation to run them manually.
 */
@Disabled
class MakeADecisionPromptTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(MakeADecisionPromptTest.class);
    private static final TestConfiguration config = TestConfiguration.getInstance();

    // Configure which LLM to use: true for OpenAI, false for Claude
    private static final boolean USE_OPENAI = true;

    private OpenAiService openAiService;
    private ClaudeService claudeService;

    @BeforeEach
    public void setUp() {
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


    final String stepJSON = """
            {
              "id": "CS_5db3f17b-bd7c-4adf-b4ef-7a83c6ab758a",
              "title": "Make a Decision",
              "type": "CST_1070",
              "branch": [
                "main"
              ],
              "nextStepId": null,
              "branchingGroups": {
                "paths": {
                  "If true": null,
                  "If false": null
                }
              },
              "attributes": {
                "condition": {
                  "expression": "",
                  "yieldValue": "Boolean",
                  "language": "Formula",
                  "consumedVariables": []
                },
                "conditionType": null,
                "decisionTable": null,
                "dataPresentConditions": null,
                "defaultBranchName": null
              },
              "requests": null,
              "manageInfoConfig": {
                "preProcessingItems": [],
                "postProcessingItems": []
              }
            }""";

    @Test
    @SuppressWarnings("unchecked")
    void testMakeADecisionPrompt() throws Exception {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Input File", "File", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Sheet", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Category Confidence Score", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Output File", "File", "current", Map.of(), new ArrayList<>()));

        String query = "Check for high confidence score above 0.8";
        String answer = getResponseFromChatGPT(query, variables);
        LOGGER.info("Test 1 - Response: {}", answer);

        validateMakeADecisionResponse(answer, "Test 1");

        // Verify condition field is present
        ObjectMapper objectMapper = new ObjectMapper();
        Map<String, Object> map = objectMapper.readValue(answer, Map.class);
        assertNotNull(map.get("condition"), "Test 1: 'condition' field should be present");
    }

    @Test
    @SuppressWarnings("unchecked")
    void testMakeADecisionPrompt2() throws Exception {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Inbound Invoice", "File", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("OCR Output", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Line item price", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Line item qty", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Quarter", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Product", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Anomaly in quantity found", "Boolean", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Anomaly in quantity found Confidence Score", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Label", "Text", "current", Map.of(), new ArrayList<>()));

        String query = "Check for anomaly";
        String answer = getResponseFromChatGPT(query, variables);
        LOGGER.info("Test 2 - Response: {}", answer);

        validateMakeADecisionResponse(answer, "Test 2");

        // Verify pathBasedOnValuePresent field is present
        ObjectMapper objectMapper = new ObjectMapper();
        Map<String, Object> map = objectMapper.readValue(answer, Map.class);
        assertNotNull(map.get("pathBasedOnValuePresent"), "Test 2: 'pathBasedOnValuePresent' field should be present");
    }

    @Test
    @SuppressWarnings("unchecked")
    void testMakeADecisionPrompt3() throws Exception {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Input File", "File", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Sheet", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Data", "List", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Email", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Category", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Category Confidence Score", "Number", "current", Map.of(), new ArrayList<>()));

        String query = "Check if the Input File is equal to 'file_1234' and the Sheet is equal to 'Sheet1' and the Data is equal to 'Data1'";
        String answer = getResponseFromChatGPT(query, variables);
        LOGGER.info("Test 3 - Response: {}", answer);

        validateMakeADecisionResponse(answer, "Test 3");

        // Verify condition field is present
        ObjectMapper objectMapper = new ObjectMapper();
        Map<String, Object> map = objectMapper.readValue(answer, Map.class);
        assertNotNull(map.get("condition"), "Test 3: 'condition' field should be present");
    }

    @Test
    @SuppressWarnings("unchecked")
    void testMakeADecisionPrompt4() throws Exception {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Sentiment", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Article Id", "Text", "current", Map.of(), new ArrayList<>()));

        String query = "Check if article id is equal to 'article_FJEbw722378scws'";
        String answer = getResponseFromChatGPT(query, variables);
        LOGGER.info("Test 4 - Response: {}", answer);

        validateMakeADecisionResponse(answer, "Test 4");

        // Verify condition field is present
        ObjectMapper objectMapper = new ObjectMapper();
        Map<String, Object> map = objectMapper.readValue(answer, Map.class);
        assertNotNull(map.get("condition"), "Test 4: 'condition' field should be present");
    }

    @Test
    @SuppressWarnings("unchecked")
    void testMakeADecisionPrompt5() throws Exception {
        String query = "I want to take decision based on age is 30, 40 or 50";
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Age", "Number", "current", Map.of(), new ArrayList<>()));

        String answer = getResponseFromChatGPT(query, variables);
        LOGGER.info("Test 5 - Response: {}", answer);

        validateMakeADecisionResponse(answer, "Test 5");

        // Verify pathVariable and paths fields are present
        ObjectMapper objectMapper = new ObjectMapper();
        Map<String, Object> map = objectMapper.readValue(answer, Map.class);
        assertNotNull(map.get("pathVariable"), "Test 5: 'pathVariable' field should be present");
        assertNotNull(map.get("paths"), "Test 5: 'paths' field should be present");
    }

    @Test
    @SuppressWarnings("unchecked")
    void testMakeADecisionPrompt6() throws Exception {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Age", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("phone number", "Number", "current", Map.of(), new ArrayList<>()));

        String query = "Check if age and phone numbers are present";
        String answer = getResponseFromChatGPT(query, variables);
        LOGGER.info("Test 6 - Response: {}", answer);

        validateMakeADecisionResponse(answer, "Test 6");

        // Verify pathBasedOnValuePresent field is present
        ObjectMapper objectMapper = new ObjectMapper();
        Map<String, Object> map = objectMapper.readValue(answer, Map.class);
        assertNotNull(map.get("pathBasedOnValuePresent"), "Test 6: 'pathBasedOnValuePresent' field should be present");
    }

    /**
     * Helper method to get response from LLM (OpenAI or Claude based on configuration)
     */
    String getResponseFromChatGPT(String query, List<AIContextVariable> variables) {
        PromptBuilder promptBuilder = PromptProviderFactory.get(MAKE_A_DECISION.toString(), variables, new HashMap<>(), query);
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
    String getConversationStepJson(String query, List<AIContextVariable> variables, String generate) {
        StepJSONBuilder stepJSONBuilder = StepJSONBuilderProvider.get(MAKE_A_DECISION.toString(), stepJSON);

        // Create a test LLM service wrapper that delegates to OpenAI or Claude
        LLMService llmService = new LLMService() {
            @Override
            public String getAnswerFromLLM(List<String> context, String question) {
                // Build the prompt from context
                StringBuilder promptBuilder = new StringBuilder();
                for (String ctx : context) {
                    promptBuilder.append(ctx).append("\n");
                }
                String prompt = promptBuilder.toString();

                // Call the appropriate service
                if (USE_OPENAI) {
                    return openAiService.getAnswerFromOpenAi(prompt, null);
                } else {
                    return claudeService.getAnswerFromClaude(prompt, null, null, null, null);
                }
            }
        };

        assert stepJSONBuilder != null;
        return stepJSONBuilder.get(new Gson().fromJson(generate, Map.class), variables, new HashMap<>(), query, llmService, null);
    }


    @SuppressWarnings("unchecked")
    public String getCondition(String query, List<AIContextVariable> contextVariables) {
        String answer = getResponseFromChatGPT(query, contextVariables);
        LOGGER.info("getCondition - LLM answer: {}", answer);

        String conversationStep = getConversationStepJson(query, contextVariables, answer);
        LOGGER.info("getCondition - conversationStep: {}", conversationStep);

        Gson gson = new GsonBuilder()
                .registerTypeAdapter(ConversationStep.class, new ConversationStepDeserializer())
                .create();
        ConversationStep step = gson.fromJson(conversationStep, ConversationStep.class);
        LOGGER.info("getCondition - step: {}", step);
        LOGGER.info("getCondition - step.getAttributes(): {}", step != null ? step.getAttributes() : "null");

        if (step == null || step.getAttributes() == null || step.getAttributes().get("condition") == null) {
            LOGGER.warn("getCondition - Returning empty string due to null values");
            return "";
        }

        Object conditionObj = step.getAttributes().get("condition");
        LOGGER.info("getCondition - condition object: {}", conditionObj);

        if (!(conditionObj instanceof Map)) {
            LOGGER.warn("getCondition - condition is not a Map: {}", conditionObj.getClass());
            return "";
        }

        Map<String, Object> conditionMap = (Map<String, Object>) conditionObj;
        Object expression = conditionMap.get("expression");
        LOGGER.info("getCondition - expression: {}", expression);

        return expression != null ? expression.toString() : "";
    }


    /**
     * Validates the response from MakeADecision prompt.
     * Expected JSON structure: {"condition": {...}, "title": "..."}
     * or {"pathVariable": "...", "paths": [...], "title": "..."}
     * or {"pathBasedOnValuePresent": [...], "title": "..."}
     */
    @SuppressWarnings("unchecked")
    void validateMakeADecisionResponse(String answer, String testName) throws Exception {
        assertNotNull(answer, testName + ": Response should not be null");
        ObjectMapper objectMapper = new ObjectMapper();
        Map<String, Object> map = objectMapper.readValue(answer, Map.class);

        assertNotNull(map.get("title"), testName + ": 'title' field should be present");

        // At least one of these fields should be present
        boolean hasCondition = map.get("condition") != null;
        boolean hasPathVariable = map.get("pathVariable") != null;
        boolean hasPathBasedOnValuePresent = map.get("pathBasedOnValuePresent") != null;

        if (!hasCondition && !hasPathVariable && !hasPathBasedOnValuePresent) {
            throw new AssertionError(testName + ": Response should have at least one of: condition, pathVariable, or pathBasedOnValuePresent");
        }

        LOGGER.info("{} - Validation passed: title={}, hasCondition={}, hasPathVariable={}, hasPathBasedOnValuePresent={}",
                testName, map.get("title"), hasCondition, hasPathVariable, hasPathBasedOnValuePresent);
    }

    @Test
    @SuppressWarnings("unchecked")
    void testMakeADecisionWithNumericComparison() throws Exception {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Temperature", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Humidity", "Number", "current", Map.of(), new ArrayList<>()));

        String query = "Check if temperature is greater than 25 and humidity is less than 60";
        String answer = getResponseFromChatGPT(query, variables);
        LOGGER.info("Test 7 - Response: {}", answer);

        validateMakeADecisionResponse(answer, "Test 7");

        // Verify condition field is present
        ObjectMapper objectMapper = new ObjectMapper();
        Map<String, Object> map = objectMapper.readValue(answer, Map.class);
        assertNotNull(map.get("condition"), "Test 7: 'condition' field should be present");
    }

    @Test
    @SuppressWarnings("unchecked")
    void testMakeADecisionWithDateComparison() throws Exception {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Order Date", "Date", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Delivery Date", "Date", "current", Map.of(), new ArrayList<>()));

        String query = "Check if order date is before delivery date";
        String answer = getResponseFromChatGPT(query, variables);
        LOGGER.info("Test 8 - Response: {}", answer);

        validateMakeADecisionResponse(answer, "Test 8");

        // Verify condition field is present
        ObjectMapper objectMapper = new ObjectMapper();
        Map<String, Object> map = objectMapper.readValue(answer, Map.class);
        assertNotNull(map.get("condition"), "Test 8: 'condition' field should be present");
    }

    @Test
    @SuppressWarnings("unchecked")
    void testMakeADecisionWithBooleanVariable() throws Exception {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Is Premium User", "Boolean", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Has Active Subscription", "Boolean", "current", Map.of(), new ArrayList<>()));

        String query = "Check if user is premium and has active subscription";
        String answer = getResponseFromChatGPT(query, variables);
        LOGGER.info("Test 9 - Response: {}", answer);

        validateMakeADecisionResponse(answer, "Test 9");

        // Verify condition field is present
        ObjectMapper objectMapper = new ObjectMapper();
        Map<String, Object> map = objectMapper.readValue(answer, Map.class);
        assertNotNull(map.get("condition"), "Test 9: 'condition' field should be present");
    }

    @Test
    @SuppressWarnings("unchecked")
    void testMakeADecisionWithStringContains() throws Exception {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Product Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Category", "Text", "current", Map.of(), new ArrayList<>()));

        String query = "Check if product name contains 'Premium' or category is 'Electronics'";
        String answer = getResponseFromChatGPT(query, variables);
        LOGGER.info("Test 10 - Response: {}", answer);

        validateMakeADecisionResponse(answer, "Test 10");

        // Verify condition field is present
        ObjectMapper objectMapper = new ObjectMapper();
        Map<String, Object> map = objectMapper.readValue(answer, Map.class);
        assertNotNull(map.get("condition"), "Test 10: 'condition' field should be present");
    }

    @Test
    @SuppressWarnings("unchecked")
    void testMakeADecisionWithMultiplePaths() throws Exception {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Order Status", "Text", "current", Map.of(), new ArrayList<>()));

        String query = "Make decision based on order status: Pending, Processing, Shipped, or Delivered";
        String answer = getResponseFromChatGPT(query, variables);
        LOGGER.info("Test 11 - Response: {}", answer);

        validateMakeADecisionResponse(answer, "Test 11");

        // Verify pathVariable and paths fields are present
        ObjectMapper objectMapper = new ObjectMapper();
        Map<String, Object> map = objectMapper.readValue(answer, Map.class);
        assertNotNull(map.get("pathVariable"), "Test 11: 'pathVariable' field should be present");
        assertNotNull(map.get("paths"), "Test 11: 'paths' field should be present");
    }

    @Test
    @SuppressWarnings("unchecked")
    void testMakeADecisionWithRangeCheck() throws Exception {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Score", "Number", "current", Map.of(), new ArrayList<>()));

        String query = "Check if score is between 70 and 100";
        String answer = getResponseFromChatGPT(query, variables);
        LOGGER.info("Test 12 - Response: {}", answer);

        validateMakeADecisionResponse(answer, "Test 12");

        // Verify condition field is present
        ObjectMapper objectMapper = new ObjectMapper();
        Map<String, Object> map = objectMapper.readValue(answer, Map.class);
        assertNotNull(map.get("condition"), "Test 12: 'condition' field should be present");
    }

    @Test
    @SuppressWarnings("unchecked")
    void testMakeADecisionWithNullCheck() throws Exception {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Email", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Phone", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Address", "Text", "current", Map.of(), new ArrayList<>()));

        String query = "Check if email, phone, and address are all provided";
        String answer = getResponseFromChatGPT(query, variables);
        LOGGER.info("Test 13 - Response: {}", answer);

        validateMakeADecisionResponse(answer, "Test 13");

        // Verify pathBasedOnValuePresent field is present
        ObjectMapper objectMapper = new ObjectMapper();
        Map<String, Object> map = objectMapper.readValue(answer, Map.class);
        assertNotNull(map.get("pathBasedOnValuePresent"), "Test 13: 'pathBasedOnValuePresent' field should be present");
    }

    @Test
    void testMakeADecisionPrompt13() throws Exception {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Employee Performance Score", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Years of Service", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Department", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Promotion Eligibility", "Text", "current", Map.of(), new ArrayList<>()));

        String query = "Determine if the employee is eligible for promotion based on performance score above 85 and years of service greater than 3";
        String answer = getResponseFromChatGPT(query, variables);
        LOGGER.info("Test 14 - Response: {}", answer);
        validateMakeADecisionResponse(answer, "Test 14");
    }

    @Test
    void testMakeADecisionPrompt14() throws Exception {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Inventory Level", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Reorder Point", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Product Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Supplier Status", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Reorder Decision", "Text", "current", Map.of(), new ArrayList<>()));

        String query = "Decide whether to reorder the product if inventory level is below reorder point and supplier status is 'Active'";
        String answer = getResponseFromChatGPT(query, variables);
        LOGGER.info("Test 15 - Response: {}", answer);
        validateMakeADecisionResponse(answer, "Test 15");
    }
}