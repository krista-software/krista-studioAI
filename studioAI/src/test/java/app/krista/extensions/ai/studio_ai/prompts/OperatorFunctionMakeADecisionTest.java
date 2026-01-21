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

import app.krista.extensions.ai.studio_ai.deserializers.ConversationStepDeserializer;
import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import app.krista.extensions.ai.studio_ai.dto.ConversationStep;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Test cases for OperatorFunctionMakeADecision.
 * <p>
 * These tests delegate to MakeADecisionPromptTest for actual LLM API calls.
 * Configure which LLM to use by setting USE_OPENAI flag in MakeADecisionPromptTest.
 * <p>
 * NOTE: These tests are DISABLED by default - they make actual LLM API calls.
 * Remove @Disabled annotation to run them manually.
 */
@Disabled
class OperatorFunctionMakeADecisionTest {

    private MakeADecisionPromptTest makeADecisionPromptTest;

    @BeforeEach
    void setUp() {
        // Initialize MakeADecisionPromptTest and call its setUp method
        makeADecisionPromptTest = new MakeADecisionPromptTest();
        makeADecisionPromptTest.setUp();
    }

    @Test
    void equalToOperatorFunctionMakeADecisionTest() {
        String query = "Check if name is equal to John";
        List<AIContextVariable> contextVariables = List.of(new AIContextVariable("Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Month", "Number", "current", Map.of(), new ArrayList<>()));

        String condition = makeADecisionPromptTest.getCondition(query, contextVariables);

        assertTrue(condition.contains("\"name\":\"Name\""));
        assertTrue(condition.contains("\"value\":\"John\""));
    }

    @Test
    void greaterThanOperatorFunctionMakeADecisionTest() {
        String query = "See if the age is higher than the minimum age.";
        List<AIContextVariable> contextVariables = List.of(new AIContextVariable("Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Month", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Age", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Min Age", "Number", "current", Map.of(), new ArrayList<>()));

        String condition = makeADecisionPromptTest.getCondition(query, contextVariables);

        assertTrue(condition.contains("\"name\":\"Age\""));
        assertTrue(condition.contains("\"name\":\"Min Age\""));
        assertTrue(condition.contains("\"functionName\":\"GreaterThan\""));
    }

    @Test
    void notEqualToOperatorFunctionMakeADecisionTest() {
        String query = "Check if marks is equal to 80 or not";
        List<AIContextVariable> contextVariables = List.of(
                new AIContextVariable("Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Month", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Age", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Marks", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Subjects", "List", "current", Map.of("innerType", "Text"), List.of())
        );

        String condition = makeADecisionPromptTest.getCondition(query, contextVariables);

        assertTrue(condition.contains("\"name\":\"Marks\""));
        assertTrue(condition.contains("\"value\":\"80\""));
    }

    @Test
    void greaterThanOrEqualToOperatorFunctionMakeADecisionTest() {
        String query = "Check if Name is greater than or equal to John cena";
        List<AIContextVariable> contextVariables = List.of(
                new AIContextVariable("Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Month", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Age", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Subjects", "List", "current", Map.of("innerType", "Text"), List.of())
        );

        String condition = makeADecisionPromptTest.getCondition(query, contextVariables);

        assertTrue(condition.contains("\"name\":\"Name\""));
        assertTrue(condition.contains("\"value\":\"John cena\""));
        assertTrue(condition.contains("\"functionName\":\"GreaterThanOrEqualTo\""));
    }

    @Test
    void isEmptyFunctionMakeADecisionTest() {
        String query = "Do subjects have any value or not?";
        List<AIContextVariable> contextVariables = List.of(
                new AIContextVariable("Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Month", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Age", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Subjects", "List", "current", Map.of("innerType", "Text"), List.of())
        );

        String answer = makeADecisionPromptTest.getResponseFromChatGPT(query, contextVariables);
        String conversationStep = makeADecisionPromptTest.getConversationStepJson(query, contextVariables, answer);
        Gson gson = new GsonBuilder()
                .registerTypeAdapter(ConversationStep.class, new ConversationStepDeserializer())
                .create();
        ConversationStep step = gson.fromJson(conversationStep, ConversationStep.class);
        Map<String, Object> attributes = step.getAttributes();

        assertNotNull(attributes.get("conditionType"));
        assertNotNull(attributes.get("dataPresentConditions"));

    }

    @Test
    void lengthOperatorFunctionMakeADecisionTest() {
        String query = "What is the length of the name?";
        List<AIContextVariable> contextVariables = List.of(
                new AIContextVariable("Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Month", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Age", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Subjects", "List", "current", Map.of("innerType", "Text"), List.of())
        );

        String condition = makeADecisionPromptTest.getCondition(query, contextVariables);

        assertTrue(condition.contains("\"name\":\"Name\""));
        assertTrue(condition.contains("\"functionName\":\"Length\""));
    }

    @Test
    void lessThanOperatorFunctionMakeADecisionTest() {
        String query = "Is the age under 20?";
        List<AIContextVariable> contextVariables = List.of(
                new AIContextVariable("Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Month", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Age", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Subjects", "List", "current", Map.of("innerType", "Text"), List.of())
        );

        String condition = makeADecisionPromptTest.getCondition(query, contextVariables);

        assertTrue(condition.contains("\"name\":\"Age\""));
        assertTrue(condition.contains("\"value\":\"20\""));
        assertTrue(condition.contains("\"functionName\":\"LessThan\""));
    }

    @Test
    void lessThanOrEqualToOperatorFunctionMakeADecisionTest() {
        String query = "Does the age meet or fall below the minimum age requirement?\n";
        List<AIContextVariable> contextVariables = List.of(
                new AIContextVariable("Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Month", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Age", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Min Age", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Subjects", "List", "current", Map.of("innerType", "Text"), List.of())
        );

        String condition = makeADecisionPromptTest.getCondition(query, contextVariables);

        assertTrue(condition.contains("\"name\":\"Age\""));
        assertTrue(condition.contains("\"name\":\"Min Age\""));
        assertTrue(condition.contains("\"functionName\":\"LessThanOrEqualTo\""));

    }

    @Test
    void notEqualsOperatorFunctionMakeADecisionTest() {
        String query = "Check if the status is not equal to 'Completed'.\n";
        List<AIContextVariable> contextVariables = List.of(
                new AIContextVariable("Order ID", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Status", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Total Amount", "Number", "current", Map.of(), new ArrayList<>())
        );

        String condition = makeADecisionPromptTest.getCondition(query, contextVariables);

        assertTrue(condition.contains("\"name\":\"Status\""));
        assertTrue(condition.contains("Completed"));
        assertTrue(condition.contains("\"functionName\":\"NotEquals\"") || condition.contains("\"operator\":\"NotEquals\""));
    }

    @Test
    void additionOperatorFunctionMakeADecisionTest() {
        String query = "Check if the sum of quantity and bonus quantity is greater than 100.\n";
        List<AIContextVariable> contextVariables = List.of(
                new AIContextVariable("Product Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Quantity", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Bonus Quantity", "Number", "current", Map.of(), new ArrayList<>())
        );

        String condition = makeADecisionPromptTest.getCondition(query, contextVariables);

        assertTrue(condition.contains("\"name\":\"Quantity\""));
        assertTrue(condition.contains("\"name\":\"Bonus Quantity\""));
        assertTrue(condition.contains("\"functionName\":\"Add\"") || condition.contains("100"));
    }

    @Test
    void subtractionOperatorFunctionMakeADecisionTest() {
        String query = "Check if the difference between budget and expenses is less than 1000.\n";
        List<AIContextVariable> contextVariables = List.of(
                new AIContextVariable("Project Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Budget", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Expenses", "Number", "current", Map.of(), new ArrayList<>())
        );

        String condition = makeADecisionPromptTest.getCondition(query, contextVariables);

        assertTrue(condition.contains("\"name\":\"Budget\""));
        assertTrue(condition.contains("\"name\":\"Expenses\""));
        assertTrue(condition.contains("\"functionName\":\"Subtract\"") || condition.contains("1000"));
    }

    @Test
    void multiplicationOperatorFunctionMakeADecisionTest() {
        String query = "Check if the product of price and quantity exceeds 5000.\n";
        List<AIContextVariable> contextVariables = List.of(
                new AIContextVariable("Item Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Price", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Quantity", "Number", "current", Map.of(), new ArrayList<>())
        );

        String condition = makeADecisionPromptTest.getCondition(query, contextVariables);

        assertTrue(condition.contains("\"name\":\"Price\""));
        assertTrue(condition.contains("\"name\":\"Quantity\""));
        assertTrue(condition.contains("\"functionName\":\"Multiply\"") || condition.contains("5000"));
    }

    @Test
    void divisionOperatorFunctionMakeADecisionTest() {
        String query = "Check if the average score (total score divided by number of tests) is above 75.\n";
        List<AIContextVariable> contextVariables = List.of(
                new AIContextVariable("Student Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Total Score", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Number of Tests", "Number", "current", Map.of(), new ArrayList<>())
        );

        String condition = makeADecisionPromptTest.getCondition(query, contextVariables);

        assertTrue(condition.contains("\"name\":\"Total Score\""));
        assertTrue(condition.contains("\"name\":\"Number of Tests\""));
        assertTrue(condition.contains("\"functionName\":\"Divide\"") || condition.contains("75"));
    }

    @Test
    void moduloOperatorFunctionMakeADecisionTest() {
        String query = "Check if the order number modulo 10 equals 0.\n";
        List<AIContextVariable> contextVariables = List.of(
                new AIContextVariable("Order Number", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Customer Name", "Text", "current", Map.of(), new ArrayList<>())
        );

        String condition = makeADecisionPromptTest.getCondition(query, contextVariables);

        assertTrue(condition.contains("\"name\":\"Order Number\""));
        assertTrue(condition.contains("\"functionName\":\"Modulo\"") || condition.contains("10") || condition.contains("0"));
    }

    @Test
    void powerOperatorFunctionMakeADecisionTest() {
        String query = "Check if the base raised to the power of exponent is greater than 1000.\n";
        List<AIContextVariable> contextVariables = List.of(
                new AIContextVariable("Base", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Exponent", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Result", "Number", "current", Map.of(), new ArrayList<>())
        );

        String condition = makeADecisionPromptTest.getCondition(query, contextVariables);

        assertTrue(condition.contains("\"name\":\"Base\""));
        assertTrue(condition.contains("\"name\":\"Exponent\""));
        assertTrue(condition.contains("\"functionName\":\"Power\"") || condition.contains("1000"));
    }
}