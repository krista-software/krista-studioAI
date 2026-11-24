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

import com.google.gson.Gson;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Comprehensive unit tests for {@link SystemTriggerStepBuilder}.
 *
 * <p>Tests cover both schedule-based (cron) and system-event triggers.
 * No mocking — uses real Gson/ConversationStepDeserializer. LLMService and Entities
 * are passed as null since SystemTriggerStepBuilder doesn't use them.</p>
 */
@DisplayName("SystemTriggerStepBuilder")
class SystemTriggerStepBuilderTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(SystemTriggerStepBuilderTest.class);

    private static final String BASE_STEP_JSON = """
            {"id":"CS_test","title":"A System Trigger","branch":["main"],"type":"CST_1020",\
            "branchingGroups":{},"variables":[],"attributes":{"requestInputMapping":{},\
            "requestInputExpressions":{},"scheduleType":"Time","schedules":[{"type":\
            "com.krista.net.model.scheduler.ScheduleInfo","name":"Schedule1","timezone":\
            "Asia/Calcutta","cron":"0 0 0/6 ? * 3,4,6,7 *"}]},"translations":{"type":\
            "com.krista.model.translation.MultiTranslationMap","translations":{}},"manageInfoConfig":\
            {"type":"com.krista.net.model.conv.ManageInfoConfig","preProcessingItems":[],\
            "postProcessingItems":[]}}""";

    private static final Gson GSON = new Gson();

    // =========================================================================
    // Helpers
    // =========================================================================

    @SuppressWarnings("unchecked")
    private Map<String, Object> parseResult(String json) {

        return GSON.fromJson(json, Map.class);
    }

    @SuppressWarnings("unchecked")
    private String extractCron(String resultJson) {

        Map<String, Object> result = parseResult(resultJson);
        Map<String, Object> attributes = (Map<String, Object>) result.get("attributes");
        List<Map<String, Object>> schedules = (List<Map<String, Object>>) attributes.get("schedules");
        return (String) schedules.getFirst().get("cron");
    }

    private Map<String, Object> buildScheduleContext(String time, boolean timeBasedRepetition,
                                                      List<String> months, List<String> days) {

        Map<String, Object> context = new HashMap<>();
        context.put("time", time);
        context.put("timeBasedRepetition", timeBasedRepetition);
        context.put("months", months);
        context.put("days", days);
        context.put("title", "Test Trigger");
        return context;
    }

    // =========================================================================
    // Group 1 — Schedule Trigger: Fixed Time
    // =========================================================================

    @Nested
    @DisplayName("Schedule Trigger — Fixed Time")
    class FixedTime {

        @Test
        @DisplayName("09:30 on Mon, Wed, Fri → cron 0 30 9 ? * 2,4,6 *")
        void shouldBuildCronForFixedTimeWeekdays() {

            SystemTriggerStepBuilder builder = new SystemTriggerStepBuilder(BASE_STEP_JSON);
            Map<String, Object> context = buildScheduleContext(
                    "00-9-30", false, List.of(), List.of("Mon", "Wed", "Fri"));

            String result = builder.get(context, new ArrayList<>(), new HashMap<>(), "test", null, null);
            String cron = extractCron(result);

            assertEquals("0 30 9 ? * 2,4,6 *", cron);
            LOGGER.info("Fixed time cron: {}", cron);
        }

        @Test
        @DisplayName("00:00 every day, all months → cron 0 0 0 ? * * *")
        void shouldBuildCronForMidnightEveryDay() {

            SystemTriggerStepBuilder builder = new SystemTriggerStepBuilder(BASE_STEP_JSON);
            Map<String, Object> context = buildScheduleContext(
                    "00-0-0", false, List.of(), List.of());

            String result = builder.get(context, new ArrayList<>(), new HashMap<>(), "test", null, null);
            String cron = extractCron(result);

            assertEquals("0 0 0 ? * * *", cron);
        }

        @Test
        @DisplayName("14:45 on specific months Jan, Jun, Dec → months 1,6,12")
        void shouldBuildCronWithSpecificMonths() {

            SystemTriggerStepBuilder builder = new SystemTriggerStepBuilder(BASE_STEP_JSON);
            Map<String, Object> context = buildScheduleContext(
                    "00-14-45", false, List.of("Jan", "Jun", "Dec"), List.of());

            String result = builder.get(context, new ArrayList<>(), new HashMap<>(), "test", null, null);
            String cron = extractCron(result);

            assertEquals("0 45 14 ? 1,6,12 * *", cron);
        }

        @Test
        @DisplayName("Empty months → *, empty days → *")
        void shouldUseWildcardForEmptyMonthsAndDays() {

            SystemTriggerStepBuilder builder = new SystemTriggerStepBuilder(BASE_STEP_JSON);
            Map<String, Object> context = buildScheduleContext(
                    "00-8-0", false, List.of(), List.of());

            String result = builder.get(context, new ArrayList<>(), new HashMap<>(), "test", null, null);
            String cron = extractCron(result);

            assertTrue(cron.contains("? * * *"), "Empty months/days should use * wildcards: " + cron);
        }

        @Test
        @DisplayName("23:59 on Sat and Sun → weekend days 7,1")
        void shouldBuildCronForWeekend() {

            SystemTriggerStepBuilder builder = new SystemTriggerStepBuilder(BASE_STEP_JSON);
            Map<String, Object> context = buildScheduleContext(
                    "00-23-59", false, List.of(), List.of("Sat", "Sun"));

            String result = builder.get(context, new ArrayList<>(), new HashMap<>(), "test", null, null);
            String cron = extractCron(result);

            assertEquals("0 59 23 ? * 7,1 *", cron);
        }
    }

    // =========================================================================
    // Group 2 — Schedule Trigger: Time-Based Repetition
    // =========================================================================

    @Nested
    @DisplayName("Schedule Trigger — Time-Based Repetition")
    class TimeBasedRepetition {

        @Test
        @DisplayName("Every 2 hours → hour=0/2, minutes=0")
        void shouldBuildRepeatEvery2Hours() {

            SystemTriggerStepBuilder builder = new SystemTriggerStepBuilder(BASE_STEP_JSON);
            Map<String, Object> context = buildScheduleContext(
                    "00-2-0", true, List.of(), List.of());

            String result = builder.get(context, new ArrayList<>(), new HashMap<>(), "test", null, null);
            String cron = extractCron(result);

            assertEquals("0 0 0/2 ? * * *", cron);
        }

        @Test
        @DisplayName("Every 15 minutes (hour=0) → minutes=0/15, hour=*")
        void shouldBuildRepeatEvery15Minutes() {

            SystemTriggerStepBuilder builder = new SystemTriggerStepBuilder(BASE_STEP_JSON);
            Map<String, Object> context = buildScheduleContext(
                    "00-0-15", true, List.of(), List.of());

            String result = builder.get(context, new ArrayList<>(), new HashMap<>(), "test", null, null);
            String cron = extractCron(result);

            assertEquals("0 0/15 * ? * * *", cron);
        }

        @Test
        @DisplayName("Every 30 minutes (hour=0) → minutes=0/30, hour=*")
        void shouldBuildRepeatEvery30Minutes() {

            SystemTriggerStepBuilder builder = new SystemTriggerStepBuilder(BASE_STEP_JSON);
            Map<String, Object> context = buildScheduleContext(
                    "00-0-30", true, List.of(), List.of());

            String result = builder.get(context, new ArrayList<>(), new HashMap<>(), "test", null, null);
            String cron = extractCron(result);

            assertEquals("0 0/30 * ? * * *", cron);
        }

        @Test
        @DisplayName("Every 1 hour at :30 → minutes=30, hour=0/1")
        void shouldBuildRepeatEveryHourAtMinute30() {

            SystemTriggerStepBuilder builder = new SystemTriggerStepBuilder(BASE_STEP_JSON);
            Map<String, Object> context = buildScheduleContext(
                    "00-1-30", true, List.of(), List.of());

            String result = builder.get(context, new ArrayList<>(), new HashMap<>(), "test", null, null);
            String cron = extractCron(result);

            assertEquals("0 30 0/1 ? * * *", cron);
        }

        @Test
        @DisplayName("Every 6 hours at :15 on weekdays → hour=0/6, days mapped")
        void shouldBuildRepeatEvery6HoursOnWeekdays() {

            SystemTriggerStepBuilder builder = new SystemTriggerStepBuilder(BASE_STEP_JSON);
            Map<String, Object> context = buildScheduleContext(
                    "00-6-15", true, List.of(), List.of("Mon", "Tue", "Wed", "Thu", "Fri"));

            String result = builder.get(context, new ArrayList<>(), new HashMap<>(), "test", null, null);
            String cron = extractCron(result);

            assertEquals("0 15 0/6 ? * 2,3,4,5,6 *", cron);
        }
    }

    // =========================================================================
    // Group 3 — Month and Day Mapping Completeness
    // =========================================================================

    @Nested
    @DisplayName("Month and Day Mapping")
    class MonthDayMapping {

        @Test
        @DisplayName("All 12 months mapped correctly")
        void shouldMapAll12Months() {

            SystemTriggerStepBuilder builder = new SystemTriggerStepBuilder(BASE_STEP_JSON);
            List<String> allMonths = List.of("Jan", "Feb", "Mar", "Apr", "May", "Jun",
                    "Jul", "Aug", "Sep", "Oct", "Nov", "Dec");
            Map<String, Object> context = buildScheduleContext("00-10-0", false, allMonths, List.of());

            String result = builder.get(context, new ArrayList<>(), new HashMap<>(), "test", null, null);
            String cron = extractCron(result);

            assertEquals("0 0 10 ? 1,2,3,4,5,6,7,8,9,10,11,12 * *", cron);
        }

        @Test
        @DisplayName("All 7 days mapped correctly")
        void shouldMapAll7Days() {

            SystemTriggerStepBuilder builder = new SystemTriggerStepBuilder(BASE_STEP_JSON);
            List<String> allDays = List.of("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat");
            Map<String, Object> context = buildScheduleContext("00-10-0", false, List.of(), allDays);

            String result = builder.get(context, new ArrayList<>(), new HashMap<>(), "test", null, null);
            String cron = extractCron(result);

            assertEquals("0 0 10 ? * 1,2,3,4,5,6,7 *", cron);
        }

        @Test
        @DisplayName("Single month Jan → 1")
        void shouldMapSingleMonth() {

            SystemTriggerStepBuilder builder = new SystemTriggerStepBuilder(BASE_STEP_JSON);
            Map<String, Object> context = buildScheduleContext("00-10-0", false, List.of("Jan"), List.of());

            String result = builder.get(context, new ArrayList<>(), new HashMap<>(), "test", null, null);
            String cron = extractCron(result);

            assertTrue(cron.contains("? 1 *"), "Single month should map: " + cron);
        }

        @Test
        @DisplayName("Quarter months Jan, Apr, Jul, Oct → 1,4,7,10")
        void shouldMapQuarterMonths() {

            SystemTriggerStepBuilder builder = new SystemTriggerStepBuilder(BASE_STEP_JSON);
            Map<String, Object> context = buildScheduleContext(
                    "00-9-0", false, List.of("Jan", "Apr", "Jul", "Oct"), List.of());

            String result = builder.get(context, new ArrayList<>(), new HashMap<>(), "test", null, null);
            String cron = extractCron(result);

            assertTrue(cron.contains("1,4,7,10"), "Quarter months: " + cron);
        }
    }

    // =========================================================================
    // Group 4 — System Event Trigger
    // =========================================================================

    @Nested
    @DisplayName("System Event Trigger")
    class SystemEventTrigger {

        @SuppressWarnings("unchecked")
        @Test
        @DisplayName("Matched request → sets request, invokerId, scheduleType=SystemEvent")
        void shouldSetRequestWhenMatched() {

            SystemTriggerStepBuilder builder = new SystemTriggerStepBuilder(BASE_STEP_JSON);

            Map<String, Object> request1 = new HashMap<>();
            request1.put("requestName", "GetStudents");
            request1.put("extensionName", "StudentExt");
            request1.put("invokerId", "inv_001");
            request1.put("request", Map.of("localId", "req_1", "name", "GetStudents"));

            Map<String, Object> optionsSettings = new HashMap<>();
            optionsSettings.put("requests", Map.of("req1", request1));

            Map<String, Object> context = new HashMap<>();
            context.put("matchedRequest", "GetStudents");
            context.put("matchedExtension", "StudentExt");
            context.put("inputParams", new ArrayList<>());
            context.put("title", "System Event Test");

            String result = builder.get(context, new ArrayList<>(), optionsSettings, "test", null, null);
            Map<String, Object> parsed = parseResult(result);
            Map<String, Object> attrs = (Map<String, Object>) parsed.get("attributes");

            assertEquals("SystemEvent", attrs.get("scheduleType"));
            assertNotNull(attrs.get("request"), "Request should be set");
            assertEquals("inv_001", attrs.get("extensionInvoker"));
            LOGGER.info("System event trigger result: scheduleType={}", attrs.get("scheduleType"));
        }

        @SuppressWarnings("unchecked")
        @Test
        @DisplayName("Unmatched request → no request set, no crash")
        void shouldHandleUnmatchedRequest() {

            SystemTriggerStepBuilder builder = new SystemTriggerStepBuilder(BASE_STEP_JSON);

            Map<String, Object> request1 = new HashMap<>();
            request1.put("requestName", "GetStudents");
            request1.put("extensionName", "StudentExt");
            request1.put("invokerId", "inv_001");
            request1.put("request", Map.of("name", "GetStudents"));

            Map<String, Object> optionsSettings = new HashMap<>();
            optionsSettings.put("requests", Map.of("req1", request1));

            Map<String, Object> context = new HashMap<>();
            context.put("matchedRequest", "NonExistentRequest");
            context.put("matchedExtension", "StudentExt");
            context.put("inputParams", new ArrayList<>());
            context.put("title", "Unmatched Test");

            String result = builder.get(context, new ArrayList<>(), optionsSettings, "test", null, null);
            assertNotNull(result, "Should return valid JSON even when request not found");
        }

        @SuppressWarnings("unchecked")
        @Test
        @DisplayName("System event with time → both schedule type and cron set")
        void shouldHandleSystemEventWithSchedule() {

            SystemTriggerStepBuilder builder = new SystemTriggerStepBuilder(BASE_STEP_JSON);

            Map<String, Object> request1 = new HashMap<>();
            request1.put("requestName", "ProcessOrders");
            request1.put("extensionName", "OrderExt");
            request1.put("invokerId", "inv_002");
            request1.put("request", Map.of("name", "ProcessOrders"));

            Map<String, Object> optionsSettings = new HashMap<>();
            optionsSettings.put("requests", Map.of("req1", request1));

            Map<String, Object> context = new HashMap<>();
            context.put("matchedRequest", "ProcessOrders");
            context.put("matchedExtension", "OrderExt");
            context.put("inputParams", new ArrayList<>());
            context.put("time", "00-8-0");
            context.put("timeBasedRepetition", false);
            context.put("months", List.of());
            context.put("days", List.of("Mon", "Tue", "Wed", "Thu", "Fri"));
            context.put("title", "Both Event and Schedule");

            String result = builder.get(context, new ArrayList<>(), optionsSettings, "test", null, null);
            Map<String, Object> parsed = parseResult(result);
            Map<String, Object> attrs = (Map<String, Object>) parsed.get("attributes");

            assertEquals("SystemEvent", attrs.get("scheduleType"));
            String cron = extractCron(result);
            assertEquals("0 0 8 ? * 2,3,4,5,6 *", cron);
        }
    }

    // =========================================================================
    // Group 5 — Title
    // =========================================================================

    @Nested
    @DisplayName("Title")
    class TitleTests {

        @Test
        @DisplayName("Title set from context")
        void shouldSetTitle() {

            SystemTriggerStepBuilder builder = new SystemTriggerStepBuilder(BASE_STEP_JSON);
            Map<String, Object> context = buildScheduleContext("00-10-0", false, List.of(), List.of());
            context.put("title", "My Custom Trigger");

            String result = builder.get(context, new ArrayList<>(), new HashMap<>(), "test", null, null);
            Map<String, Object> parsed = parseResult(result);

            assertEquals("My Custom Trigger", parsed.get("title"));
        }

        @Test
        @DisplayName("Null title doesn't crash")
        void shouldHandleNullTitle() {

            SystemTriggerStepBuilder builder = new SystemTriggerStepBuilder(BASE_STEP_JSON);
            Map<String, Object> context = buildScheduleContext("00-10-0", false, List.of(), List.of());
            context.put("title", null);

            String result = builder.get(context, new ArrayList<>(), new HashMap<>(), "test", null, null);
            assertNotNull(result, "Should return valid JSON even with null title");
        }
    }

    // =========================================================================
    // Group 6 — Error Handling
    // =========================================================================

    @Nested
    @DisplayName("Error Handling")
    class ErrorHandling {

        @Test
        @DisplayName("No time in context → no cron modification, title still set")
        void shouldHandleNoTimeInContext() {

            SystemTriggerStepBuilder builder = new SystemTriggerStepBuilder(BASE_STEP_JSON);
            Map<String, Object> context = new HashMap<>();
            context.put("title", "No Time Trigger");

            String result = builder.get(context, new ArrayList<>(), new HashMap<>(), "test", null, null);
            Map<String, Object> parsed = parseResult(result);

            assertEquals("No Time Trigger", parsed.get("title"));
            // Original cron should remain unchanged
            String cron = extractCron(result);
            assertNotNull(cron, "Original cron should still be present");
        }

        @Test
        @DisplayName("Empty context → returns step with original cron")
        void shouldHandleEmptyContext() {

            SystemTriggerStepBuilder builder = new SystemTriggerStepBuilder(BASE_STEP_JSON);

            String result = builder.get(new HashMap<>(), new ArrayList<>(), new HashMap<>(), "test", null, null);
            assertNotNull(result, "Should return valid JSON for empty context");
        }
    }
}
