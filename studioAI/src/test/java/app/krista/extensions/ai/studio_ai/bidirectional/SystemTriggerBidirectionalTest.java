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

package app.krista.extensions.ai.studio_ai.bidirectional;

import app.krista.extensions.ai.studio_ai.config.TestConfiguration;
import app.krista.extensions.ai.studio_ai.dto.ConversationMessage;
import app.krista.extensions.ai.studio_ai.prompts.SystemTriggerAnalysisPrompt;
import app.krista.extensions.ai.studio_ai.prompts.SystemTriggerPrompt;
import app.krista.extensions.ai.studio_ai.service.ClaudeService;
import app.krista.extensions.ai.studio_ai.service.OpenAiService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.gson.reflect.TypeToken;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Comprehensive bidirectional test suite for System Trigger step generation (CST_1020).
 *
 * Tests the complete two-phase bidirectional flow:
 * - Phase 1 (Analysis): Uses system_trigger_analysis.txt to validate the query, ask clarifying
 *   questions, and generate a SUMMARY / CONFIRMED response.
 * - Phase 2 (Generation): Uses system_trigger.txt to produce the final step JSON from the
 *   confirmed natural-language description.
 *
 * The generation prompt accepts only <<QUERY>> and <<CONTEXT_REQUESTS>> — it does NOT read
 * analysisSummary. The <<QUERY>> value is taken from mainStep.query in the CONFIRMED response,
 * which the analysis LLM fills with the refined natural-language description of the trigger.
 *
 * All tests are disabled by default to prevent accidental API calls.
 */
@Disabled("Bidirectional tests make actual LLM API calls - enable manually when needed")
class SystemTriggerBidirectionalTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(SystemTriggerBidirectionalTest.class);
    private static final ObjectMapper objectMapper = new ObjectMapper();
    private static final boolean USE_OPENAI = true;
    private static final TestConfiguration config = TestConfiguration.getInstance();

    private static OpenAiService openAiService;
    private static ClaudeService claudeService;

    @BeforeAll
    static void setUp() {

        if (USE_OPENAI) {
            openAiService = new OpenAiService(config.getOpenAiApiKey());
            LOGGER.info("Using OpenAI service for bidirectional tests");
        } else {
            claudeService = new ClaudeService(config.getClaudeApiKey());
            LOGGER.info("Using Claude service for bidirectional tests");
        }
        LOGGER.info("=== SystemTrigger Bidirectional Test Suite Initialized ===");
    }

    // ==================== TIME-BASED TRIGGER TESTS ====================

    @Test
    void test_01_SimpleDailyTrigger() throws Exception {

        LOGGER.info("TEST 01: Simple Daily Trigger");
        String query = "Trigger conversation every day at 9:00 AM";

        JsonNode currentResponse = getAnalysisResponse(query, "[]");
        currentResponse = driveToSummary(query, currentResponse, "yes, every day at 9 AM");
        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmed = confirm(query, currentResponse);
        assertStatusIgnoreCase("CONFIRMED", confirmed);

        JsonNode step = generateStep(confirmed, query, "[]");

        assertHasFieldIgnoreCase(step, "title");
        assertHasFieldIgnoreCase(step, "time");
        assertHasFieldIgnoreCase(step, "timeBasedRepetition");
        LOGGER.info("Generated step: {}", step.toPrettyString());
        LOGGER.info("Test 01 PASSED");
    }

    @Test
    void test_02_WeeklyTriggerSpecificDays() throws Exception {

        LOGGER.info("TEST 02: Weekly Trigger on Specific Days");
        String query = "Trigger every Monday and Friday at 10:00 AM";

        JsonNode currentResponse = getAnalysisResponse(query, "[]");
        currentResponse = driveToSummary(query, currentResponse, "yes, Monday and Friday at 10 AM");
        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmed = confirm(query, currentResponse);
        JsonNode step = generateStep(confirmed, query, "[]");

        assertHasFieldIgnoreCase(step, "days");
        LOGGER.info("Test 02 PASSED");
    }

    @Test
    void test_03_MonthlyTriggerSpecificDate() throws Exception {

        LOGGER.info("TEST 03: Monthly Trigger on Specific Date");
        String query = "Trigger on the 15th of every month at 2:30 PM";

        JsonNode currentResponse = getAnalysisResponse(query, "[]");
        currentResponse = driveToSummary(query, currentResponse, "yes, 15th at 2:30 PM");
        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmed = confirm(query, currentResponse);
        JsonNode step = generateStep(confirmed, query, "[]");

        assertHasFieldIgnoreCase(step, "time");
        // time field should encode the day component as 15
        String timeValue = getFieldIgnoreCase(step, "time").asText();
        assertTrue(timeValue.startsWith("15-"),
                "Expected time to start with '15-' for 15th of month, got: " + timeValue);
        LOGGER.info("Test 03 PASSED");
    }

    @Test
    void test_04_RecurringIntervalTrigger() throws Exception {

        LOGGER.info("TEST 04: Recurring Interval — Every 3 Hours");
        String query = "Trigger every 3 hours";

        JsonNode currentResponse = getAnalysisResponse(query, "[]");
        currentResponse = driveToSummary(query, currentResponse, "yes, every 3 hours");
        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmed = confirm(query, currentResponse);
        JsonNode step = generateStep(confirmed, query, "[]");

        assertHasFieldIgnoreCase(step, "timeBasedRepetition");
        assertTrue(getFieldIgnoreCase(step, "timeBasedRepetition").asBoolean(),
                "Expected timeBasedRepetition=true for recurring interval");
        LOGGER.info("Test 04 PASSED");
    }

    @Test
    void test_06_RecurringMinutesTrigger() throws Exception {

        LOGGER.info("TEST 06: Recurring Minutes — Every 30 Minutes");
        String query = "Trigger every 30 minutes";

        JsonNode currentResponse = getAnalysisResponse(query, "[]");
        currentResponse = driveToSummary(query, currentResponse, "yes, every 30 minutes");
        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmed = confirm(query, currentResponse);
        JsonNode step = generateStep(confirmed, query, "[]");

        assertHasFieldIgnoreCase(step, "time");
        assertHasFieldIgnoreCase(step, "timeBasedRepetition");
        assertTrue(getFieldIgnoreCase(step, "timeBasedRepetition").asBoolean(),
                "Expected timeBasedRepetition=true for minute interval");
        LOGGER.info("Test 06 PASSED");
    }

    @Test
    void test_07_SpecificMonthsTrigger() throws Exception {

        LOGGER.info("TEST 07: Specific Months — January and July");
        String query = "Trigger every Monday in January and July at 9 AM";

        JsonNode currentResponse = getAnalysisResponse(query, "[]");
        currentResponse = driveToSummary(query, currentResponse, "yes, Monday in Jan and Jul");
        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmed = confirm(query, currentResponse);
        JsonNode step = generateStep(confirmed, query, "[]");

        assertHasFieldIgnoreCase(step, "months");
        JsonNode months = getFieldIgnoreCase(step, "months");
        assertFalse(months.isEmpty(), "Expected non-empty months array for specific-month trigger");
        LOGGER.info("Test 07 PASSED");
    }

    @Test
    void test_08_WeekendTrigger() throws Exception {

        LOGGER.info("TEST 08: Weekend Trigger");
        String query = "Trigger every Saturday and Sunday at 8 AM";

        JsonNode currentResponse = getAnalysisResponse(query, "[]");
        currentResponse = driveToSummary(query, currentResponse, "yes, Saturday and Sunday");
        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmed = confirm(query, currentResponse);
        JsonNode step = generateStep(confirmed, query, "[]");

        assertHasFieldIgnoreCase(step, "days");
        LOGGER.info("Test 08 PASSED");
    }

    @Test
    void test_09_MidnightTrigger() throws Exception {

        LOGGER.info("TEST 09: Midnight Trigger");
        String query = "Trigger every day at midnight";

        JsonNode currentResponse = getAnalysisResponse(query, "[]");
        currentResponse = driveToSummary(query, currentResponse, "yes, midnight every day");
        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmed = confirm(query, currentResponse);
        JsonNode step = generateStep(confirmed, query, "[]");

        assertHasFieldIgnoreCase(step, "time");
        // Midnight = 00:00 → DD-00-00
        String timeValue = getFieldIgnoreCase(step, "time").asText();
        assertTrue(timeValue.contains("00-00"),
                "Expected midnight (HH-MM = 00-00) but got: " + timeValue);
        LOGGER.info("Test 09 PASSED");
    }

    @Test
    void test_10_QuarterlyTrigger() throws Exception {

        LOGGER.info("TEST 10: Quarterly Trigger");
        String query = "Trigger on the 1st of January, April, July, and October at 9 AM";

        JsonNode currentResponse = getAnalysisResponse(query, "[]");
        currentResponse = driveToSummary(query, currentResponse, "yes, quarterly");
        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmed = confirm(query, currentResponse);
        JsonNode step = generateStep(confirmed, query, "[]");

        assertHasFieldIgnoreCase(step, "months");
        JsonNode months = getFieldIgnoreCase(step, "months");
        assertFalse(months.isEmpty(), "Expected non-empty months array for quarterly trigger");
        LOGGER.info("Test 10 PASSED");
    }

    @Test
    void test_11_VagueQueryResolvedViaQuestion() throws Exception {

        LOGGER.info("TEST 11: Vague Query Resolved via USER Question");
        String query = "Trigger at some time";

        JsonNode currentResponse = getAnalysisResponse(query, "[]");
        // The analysis prompt must ask a USER question for a vague time spec
        assertStatusIgnoreCase("QUESTION", currentResponse);
        assertEquals("USER", getFieldIgnoreCase(currentResponse, "questionType").asText().toUpperCase(),
                "Vague query must produce a USER question, not SYSTEM");

        currentResponse = driveToSummary(query, currentResponse, "every day at 10 AM");
        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmed = confirm(query, currentResponse);
        JsonNode step = generateStep(confirmed, query, "[]");

        assertHasFieldIgnoreCase(step, "time");
        LOGGER.info("Test 11 PASSED");
    }

    @Test
    void test_13_WeekdaysTrigger() throws Exception {

        LOGGER.info("TEST 13: Weekdays Trigger");
        String query = "Trigger every weekday at 9 AM";

        JsonNode currentResponse = getAnalysisResponse(query, "[]");
        currentResponse = driveToSummary(query, currentResponse, "yes, Monday to Friday");
        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmed = confirm(query, currentResponse);
        JsonNode step = generateStep(confirmed, query, "[]");

        assertHasFieldIgnoreCase(step, "days");
        LOGGER.info("Test 13 PASSED");
    }

    @Test
    void test_14_BiWeeklyTrigger() throws Exception {

        LOGGER.info("TEST 14: Bi-Weekly Trigger — Every 2 Weeks on Monday");
        // "Every 2 weeks" is best expressed as a weekly Monday trigger.
        // The analysis prompt does not have a native bi-week concept; it maps it to a
        // time-based (weekly Monday) trigger.  The key fields are time + days.
        String query = "Trigger every 2 weeks on Monday at 10 AM";

        JsonNode currentResponse = getAnalysisResponse(query, "[]");
        currentResponse = driveToSummary(query, currentResponse, "yes, every 2 weeks on Monday at 10 AM", 5);
        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmed = confirm(query, currentResponse);
        assertStatusIgnoreCase("CONFIRMED", confirmed);

        JsonNode step = generateStep(confirmed, query, "[]");
        LOGGER.info("Generated step JSON: {}", step.toPrettyString());

        assertHasFieldIgnoreCase(step, "time");
        LOGGER.info("Test 14 PASSED");
    }

    @Test
    void test_15_HourlyTrigger() throws Exception {

        LOGGER.info("TEST 15: Hourly Trigger");
        String query = "Trigger every hour at minute 00";

        JsonNode currentResponse = getAnalysisResponse(query, "[]");
        currentResponse = driveToSummary(query, currentResponse, "yes, every hour at minute 00");
        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmed = confirm(query, currentResponse);
        JsonNode step = generateStep(confirmed, query, "[]");

        assertHasFieldIgnoreCase(step, "timeBasedRepetition");
        assertTrue(getFieldIgnoreCase(step, "timeBasedRepetition").asBoolean(),
                "Expected timeBasedRepetition=true for hourly interval");
        LOGGER.info("Test 15 PASSED");
    }

    @Test
    void test_16_FirstDayOfMonthTrigger() throws Exception {

        LOGGER.info("TEST 16: First Day of Month");
        String query = "Trigger on the 1st of every month at 8 AM";

        JsonNode currentResponse = getAnalysisResponse(query, "[]");
        currentResponse = driveToSummary(query, currentResponse, "yes, 1st of every month at 8 AM");
        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmed = confirm(query, currentResponse);
        JsonNode step = generateStep(confirmed, query, "[]");

        assertHasFieldIgnoreCase(step, "time");
        String timeValue = getFieldIgnoreCase(step, "time").asText();
        assertTrue(timeValue.startsWith("01-"),
                "Expected time to start with '01-' for 1st of month, got: " + timeValue);
        LOGGER.info("Test 16 PASSED");
    }

    @Test
    void test_17_AfternoonTrigger() throws Exception {

        LOGGER.info("TEST 17: Afternoon Trigger at 2:30 PM");
        String query = "Trigger every day at 2:30 PM";

        JsonNode currentResponse = getAnalysisResponse(query, "[]");
        currentResponse = driveToSummary(query, currentResponse, "yes, 2:30 PM every day");
        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmed = confirm(query, currentResponse);
        assertStatusIgnoreCase("CONFIRMED", confirmed);

        JsonNode step = generateStep(confirmed, query, "[]");
        LOGGER.info("Generated step JSON: {}", step.toPrettyString());

        assertHasFieldIgnoreCase(step, "time");
        // 2:30 PM = 14:30 in 24h → DD-14-30
        String timeValue = getFieldIgnoreCase(step, "time").asText();
        assertTrue(timeValue.contains("14-30"),
                "Expected 14-30 for 2:30 PM but got: " + timeValue);
        LOGGER.info("Test 17 PASSED");
    }

    @Test
    void test_19_EveningTrigger() throws Exception {

        LOGGER.info("TEST 19: Evening Trigger at 6 PM");
        String query = "Trigger every evening at 6 PM";

        JsonNode currentResponse = getAnalysisResponse(query, "[]");
        currentResponse = driveToSummary(query, currentResponse, "yes, 6 PM every day");
        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmed = confirm(query, currentResponse);
        JsonNode step = generateStep(confirmed, query, "[]");

        assertHasFieldIgnoreCase(step, "time");
        // 6 PM = 18:00 in 24h → DD-18-00
        String timeValue = getFieldIgnoreCase(step, "time").asText();
        assertTrue(timeValue.contains("18-00"),
                "Expected 18-00 for 6 PM but got: " + timeValue);
        LOGGER.info("Test 19 PASSED");
    }

    @Test
    void test_20_ComplexScheduleTrigger() throws Exception {

        LOGGER.info("TEST 20: Complex Schedule — Mon/Wed/Fri at 9 AM");
        String query = "Trigger every Monday, Wednesday, Friday at 9 AM";

        JsonNode currentResponse = getAnalysisResponse(query, "[]");
        currentResponse = driveToSummary(query, currentResponse, "yes, Mon/Wed/Fri at 9 AM");
        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmed = confirm(query, currentResponse);
        assertStatusIgnoreCase("CONFIRMED", confirmed);

        JsonNode step = generateStep(confirmed, query, "[]");

        assertHasFieldIgnoreCase(step, "days");
        assertHasFieldIgnoreCase(step, "time");
        LOGGER.info("Test 20 PASSED");
    }

    // ==================== SYSTEM EVENT TRIGGER TESTS ====================

    @Test
    void test_05_SystemEventTrigger() throws Exception {

        LOGGER.info("TEST 05: System Event Trigger — CreateOrder");
        String query = "Trigger when CreateOrder request is called";
        String availableRequests = "[{\"requestName\": \"CreateOrder\", \"extensionName\": \"OrderService\", \"inputParams\": []}]";

        JsonNode currentResponse = getAnalysisResponse(query, availableRequests);
        currentResponse = driveToSummary(query, currentResponse, "yes, CreateOrder", 5);
        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmed = confirm(query, currentResponse);
        assertStatusIgnoreCase("CONFIRMED", confirmed);

        JsonNode step = generateStep(confirmed, query, availableRequests);

        assertHasFieldIgnoreCase(step, "matchedRequest");
        assertHasFieldIgnoreCase(step, "matchedExtension");
        assertTrue(getFieldIgnoreCase(step, "matchedRequest").asText().contains("CreateOrder"),
                "Expected CreateOrder in matchedRequest, got: " + getFieldIgnoreCase(step, "matchedRequest").asText());
        LOGGER.info("Test 05 PASSED");
    }

    @Test
    void test_12_SystemEventWithInputParams() throws Exception {

        LOGGER.info("TEST 12: System Event Trigger with Input Params");
        String query = "Trigger when ProcessPayment is called";
        String availableRequests = "[{\"requestName\": \"ProcessPayment\", \"extensionName\": \"PaymentService\", \"inputParams\": [{\"name\": \"amount\", \"type\": \"Number\"}]}]";

        JsonNode currentResponse = getAnalysisResponse(query, availableRequests);
        currentResponse = driveToSummary(query, currentResponse, "yes, ProcessPayment", 5);
        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmed = confirm(query, currentResponse);
        JsonNode step = generateStep(confirmed, query, availableRequests);

        assertHasFieldIgnoreCase(step, "matchedRequest");
        assertHasFieldIgnoreCase(step, "matchedExtension");
        assertEquals("ProcessPayment", getFieldIgnoreCase(step, "matchedRequest").asText(),
                "matchedRequest must be the exact name from available requests");
        LOGGER.info("Test 12 PASSED");
    }

    @Test
    void test_18_MultipleRequestsTrigger() throws Exception {

        LOGGER.info("TEST 18: Multiple Available Requests — Select GetCustomer");
        String query = "Trigger when GetCustomer request is called";
        String availableRequests = "[{\"requestName\": \"GetCustomer\", \"extensionName\": \"CustomerService\", \"inputParams\": []}, {\"requestName\": \"GetOrder\", \"extensionName\": \"OrderService\", \"inputParams\": []}]";

        JsonNode currentResponse = getAnalysisResponse(query, availableRequests);
        currentResponse = driveToSummary(query, currentResponse, "yes, GetCustomer", 5);
        assertStatusIgnoreCase("SUMMARY", currentResponse);

        JsonNode confirmed = confirm(query, currentResponse);
        JsonNode step = generateStep(confirmed, query, availableRequests);

        assertHasFieldIgnoreCase(step, "matchedRequest");
        assertEquals("GetCustomer", getFieldIgnoreCase(step, "matchedRequest").asText(),
                "LLM must select GetCustomer and not the other available request");
        LOGGER.info("Test 18 PASSED");
    }

    // ==================== HELPER METHODS ====================

    /**
     * Phase 1 analysis — first turn.  The available requests string is appended as dynamic
     * context using the same XML-tag format that AnalysisPromptProviderFactory uses in production.
     */
    private JsonNode getAnalysisResponse(String query, String availableRequests) throws Exception {

        String systemPrompt = buildAnalysisPrompt(availableRequests);
        String llmResponse = USE_OPENAI
                ? openAiService.getAnswerFromOpenAi(query, systemPrompt)
                : claudeService.getAnswerFromClaude(query, systemPrompt);
        return parseJsonLenient(cleanJsonFormatting(llmResponse));
    }

    /**
     * Phase 1 analysis — continuation turn with full conversation history.
     */
    private JsonNode getAnalysisResponseWithHistory(String originalQuery, JsonNode previousResponse,
                                                    String userAnswer, String availableRequests) throws Exception {

        String systemPrompt = buildAnalysisPrompt(availableRequests);

        List<ConversationMessage> messages = new ArrayList<>();
        messages.add(new ConversationMessage("user", originalQuery));
        messages.add(new ConversationMessage("assistant", previousResponse.toString()));
        messages.add(new ConversationMessage("user", userAnswer));

        String llmResponse = USE_OPENAI
                ? openAiService.getAnswerFromOpenAiWithConversation(systemPrompt, messages, null, null, null, null)
                : claudeService.getAnswerFromClaudeWithConversation(systemPrompt, messages, null, null, null);
        return parseJsonLenient(cleanJsonFormatting(llmResponse));
    }

    /**
     * Builds the static analysis system prompt with available requests injected as dynamic context.
     * Mirrors what AnalysisPromptProviderFactory.buildDynamicContext does in production for SYSTEM_TRIGGER.
     */
    private String buildAnalysisPrompt(String availableRequests) {

        String staticPrompt = SystemTriggerAnalysisPrompt.get(java.util.Collections.emptyList());
        StringBuilder sb = new StringBuilder(staticPrompt);
        sb.append("\n\n");
        if (availableRequests != null && !availableRequests.isBlank()) {
            sb.append("<available_requests>\n").append(availableRequests).append("\n</available_requests>\n\n");
        } else {
            sb.append("<available_requests>[]\n</available_requests>\n\n");
        }
        return sb.toString();
    }

    /**
     * Drives the conversation to SUMMARY status, answering every QUESTION turn with the supplied
     * user answer.  Stops when status is SUMMARY or the turn limit is reached.
     */
    private JsonNode driveToSummary(String query, JsonNode current, String userAnswer) throws Exception {

        return driveToSummary(query, current, userAnswer, 3);
    }

    /**
     * Overload of driveToSummary with configurable max turns for complex scenarios.
     */
    private JsonNode driveToSummary(String query, JsonNode current, String userAnswer,
                                    int maxTurns) throws Exception {

        int turn = 0;
        while (getStatusIgnoreCase(current).equals("QUESTION") && turn < maxTurns) {
            turn++;
            LOGGER.info("Turn {}: Got QUESTION, answering with: {}", turn, userAnswer);
            current = getAnalysisResponseWithHistory(query, current, userAnswer, "[]");
        }
        return current;
    }

    /**
     * Sends the user confirmation ("yes") after a SUMMARY and returns the CONFIRMED response.
     */
    private JsonNode confirm(String originalQuery, JsonNode summaryResponse) throws Exception {

        return getAnalysisResponseWithHistory(originalQuery, summaryResponse, "yes", "[]");
    }

    /**
     * Phase 2 generation — build the generation prompt and call the LLM.
     *
     * The SystemTriggerPrompt only uses <<QUERY>> and <<CONTEXT_REQUESTS>>.
     * <<QUERY>> comes from mainStep.query in the CONFIRMED response (the analysis LLM writes a
     * precise trigger description there).  If mainStep.query is absent the original query is used.
     *
     * <<CONTEXT_REQUESTS>> is populated by converting the raw JSON array of requests into the
     * Map<String, Map<String, Object>> structure that StepUtils.getRequests() expects.
     */
    private JsonNode generateStep(JsonNode confirmed, String originalQuery,
                                  String availableRequestsJson) throws Exception {

        String generationQuery = extractGenerationQuery(confirmed, originalQuery);
        LOGGER.info("Generation query: {}", generationQuery);

        Map<String, Map<String, Object>> requestsMap = parseRequestsJson(availableRequestsJson);
        Map<String, Object> options = new HashMap<>();
        options.put("requests", requestsMap);

        String systemPrompt = SystemTriggerPrompt.get(null, options, generationQuery);
        String llmResponse = USE_OPENAI
                ? openAiService.getAnswerFromOpenAi(generationQuery, systemPrompt)
                : claudeService.getAnswerFromClaude(generationQuery, systemPrompt);

        String stepJson = cleanJsonFormatting(llmResponse);
        LOGGER.info("Raw generation response: {}", stepJson);
        return parseJsonLenient(stepJson);
    }

    /**
     * Extracts the generation query from mainStep.query in the CONFIRMED response.
     * Falls back to the original user query if the field is missing or blank.
     */
    private String extractGenerationQuery(JsonNode confirmed, String originalQuery) {

        JsonNode mainStep = getFieldIgnoreCase(confirmed, "mainStep");
        if (mainStep == null || mainStep.isMissingNode()) {
            return originalQuery;
        }
        JsonNode mainStepQuery = getFieldIgnoreCase(mainStep, "query");
        if (mainStepQuery == null || mainStepQuery.isMissingNode() || mainStepQuery.asText().isBlank()) {
            return originalQuery;
        }
        return mainStepQuery.asText();
    }

    /**
     * Converts a raw JSON array of request objects into the Map format that
     * StepUtils.getRequests() expects.
     *
     * StepUtils.getRequests() reads: request.get("requestName"), request.get("extensionName").
     * The test data already uses "requestName" and "extensionName" as keys, so we map them
     * directly.  "inputs" is left empty because SystemTrigger input params are never used in
     * the generation prompt (inputParams is always []).
     */
    @SuppressWarnings("unchecked")
    private Map<String, Map<String, Object>> parseRequestsJson(String availableRequestsJson) {

        Map<String, Map<String, Object>> result = new HashMap<>();
        if (availableRequestsJson == null
                || availableRequestsJson.isBlank()
                || availableRequestsJson.equals("[]")) {
            return result;
        }
        try {
            List<Map<String, Object>> list = objectMapper.readValue(
                    availableRequestsJson,
                    objectMapper.getTypeFactory().constructCollectionType(List.class, Map.class));
            for (Map<String, Object> req : list) {
                String name = (String) req.get("requestName");
                if (name == null) {
                    continue;
                }
                Map<String, Object> entry = new HashMap<>();
                entry.put("requestName", name);
                entry.put("extensionName", req.get("extensionName"));
                entry.put("inputs", new HashMap<>());
                entry.put("request", new HashMap<>());
                result.put(name, entry);
            }
        } catch (Exception e) {
            LOGGER.warn("Failed to parse availableRequests JSON: {}", e.getMessage());
        }
        return result;
    }

    /**
     * Strips markdown code-fences and leading/trailing whitespace from LLM output.
     * Also fixes common formatting quirks such as unquoted time values and leading-zero
     * numbers that Jackson rejects as invalid JSON.
     */
    private String cleanJsonFormatting(String response) {

        if (response == null) {
            return null;
        }
        String cleaned = response.trim();
        if (cleaned.startsWith("```json")) {
            cleaned = cleaned.substring(7).trim();
        } else if (cleaned.startsWith("```")) {
            cleaned = cleaned.substring(3).trim();
        }
        if (cleaned.endsWith("```")) {
            cleaned = cleaned.substring(0, cleaned.length() - 3).trim();
        }

        // Extract JSON object if LLM prefixed / suffixed non-JSON text
        if (!cleaned.startsWith("{") && cleaned.contains("{")) {
            int start = cleaned.indexOf('{');
            int end = cleaned.lastIndexOf('}');
            if (start >= 0 && end > start) {
                cleaned = cleaned.substring(start, end + 1).trim();
            }
        }

        // Fix partially-quoted time values: "time": "00"-14-30 → "time": "00-14-30"
        cleaned = cleaned.replaceAll("\"time\"\\s*:\\s*\"(\\d{2})\"-(\\d{2})-(\\d{2})", "\"time\": \"$1-$2-$3\"");

        // Fix unquoted time: "time": 00-14-30 → "time": "00-14-30"
        cleaned = cleaned.replaceAll("\"time\"\\s*:\\s*(\\d{2}-\\d{2}-\\d{2})", "\"time\": \"$1\"");

        // Fix unquoted leading-zero numbers for the time field
        cleaned = cleaned.replaceAll("\"time\"\\s*:\\s*(0\\d+)(?![\\d-])", "\"time\": \"$1\"");

        // NOTE: Production uses Gson (lenient) not Jackson (strict).
        // Any remaining quirks (unquoted tokens, trailing commas) are handled by
        // parsing with Gson in parseJsonLenient() rather than fragile regex fixes.

        return cleaned;
    }

    /**
     * Parses JSON leniently using Gson (like production), then converts to Jackson JsonNode.
     * Production uses Gson.fromJson() which tolerates unquoted tokens, trailing commas, etc.
     * Jackson is strict and rejects these. This matches production parsing behavior.
     */
    private JsonNode parseJsonLenient(String json) throws Exception {

        if (json == null || json.isBlank()) {
            return objectMapper.readTree("{}");
        }
        try {
            // Try Jackson first (strict)
            return objectMapper.readTree(json);
        } catch (Exception e) {
            // Fall back to Gson (lenient) → re-serialize → Jackson
            LOGGER.warn("Jackson parse failed, falling back to Gson: {}", e.getMessage());
            com.google.gson.Gson gson = new com.google.gson.Gson();
            Type mapType = new TypeToken<Map<String, Object>>() {}.getType();
            Map<String, Object> map = gson.fromJson(json, mapType);
            String reserialised = objectMapper.writeValueAsString(map);
            return objectMapper.readTree(reserialised);
        }
    }

    // ==================== CASE-INSENSITIVE ASSERTION HELPERS ====================

    private String getStatusIgnoreCase(JsonNode node) {

        JsonNode status = node.get("status");
        if (status == null) {
            status = node.get("Status");
        }
        assertNotNull(status, "Response must have a 'status' field. Full response: " + node);
        return status.asText().toUpperCase();
    }

    private void assertStatusIgnoreCase(String expected, JsonNode node) {

        String actual = getStatusIgnoreCase(node);
        assertEquals(expected.toUpperCase(), actual,
                "Expected status " + expected + " but got " + actual + ". Full response: " + node);
    }

    private boolean hasFieldIgnoreCase(JsonNode node, String fieldName) {

        if (node.has(fieldName)) {
            return true;
        }
        String lower = fieldName.toLowerCase();
        var fields = node.fieldNames();
        while (fields.hasNext()) {
            if (fields.next().toLowerCase().equals(lower)) {
                return true;
            }
        }
        return false;
    }

    private void assertHasFieldIgnoreCase(JsonNode node, String fieldName) {

        assertTrue(hasFieldIgnoreCase(node, fieldName),
                "Expected field '" + fieldName + "' in: " + node.toPrettyString());
    }

    private JsonNode getFieldIgnoreCase(JsonNode node, String fieldName) {

        if (node.has(fieldName)) {
            return node.get(fieldName);
        }
        String lower = fieldName.toLowerCase();
        var fields = node.fields();
        while (fields.hasNext()) {
            var entry = fields.next();
            if (entry.getKey().toLowerCase().equals(lower)) {
                return entry.getValue();
            }
        }
        return null;
    }
}
