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

import app.krista.extensions.ai.studio_ai.config.TestConfiguration;
import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import app.krista.extensions.ai.studio_ai.dto.RouterDecision;
import app.krista.extensions.ai.studio_ai.prompts.ManageInfoRouterPrompt;
import app.krista.extensions.ai.studio_ai.service.OpenAiService;
import com.google.gson.Gson;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests for ManageInfo Router with OpenAI.
 * Tests actual LLM calls to validate router decision-making between FIELD_CONTEXT and AI_ASSIST operations.
 */
@Disabled
class ManageInfoRouterOpenAiTest {

    private static final Gson GSON = new Gson();
    private static final TestConfiguration config = TestConfiguration.getInstance();
    private OpenAiService openAiService;

    @BeforeEach
    void setUp() {
        openAiService = new OpenAiService(config.getOpenAiApiKey());
    }

    /**
     * Tests router decision for simple field creation without calculations.
     * Should route to FIELD_CONTEXT only.
     * Expected: FIELD_CONTEXT operation.
     */
    @Test
    void testScenario1_SimpleFieldCreation() {
        String query = "Create a field called customerName";
        List<AIContextVariable> contextVariables = Collections.emptyList();

        RouterDecision decision = executeRouterTest(contextVariables, query);

        assertNotNull(decision, "Router decision should not be null");
        assertTrue(decision.hasFieldContextOperation(), "Should have FIELD_CONTEXT operation");
        assertFalse(decision.hasAIAssistOperation(), "Should NOT have AI_ASSIST operation");
        System.out.println("✅ Scenario 1 passed - Simple field creation routed to FIELD_CONTEXT");
    }

    /**
     * Tests router decision for calculations requiring AI assistance.
     * Should route to AI_ASSIST only.
     * Expected: AI_ASSIST operation.
     */
    @Test
    void testScenario2_CalculationRequiringAI() {
        String query = "Calculate total as price * quantity";
        List<AIContextVariable> contextVariables = Arrays.asList(
                createVariable("price", "Number"),
                createVariable("quantity", "Number")
        );

        RouterDecision decision = executeRouterTest(contextVariables, query);

        assertNotNull(decision, "Router decision should not be null");
        assertTrue(decision.hasAIAssistOperation(), "Should have AI_ASSIST operation");
        System.out.println("✅ Scenario 2 passed - Calculation routed to AI_ASSIST");
    }

    /**
     * Tests router decision for string concatenation.
     * Should route to AI_ASSIST.
     * Expected: AI_ASSIST operation.
     */
    @Test
    void testScenario3_StringConcatenation() {
        String query = "Create fullName by combining firstName and lastName";
        List<AIContextVariable> contextVariables = Arrays.asList(
                createVariable("firstName", "Text"),
                createVariable("lastName", "Text")
        );

        RouterDecision decision = executeRouterTest(contextVariables, query);

        assertNotNull(decision, "Router decision should not be null");
        assertTrue(decision.hasAIAssistOperation(), "Should have AI_ASSIST operation");
        System.out.println("✅ Scenario 3 passed - String concatenation routed to AI_ASSIST");
    }

    /**
     * Tests router decision for updating existing field with constant value.
     * Should route to FIELD_CONTEXT since it's a simple update with a constant.
     * Expected: FIELD_CONTEXT operation.
     */
    @Test
    void testScenario4_UpdateFieldWithConstant() {
        String query = "Update status to 'Active'";
        List<AIContextVariable> contextVariables = Collections.singletonList(
                createVariable("status", "Text")
        );

        RouterDecision decision = executeRouterTest(contextVariables, query);

        assertNotNull(decision, "Router decision should not be null");
        assertTrue(decision.hasFieldContextOperation(), "Should have FIELD_CONTEXT operation");
        System.out.println("✅ Scenario 4 passed - Update with constant routed to FIELD_CONTEXT");
    }

    /**
     * Tests router decision for complex nested calculations.
     * Should route to AI_ASSIST.
     * Expected: AI_ASSIST operation.
     */
    @Test
    void testScenario5_NestedCalculations() {
        String query = "Calculate area from rectangle length and width";
        AIContextVariable rectangle = createVariable("rectangle", "MultiField");
        rectangle.getSubAIContextVariables().add(createVariable("length", "Number"));
        rectangle.getSubAIContextVariables().add(createVariable("width", "Number"));

        List<AIContextVariable> contextVariables = Collections.singletonList(rectangle);

        RouterDecision decision = executeRouterTest(contextVariables, query);

        assertNotNull(decision, "Router decision should not be null");
        assertTrue(decision.hasAIAssistOperation(), "Should have AI_ASSIST operation");
        System.out.println("✅ Scenario 5 passed - Nested calculations routed to AI_ASSIST");
    }

    /**
     * Tests router decision for list aggregation operations.
     * Should route to AI_ASSIST.
     * Expected: AI_ASSIST operation.
     */
    @Test
    void testScenario6_ListAggregation() {
        String query = "Calculate sum of all numbers";
        AIContextVariable numbers = createVariable("numbers", "List");
        numbers.getSubAIContextVariables().add(createVariable("item", "Number"));

        List<AIContextVariable> contextVariables = Collections.singletonList(numbers);

        RouterDecision decision = executeRouterTest(contextVariables, query);

        assertNotNull(decision, "Router decision should not be null");
        assertTrue(decision.hasAIAssistOperation(), "Should have AI_ASSIST operation");
        System.out.println("✅ Scenario 6 passed - List aggregation routed to AI_ASSIST");
    }

    /**
     * Tests router decision for percentage calculations.
     * Should route to AI_ASSIST.
     * Expected: AI_ASSIST operation.
     */
    @Test
    void testScenario7_PercentageCalculation() {
        String query = "Calculate discount amount as 10% of price";
        List<AIContextVariable> contextVariables = Collections.singletonList(
                createVariable("price", "Number")
        );

        RouterDecision decision = executeRouterTest(contextVariables, query);

        assertNotNull(decision, "Router decision should not be null");
        assertTrue(decision.hasAIAssistOperation(), "Should have AI_ASSIST operation");
        System.out.println("✅ Scenario 7 passed - Percentage calculation routed to AI_ASSIST");
    }

    /**
     * Tests router decision for date operations.
     * Should route to AI_ASSIST.
     * Expected: AI_ASSIST operation.
     */
    @Test
    void testScenario8_DateOperations() {
        String query = "Set dueDate to 30 days from today";
        List<AIContextVariable> contextVariables = Collections.emptyList();

        RouterDecision decision = executeRouterTest(contextVariables, query);

        assertNotNull(decision, "Router decision should not be null");
        assertTrue(decision.hasAIAssistOperation(), "Should have AI_ASSIST operation");
        System.out.println("✅ Scenario 8 passed - Date operations routed to AI_ASSIST");
    }

    /**
     * Tests router decision for boolean logic.
     * Should route to AI_ASSIST.
     * Expected: AI_ASSIST operation.
     */
    @Test
    void testScenario9_BooleanLogic() {
        String query = "Set isEligible to true if age is greater than 18";
        List<AIContextVariable> contextVariables = Collections.singletonList(
                createVariable("age", "Number")
        );

        RouterDecision decision = executeRouterTest(contextVariables, query);

        assertNotNull(decision, "Router decision should not be null");
        assertTrue(decision.hasAIAssistOperation(), "Should have AI_ASSIST operation");
        System.out.println("✅ Scenario 9 passed - Boolean logic routed to AI_ASSIST");
    }

    /**
     * Tests router decision for multiple operations in one query.
     * Should route to AI_ASSIST.
     * Expected: AI_ASSIST operation.
     */
    @Test
    void testScenario10_MultipleOperations() {
        String query = "Calculate total as price * quantity and set status to 'Processed'";
        List<AIContextVariable> contextVariables = Arrays.asList(
                createVariable("price", "Number"),
                createVariable("quantity", "Number"),
                createVariable("status", "Text")
        );

        RouterDecision decision = executeRouterTest(contextVariables, query);

        assertNotNull(decision, "Router decision should not be null");
        assertTrue(decision.hasAIAssistOperation(), "Should have AI_ASSIST operation");
        System.out.println("✅ Scenario 10 passed - Multiple operations routed to AI_ASSIST");
    }

    /**
     * Tests router decision for creating PickOne field.
     * Should route to FIELD_CONTEXT since it's creating a field with a constant value.
     * Expected: FIELD_CONTEXT operation.
     */
    @Test
    void testScenario11_CreatePickOneField() {
        String query = "Create priority as High";
        List<AIContextVariable> contextVariables = Collections.emptyList();

        RouterDecision decision = executeRouterTest(contextVariables, query);

        assertNotNull(decision, "Router decision should not be null");
        assertTrue(decision.hasFieldContextOperation(), "Should have FIELD_CONTEXT operation");
        System.out.println("✅ Scenario 11 passed - PickOne creation routed to FIELD_CONTEXT");
    }

    /**
     * Tests router decision for creating PickList field.
     * Should route to FIELD_CONTEXT since it's creating a field with constant values.
     * Expected: FIELD_CONTEXT operation.
     */
    @Test
    void testScenario12_CreatePickListField() {
        String query = "Create skills as Java, Python, JavaScript";
        List<AIContextVariable> contextVariables = Collections.emptyList();

        RouterDecision decision = executeRouterTest(contextVariables, query);

        assertNotNull(decision, "Router decision should not be null");
        assertTrue(decision.hasFieldContextOperation(), "Should have FIELD_CONTEXT operation");
        System.out.println("✅ Scenario 12 passed - PickList creation routed to FIELD_CONTEXT");
    }

    // ================================================================================
    // HELPER METHODS
    // ================================================================================

    private RouterDecision executeRouterTest(List<AIContextVariable> contextVariables, String query) {
        try {
            System.out.println("=== Testing Router Query: " + query + " ===");

            String routerPrompt = buildRouterPrompt(contextVariables, query);
            String responseText = openAiService.getAnswerFromOpenAi(query, routerPrompt);

            System.out.println("Router response: " + responseText);

            RouterDecision decision = GSON.fromJson(responseText, RouterDecision.class);
            System.out.println("Router decision: " + decision);

            return decision;

        } catch (Exception e) {
            fail("Test failed with exception: " + e.getMessage());
            return null;
        }
    }

    private String buildRouterPrompt(List<AIContextVariable> contextVariables, String query) {
        try {
            return ManageInfoRouterPrompt.get(contextVariables, query);
        } catch (Exception e) {
            fail("Failed to build router prompt: " + e.getMessage());
            return "";
        }
    }

    private AIContextVariable createVariable(String name, String fieldType) {
        return new AIContextVariable(name, fieldType, "current", new HashMap<>(), new ArrayList<>());
    }
}

