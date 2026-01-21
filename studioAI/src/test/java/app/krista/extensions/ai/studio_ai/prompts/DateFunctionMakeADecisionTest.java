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
 * Test cases for DateFunctionMakeADecision.
 * <p>
 * These tests delegate to MakeADecisionPromptTest for actual LLM API calls.
 * Configure which LLM to use by setting USE_OPENAI flag in MakeADecisionPromptTest.
 * <p>
 * NOTE: These tests are DISABLED by default - they make actual LLM API calls.
 * Remove @Disabled annotation to run them manually.
 */
@Disabled
class DateFunctionMakeADecisionTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(DateFunctionMakeADecisionTest.class);

    private MakeADecisionPromptTest makeADecisionPromptTest;

    @BeforeEach
    void setUp() {
        // Initialize MakeADecisionPromptTest and call its setUp method
        makeADecisionPromptTest = new MakeADecisionPromptTest();
        makeADecisionPromptTest.setUp();
    }

    @Test
    void dateInRangeFunctionTest() {
        String query = "Check if the date of attendance was during the blockchain event\n";
        String query2 = "Check if October 1st 2024 is within the range January 1st 2024 to December 22nd 2024\n";

        List<AIContextVariable> contextVariables = List.of(new AIContextVariable("Date of attendance", "Date", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Blockchain event", "Date Range", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Employee ID", "Number", "current", Map.of(), new ArrayList<>()));

        String condition = "";
        String condition2 = "";

        try {
            condition = makeADecisionPromptTest.getCondition(query, contextVariables);
            LOGGER.info("Test 1 - Condition: {}", condition);
        } catch (Exception e) {
            LOGGER.error("Test 1 - Error getting condition", e);
            throw e;
        }

        try {
            condition2 = makeADecisionPromptTest.getCondition(query2, contextVariables);
            LOGGER.info("Test 2 - Condition: {}", condition2);
        } catch (Exception e) {
            LOGGER.error("Test 2 - Error getting condition", e);
            throw e;
        }

        Assertions.assertTrue(condition.contains("\"name\":\"Date of attendance\""), "Condition should contain 'Date of attendance': " + condition);
        Assertions.assertTrue(condition.contains("\"name\":\"Blockchain event\""), "Condition should contain 'Blockchain event': " + condition);
        Assertions.assertTrue(condition.contains("\"functionName\":\"DateInRange\""), "Condition should contain 'DateInRange': " + condition);

        Assertions.assertTrue(condition2.contains("\"functionName\":\"DateInRange\""), "Condition2 should contain 'DateInRange': " + condition2);
        Assertions.assertTrue(condition2.contains("\"argLabel\":\"date to find\""), "Condition2 should contain 'date to find': " + condition2);
        Assertions.assertTrue(condition2.contains("\"fromDisplayValue\":\"2024-01-01\""), "Condition2 should contain '2024-01-01': " + condition2);

    }

    @Test
    void dateRangeOverlapFunctionTest() {
        String query = "Return True if the AI Event Dates overlaps with the Blockchain event\n";

        List<AIContextVariable> contextVariables = List.of(new AIContextVariable("AI Event Dates", "Date Range", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Blockchain event", "Date Range", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Employee ID", "Number", "current", Map.of(), new ArrayList<>()));

        String condition = makeADecisionPromptTest.getCondition(query, contextVariables);

        Assertions.assertTrue(condition.contains("\"name\":\"AI Event Dates\""));
        Assertions.assertTrue(condition.contains("\"name\":\"Blockchain event\""));
        Assertions.assertTrue(condition.contains("\"functionName\":\"DateRangesOverlaps\""));

    }

    @Test
    void dateTimeInRangeFunctionTest() {
        String query = "Check if the candidate attended an interview between 5th July 2024 3:00 PM to 19th July 2024 7:00 PM \n";
        List<AIContextVariable> contextVariables = List.of(new AIContextVariable("Interview Date", "DateTime", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Interview Date", "Date", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Candidate ID", "Number", "current", Map.of(), new ArrayList<>()));

        String condition = makeADecisionPromptTest.getCondition(query, contextVariables);
        Assertions.assertTrue(condition.contains("\"functionName\":\"DateTimeInRange\""));
        Assertions.assertTrue(condition.contains("\"fromDisplayValue\":\"2024-07-05 15:00\""));
        Assertions.assertTrue(condition.contains("\"toDisplayValue\":\"2024-07-19 19:00\""));

    }

    @Test
    void dateTimeInRangeFunctionTest2() {
        String query = "Check if 3rd October 2024, 2:30 PM is within the date and time range from 2nd October 2024, 9:00 AM to 4th October 2024, 6:00 PM.\n";
        List<AIContextVariable> contextVariables = List.of(new AIContextVariable("Interview Date", "DateTime", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Interview Date", "Date", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Candidate ID", "Number", "current", Map.of(), new ArrayList<>()));

        String condition = makeADecisionPromptTest.getCondition(query, contextVariables);
        Assertions.assertTrue(condition.contains("\"functionName\":\"DateTimeInRange\""));
        Assertions.assertTrue(condition.contains("\"fromDisplayValue\":\"2024-10-02 09:00\""));
        Assertions.assertTrue(condition.contains("\"toDisplayValue\":\"2024-10-04 18:00\""));

    }

    @Test
    void dateTimeInRangeOverlapFunctionTest() {
        String query = "Check if the Series B funding dates clashes with the following date range : 1st August 2024 9 AM to 15th August 2024 4 PM including time.\n";

        List<AIContextVariable> contextVariables = List.of(new AIContextVariable("Series B funding dates", "DateTime Range", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Date Range", "Date Range", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Employee ID", "Number", "current", Map.of(), new ArrayList<>()));

        String condition = makeADecisionPromptTest.getCondition(query, contextVariables);

        Assertions.assertTrue(condition.contains("\"functionName\":\"DateTimeRangesOverlaps\""));
        Assertions.assertTrue(condition.contains("\"fromDisplayValue\":\"2024-08-01 09:00\""));
        Assertions.assertTrue(condition.contains("\"toDisplayValue\":\"2024-08-15 16:00\""));
        Assertions.assertTrue(condition.contains("\"name\":\"Series B funding dates\""));

    }

    @Test
    void dateTimeInRangeOverlapFunctionTest2() {
        String query = "Check if the date and time range from 15th August 2024, 10:00 AM to 15th August 2024, 2:00 PM overlaps with the date and time range from 15th August 2024, 1:00 PM to 15th August 2024, 5:00 PM.\n";

        List<AIContextVariable> contextVariables = List.of(new AIContextVariable("Series B funding dates", "DateTime Range", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Date Range", "Date Range", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Employee ID", "Number", "current", Map.of(), new ArrayList<>()));

        String condition = makeADecisionPromptTest.getCondition(query, contextVariables);

        Assertions.assertTrue(condition.contains("\"functionName\":\"DateTimeRangesOverlaps\""));
        Assertions.assertTrue(condition.contains("\"fromDisplayValue\":\"2024-08-15 10:00\""));
        Assertions.assertTrue(condition.contains("\"toDisplayValue\":\"2024-08-15 14:00\""));
        Assertions.assertTrue(condition.contains("\"fromDisplayValue\":\"2024-08-15 13:00\""));
        Assertions.assertTrue(condition.contains("\"toDisplayValue\":\"2024-08-15 17:00\""));

    }

    @Test
    void isSubDateRangeFunctionTest() {
        String query = "Check if the requested leave date range falls within the allowed leave date range.\n";

        List<AIContextVariable> contextVariables = List.of(new AIContextVariable("Requested Leave Date Range", "Date Range", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Allowed Leave Dates", "Date Range", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Employee ID", "Number", "current", Map.of(), new ArrayList<>()));

        String condition = makeADecisionPromptTest.getCondition(query, contextVariables);

        Assertions.assertTrue(condition.contains("\"functionName\":\"IsSubDateRange\""));
        Assertions.assertTrue(condition.contains("\"name\":\"Requested Leave Date Range\""));
        Assertions.assertTrue(condition.contains("\"name\":\"Allowed Leave Dates\""));

    }

    @Test
    void isFutureDateFunctionTest() {
        String query = "Check if the Project End Date is a future date or not.\n";
        List<AIContextVariable> contextVariables = List.of(new AIContextVariable("Project End Date", "Date", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Project Start Date", "Date", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Employee ID", "Number", "current", Map.of(), new ArrayList<>()));

        String condition = makeADecisionPromptTest.getCondition(query, contextVariables);

        Assertions.assertTrue(condition.contains("\"functionName\":\"IsFutureDate\""));
        Assertions.assertTrue(condition.contains("\"name\":\"Project End Date\""));

    }

    @Test
    void isFutureDateFunctionTest2() {
        String query = "Check if 1st January 2025 is a future date compared to today's date.\n";
        List<AIContextVariable> contextVariables = List.of(new AIContextVariable("Project End Date", "Date", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Project Start Date", "Date", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Employee ID", "Number", "current", Map.of(), new ArrayList<>()));

        String condition = makeADecisionPromptTest.getCondition(query, contextVariables);

        Assertions.assertTrue(condition.contains("\"functionName\":\"IsFutureDate\""));
    }

    @Test
    void isPastDateFunctionTest() {
        String query = "Check if we have already passed the Project Deadline.\n";
        List<AIContextVariable> contextVariables = List.of(new AIContextVariable("Project Deadline", "Date", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Project Start Date", "Date", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Employee ID", "Number", "current", Map.of(), new ArrayList<>()));

        String condition = makeADecisionPromptTest.getCondition(query, contextVariables);

        Assertions.assertTrue(condition.contains("\"functionName\":\"IsPastDate\""));
        Assertions.assertTrue(condition.contains("\"name\":\"Project Deadline\""));
    }

    @Test
    void isPresentDateFunctionTest() {
        String query = "Check if the Project start date comes before the end date.";
        List<AIContextVariable> contextVariables = List.of(new AIContextVariable("Project Start Date", "Date", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Project End Date", "Date", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Employee ID", "Number", "current", Map.of(), new ArrayList<>()));

        String condition = makeADecisionPromptTest.getCondition(query, contextVariables);

        Assertions.assertTrue(condition.contains("\"functionName\":\"IsPrecedingDate\""));
        Assertions.assertTrue(condition.contains("\"name\":\"Project Start Date\""));
    }

    @Test
    void isSubsequentDateFunctionTest() {
        String query = "Check if the Sales date comes after the Project End Date\n";
        List<AIContextVariable> contextVariables = List.of(new AIContextVariable("Sales Date", "Date", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Project End Date", "Date", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Employee ID", "Number", "current", Map.of(), new ArrayList<>()));

        String condition = makeADecisionPromptTest.getCondition(query, contextVariables);

        Assertions.assertTrue(condition.contains("\"functionName\":\"IsSubsequentDate\""));
        Assertions.assertTrue(condition.contains("\"name\":\"Sales Date\""));
    }

    @Test
    void dateEqualsFunctionTest() {
        String query = "Check if the Invoice Date equals the Payment Date.\n";
        List<AIContextVariable> contextVariables = List.of(new AIContextVariable("Invoice Date", "Date", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Payment Date", "Date", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Transaction ID", "Number", "current", Map.of(), new ArrayList<>()));

        String condition = makeADecisionPromptTest.getCondition(query, contextVariables);

        Assertions.assertTrue(condition.contains("\"functionName\":\"DateEquals\"") || condition.contains("\"operator\":\"Equals\""));
        Assertions.assertTrue(condition.contains("\"name\":\"Invoice Date\""));
        Assertions.assertTrue(condition.contains("\"name\":\"Payment Date\""));
    }

    @Test
    void dateTimeEqualsFunctionTest() {
        String query = "Check if the Meeting Start Time equals 15th November 2024, 3:00 PM.\n";
        List<AIContextVariable> contextVariables = List.of(new AIContextVariable("Meeting Start Time", "DateTime", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Meeting End Time", "DateTime", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Meeting ID", "Number", "current", Map.of(), new ArrayList<>()));

        String condition = makeADecisionPromptTest.getCondition(query, contextVariables);

        Assertions.assertTrue(condition.contains("\"functionName\":\"DateTimeEquals\"") || condition.contains("\"displayValue\":\"2024-11-15 15:00\""));
        Assertions.assertTrue(condition.contains("\"name\":\"Meeting Start Time\""));
    }

    @Test
    void dateRangeDurationFunctionTest() {
        String query = "Check if the duration of the Training Period is more than 30 days.\n";
        List<AIContextVariable> contextVariables = List.of(new AIContextVariable("Training Period", "Date Range", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Employee Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Department", "Text", "current", Map.of(), new ArrayList<>()));

        String condition = makeADecisionPromptTest.getCondition(query, contextVariables);

        Assertions.assertTrue(condition.contains("\"name\":\"Training Period\""));
        Assertions.assertTrue(condition.contains("30") || condition.contains("days"));
    }

}