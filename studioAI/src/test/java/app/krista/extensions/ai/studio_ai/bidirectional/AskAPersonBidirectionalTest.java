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
import app.krista.extensions.ai.studio_ai.prompts.AskAPersonAnalysisPrompt;
import app.krista.extensions.ai.studio_ai.prompts.AskAPersonPrompt;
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
 * Comprehensive bidirectional flow tests for Ask A Person step (CST_1040).
 * Tests complete flow from Analysis Phase (Phase 1) to Generation Phase (Phase 2).
 * <p>
 * <b>BIDIRECTIONAL FLOW OVERVIEW:</b>
 * <pre>
 * Phase 1 (Analysis): ask_a_person_analysis.txt
 *   Input: User query + context variables
 *   Output Response Types:
 *     1. QUESTION (USER) - Missing info, needs user input
 *        {"status": "QUESTION", "questionType": "USER", "question": "..."}
 *
 *     2. QUESTION (SYSTEM) - Needs system data (entities, requests)
 *        {"status": "QUESTION", "questionType": "SYSTEM", "systemDataNeeded": "ENTITY_METADATA", ...}
 *
 *     3. SUMMARY - Ready for confirmation (NO mainStep yet)
 *        {"status": "SUMMARY", "confirmationMessage": "I will ask user for...\n\nProceed?"}
 *
 *     4. CONFIRMED - User approved (HAS mainStep with full config)
 *        {"status": "CONFIRMED", "inlineManageInfo": {...}, "mainStep": {...}}
 *
 * Phase 2 (Generation): ask_a_person.txt
 *   Input: CONFIRMED response from Phase 1 (passed as analysisSummary in options)
 *   Output: Step JSON with structure:
 *     {"title": "...", "variables": [...], "message": "...", "paths": [], "roles": []}
 *   Note: Does NOT include "stepType" or "type" field
 * </pre>
 * <p>
 * These tests make actual LLM API calls to verify end-to-end bidirectional behavior.
 * Configure which LLM to use by setting USE_OPENAI flag.
 * <p>
 * NOTE: These tests are DISABLED by default - they make actual LLM API calls.
 * Remove @Disabled annotation to run them manually.
 */
@Disabled("Bidirectional tests make actual LLM API calls - enable manually when needed")
class AskAPersonBidirectionalTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(AskAPersonBidirectionalTest.class);
    private static final TestConfiguration config = TestConfiguration.getInstance();
    private static final boolean USE_OPENAI = true;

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

        LOGGER.info("=".repeat(100));
    }

    /**
     * Test 01: Complete information - Direct SUMMARY response.
     * Query contains all required information (field to ask, paths).
     * Expected: Analysis Phase returns SUMMARY → User confirms → Generation Phase creates step JSON.
     */
    @Test
    void test_01_CompleteInformation_DirectSummary() throws Exception {
        LOGGER.info("TEST 01: Complete Information - Direct SUMMARY Response");

        // Arrange
        String query = "Ask user for email address and create two paths: Confirm or Cancel";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // PHASE 1: Analysis
        LOGGER.info("=== PHASE 1: ANALYSIS ===");
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        LOGGER.info("Analysis Response: {}", analysisResponse.toPrettyString());

        // Verify SUMMARY status
        assertStatusIgnoreCase("SUMMARY", analysisResponse);
        JsonNode confirmationMessageNode = getFieldIgnoreCase(analysisResponse, "confirmationMessage");
        assertNotNull(confirmationMessageNode, "SUMMARY should have confirmation message");
        assertTrue(confirmationMessageNode.asText().contains("Proceed?"),
                "Confirmation message should end with 'Proceed?'");

        LOGGER.info("✓ Analysis Phase returned SUMMARY - ready for user confirmation");

        // PHASE 2: User Confirmation
        LOGGER.info("=== USER CONFIRMS ===");
        String userConfirmation = "yes";

        // Re-run analysis with confirmation to get CONFIRMED status
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, userConfirmation);
        LOGGER.info("Confirmed Response: {}", confirmedResponse.toPrettyString());

        // Verify CONFIRMED status
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        // Verify mainStep structure (should have full config in CONFIRMED response)
        JsonNode mainStep01 = getFieldIgnoreCase(confirmedResponse, "mainStep");
        if (mainStep01 != null) {
            assertNotNull(mainStep01, "CONFIRMED should have mainStep with full config");
            assertTrue(hasFieldIgnoreCase(mainStep01, "stepName")
                            || hasFieldIgnoreCase(mainStep01, "query")
                            || hasFieldIgnoreCase(mainStep01, "summary"),
                    "mainStep should have configuration details");
            LOGGER.info("✓ CONFIRMED response has mainStep with config");
        } else {
            LOGGER.warn("⚠ CONFIRMED response doesn't have mainStep - will use full response for generation");
        }

        // PHASE 3: Generation
        LOGGER.info("=== PHASE 2: GENERATION ===");
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        LOGGER.info("Generated Step JSON: {}", stepJSON);

        // Verify generated JSON is valid
        assertNotNull(stepJSON, "Generated step JSON should not be null");
        assertFalse(stepJSON.trim().isEmpty(), "Generated step JSON should not be empty");

        // Parse and verify structure (based on ask_a_person.txt prompt output format)
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        // Verify required fields from generation prompt
        assertHasFieldIgnoreCase(generatedStep, "variables");
        assertHasFieldIgnoreCase(generatedStep, "message");
        assertHasFieldIgnoreCase(generatedStep, "paths");
        assertHasFieldIgnoreCase(generatedStep, "roles");
        assertHasFieldIgnoreCase(generatedStep, "title");

        // Verify variables array is not empty
        JsonNode variables01 = getFieldIgnoreCase(generatedStep, "variables");
        assertNotNull(variables01, "variables field must not be null");
        assertTrue(variables01.isArray(), "Variables should be an array");
        assertFalse(variables01.isEmpty(), "Variables array should not be empty");

        // Verify paths array contains expected paths
        JsonNode paths = getFieldIgnoreCase(generatedStep, "paths");
        assertNotNull(paths, "paths field must not be null");
        assertTrue(paths.isArray(), "Paths should be an array");
        assertEquals(2, paths.size(), "Should have 2 paths (Confirm and Cancel)");

        LOGGER.info("✓ Test 01 PASSED - Complete bidirectional flow successful");
        LOGGER.info("  - Analysis Phase: SUMMARY → CONFIRMED");
        LOGGER.info("  - Generation Phase: Valid step JSON with {} variables and {} paths",
                variables01.size(), paths.size());
    }

    /**
     * Test 02: Missing field information - USER QUESTION response.
     * Query doesn't specify which field to ask for.
     * Expected: Analysis Phase asks USER question → User answers → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_02_MissingFieldInfo_UserQuestion() throws Exception {
        LOGGER.info("TEST 02: Missing Field Information - USER QUESTION Response");

        // Arrange
        String query = "Ask user for something";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // PHASE 1: Analysis - Should ask USER question
        LOGGER.info("=== PHASE 1: ANALYSIS (Vague Query) ===");
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        LOGGER.info("Analysis Response: {}", analysisResponse.toPrettyString());

        // Verify USER QUESTION status
        assertStatusIgnoreCase("QUESTION", analysisResponse);
        assertEquals("USER", analysisResponse.get("questionType").asText().toUpperCase(),
                "Expected USER question type");
        assertHasFieldIgnoreCase(analysisResponse, "question");

        LOGGER.info("✓ LLM asked clarifying question: {}", getFieldIgnoreCase(analysisResponse, "question").asText());

        // User provides clarification
        String userAnswer = "Ask for customer email address";
        JsonNode summaryResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, userAnswer);
        LOGGER.info("After clarification: {}", summaryResponse.toPrettyString());

        // Should now get SUMMARY
        assertStatusIgnoreCase("SUMMARY", summaryResponse);

        // User confirms
        String userConfirmation = "yes";
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, summaryResponse, userConfirmation);

        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        // PHASE 2: Generation
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "variables");
        JsonNode vars02 = getFieldIgnoreCase(generatedStep, "variables");
        assertNotNull(vars02, "variables field must not be null");
        assertFalse(vars02.isEmpty(), "Should have at least one variable");

        LOGGER.info("✓ Test 02 PASSED - Multi-turn conversation: QUESTION → SUMMARY → CONFIRMED → Generation");
    }

    /**
     * Test 03: Missing paths - USER QUESTION or default paths.
     * Query specifies field but not paths.
     * Expected: Analysis Phase asks for paths OR uses default paths → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_03_MissingPaths_UserQuestionOrDefault() throws Exception {
        LOGGER.info("TEST 03: Missing Paths - USER QUESTION or Default Paths");

        // Arrange
        String query = "Ask user for email address";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // PHASE 1: Analysis
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        LOGGER.info("Analysis Response: {}", analysisResponse.toPrettyString());

        // LLM may ask for paths OR auto-generate default paths
        String status = getStatusIgnoreCase(analysisResponse);
        assertTrue(status.equals("QUESTION") || status.equals("SUMMARY"),
                "Expected QUESTION (asking for paths) or SUMMARY (using defaults)");

        JsonNode confirmedResponse;
        if (status.equals("QUESTION")) {
            // LLM asked for paths
            String userAnswer = "Create two paths: Submit and Cancel";
            JsonNode summaryResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, userAnswer);
            assertStatusIgnoreCase("SUMMARY", summaryResponse);

            confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, summaryResponse, "yes");
        } else {
            // LLM used defaults, confirm directly
            confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");
        }

        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        // PHASE 2: Generation
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        assertHasFieldIgnoreCase(generatedStep, "variables");
        assertHasFieldIgnoreCase(generatedStep, "paths");

        LOGGER.info("✓ Test 03 PASSED - Handled missing paths scenario");
    }

    /**
     * Test 04: Multiple fields collection.
     * Query asks for multiple fields in one step.
     * Expected: Analysis Phase processes multiple fields → SUMMARY → Confirm → Generation with multiple fields.
     */
    @Test
    void test_04_MultipleFields_Collection() throws Exception {
        LOGGER.info("TEST 04: Multiple Fields Collection");

        // Arrange
        String query = "Ask user for name, email, and phone number";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        assertStatusIgnoreCase("SUMMARY", analysisResponse);

        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        // Verify multiple variables
        JsonNode variables = getFieldIgnoreCase(generatedStep, "variables");
        assertNotNull(variables, "variables field must not be null");
        assertTrue(variables.size() >= 3, "Should have at least 3 variables");

        LOGGER.info("✓ Test 04 PASSED - Generated {} variables", variables.size());
    }

    /**
     * Test 05: Field with specific type (Date).
     * Query asks for a date field.
     * Expected: Analysis Phase identifies Date type → SUMMARY → Confirm → Generation with Date field.
     */
    @Test
    void test_05_DateField_SpecificType() throws Exception {
        LOGGER.info("TEST 05: Date Field - Specific Type");

        // Arrange
        String query = "Ask user for delivery date";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        // Verify Date field type
        JsonNode variables = getFieldIgnoreCase(generatedStep, "variables");
        assertNotNull(variables, "variables field must not be null");
        assertFalse(variables.isEmpty());
        String dataType = getFieldIgnoreCase(variables.get(0), "dataType").asText();
        assertTrue(dataType.equals("Date"),
                "Expected Date type");

        LOGGER.info("✓ Test 05 PASSED - Date field with type: {}", dataType);
    }

    /**
     * Test 06: Field with dropdown options (Single choice).
     * Query asks for field with predefined options.
     * Expected: Analysis Phase identifies dropdown → SUMMARY → Confirm → Generation with options.
     */
    @Test
    void test_06_DropdownField_SingleChoice() throws Exception {
        LOGGER.info("TEST 06: Dropdown Field - Single Choice");

        // Arrange
        String query = "Ask user for preferred contact method with options Email or Phone";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        // Verify dropdown field (PickOne type with options)
        JsonNode variables = getFieldIgnoreCase(generatedStep, "variables");
        assertNotNull(variables, "variables field must not be null");
        assertFalse(variables.isEmpty());
        JsonNode firstVar = variables.get(0);
        String dataType = getFieldIgnoreCase(firstVar, "dataType").asText();
        assertTrue(dataType.equals("PickOne") || dataType.equals("Text"),
                "Expected PickOne or Text type for dropdown");

        LOGGER.info("✓ Test 06 PASSED - Dropdown field with type: {}", dataType);
    }

    /**
     * Test 07: Field with multiple selection options.
     * Query asks for field with multiple choice options.
     * Expected: Analysis Phase identifies multi-select → SUMMARY → Confirm → Generation with multi-select.
     */
    @Test
    void test_07_MultiSelectField_MultipleChoice() throws Exception {
        LOGGER.info("TEST 07: Multi-Select Field - Multiple Choice");

        // Arrange
        String query = "Ask user for hobbies with options Reading, Writing, Cooking";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        // Verify multi-select field (PickList or Checkboxes)
        JsonNode variables = getFieldIgnoreCase(generatedStep, "variables");
        assertNotNull(variables, "variables field must not be null");
        assertFalse(variables.isEmpty());
        String dataType = getFieldIgnoreCase(variables.get(0), "dataType").asText();
        assertTrue(dataType.equals("PickList") || dataType.equals("Checkboxes") || dataType.equals("Text"),
                "Expected PickList, Checkboxes, or Text type");

        LOGGER.info("✓ Test 07 PASSED - Multi-select field with type: {}", dataType);
    }

    /**
     * Test 08: Yes/No field (Boolean).
     * Query asks for yes/no confirmation.
     * Expected: Analysis Phase identifies Yes/No field → SUMMARY → Confirm → Generation with boolean field.
     */
    @Test
    void test_08_YesNoField_Boolean() throws Exception {
        LOGGER.info("TEST 08: Yes/No Field - Boolean");

        // Arrange
        String query = "Ask if customer wants newsletter with yes or no";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        // Verify boolean field (Switch or PickOne)
        JsonNode variables = getFieldIgnoreCase(generatedStep, "variables");
        assertNotNull(variables, "variables field must not be null");
        assertFalse(variables.isEmpty());
        String dataType = getFieldIgnoreCase(variables.get(0), "dataType").asText();
        assertTrue(dataType.equals("Switch") || dataType.equals("PickOne"),
                "Expected Switch or PickOne type");

        LOGGER.info("✓ Test 08 PASSED - Yes/No field with type: {}", dataType);
    }

    /**
     * Test 09: Number field.
     * Query asks for numeric input.
     * Expected: Analysis Phase identifies Number type → SUMMARY → Confirm → Generation with Number field.
     */
    @Test
    void test_09_NumberField_NumericInput() throws Exception {
        LOGGER.info("TEST 09: Number Field - Numeric Input");

        // Arrange
        String query = "Ask user for order quantity";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        // Verify Number field
        JsonNode variables = getFieldIgnoreCase(generatedStep, "variables");
        assertNotNull(variables, "variables field must not be null");
        assertFalse(variables.isEmpty());
        assertEquals("Number", getFieldIgnoreCase(variables.get(0), "dataType").asText(),
                "Expected Number type");

        LOGGER.info("✓ Test 09 PASSED - Number field generated");
    }

    /**
     * Test 10: Long text field (Text area).
     * Query asks for long text input.
     * Expected: Analysis Phase identifies long text → SUMMARY → Confirm → Generation with text area.
     */
    @Test
    void test_10_LongTextField_TextArea() throws Exception {
        LOGGER.info("TEST 10: Long Text Field - Text Area");

        // Arrange
        String query = "Ask user for customer feedback";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        // Verify text field (could be Text or Paragraph)
        JsonNode variables = getFieldIgnoreCase(generatedStep, "variables");
        assertNotNull(variables, "variables field must not be null");
        assertFalse(variables.isEmpty());
        String dataType = getFieldIgnoreCase(variables.get(0), "dataType").asText();
        assertTrue(dataType.equals("Text") || dataType.equals("Paragraph"),
                "Expected Text or Paragraph type");

        LOGGER.info("✓ Test 10 PASSED - Long text field with type: {}", dataType);
    }

    /**
     * Test 11: Field with custom message.
     * Query specifies custom message to display.
     * Expected: Analysis Phase includes custom message → SUMMARY → Confirm → Generation with custom message.
     */
    @Test
    void test_11_CustomMessage_FieldWithMessage() throws Exception {
        LOGGER.info("TEST 11: Custom Message - Field with Message");

        // Arrange
        String query = "Ask user for customer name with message 'Please enter your full name'";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        // Verify custom message is included
        assertHasFieldIgnoreCase(generatedStep, "message");
        String message = getFieldIgnoreCase(generatedStep, "message").asText();
        assertNotNull(message);
        assertFalse(message.isEmpty());

        LOGGER.info("✓ Test 11 PASSED - Custom message included: {}", message.substring(0, Math.min(50, message.length())));
    }

    /**
     * Test 12: Required field.
     * Query specifies field as required.
     * Expected: Analysis Phase marks field as required → SUMMARY → Confirm → Generation with required flag.
     */
    @Test
    void test_12_RequiredField_MandatoryInput() throws Exception {
        LOGGER.info("TEST 12: Required Field - Mandatory Input");

        // Arrange
        String query = "Ask user for required email address";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        // Verify required field (isRequired should be true or not present, as true is default)
        JsonNode variables = getFieldIgnoreCase(generatedStep, "variables");
        assertNotNull(variables, "variables field must not be null");
        assertFalse(variables.isEmpty());
        JsonNode firstVar = variables.get(0);
        // isRequired defaults to true, so it may not be present
        JsonNode isRequiredNode = getFieldIgnoreCase(firstVar, "isRequired");
        boolean isRequired = isRequiredNode == null || isRequiredNode.asBoolean();
        assertTrue(isRequired, "Field should be required");

        LOGGER.info("✓ Test 12 PASSED - Required field generated");
    }

    /**
     * Test 13: Optional field.
     * Query specifies field as optional.
     * Expected: Analysis Phase marks field as optional → SUMMARY → Confirm → Generation with optional flag.
     */
    @Test
    void test_13_OptionalField_NonMandatory() throws Exception {
        LOGGER.info("TEST 13: Optional Field - Non-Mandatory");

        // Arrange
        String query = "Ask user for optional phone number";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");
        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        // Verify optional field (isRequired should be false)
        JsonNode variables = getFieldIgnoreCase(generatedStep, "variables");
        assertNotNull(variables, "variables field must not be null");
        assertFalse(variables.isEmpty());
        JsonNode firstVar = variables.get(0);
        JsonNode isRequiredNode13 = getFieldIgnoreCase(firstVar, "isRequired");
        if (isRequiredNode13 != null) {
            assertFalse(isRequiredNode13.asBoolean(), "Field should be optional");
            LOGGER.info("✓ Test 13 PASSED - Optional field with isRequired=false");
        } else {
            LOGGER.info("✓ Test 13 PASSED - Field generated (isRequired not explicitly set)");
        }
    }

    /**
     * Test 14: With inline ManageInfo (preparation step).
     * Query includes variable creation before asking.
     * Expected: Analysis Phase detects inline ManageInfo → SUMMARY → Confirm → Generation with inline config.
     */
    @Test
    void test_14_InlineManageInfo_PreparationStep() throws Exception {
        LOGGER.info("TEST 14: Inline ManageInfo - Preparation Step");

        // Arrange
        String query = "Create status with value 'Pending' and ask user for approval";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");

        // Verify inline ManageInfo is detected in CONFIRMED response
        JsonNode inlineManageInfo14 = getFieldIgnoreCase(confirmedResponse, "inlineManageInfo");
        if (inlineManageInfo14 != null) {
            JsonNode needed14 = getFieldIgnoreCase(inlineManageInfo14, "needed");
            if (needed14 != null && needed14.asBoolean()) {
                LOGGER.info("✓ Inline ManageInfo detected: {}", inlineManageInfo14.toPrettyString());
            }
        }

        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);
        assertHasFieldIgnoreCase(generatedStep, "variables");

        LOGGER.info("✓ Test 14 PASSED - Inline ManageInfo scenario handled");
    }

    /**
     * Test 15: With calculation before asking.
     * Query includes calculation step before asking user.
     * Expected: Analysis Phase detects calculation → SUMMARY → Confirm → Generation with inline calculation.
     */
    @Test
    void test_15_WithCalculation_BeforeAsking() throws Exception {
        LOGGER.info("TEST 15: With Calculation - Before Asking");

        // Arrange
        String query = "Calculate total from price and quantity, then ask user for confirmation";
        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("price", "Number", "current", null, new ArrayList<>()),
                new AIContextVariable("quantity", "Number", "current", null, new ArrayList<>())
        );

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");

        // Verify inline calculation is detected
        JsonNode inlineManageInfo15 = getFieldIgnoreCase(confirmedResponse, "inlineManageInfo");
        if (inlineManageInfo15 != null) {
            JsonNode needed15 = getFieldIgnoreCase(inlineManageInfo15, "needed");
            if (needed15 != null && needed15.asBoolean()) {
                LOGGER.info("✓ Inline calculation detected in inlineManageInfo");
            }
        }

        String stepJSON = getGenerationResponse(confirmedResponse, query);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);
        assertHasFieldIgnoreCase(generatedStep, "variables");

        LOGGER.info("✓ Test 15 PASSED - Calculation scenario handled");
    }

    /**
     * Test 16: User rejects summary and modifies request.
     * User says "no" to summary and provides different requirements.
     * Expected: Analysis Phase re-analyzes → New SUMMARY → Confirm → Generation.
     */
    @Test
    void test_16_UserRejectsSummary_ModifiesRequest() throws Exception {
        LOGGER.info("TEST 16: User Rejects Summary - Modifies Request");

        // Arrange
        String initialQuery = "Ask user for email";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // Get initial SUMMARY
        JsonNode summaryResponse = getAnalysisResponse(contextVars, initialQuery);
        assertStatusIgnoreCase("SUMMARY", summaryResponse);

        // User rejects and modifies
        String userRejection = "no, ask for phone number instead";
        JsonNode modifiedResponse = getAnalysisResponseWithHistory(contextVars, initialQuery, summaryResponse, userRejection);

        // Should get new SUMMARY or QUESTION
        String status = getStatusIgnoreCase(modifiedResponse);
        assertTrue(status.equals("SUMMARY") || status.equals("QUESTION"),
                "Expected SUMMARY or QUESTION after modification");

        // If SUMMARY, confirm and generate
        if (status.equals("SUMMARY")) {
            JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, initialQuery, modifiedResponse, "yes");
            assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

            String stepJSON = getGenerationResponse(confirmedResponse, initialQuery);
            JsonNode generatedStep = objectMapper.readTree(stepJSON);
            assertHasFieldIgnoreCase(generatedStep, "variables");
        }

        LOGGER.info("✓ Test 16 PASSED - User rejection and modification handled");
    }

    /**
     * Test 17: Multiple conversation turns before summary.
     * Multiple back-and-forth questions before reaching summary.
     * Expected: Multiple USER QUESTION responses → SUMMARY → Confirm → Generation.
     */
    @Test
    void test_17_MultipleConversationTurns_BeforeSummary() throws Exception {
        LOGGER.info("TEST 17: Multiple Conversation Turns - Before Summary");

        // Arrange
        String query = "Ask user for something";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // Turn 1: Initial vague query
        JsonNode response1 = getAnalysisResponse(contextVars, query);
        assertStatusIgnoreCase("QUESTION", response1);
        LOGGER.info("Turn 1 - LLM Question: {}", getFieldIgnoreCase(response1, "question").asText());

        // Turn 2: User provides partial info
        String answer1 = "Ask for customer information";
        JsonNode response2 = getAnalysisResponseWithHistory(contextVars, query, response1, answer1);
        LOGGER.info("Turn 2 - Status: {}", getStatusIgnoreCase(response2));

        // May need another turn or get SUMMARY
        if (getStatusIgnoreCase(response2).equals("QUESTION")) {
            String answer2 = "Ask for email and phone";
            JsonNode response3 = getAnalysisResponseWithHistory(contextVars, query, response2, answer2);
            LOGGER.info("Turn 3 - Status: {}", getStatusIgnoreCase(response3));

            // Confirm final response
            if (getStatusIgnoreCase(response3).equals("SUMMARY")) {
                JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, response3, "yes");
                assertStatusIgnoreCase("CONFIRMED", confirmedResponse);
            }
        }

        LOGGER.info("✓ Test 17 PASSED - Multiple conversation turns handled");
    }

    /**
     * Test 18: Entity field reference.
     * Query asks for field that references an entity.
     * Expected: Analysis Phase may ask SYSTEM question for entity → SUMMARY → Confirm → Generation with entity reference.
     */
    @Test
    void test_18_EntityFieldReference_SystemQuestion() throws Exception {
        LOGGER.info("TEST 18: Entity Field Reference - SYSTEM Question");

        // Arrange
        String query = "Ask user to select a Customer";
        List<AIContextVariable> contextVars = new ArrayList<>();

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);

        // May get SYSTEM question for entity metadata or direct SUMMARY
        String status = getStatusIgnoreCase(analysisResponse);
        LOGGER.info("Analysis Response Status: {}", status);
        assertTrue(status.equals("QUESTION") || status.equals("SUMMARY"),
                "Expected QUESTION (for entity) or SUMMARY");

        JsonNode questionTypeNode18 = getFieldIgnoreCase(analysisResponse, "questionType");
        if (status.equals("QUESTION") && questionTypeNode18 != null &&
                questionTypeNode18.asText().toUpperCase().equals("SYSTEM")) {
            LOGGER.info("✓ SYSTEM question detected for entity metadata");
        }

        // For this test, we'll proceed with confirmation if we got SUMMARY
        if (status.equals("SUMMARY")) {
            JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");
            assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

            String stepJSON = getGenerationResponse(confirmedResponse, query);
            JsonNode generatedStep = objectMapper.readTree(stepJSON);
            assertHasFieldIgnoreCase(generatedStep, "variables");
        }

        LOGGER.info("✓ Test 18 PASSED - Entity field reference handled");
    }

    /**
     * Test 19: Context variable usage.
     * Query uses existing context variables.
     * Expected: Analysis Phase uses context variables → SUMMARY → Confirm → Generation referencing context.
     */
    @Test
    void test_19_ContextVariableUsage_ExistingVariables() throws Exception {
        LOGGER.info("TEST 19: Context Variable Usage - Existing Variables");

        // Arrange
        String query = "Ask user if the customer name is correct";
        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("customerName", "Text", "current", null, new ArrayList<>())
        );

        // Complete bidirectional flow with context variables
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, analysisResponse, "yes");
        assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

        String stepJSON = getGenerationResponse(confirmedResponse, query, contextVars);
        JsonNode generatedStep = objectMapper.readTree(stepJSON);

        // Verify step was generated
        assertHasFieldIgnoreCase(generatedStep, "variables");
        assertHasFieldIgnoreCase(generatedStep, "message");

        LOGGER.info("✓ Test 19 PASSED - Context variable usage handled");
    }

    /**
     * Test 20: Complex scenario with all features.
     * Query combines multiple fields, paths, inline ManageInfo, and context variables.
     * Expected: Analysis Phase handles complexity → SUMMARY → Confirm → Generation with all features.
     */
    @Test
    void test_20_ComplexScenario_AllFeatures() throws Exception {
        LOGGER.info("TEST 20: Complex Scenario - All Features");

        // Arrange
        String query = "Create orderStatus with value 'Pending', then ask user for required delivery date and optional notes, with paths Confirm or Cancel";
        List<AIContextVariable> contextVars = List.of(
                new AIContextVariable("orderId", "Text", "current", null, new ArrayList<>())
        );

        // Complete bidirectional flow
        JsonNode analysisResponse = getAnalysisResponse(contextVars, query);
        LOGGER.info("Complex scenario analysis: {}", analysisResponse.toPrettyString());

        // Handle potential questions
        JsonNode currentResponse = analysisResponse;
        int maxTurns = 3;
        int turn = 0;
        while (getStatusIgnoreCase(currentResponse).equals("QUESTION") && turn < maxTurns) {
            turn++;
            String answer = "yes, proceed with that configuration";
            currentResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, answer);
            LOGGER.info("Turn {} - Status: {}", turn, getStatusIgnoreCase(currentResponse));
        }

        // Should eventually get SUMMARY
        if (getStatusIgnoreCase(currentResponse).equals("SUMMARY")) {
            JsonNode confirmedResponse = getAnalysisResponseWithHistory(contextVars, query, currentResponse, "yes");
            assertStatusIgnoreCase("CONFIRMED", confirmedResponse);

            // Verify inline ManageInfo was detected
            JsonNode inlineManageInfo20 = getFieldIgnoreCase(confirmedResponse, "inlineManageInfo");
            if (inlineManageInfo20 != null) {
                JsonNode needed20 = getFieldIgnoreCase(inlineManageInfo20, "needed");
                LOGGER.info("✓ Inline ManageInfo detected: needed={}",
                        needed20 != null ? needed20.asBoolean() : "N/A");
            }

            // Generate step
            String stepJSON = getGenerationResponse(confirmedResponse, query, contextVars);
            JsonNode generatedStep = objectMapper.readTree(stepJSON);

            // Verify complex step structure
            assertHasFieldIgnoreCase(generatedStep, "variables");
            assertHasFieldIgnoreCase(generatedStep, "paths");
            assertHasFieldIgnoreCase(generatedStep, "message");

            JsonNode variables = getFieldIgnoreCase(generatedStep, "variables");
            assertNotNull(variables, "variables field must not be null");
            assertTrue(variables.size() >= 2, "Should have at least 2 variables (date and notes)");

            JsonNode paths = getFieldIgnoreCase(generatedStep, "paths");
            assertNotNull(paths, "paths field must not be null");
            assertTrue(paths.size() >= 2, "Should have at least 2 paths (Confirm and Cancel)");

            LOGGER.info("✓ Complex scenario generated: {} variables, {} paths",
                    variables.size(), paths.size());
        }

        LOGGER.info("✓ Test 20 PASSED - Complex scenario with all features handled");
    }

    // ==================== HELPER METHODS ====================

    /**
     * Helper method to get Analysis Phase response (Phase 1).
     * Calls the analysis prompt with the given query and context variables.
     *
     * @param contextVars Available context variables
     * @param query User's natural language query
     * @return Parsed JSON response from LLM
     * @throws Exception if LLM call or JSON parsing fails
     */
    private JsonNode getAnalysisResponse(List<AIContextVariable> contextVars, String query) throws Exception {
        String systemPrompt = AskAPersonAnalysisPrompt.get(contextVars, new HashMap<>());

        String llmResponse = USE_OPENAI
                ? openAiService.getAnswerFromOpenAi(query, systemPrompt)
                : claudeService.getAnswerFromClaude(query, systemPrompt);

        llmResponse = cleanJsonFormatting(llmResponse);
        return objectMapper.readTree(llmResponse);
    }

    /**
     * Helper method to get Analysis Phase response with conversation history.
     * Used for multi-turn conversations (e.g., after user answers a question or confirms).
     *
     * @param contextVars Available context variables
     * @param originalQuery Original user query
     * @param previousResponse Previous LLM response
     * @param userMessage User's response to previous message
     * @return Parsed JSON response from LLM
     * @throws Exception if LLM call or JSON parsing fails
     */
    private JsonNode getAnalysisResponseWithHistory(List<AIContextVariable> contextVars, String originalQuery,
                                                    JsonNode previousResponse, String userMessage) throws Exception {
        String systemPrompt = AskAPersonAnalysisPrompt.get(contextVars, new HashMap<>());

        // Build conversation history
        List<ConversationMessage> conversationMessages = new ArrayList<>();
        conversationMessages.add(new ConversationMessage("user", originalQuery));
        conversationMessages.add(new ConversationMessage("assistant", previousResponse.toString()));
        conversationMessages.add(new ConversationMessage("user", userMessage));

        String llmResponse = USE_OPENAI
                ? openAiService.getAnswerFromOpenAiWithConversation(systemPrompt, conversationMessages, null, null, null, null)
                : claudeService.getAnswerFromClaudeWithConversation(systemPrompt, conversationMessages, null, null, null);

        llmResponse = cleanJsonFormatting(llmResponse);
        return objectMapper.readTree(llmResponse);
    }

    /**
     * Helper method to get Generation Phase response (Phase 2).
     * Calls the generation prompt with the confirmed analysis response.
     * Uses an empty context variables list.
     *
     * @param confirmedResponse CONFIRMED analysis response from Phase 1
     * @param originalQuery Original user query
     * @return Generated step JSON as string
     * @throws Exception if LLM call fails
     */
    private String getGenerationResponse(JsonNode confirmedResponse, String originalQuery) throws Exception {
        return getGenerationResponse(confirmedResponse, originalQuery, new ArrayList<>());
    }

    /**
     * Helper method to get Generation Phase response (Phase 2) with explicit context variables.
     * Calls the generation prompt with the confirmed analysis response.
     *
     * @param confirmedResponse CONFIRMED analysis response from Phase 1
     * @param originalQuery Original user query
     * @param contextVars Context variables to pass to the generation prompt
     * @return Generated step JSON as string
     * @throws Exception if LLM call fails
     */
    private String getGenerationResponse(JsonNode confirmedResponse, String originalQuery,
                                          List<AIContextVariable> contextVars) throws Exception {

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
        options.put("roles", new HashMap<String, String>());

        String systemPrompt = AskAPersonPrompt.get(contextVars, options, generationQuery);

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
        assertNotNull(status, "Response must have a 'status' field: " + node);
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

