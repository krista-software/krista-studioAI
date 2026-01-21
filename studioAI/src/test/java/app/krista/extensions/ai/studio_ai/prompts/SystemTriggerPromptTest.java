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
import app.krista.extensions.ai.studio_ai.service.ClaudeService;
import app.krista.extensions.ai.studio_ai.service.OpenAiService;
import app.krista.extensions.ai.studio_ai.service.PromptProviderFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.Constants.GSON;
import static app.krista.extensions.ai.studio_ai.constants.StepType.SYSTEM_TRIGGER;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Test cases for SystemTriggerPrompt.
 * <p>
 * These tests make actual LLM API calls to verify prompt generation.
 * Configure which LLM to use by setting USE_OPENAI flag.
 * <p>
 * NOTE: These tests are DISABLED by default - they make actual LLM API calls.
 * Remove @Disabled annotation to run them manually.
 */
@Disabled
class SystemTriggerPromptTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(SystemTriggerPromptTest.class);
    private static final TestConfiguration config = TestConfiguration.getInstance();

    // Configure which LLM to use: true for OpenAI, false for Claude
    private static final boolean USE_OPENAI = true;

    private OpenAiService openAiService;
    private ClaudeService claudeService;

    @BeforeEach
    void setUp() {
        if (USE_OPENAI) {
            String apiKey = config.getOpenAiApiKey();
            if (apiKey == null || apiKey.trim().isEmpty()) {
                throw new IllegalStateException("OpenAI API key not configured in test.properties");
            }
            openAiService = new OpenAiService(apiKey);
            LOGGER.info("Using OpenAI for tests");
        } else {
            String apiKey = config.getClaudeApiKey();
            if (apiKey == null || apiKey.trim().isEmpty()) {
                throw new IllegalStateException("Claude API key not configured in test.properties");
            }
            claudeService = new ClaudeService(apiKey);
            LOGGER.info("Using Claude for tests");
        }
    }


    @SuppressWarnings("unchecked")
    @Test
    void testScheduleAt1040am() {
        String query = "Schedule at 10:40am";
        Map<String, Object> contextRequests = Map.of(
                "name", "Get Session for active user",
                "inputParams", new ArrayList<>()
        );
        String response = getResponseFromChatGPT(query, contextRequests);
        Map<String, Object> result = GSON.fromJson(response, Map.class);

        assertNotNull(result.get("time"));
        assertNotNull(result.get("timeBasedRepetition"));
        assertNotNull(result.get("months"));
        assertNotNull(result.get("days"));
        assertEquals("00-10-40", result.get("time"));
        assertEquals(false, result.get("timeBasedRepetition"));
    }

    @SuppressWarnings("unchecked")
    @Test
    void testScheduleAt852pm() {
        String query = "Schedule at 8:52pm";
        Map<String, Object> contextRequests = Map.of(
                "name", "Get Session inbox id",
                "inputParams", List.of(Map.of("name", "AccountId", "type", "Text"))
        );
        String response = getResponseFromChatGPT(query, contextRequests);
        Map<String, Object> result = GSON.fromJson(response, Map.class);

        assertNotNull(result.get("time"));
        assertNotNull(result.get("timeBasedRepetition"));
        assertNotNull(result.get("months"));
        assertNotNull(result.get("days"));
        assertEquals("00-20-52", result.get("time"));
        assertEquals(false, result.get("timeBasedRepetition"));
    }

    @SuppressWarnings("unchecked")
    @Test
    void testScheduleAt2143() {
        String query = "Schedule at 21:43";
        Map<String, Object> contextRequests = Map.of(
                "name", "Get Session inbox id for active user",
                "inputParams", List.of(Map.of("name", "SessionId", "type", "Text"))
        );
        String response = getResponseFromChatGPT(query, contextRequests);
        Map<String, Object> result = GSON.fromJson(response, Map.class);

        assertNotNull(result.get("time"));
        assertNotNull(result.get("timeBasedRepetition"));
        assertNotNull(result.get("months"));
        assertNotNull(result.get("days"));
        assertEquals("00-21-43", result.get("time"));
        assertEquals(false, result.get("timeBasedRepetition"));
    }

    @SuppressWarnings("unchecked")
    @Test
    void testScheduleEveryWednesdayFriday() {
        String query = "Schedule at 11:53am on every Wednesdays and Fridays";
        Map<String, Object> contextRequests = Map.of(
                "name", "Get Session for active user",
                "inputParams", new ArrayList<>()
        );
        String response = getResponseFromChatGPT(query, contextRequests);
        Map<String, Object> result = GSON.fromJson(response, Map.class);

        assertNotNull(result.get("time"));
        assertNotNull(result.get("timeBasedRepetition"));
        assertNotNull(result.get("months"));
        assertNotNull(result.get("days"));
        assertEquals("00-11-53", result.get("time"));
        assertEquals(false, result.get("timeBasedRepetition"));
        assertTrue(((List<?>) result.get("days")).contains("Wed"));
        assertTrue(((List<?>) result.get("days")).contains("Fri"));
    }

    @SuppressWarnings("unchecked")
    @Test
    void testScheduleEveryTueSunMarchJuly() {
        String query = "Schedule at 5:34 on every Tue, sun of every march and July";
        Map<String, Object> contextRequests = Map.of(
                "name", "Get Session inbox id for active user",
                "inputParams", List.of(Map.of("name", "SessionId", "type", "Text"))
        );
        String response = getResponseFromChatGPT(query, contextRequests);
        LOGGER.info("testScheduleEveryTueSunMarchJuly - LLM response: {}", response);
        Map<String, Object> result = GSON.fromJson(response, Map.class);

        assertNotNull(result.get("time"), "Expected 'time' field in response: " + response);
        assertNotNull(result.get("timeBasedRepetition"), "Expected 'timeBasedRepetition' field in response: " + response);
        assertNotNull(result.get("months"), "Expected 'months' field in response: " + response);
        assertNotNull(result.get("days"), "Expected 'days' field in response: " + response);

        // Accept both zero-padded and non-zero-padded formats: "00-05-34" or "00-5-34"
        String time = (String) result.get("time");
        assertTrue(time.equals("00-05-34") || time.equals("00-5-34"),
                "Expected time '00-05-34' or '00-5-34' but got: " + time);
        assertEquals(false, result.get("timeBasedRepetition"), "Expected timeBasedRepetition 'false' but got: " + result.get("timeBasedRepetition"));

        List<?> months = (List<?>) result.get("months");
        LOGGER.info("testScheduleEveryTueSunMarchJuly - Months: {}", months);
        assertTrue(months.contains("Mar"), "Expected months to contain 'Mar' but got: " + months);
        assertTrue(months.contains("Jul"), "Expected months to contain 'Jul' but got: " + months);

        List<?> days = (List<?>) result.get("days");
        LOGGER.info("testScheduleEveryTueSunMarchJuly - Days: {}", days);
        assertTrue(days.contains("Tue"), "Expected days to contain 'Tue' but got: " + days);
        assertTrue(days.contains("Sun"), "Expected days to contain 'Sun' but got: " + days);
    }

    @SuppressWarnings("unchecked")
    @Test
    void testEvery43Minutes() {
        String query = "Every 43 minutes";
        Map<String, Object> contextRequests = Map.of(
                "name", "Get Session for active user",
                "inputParams", new ArrayList<>()
        );
        String response = getResponseFromChatGPT(query, contextRequests);
        Map<String, Object> result = GSON.fromJson(response, Map.class);

        assertNotNull(result.get("time"));
        assertNotNull(result.get("timeBasedRepetition"));
        assertNotNull(result.get("months"));
        assertNotNull(result.get("days"));
        assertEquals("00-00-43", result.get("time"));
        assertEquals(true, result.get("timeBasedRepetition"));
    }

    @SuppressWarnings("unchecked")
    @Test
    void testEvery3Hours() {
        String query = "Every 3 hours";
        Map<String, Object> contextRequests = Map.of(
                "name", "Get Session inbox id",
                "inputParams", List.of(Map.of("name", "AccountId", "type", "Text"))
        );
        String response = getResponseFromChatGPT(query, contextRequests);
        Map<String, Object> result = GSON.fromJson(response, Map.class);

        assertNotNull(result.get("time"));
        assertNotNull(result.get("timeBasedRepetition"));
        assertNotNull(result.get("months"));
        assertNotNull(result.get("days"));
        assertEquals("00-03-00", result.get("time"));
        assertEquals(true, result.get("timeBasedRepetition"));
    }

    @SuppressWarnings("unchecked")
    @Test
    void testEvery5HoursAt54Minutes() {
        String query = "Every 5hours at 54 minutes";
        Map<String, Object> contextRequests = Map.of(
                "name", "Get Session inbox id for active user",
                "inputParams", List.of(Map.of("name", "SessionId", "type", "Text"))
        );
        String response = getResponseFromChatGPT(query, contextRequests);
        Map<String, Object> result = GSON.fromJson(response, Map.class);

        assertNotNull(result.get("time"));
        assertNotNull(result.get("timeBasedRepetition"));
        assertNotNull(result.get("months"));
        assertNotNull(result.get("days"));
        assertEquals("00-05-54", result.get("time"));
        assertEquals(true, result.get("timeBasedRepetition"));
    }

    @SuppressWarnings("unchecked")
    @Test
    void testEvery5HoursOnSpecificDays() {
        String query = "Every 5 hours on mon, thursday and Saturdays";
        Map<String, Object> contextRequests = Map.of(
                "name", "Generate Spreadsheet",
                "inputParams", List.of(
                        Map.of("name", "Data", "type", "File"),
                        Map.of("name", "File type", "type", "Text")
                )
        );
        String response = getResponseFromChatGPT(query, contextRequests);
        LOGGER.info("testEvery5HoursOnSpecificDays - LLM response: {}", response);
        Map<String, Object> result = GSON.fromJson(response, Map.class);

        assertNotNull(result.get("time"), "Expected 'time' field in response: " + response);
        assertNotNull(result.get("timeBasedRepetition"), "Expected 'timeBasedRepetition' field in response: " + response);
        assertNotNull(result.get("months"), "Expected 'months' field in response: " + response);
        assertNotNull(result.get("days"), "Expected 'days' field in response: " + response);

        // Accept both zero-padded and non-zero-padded formats: "00-05-00" or "00-5-00"
        String time = (String) result.get("time");
        assertTrue(time.equals("00-05-00") || time.equals("00-5-00"),
                "Expected time '00-05-00' or '00-5-00' but got: " + time);
        assertEquals(true, result.get("timeBasedRepetition"), "Expected timeBasedRepetition 'true' but got: " + result.get("timeBasedRepetition"));

        List<?> days = (List<?>) result.get("days");
        LOGGER.info("testEvery5HoursOnSpecificDays - Days: {}", days);
        assertTrue(days.contains("Mon"), "Expected days to contain 'Mon' but got: " + days);
        assertTrue(days.contains("Thu"), "Expected days to contain 'Thu' but got: " + days);
        assertTrue(days.contains("Sat"), "Expected days to contain 'Sat' but got: " + days);
    }

    @SuppressWarnings("unchecked")
    @Test
    void testEvery54MinutesOnMondayJuneAugust() {
        String query = "Every 54 minutes on Monday of June and august";
        Map<String, Object> contextRequests = Map.of(
                "name", "Parse Spreadsheet",
                "inputParams", List.of(
                        Map.of("name", "File", "type", "File"),
                        Map.of("name", "Sheet Name", "type", "Text"),
                        Map.of("name", "Has Header", "type", "Boolean")
                )
        );
        String response = getResponseFromChatGPT(query, contextRequests);
        Map<String, Object> result = GSON.fromJson(response, Map.class);

        assertNotNull(result.get("time"));
        assertNotNull(result.get("timeBasedRepetition"));
        assertNotNull(result.get("months"));
        assertNotNull(result.get("days"));
        assertEquals("00-00-54", result.get("time"));
        assertEquals(true, result.get("timeBasedRepetition"));
        assertTrue(((List<?>) result.get("months")).contains("Jun"));
        assertTrue(((List<?>) result.get("months")).contains("Aug"));
    }

    @SuppressWarnings("unchecked")
    @Test
    void testEveryDayAt9AM() {
        String query = "Every day at 9:00 AM";
        Map<String, Object> contextRequests = Map.of(
                "name", "Daily Report Generator",
                "inputParams", List.of(Map.of("name", "ReportDate", "type", "Date"))
        );
        String response = getResponseFromChatGPT(query, contextRequests);
        Map<String, Object> result = GSON.fromJson(response, Map.class);

        assertNotNull(result.get("time"));
        assertNotNull(result.get("timeBasedRepetition"));
        assertEquals("09-00-00", result.get("time"));
        assertEquals(true, result.get("timeBasedRepetition"));
    }

    @SuppressWarnings("unchecked")
    @Test
    void testEveryWeekdayAt5PM() {
        String query = "Every weekday at 5:00 PM";
        Map<String, Object> contextRequests = Map.of(
                "name", "End of Day Summary",
                "inputParams", List.of(Map.of("name", "Date", "type", "Date"))
        );
        String response = getResponseFromChatGPT(query, contextRequests);
        Map<String, Object> result = GSON.fromJson(response, Map.class);

        assertNotNull(result.get("time"));
        assertNotNull(result.get("timeBasedRepetition"));
        assertNotNull(result.get("days"));
        assertEquals("17-00-00", result.get("time"));
        assertEquals(true, result.get("timeBasedRepetition"));

        List<?> days = (List<?>) result.get("days");
        assertTrue(days.contains("Mon") || days.contains("Monday"));
        assertTrue(days.contains("Tue") || days.contains("Tuesday"));
        assertTrue(days.contains("Wed") || days.contains("Wednesday"));
        assertTrue(days.contains("Thu") || days.contains("Thursday"));
        assertTrue(days.contains("Fri") || days.contains("Friday"));
    }

    @SuppressWarnings("unchecked")
    @Test
    void testFirstDayOfMonthAt8AM() {
        String query = "First day of every month at 8:00 AM";
        Map<String, Object> contextRequests = Map.of(
                "name", "Monthly Report",
                "inputParams", List.of(Map.of("name", "Month", "type", "Text"))
        );
        String response = getResponseFromChatGPT(query, contextRequests);
        Map<String, Object> result = GSON.fromJson(response, Map.class);

        assertNotNull(result.get("time"));
        assertNotNull(result.get("timeBasedRepetition"));
        assertEquals("08-00-00", result.get("time"));
        assertEquals(true, result.get("timeBasedRepetition"));
    }

    @SuppressWarnings("unchecked")
    @Test
    void testEvery30MinutesOnWeekends() {
        String query = "Every 30 minutes on Saturday and Sunday";
        Map<String, Object> contextRequests = Map.of(
                "name", "Weekend Monitor",
                "inputParams", List.of(Map.of("name", "Timestamp", "type", "DateTime"))
        );
        String response = getResponseFromChatGPT(query, contextRequests);
        Map<String, Object> result = GSON.fromJson(response, Map.class);

        assertNotNull(result.get("time"));
        assertNotNull(result.get("timeBasedRepetition"));
        assertNotNull(result.get("days"));
        assertEquals("00-00-30", result.get("time"));
        assertEquals(true, result.get("timeBasedRepetition"));

        List<?> days = (List<?>) result.get("days");
        assertTrue(days.contains("Sat") || days.contains("Saturday"));
        assertTrue(days.contains("Sun") || days.contains("Sunday"));
    }

    @SuppressWarnings("unchecked")
    @Test
    void testQuarterlyOnFirstMonday() {
        String query = "First Monday of January, April, July, and October at 10:00 AM";
        Map<String, Object> contextRequests = Map.of(
                "name", "Quarterly Review",
                "inputParams", List.of(Map.of("name", "Quarter", "type", "Text"))
        );
        String response = getResponseFromChatGPT(query, contextRequests);
        Map<String, Object> result = GSON.fromJson(response, Map.class);

        assertNotNull(result.get("time"));
        assertNotNull(result.get("timeBasedRepetition"));
        assertNotNull(result.get("months"));
        assertNotNull(result.get("days"));
        assertEquals("10-00-00", result.get("time"));
        assertEquals(true, result.get("timeBasedRepetition"));

        List<?> months = (List<?>) result.get("months");
        assertTrue(months.contains("Jan") || months.contains("January"));
        assertTrue(months.contains("Apr") || months.contains("April"));
        assertTrue(months.contains("Jul") || months.contains("July"));
        assertTrue(months.contains("Oct") || months.contains("October"));

        List<?> days = (List<?>) result.get("days");
        assertTrue(days.contains("Mon") || days.contains("Monday"));
    }

    /**
     * Helper method to get response from LLM (OpenAI or Claude based on configuration)
     */
    String getResponseFromChatGPT(String query, Map<String, Object> requests) {
        PromptBuilder promptBuilder = PromptProviderFactory.get(SYSTEM_TRIGGER.toString(), null, requests, query);
        assert promptBuilder != null;
        String prompt = promptBuilder.build();

        LOGGER.info("Generated prompt: {}", prompt);

        String response;
        if (USE_OPENAI) {
            response = openAiService.getAnswerFromOpenAi(prompt, null);
        } else {
            response = claudeService.getAnswerFromClaude(prompt, null, null, null, null);
        }

        LOGGER.info("LLM raw response: {}", response);
        return response;
    }

}