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

package app.krista.extensions.ai.studio_ai.solveAProblem.suite.base;

import app.krista.extension.executor.ExtensionResponse;
import app.krista.extension.executor.Invoker;
import app.krista.extensions.ai.studio_ai.service.LLMService;
import app.krista.extensions.ai.studio_ai.solve_a_problem.SolveAProblemService;
import app.krista.extensions.ai.studio_ai.solveAProblem.suite.config.SolveAProblemTestConfig;
import app.krista.ksdk.files.FileHandle;
import app.krista.ksdk.files.FileRepository;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestInfo;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayInputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Abstract base class for all Solve a Problem test suite classes.
 * Provides shared setup, mock wiring, singleton reset, and assertion helpers.
 *
 * <p>In mock mode: LLMService is mocked, tests are deterministic.
 * In real mode: LLMService makes actual API calls, assertions are structural.</p>
 */
public abstract class BaseSolveAProblemTest {

    protected static final Logger LOGGER = LoggerFactory.getLogger(BaseSolveAProblemTest.class);
    protected static final Gson GSON = new Gson();

    private static final SolveAProblemTestConfig CONFIG = SolveAProblemTestConfig.getInstance();

    @Mock
    protected LLMService llmService;

    @Mock
    protected FileRepository fileRepository;

    protected SolveAProblemService service;

    private AutoCloseable mocks;
    private long testStartTime;

    // ArgumentCaptors for prompt verification (mock mode only)
    private ArgumentCaptor<List<String>> contextCaptor;
    private ArgumentCaptor<String> questionCaptor;

    // Cached captured prompts (populated on first access)
    private String capturedUserPrompt;
    private String capturedSystemPrompt;
    private boolean promptsCaptured = false;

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
            setupMockMode();
        } else {
            setupRealMode();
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

    private void setupMockMode() {

        setupMockMode(CONFIG.getLlmProvider());
    }

    private void setupMockMode(String provider) {

        when(llmService.getPrimaryLLMType()).thenReturn(provider);
        service = new SolveAProblemService(fileRepository, llmService);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<String>> cc = ArgumentCaptor.forClass(List.class);
        contextCaptor = cc;
        questionCaptor = ArgumentCaptor.forClass(String.class);
    }

    private void setupRealMode() {

        setupRealMode(CONFIG.getLlmProvider(), CONFIG.getApiKey());
    }

    private void setupRealMode(String provider, String apiKey) {

        Invoker mockInvoker = mock(Invoker.class);
        Map<String, Object> attributes = new HashMap<>();
        attributes.put("Primary LLM", provider);
        attributes.put("Primary LLM API Key", apiKey);
        when(mockInvoker.getAttributes()).thenReturn(attributes);

        LLMService realLlm = LLMService.getInstance(mockInvoker, fileRepository);
        service = new SolveAProblemService(fileRepository, realLlm);

        // Replace the mock field with the real instance for verify() calls
        llmService = realLlm;
    }

    /**
     * Reinitializes the service with a specific LLM provider.
     * Use when a test needs to run against a specific provider regardless of test.properties setting.
     * Useful for {@code @ParameterizedTest} that iterates across providers.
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

    // -----------------------------------------------------------------------
    // Singleton reset (clears ALL non-final static fields)
    // -----------------------------------------------------------------------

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

    // -----------------------------------------------------------------------
    // LLM mock helpers (mock mode only)
    // -----------------------------------------------------------------------

    /**
     * Mocks the text LLM API to return the given JSON response.
     */
    protected void mockLlmTextResponse(String json) {

        when(llmService.getAnswerFromLLMForSolveAProblem(
                anyList(), anyString(), any(), any(), any(), any()))
                .thenReturn(json);
    }

    /**
     * Mocks the image LLM API to return the given JSON response.
     */
    protected void mockLlmImageResponse(String json) {

        when(llmService.getAnswerFromImages(
                anyList(), anyList(), anyString(), any(), any(), any(), anyInt()))
                .thenReturn(json);
    }

    /**
     * Mocks both text and image LLM APIs to return the same response.
     * Use when you don't care which path is taken.
     */
    protected void mockLlmBothResponses(String json) {

        mockLlmTextResponse(json);
        mockLlmImageResponse(json);
    }

    /**
     * Mocks text LLM API to dispatch based on query content.
     * Use for concurrent-test scenarios where multiple parallel calls need different responses.
     *
     * @param responseByQueryContains map of "substring to match in question" → "response JSON to return"
     * @param fallback response to return if no substring matches
     */
    protected void mockLlmTextResponseBasedOnQuery(java.util.Map<String, String> responseByQueryContains,
                                                    String fallback) {

        when(llmService.getAnswerFromLLMForSolveAProblem(
                anyList(), anyString(), any(), any(), any(), any()))
                .thenAnswer(invocation -> {
                    String question = invocation.getArgument(1);
                    for (java.util.Map.Entry<String, String> entry : responseByQueryContains.entrySet()) {
                        if (question != null && question.contains(entry.getKey())) {
                            return entry.getValue();
                        }
                    }
                    return fallback;
                });
    }

    /**
     * Mocks text LLM API to return different responses on consecutive calls.
     * Used for fallback tests: first call returns bad response, second returns good.
     */
    protected void mockLlmTextResponses(String first, String second) {

        when(llmService.getAnswerFromLLMForSolveAProblem(
                anyList(), anyString(), any(), any(), any(), any()))
                .thenReturn(first)
                .thenReturn(second);
    }

    /**
     * Mocks text LLM API to throw an exception.
     */
    protected void mockLlmException(RuntimeException exception) {

        when(llmService.getAnswerFromLLMForSolveAProblem(
                anyList(), anyString(), any(), any(), any(), any()))
                .thenThrow(exception);
    }

    // -----------------------------------------------------------------------
    // File mock helpers
    // -----------------------------------------------------------------------

    /**
     * Mocks FileRepository to return the given bytes for any file request.
     */
    protected void mockFileWithImage(byte[] imageBytes) {

        try {
            FileHandle mockHandle = mock(FileHandle.class);
            when(mockHandle.getContent()).thenReturn(new ByteArrayInputStream(imageBytes));
            when(fileRepository.getFile(any())).thenReturn(mockHandle);
        } catch (Exception e) {
            throw new RuntimeException("Failed to mock FileRepository", e);
        }
    }

    /**
     * Mocks FileRepository to return fresh image bytes on each call.
     * Required because InputStream can only be read once.
     */
    protected void mockFileWithMultipleImages(byte[] imageBytes, int callCount) {

        try {
            FileHandle mockHandle = mock(FileHandle.class);
            // Return a fresh InputStream for each getContent() call
            when(mockHandle.getContent()).thenAnswer(invocation ->
                    new ByteArrayInputStream(imageBytes));
            when(fileRepository.getFile(any())).thenReturn(mockHandle);
        } catch (Exception e) {
            throw new RuntimeException("Failed to mock FileRepository for multiple images", e);
        }
    }

    // -----------------------------------------------------------------------
    // Solve shortcut
    // -----------------------------------------------------------------------

    /**
     * Calls service.solve() — the same entry point as the catalog request.
     */
    protected ExtensionResponse solve(String query, String inputVariables, String expectedOutputs) {

        return service.solve(query, inputVariables, expectedOutputs);
    }

    // -----------------------------------------------------------------------
    // Assertion helpers
    // -----------------------------------------------------------------------

    /**
     * Asserts the response is SUCCESS and has a "Generated response" value.
     */
    protected void assertSuccess(ExtensionResponse response) {

        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult(),
                "Expected SUCCESS but got FAILURE. Error: " +
                        (response.getError() != null ? response.getError().getErrorMessage() : "none"));
    }

    /**
     * Asserts the response is FAILURE with the given exception type.
     */
    protected void assertFailure(ExtensionResponse response,
                                  ExtensionResponse.Error.ExceptionType expectedType) {

        assertEquals(ExtensionResponse.Result.FAILURE, response.getResult(),
                "Expected FAILURE but got SUCCESS. Response: " +
                        response.getResponseValue());
        assertNotNull(response.getError(), "Error should not be null for FAILURE response");
        assertEquals(expectedType, response.getError().getExceptionType(),
                "Wrong error type. Message: " + response.getError().getErrorMessage());
    }

    /**
     * Parses the "Generated response" JSON from a SUCCESS response.
     */
    protected JsonObject getResponseJson(ExtensionResponse response) {

        assertSuccess(response);
        Map<String, Object> resultMap = response.getResponseValue();
        String generated = (String) resultMap.get("Generated response");
        assertNotNull(generated, "Generated response is null");
        return GSON.fromJson(generated, JsonObject.class);
    }

    /**
     * Extracts the outputVariables array from the parsed response.
     */
    protected JsonArray getOutputVariables(JsonObject json) {

        assertTrue(json.has("outputVariables"),
                "Response missing 'outputVariables'. Full: " + json);
        return json.getAsJsonArray("outputVariables");
    }

    /**
     * Finds a specific output variable by name.
     */
    protected JsonObject getOutputByName(JsonObject json, String name) {

        JsonArray outputs = getOutputVariables(json);
        for (JsonElement el : outputs) {
            JsonObject obj = el.getAsJsonObject();
            if (name.equals(obj.get("name").getAsString())) {
                return obj;
            }
        }
        fail("Output variable '" + name + "' not found. Available: " + outputs);
        return null; // unreachable
    }

    /**
     * Gets the value of a specific output variable.
     */
    protected JsonElement getOutputValue(JsonObject json, String outputName) {

        JsonObject output = getOutputByName(json, outputName);
        assertTrue(output.has("value"),
                "Output '" + outputName + "' has no 'value' field. Full: " + output);
        return output.get("value");
    }

    /**
     * Gets the confidenceScore from the response.
     */
    protected double getConfidence(JsonObject json) {

        assertTrue(json.has("confidenceScore"),
                "Response missing 'confidenceScore'. Full: " + json);
        return json.get("confidenceScore").getAsDouble();
    }

    /**
     * Gets the explanation from the response.
     */
    protected String getExplanation(JsonObject json) {

        assertTrue(json.has("explanation"),
                "Response missing 'explanation'. Full: " + json);
        return json.get("explanation").getAsString();
    }

    // -----------------------------------------------------------------------
    // Prompt capture helpers (mock mode only)
    // -----------------------------------------------------------------------

    /**
     * Captures prompts from the mock — only calls verify() once, then caches.
     */
    private void capturePromptsIfNeeded() {

        if (promptsCaptured) return;
        try {
            verify(llmService, atLeastOnce()).getAnswerFromLLMForSolveAProblem(
                    contextCaptor.capture(), questionCaptor.capture(),
                    anyDouble(), any(), anyDouble(), anyInt());
            capturedUserPrompt = questionCaptor.getValue();
            List<String> context = contextCaptor.getValue();
            capturedSystemPrompt = (context != null && !context.isEmpty()) ? context.get(0) : "";
            promptsCaptured = true;
        } catch (Exception e) {
            fail("Could not capture prompts. Was the text LLM API called? " + e.getMessage());
        }
    }

    /**
     * Captures and returns the user prompt (question) sent to the text LLM API.
     * Must be called AFTER solve() has been invoked.
     */
    protected String getCapturedUserPrompt() {

        assertMockMode("getCapturedUserPrompt");
        capturePromptsIfNeeded();
        return capturedUserPrompt;
    }

    /**
     * Captures and returns the system prompt (context) sent to the text LLM API.
     */
    protected String getCapturedSystemPrompt() {

        assertMockMode("getCapturedSystemPrompt");
        capturePromptsIfNeeded();
        return capturedSystemPrompt;
    }

    /**
     * Asserts the user prompt sent to LLM contains the given substring.
     */
    protected void assertPromptContains(String substring) {

        String prompt = getCapturedUserPrompt();
        assertTrue(prompt.contains(substring),
                "User prompt should contain '" + substring + "' but didn't. Prompt length: " + prompt.length());
    }

    /**
     * Asserts the user prompt sent to LLM does NOT contain the given substring.
     */
    protected void assertPromptNotContains(String substring) {

        String prompt = getCapturedUserPrompt();
        assertFalse(prompt.contains(substring),
                "User prompt should NOT contain '" + substring + "' but it did.");
    }

    // -----------------------------------------------------------------------
    // API method verification (mock mode only)
    // -----------------------------------------------------------------------

    /**
     * Verifies the text LLM API was called (not image API).
     */
    protected void verifyTextApiCalled() {

        assertMockMode("verifyTextApiCalled");
        verify(llmService, atLeastOnce()).getAnswerFromLLMForSolveAProblem(
                anyList(), anyString(), any(), any(), any(), any());
    }

    /**
     * Verifies the image LLM API was called.
     */
    protected void verifyImageApiCalled() {

        assertMockMode("verifyImageApiCalled");
        verify(llmService, atLeastOnce()).getAnswerFromImages(
                anyList(), anyList(), anyString(), any(), any(), any(), anyInt());
    }

    /**
     * Verifies the text LLM API was NOT called.
     */
    protected void verifyTextApiNotCalled() {

        assertMockMode("verifyTextApiNotCalled");
        verify(llmService, never()).getAnswerFromLLMForSolveAProblem(
                anyList(), anyString(), any(), any(), any(), any());
    }

    /**
     * Verifies the image LLM API was NOT called.
     */
    protected void verifyImageApiNotCalled() {

        assertMockMode("verifyImageApiNotCalled");
        verify(llmService, never()).getAnswerFromImages(
                anyList(), anyList(), anyString(), any(), any(), any(), anyInt());
    }

    /**
     * Verifies NO LLM API was called at all (for validation failures before LLM call).
     */
    protected void verifyNoLlmApiCalled() {

        verifyTextApiNotCalled();
        verifyImageApiNotCalled();
    }

    // -----------------------------------------------------------------------
    // Mode check
    // -----------------------------------------------------------------------

    protected boolean isMockMode() {

        return CONFIG.isMockMode();
    }

    private void assertMockMode(String methodName) {

        if (!CONFIG.isMockMode()) {
            LOGGER.warn("{} skipped — only available in mock mode", methodName);
        }
    }
}
