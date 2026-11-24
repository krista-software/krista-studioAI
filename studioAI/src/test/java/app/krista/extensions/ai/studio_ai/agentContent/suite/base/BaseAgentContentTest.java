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

package app.krista.extensions.ai.studio_ai.agentContent.suite.base;

import app.krista.extension.executor.ExtensionResponse;
import app.krista.extension.executor.Invoker;
import app.krista.extensions.ai.studio_ai.agentContent.suite.config.AgentContentTestConfig;
import app.krista.extensions.ai.studio_ai.catalog.StudioGenerativeAIArea;
import app.krista.extensions.ai.studio_ai.service.LLMService;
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
import java.lang.reflect.Modifier;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.fail;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * Abstract base class for every test in the Generate Content for Agent suite.
 *
 * <p>Sets up a {@link StudioGenerativeAIArea} backed by mocked collaborators in mock mode and
 * a real {@link LLMService} in real mode. Centralizes singleton reset, mock LLM responses,
 * and the catalog-method invocation.</p>
 */
public abstract class BaseAgentContentTest {

    protected static final Logger LOGGER = LoggerFactory.getLogger(BaseAgentContentTest.class);

    /** Default mock title returned by the mocked LLM unless overridden. */
    protected static final String DEFAULT_MOCK_TITLE = "Default Topic Title";

    /** Default mock description returned by the mocked LLM unless overridden. */
    protected static final String DEFAULT_MOCK_DESCRIPTION = "Default topic description for testing.";

    /** Default mock icon URL (mediaId) returned by the mocked LLM unless overridden. */
    protected static final String DEFAULT_MOCK_ICON_URL = "media_test_icon_default";

    private static final AgentContentTestConfig CONFIG = AgentContentTestConfig.getInstance();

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

    /** The catalog area under test. */
    protected StudioGenerativeAIArea area;

    private AutoCloseable mocks;
    private long testStartTime;

    @BeforeEach
    void baseSetUp(TestInfo testInfo) {

        testStartTime = System.currentTimeMillis();
        LOGGER.info("Starting test: {}", testInfo.getDisplayName());

        mocks = MockitoAnnotations.openMocks(this);
        resetSingleton(LLMService.class);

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

        // Default: provider is OpenAI so image generation is supported. Override per-test as needed.
        Map<String, Object> attrs = providerAttributes(provider, "mock-key");
        // Add OpenAI fallback so image generation works even when primary is Claude.
        attrs.put("Fallback LLM", "OpenAI");
        attrs.put("Fallback LLM API Key", "mock-fallback-key");
        when(selfInvoker.getAttributes()).thenReturn(attrs);
        when(selfInvoker.getInvokerId()).thenReturn("mock-invoker-id");
        when(selfInvoker.getInvokerName()).thenReturn("mock-invoker");
        when(workspace.getWorkspaceId()).thenReturn("mock-ws-id");
        when(workspace.getWorkspaceName()).thenReturn("mock-workspace");

        when(llmService.getPrimaryLLMType()).thenReturn(provider);
        when(llmService.getAnswerFromLLM(anyList(), anyString())).thenAnswer(invocation -> {
            String prompt = invocation.getArgument(1);
            // Description prompts are characterized by the BASE prompt verbatim.
            if (prompt != null && prompt.toLowerCase().contains("description")) {
                return DEFAULT_MOCK_DESCRIPTION;
            }
            return DEFAULT_MOCK_TITLE;
        });
        when(llmService.generateImageFromLLM(anyString())).thenReturn(DEFAULT_MOCK_ICON_URL);

        injectLLMServiceSingleton(llmService);

        area = newCatalogArea();
    }

    private void setupRealMode(String provider, String apiKey) {

        if (apiKey == null || apiKey.isBlank()) {
            fail("Real mode requires a non-blank API key for provider " + provider);
        }
        Map<String, Object> attrs = providerAttributes(provider, apiKey);
        // Real mode also needs OpenAI for icon generation. If the primary is OpenAI we're done;
        // otherwise pick up the OpenAI key for fallback.
        if (!"OpenAI".equalsIgnoreCase(provider)) {
            String openAiKey = CONFIG.getApiKeyForProvider("OpenAI");
            if (openAiKey != null && !openAiKey.isBlank()) {
                attrs.put("Fallback LLM", "OpenAI");
                attrs.put("Fallback LLM API Key", openAiKey);
            }
        }
        when(selfInvoker.getAttributes()).thenReturn(attrs);
        when(selfInvoker.getInvokerId()).thenReturn("real-invoker-id");
        when(selfInvoker.getInvokerName()).thenReturn("real-invoker");
        when(workspace.getWorkspaceId()).thenReturn("real-ws-id");
        when(workspace.getWorkspaceName()).thenReturn("real-workspace");

        stubFileRepositoryForRealMode();
        LLMService realService = LLMService.getInstance(selfInvoker, fileRepository);
        llmService = realService;
        area = newCatalogArea();
    }

    /**
     * In real mode, the production {@code ImageGenerator.generateIcon} flow downloads a DALL-E
     * image and tries to persist it via {@link FileRepository#createNewFileByName(String)}.
     * Without stubs, the mock returns {@code null} and an NPE is wrapped as a generic
     * "Image generation failed" error — masking real failures. This stubs the minimal happy
     * path so icon-test assertions exercise the actual DALL-E call without failing on storage.
     */
    private void stubFileRepositoryForRealMode() {

        try {
            app.krista.ksdk.files.FileHandle handle = mock(app.krista.ksdk.files.FileHandle.class);
            app.krista.model.base.File modelFile = mock(app.krista.model.base.File.class);
            when(handle.getFile()).thenReturn(modelFile);
            when(modelFile.getMediaId()).thenReturn("media_real_icon_" + java.util.UUID.randomUUID());
            when(fileRepository.createNewFileByName(anyString())).thenReturn(handle);
        } catch (Exception e) {
            LOGGER.warn("Could not stub FileRepository for real-mode icon storage: {}", e.getMessage());
        }
    }

    private Map<String, Object> providerAttributes(String provider, String apiKey) {

        Map<String, Object> attrs = new HashMap<>();
        attrs.put("Primary LLM", provider);
        attrs.put("Primary LLM API Key", apiKey);
        return attrs;
    }

    /**
     * Reinitializes everything against a different provider. Used by parity tests.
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

        if (CONFIG.isMockMode()) {
            setupMockMode(provider);
        } else {
            setupRealMode(provider, CONFIG.getApiKeyForProvider(provider));
        }
    }

    /**
     * Reconfigures the invoker so that NEITHER primary nor fallback is OpenAI.
     * Used by tests that exercise the {@code validateImageGenerationSupport} failure path.
     */
    protected void reinitializeWithoutImageGenerationSupport() {

        try {
            if (mocks != null) mocks.close();
        } catch (Exception ignored) {
        }
        mocks = MockitoAnnotations.openMocks(this);
        resetSingleton(LLMService.class);

        Map<String, Object> attrs = providerAttributes("Claude", "mock-claude-key");
        // Explicitly NO fallback configured.
        when(selfInvoker.getAttributes()).thenReturn(attrs);
        when(selfInvoker.getInvokerId()).thenReturn("mock-invoker-id");
        when(selfInvoker.getInvokerName()).thenReturn("mock-invoker");
        when(workspace.getWorkspaceId()).thenReturn("mock-ws-id");
        when(workspace.getWorkspaceName()).thenReturn("mock-workspace");

        when(llmService.getPrimaryLLMType()).thenReturn("Claude");
        when(llmService.getAnswerFromLLM(anyList(), anyString())).thenAnswer(invocation -> {
            String prompt = invocation.getArgument(1);
            if (prompt != null && prompt.toLowerCase().contains("description")) {
                return DEFAULT_MOCK_DESCRIPTION;
            }
            return DEFAULT_MOCK_TITLE;
        });

        injectLLMServiceSingleton(llmService);
        area = newCatalogArea();
    }

    private StudioGenerativeAIArea newCatalogArea() {

        try {
            return new StudioGenerativeAIArea(selfInvoker, keyValueStore, fileRepository, entities,
                    catalogRequestEntityService, workspace, conversationProvider);
        } catch (Exception e) {
            throw new RuntimeException("Failed to construct StudioGenerativeAIArea", e);
        }
    }

    // -----------------------------------------------------------------------
    // Singleton plumbing
    // -----------------------------------------------------------------------

    /**
     * Clears every non-final static field on the supplied class.
     *
     * @param clazz class whose static state should be reset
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
     * Calls {@code StudioGenerativeAIArea.generateContentForTopic} as the platform would.
     *
     * @param contentGenerationType JSON with title/description/icon flags
     * @param conversations         JSON wrapper with conversations list
     * @param options               JSON with topicName/topicDescription
     * @return the catalog response
     */
    protected ExtensionResponse generateContentForTopic(String contentGenerationType,
                                                         String conversations,
                                                         String options) {

        return area.generateContentForTopic(contentGenerationType, conversations, options);
    }

    // -----------------------------------------------------------------------
    // Prompt-content assertions (mock-mode only)
    // -----------------------------------------------------------------------

    /**
     * Asserts the prompt sent to the mocked LLM contains the given substring. No-ops in real
     * mode because Mockito ArgumentCaptor cannot intercept calls to a real {@link LLMService}.
     *
     * <p>Use this to catch prompt-builder regressions: if someone refactors the generator and
     * forgets to include important step data (field labels, role names, conversation context)
     * in the LLM prompt, this assertion fails immediately even though the response shape is
     * still valid.</p>
     *
     * @param substring text expected to appear somewhere in the captured prompt or context
     */
    protected void assertPromptContains(String substring) {

        if (!isMockMode()) return;
        try {
            @SuppressWarnings("unchecked")
            ArgumentCaptor<List<String>> contextCaptor = ArgumentCaptor.forClass(List.class);
            ArgumentCaptor<String> questionCaptor = ArgumentCaptor.forClass(String.class);
            verify(llmService, atLeastOnce()).getAnswerFromLLM(contextCaptor.capture(), questionCaptor.capture());

            StringBuilder allPrompts = new StringBuilder();
            for (String q : questionCaptor.getAllValues()) {
                if (q != null) allPrompts.append(q).append(" | ");
            }
            for (List<String> ctxList : contextCaptor.getAllValues()) {
                if (ctxList != null) {
                    for (String c : ctxList) {
                        if (c != null) allPrompts.append(c).append(" | ");
                    }
                }
            }
            String combined = allPrompts.toString();
            org.junit.jupiter.api.Assertions.assertTrue(combined.contains(substring),
                    "Prompt should contain '" + substring + "' but did not. Prompt length: " + combined.length());
        } catch (org.mockito.exceptions.base.MockitoException e) {
            org.junit.jupiter.api.Assertions.fail("Could not capture prompts. Was the LLM API called? " + e.getMessage());
        }
    }

    // -----------------------------------------------------------------------
    // Mock helpers
    // -----------------------------------------------------------------------

    /**
     * Overrides the mocked LLM to return specific title and description strings.
     *
     * @param title       value returned for non-description prompts
     * @param description value returned for description prompts
     */
    protected void mockLlmTitleAndDescription(String title, String description) {

        if (!isMockMode()) return;
        when(llmService.getAnswerFromLLM(anyList(), anyString())).thenAnswer(invocation -> {
            String prompt = invocation.getArgument(1);
            if (prompt != null && prompt.toLowerCase().contains("description")) {
                return description;
            }
            return title;
        });
    }

    /**
     * Overrides the mocked image LLM to return a specific media ID.
     *
     * @param mediaId media ID string to return
     */
    protected void mockLlmIcon(String mediaId) {

        if (!isMockMode()) return;
        when(llmService.generateImageFromLLM(anyString())).thenReturn(mediaId);
    }

    /**
     * Configures the mock to throw an exception on every text LLM call.
     *
     * @param exception the runtime exception to throw
     */
    protected void mockLlmException(RuntimeException exception) {

        if (!isMockMode()) return;
        when(llmService.getAnswerFromLLM(anyList(), anyString())).thenThrow(exception);
    }

    /**
     * Configures the mock to throw an exception on every image LLM call.
     *
     * @param exception the runtime exception to throw
     */
    protected void mockLlmImageException(RuntimeException exception) {

        if (!isMockMode()) return;
        when(llmService.generateImageFromLLM(anyString())).thenThrow(exception);
    }

    /**
     * Configures the mock to return null on every text LLM call.
     */
    protected void mockLlmNullResponse() {

        if (!isMockMode()) return;
        when(llmService.getAnswerFromLLM(anyList(), anyString())).thenReturn(null);
    }

    /**
     * Returns whether the suite is running in mock mode.
     *
     * @return true if mocked, false if real
     */
    protected boolean isMockMode() {

        return CONFIG.isMockMode();
    }

    /**
     * Verifies the text LLM was called the expected number of times.
     *
     * @param times expected call count
     */
    protected void verifyTextLlmCalledTimes(int times) {

        if (!isMockMode()) return;
        verify(llmService, times(times)).getAnswerFromLLM(anyList(), anyString());
    }

    /**
     * Verifies the image LLM was called the expected number of times.
     *
     * @param times expected call count
     */
    protected void verifyImageLlmCalledTimes(int times) {

        if (!isMockMode()) return;
        verify(llmService, times(times)).generateImageFromLLM(anyString());
    }
}
