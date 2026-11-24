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
import app.krista.extensions.ai.studio_ai.prompts.ManageInfoAnalysisPrompt;
import app.krista.extensions.ai.studio_ai.prompts.ManageInfoPrompt;
import app.krista.extensions.ai.studio_ai.service.ClaudeService;
import app.krista.extensions.ai.studio_ai.service.OpenAiService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Comprehensive bidirectional test suite for Manage Info step (CST_1090).
 *
 * Tests the complete bidirectional flow:
 * Phase 1 (Analysis): Validates queries, asks clarifying questions, generates confirmation summaries
 * Phase 2 (Generation): Creates step JSON based on confirmed analysis data
 *
 * All tests are @Disabled by default to prevent accidental API calls.
 * Remove @Disabled annotation to run specific tests.
 *
 * Configuration:
 * - Toggle between OpenAI and Claude using USE_OPENAI flag
 * - API keys configured in TestConfiguration
 *
 * @author Krista AI Team
 */
@Disabled("Disabled by default to prevent accidental API calls. Remove @Disabled to run tests.")
class ManageInfoBidirectionalTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(ManageInfoBidirectionalTest.class);
    private static final ObjectMapper objectMapper = new ObjectMapper();
    private static final TestConfiguration config = TestConfiguration.getInstance();

    // Toggle between OpenAI and Claude
    private static final boolean USE_OPENAI = true;

    private static OpenAiService openAiService;
    private static ClaudeService claudeService;

    @BeforeAll
    static void setUp() {

        if (USE_OPENAI) {
            openAiService = new OpenAiService(config.getOpenAiApiKey());
            LOGGER.info("Using OpenAI service for bidirectional tests");
        } else {
            claudeService = new ClaudeService(config.getClaudeApiKey());
            LOGGER.info("Using Claude service for bidirectional tests");
        }
        LOGGER.info("=== ManageInfo Bidirectional Test Suite Initialized ===");
        LOGGER.info("Using LLM: {}", USE_OPENAI ? "OpenAI" : "Claude");
    }


    /**
     * Test 01: Simple variable creation.
     * Query creates a single text variable with a value.
     * Expected: Analysis Phase validates query → SUMMARY → Confirm → Generation with CREATE operation.
     */
    @Test
    void test_01_SimpleVariableCreation() throws Exception {

        LOGGER.info("TEST 01: Simple Variable Creation");

        String query = "Create text variable userName with value John Doe";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        LOGGER.info("Initial analysis response: {}", analysisResponse.toPrettyString());

        // Handle potential questions before SUMMARY
        JsonNode currentResponse = analysisResponse;
        int maxTurns = 5;
        int turn = 0;
        while (getStatusIgnoreCase(currentResponse).equals("QUESTION") && turn < maxTurns) {
            turn++;
            String questionType = currentResponse.get("questionType").asText().toUpperCase();
            LOGGER.info("Turn {}: Got {} QUESTION", turn, questionType);

            if (questionType.equals("USER")) {
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, create text variable userName with value John Doe");
            } else if (questionType.equals("SYSTEM")) {
                String systemDataNeeded = currentResponse.get("systemDataNeeded").asText();
                LOGGER.info("SYSTEM question for: {}", systemDataNeeded);
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, create userName");
            }
        }

        if (!getStatusIgnoreCase(currentResponse).equals("SUMMARY")) {
            LOGGER.error("Failed to reach SUMMARY after {} turns. Final response: {}", turn, currentResponse.toPrettyString());
        }
        assertStatusIgnoreCase("SUMMARY", currentResponse,
                "Expected SUMMARY but got " + getStatusIgnoreCase(currentResponse) + " after " + turn + " turns");

        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "infoItems");
        JsonNode infoItems = getFieldIgnoreCase(generatedStep, "infoItems");
        assertTrue(infoItems.isArray(), "infoItems is not an array");
        assertFalse(infoItems.isEmpty(), "infoItems array is empty. Generated step: " + generatedStep.toPrettyString());

        JsonNode firstItem = infoItems.get(0);
        assertNotNull(firstItem, "First infoItem is null");
        String operationType = firstItem.get("operationType").asText().toUpperCase();
        assertTrue(operationType.equals("CREATE") || operationType.equals("ADD"),
                "Expected CREATE or ADD, got: " + operationType);
        assertHasFieldIgnoreCase(firstItem, "fieldName");

        LOGGER.info("✓ Test 01 PASSED - Simple variable creation");
    }


    /**
     * Test 02: Update existing variable.
     * Query updates an existing variable's value.
     * Expected: Analysis Phase validates query → SUMMARY → Confirm → Generation with UPDATE operation.
     */
    @Test
    void test_02_UpdateExistingVariable() throws Exception {

        LOGGER.info("TEST 02: Update Existing Variable");

        String query = "Set userName to 'Jane Smith'";
        List<AIContextVariable> contextVars = new ArrayList<>();
        contextVars.add(new AIContextVariable("userName", "Text", null));

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        LOGGER.info("Initial analysis response: {}", analysisResponse.toPrettyString());

        // Handle potential questions before SUMMARY
        JsonNode currentResponse = analysisResponse;
        int maxTurns = 5;
        int turn = 0;
        while (getStatusIgnoreCase(currentResponse).equals("QUESTION") && turn < maxTurns) {
            turn++;
            String questionType = currentResponse.get("questionType").asText().toUpperCase();
            LOGGER.info("Turn {}: Got {} QUESTION", turn, questionType);

            if (questionType.equals("USER")) {
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, update userName to Jane Smith");
            } else if (questionType.equals("SYSTEM")) {
                String systemDataNeeded = currentResponse.get("systemDataNeeded").asText();
                LOGGER.info("SYSTEM question for: {}", systemDataNeeded);
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, update userName");
            }
        }

        if (!getStatusIgnoreCase(currentResponse).equals("SUMMARY")) {
            LOGGER.error("Failed to reach SUMMARY after {} turns. Final response: {}", turn, currentResponse.toPrettyString());
        }
        assertStatusIgnoreCase("SUMMARY", currentResponse,
                "Expected SUMMARY but got " + getStatusIgnoreCase(currentResponse) + " after " + turn + " turns");

        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        String stepJSON = getGenerationResponse(confirmedResponse, query, contextVars);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "infoItems");
        JsonNode infoItems = getFieldIgnoreCase(generatedStep, "infoItems");
        assertTrue(infoItems.isArray(), "infoItems is not an array");
        assertFalse(infoItems.isEmpty(), "infoItems array is empty. Generated step: " + generatedStep.toPrettyString());

        JsonNode firstItem = infoItems.get(0);
        assertNotNull(firstItem, "First infoItem is null");
        assertEquals("UPDATE", firstItem.get("operationType").asText().toUpperCase());

        LOGGER.info("✓ Test 02 PASSED - Update existing variable");
    }


    /**
     * Test 03: Delete variable.
     * Query deletes an existing variable.
     * Expected: Analysis Phase validates query → SUMMARY → Confirm → Generation with DELETE operation.
     */
    @Test
    void test_03_DeleteVariable() throws Exception {

        LOGGER.info("TEST 03: Delete Variable");

        String query = "Delete userName variable";
        List<AIContextVariable> contextVars = new ArrayList<>();
        contextVars.add(new AIContextVariable("userName", "Text", null));

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        LOGGER.info("Initial analysis response: {}", analysisResponse.toPrettyString());

        // Handle potential questions before SUMMARY
        JsonNode currentResponse = analysisResponse;
        int maxTurns = 5;
        int turn = 0;
        while (getStatusIgnoreCase(currentResponse).equals("QUESTION") && turn < maxTurns) {
            turn++;
            String questionType = currentResponse.get("questionType").asText().toUpperCase();
            LOGGER.info("Turn {}: Got {} QUESTION", turn, questionType);

            if (questionType.equals("USER")) {
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, delete userName");
            } else if (questionType.equals("SYSTEM")) {
                String systemDataNeeded = currentResponse.get("systemDataNeeded").asText();
                LOGGER.info("SYSTEM question for: {}", systemDataNeeded);
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, delete userName");
            }
        }

        if (!getStatusIgnoreCase(currentResponse).equals("SUMMARY")) {
            LOGGER.error("Failed to reach SUMMARY after {} turns. Final response: {}", turn, currentResponse.toPrettyString());
        }
        assertStatusIgnoreCase("SUMMARY", currentResponse,
                "Expected SUMMARY but got " + getStatusIgnoreCase(currentResponse) + " after " + turn + " turns");

        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        String stepJSON = getGenerationResponse(confirmedResponse, query, contextVars);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "infoItems");
        JsonNode infoItems = getFieldIgnoreCase(generatedStep, "infoItems");
        assertTrue(infoItems.isArray(), "infoItems is not an array");
        assertFalse(infoItems.isEmpty(), "infoItems array is empty. Generated step: " + generatedStep.toPrettyString());

        JsonNode firstItem = infoItems.get(0);
        assertNotNull(firstItem, "First infoItem is null");
        assertEquals("DELETE", firstItem.get("operationType").asText().toUpperCase());

        LOGGER.info("✓ Test 03 PASSED - Delete variable");
    }


    /**
     * Test 04: Create MultiField variable.
     * Query creates a MultiField with multiple subfields.
     * Expected: Analysis Phase validates query → SUMMARY → Confirm → Generation with MultiField structure.
     */
    @Test
    void test_04_CreateMultiField() throws Exception {

        LOGGER.info("TEST 04: Create MultiField Variable");

        String query = "Create address with street '123 Main St', city 'Boston', and zipCode '02101'";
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
            String questionType = currentResponse.get("questionType").asText().toUpperCase();
            LOGGER.info("Turn {}: Got {} QUESTION", turn, questionType);

            if (questionType.equals("USER")) {
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, create address MultiField with street, city, and zipCode");
            } else if (questionType.equals("SYSTEM")) {
                String systemDataNeeded = currentResponse.get("systemDataNeeded").asText();
                LOGGER.info("SYSTEM question for: {}", systemDataNeeded);
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, create address MultiField");
            }
        }

        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "infoItems");
        JsonNode infoItems = getFieldIgnoreCase(generatedStep, "infoItems");
        assertTrue(infoItems.isArray(), "infoItems is not an array");
        assertFalse(infoItems.isEmpty(), "infoItems array is empty. Generated step: " + generatedStep.toPrettyString());

        JsonNode firstItem = infoItems.get(0);
        assertNotNull(firstItem, "First infoItem is null");
        String operationType = firstItem.get("operationType").asText().toUpperCase();
        assertTrue(operationType.equals("CREATE") || operationType.equals("ADD"),
                "Expected CREATE or ADD, got: " + operationType);

        // LLM may infer specific field type like "Address" or use generic "MultiField"
        String fieldType = firstItem.get("fieldType").asText();
        assertTrue(fieldType.equals("MultiField") || fieldType.equals("Address"),
                "Expected MultiField or Address, got: " + fieldType);

        LOGGER.info("✓ Test 04 PASSED - Create MultiField");
    }


    /**
     * Test 05: Create List variable.
     * Query creates a List variable.
     * Expected: Analysis Phase validates query → SUMMARY → Confirm → Generation with List fieldType.
     */
    @Test
    void test_05_CreateList() throws Exception {

        LOGGER.info("TEST 05: Create List Variable");

        String query = "Create empty list called products";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        LOGGER.info("Initial analysis response: {}", analysisResponse.toPrettyString());

        // Handle potential questions before SUMMARY
        JsonNode currentResponse = analysisResponse;
        int maxTurns = 5;
        int turn = 0;
        while (getStatusIgnoreCase(currentResponse).equals("QUESTION") && turn < maxTurns) {
            turn++;
            String questionType = currentResponse.get("questionType").asText().toUpperCase();
            LOGGER.info("Turn {}: Got {} QUESTION", turn, questionType);

            if (questionType.equals("USER")) {
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, create empty list called products");
            } else if (questionType.equals("SYSTEM")) {
                String systemDataNeeded = currentResponse.get("systemDataNeeded").asText();
                LOGGER.info("SYSTEM question for: {}", systemDataNeeded);
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, create empty list");
            }
        }

        if (!getStatusIgnoreCase(currentResponse).equals("SUMMARY")) {
            LOGGER.error("Failed to reach SUMMARY after {} turns. Final response: {}", turn, currentResponse.toPrettyString());
        }
        assertStatusIgnoreCase("SUMMARY", currentResponse,
                "Expected SUMMARY but got " + getStatusIgnoreCase(currentResponse) + " after " + turn + " turns");

        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "infoItems");
        JsonNode infoItems = getFieldIgnoreCase(generatedStep, "infoItems");
        assertTrue(infoItems.isArray(), "infoItems is not an array");
        assertTrue(infoItems.size() > 0, "infoItems array is empty. Generated step: " + generatedStep.toPrettyString());

        JsonNode firstItem = infoItems.get(0);
        assertNotNull(firstItem, "First infoItem is null");
        // fieldType should be "List" — infoType is a separate concept (FIELD, ENTITY, etc.) and is NOT "List"
        assertEquals("List", firstItem.get("fieldType").asText(),
                "Expected fieldType to be 'List'. Item: " + firstItem.toPrettyString());

        LOGGER.info("✓ Test 05 PASSED - Create List");
    }


    /**
     * Test 06: Create Number variable with calculation.
     * Query creates a numeric variable with a calculated value.
     * Expected: Analysis Phase validates query → SUMMARY → Confirm → Generation with Number type and calculation.
     */
    @Test
    void test_06_CreateNumberWithCalculation() throws Exception {

        LOGGER.info("TEST 06: Create Number with Calculation");

        String query = "Create totalPrice as sum of price1 and price2";
        List<AIContextVariable> contextVars = new ArrayList<>();
        contextVars.add(new AIContextVariable("price1", "Number", null));
        contextVars.add(new AIContextVariable("price2", "Number", null));

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        LOGGER.info("Initial analysis response: {}", analysisResponse.toPrettyString());

        // Handle potential questions before SUMMARY
        JsonNode currentResponse = analysisResponse;
        int maxTurns = 3;
        int turn = 0;
        while (getStatusIgnoreCase(currentResponse).equals("QUESTION") && turn < maxTurns) {
            turn++;
            String questionType = currentResponse.get("questionType").asText().toUpperCase();
            LOGGER.info("Turn {}: Got {} QUESTION", turn, questionType);

            if (questionType.equals("USER")) {
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, create totalPrice as price1 + price2");
            } else if (questionType.equals("SYSTEM")) {
                String systemDataNeeded = currentResponse.get("systemDataNeeded").asText();
                LOGGER.info("SYSTEM question for: {}", systemDataNeeded);
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, create totalPrice");
            }
        }

        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        // Context variables must be passed to generation: the CONFIRMED query references price1 and price2
        // as source variables. Without them in context the generation prompt's CONTEXT_VARIABLE validation
        // cannot find them and silently degrades fieldValueType to CONSTANT, producing wrong output.
        String stepJSON = getGenerationResponse(confirmedResponse, query, contextVars);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "infoItems");
        JsonNode infoItems = getFieldIgnoreCase(generatedStep, "infoItems");
        assertTrue(infoItems.isArray(), "infoItems is not an array");
        assertTrue(infoItems.size() > 0, "infoItems array is empty. Generated step: " + generatedStep.toPrettyString());

        JsonNode firstItem = infoItems.get(0);
        assertNotNull(firstItem, "First infoItem is null");
        String operationType = firstItem.get("operationType").asText().toUpperCase();
        assertTrue(operationType.equals("CREATE") || operationType.equals("ADD"),
                "Expected CREATE or ADD, got: " + operationType);

        LOGGER.info("✓ Test 06 PASSED - Create Number with calculation");
    }


    /**
     * Test 07: Create Date variable.
     * Query creates a Date variable with a specific date value.
     * Expected: Analysis Phase validates query → SUMMARY → Confirm → Generation with Date type.
     */
    @Test
    void test_07_CreateDateVariable() throws Exception {

        LOGGER.info("TEST 07: Create Date Variable");

        String query = "Create startDate with value 15-03-2024";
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
            String questionType = currentResponse.get("questionType").asText().toUpperCase();
            LOGGER.info("Turn {}: Got {} QUESTION", turn, questionType);

            if (questionType.equals("USER")) {
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, create startDate with value 15-03-2024");
            } else if (questionType.equals("SYSTEM")) {
                String systemDataNeeded = currentResponse.get("systemDataNeeded").asText();
                LOGGER.info("SYSTEM question for: {}", systemDataNeeded);
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, create startDate");
            }
        }

        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "infoItems");
        JsonNode infoItems = getFieldIgnoreCase(generatedStep, "infoItems");
        assertTrue(infoItems.isArray(), "infoItems is not an array");
        assertTrue(infoItems.size() > 0, "infoItems array is empty. Generated step: " + generatedStep.toPrettyString());

        JsonNode firstItem = infoItems.get(0);
        assertNotNull(firstItem, "First infoItem is null");
        String operationType = firstItem.get("operationType").asText().toUpperCase();
        assertTrue(operationType.equals("CREATE") || operationType.equals("ADD"),
                "Expected CREATE or ADD, got: " + operationType);
        String fieldType = firstItem.get("fieldType").asText();
        assertTrue(fieldType.equals("Date") || fieldType.equals("DateTime"),
                "Expected Date or DateTime, got: " + fieldType);

        LOGGER.info("✓ Test 07 PASSED - Create Date variable");
    }


    /**
     * Test 08: Create PickOne variable.
     * Query creates a PickOne variable with options.
     * Expected: Analysis Phase validates query → SUMMARY → Confirm → Generation with PickOne type and options.
     */
    @Test
    void test_08_CreatePickOneVariable() throws Exception {

        LOGGER.info("TEST 08: Create PickOne Variable");

        String query = "Create status as PickOne with options Active, Inactive, Pending";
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
            String questionType = currentResponse.get("questionType").asText().toUpperCase();
            LOGGER.info("Turn {}: Got {} QUESTION", turn, questionType);

            if (questionType.equals("USER")) {
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, create status PickOne with options Active, Inactive, Pending");
            } else if (questionType.equals("SYSTEM")) {
                String systemDataNeeded = currentResponse.get("systemDataNeeded").asText();
                LOGGER.info("SYSTEM question for: {}", systemDataNeeded);
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, create status PickOne");
            }
        }

        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "infoItems");
        JsonNode infoItems = getFieldIgnoreCase(generatedStep, "infoItems");
        assertTrue(infoItems.isArray(), "infoItems is not an array");
        assertTrue(infoItems.size() > 0, "infoItems array is empty. Generated step: " + generatedStep.toPrettyString());

        JsonNode firstItem = infoItems.get(0);
        assertNotNull(firstItem, "First infoItem is null");
        String operationType = firstItem.get("operationType").asText().toUpperCase();
        assertTrue(operationType.equals("CREATE") || operationType.equals("ADD"),
                "Expected CREATE or ADD, got: " + operationType);
        assertEquals("PickOne", firstItem.get("fieldType").asText());

        LOGGER.info("✓ Test 08 PASSED - Create PickOne variable");
    }


    /**
     * Test 09: Update MultiField subfield.
     * Query updates a subfield within a MultiField variable.
     * Expected: Analysis Phase validates query → SUMMARY → Confirm → Generation with UPDATE operation on subfield.
     */
    @Test
    void test_09_UpdateMultiFieldSubfield() throws Exception {

        LOGGER.info("TEST 09: Update MultiField Subfield");

        String query = "Update address city to 'New York'";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // Provide full MultiField definition with subfields so the LLM can see the city subfield
        List<AIContextVariable> addressSubfields = List.of(
                new AIContextVariable("street", "Text"),
                new AIContextVariable("city", "Text"),
                new AIContextVariable("state", "Text")
        );
        contextVars.add(new AIContextVariable("address", "MultiField", addressSubfields));

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        LOGGER.info("Initial analysis response: {}", analysisResponse.toPrettyString());

        // Handle potential questions before SUMMARY
        JsonNode currentResponse = analysisResponse;
        int maxTurns = 3;
        int turn = 0;
        while (getStatusIgnoreCase(currentResponse).equals("QUESTION") && turn < maxTurns) {
            turn++;
            String questionType = currentResponse.get("questionType").asText().toUpperCase();
            LOGGER.info("Turn {}: Got {} QUESTION", turn, questionType);

            if (questionType.equals("USER")) {
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, update address.city to New York");
            } else if (questionType.equals("SYSTEM")) {
                String systemDataNeeded = currentResponse.get("systemDataNeeded").asText();
                LOGGER.info("SYSTEM question for: {}", systemDataNeeded);
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, update city subfield");
            }
        }

        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        String stepJSON = getGenerationResponse(confirmedResponse, query, contextVars);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "infoItems");
        JsonNode infoItems = getFieldIgnoreCase(generatedStep, "infoItems");
        assertTrue(infoItems.isArray(), "infoItems is not an array");
        assertTrue(infoItems.size() > 0, "infoItems array is empty. Generated step: " + generatedStep.toPrettyString());

        JsonNode firstItem = infoItems.get(0);
        assertNotNull(firstItem, "First infoItem is null");
        assertEquals("UPDATE", firstItem.get("operationType").asText().toUpperCase());

        LOGGER.info("✓ Test 09 PASSED - Update MultiField subfield");
    }


    /**
     * Test 10: Add item to List.
     * Query adds an item to an existing List variable.
     * Expected: Analysis Phase validates query → SUMMARY → Confirm → Generation with ADD operation.
     */
    @Test
    void test_10_AddItemToList() throws Exception {

        LOGGER.info("TEST 10: Add Item to List");

        String query = "Add 'Laptop' to products list";
        List<AIContextVariable> contextVars = new ArrayList<>();
        contextVars.add(new AIContextVariable("products", "List", null));

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        LOGGER.info("Initial analysis response: {}", analysisResponse.toPrettyString());

        // Handle potential questions before SUMMARY
        JsonNode currentResponse = analysisResponse;
        int maxTurns = 3;
        int turn = 0;
        while (getStatusIgnoreCase(currentResponse).equals("QUESTION") && turn < maxTurns) {
            turn++;
            String questionType = currentResponse.get("questionType").asText().toUpperCase();
            LOGGER.info("Turn {}: Got {} QUESTION", turn, questionType);

            if (questionType.equals("USER")) {
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, add Laptop to products list");
            } else if (questionType.equals("SYSTEM")) {
                String systemDataNeeded = currentResponse.get("systemDataNeeded").asText();
                LOGGER.info("SYSTEM question for: {}", systemDataNeeded);
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, add item to list");
            }
        }

        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        String stepJSON = getGenerationResponse(confirmedResponse, query, contextVars);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "infoItems");
        JsonNode infoItems = getFieldIgnoreCase(generatedStep, "infoItems");
        assertTrue(infoItems.isArray(), "infoItems is not an array");
        assertTrue(infoItems.size() > 0, "infoItems array is empty. Generated step: " + generatedStep.toPrettyString());

        JsonNode firstItem = infoItems.get(0);
        assertNotNull(firstItem, "First infoItem is null");
        assertEquals("UPDATE", firstItem.get("operationType").asText().toUpperCase());

        LOGGER.info("✓ Test 10 PASSED - Add item to List");
    }


    /**
     * Test 11: Missing information - USER question.
     * Query is incomplete, needs clarification about variable type.
     * Expected: Analysis Phase asks USER question → User answers → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_11_MissingInfo_UserQuestion() throws Exception {

        LOGGER.info("TEST 11: Missing Information - USER Question");

        String query = "Create variable called data";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // PHASE 1: Analysis - May ask what type of data
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        LOGGER.info("Initial analysis response: {}", analysisResponse.toPrettyString());

        // Handle potential questions
        JsonNode currentResponse = analysisResponse;
        int maxTurns = 3;
        int turn = 0;
        while (getStatusIgnoreCase(currentResponse).equals("QUESTION") && turn < maxTurns) {
            turn++;
            String questionType = currentResponse.get("questionType").asText().toUpperCase();
            LOGGER.info("Turn {}: Got {} question", turn, questionType);

            if (questionType.equals("USER")) {
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "it should be a text variable with value 'sample data'");
            } else if (questionType.equals("SYSTEM")) {
                String systemDataNeeded = currentResponse.get("systemDataNeeded").asText();
                LOGGER.info("SYSTEM question for: {}", systemDataNeeded);
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "text variable");
            }
        }

        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "infoItems");
        JsonNode infoItems = getFieldIgnoreCase(generatedStep, "infoItems");
        assertTrue(infoItems.isArray(), "infoItems is not an array");
        assertTrue(infoItems.size() > 0, "infoItems array is empty. Generated step: " + generatedStep.toPrettyString());

        LOGGER.info("✓ Test 11 PASSED - USER question handled");
    }


    /**
     * Test 12: User rejection and correction.
     * User rejects initial summary and provides corrections.
     * Expected: Analysis Phase generates SUMMARY → User rejects → Asks for correction → New SUMMARY → Confirm → Generation.
     */
    @Test
    void test_12_UserRejectionAndCorrection() throws Exception {

        LOGGER.info("TEST 12: User Rejection and Correction");

        String query = "Create counter with value 0";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // PHASE 1: Analysis - Get initial summary
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        LOGGER.info("Initial analysis response: {}", analysisResponse.toPrettyString());

        // Handle potential questions before initial SUMMARY
        JsonNode currentResponse = analysisResponse;
        int maxTurns = 3;
        int turn = 0;
        while (getStatusIgnoreCase(currentResponse).equals("QUESTION") && turn < maxTurns) {
            turn++;
            LOGGER.info("Turn {}: Got QUESTION before initial SUMMARY", turn);
            currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, create counter with value 0");
        }

        assertStatusIgnoreCase("SUMMARY", currentResponse);

        // User rejects and provides correction
        JsonNode rejectionResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "no, make it value 10 instead");
        LOGGER.info("After rejection: {}", rejectionResponse.toPrettyString());

        // Handle potential questions after rejection
        currentResponse = rejectionResponse;
        turn = 0;
        while (getStatusIgnoreCase(currentResponse).equals("QUESTION") && turn < maxTurns) {
            turn++;
            LOGGER.info("Turn {}: Got QUESTION after rejection", turn);
            currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, counter with value 10");
        }

        // Should get new SUMMARY
        assertStatusIgnoreCase("SUMMARY", currentResponse);

        // User confirms
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        // PHASE 2: Generation
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "infoItems");

        LOGGER.info("✓ Test 12 PASSED - User rejection and correction handled");
    }


    /**
     * Test 13: Create entity with SYSTEM question.
     * Query creates an entity, needs entity definition.
     * Expected: Analysis Phase asks SYSTEM question for ENTITY_FULL_DEFINITION → Gets definition → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_13_CreateEntity_SystemQuestion() throws Exception {

        LOGGER.info("TEST 13: Create Entity with SYSTEM Question");

        String query = "Create Customer entity with name 'John Doe'";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // PHASE 1: Analysis - May ask SYSTEM question for entity definition
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        LOGGER.info("Analysis Response: {}", analysisResponse.toPrettyString());

        JsonNode currentResponse = analysisResponse;
        int maxTurns = 5;
        int turn = 0;

        // Handle potential questions (SYSTEM or USER)
        while (getStatusIgnoreCase(currentResponse).equals("QUESTION") && turn < maxTurns) {
            turn++;
            String questionType = currentResponse.get("questionType").asText().toUpperCase();
            LOGGER.info("Turn {}: Got {} question", turn, questionType);

            if (questionType.equals("SYSTEM")) {
                String systemDataNeeded = currentResponse.get("systemDataNeeded").asText();
                LOGGER.info("SYSTEM data needed: {}", systemDataNeeded);

                if (systemDataNeeded.equals("ENTITY_FULL_DEFINITION") || systemDataNeeded.equals("ENTITY_METADATA")) {
                    // Provide mock entity definition
                    String entityDefinition = "{\"Customer\":{\"fields\":[{\"name\":\"name\",\"type\":\"Text\"}]}}";
                    currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, entityDefinition);
                } else {
                    LOGGER.warn("Unexpected SYSTEM question: {}, answering with yes", systemDataNeeded);
                    currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, create Customer entity");
                }
            } else if (questionType.equals("USER")) {
                String question = currentResponse.has("question") ? currentResponse.get("question").asText() : "";
                LOGGER.info("USER question: {}", question);
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, create Customer entity with name John Doe");
            }

            LOGGER.info("Turn {} response status: {}", turn, getStatusIgnoreCase(currentResponse));
        }

        // Should eventually get SUMMARY
        if (!getStatusIgnoreCase(currentResponse).equals("SUMMARY")) {
            LOGGER.error("Failed to reach SUMMARY after {} turns. Final response: {}", turn, currentResponse.toPrettyString());
        }
        assertStatusIgnoreCase("SUMMARY", currentResponse,
                "Expected SUMMARY but got " + getStatusIgnoreCase(currentResponse) + " after " + turn + " turns");

        // User confirms
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        // PHASE 2: Generation
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "infoItems");

        LOGGER.info("✓ Test 13 PASSED - Entity creation with SYSTEM question handled");
    }


    /**
     * Test 14: Create Switch (boolean) variable.
     * Query creates a Switch variable with true/false value.
     * Expected: Analysis Phase validates query → SUMMARY → Confirm → Generation with Switch type.
     */
    @Test
    void test_14_CreateSwitchVariable() throws Exception {

        LOGGER.info("TEST 14: Create Switch Variable");

        String query = "Create isActive as Switch with value true";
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
            String questionType = currentResponse.get("questionType").asText().toUpperCase();
            LOGGER.info("Turn {}: Got {} QUESTION", turn, questionType);

            if (questionType.equals("USER")) {
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, create isActive Switch with value true");
            } else if (questionType.equals("SYSTEM")) {
                String systemDataNeeded = currentResponse.get("systemDataNeeded").asText();
                LOGGER.info("SYSTEM question for: {}", systemDataNeeded);
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, create Switch");
            }
        }

        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "infoItems");
        JsonNode infoItems = getFieldIgnoreCase(generatedStep, "infoItems");
        JsonNode firstItem = infoItems.get(0);
        String operationType = firstItem.get("operationType").asText().toUpperCase();
        assertTrue(operationType.equals("CREATE") || operationType.equals("ADD"),
                "Expected CREATE or ADD, got: " + operationType);
        assertEquals("Switch", firstItem.get("fieldType").asText());

        LOGGER.info("✓ Test 14 PASSED - Create Switch variable");
    }


    /**
     * Test 15: Create PickList variable.
     * Query creates a PickList variable with multiple options.
     * Expected: Analysis Phase validates query → SUMMARY → Confirm → Generation with PickList type.
     */
    @Test
    void test_15_CreatePickListVariable() throws Exception {

        LOGGER.info("TEST 15: Create PickList Variable");

        String query = "Create tags as PickList with options Important, Urgent, Review";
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
            String questionType = currentResponse.get("questionType").asText().toUpperCase();
            LOGGER.info("Turn {}: Got {} QUESTION", turn, questionType);

            if (questionType.equals("USER")) {
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, create tags PickList with options Important, Urgent, Review");
            } else if (questionType.equals("SYSTEM")) {
                String systemDataNeeded = currentResponse.get("systemDataNeeded").asText();
                LOGGER.info("SYSTEM question for: {}", systemDataNeeded);
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, create PickList");
            }
        }

        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "infoItems");
        JsonNode infoItems = getFieldIgnoreCase(generatedStep, "infoItems");
        JsonNode firstItem = infoItems.get(0);
        String operationType = firstItem.get("operationType").asText().toUpperCase();
        assertTrue(operationType.equals("CREATE") || operationType.equals("ADD"),
                "Expected CREATE or ADD, got: " + operationType);
        String fieldType = firstItem.get("fieldType").asText();
        assertTrue(fieldType.equals("PickList") || fieldType.equals("Checkboxes"),
                "Expected PickList or Checkboxes, got: " + fieldType);

        LOGGER.info("✓ Test 15 PASSED - Create PickList variable");
    }


    /**
     * Test 16: Create Currency variable.
     * Query creates a Currency variable with a value.
     * Expected: Analysis Phase validates query → SUMMARY → Confirm → Generation with Currency type.
     */
    @Test
    void test_16_CreateCurrencyVariable() throws Exception {

        LOGGER.info("TEST 16: Create Currency Variable");

        String query = "Create budget as Currency with value 5000.50";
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
            String questionType = currentResponse.get("questionType").asText().toUpperCase();
            LOGGER.info("Turn {}: Got {} QUESTION", turn, questionType);

            if (questionType.equals("USER")) {
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, create budget Currency with value 5000.50");
            } else if (questionType.equals("SYSTEM")) {
                String systemDataNeeded = currentResponse.get("systemDataNeeded").asText();
                LOGGER.info("SYSTEM question for: {}", systemDataNeeded);
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, create Currency");
            }
        }

        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "infoItems");
        JsonNode infoItems = getFieldIgnoreCase(generatedStep, "infoItems");
        JsonNode firstItem = infoItems.get(0);
        String operationType = firstItem.get("operationType").asText().toUpperCase();
        assertTrue(operationType.equals("CREATE") || operationType.equals("ADD"),
                "Expected CREATE or ADD, got: " + operationType);
        assertEquals("Currency", firstItem.get("fieldType").asText());

        LOGGER.info("✓ Test 16 PASSED - Create Currency variable");
    }


    /**
     * Test 17: Create Percentage variable.
     * Query creates a Percentage variable with a value.
     * Expected: Analysis Phase validates query → SUMMARY → Confirm → Generation with Percentage type.
     */
    @Test
    void test_17_CreatePercentageVariable() throws Exception {

        LOGGER.info("TEST 17: Create Percentage Variable");

        String query = "Create completionRate as Percentage with value 75.5";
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
            String questionType = currentResponse.get("questionType").asText().toUpperCase();
            LOGGER.info("Turn {}: Got {} QUESTION", turn, questionType);

            if (questionType.equals("USER")) {
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, create completionRate Percentage with value 75.5");
            } else if (questionType.equals("SYSTEM")) {
                String systemDataNeeded = currentResponse.get("systemDataNeeded").asText();
                LOGGER.info("SYSTEM question for: {}", systemDataNeeded);
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, create Percentage");
            }
        }

        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "infoItems");
        JsonNode infoItems = getFieldIgnoreCase(generatedStep, "infoItems");
        JsonNode firstItem = infoItems.get(0);
        String operationType = firstItem.get("operationType").asText().toUpperCase();
        assertTrue(operationType.equals("CREATE") || operationType.equals("ADD"),
                "Expected CREATE or ADD, got: " + operationType);
        assertEquals("Percentage", firstItem.get("fieldType").asText());

        LOGGER.info("✓ Test 17 PASSED - Create Percentage variable");
    }


    /**
     * Test 18: Create Rating variable.
     * Query creates a Rating variable with a value (1-5).
     * Expected: Analysis Phase validates query → SUMMARY → Confirm → Generation with Rating type.
     */
    @Test
    void test_18_CreateRatingVariable() throws Exception {

        LOGGER.info("TEST 18: Create Rating Variable");

        String query = "Create customerRating as Rating with value 4";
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
            String questionType = currentResponse.get("questionType").asText().toUpperCase();
            LOGGER.info("Turn {}: Got {} QUESTION", turn, questionType);

            if (questionType.equals("USER")) {
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, create customerRating Rating with value 4");
            } else if (questionType.equals("SYSTEM")) {
                String systemDataNeeded = currentResponse.get("systemDataNeeded").asText();
                LOGGER.info("SYSTEM question for: {}", systemDataNeeded);
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, create Rating");
            }
        }

        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "infoItems");
        JsonNode infoItems = getFieldIgnoreCase(generatedStep, "infoItems");
        assertTrue(infoItems.isArray(), "infoItems is not an array");
        assertFalse(infoItems.isEmpty(), "infoItems array is empty. Generated step: " + generatedStep.toPrettyString());

        JsonNode firstItem = infoItems.get(0);
        assertNotNull(firstItem, "First infoItem is null");
        String operationType = firstItem.get("operationType").asText().toUpperCase();
        assertTrue(operationType.equals("CREATE") || operationType.equals("ADD"),
                "Expected CREATE or ADD, got: " + operationType);
        assertEquals("Rating", firstItem.get("fieldType").asText());

        LOGGER.info("✓ Test 18 PASSED - Create Rating variable");
    }


    /**
     * Test 19: Create multiple variables in one query.
     * Query creates multiple variables at once.
     * Expected: Analysis Phase validates query → SUMMARY → Confirm → Generation with multiple infoItems.
     */
    @Test
    void test_19_CreateMultipleVariables() throws Exception {

        LOGGER.info("TEST 19: Create Multiple Variables");

        String query = "Create firstName with value 'John', lastName with value 'Doe', and age with value 30";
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
            String questionType = currentResponse.get("questionType").asText().toUpperCase();
            LOGGER.info("Turn {}: Got {} QUESTION", turn, questionType);

            if (questionType.equals("USER")) {
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, create firstName, lastName, and age");
            } else if (questionType.equals("SYSTEM")) {
                String systemDataNeeded = currentResponse.get("systemDataNeeded").asText();
                LOGGER.info("SYSTEM question for: {}", systemDataNeeded);
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, create all three variables");
            }
        }

        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "infoItems");
        JsonNode infoItems = getFieldIgnoreCase(generatedStep, "infoItems");
        assertTrue(infoItems.size() >= 3, "Expected at least 3 infoItems, got: " + infoItems.size());

        LOGGER.info("✓ Test 19 PASSED - Create multiple variables");
    }


    /**
     * Test 20: Complex scenario with all features.
     * Query combines multiple operations, calculations, and complex data types.
     * Expected: Complete bidirectional flow with all features working together.
     */
    @Test
    void test_20_ComplexScenario_AllFeatures() throws Exception {

        LOGGER.info("TEST 20: Complex Scenario with All Features");

        String query = "Create order MultiField with orderId '12345', totalAmount as sum of price1 and price2, and status as PickOne with options Pending, Completed, Cancelled";
        List<AIContextVariable> contextVars = new ArrayList<>();
        contextVars.add(new AIContextVariable("price1", "Number", null));
        contextVars.add(new AIContextVariable("price2", "Number", null));

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        LOGGER.info("Initial analysis response: {}", analysisResponse.toPrettyString());

        // Handle potential questions before SUMMARY
        JsonNode currentResponse = analysisResponse;
        int maxTurns = 3;
        int turn = 0;
        while (getStatusIgnoreCase(currentResponse).equals("QUESTION") && turn < maxTurns) {
            turn++;
            String questionType = currentResponse.get("questionType").asText().toUpperCase();
            LOGGER.info("Turn {}: Got {} QUESTION", turn, questionType);

            if (questionType.equals("USER")) {
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, create order MultiField with orderId, totalAmount calculation, and status PickOne");
            } else if (questionType.equals("SYSTEM")) {
                String systemDataNeeded = currentResponse.get("systemDataNeeded").asText();
                LOGGER.info("SYSTEM question for: {}", systemDataNeeded);
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, create order MultiField");
            }
        }

        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        String stepJSON = getGenerationResponse(confirmedResponse, query, contextVars);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "infoItems");
        JsonNode infoItems = getFieldIgnoreCase(generatedStep, "infoItems");
        assertTrue(infoItems.isArray(), "infoItems is not an array");
        assertFalse(infoItems.isEmpty(), "infoItems array is empty. Generated step: " + generatedStep.toPrettyString());

        JsonNode firstItem = infoItems.get(0);
        assertNotNull(firstItem, "First infoItem is null");
        String operationType = firstItem.get("operationType").asText().toUpperCase();
        assertTrue(operationType.equals("CREATE") || operationType.equals("ADD"),
                "Expected CREATE or ADD, got: " + operationType);

        // The generation prompt's valid complex field types do not include "Order".
        // Per the prompt rules, a grouped set of subfields without the "entity"/"record" keyword
        // maps to "MultiField". No freeform entity names are valid as fieldType values.
        String fieldType = firstItem.get("fieldType").asText();
        assertEquals("MultiField", fieldType,
                "Expected MultiField for a non-entity grouped structure, got: " + fieldType);

        LOGGER.info("✓ Test 20 PASSED - Complex scenario with all features");
    }

    // ==================== HELPER METHODS ====================

    /**
     * Execute Phase 1 (Analysis) - Get initial analysis response.
     */
    private JsonNode getAnalysisResponse(List<AIContextVariable> contextVars, String query) throws Exception {

        String systemPrompt = ManageInfoAnalysisPrompt.get(contextVars);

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

        String systemPrompt = ManageInfoAnalysisPrompt.get(contextVars);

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
     * Uses an empty context variable list.
     */
    private String getGenerationResponse(JsonNode confirmedResponse, String query) throws Exception {

        return getGenerationResponse(confirmedResponse, query, new ArrayList<>());
    }

    /**
     * Execute Phase 2 (Generation) - Generate step JSON from CONFIRMED response with context variables.
     *
     * <p>The generation query is taken from {@code mainStep.query} inside the CONFIRMED JSON — this is
     * the single source of truth for Phase 2 per the analysis prompt specification. The original natural
     * language {@code query} parameter is only used as a fallback when the CONFIRMED response does not
     * carry a {@code mainStep.query} field (which should not happen in practice).
     *
     * <p>ManageInfoPrompt.get() does not consume an "analysisSummary" key — it reads hasEntityReference,
     * entityMetadataSummary, and KristaTimeZone from options. No other keys are passed here.
     */
    private String getGenerationResponse(JsonNode confirmedResponse, String query,
                                         List<AIContextVariable> contextVars) throws Exception {

        JsonNode mainStep = getFieldIgnoreCase(confirmedResponse, "mainStep");
        String generationQuery = query;
        if (mainStep != null && !mainStep.isMissingNode()) {
            JsonNode mainStepQuery = getFieldIgnoreCase(mainStep, "query");
            if (mainStepQuery != null && !mainStepQuery.isMissingNode() && !mainStepQuery.asText().isBlank()) {
                generationQuery = mainStepQuery.asText();
            }
        }

        String systemPrompt = ManageInfoPrompt.get(contextVars, null, generationQuery);

        String llmResponse = USE_OPENAI
                ? openAiService.getAnswerFromOpenAi(generationQuery, systemPrompt)
                : claudeService.getAnswerFromClaude(generationQuery, systemPrompt);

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

    /**
     * Returns the value of the "status" field in uppercase, making comparisons
     * robust to LLM responses that vary capitalisation (e.g. "summary" vs "SUMMARY").
     *
     * @param node the JSON response node
     * @return uppercase status string, or empty string if field is absent
     */
    private String getStatusIgnoreCase(JsonNode node) {

        return node.has("status") ? node.get("status").asText().toUpperCase() : "";
    }

    /**
     * Asserts that the status field equals the expected value, case-insensitively.
     *
     * @param expected the expected status in uppercase
     * @param node     the JSON response node
     */
    private void assertStatusIgnoreCase(String expected, JsonNode node) {

        assertEquals(expected.toUpperCase(), getStatusIgnoreCase(node),
                "Expected status '" + expected + "' but got '" + node.path("status").asText() + "'");
    }

    /**
     * Asserts that the status field equals the expected value, case-insensitively,
     * with a custom failure message.
     *
     * @param expected the expected status in uppercase
     * @param node     the JSON response node
     * @param message  failure message prefix
     */
    private void assertStatusIgnoreCase(String expected, JsonNode node, String message) {

        assertEquals(expected.toUpperCase(), getStatusIgnoreCase(node), message);
    }

    /**
     * Returns true if the node contains a field matching the given name,
     * regardless of the key's capitalisation.
     *
     * @param node      the JSON node to inspect
     * @param fieldName the field name to look for (case-insensitive)
     * @return true if a matching field exists
     */
    private boolean hasFieldIgnoreCase(JsonNode node, String fieldName) {

        Iterator<String> fieldNames = node.fieldNames();
        while (fieldNames.hasNext()) {
            if (fieldNames.next().equalsIgnoreCase(fieldName)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Asserts that the node contains a field matching the given name,
     * regardless of the key's capitalisation.
     *
     * @param node      the JSON node to inspect
     * @param fieldName the field name to look for (case-insensitive)
     */
    private void assertHasFieldIgnoreCase(JsonNode node, String fieldName) {

        assertTrue(hasFieldIgnoreCase(node, fieldName),
                "Expected field '" + fieldName + "' (case-insensitive) not found in: " + node.toPrettyString());
    }

    /**
     * Returns the value of the first field matching the given name, regardless of
     * the key's capitalisation. Returns {@code MissingNode} if no match is found,
     * consistent with Jackson's own {@link JsonNode#get(String)} contract.
     *
     * @param node      the JSON node to inspect
     * @param fieldName the field name to retrieve (case-insensitive)
     * @return the matching child node, or MissingNode if absent
     */
    private JsonNode getFieldIgnoreCase(JsonNode node, String fieldName) {

        Iterator<Map.Entry<String, JsonNode>> fields = node.fields();
        while (fields.hasNext()) {
            Map.Entry<String, JsonNode> entry = fields.next();
            if (entry.getKey().equalsIgnoreCase(fieldName)) {
                return entry.getValue();
            }
        }
        return objectMapper.missingNode();
    }
}
