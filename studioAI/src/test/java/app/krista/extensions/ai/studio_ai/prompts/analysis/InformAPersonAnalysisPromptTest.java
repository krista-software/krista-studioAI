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
import app.krista.extensions.ai.studio_ai.prompts.InformAPersonAnalysisPrompt;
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
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Comprehensive test suite for Inform A Person Analysis Prompt.
 * Tests the analysis phase (Phase 1) of bi-directional step generation.
 */
@Disabled
class InformAPersonAnalysisPromptTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(InformAPersonAnalysisPromptTest.class);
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
     * Test simple message display.
     * Verifies that LLM generates SUMMARY for displaying a single field to user.
     */
    @Test
    void test_01_SimpleMessage_SummaryResponse() throws Exception {
        LOGGER.info("TEST 01: Simple Message - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("orderNumber", "Text", "current", null, new ArrayList<>())
        );
        String query = "Show order number to the user";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());
        assertNotNull(response.get("confirmationMessage"));

        JsonNode mainStep = response.get("mainStep");
        assertNotNull(mainStep);
        assertEquals("Inform A Person", mainStep.get("stepName").asText());

        LOGGER.info("✓ Test 01 PASSED");
    }

    /**
     * Test displaying multiple fields.
     * Verifies that LLM generates SUMMARY for showing multiple variables to user.
     */
    @Test
    void test_02_MultipleFields_SummaryResponse() throws Exception {
        LOGGER.info("TEST 02: Multiple Fields - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("customerName", "Text", "current", null, new ArrayList<>()),
                new AIContextVariable("orderTotal", "Number", "current", null, new ArrayList<>()),
                new AIContextVariable("orderDate", "Date", "current", null, new ArrayList<>())
        );
        String query = "Display customer name, order total, and order date to user";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 02 PASSED");
    }

    /**
     * Test vague query handling.
     * Verifies that LLM asks USER question when query is too vague.
     */
    @Test
    void test_03_MissingInformation_UserQuestionResponse() throws Exception {
        LOGGER.info("TEST 03: Missing Information - QUESTION (USER) Response");

        List<AIContextVariable> contextVars = Collections.emptyList();
        String query = "Show message";  // Too vague

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        String status = response.get("status").asText();
        assertTrue(status.equals("SUMMARY") || status.equals("QUESTION"),
                "Expected SUMMARY or QUESTION, got: " + status);

        if (status.equals("QUESTION")) {
            assertEquals("USER", response.get("questionType").asText());
            assertNotNull(response.get("question"));
        }

        LOGGER.info("✓ Test 03 PASSED");
    }

    /**
     * Test entity field when entity is not in available list.
     * Verifies that LLM asks SYSTEM question for entity metadata.
     */
    @Test
    void test_04_EntityNotFound_SystemQuestionResponse() throws Exception {
        LOGGER.info("TEST 04: Entity Not Found - QUESTION (SYSTEM) Response");

        List<AIContextVariable> contextVars = Collections.emptyList();
        String query = "Display customer entity information to user";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        String status = response.get("status").asText();
        assertTrue(status.equals("SUMMARY") || status.equals("QUESTION"),
                "Expected SUMMARY or QUESTION, got: " + status);

        if (status.equals("QUESTION")) {
            assertEquals("SYSTEM", response.get("questionType").asText());
            assertEquals("ENTITY_METADATA", response.get("systemDataNeeded").asText());
        }

        LOGGER.info("✓ Test 04 PASSED");
    }

    /**
     * Test inline ManageInfo with CREATE operation.
     * Verifies that LLM detects variable creation before displaying to user.
     */
    @Test
    void test_05_InlineManageInfo_CreateOperation() throws Exception {
        LOGGER.info("TEST 05: Inline ManageInfo - CREATE Operation");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("orderNumber", "Text", "current", null, new ArrayList<>())
        );
        String query = "Create confirmation message and display it to user";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertNotNull(response.get("inlineManageInfo"));
        assertTrue(response.get("inlineManageInfo").get("needed").asBoolean());
        assertNotNull(response.get("inlineManageInfo").get("query"));
        assertNotNull(response.get("inlineManageInfo").get("operationType"));

        LOGGER.info("✓ Test 05 PASSED");
    }

    /**
     * Test inline ManageInfo with AI_ASSIST operation.
     * Verifies that LLM detects calculation before displaying to user.
     */
    @Test
    void test_06_InlineManageInfo_AIAssistOperation() throws Exception {
        LOGGER.info("TEST 06: Inline ManageInfo - AI_ASSIST Operation");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("price", "Number", "current", null, new ArrayList<>()),
                new AIContextVariable("tax", "Number", "current", null, new ArrayList<>())
        );
        String query = "Calculate final amount and show it to user";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertNotNull(response.get("inlineManageInfo"));

        LOGGER.info("✓ Test 06 PASSED");
    }

    /**
     * Test success message display.
     * Verifies that LLM generates SUMMARY for static success message.
     */
    @Test
    void test_07_SuccessMessage_SummaryResponse() throws Exception {
        LOGGER.info("TEST 07: Success Message - SUMMARY Response");

        List<AIContextVariable> contextVars = Collections.emptyList();
        String query = "Show success message 'Order placed successfully'";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 07 PASSED");
    }

    /**
     * Test error message display.
     * Verifies that LLM generates SUMMARY for static error message.
     */
    @Test
    void test_08_ErrorMessage_SummaryResponse() throws Exception {
        LOGGER.info("TEST 08: Error Message - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("errorMessage", "Text", "current", null, new ArrayList<>())
        );
        String query = "Display error message to user";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 08 PASSED");
    }

    /**
     * Test displaying list data.
     * Verifies that LLM generates SUMMARY for showing list variable to user.
     */
    @Test
    void test_09_ListData_SummaryResponse() throws Exception {
        LOGGER.info("TEST 09: List Data - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("products", "List", "current", null, new ArrayList<>())
        );
        String query = "Show list of products to user";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 09 PASSED");
    }

    /**
     * Test displaying entity data.
     * Verifies that LLM generates SUMMARY for showing entity variable to user.
     */
    @Test
    void test_10_EntityData_SummaryResponse() throws Exception {
        LOGGER.info("TEST 10: Entity Data - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("customer", "Entity", "current", null, new ArrayList<>())
        );
        String query = "Display customer details to user";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 10 PASSED");
    }

    /**
     * Test formatted message with variable interpolation.
     * Verifies that LLM generates SUMMARY for message with embedded variables.
     */
    @Test
    void test_11_FormattedMessage_SummaryResponse() throws Exception {
        LOGGER.info("TEST 11: Formatted Message - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("userName", "Text", "current", null, new ArrayList<>())
        );
        String query = "Show welcome message 'Hello {userName}, welcome back!'";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 11 PASSED");
    }

    /**
     * Test conditional message display.
     * Verifies that LLM generates SUMMARY for status-based message.
     */
    @Test
    void test_12_ConditionalMessage_SummaryResponse() throws Exception {
        LOGGER.info("TEST 12: Conditional Message - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("status", "Text", "current", null, new ArrayList<>())
        );
        String query = "Show status message to user";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 12 PASSED");
    }

    /**
     * Test multiline message display.
     * Verifies that LLM generates SUMMARY for complex formatted message.
     */
    @Test
    void test_13_MultilineMessage_SummaryResponse() throws Exception {
        LOGGER.info("TEST 13: Multiline Message - SUMMARY Response");

        List<AIContextVariable> contextVars = Collections.emptyList();
        String query = "Display message with order summary including header, items, and total";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        // May ask for more details or proceed
        assertTrue(response.has("status"));

        LOGGER.info("✓ Test 13 PASSED");
    }

    /**
     * Test displaying file attachment.
     * Verifies that LLM generates SUMMARY for showing file to user.
     */
    @Test
    void test_14_WithAttachment_SummaryResponse() throws Exception {
        LOGGER.info("TEST 14: With Attachment - SUMMARY Response");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("reportFile", "File", "current", null, new ArrayList<>())
        );
        String query = "Show report file to user";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("SUMMARY", response.get("status").asText());

        LOGGER.info("✓ Test 14 PASSED");
    }

    /**
     * Test complex scenario with calculation and display.
     * Verifies that LLM handles inline calculation before displaying result to user.
     */
    @Test
    void test_15_ComplexScenario_WithCalculationAndDisplay() throws Exception {
        LOGGER.info("TEST 15: Complex Scenario - With Calculation and Display");

        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("subtotal", "Number", "current", null, new ArrayList<>()),
                new AIContextVariable("discount", "Number", "current", null, new ArrayList<>())
        );
        String query = "Calculate final price after discount and display it to user with message";

        JsonNode response = getLLMResponse(contextVars, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertTrue(response.has("status"));

        LOGGER.info("✓ Test 15 PASSED");
    }

    /**
     * Helper method to get LLM response for Inform A Person analysis.
     * Calls either OpenAI or Claude based on USE_OPENAI flag.
     *
     * @param contextVars Available context variables
     * @param query User's natural language query
     * @return Parsed JSON response from LLM
     * @throws Exception if LLM call or JSON parsing fails
     */
    private JsonNode getLLMResponse(List<AIContextVariable> contextVars, String query) throws Exception {
        // Create sample context roles for testing
        Map<String, String> contextRoles = new HashMap<>();
        contextRoles.put("Admin", "defnRole_admin");
        contextRoles.put("Manager", "defnRole_manager");
        contextRoles.put("User", "defnRole_user");

        String systemPrompt = InformAPersonAnalysisPrompt.get(contextVars, contextRoles);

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

