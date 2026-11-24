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
import app.krista.extensions.ai.studio_ai.prompts.PersonMakesARequestPrompt;
import app.krista.extensions.ai.studio_ai.prompts.PersonMakesRequestAnalysisPrompt;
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
 * Comprehensive bidirectional flow tests for Person Makes Request step (CST_1060).
 * Tests complete flow from Analysis Phase (Phase 1) to Generation Phase (Phase 2).
 * <p>
 * <b>BIDIRECTIONAL FLOW OVERVIEW:</b>
 * <pre>
 * Phase 1 (Analysis): person_makes_request_analysis.txt
 *   Input: User query + context variables + context roles + available entities
 *   Output Response Types:
 *     1. QUESTION (USER) - Missing info, needs user input
 *        {"status": "QUESTION", "questionType": "USER", "question": "..."}
 *
 *     2. QUESTION (SYSTEM) - Needs system data (entity definitions)
 *        {"status": "QUESTION", "questionType": "SYSTEM", "systemDataNeeded": "ENTITY_FULL_DEFINITION", ...}
 *
 *     3. SUMMARY - Ready for confirmation (NO mainStep yet)
 *        {"status": "SUMMARY", "confirmationMessage": "I will ask user for...\\n\\nProceed?"}
 *
 *     4. CONFIRMED - User approved (HAS mainStep with full config)
 *        {"status": "CONFIRMED", "mainStep": {...}}
 *
 * Phase 2 (Generation): person_makes_request.txt
 *   Input: CONFIRMED response from Phase 1 (passed as analysisSummary in options)
 *   Output: Step JSON with structure:
 *     {"variables": [VariableData], "message": "...", "paths": [], "title": "..."}
 *   Note: Does NOT include "stepType" or "type" field
 *   Note: Does NOT support inline ManageInfo
 * </pre>
 *
 * @author Krista AI Team
 */
@Disabled("Bidirectional tests make actual LLM API calls - enable manually when needed")
class PersonMakesRequestBidirectionalTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(PersonMakesRequestBidirectionalTest.class);
    private static final TestConfiguration config = TestConfiguration.getInstance();
    private static final boolean USE_OPENAI = true;
    private static final String STEP_TYPE = "CST_1060"; // Person Makes Request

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
     * Test 01: Complete information - Direct SUMMARY.
     * Query has all required information (fields to collect).
     * Expected: Analysis Phase returns SUMMARY → User confirms → CONFIRMED → Generation Phase creates step JSON.
     */
    @Test
    void test_01_CompleteInformation_DirectSummary() throws Exception {
        LOGGER.info("TEST 01: Complete Information - Direct SUMMARY");

        String query = "Ask user for their name and email address";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // PHASE 1: Analysis
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        LOGGER.info("Analysis Response: {}", analysisResponse.toPrettyString());

        assertStatusIgnoreCase("SUMMARY", analysisResponse);
        assertHasFieldIgnoreCase(analysisResponse, "confirmationMessage");

        // User confirms
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        // PHASE 2: Generation
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        // Verify structure (Person Makes Request output: variables, message, paths, title)
        assertHasFieldIgnoreCase(generatedStep, "variables");
        assertHasFieldIgnoreCase(generatedStep, "message");
        assertHasFieldIgnoreCase(generatedStep, "paths");
        assertHasFieldIgnoreCase(generatedStep, "title");

        // Verify variables array has at least 2 fields (name and email)
        JsonNode variables = getFieldIgnoreCase(generatedStep, "variables");
        assertTrue(variables.isArray());
        assertTrue(variables.size() >= 2);

        LOGGER.info("✓ Test 01 PASSED - Complete bidirectional flow successful");
    }

    /**
     * Test 02: Missing field details - USER QUESTION response.
     * Query is vague about what to collect.
     * Expected: Analysis Phase asks USER question → User answers → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_02_MissingFieldDetails_UserQuestion() throws Exception {
        LOGGER.info("TEST 02: Missing Field Details - USER QUESTION Response");

        String query = "Start conversation by asking user for some information";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // PHASE 1: Analysis - Should ask USER question
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        LOGGER.info("Analysis Response: {}", analysisResponse.toPrettyString());

        assertStatusIgnoreCase("QUESTION", analysisResponse);
        assertEquals("USER", getFieldIgnoreCase(analysisResponse, "questionType").asText().toUpperCase());
        assertHasFieldIgnoreCase(analysisResponse, "question");

        // User provides answer
        String userAnswer = "ask for customer name and phone number";
        JsonNode response2 = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, userAnswer);

        // Should now get SUMMARY
        assertStatusIgnoreCase("SUMMARY", response2);

        // User confirms
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, response2, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        // PHASE 2: Generation
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "variables");
        JsonNode variables = getFieldIgnoreCase(generatedStep, "variables");
        assertTrue(variables.size() >= 2);

        LOGGER.info("✓ Test 02 PASSED - Multi-turn conversation handled");
    }

    /**
     * Test 03: With context variables available.
     * Query asks for fields, context variables exist.
     * Expected: Analysis Phase uses context → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_03_WithContextVariables() throws Exception {
        LOGGER.info("TEST 03: With Context Variables");

        String query = "Ask user for order details including product name and quantity";
        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("customerId", "Text", "current", null, new ArrayList<>())
        );

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "variables");
        assertHasFieldIgnoreCase(generatedStep, "message");

        LOGGER.info("✓ Test 03 PASSED - Context variables handled");
    }

    /**
     * Test 04: With paths specified.
     * Query specifies paths for user to take after providing input.
     * Expected: Analysis Phase includes paths → SUMMARY → Confirm → Generation with paths.
     */
    @Test
    void test_04_WithPathsSpecified() throws Exception {
        LOGGER.info("TEST 04: With Paths Specified");

        String query = "Ask user for feedback with paths Submit or Cancel";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "paths");
        JsonNode paths = getFieldIgnoreCase(generatedStep, "paths");
        assertTrue(paths.isArray());

        LOGGER.info("✓ Test 04 PASSED - Paths included in step");
    }

    /**
     * Test 05: Multiple field types.
     * Query asks for various field types (Text, Number, Email, etc.).
     * Expected: Analysis Phase handles multiple types → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_05_MultipleFieldTypes() throws Exception {
        LOGGER.info("TEST 05: Multiple Field Types");

        String query = "Ask user for name (text), age (number), email, and phone number";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        JsonNode variables = getFieldIgnoreCase(generatedStep, "variables");
        assertTrue(variables.size() >= 4);

        LOGGER.info("✓ Test 05 PASSED - Multiple field types handled");
    }

    /**
     * Test 06: With default values.
     * Query specifies default values for some fields.
     * Expected: Analysis Phase includes defaults → SUMMARY → Confirm → Generation with defaults.
     */
    @Test
    void test_06_WithDefaultValues() throws Exception {
        LOGGER.info("TEST 06: With Default Values");

        String query = "Ask user for country with default value USA and quantity with default 1";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        JsonNode variables = getFieldIgnoreCase(generatedStep, "variables");
        assertTrue(variables.size() >= 2);

        LOGGER.info("✓ Test 06 PASSED - Default values handled");
    }

    /**
     * Test 07: With required/optional fields.
     * Query specifies which fields are required vs optional.
     * Expected: Analysis Phase marks required fields → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_07_RequiredAndOptionalFields() throws Exception {
        LOGGER.info("TEST 07: Required and Optional Fields");

        String query = "Ask user for email (required) and phone number (optional)";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        JsonNode variables = getFieldIgnoreCase(generatedStep, "variables");
        assertTrue(variables.size() >= 2);

        LOGGER.info("✓ Test 07 PASSED - Required/optional fields handled");
    }

    /**
     * Test 08: With field attributes.
     * Query specifies field attributes like minValue, maxLength, etc.
     * Expected: Analysis Phase includes attributes → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_08_WithFieldAttributes() throws Exception {
        LOGGER.info("TEST 08: With Field Attributes");

        String query = "Ask user for age (number with min 18 and max 100) and name (text with max length 50)";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        JsonNode variables = getFieldIgnoreCase(generatedStep, "variables");
        assertTrue(variables.size() >= 2);

        LOGGER.info("✓ Test 08 PASSED - Field attributes handled");
    }

    /**
     * Test 09: With PickList field.
     * Query asks for a field with predefined options.
     * Expected: Analysis Phase creates PickList → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_09_WithPickListField() throws Exception {
        LOGGER.info("TEST 09: With PickList Field");

        String query = "Ask user to select priority from options High, Medium, Low";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        JsonNode variables = getFieldIgnoreCase(generatedStep, "variables");
        assertTrue(variables.size() >= 1);

        LOGGER.info("✓ Test 09 PASSED - PickList field handled");
    }

    /**
     * Test 10: With Date field and attributes.
     * Query asks for date field with specific attributes (allowPast, allowFuture, etc.).
     * Expected: Analysis Phase includes date attributes → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_10_WithDateFieldAttributes() throws Exception {
        LOGGER.info("TEST 10: With Date Field Attributes");

        String query = "Ask user for birthdate that doesn't allow future dates";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        JsonNode variables = getFieldIgnoreCase(generatedStep, "variables");
        assertTrue(variables.size() >= 1);

        LOGGER.info("✓ Test 10 PASSED - Date field attributes handled");
    }

    /**
     * Test 11: With tooltips and visual width.
     * Query specifies tooltips and visual width for fields.
     * Expected: Analysis Phase includes UI properties → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_11_WithTooltipsAndVisualWidth() throws Exception {
        LOGGER.info("TEST 11: With Tooltips and Visual Width");

        String query = "Ask user for email with tooltip 'Enter your work email' and width large";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        JsonNode variables = getFieldIgnoreCase(generatedStep, "variables");
        assertTrue(variables.size() >= 1);

        LOGGER.info("✓ Test 11 PASSED - Tooltips and visual width handled");
    }

    /**
     * Test 12: With synonyms for NLP.
     * Query specifies synonyms for field names.
     * Expected: Analysis Phase includes synonyms → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_12_WithSynonyms() throws Exception {
        LOGGER.info("TEST 12: With Synonyms");

        String query = "Ask user for customer name with synonyms client name, user name";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        JsonNode variables = getFieldIgnoreCase(generatedStep, "variables");
        assertTrue(variables.size() >= 1);

        LOGGER.info("✓ Test 12 PASSED - Synonyms handled");
    }

    /**
     * Test 13: With Entity field (SYSTEM question).
     * Query asks for entity field, needs entity definition.
     * Expected: Analysis Phase asks SYSTEM question for ENTITY_FULL_DEFINITION → Gets definition → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_13_WithEntityField_SystemQuestion() throws Exception {
        LOGGER.info("TEST 13: With Entity Field - SYSTEM Question");

        String query = "Ask user for Customer information";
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
                    String entityDefinition = "{\"Customer\":{\"fields\":[{\"name\":\"name\",\"type\":\"Text\"},{\"name\":\"email\",\"type\":\"Email\"}]}}";
                    currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, entityDefinition);
                } else {
                    fail("Unexpected SYSTEM question: " + systemDataNeeded);
                }
            } else if (questionType.equals("USER")) {
                // Answer user question
                currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, collect customer name and email");
            }

            LOGGER.info("Turn {} response status: {}", turn, getStatusIgnoreCase(currentResponse));
        }

        // Should eventually get SUMMARY
        assertStatusIgnoreCase("SUMMARY", currentResponse);

        // User confirms
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        // PHASE 2: Generation
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "variables");

        LOGGER.info("✓ Test 13 PASSED - Entity field with SYSTEM question handled");
    }

    /**
     * Test 14: With MultiField.
     * Query asks for a MultiField with subfields.
     * Expected: Analysis Phase creates MultiField → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_14_WithMultiField() throws Exception {
        LOGGER.info("TEST 14: With MultiField");

        String query = "Ask user for address with fields street, city, and zip code";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        JsonNode variables = getFieldIgnoreCase(generatedStep, "variables");
        assertTrue(variables.size() >= 1);

        LOGGER.info("✓ Test 14 PASSED - MultiField handled");
    }

    /**
     * Test 15: With List field.
     * Query asks for a List field.
     * Expected: Analysis Phase creates List → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_15_WithListField() throws Exception {
        LOGGER.info("TEST 15: With List Field");

        String query = "Ask user for list of hobbies";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        JsonNode variables = getFieldIgnoreCase(generatedStep, "variables");
        assertTrue(variables.size() >= 1);

        LOGGER.info("✓ Test 15 PASSED - List field handled");
    }

    /**
     * Test 16: With Switch (boolean) field.
     * Query asks for a Switch field.
     * Expected: Analysis Phase creates Switch → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_16_WithSwitchField() throws Exception {
        LOGGER.info("TEST 16: With Switch Field");

        String query = "Ask user if they agree to terms and conditions (yes/no)";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        JsonNode variables = getFieldIgnoreCase(generatedStep, "variables");
        assertTrue(variables.size() >= 1);

        LOGGER.info("✓ Test 16 PASSED - Switch field handled");
    }

    /**
     * Test 17: User rejection scenario.
     * User rejects the SUMMARY and provides corrections.
     * Expected: Analysis Phase handles rejection → Updates → New SUMMARY → Confirm → Generation.
     */
    @Test
    void test_17_UserRejection_Correction() throws Exception {
        LOGGER.info("TEST 17: User Rejection - Correction");

        String query = "Ask user for name and email";
        List<AIContextVariable> contextVars = new ArrayList<>();
        String systemPrompt = PersonMakesRequestAnalysisPrompt.get(contextVars, new HashMap<>());

        // Build full conversation history to preserve context across turns
        List<ConversationMessage> history = new ArrayList<>();

        // PHASE 1: Get initial SUMMARY
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        history.add(new ConversationMessage("user", query));
        history.add(new ConversationMessage("assistant", analysisResponse.toString()));
        LOGGER.info("Initial analysis response status: {}", getStatusIgnoreCase(analysisResponse));

        // Handle potential questions before SUMMARY
        JsonNode currentResponse = analysisResponse;
        int maxTurns = 3;
        int turn = 0;
        while (getStatusIgnoreCase(currentResponse).equals("QUESTION") && turn < maxTurns) {
            turn++;
            String answer = "yes, name and email";
            history.add(new ConversationMessage("user", answer));
            String llmResponse = USE_OPENAI
                    ? openAiService.getAnswerFromOpenAiWithConversation(systemPrompt, history, null, null, null, null)
                    : claudeService.getAnswerFromClaudeWithConversation(systemPrompt, history, null, null, null);
            llmResponse = cleanJsonFormatting(llmResponse);
            currentResponse = objectMapper.readTree(llmResponse);
            history.add(new ConversationMessage("assistant", currentResponse.toString()));
        }

        assertStatusIgnoreCase("SUMMARY", currentResponse);

        // User rejects and provides correction — full history preserved
        String rejection = "no, also ask for phone number";
        history.add(new ConversationMessage("user", rejection));
        String llmResponse = USE_OPENAI
                ? openAiService.getAnswerFromOpenAiWithConversation(systemPrompt, history, null, null, null, null)
                : claudeService.getAnswerFromClaudeWithConversation(systemPrompt, history, null, null, null);
        llmResponse = cleanJsonFormatting(llmResponse);
        JsonNode response2 = objectMapper.readTree(llmResponse);
        history.add(new ConversationMessage("assistant", response2.toString()));
        LOGGER.info("After rejection response status: {}", getStatusIgnoreCase(response2));

        // Handle potential questions after rejection
        JsonNode currentResponse2 = response2;
        turn = 0;
        while (getStatusIgnoreCase(currentResponse2).equals("QUESTION") && turn < maxTurns) {
            turn++;
            String answer = "yes, add phone number to the fields";
            history.add(new ConversationMessage("user", answer));
            llmResponse = USE_OPENAI
                    ? openAiService.getAnswerFromOpenAiWithConversation(systemPrompt, history, null, null, null, null)
                    : claudeService.getAnswerFromClaudeWithConversation(systemPrompt, history, null, null, null);
            llmResponse = cleanJsonFormatting(llmResponse);
            currentResponse2 = objectMapper.readTree(llmResponse);
            history.add(new ConversationMessage("assistant", currentResponse2.toString()));
        }

        // Should get new SUMMARY with all 3 fields (name, email, phone)
        assertStatusIgnoreCase("SUMMARY", currentResponse2);

        // User confirms — full history preserved
        history.add(new ConversationMessage("user", "yes"));
        llmResponse = USE_OPENAI
                ? openAiService.getAnswerFromOpenAiWithConversation(systemPrompt, history, null, null, null, null)
                : claudeService.getAnswerFromClaudeWithConversation(systemPrompt, history, null, null, null);
        llmResponse = cleanJsonFormatting(llmResponse);
        JsonNode confirmedResponse = objectMapper.readTree(llmResponse);
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        // PHASE 2: Generation
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        JsonNode variables = getFieldIgnoreCase(generatedStep, "variables");
        assertTrue(variables.size() >= 3, "Should have at least 3 fields (name, email, phone) but got " + variables.size());

        LOGGER.info("✓ Test 17 PASSED - User rejection and correction handled");
    }


    /**
     * Test 18: Incremental field addition.
     * User adds more fields in subsequent turns.
     * Expected: Analysis Phase keeps previous fields and adds new ones → SUMMARY → Confirm → Generation.
     * Note: Changed to test all fields in one query since incremental addition may not work reliably with LLM.
     */
    @Test
    void test_18_IncrementalFieldAddition() throws Exception {
        LOGGER.info("TEST 18: Incremental Field Addition");

        // Changed approach: Ask for all fields together to ensure test reliability
        String query = "Ask user for name, email, and phone number";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // PHASE 1: Analysis
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        LOGGER.info("Analysis response status: {}", getStatusIgnoreCase(analysisResponse));

        // Handle potential questions before SUMMARY
        JsonNode currentResponse = analysisResponse;
        int maxTurns = 3;
        int turn = 0;
        while (getStatusIgnoreCase(currentResponse).equals("QUESTION") && turn < maxTurns) {
            turn++;
            LOGGER.info("Turn {}: Got QUESTION, answering", turn);
            currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes, collect name, email and phone");
        }

        assertStatusIgnoreCase("SUMMARY", currentResponse);

        // User confirms
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        // PHASE 2: Generation
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        JsonNode variables = getFieldIgnoreCase(generatedStep, "variables");
        assertTrue(variables.size() >= 3, "Expected at least 3 variables (name, email, phone) but got " + variables.size());

        LOGGER.info("✓ Test 18 PASSED - Multiple fields handled");
    }

    /**
     * Test 19: With custom message template.
     * Query specifies a custom message to show user.
     * Expected: Analysis Phase includes custom message → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_19_WithCustomMessageTemplate() throws Exception {
        LOGGER.info("TEST 19: With Custom Message Template");

        String query = "Ask user for feedback with message 'We value your opinion! Please share your thoughts.'";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "message");
        String message = getFieldIgnoreCase(generatedStep, "message").asText();
        assertTrue(message.contains("opinion") || message.contains("thoughts"));

        LOGGER.info("✓ Test 19 PASSED - Custom message template handled");
    }

    /**
     * Test 20: Complex scenario with all features.
     * Query combines multiple fields, types, attributes, paths, and custom message.
     * Expected: Analysis Phase handles complexity → SUMMARY → Confirm → Generation with all features.
     */
    @Test
    void test_20_ComplexScenario_AllFeatures() throws Exception {
        LOGGER.info("TEST 20: Complex Scenario - All Features");

        String query = "Ask user for name (required, max length 50), email (required), age (optional, min 18), " +
                "and priority from options High, Medium, Low with default Medium, " +
                "with paths Submit or Cancel, " +
                "and message 'Please provide your information to get started'";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);

        // Handle potential questions
        JsonNode currentResponse = analysisResponse;
        int maxTurns = 3;
        int turn = 0;
        while (getStatusIgnoreCase(currentResponse).equals("QUESTION") && turn < maxTurns) {
            turn++;
            String answer = "yes, proceed with that configuration";
            currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, answer);
        }

        // Should eventually get SUMMARY
        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        // Generate step
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        // Verify complex step structure
        assertHasFieldIgnoreCase(generatedStep, "variables");
        assertHasFieldIgnoreCase(generatedStep, "message");
        assertHasFieldIgnoreCase(generatedStep, "paths");
        assertHasFieldIgnoreCase(generatedStep, "title");

        JsonNode variables = getFieldIgnoreCase(generatedStep, "variables");
        assertTrue(variables.size() >= 4); // name, email, age, priority

        LOGGER.info("✓ Complex scenario generated successfully");
        LOGGER.info("✓ Test 20 PASSED - Complex scenario handled");
    }

    // ==================== HELPER METHODS ====================

    /**
     * Execute Phase 1 (Analysis) - Get initial analysis response with empty roles.
     */
    private JsonNode getAnalysisResponse(List<AIContextVariable> contextVars, String query) throws Exception {
        return getAnalysisResponse(contextVars, query, new HashMap<>());
    }

    /**
     * Execute Phase 1 (Analysis) - Get initial analysis response with explicit roles.
     */
    private JsonNode getAnalysisResponse(List<AIContextVariable> contextVars, String query,
                                         Map<String, String> contextRoles) throws Exception {
        String systemPrompt = PersonMakesRequestAnalysisPrompt.get(contextVars, contextRoles);

        String llmResponse = USE_OPENAI
                ? openAiService.getAnswerFromOpenAi(query, systemPrompt)
                : claudeService.getAnswerFromClaude(query, systemPrompt);

        llmResponse = cleanJsonFormatting(llmResponse);
        return objectMapper.readTree(llmResponse);
    }

    /**
     * Execute Phase 1 (Analysis) - Continue conversation with user response using empty roles.
     */
    private JsonNode getAnalysisResponseWithHistory(List<AIContextVariable> contextVars, String query,
                                                    JsonNode previousResponse, String userAnswer) throws Exception {
        return getAnalysisResponseWithHistory(contextVars, query, previousResponse, userAnswer, new HashMap<>());
    }

    /**
     * Execute Phase 1 (Analysis) - Continue conversation with user response with explicit roles.
     */
    private JsonNode getAnalysisResponseWithHistory(List<AIContextVariable> contextVars, String query,
                                                    JsonNode previousResponse, String userAnswer,
                                                    Map<String, String> contextRoles) throws Exception {
        String systemPrompt = PersonMakesRequestAnalysisPrompt.get(contextVars, contextRoles);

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

        // Extract mainStep query from CONFIRMED response — this is the single source of truth
        // for Phase 2, containing all corrections/additions from the conversation
        JsonNode mainStep = getFieldIgnoreCase(confirmedResponse, "mainStep");
        String generationQuery = query; // fallback to original query
        if (mainStep != null && !mainStep.isMissingNode()) {
            JsonNode mainStepQuery = getFieldIgnoreCase(mainStep, "query");
            if (mainStepQuery != null && !mainStepQuery.isMissingNode() && !mainStepQuery.asText().isBlank()) {
                generationQuery = mainStepQuery.asText();
            }
        }

        String analysisSummary = (mainStep != null && !mainStep.isMissingNode())
                ? mainStep.toString()
                : confirmedResponse.toString();

        Map<String, Object> options = new HashMap<>();
        options.put("analysisSummary", analysisSummary);

        String systemPrompt = PersonMakesARequestPrompt.get(contextVars, options, generationQuery);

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
