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

package app.krista.extensions.ai.studio_ai.stepInfo.suite.base;

import app.krista.extension.executor.ExtensionResponse;
import app.krista.extension.executor.Invoker;
import app.krista.extensions.ai.studio_ai.catalog.StudioGenerativeAIArea;
import app.krista.extensions.ai.studio_ai.service.LLMService;
import app.krista.extensions.ai.studio_ai.stepInfo.suite.config.StepInfoTestConfig;
import app.krista.ksdk.entities.Entities;
import app.krista.ksdk.files.FileRepository;
import app.krista.ksdk.workspace.CatalogRequestEntityService;
import app.krista.ksdk.workspace.ConversationProvider;
import app.krista.ksdk.workspace.Workspace;
import app.krista.extensions.util.KeyValueStore;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestInfo;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.fail;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * Abstract base class for every test class in the Generate Step Info suite.
 *
 * <p>Centralizes mock wiring, singleton reset, the entry-point invocation, and prompt-capture
 * helpers so individual test files stay focused on assertions.</p>
 *
 * <p><b>Mock mode:</b> {@link LLMService} is mocked via Mockito; tests are deterministic and
 * make no API calls. Default behavior is to return a fixed title/description string from any
 * call to {@code getAnswerFromLLM}.</p>
 *
 * <p><b>Real mode:</b> {@link LLMService} is constructed against the real provider with
 * an API key from {@code test.properties}. Assertions become structural ("title is non-blank")
 * rather than exact-string.</p>
 *
 * <p>The catalog request is invoked by reflection against {@link StudioGenerativeAIArea} so
 * the integration tests exercise the same code path the platform calls.</p>
 */
public abstract class BaseStepInfoTest {

    protected static final Logger LOGGER = LoggerFactory.getLogger(BaseStepInfoTest.class);

    /** Default mock title returned by the mocked LLM unless overridden. */
    protected static final String DEFAULT_MOCK_TITLE = "Generated Step Title";

    /** Default mock description returned by the mocked LLM unless overridden. */
    protected static final String DEFAULT_MOCK_DESCRIPTION = "Generated step description for the requested step.";

    private static final StepInfoTestConfig CONFIG = StepInfoTestConfig.getInstance();

    @Mock
    protected LLMService llmService;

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

    /** The catalog area under test — instantiated lazily because its constructor is heavy. */
    protected StudioGenerativeAIArea area;

    private AutoCloseable mocks;
    private long testStartTime;

    private ArgumentCaptor<List<String>> contextCaptor;
    private ArgumentCaptor<String> questionCaptor;
    private boolean promptsCaptured;
    private String capturedUserPrompt;
    private String capturedSystemPrompt;

    @BeforeEach
    void baseSetUp(TestInfo testInfo) {

        testStartTime = System.currentTimeMillis();
        LOGGER.info("Starting test: {}", testInfo.getDisplayName());

        mocks = MockitoAnnotations.openMocks(this);
        resetSingleton(LLMService.class);
        promptsCaptured = false;
        capturedUserPrompt = null;
        capturedSystemPrompt = null;

        if (CONFIG.isMockMode()) {
            setupMockMode(CONFIG.getLlmProvider());
        } else {
            setupRealMode(CONFIG.getLlmProvider(), CONFIG.getApiKey());
        }
    }

    @AfterEach
    void baseTearDown(TestInfo testInfo) throws Exception {

        long duration = System.currentTimeMillis() - testStartTime;
        LOGGER.info("Test completed: {} ({}ms)", testInfo.getDisplayName(), duration);
        if (mocks != null) {
            mocks.close();
        }
    }

    // -----------------------------------------------------------------------
    // Setup helpers
    // -----------------------------------------------------------------------

    private void setupMockMode(String provider) {

        Map<String, Object> attrs = providerAttributes(provider, "mock-key-not-used");
        when(selfInvoker.getAttributes()).thenReturn(attrs);
        when(selfInvoker.getInvokerId()).thenReturn("mock-invoker-id");
        when(selfInvoker.getInvokerName()).thenReturn("mock-invoker");
        when(workspace.getWorkspaceId()).thenReturn("mock-ws-id");
        when(workspace.getWorkspaceName()).thenReturn("mock-workspace");

        when(llmService.getPrimaryLLMType()).thenReturn(provider);
        when(llmService.getAnswerFromLLM(anyList(), anyString())).thenAnswer(invocation -> {
            String prompt = invocation.getArgument(1);
            // Title prompts are short and ask for "a title"; description prompts are long.
            if (prompt != null && prompt.contains("description")) {
                return DEFAULT_MOCK_DESCRIPTION;
            }
            return DEFAULT_MOCK_TITLE;
        });
        injectLLMServiceSingleton(llmService);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<String>> cc = ArgumentCaptor.forClass(List.class);
        contextCaptor = cc;
        questionCaptor = ArgumentCaptor.forClass(String.class);

        area = newCatalogArea();
    }

    private void setupRealMode(String provider, String apiKey) {

        if (apiKey == null || apiKey.isBlank()) {
            fail("Real mode requires a non-blank API key for provider " + provider
                    + ". Set it in test.properties or the matching environment variable.");
        }
        Map<String, Object> attrs = providerAttributes(provider, apiKey);
        when(selfInvoker.getAttributes()).thenReturn(attrs);
        when(selfInvoker.getInvokerId()).thenReturn("real-invoker-id");
        when(selfInvoker.getInvokerName()).thenReturn("real-invoker");
        when(workspace.getWorkspaceId()).thenReturn("real-ws-id");
        when(workspace.getWorkspaceName()).thenReturn("real-workspace");

        LLMService realService = LLMService.getInstance(selfInvoker, fileRepository);
        // Replace the @Mock field reference so verify() calls don't blow up — verify is gated
        // on isMockMode() in helper methods anyway.
        llmService = realService;
        area = newCatalogArea();
    }

    /**
     * Recreates the catalog area with an LLM provider override mid-test (used by parity tests
     * that iterate Claude/OpenAI within a single run).
     *
     * @param provider "Claude" or "OpenAI"
     */
    protected void reinitializeWithProvider(String provider) {

        try {
            if (mocks != null) mocks.close();
        } catch (Exception ignored) {
        }
        mocks = MockitoAnnotations.openMocks(this);
        resetSingleton(LLMService.class);
        promptsCaptured = false;
        capturedUserPrompt = null;
        capturedSystemPrompt = null;

        if (CONFIG.isMockMode()) {
            setupMockMode(provider);
        } else {
            setupRealMode(provider, CONFIG.getApiKeyForProvider(provider));
        }
    }

    private Map<String, Object> providerAttributes(String provider, String apiKey) {

        Map<String, Object> attrs = new HashMap<>();
        attrs.put("Primary LLM", provider);
        attrs.put("Primary LLM API Key", apiKey);
        return attrs;
    }

    /**
     * Constructs the {@link StudioGenerativeAIArea} via its public constructor with all-mocked
     * collaborators. Wraps the call so initialization failures are surfaced as test failures
     * rather than ambiguous {@link RuntimeException}s.
     *
     * @return a freshly constructed catalog area
     */
    private StudioGenerativeAIArea newCatalogArea() {

        try {
            return new StudioGenerativeAIArea(selfInvoker, keyValueStore, fileRepository, entities,
                    catalogRequestEntityService, workspace, conversationProvider);
        } catch (Exception e) {
            throw new RuntimeException("Failed to construct StudioGenerativeAIArea for test", e);
        }
    }

    // -----------------------------------------------------------------------
    // LLMService singleton management
    // -----------------------------------------------------------------------

    /**
     * Clears every non-final static field on the supplied class. Used to reset the
     * {@link LLMService} singleton between tests so each test sees a clean state.
     *
     * @param clazz class whose static state to clear
     */
    protected static void resetSingleton(Class<?> clazz) {

        try {
            for (Field field : clazz.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers()) && !Modifier.isFinal(field.getModifiers())) {
                    field.setAccessible(true);
                    field.set(null, null);
                }
            }
        } catch (Exception e) {
            LOGGER.warn("Could not reset singleton for {}: {}", clazz.getName(), e.getMessage());
        }
    }

    /**
     * Injects a specific {@link LLMService} instance into the singleton's static slot so the
     * catalog area picks up the mock when it calls {@code LLMService.getInstance(...)}.
     *
     * @param service the service instance to install
     */
    private void injectLLMServiceSingleton(LLMService service) {

        try {
            Field instanceField = LLMService.class.getDeclaredField("llmServiceObj");
            instanceField.setAccessible(true);
            instanceField.set(null, service);
            Field selfField = LLMService.class.getDeclaredField("self");
            selfField.setAccessible(true);
            selfField.set(null, selfInvoker);
            Field repoField = LLMService.class.getDeclaredField("fileRepository");
            repoField.setAccessible(true);
            repoField.set(null, fileRepository);
        } catch (Exception e) {
            throw new RuntimeException("Could not inject LLMService singleton", e);
        }
    }

    // -----------------------------------------------------------------------
    // Entry-point invocation
    // -----------------------------------------------------------------------

    /**
     * Calls {@link StudioGenerativeAIArea#generateStepInfo} exactly as the platform would.
     *
     * @param conversationDefinition conversation definition JSON
     * @param stepId                 ID of the step to generate info for
     * @param options                options JSON
     * @param type                   list of requested types ({@code "Title"} and/or {@code "Description"})
     * @param path                   path filter, or empty/null
     * @return the extension response
     */
    protected ExtensionResponse generateStepInfo(String conversationDefinition,
                                                  String stepId,
                                                  String options,
                                                  Object type,
                                                  String path) {

        return area.generateStepInfo(conversationDefinition, stepId, options, type, path);
    }

    /**
     * Convenience overload for the most common shape: both title and description, no path filter.
     *
     * @param conversationDefinition conversation definition JSON
     * @param stepId                 ID of the step
     * @param options                options JSON
     * @return the extension response
     */
    protected ExtensionResponse generateBoth(String conversationDefinition, String stepId, String options) {

        return area.generateStepInfo(conversationDefinition, stepId, options,
                TestDataBuilder.bothTypes(), "");
    }

    // -----------------------------------------------------------------------
    // Prompt capture (mock mode only)
    // -----------------------------------------------------------------------

    /**
     * Captures the most recent prompt sent to the mocked LLM. Idempotent — only calls verify()
     * on first invocation, then caches the result.
     */
    private void capturePromptsIfNeeded() {

        if (promptsCaptured) return;
        try {
            verify(llmService, atLeastOnce()).getAnswerFromLLM(
                    contextCaptor.capture(), questionCaptor.capture());
            capturedUserPrompt = questionCaptor.getValue();
            List<String> ctx = contextCaptor.getValue();
            capturedSystemPrompt = (ctx != null && !ctx.isEmpty()) ? ctx.get(0) : "";
            promptsCaptured = true;
        } catch (Exception e) {
            fail("Could not capture prompts. Was the LLM API called? " + e.getMessage());
        }
    }

    /**
     * Returns the user prompt sent to the LLM (mock mode only). Must be called after a
     * {@link #generateStepInfo} invocation.
     *
     * @return the captured user prompt
     */
    protected String getCapturedUserPrompt() {

        assertMockMode("getCapturedUserPrompt");
        capturePromptsIfNeeded();
        return capturedUserPrompt;
    }

    /**
     * Returns the system prompt (context) sent to the LLM (mock mode only).
     *
     * @return the captured system prompt
     */
    protected String getCapturedSystemPrompt() {

        assertMockMode("getCapturedSystemPrompt");
        capturePromptsIfNeeded();
        return capturedSystemPrompt;
    }

    /**
     * Asserts the captured user prompt contains the given substring.
     *
     * @param substring substring expected to be present
     */
    protected void assertPromptContains(String substring) {

        // Mock-mode only — Mockito ArgumentCaptor cannot capture prompts when the real LLM is in use.
        if (!isMockMode()) return;
        String prompt = getCapturedUserPrompt() + " | " + getCapturedSystemPrompt();
        org.junit.jupiter.api.Assertions.assertTrue(prompt.contains(substring),
                "Prompt should contain '" + substring + "' but did not. Prompt length: " + prompt.length());
    }

    // -----------------------------------------------------------------------
    // LLM mock helpers
    // -----------------------------------------------------------------------

    /**
     * Overrides the default mock so the LLM returns a specific title and description.
     *
     * @param title       title returned for short prompts
     * @param description description returned for description prompts
     */
    protected void mockLlmTitleAndDescription(String title, String description) {

        assertMockMode("mockLlmTitleAndDescription");
        when(llmService.getAnswerFromLLM(anyList(), anyString())).thenAnswer(invocation -> {
            String prompt = invocation.getArgument(1);
            if (prompt != null && prompt.toLowerCase().contains("description")) {
                return description;
            }
            return title;
        });
    }

    /**
     * Configures the mock to throw the supplied exception on every LLM call.
     *
     * @param exception runtime exception to throw
     */
    protected void mockLlmException(RuntimeException exception) {

        assertMockMode("mockLlmException");
        when(llmService.getAnswerFromLLM(anyList(), anyString())).thenThrow(exception);
    }

    /**
     * Configures the mock to return {@code null} for every LLM call.
     */
    protected void mockLlmNullResponse() {

        assertMockMode("mockLlmNullResponse");
        when(llmService.getAnswerFromLLM(anyList(), anyString())).thenReturn(null);
    }

    /**
     * Verifies the LLM was never called. Useful for steps with deterministic title generation
     * (CallAnotherConversation, EndOfConversation).
     */
    protected void verifyLlmNotCalled() {

        assertMockMode("verifyLlmNotCalled");
        verify(llmService, never()).getAnswerFromLLM(anyList(), anyString());
    }

    /**
     * Verifies the LLM was called at least once.
     */
    protected void verifyLlmCalled() {

        assertMockMode("verifyLlmCalled");
        verify(llmService, atLeastOnce()).getAnswerFromLLM(anyList(), anyString());
    }

    // -----------------------------------------------------------------------
    // Mode helpers
    // -----------------------------------------------------------------------

    /**
     * Returns whether the suite is running in mock mode.
     *
     * @return true if mocked, false if real
     */
    protected boolean isMockMode() {

        return CONFIG.isMockMode();
    }

    private void assertMockMode(String methodName) {

        if (!CONFIG.isMockMode()) {
            LOGGER.info("{} skipped — only available in mock mode", methodName);
        }
    }

    /**
     * Reflectively invokes a private method on {@link StudioGenerativeAIArea}. Used by
     * {@code EntryPointIntegrationTest} to exercise private validation helpers that aren't
     * reachable through the catalog method.
     *
     * @param methodName    method name
     * @param parameterTypes argument types
     * @param args           argument values
     * @return whatever the method returns
     */
    protected Object invokePrivate(String methodName, Class<?>[] parameterTypes, Object... args) {

        try {
            Method m = StudioGenerativeAIArea.class.getDeclaredMethod(methodName, parameterTypes);
            m.setAccessible(true);
            return m.invoke(area, args);
        } catch (Exception e) {
            throw new RuntimeException("Could not invoke " + methodName, e);
        }
    }
}
