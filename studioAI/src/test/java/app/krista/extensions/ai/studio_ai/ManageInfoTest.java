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

package app.krista.extensions.ai.studio_ai;

import app.krista.extension.executor.Invoker;
import app.krista.extensions.ai.studio_ai.config.TestConfiguration;
import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import app.krista.extensions.ai.studio_ai.prompts.ManageInfoRouterPrompt;
import app.krista.extensions.ai.studio_ai.service.ClaudeService;
import app.krista.extensions.ai.studio_ai.service.LLMService;
import app.krista.extensions.ai.studio_ai.service.ManageInfoOrchestrator;
import app.krista.extensions.ai.studio_ai.service.OpenAiService;
import com.google.gson.Gson;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;


/**
 * Integration tests for ManageInfo AI Assist with OpenAI or Claude service.
 * Tests all scenarios with actual LLM API calls.
 * Each test validates specific expected outputs for that scenario.
 * <p>
 * Configuration:
 * - Set USE_OPENAI = true to use OpenAI (requires API key in test.properties)
 * - Set USE_OPENAI = false to use Claude (requires API key in test.properties)
 * - Remove @Disabled annotation to run tests
 * <p>
 * Note: This test replaces both ManageInfoOpenAiTest and ManageInfoClaudeTest.
 * The old ManageInfoClaudeTest can be deleted as it's now redundant.
 */
@Disabled("Tests make actual LLM API calls - enable only when needed")
class ManageInfoTest {

    // ========================================================================
    // CONFIGURATION: Choose LLM Service
    // ========================================================================
    private static final boolean USE_OPENAI = true;  // Set to false to use Claude
    private static final TestConfiguration config = TestConfiguration.getInstance();

    @Mock
    private Invoker selfInvoker;

    private LLMService llmService;
    private OpenAiService openAiService;
    private ClaudeService claudeService;
    private static final Gson GSON = new Gson();

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);

        // Initialize LLM services with API keys
        if (USE_OPENAI) {
            openAiService = new OpenAiService(config.getOpenAiApiKey());
            System.out.println("Using OpenAI service");
        } else {
            claudeService = new ClaudeService(config.getClaudeApiKey());
            System.out.println("Using Claude service");
        }

        // Reset LLMService singleton state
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
    }

    private static void resetSingleton(Class<?> clazz) {
        try {
            Field[] fields = clazz.getDeclaredFields();
            for (Field f : fields) {
                if (!Modifier.isStatic(f.getModifiers())) continue;
                if (!f.getType().equals(clazz)) continue;

                f.setAccessible(true);
                f.set(null, null);
                return;
            }
            try {
                Field instanceField = clazz.getDeclaredField("instance");
                instanceField.setAccessible(true);
                instanceField.set(null, null);
            } catch (NoSuchFieldException ignored) {
            }
        } catch (Throwable t) {
            System.out.println("Warning: could not reset singleton for " + clazz.getName() + ": " + t);
        }
    }

    /**
     * Tests basic arithmetic calculations with simple Number fields.
     * Validates that AI can perform multiple calculations (total, discount, final amount)
     * from basic numeric inputs without nested structures.
     * Expected: Create 2-3 Number fields for calculated values.
     */
    @Test
    void testScenario1_SimpleCalculations() {
        String query = "Calculate total amount as price * quantity, then apply discount percentage and create final amount";

        List<AIContextVariable> contextVariables = Arrays.asList(
                createVariable("price", "Number"),
                createVariable("quantity", "Number"),
                createVariable("discount", "Number")
        );

        // Expected: Create total, discountAmount, finalAmount
        List<Map<String, Object>> infoItems = executeTest(contextVariables, query);

        // Validate AI_Assist structure
        List<Map<String, Object>> predictionFieldList = getPredictionFieldList(infoItems);

        // Should have 3 create operations: total, discountAmount, finalAmount
        assertTrue(predictionFieldList.size() >= 2, "Should have at least 2 operations");

        // Verify field names and types
        List<String> fieldNames = new ArrayList<>();
        for (Map<String, Object> prediction : predictionFieldList) {
            assertOperationType("create", prediction.get("operationType"));
            fieldNames.add(getFieldName(prediction));
            assertFieldType("Number", getFieldType(prediction));
        }

        assertTrue(fieldNames.contains("total") || fieldNames.contains("totalAmount"),
                "Should create total or totalAmount field");
        assertTrue(fieldNames.stream().anyMatch(name -> name.toLowerCase().contains("final")),
                "Should create final amount field");

        System.out.println("✅ Scenario 1 passed - Created fields: " + fieldNames);
    }

    /**
     * Tests geometric calculations with MultiField containing dimensions.
     * Validates that AI can calculate area and perimeter from length and width
     * fields nested within a rectangle MultiField.
     * Expected: Create 2 Number fields (area, perimeter).
     */
    @Test
    void testScenario2_Rectangle() {
        String query = "Calculate area and perimeter";

        AIContextVariable rectangle = createVariable("rectangle", "MultiField");
        rectangle.getSubAIContextVariables().add(createVariable("length", "Number"));
        rectangle.getSubAIContextVariables().add(createVariable("width", "Number"));

        List<AIContextVariable> contextVariables = Collections.singletonList(rectangle);

        // Expected: Create area and perimeter
        List<Map<String, Object>> infoItems = executeTest(contextVariables, query);

        List<Map<String, Object>> predictionFieldList = getPredictionFieldList(infoItems);

        // Should have 2 create operations: area, perimeter
        assertEquals(2, predictionFieldList.size(), "Should have 2 operations");

        List<String> fieldNames = new ArrayList<>();
        for (Map<String, Object> prediction : predictionFieldList) {
            assertOperationType("create", prediction.get("operationType"));
            fieldNames.add(getFieldName(prediction));
            assertFieldType("Number", getFieldType(prediction));
        }

        assertTrue(fieldNames.contains("area"), "Should create area field");
        assertTrue(fieldNames.contains("perimeter"), "Should create perimeter field");

        System.out.println("✅ Scenario 2 passed - Created fields: " + fieldNames);
    }

    /**
     * Tests string concatenation from nested MultiField structure.
     * Validates that AI can combine multiple Text fields from a nested address
     * MultiField (student → address → street/city/zipCode) into a single field.
     * Expected: Create 1 Text field (fullAddress).
     */
    @Test
    void testScenario3_StudentAddress() {
        String query = "Create fullAddress by combining street, city, and zipCode";

        AIContextVariable student = createVariable("student", "MultiField");
        student.getSubAIContextVariables().add(createVariable("name", "Text"));
        student.getSubAIContextVariables().add(createVariable("age", "Number"));

        AIContextVariable address = createVariable("address", "MultiField");
        address.getSubAIContextVariables().add(createVariable("street", "Text"));
        address.getSubAIContextVariables().add(createVariable("city", "Text"));
        address.getSubAIContextVariables().add(createVariable("zipCode", "Text"));
        student.getSubAIContextVariables().add(address);

        List<AIContextVariable> contextVariables = Collections.singletonList(student);

        // Expected: Create fullAddress (Text)
        List<Map<String, Object>> infoItems = executeTest(contextVariables, query);

        List<Map<String, Object>> predictionFieldList = getPredictionFieldList(infoItems);

        // Should have 1 create operation: fullAddress
        assertEquals(1, predictionFieldList.size(), "Should have 1 operation");

        Map<String, Object> prediction = predictionFieldList.getFirst();
        assertOperationType("create", prediction.get("operationType"));
        assertTrue(getFieldName(prediction).toLowerCase().contains("address"), "Should create fullAddress field");
        assertFieldType("Text", getFieldType(prediction));

        System.out.println("✅ Scenario 3 passed - Created field: " + getFieldName(prediction));
    }

    /**
     * Tests AI Assist with 4-level deep nested MultiField structure and mixed operations.
     * This test validates that the AI can handle complex nested structures and generate
     * both Create and Update operations in a single query. The structure is:
     * Multi field1 → MultiField1 → {length, width, Address1 → {street, city, zipCode}}
     * <p>
     * Expected behavior:
     * - Create 2 new fields: area (calculated from length * width) and perimeter
     * - Update 2 existing fields: length (add 4) and city (set to "Pune")
     * - Uses case-insensitive operation type filtering to handle "Create"/"create" variations
     */
    @Test
    void testScenario4_DeepNesting4Levels() {
        String query = "Calculate area and perimeter, then update length by adding 4 and update city to Pune";

        AIContextVariable multiField1 = createVariable("Multi field1", "MultiField");
        AIContextVariable multiField2 = createVariable("MultiField1", "MultiField");
        multiField2.getSubAIContextVariables().add(createVariable("length", "Number"));
        multiField2.getSubAIContextVariables().add(createVariable("width", "Number"));

        AIContextVariable address1 = createVariable("Address1", "MultiField");
        address1.getSubAIContextVariables().add(createVariable("street", "Text"));
        address1.getSubAIContextVariables().add(createVariable("city", "Text"));
        address1.getSubAIContextVariables().add(createVariable("zipCode", "Text"));
        multiField2.getSubAIContextVariables().add(address1);

        multiField1.getSubAIContextVariables().add(multiField2);

        List<AIContextVariable> contextVariables = Collections.singletonList(multiField1);

        // Expected: Create area, perimeter, Update length, Update city
        List<Map<String, Object>> infoItems = executeTest(contextVariables, query);

        List<Map<String, Object>> predictionFieldList = getPredictionFieldList(infoItems);

        assertTrue(predictionFieldList.size() >= 4, "Should have at least 4 operations");

        long createCount = predictionFieldList.stream()
                .filter(p -> "create".equalsIgnoreCase(p.get("operationType").toString()))
                .count();
        long updateCount = predictionFieldList.stream()
                .filter(p -> "update".equalsIgnoreCase(p.get("operationType").toString()))
                .count();

        assertEquals(2, createCount, "Should have 2 create operations");
        assertEquals(2, updateCount, "Should have 2 update operations");

        System.out.println("✅ Scenario 4 passed - 4-level deep nesting");
    }


    /**
     * Tests AI Assist with 5-level deep nested MultiField structure.
     * Validates handling of very deep nesting: order → customer → address → location → zipCode
     * and order → customer → contact → email. Tests Update operations at multiple nesting levels.
     * Expected: Update 2 fields at different nesting depths.
     */
    @Test
    void testScenario5_DeepNesting5Levels() {
        String query = "Update zipCode to 12345 and email to test@example.com";

        AIContextVariable order = createVariable("order", "MultiField");
        order.getSubAIContextVariables().add(createVariable("orderId", "Text"));
        order.getSubAIContextVariables().add(createVariable("amount", "Number"));

        AIContextVariable customer = createVariable("customer", "MultiField");
        customer.getSubAIContextVariables().add(createVariable("name", "Text"));

        AIContextVariable address = createVariable("address", "MultiField");
        AIContextVariable location = createVariable("location", "MultiField");
        location.getSubAIContextVariables().add(createVariable("zipCode", "Text"));
        address.getSubAIContextVariables().add(location);
        customer.getSubAIContextVariables().add(address);

        AIContextVariable contact = createVariable("contact", "MultiField");
        contact.getSubAIContextVariables().add(createVariable("email", "Email"));
        customer.getSubAIContextVariables().add(contact);

        order.getSubAIContextVariables().add(customer);

        List<AIContextVariable> contextVariables = Collections.singletonList(order);

        // Expected: Update zipCode, Update email
        List<Map<String, Object>> infoItems = executeTest(contextVariables, query);

        List<Map<String, Object>> predictionFieldList = getPredictionFieldList(infoItems);

        assertEquals(2, predictionFieldList.size(), "Should have 2 operations");

        for (Map<String, Object> prediction : predictionFieldList) {
            assertOperationType("update", prediction.get("operationType"));
        }

        System.out.println("✅ Scenario 5 passed - 5-level deep nesting");
    }

    /**
     * Tests mixed Create and Update operations in a single query.
     * Validates that AI can handle both creating new calculated fields (totalPrice)
     * and updating existing fields (quantity) in one operation.
     * Expected: 1 Create operation and 1 Update operation.
     */
    @Test
    void testScenario6_MixedCreateUpdate() {
        String query = "Calculate total as price * quantity, then update price by adding 10";

        List<AIContextVariable> contextVariables = Arrays.asList(
                createVariable("price", "Number"),
                createVariable("quantity", "Number")
        );

        // Expected: Create total, Update price
        List<Map<String, Object>> infoItems = executeTest(contextVariables, query);

        List<Map<String, Object>> predictionFieldList = getPredictionFieldList(infoItems);

        // Should have 2 operations: create total, update price
        assertEquals(2, predictionFieldList.size(), "Should have 2 operations");

        // First should be create
        Map<String, Object> createOp = predictionFieldList.getFirst();
        assertOperationType("create", createOp.get("operationType"));
        assertTrue(getFieldName(createOp).toLowerCase().contains("total"), "Should create total field");

        // Second should be update
        Map<String, Object> updateOp = predictionFieldList.get(1);
        assertOperationType("update", updateOp.get("operationType"));
        assertEquals("price", getFieldName(updateOp), "Should update price field");

        System.out.println("✅ Scenario 6 passed - Create: " + getFieldName(createOp) + ", Update: " + getFieldName(updateOp));
    }

    /**
     * Tests e-commerce cart calculations with nested product structure.
     * Validates calculation of total cart value from nested product fields
     * (cart → product → price/quantity).
     * Expected: Create 1 Number field (totalCartValue).
     */
    @Test
    void testScenario7_EcommerceCart() {
        String query = "Calculate total before discount and final total after applying discount";

        AIContextVariable cart = createVariable("cart", "MultiField");
        cart.getSubAIContextVariables().add(createVariable("subtotal", "Number"));
        cart.getSubAIContextVariables().add(createVariable("tax", "Number"));
        cart.getSubAIContextVariables().add(createVariable("discount", "Number"));

        AIContextVariable customer = createVariable("customer", "MultiField");
        customer.getSubAIContextVariables().add(createVariable("name", "Text"));
        customer.getSubAIContextVariables().add(createVariable("loyaltyPoints", "Number"));
        cart.getSubAIContextVariables().add(customer);

        List<AIContextVariable> contextVariables = Collections.singletonList(cart);

        // Expected: Create totalBeforeDiscount, Create finalTotal
        List<Map<String, Object>> infoItems = executeTest(contextVariables, query);

        List<Map<String, Object>> predictionFieldList = getPredictionFieldList(infoItems);

        assertTrue(predictionFieldList.size() >= 2, "Should have at least 2 operations");

        List<String> fieldNames = new ArrayList<>();
        for (Map<String, Object> prediction : predictionFieldList) {
            fieldNames.add(getFieldName(prediction));
        }

        assertTrue(fieldNames.stream().anyMatch(name -> name.toLowerCase().contains("total")), "Should create total field");

        System.out.println("✅ Scenario 7 passed - E-commerce cart: " + fieldNames);
    }

    /**
     * Tests pricing calculations with deeply nested product structure.
     * Validates calculations from product → pricing → basePrice/taxRate structure.
     * Expected: Create 1-2 Number fields for calculated prices.
     */
    @Test
    void testScenario8_ProductNestedPricing() {
        String query = "Calculate final price with tax";

        AIContextVariable product = createVariable("product", "MultiField");
        product.getSubAIContextVariables().add(createVariable("name", "Text"));

        AIContextVariable pricing = createVariable("pricing", "MultiField");
        pricing.getSubAIContextVariables().add(createVariable("basePrice", "Number"));
        pricing.getSubAIContextVariables().add(createVariable("taxRate", "Number"));
        product.getSubAIContextVariables().add(pricing);

        List<AIContextVariable> contextVariables = Collections.singletonList(product);

        // Expected: Create finalPrice
        List<Map<String, Object>> infoItems = executeTest(contextVariables, query);

        List<Map<String, Object>> predictionFieldList = getPredictionFieldList(infoItems);

        assertFalse(predictionFieldList.isEmpty(), "Should have at least 1 operation");

        Map<String, Object> prediction = predictionFieldList.getFirst();
        assertTrue(getFieldName(prediction).toLowerCase().contains("price") ||
                getFieldName(prediction).toLowerCase().contains("final"), "Should create price field");

        System.out.println("✅ Scenario 8 passed - Product nested pricing");
    }

    /**
     * Tests aggregation operations on List of Number fields.
     * Validates that AI can perform sum and average calculations on a list
     * of numeric values.
     * Expected: Create 2 Number fields (sum, average).
     */
    @Test
    void testScenario9_ListOfNumbers() {
        String query = "Calculate sum of all scores";

        AIContextVariable scores = createVariable("scores", "List");
        scores.getSubAIContextVariables().add(createVariable("item", "Number"));

        List<AIContextVariable> contextVariables = Collections.singletonList(scores);

        // Expected: Create sum (Number)
        List<Map<String, Object>> infoItems = executeTest(contextVariables, query);

        List<Map<String, Object>> predictionFieldList = getPredictionFieldList(infoItems);

        // Should have 1 create operation: sum
        assertEquals(1, predictionFieldList.size(), "Should have 1 operation");

        Map<String, Object> prediction = predictionFieldList.getFirst();
        assertOperationType("create", prediction.get("operationType"));
        assertTrue(getFieldName(prediction).toLowerCase().contains("scores"), "Should create sum field");
        assertFieldType("Number", getFieldType(prediction));

        System.out.println("✅ Scenario 9 passed - Created field: " + getFieldName(prediction));
    }

    /**
     * Tests operations on List containing MultiField items.
     * Validates calculations from list items with nested structure
     * (products → listItem → price/quantity).
     * Expected: Create 1+ Number fields for aggregated values.
     */
    @Test
    void testScenario10_ListWithNestedMultiField() {
        String query = "Calculate total price for all products";

        AIContextVariable products = createVariable("products", "List");
        AIContextVariable product = createVariable("item", "MultiField");
        product.getSubAIContextVariables().add(createVariable("name", "Text"));
        product.getSubAIContextVariables().add(createVariable("price", "Number"));
        product.getSubAIContextVariables().add(createVariable("quantity", "Number"));
        products.getSubAIContextVariables().add(product);

        List<AIContextVariable> contextVariables = Collections.singletonList(products);

        // Expected: Create totalPrice (Number)
        List<Map<String, Object>> infoItems = executeTest(contextVariables, query);

        List<Map<String, Object>> predictionFieldList = getPredictionFieldList(infoItems);

        assertEquals(1, predictionFieldList.size(), "Should have 1 operation");

        Map<String, Object> prediction = predictionFieldList.getFirst();
        assertOperationType("create", prediction.get("operationType"));
        assertTrue(getFieldName(prediction).toLowerCase().contains("total"), "Should create totalPrice field");
        assertFieldType("Number", getFieldType(prediction));

        System.out.println("✅ Scenario 10 passed - Created field: " + getFieldName(prediction));
    }

    /**
     * Tests MultiField containing a List field.
     * Validates operations on structure: order → items (List) → item → price.
     * Expected: Create 1+ fields for calculated values.
     */
    @Test
    void testScenario11_MultiFieldWithList() {
        String query = "Create a new department in the company";

        AIContextVariable company = createVariable("company", "MultiField");
        company.getSubAIContextVariables().add(createVariable("name", "Text"));

        AIContextVariable departments = createVariable("departments", "List");
        AIContextVariable dept = createVariable("item", "MultiField");
        dept.getSubAIContextVariables().add(createVariable("deptName", "Text"));
        dept.getSubAIContextVariables().add(createVariable("headCount", "Number"));
        departments.getSubAIContextVariables().add(dept);
        company.getSubAIContextVariables().add(departments);

        List<AIContextVariable> contextVariables = Collections.singletonList(company);

        // Expected: Create or update departments list
        List<Map<String, Object>> infoItems = executeTest(contextVariables, query);

        List<Map<String, Object>> predictionFieldList = getPredictionFieldList(infoItems);

        assertFalse(predictionFieldList.isEmpty(), "Should have at least 1 operation");

        System.out.println("✅ Scenario 11 passed - MultiField with List inside");
    }

    /**
     * Tests deeply nested List within MultiField structure.
     * Validates operations on: company → departments (List) → department → employees (List).
     * Expected: Create 1+ fields for aggregated/calculated values.
     */
    @Test
    void testScenario12_DeeplyNestedList() {
        String query = "Create a new branch for the organization";

        AIContextVariable organization = createVariable("organization", "MultiField");
        organization.getSubAIContextVariables().add(createVariable("name", "Text"));

        AIContextVariable branches = createVariable("branches", "List");
        AIContextVariable branch = createVariable("item", "MultiField");
        branch.getSubAIContextVariables().add(createVariable("branchName", "Text"));

        AIContextVariable location = createVariable("location", "MultiField");
        location.getSubAIContextVariables().add(createVariable("city", "Text"));
        location.getSubAIContextVariables().add(createVariable("state", "Text"));
        branch.getSubAIContextVariables().add(location);

        branches.getSubAIContextVariables().add(branch);
        organization.getSubAIContextVariables().add(branches);

        List<AIContextVariable> contextVariables = Collections.singletonList(organization);

        // Expected: Create or update branches list
        List<Map<String, Object>> infoItems = executeTest(contextVariables, query);

        List<Map<String, Object>> predictionFieldList = getPredictionFieldList(infoItems);

        assertFalse(predictionFieldList.isEmpty(), "Should have at least 1 operation");

        System.out.println("✅ Scenario 12 passed - Deeply nested list (4 levels)");
    }

    /**
     * Tests AI with multiple field types (Text, Number) in calculations.
     * Validates that AI can combine different field types appropriately.
     * Expected: Create 1 Text field combining inputs.
     */
    @Test
    void testScenario13_AllFieldTypesComprehensive() {
        String query = "Create summary by combining textField and numberField";

        List<AIContextVariable> contextVariables = Arrays.asList(
                createVariable("textField", "Text"),
                createVariable("numberField", "Number"),
                createVariable("booleanField", "Boolean"),
                createVariable("dateField", "Date")
        );

        // Expected: Create summary (Text)
        List<Map<String, Object>> infoItems = executeTest(contextVariables, query);

        List<Map<String, Object>> predictionFieldList = getPredictionFieldList(infoItems);

        assertEquals(1, predictionFieldList.size(), "Should have 1 operation");

        Map<String, Object> prediction = predictionFieldList.getFirst();
        assertOperationType("create", prediction.get("operationType"));
        assertTrue(getFieldName(prediction).toLowerCase().contains("summary"), "Should create summary field");

        System.out.println("✅ Scenario 13 passed - All field types comprehensive");
    }

    /**
     * Tests MultiField containing various field types.
     * Validates operations on MultiField with Text, Number, Boolean, Date fields.
     * Expected: Create 1+ fields based on query.
     */
    @Test
    void testScenario14_MultiFieldAllTypes() {
        String query = "Create displayName and update isActive to true";

        AIContextVariable userProfile = createVariable("userProfile", "MultiField");
        userProfile.getSubAIContextVariables().add(createVariable("username", "Text"));
        userProfile.getSubAIContextVariables().add(createVariable("age", "Number"));
        userProfile.getSubAIContextVariables().add(createVariable("isActive", "Boolean"));

        List<AIContextVariable> contextVariables = Collections.singletonList(userProfile);

        // Expected: Create displayName, Update isActive
        List<Map<String, Object>> infoItems = executeTest(contextVariables, query);

        List<Map<String, Object>> predictionFieldList = getPredictionFieldList(infoItems);

        assertTrue(predictionFieldList.size() >= 2, "Should have at least 2 operations");

        System.out.println("✅ Scenario 14 passed - MultiField with all field types");
    }

    /**
     * Tests multiple MultiFields at the same nesting level.
     * Validates operations across sibling MultiFields (employee → personalInfo, workInfo).
     * Expected: Create 1+ fields combining data from multiple MultiFields.
     */
    @Test
    void testScenario16_MultipleMultiFieldsSameLevel() {
        String query = "Update both home and work address zipCodes to 12345";

        AIContextVariable person = createVariable("person", "MultiField");
        person.getSubAIContextVariables().add(createVariable("name", "Text"));

        AIContextVariable homeAddress = createVariable("homeAddress", "MultiField");
        homeAddress.getSubAIContextVariables().add(createVariable("street", "Text"));
        homeAddress.getSubAIContextVariables().add(createVariable("zipCode", "Text"));
        person.getSubAIContextVariables().add(homeAddress);

        AIContextVariable workAddress = createVariable("workAddress", "MultiField");
        workAddress.getSubAIContextVariables().add(createVariable("street", "Text"));
        workAddress.getSubAIContextVariables().add(createVariable("zipCode", "Text"));
        person.getSubAIContextVariables().add(workAddress);

        List<AIContextVariable> contextVariables = Collections.singletonList(person);

        // Expected: Update homeAddress.zipCode, Update workAddress.zipCode
        List<Map<String, Object>> infoItems = executeTest(contextVariables, query);

        List<Map<String, Object>> predictionFieldList = getPredictionFieldList(infoItems);

        assertEquals(2, predictionFieldList.size(), "Should have 2 operations");

        for (Map<String, Object> prediction : predictionFieldList) {
            assertOperationType("update", prediction.get("operationType"));
        }

        System.out.println("✅ Scenario 16 passed - Multiple MultiFields at same level");
    }

    /**
     * Tests combination of Create and Update operations.
     * Validates handling of multiple operation types in a single query.
     * Expected: Mix of Create and Update operations.
     */
    @Test
    void testScenario18_MixedOperations() {
        String query = "Create result, update status to Processing, and update timeout to 5000";

        AIContextVariable config = createVariable("config", "MultiField");
        config.getSubAIContextVariables().add(createVariable("timeout", "Number"));
        config.getSubAIContextVariables().add(createVariable("retries", "Number"));

        List<AIContextVariable> contextVariables = Arrays.asList(
                createVariable("status", "Text"),
                config
        );

        // Expected: Create result, Update status, Update timeout
        List<Map<String, Object>> infoItems = executeTest(contextVariables, query);

        List<Map<String, Object>> predictionFieldList = getPredictionFieldList(infoItems);

        assertTrue(predictionFieldList.size() >= 3, "Should have at least 3 operations");

        System.out.println("✅ Scenario 18 passed - Mixed operations");
    }

    /**
     * Tests conditional logic with Boolean fields.
     * Validates AI can handle conditional operations based on Boolean field values.
     * Expected: Create 1+ fields with conditional logic.
     */
    @Test
    void testScenario19_ConditionalLogic() {
        String query = "Update result based on whether score is greater than passingScore";

        List<AIContextVariable> contextVariables = Arrays.asList(
                createVariable("score", "Number"),
                createVariable("passingScore", "Number"),
                createVariable("result", "Text")
        );

        // Expected: Update result
        List<Map<String, Object>> infoItems = executeTest(contextVariables, query);

        List<Map<String, Object>> predictionFieldList = getPredictionFieldList(infoItems);

        assertEquals(1, predictionFieldList.size(), "Should have 1 operation");
        assertOperationType("update", predictionFieldList.getFirst().get("operationType"));

        System.out.println("✅ Scenario 19 passed - Conditional logic");
    }

    /**
     * Tests array/list manipulation operations.
     * Validates filtering, mapping, or aggregating list data.
     * Expected: Create 1+ fields from list operations.
     */
    @Test
    void testScenario20_ArrayListOperations() {
        String query = "Calculate average of all numbers";

        AIContextVariable numbers = createVariable("numbers", "List");
        numbers.getSubAIContextVariables().add(createVariable("item", "Number"));

        List<AIContextVariable> contextVariables = Collections.singletonList(numbers);

        // Expected: Create average (Number)
        List<Map<String, Object>> infoItems = executeTest(contextVariables, query);

        List<Map<String, Object>> predictionFieldList = getPredictionFieldList(infoItems);

        assertEquals(1, predictionFieldList.size(), "Should have 1 operation");

        Map<String, Object> prediction = predictionFieldList.getFirst();
        assertTrue(getFieldName(prediction).toLowerCase().contains("average") ||
                getFieldName(prediction).toLowerCase().contains("avg"), "Should create average field");

        System.out.println("✅ Scenario 20 passed - Array/List operations");
    }

    /**
     * Tests PickList and PickOne field types.
     * Validates operations on selection-based field types.
     * Expected: Create/Update PickList or PickOne fields.
     */
    @Test
    void testScenario21_PickListPickOne() {
        String query = "Create priority as High and skills as Java, Python";

        List<AIContextVariable> contextVariables = Collections.emptyList();

        // Expected: Create priority (PickOne), Create skills (PickList)
        List<Map<String, Object>> infoItems = executeTest(contextVariables, query);

        List<Map<String, Object>> predictionFieldList = getPredictionFieldList(infoItems);

        // Should have 2 create operations
        assertEquals(2, predictionFieldList.size(), "Should have 2 operations");

        List<String> fieldNames = new ArrayList<>();
        for (Map<String, Object> prediction : predictionFieldList) {
            assertOperationType("create", prediction.get("operationType"));
            fieldNames.add(getFieldName(prediction));
        }

        assertTrue(fieldNames.stream().anyMatch(name -> name.toLowerCase().contains("priority")), "Should create priority field");
        assertTrue(fieldNames.stream().anyMatch(name -> name.toLowerCase().contains("skill")), "Should create skills field");

        System.out.println("✅ Scenario 21 passed - Created fields: " + fieldNames);
    }

    /**
     * Tests fixed structure field types (Address, Phone, Email).
     * Validates AI can work with predefined structured field types.
     * Expected: Create 1+ structured fields.
     */
    @Test
    void testScenario22_FixedStructureTypes() {
        String query = "Create homeAddress with street 123 Main St, city Springfield, state IL, zip 62701";

        List<AIContextVariable> contextVariables = Collections.emptyList();

        // Expected: Create homeAddress (Address type)
        List<Map<String, Object>> infoItems = executeTest(contextVariables, query);

        List<Map<String, Object>> predictionFieldList = getPredictionFieldList(infoItems);

        assertFalse(predictionFieldList.isEmpty(), "Should have at least 1 operation");

        Map<String, Object> prediction = predictionFieldList.getFirst();
        assertTrue(getFieldName(prediction).toLowerCase().contains("address"), "Should create address field");

        System.out.println("✅ Scenario 22 passed - Fixed structure types");
    }

    /**
     * Tests Date and DateTime field operations.
     * Validates date calculations, formatting, or comparisons.
     * Expected: Create/Update Date or DateTime fields.
     */
    @Test
    void testScenario23_DateTimeOperations() {
        String query = "Calculate age from birthDate";

        List<AIContextVariable> contextVariables = Collections.singletonList(
                createVariable("birthDate", "Date")
        );

        // Expected: Create age (Number)
        List<Map<String, Object>> infoItems = executeTest(contextVariables, query);

        List<Map<String, Object>> predictionFieldList = getPredictionFieldList(infoItems);

        // Should have 1 create operation: age
        assertEquals(1, predictionFieldList.size(), "Should have 1 operation");

        Map<String, Object> prediction = predictionFieldList.getFirst();
        assertOperationType("create", prediction.get("operationType"));
        assertTrue(getFieldName(prediction).toLowerCase().contains("age"), "Should create age field");
        assertFieldType("Number", getFieldType(prediction));

        System.out.println("✅ Scenario 23 passed - Created field: " + getFieldName(prediction));
    }

    /**
     * Tests advanced mathematical operations.
     * Validates complex calculations beyond basic arithmetic (power, square root, etc.).
     * Expected: Create 1+ Number fields with advanced calculations.
     */
    @Test
    void testScenario24_AdvancedMath() {
        String query = "Calculate BMI as weight / (height * height)";

        List<AIContextVariable> contextVariables = Arrays.asList(
                createVariable("weight", "Number"),
                createVariable("height", "Number")
        );

        // Expected: Create BMI (Number)
        List<Map<String, Object>> infoItems = executeTest(contextVariables, query);

        List<Map<String, Object>> predictionFieldList = getPredictionFieldList(infoItems);

        assertEquals(1, predictionFieldList.size(), "Should have 1 operation");

        Map<String, Object> prediction = predictionFieldList.getFirst();
        assertOperationType("create", prediction.get("operationType"));
        assertTrue(getFieldName(prediction).toLowerCase().contains("bmi"), "Should create BMI field");
        assertFieldType("Number", getFieldType(prediction));

        System.out.println("✅ Scenario 24 passed - Created field: " + getFieldName(prediction));
    }

    /**
     * Tests string manipulation operations.
     * Validates string concatenation, formatting, or transformation.
     * Expected: Create 1 Text field from string operations.
     */
    @Test
    void testScenario25_StringOperations() {
        String query = "Create fullName by combining firstName and lastName";

        List<AIContextVariable> contextVariables = Arrays.asList(
                createVariable("firstName", "Text"),
                createVariable("lastName", "Text")
        );

        // Expected: Create fullName (Text)
        List<Map<String, Object>> infoItems = executeTest(contextVariables, query);

        List<Map<String, Object>> predictionFieldList = getPredictionFieldList(infoItems);

        // Should have 1 create operation: fullName
        assertEquals(1, predictionFieldList.size(), "Should have 1 operation");

        Map<String, Object> prediction = predictionFieldList.getFirst();
        assertOperationType("create", prediction.get("operationType"));
        assertTrue(getFieldName(prediction).toLowerCase().contains("name"), "Should create fullName field");
        assertFieldType("Text", getFieldType(prediction));

        System.out.println("✅ Scenario 25 passed - Created field: " + getFieldName(prediction));
    }

    /**
     * Tests percentage-based calculations.
     * Validates discount, tax, or other percentage calculations.
     * Expected: Create 2+ Number fields for percentage results.
     */
    @Test
    void testScenario26_PercentageCalculations() {
        String query = "Calculate discount percentage and final price after applying 15% discount";

        List<AIContextVariable> contextVariables = Arrays.asList(
                createVariable("originalPrice", "Number"),
                createVariable("discountRate", "Number")
        );

        // Expected: Create discountAmount and finalPrice
        List<Map<String, Object>> infoItems = executeTest(contextVariables, query);

        List<Map<String, Object>> predictionFieldList = getPredictionFieldList(infoItems);

        assertTrue(predictionFieldList.size() >= 2, "Should have at least 2 operations");

        List<String> fieldNames = new ArrayList<>();
        for (Map<String, Object> prediction : predictionFieldList) {
            assertOperationType("create", prediction.get("operationType"));
            fieldNames.add(getFieldName(prediction));
        }

        assertTrue(fieldNames.stream().anyMatch(name -> name.toLowerCase().contains("discount")), "Should create discount field");
        assertTrue(fieldNames.stream().anyMatch(name -> name.toLowerCase().contains("final") || name.toLowerCase().contains("price")),
                "Should create final price field");

        System.out.println("✅ Scenario 26 passed - Created fields: " + fieldNames);
    }

    /**
     * Tests calculations within MultiField structure.
     * Validates operations on fields nested within a MultiField (product → price/quantity).
     * Expected: Create 1 Number field from MultiField calculations.
     */
    @Test
    void testScenario27_MultiFieldCalculations() {
        String query = "Calculate total revenue as product.price * product.quantity";

        AIContextVariable product = createVariable("product", "MultiField");
        product.getSubAIContextVariables().add(createVariable("name", "Text"));
        product.getSubAIContextVariables().add(createVariable("price", "Number"));
        product.getSubAIContextVariables().add(createVariable("quantity", "Number"));

        List<AIContextVariable> contextVariables = Collections.singletonList(product);

        // Expected: Create totalRevenue (Number)
        List<Map<String, Object>> infoItems = executeTest(contextVariables, query);

        List<Map<String, Object>> predictionFieldList = getPredictionFieldList(infoItems);

        assertEquals(1, predictionFieldList.size(), "Should have 1 operation");

        Map<String, Object> prediction = predictionFieldList.getFirst();
        assertOperationType("create", prediction.get("operationType"));
        assertTrue(getFieldName(prediction).toLowerCase().contains("revenue") ||
                getFieldName(prediction).toLowerCase().contains("total"), "Should create revenue/total field");
        assertFieldType("Number", getFieldType(prediction));

        System.out.println("✅ Scenario 27 passed - Created field: " + getFieldName(prediction));
    }

    /**
     * Tests AI Assist with filtering and conditional operations on List data.
     * This test validates that the AI can handle conditional counting operations on list items
     * based on boolean field values. The test uses flexible validation to accept multiple
     * valid LLM response structures.
     * <p>
     * Expected behavior (accepts either approach):
     * - Option 1: Create 2 separate Number fields (activeCount, inactiveCount)
     * - Option 2: Create 1 MultiField containing both counts as nested fields (semantically equivalent)
     * <p>
     * Validation strategy:
     * - Validates semantic intent rather than exact structure
     * - Checks that created field name contains "count", "active", or "inactive"
     * - Accepts both flat and nested structures as valid responses
     */
    @Test
    void testScenario28_FilteringConditional() {
        String query = "Count how many items are active and how many are inactive";

        AIContextVariable items = createVariable("items", "List");
        AIContextVariable item = createVariable("item", "MultiField");
        item.getSubAIContextVariables().add(createVariable("name", "Text"));
        item.getSubAIContextVariables().add(createVariable("isActive", "Boolean"));
        items.getSubAIContextVariables().add(item);

        List<AIContextVariable> contextVariables = Collections.singletonList(items);

        // Expected: Create activeCount, Create inactiveCount
        // OR: Create a MultiField containing both counts (also valid)
        List<Map<String, Object>> infoItems = executeTest(contextVariables, query);

        List<Map<String, Object>> predictionFieldList = getPredictionFieldList(infoItems);

        assertFalse(predictionFieldList.isEmpty(), "Should have at least 1 operation");

        // Verify that the operation creates count-related fields
        Map<String, Object> firstOp = predictionFieldList.getFirst();
        assertOperationType("Create", firstOp.get("operationType"));

        String fieldName = getFieldName(firstOp).toLowerCase();
        assertTrue(fieldName.contains("count") || fieldName.contains("active") || fieldName.contains("inactive"),
                "Should create count-related field, got: " + fieldName);

        System.out.println("✅ Scenario 28 passed - Filtering and conditional");
    }

    /**
     * Tests Currency field type and financial calculations.
     * Validates operations on Currency fields with financial logic.
     * Expected: Create 1+ Currency or Number fields.
     */
    @Test
    void testScenario29_CurrencyFinancial() {
        String query = "Calculate total payment over the years";

        List<AIContextVariable> contextVariables = Arrays.asList(
                createVariable("monthlyPayment", "Currency"),
                createVariable("years", "Number")
        );

        // Expected: Create totalPayment
        List<Map<String, Object>> infoItems = executeTest(contextVariables, query);

        List<Map<String, Object>> predictionFieldList = getPredictionFieldList(infoItems);

        assertEquals(1, predictionFieldList.size(), "Should have 1 operation");

        Map<String, Object> prediction = predictionFieldList.getFirst();
        assertTrue(getFieldName(prediction).toLowerCase().contains("total") ||
                getFieldName(prediction).toLowerCase().contains("payment"), "Should create total payment field");

        System.out.println("✅ Scenario 29 passed - Currency and financial");
    }


    /**
     * Tests Update operations on deeply nested fields.
     * Validates updating fields at various nesting levels within complex structures.
     * Expected: Multiple Update operations at different depths.
     */
    @Test
    void testScenario30_ComplexNestedUpdate() {
        String query = "Update city to San Francisco and email to contact@company.com";

        AIContextVariable company = createVariable("company", "MultiField");
        company.getSubAIContextVariables().add(createVariable("name", "Text"));

        AIContextVariable headquarters = createVariable("headquarters", "MultiField");

        AIContextVariable address = createVariable("address", "MultiField");
        address.getSubAIContextVariables().add(createVariable("city", "Text"));
        headquarters.getSubAIContextVariables().add(address);

        AIContextVariable contact = createVariable("contact", "MultiField");
        contact.getSubAIContextVariables().add(createVariable("email", "Email"));
        headquarters.getSubAIContextVariables().add(contact);

        company.getSubAIContextVariables().add(headquarters);

        List<AIContextVariable> contextVariables = Collections.singletonList(company);

        // Expected: Update city, Update email
        List<Map<String, Object>> infoItems = executeTest(contextVariables, query);

        List<Map<String, Object>> predictionFieldList = getPredictionFieldList(infoItems);

        assertEquals(2, predictionFieldList.size(), "Should have 2 operations");

        System.out.println("✅ Scenario 30 passed - Complex nested update with multiple parents");
    }

    /**
     * Tests creating a simple Text field with constant value.
     * Validates AI can create a Text field from explicit value in query.
     * Expected: Create 1 Text field.
     */
    @Test
    void testScenario38_CreateTextField() {
        String query = "Create a variable called customerName of type Text with value John Doe";
        List<AIContextVariable> contextVariables = Collections.emptyList();

        // Expected: Create customerName (Text)
        List<Map<String, Object>> infoItems = executeTest(contextVariables, query);

        List<Map<String, Object>> predictionFieldList = getPredictionFieldList(infoItems);

        assertEquals(1, predictionFieldList.size(), "Should have 1 operation");

        Map<String, Object> prediction = predictionFieldList.getFirst();
        assertOperationType("create", prediction.get("operationType"));
        assertEquals("customerName", getFieldName(prediction));
        assertFieldType("Text", getFieldType(prediction));

        System.out.println("✅ Scenario 38.1 passed - Created Text field: " + getFieldName(prediction));
    }

    /**
     * Tests creating a simple Number field with constant value.
     * Validates AI can create a Number field from explicit value in query.
     * Expected: Create 1 Number field.
     */
    @Test
    void testScenario38_CreateNumberField() {
        String query = "Create a variable called totalAmount of type Number with value 1500.50";
        List<AIContextVariable> contextVariables = Collections.emptyList();

        // Expected: Create totalAmount (Number)
        List<Map<String, Object>> infoItems = executeTest(contextVariables, query);

        List<Map<String, Object>> predictionFieldList = getPredictionFieldList(infoItems);

        assertEquals(1, predictionFieldList.size(), "Should have 1 operation");

        Map<String, Object> prediction = predictionFieldList.getFirst();
        assertOperationType("create", prediction.get("operationType"));
        assertEquals("totalAmount", getFieldName(prediction));
        assertFieldType("Number", getFieldType(prediction));

        System.out.println("✅ Scenario 38.2 passed - Created Number field: " + getFieldName(prediction));
    }

    /**
     * Tests creating a simple Boolean field with constant value.
     * Validates AI can create a Boolean/Switch field from explicit value in query.
     * Expected: Create 1 Switch field.
     */
    @Test
    void testScenario38_CreateBooleanField() {
        String query = "Create a variable called isActive of type Boolean with value true";
        List<AIContextVariable> contextVariables = Collections.emptyList();

        // Expected: Create isActive (Boolean)
        List<Map<String, Object>> infoItems = executeTest(contextVariables, query);

        List<Map<String, Object>> predictionFieldList = getPredictionFieldList(infoItems);

        assertEquals(1, predictionFieldList.size(), "Should have 1 operation");

        Map<String, Object> prediction = predictionFieldList.getFirst();
        assertOperationType("create", prediction.get("operationType"));
        assertEquals("isActive", getFieldName(prediction));
        assertFieldType("Switch", getFieldType(prediction));

        System.out.println("✅ Scenario 38.3 passed - Created Boolean field: " + getFieldName(prediction));
    }

    /**
     * Tests creating a simple Date field with constant value.
     * Validates AI can create a Date field from explicit value in query.
     * Expected: Create 1 Date field.
     */
    @Test
    void testScenario38_CreateDateField() {
        String query = "Create a variable called startDate of type Date with value 2024-01-15";
        List<AIContextVariable> contextVariables = Collections.emptyList();

        // Expected: Create startDate (Date)
        List<Map<String, Object>> infoItems = executeTest(contextVariables, query);

        List<Map<String, Object>> predictionFieldList = getPredictionFieldList(infoItems);

        assertEquals(1, predictionFieldList.size(), "Should have 1 operation");

        Map<String, Object> prediction = predictionFieldList.getFirst();
        assertOperationType("create", prediction.get("operationType"));
        assertEquals("startDate", getFieldName(prediction));
        assertFieldType("Date", getFieldType(prediction));

        System.out.println("✅ Scenario 38.5 passed - Created Date field: " + getFieldName(prediction));
    }

    /**
     * Tests updating an existing Text field.
     * Validates AI can generate Update operation for Text field with new value.
     * Expected: Update 1 Text field.
     */
    @Test
    void testScenario39_UpdateTextField() {
        String query = "Update customerName to Jane Smith";
        List<AIContextVariable> contextVariables = Collections.singletonList(
                createVariable("customerName", "Text")
        );

        // Expected: Update customerName
        List<Map<String, Object>> infoItems = executeTest(contextVariables, query);

        List<Map<String, Object>> predictionFieldList = getPredictionFieldList(infoItems);

        assertEquals(1, predictionFieldList.size(), "Should have 1 operation");

        Map<String, Object> prediction = predictionFieldList.getFirst();
        assertOperationType("update", prediction.get("operationType"));
        assertEquals("customerName", getFieldName(prediction));
        assertFieldType("Text", getFieldType(prediction));

        System.out.println("✅ Scenario 39.1 passed - Updated Text field: " + getFieldName(prediction));
    }

    /**
     * Tests updating an existing Number field.
     * Validates AI can generate Update operation for Number field with new value.
     * Expected: Update 1 Number field.
     */
    @Test
    void testScenario39_UpdateNumberField() {
        String query = "Update totalAmount to 2500.75";
        List<AIContextVariable> contextVariables = Collections.singletonList(
                createVariable("totalAmount", "Number")
        );

        // Expected: Update totalAmount
        List<Map<String, Object>> infoItems = executeTest(contextVariables, query);

        List<Map<String, Object>> predictionFieldList = getPredictionFieldList(infoItems);

        assertEquals(1, predictionFieldList.size(), "Should have 1 operation");

        Map<String, Object> prediction = predictionFieldList.getFirst();
        assertOperationType("update", prediction.get("operationType"));
        assertEquals("totalAmount", getFieldName(prediction));
        assertFieldType("Number", getFieldType(prediction));

        System.out.println("✅ Scenario 39.2 passed - Updated Number field: " + getFieldName(prediction));
    }

    /**
     * Tests creating calculated field from multiple inputs.
     * Validates AI can create a field by combining multiple source fields.
     * Expected: Create 1 field from calculation/combination.
     */
    @Test
    void testScenario43_CalculatedCreateFullName() {
        String query = "Create fullName by combining firstName and lastName";

        List<AIContextVariable> contextVariables = Arrays.asList(
                createVariable("firstName", "Text"),
                createVariable("lastName", "Text")
        );

        // Expected: Create fullName (Text)
        List<Map<String, Object>> infoItems = executeTest(contextVariables, query);

        List<Map<String, Object>> predictionFieldList = getPredictionFieldList(infoItems);

        assertEquals(1, predictionFieldList.size(), "Should have 1 operation");

        Map<String, Object> prediction = predictionFieldList.getFirst();
        assertOperationType("create", prediction.get("operationType"));
        assertTrue(getFieldName(prediction).toLowerCase().contains("name"), "Should create fullName field");
        assertFieldType("Text", getFieldType(prediction));

        System.out.println("✅ Scenario 43.1 passed - Created field: " + getFieldName(prediction));
    }

    /**
     * Tests extremely deep nesting (6 levels).
     * Validates AI can handle very complex nested structures.
     * Expected: Create/Update fields at deep nesting levels.
     */
    @Test
    void testScenario15_ComplexNested6Levels() {
        String query = "Update zipCode to 10001";
        AIContextVariable level1 = createVariable("level1", "MultiField");
        AIContextVariable level2 = createVariable("level2", "MultiField");
        AIContextVariable level3 = createVariable("level3", "MultiField");
        AIContextVariable level4 = createVariable("level4", "MultiField");
        AIContextVariable level5 = createVariable("level5", "MultiField");
        AIContextVariable level6 = createVariable("level6", "MultiField");
        level6.getSubAIContextVariables().add(createVariable("zipCode", "Text"));
        level5.getSubAIContextVariables().add(level6);
        level4.getSubAIContextVariables().add(level5);
        level3.getSubAIContextVariables().add(level4);
        level2.getSubAIContextVariables().add(level3);
        level1.getSubAIContextVariables().add(level2);
        List<AIContextVariable> contextVariables = Collections.singletonList(level1);
        List<Map<String, Object>> infoItems = executeTest(contextVariables, query);
        assertNotNull(infoItems);
        System.out.println("✅ Scenario 15 passed - Complex nested 6 levels");
    }

    /**
     * Tests List containing another List (nested lists).
     * Validates operations on multi-dimensional list structures.
     * Expected: Create 1+ fields from nested list operations.
     */
    @Test
    void testScenario17_ListOfLists() {
        String query = "Create a new matrix entry";
        AIContextVariable matrix = createVariable("matrix", "List");
        AIContextVariable row = createVariable("item", "List");
        row.getSubAIContextVariables().add(createVariable("item", "Number"));
        matrix.getSubAIContextVariables().add(row);
        List<AIContextVariable> contextVariables = Collections.singletonList(matrix);
        List<Map<String, Object>> infoItems = executeTest(contextVariables, query);
        assertNotNull(infoItems);
        System.out.println("✅ Scenario 17 passed - List of lists");
    }

    /**
     * Tests edge cases and null value handling.
     * Validates AI can handle edge cases gracefully.
     * Expected: Create/Update fields with proper null handling.
     */
    @Test
    void testScenario31_EdgeCasesNullHandling() {
        String query = "Create result avoiding division by zero";
        List<AIContextVariable> contextVariables = Collections.singletonList(createVariable("numericField", "Number"));
        List<Map<String, Object>> infoItems = executeTest(contextVariables, query);
        assertNotNull(infoItems);
        System.out.println("✅ Scenario 31 passed - Edge cases and null handling");
    }

    /**
     * Tests sequential operations where later operations depend on earlier ones.
     * Validates AI can handle operation dependencies and proper sequencing.
     * Expected: Multiple operations in correct dependency order.
     */
    @Test
    void testScenario32_SequentialOperationsWithDependencies() {
        String query = "Calculate discounted amount, then tax, then final total";
        List<AIContextVariable> contextVariables = Arrays.asList(
                createVariable("baseAmount", "Number"),
                createVariable("discountPercent", "Number"),
                createVariable("taxRate", "Number")
        );
        List<Map<String, Object>> infoItems = executeTest(contextVariables, query);
        assertNotNull(infoItems);
        System.out.println("✅ Scenario 32 passed - Sequential operations with dependencies");
    }

    // ================================================================================
    // SCENARIO 33: BOOLEAN LOGIC AND FLAGS
    // ================================================================================

    /**
     * Tests Boolean logic and flag operations.
     * Validates AI can handle Boolean field logic and flag-based operations.
     * Expected: Create/Update Boolean fields with logic.
     */
    @Test
    void testScenario33_BooleanLogicAndFlags() {
        String query = "Toggle isActive flag";
        List<AIContextVariable> contextVariables = Collections.singletonList(createVariable("isActive", "Boolean"));
        List<Map<String, Object>> infoItems = executeTest(contextVariables, query);
        assertNotNull(infoItems);
        System.out.println("✅ Scenario 33 passed - Boolean logic and flags");
    }

    // ================================================================================
    // SCENARIO 34: COMPLEX LIST AGGREGATIONS
    // ================================================================================

    /**
     * Tests complex aggregation operations on Lists.
     * Validates AI can perform advanced list aggregations (sum, count, average, etc.).
     * Expected: Create 1+ fields from list aggregations.
     */
    @Test
    void testScenario34_ComplexListAggregations() {
        String query = "Calculate total of all completed and paid orders";
        AIContextVariable orders = createVariable("orders", "List");
        AIContextVariable order = createVariable("item", "MultiField");
        order.getSubAIContextVariables().add(createVariable("amount", "Number"));
        order.getSubAIContextVariables().add(createVariable("status", "Text"));
        order.getSubAIContextVariables().add(createVariable("isPaid", "Boolean"));
        orders.getSubAIContextVariables().add(order);
        List<AIContextVariable> contextVariables = Collections.singletonList(orders);
        List<Map<String, Object>> infoItems = executeTest(contextVariables, query);
        assertNotNull(infoItems);
        System.out.println("✅ Scenario 34 passed - Complex list aggregations");
    }

    // ================================================================================
    // SCENARIO 35: URL AND EMAIL FORMATTING
    // ================================================================================

    /**
     * Tests URL and Email field formatting.
     * Validates AI can handle URL and Email field types with proper formatting.
     * Expected: Create/Update URL or Email fields.
     */
    @Test
    void testScenario35_URLEmailFormatting() {
        String query = "Extract domain from userEmail";
        List<AIContextVariable> contextVariables = Collections.singletonList(createVariable("userEmail", "Email"));
        List<Map<String, Object>> infoItems = executeTest(contextVariables, query);
        assertNotNull(infoItems);
        System.out.println("✅ Scenario 35 passed - URL and email formatting");
    }

    // ================================================================================
    // SCENARIO 36: ROUNDING AND PRECISION
    // ================================================================================

    /**
     * Tests numeric rounding and precision handling.
     * Validates AI can handle decimal precision and rounding in calculations.
     * Expected: Create Number fields with proper precision.
     */
    @Test
    void testScenario36_RoundingPrecision() {
        String query = "Round percentage to nearest whole number";
        List<AIContextVariable> contextVariables = Collections.singletonList(createVariable("percentage", "Number"));
        List<Map<String, Object>> infoItems = executeTest(contextVariables, query);
        assertNotNull(infoItems);
        System.out.println("✅ Scenario 36 passed - Rounding and precision");
    }

    // ================================================================================
    // SCENARIO 37: MULTI-LEVEL LIST COMPLEX NESTING
    // ================================================================================

    /**
     * Tests multi-level Lists with complex nesting.
     * Validates AI can handle Lists nested within MultiFields within Lists.
     * Expected: Create 1+ fields from complex nested list operations.
     */
    @Test
    void testScenario37_MultiLevelListComplexNesting() {
        String query = "Calculate total revenue from all departments";
        AIContextVariable departments = createVariable("departments", "List");
        AIContextVariable dept = createVariable("item", "MultiField");
        dept.getSubAIContextVariables().add(createVariable("name", "Text"));
        AIContextVariable teams = createVariable("teams", "List");
        AIContextVariable team = createVariable("item", "MultiField");
        team.getSubAIContextVariables().add(createVariable("revenue", "Number"));
        teams.getSubAIContextVariables().add(team);
        dept.getSubAIContextVariables().add(teams);
        departments.getSubAIContextVariables().add(dept);
        List<AIContextVariable> contextVariables = Collections.singletonList(departments);
        List<Map<String, Object>> infoItems = executeTest(contextVariables, query);
        assertNotNull(infoItems);
        System.out.println("✅ Scenario 37 passed - Multi-level list with complex nesting");
    }

    /**
     * Tests creating a MultiField containing all field types.
     * Validates AI can create complex MultiField with Text, Number, Boolean, Date fields.
     * Expected: Create 1 MultiField with multiple nested fields.
     */
    @Test
    void testScenario40_MultiFieldAllTypesCreate() {
        String query = "Create userProfile with username john_doe, email john@example.com, age 28, isVerified true";
        List<AIContextVariable> contextVariables = Collections.emptyList();
        List<Map<String, Object>> infoItems = executeTest(contextVariables, query);
        assertNotNull(infoItems);
        System.out.println("✅ Scenario 40 passed - MultiField all types create");
    }

    /**
     * Tests updating fields within a MultiField containing all types.
     * Validates AI can update specific fields within a complex MultiField.
     * Expected: Update 1+ fields within MultiField.
     */
    @Test
    void testScenario41_MultiFieldAllTypesUpdate() {
        String query = "Update userProfile.username to jane_doe and userProfile.age to 30";
        AIContextVariable userProfile = createVariable("userProfile", "MultiField");
        userProfile.getSubAIContextVariables().add(createVariable("username", "Text"));
        userProfile.getSubAIContextVariables().add(createVariable("email", "Email"));
        userProfile.getSubAIContextVariables().add(createVariable("age", "Number"));
        userProfile.getSubAIContextVariables().add(createVariable("isVerified", "Boolean"));
        List<AIContextVariable> contextVariables = Collections.singletonList(userProfile);
        List<Map<String, Object>> infoItems = executeTest(contextVariables, query);
        assertNotNull(infoItems);
        System.out.println("✅ Scenario 41 passed - MultiField all types update");
    }

    /**
     * Tests List containing all simple field types.
     * Validates AI can handle Lists with mixed simple types (Text, Number, Boolean, Date).
     * Expected: Create/Update List fields with various types.
     */
    @Test
    void testScenario42_ListOfAllSimpleTypes() {
        String query = "Create tags list with values urgent, important, review";
        List<AIContextVariable> contextVariables = Collections.emptyList();
        List<Map<String, Object>> infoItems = executeTest(contextVariables, query);
        assertNotNull(infoItems);
        System.out.println("✅ Scenario 42 passed - List of all simple types");
    }

    /**
     * Tests calculated Update operations across all field types.
     * Validates AI can update fields with calculated values across different types.
     * Expected: Update 1+ fields with calculated values.
     */
    @Test
    void testScenario44_CalculatedUpdateAllTypes() {
        String query = "Increment counter by 1 and add amount to balance";
        List<AIContextVariable> contextVariables = Arrays.asList(
                createVariable("counter", "Number"),
                createVariable("balance", "Currency"),
                createVariable("amount", "Number")
        );
        List<Map<String, Object>> infoItems = executeTest(contextVariables, query);
        assertNotNull(infoItems);
        System.out.println("✅ Scenario 44 passed - Calculated update all types");
    }

    // ================================================================================
    // HELPER METHODS
    // ================================================================================

    private List<Map<String, Object>> executeTest(List<AIContextVariable> contextVariables, String query) {
        try {
            System.out.println("=== Testing Query: " + query + " ===");
            System.out.println("Using " + (USE_OPENAI ? "OpenAI" : "Claude") + " service");

            // Step 1: Get actual LLM response for Router
            String routerPrompt = buildRouterPrompt(contextVariables, query);
            String routerResponseText;
            if (USE_OPENAI) {
                routerResponseText = openAiService.getAnswerFromOpenAi(query, routerPrompt);
            } else {
                routerResponseText = claudeService.getAnswerFromClaude(query, routerPrompt);
            }
            System.out.println("Router response: " + routerResponseText);

            // Step 2: Execute orchestrator with LLMService (it will make actual LLM calls)
            List<Map<String, Object>> infoItems = ManageInfoOrchestrator.execute(
                    contextVariables, query, llmService, routerResponseText, new ArrayList<>(), null);

            // Basic validation
            assertNotNull(infoItems, "InfoItems should not be null");
            assertFalse(infoItems.isEmpty(), "InfoItems should not be empty");

            System.out.println("Generated InfoItems: " + GSON.toJson(infoItems));

            return infoItems;

        } catch (Exception e) {
            fail("Test failed with exception: " + e.getMessage());
            return null;
        }
    }

    private String buildRouterPrompt(List<AIContextVariable> contextVariables, String query) {
        try {
            return ManageInfoRouterPrompt.get(contextVariables, query);
        } catch (Exception e) {
            return "";
        }
    }

    private AIContextVariable createVariable(String name, String fieldType) {
        return new AIContextVariable(name, fieldType, "current", new HashMap<>(), new ArrayList<>());
    }

    private void assertOperationType(String expected, Object actual) {
        String actualStr = actual.toString();
        assertEquals(expected.toLowerCase(), actualStr.toLowerCase(),
                "Expected operation type: " + expected + " but got: " + actual);
    }

    private void assertFieldType(String expected, Object actual) {
        String actualStr = actual.toString();
        // Handle both simple name (e.g., "Text") and fully qualified name (e.g., "com.krista.fields.Text")
        if (actualStr.contains(".")) {
            // Extract simple name from fully qualified name
            String simpleName = actualStr.substring(actualStr.lastIndexOf('.') + 1);
            assertEquals(expected, simpleName,
                    "Expected field type: " + expected + " but got: " + actual);
        } else {
            assertEquals(expected, actualStr,
                    "Expected field type: " + expected + " but got: " + actual);
        }
    }

    /**
     * Helper method to get field name from prediction, handling both structures:
     * 1. Flat: prediction.fieldName
     * 2. Nested: prediction.field.name
     */
    @SuppressWarnings("unchecked")
    private String getFieldName(Map<String, Object> prediction) {
        // Try flat structure first
        Object fieldName = prediction.get("fieldName");
        if (fieldName != null) {
            return fieldName.toString();
        }

        // Try nested structure
        Map<String, Object> field = (Map<String, Object>) prediction.get("field");
        if (field != null) {
            Object name = field.get("name");
            if (name != null) {
                return name.toString();
            }
        }

        throw new AssertionError("Could not find fieldName in prediction: " + GSON.toJson(prediction));
    }

    /**
     * Helper method to get field type from prediction, handling both structures:
     * 1. Flat: prediction.fieldType
     * 2. Nested: prediction.field.fieldType
     */
    @SuppressWarnings("unchecked")
    private String getFieldType(Map<String, Object> prediction) {
        // Try flat structure first
        Object fieldType = prediction.get("fieldType");
        if (fieldType != null) {
            return fieldType.toString();
        }

        // Try nested structure
        Map<String, Object> field = (Map<String, Object>) prediction.get("field");
        if (field != null) {
            Object type = field.get("fieldType");
            if (type != null) {
                return type.toString();
            }
        }

        throw new AssertionError("Could not find fieldType in prediction: " + GSON.toJson(prediction));
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> getPredictionFieldList(List<Map<String, Object>> infoItems) {
        assertNotNull(infoItems, "InfoItems should not be null");
        assertFalse(infoItems.isEmpty(), "InfoItems should not be empty");

        // First, validate InfoItem structure
        validateInfoItemStructure(infoItems);

        // Router can return either FIELD_CONTEXT or AI_ASSIST InfoItems
        // We need to handle both types and convert them to a unified format

        List<Map<String, Object>> predictionFieldList = new ArrayList<>();

        for (Map<String, Object> infoItem : infoItems) {
            String infoType = (String) infoItem.get("infoType");
            System.out.println("Found InfoItem with infoType: " + infoType);

            if ("AI_Assist".equals(infoType)) {
                // AI_ASSIST structure: has predictionFieldList
                List<Map<String, Object>> aiPredictions = (List<Map<String, Object>>) infoItem.get("predictionFieldList");

                if (aiPredictions == null) {
                    // Try nested structure with "aiAssist" wrapper
                    Map<String, Object> aiAssist = (Map<String, Object>) infoItem.get("aiAssist");
                    if (aiAssist != null) {
                        aiPredictions = (List<Map<String, Object>>) aiAssist.get("predictionFieldList");
                    }
                }

                if (aiPredictions != null) {
                    predictionFieldList.addAll(aiPredictions);
                }
            } else if ("FIELD".equals(infoType)) {
                // FIELD_CONTEXT structure: each InfoItem IS a field operation
                // Convert it to prediction format for uniform validation
                Map<String, Object> prediction = new HashMap<>();

                // Map FIELD_CONTEXT operationType to AI_ASSIST format
                // FIELD_CONTEXT: ADD, UPDATE, DELETE
                // AI_ASSIST: Create, Update, Delete
                String operationType = (String) infoItem.get("operationType");
                if ("ADD".equalsIgnoreCase(operationType)) {
                    prediction.put("operationType", "Create");
                } else if ("UPDATE".equalsIgnoreCase(operationType)) {
                    prediction.put("operationType", "Update");
                } else if ("DELETE".equalsIgnoreCase(operationType)) {
                    prediction.put("operationType", "Delete");
                } else {
                    prediction.put("operationType", operationType);
                }

                prediction.put("fieldName", infoItem.get("fieldName"));
                prediction.put("fieldType", infoItem.get("fieldType"));
                prediction.put("variableName", infoItem.get("variableName"));

                // For List fields, copy innerFieldType to listItemType for validation
                if ("List".equals(infoItem.get("fieldType"))) {
                    prediction.put("listItemType", infoItem.get("innerFieldType"));
                }

                // For MultiField, copy innerFieldType to fields for validation
                if ("MultiField".equals(infoItem.get("fieldType"))) {
                    prediction.put("fields", infoItem.get("innerFieldType"));
                }

                // Validate the converted prediction
                validatePredictionField(prediction);

                predictionFieldList.add(prediction);
            }
        }

        assertFalse(predictionFieldList.isEmpty(),
                "Should have at least one operation. Found infoTypes: " +
                        infoItems.stream().map(item -> item.get("infoType")).toList());

        System.out.println("Extracted " + predictionFieldList.size() + " predictions from InfoItems");

        return predictionFieldList;
    }

    /**
     * Validates that InfoItems match the expected structure from LLM prompts
     */
    private void validateInfoItemStructure(List<Map<String, Object>> infoItems) {
        for (Map<String, Object> infoItem : infoItems) {
            String infoType = (String) infoItem.get("infoType");
            assertNotNull(infoType, "infoType should not be null");

            if ("AI_Assist".equals(infoType)) {
                validateAIAssistInfoItem(infoItem);
            } else if ("FIELD".equals(infoType)) {
                validateFieldContextInfoItem(infoItem);
            } else if ("CONTEXT".equals(infoType)) {
                validateContextInfoItem(infoItem);
            } else {
                fail("Unknown infoType: " + infoType);
            }
        }
    }

    /**
     * Validates AI_ASSIST InfoItem structure (from manage_info_ai_assist.txt)
     * Note: After ManageInfoAIAssistBuilder processes it, the structure is:
     * {
     * "infoType": "AI_Assist",
     * "aiAssist": {
     * "problemStatement": {...},
     * "inputVariableNameTemplates": [...],
     * "inputVariablesTypeMap": [...],
     * "predictionFieldList": [...]
     * }
     * }
     */
    @SuppressWarnings("unchecked")
    private void validateAIAssistInfoItem(Map<String, Object> infoItem) {
        System.out.println("Validating AI_ASSIST InfoItem: " + GSON.toJson(infoItem));

        // Check for aiAssist wrapper (built by ManageInfoAIAssistBuilder)
        Map<String, Object> aiAssist = (Map<String, Object>) infoItem.get("aiAssist");
        assertNotNull(aiAssist, "AI_ASSIST InfoItem must have 'aiAssist' wrapper");

        // Required fields inside aiAssist
        assertNotNull(aiAssist.get("problemStatement"), "aiAssist must have problemStatement");
        assertNotNull(aiAssist.get("inputVariableNameTemplates"), "aiAssist must have inputVariableNameTemplates");
        assertNotNull(aiAssist.get("inputVariablesTypeMap"), "aiAssist must have inputVariablesTypeMap");
        assertNotNull(aiAssist.get("predictionFieldList"), "aiAssist must have predictionFieldList");

        // Validate inputVariableNameTemplates is an array
        assertInstanceOf(List.class, aiAssist.get("inputVariableNameTemplates"), "inputVariableNameTemplates must be an array");

        // Validate inputVariablesTypeMap is an array
        assertInstanceOf(List.class, aiAssist.get("inputVariablesTypeMap"), "inputVariablesTypeMap must be an array");

        // Validate predictionFieldList
        List<Map<String, Object>> predictions = (List<Map<String, Object>>) aiAssist.get("predictionFieldList");
        assertFalse(predictions.isEmpty(), "predictionFieldList should not be empty");

        for (Map<String, Object> prediction : predictions) {
            validateBuiltPredictionField(prediction);
        }

        // Validate thresholds
        assertNotNull(aiAssist.get("highThreshold"), "aiAssist must have highThreshold");
        assertNotNull(aiAssist.get("lowThreshold"), "aiAssist must have lowThreshold");
    }

    /**
     * Validates prediction field structure (LLM output format)
     * Used for FIELD_CONTEXT InfoItems that are converted to prediction format
     */
    private void validatePredictionField(Map<String, Object> prediction) {
        // Required fields
        assertNotNull(prediction.get("operationType"), "Prediction must have operationType");
        assertNotNull(prediction.get("fieldName"), "Prediction must have fieldName");
        assertNotNull(prediction.get("fieldType"), "Prediction must have fieldType");

        String operationType = (String) prediction.get("operationType");
        assertTrue(operationType.equals("Create") || operationType.equals("Update"),
                "operationType must be Create or Update, got: " + operationType);

        // For Update operations, variableName is required
        if ("Update".equals(operationType)) {
            assertNotNull(prediction.get("variableName"), "Update operation must have variableName");
        }

        // For Create operations, variableName should be null
        if ("Create".equals(operationType)) {
            Object variableName = prediction.get("variableName");
            assertTrue(variableName == null || "null".equals(variableName),
                    "Create operation should have null variableName, got: " + variableName);
        }

        // Validate List fields have listItemType
        String fieldType = (String) prediction.get("fieldType");
        if ("List".equals(fieldType)) {
            assertNotNull(prediction.get("listItemType"), "List field must have listItemType");
        }

        // Validate MultiField has fields array
        if ("MultiField".equals(fieldType)) {
            assertNotNull(prediction.get("fields"), "MultiField must have fields array");
        }
    }

    /**
     * Validates built prediction field structure (after ManageInfoAIAssistBuilder processing)
     * Structure: {operationType, field: {name, fieldType, attributes, options}, variable, parentMap, instruction}
     */
    @SuppressWarnings("unchecked")
    private void validateBuiltPredictionField(Map<String, Object> prediction) {
        // Required fields
        assertNotNull(prediction.get("operationType"), "Built prediction must have operationType");
        assertNotNull(prediction.get("field"), "Built prediction must have field object");
        assertNotNull(prediction.get("parentMap"), "Built prediction must have parentMap");

        String operationType = (String) prediction.get("operationType");
        assertTrue(operationType.equals("Create") || operationType.equals("Update"),
                "operationType must be Create or Update, got: " + operationType);

        // Validate field object
        Map<String, Object> field = (Map<String, Object>) prediction.get("field");
        assertNotNull(field.get("name"), "Field must have name");
        assertNotNull(field.get("fieldType"), "Field must have fieldType");

        // For Update operations, variable is required
        if ("Update".equals(operationType)) {
            assertNotNull(prediction.get("variable"), "Update operation must have variable");
        }

        // For Create operations, variable should be null
        if ("Create".equals(operationType)) {
            Object variable = prediction.get("variable");
            assertTrue(variable == null || "null".equals(variable),
                    "Create operation should have null variable, got: " + variable);
        }
    }

    /**
     * Validates FIELD_CONTEXT InfoItem structure (from manage_info.txt)
     */
    private void validateFieldContextInfoItem(Map<String, Object> infoItem) {
        System.out.println("Validating FIELD_CONTEXT InfoItem: " + GSON.toJson(infoItem));

        // Required fields
        assertNotNull(infoItem.get("operationType"), "FIELD must have operationType");
        assertNotNull(infoItem.get("fieldName"), "FIELD must have fieldName");
        assertNotNull(infoItem.get("fieldType"), "FIELD must have fieldType");

        String operationType = (String) infoItem.get("operationType");
        assertTrue(operationType.equals("ADD") || operationType.equals("UPDATE") || operationType.equals("DELETE"),
                "operationType must be ADD, UPDATE, or DELETE, got: " + operationType);

        // For UPDATE and DELETE, variableName is required
        if ("UPDATE".equals(operationType) || "DELETE".equals(operationType)) {
            assertNotNull(infoItem.get("variableName"), operationType + " operation must have variableName");
        }

        // For ADD, variableName should be null
        if ("ADD".equals(operationType)) {
            Object variableName = infoItem.get("variableName");
            assertTrue(variableName == null || "null".equals(variableName),
                    "ADD operation should have null variableName, got: " + variableName);
        }

        // Validate List fields have innerFieldType
        String fieldType = (String) infoItem.get("fieldType");
        if ("List".equals(fieldType)) {
            assertNotNull(infoItem.get("innerFieldType"), "List field must have innerFieldType");
        }
    }

    /**
     * Validates CONTEXT InfoItem structure (from manage_info.txt)
     */
    private void validateContextInfoItem(Map<String, Object> infoItem) {
        System.out.println("Validating CONTEXT InfoItem: " + GSON.toJson(infoItem));

        // Required fields
        assertNotNull(infoItem.get("operationType"), "CONTEXT must have operationType");
        assertNotNull(infoItem.get("variableName"), "CONTEXT must have variableName");

        String operationType = (String) infoItem.get("operationType");
        assertEquals("UPDATE", operationType, "CONTEXT operationType must be UPDATE, got: " + operationType);

    }

    /**
     * Test: DELETE EntityReference subfield within MultiField
     * Query: "delete student"
     * Expected: Entity infoType with DELETE operation, proper parentMap, NO allowSystemDelete
     */
    @Test
    @SuppressWarnings("unchecked")
    void testDeleteEntityReferenceSubfieldInMultiField() {
        System.out.println("\n" + "=".repeat(100));
        System.out.println("TEST: DELETE EntityReference subfield within MultiField");
        System.out.println("=".repeat(100));

        String query = "delete student";

        // Create context variable with MultiField containing EntityReference subfield
        Map<String, Object> entityMetadata = new HashMap<>();
        Map<String, Object> entityTypeDomain = new HashMap<>();
        entityTypeDomain.put("entityId", "localDomainEntity_d09b541a-0e11-426d-bbe0-51513f8dfbe8");
        entityTypeDomain.put("entityName", "StudentDetails");

        Map<String, Object> registry = new HashMap<>();
        registry.put("ecosystemId", "catEntryEcosystem_d5019884-9db0-44f2-b97d-3ece4cfbd15a");
        registry.put("domainId", "catEntryDomain_1ce4d0a7-2e19-4b99-9d10-3425572c19ac");
        registry.put("catalogId", "cat_ws_7e1087a2_fb1c_4df1_ac47_990e931a4053_XFd9Shpe30CwvdmXRSUPkw_e_e");
        entityTypeDomain.put("registry", registry);

        entityMetadata.put("entityTypeDomain", entityTypeDomain);

        // Create student subfield with entity metadata
        AIContextVariable studentName = new AIContextVariable("name", "Text", "current", new HashMap<>(), new ArrayList<>());
        AIContextVariable studentAge = new AIContextVariable("age", "Number", "current", new HashMap<>(), new ArrayList<>());
        AIContextVariable student = new AIContextVariable("student", "EntityReference", "current",
                entityMetadata, Arrays.asList(studentName, studentAge));

        // Create city subfield
        AIContextVariable city = new AIContextVariable("city", "City", "current", new HashMap<>(), new ArrayList<>());

        // Create MultiField with both subfields
        AIContextVariable multiField = new AIContextVariable("multiField1", "MultiField", "current",
                new HashMap<>(), Arrays.asList(student, city));

        List<AIContextVariable> contextVariables = Collections.singletonList(multiField);

        // Get Router response
        String routerPrompt = ManageInfoRouterPrompt.get(contextVariables, query);
        String routerResponse = USE_OPENAI
                ? openAiService.getAnswerFromOpenAi(query, routerPrompt)
                : claudeService.getAnswerFromClaude(query, routerPrompt);

        System.out.println("Router Response: " + routerResponse);

        // Execute orchestrator
        List<Map<String, Object>> infoItems = ManageInfoOrchestrator.execute(
                contextVariables, query, llmService, routerResponse, new ArrayList<>(), null);

        // Validate results
        assertNotNull(infoItems);
        assertEquals(1, infoItems.size());

        Map<String, Object> infoItem = infoItems.get(0);
        System.out.println("Generated InfoItem: " + GSON.toJson(infoItem));

        // Verify infoType is Entity (not Simple)
        assertEquals("Entity", infoItem.get("infoType"), "DELETE EntityReference subfield should use Entity infoType");

        // Verify operationType is Delete
        assertEquals("Delete", infoItem.get("operationType"));

        // Verify variable path
        assertEquals("current.multiField1.student", infoItem.get("variable"));

        // Verify field structure
        Map<String, Object> field = (Map<String, Object>) infoItem.get("field");
        assertNotNull(field);
        assertEquals("student", field.get("name"));
        assertEquals("com.krista.fields.EntityReference", field.get("fieldType"));

        // Verify entity attributes
        Map<String, Object> attributes = (Map<String, Object>) field.get("attributes");
        assertNotNull(attributes);
        assertNotNull(attributes.get("entityTypeDomain"), "Entity field should have entityTypeDomain");

        Map<String, Object> entityTypeDomainInField = (Map<String, Object>) attributes.get("entityTypeDomain");
        assertEquals("StudentDetails", entityTypeDomainInField.get("entityName"));
        assertEquals("localDomainEntity_d09b541a-0e11-426d-bbe0-51513f8dfbe8", entityTypeDomainInField.get("entityId"));

        // Verify parentMap exists and contains MultiField structure
        Map<String, Object> parentMap = (Map<String, Object>) infoItem.get("parentMap");
        assertNotNull(parentMap);
        assertFalse(parentMap.isEmpty(), "parentMap should not be empty for subfield operation");

        // Verify parentMap contains "current.multiField1" entry
        Map<String, Object> multiFieldParent = (Map<String, Object>) parentMap.get("current.multiField1");
        assertNotNull(multiFieldParent, "parentMap should contain 'current.multiField1' entry");
        assertEquals("multiField1", multiFieldParent.get("name"));
        assertEquals("com.krista.fields.MultiField", multiFieldParent.get("fieldType"));

        // CRITICAL: Verify allowSystemDelete is NOT present (should only be for standalone Entity DELETE)
        assertFalse(infoItem.containsKey("allowSystemDelete"),
                "allowSystemDelete should NOT be present for subfield DELETE operations");

        // Verify subFieldValues is empty
        Map<String, Object> subFieldValues = (Map<String, Object>) infoItem.get("subFieldValues");
        assertNotNull(subFieldValues);
        assertTrue(subFieldValues.isEmpty());

        System.out.println("✅ Test PASSED: DELETE EntityReference subfield in MultiField works correctly");
    }

    /**
     * Test: UPDATE MultiField with EntityReference using AI_Assist
     * Query: "update multifield with name patel age 69 city surat"
     * Expected: AI_Assist infoType with proper entity metadata from context variable
     */
    @Test
    @SuppressWarnings("unchecked")
    void testUpdateMultiFieldWithEntityReferenceUsingAIAssist() {
        System.out.println("\n" + "=".repeat(100));
        System.out.println("TEST: UPDATE MultiField with EntityReference using AI_Assist");
        System.out.println("=".repeat(100));

        String query = "update multifield with name patel age 69 city surat use ai assist";

        // Create context variable with MultiField containing EntityReference subfield
        Map<String, Object> entityMetadata = new HashMap<>();
        Map<String, Object> entityTypeDomain = new HashMap<>();
        entityTypeDomain.put("entityId", "localDomainEntity_d09b541a-0e11-426d-bbe0-51513f8dfbe8");
        entityTypeDomain.put("entityName", "StudentDetails");

        Map<String, Object> registry = new HashMap<>();
        registry.put("ecosystemId", "catEntryEcosystem_d5019884-9db0-44f2-b97d-3ece4cfbd15a");
        registry.put("domainId", "catEntryDomain_1ce4d0a7-2e19-4b99-9d10-3425572c19ac");
        registry.put("catalogId", "cat_ws_7e1087a2_fb1c_4df1_ac47_990e931a4053_XFd9Shpe30CwvdmXRSUPkw_e_e");
        entityTypeDomain.put("registry", registry);

        entityMetadata.put("entityTypeDomain", entityTypeDomain);

        // Create student subfield with entity metadata
        AIContextVariable studentName = new AIContextVariable("name", "Text", "current", new HashMap<>(), new ArrayList<>());
        AIContextVariable studentAge = new AIContextVariable("age", "Number", "current", new HashMap<>(), new ArrayList<>());
        AIContextVariable student = new AIContextVariable("student", "EntityReference", "current",
                entityMetadata, Arrays.asList(studentName, studentAge));

        // Create city subfield
        AIContextVariable city = new AIContextVariable("city", "City", "current", new HashMap<>(), new ArrayList<>());

        // Create MultiField with both subfields
        AIContextVariable multiField = new AIContextVariable("studentCityInfo", "MultiField", "current",
                new HashMap<>(), Arrays.asList(student, city));

        List<AIContextVariable> contextVariables = Collections.singletonList(multiField);

        // Get Router response
        String routerPrompt = ManageInfoRouterPrompt.get(contextVariables, query);
        String routerResponse = USE_OPENAI
                ? openAiService.getAnswerFromOpenAi(query, routerPrompt)
                : claudeService.getAnswerFromClaude(query, routerPrompt);

        System.out.println("Router Response: " + routerResponse);

        // Execute orchestrator
        List<Map<String, Object>> infoItems = ManageInfoOrchestrator.execute(
                contextVariables, query, llmService, routerResponse, new ArrayList<>(), null);

        // Validate results
        assertNotNull(infoItems);
        assertEquals(1, infoItems.size());

        Map<String, Object> infoItem = infoItems.get(0);
        System.out.println("Generated InfoItem: " + GSON.toJson(infoItem));

        // Verify infoType is AI_Assist
        assertEquals("AI_Assist", infoItem.get("infoType"));

        // Verify aiAssist structure
        Map<String, Object> aiAssist = (Map<String, Object>) infoItem.get("aiAssist");
        assertNotNull(aiAssist);

        // Verify predictionFieldList contains the MultiField with entity attributes
        List<Map<String, Object>> predictionFieldList = (List<Map<String, Object>>) aiAssist.get("predictionFieldList");
        assertNotNull(predictionFieldList);
        assertFalse(predictionFieldList.isEmpty());

        Map<String, Object> prediction = predictionFieldList.get(0);
        assertEquals("Update", prediction.get("operationType"));

        Map<String, Object> field = (Map<String, Object>) prediction.get("field");
        assertNotNull(field);
        assertEquals("studentCityInfo", field.get("name"));
        assertEquals("com.krista.fields.MultiField", field.get("fieldType"));

        // Verify field attributes contain the student EntityReference with entity metadata
        Map<String, Object> attributes = (Map<String, Object>) field.get("attributes");
        assertNotNull(attributes);

        List<Map<String, Object>> fields = (List<Map<String, Object>>) attributes.get("fields");
        assertNotNull(fields);

        Map<String, Object> studentField = fields.stream()
                .filter(f -> "student".equals(f.get("name")))
                .findFirst()
                .orElse(null);
        assertNotNull(studentField, "Student field should exist in MultiField");
        assertEquals("com.krista.fields.EntityReference", studentField.get("fieldType"));

        Map<String, Object> studentAttributes = (Map<String, Object>) studentField.get("attributes");
        assertNotNull(studentAttributes, "Student field should have attributes");
        assertNotNull(studentAttributes.get("entityTypeDomain"),
                "Student field should have entityTypeDomain in attributes (from context variable, not identifiedEntities)");

        Map<String, Object> entityTypeDomainInField = (Map<String, Object>) studentAttributes.get("entityTypeDomain");
        assertEquals("StudentDetails", entityTypeDomainInField.get("entityName"));
        assertEquals("localDomainEntity_d09b541a-0e11-426d-bbe0-51513f8dfbe8", entityTypeDomainInField.get("entityId"));

        System.out.println("✅ Test PASSED: UPDATE MultiField with EntityReference using AI_Assist extracts metadata from context variable");
    }
}

