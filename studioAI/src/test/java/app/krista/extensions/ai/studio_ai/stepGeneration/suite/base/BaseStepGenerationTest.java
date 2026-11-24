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

package app.krista.extensions.ai.studio_ai.stepGeneration.suite.base;

import app.krista.extension.executor.ExtensionResponse;
import app.krista.extension.executor.Invoker;
import app.krista.extensions.ai.studio_ai.catalog.StudioGenerativeAIArea;
import app.krista.extensions.ai.studio_ai.dto.ConversationMessage;
import app.krista.extensions.ai.studio_ai.service.AsyncDbService;
import app.krista.extensions.ai.studio_ai.service.ClaudeService;
import app.krista.extensions.ai.studio_ai.service.LLMService;
import app.krista.extensions.ai.studio_ai.service.OpenAiService;
import app.krista.extensions.ai.studio_ai.cost.LLMCostTracker;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.config.StepGenerationTestConfig;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.simulator.UserSimulator;
import app.krista.extensions.util.KeyValueStore;
import app.krista.ksdk.entities.Entities;
import app.krista.ksdk.files.FileRepository;
import app.krista.ksdk.workspace.CatalogRequestEntityService;
import app.krista.ksdk.workspace.ConversationProvider;
import app.krista.ksdk.workspace.Workspace;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestInfo;
import org.mockito.Mock;
import org.mockito.MockedConstruction;
import org.mockito.MockitoAnnotations;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.AbstractExecutorService;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Abstract base class for every test class in the Step Generation suite.
 *
 * <p>Centralises mock wiring, singleton reset, the entry-point invocation, and the bidirectional
 * job lifecycle so individual test files stay focused on assertions.</p>
 *
 * <p><b>Mock mode:</b> {@link LLMService} is replaced by a Mockito stub. Phase 1 multi-turn
 * responses are stubbed via {@code getAnswerFromLLMWithConversation}; Phase 2 single-turn
 * responses via {@code getAnswerFromLLM}. The chained-response pattern means tests can script
 * one LLM reply per turn.</p>
 *
 * <p><b>Real mode:</b> The real {@link LLMService} is constructed against the configured provider
 * with an API key from {@code test.properties}. {@link StepGenerationTestConfig#requireApiKey()}
 * fails the test with a precise message when the key is absent.</p>
 *
 * <p>The catalog method is invoked through {@link StudioGenerativeAIArea} exactly as the platform
 * would, so the integration tests exercise the same code path the runtime calls.</p>
 *
 * <p>Singleton state cleared in {@code @BeforeEach}: {@link LLMService} static fields,
 * {@link AsyncDbService} static instance, and any thread-local cost-tracking residue from the
 * previous test.</p>
 */
public abstract class BaseStepGenerationTest {

    protected static final Logger LOGGER = LoggerFactory.getLogger(BaseStepGenerationTest.class);

    protected static final String STATUS_PENDING = "PENDING";
    protected static final String STATUS_AWAITING_INPUT = "AWAITING_INPUT";
    protected static final String STATUS_COMPLETE = "COMPLETE";
    protected static final String STATUS_FAILED = "FAILED";

    protected static final long DEFAULT_POLL_TIMEOUT_MS = 30_000L;
    protected static final long DEFAULT_POLL_INTERVAL_MS = 50L;

    protected static final StepGenerationTestConfig CONFIG = StepGenerationTestConfig.getInstance();

    @Mock
    protected FileRepository fileRepository;

    @Mock
    protected Invoker selfInvoker;

    @Mock
    protected Workspace workspace;

    @Mock
    protected Entities entities;

    @Mock
    protected CatalogRequestEntityService catalogRequestEntityService;

    @Mock
    protected ConversationProvider conversationProvider;

    @Mock
    protected KeyValueStore keyValueStore;

    /** The catalog area under test, instantiated lazily through {@link #newCatalogArea()}. */
    protected StudioGenerativeAIArea area;

    /** Queue of Phase 1 LLM responses, drained in order on each call. */
    private final Deque<String> phase1Responses = new ArrayDeque<>();

    /** Queue of Phase 2 LLM responses, drained in order on each call. */
    private final Deque<String> phase2Responses = new ArrayDeque<>();

    /** Counters used by verify helpers. */
    private final java.util.concurrent.atomic.AtomicInteger phase1Calls = new java.util.concurrent.atomic.AtomicInteger();
    private final java.util.concurrent.atomic.AtomicInteger phase2Calls = new java.util.concurrent.atomic.AtomicInteger();

    /** Optional supplier that overrides queue-based answers (e.g., for exception throwing). */
    private RuntimeException phase1ToThrow;
    private RuntimeException phase2ToThrow;

    private MockedConstruction<ClaudeService> claudeConstruction;
    private MockedConstruction<OpenAiService> openAiConstruction;
    private MockedConstruction<LLMService> llmConstruction;
    private AutoCloseable mocks;
    private long testStartTime;

    /** Set by {@link #drainJob} so {@code @AfterEach} can pull the cost report for this test. */
    protected String lastJobId;

    /**
     * Production code (StudioGenerativeAIArea) attaches the cost report to the COMPLETE/FAILED
     * response as {@code "llmMetrics"} and then calls {@code LLMCostTracker.cleanup(jobId)} —
     * which removes the registry entry. So {@code LLMCostTracker.generateReport(jobId)} called
     * from {@code @AfterEach} returns empty. We capture the report from the response map here.
     */
    protected java.util.Map<String, Object> lastCostReport = java.util.Collections.emptyMap();

    @BeforeEach
    void baseSetUp(TestInfo testInfo) {

        testStartTime = System.currentTimeMillis();
        LOGGER.info("Starting test: {}", testInfo.getDisplayName());

        mocks = MockitoAnnotations.openMocks(this);
        resetSingletons();

        if (CONFIG.isMockMode()) {
            setupMockMode(CONFIG.getLlmProvider());
        } else {
            CONFIG.requireApiKey();
            setupRealMode(CONFIG.getLlmProvider(), CONFIG.getApiKey());
        }
    }

    @AfterEach
    void baseTearDown(TestInfo testInfo) throws Exception {

        long duration = System.currentTimeMillis() - testStartTime;
        // Use the cost report captured from the COMPLETE/FAILED response (set by drainJob)
        // because production cleans up the registry entry before @AfterEach runs.
        java.util.Map<String, Object> report = lastCostReport;
        TestCostRegistry.record(testInfo.getDisplayName(), duration, report);
        lastJobId = null;
        lastCostReport = java.util.Collections.emptyMap();
        // Write a per-test row to build/cost-stream.tsv so the Gradle afterTest hook can
        // print one clean line per test with status + tokens + cost + running total. This
        // avoids forwarding all test-JVM stdout (which produces noisy LOGGER output).
        // Use the test method name (not display name) as the row key — @RepeatedTest's
        // display name "repetition 1 of 3" wouldn't match Gradle's "method()[N]" desc.name.
        String key = testInfo.getTestMethod()
                .map(java.lang.reflect.Method::getName)
                .orElse(testInfo.getDisplayName());
        writeCostStreamRow(key, duration, report);
        if (llmConstruction != null) {
            llmConstruction.close();
        }
        if (claudeConstruction != null) {
            claudeConstruction.close();
        }
        if (openAiConstruction != null) {
            openAiConstruction.close();
        }
        if (mocks != null) {
            mocks.close();
        }
        phase1Responses.clear();
        phase2Responses.clear();
        phase1Calls.set(0);
        phase2Calls.set(0);
        phase1ToThrow = null;
        phase2ToThrow = null;
    }

    // -----------------------------------------------------------------------
    // Mode setup
    // -----------------------------------------------------------------------

    private void setupMockMode(String provider) {

        Map<String, Object> attrs = providerAttributes(provider, "mock-key-not-used");
        wireInvokerAndWorkspace(attrs, "mock");
        // Mock LLMService directly. The real LLMService delegates to ClaudeService / OpenAiService
        // through a multi-step path that's brittle to intercept piecewise; mocking the public API
        // is simpler and matches what the production callers depend on.
        llmConstruction = mockConstruction(LLMService.class, (mock, ctx) -> {
            when(mock.getPrimaryLLMType()).thenReturn(provider);
            // Use any() for everything to avoid argument-type dispatch surprises with overloads.
            when(mock.getAnswerFromLLMWithConversation(any(), any(), any()))
                    .thenAnswer(inv -> nextPhase1Response());
            when(mock.getAnswerFromLLMWithConversation(any(), any()))
                    .thenAnswer(inv -> nextPhase1Response());
            when(mock.getAnswerFromLLMWithConversation(any(), any(), any(), any(), any(), any()))
                    .thenAnswer(inv -> nextPhase1Response());
            when(mock.getAnswerFromLLMWithConversation(any(), any(), any(), any(), any(), any(), any()))
                    .thenAnswer(inv -> nextPhase1Response());
            when(mock.getAnswerFromLLM(any(), any()))
                    .thenAnswer(inv -> nextPhase2Response());
            when(mock.getAnswerFromLLMDirect(any(), any(), any(), any(), any(), any()))
                    .thenAnswer(inv -> nextPhase2Response());
            when(mock.getAnswerFromLLMForSolveAProblem(any(), any(), any(), any(), any(), any()))
                    .thenAnswer(inv -> nextPhase2Response());
        });
        area = newCatalogArea();
    }

    private void setupRealMode(String provider, String apiKey) {

        Map<String, Object> attrs = providerAttributes(provider, apiKey);
        wireInvokerAndWorkspace(attrs, "real");
        area = newCatalogArea();
    }

    private String nextPhase1Response() {

        phase1Calls.incrementAndGet();
        if (phase1ToThrow != null) {
            throw phase1ToThrow;
        }
        if (phase1Responses.isEmpty()) {
            // Throw RuntimeException (not AssertionError) so the production catch-block in
            // executeAnalysisPhase can intercept and surface a deterministic FAILED state
            // rather than the job staying PENDING and the test hanging.
            throw new RuntimeException(
                    "Phase 1 LLM stub queue is empty — add a response via mockPhase1Responses(...).");
        }
        return phase1Responses.removeFirst();
    }

    private String nextPhase2Response() {

        phase2Calls.incrementAndGet();
        if (phase2ToThrow != null) {
            throw phase2ToThrow;
        }
        if (phase2Responses.isEmpty()) {
            throw new RuntimeException(
                    "Phase 2 LLM stub queue is empty — add a response via mockPhase2Responses(...).");
        }
        return phase2Responses.removeFirst();
    }

    private void wireInvokerAndWorkspace(Map<String, Object> attrs, String prefix) {

        when(selfInvoker.getAttributes()).thenReturn(attrs);
        when(selfInvoker.getInvokerId()).thenReturn(prefix + "-invoker-id");
        when(selfInvoker.getInvokerName()).thenReturn(prefix + "-invoker");
        when(selfInvoker.getWorkspaceId()).thenReturn(prefix + "-ws-id");
        when(workspace.getWorkspaceId()).thenReturn(prefix + "-ws-id");
        when(workspace.getWorkspaceName()).thenReturn(prefix + "-workspace");
    }

    private Map<String, Object> providerAttributes(String provider, String apiKey) {

        Map<String, Object> attrs = new HashMap<>();
        attrs.put("Primary LLM", provider);
        attrs.put("Primary LLM API Key", apiKey);
        return attrs;
    }

    /**
     * Constructs the {@link StudioGenerativeAIArea} via its public constructor with all-mocked
     * collaborators. The catalog area is heavy to instantiate — failures are surfaced as test
     * failures with the original cause attached.
     *
     * @return a freshly constructed catalog area
     */
    private StudioGenerativeAIArea newCatalogArea() {

        try {
            StudioGenerativeAIArea instance = new StudioGenerativeAIArea(selfInvoker, keyValueStore, fileRepository,
                    entities, catalogRequestEntityService, workspace, conversationProvider);
            replaceExecutorWithDirect(instance);
            return instance;
        } catch (Exception e) {
            throw new RuntimeException("Failed to construct StudioGenerativeAIArea for test", e);
        }
    }

    /**
     * Replaces the catalog area's internal executor with a direct (current-thread) one so Phase 1
     * runs on the test thread. Mockito's {@code MockedConstruction} is scoped per thread; without
     * this swap, the construction interception would not see the {@code ClaudeService} that the
     * production code instantiates on a worker thread.
     *
     * @param area the catalog area whose executor should be replaced
     * @throws ReflectiveOperationException when the field cannot be located
     */
    private static void replaceExecutorWithDirect(StudioGenerativeAIArea area) throws ReflectiveOperationException {

        Field executorField = StudioGenerativeAIArea.class.getDeclaredField("executorService");
        executorField.setAccessible(true);
        executorField.set(area, new DirectExecutorService());
    }

    /**
     * An {@link ExecutorService} that runs every submitted task synchronously on the calling
     * thread. Used by the test base class to make the catalog method's executor inert so Mockito
     * mocks (which are thread-local) apply to Phase 1 work.
     */
    private static final class DirectExecutorService extends AbstractExecutorService {

        private volatile boolean shutdown;

        @Override
        public void execute(Runnable command) {

            command.run();
        }

        @Override
        public void shutdown() {

            shutdown = true;
        }

        @Override
        public List<Runnable> shutdownNow() {

            shutdown = true;
            return Collections.emptyList();
        }

        @Override
        public boolean isShutdown() {

            return shutdown;
        }

        @Override
        public boolean isTerminated() {

            return shutdown;
        }

        @Override
        public boolean awaitTermination(long timeout, TimeUnit unit) {

            return true;
        }
    }

    // -----------------------------------------------------------------------
    // Singleton management
    // -----------------------------------------------------------------------

    /**
     * Resets every studioAI singleton that holds state between tests. Without this, the previous
     * test's mocked {@code LLMService} or {@code AsyncDbService} bleeds into the next.
     */
    private void resetSingletons() {

        clearStaticFields(LLMService.class);
        clearStaticFields(AsyncDbService.class);
    }

    /**
     * Static-field clear is exposed for tests that need a hard reset between catalog calls
     * within one test method.
     */
    protected void resetSingletonsManual() {

        resetSingletons();
    }

    private static void clearStaticFields(Class<?> clazz) {

        try {
            for (Field field : clazz.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers()) && !Modifier.isFinal(field.getModifiers())) {
                    field.setAccessible(true);
                    field.set(null, null);
                }
            }
        } catch (Exception e) {
            LOGGER.warn("Could not reset singleton state for {}: {}", clazz.getName(), e.getMessage());
        }
    }


    // -----------------------------------------------------------------------
    // Catalog method invocation
    // -----------------------------------------------------------------------

    /**
     * Calls {@link StudioGenerativeAIArea#generateStepJSONJob} exactly as the platform would.
     *
     * @param query                  user query
     * @param conversationDefinition conversation definition JSON
     * @param stepJSON               step JSON template
     * @param stepType               step-type code (e.g., {@code "CST_1040"})
     * @param options                options JSON
     * @param previousStepID         id of the prior step, or empty string
     * @return the extension response wrapping the new job id
     */
    protected ExtensionResponse generateStepJSONJob(String query,
                                                     String conversationDefinition,
                                                     String stepJSON,
                                                     String stepType,
                                                     String options,
                                                     String previousStepID) {

        return area.generateStepJSONJob(query, conversationDefinition, stepJSON, stepType, options, previousStepID);
    }

    /**
     * Calls {@link StudioGenerativeAIArea#getJobResult} for a job id.
     *
     * @param jobId job id returned by {@link #generateStepJSONJob}
     * @return the extension response wrapping the job result map
     */
    protected ExtensionResponse getJobResult(String jobId) {

        return area.getJobResult(jobId);
    }

    /**
     * Calls {@link StudioGenerativeAIArea#submitAnswerToLLMQuestion} for a job that's awaiting
     * input.
     *
     * @param jobId  job id
     * @param answer the user's answer to the LLM's question
     * @return the extension response
     */
    protected ExtensionResponse submitAnswer(String jobId, String answer) {

        return area.submitAnswerToLLMQuestion(jobId, answer);
    }

    /**
     * Polls {@link #getJobResult(String)} until the job leaves {@code PENDING} status or the
     * supplied timeout elapses. Returns the most recent result map.
     *
     * @param jobId    job id
     * @param timeoutMs maximum time to wait
     * @return the result map at completion, or the last observed map at timeout
     */
    protected Map<String, Object> waitForNonPending(String jobId, long timeoutMs) {

        long deadline = System.currentTimeMillis() + timeoutMs;
        Map<String, Object> last = null;
        while (System.currentTimeMillis() < deadline) {
            ExtensionResponse response = getJobResult(jobId);
            last = response.getResponseValue();
            String status = last == null ? null : (String) last.get("Status");
            if (status != null && !STATUS_PENDING.equals(status)) {
                return last;
            }
            sleep(DEFAULT_POLL_INTERVAL_MS);
        }
        return last;
    }

    /**
     * Drives a job through to completion using the supplied {@link UserSimulator} for any
     * {@code AWAITING_INPUT} rounds. Fails the test if the configured max-turn cap is exceeded.
     *
     * @param jobId     job id returned by the initial catalog call
     * @param simulator user-simulator that produces answers for the LLM's questions
     * @return the final result map (status {@code COMPLETE} or {@code FAILED})
     */
    protected Map<String, Object> drainJob(String jobId, UserSimulator simulator) {

        assertNotNull(jobId, "jobId must be non-null");
        assertNotNull(simulator, "simulator must be non-null");
        lastJobId = jobId;
        int turn = 1;
        int cap = CONFIG.getMaxTurns();
        while (turn <= cap) {
            Map<String, Object> result = waitForNonPending(jobId, DEFAULT_POLL_TIMEOUT_MS);
            if (result == null) {
                throw new AssertionError("Job " + jobId + " produced a null result on turn " + turn);
            }
            String status = (String) result.get("Status");
            if (STATUS_COMPLETE.equals(status) || STATUS_FAILED.equals(status)) {
                // Capture the cost report before returning. Production code attached it as
                // "llmMetrics" right before cleaning the registry entry.
                Object metrics = result.get("llmMetrics");
                if (metrics instanceof java.util.Map<?, ?> m) {
                    @SuppressWarnings("unchecked")
                    java.util.Map<String, Object> typed = (java.util.Map<String, Object>) m;
                    lastCostReport = typed;
                }
                return result;
            }
            if (!STATUS_AWAITING_INPUT.equals(status)) {
                throw new AssertionError("Unexpected status '" + status + "' on job " + jobId
                        + " (turn " + turn + ")");
            }
            String question = (String) result.get("Question");
            String answer = simulator.answer(question, turn);
            ExtensionResponse submit = submitAnswer(jobId, answer);
            Map<String, Object> submitResult = submit.getResponseValue();
            if (submitResult != null && STATUS_FAILED.equals(submitResult.get("Status"))) {
                return submitResult;
            }
            turn++;
        }
        throw new AssertionError("Job " + jobId + " exceeded the max-turn cap of " + cap);
    }

    // -----------------------------------------------------------------------
    // LLM mock helpers (mock mode only)
    // -----------------------------------------------------------------------

    /**
     * Enqueues Phase 1 multi-turn LLM responses, consumed in order on each call.
     *
     * @param responses ordered Phase 1 responses, typically JSON envelopes
     */
    protected void mockPhase1Responses(String... responses) {

        assertMockMode("mockPhase1Responses");
        for (String response : responses) {
            phase1Responses.addLast(response);
        }
    }

    /**
     * Alias for {@link #mockPhase1Responses(String...)} — kept for tests that prefer the more
     * descriptive name when the dynamic-context overload is the relevant production call.
     *
     * @param responses ordered Phase 1 responses
     */
    protected void mockPhase1ResponsesWithDynamicContext(String... responses) {

        mockPhase1Responses(responses);
    }

    /**
     * Enqueues Phase 2 single-turn LLM responses, consumed in order. {@code MakeADecision} and
     * {@code Loop} builders may make several Phase 2 calls per generation — supply one response
     * per expected call.
     *
     * @param responses ordered Phase 2 responses, typically the generated step JSON
     */
    protected void mockPhase2Responses(String... responses) {

        assertMockMode("mockPhase2Responses");
        for (String response : responses) {
            phase2Responses.addLast(response);
        }
    }

    /**
     * Configures every Phase 1 LLM call in this test to throw the supplied exception.
     *
     * @param exception exception to throw
     */
    protected void mockPhase1Throws(RuntimeException exception) {

        assertMockMode("mockPhase1Throws");
        phase1ToThrow = exception;
    }

    /**
     * Configures every Phase 2 LLM call in this test to throw the supplied exception.
     *
     * @param exception exception to throw
     */
    protected void mockPhase2Throws(RuntimeException exception) {

        assertMockMode("mockPhase2Throws");
        phase2ToThrow = exception;
    }

    /**
     * Asserts the Phase 1 LLM was called at least once.
     */
    protected void verifyPhase1Called() {

        assertMockMode("verifyPhase1Called");
        if (phase1Calls.get() == 0) {
            throw new AssertionError("Phase 1 LLM was expected to be called but was not.");
        }
    }

    /**
     * Asserts the Phase 2 LLM was called at least once.
     */
    protected void verifyPhase2Called() {

        assertMockMode("verifyPhase2Called");
        if (phase2Calls.get() == 0) {
            throw new AssertionError("Phase 2 LLM was expected to be called but was not.");
        }
    }

    /**
     * Asserts neither phase invoked the LLM.
     */
    protected void verifyLlmNotCalled() {

        assertMockMode("verifyLlmNotCalled");
        if (phase1Calls.get() != 0 || phase2Calls.get() != 0) {
            throw new AssertionError("Expected no LLM calls but got phase1=" + phase1Calls.get()
                    + ", phase2=" + phase2Calls.get());
        }
    }

    /**
     * Returns the number of Phase 1 LLM calls observed so far.
     *
     * @return Phase 1 call count
     */
    protected int phase1CallCount() {

        return phase1Calls.get();
    }

    /**
     * Returns the number of Phase 2 LLM calls observed so far.
     *
     * @return Phase 2 call count
     */
    protected int phase2CallCount() {

        return phase2Calls.get();
    }

    // -----------------------------------------------------------------------
    // Mode helpers
    // -----------------------------------------------------------------------

    /**
     * Returns whether the suite is running in mock mode.
     *
     * @return {@code true} when LLM calls are stubbed
     */
    protected boolean isMockMode() {

        return CONFIG.isMockMode();
    }

    private void assertMockMode(String methodName) {

        if (!CONFIG.isMockMode()) {
            LOGGER.info("{} skipped — only available in mock mode", methodName);
        }
    }

    // -----------------------------------------------------------------------
    // Misc
    // -----------------------------------------------------------------------

    /** Parameter shape used by tests that drive the LLM with a fixed conversation. */
    protected static List<ConversationMessage> emptyConversation() {

        return List.of();
    }

    // -----------------------------------------------------------------------
    // Dual-mode runners
    // -----------------------------------------------------------------------

    /**
     * Runs the supplied {@link app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.Scenario}
     * end-to-end and returns the result map. Mock mode applies the scenario's scripted Phase 1 / Phase 2
     * stubs and scripted simulator answers. Real mode uses a {@code HaikuUserSimulator} pinned to the
     * scenario's goal.
     *
     * @param scenario the pinned scenario describing the goal and (in mock mode) stubs
     * @param stepType the CST_xxxx code
     * @return the final job result map (status COMPLETE or FAILED)
     */
    protected Map<String, Object> runScenario(
            app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.Scenario scenario,
            String stepType) {

        return runScenarioWithOptions(scenario, stepType,
                app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.TestDataBuilder
                        .options().build());
    }

    /**
     * Mode-aware scenario runner that lets the caller pass a pre-built options JSON.
     *
     * @param scenario  the scenario
     * @param stepType  CST_xxxx code
     * @param optionsJson custom options JSON
     * @return the final job result map
     */
    protected Map<String, Object> runScenarioWithOptions(
            app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.Scenario scenario,
            String stepType,
            String optionsJson) {

        app.krista.extensions.ai.studio_ai.stepGeneration.suite.simulator.UserSimulator simulator;
        if (isMockMode()) {
            for (String r : scenario.mockPhase1Responses()) {
                mockPhase1Responses(r);
            }
            for (String r : scenario.mockPhase2Responses()) {
                mockPhase2Responses(r);
            }
            simulator = new app.krista.extensions.ai.studio_ai.stepGeneration.suite.simulator
                    .ScriptedUserSimulator(scenario.scriptedAnswers().toArray(new String[0]));
        } else {
            simulator = new app.krista.extensions.ai.studio_ai.stepGeneration.suite.simulator
                    .HaikuUserSimulator(scenario.goal());
        }

        String conv = app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.TestDataBuilder
                .conversation().build();
        String blank = app.krista.extensions.ai.studio_ai.stepGeneration.suite.fixtures
                .StepFixtures.blankStepJson(stepType);
        app.krista.extension.executor.ExtensionResponse r = generateStepJSONJob(
                scenario.goal(), conv, blank, stepType, optionsJson, "");
        String jobId = app.krista.extensions.ai.studio_ai.stepGeneration.suite.base
                .ResponseValidator.extractJobId(r);
        return drainJob(jobId, simulator);
    }

    /**
     * Convenience: runs the scenario and dispatches default dual-mode assertions automatically.
     * Use when the scenario carries everything needed to assert success ({@link Scenario#expectFieldCount},
     * {@link Scenario#expectFieldTypes}, etc.). For custom assertions, call {@link #runScenario(Scenario, String)}
     * and assert manually.
     *
     * @param scenario the scenario
     * @param stepType CST_xxxx code
     */
    protected void runAndAssertScenario(
            app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.Scenario scenario,
            String stepType) {

        Map<String, Object> result = runScenario(scenario, stepType);
        app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.ResponseValidator
                .assertStatusComplete(result);
        if (isMockMode()) {
            app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.DualModeAssertions
                    .assertExactFields(result, scenario, stepType);
        } else {
            app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.DualModeAssertions
                    .assertBoundedFields(result, scenario, stepType);
        }
    }

    // -----------------------------------------------------------------------
    // Phase-1 / Phase-2 response builders (canonical shapes per prompt files)
    // -----------------------------------------------------------------------

    /** Builds a Phase 1 SUMMARY response per {@code prompts/analysis/<step>_analysis.txt}. */
    protected static String summaryResponse(String confirmationMessage) {

        return "{\"status\":\"SUMMARY\",\"confirmationMessage\":" + jsonString(confirmationMessage) + "}";
    }

    /** Builds a Phase 1 CONFIRMED response with no inline ManageInfo. */
    protected static String confirmedResponse(String mainStepQuery) {

        return "{\"status\":\"CONFIRMED\",\"inlineManageInfo\":{\"needed\":false},"
                + "\"mainStep\":{\"query\":" + jsonString(mainStepQuery)
                + ",\"attributes\":{\"isNeeded\":false,\"fieldTypes\":[]}}}";
    }

    /** Builds a Phase 1 CONFIRMED response with a populated inline ManageInfo block. */
    protected static String confirmedResponseWithInline(String mainStepQuery, String inlineQuery) {

        return "{\"status\":\"CONFIRMED\",\"inlineManageInfo\":{\"needed\":true,"
                + "\"query\":" + jsonString(inlineQuery)
                + ",\"attributes\":{\"isNeeded\":false,\"fieldTypes\":[]}},"
                + "\"mainStep\":{\"query\":" + jsonString(mainStepQuery)
                + ",\"attributes\":{\"isNeeded\":false,\"fieldTypes\":[]}}}";
    }

    /** Builds a Phase 1 QUESTION (USER) response. */
    protected static String userQuestionResponse(String question) {

        return "{\"status\":\"QUESTION\",\"questionType\":\"USER\",\"question\":" + jsonString(question) + "}";
    }

    /**
     * Builds a Phase 2 step JSON response in the AskAPerson / PMRequest / AskAPerson family
     * shape: {@code {variables, message, paths, roles, title}}.
     *
     * @param variablesJsonArray inner array body, e.g. {@code "{...},{...}"}
     * @param title              step title
     * @return the step JSON string
     */
    protected static String phase2FormResponse(String variablesJsonArray, String title) {

        return "{\"variables\":[" + variablesJsonArray + "],\"message\":\"\",\"paths\":[],\"roles\":[],"
                + "\"title\":" + jsonString(title) + "}";
    }

    /** Convenience for {@link #phase2FormResponse(String, String)} with a default title. */
    protected static String phase2FormResponse(String variablesJsonArray) {

        return phase2FormResponse(variablesJsonArray, "Test Form");
    }

    /** JSON-quotes a string and escapes embedded quotes / backslashes / newlines. */
    protected static String jsonString(String text) {

        if (text == null) {
            return "null";
        }
        return "\"" + text
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r") + "\"";
    }

    private static void sleep(long ms) {

        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError("Interrupted while polling job status", e);
        }
    }

    private static String truncate(String s, int max) {

        if (s == null) {
            return "";
        }
        return s.length() <= max ? s : "..." + s.substring(s.length() - (max - 3));
    }

    @SuppressWarnings("unchecked")
    private static void writeCostStreamRow(String testName, long wallMs,
                                           java.util.Map<String, Object> report) {

        long inTok = report.get("totalInputTokens") instanceof Number n1 ? n1.longValue() : 0L;
        long outTok = report.get("totalOutputTokens") instanceof Number n2 ? n2.longValue() : 0L;
        double cost = 0.0;
        Object ec = report.get("estimatedCost");
        if (ec instanceof java.util.Map<?, ?> m) {
            Object tc = ((java.util.Map<String, Object>) m).get("totalCost");
            if (tc instanceof Number n3) {
                cost = n3.doubleValue();
            }
        }
        try {
            java.io.File f = new java.io.File("build/cost-stream.tsv");
            f.getParentFile().mkdirs();
            try (java.io.FileWriter w = new java.io.FileWriter(f, true)) {
                w.write(testName + "\t" + inTok + "\t" + outTok + "\t" + cost + "\t" + wallMs + "\n");
                w.flush();
            }
        } catch (java.io.IOException ignored) {
            // Cost stream is informational; never fail the test on a write error.
        }
    }
}
