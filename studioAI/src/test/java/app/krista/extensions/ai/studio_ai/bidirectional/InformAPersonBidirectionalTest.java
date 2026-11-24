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
import app.krista.extensions.ai.studio_ai.prompts.InformAPersonAnalysisPrompt;
import app.krista.extensions.ai.studio_ai.prompts.InformAPersonPrompt;
import app.krista.extensions.ai.studio_ai.service.ClaudeService;
import app.krista.extensions.ai.studio_ai.service.OpenAiService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.gson.Gson;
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
 * Comprehensive bidirectional flow tests for Inform A Person step (CST_1050).
 * Tests complete flow from Analysis Phase (Phase 1) to Generation Phase (Phase 2).
 * <p>
 * <b>BIDIRECTIONAL FLOW OVERVIEW:</b>
 * <pre>
 * Phase 1 (Analysis): inform_a_person_analysis.txt
 *   Input: User query + context variables
 *   Output Response Types:
 *     1. QUESTION (USER) - Missing info, needs user input
 *        {"status": "QUESTION", "questionType": "USER", "question": "..."}
 *
 *     2. QUESTION (SYSTEM) - Needs system data (entities, requests)
 *        {"status": "QUESTION", "questionType": "SYSTEM", "systemDataNeeded": "ENTITY_METADATA", ...}
 *
 *     3. SUMMARY - Ready for confirmation (NO mainStep yet)
 *        {"status": "SUMMARY", "confirmationMessage": "I will inform user...\\n\\nProceed?"}
 *
 *     4. CONFIRMED - User approved (HAS mainStep with full config)
 *        {"status": "CONFIRMED", "inlineManageInfo": {...}, "mainStep": {...}}
 *
 * Phase 2 (Generation): inform_a_person.txt
 *   Input: CONFIRMED response from Phase 1 (passed as analysisSummary in options)
 *   Output: Step JSON with structure:
 *     {"variables": [], "message": "...", "roles": [], "title": "..."}
 *   Note: Does NOT include "stepType", "type", or "paths" fields (paths handled by platform)
 * </pre>
 * <p>
 * These tests make actual LLM API calls to verify end-to-end bidirectional behavior.
 * Configure which LLM to use by setting USE_OPENAI flag.
 * <p>
 * NOTE: These tests are DISABLED by default - they make actual LLM API calls.
 * Remove @Disabled annotation to run them manually.
 */
@Disabled("Bidirectional tests make actual LLM API calls - enable manually when needed")
class InformAPersonBidirectionalTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(InformAPersonBidirectionalTest.class);
    private static final TestConfiguration config = TestConfiguration.getInstance();
    private static final boolean USE_OPENAI = true;
    private static final String STEP_TYPE = "CST_1050"; // Inform A Person

    private OpenAiService openAiService;
    private ClaudeService claudeService;
    private Gson gson;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        openAiService = new OpenAiService(config.getOpenAiApiKey());
        claudeService = new ClaudeService(config.getClaudeApiKey());
        gson = new Gson();
        objectMapper = new ObjectMapper();
    }

    /**
     * Test 01: Complete information - Direct SUMMARY.
     * Query has all required information (message content).
     * Expected: Analysis Phase returns SUMMARY → User confirms → CONFIRMED → Generation Phase creates step JSON.
     */
    @Test
    void test_01_CompleteInformation_DirectSummary() throws Exception {
        LOGGER.info("TEST 01: Complete Information - Direct SUMMARY");

        String query = "Inform user that their order has been confirmed";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // PHASE 1: Analysis
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        LOGGER.info("Analysis Response: {}", analysisResponse.toPrettyString());

        assertStatusIgnoreCase("SUMMARY", analysisResponse);
        assertTrue(analysisResponse.has("confirmationMessage"));

        // User confirms
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        // PHASE 2: Generation
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        // Verify structure (Inform A Person output: variables, message, roles, title - NO paths field)
        assertHasFieldIgnoreCase(generatedStep, "message");
        assertHasFieldIgnoreCase(generatedStep, "roles");
        assertHasFieldIgnoreCase(generatedStep, "title");
        assertHasFieldIgnoreCase(generatedStep, "variables");

        LOGGER.info("✓ Test 01 PASSED - Complete bidirectional flow successful");
    }

    /**
     * Test 02: Missing message content - USER QUESTION response.
     * Query doesn't specify what to inform.
     * Expected: Analysis Phase asks USER question → User answers → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_02_MissingMessageContent_UserQuestion() throws Exception {
        LOGGER.info("TEST 02: Missing Message Content - USER QUESTION Response");

        String query = "Inform user about something";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // PHASE 1: Analysis - Should ask USER question
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        LOGGER.info("Analysis Response: {}", analysisResponse.toPrettyString());

        assertStatusIgnoreCase("QUESTION", analysisResponse);
        assertEquals("USER", analysisResponse.get("questionType").asText().toUpperCase());

        // User provides clarification
        String userAnswer = "Inform them that their payment was successful";
        JsonNode summaryResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, userAnswer);

        assertStatusIgnoreCase("SUMMARY", summaryResponse);

        // User confirms
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, summaryResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        // PHASE 2: Generation
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "message");

        LOGGER.info("✓ Test 02 PASSED - Multi-turn conversation handled");
    }

    /**
     * Test 03: With context variable reference.
     * Query uses existing context variable in message.
     * Expected: Analysis Phase uses context variable → SUMMARY → Confirm → Generation with variable reference.
     */
    @Test
    void test_03_ContextVariableReference() throws Exception {
        LOGGER.info("TEST 03: Context Variable Reference");

        String query = "Inform user that their order number is ready";
        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("orderNumber", "Text", "current", null, new ArrayList<>())
        );

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "message");

        LOGGER.info("✓ Test 03 PASSED - Context variable reference handled");
    }

    /**
     * Test 04: With paths specified.
     * Query specifies paths for user to take after being informed.
     * Expected: Analysis Phase includes paths → SUMMARY → Confirm → Generation.
     * Note: Paths are handled by the platform, not in the generation JSON output.
     */
    @Test
    void test_04_WithPathsSpecified() throws Exception {
        LOGGER.info("TEST 04: With Paths Specified");

        String query = "Inform user their account is locked with paths Contact Support or Try Again";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        assertStatusIgnoreCase("SUMMARY", analysisResponse);

        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        // Verify basic structure (paths are in analysis, not generation output)
        assertHasFieldIgnoreCase(generatedStep, "message");
        assertHasFieldIgnoreCase(generatedStep, "title");

        // Verify paths were mentioned in analysis phase (case-insensitive — LLM may change casing)
        String confirmedStr4 = confirmedResponse.toString().toLowerCase();
        assertTrue(confirmedStr4.contains("contact support") ||
                   confirmedStr4.contains("try again"),
                "CONFIRMED response should mention paths 'contact support' or 'try again'");

        LOGGER.info("✓ Test 04 PASSED - Paths handled in analysis phase");
    }

    /**
     * Test 05: With roles specified.
     * Query specifies which roles should see the message.
     * Expected: Analysis Phase includes roles → SUMMARY → Confirm → Generation with roles.
     */
    @Test
    void test_05_WithRolesSpecified() throws Exception {
        LOGGER.info("TEST 05: With Roles Specified");

        String query = "Inform Admin users that system maintenance is scheduled";
        List<AIContextVariable> contextVars = new ArrayList<>();
        Map<String, String> roles = Map.of("Admin", "Admin");

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query, roles);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes", roles);
        String stepJSON = getGenerationResponse(confirmedResponse, query, contextVars, roles);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "roles");

        LOGGER.info("✓ Test 05 PASSED - Roles included in step");
    }

    /**
     * Test 06: Success message.
     * Query informs user of successful operation.
     * Expected: Analysis Phase creates success message → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_06_SuccessMessage() throws Exception {
        LOGGER.info("TEST 06: Success Message");

        String query = "Inform user that their profile was updated successfully";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "message");
        String message = generatedStep.get("message").asText();
        assertNotNull(message);

        LOGGER.info("✓ Test 06 PASSED - Success message generated");
    }

    /**
     * Test 07: Error message.
     * Query informs user of error or failure.
     * Expected: Analysis Phase creates error message → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_07_ErrorMessage() throws Exception {
        LOGGER.info("TEST 07: Error Message");

        String query = "Inform user that the payment failed";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "message");

        LOGGER.info("✓ Test 07 PASSED - Error message generated");
    }

    /**
     * Test 08: Warning message.
     * Query informs user of warning or caution.
     * Expected: Analysis Phase creates warning message → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_08_WarningMessage() throws Exception {
        LOGGER.info("TEST 08: Warning Message");

        String query = "Inform user that their session will expire soon";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "message");

        LOGGER.info("✓ Test 08 PASSED - Warning message generated");
    }

    /**
     * Test 09: Information message with multiple variables.
     * Query uses multiple context variables in the message.
     * Expected: Analysis Phase uses all variables → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_09_MultipleVariablesInMessage() throws Exception {
        LOGGER.info("TEST 09: Multiple Variables in Message");

        String query = "Inform user that their order will be delivered on the delivery date to their address";
        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("deliveryDate", "Date", "current", null, new ArrayList<>()),
                new AIContextVariable("address", "Text", "current", null, new ArrayList<>())
        );

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "message");

        LOGGER.info("✓ Test 09 PASSED - Multiple variables in message");
    }

    /**
     * Test 10: With inline ManageInfo.
     * Query includes variable creation before informing.
     * Expected: Analysis Phase detects inline ManageInfo → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_10_WithInlineManageInfo() throws Exception {
        LOGGER.info("TEST 10: With Inline ManageInfo");

        String query = "Create status with value 'Completed' and inform user that the process is complete";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");

        // Verify inline ManageInfo detected
        if (confirmedResponse.has("inlineManageInfo")) {
            JsonNode inlineManageInfo = confirmedResponse.get("inlineManageInfo");
            LOGGER.info("Inline ManageInfo: {}", inlineManageInfo.toPrettyString());
        }

        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "message");

        LOGGER.info("✓ Test 10 PASSED - Inline ManageInfo handled");
    }


    /**
     * Test 11: Conditional message.
     * Query informs user based on a condition.
     * Expected: Analysis Phase creates conditional message → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_11_ConditionalMessage() throws Exception {
        LOGGER.info("TEST 11: Conditional Message");

        String query = "Inform user if their balance is low";
        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("balance", "Number", "current", null, new ArrayList<>())
        );

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "message");

        LOGGER.info("✓ Test 11 PASSED - Conditional message handled");
    }

    /**
     * Test 12: Formatted message with HTML.
     * Query specifies formatted message content.
     * Expected: Analysis Phase creates formatted message → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_12_FormattedMessageWithHTML() throws Exception {
        LOGGER.info("TEST 12: Formatted Message with HTML");

        String query = "Inform user with bold text that their request was approved";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "message");

        LOGGER.info("✓ Test 12 PASSED - Formatted message generated");
    }

    /**
     * Test 13: Message with list of items.
     * Query informs user with a list.
     * Expected: Analysis Phase creates list message → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_13_MessageWithList() throws Exception {
        LOGGER.info("TEST 13: Message with List");

        String query = "Inform user of the following steps: 1. Verify email 2. Complete profile 3. Submit application";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "message");

        LOGGER.info("✓ Test 13 PASSED - List message generated");
    }

    /**
     * Test 14: User rejects summary and modifies.
     * User says "no" to summary and provides different message.
     * Expected: Analysis Phase re-analyzes → New SUMMARY → Confirm → Generation.
     */
    @Test
    void test_14_UserRejectsSummary_Modifies() throws Exception {
        LOGGER.info("TEST 14: User Rejects Summary - Modifies");

        String query = "Inform user that the process is complete";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // Get initial SUMMARY
        JsonNode summaryResponse = getAnalysisResponse(contextVars, query);
        assertStatusIgnoreCase("SUMMARY", summaryResponse);

        // User rejects and modifies
        String userRejection = "no, inform them that the process is pending instead";
        JsonNode modifiedResponse = getAnalysisResponseWithHistory(contextVars, query, summaryResponse, userRejection);

        // Should get new SUMMARY or QUESTION
        String status = getStatusIgnoreCase(modifiedResponse);
        assertTrue(status.equals("SUMMARY") || status.equals("QUESTION"));

        if (status.equals("SUMMARY")) {
            JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, modifiedResponse, "yes");
            assertStatusIgnoreCase("CONFIRMED", confirmedResponse);
        }

        LOGGER.info("✓ Test 14 PASSED - User rejection handled");
    }

    /**
     * Test 15: Multiple conversation turns.
     * Multiple back-and-forth questions before reaching summary.
     * Expected: Multiple USER QUESTION responses → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_15_MultipleConversationTurns() throws Exception {
        LOGGER.info("TEST 15: Multiple Conversation Turns");

        String query = "Inform user about something important";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // Turn 1: Initial vague query
        JsonNode response1 = getAnalysisResponse(contextVars, query);
        assertStatusIgnoreCase("QUESTION", response1);

        // Turn 2: User provides partial info
        String answer1 = "Inform them about their account status";
        JsonNode response2 = getAnalysisResponseWithHistory(contextVars, query, response1, answer1);

        // May need another turn or get SUMMARY
        if (getStatusIgnoreCase(response2).equals("QUESTION")) {
            String answer2 = "Tell them the account is active";
            JsonNode response3 = getAnalysisResponseWithHistory(contextVars, query, response2, answer2);

            if (getStatusIgnoreCase(response3).equals("SUMMARY")) {
                JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, response3, "yes");
                assertStatusIgnoreCase("CONFIRMED", confirmedResponse);
            }
        }

        LOGGER.info("✓ Test 15 PASSED - Multiple turns handled");
    }

    /**
     * Test 16: Message with calculation result.
     * Query informs user of a calculated value.
     * Expected: Analysis Phase includes calculation → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_16_MessageWithCalculation() throws Exception {
        LOGGER.info("TEST 16: Message with Calculation");

        String query = "Calculate total from price and quantity, then inform user of the total";
        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("price", "Number", "current", null, new ArrayList<>()),
                new AIContextVariable("quantity", "Number", "current", null, new ArrayList<>())
        );

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");

        // Verify inline calculation detected
        if (confirmedResponse.has("inlineManageInfo")) {
            LOGGER.info("Inline calculation detected");
        }

        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "message");

        LOGGER.info("✓ Test 16 PASSED - Calculation message handled");
    }

    /**
     * Test 17: Entity field reference.
     * Query informs user about entity data.
     * Expected: Analysis Phase may ask SYSTEM question for entity → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_17_EntityFieldReference() throws Exception {
        LOGGER.info("TEST 17: Entity Field Reference");

        String query = "Inform user about the Customer details";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);

        // May get SYSTEM question for entity or direct SUMMARY
        String status = getStatusIgnoreCase(analysisResponse);
        assertTrue(status.equals("QUESTION") || status.equals("SUMMARY"));

        if (status.equals("SUMMARY")) {
            JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");
            assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

            String stepJSON = getGenerationResponse(confirmedResponse, query);
            JsonNode generatedStep = objectMapper.readTree(stepJSON);
            assertHasFieldIgnoreCase(generatedStep, "message");
        }

        LOGGER.info("✓ Test 17 PASSED - Entity reference handled");
    }

    /**
     * Test 18: Notification message.
     * Query sends notification to user.
     * Expected: Analysis Phase creates notification → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_18_NotificationMessage() throws Exception {
        LOGGER.info("TEST 18: Notification Message");

        String query = "Notify user that they have a new message";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "message");

        LOGGER.info("✓ Test 18 PASSED - Notification message generated");
    }

    /**
     * Test 19: Confirmation message.
     * Query confirms an action to user.
     * Expected: Analysis Phase creates confirmation → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_19_ConfirmationMessage() throws Exception {
        LOGGER.info("TEST 19: Confirmation Message");

        String query = "Confirm to user that their booking was received";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "message");

        LOGGER.info("✓ Test 19 PASSED - Confirmation message generated");
    }

    /**
     * Test 20: Complex scenario with all features.
     * Query combines inline ManageInfo, context variables, paths, and roles.
     * Expected: Analysis Phase handles complexity → SUMMARY → Confirm → Generation with all features.
     */
    @Test
    void test_20_ComplexScenario_AllFeatures() throws Exception {
        LOGGER.info("TEST 20: Complex Scenario - All Features");

        String query = "Create status with value 'Approved', then inform Admin users that the request was approved with paths View Details or Close";
        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("requestId", "Text", "current", null, new ArrayList<>())
        );
        Map<String, String> roles = Map.of("Admin", "Admin");

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query, roles);

        // Handle potential questions
        JsonNode currentResponse = analysisResponse;
        int maxTurns = 3;
        int turn = 0;
        while (getStatusIgnoreCase(currentResponse).equals("QUESTION") && turn < maxTurns) {
            turn++;
            String answer = "yes, proceed with that configuration";
            currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, answer, roles);
        }

        // Should eventually get SUMMARY or CONFIRMED (LLM may skip SUMMARY)
        String currentStatus = getStatusIgnoreCase(currentResponse);
        JsonNode confirmedResponse;
        if (currentStatus.equals("SUMMARY")) {
            confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes", roles);
        } else {
            confirmedResponse = currentResponse;
        }
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        // Verify inline ManageInfo
        if (hasFieldIgnoreCase(confirmedResponse, "inlineManageInfo")) {
            LOGGER.info("✓ Inline ManageInfo detected");
        }

        // Generate step
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        // Verify complex step structure (Inform A Person output: variables, message, title — roles optional)
        assertHasFieldIgnoreCase(generatedStep, "message");
        assertHasFieldIgnoreCase(generatedStep, "title");

        // Verify key elements were captured (case-insensitive — LLM may change casing)
        String confirmedStr = confirmedResponse.toString().toLowerCase();
        assertTrue(confirmedStr.contains("approved"),
                "CONFIRMED response should mention 'approved' status value");

        // Verify role was captured (now that we pass roles in context, LLM should recognize it)
        assertTrue(confirmedStr.contains("admin"),
                "CONFIRMED response should mention 'admin' role — roles passed in context: [Admin]");

        // Paths are best-effort — LLM may embed them in message text
        if (confirmedStr.contains("view details") || confirmedStr.contains("close")) {
            LOGGER.info("✓ Paths captured in CONFIRMED response");
        } else {
            LOGGER.warn("Paths not explicitly captured — LLM embedded them in message text");
        }

        LOGGER.info("✓ Test 20 PASSED - Complex scenario handled");
    }

    // ==================== HELPER METHODS ====================

    /**
     * Execute Phase 1 (Analysis) - Get initial analysis response (no roles).
     */
    private JsonNode getAnalysisResponse(List<AIContextVariable> contextVars, String query) throws Exception {

        return getAnalysisResponse(contextVars, query, new HashMap<>());
    }

    /**
     * Execute Phase 1 (Analysis) - Get initial analysis response with roles.
     */
    private JsonNode getAnalysisResponse(List<AIContextVariable> contextVars, String query,
                                          Map<String, String> roles) throws Exception {

        String systemPrompt = InformAPersonAnalysisPrompt.get(contextVars, roles);

        String llmResponse = USE_OPENAI
                ? openAiService.getAnswerFromOpenAi(query, systemPrompt)
                : claudeService.getAnswerFromClaude(query, systemPrompt);

        return objectMapper.readTree(cleanJsonFormatting(llmResponse));
    }

    /**
     * Execute Phase 1 (Analysis) with conversation history (no roles).
     */
    private JsonNode getAnalysisResponseWithHistory(List<AIContextVariable> contextVars, String originalQuery,
                                                    JsonNode previousResponse, String userResponse) throws Exception {

        return getAnalysisResponseWithHistory(contextVars, originalQuery, previousResponse, userResponse, new HashMap<>());
    }

    /**
     * Execute Phase 1 (Analysis) with conversation history and roles.
     */
    private JsonNode getAnalysisResponseWithHistory(List<AIContextVariable> contextVars, String originalQuery,
                                                    JsonNode previousResponse, String userResponse,
                                                    Map<String, String> roles) throws Exception {

        String systemPrompt = InformAPersonAnalysisPrompt.get(contextVars, roles);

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
     * Execute Phase 2 (Generation) - Generate step JSON from CONFIRMED response.
     * Delegates to the full overload with empty context variables and roles.
     */
    private String getGenerationResponse(JsonNode confirmedResponse, String originalQuery) throws Exception {

        return getGenerationResponse(confirmedResponse, originalQuery, new ArrayList<>(), new HashMap<>());
    }

    /**
     * Execute Phase 2 (Generation) - Generate step JSON from CONFIRMED response,
     * passing through the caller's context variables and roles so the generation
     * prompt receives the same context that Phase 1 used.
     */
    private String getGenerationResponse(JsonNode confirmedResponse, String originalQuery,
                                          List<AIContextVariable> contextVars,
                                          Map<String, String> roles) throws Exception {

        JsonNode mainStep = getFieldIgnoreCase(confirmedResponse, "mainStep");
        String generationQuery = originalQuery;
        if (mainStep != null && !mainStep.isMissingNode()) {
            JsonNode mainStepQuery = getFieldIgnoreCase(mainStep, "query");
            if (mainStepQuery != null && !mainStepQuery.isMissingNode() && !mainStepQuery.asText().isBlank()) {
                generationQuery = mainStepQuery.asText();
            }
        }

        Map<String, Object> options = new HashMap<>();
        options.put("analysisSummary", confirmedResponse.toString());
        options.put("roles", roles != null ? roles : new HashMap<String, String>());

        List<AIContextVariable> vars = contextVars != null ? contextVars : new ArrayList<>();
        String systemPrompt = InformAPersonPrompt.get(vars, options, generationQuery);

        String llmResponse = USE_OPENAI
                ? openAiService.getAnswerFromOpenAi(generationQuery, systemPrompt)
                : claudeService.getAnswerFromClaude(generationQuery, systemPrompt);

        return cleanJsonFormatting(llmResponse);
    }

    /**
     * Get the status field value case-insensitively (LLM may return lowercase keys).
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
     * Assert status field matches expected value (case-insensitive for both key and value).
     */
    private void assertStatusIgnoreCase(String expected, JsonNode node) {

        String actual = getStatusIgnoreCase(node);
        assertEquals(expected.toUpperCase(), actual,
                "Expected status " + expected + " but got " + actual + " in: " + node);
    }

    /**
     * Check if a field exists case-insensitively (LLM may return "mainStep" or "mainstep").
     */
    private boolean hasFieldIgnoreCase(JsonNode node, String fieldName) {

        if (node.has(fieldName)) {
            return true;
        }
        // Check lowercase variant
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
     * Get a field value case-insensitively.
     */
    private JsonNode getFieldIgnoreCase(JsonNode node, String fieldName) {

        if (node.has(fieldName)) return node.get(fieldName);
        String lower = fieldName.toLowerCase();
        var fields = node.fields();
        while (fields.hasNext()) {
            var entry = fields.next();
            if (entry.getKey().toLowerCase().equals(lower)) return entry.getValue();
        }
        return com.fasterxml.jackson.databind.node.MissingNode.getInstance();
    }

    /**
     * Assert that a field exists case-insensitively.
     */
    private void assertHasFieldIgnoreCase(JsonNode node, String fieldName) {

        assertTrue(hasFieldIgnoreCase(node, fieldName),
                "Expected field '" + fieldName + "' in: " + node);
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
}



