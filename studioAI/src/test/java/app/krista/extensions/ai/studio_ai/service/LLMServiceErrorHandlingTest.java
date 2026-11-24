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
import app.krista.extensions.ai.studio_ai.dto.ConversationMessage;
import app.krista.ksdk.files.FileRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockedConstruction;
import org.mockito.MockitoAnnotations;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.when;

@Disabled
@SuppressWarnings("try")
class LLMServiceErrorHandlingTest {

    private static final String GENERIC_USER_ERROR_MESSAGE =
            "Unable to process your request at this time. Please try again later.";

    @Mock
    private Invoker selfInvoker;

    @Mock
    private FileRepository fileRepository;

    private AutoCloseable mocks;

    @BeforeEach
    void setUp() {
        mocks = MockitoAnnotations.openMocks(this);
        resetSingleton();
    }

    @AfterEach
    void tearDown() throws Exception {
        if (mocks != null) {
            mocks.close();
        }
        resetSingleton();
    }

    /**
     * Reset LLMService singleton between tests to avoid shared state.
     * This mirrors the pattern used in SolveAProblemE2EIntegrationTest.
     */
    private static void resetSingleton() {
        try {
            Field[] fields = LLMService.class.getDeclaredFields();
            for (Field f : fields) {
                if (!Modifier.isStatic(f.getModifiers())) {
                    continue;
                }
                if (!f.getType().equals(LLMService.class)) {
                    continue;
                }
                f.setAccessible(true);
                f.set(null, null);
            }
        } catch (Throwable ignored) {
            // Best-effort reset; tests will still pass even if this fails.
        }
    }

    private Map<String, Object> buildAttributes(boolean includeFallback) {
        Map<String, Object> attributes = new HashMap<>();
        attributes.put(Constants.PRIMARY_LLM, Constants.OPENAI);
        attributes.put(Constants.PRIMARY_LLM_API_KEY, "primary-key");
        if (includeFallback) {
            attributes.put(Constants.FALLBACK_LLM, Constants.OPENAI);
            attributes.put(Constants.FALLBACK_LLM_API_KEY, "fallback-key");
        }
        return attributes;
    }

    @Test
    void getAnswerFromLLMDirect_primaryAndFallbackFail_returnsGenericMessageAndPreservesPrimaryAsCause() {
        when(selfInvoker.getAttributes()).thenReturn(buildAttributes(true));
        LLMService service = LLMService.getInstance(selfInvoker, fileRepository);

        RuntimeException providerFailure = new RuntimeException("Very detailed provider error message");

        try (MockedConstruction<OpenAiService> ignored = mockConstruction(OpenAiService.class,
                (mock, context) -> when(mock.getAnswerFromOpenAi(anyString(), anyString(),
                        any(), any(), any(), any())).thenThrow(providerFailure))) {

            RuntimeException ex = assertThrows(RuntimeException.class,
                    () -> service.getAnswerFromLLMDirect(List.of("ctx"), "question",
                            0.2, 0.9, 1.0, 100));

            assertEquals(GENERIC_USER_ERROR_MESSAGE, ex.getMessage());
            assertSame(providerFailure, ex.getCause());
        }
    }

    @Test
    void getAnswerFromLLMDirect_primaryFailsWithoutFallback_returnsGenericMessageAndPreservesCause() {
        when(selfInvoker.getAttributes()).thenReturn(buildAttributes(false));
        LLMService service = LLMService.getInstance(selfInvoker, fileRepository);

        RuntimeException providerFailure = new RuntimeException("Primary failure details");

        try (MockedConstruction<OpenAiService> ignored = mockConstruction(OpenAiService.class,
                (mock, context) -> when(mock.getAnswerFromOpenAi(anyString(), anyString(),
                        any(), any(), any(), any())).thenThrow(providerFailure))) {

            RuntimeException ex = assertThrows(RuntimeException.class,
                    () -> service.getAnswerFromLLMDirect(List.of("ctx"), "question",
                            null, null, null, null));

            assertEquals(GENERIC_USER_ERROR_MESSAGE, ex.getMessage());
            assertSame(providerFailure, ex.getCause());
        }
    }

    @Test
    void getAnswerFromLLMWithConversation_primaryAndFallbackFail_returnsGenericMessageAndPreservesPrimaryAsCause() {
        when(selfInvoker.getAttributes()).thenReturn(buildAttributes(true));
        LLMService service = LLMService.getInstance(selfInvoker, fileRepository);

        RuntimeException providerFailure = new RuntimeException("Conversation failure details");

        try (MockedConstruction<OpenAiService> ignored = mockConstruction(OpenAiService.class,
                (mock, context) -> when(mock.getAnswerFromOpenAiWithConversation(anyString(), anyList(),
                        any(), any(), any(), any())).thenThrow(providerFailure))) {

            List<ConversationMessage> messages = List.of(ConversationMessage.user("hi"));

            RuntimeException ex = assertThrows(RuntimeException.class,
                    () -> service.getAnswerFromLLMWithConversation("system", messages,
                            0.2, 0.9, 1.0, 100));

            assertEquals(GENERIC_USER_ERROR_MESSAGE, ex.getMessage());
            assertSame(providerFailure, ex.getCause());
        }
    }

    @Test
    void getAnswerFromImages_onlyFallbackConfiguredFailure_returnsGenericMessageAndPreservesFallbackAsCause() {
        Map<String, Object> attributes = new HashMap<>();
        attributes.put(Constants.FALLBACK_LLM, Constants.CLAUDE);
        attributes.put(Constants.FALLBACK_LLM_API_KEY, "fallback-key");
        when(selfInvoker.getAttributes()).thenReturn(attributes);

        LLMService service = LLMService.getInstance(selfInvoker, fileRepository);

        RuntimeException providerFailure = new RuntimeException("Image analysis failure details");

        try (MockedConstruction<ClaudeService> ignored = mockConstruction(ClaudeService.class,
                (mock, context) -> when(mock.getAnswerFromImages(anyList(), anyList(),
                        anyString(), any(), any(), any(), any())).thenThrow(providerFailure))) {

            RuntimeException ex = assertThrows(RuntimeException.class,
                    () -> service.getAnswerFromImages(
                            List.of(Map.of("File Name", "img.png",
                                    "Base 64 Encoded Image String", "abc")),
                            List.of("ctx"),
                            "question",
                            null, null, null,
                            1000));

            assertEquals(GENERIC_USER_ERROR_MESSAGE, ex.getMessage());
            assertSame(providerFailure, ex.getCause());
        }
    }
}
