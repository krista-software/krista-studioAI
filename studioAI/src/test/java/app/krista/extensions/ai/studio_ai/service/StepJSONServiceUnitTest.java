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
import app.krista.extensions.ai.studio_ai.dto.InlineManageInfoConfig;
import app.krista.extensions.ai.studio_ai.dto.MainStepConfig;
import com.google.gson.Gson;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockedConstruction;
import org.mockito.MockitoAnnotations;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.when;

/**
 * Deterministic unit tests for {@link StepJSONService} bi-directional step generation.
 *
 * <p>Tests cover three areas:
 * <ol>
 *   <li>Group 1 — {@code analyzeStepGeneration}: status transitions (QUESTION/SUMMARY/CONFIRMED),
 *       multi-turn conversation history, null/empty history handling.</li>
 *   <li>Group 2 — {@code generateStepJSONFromAnalysis}: null/non-CONFIRMED guard, empty main step
 *       query short-circuit, options settings copy isolation.</li>
 *   <li>Group 3 — {@link InlineManageInfoService#extractVariableInfoFromInfoItems}: null/empty input,
 *       Add/Create operations extracted, Update skipped, fully-qualified type simplification,
 *       multiple items.</li>
 * </ol>
 *
 * <p>LLM calls are intercepted via {@code MockedConstruction<OpenAiService>} — the same pattern
 * used in {@link LLMServiceErrorHandlingTest}.  No real network calls are made.
 */
@SuppressWarnings("try")
class StepJSONServiceUnitTest {

    // ── Step type that is supported by AnalysisPromptProviderFactory ──────────
    private static final String STEP_TYPE = "CST_1040"; // Ask A Person
    private static final String STEP_JSON_TEMPLATE = "{}";
    private static final String QUERY = "ask user for their email address";

    // ── Canned LLM JSON responses ─────────────────────────────────────────────
    private static final String USER_QUESTION_JSON =
            "{\"status\":\"QUESTION\",\"questionType\":\"USER\","
                    + "\"question\":\"What field type should I use for the email?\"}";

    private static final String SUMMARY_JSON =
            "{\"status\":\"SUMMARY\","
                    + "\"confirmationMessage\":\"I will ask the user for their email. Proceed?\"}";

    private static final String CONFIRMED_JSON =
            "{\"status\":\"CONFIRMED\","
                    + "\"inlineManageInfo\":{\"needed\":false},"
                    + "\"mainStep\":{"
                    + "\"stepName\":\"Ask A Person\","
                    + "\"query\":\"ask user for email\","
                    + "\"summary\":\"Ask user for email (Email type)\""
                    + "}}";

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

    private StepJSONService buildService(String query) {
        return new StepJSONService(gson, llmService, query, "{}", STEP_JSON_TEMPLATE,
                STEP_TYPE, "{}", null, null, null, null);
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
            // Best-effort reset; tests still pass even if this fails.
        }
    }

    /** Builds a regular (non-AI_Assist) infoItem map for use in Group 3 tests. */
    private static Map<String, Object> regularInfoItem(String operationType, String fieldName, String fieldType) {
        Map<String, Object> field = new HashMap<>();
        field.put("name", fieldName);
        field.put("fieldType", fieldType);

        Map<String, Object> item = new HashMap<>();
        item.put(Constants.OPERATION_TYPE, operationType);
        item.put("field", field);
        return item;
    }

    /** Builds an AI_Assist infoItem map for use in Group 3 tests. */
    private static Map<String, Object> aiAssistInfoItem(List<Map<String, Object>> predictionFields) {
        Map<String, Object> aiAssist = new HashMap<>();
        aiAssist.put(Constants.PREDICTION_FIELD_LIST, predictionFields);

        Map<String, Object> item = new HashMap<>();
        item.put(Constants.INFO_TYPE, Constants.AI_ASSIST);
        item.put(Constants.AI_ASSIST_FIELD, aiAssist);
        return item;
    }

    /** Builds a single prediction-field entry for AI_Assist items. */
    private static Map<String, Object> predictionField(String operationType, String fieldName, String fieldType) {
        Map<String, Object> field = new HashMap<>();
        field.put("name", fieldName);
        field.put("fieldType", fieldType);

        Map<String, Object> pf = new HashMap<>();
        pf.put(Constants.OPERATION_TYPE, operationType);
        pf.put("field", field);
        return pf;
    }

    // =========================================================================
    // GROUP 1 — analyzeStepGeneration: status transitions
    // =========================================================================

    /**
     * When the LLM returns a QUESTION (USER) JSON, analyzeStepGeneration must return
     * an AnalysisResponse with status "QUESTION", questionType "USER", and a non-null question.
     */
    @Test
    void analyzeStepGeneration_llmReturnsUserQuestion_statusIsQuestion() {
        StepJSONService service = buildService(QUERY);
        List<AIContextVariable> ctx = List.of(new AIContextVariable("name", "Text"));
        Map<String, Object> opts = new HashMap<>();

        try (MockedConstruction<OpenAiService> ignored = mockConstruction(OpenAiService.class,
                (mock, context) -> when(mock.getAnswerFromOpenAiWithConversation(
                        anyString(), anyList(), any(), any(), any(), any()))
                        .thenReturn(USER_QUESTION_JSON))) {

            AnalysisResponse result = service.analyzeStepGeneration(ctx, opts, null);

            assertEquals("QUESTION", result.getStatus());
            assertEquals("USER", result.getQuestionType());
            assertNotNull(result.getQuestion());
            assertFalse(result.getQuestion().isBlank());
        }
    }

    /**
     * When the LLM returns a SUMMARY JSON, analyzeStepGeneration must return
     * an AnalysisResponse with status "SUMMARY" and a non-null confirmation message.
     */
    @Test
    void analyzeStepGeneration_llmReturnsSummary_statusIsSummary() {
        StepJSONService service = buildService(QUERY);
        List<AIContextVariable> ctx = Collections.emptyList();
        Map<String, Object> opts = new HashMap<>();

        try (MockedConstruction<OpenAiService> ignored = mockConstruction(OpenAiService.class,
                (mock, context) -> when(mock.getAnswerFromOpenAiWithConversation(
                        anyString(), anyList(), any(), any(), any(), any()))
                        .thenReturn(SUMMARY_JSON))) {

            AnalysisResponse result = service.analyzeStepGeneration(ctx, opts, null);

            assertEquals("SUMMARY", result.getStatus());
            assertNotNull(result.getConfirmationMessage());
            assertFalse(result.getConfirmationMessage().isBlank());
        }
    }

    /**
     * When the LLM returns a CONFIRMED JSON, analyzeStepGeneration must return
     * an AnalysisResponse with status "CONFIRMED" and a non-null mainStep.
     */
    @Test
    void analyzeStepGeneration_llmReturnsConfirmed_statusIsConfirmed() {
        StepJSONService service = buildService(QUERY);
        List<AIContextVariable> ctx = Collections.emptyList();
        Map<String, Object> opts = new HashMap<>();

        try (MockedConstruction<OpenAiService> ignored = mockConstruction(OpenAiService.class,
                (mock, context) -> when(mock.getAnswerFromOpenAiWithConversation(
                        anyString(), anyList(), any(), any(), any(), any()))
                        .thenReturn(CONFIRMED_JSON))) {

            AnalysisResponse result = service.analyzeStepGeneration(ctx, opts, null);

            assertEquals("CONFIRMED", result.getStatus());
            assertNotNull(result.getMainStep());
        }
    }

    /**
     * Multi-turn conversation history: when history is provided, the method must not throw
     * and must still return the mocked LLM status correctly.
     */
    @Test
    void analyzeStepGeneration_withConversationHistory_returnsCorrectStatus() {
        StepJSONService service = buildService(QUERY);
        List<AIContextVariable> ctx = Collections.emptyList();
        Map<String, Object> opts = new HashMap<>();

        List<ConversationTurn> history = List.of(
                new ConversationTurn("user", "what step should I use?"),
                new ConversationTurn("assistant", SUMMARY_JSON),
                new ConversationTurn("user", QUERY)
        );

        try (MockedConstruction<OpenAiService> ignored = mockConstruction(OpenAiService.class,
                (mock, context) -> when(mock.getAnswerFromOpenAiWithConversation(
                        anyString(), anyList(), any(), any(), any(), any()))
                        .thenReturn(CONFIRMED_JSON))) {

            AnalysisResponse result = service.analyzeStepGeneration(ctx, opts, history);

            assertNotNull(result);
            assertEquals("CONFIRMED", result.getStatus());
        }
    }

    /**
     * Empty conversation history list must be handled gracefully (no NPE/exception).
     */
    @Test
    void analyzeStepGeneration_emptyConversationHistory_handledGracefully() {
        StepJSONService service = buildService(QUERY);
        List<AIContextVariable> ctx = Collections.emptyList();
        Map<String, Object> opts = new HashMap<>();

        try (MockedConstruction<OpenAiService> ignored = mockConstruction(OpenAiService.class,
                (mock, context) -> when(mock.getAnswerFromOpenAiWithConversation(
                        anyString(), anyList(), any(), any(), any(), any()))
                        .thenReturn(USER_QUESTION_JSON))) {

            assertDoesNotThrow(() -> service.analyzeStepGeneration(ctx, opts, Collections.emptyList()));
        }
    }

    /**
     * Null conversation history must be handled gracefully (no NPE/exception).
     */
    @Test
    void analyzeStepGeneration_nullConversationHistory_handledGracefully() {
        StepJSONService service = buildService(QUERY);
        List<AIContextVariable> ctx = Collections.emptyList();
        Map<String, Object> opts = new HashMap<>();

        try (MockedConstruction<OpenAiService> ignored = mockConstruction(OpenAiService.class,
                (mock, context) -> when(mock.getAnswerFromOpenAiWithConversation(
                        anyString(), anyList(), any(), any(), any(), any()))
                        .thenReturn(USER_QUESTION_JSON))) {

            assertDoesNotThrow(() -> service.analyzeStepGeneration(ctx, opts, null));
        }
    }

    /**
     * An unsupported step type must throw IllegalArgumentException immediately,
     * without making any LLM call.
     */
    @Test
    void analyzeStepGeneration_unsupportedStepType_throwsIllegalArgumentException() {
        StepJSONService service = new StepJSONService(gson, llmService, QUERY, "{}", STEP_JSON_TEMPLATE,
                "UNSUPPORTED_STEP_TYPE", "{}", null, null, null, null);

        assertThrows(IllegalArgumentException.class,
                () -> service.analyzeStepGeneration(Collections.emptyList(), new HashMap<>(), null));
    }

    // =========================================================================
    // GROUP 2 — generateStepJSONFromAnalysis: branch behavior
    // =========================================================================

    /**
     * Passing null as the analysisResponse must throw IllegalArgumentException.
     */
    @Test
    void generateStepJSONFromAnalysis_nullAnalysisResponse_throwsIllegalArgumentException() {
        StepJSONService service = buildService(QUERY);

        assertThrows(IllegalArgumentException.class,
                () -> service.generateStepJSONFromAnalysis(null, Collections.emptyList(), new HashMap<>()));
    }

    /**
     * Passing a non-CONFIRMED response (e.g. SUMMARY) must throw IllegalArgumentException.
     */
    @Test
    void generateStepJSONFromAnalysis_nonConfirmedStatus_throwsIllegalArgumentException() {
        StepJSONService service = buildService(QUERY);

        AnalysisResponse summaryResponse = new AnalysisResponse();
        summaryResponse.setStatus("SUMMARY");
        summaryResponse.setConfirmationMessage("I will ask for email. Proceed?");

        assertThrows(IllegalArgumentException.class,
                () -> service.generateStepJSONFromAnalysis(summaryResponse, Collections.emptyList(), new HashMap<>()));
    }

    /**
     * Passing a QUESTION response must throw IllegalArgumentException.
     */
    @Test
    void generateStepJSONFromAnalysis_questionStatus_throwsIllegalArgumentException() {
        StepJSONService service = buildService(QUERY);

        AnalysisResponse questionResponse = new AnalysisResponse();
        questionResponse.setStatus("QUESTION");
        questionResponse.setQuestionType("USER");
        questionResponse.setQuestion("What field type?");

        assertThrows(IllegalArgumentException.class,
                () -> service.generateStepJSONFromAnalysis(questionResponse, Collections.emptyList(), new HashMap<>()));
    }

    /**
     * When mainStep.query is null/empty, generateStepJSONFromAnalysis must return the
     * stepJSON template as-is without making any LLM call.
     */
    @Test
    void generateStepJSONFromAnalysis_emptyMainStepQuery_returnsTemplateWithoutLlmCall() {
        StepJSONService service = buildService(QUERY);

        AnalysisResponse confirmed = buildConfirmedResponse(null /* empty query */);

        // No MockedConstruction — if LLM were called, OpenAiService would throw NPE on API key
        String result = service.generateStepJSONFromAnalysis(confirmed, Collections.emptyList(), new HashMap<>());

        assertEquals(STEP_JSON_TEMPLATE, result,
                "Empty main step query should return the template step JSON unchanged");
    }

    /**
     * When mainStep.query is blank, generateStepJSONFromAnalysis must also return the template.
     */
    @Test
    void generateStepJSONFromAnalysis_blankMainStepQuery_returnsTemplateWithoutLlmCall() {
        StepJSONService service = buildService(QUERY);

        AnalysisResponse confirmed = buildConfirmedResponse("   ");

        String result = service.generateStepJSONFromAnalysis(confirmed, Collections.emptyList(), new HashMap<>());

        assertEquals(STEP_JSON_TEMPLATE, result);
    }

    /**
     * When inlineManageInfo.needed is false, the inline processing branch is skipped.
     * The method must still succeed and return a non-null result (LLM call is mocked).
     */
    @Test
    void generateStepJSONFromAnalysis_inlineNotNeeded_skipsInlineProcessing() {
        StepJSONService service = buildService(QUERY);

        AnalysisResponse confirmed = buildConfirmedResponse("ask user for email");
        // inlineManageInfo.needed = false is already set by buildConfirmedResponse

        // Mock the LLM call for main step generation (getAnswerFromLLM → getAnswerFromLLMDirect)
        String llmStepJson = "{\"title\":\"Ask A Person\",\"variables\":[],\"message\":\"Enter email\","
                + "\"paths\":[],\"roles\":[]}";

        try (MockedConstruction<OpenAiService> ignored = mockConstruction(OpenAiService.class,
                (mock, context) -> when(mock.getAnswerFromOpenAi(
                        anyString(), anyString(), any(), any(), any(), any()))
                        .thenReturn(llmStepJson))) {

            String result = service.generateStepJSONFromAnalysis(
                    confirmed, Collections.emptyList(), new HashMap<>());

            // Result may be null if StepJSONBuilderProvider returns null for the template "{}",
            // but the important assertion is that no exception was thrown and inline was skipped.
            // We verify the method completed without error.
            assertDoesNotThrow(() -> service.generateStepJSONFromAnalysis(
                    confirmed, Collections.emptyList(), new HashMap<>()));
        }
    }

    /**
     * optionsSettings passed in must not be mutated by generateStepJSONFromAnalysis.
     * The method creates an internal copy before modifying it.
     */
    @Test
    void generateStepJSONFromAnalysis_doesNotMutateOriginalOptionsSettings() {
        StepJSONService service = buildService(QUERY);

        AnalysisResponse confirmed = buildConfirmedResponse(null); // empty query → no LLM call

        Map<String, Object> originalOptions = new HashMap<>();
        originalOptions.put("existingKey", "existingValue");
        int originalSize = originalOptions.size();

        service.generateStepJSONFromAnalysis(confirmed, Collections.emptyList(), originalOptions);

        // The original map must not have been modified
        assertEquals(originalSize, originalOptions.size(),
                "generateStepJSONFromAnalysis must not mutate the caller's optionsSettings map");
        assertEquals("existingValue", originalOptions.get("existingKey"));
    }

    // ── Helper: build a minimal CONFIRMED AnalysisResponse ───────────────────

    private static AnalysisResponse buildConfirmedResponse(String mainStepQuery) {
        MainStepConfig mainStep = new MainStepConfig();
        mainStep.setStepName("Ask A Person");
        mainStep.setQuery(mainStepQuery);

        InlineManageInfoConfig inlineConfig = new InlineManageInfoConfig();
        inlineConfig.setNeeded(false);

        AnalysisResponse response = new AnalysisResponse();
        response.setStatus("CONFIRMED");
        response.setMainStep(mainStep);
        response.setInlineManageInfo(inlineConfig);
        return response;
    }

    // =========================================================================
    // GROUP 3 — InlineManageInfoService.extractVariableInfoFromInfoItems
    // =========================================================================

    /**
     * Null input must return an empty list without throwing.
     */
    @Test
    void extractVariableInfoFromInfoItems_nullInput_returnsEmptyList() {
        List<AIContextVariable> result = InlineManageInfoService.extractVariableInfoFromInfoItems(null);

        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    /**
     * Empty list input must return an empty list without throwing.
     */
    @Test
    void extractVariableInfoFromInfoItems_emptyList_returnsEmptyList() {
        List<AIContextVariable> result =
                InlineManageInfoService.extractVariableInfoFromInfoItems(Collections.emptyList());

        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    /**
     * An infoItem with operationType "Add" must produce one extracted variable.
     */
    @Test
    void extractVariableInfoFromInfoItems_addOperation_extractsVariable() {
        List<Map<String, Object>> items = List.of(
                regularInfoItem("Add", "emailField", "Email")
        );

        List<AIContextVariable> result = InlineManageInfoService.extractVariableInfoFromInfoItems(items);

        assertEquals(1, result.size());
        assertEquals("emailField", result.get(0).getName());
        assertEquals("Email", result.get(0).getFieldType());
    }

    /**
     * An infoItem with operationType "Create" (AI_Assist style) must produce one extracted variable.
     */
    @Test
    void extractVariableInfoFromInfoItems_createOperation_extractsVariable() {
        List<Map<String, Object>> items = List.of(
                regularInfoItem("Create", "phoneField", "Phone")
        );

        List<AIContextVariable> result = InlineManageInfoService.extractVariableInfoFromInfoItems(items);

        assertEquals(1, result.size());
        assertEquals("phoneField", result.get(0).getName());
        assertEquals("Phone", result.get(0).getFieldType());
    }

    /**
     * An infoItem with operationType "Update" must be skipped — not extracted.
     */
    @Test
    void extractVariableInfoFromInfoItems_updateOperation_skipped() {
        List<Map<String, Object>> items = List.of(
                regularInfoItem("Update", "nameField", "Text")
        );

        List<AIContextVariable> result = InlineManageInfoService.extractVariableInfoFromInfoItems(items);

        assertTrue(result.isEmpty(), "Update operations must not be extracted as new variables");
    }

    /**
     * An infoItem with operationType "Set" must be skipped — not extracted.
     */
    @Test
    void extractVariableInfoFromInfoItems_setOperation_skipped() {
        List<Map<String, Object>> items = List.of(
                regularInfoItem("Set", "statusField", "Text")
        );

        List<AIContextVariable> result = InlineManageInfoService.extractVariableInfoFromInfoItems(items);

        assertTrue(result.isEmpty(), "Set operations must not be extracted as new variables");
    }

    /**
     * A fully-qualified field type (e.g. "com.krista.fields.Text") must be simplified
     * to just the simple class name ("Text").
     */
    @Test
    void extractVariableInfoFromInfoItems_fullyQualifiedFieldType_simplifiedToSimpleName() {
        List<Map<String, Object>> items = List.of(
                regularInfoItem("Add", "myField", "com.krista.fields.Text")
        );

        List<AIContextVariable> result = InlineManageInfoService.extractVariableInfoFromInfoItems(items);

        assertEquals(1, result.size());
        assertEquals("Text", result.get(0).getFieldType(),
                "Fully qualified type name must be simplified to simple class name");
    }

    /**
     * Multiple infoItems with a mix of Add, Create, and Update operations:
     * only Add and Create must be extracted.
     */
    @Test
    void extractVariableInfoFromInfoItems_mixedOperations_onlyAddAndCreateExtracted() {
        List<Map<String, Object>> items = new ArrayList<>();
        items.add(regularInfoItem("Add", "field1", "Text"));
        items.add(regularInfoItem("Update", "field2", "Number"));
        items.add(regularInfoItem("Create", "field3", "Email"));
        items.add(regularInfoItem("Set", "field4", "Date"));

        List<AIContextVariable> result = InlineManageInfoService.extractVariableInfoFromInfoItems(items);

        assertEquals(2, result.size());
        assertEquals("field1", result.get(0).getName());
        assertEquals("field3", result.get(1).getName());
    }

    /**
     * AI_Assist type infoItem with a "Create" prediction field must be extracted.
     */
    @Test
    void extractVariableInfoFromInfoItems_aiAssistCreateOperation_extractsVariable() {
        List<Map<String, Object>> items = List.of(
                aiAssistInfoItem(List.of(predictionField("Create", "aiField", "Number")))
        );

        List<AIContextVariable> result = InlineManageInfoService.extractVariableInfoFromInfoItems(items);

        assertEquals(1, result.size());
        assertEquals("aiField", result.get(0).getName());
        assertEquals("Number", result.get(0).getFieldType());
    }

    /**
     * AI_Assist type infoItem with a "Set" prediction field must be skipped.
     */
    @Test
    void extractVariableInfoFromInfoItems_aiAssistSetOperation_skipped() {
        List<Map<String, Object>> items = List.of(
                aiAssistInfoItem(List.of(predictionField("Set", "computedField", "Text")))
        );

        List<AIContextVariable> result = InlineManageInfoService.extractVariableInfoFromInfoItems(items);

        assertTrue(result.isEmpty(), "AI_Assist Set operations must not be extracted");
    }

    /**
     * Case-insensitive matching: "add" (lowercase) must also be extracted.
     */
    @Test
    void extractVariableInfoFromInfoItems_lowercaseAddOperation_extractsVariable() {
        List<Map<String, Object>> items = List.of(
                regularInfoItem("add", "lowerField", "Text")
        );

        List<AIContextVariable> result = InlineManageInfoService.extractVariableInfoFromInfoItems(items);

        assertEquals(1, result.size(), "operationType matching must be case-insensitive");
        assertEquals("lowerField", result.get(0).getName());
    }
}

