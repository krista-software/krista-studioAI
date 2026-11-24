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
import app.krista.extensions.ai.studio_ai.prompts.LoopAnalysisPrompt;
import app.krista.extensions.ai.studio_ai.prompts.LoopPrompt;
import app.krista.extensions.ai.studio_ai.service.ClaudeService;
import app.krista.extensions.ai.studio_ai.service.OpenAiService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Comprehensive bidirectional test suite for Loop step (CST_1080).
 * <p>
 * Tests the complete bidirectional flow:
 * - Phase 1 (Analysis): loop_analysis.txt → QUESTION/SUMMARY/CONFIRMED
 * - Phase 2 (Generation): loop.txt → Step JSON
 * <p>
 * Loop Types:
 * 1. Condition-based: {"condition": "formula_or_variable_or_true/false", "maxLoopCount": number, "title": "..."}
 * 2. Collection-based: {"listVariable": "variable_name", "title": "..."}
 * <p>
 * All tests are @Disabled by default to prevent accidental API calls during builds.
 * Enable individual tests when needed for validation.
 */
@Disabled("Bidirectional tests make actual LLM API calls - enable manually when needed")
class LoopBidirectionalTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(LoopBidirectionalTest.class);
    private static final String STEP_TYPE = "Loop (CST_1080)";
    private static final TestConfiguration config = TestConfiguration.getInstance();

    // Toggle between OpenAI and Claude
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
     * Test 01: Simple condition-based loop.
     * Query uses simple condition (counter > 10).
     * Expected: Analysis Phase creates condition-based loop → SUMMARY → Confirm → Generation with condition.
     */
    @Test
    void test_01_SimpleConditionLoop() throws Exception {
        LOGGER.info("TEST 01: Simple Condition-Based Loop");

        String query = "Loop until counter is greater than 10";
        List<AIContextVariable> contextVars = new ArrayList<>();
        contextVars.add(new AIContextVariable("counter", "Number", null));

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);

        // Handle potential questions before SUMMARY
        JsonNode currentResponse = analysisResponse;
        int maxTurns = 3;
        int turn = 0;
        while (getStatusIgnoreCase(currentResponse).equals("QUESTION") && turn < maxTurns) {
            turn++;
            LOGGER.info("Turn {}: Got QUESTION, answering", turn);
            currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, loop until counter > 10");
        }

        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "condition");
        assertHasFieldIgnoreCase(generatedStep, "maxLoopCount");
        assertHasFieldIgnoreCase(generatedStep, "title");

        LOGGER.info("✓ Test 01 PASSED - Simple condition-based loop");
    }

    /**
     * Test 02: Collection-based loop (iterate over list).
     * Query iterates over a list variable.
     * Expected: Analysis Phase creates collection-based loop → SUMMARY → Confirm → Generation with listVariable.
     */
    @Test
    void test_02_CollectionBasedLoop() throws Exception {
        LOGGER.info("TEST 02: Collection-Based Loop");

        String query = "Iterate over orders list";
        List<AIContextVariable> contextVars = new ArrayList<>();
        contextVars.add(new AIContextVariable("orders", "List", null));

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
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, iterate over orders list");
            } else if (questionType.equals("SYSTEM")) {
                String systemDataNeeded = getFieldIgnoreCase(currentResponse, "systemDataNeeded").asText().toUpperCase();
                LOGGER.info("SYSTEM question for: {}", systemDataNeeded);
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, iterate over orders list");
            }
        }

        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "listVariable");
        // LLM may return "orders" or "orders list" - both are acceptable
        String listVar = getFieldIgnoreCase(generatedStep, "listVariable").asText();
        assertTrue(listVar.equals("orders") || listVar.equals("orders list"),
                "Expected 'orders' or 'orders list', got: " + listVar);
        assertHasFieldIgnoreCase(generatedStep, "title");

        LOGGER.info("✓ Test 02 PASSED - Collection-based loop");
    }


    /**
     * Test 03: Loop with custom maxLoopCount.
     * Query specifies custom max iteration count.
     * Expected: Analysis Phase creates condition-based loop with custom maxLoopCount → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_03_CustomMaxLoopCount() throws Exception {
        LOGGER.info("TEST 03: Loop with Custom maxLoopCount");

        String query = "Loop until status equals 'Complete' with maximum 100 iterations";
        List<AIContextVariable> contextVars = new ArrayList<>();
        contextVars.add(new AIContextVariable("status", "Text", null));

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);

        // Handle potential questions before SUMMARY
        JsonNode currentResponse = analysisResponse;
        int maxTurns = 3;
        int turn = 0;
        while (getStatusIgnoreCase(currentResponse).equals("QUESTION") && turn < maxTurns) {
            turn++;
            LOGGER.info("Turn {}: Got QUESTION, answering", turn);
            currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, loop until status equals Complete with max 100 iterations");
        }

        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "condition");
        assertHasFieldIgnoreCase(generatedStep, "maxLoopCount");
        assertEquals(100, getFieldIgnoreCase(generatedStep, "maxLoopCount").asInt());

        LOGGER.info("✓ Test 03 PASSED - Custom maxLoopCount");
    }

    /**
     * Test 04: Loop with boolean variable condition.
     * Query uses boolean/switch variable in condition.
     * Expected: Analysis Phase creates condition-based loop → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_04_BooleanCondition() throws Exception {
        LOGGER.info("TEST 04: Loop with Boolean Condition");

        String query = "Loop while isActive is true";
        List<AIContextVariable> contextVars = new ArrayList<>();
        contextVars.add(new AIContextVariable("isActive", "Switch", null));

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);

        // Handle potential questions before SUMMARY
        JsonNode currentResponse = analysisResponse;
        int maxTurns = 3;
        int turn = 0;
        while (getStatusIgnoreCase(currentResponse).equals("QUESTION") && turn < maxTurns) {
            turn++;
            LOGGER.info("Turn {}: Got QUESTION, answering", turn);
            currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, loop while isActive is true");
        }

        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "condition");
        assertHasFieldIgnoreCase(generatedStep, "maxLoopCount");

        LOGGER.info("✓ Test 04 PASSED - Boolean condition");
    }

    /**
     * Test 05: Infinite loop (loop until true).
     * Query creates infinite loop with max count protection.
     * Expected: Analysis Phase creates condition-based loop with "true" → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_05_InfiniteLoop() throws Exception {
        LOGGER.info("TEST 05: Infinite Loop (loop until true)");

        String query = "Loop until true with max 1000 iterations";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);

        // Handle potential questions before SUMMARY
        JsonNode currentResponse = analysisResponse;
        int maxTurns = 3;
        int turn = 0;
        while (getStatusIgnoreCase(currentResponse).equals("QUESTION") && turn < maxTurns) {
            turn++;
            LOGGER.info("Turn {}: Got QUESTION, answering", turn);
            currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, infinite loop with max 1000 iterations");
        }

        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "condition");
        assertHasFieldIgnoreCase(generatedStep, "maxLoopCount");

        LOGGER.info("✓ Test 05 PASSED - Infinite loop");
    }

    /**
     * Test 06: Loop over list of entities.
     * Query iterates over list of entity objects.
     * Expected: Analysis Phase creates collection-based loop → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_06_LoopOverEntityList() throws Exception {
        LOGGER.info("TEST 06: Loop Over List of Entities");

        String query = "Iterate over customers list";
        List<AIContextVariable> contextVars = new ArrayList<>();
        contextVars.add(new AIContextVariable("customers", "List", null));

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
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, iterate over customers list");
            } else if (questionType.equals("SYSTEM")) {
                String systemDataNeeded = getFieldIgnoreCase(currentResponse, "systemDataNeeded").asText().toUpperCase();
                LOGGER.info("SYSTEM question for: {}", systemDataNeeded);
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, iterate over customers list");
            }
        }

        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "listVariable");
        // LLM may return "customers" or "customers list" - both are acceptable
        String listVar = getFieldIgnoreCase(generatedStep, "listVariable").asText();
        assertTrue(listVar.equals("customers") || listVar.equals("customers list"),
                "Expected 'customers' or 'customers list', got: " + listVar);

        LOGGER.info("✓ Test 06 PASSED - Loop over entity list");
    }


    /**
     * Test 07: Complex condition with multiple variables.
     * Query uses complex condition involving multiple variables.
     * Expected: Analysis Phase creates condition-based loop → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_07_ComplexCondition() throws Exception {
        LOGGER.info("TEST 07: Complex Condition with Multiple Variables");

        String query = "Loop until attempts is greater than 5 AND status equals 'Failed'";
        List<AIContextVariable> contextVars = new ArrayList<>();
        contextVars.add(new AIContextVariable("attempts", "Number", null));
        contextVars.add(new AIContextVariable("status", "Text", null));

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);

        // Handle potential questions before SUMMARY
        JsonNode currentResponse = analysisResponse;
        int maxTurns = 3;
        int turn = 0;
        while (getStatusIgnoreCase(currentResponse).equals("QUESTION") && turn < maxTurns) {
            turn++;
            LOGGER.info("Turn {}: Got QUESTION, answering", turn);
            currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, loop until attempts > 5 AND status equals Failed");
        }

        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "condition");
        assertHasFieldIgnoreCase(generatedStep, "maxLoopCount");

        LOGGER.info("✓ Test 07 PASSED - Complex condition");
    }

    /**
     * Test 08: Loop with date comparison.
     * Query uses date comparison in loop condition.
     * Expected: Analysis Phase creates condition-based loop → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_08_DateCondition() throws Exception {
        LOGGER.info("TEST 08: Loop with Date Comparison");

        String query = "Loop while expiryDate is in the future";
        List<AIContextVariable> contextVars = new ArrayList<>();
        contextVars.add(new AIContextVariable("expiryDate", "Date", null));

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);

        // Handle potential questions before SUMMARY
        JsonNode currentResponse = analysisResponse;
        int maxTurns = 3;
        int turn = 0;
        while (getStatusIgnoreCase(currentResponse).equals("QUESTION") && turn < maxTurns) {
            turn++;
            LOGGER.info("Turn {}: Got QUESTION, answering", turn);
            currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, loop while expiryDate is in the future");
        }

        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "condition");
        assertHasFieldIgnoreCase(generatedStep, "maxLoopCount");

        LOGGER.info("✓ Test 08 PASSED - Date condition");
    }

    /**
     * Test 09: Loop with list size check.
     * Query checks list size in loop condition.
     * Expected: Analysis Phase creates condition-based loop → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_09_ListSizeCondition() throws Exception {
        LOGGER.info("TEST 09: Loop with List Size Check");

        String query = "Loop until items list size is less than 3";
        List<AIContextVariable> contextVars = new ArrayList<>();
        contextVars.add(new AIContextVariable("items", "List", null));

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);

        // Handle potential questions before SUMMARY
        JsonNode currentResponse = analysisResponse;
        int maxTurns = 3;
        int turn = 0;
        while (getStatusIgnoreCase(currentResponse).equals("QUESTION") && turn < maxTurns) {
            turn++;
            LOGGER.info("Turn {}: Got QUESTION, answering", turn);
            currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, loop until items list size < 3");
        }

        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "condition");
        assertHasFieldIgnoreCase(generatedStep, "maxLoopCount");

        LOGGER.info("✓ Test 09 PASSED - List size condition");
    }

    /**
     * Test 10: Loop over list with custom title.
     * Query specifies custom title for the loop.
     * Expected: Analysis Phase creates collection-based loop → SUMMARY → Confirm → Generation with custom title.
     */
    @Test
    void test_10_CustomTitle() throws Exception {
        LOGGER.info("TEST 10: Loop with Custom Title");

        String query = "Iterate over products list with title 'Process Each Product'";
        List<AIContextVariable> contextVars = new ArrayList<>();
        contextVars.add(new AIContextVariable("products", "List", null));

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);

        // Handle potential questions before SUMMARY
        JsonNode currentResponse = analysisResponse;
        int maxTurns = 3;
        int turn = 0;
        while (getStatusIgnoreCase(currentResponse).equals("QUESTION") && turn < maxTurns) {
            turn++;
            LOGGER.info("Turn {}: Got QUESTION, answering", turn);
            currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, iterate over products with title Process Each Product");
        }

        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "listVariable");
        assertHasFieldIgnoreCase(generatedStep, "title");

        LOGGER.info("✓ Test 10 PASSED - Custom title");
    }


    /**
     * Test 11: Missing information - USER question.
     * Query is incomplete, needs clarification.
     * Expected: Analysis Phase asks USER question → User answers → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_11_MissingInfo_UserQuestion() throws Exception {
        LOGGER.info("TEST 11: Missing Information - USER Question");

        String query = "Iterate over orders";
        List<AIContextVariable> contextVars = new ArrayList<>();
        contextVars.add(new AIContextVariable("orders", "List", null));
        contextVars.add(new AIContextVariable("products", "List", null));

        // PHASE 1: Analysis - May ask which list
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        LOGGER.info("Initial analysis response: {}", analysisResponse.toPrettyString());

        // Handle potential questions
        JsonNode currentResponse = analysisResponse;
        int maxTurns = 3;
        int turn = 0;
        while (getStatusIgnoreCase(currentResponse).equals("QUESTION") && turn < maxTurns) {
            turn++;
            String questionType = getFieldIgnoreCase(currentResponse, "questionType").asText().toUpperCase();
            LOGGER.info("Turn {}: Got {} question", turn, questionType);

            if (questionType.equals("USER")) {
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, iterate over orders list");
            } else if (questionType.equals("SYSTEM")) {
                String systemDataNeeded = getFieldIgnoreCase(currentResponse, "systemDataNeeded").asText().toUpperCase();
                LOGGER.info("SYSTEM question for: {}", systemDataNeeded);
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, iterate over orders list");
            }
        }

        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "listVariable");

        LOGGER.info("✓ Test 11 PASSED - USER question handled");
    }

    /**
     * Test 12: User rejection scenario.
     * User rejects SUMMARY and provides corrections.
     * Expected: Analysis Phase handles rejection → Updates → New SUMMARY → Confirm → Generation.
     */
    @Test
    void test_12_UserRejection_Correction() throws Exception {
        LOGGER.info("TEST 12: User Rejection - Correction");

        String query = "Loop until counter is greater than 10";
        List<AIContextVariable> contextVars = new ArrayList<>();
        contextVars.add(new AIContextVariable("counter", "Number", null));

        // PHASE 1: Analysis
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);

        // Handle potential questions before SUMMARY
        JsonNode currentResponse = analysisResponse;
        int maxTurns = 3;
        int turn = 0;
        while (getStatusIgnoreCase(currentResponse).equals("QUESTION") && turn < maxTurns) {
            turn++;
            LOGGER.info("Turn {}: Got QUESTION, answering", turn);
            currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, loop until counter > 10");
        }

        assertStatusIgnoreCase("SUMMARY", currentResponse);

        // User rejects and provides correction
        String rejection = "no, change the condition to counter greater than 20 with max 50 iterations";
        JsonNode response2 = getAnalysisResponseWithHistory(contextVars, query, currentResponse, rejection);

        // Handle potential questions after rejection
        currentResponse = response2;
        turn = 0;
        while (getStatusIgnoreCase(currentResponse).equals("QUESTION") && turn < maxTurns) {
            turn++;
            LOGGER.info("Turn {}: Got QUESTION after rejection, answering", turn);
            currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, loop until counter > 20 with max 50 iterations");
        }

        // Should get new SUMMARY with updated condition
        assertStatusIgnoreCase("SUMMARY", currentResponse);

        // User confirms
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        // PHASE 2: Generation
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "condition");
        assertHasFieldIgnoreCase(generatedStep, "maxLoopCount");

        LOGGER.info("✓ Test 12 PASSED - User rejection and correction handled");
    }

    /**
     * Test 13: Loop with MultiField subfield in condition.
     * Query uses subfield in loop condition.
     * Expected: Analysis Phase creates condition-based loop → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_13_SubfieldCondition() throws Exception {
        LOGGER.info("TEST 13: Loop with MultiField Subfield Condition");

        String query = "Loop while address city equals 'New York'";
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
            currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, loop while address.city equals New York");
        }

        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "condition");
        assertHasFieldIgnoreCase(generatedStep, "maxLoopCount");

        LOGGER.info("✓ Test 13 PASSED - Subfield condition");
    }

    /**
     * Test 14: Loop with PickList field condition.
     * Query uses PickList field in loop condition.
     * Expected: Analysis Phase creates condition-based loop → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_14_PickListCondition() throws Exception {
        LOGGER.info("TEST 14: Loop with PickList Condition");

        String query = "Loop until status equals 'Completed'";
        List<AIContextVariable> contextVars = new ArrayList<>();
        contextVars.add(new AIContextVariable("status", "PickList", null));

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);

        // Handle potential questions before SUMMARY
        JsonNode currentResponse = analysisResponse;
        int maxTurns = 3;
        int turn = 0;
        while (getStatusIgnoreCase(currentResponse).equals("QUESTION") && turn < maxTurns) {
            turn++;
            LOGGER.info("Turn {}: Got QUESTION, answering", turn);
            currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, loop until status equals Completed");
        }

        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "condition");
        assertHasFieldIgnoreCase(generatedStep, "maxLoopCount");

        LOGGER.info("✓ Test 14 PASSED - PickList condition");
    }


    /**
     * Test 15: Inline ManageInfo with loop.
     * Query creates variable before looping.
     * Expected: Analysis Phase creates inline + loop → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_15_InlineManageInfo() throws Exception {
        LOGGER.info("TEST 15: Inline ManageInfo with Loop");

        String query = "Initialize counter to 0 and loop until counter is greater than 10";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);

        // Handle potential questions before SUMMARY
        JsonNode currentResponse = analysisResponse;
        int maxTurns = 3;
        int turn = 0;
        while (getStatusIgnoreCase(currentResponse).equals("QUESTION") && turn < maxTurns) {
            turn++;
            LOGGER.info("Turn {}: Got QUESTION, answering", turn);
            currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, create counter variable with value 0, then loop until counter > 10");
        }

        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        // Check for inline ManageInfo
        if (hasFieldIgnoreCase(confirmedResponse, "inlineManageInfo")) {
            assertTrue(getFieldIgnoreCase(confirmedResponse, "inlineManageInfo").get("needed").asBoolean());
        }

        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "condition");
        assertHasFieldIgnoreCase(generatedStep, "maxLoopCount");

        LOGGER.info("✓ Test 15 PASSED - Inline ManageInfo with loop");
    }

    /**
     * Test 16: Loop with entity field in condition (SYSTEM question).
     * Query uses entity field in loop condition, needs entity definition.
     * Expected: Analysis Phase asks SYSTEM question for ENTITY_FULL_DEFINITION → Gets definition → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_16_EntityFieldCondition_SystemQuestion() throws Exception {
        LOGGER.info("TEST 16: Loop with Entity Field - SYSTEM Question");

        String query = "Loop while Customer status equals 'Active'";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // PHASE 1: Analysis - May ask SYSTEM question for entity definition
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        LOGGER.info("Analysis Response: {}", analysisResponse.toPrettyString());

        JsonNode currentResponse = analysisResponse;
        int maxTurns = 5; // Increased to 5 to handle multiple questions
        int turn = 0;

        // Handle potential questions (SYSTEM or USER)
        while (getStatusIgnoreCase(currentResponse).equals("QUESTION") && turn < maxTurns) {
            turn++;
            String questionType = getFieldIgnoreCase(currentResponse, "questionType").asText().toUpperCase();
            LOGGER.info("Turn {}: Got {} question", turn, questionType);

            if (questionType.equals("SYSTEM")) {
                String systemDataNeeded = getFieldIgnoreCase(currentResponse, "systemDataNeeded").asText().toUpperCase();
                LOGGER.info("SYSTEM data needed: {}", systemDataNeeded);

                if (systemDataNeeded.equals("ENTITY_FULL_DEFINITION") || systemDataNeeded.equals("ENTITY_METADATA")) {
                    // Provide mock entity definition
                    String entityDefinition = "{\"Customer\":{\"fields\":[{\"name\":\"status\",\"type\":\"Text\"}]}}";
                    currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, entityDefinition);
                } else {
                    LOGGER.warn("Unexpected SYSTEM question: {}, answering with yes", systemDataNeeded);
                    currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, loop while Customer status equals Active");
                }
            } else if (questionType.equals("USER")) {
                String question = hasFieldIgnoreCase(currentResponse, "question")
                        ? getFieldIgnoreCase(currentResponse, "question").asText()
                        : "";
                LOGGER.info("USER question: {}", question);
                // Answer user question
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, loop while Customer status field equals Active");
            }

            LOGGER.info("Turn {} response status: {}", turn, getStatusIgnoreCase(currentResponse));
        }

        // Should eventually get SUMMARY
        if (!getStatusIgnoreCase(currentResponse).equals("SUMMARY")) {
            LOGGER.error("Failed to reach SUMMARY after {} turns. Final response: {}", turn, currentResponse.toPrettyString());
        }
        assertStatusIgnoreCase("SUMMARY", currentResponse);

        // User confirms
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        // PHASE 2: Generation
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "condition");
        assertHasFieldIgnoreCase(generatedStep, "maxLoopCount");

        LOGGER.info("✓ Test 16 PASSED - Entity field with SYSTEM question handled");
    }

    /**
     * Test 17: Loop with numeric comparison operators.
     * Query uses various numeric comparison operators.
     * Expected: Analysis Phase creates condition-based loop → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_17_NumericComparison() throws Exception {
        LOGGER.info("TEST 17: Loop with Numeric Comparison");

        String query = "Loop while price is less than or equal to 100";
        List<AIContextVariable> contextVars = new ArrayList<>();
        contextVars.add(new AIContextVariable("price", "Number", null));

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);

        // Handle potential questions before SUMMARY
        JsonNode currentResponse = analysisResponse;
        int maxTurns = 3;
        int turn = 0;
        while (getStatusIgnoreCase(currentResponse).equals("QUESTION") && turn < maxTurns) {
            turn++;
            LOGGER.info("Turn {}: Got QUESTION, answering", turn);
            currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, loop while price <= 100");
        }

        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "condition");
        assertHasFieldIgnoreCase(generatedStep, "maxLoopCount");

        LOGGER.info("✓ Test 17 PASSED - Numeric comparison");
    }

    /**
     * Test 18: Loop with string comparison.
     * Query uses string comparison operations.
     * Expected: Analysis Phase creates condition-based loop → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_18_StringComparison() throws Exception {
        LOGGER.info("TEST 18: Loop with String Comparison");

        String query = "Loop while name contains 'test'";
        List<AIContextVariable> contextVars = new ArrayList<>();
        contextVars.add(new AIContextVariable("name", "Text", null));

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);

        // Handle potential questions before SUMMARY
        JsonNode currentResponse = analysisResponse;
        int maxTurns = 3;
        int turn = 0;
        while (getStatusIgnoreCase(currentResponse).equals("QUESTION") && turn < maxTurns) {
            turn++;
            LOGGER.info("Turn {}: Got QUESTION, answering", turn);
            currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, loop while name contains test");
        }

        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "condition");
        assertHasFieldIgnoreCase(generatedStep, "maxLoopCount");

        LOGGER.info("✓ Test 18 PASSED - String comparison");
    }


    /**
     * Test 19: Loop over list of MultiField.
     * Query iterates over list of MultiField objects.
     * Expected: Analysis Phase creates collection-based loop → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_19_LoopOverMultiFieldList() throws Exception {
        LOGGER.info("TEST 19: Loop Over List of MultiField");

        String query = "Iterate over addresses list";
        List<AIContextVariable> contextVars = new ArrayList<>();
        contextVars.add(new AIContextVariable("addresses", "List", null));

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
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, iterate over addresses list");
            } else if (questionType.equals("SYSTEM")) {
                String systemDataNeeded = getFieldIgnoreCase(currentResponse, "systemDataNeeded").asText().toUpperCase();
                LOGGER.info("SYSTEM question for: {}", systemDataNeeded);
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, iterate over addresses list");
            }
        }

        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "listVariable");
        // LLM may return "addresses" or "addresses list" - both are acceptable
        String listVar = getFieldIgnoreCase(generatedStep, "listVariable").asText();
        assertTrue(listVar.equals("addresses") || listVar.equals("addresses list"),
                "Expected 'addresses' or 'addresses list', got: " + listVar);

        LOGGER.info("✓ Test 19 PASSED - Loop over MultiField list");
    }

    /**
     * Test 20: Complex scenario with all features.
     * Query combines inline ManageInfo, complex condition, multiple variables, and custom settings.
     * Expected: Complete bidirectional flow with all features working together.
     */
    @Test
    void test_20_ComplexScenario_AllFeatures() throws Exception {
        LOGGER.info("TEST 20: Complex Scenario with All Features");

        String query = "Initialize retryCount to 0 and loop while retryCount is less than 5 AND status not equals 'Success' with max 10 iterations";
        List<AIContextVariable> contextVars = new ArrayList<>();
        contextVars.add(new AIContextVariable("status", "Text", null));

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);

        // Handle potential questions before SUMMARY
        JsonNode currentResponse = analysisResponse;
        int maxTurns = 3;
        int turn = 0;
        while (getStatusIgnoreCase(currentResponse).equals("QUESTION") && turn < maxTurns) {
            turn++;
            LOGGER.info("Turn {}: Got QUESTION, answering", turn);
            currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, create retryCount variable with value 0, then loop while retryCount < 5 AND status not equals Success with max 10 iterations");
        }

        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        // Check for inline ManageInfo
        if (hasFieldIgnoreCase(confirmedResponse, "inlineManageInfo")) {
            assertTrue(getFieldIgnoreCase(confirmedResponse, "inlineManageInfo").get("needed").asBoolean());
        }

        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "condition");
        assertHasFieldIgnoreCase(generatedStep, "maxLoopCount");
        assertEquals(10, getFieldIgnoreCase(generatedStep, "maxLoopCount").asInt());
        assertHasFieldIgnoreCase(generatedStep, "title");

        LOGGER.info("✓ Test 20 PASSED - Complex scenario with all features");
    }

    // ==================== HELPER METHODS ====================

    /**
     * Execute Phase 1 (Analysis) - Get initial analysis response.
     */
    private JsonNode getAnalysisResponse(List<AIContextVariable> contextVars, String query) throws Exception {
        String systemPrompt = LoopAnalysisPrompt.get(contextVars);

        String llmResponse = USE_OPENAI
                ? openAiService.getAnswerFromOpenAi(query, systemPrompt)
                : claudeService.getAnswerFromClaude(query, systemPrompt);

        llmResponse = cleanJsonFormatting(llmResponse);
        return objectMapper.readTree(llmResponse);
    }

    /**
     * Execute Phase 1 (Analysis) - Continue conversation with user response.
     */
    private JsonNode getAnalysisResponseWithHistory(List<AIContextVariable> contextVars, String query,
                                                    JsonNode previousResponse, String userAnswer) throws Exception {
        String systemPrompt = LoopAnalysisPrompt.get(contextVars);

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
     * Execute Phase 2 (Generation) - Generate step JSON from CONFIRMED response.
     * Uses empty contextVars list by default.
     */
    private String getGenerationResponse(JsonNode confirmedResponse, String query) throws Exception {
        return getGenerationResponse(confirmedResponse, query, new ArrayList<>());
    }

    /**
     * Execute Phase 2 (Generation) - Generate step JSON from CONFIRMED response with contextVars.
     */
    private String getGenerationResponse(JsonNode confirmedResponse, String query,
                                         List<AIContextVariable> contextVars) throws Exception {

        // LoopPrompt uses <<QUERY>> directly (no analysisSummary).
        // Try mainStep.query first, fall back to original query if generation returns {}
        JsonNode mainStep = getFieldIgnoreCase(confirmedResponse, "mainStep");
        String generationQuery = query;
        if (mainStep != null && !mainStep.isMissingNode()) {
            JsonNode mainStepQuery = getFieldIgnoreCase(mainStep, "query");
            if (mainStepQuery != null && !mainStepQuery.isMissingNode() && !mainStepQuery.asText().isBlank()) {
                generationQuery = mainStepQuery.asText();
            }
        }

        Map<String, Object> options = new HashMap<>();
        options.put("analysisSummary", confirmedResponse.toString());

        String systemPrompt = LoopPrompt.get(contextVars, options, generationQuery);
        String llmResponse = USE_OPENAI
                ? openAiService.getAnswerFromOpenAi(generationQuery, systemPrompt)
                : claudeService.getAnswerFromClaude(generationQuery, systemPrompt);
        String stepJSON = cleanJsonFormatting(llmResponse);

        if ("{}".equals(stepJSON.trim()) && !generationQuery.equals(query)) {
            LOGGER.warn("Generation returned {} with mainStep.query, retrying with original query");
            systemPrompt = LoopPrompt.get(contextVars, options, query);
            llmResponse = USE_OPENAI
                    ? openAiService.getAnswerFromOpenAi(query, systemPrompt)
                    : claudeService.getAnswerFromClaude(query, systemPrompt);
            stepJSON = cleanJsonFormatting(llmResponse);
        }

        return stepJSON;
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
