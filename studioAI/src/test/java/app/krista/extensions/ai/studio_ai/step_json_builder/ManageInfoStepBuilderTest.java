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

package app.krista.extensions.ai.studio_ai.step_json_builder;

import app.krista.extension.executor.Invoker;
import app.krista.extensions.ai.studio_ai.config.TestConfiguration;
import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import app.krista.extensions.ai.studio_ai.service.ClaudeService;
import app.krista.extensions.ai.studio_ai.service.LLMService;
import app.krista.extensions.ai.studio_ai.service.OpenAiService;
import app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.ManageInfoStepBuilder;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Comprehensive test suite for ManageInfoStepBuilder to ensure it transforms LLM output
 * into correct final JSON structures matching the example files.
 * <p>
 * These tests make actual LLM API calls (OpenAI or Claude) to verify transformation logic.
 * <p>
 * Configuration:
 * - Set USE_OPENAI = true to use OpenAI (requires API key in test.properties)
 * - Set USE_OPENAI = false to use Claude (requires API key in test.properties)
 * - Remove @Disabled annotation to run tests
 * <p>
 * IMPORTANT: Tests make actual LLM API calls which have cost. Only run when needed.
 */
@Disabled
class ManageInfoStepBuilderTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(ManageInfoStepBuilderTest.class);
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    // ========================================================================
    // CONFIGURATION: Choose LLM Service
    // ========================================================================
    private static final boolean USE_OPENAI = true;  // Set to false to use Claude
    private static final TestConfiguration config = TestConfiguration.getInstance();

    @Mock
    private Invoker selfInvoker;

    private OpenAiService openAiService;
    private ClaudeService claudeService;
    private LLMService llmService;
    private ManageInfoStepBuilder manageInfoStepBuilder;

    // Minimal stepJson for ManageInfoStepBuilder
    private static final String STEP_JSON = """
            {
              "id": "test-step-id",
              "title": "Test Step",
              "branch": [],
              "nextStepId": "next-step-id",
              "type": "ManageInformation",
              "attributes": {},
              "branchingGroups": {},
              "variables": [],
              "requests": [],
              "translations": {},
              "manageInfoConfig": {}
            }
            """;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);

        // Initialize LLM services with API keys
        if (USE_OPENAI) {
            openAiService = new OpenAiService(config.getOpenAiApiKey());
            LOGGER.info("Using OpenAI service");
        } else {
            claudeService = new ClaudeService(config.getClaudeApiKey());
            LOGGER.info("Using Claude service");
        }

        // Reset LLMService singleton state so each test gets a fresh instance
        resetSingleton(LLMService.class);

        // Mock selfInvoker with attributes containing API key
        Map<String, Object> attributes = new HashMap<>();
        if (USE_OPENAI) {
            attributes.put("Primary LLM", "OpenAI");
            attributes.put("Primary LLM API Key", config.getOpenAiApiKey());
        } else {
            attributes.put("Primary LLM", "Claude");
            attributes.put("Primary LLM API Key", config.getClaudeApiKey());
        }
        org.mockito.Mockito.when(selfInvoker.getAttributes()).thenReturn(attributes);

        llmService = LLMService.getInstance(selfInvoker, null);
        manageInfoStepBuilder = new ManageInfoStepBuilder(STEP_JSON);
        LOGGER.info("=".repeat(100));
    }

    /**
     * Helper: Reset singleton instance for testing
     */
    private void resetSingleton(Class<?> clazz) {
        try {
            Field instanceField = clazz.getDeclaredField("llmServiceObj");
            instanceField.setAccessible(true);
            instanceField.set(null, null);
        } catch (NoSuchFieldException e) {
            try {
                Field instanceField = clazz.getDeclaredField("instance");
                instanceField.setAccessible(true);
                instanceField.set(null, null);
            } catch (NoSuchFieldException ignored) {
            } catch (IllegalAccessException e2) {
                LOGGER.warn("Could not reset singleton: {}", e2.getMessage());
            }
        } catch (IllegalAccessException e) {
            LOGGER.warn("Could not reset singleton: {}", e.getMessage());
        }
    }

    /**
     * Helper: Create router context that always routes to FIELD_CONTEXT
     */
    private Map<String, Object> createRouterContext() {
        Map<String, Object> context = new HashMap<>();
        List<Map<String, Object>> operations = new ArrayList<>();
        Map<String, Object> operation = new HashMap<>();
        operation.put("type", "FIELD_CONTEXT");
        operation.put("reason", "Field operation");
        operations.add(operation);
        context.put("operations", operations);
        return context;
    }

    /**
     * Helper: Get final JSON from ManageInfoStepBuilder and extract infoItems array
     */
    private JsonNode getBuilderOutput(List<AIContextVariable> contextVariables, String query) throws Exception {
        Map<String, Object> routerContext = createRouterContext();
        LOGGER.info("QUERY: {}", query);

        // ManageInfoStepBuilder.get() will call LLM services internally through llmService
        String result = manageInfoStepBuilder.get(routerContext, contextVariables, null, query, llmService, null);
        LOGGER.info("BUILDER OUTPUT: {}", result);

        JsonNode resultJson = OBJECT_MAPPER.readTree(result);
        JsonNode infoItems = resultJson.get("attributes").get("infoItems");
        assertNotNull(infoItems, "infoItems should not be null");
        assertTrue(infoItems.isArray() && infoItems.size() > 0, "infoItems should be a non-empty array");

        return infoItems;
    }

    // ========================================================================
    // CATEGORY 1: Simple Fields (9 tests)
    // ========================================================================

    /**
     * Test 1: Create Text Field Without Value
     * Validates transformation from LLM output to final JSON structure.
     * Expected structure from info_items.txt lines 12-40.
     */
    @Test
    void test_1_createTextFieldWithoutValue() throws Exception {
        LOGGER.info("TEST 1: Create Text Field Without Value");

        String query = "Create a text field named Text1";
        JsonNode infoItems = getBuilderOutput(Collections.emptyList(), query);
        JsonNode infoItem = infoItems.get(0);

        LOGGER.info("InfoItem: {}", infoItem.toPrettyString());

        // Validate root level fields
        assertEquals("Simple", infoItem.get("infoType").asText(), "infoType should be 'Simple'");
        assertEquals("Add", infoItem.get("operationType").asText(), "operationType should be 'Add'");
        assertFalse(infoItem.has("variable"), "variable should not exist for Add operation without existing variable");
        assertFalse(infoItem.has("value"), "value should not exist when no value is assigned");

        // Validate field structure
        JsonNode field = infoItem.get("field");
        assertNotNull(field, "field should not be null");
        assertEquals("Text1", field.get("name").asText(), "field.name should be 'Text1'");
        assertEquals("com.krista.fields.Text", field.get("fieldType").asText(), "field.fieldType should be 'com.krista.fields.Text'");

        LOGGER.info("✓ Test 1 PASSED");
    }

    /**
     * Test 2: Create Text Field With Constant Value
     * Validates value object with constant expression.
     * Expected structure from info_items.txt lines 42-76.
     */
    @Test
    void test_2_createTextFieldWithConstantValue() throws Exception {
        LOGGER.info("TEST 2: Create Text Field With Constant Value");

        String query = "Create a text field named Text1 with value 'Shivam'";
        JsonNode infoItems = getBuilderOutput(Collections.emptyList(), query);
        JsonNode infoItem = infoItems.get(0);

        LOGGER.info("InfoItem: {}", infoItem.toPrettyString());

        // Validate root level fields
        assertEquals("Simple", infoItem.get("infoType").asText());
        assertEquals("Add", infoItem.get("operationType").asText());
        assertFalse(infoItem.has("variable"));

        // Validate field structure
        JsonNode field = infoItem.get("field");
        assertEquals("Text1", field.get("name").asText());
        assertEquals("com.krista.fields.Text", field.get("fieldType").asText());

        // Validate value object
        JsonNode value = infoItem.get("value");
        assertNotNull(value, "value should not be null");
        assertEquals("Shivam", value.get("expression").asText());
        assertEquals("Text", value.get("yieldValue").asText());
        assertEquals("RichText", value.get("language").asText());

        LOGGER.info("✓ Test 2 PASSED");
    }

    /**
     * Test 3: Create Text Field With Context Variable Value
     * Validates value object with variable expression.
     * Expected structure from info_items.txt lines 78-112.
     */
    @Test
    void test_3_createTextFieldWithContextVariable() throws Exception {
        LOGGER.info("TEST 3: Create Text Field With Context Variable Value");

        String query = "Create a text field named Text1 with value from context variable name";
        AIContextVariable nameVar = new AIContextVariable("name", "Text", "current", new HashMap<>(), new ArrayList<>());
        JsonNode infoItems = getBuilderOutput(Arrays.asList(nameVar), query);
        JsonNode infoItem = infoItems.get(0);

        LOGGER.info("InfoItem: {}", infoItem.toPrettyString());

        // Validate root level fields
        assertEquals("Simple", infoItem.get("infoType").asText());
        assertEquals("Add", infoItem.get("operationType").asText());
        assertFalse(infoItem.has("variable"));

        // Validate field structure
        JsonNode field = infoItem.get("field");
        assertEquals("Text1", field.get("name").asText());
        assertEquals("com.krista.fields.Text", field.get("fieldType").asText());

        // Validate value object
        JsonNode value = infoItem.get("value");
        assertNotNull(value, "value should not be null");
        assertEquals("vars.inScope(\"current\").get(\"name\")", value.get("expression").asText());
        assertEquals("Text", value.get("yieldValue").asText());
        assertEquals("Variable", value.get("language").asText());

        LOGGER.info("✓ Test 3 PASSED");
    }

    /**
     * Test 4: Update Text Field With Constant Value
     * Validates Update operation with variable field and constant value.
     * Expected structure from info_items.txt lines 114-149.
     */
    @Test
    void test_4_updateTextFieldWithConstantValue() throws Exception {
        LOGGER.info("TEST 4: Update Text Field With Constant Value");

        String query = "Update Text1 field with value 'updatedValue'";
        AIContextVariable text1Var = new AIContextVariable("Text1", "Text", "current", new HashMap<>(), new ArrayList<>());
        JsonNode infoItems = getBuilderOutput(Arrays.asList(text1Var), query);
        JsonNode infoItem = infoItems.get(0);

        LOGGER.info("InfoItem: {}", infoItem.toPrettyString());

        // Validate root level fields
        assertEquals("Simple", infoItem.get("infoType").asText());
        assertEquals("Update", infoItem.get("operationType").asText());
        assertEquals("current.Text1", infoItem.get("variable").asText());

        // Validate field structure
        JsonNode field = infoItem.get("field");
        assertEquals("Text1", field.get("name").asText());
        assertEquals("com.krista.fields.Text", field.get("fieldType").asText());

        // Validate value object
        JsonNode value = infoItem.get("value");
        assertNotNull(value, "value should not be null");
        assertEquals("updatedValue", value.get("expression").asText());
        assertEquals("Text", value.get("yieldValue").asText());
        assertEquals("RichText", value.get("language").asText());

        LOGGER.info("✓ Test 4 PASSED");
    }

    /**
     * Test 5: Update Text Field With Context Variable Value
     * Validates Update operation with variable expression.
     * Expected structure from info_items.txt lines 151-186.
     */
    @Test
    void test_5_updateTextFieldWithContextVariable() throws Exception {
        LOGGER.info("TEST 5: Update Text Field With Context Variable Value");

        String query = "Update Text1 field with value from context variable name";
        AIContextVariable text1Var = new AIContextVariable("Text1", "Text", "current", new HashMap<>(), new ArrayList<>());
        AIContextVariable nameVar = new AIContextVariable("name", "Text", "current", new HashMap<>(), new ArrayList<>());
        JsonNode infoItems = getBuilderOutput(Arrays.asList(text1Var, nameVar), query);
        JsonNode infoItem = infoItems.get(0);

        LOGGER.info("InfoItem: {}", infoItem.toPrettyString());

        // Validate root level fields
        assertEquals("Simple", infoItem.get("infoType").asText());
        assertEquals("Update", infoItem.get("operationType").asText());
        assertEquals("current.Text1", infoItem.get("variable").asText());

        // Validate field structure
        JsonNode field = infoItem.get("field");
        assertEquals("Text1", field.get("name").asText());
        assertEquals("com.krista.fields.Text", field.get("fieldType").asText());

        // Validate value object
        JsonNode value = infoItem.get("value");
        assertNotNull(value, "value should not be null");
        assertEquals("vars.inScope(\"current\").get(\"name\")", value.get("expression").asText());
        assertEquals("Text", value.get("yieldValue").asText());
        assertEquals("Variable", value.get("language").asText());

        LOGGER.info("✓ Test 5 PASSED");
    }

    /**
     * Test 6: Delete Text Field
     * Validates Delete operation with variable field and no value.
     * Expected structure from info_items.txt lines 188-217.
     */
    @Test
    void test_6_deleteTextField() throws Exception {
        LOGGER.info("TEST 6: Delete Text Field");

        String query = "Delete Text1 field";
        AIContextVariable text1Var = new AIContextVariable("Text1", "Text", "current", new HashMap<>(), new ArrayList<>());
        JsonNode infoItems = getBuilderOutput(Arrays.asList(text1Var), query);
        JsonNode infoItem = infoItems.get(0);

        LOGGER.info("InfoItem: {}", infoItem.toPrettyString());

        // Validate root level fields
        assertEquals("Simple", infoItem.get("infoType").asText());
        assertEquals("Delete", infoItem.get("operationType").asText());
        assertEquals("current.Text1", infoItem.get("variable").asText());
        assertFalse(infoItem.has("value"), "value should not exist for Delete operation");

        // Validate field structure
        JsonNode field = infoItem.get("field");
        assertEquals("Text1", field.get("name").asText());
        assertEquals("com.krista.fields.Text", field.get("fieldType").asText());

        LOGGER.info("✓ Test 6 PASSED");
    }

    /**
     * Test 7: Create City Field With Value
     * Validates City field with quoted expression value.
     * Expected structure from info_items.txt lines 219-249.
     */
    @Test
    void test_7_createCityFieldWithValue() throws Exception {
        LOGGER.info("TEST 7: Create City Field With Value");

        String query = "Create a city field named city with value 'Pune'";
        JsonNode infoItems = getBuilderOutput(Collections.emptyList(), query);
        JsonNode infoItem = infoItems.get(0);

        LOGGER.info("InfoItem: {}", infoItem.toPrettyString());

        // Validate root level fields
        assertEquals("Simple", infoItem.get("infoType").asText());
        assertEquals("Add", infoItem.get("operationType").asText());
        assertFalse(infoItem.has("variable"));

        // Validate field structure
        JsonNode field = infoItem.get("field");
        assertEquals("city", field.get("name").asText());
        assertEquals("com.krista.fields.City", field.get("fieldType").asText());

        // Validate value object (City field has quoted expression)
        JsonNode value = infoItem.get("value");
        assertNotNull(value, "value should not be null");
        assertEquals("\"Pune\"", value.get("expression").asText());
        assertEquals("Text", value.get("yieldValue").asText());
        assertEquals("Constant", value.get("language").asText());

        LOGGER.info("✓ Test 7 PASSED");
    }

    /**
     * Test 8: Create Address Field Without Value
     * Validates Complex field (Address) with empty subFieldValues.
     * Expected structure from info_items.txt lines 251-277.
     */
    @Test
    void test_8_createAddressFieldWithoutValue() throws Exception {
        LOGGER.info("TEST 8: Create Address Field Without Value");

        String query = "Create an address field named Address1";
        JsonNode infoItems = getBuilderOutput(Collections.emptyList(), query);
        JsonNode infoItem = infoItems.get(0);

        LOGGER.info("InfoItem: {}", infoItem.toPrettyString());

        // Validate root level fields
        assertEquals("Complex", infoItem.get("infoType").asText());
        assertEquals("Add", infoItem.get("operationType").asText());
        assertFalse(infoItem.has("variable"));
        assertFalse(infoItem.has("value"));

        // Validate field structure
        JsonNode field = infoItem.get("field");
        assertEquals("Address1", field.get("name").asText());
        assertEquals("com.krista.fields.Address", field.get("fieldType").asText());

        // Validate subFieldValues exists but is empty
        JsonNode subFieldValues = infoItem.get("subFieldValues");
        if (subFieldValues != null && !subFieldValues.isEmpty()) {
            fail("subFieldValues should be empty for Address field without value");
        }

        LOGGER.info("✓ Test 8 PASSED");
    }

    /**
     * Test 9: Create Address Field With Constant Values
     * Validates Complex field (Address) with populated subFieldValues.
     * Expected structure from info_items.txt lines 279-343.
     */
    @Test
    void test_9_createAddressFieldWithValue() throws Exception {
        LOGGER.info("TEST 9: Create Address Field With Value");

        String query = "Create an address field named Address1 with street='streetValue', street2='street2Value', city='cityVaule', state='stateValue', postalCode='postalCodeValue', country='courntryValue'";
        JsonNode infoItems = getBuilderOutput(Collections.emptyList(), query);
        JsonNode infoItem = infoItems.get(0);

        LOGGER.info("InfoItem: {}", infoItem.toPrettyString());

        // Validate root level fields
        assertEquals("Complex", infoItem.get("infoType").asText());
        assertEquals("Add", infoItem.get("operationType").asText());
        assertFalse(infoItem.has("variable"));
        assertFalse(infoItem.has("value"));

        // Validate field structure
        JsonNode field = infoItem.get("field");
        assertEquals("Address1", field.get("name").asText());
        assertEquals("com.krista.fields.Address", field.get("fieldType").asText());

        // Validate subFieldValues
        JsonNode subFieldValues = infoItem.get("subFieldValues");
        assertNotNull(subFieldValues, "subFieldValues should not be null");
        assertFalse(subFieldValues.isEmpty(), "subFieldValues should not be empty");

        // Validate street subfield
        JsonNode street = subFieldValues.get("street");
        assertNotNull(street);
        assertEquals("\"streetValue\"", street.get("expression").asText());
        assertEquals("Text", street.get("yieldValue").asText());
        assertEquals("Constant", street.get("language").asText());

        // Validate city subfield
        JsonNode city = subFieldValues.get("city");
        assertNotNull(city);
        assertEquals("\"cityVaule\"", city.get("expression").asText());
        assertEquals("Text", city.get("yieldValue").asText());
        assertEquals("Constant", city.get("language").asText());

        LOGGER.info("✓ Test 9 PASSED");
    }

    // ========================================================================
    // CATEGORY 2: List Fields (10 tests)
    // ========================================================================

    /**
     * Test 10: Create List of simple type (Text) with multiple values at different positions.
     * <p>
     * This test validates:
     * - List field structure with Text as innerFieldType
     * - Actions array with Add operations at Beginning, End, and Fixed positions
     * - Value objects in actions (for simple types)
     * - Empty itemSubFieldValues (for simple types)
     * - itemField structure
     */
    @Test
    void test_10_createListOfTextWithValues() throws Exception {
        LOGGER.info("TEST 10: Create List of Text With Values");

        String query = "Create a list field named List1 with values 'shivam' at beginning, 'rahul' at end, and 'aniket' at position 2";
        JsonNode infoItems = getBuilderOutput(Collections.emptyList(), query);
        JsonNode infoItem = infoItems.get(0);

        LOGGER.info("InfoItem: {}", infoItem.toPrettyString());

        // Validate root level fields
        assertEquals("List", infoItem.get("infoType").asText());
        assertEquals("Add", infoItem.get("operationType").asText());
        assertFalse(infoItem.has("variable"));
        assertFalse(infoItem.has("value"));

        // Validate field structure
        JsonNode field = infoItem.get("field");
        assertEquals("List1", field.get("name").asText());
        assertEquals("com.krista.fields.List", field.get("fieldType").asText());

        // Validate field.attributes.field (nested field definition)
        JsonNode attributes = field.get("attributes");
        assertNotNull(attributes);
        JsonNode innerField = attributes.get("field");
        assertNotNull(innerField);
        assertEquals("com.krista.fields.Text", innerField.get("fieldType").asText());
        assertEquals(true, innerField.get("required").asBoolean());

        // Validate actions array
        JsonNode actions = infoItem.get("actions");
        assertNotNull(actions);
        assertTrue(actions.isArray());
        assertEquals(3, actions.size());

        // Validate action 1: Beginning
        JsonNode action1 = actions.get(0);
        assertEquals("Add", action1.get("actionType").asText());
        assertEquals("Beginning", action1.get("position").asText());

        // Index can be integer or double for Beginning position
        JsonNode indexNode1 = action1.get("index");
        if (indexNode1.isNumber()) {
            assertEquals(0, indexNode1.asInt());
        } else {
            assertEquals("1", indexNode1.asText());
        }

        JsonNode value1 = action1.get("value");
        assertNotNull(value1);
        assertEquals("shivam", value1.get("expression").asText());
        assertEquals("Text", value1.get("yieldValue").asText());
        assertEquals("RichText", value1.get("language").asText());

        JsonNode itemSubFieldValues1 = action1.get("itemSubFieldValues");
        assertNotNull(itemSubFieldValues1);
        assertTrue(itemSubFieldValues1.isEmpty());

        // Validate action 2: End (rahul)
        JsonNode action2 = actions.get(1);
        assertEquals("Add", action2.get("actionType").asText());
        assertEquals("End", action2.get("position").asText());

        // Index can be integer, double, or string for End position
        JsonNode indexNode2 = action2.get("index");
        if (indexNode2.isNumber()) {
            assertTrue(indexNode2.asInt() >= 0);
        } else {
            assertTrue(Integer.parseInt(indexNode2.asText()) >= 0);
        }

        JsonNode value2 = action2.get("value");
        assertNotNull(value2);
        assertEquals("rahul", value2.get("expression").asText());
        assertEquals("Text", value2.get("yieldValue").asText());
        assertEquals("RichText", value2.get("language").asText());

        JsonNode itemSubFieldValues2 = action2.get("itemSubFieldValues");
        assertNotNull(itemSubFieldValues2);
        assertTrue(itemSubFieldValues2.isEmpty());

        // Validate action 3: Fixed position (aniket)
        JsonNode action3 = actions.get(2);
        assertEquals("Add", action3.get("actionType").asText());
        assertEquals("Fixed", action3.get("position").asText());
        assertEquals("2", action3.get("index").asText());

        JsonNode value3 = action3.get("value");
        assertNotNull(value3);
        assertEquals("aniket", value3.get("expression").asText());
        assertEquals("Text", value3.get("yieldValue").asText());
        assertEquals("RichText", value3.get("language").asText());

        JsonNode itemSubFieldValues3 = action3.get("itemSubFieldValues");
        assertNotNull(itemSubFieldValues3);
        assertTrue(itemSubFieldValues3.isEmpty());

        // Validate itemField
        JsonNode itemField = infoItem.get("itemField");
        assertNotNull(itemField);
        assertEquals("Text", itemField.get("name").asText());
        assertEquals("com.krista.fields.Text", itemField.get("fieldType").asText());

        LOGGER.info("✓ Test 10 PASSED");
    }

    /**
     * Test 11: Update List of simple type (Text) with Remove, Add, and Replace operations.
     * <p>
     * Expected structure (from list_infoItems.txt lines 138-256):
     * - operationType: "Update"
     * - variable: "current.List1"
     * - 3 actions: Remove (NO value field), Add (has value), Replace (has value)
     * - Remove action: actionType="Remove", position="Beginning", index=0 (int), NO value field
     * - Add action: actionType="Add", position="End", index=0 (int), has value object
     * - Replace action: actionType="Replace", position="Fixed", index="2" (string), has value object
     */
    @Test
    void test_11_updateListOfTextWithMultipleActions() throws Exception {
        LOGGER.info("TEST 11: Update List of Text With Multiple Actions");

        String query = "Update list field List1: remove item at beginning, add 'varsha' at end, replace item at position 2 with 'sagar'";

        // Create context variable for the existing list
        AIContextVariable list1 = new AIContextVariable("List1", "List", "current", new HashMap<>(), new ArrayList<>());
        List<AIContextVariable> contextVariables = Collections.singletonList(list1);

        JsonNode infoItems = getBuilderOutput(contextVariables, query);
        JsonNode infoItem = infoItems.get(0);

        LOGGER.info("InfoItem: {}", infoItem.toPrettyString());

        // Validate root level fields
        assertEquals("List", infoItem.get("infoType").asText());
        assertEquals("Update", infoItem.get("operationType").asText());
        assertEquals("current.List1", infoItem.get("variable").asText());
        assertFalse(infoItem.has("value"));

        // Validate field structure
        JsonNode field = infoItem.get("field");
        assertEquals("List1", field.get("name").asText());
        assertEquals("com.krista.fields.List", field.get("fieldType").asText());

        // Validate actions array
        JsonNode actions = infoItem.get("actions");
        assertNotNull(actions);
        assertTrue(actions.isArray());
        assertEquals(3, actions.size());

        // Validate action 1: Remove at Beginning (NO value field)
        JsonNode action1 = actions.get(0);
        assertEquals("Remove", action1.get("actionType").asText());
        assertEquals("Beginning", action1.get("position").asText());

        JsonNode indexNode1 = action1.get("index");
        if (indexNode1.isNumber()) {
            assertEquals(0, indexNode1.asInt());
        } else {
            assertEquals("1", indexNode1.asText());
        }

        // CRITICAL: Remove action should NOT have value field
        assertFalse(action1.has("value"), "Remove action should not have value field");

        JsonNode itemSubFieldValues1 = action1.get("itemSubFieldValues");
        assertNotNull(itemSubFieldValues1);
        assertTrue(itemSubFieldValues1.isEmpty());

        // Validate action 2: Add at End (varsha)
        JsonNode action2 = actions.get(1);
        assertEquals("Add", action2.get("actionType").asText());
        assertEquals("End", action2.get("position").asText());

        JsonNode indexNode2 = action2.get("index");
        if (indexNode2.isNumber()) {
            assertEquals(0, indexNode2.asInt());
        } else {
            assertEquals("0", indexNode2.asText());
        }

        JsonNode value2 = action2.get("value");
        assertNotNull(value2);
        assertEquals("varsha", value2.get("expression").asText());
        assertEquals("Text", value2.get("yieldValue").asText());
        assertEquals("RichText", value2.get("language").asText());

        JsonNode itemSubFieldValues2 = action2.get("itemSubFieldValues");
        assertNotNull(itemSubFieldValues2);
        assertTrue(itemSubFieldValues2.isEmpty());

        // Validate action 3: Replace at Fixed position (sagar)
        JsonNode action3 = actions.get(2);
        assertEquals("Replace", action3.get("actionType").asText());
        assertEquals("Fixed", action3.get("position").asText());
        assertEquals("2", action3.get("index").asText());

        JsonNode value3 = action3.get("value");
        assertNotNull(value3);
        assertEquals("sagar", value3.get("expression").asText());
        assertEquals("Text", value3.get("yieldValue").asText());
        assertEquals("RichText", value3.get("language").asText());

        JsonNode itemSubFieldValues3 = action3.get("itemSubFieldValues");
        assertNotNull(itemSubFieldValues3);
        assertTrue(itemSubFieldValues3.isEmpty());

        // Validate itemField
        JsonNode itemField = infoItem.get("itemField");
        assertNotNull(itemField);
        assertEquals("Text", itemField.get("name").asText());
        assertEquals("com.krista.fields.Text", itemField.get("fieldType").asText());

        LOGGER.info("✓ Test 11 PASSED");
    }

    /**
     * Test 12: Create List of MultiField with simple fields (name, age).
     * <p>
     * Expected structure (from list_infoItems.txt lines 258-413):
     * - operationType: "Add"
     * - field.attributes.field.fieldType: "com.krista.fields.MultiField"
     * - field.attributes.field.attributes.fields: array with 2 fields (name, age)
     * - 1 action: actionType="Add", position="END" (UPPERCASE!), index="0" (STRING!)
     * - itemSubFieldValues: POPULATED with name and age values
     * - NO value field in action (values go in itemSubFieldValues for MultiField)
     */
    @Test
    void test_12_createListOfMultiFieldWithSimpleFields() throws Exception {
        LOGGER.info("TEST 12: Create List of MultiField With Simple Fields");

        String query = "Create a list field named multiFieldList where each item is a MultiField with name='shivam' and age=24";
        JsonNode infoItems = getBuilderOutput(Collections.emptyList(), query);
        JsonNode infoItem = infoItems.get(0);

        LOGGER.info("InfoItem: {}", infoItem.toPrettyString());

        // Validate root level fields
        assertEquals("List", infoItem.get("infoType").asText());
        assertEquals("Add", infoItem.get("operationType").asText());
        assertFalse(infoItem.has("variable"));
        assertFalse(infoItem.has("value"));

        // Validate field structure
        JsonNode field = infoItem.get("field");
        assertEquals("multiFieldList", field.get("name").asText());
        assertEquals("com.krista.fields.List", field.get("fieldType").asText());

        // Validate field.attributes.field (MultiField)
        JsonNode attributes = field.get("attributes");
        assertNotNull(attributes);
        JsonNode innerField = attributes.get("field");
        assertNotNull(innerField);
        assertEquals("com.krista.fields.MultiField", innerField.get("fieldType").asText());
        assertEquals(true, innerField.get("required").asBoolean());

        // Validate field.attributes.field.attributes.fields array
        JsonNode innerAttributes = innerField.get("attributes");
        assertNotNull(innerAttributes);
        JsonNode fieldsArray = innerAttributes.get("fields");
        assertNotNull(fieldsArray);
        assertTrue(fieldsArray.isArray());
        assertEquals(2, fieldsArray.size());

        // Validate name field
        JsonNode nameField = fieldsArray.get(0);
        assertEquals("name", nameField.get("name").asText());
        assertEquals("com.krista.fields.Text", nameField.get("fieldType").asText());

        // Validate age field
        JsonNode ageField = fieldsArray.get(1);
        assertEquals("age", ageField.get("name").asText());
        assertEquals("com.krista.fields.Number", ageField.get("fieldType").asText());

        // Validate actions array
        JsonNode actions = infoItem.get("actions");
        assertNotNull(actions);
        assertTrue(actions.isArray());
        assertEquals(1, actions.size());

        // Validate action
        JsonNode action = actions.get(0);
        assertEquals("Add", action.get("actionType").asText());

        // Position: Can be "END" (uppercase) or "End" (capitalized) depending on code output
        String position = action.get("position").asText();
        assertTrue(position.equals("End") || position.equals("END"),
                "Position should be 'End' or 'END', got: " + position);

        // Index: Can be "0" (string) or 0 (integer) depending on code output
        JsonNode indexNode = action.get("index");
        if (indexNode.isNumber()) {
            assertEquals(0, indexNode.asInt());
        } else {
            assertEquals("0", indexNode.asText());
        }

        // CRITICAL: For MultiField, action should NOT have value field
        assertFalse(action.has("value"), "MultiField action should not have value field");

        // Validate itemSubFieldValues (POPULATED for MultiField)
        JsonNode itemSubFieldValues = action.get("itemSubFieldValues");
        assertNotNull(itemSubFieldValues);
        assertFalse(itemSubFieldValues.isEmpty(), "itemSubFieldValues should be populated for MultiField");

        // Validate name subfield value
        JsonNode nameValue = itemSubFieldValues.get("name");
        assertNotNull(nameValue, "name subfield should exist in itemSubFieldValues");
        assertEquals("shivam", nameValue.get("expression").asText());
        assertEquals("Text", nameValue.get("yieldValue").asText());
        assertEquals("RichText", nameValue.get("language").asText());

        // Validate age subfield value
        JsonNode ageValue = itemSubFieldValues.get("age");
        assertNotNull(ageValue, "age subfield should exist in itemSubFieldValues");
        assertEquals("24", ageValue.get("expression").asText());
        assertEquals("Double", ageValue.get("yieldValue").asText());
        assertEquals("Constant", ageValue.get("language").asText());

        // Validate itemField
        JsonNode itemField = infoItem.get("itemField");
        assertNotNull(itemField);
        assertEquals("MultiField", itemField.get("name").asText());
        assertEquals("com.krista.fields.MultiField", itemField.get("fieldType").asText());

        // Validate itemField.attributes.fields array
        JsonNode itemFieldAttributes = itemField.get("attributes");
        assertNotNull(itemFieldAttributes);
        JsonNode itemFieldsArray = itemFieldAttributes.get("fields");
        assertNotNull(itemFieldsArray);
        assertTrue(itemFieldsArray.isArray());
        assertEquals(2, itemFieldsArray.size());

        LOGGER.info("✓ Test 12 PASSED");
    }

    /**
     * Test 13: Update List of MultiField with simple fields (name, age).
     * <p>
     * Expected structure (from list_infoItems.txt lines 415-603):
     * - operationType: "Update"
     * - variable: "current.multiFieldList"
     * - 3 actions: Add (Beginning), Replace (Fixed), Remove (End)
     * - Add action: position="Beginning", index=0 (int), has itemSubFieldValues (name, age)
     * - Replace action: position="Fixed", index="1" (string), has BOTH value AND itemSubFieldValues
     * - Remove action: position="End", index=0 (int), has empty itemSubFieldValues
     */
    @Test
    void test_13_updateListOfMultiFieldWithSimpleFields() throws Exception {
        LOGGER.info("TEST 13: Update List of MultiField With Simple Fields");

        String query = "Update list field multiFieldList: add item with name='ravi' and age=25 at beginning, replace item at position 1 with name='shivam' and age=20, remove item at end";

        // Create context variable for the existing list
        AIContextVariable nameField = new AIContextVariable("name", "Text", "current", new HashMap<>(), new ArrayList<>());
        AIContextVariable ageField = new AIContextVariable("age", "Number", "current", new HashMap<>(), new ArrayList<>());
        AIContextVariable multiFieldList = new AIContextVariable("multiFieldList", "List", "current", new HashMap<>(), Arrays.asList(nameField, ageField));

        List<AIContextVariable> contextVariables = Collections.singletonList(multiFieldList);

        JsonNode infoItems = getBuilderOutput(contextVariables, query);
        JsonNode infoItem = infoItems.get(0);

        LOGGER.info("InfoItem: {}", infoItem.toPrettyString());

        // Validate root level fields
        assertEquals("List", infoItem.get("infoType").asText());
        assertEquals("Update", infoItem.get("operationType").asText());
        assertEquals("current.multiFieldList", infoItem.get("variable").asText());
        assertFalse(infoItem.has("value"));

        // Validate field structure
        JsonNode field = infoItem.get("field");
        assertEquals("multiFieldList", field.get("name").asText());
        assertEquals("com.krista.fields.List", field.get("fieldType").asText());

        // Validate actions array
        JsonNode actions = infoItem.get("actions");
        assertNotNull(actions);
        assertTrue(actions.isArray());
        assertEquals(3, actions.size());

        // Find actions by type (order may vary)
        JsonNode addAction = null;
        JsonNode replaceAction = null;
        JsonNode removeAction = null;

        for (int i = 0; i < actions.size(); i++) {
            JsonNode action = actions.get(i);
            String actionType = action.get("actionType").asText();
            if ("Add".equals(actionType)) {
                addAction = action;
            } else if ("Replace".equals(actionType)) {
                replaceAction = action;
            } else if ("Remove".equals(actionType)) {
                removeAction = action;
            }
        }

        assertNotNull(addAction, "Should have Add action");
        assertNotNull(replaceAction, "Should have Replace action");
        assertNotNull(removeAction, "Should have Remove action");

        // Validate Add action: Add at Beginning (ravi, 25)
        assertEquals("Beginning", addAction.get("position").asText());

        JsonNode indexNode1 = addAction.get("index");
        if (indexNode1.isNumber()) {
            assertEquals(0, indexNode1.asInt());
        } else {
            assertEquals("0", indexNode1.asText());
        }

        // Add action should NOT have value field for MultiField
        assertFalse(addAction.has("value"), "Add action for MultiField should not have value field");

        JsonNode itemSubFieldValues1 = addAction.get("itemSubFieldValues");
        assertNotNull(itemSubFieldValues1);
        assertFalse(itemSubFieldValues1.isEmpty());

        JsonNode nameValue1 = itemSubFieldValues1.get("name");
        assertNotNull(nameValue1);
        assertEquals("ravi", nameValue1.get("expression").asText());

        JsonNode ageValue1 = itemSubFieldValues1.get("age");
        assertNotNull(ageValue1);
        assertEquals("25", ageValue1.get("expression").asText());

        // CRITICAL: Replace action has BOTH value AND itemSubFieldValues
        JsonNode value2 = replaceAction.get("value");
        assertNotNull(value2, "Replace action should have value field");
        // Value can have empty expression for MultiField replace
        assertTrue(value2.has("expression"));
        assertEquals("Map<Text, ?>", value2.get("yieldValue").asText());
        assertEquals("Variable", value2.get("language").asText());

        JsonNode itemSubFieldValues2 = replaceAction.get("itemSubFieldValues");
        assertNotNull(itemSubFieldValues2);
        assertFalse(itemSubFieldValues2.isEmpty());

        JsonNode ageValue2 = itemSubFieldValues2.get("age");
        assertNotNull(ageValue2);
        assertEquals("20", ageValue2.get("expression").asText());

        JsonNode nameValue2 = itemSubFieldValues2.get("name");
        assertNotNull(nameValue2);
        assertEquals("shivam", nameValue2.get("expression").asText());

        // Validate Remove action: Remove at End
        assertEquals("End", removeAction.get("position").asText());

        JsonNode indexNode3 = removeAction.get("index");
        if (indexNode3.isNumber()) {
            assertEquals(0, indexNode3.asInt());
        } else {
            assertEquals("0", indexNode3.asText());
        }

        // Remove action should NOT have value field
        assertFalse(removeAction.has("value"), "Remove action should not have value field");

        JsonNode itemSubFieldValues3 = removeAction.get("itemSubFieldValues");
        assertNotNull(itemSubFieldValues3);
        assertTrue(itemSubFieldValues3.isEmpty());

        // Validate itemField
        JsonNode itemField = infoItem.get("itemField");
        assertNotNull(itemField);
        assertEquals("MultiField", itemField.get("name").asText());
        assertEquals("com.krista.fields.MultiField", itemField.get("fieldType").asText());

        LOGGER.info("✓ Test 13 PASSED");
    }

    /**
     * Test 14: Update List of MultiField where MultiField contains nested List field.
     * <p>
     * Expected structure (from list_infoItems.txt lines 829-1052):
     * - operationType: "Update"
     * - variable: "current.List1"
     * - MultiField contains: "Fav Fruits" (List of Text) and "Name" (Text)
     * - itemSubFieldValues has "Fav Fruits" with list expression format: "([\"c\",\"d\",\"f\"])"
     * - field.attributes.field.attributes.fields[0] is a List field with nested structure
     */
    @Test
    void test_14_updateListOfMultiFieldWithNestedList() throws Exception {
        LOGGER.info("TEST 14: Update List of MultiField With Nested List");

        String query = "Update list field List1: add item at beginning with Fav Fruits=['c','d','f'] and Name='ravi'";

        // Create context variable for List of MultiField with nested List
        // List1 is a List whose items are MultiFields
        // Each MultiField contains: "Fav Fruits" (List of Text) and "Name" (Text)

        // Create the MultiField structure (the item type of List1)
        AIContextVariable favFruitsText = new AIContextVariable("text", "Text", "current", new HashMap<>(), new ArrayList<>());
        AIContextVariable favFruits = new AIContextVariable("Fav Fruits", "List", "current", new HashMap<>(), Collections.singletonList(favFruitsText));
        AIContextVariable name = new AIContextVariable("Name", "Text", "current", new HashMap<>(), new ArrayList<>());

        // Create metadata for the List to indicate it contains MultiField items
        Map<String, Object> listMetadata = new HashMap<>();
        listMetadata.put("itemFieldType", "MultiField");

        // Create List1 with the MultiField subfields
        AIContextVariable list1 = new AIContextVariable("List1", "List", "current", listMetadata, Arrays.asList(favFruits, name));

        List<AIContextVariable> contextVariables = Collections.singletonList(list1);

        JsonNode infoItems = getBuilderOutput(contextVariables, query);
        JsonNode infoItem = infoItems.get(0);

        LOGGER.info("InfoItem: {}", infoItem.toPrettyString());

        // Validate root level fields
        assertEquals("List", infoItem.get("infoType").asText());
        assertEquals("Update", infoItem.get("operationType").asText());
        assertEquals("current.List1", infoItem.get("variable").asText());

        // Validate field structure
        JsonNode field = infoItem.get("field");
        assertEquals("List1", field.get("name").asText());
        assertEquals("com.krista.fields.List", field.get("fieldType").asText());

        // Validate field.attributes.field.attributes.fields array
        JsonNode innerField = field.get("attributes").get("field");
        assertEquals("com.krista.fields.MultiField", innerField.get("fieldType").asText());

        JsonNode fieldsArray = innerField.get("attributes").get("fields");
        assertNotNull(fieldsArray);
        assertTrue(fieldsArray.isArray());
        assertEquals(2, fieldsArray.size());

        // Validate "Fav Fruits" field (List of Text)
        JsonNode favFruitsField = fieldsArray.get(0);
        assertEquals("Fav Fruits", favFruitsField.get("name").asText());
        assertEquals("com.krista.fields.List", favFruitsField.get("fieldType").asText());

        // Validate nested field structure for List
        JsonNode favFruitsAttributes = favFruitsField.get("attributes");
        assertNotNull(favFruitsAttributes);
        JsonNode favFruitsInnerField = favFruitsAttributes.get("field");
        assertNotNull(favFruitsInnerField);
        assertEquals("com.krista.fields.Text", favFruitsInnerField.get("fieldType").asText());

        // Validate "Name" field (Text)
        JsonNode nameField = fieldsArray.get(1);
        assertEquals("Name", nameField.get("name").asText());
        assertEquals("com.krista.fields.Text", nameField.get("fieldType").asText());

        // Validate actions array
        JsonNode actions = infoItem.get("actions");
        assertNotNull(actions);
        assertTrue(actions.isArray());
        assertEquals(1, actions.size());

        // Validate action
        JsonNode action = actions.get(0);
        assertEquals("Add", action.get("actionType").asText());
        assertEquals("Beginning", action.get("position").asText());

        JsonNode indexNode = action.get("index");
        if (indexNode.isNumber()) {
            assertEquals(0, indexNode.asInt());
        } else {
            assertEquals("0", indexNode.asText());
        }

        // Validate itemSubFieldValues
        JsonNode itemSubFieldValues = action.get("itemSubFieldValues");
        assertNotNull(itemSubFieldValues);
        assertFalse(itemSubFieldValues.isEmpty());

        // Validate "Fav Fruits" value (list expression)
        JsonNode favFruitsValue = itemSubFieldValues.get("Fav Fruits");
        assertNotNull(favFruitsValue, "Fav Fruits should exist in itemSubFieldValues");

        String expression = favFruitsValue.get("expression").asText();
        // Expression should be in list format: (["c","d","f"])
        assertTrue(expression.startsWith("(") && expression.endsWith(")"),
                "List expression should be wrapped in parentheses: " + expression);
        assertTrue(expression.contains("c") && expression.contains("d") && expression.contains("f"),
                "List expression should contain values c, d, f: " + expression);

        assertEquals("?[]", favFruitsValue.get("yieldValue").asText());
        assertEquals("Constant", favFruitsValue.get("language").asText());

        // Validate "Name" value
        JsonNode nameValue = itemSubFieldValues.get("Name");
        assertNotNull(nameValue, "Name should exist in itemSubFieldValues");
        assertEquals("ravi", nameValue.get("expression").asText());
        assertEquals("Text", nameValue.get("yieldValue").asText());
        assertEquals("RichText", nameValue.get("language").asText());

        // Validate itemField
        JsonNode itemField = infoItem.get("itemField");
        assertNotNull(itemField);
        assertEquals("MultiField", itemField.get("name").asText());
        assertEquals("com.krista.fields.MultiField", itemField.get("fieldType").asText());

        // Validate itemField has nested List structure
        JsonNode itemFieldsArray = itemField.get("attributes").get("fields");
        assertNotNull(itemFieldsArray);
        assertEquals(2, itemFieldsArray.size());

        JsonNode itemFavFruitsField = itemFieldsArray.get(0);
        assertEquals("Fav Fruits", itemFavFruitsField.get("name").asText());
        assertEquals("com.krista.fields.List", itemFavFruitsField.get("fieldType").asText());

        LOGGER.info("✓ Test 14 PASSED");
    }
}

