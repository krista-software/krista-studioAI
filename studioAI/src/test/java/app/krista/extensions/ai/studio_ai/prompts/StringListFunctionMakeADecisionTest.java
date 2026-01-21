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

import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Test cases for StringListFunctionMakeADecision.
 * <p>
 * These tests delegate to MakeADecisionPromptTest for actual LLM API calls.
 * Configure which LLM to use by setting USE_OPENAI flag in MakeADecisionPromptTest.
 * <p>
 * NOTE: These tests are DISABLED by default - they make actual LLM API calls.
 * Remove @Disabled annotation to run them manually.
 */
@Disabled
class StringListFunctionMakeADecisionTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(StringListFunctionMakeADecisionTest.class);
    private MakeADecisionPromptTest makeADecisionPromptTest;

    @BeforeEach
    void setUp() {
        // Initialize MakeADecisionPromptTest and call its setUp method
        makeADecisionPromptTest = new MakeADecisionPromptTest();
        makeADecisionPromptTest.setUp();
    }


    @Test
    void containsValueFunctionMakeADecisionTest() {
        String query = "Is Mathematics included in the subjects list?";
        List<AIContextVariable> contextVariables = List.of(
                new AIContextVariable("Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Month", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Age", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Marks", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Subjects", "List", "current", Map.of("innerType", "Text"), List.of())
        );

        String condition = makeADecisionPromptTest.getCondition(query, contextVariables);

        Assertions.assertTrue(condition.contains("\"name\":\"Subjects\""));
        Assertions.assertTrue(condition.contains("\"value\":\"Mathematics\""));
        Assertions.assertTrue(condition.contains("\"functionName\":\"ContainsValue\""));
    }

    @Test
    void containsFunctionMakeADecisionTest() {
        String query = "Check if Address contains “pune”";
        List<AIContextVariable> contextVariables = List.of(
                new AIContextVariable("Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Month", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Age", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Marks", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Address", "Text", "current", Map.of(), new ArrayList<>())
        );

        String condition = makeADecisionPromptTest.getCondition(query, contextVariables);

        Assertions.assertTrue(condition.contains("\"name\":\"Address\""));
        Assertions.assertTrue(condition.contains("\"value\":\"pune\""));
        Assertions.assertTrue(condition.contains("\"functionName\":\"Contains\""));
    }

    @Test
    void endWithFunctionMakeADecisionTest() {
        String query = "Check if Phone Number ends with 540";
        List<AIContextVariable> contextVariables = List.of(
                new AIContextVariable("Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Month", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Age", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Marks", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Phone Number", "Text", "current", Map.of(), new ArrayList<>())
        );

        String condition = makeADecisionPromptTest.getCondition(query, contextVariables);
        LOGGER.info("endWithFunctionMakeADecisionTest - Actual condition: {}", condition);

        Assertions.assertTrue(condition.contains("\"name\":\"Phone Number\""),
                "Expected condition to contain '\"name\":\"Phone Number\"' but got: " + condition);
        Assertions.assertTrue(condition.contains("\"value\":\"540\""),
                "Expected condition to contain '\"value\":\"540\"' but got: " + condition);
        Assertions.assertTrue(condition.contains("\"functionName\":\"EndsWith\""),
                "Expected condition to contain '\"functionName\":\"EndsWith\"' but got: " + condition);
    }

    @Test
    void regexMatchFunctionMakeADecisionTest() {
        String query = "Check if Phone no contains only numbers.\n";
        List<AIContextVariable> contextVariables = List.of(
                new AIContextVariable("Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Month", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Age", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Marks", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Phone no", "Text", "current", Map.of(), new ArrayList<>())
        );

        String condition = makeADecisionPromptTest.getCondition(query, contextVariables);
        LOGGER.info("regexMatchFunctionMakeADecisionTest - Actual condition: {}", condition);

        Assertions.assertTrue(condition.contains("\"name\":\"Phone no\""),
                "Expected condition to contain '\"name\":\"Phone no\"' but got: " + condition);
        Assertions.assertTrue(condition.contains("\"functionName\":\"RegexMatch\""),
                "Expected condition to contain '\"functionName\":\"RegexMatch\"' but got: " + condition);
        // Note: Regex pattern may vary depending on LLM response, so we only check for the function name
    }

    @Test
    void startWithFunctionMakeADecisionTest() {
        String query = "Check if Name starts with “Mr.”";
        List<AIContextVariable> contextVariables = List.of(
                new AIContextVariable("Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Month", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Age", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Marks", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Phone Number", "Text", "current", Map.of(), new ArrayList<>())
        );

        String condition = makeADecisionPromptTest.getCondition(query, contextVariables);

        Assertions.assertTrue(condition.contains("\"name\":\"Name\""));
        Assertions.assertTrue(condition.contains("\"value\":\"Mr.\""));
        Assertions.assertTrue(condition.contains("\"functionName\":\"StartsWith\""));
    }

    @Test
    void isNumberFunctionMakeADecision() {
        String query = "Check if Salary is a number";
        List<AIContextVariable> contextVariables = List.of(
                new AIContextVariable("Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Month", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Age", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Marks", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Salary", "Number", "current", Map.of(), new ArrayList<>())
        );

        String condition = makeADecisionPromptTest.getCondition(query, contextVariables);

        Assertions.assertTrue(condition.contains("\"name\":\"Salary\""));
        Assertions.assertTrue(condition.contains("\"functionName\":\"IsNumber\""));

    }

    @Test
    void equalToIgnoreCaseFunctionMakeADecision() {
        String query = "Do a case insensitive check to see if username and confirm username are the same.";
        List<AIContextVariable> contextVariables = List.of(
                new AIContextVariable("Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Month", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Age", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Marks", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Username", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Confirm Username", "Text", "current", Map.of(), new ArrayList<>())
        );

        String condition = makeADecisionPromptTest.getCondition(query, contextVariables);
        LOGGER.info("equalToIgnoreCaseFunctionMakeADecision - Actual condition: {}", condition);

        Assertions.assertTrue(condition.contains("\"name\":\"Username\""),
                "Expected condition to contain '\"name\":\"Username\"' but got: " + condition);
        Assertions.assertTrue(condition.contains("\"name\":\"Confirm Username\""),
                "Expected condition to contain '\"name\":\"Confirm Username\"' but got: " + condition);
        Assertions.assertTrue(condition.contains("\"functionName\":\"EqualsIgnoreCase\""),
                "Expected condition to contain '\"functionName\":\"EqualsIgnoreCase\"' but got: " + condition);
    }

    @Test
    void textToNumberFunctionMakeADecision() {
        String query = "Check if the text of aadhar is the same as aadhar number\n";
        List<AIContextVariable> contextVariables = List.of(
                new AIContextVariable("Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Month", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Age", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Marks", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Aadhar", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Aadhar Number", "Number", "current", Map.of(), new ArrayList<>())
        );

        String condition = makeADecisionPromptTest.getCondition(query, contextVariables);
        LOGGER.info("textToNumberFunctionMakeADecision - Actual condition: {}", condition);

        Assertions.assertTrue(condition.contains("\"name\":\"Aadhar\""),
                "Expected condition to contain '\"name\":\"Aadhar\"' but got: " + condition);
        Assertions.assertTrue(condition.contains("\"name\":\"Aadhar Number\""),
                "Expected condition to contain '\"name\":\"Aadhar Number\"' but got: " + condition);
        Assertions.assertTrue(condition.contains("\"functionName\":\"CompareTextToNumber\""),
                "Expected condition to contain '\"functionName\":\"CompareTextToNumber\"' but got: " + condition);
    }

    @Test
    void caseSensitiveSearchFunctionMakeADecision() {
        String query = "Do a case sensitive search for user id in password.\n";
        List<AIContextVariable> contextVariables = List.of(
                new AIContextVariable("Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Month", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Age", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Marks", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("User Id", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Password", "Text", "current", Map.of(), new ArrayList<>())
        );

        String condition = makeADecisionPromptTest.getCondition(query, contextVariables);

        Assertions.assertTrue(condition.contains("\"name\":\"User Id\""));
        Assertions.assertTrue(condition.contains("\"name\":\"Password\""));
        Assertions.assertTrue(condition.contains("\"functionName\":\"CaseSensitiveSearch\""));
    }

    @Test
    void caseInsensitiveSearchFunctionMakeADecision() {
        String query = "Search for state in address.\n";
        List<AIContextVariable> contextVariables = List.of(
                new AIContextVariable("Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Month", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Age", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Marks", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("State", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Address", "Text", "current", Map.of(), new ArrayList<>())
        );

        String condition = makeADecisionPromptTest.getCondition(query, contextVariables);
        LOGGER.info("caseInsensitiveSearchFunctionMakeADecision - Actual condition: {}", condition);

        Assertions.assertTrue(condition.contains("\"name\":\"State\""),
                "Expected condition to contain '\"name\":\"State\"' but got: " + condition);
        Assertions.assertTrue(condition.contains("\"name\":\"Address\""),
                "Expected condition to contain '\"name\":\"Address\"' but got: " + condition);
        Assertions.assertTrue(condition.contains("\"functionName\":\"CaseInSensitiveSearch\""),
                "Expected condition to contain '\"functionName\":\"CaseInSensitiveSearch\"' but got: " + condition);
    }

    @Test
    void startsWithFunctionMakeADecision() {
        String query = "Check if the product code starts with 'PROD'.\n";
        List<AIContextVariable> contextVariables = List.of(
                new AIContextVariable("Product Code", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Product Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Price", "Number", "current", Map.of(), new ArrayList<>())
        );

        String condition = makeADecisionPromptTest.getCondition(query, contextVariables);

        Assertions.assertTrue(condition.contains("\"name\":\"Product Code\""));
        Assertions.assertTrue(condition.contains("\"functionName\":\"StartsWith\"") || condition.contains("PROD"));
    }

    @Test
    void endsWithFunctionMakeADecision() {
        String query = "Check if the file name ends with '.pdf'.\n";
        List<AIContextVariable> contextVariables = List.of(
                new AIContextVariable("File Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("File Size", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Upload Date", "Date", "current", Map.of(), new ArrayList<>())
        );

        String condition = makeADecisionPromptTest.getCondition(query, contextVariables);

        Assertions.assertTrue(condition.contains("\"name\":\"File Name\""));
        Assertions.assertTrue(condition.contains("\"functionName\":\"EndsWith\"") || condition.contains(".pdf"));
    }

    @Test
    void stringLengthFunctionMakeADecision() {
        String query = "Check if the password length is greater than 8 characters.\n";
        List<AIContextVariable> contextVariables = List.of(
                new AIContextVariable("Username", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Password", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Email", "Text", "current", Map.of(), new ArrayList<>())
        );

        String condition = makeADecisionPromptTest.getCondition(query, contextVariables);

        Assertions.assertTrue(condition.contains("\"name\":\"Password\""));
        Assertions.assertTrue(condition.contains("\"functionName\":\"StringLength\"") || condition.contains("length") || condition.contains("8"));
    }

    @Test
    void trimFunctionMakeADecision() {
        String query = "Check if the trimmed username equals the original username.\n";
        List<AIContextVariable> contextVariables = List.of(
                new AIContextVariable("Username", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Email", "Text", "current", Map.of(), new ArrayList<>())
        );

        String condition = makeADecisionPromptTest.getCondition(query, contextVariables);

        Assertions.assertTrue(condition.contains("\"name\":\"Username\""));
        Assertions.assertTrue(condition.contains("\"functionName\":\"Trim\"") || condition.contains("trim"));
    }

    @Test
    void substringFunctionMakeADecision() {
        String query = "Check if the first 3 characters of the order ID equal 'ORD'.\n";
        List<AIContextVariable> contextVariables = List.of(
                new AIContextVariable("Order ID", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Customer Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Order Total", "Number", "current", Map.of(), new ArrayList<>())
        );

        String condition = makeADecisionPromptTest.getCondition(query, contextVariables);

        Assertions.assertTrue(condition.contains("\"name\":\"Order ID\""));
        Assertions.assertTrue(condition.contains("\"functionName\":\"Substring\"") || condition.contains("ORD") || condition.contains("3"));
    }
}