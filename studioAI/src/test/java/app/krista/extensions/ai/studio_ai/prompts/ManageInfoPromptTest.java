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
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Comprehensive test suite for manage_info.txt prompt to ensure it generates correct JSON structures.
 * Tests all field types, operations, and critical validation rules specified in the prompt.
 * These tests call the actual LLM API (OpenAI or Claude) to verify prompt behavior.
 * Configuration:
 * - Set USE_OPENAI = true to use OpenAI (requires API key in test.properties)
 * - Set USE_OPENAI = false to use Claude (requires API key in test.properties)
 * - Remove @Disabled annotation to run tests
 * IMPORTANT: Tests make actual LLM API calls which have cost. Only run when needed.
 */
@Disabled
class ManageInfoPromptTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(ManageInfoPromptTest.class);
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    // ========================================================================
    // CONFIGURATION: Choose LLM Service
    // ========================================================================
    private static final boolean USE_OPENAI = true;  // Set to false to use Claude

    private static final TestConfiguration config = TestConfiguration.getInstance();

    private OpenAiService openAiService;
    private ClaudeService claudeService;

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
     * Helper: Get LLM response and return infoItems array
     */
    private JsonNode getLLMResponse(List<AIContextVariable> contextVariables, String query) throws Exception {
        String systemPrompt = ManageInfoPrompt.get(contextVariables, null, query);
        LOGGER.info("QUERY: {}", query);

        String llmResponse = USE_OPENAI
                ? openAiService.getAnswerFromOpenAi(query, systemPrompt)
                : claudeService.getAnswerFromClaude(query, systemPrompt);

        assertNotNull(llmResponse, "LLM response should not be null");
        LOGGER.info("LLM RESPONSE: {}", llmResponse);

        JsonNode llmJson = OBJECT_MAPPER.readTree(llmResponse);
        JsonNode infoItems = llmJson.get("infoItems");
        assertNotNull(infoItems, "infoItems should not be null");
        assertTrue(infoItems.isArray() && infoItems.size() > 0, "infoItems should be a non-empty array");

        return llmJson;
    }

    /**
     * Helper: Assert field value (case-insensitive)
     */
    private void assertField(JsonNode infoItem, String fieldName, String expectedValue) {
        JsonNode field = infoItem.get(fieldName);
        assertNotNull(field, fieldName + " should not be null");
        assertEquals(expectedValue.toLowerCase(), field.asText().toLowerCase(),
                fieldName + " should be '" + expectedValue + "' (case-insensitive)");
    }

    // ========================================================================
    // CATEGORY 1: Basic Field Operations (Simple Fields)
    // ========================================================================

    /**
     * Test 1: Verify prompt correctly generates JSON for creating a simple Text field with a constant value.
     */
    @Test
    void test_1_CreateSimpleTextField() throws Exception {
        LOGGER.info("TEST 1: Create Simple Text Field");

        String query = "Create a field named 'username' of type Text with value 'john_doe'";
        JsonNode infoItem = getLLMResponse(Collections.emptyList(), query).get("infoItems").get(0);

        LOGGER.info("InfoItem: {}", infoItem.toPrettyString());

        assertField(infoItem, "infoType", "Field");
        assertField(infoItem, "operationType", "Add");
        assertField(infoItem, "fieldName", "username");
        assertField(infoItem, "fieldType", "Text");
        assertField(infoItem, "fieldValue", "john_doe");
        assertField(infoItem, "fieldValueType", "CONSTANT");

        JsonNode variableName = infoItem.get("variableName");
        assertTrue(variableName == null || variableName.isNull(), "variableName should be null for Add operation");

        LOGGER.info("✓ Test 1 PASSED");
    }

    /**
     * Test 2: Verify prompt correctly generates JSON for creating a Number field with a numeric constant value.
     */
    @Test
    void test_2_CreateNumberField() throws Exception {
        LOGGER.info("TEST 2: Create Number Field");

        String query = "Create a field named 'age' of type Number with value 25";
        JsonNode infoItem = getLLMResponse(Collections.emptyList(), query).get("infoItems").get(0);

        LOGGER.info("InfoItem: {}", infoItem.toPrettyString());

        assertField(infoItem, "infoType", "Field");
        assertField(infoItem, "operationType", "Add");
        assertField(infoItem, "fieldName", "age");
        assertField(infoItem, "fieldType", "Number");
        assertField(infoItem, "fieldValue", "25");
        assertField(infoItem, "fieldValueType", "CONSTANT");

        JsonNode variableName = infoItem.get("variableName");
        assertTrue(variableName == null || variableName.isNull(), "variableName should be null for Add operation");

        LOGGER.info("✓ Test 2 PASSED");
    }

    /**
     * Test 3: Verify prompt correctly generates JSON for creating an Email field with proper value formatting.
     */
    @Test
    void test_3_CreateEmailField() throws Exception {
        LOGGER.info("TEST 3: Create Email Field");

        String query = "Create an email field named 'contactEmail' with value 'test@example.com'";
        JsonNode infoItem = getLLMResponse(Collections.emptyList(), query).get("infoItems").get(0);

        LOGGER.info("InfoItem: {}", infoItem.toPrettyString());

        assertField(infoItem, "infoType", "Field");
        assertField(infoItem, "operationType", "Add");
        assertField(infoItem, "fieldName", "contactEmail");
        assertField(infoItem, "fieldType", "Email");
        assertField(infoItem, "fieldValueType", "CONSTANT");

        // Email values may be returned with or without quotes
        JsonNode fieldValue = infoItem.get("fieldValue");
        assertNotNull(fieldValue, "fieldValue should not be null");
        String emailValue = fieldValue.asText().replaceAll("^\"|\"$", ""); // Remove surrounding quotes if present
        assertEquals("test@example.com", emailValue.toLowerCase(), "fieldValue should be 'test@example.com' (case-insensitive)");

        LOGGER.info("✓ Test 3 PASSED");
    }

    /**
     * Test 4: Verify prompt correctly generates JSON for creating a Switch (Boolean) field.
     */
    @Test
    void test_4_CreateSwitchField() throws Exception {
        LOGGER.info("TEST 4: Create Switch Field");

        String query = "Create a switch field named 'isActive' with value true";
        JsonNode infoItem = getLLMResponse(Collections.emptyList(), query).get("infoItems").get(0);

        LOGGER.info("InfoItem: {}", infoItem.toPrettyString());

        assertField(infoItem, "infoType", "Field");
        assertField(infoItem, "operationType", "Add");
        assertField(infoItem, "fieldName", "isActive");
        assertField(infoItem, "fieldType", "Switch");
        assertField(infoItem, "fieldValueType", "CONSTANT");

        // fieldValue for boolean can be "true" or "True" or "TRUE"
        JsonNode fieldValue = infoItem.get("fieldValue");
        assertNotNull(fieldValue, "fieldValue should not be null");
        assertTrue(fieldValue.asText().equalsIgnoreCase("true"), "fieldValue should be 'true' (case-insensitive)");

        LOGGER.info("✓ Test 4 PASSED");
    }

    /**
     * Test 5: Verify prompt correctly generates JSON for creating a Date field with Unix timestamp value.
     * Critical: Timestamp must be plain integer string (no scientific notation, commas, or underscores).
     */
    @Test
    void test_5_CreateDateField() throws Exception {
        LOGGER.info("TEST 5: Create Date Field");

        String query = "Create a date field named 'birthDate' with value January 1, 2000";
        JsonNode infoItem = getLLMResponse(Collections.emptyList(), query).get("infoItems").get(0);

        LOGGER.info("InfoItem: {}", infoItem.toPrettyString());

        assertField(infoItem, "infoType", "Field");
        assertField(infoItem, "operationType", "Add");
        assertField(infoItem, "fieldName", "birthDate");
        assertField(infoItem, "fieldType", "Date");
        assertField(infoItem, "fieldValueType", "CONSTANT");

        // Validate timestamp format: must be plain integer string (^\d+$)
        JsonNode fieldValue = infoItem.get("fieldValue");
        assertNotNull(fieldValue, "fieldValue should not be null");
        String timestamp = fieldValue.asText();
        assertTrue(timestamp.matches("^\\d+$"),
                "fieldValue must be plain integer string (no scientific notation, commas, or underscores). Got: " + timestamp);

        LOGGER.info("✓ Test 5 PASSED");
    }

    // ========================================================================
    // CATEGORY 2: Update and Delete Operations
    // ========================================================================

    /**
     * Test 6: Verify prompt correctly generates JSON for updating an existing field with a new constant value.
     */
    @Test
    void test_6_UpdateExistingField() throws Exception {
        LOGGER.info("TEST 6: Update Existing Field");

        List<AIContextVariable> contextVariables = new ArrayList<>();
        contextVariables.add(new AIContextVariable("username", "Text", "current", null, new ArrayList<>()));

        String query = "Update username to 'new_user'";
        JsonNode infoItem = getLLMResponse(contextVariables, query).get("infoItems").get(0);

        LOGGER.info("InfoItem: {}", infoItem.toPrettyString());

        assertField(infoItem, "infoType", "Field");
        assertField(infoItem, "operationType", "Update");
        assertField(infoItem, "fieldType", "Text");
        assertField(infoItem, "fieldValue", "new_user");
        assertField(infoItem, "fieldValueType", "CONSTANT");

        // variableName is MANDATORY for Update operation
        JsonNode variableName = infoItem.get("variableName");
        assertNotNull(variableName, "variableName should not be null for Update operation");
        assertEquals("username", variableName.asText().toLowerCase(), "variableName should be 'username'");

        LOGGER.info("✓ Test 6 PASSED");
    }

    /**
     * Test 7: Verify prompt correctly generates JSON for updating a nested field using dot notation.
     * CRITICAL: Nested field updates should use infoType "Simple" (not "FIELD").
     */
    @Test
    void test_7_UpdateNestedFieldWithDotNotation() throws Exception {
        LOGGER.info("TEST 7: Update Nested Field (Dot Notation)");

        List<AIContextVariable> contextVariables = new ArrayList<>();
        List<AIContextVariable> subFields = new ArrayList<>();
        subFields.add(new AIContextVariable("name", "Text", "current", null, new ArrayList<>()));
        AIContextVariable student = new AIContextVariable("student", "MultiField", "current", null, subFields);
        contextVariables.add(student);

        String query = "Update student's name to 'Alice'";
        JsonNode infoItem = getLLMResponse(contextVariables, query).get("infoItems").get(0);

        LOGGER.info("InfoItem: {}", infoItem.toPrettyString());

        // CRITICAL: Nested field updates use infoType "Simple" (prompt line 33, Examples 9-10)
        assertField(infoItem, "infoType", "Simple");
        assertField(infoItem, "operationType", "Update");
        assertField(infoItem, "fieldType", "Text");
        assertField(infoItem, "fieldValue", "Alice");
        assertField(infoItem, "fieldValueType", "CONSTANT");

        // variableName must use dot notation for nested fields
        JsonNode variableName = infoItem.get("variableName");
        assertNotNull(variableName, "variableName should not be null for Update operation");
        assertEquals("student.name", variableName.asText().toLowerCase(), "variableName should use dot notation 'student.name'");

        LOGGER.info("✓ Test 7 PASSED");
    }

    /**
     * Test 8: Verify prompt correctly generates JSON for deleting an existing field.
     */
    @Test
    void test_8_DeleteField() throws Exception {
        LOGGER.info("TEST 8: Delete Field");

        List<AIContextVariable> contextVariables = new ArrayList<>();
        contextVariables.add(new AIContextVariable("tempField", "Text", "current", null, new ArrayList<>()));

        String query = "Delete tempField";
        JsonNode infoItem = getLLMResponse(contextVariables, query).get("infoItems").get(0);

        LOGGER.info("InfoItem: {}", infoItem.toPrettyString());

        assertField(infoItem, "infoType", "Field");
        assertField(infoItem, "operationType", "Delete");

        // variableName is MANDATORY for Delete operation
        JsonNode variableName = infoItem.get("variableName");
        assertNotNull(variableName, "variableName should not be null for Delete operation");
        assertEquals("tempfield", variableName.asText().toLowerCase(), "variableName should be 'tempField'");

        // fieldValue should be null for Delete operation
        JsonNode fieldValue = infoItem.get("fieldValue");
        assertTrue(fieldValue == null || fieldValue.isNull(), "fieldValue should be null for Delete operation");

        LOGGER.info("✓ Test 8 PASSED");
    }

    // ========================================================================
    // CATEGORY 3: List Fields
    // ========================================================================

    /**
     * Test 9: Verify prompt correctly generates JSON for creating a List of Text field.
     * Critical: innerFieldType must NOT be null or missing for List fields (prompt line 114-125).
     */
    @Test
    void test_9_CreateListOfText() throws Exception {
        LOGGER.info("TEST 9: Create List of Text");

        String query = "Create a list of text named 'tags'";
        JsonNode infoItem = getLLMResponse(Collections.emptyList(), query).get("infoItems").get(0);

        LOGGER.info("InfoItem: {}", infoItem.toPrettyString());

        // infoType must be "FIELD" for List fields (prompt line 36-38)
        assertField(infoItem, "infoType", "FIELD");
        assertField(infoItem, "operationType", "Add");
        assertField(infoItem, "fieldName", "tags");
        assertField(infoItem, "fieldType", "List");

        // CRITICAL: innerFieldType is MANDATORY for List fields (prompt line 114-125)
        JsonNode innerFieldType = infoItem.get("innerFieldType");
        assertNotNull(innerFieldType, "innerFieldType must NOT be null for List fields");
        assertFalse(innerFieldType.isNull(), "innerFieldType must NOT be null for List fields");

        // innerFieldType can be a string "Text" or an object with fieldType
        if (innerFieldType.isTextual()) {
            assertEquals("text", innerFieldType.asText().toLowerCase(), "innerFieldType should be 'Text'");
        } else if (innerFieldType.isObject()) {
            JsonNode fieldType = innerFieldType.get("fieldType");
            assertNotNull(fieldType, "innerFieldType object must have fieldType");
            assertEquals("text", fieldType.asText().toLowerCase(), "innerFieldType.fieldType should be 'Text'");
        } else {
            fail("innerFieldType must be either a string or an object");
        }

        LOGGER.info("✓ Test 9 PASSED");
    }

    /**
     * Test 10: Verify prompt correctly generates JSON for creating a List with Add actions.
     * Validates all 3 actions have correct values, indices, and structure.
     * NOTE: LLM may generate all indices as 0 when position is END (which is acceptable).
     */
    @Test
    void test_10_CreateListWithActions() throws Exception {
        LOGGER.info("TEST 10: Create List with Actions");

        String query = "Create a list named 'fruits' and add 'apple', 'banana', 'orange'";
        JsonNode infoItem = getLLMResponse(Collections.emptyList(), query).get("infoItems").get(0);

        LOGGER.info("InfoItem: {}", infoItem.toPrettyString());

        assertField(infoItem, "infoType", "FIELD");
        assertField(infoItem, "operationType", "Add");
        assertField(infoItem, "fieldName", "fruits");
        assertField(infoItem, "fieldType", "List");

        // Verify innerFieldType is Text (for list of text)
        JsonNode innerFieldType = infoItem.get("innerFieldType");
        assertNotNull(innerFieldType, "innerFieldType must not be null for List fields");
        if (innerFieldType.isTextual()) {
            assertField(infoItem, "innerFieldType", "Text");
        } else if (innerFieldType.isObject()) {
            assertField(innerFieldType, "fieldType", "Text");
        }

        // Verify actions array has exactly 3 items
        JsonNode actions = infoItem.get("actions");
        assertNotNull(actions, "actions should not be null");
        assertTrue(actions.isArray(), "actions should be an array");
        assertEquals(3, actions.size(), "Should have exactly 3 actions for 3 fruits");

        // Expected values for validation
        String[] expectedValues = {"apple", "banana", "orange"};

        // Validate each action
        for (int i = 0; i < 3; i++) {
            JsonNode actionNode = actions.get(i);
            JsonNode action;

            if (actionNode.isTextual()) {
                action = OBJECT_MAPPER.readTree(actionNode.asText());
            } else {
                action = actionNode;
            }

            // Validate index exists (value can be 0 for all when position is END)
            JsonNode indexNode = action.get("index");
            assertNotNull(indexNode, "action[" + i + "] must have index");
            // Don't validate specific index value - LLM may use 0 for all when position is END

            // Validate position
            assertField(action, "position", "END");

            // Validate type
            assertField(action, "type", "Constant");

            // Validate subType
            assertField(action, "subType", "Add");

            // Validate value
            JsonNode valueNode = action.get("value");
            assertNotNull(valueNode, "action[" + i + "] must have value");
            assertEquals(expectedValues[i], valueNode.asText(),
                    "action[" + i + "] value should be '" + expectedValues[i] + "'");
        }

        LOGGER.info("✓ Test 10 PASSED");
    }

    /**
     * Test 11: Verify prompt correctly generates JSON for List actions with Date/Time values.
     * Critical: Date/Time values must be Unix timestamp as plain integer string (prompt line 159-163).
     */
    @Test
    void test_11_ListActionsWithDateValues() throws Exception {
        LOGGER.info("TEST 11: List Actions with Date Values");

        String query = "Create a list of dates named 'importantDates' and add January 1, 2024";
        JsonNode infoItem = getLLMResponse(Collections.emptyList(), query).get("infoItems").get(0);

        LOGGER.info("InfoItem: {}", infoItem.toPrettyString());

        assertField(infoItem, "infoType", "FIELD");
        assertField(infoItem, "operationType", "Add");
        assertField(infoItem, "fieldName", "importantDates");
        assertField(infoItem, "fieldType", "List");

        // CRITICAL: Verify innerFieldType is Date
        JsonNode innerFieldType = infoItem.get("innerFieldType");
        assertNotNull(innerFieldType, "innerFieldType must not be null for List fields");
        if (innerFieldType.isTextual()) {
            assertField(infoItem, "innerFieldType", "Date");
        } else if (innerFieldType.isObject()) {
            assertField(innerFieldType, "fieldType", "Date");
        }

        // Verify actions exist
        JsonNode actions = infoItem.get("actions");
        assertNotNull(actions, "actions should not be null");
        assertTrue(actions.isArray() && actions.size() > 0, "actions should be a non-empty array");

        // Get first action
        JsonNode firstActionNode = actions.get(0);
        JsonNode firstAction;

        if (firstActionNode.isTextual()) {
            firstAction = OBJECT_MAPPER.readTree(firstActionNode.asText());
        } else {
            firstAction = firstActionNode;
        }

        // Validate action structure
        JsonNode indexNode = firstAction.get("index");
        assertNotNull(indexNode, "action must have index");
        int actualIndex = indexNode.isNumber() ? indexNode.asInt() : Integer.parseInt(indexNode.asText());
        assertEquals(0, actualIndex, "First action index should be 0");

        assertField(firstAction, "position", "END");
        assertField(firstAction, "type", "Constant");
        assertField(firstAction, "subType", "Add");

        // CRITICAL: Verify date value is plain integer string (prompt line 159-163)
        JsonNode value = firstAction.get("value");
        assertNotNull(value, "action value should not be null");

        String dateValue = value.asText();
        assertTrue(dateValue.matches("^\\d+$"),
                "Date value must be plain integer string (no scientific notation). Got: " + dateValue);

        // Verify it's a reasonable timestamp for January 1, 2024 (around 1704067200000)
        long timestamp = Long.parseLong(dateValue);
        assertTrue(timestamp > 1700000000000L && timestamp < 1750000000000L,
                "Timestamp should be in reasonable range for year 2024. Got: " + timestamp);

        LOGGER.info("✓ Test 11 PASSED");
    }

    /**
     * Test 12: Verify prompt correctly generates JSON for List of MultiField with actions.
     * Critical: Validates innerFieldType structure matches action value structure.
     */
    @Test
    void test_12_ListOfMultiFieldWithActions() throws Exception {
        LOGGER.info("TEST 12: List of MultiField with Actions");

        String query = "Create a list of students with name and age, add student with name 'John' and age 25";
        JsonNode infoItem = getLLMResponse(Collections.emptyList(), query).get("infoItems").get(0);

        LOGGER.info("InfoItem: {}", infoItem.toPrettyString());

        assertField(infoItem, "infoType", "FIELD");
        assertField(infoItem, "operationType", "Add");
        assertField(infoItem, "fieldType", "List");

        // CRITICAL: Verify innerFieldType is MultiField with correct structure
        JsonNode innerFieldType = infoItem.get("innerFieldType");
        assertNotNull(innerFieldType, "innerFieldType should not be null");
        assertTrue(innerFieldType.isObject(), "innerFieldType should be an object for MultiField");

        // Verify it's a MultiField
        assertField(innerFieldType, "fieldType", "MultiField");

        // Verify innerFieldType has the field definitions
        JsonNode fieldDefinitions = innerFieldType.get("innerFieldType");
        assertNotNull(fieldDefinitions, "innerFieldType.innerFieldType should not be null");
        assertTrue(fieldDefinitions.isArray(), "innerFieldType.innerFieldType should be an array");
        assertTrue(fieldDefinitions.size() >= 2, "Should have at least 2 fields (name and age)");

        // Verify field definitions contain "name" (Text) and "age" (Number)
        boolean hasName = false;
        boolean hasAge = false;
        for (JsonNode fieldDef : fieldDefinitions) {
            String fieldName = fieldDef.get("name").asText().toLowerCase();
            if (fieldName.equals("name")) {
                hasName = true;
                assertField(fieldDef, "fieldType", "Text");
            } else if (fieldName.equals("age")) {
                hasAge = true;
                assertField(fieldDef, "fieldType", "Number");
            }
        }
        assertTrue(hasName, "innerFieldType should contain 'name' field");
        assertTrue(hasAge, "innerFieldType should contain 'age' field");

        // Verify actions exist
        JsonNode actions = infoItem.get("actions");
        assertNotNull(actions, "actions should not be null");
        assertTrue(actions.isArray() && actions.size() > 0, "actions should be a non-empty array");

        // Get first action - check if it's a string or object
        JsonNode firstActionNode = actions.get(0);
        JsonNode firstAction;

        if (firstActionNode.isTextual()) {
            // Actions are JSON strings, need to parse
            firstAction = OBJECT_MAPPER.readTree(firstActionNode.asText());
        } else {
            // Actions are already objects
            firstAction = firstActionNode;
        }

        // CRITICAL: Verify action value is JSON ARRAY (not JSON string) - prompt line 164-201
        JsonNode actionValue = firstAction.get("value");
        assertNotNull(actionValue, "action value should not be null");
        assertTrue(actionValue.isArray(),
                "For List of MultiField, action value must be JSON ARRAY (not JSON string). Got: " + actionValue.getNodeType());
        assertTrue(actionValue.size() >= 2, "Action value should have at least 2 fields (name and age)");

        // Verify action value contains correct field objects with "name", "value", "type" keys
        boolean hasNameInAction = false;
        boolean hasAgeInAction = false;

        for (JsonNode field : actionValue) {
            // CRITICAL: Must use "value" key, never "values" (prompt line 181)
            assertTrue(field.has("name"), "Field object must have 'name' key");
            assertTrue(field.has("type"), "Field object must have 'type' key");
            assertTrue(field.has("value"), "Field object must have 'value' key (not 'values')");

            String fieldName = field.get("name").asText().toLowerCase();
            if (fieldName.equals("name")) {
                hasNameInAction = true;
                assertField(field, "type", "Text");
                assertEquals("john", field.get("value").asText().toLowerCase(),
                        "name field value should be 'John' (case-insensitive)");
            } else if (fieldName.equals("age")) {
                hasAgeInAction = true;
                assertField(field, "type", "Number");
                assertEquals("25", field.get("value").asText(), "age field value should be '25'");
            }
        }

        assertTrue(hasNameInAction, "Action value should contain 'name' field");
        assertTrue(hasAgeInAction, "Action value should contain 'age' field");

        LOGGER.info("✓ Test 12 PASSED");
    }

    // ========================================================================
    // CATEGORY 4: MultiField Operations
    // ========================================================================

    /**
     * Test 13: Verify prompt correctly generates JSON for creating a MultiField with simple fields.
     * Validates innerFieldType is an array with correct field definitions.
     */
    @Test
    void test_13_CreateMultiFieldWithSimpleFields() throws Exception {
        LOGGER.info("TEST 13: Create MultiField with Simple Fields");

        String query = "Create a person field with name and age";
        JsonNode infoItem = getLLMResponse(Collections.emptyList(), query).get("infoItems").get(0);

        LOGGER.info("InfoItem: {}", infoItem.toPrettyString());

        assertField(infoItem, "infoType", "FIELD");
        assertField(infoItem, "operationType", "Add");
        assertField(infoItem, "fieldType", "MultiField");

        // CRITICAL: Verify innerFieldType is an array of field definitions (prompt line 125)
        JsonNode innerFieldType = infoItem.get("innerFieldType");
        assertNotNull(innerFieldType, "innerFieldType must not be null for MultiField");
        assertTrue(innerFieldType.isArray(), "innerFieldType must be an array for MultiField");
        assertTrue(innerFieldType.size() >= 2, "Should have at least 2 fields (name and age)");

        // Validate field definitions contain "name" and "age"
        boolean hasName = false;
        boolean hasAge = false;

        for (JsonNode fieldDef : innerFieldType) {
            assertTrue(fieldDef.has("name"), "Field definition must have 'name' key");
            assertTrue(fieldDef.has("fieldType"), "Field definition must have 'fieldType' key");

            String fieldName = fieldDef.get("name").asText().toLowerCase();
            if (fieldName.equals("name")) {
                hasName = true;
                assertField(fieldDef, "fieldType", "Text");
            } else if (fieldName.equals("age")) {
                hasAge = true;
                assertField(fieldDef, "fieldType", "Number");
            }
        }

        assertTrue(hasName, "innerFieldType should contain 'name' field");
        assertTrue(hasAge, "innerFieldType should contain 'age' field");

        LOGGER.info("✓ Test 13 PASSED");
    }

    /**
     * Test 14: Verify prompt correctly generates JSON for creating a nested MultiField.
     * Validates nested MultiField structure with proper "name" field (prompt line 149).
     */
    @Test
    void test_14_CreateNestedMultiField() throws Exception {
        LOGGER.info("TEST 14: Create Nested MultiField");

        String query = "Create a student field with personal details (name and age) and contact info (email and phone)";
        JsonNode infoItem = getLLMResponse(Collections.emptyList(), query).get("infoItems").get(0);

        LOGGER.info("InfoItem: {}", infoItem.toPrettyString());

        assertField(infoItem, "infoType", "FIELD");
        assertField(infoItem, "operationType", "Add");
        assertField(infoItem, "fieldType", "MultiField");

        // Verify innerFieldType is an array
        JsonNode innerFieldType = infoItem.get("innerFieldType");
        assertNotNull(innerFieldType, "innerFieldType must not be null for MultiField");
        assertTrue(innerFieldType.isArray(), "innerFieldType must be an array for MultiField");

        // Look for nested MultiField structures
        boolean hasNestedMultiField = false;

        for (JsonNode fieldDef : innerFieldType) {
            String fieldType = fieldDef.get("fieldType").asText();

            if (fieldType.equalsIgnoreCase("MultiField")) {
                hasNestedMultiField = true;

                // CRITICAL: Nested MultiField MUST have a "name" field (prompt line 149)
                assertTrue(fieldDef.has("name"), "Nested MultiField must have 'name' field");
                assertNotNull(fieldDef.get("name"), "Nested MultiField 'name' must not be null");
                assertFalse(fieldDef.get("name").asText().isEmpty(), "Nested MultiField 'name' must not be empty");

                // Verify nested MultiField has its own innerFieldType
                JsonNode nestedInnerFieldType = fieldDef.get("innerFieldType");
                assertNotNull(nestedInnerFieldType, "Nested MultiField must have innerFieldType");
                assertTrue(nestedInnerFieldType.isArray(), "Nested MultiField innerFieldType must be an array");
                assertTrue(nestedInnerFieldType.size() > 0, "Nested MultiField must have at least one field");

                // Verify nested fields have proper structure
                for (JsonNode nestedField : nestedInnerFieldType) {
                    assertTrue(nestedField.has("name"), "Nested field must have 'name' key");
                    assertTrue(nestedField.has("fieldType"), "Nested field must have 'fieldType' key");
                }
            }
        }

        assertTrue(hasNestedMultiField, "Should have at least one nested MultiField for personal details or contact info");

        LOGGER.info("✓ Test 14 PASSED");
    }

    /**
     * Test 15: Verify prompt correctly generates JSON for MultiField with List field inside.
     * Validates that List field within MultiField has proper innerFieldType.
     */
    @Test
    void test_15_MultiFieldWithListFieldInside() throws Exception {
        LOGGER.info("TEST 15: MultiField with List Field Inside");

        String query = "Create a person field with name and hobbies (list of text)";
        JsonNode infoItem = getLLMResponse(Collections.emptyList(), query).get("infoItems").get(0);

        LOGGER.info("InfoItem: {}", infoItem.toPrettyString());

        assertField(infoItem, "infoType", "FIELD");
        assertField(infoItem, "operationType", "Add");
        assertField(infoItem, "fieldType", "MultiField");

        // Verify innerFieldType is an array
        JsonNode innerFieldType = infoItem.get("innerFieldType");
        assertNotNull(innerFieldType, "innerFieldType must not be null for MultiField");
        assertTrue(innerFieldType.isArray(), "innerFieldType must be an array for MultiField");

        // Look for "name" field and "hobbies" List field
        boolean hasName = false;
        boolean hasHobbiesList = false;

        for (JsonNode fieldDef : innerFieldType) {
            String fieldName = fieldDef.get("name").asText().toLowerCase();
            String fieldType = fieldDef.get("fieldType").asText();

            if (fieldName.contains("name")) {
                hasName = true;
                assertField(fieldDef, "fieldType", "Text");
            } else if (fieldName.contains("hobb")) {
                hasHobbiesList = true;
                assertField(fieldDef, "fieldType", "List");

                // CRITICAL: List field MUST have innerFieldType (prompt line 114-125)
                JsonNode listInnerFieldType = fieldDef.get("innerFieldType");
                assertNotNull(listInnerFieldType, "List field within MultiField must have innerFieldType");
                assertFalse(listInnerFieldType.isNull(), "List field innerFieldType must not be null");

                // Verify innerFieldType is "Text"
                if (listInnerFieldType.isTextual()) {
                    assertField(fieldDef, "innerFieldType", "Text");
                } else if (listInnerFieldType.isObject()) {
                    assertField(listInnerFieldType, "fieldType", "Text");
                }
            }
        }

        assertTrue(hasName, "MultiField should contain 'name' field");
        assertTrue(hasHobbiesList, "MultiField should contain 'hobbies' List field");

        LOGGER.info("✓ Test 15 PASSED");
    }

    // ========================================================================
    // CATEGORY 5: Field Value Types
    // ========================================================================

    /**
     * Test 16: Verify prompt correctly generates JSON for CONSTANT field value type.
     * Validates fieldValueType is CONSTANT and fieldValue contains the actual value.
     */
    @Test
    void test_16_FieldValueTypeConstant() throws Exception {
        LOGGER.info("TEST 16: Field Value Type - CONSTANT");

        String query = "Create a text field named 'greeting' with value 'Hello World'";
        JsonNode infoItem = getLLMResponse(Collections.emptyList(), query).get("infoItems").get(0);

        LOGGER.info("InfoItem: {}", infoItem.toPrettyString());

        assertField(infoItem, "infoType", "FIELD");
        assertField(infoItem, "operationType", "Add");
        assertField(infoItem, "fieldName", "greeting");
        assertField(infoItem, "fieldType", "Text");

        // CRITICAL: Verify fieldValueType is CONSTANT (prompt line 58-61)
        assertField(infoItem, "fieldValueType", "CONSTANT");

        // Verify fieldValue contains the actual value
        JsonNode fieldValue = infoItem.get("fieldValue");
        assertNotNull(fieldValue, "fieldValue should not be null for CONSTANT type");
        String actualValue = fieldValue.asText().toLowerCase();
        assertTrue(actualValue.contains("hello") && actualValue.contains("world"),
                "fieldValue should contain 'Hello World'. Got: " + fieldValue.asText());

        LOGGER.info("✓ Test 16 PASSED");
    }

    /**
     * Test 17: Verify prompt correctly generates JSON for CONTEXT_VARIABLE field value type.
     * Validates fieldValueType is CONTEXT_VARIABLE and fieldValue references existing variable.
     */
    @Test
    void test_17_FieldValueTypeContextVariable() throws Exception {
        LOGGER.info("TEST 17: Field Value Type - CONTEXT_VARIABLE");

        // Create context with existing variable
        List<AIContextVariable> contextVariables = new ArrayList<>();
        contextVariables.add(new AIContextVariable("userName", "Text", "PRIVATE_SESSION", null, null));

        String query = "Create a field named 'displayName' with value from userName variable";
        JsonNode infoItem = getLLMResponse(contextVariables, query).get("infoItems").get(0);

        LOGGER.info("InfoItem: {}", infoItem.toPrettyString());

        assertField(infoItem, "infoType", "FIELD");
        assertField(infoItem, "operationType", "Add");
        assertField(infoItem, "fieldName", "displayName");

        // CRITICAL: Verify fieldValueType is CONTEXT_VARIABLE (prompt line 58-61)
        assertField(infoItem, "fieldValueType", "CONTEXT_VARIABLE");

        // Verify fieldValue references the existing variable
        JsonNode fieldValue = infoItem.get("fieldValue");
        assertNotNull(fieldValue, "fieldValue should not be null for CONTEXT_VARIABLE type");
        String actualValue = fieldValue.asText().toLowerCase();
        assertTrue(actualValue.contains("username"),
                "fieldValue should reference 'userName' variable. Got: " + fieldValue.asText());

        LOGGER.info("✓ Test 17 PASSED");
    }

    /**
     * Test 18: Verify prompt correctly generates JSON for FORMULA field value type.
     * Validates fieldValueType is FORMULA and fieldValue contains logical expression.
     */
    @Test
    void test_18_FieldValueTypeFormula() throws Exception {
        LOGGER.info("TEST 18: Field Value Type - FORMULA");

        // Create context with existing variables
        List<AIContextVariable> contextVariables = new ArrayList<>();
        contextVariables.add(new AIContextVariable("age", "Number", "PRIVATE_SESSION", null, null));

        String query = "Create a switch field named 'isAdult' that is true if age is greater than or equal to 18";
        JsonNode infoItem = getLLMResponse(contextVariables, query).get("infoItems").get(0);

        LOGGER.info("InfoItem: {}", infoItem.toPrettyString());

        assertField(infoItem, "infoType", "FIELD");
        assertField(infoItem, "operationType", "Add");
        assertField(infoItem, "fieldName", "isAdult");
        assertField(infoItem, "fieldType", "Switch");

        // CRITICAL: Verify fieldValueType is FORMULA (prompt line 58-61)
        assertField(infoItem, "fieldValueType", "FORMULA");

        // Verify fieldValue contains logical expression
        JsonNode fieldValue = infoItem.get("fieldValue");
        assertNotNull(fieldValue, "fieldValue should not be null for FORMULA type");
        String actualValue = fieldValue.asText().toLowerCase();
        assertTrue(actualValue.contains("age") && (actualValue.contains("18") || actualValue.contains(">=") || actualValue.contains("greater")),
                "fieldValue should contain logical expression with 'age' and '18'. Got: " + fieldValue.asText());

        LOGGER.info("✓ Test 18 PASSED");
    }

    /**
     * Test 19: Verify prompt correctly handles CONTEXT_VARIABLE when variable doesn't exist.
     * Validates fieldValue is null when referenced variable doesn't exist (prompt line 74).
     */
    @Test
    void test_19_FieldValueTypeContextVariableNotExists() throws Exception {
        LOGGER.info("TEST 19: Field Value Type - CONTEXT_VARIABLE (variable doesn't exist)");

        String query = "Create a field named 'displayName' with value from nonExistentVariable";
        JsonNode infoItem = getLLMResponse(Collections.emptyList(), query).get("infoItems").get(0);

        LOGGER.info("InfoItem: {}", infoItem.toPrettyString());

        assertField(infoItem, "infoType", "FIELD");
        assertField(infoItem, "operationType", "Add");
        assertField(infoItem, "fieldName", "displayName");

        // CRITICAL: Verify fieldValue is null when variable doesn't exist (prompt line 74)
        JsonNode fieldValue = infoItem.get("fieldValue");
        assertTrue(fieldValue == null || fieldValue.isNull(),
                "fieldValue should be null when referenced variable doesn't exist. Got: " + fieldValue);

        LOGGER.info("✓ Test 19 PASSED");
    }

    // ========================================================================
    // CATEGORY 6: Edge Cases and Validation
    // ========================================================================

    /**
     * Test 20: Verify prompt generates unique fieldName when not specified by user.
     * Validates that generated fieldName is unique and not in context variables (prompt line 57).
     */
    @Test
    void test_20_UniqueFieldNameGeneration() throws Exception {
        LOGGER.info("TEST 20: Unique Field Name Generation");

        // Create context with existing variables
        List<AIContextVariable> contextVariables = new ArrayList<>();
        contextVariables.add(new AIContextVariable("field1", "Text", "PRIVATE_SESSION", null, null));
        contextVariables.add(new AIContextVariable("field2", "Number", "PRIVATE_SESSION", null, null));

        String query = "Create a text field with value 'test'";
        JsonNode infoItem = getLLMResponse(contextVariables, query).get("infoItems").get(0);

        LOGGER.info("InfoItem: {}", infoItem.toPrettyString());

        assertField(infoItem, "infoType", "FIELD");
        assertField(infoItem, "operationType", "Add");
        assertField(infoItem, "fieldType", "Text");

        // Verify fieldName is generated and unique
        JsonNode fieldName = infoItem.get("fieldName");
        assertNotNull(fieldName, "fieldName should not be null");
        assertFalse(fieldName.asText().isEmpty(), "fieldName should not be empty");

        String generatedName = fieldName.asText().toLowerCase();
        assertFalse(generatedName.equals("field1"), "Generated fieldName should not be 'field1' (already exists)");
        assertFalse(generatedName.equals("field2"), "Generated fieldName should not be 'field2' (already exists)");

        LOGGER.info("✓ Test 20 PASSED");
    }

    /**
     * Test 21: Verify prompt correctly handles truly unsupported field types.
     * Validates that unsupported fieldType is set to "unsupported" (prompt line 103).
     * NOTE: "Entity" is a SUPPORTED field type, so we test with a truly unsupported type.
     */
    @Test
    void test_21_UnsupportedFieldType() throws Exception {
        LOGGER.info("TEST 21: Unsupported Field Type");

        // Use a truly unsupported field type (not Entity, which is supported)
        String query = "Create a blob field named 'myBlob'";
        JsonNode infoItem = getLLMResponse(Collections.emptyList(), query).get("infoItems").get(0);

        LOGGER.info("InfoItem: {}", infoItem.toPrettyString());

        assertField(infoItem, "infoType", "FIELD");
        assertField(infoItem, "operationType", "Add");
        assertField(infoItem, "fieldName", "myBlob");

        // CRITICAL: Verify unsupported fieldType is set to "unsupported" (prompt line 103)
        assertField(infoItem, "fieldType", "unsupported");

        LOGGER.info("✓ Test 21 PASSED");
    }

    /**
     * Test 22: Verify prompt correctly handles nested field updates with dot notation.
     * Validates variableName uses full path with dots for nested fields (prompt line 41-47).
     * CRITICAL: Nested field updates should use infoType "Simple" (not "FIELD").
     */
    @Test
    void test_22_NestedFieldUpdateWithDotNotation() throws Exception {
        LOGGER.info("TEST 22: Nested Field Update with Dot Notation");

        // Create context with nested MultiField
        List<AIContextVariable> subFields = new ArrayList<>();
        subFields.add(new AIContextVariable("name", "Text", "PRIVATE_SESSION", null, null));
        subFields.add(new AIContextVariable("age", "Number", "PRIVATE_SESSION", null, null));

        List<AIContextVariable> contextVariables = new ArrayList<>();
        contextVariables.add(new AIContextVariable("student", "MultiField", "PRIVATE_SESSION", null, subFields));

        String query = "Update student's name to 'Alice'";
        JsonNode infoItem = getLLMResponse(contextVariables, query).get("infoItems").get(0);

        LOGGER.info("InfoItem: {}", infoItem.toPrettyString());

        // CRITICAL: Nested field updates use infoType "Simple" (prompt line 33, Examples 9-10)
        assertField(infoItem, "infoType", "Simple");
        assertField(infoItem, "operationType", "Update");

        // CRITICAL: Verify variableName uses dot notation for nested field (prompt line 41-47)
        JsonNode variableName = infoItem.get("variableName");
        assertNotNull(variableName, "variableName should not be null for update operation");
        String actualVariableName = variableName.asText().toLowerCase();
        assertTrue(actualVariableName.contains("student") && actualVariableName.contains("name"),
                "variableName should use dot notation like 'student.name'. Got: " + variableName.asText());
        assertTrue(actualVariableName.contains("."),
                "variableName should contain dot for nested field. Got: " + variableName.asText());

        LOGGER.info("✓ Test 22 PASSED");
    }

    /**
     * Test 23: Verify prompt correctly handles List action with Variable type when variable doesn't exist.
     * Validates that action is ignored when variableExists is false (prompt line 158).
     */
    @Test
    void test_23_ListActionVariableNotExists() throws Exception {
        LOGGER.info("TEST 23: List Action with Variable Type (variable doesn't exist)");

        String query = "Create a list named 'items' and add value from nonExistentVariable";
        JsonNode infoItem = getLLMResponse(Collections.emptyList(), query).get("infoItems").get(0);

        LOGGER.info("InfoItem: {}", infoItem.toPrettyString());

        assertField(infoItem, "infoType", "FIELD");
        assertField(infoItem, "operationType", "Add");
        assertField(infoItem, "fieldName", "items");
        assertField(infoItem, "fieldType", "List");

        // Verify actions array
        JsonNode actions = infoItem.get("actions");

        // CRITICAL: Action should be ignored when variable doesn't exist (prompt line 158)
        // Either actions is null/empty, or if action exists, variableExists should be false
        if (actions != null && actions.isArray() && actions.size() > 0) {
            JsonNode firstActionNode = actions.get(0);
            JsonNode firstAction;

            if (firstActionNode.isTextual()) {
                firstAction = OBJECT_MAPPER.readTree(firstActionNode.asText());
            } else {
                firstAction = firstActionNode;
            }

            // If action exists, check variableExists field
            JsonNode variableExists = firstAction.get("variableExists");
            if (variableExists != null) {
                assertFalse(variableExists.asBoolean(),
                        "variableExists should be false when variable doesn't exist");
            }
        }

        LOGGER.info("✓ Test 23 PASSED");
    }

    /**
     * Test 24: Verify prompt correctly handles multiple operations in single query.
     * Validates that infoItems array contains multiple objects (prompt line 205).
     */
    @Test
    void test_24_MultipleOperationsInSingleQuery() throws Exception {
        LOGGER.info("TEST 24: Multiple Operations in Single Query");

        String query = "Create a text field named 'firstName' with value 'John' and create a number field named 'age' with value 25";
        JsonNode llmJson = getLLMResponse(Collections.emptyList(), query);
        JsonNode infoItems = llmJson.get("infoItems");

        LOGGER.info("InfoItems: {}", infoItems.toPrettyString());

        // CRITICAL: Verify infoItems array has multiple objects (prompt line 205)
        assertNotNull(infoItems, "infoItems should not be null");
        assertTrue(infoItems.isArray(), "infoItems should be an array");
        assertTrue(infoItems.size() >= 2, "infoItems should have at least 2 items for 2 operations");

        // Validate first operation (firstName)
        JsonNode firstItem = infoItems.get(0);
        assertField(firstItem, "infoType", "FIELD");
        assertField(firstItem, "operationType", "Add");

        // Validate second operation (age)
        JsonNode secondItem = infoItems.get(1);
        assertField(secondItem, "infoType", "FIELD");
        assertField(secondItem, "operationType", "Add");

        // Verify both have different field names
        String firstName = firstItem.get("fieldName").asText().toLowerCase();
        String secondName = secondItem.get("fieldName").asText().toLowerCase();
        assertFalse(firstName.equals(secondName), "Field names should be different");

        // Verify one is Text and one is Number
        boolean hasText = false;
        boolean hasNumber = false;

        for (JsonNode item : infoItems) {
            String fieldType = item.get("fieldType").asText().toLowerCase();
            if (fieldType.equals("text")) hasText = true;
            if (fieldType.equals("number")) hasNumber = true;
        }

        assertTrue(hasText, "Should have at least one Text field");
        assertTrue(hasNumber, "Should have at least one Number field");

        LOGGER.info("✓ Test 24 PASSED");
    }

    // ========================================================================
    // CATEGORY 7: Critical Validation Rules
    // ========================================================================

    /**
     * Test 25: Verify variableName is null for ADD operations.
     * Validates that variableName is null when creating new fields (prompt line 44).
     */
    @Test
    void test_25_VariableNameNullForAddOperation() throws Exception {
        LOGGER.info("TEST 25: variableName is null for ADD operations");

        String query = "Create a text field named 'username' with value 'john'";
        JsonNode infoItem = getLLMResponse(Collections.emptyList(), query).get("infoItems").get(0);

        LOGGER.info("InfoItem: {}", infoItem.toPrettyString());

        assertField(infoItem, "infoType", "FIELD");
        assertField(infoItem, "operationType", "Add");
        assertField(infoItem, "fieldName", "username");

        // CRITICAL: variableName should be null for ADD operations (prompt line 44)
        JsonNode variableName = infoItem.get("variableName");
        assertTrue(variableName == null || variableName.isNull(),
                "variableName should be null for ADD operations. Got: " + variableName);

        LOGGER.info("✓ Test 25 PASSED");
    }

    /**
     * Test 26: Verify variableName is mandatory for UPDATE operations.
     * Validates that variableName is not null when updating fields (prompt line 45).
     */
    @Test
    void test_26_VariableNameMandatoryForUpdateOperation() throws Exception {
        LOGGER.info("TEST 26: variableName is mandatory for UPDATE operations");

        // Create context with existing variable
        List<AIContextVariable> contextVariables = new ArrayList<>();
        contextVariables.add(new AIContextVariable("username", "Text", "PRIVATE_SESSION", null, null));

        String query = "Update username to 'alice'";
        JsonNode infoItem = getLLMResponse(contextVariables, query).get("infoItems").get(0);

        LOGGER.info("InfoItem: {}", infoItem.toPrettyString());

        assertField(infoItem, "infoType", "FIELD");
        assertField(infoItem, "operationType", "Update");

        // CRITICAL: variableName is mandatory for UPDATE operations (prompt line 45)
        JsonNode variableName = infoItem.get("variableName");
        assertNotNull(variableName, "variableName should not be null for UPDATE operations");
        assertFalse(variableName.isNull(), "variableName should not be null for UPDATE operations");
        assertFalse(variableName.asText().isEmpty(), "variableName should not be empty for UPDATE operations");

        // Verify it references the correct variable
        assertEquals("username", variableName.asText().toLowerCase(),
                "variableName should be 'username'");

        LOGGER.info("✓ Test 26 PASSED");
    }

    /**
     * Test 27: Verify variableName is mandatory for DELETE operations.
     * Validates that variableName is not null when deleting fields (prompt line 45).
     */
    @Test
    void test_27_VariableNameMandatoryForDeleteOperation() throws Exception {
        LOGGER.info("TEST 27: variableName is mandatory for DELETE operations");

        // Create context with existing variable
        List<AIContextVariable> contextVariables = new ArrayList<>();
        contextVariables.add(new AIContextVariable("oldField", "Text", "PRIVATE_SESSION", null, null));

        String query = "Delete oldField";
        JsonNode infoItem = getLLMResponse(contextVariables, query).get("infoItems").get(0);

        LOGGER.info("InfoItem: {}", infoItem.toPrettyString());

        assertField(infoItem, "infoType", "FIELD");
        assertField(infoItem, "operationType", "Delete");

        // CRITICAL: variableName is mandatory for DELETE operations (prompt line 45)
        JsonNode variableName = infoItem.get("variableName");
        assertNotNull(variableName, "variableName should not be null for DELETE operations");
        assertFalse(variableName.isNull(), "variableName should not be null for DELETE operations");
        assertFalse(variableName.asText().isEmpty(), "variableName should not be empty for DELETE operations");

        // Verify it references the correct variable
        assertEquals("oldfield", variableName.asText().toLowerCase(),
                "variableName should be 'oldField'");

        LOGGER.info("✓ Test 27 PASSED");
    }

    /**
     * Test 28: Verify frame is null for FIELD infoType.
     * Validates that frame is only used for CONTEXT infoType (prompt line 54-56).
     */
    @Test
    void test_28_FrameNullForFieldInfoType() throws Exception {
        LOGGER.info("TEST 28: frame is null for FIELD infoType");

        String query = "Create a text field named 'message' with value 'hello'";
        JsonNode infoItem = getLLMResponse(Collections.emptyList(), query).get("infoItems").get(0);

        LOGGER.info("InfoItem: {}", infoItem.toPrettyString());

        assertField(infoItem, "infoType", "FIELD");
        assertField(infoItem, "operationType", "Add");

        // CRITICAL: frame should be null for FIELD infoType (prompt line 56)
        JsonNode frame = infoItem.get("frame");
        assertTrue(frame == null || frame.isNull(),
                "frame should be null for FIELD infoType. Got: " + frame);

        LOGGER.info("✓ Test 28 PASSED");
    }

    /**
     * Test 29: Verify List field MUST have innerFieldType specified.
     * Validates critical rule that List fields cannot have null innerFieldType (prompt line 114-125, 214-215).
     */
    @Test
    void test_29_ListFieldMustHaveInnerFieldType() throws Exception {
        LOGGER.info("TEST 29: List field MUST have innerFieldType");

        String query = "Create a list named 'colors' of text values";
        JsonNode infoItem = getLLMResponse(Collections.emptyList(), query).get("infoItems").get(0);

        LOGGER.info("InfoItem: {}", infoItem.toPrettyString());

        assertField(infoItem, "infoType", "FIELD");
        assertField(infoItem, "operationType", "Add");
        assertField(infoItem, "fieldName", "colors");
        assertField(infoItem, "fieldType", "List");

        // CRITICAL: List field MUST have innerFieldType (prompt line 114-125, 214-215)
        JsonNode innerFieldType = infoItem.get("innerFieldType");
        assertNotNull(innerFieldType, "innerFieldType MUST NOT be null for List fields");
        assertFalse(innerFieldType.isNull(), "innerFieldType MUST NOT be null for List fields");

        // Verify innerFieldType has a valid value
        if (innerFieldType.isTextual()) {
            assertFalse(innerFieldType.asText().isEmpty(), "innerFieldType must have a value");
        } else if (innerFieldType.isObject()) {
            assertTrue(innerFieldType.has("fieldType"), "innerFieldType object must have fieldType");
        }

        LOGGER.info("✓ Test 29 PASSED");
    }

    /**
     * Test 30: Verify action values use "value" key (never "values").
     * Validates critical rule for MultiField action structure (prompt line 180, 210).
     */
    @Test
    void test_30_ActionValueUsesValueKeyNotValues() throws Exception {
        LOGGER.info("TEST 30: Action values use 'value' key (never 'values')");

        String query = "Create a list of students with name and age, add student with name 'Bob' and age 30";
        JsonNode infoItem = getLLMResponse(Collections.emptyList(), query).get("infoItems").get(0);

        LOGGER.info("InfoItem: {}", infoItem.toPrettyString());

        assertField(infoItem, "infoType", "FIELD");
        assertField(infoItem, "fieldType", "List");

        // Verify actions exist
        JsonNode actions = infoItem.get("actions");
        assertNotNull(actions, "actions should not be null");
        assertTrue(actions.isArray() && actions.size() > 0, "actions should be a non-empty array");

        // Get first action
        JsonNode firstActionNode = actions.get(0);
        JsonNode firstAction;

        if (firstActionNode.isTextual()) {
            firstAction = OBJECT_MAPPER.readTree(firstActionNode.asText());
        } else {
            firstAction = firstActionNode;
        }

        // Get action value
        JsonNode actionValue = firstAction.get("value");
        assertNotNull(actionValue, "action must have 'value' field");
        assertTrue(actionValue.isArray(), "action value should be JSON array for MultiField");

        // CRITICAL: Verify each field object uses "value" key, never "values" (prompt line 180, 210)
        for (JsonNode field : actionValue) {
            assertTrue(field.has("value"), "Field object must have 'value' key");
            assertFalse(field.has("values"), "Field object must NOT have 'values' key (should be 'value')");
        }

        LOGGER.info("✓ Test 30 PASSED");
    }

    /**
     * Test 31: Verify Date/Time values are plain integer strings (no scientific notation).
     * Validates critical formatting rule for timestamps (prompt line 68-72, 159-163).
     */
    @Test
    void test_31_DateTimeValuesArePlainIntegerStrings() throws Exception {
        LOGGER.info("TEST 31: Date/Time values are plain integer strings");

        String query = "Create a date field named 'birthday' with value January 15, 2000";
        JsonNode infoItem = getLLMResponse(Collections.emptyList(), query).get("infoItems").get(0);

        LOGGER.info("InfoItem: {}", infoItem.toPrettyString());

        assertField(infoItem, "infoType", "FIELD");
        assertField(infoItem, "operationType", "Add");
        assertField(infoItem, "fieldName", "birthday");
        assertField(infoItem, "fieldType", "Date");

        // Verify fieldValue exists
        JsonNode fieldValue = infoItem.get("fieldValue");
        assertNotNull(fieldValue, "fieldValue should not be null for Date field");

        // CRITICAL: Date value must be plain integer string (prompt line 68-72)
        String dateValue = fieldValue.asText();
        assertTrue(dateValue.matches("^\\d+$"),
                "Date value must be plain integer string (no scientific notation, no formatting). Got: " + dateValue);

        // Verify it's a reasonable timestamp for year 2000 (around 947894400000)
        long timestamp = Long.parseLong(dateValue);
        assertTrue(timestamp > 900000000000L && timestamp < 1000000000000L,
                "Timestamp should be in reasonable range for year 2000. Got: " + timestamp);

        LOGGER.info("✓ Test 31 PASSED");
    }

    // ========================================================================
    // End of Test Cases
    // ========================================================================
}

