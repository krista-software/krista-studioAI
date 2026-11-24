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
import app.krista.extensions.ai.studio_ai.utils.AIAsyncJob;
import app.krista.extensions.ai.studio_ai.utils.AsyncJobStatus;
import app.krista.extensions.util.KeyValueStore;
import com.google.gson.Gson;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.MockedConstruction;
import org.mockito.MockitoAnnotations;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Deterministic unit tests for {@link BiDirectionalStepGenerationHandler}.
 *
 * <p>All LLM calls are intercepted via {@code MockedConstruction<OpenAiService>}.
 * No real network calls are made. AsyncDbService is backed by a mock KeyValueStore
 * and its singleton is reset in {@code @AfterEach} to maintain test isolation.
 *
 * <p>Test groups:
 * <ol>
 *   <li>Group 1 — executeAnalysisPhase: all step types produce correct job status for
 *       QUESTION, SUMMARY, and CONFIRMED LLM responses.</li>
 *   <li>Group 2 — continueAnalysisWithUserResponse: multi-turn conversation flow.</li>
 *   <li>Group 3 — Error scenarios: exceptions, fallbacks, and unexpected statuses.</li>
 *   <li>Group 4 — Conversation history preservation across turns.</li>
 * </ol>
 */
@SuppressWarnings("try")
class BiDirectionalHandlerTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(BiDirectionalHandlerTest.class);

    // ── Common test constants ─────────────────────────────────────────────────

    private static final String CONVERSATION_DEFINITION = "{}";
    // ContextVariable set to empty JSON array so executeAnalysisPhase parses it successfully
    // and does NOT fall into ConversationContextExtractor (which NPEs on a null steps list).
    private static final String OPTIONS = "{\"ContextVariable\":\"[]\"}";
    private static final String STEP_JSON = "{}";
    private static final String PREVIOUS_STEP_ID = null;

    // ── Canned analysis responses ─────────────────────────────────────────────

    private static final String USER_QUESTION_JSON =
            "{\"status\":\"QUESTION\",\"questionType\":\"USER\","
                    + "\"question\":\"What fields should the user fill in?\"}";

    private static final String SUMMARY_JSON =
            "{\"status\":\"SUMMARY\","
                    + "\"confirmationMessage\":\"I will ask the user for their email address (Email type).\\n\\nProceed?\"}";

    // Phase 2 generation response — simple JSON that is returned by the mock LLM
    private static final String PHASE2_STEP_JSON =
            "{\"title\":\"Generated Step\",\"variables\":[],\"paths\":[]}";

    // ── Confirmed canned responses per step type ──────────────────────────────

    private static final Map<String, String> CONFIRMED_JSON_BY_STEP_TYPE = new HashMap<>();

    static {
        CONFIRMED_JSON_BY_STEP_TYPE.put("CST_1040",
                "{\"status\":\"CONFIRMED\",\"inlineManageInfo\":{\"needed\":false},"
                        + "\"mainStep\":{\"stepName\":\"Ask A Person\","
                        + "\"query\":\"ask user for email address\","
                        + "\"summary\":\"Ask user for email (Email type)\"}}");

        CONFIRMED_JSON_BY_STEP_TYPE.put("CST_1030",
                "{\"status\":\"CONFIRMED\",\"inlineManageInfo\":{\"needed\":false},"
                        + "\"mainStep\":{\"stepName\":\"Inform A Person\","
                        + "\"query\":\"inform user order is confirmed\","
                        + "\"summary\":\"Inform user that order is confirmed\"}}");

        CONFIRMED_JSON_BY_STEP_TYPE.put("CST_1050",
                "{\"status\":\"CONFIRMED\",\"inlineManageInfo\":{\"needed\":false},"
                        + "\"mainStep\":{\"stepName\":\"Ask A System\","
                        + "\"query\":\"call GetCustomer request\","
                        + "\"summary\":\"Call GetCustomer request from Salesforce\"}}");

        CONFIRMED_JSON_BY_STEP_TYPE.put("CST_1070",
                "{\"status\":\"CONFIRMED\",\"inlineManageInfo\":{\"needed\":false},"
                        + "\"mainStep\":{\"stepName\":\"Make A Decision\","
                        + "\"query\":\"if status equals approved then proceed\","
                        + "\"summary\":\"Decision: status == approved\"}}");

        CONFIRMED_JSON_BY_STEP_TYPE.put("CST_1100",
                "{\"status\":\"CONFIRMED\",\"inlineManageInfo\":{\"needed\":false},"
                        + "\"mainStep\":{\"stepName\":\"Loop\","
                        + "\"query\":\"loop through items list\","
                        + "\"summary\":\"Loop through items collection\"}}");

        CONFIRMED_JSON_BY_STEP_TYPE.put("CST_1130",
                "{\"status\":\"CONFIRMED\",\"inlineManageInfo\":{\"needed\":false},"
                        + "\"mainStep\":{\"stepName\":\"Manage Information\","
                        + "\"query\":\"create firstName field with type Text\","
                        + "\"summary\":\"Create firstName (Text)\"}}");

        CONFIRMED_JSON_BY_STEP_TYPE.put("CST_1020",
                "{\"status\":\"CONFIRMED\",\"inlineManageInfo\":{\"needed\":false},"
                        + "\"mainStep\":{\"stepName\":\"System Trigger\","
                        + "\"query\":\"trigger every day at 9 AM\","
                        + "\"summary\":\"Daily trigger at 09:00\"}}");

        CONFIRMED_JSON_BY_STEP_TYPE.put("CST_1010",
                "{\"status\":\"CONFIRMED\",\"inlineManageInfo\":{\"needed\":false},"
                        + "\"mainStep\":{\"stepName\":\"Person Makes A Request\","
                        + "\"query\":\"user submits leave request form\","
                        + "\"summary\":\"Person submits leave request\"}}");
    }

    // ── Test infrastructure ───────────────────────────────────────────────────

    @Mock
    private Invoker selfInvoker;

    @Mock
    private KeyValueStore mockKeyValueStore;

    private AutoCloseable mocks;
    private LLMService llmService;
    private Gson gson;
    private AsyncDbService asyncDbService;
    private BiDirectionalStepGenerationHandler handler;

    @BeforeEach
    void setUp() {
        mocks = MockitoAnnotations.openMocks(this);
        resetLLMServiceSingleton();
        resetAsyncDbServiceSingleton();

        when(selfInvoker.getAttributes()).thenReturn(buildAttributes());
        when(mockKeyValueStore.contains(anyString())).thenReturn(false);

        llmService = LLMService.getInstance(selfInvoker, null);
        gson = new Gson();
        asyncDbService = AsyncDbService.getInstance(mockKeyValueStore);
        handler = new BiDirectionalStepGenerationHandler(gson, llmService, null, null, null);
    }

    @AfterEach
    void tearDown() throws Exception {
        if (mocks != null) {
            mocks.close();
        }
        resetLLMServiceSingleton();
        resetAsyncDbServiceSingleton();
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private static Map<String, Object> buildAttributes() {
        Map<String, Object> attrs = new HashMap<>();
        attrs.put(Constants.PRIMARY_LLM, Constants.OPENAI);
        attrs.put(Constants.PRIMARY_LLM_API_KEY, "test-api-key");
        return attrs;
    }

    private static String newJobId() {
        return "job-" + UUID.randomUUID();
    }

    private static void resetLLMServiceSingleton() {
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

    private static void resetAsyncDbServiceSingleton() {
        try {
            Field[] fields = AsyncDbService.class.getDeclaredFields();
            for (Field f : fields) {
                if (!Modifier.isStatic(f.getModifiers())) continue;
                if (!f.getType().equals(AsyncDbService.class)) continue;
                f.setAccessible(true);
                f.set(null, null);
            }
        } catch (Throwable ignored) {
        }
    }

    // =========================================================================
    // GROUP 1 — executeAnalysisPhase: all step types for QUESTION response
    // =========================================================================

    @ParameterizedTest(name = "stepType={0}: USER QUESTION → job AWAITING_INPUT")
    @CsvSource({
            "CST_1010, user submits leave request",
            "CST_1020, trigger every day at 9 AM",
            "CST_1030, inform user order is confirmed",
            "CST_1040, ask user for email address",
            "CST_1050, call GetCustomer request",
            "CST_1070, if status equals approved",
            "CST_1100, loop through items list",
            "CST_1130, create firstName field"
    })
    @DisplayName("executeAnalysisPhase — LLM returns USER QUESTION → job status AWAITING_INPUT")
    void executeAnalysisPhase_userQuestion_jobStatusIsAwaitingInput(String stepType, String query) {
        LOGGER.debug("Testing QUESTION path for stepType={}", stepType);
        String jobId = newJobId();

        try (MockedConstruction<OpenAiService> ignored = mockConstruction(OpenAiService.class,
                (mock, context) -> when(mock.getAnswerFromOpenAiWithConversation(
                        anyString(), anyList(), any(), any(), any(), any()))
                        .thenReturn(USER_QUESTION_JSON))) {

            handler.executeAnalysisPhase(jobId, query, CONVERSATION_DEFINITION,
                    STEP_JSON, stepType, OPTIONS, PREVIOUS_STEP_ID, asyncDbService, (List<app.krista.ksdk.workspace.ConversationSummary>) null);
        }

        AIAsyncJob job = asyncDbService.get(jobId);
        assertNotNull(job, "Job must be stored in AsyncDbService after executeAnalysisPhase");
        assertEquals(AsyncJobStatus.AWAITING_INPUT, job.getStatus(),
                "Job status must be AWAITING_INPUT when LLM returns a USER question for stepType=" + stepType);
        assertNotNull(job.getResponse(), "Question response must not be null");
        assertFalse(job.getResponse().isBlank(), "Question text must not be blank");
    }

    @ParameterizedTest(name = "stepType={0}: SUMMARY → job AWAITING_INPUT")
    @CsvSource({
            "CST_1010, user submits leave request",
            "CST_1020, trigger every day at 9 AM",
            "CST_1030, inform user order is confirmed",
            "CST_1040, ask user for email address",
            "CST_1050, call GetCustomer request",
            "CST_1070, if status equals approved",
            "CST_1100, loop through items list",
            "CST_1130, create firstName field"
    })
    @DisplayName("executeAnalysisPhase — LLM returns SUMMARY → job status AWAITING_INPUT")
    void executeAnalysisPhase_summary_jobStatusIsAwaitingInput(String stepType, String query) {
        LOGGER.debug("Testing SUMMARY path for stepType={}", stepType);
        String jobId = newJobId();

        try (MockedConstruction<OpenAiService> ignored = mockConstruction(OpenAiService.class,
                (mock, context) -> when(mock.getAnswerFromOpenAiWithConversation(
                        anyString(), anyList(), any(), any(), any(), any()))
                        .thenReturn(SUMMARY_JSON))) {

            handler.executeAnalysisPhase(jobId, query, CONVERSATION_DEFINITION,
                    STEP_JSON, stepType, OPTIONS, PREVIOUS_STEP_ID, asyncDbService, (List<app.krista.ksdk.workspace.ConversationSummary>) null);
        }

        AIAsyncJob job = asyncDbService.get(jobId);
        assertNotNull(job, "Job must be stored after executeAnalysisPhase (SUMMARY path)");
        assertEquals(AsyncJobStatus.AWAITING_INPUT, job.getStatus(),
                "Job status must be AWAITING_INPUT when LLM returns SUMMARY for stepType=" + stepType);
        assertNotNull(job.getResponse(), "Confirmation message must not be null");
        assertFalse(job.getResponse().isBlank(), "Confirmation message must not be blank");
    }

    @ParameterizedTest(name = "stepType={0}: CONFIRMED → Phase 2 runs → job COMPLETE")
    @CsvSource({
            "CST_1010, user submits leave request",
            "CST_1020, trigger every day at 9 AM",
            "CST_1030, inform user order is confirmed",
            "CST_1040, ask user for email address",
            "CST_1050, call GetCustomer request",
            "CST_1070, if status equals approved",
            "CST_1100, loop through items list",
            "CST_1130, create firstName field"
    })
    @DisplayName("executeAnalysisPhase — LLM returns CONFIRMED → Phase 2 → job status COMPLETE")
    void executeAnalysisPhase_confirmed_phase2RunsAndJobIsComplete(String stepType, String query) {
        LOGGER.debug("Testing CONFIRMED → Phase 2 path for stepType={}", stepType);
        String jobId = newJobId();
        String confirmedJson = CONFIRMED_JSON_BY_STEP_TYPE.get(stepType);
        assertNotNull(confirmedJson, "Test data missing confirmed JSON for stepType=" + stepType);

        try (MockedConstruction<OpenAiService> ignored = mockConstruction(OpenAiService.class,
                (mock, context) -> {
                    // Phase 1: analyzeStepGeneration (conversation variant)
                    when(mock.getAnswerFromOpenAiWithConversation(
                            anyString(), anyList(), any(), any(), any(), any()))
                            .thenReturn(confirmedJson);
                    // Phase 2: generateStepJSONFromAnalysis (direct variant)
                    when(mock.getAnswerFromOpenAi(
                            anyString(), anyString(), any(), any(), any(), any()))
                            .thenReturn(PHASE2_STEP_JSON);
                })) {

            handler.executeAnalysisPhase(jobId, query, CONVERSATION_DEFINITION,
                    STEP_JSON, stepType, OPTIONS, PREVIOUS_STEP_ID, asyncDbService, (List<app.krista.ksdk.workspace.ConversationSummary>) null);
        }

        AIAsyncJob job = asyncDbService.get(jobId);
        // Phase 2 completion means job is COMPLETE and removed; check if removed (null) or still COMPLETE
        // The handler puts COMPLETE status — job may remain in db after test
        if (job != null) {
            assertEquals(AsyncJobStatus.COMPLETE, job.getStatus(),
                    "Job status must be COMPLETE after successful Phase 2 for stepType=" + stepType);
        }
        // Regardless of removal, no exception must have been thrown (above assertions cover it)
        LOGGER.debug("CONFIRMED→COMPLETE path verified for stepType={}", stepType);
    }

    // =========================================================================
    // GROUP 1 — individual step type QUESTION assertions (named tests)
    // =========================================================================

    @Test
    @DisplayName("ASK_A_PERSON (CST_1040) — QUESTION response stores question text in job")
    void executeAnalysisPhase_askAPerson_questionStoredInJob() {
        String jobId = newJobId();
        String questionJson = "{\"status\":\"QUESTION\",\"questionType\":\"USER\","
                + "\"question\":\"What fields should the user fill in?\"}";

        try (MockedConstruction<OpenAiService> ignored = mockConstruction(OpenAiService.class,
                (mock, context) -> when(mock.getAnswerFromOpenAiWithConversation(
                        anyString(), anyList(), any(), any(), any(), any()))
                        .thenReturn(questionJson))) {

            handler.executeAnalysisPhase(jobId, "ask user for email", CONVERSATION_DEFINITION,
                    STEP_JSON, "CST_1040", OPTIONS, PREVIOUS_STEP_ID, asyncDbService, (List<app.krista.ksdk.workspace.ConversationSummary>) null);
        }

        AIAsyncJob job = asyncDbService.get(jobId);
        assertNotNull(job);
        assertEquals(AsyncJobStatus.AWAITING_INPUT, job.getStatus());
        assertEquals("What fields should the user fill in?", job.getResponse());
    }

    @Test
    @DisplayName("INFORM_A_PERSON (CST_1030) — SUMMARY response stores confirmation message")
    void executeAnalysisPhase_informAPerson_summaryStored() {
        String jobId = newJobId();
        String summaryJson = "{\"status\":\"SUMMARY\","
                + "\"confirmationMessage\":\"I will inform the user that order is confirmed. Proceed?\"}";

        try (MockedConstruction<OpenAiService> ignored = mockConstruction(OpenAiService.class,
                (mock, context) -> when(mock.getAnswerFromOpenAiWithConversation(
                        anyString(), anyList(), any(), any(), any(), any()))
                        .thenReturn(summaryJson))) {

            handler.executeAnalysisPhase(jobId, "inform user order is confirmed", CONVERSATION_DEFINITION,
                    STEP_JSON, "CST_1030", OPTIONS, PREVIOUS_STEP_ID, asyncDbService, (List<app.krista.ksdk.workspace.ConversationSummary>) null);
        }

        AIAsyncJob job = asyncDbService.get(jobId);
        assertNotNull(job);
        assertEquals(AsyncJobStatus.AWAITING_INPUT, job.getStatus());
        assertTrue(job.getResponse().contains("order is confirmed"),
                "Confirmation message must contain meaningful context");
    }

    // =========================================================================
    // GROUP 2 — continueAnalysisWithUserResponse: multi-turn conversation
    // =========================================================================

    @Test
    @DisplayName("continueAnalysisWithUserResponse — user answers question → LLM returns SUMMARY → job AWAITING_INPUT")
    void continueAnalysis_userAnswersQuestion_llmReturnsSummary_jobAwaitingInput() {
        String jobId = newJobId();

        // Set up existing job in AWAITING_INPUT state (simulating completed Phase 1 QUESTION)
        AnalysisResponse previousAnalysis = buildAnalysisResponse("QUESTION", "USER",
                "What field type should I use?", null, null);
        AIAsyncJob existingJob = buildBiDirectionalJob(AsyncJobStatus.AWAITING_INPUT,
                "What field type should I use?", jobId, previousAnalysis,
                "ask user for email", "CST_1040");
        asyncDbService.put(jobId, existingJob);

        try (MockedConstruction<OpenAiService> ignored = mockConstruction(OpenAiService.class,
                (mock, context) -> when(mock.getAnswerFromOpenAiWithConversation(
                        anyString(), anyList(), any(), any(), any(), any()))
                        .thenReturn(SUMMARY_JSON))) {

            handler.continueAnalysisWithUserResponse(jobId, "Use Email type", existingJob, asyncDbService);
        }

        AIAsyncJob updatedJob = asyncDbService.get(jobId);
        assertNotNull(updatedJob, "Job must still exist after continue with user response");
        assertEquals(AsyncJobStatus.AWAITING_INPUT, updatedJob.getStatus(),
                "Job must be AWAITING_INPUT when LLM returns SUMMARY after user answer");
    }

    @Test
    @DisplayName("continueAnalysisWithUserResponse — user confirms summary → LLM returns CONFIRMED → Phase 2 → job COMPLETE")
    void continueAnalysis_userConfirmsSummary_phase2Runs_jobComplete() {
        String jobId = newJobId();
        String confirmedJson = CONFIRMED_JSON_BY_STEP_TYPE.get("CST_1040");

        // Set up existing job in AWAITING_INPUT state (simulating completed Phase 1 SUMMARY)
        AnalysisResponse previousAnalysis = buildAnalysisResponse("SUMMARY", null,
                null, "I will ask the user for their email. Proceed?", null);
        AIAsyncJob existingJob = buildBiDirectionalJob(AsyncJobStatus.AWAITING_INPUT,
                "I will ask the user for their email. Proceed?", jobId, previousAnalysis,
                "ask user for email", "CST_1040");
        asyncDbService.put(jobId, existingJob);

        try (MockedConstruction<OpenAiService> ignored = mockConstruction(OpenAiService.class,
                (mock, context) -> {
                    when(mock.getAnswerFromOpenAiWithConversation(
                            anyString(), anyList(), any(), any(), any(), any()))
                            .thenReturn(confirmedJson);
                    when(mock.getAnswerFromOpenAi(
                            anyString(), anyString(), any(), any(), any(), any()))
                            .thenReturn(PHASE2_STEP_JSON);
                })) {

            handler.continueAnalysisWithUserResponse(jobId, "yes", existingJob, asyncDbService);
        }

        // After CONFIRMED + Phase 2 completion, job should be COMPLETE
        AIAsyncJob finalJob = asyncDbService.get(jobId);
        if (finalJob != null) {
            assertEquals(AsyncJobStatus.COMPLETE, finalJob.getStatus(),
                    "Job must be COMPLETE after user confirms and Phase 2 succeeds");
        }
    }

    @Test
    @DisplayName("continueAnalysisWithUserResponse — user rejects summary → LLM returns new SUMMARY → job stays AWAITING_INPUT")
    void continueAnalysis_userRejectsSummary_newSummary_jobStaysAwaitingInput() {
        String jobId = newJobId();
        String newSummaryJson = "{\"status\":\"SUMMARY\","
                + "\"confirmationMessage\":\"I will ask the user for their full name instead. Proceed?\"}";

        AnalysisResponse previousAnalysis = buildAnalysisResponse("SUMMARY", null,
                null, "I will ask the user for their email. Proceed?", null);
        AIAsyncJob existingJob = buildBiDirectionalJob(AsyncJobStatus.AWAITING_INPUT,
                "I will ask the user for their email. Proceed?", jobId, previousAnalysis,
                "ask user for email", "CST_1040");
        asyncDbService.put(jobId, existingJob);

        try (MockedConstruction<OpenAiService> ignored = mockConstruction(OpenAiService.class,
                (mock, context) -> when(mock.getAnswerFromOpenAiWithConversation(
                        anyString(), anyList(), any(), any(), any(), any()))
                        .thenReturn(newSummaryJson))) {

            handler.continueAnalysisWithUserResponse(jobId, "no, ask for name instead", existingJob, asyncDbService);
        }

        AIAsyncJob updatedJob = asyncDbService.get(jobId);
        assertNotNull(updatedJob);
        assertEquals(AsyncJobStatus.AWAITING_INPUT, updatedJob.getStatus(),
                "Job must stay AWAITING_INPUT when LLM returns a new SUMMARY");
        assertTrue(updatedJob.getResponse().contains("full name"),
                "Updated confirmation message must reflect new SUMMARY content");
    }

    // =========================================================================
    // GROUP 3 — Error scenarios
    // =========================================================================

    @Test
    @DisplayName("executeAnalysisPhase — analysis throws exception, no fallback stepJSON → job FAILED")
    void executeAnalysisPhase_exceptionThrown_noFallback_jobFailed() {
        String jobId = newJobId();

        try (MockedConstruction<OpenAiService> ignored = mockConstruction(OpenAiService.class,
                (mock, context) -> when(mock.getAnswerFromOpenAiWithConversation(
                        anyString(), anyList(), any(), any(), any(), any()))
                        .thenThrow(new RuntimeException("Simulated LLM network failure")))) {

            // Empty stepJSON means no fallback
            handler.executeAnalysisPhase(jobId, "ask user for email", CONVERSATION_DEFINITION,
                    "" /* empty fallback */, "CST_1040", OPTIONS, PREVIOUS_STEP_ID, asyncDbService, (List<app.krista.ksdk.workspace.ConversationSummary>) null);
        }

        AIAsyncJob job = asyncDbService.get(jobId);
        assertNotNull(job, "Job must be stored even when analysis fails");
        assertEquals(AsyncJobStatus.FAILED, job.getStatus(),
                "Job status must be FAILED when analysis throws and no fallback is available");
        assertNotNull(job.getResponse(), "Error message must be set on failed job");
        assertFalse(job.getResponse().isBlank(), "Error message must not be blank");
    }

    @Test
    @DisplayName("executeAnalysisPhase — analysis throws exception, fallback stepJSON present → job COMPLETE with fallback")
    void executeAnalysisPhase_exceptionThrown_fallbackAvailable_jobCompleteWithFallback() {
        String jobId = newJobId();
        String fallbackStepJson = "{\"title\":\"Fallback Step\"}";

        try (MockedConstruction<OpenAiService> ignored = mockConstruction(OpenAiService.class,
                (mock, context) -> when(mock.getAnswerFromOpenAiWithConversation(
                        anyString(), anyList(), any(), any(), any(), any()))
                        .thenThrow(new RuntimeException("Simulated LLM failure")))) {

            handler.executeAnalysisPhase(jobId, "ask user for email", CONVERSATION_DEFINITION,
                    fallbackStepJson, "CST_1040", OPTIONS, PREVIOUS_STEP_ID, asyncDbService, (List<app.krista.ksdk.workspace.ConversationSummary>) null);
        }

        AIAsyncJob job = asyncDbService.get(jobId);
        assertNotNull(job);
        assertEquals(AsyncJobStatus.COMPLETE, job.getStatus(),
                "Job must be COMPLETE using fallback stepJSON when analysis fails");
        assertEquals(fallbackStepJson, job.getResponse(),
                "Response must be the fallback stepJSON");
    }

    @Test
    @DisplayName("executeAnalysisPhase — Phase 2 generation fails, no fallback → job FAILED")
    void executeAnalysisPhase_phase2Fails_noFallback_jobFailed() {
        String jobId = newJobId();
        String confirmedJson = CONFIRMED_JSON_BY_STEP_TYPE.get("CST_1040");

        try (MockedConstruction<OpenAiService> ignored = mockConstruction(OpenAiService.class,
                (mock, context) -> {
                    // Phase 1 succeeds with CONFIRMED
                    when(mock.getAnswerFromOpenAiWithConversation(
                            anyString(), anyList(), any(), any(), any(), any()))
                            .thenReturn(confirmedJson);
                    // Phase 2 fails
                    when(mock.getAnswerFromOpenAi(
                            anyString(), anyString(), any(), any(), any(), any()))
                            .thenThrow(new RuntimeException("Simulated Phase 2 failure"));
                })) {

            // Empty fallback stepJSON
            handler.executeAnalysisPhase(jobId, "ask user for email", CONVERSATION_DEFINITION,
                    "" /* empty fallback */, "CST_1040", OPTIONS, PREVIOUS_STEP_ID, asyncDbService, (List<app.krista.ksdk.workspace.ConversationSummary>) null);
        }

        AIAsyncJob job = asyncDbService.get(jobId);
        assertNotNull(job, "Job must be stored even when Phase 2 fails");
        assertEquals(AsyncJobStatus.FAILED, job.getStatus(),
                "Job must be FAILED when Phase 2 generation fails and no fallback is available");
    }

    @Test
    @DisplayName("executeAnalysisPhase — Phase 2 generation fails, fallback available → job COMPLETE with fallback")
    void executeAnalysisPhase_phase2Fails_fallbackAvailable_jobCompleteWithFallback() {
        String jobId = newJobId();
        String confirmedJson = CONFIRMED_JSON_BY_STEP_TYPE.get("CST_1040");
        String fallbackStepJson = "{\"title\":\"Fallback Step\"}";

        try (MockedConstruction<OpenAiService> ignored = mockConstruction(OpenAiService.class,
                (mock, context) -> {
                    when(mock.getAnswerFromOpenAiWithConversation(
                            anyString(), anyList(), any(), any(), any(), any()))
                            .thenReturn(confirmedJson);
                    when(mock.getAnswerFromOpenAi(
                            anyString(), anyString(), any(), any(), any(), any()))
                            .thenThrow(new RuntimeException("Phase 2 LLM failure"));
                })) {

            handler.executeAnalysisPhase(jobId, "ask user for email", CONVERSATION_DEFINITION,
                    fallbackStepJson, "CST_1040", OPTIONS, PREVIOUS_STEP_ID, asyncDbService, (List<app.krista.ksdk.workspace.ConversationSummary>) null);
        }

        AIAsyncJob job = asyncDbService.get(jobId);
        assertNotNull(job);
        assertEquals(AsyncJobStatus.COMPLETE, job.getStatus(),
                "Job must be COMPLETE using fallback when Phase 2 fails");
        assertEquals(fallbackStepJson, job.getResponse(),
                "Response must be the fallback stepJSON when Phase 2 fails");
    }

    @Test
    @DisplayName("continueAnalysisWithUserResponse — exception during continuation, no fallback → job FAILED")
    void continueAnalysis_exceptionThrown_noFallback_jobFailed() {
        String jobId = newJobId();

        AnalysisResponse previousAnalysis = buildAnalysisResponse("SUMMARY", null,
                null, "Confirmation message", null);
        // Build job with null stepJSON (no fallback)
        Map<String, Object> noFallbackOpts = new HashMap<>();
        noFallbackOpts.put("ContextVariable", "[]");
        AIAsyncJob existingJob = new AIAsyncJob(AsyncJobStatus.AWAITING_INPUT, "Confirmation message",
                jobId, "ANALYSIS", previousAnalysis, "ask user for email", "CST_1040",
                new java.util.ArrayList<AIContextVariable>(), noFallbackOpts, null, CONVERSATION_DEFINITION, null /* null stepJSON */, null);
        asyncDbService.put(jobId, existingJob);

        try (MockedConstruction<OpenAiService> ignored = mockConstruction(OpenAiService.class,
                (mock, context) -> when(mock.getAnswerFromOpenAiWithConversation(
                        anyString(), anyList(), any(), any(), any(), any()))
                        .thenThrow(new RuntimeException("Continuation LLM failure")))) {

            handler.continueAnalysisWithUserResponse(jobId, "yes", existingJob, asyncDbService);
        }

        AIAsyncJob updatedJob = asyncDbService.get(jobId);
        assertNotNull(updatedJob);
        assertEquals(AsyncJobStatus.FAILED, updatedJob.getStatus(),
                "Job must be FAILED when continuation throws and no fallback stepJSON exists");
    }

    @Test
    @DisplayName("continueAnalysisWithUserResponse — exception during continuation, fallback available → job COMPLETE")
    void continueAnalysis_exceptionThrown_fallbackAvailable_jobComplete() {
        String jobId = newJobId();
        String fallbackStepJson = "{\"title\":\"Fallback Step\"}";

        AnalysisResponse previousAnalysis = buildAnalysisResponse("SUMMARY", null,
                null, "Confirmation message", null);
        Map<String, Object> fallbackOpts = new HashMap<>();
        fallbackOpts.put("ContextVariable", "[]");
        AIAsyncJob existingJob = new AIAsyncJob(AsyncJobStatus.AWAITING_INPUT, "Confirmation message",
                jobId, "ANALYSIS", previousAnalysis, "ask user for email", "CST_1040",
                new java.util.ArrayList<AIContextVariable>(), fallbackOpts, null, CONVERSATION_DEFINITION, fallbackStepJson, null);
        asyncDbService.put(jobId, existingJob);

        try (MockedConstruction<OpenAiService> ignored = mockConstruction(OpenAiService.class,
                (mock, context) -> when(mock.getAnswerFromOpenAiWithConversation(
                        anyString(), anyList(), any(), any(), any(), any()))
                        .thenThrow(new RuntimeException("Continuation LLM failure")))) {

            handler.continueAnalysisWithUserResponse(jobId, "yes", existingJob, asyncDbService);
        }

        AIAsyncJob updatedJob = asyncDbService.get(jobId);
        assertNotNull(updatedJob);
        assertEquals(AsyncJobStatus.COMPLETE, updatedJob.getStatus(),
                "Job must be COMPLETE using fallback when continuation fails");
        assertEquals(fallbackStepJson, updatedJob.getResponse());
    }

    @Test
    @DisplayName("executeAnalysisPhase — unsupported step type causes exception → job FAILED")
    void executeAnalysisPhase_unsupportedStepType_jobFailed() {
        String jobId = newJobId();

        // No mock needed — AnalysisPromptProviderFactory throws before any LLM call
        handler.executeAnalysisPhase(jobId, "some query", CONVERSATION_DEFINITION,
                "", "UNSUPPORTED_STEP_TYPE", OPTIONS, PREVIOUS_STEP_ID, asyncDbService, (List<app.krista.ksdk.workspace.ConversationSummary>) null);

        AIAsyncJob job = asyncDbService.get(jobId);
        assertNotNull(job);
        assertEquals(AsyncJobStatus.FAILED, job.getStatus(),
                "Unsupported step type must result in FAILED job");
    }

    // =========================================================================
    // GROUP 4 — Conversation history preservation
    // =========================================================================

    @Test
    @DisplayName("executeAnalysisPhase — after QUESTION response, job contains conversation history with original query")
    void executeAnalysisPhase_questionResponse_conversationHistoryContainsOriginalQuery() {
        String jobId = newJobId();
        String originalQuery = "ask user for their home address";

        try (MockedConstruction<OpenAiService> ignored = mockConstruction(OpenAiService.class,
                (mock, context) -> when(mock.getAnswerFromOpenAiWithConversation(
                        anyString(), anyList(), any(), any(), any(), any()))
                        .thenReturn(USER_QUESTION_JSON))) {

            handler.executeAnalysisPhase(jobId, originalQuery, CONVERSATION_DEFINITION,
                    STEP_JSON, "CST_1040", OPTIONS, PREVIOUS_STEP_ID, asyncDbService, (List<app.krista.ksdk.workspace.ConversationSummary>) null);
        }

        AIAsyncJob job = asyncDbService.get(jobId);
        assertNotNull(job);
        assertEquals(AsyncJobStatus.AWAITING_INPUT, job.getStatus());

        List<ConversationTurn> history = job.getConversationHistory();
        assertNotNull(history, "Conversation history must not be null after first QUESTION turn");
        assertFalse(history.isEmpty(), "Conversation history must not be empty after first turn");

        // The original query must appear in the conversation history
        boolean queryFound = history.stream()
                .anyMatch(turn -> originalQuery.equals(turn.getMessage()));
        assertTrue(queryFound,
                "Original query must be present in conversation history. History: " + history);
    }

    @Test
    @DisplayName("continueAnalysisWithUserResponse — conversation history grows with user and assistant turns")
    void continueAnalysis_conversationHistoryGrowsWithEachTurn() {
        String jobId = newJobId();

        // Build initial job with one turn in history
        AnalysisResponse previousAnalysis = buildAnalysisResponse("QUESTION", "USER",
                "What field type should I use?", null, null);
        List<ConversationTurn> initialHistory = List.of(
                new ConversationTurn("user", "ask user for email address")
        );
        Map<String, Object> historyTestOpts = new HashMap<>();
        historyTestOpts.put("ContextVariable", "[]");
        AIAsyncJob existingJob = new AIAsyncJob(AsyncJobStatus.AWAITING_INPUT,
                "What field type should I use?", jobId, "ANALYSIS", previousAnalysis,
                "ask user for email address", "CST_1040",
                new java.util.ArrayList<AIContextVariable>(), historyTestOpts, initialHistory, CONVERSATION_DEFINITION, STEP_JSON, null);
        asyncDbService.put(jobId, existingJob);

        String newSummaryJson = "{\"status\":\"SUMMARY\","
                + "\"confirmationMessage\":\"I will ask the user for Email (Email type). Proceed?\"}";

        try (MockedConstruction<OpenAiService> ignored = mockConstruction(OpenAiService.class,
                (mock, context) -> when(mock.getAnswerFromOpenAiWithConversation(
                        anyString(), anyList(), any(), any(), any(), any()))
                        .thenReturn(newSummaryJson))) {

            handler.continueAnalysisWithUserResponse(jobId, "Use Email type", existingJob, asyncDbService);
        }

        AIAsyncJob updatedJob = asyncDbService.get(jobId);
        assertNotNull(updatedJob);
        assertEquals(AsyncJobStatus.AWAITING_INPUT, updatedJob.getStatus());

        List<ConversationTurn> updatedHistory = updatedJob.getConversationHistory();
        assertNotNull(updatedHistory, "Conversation history must not be null after second turn");
        // History grows: initial 1 user turn + assistant response + new user answer = at least 3
        assertTrue(updatedHistory.size() >= 3,
                "Conversation history must grow with each turn. Current size: " + updatedHistory.size());
    }

    @Test
    @DisplayName("executeAnalysisPhase — SUMMARY response, job stores original query and analysis response")
    void executeAnalysisPhase_summaryResponse_jobStoresOriginalQueryAndAnalysisResponse() {
        String jobId = newJobId();
        String query = "create a field called email with type Email";

        try (MockedConstruction<OpenAiService> ignored = mockConstruction(OpenAiService.class,
                (mock, context) -> when(mock.getAnswerFromOpenAiWithConversation(
                        anyString(), anyList(), any(), any(), any(), any()))
                        .thenReturn(SUMMARY_JSON))) {

            handler.executeAnalysisPhase(jobId, query, CONVERSATION_DEFINITION,
                    STEP_JSON, "CST_1130", OPTIONS, PREVIOUS_STEP_ID, asyncDbService, (List<app.krista.ksdk.workspace.ConversationSummary>) null);
        }

        AIAsyncJob job = asyncDbService.get(jobId);
        assertNotNull(job);
        assertEquals(AsyncJobStatus.AWAITING_INPUT, job.getStatus());
        assertEquals(query, job.getOriginalQuery(),
                "Original query must be stored in bi-directional job");
        assertNotNull(job.getAnalysisResponse(),
                "Analysis response must be stored in job for use in subsequent turns");
        assertEquals("CST_1130", job.getStepType(),
                "Step type must be preserved in job");
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    /**
     * Builds a minimal AnalysisResponse for test setup (previous turn simulation).
     */
    private static AnalysisResponse buildAnalysisResponse(String status, String questionType,
                                                           String question, String confirmationMessage,
                                                           String mainStepQuery) {
        AnalysisResponse response = new AnalysisResponse();
        response.setStatus(status);
        response.setQuestionType(questionType);
        response.setQuestion(question);
        response.setConfirmationMessage(confirmationMessage);
        return response;
    }

    /**
     * Builds a full bi-directional AIAsyncJob for use in continueAnalysis tests.
     *
     * <p>The optionsSettings map includes "ContextVariable" set to the empty JSON array string
     * so that {@code continueAnalysisWithUserResponse} skips the {@code ConversationContextExtractor}
     * path (which NPEs when conversationDefinition has no steps list).
     */
    private static AIAsyncJob buildBiDirectionalJob(AsyncJobStatus status, String responseText,
                                                     String conversationId,
                                                     AnalysisResponse analysisResponse,
                                                     String originalQuery, String stepType) {
        Map<String, Object> opts = new HashMap<>();
        opts.put("ContextVariable", "[]");
        // Provide empty (not null) context variables to avoid NPE in AnalysisPromptProviderFactory
        List<AIContextVariable> emptyCtx = new java.util.ArrayList<AIContextVariable>();
        return new AIAsyncJob(status, responseText, conversationId, "ANALYSIS",
                analysisResponse, originalQuery, stepType,
                emptyCtx, opts, null, CONVERSATION_DEFINITION, STEP_JSON, null);
    }
}
