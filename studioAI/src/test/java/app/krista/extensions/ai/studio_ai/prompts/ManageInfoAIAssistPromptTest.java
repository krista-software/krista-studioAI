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
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Comprehensive test suite for ManageInfoAIAssistPrompt to ensure prompt changes don't break functionality.
 * Tests all critical rules, edge cases, and path construction scenarios.
 * <p>
 * These tests call the actual LLM API (OpenAI or Claude) to verify prompt behavior.
 * <p>
 * Configuration:
 * - Set USE_OPENAI = true to use OpenAI (requires API key in test.properties)
 * - Set USE_OPENAI = false to use Claude (requires API key in test.properties)
 * - Remove @Disabled annotation to run tests
 */
@Disabled
class ManageInfoAIAssistPromptTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(ManageInfoAIAssistPromptTest.class);
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    private static final TestConfiguration config = TestConfiguration.getInstance();

    // ========================================================================
    // CONFIGURATION: Choose LLM Service
    // ========================================================================
    private static final boolean USE_OPENAI = true;  // Set to false to use Claude

    private OpenAiService openAiService;
    private ClaudeService claudeService;

    @BeforeEach
    void setUp() {
        if (USE_OPENAI) {
            openAiService = new OpenAiService(config.getOpenAiApiKey());
            LOGGER.info("Using OpenAI service");
        } else {
            claudeService = new ClaudeService(config.getOpenAiApiKey());
            LOGGER.info("Using Claude service");
        }
        LOGGER.info("=".repeat(100));
    }

    /**
     * Helper method to get LLM response (works with both OpenAI and Claude)
     */
    private JsonNode getLLMResponse(List<AIContextVariable> contextVariables, String query) throws Exception {
        String systemPrompt = ManageInfoAIAssistPrompt.get(contextVariables, query, null);

        LOGGER.info("QUERY: {}", query);
        LOGGER.info("CONTEXT VARIABLES COUNT: {}", contextVariables.size());

        String llmResponse;
        if (USE_OPENAI) {
            llmResponse = openAiService.getAnswerFromOpenAi(query, systemPrompt);
            assertNotNull(llmResponse, "OpenAI response should not be null");
        } else {
            llmResponse = claudeService.getAnswerFromClaude(query, systemPrompt);
            assertNotNull(llmResponse, "Claude response should not be null");
        }

        LOGGER.info("LLM RESPONSE: {}", llmResponse);

        JsonNode llmJson = OBJECT_MAPPER.readTree(llmResponse);

        // Extract first infoItem
        JsonNode infoItems = llmJson.get("infoItems");
        assertNotNull(infoItems, "infoItems should not be null");
        assertTrue(infoItems.isArray(), "infoItems should be an array");
        assertTrue(infoItems.size() > 0, "infoItems should have at least one item");

        return infoItems.get(0);
    }

    // ========================================================================
    // CRITICAL RULE 1: Include ALL Relevant Variables in inputVariables
    // ========================================================================

    @Test
    void testRule1_AllInputVariablesIncluded_SimpleCalculation() throws Exception {
        LOGGER.info("TEST: RULE 1 - All input variables included for simple calculation");

        AIContextVariable length = new AIContextVariable("length", "Number", "current", null, new ArrayList<>());
        AIContextVariable width = new AIContextVariable("width", "Number", "current", null, new ArrayList<>());

        List<AIContextVariable> contextVariables = new ArrayList<>();
        contextVariables.add(length);
        contextVariables.add(width);

        String query = "Calculate area and perimeter of rectangle";

        JsonNode response = getLLMResponse(contextVariables, query);

        // Verify inputVariables contains BOTH length and width
        JsonNode inputVars = response.get("inputVariables");
        assertNotNull(inputVars, "inputVariables should not be null");
        assertTrue(inputVars.isArray(), "inputVariables should be an array");

        List<String> inputVarsList = new ArrayList<>();
        inputVars.forEach(node -> inputVarsList.add(node.asText()));

        assertTrue(inputVarsList.contains("length"), "Should include 'length'");
        assertTrue(inputVarsList.contains("width"), "Should include 'width'");

        LOGGER.info("✅ PASSED: All input variables included");
    }

    @Test
    void testRule1_AllInputVariablesIncluded_ComplexQuery() throws Exception {
        LOGGER.info("TEST: RULE 1 - All input variables for complex query with multiple operations");

        AIContextVariable street = new AIContextVariable("street", "Text", "current", null, new ArrayList<>());
        AIContextVariable city = new AIContextVariable("city", "Text", "current", null, new ArrayList<>());
        AIContextVariable zipCode = new AIContextVariable("zipCode", "Text", "current", null, new ArrayList<>());

        List<AIContextVariable> addressFields = new ArrayList<>();
        addressFields.add(street);
        addressFields.add(city);
        addressFields.add(zipCode);

        AIContextVariable address = new AIContextVariable("address", "MultiField", "current", null, addressFields);

        List<AIContextVariable> contextVariables = new ArrayList<>();
        contextVariables.add(address);

        String query = "Update city to New York and create a formatted full address";

        JsonNode response = getLLMResponse(contextVariables, query);

        // Verify inputVariables contains ALL address fields (street, city, zipCode)
        JsonNode inputVars = response.get("inputVariables");
        assertNotNull(inputVars, "inputVariables should not be null");

        List<String> inputVarsList = new ArrayList<>();
        inputVars.forEach(node -> inputVarsList.add(node.asText()));

        // Should include all fields needed for full address
        assertTrue(inputVarsList.stream().anyMatch(v -> v.contains("street")), "Should include street");
        assertTrue(inputVarsList.stream().anyMatch(v -> v.contains("city")), "Should include city");
        assertTrue(inputVarsList.stream().anyMatch(v -> v.contains("zipCode")), "Should include zipCode");

        LOGGER.info("✅ PASSED: All necessary input variables included for complex query");
    }

    // ========================================================================
    // CRITICAL RULE 2: Full Path Construction for Nested Fields
    // ========================================================================

    @Test
    void testRule2_PathConstruction_1Level() throws Exception {
        LOGGER.info("TEST: RULE 2 - Path construction for 1-level nesting");

        AIContextVariable length = new AIContextVariable("length", "Number", "current", null, new ArrayList<>());
        AIContextVariable width = new AIContextVariable("width", "Number", "current", null, new ArrayList<>());

        List<AIContextVariable> rectangleFields = new ArrayList<>();
        rectangleFields.add(length);
        rectangleFields.add(width);

        AIContextVariable rectangle = new AIContextVariable("rectangle", "MultiField", "current", null, rectangleFields);

        List<AIContextVariable> contextVariables = new ArrayList<>();
        contextVariables.add(rectangle);

        String query = "Calculate area using length and width";

        JsonNode response = getLLMResponse(contextVariables, query);

        // Verify inputVariables uses full paths
        JsonNode inputVars = response.get("inputVariables");
        List<String> inputVarsList = new ArrayList<>();
        inputVars.forEach(node -> inputVarsList.add(node.asText()));

        assertTrue(inputVarsList.stream().anyMatch(v -> v.equals("rectangle.length")),
                "Should use full path 'rectangle.length'");
        assertTrue(inputVarsList.stream().anyMatch(v -> v.equals("rectangle.width")),
                "Should use full path 'rectangle.width'");

        // Should NOT use just leaf names
        assertFalse(inputVarsList.contains("length"), "Should NOT use just 'length'");
        assertFalse(inputVarsList.contains("width"), "Should NOT use just 'width'");

        LOGGER.info("✅ PASSED: 1-level path construction correct");
    }

    @Test
    void testRule2_PathConstruction_2Levels() throws Exception {
        LOGGER.info("TEST: RULE 2 - Path construction for 2-level nesting");

        AIContextVariable length = new AIContextVariable("length", "Number", "current", null, new ArrayList<>());
        AIContextVariable width = new AIContextVariable("width", "Number", "current", null, new ArrayList<>());

        List<AIContextVariable> innerFields = new ArrayList<>();
        innerFields.add(length);
        innerFields.add(width);

        AIContextVariable innerMultiField = new AIContextVariable("InnerField", "MultiField", "current", null, innerFields);

        List<AIContextVariable> outerFields = new ArrayList<>();
        outerFields.add(innerMultiField);

        AIContextVariable outerMultiField = new AIContextVariable("OuterField", "MultiField", "current", null, outerFields);

        List<AIContextVariable> contextVariables = new ArrayList<>();
        contextVariables.add(outerMultiField);

        String query = "Calculate area using length and width";

        JsonNode response = getLLMResponse(contextVariables, query);

        JsonNode inputVars = response.get("inputVariables");
        List<String> inputVarsList = new ArrayList<>();
        inputVars.forEach(node -> inputVarsList.add(node.asText()));

        assertTrue(inputVarsList.stream().anyMatch(v -> v.equals("OuterField.InnerField.length")),
                "Should use full path 'OuterField.InnerField.length'");
        assertTrue(inputVarsList.stream().anyMatch(v -> v.equals("OuterField.InnerField.width")),
                "Should use full path 'OuterField.InnerField.width'");

        LOGGER.info("✅ PASSED: 2-level path construction correct");
    }

    @Test
    void testRule2_PathConstruction_3Levels() throws Exception {
        LOGGER.info("TEST: RULE 2 - Path construction for 3-level nesting");

        AIContextVariable street = new AIContextVariable("street", "Text", "current", null, new ArrayList<>());
        AIContextVariable city = new AIContextVariable("city", "Text", "current", null, new ArrayList<>());

        List<AIContextVariable> addressFields = new ArrayList<>();
        addressFields.add(street);
        addressFields.add(city);

        AIContextVariable address = new AIContextVariable("address", "MultiField", "current", null, addressFields);

        AIContextVariable name = new AIContextVariable("name", "Text", "current", null, new ArrayList<>());

        List<AIContextVariable> studentFields = new ArrayList<>();
        studentFields.add(name);
        studentFields.add(address);

        AIContextVariable student = new AIContextVariable("student", "MultiField", "current", null, studentFields);

        List<AIContextVariable> contextVariables = new ArrayList<>();
        contextVariables.add(student);

        String query = "Update city to Boston";

        JsonNode response = getLLMResponse(contextVariables, query);

        // Check predictionFieldList for Update operation
        JsonNode predictionFieldList = response.get("predictionFieldList");
        assertNotNull(predictionFieldList, "predictionFieldList should not be null");

        boolean foundUpdate = false;
        for (JsonNode pred : predictionFieldList) {
            if ("Update".equals(pred.get("operationType").asText())) {
                String varName = pred.get("variableName").asText();
                assertEquals("student.address.city", varName,
                        "Should use full path 'student.address.city'");
                foundUpdate = true;
            }
        }

        assertTrue(foundUpdate, "Should have Update operation");

        LOGGER.info("✅ PASSED: 3-level path construction correct");
    }

    @Test
    void testRule2_PathConstruction_4Levels() throws Exception {
        LOGGER.info("TEST: RULE 2 - Path construction for 4-level nesting");

        AIContextVariable street = new AIContextVariable("street", "Text", "current", null, new ArrayList<>());
        AIContextVariable city = new AIContextVariable("city", "Text", "current", null, new ArrayList<>());
        AIContextVariable zipCode = new AIContextVariable("zipCode", "Text", "current", null, new ArrayList<>());

        List<AIContextVariable> addressFields = new ArrayList<>();
        addressFields.add(street);
        addressFields.add(city);
        addressFields.add(zipCode);

        AIContextVariable address = new AIContextVariable("address", "MultiField", "current", null, addressFields);

        AIContextVariable length = new AIContextVariable("length", "Number", "current", null, new ArrayList<>());

        List<AIContextVariable> multiField1Fields = new ArrayList<>();
        multiField1Fields.add(length);
        multiField1Fields.add(address);

        AIContextVariable multiField1 = new AIContextVariable("MultiField1", "MultiField", "current", null, multiField1Fields);

        List<AIContextVariable> topLevelFields = new ArrayList<>();
        topLevelFields.add(multiField1);

        AIContextVariable multiFieldTop = new AIContextVariable("Multi field1", "MultiField", "current", null, topLevelFields);

        List<AIContextVariable> contextVariables = new ArrayList<>();
        contextVariables.add(multiFieldTop);

        String query = "Update city to Pune";

        JsonNode response = getLLMResponse(contextVariables, query);

        JsonNode predictionFieldList = response.get("predictionFieldList");
        boolean foundUpdate = false;
        for (JsonNode pred : predictionFieldList) {
            if ("Update".equals(pred.get("operationType").asText())) {
                String varName = pred.get("variableName").asText();
                assertEquals("Multi field1.MultiField1.address.city", varName,
                        "Should use full 4-level path");
                foundUpdate = true;
            }
        }

        assertTrue(foundUpdate, "Should have Update operation");

        LOGGER.info("✅ PASSED: 4-level path construction correct");
    }

    @Test
    void testRule2_PathConstruction_5Levels() throws Exception {
        LOGGER.info("TEST: RULE 2 - Path construction for 5-level nesting (edge case)");

        AIContextVariable street = new AIContextVariable("street", "Text", "current", null, new ArrayList<>());
        AIContextVariable city = new AIContextVariable("city", "Text", "current", null, new ArrayList<>());
        AIContextVariable zipCode = new AIContextVariable("zipCode", "Text", "current", null, new ArrayList<>());

        List<AIContextVariable> addressFields = new ArrayList<>();
        addressFields.add(street);
        addressFields.add(city);
        addressFields.add(zipCode);

        AIContextVariable address = new AIContextVariable("address", "MultiField", "current", null, addressFields);

        AIContextVariable customerName = new AIContextVariable("name", "Text", "current", null, new ArrayList<>());
        AIContextVariable email = new AIContextVariable("email", "Email", "current", null, new ArrayList<>());

        List<AIContextVariable> customerFields = new ArrayList<>();
        customerFields.add(customerName);
        customerFields.add(email);
        customerFields.add(address);

        AIContextVariable customer = new AIContextVariable("customer", "MultiField", "current", null, customerFields);

        AIContextVariable orderId = new AIContextVariable("orderId", "Text", "current", null, new ArrayList<>());
        AIContextVariable amount = new AIContextVariable("amount", "Number", "current", null, new ArrayList<>());

        List<AIContextVariable> orderFields = new ArrayList<>();
        orderFields.add(orderId);
        orderFields.add(amount);
        orderFields.add(customer);

        AIContextVariable order = new AIContextVariable("order", "MultiField", "current", null, orderFields);

        List<AIContextVariable> contextVariables = new ArrayList<>();
        contextVariables.add(order);

        String query = "Update zipCode to 94105";

        JsonNode response = getLLMResponse(contextVariables, query);

        JsonNode predictionFieldList = response.get("predictionFieldList");
        boolean foundUpdate = false;
        for (JsonNode pred : predictionFieldList) {
            if ("Update".equals(pred.get("operationType").asText())) {
                String varName = pred.get("variableName").asText();
                assertEquals("order.customer.address.zipCode", varName,
                        "Should use full 4-level path (order.customer.address.zipCode)");
                foundUpdate = true;
            }
        }

        assertTrue(foundUpdate, "Should have Update operation");

        LOGGER.info("✅ PASSED: 5-level path construction correct");
    }

    // ========================================================================
    // CRITICAL RULE 3: Same Path Rule for inputVariables and Update Operations
    // ========================================================================

    @Test
    void testRule3_SamePathForInputAndUpdate() throws Exception {
        LOGGER.info("TEST: RULE 3 - Same path construction for inputVariables and Update variableName");

        AIContextVariable length = new AIContextVariable("length", "Number", "current", null, new ArrayList<>());
        AIContextVariable width = new AIContextVariable("width", "Number", "current", null, new ArrayList<>());

        List<AIContextVariable> rectangleFields = new ArrayList<>();
        rectangleFields.add(length);
        rectangleFields.add(width);

        AIContextVariable rectangle = new AIContextVariable("rectangle", "MultiField", "current", null, rectangleFields);

        List<AIContextVariable> contextVariables = new ArrayList<>();
        contextVariables.add(rectangle);

        String query = "Update length by adding 5";

        JsonNode response = getLLMResponse(contextVariables, query);

        // Check inputVariables
        JsonNode inputVars = response.get("inputVariables");
        List<String> inputVarsList = new ArrayList<>();
        inputVars.forEach(node -> inputVarsList.add(node.asText()));

        // Check Update operation variableName
        JsonNode predictionFieldList = response.get("predictionFieldList");
        String updateVarName = null;
        for (JsonNode pred : predictionFieldList) {
            if ("Update".equals(pred.get("operationType").asText())) {
                updateVarName = pred.get("variableName").asText();
            }
        }

        assertNotNull(updateVarName, "Should have Update operation");

        // Both should use the same path format
        assertTrue(inputVarsList.contains("rectangle.length"), "inputVariables should have 'rectangle.length'");
        assertEquals("rectangle.length", updateVarName, "variableName should be 'rectangle.length'");

        LOGGER.info("✅ PASSED: Same path construction for input and update");
    }

    // ========================================================================
    // CRITICAL RULE 4: List Subfield Updates NOT Supported
    // ========================================================================

    @Test
    void testRule4_ListSubfieldUpdate_UpdateEntireList() throws Exception {
        LOGGER.info("TEST: RULE 4 - List subfield update should update entire List");

        AIContextVariable name = new AIContextVariable("name", "Text", "current", null, new ArrayList<>());
        AIContextVariable price = new AIContextVariable("price", "Currency", "current", null, new ArrayList<>());
        AIContextVariable quantity = new AIContextVariable("quantity", "Number", "current", null, new ArrayList<>());

        List<AIContextVariable> productFields = new ArrayList<>();
        productFields.add(name);
        productFields.add(price);
        productFields.add(quantity);

        AIContextVariable products = new AIContextVariable("products", "List", "current", null, productFields);

        List<AIContextVariable> contextVariables = new ArrayList<>();
        contextVariables.add(products);

        String query = "Increase all product prices by 10%";

        JsonNode response = getLLMResponse(contextVariables, query);

        JsonNode predictionFieldList = response.get("predictionFieldList");
        boolean foundUpdate = false;
        for (JsonNode pred : predictionFieldList) {
            if ("Update".equals(pred.get("operationType").asText())) {
                String varName = pred.get("variableName").asText();

                // Should update entire List, NOT subfield
                assertEquals("products", varName, "Should update entire List 'products', not 'products.price'");

                // Should have List structure
                String fieldType = pred.get("fieldType").asText();
                assertEquals("List", fieldType, "Should have fieldType 'List'");

                foundUpdate = true;
            }
        }

        assertTrue(foundUpdate, "Should have Update operation");

        LOGGER.info("✅ PASSED: List update targets entire List, not subfield");
    }

    @Test
    void testRule4_ListSubfieldUpdate_NoSubfieldPath() throws Exception {
        LOGGER.info("TEST: RULE 4 - List update should NOT use subfield path");

        AIContextVariable studentName = new AIContextVariable("name", "Text", "current", null, new ArrayList<>());
        AIContextVariable grade = new AIContextVariable("grade", "Number", "current", null, new ArrayList<>());

        List<AIContextVariable> studentFields = new ArrayList<>();
        studentFields.add(studentName);
        studentFields.add(grade);

        AIContextVariable students = new AIContextVariable("students", "List", "current", null, studentFields);

        List<AIContextVariable> contextVariables = new ArrayList<>();
        contextVariables.add(students);

        String query = "Update all student grades to 95";

        JsonNode response = getLLMResponse(contextVariables, query);

        JsonNode predictionFieldList = response.get("predictionFieldList");
        for (JsonNode pred : predictionFieldList) {
            if ("Update".equals(pred.get("operationType").asText())) {
                String varName = pred.get("variableName").asText();

                // Should NOT have subfield path like "students.grade"
                assertFalse(varName.contains("."), "variableName should NOT contain dot (no subfield path)");
                assertEquals("students", varName, "Should be just 'students'");
            }
        }

        LOGGER.info("✅ PASSED: List update does not use subfield path");
    }

    // ========================================================================
    // EDGE CASES: Multiple Operations
    // ========================================================================

    @Test
    void testEdgeCase_MultipleOperations_CreateAndUpdate() throws Exception {
        LOGGER.info("TEST: EDGE CASE - Multiple operations (Create and Update)");

        AIContextVariable length = new AIContextVariable("length", "Number", "current", null, new ArrayList<>());
        AIContextVariable width = new AIContextVariable("width", "Number", "current", null, new ArrayList<>());

        List<AIContextVariable> rectangleFields = new ArrayList<>();
        rectangleFields.add(length);
        rectangleFields.add(width);

        AIContextVariable rectangle = new AIContextVariable("rectangle", "MultiField", "current", null, rectangleFields);

        List<AIContextVariable> contextVariables = new ArrayList<>();
        contextVariables.add(rectangle);

        String query = "Calculate area and perimeter, then update length by adding 4";

        JsonNode response = getLLMResponse(contextVariables, query);

        JsonNode predictionFieldList = response.get("predictionFieldList");
        assertNotNull(predictionFieldList, "predictionFieldList should not be null");

        int createCount = 0;
        int updateCount = 0;

        for (JsonNode pred : predictionFieldList) {
            String opType = pred.get("operationType").asText();
            if ("Create".equals(opType)) {
                createCount++;
            } else if ("Update".equals(opType)) {
                updateCount++;
                // Verify Update uses full path
                String varName = pred.get("variableName").asText();
                assertEquals("rectangle.length", varName, "Update should use full path");
            }
        }

        assertTrue(createCount >= 2, "Should have at least 2 Create operations (area, perimeter)");
        assertEquals(1, updateCount, "Should have 1 Update operation (length)");

        LOGGER.info("✅ PASSED: Multiple operations handled correctly");
    }

    @Test
    void testEdgeCase_MultipleUpdates_DifferentLevels() throws Exception {
        LOGGER.info("TEST: EDGE CASE - Multiple updates at different nesting levels");

        AIContextVariable street = new AIContextVariable("street", "Text", "current", null, new ArrayList<>());
        AIContextVariable city = new AIContextVariable("city", "Text", "current", null, new ArrayList<>());

        List<AIContextVariable> addressFields = new ArrayList<>();
        addressFields.add(street);
        addressFields.add(city);

        AIContextVariable address = new AIContextVariable("address", "MultiField", "current", null, addressFields);

        AIContextVariable name = new AIContextVariable("name", "Text", "current", null, new ArrayList<>());
        AIContextVariable age = new AIContextVariable("age", "Number", "current", null, new ArrayList<>());

        List<AIContextVariable> studentFields = new ArrayList<>();
        studentFields.add(name);
        studentFields.add(age);
        studentFields.add(address);

        AIContextVariable student = new AIContextVariable("student", "MultiField", "current", null, studentFields);

        List<AIContextVariable> contextVariables = new ArrayList<>();
        contextVariables.add(student);

        String query = "Update name to John and update city to Boston";

        JsonNode response = getLLMResponse(contextVariables, query);

        JsonNode predictionFieldList = response.get("predictionFieldList");

        List<String> updatePaths = new ArrayList<>();
        for (JsonNode pred : predictionFieldList) {
            if ("Update".equals(pred.get("operationType").asText())) {
                updatePaths.add(pred.get("variableName").asText());
            }
        }

        // Should have 2 updates with correct paths
        assertEquals(2, updatePaths.size(), "Should have 2 Update operations");
        assertTrue(updatePaths.contains("student.name"), "Should update 'student.name'");
        assertTrue(updatePaths.contains("student.address.city"), "Should update 'student.address.city'");

        LOGGER.info("✅ PASSED: Multiple updates at different levels handled correctly");
    }

    // ========================================================================
    // EDGE CASES: Field Names with Special Characters
    // ========================================================================

    @Test
    void testEdgeCase_FieldNameWithSpaces() throws Exception {
        LOGGER.info("TEST: EDGE CASE - Field names with spaces");

        AIContextVariable length = new AIContextVariable("length", "Number", "current", null, new ArrayList<>());
        AIContextVariable width = new AIContextVariable("width", "Number", "current", null, new ArrayList<>());

        List<AIContextVariable> multiFieldFields = new ArrayList<>();
        multiFieldFields.add(length);
        multiFieldFields.add(width);

        AIContextVariable multiField = new AIContextVariable("Multi field1", "MultiField", "current", null, multiFieldFields);

        List<AIContextVariable> contextVariables = new ArrayList<>();
        contextVariables.add(multiField);

        String query = "Update length to 10";

        JsonNode response = getLLMResponse(contextVariables, query);

        JsonNode predictionFieldList = response.get("predictionFieldList");
        for (JsonNode pred : predictionFieldList) {
            if ("Update".equals(pred.get("operationType").asText())) {
                String varName = pred.get("variableName").asText();
                assertEquals("Multi field1.length", varName, "Should handle field names with spaces");
            }
        }

        LOGGER.info("✅ PASSED: Field names with spaces handled correctly");
    }

    @Test
    void testEdgeCase_FieldNameWithNumbers() throws Exception {
        LOGGER.info("TEST: EDGE CASE - Field names with numbers");

        AIContextVariable field1 = new AIContextVariable("field1", "Text", "current", null, new ArrayList<>());
        AIContextVariable field2 = new AIContextVariable("field2", "Number", "current", null, new ArrayList<>());

        List<AIContextVariable> containerFields = new ArrayList<>();
        containerFields.add(field1);
        containerFields.add(field2);

        AIContextVariable container = new AIContextVariable("Container123", "MultiField", "current", null, containerFields);

        List<AIContextVariable> contextVariables = new ArrayList<>();
        contextVariables.add(container);

        String query = "Update field1 to test";

        JsonNode response = getLLMResponse(contextVariables, query);

        JsonNode predictionFieldList = response.get("predictionFieldList");
        for (JsonNode pred : predictionFieldList) {
            if ("Update".equals(pred.get("operationType").asText())) {
                String varName = pred.get("variableName").asText();
                assertEquals("Container123.field1", varName, "Should handle field names with numbers");
            }
        }

        LOGGER.info("✅ PASSED: Field names with numbers handled correctly");
    }

    // ========================================================================
    // EDGE CASES: Empty and Null Scenarios
    // ========================================================================

    @Test
    void testEdgeCase_EmptyInputVariables_CreateOnly() throws Exception {
        LOGGER.info("TEST: EDGE CASE - Empty inputVariables for Create-only operation");

        List<AIContextVariable> contextVariables = new ArrayList<>();

        String query = "Create a variable called total with value 100";

        JsonNode response = getLLMResponse(contextVariables, query);

        // Should have empty or minimal inputVariables
        JsonNode inputVars = response.get("inputVariables");
        assertNotNull(inputVars, "inputVariables should not be null");

        // Should have Create operation
        JsonNode predictionFieldList = response.get("predictionFieldList");
        boolean foundCreate = false;
        for (JsonNode pred : predictionFieldList) {
            if ("Create".equals(pred.get("operationType").asText())) {
                foundCreate = true;
                assertNull(pred.get("variableName").asText(null), "Create should have null variableName");
            }
        }

        assertTrue(foundCreate, "Should have Create operation");

        LOGGER.info("✅ PASSED: Empty inputVariables for Create-only handled correctly");
    }

    // ========================================================================
    // EDGE CASES: Complex Field Types
    // ========================================================================

    @Test
    void testEdgeCase_FixedStructureType_Address() throws Exception {
        LOGGER.info("TEST: EDGE CASE - Fixed structure type (Address)");

        List<AIContextVariable> contextVariables = new ArrayList<>();

        String query = "Create a user address with street, city, and postal code";

        JsonNode response = getLLMResponse(contextVariables, query);

        JsonNode predictionFieldList = response.get("predictionFieldList");
        boolean foundAddress = false;
        for (JsonNode pred : predictionFieldList) {
            if ("Create".equals(pred.get("operationType").asText())) {
                String fieldType = pred.get("fieldType").asText();
                if ("Address".equals(fieldType)) {
                    foundAddress = true;
                    // Should NOT have fields array (fixed structure)
                    assertFalse(pred.has("fields"), "Address should not have fields array");
                }
            }
        }

        assertTrue(foundAddress, "Should create Address field");

        LOGGER.info("✅ PASSED: Fixed structure type (Address) handled correctly");
    }

    @Test
    void testEdgeCase_ListOfSimpleType() throws Exception {
        LOGGER.info("TEST: EDGE CASE - List of simple type");

        List<AIContextVariable> contextVariables = new ArrayList<>();

        String query = "Create a list of scores";

        JsonNode response = getLLMResponse(contextVariables, query);

        JsonNode predictionFieldList = response.get("predictionFieldList");
        boolean foundList = false;
        for (JsonNode pred : predictionFieldList) {
            if ("Create".equals(pred.get("operationType").asText())) {
                String fieldType = pred.get("fieldType").asText();
                if ("List".equals(fieldType)) {
                    foundList = true;
                    // Should have listItemType
                    assertTrue(pred.has("listItemType"), "List should have listItemType");
                    // Should NOT have listItemFields for simple type
                    assertFalse(pred.has("listItemFields"), "List of simple type should not have listItemFields");
                }
            }
        }

        assertTrue(foundList, "Should create List field");

        LOGGER.info("✅ PASSED: List of simple type handled correctly");
    }

    @Test
    void testEdgeCase_ListOfMultiField() throws Exception {
        LOGGER.info("TEST: EDGE CASE - List of MultiField");

        List<AIContextVariable> contextVariables = new ArrayList<>();

        String query = "Create a list of students with name and age";

        JsonNode response = getLLMResponse(contextVariables, query);

        JsonNode predictionFieldList = response.get("predictionFieldList");
        boolean foundList = false;
        for (JsonNode pred : predictionFieldList) {
            if ("Create".equals(pred.get("operationType").asText())) {
                String fieldType = pred.get("fieldType").asText();
                if ("List".equals(fieldType)) {
                    foundList = true;
                    // Should have listItemType = "MultiField"
                    assertEquals("MultiField", pred.get("listItemType").asText(), "Should be List of MultiField");
                    // Should have listItemFields
                    assertTrue(pred.has("listItemFields"), "List of MultiField should have listItemFields");

                    JsonNode listItemFields = pred.get("listItemFields");
                    assertTrue(listItemFields.isArray(), "listItemFields should be an array");
                    assertTrue(listItemFields.size() >= 2, "Should have at least 2 fields (name, age)");
                }
            }
        }

        assertTrue(foundList, "Should create List of MultiField");

        LOGGER.info("✅ PASSED: List of MultiField handled correctly");
    }

    @Test
    void testEdgeCase_NestedListInMultiField() throws Exception {
        LOGGER.info("TEST: EDGE CASE - Nested List inside MultiField");

        List<AIContextVariable> contextVariables = new ArrayList<>();

        String query = "Create a course with courseName and a list of studentNames";

        JsonNode response = getLLMResponse(contextVariables, query);

        JsonNode predictionFieldList = response.get("predictionFieldList");
        boolean foundMultiField = false;
        for (JsonNode pred : predictionFieldList) {
            if ("Create".equals(pred.get("operationType").asText())) {
                String fieldType = pred.get("fieldType").asText();
                if ("MultiField".equals(fieldType)) {
                    foundMultiField = true;

                    JsonNode fields = pred.get("fields");
                    assertNotNull(fields, "MultiField should have fields");

                    // Check for nested List field
                    boolean foundNestedList = false;
                    for (JsonNode field : fields) {
                        if ("List".equals(field.get("fieldType").asText())) {
                            foundNestedList = true;
                            // Nested List MUST have listItemType
                            assertTrue(field.has("listItemType"), "Nested List must have listItemType");
                        }
                    }

                    assertTrue(foundNestedList, "Should have nested List field");
                }
            }
        }

        assertTrue(foundMultiField, "Should create MultiField with nested List");

        LOGGER.info("✅ PASSED: Nested List inside MultiField handled correctly");
    }

    // ========================================================================
    // EDGE CASES: Boundary Conditions
    // ========================================================================

    @Test
    void testEdgeCase_VeryDeepNesting_6Levels() throws Exception {
        LOGGER.info("TEST: EDGE CASE - Very deep nesting (6 levels)");

        // Build: level1.level2.level3.level4.level5.field
        AIContextVariable field = new AIContextVariable("field", "Text", "current", null, new ArrayList<>());

        List<AIContextVariable> level5Fields = new ArrayList<>();
        level5Fields.add(field);
        AIContextVariable level5 = new AIContextVariable("level5", "MultiField", "current", null, level5Fields);

        List<AIContextVariable> level4Fields = new ArrayList<>();
        level4Fields.add(level5);
        AIContextVariable level4 = new AIContextVariable("level4", "MultiField", "current", null, level4Fields);

        List<AIContextVariable> level3Fields = new ArrayList<>();
        level3Fields.add(level4);
        AIContextVariable level3 = new AIContextVariable("level3", "MultiField", "current", null, level3Fields);

        List<AIContextVariable> level2Fields = new ArrayList<>();
        level2Fields.add(level3);
        AIContextVariable level2 = new AIContextVariable("level2", "MultiField", "current", null, level2Fields);

        List<AIContextVariable> level1Fields = new ArrayList<>();
        level1Fields.add(level2);
        AIContextVariable level1 = new AIContextVariable("level1", "MultiField", "current", null, level1Fields);

        List<AIContextVariable> contextVariables = new ArrayList<>();
        contextVariables.add(level1);

        String query = "Update field to test";

        JsonNode response = getLLMResponse(contextVariables, query);

        JsonNode predictionFieldList = response.get("predictionFieldList");
        for (JsonNode pred : predictionFieldList) {
            if ("Update".equals(pred.get("operationType").asText())) {
                String varName = pred.get("variableName").asText();
                assertEquals("level1.level2.level3.level4.level5.field", varName,
                        "Should construct full 6-level path");
            }
        }

        LOGGER.info("✅ PASSED: Very deep nesting (6 levels) handled correctly");
    }

    @Test
    void testEdgeCase_MultipleSiblingsAtSameLevel() throws Exception {
        LOGGER.info("TEST: EDGE CASE - Multiple sibling fields at same level");

        AIContextVariable field1 = new AIContextVariable("field1", "Text", "current", null, new ArrayList<>());
        AIContextVariable field2 = new AIContextVariable("field2", "Text", "current", null, new ArrayList<>());
        AIContextVariable field3 = new AIContextVariable("field3", "Text", "current", null, new ArrayList<>());

        List<AIContextVariable> containerFields = new ArrayList<>();
        containerFields.add(field1);
        containerFields.add(field2);
        containerFields.add(field3);

        AIContextVariable container = new AIContextVariable("container", "MultiField", "current", null, containerFields);

        List<AIContextVariable> contextVariables = new ArrayList<>();
        contextVariables.add(container);

        String query = "Update field1 to A, field2 to B, and field3 to C";

        JsonNode response = getLLMResponse(contextVariables, query);

        JsonNode predictionFieldList = response.get("predictionFieldList");

        List<String> updatePaths = new ArrayList<>();
        for (JsonNode pred : predictionFieldList) {
            if ("Update".equals(pred.get("operationType").asText())) {
                updatePaths.add(pred.get("variableName").asText());
            }
        }

        // Should have 3 updates with correct paths
        assertEquals(3, updatePaths.size(), "Should have 3 Update operations");
        assertTrue(updatePaths.contains("container.field1"), "Should update 'container.field1'");
        assertTrue(updatePaths.contains("container.field2"), "Should update 'container.field2'");
        assertTrue(updatePaths.contains("container.field3"), "Should update 'container.field3'");

        LOGGER.info("✅ PASSED: Multiple sibling fields handled correctly");
    }

    // ========================================================================
    // EDGE CASES: List Update Variations
    // ========================================================================

    @Test
    void testEdgeCase_ListUpdate_WithFilter() throws Exception {
        LOGGER.info("TEST: EDGE CASE - List update with filter condition");

        AIContextVariable name = new AIContextVariable("name", "Text", "current", null, new ArrayList<>());
        AIContextVariable active = new AIContextVariable("active", "Switch", "current", null, new ArrayList<>());

        List<AIContextVariable> itemFields = new ArrayList<>();
        itemFields.add(name);
        itemFields.add(active);

        AIContextVariable items = new AIContextVariable("items", "List", "current", null, itemFields);

        List<AIContextVariable> contextVariables = new ArrayList<>();
        contextVariables.add(items);

        String query = "Update all active items to inactive";

        JsonNode response = getLLMResponse(contextVariables, query);

        JsonNode predictionFieldList = response.get("predictionFieldList");
        for (JsonNode pred : predictionFieldList) {
            if ("Update".equals(pred.get("operationType").asText())) {
                String varName = pred.get("variableName").asText();
                // Should update entire List, not subfield
                assertEquals("items", varName, "Should update entire List 'items'");

                // Instruction should mention the filter
                String instruction = pred.get("instruction").asText();
                assertTrue(instruction.toLowerCase().contains("active"),
                        "Instruction should mention filter condition");
            }
        }

        LOGGER.info("✅ PASSED: List update with filter handled correctly");
    }

    @Test
    void testEdgeCase_NestedListUpdate() throws Exception {
        LOGGER.info("TEST: EDGE CASE - Update nested List inside MultiField");

        AIContextVariable studentName = new AIContextVariable("studentName", "Text", "current", null, new ArrayList<>());

        List<AIContextVariable> studentFields = new ArrayList<>();
        studentFields.add(studentName);

        AIContextVariable students = new AIContextVariable("students", "List", "current", null, studentFields);

        AIContextVariable courseName = new AIContextVariable("courseName", "Text", "current", null, new ArrayList<>());

        List<AIContextVariable> courseFields = new ArrayList<>();
        courseFields.add(courseName);
        courseFields.add(students);

        AIContextVariable course = new AIContextVariable("course", "MultiField", "current", null, courseFields);

        List<AIContextVariable> contextVariables = new ArrayList<>();
        contextVariables.add(course);

        String query = "Add a new student to the students list";

        JsonNode response = getLLMResponse(contextVariables, query);

        JsonNode predictionFieldList = response.get("predictionFieldList");
        for (JsonNode pred : predictionFieldList) {
            if ("Update".equals(pred.get("operationType").asText())) {
                String varName = pred.get("variableName").asText();
                // Should update the List, with parent path
                assertEquals("course.students", varName, "Should update 'course.students' (not subfield)");
            }
        }

        LOGGER.info("✅ PASSED: Nested List update handled correctly");
    }

    // ========================================================================
    // SUMMARY TEST: All Rules Combined
    // ========================================================================

    @Test
    void testAllRules_ComplexScenario() throws Exception {
        LOGGER.info("TEST: ALL RULES - Complex scenario combining all rules");

        // Build complex structure: order.customer.address.city (4 levels)
        AIContextVariable street = new AIContextVariable("street", "Text", "current", null, new ArrayList<>());
        AIContextVariable city = new AIContextVariable("city", "Text", "current", null, new ArrayList<>());
        AIContextVariable zipCode = new AIContextVariable("zipCode", "Text", "current", null, new ArrayList<>());

        List<AIContextVariable> addressFields = new ArrayList<>();
        addressFields.add(street);
        addressFields.add(city);
        addressFields.add(zipCode);

        AIContextVariable address = new AIContextVariable("address", "MultiField", "current", null, addressFields);

        AIContextVariable customerName = new AIContextVariable("name", "Text", "current", null, new ArrayList<>());
        AIContextVariable email = new AIContextVariable("email", "Email", "current", null, new ArrayList<>());

        List<AIContextVariable> customerFields = new ArrayList<>();
        customerFields.add(customerName);
        customerFields.add(email);
        customerFields.add(address);

        AIContextVariable customer = new AIContextVariable("customer", "MultiField", "current", null, customerFields);

        AIContextVariable orderId = new AIContextVariable("orderId", "Text", "current", null, new ArrayList<>());
        AIContextVariable amount = new AIContextVariable("amount", "Number", "current", null, new ArrayList<>());

        List<AIContextVariable> orderFields = new ArrayList<>();
        orderFields.add(orderId);
        orderFields.add(amount);
        orderFields.add(customer);

        AIContextVariable order = new AIContextVariable("order", "MultiField", "current", null, orderFields);

        List<AIContextVariable> contextVariables = new ArrayList<>();
        contextVariables.add(order);

        String query = "Update city to San Francisco, calculate shipping cost as 10% of amount, and update email to newemail@example.com";

        JsonNode response = getLLMResponse(contextVariables, query);

        // RULE 1: All input variables included
        JsonNode inputVars = response.get("inputVariables");
        List<String> inputVarsList = new ArrayList<>();
        inputVars.forEach(node -> inputVarsList.add(node.asText()));
        assertTrue(inputVarsList.stream().anyMatch(v -> v.contains("amount")), "Should include amount");

        // RULE 2 & 3: Full path construction for nested fields
        JsonNode predictionFieldList = response.get("predictionFieldList");

        boolean foundCityUpdate = false;
        boolean foundEmailUpdate = false;
        boolean foundShippingCreate = false;

        for (JsonNode pred : predictionFieldList) {
            String opType = pred.get("operationType").asText();

            if ("Update".equals(opType)) {
                String varName = pred.get("variableName").asText();

                if (varName.contains("city")) {
                    foundCityUpdate = true;
                    assertEquals("order.customer.address.city", varName, "City update should use full 4-level path");
                }

                if (varName.contains("email")) {
                    foundEmailUpdate = true;
                    assertEquals("order.customer.email", varName, "Email update should use full 3-level path");
                }
            }

            if ("Create".equals(opType)) {
                String fieldName = pred.get("fieldName").asText();
                if (fieldName.toLowerCase().contains("shipping")) {
                    foundShippingCreate = true;
                }
            }
        }

        assertTrue(foundCityUpdate, "Should have city update");
        assertTrue(foundEmailUpdate, "Should have email update");
        assertTrue(foundShippingCreate, "Should have shipping cost create");

        LOGGER.info("✅ PASSED: Complex scenario with all rules verified");
    }
}


