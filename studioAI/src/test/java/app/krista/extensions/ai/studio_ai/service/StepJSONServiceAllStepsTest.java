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

package app.krista.extensions.ai.studio_ai.service;

import app.krista.extension.executor.Invoker;
import app.krista.extensions.ai.studio_ai.constants.Constants;
import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import app.krista.extensions.ai.studio_ai.dto.AnalysisResponse;
import app.krista.extensions.ai.studio_ai.dto.ConversationTurn;
import com.google.gson.Gson;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mock;
import org.mockito.MockedConstruction;
import org.mockito.MockitoAnnotations;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.*;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.when;

/**
 * Comprehensive regression tests for {@link StepJSONService#analyzeStepGeneration} covering ALL
 * supported step types.
 *
 * <p>For each step type the test suite validates three LLM response paths:
 * <ol>
 *   <li>QUESTION (USER) — LLM asks a clarifying question.</li>
 *   <li>SUMMARY — LLM generates a confirmation message for the user.</li>
 *   <li>CONFIRMED — LLM confirms the request is fully understood (ready for Phase 2).</li>
 * </ol>
 *
 * <p>Additional groups:
 * <ul>
 *   <li>Multi-turn conversation history integration.</li>
 *   <li>Context variables (roles for person/system steps).</li>
 * </ul>
 *
 * <p>All LLM calls are intercepted via {@code MockedConstruction<OpenAiService>}. No real API
 * calls are made. The LLMService singleton is reset before/after each test.
 */
@SuppressWarnings("try")
class StepJSONServiceAllStepsTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(StepJSONServiceAllStepsTest.class);

    // ── Step type constants ────────────────────────────────────────────────────
    // All step types that AnalysisPromptProviderFactory supports.
    private static final String SYSTEM_TRIGGER        = "CST_1020";
    private static final String PERSON_MAKES_REQUEST  = "CST_1010";
    private static final String INFORM_A_PERSON       = "CST_1030";
    private static final String ASK_A_PERSON          = "CST_1040";
    private static final String ASK_A_SYSTEM          = "CST_1050";
    private static final String MAKE_A_DECISION       = "CST_1070";
    private static final String MANAGE_INFORMATION    = "CST_1130";
    private static final String LOOP                  = "CST_1100";

    // ── Canned response templates ─────────────────────────────────────────────

    private static final String USER_QUESTION_TEMPLATE =
            "{\"status\":\"QUESTION\",\"questionType\":\"USER\","
                    + "\"question\":\"What configuration do you need for %s?\"}";

    private static final String SUMMARY_TEMPLATE =
            "{\"status\":\"SUMMARY\","
                    + "\"confirmationMessage\":\"I will configure %s for you. Proceed?\"}";

    private static final String CONFIRMED_TEMPLATE =
            "{\"status\":\"CONFIRMED\",\"inlineManageInfo\":{\"needed\":false},"
                    + "\"mainStep\":{\"stepName\":\"%s\","
                    + "\"query\":\"%s\","
                    + "\"summary\":\"Generated step for %s\"}}";

    // ── Per-step canned data ──────────────────────────────────────────────────

    /**
     * Describes one test scenario: step type, user query, and step name.
     */
    record StepScenario(String stepType, String query, String stepName) {
    }

    /**
     * All supported step type scenarios.
     */
    static Stream<StepScenario> allStepScenarios() {
        return Stream.of(
                new StepScenario(SYSTEM_TRIGGER,       "trigger every day at 9 AM",          "System Trigger"),
                new StepScenario(PERSON_MAKES_REQUEST, "user submits leave request form",     "Person Makes A Request"),
                new StepScenario(INFORM_A_PERSON,      "inform user order is confirmed",      "Inform A Person"),
                new StepScenario(ASK_A_PERSON,         "ask user for email address",          "Ask A Person"),
                new StepScenario(ASK_A_SYSTEM,         "call GetCustomer request",            "Ask A System"),
                new StepScenario(MAKE_A_DECISION,      "if status equals approved then route","Make A Decision"),
                new StepScenario(MANAGE_INFORMATION,   "create firstName field type Text",    "Manage Information"),
                new StepScenario(LOOP,                 "loop through items list",             "Loop")
        );
    }

    // ── Test infrastructure ───────────────────────────────────────────────────

    @Mock
    private Invoker selfInvoker;

    private AutoCloseable mocks;
    private LLMService llmService;
    private Gson gson;

    @BeforeEach
    void setUp() {
        mocks = MockitoAnnotations.openMocks(this);
        resetSingleton();
        when(selfInvoker.getAttributes()).thenReturn(buildAttributes());
        llmService = LLMService.getInstance(selfInvoker, null);
        gson = new Gson();
    }

    @AfterEach
    void tearDown() throws Exception {
        if (mocks != null) {
            mocks.close();
        }
        resetSingleton();
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private static Map<String, Object> buildAttributes() {
        Map<String, Object> attrs = new HashMap<>();
        attrs.put(Constants.PRIMARY_LLM, Constants.OPENAI);
        attrs.put(Constants.PRIMARY_LLM_API_KEY, "test-api-key");
        return attrs;
    }

    private StepJSONService buildService(StepScenario scenario) {
        return new StepJSONService(gson, llmService, scenario.query(), "{}", "{}",
                scenario.stepType(), "{}", null, null, null, null);
    }

    private StepJSONService buildServiceWithOptions(StepScenario scenario, String optionsJson) {
        return new StepJSONService(gson, llmService, scenario.query(), "{}", "{}",
                scenario.stepType(), optionsJson, null, null, null, null);
    }

    /**
     * Builds optionsSettings with roles, required by person-related step types.
     */
    private static Map<String, Object> buildOptionsWithRoles() {
        Map<String, Object> opts = new HashMap<>();
        opts.put("roles", Map.of("Admin", "admin_id_123", "Manager", "manager_id_456"));
        return opts;
    }

    private static void resetSingleton() {
        try {
            Field[] fields = LLMService.class.getDeclaredFields();
            for (Field f : fields) {
                if (!Modifier.isStatic(f.getModifiers())) continue;
                if (!f.getType().equals(LLMService.class)) continue;
                f.setAccessible(true);
                f.set(null, null);
            }
        } catch (Throwable ignored) {
        }
    }

    // =========================================================================
    // GROUP 1 — USER QUESTION response for every step type
    // =========================================================================

    @ParameterizedTest(name = "{0} — QUESTION response → status=QUESTION, questionType=USER")
    @MethodSource("allStepScenarios")
    @DisplayName("analyzeStepGeneration — all step types return USER QUESTION correctly")
    void analyzeStepGeneration_userQuestion_allStepTypes(StepScenario scenario) {
        LOGGER.debug("Testing USER QUESTION path: stepType={}", scenario.stepType());
        StepJSONService service = buildService(scenario);
        List<AIContextVariable> ctx = List.of(new AIContextVariable("existingField", "Text"));
        Map<String, Object> opts = buildOptionsWithRoles();
        String cannedResponse = String.format(USER_QUESTION_TEMPLATE, scenario.stepName());

        try (MockedConstruction<OpenAiService> ignored = mockConstruction(OpenAiService.class,
                (mock, context) -> when(mock.getAnswerFromOpenAiWithConversation(
                        anyString(), anyList(), any(), any(), any(), any()))
                        .thenReturn(cannedResponse))) {

            AnalysisResponse result = service.analyzeStepGeneration(ctx, opts, null);

            assertNotNull(result, "Result must not be null for stepType=" + scenario.stepType());
            assertEquals("QUESTION", result.getStatus(),
                    "Status must be QUESTION for stepType=" + scenario.stepType());
            assertEquals("USER", result.getQuestionType(),
                    "questionType must be USER for stepType=" + scenario.stepType());
            assertNotNull(result.getQuestion(),
                    "Question text must not be null for stepType=" + scenario.stepType());
            assertFalse(result.getQuestion().isBlank(),
                    "Question text must not be blank for stepType=" + scenario.stepType());
        }
    }

    // =========================================================================
    // GROUP 2 — SUMMARY response for every step type
    // =========================================================================

    @ParameterizedTest(name = "{0} — SUMMARY response → status=SUMMARY, confirmationMessage present")
    @MethodSource("allStepScenarios")
    @DisplayName("analyzeStepGeneration — all step types return SUMMARY correctly")
    void analyzeStepGeneration_summary_allStepTypes(StepScenario scenario) {
        LOGGER.debug("Testing SUMMARY path: stepType={}", scenario.stepType());
        StepJSONService service = buildService(scenario);
        List<AIContextVariable> ctx = Collections.emptyList();
        Map<String, Object> opts = buildOptionsWithRoles();
        String cannedResponse = String.format(SUMMARY_TEMPLATE, scenario.stepName());

        try (MockedConstruction<OpenAiService> ignored = mockConstruction(OpenAiService.class,
                (mock, context) -> when(mock.getAnswerFromOpenAiWithConversation(
                        anyString(), anyList(), any(), any(), any(), any()))
                        .thenReturn(cannedResponse))) {

            AnalysisResponse result = service.analyzeStepGeneration(ctx, opts, null);

            assertNotNull(result, "Result must not be null for stepType=" + scenario.stepType());
            assertEquals("SUMMARY", result.getStatus(),
                    "Status must be SUMMARY for stepType=" + scenario.stepType());
            assertNotNull(result.getConfirmationMessage(),
                    "Confirmation message must not be null for stepType=" + scenario.stepType());
            assertFalse(result.getConfirmationMessage().isBlank(),
                    "Confirmation message must not be blank for stepType=" + scenario.stepType());
        }
    }

    // =========================================================================
    // GROUP 3 — CONFIRMED response for every step type
    // =========================================================================

    @ParameterizedTest(name = "{0} — CONFIRMED response → status=CONFIRMED, mainStep present")
    @MethodSource("allStepScenarios")
    @DisplayName("analyzeStepGeneration — all step types return CONFIRMED with mainStep correctly")
    void analyzeStepGeneration_confirmed_allStepTypes(StepScenario scenario) {
        LOGGER.debug("Testing CONFIRMED path: stepType={}", scenario.stepType());
        StepJSONService service = buildService(scenario);
        List<AIContextVariable> ctx = Collections.emptyList();
        Map<String, Object> opts = buildOptionsWithRoles();
        String cannedResponse = String.format(CONFIRMED_TEMPLATE,
                scenario.stepName(), scenario.query(), scenario.stepName());

        try (MockedConstruction<OpenAiService> ignored = mockConstruction(OpenAiService.class,
                (mock, context) -> when(mock.getAnswerFromOpenAiWithConversation(
                        anyString(), anyList(), any(), any(), any(), any()))
                        .thenReturn(cannedResponse))) {

            AnalysisResponse result = service.analyzeStepGeneration(ctx, opts, null);

            assertNotNull(result, "Result must not be null for stepType=" + scenario.stepType());
            assertEquals("CONFIRMED", result.getStatus(),
                    "Status must be CONFIRMED for stepType=" + scenario.stepType());
            assertNotNull(result.getMainStep(),
                    "mainStep must not be null for CONFIRMED response, stepType=" + scenario.stepType());
            assertEquals(scenario.stepName(), result.getMainStep().getStepName(),
                    "mainStep.stepName must match for stepType=" + scenario.stepType());
            assertNotNull(result.getMainStep().getQuery(),
                    "mainStep.query must not be null for stepType=" + scenario.stepType());
        }
    }

    // =========================================================================
    // GROUP 4 — Multi-turn conversation history for every step type
    // =========================================================================

    @ParameterizedTest(name = "{0} — with conversation history → returns correct status")
    @MethodSource("allStepScenarios")
    @DisplayName("analyzeStepGeneration — all step types handle conversation history gracefully")
    void analyzeStepGeneration_withConversationHistory_allStepTypes(StepScenario scenario) {
        LOGGER.debug("Testing conversation history path: stepType={}", scenario.stepType());
        StepJSONService service = buildService(scenario);
        List<AIContextVariable> ctx = Collections.emptyList();
        Map<String, Object> opts = buildOptionsWithRoles();

        // Simulate a two-turn history: initial question, assistant response, current answer
        String previousSummary = String.format(SUMMARY_TEMPLATE, scenario.stepName());
        List<ConversationTurn> history = List.of(
                new ConversationTurn("user", scenario.query()),
                new ConversationTurn("assistant", previousSummary),
                new ConversationTurn("user", "yes, proceed")
        );

        String confirmedResponse = String.format(CONFIRMED_TEMPLATE,
                scenario.stepName(), scenario.query(), scenario.stepName());

        try (MockedConstruction<OpenAiService> ignored = mockConstruction(OpenAiService.class,
                (mock, context) -> when(mock.getAnswerFromOpenAiWithConversation(
                        anyString(), anyList(), any(), any(), any(), any()))
                        .thenReturn(confirmedResponse))) {

            AnalysisResponse result = service.analyzeStepGeneration(ctx, opts, history);

            assertNotNull(result, "Result must not be null with history for stepType=" + scenario.stepType());
            assertEquals("CONFIRMED", result.getStatus(),
                    "Status must be CONFIRMED when user confirms with history for stepType=" + scenario.stepType());
        }
    }

    // =========================================================================
    // GROUP 5 — Context variables present for every step type
    // =========================================================================

    @ParameterizedTest(name = "{0} — with multiple context variables → does not throw")
    @MethodSource("allStepScenarios")
    @DisplayName("analyzeStepGeneration — all step types handle populated context variables")
    void analyzeStepGeneration_withContextVariables_allStepTypes(StepScenario scenario) {
        LOGGER.debug("Testing context variables path: stepType={}", scenario.stepType());
        StepJSONService service = buildService(scenario);
        List<AIContextVariable> ctx = List.of(
                new AIContextVariable("firstName", "Text"),
                new AIContextVariable("lastName", "Text"),
                new AIContextVariable("emailAddress", "Email"),
                new AIContextVariable("phoneNumber", "Phone"),
                new AIContextVariable("createdDate", "Date")
        );
        Map<String, Object> opts = buildOptionsWithRoles();
        String cannedResponse = String.format(USER_QUESTION_TEMPLATE, scenario.stepName());

        try (MockedConstruction<OpenAiService> ignored = mockConstruction(OpenAiService.class,
                (mock, context) -> when(mock.getAnswerFromOpenAiWithConversation(
                        anyString(), anyList(), any(), any(), any(), any()))
                        .thenReturn(cannedResponse))) {

            AnalysisResponse result = assertDoesNotThrow(
                    () -> service.analyzeStepGeneration(ctx, opts, null),
                    "analyzeStepGeneration must not throw with populated context for stepType=" + scenario.stepType());

            assertNotNull(result, "Result must not be null for stepType=" + scenario.stepType());
        }
    }

    // =========================================================================
    // GROUP 6 — Null and empty conversation history edge cases
    // =========================================================================

    @ParameterizedTest(name = "{0} — null conversation history → handled gracefully")
    @MethodSource("allStepScenarios")
    @DisplayName("analyzeStepGeneration — all step types handle null conversation history")
    void analyzeStepGeneration_nullHistory_allStepTypes(StepScenario scenario) {
        StepJSONService service = buildService(scenario);
        List<AIContextVariable> ctx = Collections.emptyList();
        Map<String, Object> opts = buildOptionsWithRoles();
        String cannedResponse = String.format(USER_QUESTION_TEMPLATE, scenario.stepName());

        try (MockedConstruction<OpenAiService> ignored = mockConstruction(OpenAiService.class,
                (mock, context) -> when(mock.getAnswerFromOpenAiWithConversation(
                        anyString(), anyList(), any(), any(), any(), any()))
                        .thenReturn(cannedResponse))) {

            assertDoesNotThrow(
                    () -> service.analyzeStepGeneration(ctx, opts, null),
                    "Null conversation history must not throw for stepType=" + scenario.stepType());
        }
    }

    @ParameterizedTest(name = "{0} — empty conversation history → handled gracefully")
    @MethodSource("allStepScenarios")
    @DisplayName("analyzeStepGeneration — all step types handle empty conversation history")
    void analyzeStepGeneration_emptyHistory_allStepTypes(StepScenario scenario) {
        StepJSONService service = buildService(scenario);
        List<AIContextVariable> ctx = Collections.emptyList();
        Map<String, Object> opts = buildOptionsWithRoles();
        String cannedResponse = String.format(USER_QUESTION_TEMPLATE, scenario.stepName());

        try (MockedConstruction<OpenAiService> ignored = mockConstruction(OpenAiService.class,
                (mock, context) -> when(mock.getAnswerFromOpenAiWithConversation(
                        anyString(), anyList(), any(), any(), any(), any()))
                        .thenReturn(cannedResponse))) {

            assertDoesNotThrow(
                    () -> service.analyzeStepGeneration(ctx, opts, Collections.emptyList()),
                    "Empty conversation history must not throw for stepType=" + scenario.stepType());
        }
    }

    // =========================================================================
    // GROUP 7 — Specific step type assertions (regression anchors)
    // =========================================================================

    @ParameterizedTest(name = "{0} — CONFIRMED mainStep query matches user query")
    @MethodSource("allStepScenarios")
    @DisplayName("analyzeStepGeneration — CONFIRMED response preserves exact user query in mainStep")
    void analyzeStepGeneration_confirmed_mainStepQueryMatchesUserQuery(StepScenario scenario) {
        StepJSONService service = buildService(scenario);
        List<AIContextVariable> ctx = Collections.emptyList();
        Map<String, Object> opts = new HashMap<>();
        String confirmedResponse = String.format(CONFIRMED_TEMPLATE,
                scenario.stepName(), scenario.query(), scenario.stepName());

        try (MockedConstruction<OpenAiService> ignored = mockConstruction(OpenAiService.class,
                (mock, context) -> when(mock.getAnswerFromOpenAiWithConversation(
                        anyString(), anyList(), any(), any(), any(), any()))
                        .thenReturn(confirmedResponse))) {

            AnalysisResponse result = service.analyzeStepGeneration(ctx, opts, null);

            assertNotNull(result.getMainStep(), "mainStep must not be null for stepType=" + scenario.stepType());
            assertEquals(scenario.query(), result.getMainStep().getQuery(),
                    "mainStep.query must match the user's original query for stepType=" + scenario.stepType());
        }
    }

    @ParameterizedTest(name = "{0} — SUMMARY confirmationMessage is non-blank")
    @MethodSource("allStepScenarios")
    @DisplayName("analyzeStepGeneration — SUMMARY confirmationMessage is always non-blank")
    void analyzeStepGeneration_summary_confirmationMessageNonBlank(StepScenario scenario) {
        StepJSONService service = buildService(scenario);
        List<AIContextVariable> ctx = Collections.emptyList();
        Map<String, Object> opts = new HashMap<>();
        String cannedResponse = String.format(SUMMARY_TEMPLATE, scenario.stepName());

        try (MockedConstruction<OpenAiService> ignored = mockConstruction(OpenAiService.class,
                (mock, context) -> when(mock.getAnswerFromOpenAiWithConversation(
                        anyString(), anyList(), any(), any(), any(), any()))
                        .thenReturn(cannedResponse))) {

            AnalysisResponse result = service.analyzeStepGeneration(ctx, opts, null);

            assertEquals("SUMMARY", result.getStatus(),
                    "Unexpected status for stepType=" + scenario.stepType());
            String msg = result.getConfirmationMessage();
            assertNotNull(msg, "Confirmation message must not be null for stepType=" + scenario.stepType());
            assertFalse(msg.isBlank(),
                    "Confirmation message must not be blank for stepType=" + scenario.stepType());
        }
    }

    // =========================================================================
    // GROUP 8 — Unsupported step type regression guard
    // =========================================================================

    @ParameterizedTest(name = "SYSTEM_TRIGGER ({0}) — system prompt builds without error")
    @MethodSource("systemTriggerScenario")
    @DisplayName("analyzeStepGeneration — SYSTEM_TRIGGER does not require roles in optionsSettings")
    void analyzeStepGeneration_systemTrigger_noRolesRequired(StepScenario scenario) {
        StepJSONService service = buildService(scenario);
        List<AIContextVariable> ctx = Collections.emptyList();
        // System Trigger does NOT require roles — pass empty options
        Map<String, Object> opts = new HashMap<>();
        String cannedResponse = String.format(SUMMARY_TEMPLATE, "System Trigger");

        try (MockedConstruction<OpenAiService> ignored = mockConstruction(OpenAiService.class,
                (mock, context) -> when(mock.getAnswerFromOpenAiWithConversation(
                        anyString(), anyList(), any(), any(), any(), any()))
                        .thenReturn(cannedResponse))) {

            assertDoesNotThrow(
                    () -> service.analyzeStepGeneration(ctx, opts, null),
                    "System Trigger must work without roles in optionsSettings");
        }
    }

    static Stream<StepScenario> systemTriggerScenario() {
        return Stream.of(new StepScenario(SYSTEM_TRIGGER, "trigger every day at 9 AM", "System Trigger"));
    }

    @ParameterizedTest(name = "ASK_A_SYSTEM ({0}) — does not require roles")
    @MethodSource("askASystemScenario")
    @DisplayName("analyzeStepGeneration — ASK_A_SYSTEM does not require roles in optionsSettings")
    void analyzeStepGeneration_askASystem_noRolesRequired(StepScenario scenario) {
        StepJSONService service = buildService(scenario);
        List<AIContextVariable> ctx = Collections.emptyList();
        Map<String, Object> opts = new HashMap<>();
        String cannedResponse = String.format(USER_QUESTION_TEMPLATE, "Ask A System");

        try (MockedConstruction<OpenAiService> ignored = mockConstruction(OpenAiService.class,
                (mock, context) -> when(mock.getAnswerFromOpenAiWithConversation(
                        anyString(), anyList(), any(), any(), any(), any()))
                        .thenReturn(cannedResponse))) {

            assertDoesNotThrow(
                    () -> service.analyzeStepGeneration(ctx, opts, null),
                    "ASK_A_SYSTEM must work without roles in optionsSettings");
        }
    }

    static Stream<StepScenario> askASystemScenario() {
        return Stream.of(new StepScenario(ASK_A_SYSTEM, "call GetCustomer request", "Ask A System"));
    }
}
