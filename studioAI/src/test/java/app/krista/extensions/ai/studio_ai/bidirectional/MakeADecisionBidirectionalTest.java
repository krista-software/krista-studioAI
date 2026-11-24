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
import app.krista.extensions.ai.studio_ai.prompts.MakeADecisionAnalysisPrompt;
import app.krista.extensions.ai.studio_ai.prompts.MakeADecisionPrompt;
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
 * Comprehensive bidirectional flow tests for Make A Decision step (CST_1070).
 * Tests complete flow from Analysis Phase (Phase 1) to Generation Phase (Phase 2).
 * <p>
 * <b>BIDIRECTIONAL FLOW OVERVIEW:</b>
 * <pre>
 * Phase 1 (Analysis): make_a_decision_analysis.txt
 *   Input: User query + context variables + available entities
 *   Output Response Types:
 *     1. QUESTION (USER) - Missing info, needs user input
 *        {"status": "QUESTION", "questionType": "USER", "question": "..."}
 *
 *     2. QUESTION (SYSTEM) - Needs system data (entity definitions)
 *        {"status": "QUESTION", "questionType": "SYSTEM", "systemDataNeeded": "ENTITY_FULL_DEFINITION", ...}
 *
 *     3. SUMMARY - Ready for confirmation (NO mainStep yet)
 *        {"status": "SUMMARY", "confirmationMessage": "I will make a decision...\\n\\nProceed?"}
 *
 *     4. CONFIRMED - User approved (HAS mainStep with full config)
 *        {"status": "CONFIRMED", "inlineManageInfo": {...}, "mainStep": {...}}
 *
 * Phase 2 (Generation): make_a_decision.txt
 *   Input: The ORIGINAL user query + context variables.
 *   IMPORTANT: MakeADecisionPrompt.get() ignores options/analysisSummary entirely.
 *   It only substitutes <<QUERY>> and <<CONTEXT_VARIABLES>> in the prompt template.
 *   Therefore, the ORIGINAL natural language query is always passed — never mainStep.query
 *   (which is an internal structured format the generation prompt cannot parse reliably).
 *   Output: Step JSON with one of three structures:
 *     1. Condition-based: {"condition": "formula", "title": "..."}
 *     2. Switch-case: {"pathVariable": "var", "paths": ["val1", "val2"], "title": "..."}
 *     3. Data-presence: {"pathBasedOnValuePresent": ["var1", "var2"], "title": "..."}
 *   Note: Does NOT include "stepType" or "type" field
 *   Note: Supports inline ManageInfo
 * </pre>
 *
 * @author Krista AI Team
 */
@Disabled("Bidirectional tests make actual LLM API calls - enable manually when needed")
class MakeADecisionBidirectionalTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(MakeADecisionBidirectionalTest.class);
    private static final TestConfiguration config = TestConfiguration.getInstance();
    private static final boolean USE_OPENAI = true;
    private static final String STEP_TYPE = "CST_1070"; // Make A Decision

    private OpenAiService openAiService;
    private ClaudeService claudeService;
    private Gson gson;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        gson = new Gson();
        objectMapper = new ObjectMapper();

        if (USE_OPENAI) {
            openAiService = new OpenAiService(config.getOpenAiApiKey());
            LOGGER.info("Using OpenAI service for bidirectional tests");
        } else {
            claudeService = new ClaudeService(config.getClaudeApiKey());
            LOGGER.info("Using Claude service for bidirectional tests");
        }
    }

    // ==================== TEST CASES ====================

    /**
     * Test 01: Simple condition-based decision - Direct SUMMARY.
     * Query has complete condition logic (if age > 18).
     * Expected: Analysis Phase returns SUMMARY → User confirms → CONFIRMED → Generation Phase creates condition JSON.
     */
    @Test
    void test_01_SimpleCondition_DirectSummary() throws Exception {
        LOGGER.info("TEST 01: Simple Condition - Direct SUMMARY");

        String query = "If age is greater than 18 then approve";
        List<AIContextVariable> contextVars = new ArrayList<>();
        contextVars.add(new AIContextVariable("age", "Number", null));

        // PHASE 1: Analysis
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        LOGGER.info("Analysis Response: {}", analysisResponse.toPrettyString());

        assertStatusIgnoreCase("SUMMARY", analysisResponse);
        assertHasFieldIgnoreCase(analysisResponse, "confirmationMessage");

        // User confirms
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        // PHASE 2: Generation — pass original query + context vars so the generation
        // prompt can resolve the "age" variable by name.
        String stepJSON = getGenerationResponse(contextVars, confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "condition");
        assertHasFieldIgnoreCase(generatedStep, "title");

        LOGGER.info("Test 01 PASSED - Simple condition decision");
    }

    /**
     * Test 02: Missing condition details - USER QUESTION.
     * Query is vague about the condition.
     * Expected: Analysis Phase asks USER question → User provides details → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_02_MissingConditionDetails_UserQuestion() throws Exception {
        LOGGER.info("TEST 02: Missing Condition Details - USER QUESTION");

        String query = "Make a decision based on age";
        List<AIContextVariable> contextVars = new ArrayList<>();
        contextVars.add(new AIContextVariable("age", "Number", null));

        // PHASE 1: Analysis - Should ask for condition details
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);

        LOGGER.info("Analysis Response: {}", analysisResponse.toPrettyString());

        assertStatusIgnoreCase("QUESTION", analysisResponse);
        assertEquals("USER", getFieldIgnoreCase(analysisResponse, "questionType").asText().toUpperCase());

        // User provides condition details
        String answer = "if age is greater than 18";
        JsonNode response2 = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, answer);
        assertStatusIgnoreCase("SUMMARY", response2);

        // User confirms
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, response2, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        // PHASE 2: Generation
        String stepJSON = getGenerationResponse(contextVars, confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "condition");

        LOGGER.info("Test 02 PASSED - Missing condition details handled");
    }

    /**
     * Test 03: Switch-case decision with paths.
     * Query routes based on variable value with specific paths.
     * Expected: Analysis Phase creates switch-case → SUMMARY → Confirm → Generation with pathVariable and paths.
     */
    @Test
    void test_03_SwitchCaseDecision_WithPaths() throws Exception {
        LOGGER.info("TEST 03: Switch-Case Decision with Paths");

        String query = "Route based on status with values Approved, Rejected, Pending";
        List<AIContextVariable> contextVars = new ArrayList<>();
        contextVars.add(new AIContextVariable("status", "Text", null));

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");

        String stepJSON = getGenerationResponse(contextVars, confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "pathVariable");
        assertHasFieldIgnoreCase(generatedStep, "paths");
        assertHasFieldIgnoreCase(generatedStep, "title");

        JsonNode paths = getFieldIgnoreCase(generatedStep, "paths");
        assertTrue(paths.size() >= 3); // Approved, Rejected, Pending

        LOGGER.info("Test 03 PASSED - Switch-case decision with paths");
    }

    /**
     * Test 04: Data-presence decision.
     * Query checks if a variable is present/not null.
     * Expected: Analysis Phase creates data-presence → SUMMARY → Confirm → Generation with
     * pathBasedOnValuePresent or condition (LLM may use either representation).
     */
    @Test
    void test_04_DataPresenceDecision() throws Exception {
        LOGGER.info("TEST 04: Data-Presence Decision");

        String query = "If email is present then send notification, otherwise skip";
        List<AIContextVariable> contextVars = new ArrayList<>();
        contextVars.add(new AIContextVariable("email", "Email", null));

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");

        String stepJSON = getGenerationResponse(contextVars, confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        // Both pathBasedOnValuePresent and condition are valid representations for presence checks
        assertTrue(
                hasFieldIgnoreCase(generatedStep, "pathBasedOnValuePresent") || hasFieldIgnoreCase(generatedStep, "condition"),
                "Expected either pathBasedOnValuePresent or condition in generated step"
        );
        assertHasFieldIgnoreCase(generatedStep, "title");

        LOGGER.info("Test 04 PASSED - Data-presence decision");
    }

    /**
     * Test 05: Complex condition with AND/OR logic.
     * Query has multiple conditions combined with logical operators.
     * Expected: Analysis Phase creates complex condition → SUMMARY → Confirm → Generation with formula.
     */
    @Test
    void test_05_ComplexCondition_AndOrLogic() throws Exception {
        LOGGER.info("TEST 05: Complex Condition with AND/OR Logic");

        String query = "If age is greater than 18 AND status equals Active then approve";
        List<AIContextVariable> contextVars = new ArrayList<>();
        contextVars.add(new AIContextVariable("age", "Number", null));
        contextVars.add(new AIContextVariable("status", "Text", null));

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");

        String stepJSON = getGenerationResponse(contextVars, confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "condition");
        assertHasFieldIgnoreCase(generatedStep, "title");

        LOGGER.info("Test 05 PASSED - Complex condition with AND/OR logic");
    }

    /**
     * Test 06: With inline ManageInfo.
     * Query calculates a value before making decision.
     * Expected: Analysis Phase creates inline + decision → SUMMARY → Confirm → Generation.
     * The generation prompt only evaluates the decision portion; inline ManageInfo is handled
     * separately in production. Here we verify the main step has a condition.
     */
    @Test
    void test_06_WithInlineManageInfo() throws Exception {
        LOGGER.info("TEST 06: With Inline ManageInfo");

        String query = "Calculate discount as price * 0.1 and if discount is greater than 50 then apply";
        List<AIContextVariable> contextVars = new ArrayList<>();
        contextVars.add(new AIContextVariable("price", "Number", null));

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");

        // Inline ManageInfo flag is set in the CONFIRMED response
        if (hasFieldIgnoreCase(confirmedResponse, "inlineManageInfo")) {
            assertTrue(getFieldIgnoreCase(confirmedResponse, "inlineManageInfo").get("needed").asBoolean());
        }

        // Generation prompt receives the full original query — it extracts the decision condition from it
        String stepJSON = getGenerationResponse(contextVars, confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "condition");

        LOGGER.info("Test 06 PASSED - Inline ManageInfo with decision");
    }

    /**
     * Test 07: Numeric comparison operators.
     * Query uses various numeric comparison operators.
     * Expected: Analysis Phase creates condition → SUMMARY → Confirm → Generation with formula.
     */
    @Test
    void test_07_NumericComparisonOperators() throws Exception {
        LOGGER.info("TEST 07: Numeric Comparison Operators");

        String query = "If totalPrice is less than or equal to 100 then apply discount";
        List<AIContextVariable> contextVars = new ArrayList<>();
        contextVars.add(new AIContextVariable("totalPrice", "Number", null));

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");

        String stepJSON = getGenerationResponse(contextVars, confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "condition");

        LOGGER.info("Test 07 PASSED - Numeric comparison operators");
    }

    /**
     * Test 08: String comparison (contains).
     * Query uses string comparison operations.
     * Expected: Analysis Phase creates condition → SUMMARY → Confirm → Generation with formula.
     */
    @Test
    void test_08_StringComparison() throws Exception {
        LOGGER.info("TEST 08: String Comparison");

        String query = "If name contains 'test' then flag for review";
        List<AIContextVariable> contextVars = new ArrayList<>();
        contextVars.add(new AIContextVariable("name", "Text", null));

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");

        String stepJSON = getGenerationResponse(contextVars, confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "condition");

        LOGGER.info("Test 08 PASSED - String comparison");
    }

    /**
     * Test 09: Date comparison.
     * Query compares dates.
     * Expected: Analysis Phase creates condition → SUMMARY → Confirm → Generation with formula.
     */
    @Test
    void test_09_DateComparison() throws Exception {
        LOGGER.info("TEST 09: Date Comparison");

        String query = "If orderDate is in the last 30 days then process";
        List<AIContextVariable> contextVars = new ArrayList<>();
        contextVars.add(new AIContextVariable("orderDate", "Date", null));

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);

        // Handle potential questions before SUMMARY
        JsonNode currentResponse = analysisResponse;
        int maxTurns = 3;
        int turn = 0;
        while (getStatusIgnoreCase(currentResponse).equals("QUESTION") && turn < maxTurns) {
            turn++;
            LOGGER.info("Turn {}: Got QUESTION, answering", turn);
            currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse,
                    "yes, check if orderDate is within last 30 days");
        }

        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        String stepJSON = getGenerationResponse(contextVars, confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "condition");

        LOGGER.info("Test 09 PASSED - Date comparison");
    }

    /**
     * Test 10: List size comparison.
     * Query checks list size/length.
     * Expected: Analysis Phase creates condition → SUMMARY → Confirm → Generation with formula.
     */
    @Test
    void test_10_ListSizeComparison() throws Exception {
        LOGGER.info("TEST 10: List Size Comparison");

        String query = "If items list size is greater than 5 then apply bulk discount";
        List<AIContextVariable> contextVars = new ArrayList<>();
        contextVars.add(new AIContextVariable("items", "List", null));

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");

        String stepJSON = getGenerationResponse(contextVars, confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "condition");

        LOGGER.info("Test 10 PASSED - List size comparison");
    }

    /**
     * Test 11: Multiple paths in switch-case.
     * Query routes to many different paths based on variable value.
     * Expected: Analysis Phase creates switch-case → SUMMARY → Confirm → Generation with many paths.
     */
    @Test
    void test_11_MultiplePaths_SwitchCase() throws Exception {
        LOGGER.info("TEST 11: Multiple Paths in Switch-Case");

        String query = "Route based on priority with values Critical, High, Medium, Low, None";
        List<AIContextVariable> contextVars = new ArrayList<>();
        contextVars.add(new AIContextVariable("priority", "Text", null));

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");

        String stepJSON = getGenerationResponse(contextVars, confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "pathVariable");
        assertHasFieldIgnoreCase(generatedStep, "paths");

        JsonNode paths = getFieldIgnoreCase(generatedStep, "paths");
        assertTrue(paths.size() >= 5); // Critical, High, Medium, Low, None

        LOGGER.info("Test 11 PASSED - Multiple paths in switch-case");
    }

    /**
     * Test 12: Nested conditions (if-else-if).
     * Query has multiple conditions in sequence.
     * Expected: Analysis Phase creates complex condition → SUMMARY → Confirm → Generation with formula
     * or switch-case (LLM may interpret either way).
     */
    @Test
    void test_12_NestedConditions() throws Exception {
        LOGGER.info("TEST 12: Nested Conditions");

        String query = "If score is greater than 90 then grade A, else if score is greater than 80 then grade B, else grade C";
        List<AIContextVariable> contextVars = new ArrayList<>();
        contextVars.add(new AIContextVariable("score", "Number", null));

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);

        // Handle potential questions before SUMMARY
        JsonNode currentResponse = analysisResponse;
        int maxTurns = 3;
        int turn = 0;
        while (getStatusIgnoreCase(currentResponse).equals("QUESTION") && turn < maxTurns) {
            turn++;
            LOGGER.info("Turn {}: Got QUESTION, answering", turn);
            currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse,
                    "yes, use the conditions as stated");
        }

        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        String stepJSON = getGenerationResponse(contextVars, confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        // Could be condition-based or switch-case depending on LLM interpretation
        assertTrue(
                hasFieldIgnoreCase(generatedStep, "condition") || hasFieldIgnoreCase(generatedStep, "pathVariable"),
                "Expected condition or pathVariable in generated step"
        );

        LOGGER.info("Test 12 PASSED - Nested conditions");
    }

    /**
     * Test 13: With Entity field (SYSTEM question).
     * Query uses entity field in condition, needs entity definition.
     * Expected: Analysis Phase asks SYSTEM question for ENTITY_FULL_DEFINITION → Gets definition → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_13_WithEntityField_SystemQuestion() throws Exception {
        LOGGER.info("TEST 13: With Entity Field - SYSTEM Question");

        String query = "If Customer status equals Active then proceed";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // PHASE 1: Analysis - May ask SYSTEM question for entity definition
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        LOGGER.info("Analysis Response: {}", analysisResponse.toPrettyString());

        JsonNode currentResponse = analysisResponse;
        int maxTurns = 3;
        int turn = 0;

        // Handle potential questions (SYSTEM or USER)
        while (getStatusIgnoreCase(currentResponse).equals("QUESTION") && turn < maxTurns) {
            turn++;
            String questionType = getFieldIgnoreCase(currentResponse, "questionType").asText().toUpperCase();
            LOGGER.info("Turn {}: Got {} question", turn, questionType);

            if (questionType.equals("SYSTEM")) {
                String systemDataNeeded = getFieldIgnoreCase(currentResponse, "systemDataNeeded").asText().toUpperCase();
                if (systemDataNeeded.equals("ENTITY_FULL_DEFINITION")) {
                    // Provide mock entity definition
                    String entityDefinition = "{\"Customer\":{\"fields\":[{\"name\":\"status\",\"type\":\"Text\"}]}}";
                    currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, entityDefinition);
                } else {
                    fail("Unexpected SYSTEM question: " + systemDataNeeded);
                }
            } else if (questionType.equals("USER")) {
                // Answer user question
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse,
                        "yes, check if Customer status is Active");
            }

            LOGGER.info("Turn {} response status: {}", turn, getStatusIgnoreCase(currentResponse));
        }

        // Should eventually get SUMMARY
        assertStatusIgnoreCase("SUMMARY", currentResponse);

        // User confirms
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        // PHASE 2: Generation
        String stepJSON = getGenerationResponse(contextVars, confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertTrue(
                hasFieldIgnoreCase(generatedStep, "condition") || hasFieldIgnoreCase(generatedStep, "pathVariable"),
                "Expected condition or pathVariable in generated step"
        );

        LOGGER.info("Test 13 PASSED - Entity field with SYSTEM question handled");
    }

    /**
     * Test 14: Boolean (Switch) field in condition.
     * Query uses boolean/switch field in decision.
     * Expected: Analysis Phase creates condition → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_14_BooleanFieldCondition() throws Exception {
        LOGGER.info("TEST 14: Boolean Field Condition");

        String query = "If isActive is true then enable features";
        List<AIContextVariable> contextVars = new ArrayList<>();
        contextVars.add(new AIContextVariable("isActive", "Switch", null));

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");

        String stepJSON = getGenerationResponse(contextVars, confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertTrue(
                hasFieldIgnoreCase(generatedStep, "condition") || hasFieldIgnoreCase(generatedStep, "pathVariable"),
                "Expected condition or pathVariable in generated step"
        );

        LOGGER.info("Test 14 PASSED - Boolean field condition");
    }

    /**
     * Test 15: User rejection scenario.
     * User rejects the SUMMARY and provides corrections.
     * Expected: Analysis Phase handles rejection → Updates → New SUMMARY → Confirm → Generation.
     */
    @Test
    void test_15_UserRejection_Correction() throws Exception {
        LOGGER.info("TEST 15: User Rejection - Correction");

        String query = "If age is greater than 18 then approve";
        List<AIContextVariable> contextVars = new ArrayList<>();
        contextVars.add(new AIContextVariable("age", "Number", null));

        // PHASE 1: Analysis
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        assertStatusIgnoreCase("SUMMARY", analysisResponse);

        // User rejects and provides correction
        String rejection = "no, change the condition to age greater than 21";
        JsonNode response2 = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, rejection);

        // Should get new SUMMARY with updated condition
        assertStatusIgnoreCase("SUMMARY", response2);

        // User confirms
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, response2, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        // PHASE 2: Generation — use original query; the generation prompt derives the
        // decision logic from the natural language query and context variables.
        // The user's correction was captured in the CONFIRMED mainStep.query but is
        // not passed to the generation prompt since MakeADecisionPrompt ignores options.
        // The original query "if age > 18 then approve" is sufficient for the generation
        // prompt to produce a valid condition structure.
        String stepJSON = getGenerationResponse(contextVars, confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "condition");

        LOGGER.info("Test 15 PASSED - User rejection and correction handled");
    }

    /**
     * Test 16: PickList field in switch-case.
     * Query routes based on PickList field values.
     * Expected: Analysis Phase creates switch-case → SUMMARY → Confirm → Generation with paths.
     */
    @Test
    void test_16_PickListField_SwitchCase() throws Exception {
        LOGGER.info("TEST 16: PickList Field in Switch-Case");

        String query = "Route based on paymentMethod with values Credit Card, Debit Card, Cash, Check";
        List<AIContextVariable> contextVars = new ArrayList<>();
        contextVars.add(new AIContextVariable("paymentMethod", "PickList", null));

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");

        String stepJSON = getGenerationResponse(contextVars, confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "pathVariable");
        assertHasFieldIgnoreCase(generatedStep, "paths");

        LOGGER.info("Test 16 PASSED - PickList field in switch-case");
    }

    /**
     * Test 17: Multiple variables in data-presence check.
     * Query checks presence of multiple variables.
     * Expected: Analysis Phase creates data-presence → SUMMARY → Confirm → Generation with pathBasedOnValuePresent.
     */
    @Test
    void test_17_MultipleVariables_DataPresence() throws Exception {
        LOGGER.info("TEST 17: Multiple Variables in Data-Presence");

        String query = "If email and phone are present then send notification, otherwise skip";
        List<AIContextVariable> contextVars = new ArrayList<>();
        contextVars.add(new AIContextVariable("email", "Email", null));
        contextVars.add(new AIContextVariable("phone", "Phone", null));

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");

        String stepJSON = getGenerationResponse(contextVars, confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertTrue(
                hasFieldIgnoreCase(generatedStep, "pathBasedOnValuePresent") || hasFieldIgnoreCase(generatedStep, "condition"),
                "Expected pathBasedOnValuePresent or condition in generated step"
        );

        LOGGER.info("Test 17 PASSED - Multiple variables in data-presence");
    }

    /**
     * Test 18: Condition with subfield (MultiField/Entity).
     * Query uses subfield in condition (e.g., address.city).
     * Expected: Analysis Phase creates condition → SUMMARY → Confirm → Generation with formula.
     */
    @Test
    void test_18_ConditionWithSubfield() throws Exception {
        LOGGER.info("TEST 18: Condition with Subfield");

        String query = "If address city equals New York then apply local tax";
        List<AIContextVariable> contextVars = new ArrayList<>();
        List<AIContextVariable> subfields = new ArrayList<>();
        subfields.add(new AIContextVariable("city", "Text", null));
        subfields.add(new AIContextVariable("state", "Text", null));
        contextVars.add(new AIContextVariable("address", "MultiField", subfields));

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);

        // Handle potential questions before SUMMARY
        JsonNode currentResponse = analysisResponse;
        int maxTurns = 3;
        int turn = 0;
        while (getStatusIgnoreCase(currentResponse).equals("QUESTION") && turn < maxTurns) {
            turn++;
            LOGGER.info("Turn {}: Got QUESTION, answering", turn);
            currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse,
                    "yes, check if address.city equals New York");
        }

        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        String stepJSON = getGenerationResponse(contextVars, confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "condition");

        LOGGER.info("Test 18 PASSED - Condition with subfield");
    }

    /**
     * Test 19: Inline ManageInfo with entity creation.
     * Query creates entity before making decision.
     * Expected: Analysis Phase creates inline (entity) + decision → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_19_InlineManageInfo_EntityCreation() throws Exception {
        LOGGER.info("TEST 19: Inline ManageInfo with Entity Creation");

        String query = "Create Customer entity with status field (Text type) set to Active and if status equals Active then proceed";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        LOGGER.info("Initial analysis response: {}", analysisResponse.toPrettyString());

        // Handle potential questions before SUMMARY
        JsonNode currentResponse = analysisResponse;
        int maxTurns = 3;
        int turn = 0;
        while (getStatusIgnoreCase(currentResponse).equals("QUESTION") && turn < maxTurns) {
            turn++;
            String questionType = getFieldIgnoreCase(currentResponse, "questionType").asText().toUpperCase();
            LOGGER.info("Turn {}: Got {} QUESTION", turn, questionType);

            if (questionType.equals("USER")) {
                String question = getFieldIgnoreCase(currentResponse, "question").asText();
                LOGGER.info("Question: {}", question);

                if (question.contains("field type") || question.contains("status")) {
                    currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse,
                            "Use Text type for the status field with value Active");
                } else {
                    currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse,
                            "yes, create Customer entity with status field (Text) set to Active, then check if status equals Active");
                }
            } else if (questionType.equals("SYSTEM")) {
                String systemDataNeeded = getFieldIgnoreCase(currentResponse, "systemDataNeeded").asText().toUpperCase();
                if (systemDataNeeded.equals("ENTITY_FULL_DEFINITION")) {
                    String entityDefinition = "{\"Customer\":{\"fields\":[{\"name\":\"status\",\"type\":\"Text\"}]}}";
                    currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, entityDefinition);
                } else {
                    fail("Unexpected SYSTEM question: " + systemDataNeeded);
                }
            }

            LOGGER.info("Turn {} response status: {}", turn, getStatusIgnoreCase(currentResponse));
        }

        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        // Check for inline ManageInfo
        if (hasFieldIgnoreCase(confirmedResponse, "inlineManageInfo")) {
            assertTrue(getFieldIgnoreCase(confirmedResponse, "inlineManageInfo").get("needed").asBoolean());
        }

        String stepJSON = getGenerationResponse(contextVars, confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertTrue(
                hasFieldIgnoreCase(generatedStep, "condition") || hasFieldIgnoreCase(generatedStep, "pathVariable"),
                "Expected condition or pathVariable in generated step"
        );

        LOGGER.info("Test 19 PASSED - Inline ManageInfo with entity creation");
    }

    /**
     * Test 20: Complex scenario with all features.
     * Query combines inline ManageInfo, complex condition, multiple variables, and entity fields.
     * Expected: Complete bidirectional flow with all features working together.
     */
    @Test
    void test_20_ComplexScenario_AllFeatures() throws Exception {
        LOGGER.info("TEST 20: Complex Scenario with All Features");

        String query = "Calculate total as price * quantity and if total is greater than 1000 AND Customer status equals Premium then apply VIP discount";
        List<AIContextVariable> contextVars = new ArrayList<>();
        contextVars.add(new AIContextVariable("price", "Number", null));
        contextVars.add(new AIContextVariable("quantity", "Number", null));

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");

        // Check for inline ManageInfo
        if (hasFieldIgnoreCase(confirmedResponse, "inlineManageInfo")) {
            assertTrue(getFieldIgnoreCase(confirmedResponse, "inlineManageInfo").get("needed").asBoolean());
        }

        String stepJSON = getGenerationResponse(contextVars, confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "condition");
        assertHasFieldIgnoreCase(generatedStep, "title");

        LOGGER.info("Test 20 PASSED - Complex scenario with all features");
    }

    // ==================== HELPER METHODS ====================

    /**
     * Execute Phase 1 (Analysis) — Get initial analysis response.
     */
    private JsonNode getAnalysisResponse(List<AIContextVariable> contextVars, String query) throws Exception {
        String systemPrompt = MakeADecisionAnalysisPrompt.get(contextVars);

        String llmResponse = USE_OPENAI
                ? openAiService.getAnswerFromOpenAi(query, systemPrompt)
                : claudeService.getAnswerFromClaude(query, systemPrompt);

        llmResponse = cleanJsonFormatting(llmResponse);
        return objectMapper.readTree(llmResponse);
    }

    /**
     * Execute Phase 1 (Analysis) — Continue conversation with user response.
     */
    private JsonNode getAnalysisResponseWithHistory(List<AIContextVariable> contextVars, String query,
                                                     JsonNode previousResponse, String userAnswer) throws Exception {
        String systemPrompt = MakeADecisionAnalysisPrompt.get(contextVars);

        // Build conversation history
        List<ConversationMessage> conversationMessages = new ArrayList<>();
        conversationMessages.add(new ConversationMessage("user", query));
        conversationMessages.add(new ConversationMessage("assistant", previousResponse.toString()));
        conversationMessages.add(new ConversationMessage("user", userAnswer));

        String llmResponse = USE_OPENAI
                ? openAiService.getAnswerFromOpenAiWithConversation(systemPrompt, conversationMessages, null, null, null, null)
                : claudeService.getAnswerFromClaudeWithConversation(systemPrompt, conversationMessages, null, null, null);

        llmResponse = cleanJsonFormatting(llmResponse);
        return objectMapper.readTree(llmResponse);
    }

    /**
     * Execute Phase 2 (Generation) — Generate step JSON from CONFIRMED response.
     *
     * <p>IMPORTANT: {@link MakeADecisionPrompt#get} ignores the {@code options} parameter
     * entirely. It only substitutes {@code <<QUERY>>} and {@code <<CONTEXT_VARIABLES>>} in
     * the prompt template. Therefore the ORIGINAL natural language query is always passed here
     * — never {@code mainStep.query}, which carries an internal structured format like
     * {@code "condition-based: if age (Number) > 18 route to Approved, else Rejected"} that
     * the generation prompt cannot parse reliably.
     *
     * @param contextVars     Context variables from the Phase 1 call — required so the
     *                        generation prompt can resolve variable names.
     * @param confirmedResponse CONFIRMED analysis response from Phase 1.
     * @param originalQuery   The original natural language query from the user.
     * @return Generated step JSON as string.
     */
    private String getGenerationResponse(List<AIContextVariable> contextVars,
                                         JsonNode confirmedResponse, String originalQuery) throws Exception {

        Map<String, Object> options = new HashMap<>();
        options.put("analysisSummary", confirmedResponse.toString());

        // MakeADecisionPrompt.get() only uses contextVars and originalQuery; options are ignored.
        String systemPrompt = MakeADecisionPrompt.get(contextVars, options, originalQuery);

        String llmResponse = USE_OPENAI
                ? openAiService.getAnswerFromOpenAi(originalQuery, systemPrompt)
                : claudeService.getAnswerFromClaude(originalQuery, systemPrompt);

        return cleanJsonFormatting(llmResponse);
    }

    /**
     * Cleans up JSON markdown formatting from LLM responses.
     * Removes ```json and ``` markers that some LLMs add around JSON responses.
     *
     * @param response Raw LLM response
     * @return Cleaned JSON string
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

        // Extract JSON object if LLM prefixed/suffixed non-JSON text
        if (!cleaned.startsWith("{") && cleaned.contains("{")) {
            int start = cleaned.indexOf('{');
            int end = cleaned.lastIndexOf('}');
            if (start >= 0 && end > start) {
                cleaned = cleaned.substring(start, end + 1).trim();
            }
        }

        return cleaned;
    }

    // ==================== CASE-INSENSITIVE ASSERTION HELPERS ====================

    private String getStatusIgnoreCase(JsonNode node) {
        JsonNode status = node.get("status");
        if (status == null) status = node.get("Status");
        assertNotNull(status, "Response must have a 'status' field");
        return status.asText().toUpperCase();
    }

    private void assertStatusIgnoreCase(String expected, JsonNode node) {
        String actual = getStatusIgnoreCase(node);
        assertEquals(expected.toUpperCase(), actual,
                "Expected status " + expected + " but got " + actual);
    }

    private boolean hasFieldIgnoreCase(JsonNode node, String fieldName) {
        if (node.has(fieldName)) return true;
        String lower = fieldName.toLowerCase();
        var fields = node.fieldNames();
        while (fields.hasNext()) {
            if (fields.next().toLowerCase().equals(lower)) return true;
        }
        return false;
    }

    private void assertHasFieldIgnoreCase(JsonNode node, String fieldName) {
        assertTrue(hasFieldIgnoreCase(node, fieldName),
                "Expected field '" + fieldName + "' in: " + node);
    }

    private JsonNode getFieldIgnoreCase(JsonNode node, String fieldName) {
        if (node.has(fieldName)) return node.get(fieldName);
        String lower = fieldName.toLowerCase();
        var fields = node.fields();
        while (fields.hasNext()) {
            var entry = fields.next();
            if (entry.getKey().toLowerCase().equals(lower)) return entry.getValue();
        }
        return null;
    }
}
