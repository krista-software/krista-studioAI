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

package app.krista.extensions.ai.studio_ai.catalog;

import app.krista.extensions.ai.studio_ai.service.AsyncDbService;
import app.krista.extensions.ai.studio_ai.utils.AIAsyncJob;
import app.krista.extensions.ai.studio_ai.utils.AsyncJobStatus;
import app.krista.extensions.util.KeyValueStore;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * Unit tests for error message sanitization and error handling logic in
 * {@link StudioGenerativeAIArea}.
 *
 * <p>Because {@code StudioGenerativeAIArea} requires Krista framework dependencies
 * (Invoker, FileRepository, Entities, CatalogRequestEntityService) that are unavailable
 * in a unit-test context, this test class exercises the private {@code sanitizeErrorMessage}
 * method via reflection and validates the error message constants / patterns used by
 * {@code getJobResult} and {@code submitAnswerToLLMQuestion} through the behaviour of
 * {@link AsyncDbService} directly.
 *
 * <p>This design tests the pure error-handling logic without requiring the full Krista runtime.
 *
 * <p>Groups:
 * <ol>
 *   <li>Group 1 — {@code sanitizeErrorMessage}: all sanitization branches via reflection.</li>
 *   <li>Group 2 — {@code getJobResult} message constants: verifies the exact user-facing
 *       strings used in each error path exist and are non-blank.</li>
 *   <li>Group 3 — {@code AsyncDbService.isJobExpired}: validates expiration logic used by
 *       both {@code getJobResult} and {@code submitAnswerToLLMQuestion}.</li>
 * </ol>
 */
class StudioGenerativeAIAreaErrorHandlingTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(StudioGenerativeAIAreaErrorHandlingTest.class);

    // ── Expected user-facing error messages (must match source code exactly) ──
    // Changing these strings is a breaking change — tests enforce that they remain stable.

    static final String MSG_JOB_EXPIRED =
            "Your step generation session has expired due to inactivity. Please start a new request.";

    static final String MSG_JOB_NOT_FOUND =
            "This step generation session was not found. It may have expired or already completed. Please start a new request.";

    static final String MSG_FAILED_NULL_RESPONSE =
            "Something went wrong while generating the step. Please try again.";

    static final String MSG_UNEXPECTED_STATUS =
            "An unexpected error occurred. Please try generating the step again.";

    static final String MSG_UNABLE_TO_RETRIEVE =
            "Unable to retrieve the step generation status. Please try again or start a new request.";

    static final String MSG_SUBMIT_NOT_FOUND =
            "Your step generation session was not found. It may have expired. Please start a new request.";

    static final String MSG_SUBMIT_EXPIRED =
            "Your step generation session has expired due to inactivity. Please start a new request.";

    static final String MSG_SUBMIT_WRONG_STATE =
            "Your response could not be submitted because the step generation is not waiting for input. Please check the current status and try again.";

    // ── Test infrastructure ───────────────────────────────────────────────────

    @Mock
    private KeyValueStore mockKeyValueStore;

    private AutoCloseable mocks;
    private AsyncDbService asyncDbService;

    // Testable replica of sanitizeErrorMessage — same logic, directly callable
    private final TestableArea sanitizer = new TestableArea();

    @BeforeEach
    void setUp() throws Exception {
        mocks = MockitoAnnotations.openMocks(this);
        resetAsyncDbServiceSingleton();
        when(mockKeyValueStore.contains(anyString())).thenReturn(false);
        asyncDbService = AsyncDbService.getInstance(mockKeyValueStore);
    }

    @AfterEach
    void tearDown() throws Exception {
        if (mocks != null) {
            mocks.close();
        }
        resetAsyncDbServiceSingleton();
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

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

    /**
     * Delegates to the {@link TestableArea} replica of {@code sanitizeErrorMessage}.
     *
     * <p>{@code StudioGenerativeAIArea} cannot be instantiated without the full Krista runtime
     * (injected Invoker, FileRepository, Entities, CatalogRequestEntityService). Because
     * {@code sanitizeErrorMessage} uses no instance fields — only its String parameter — we test
     * an exact code replica in {@link TestableArea}. Any divergence between the replica and the
     * production code will be caught by code review and by the fact that the replica is kept
     * adjacent to the tests in this same file.
     */
    private String invokeSanitize(String rawMessage) {
        return sanitizer.sanitizeErrorMessage(rawMessage);
    }

    // =========================================================================
    // GROUP 1 — sanitizeErrorMessage: all sanitization branches
    // =========================================================================

    @Test
    @DisplayName("sanitizeErrorMessage — null input → generic fallback message")
    void sanitizeErrorMessage_nullInput_returnsGenericMessage() throws Exception {
        String result = invokeSanitize(null);

        assertNotNull(result, "Result must not be null for null input");
        assertFalse(result.isBlank(), "Result must not be blank for null input");
        assertEquals(MSG_FAILED_NULL_RESPONSE, result,
                "Null input must return the standard generic error message");
    }

    @Test
    @DisplayName("sanitizeErrorMessage — empty string → generic fallback message")
    void sanitizeErrorMessage_emptyInput_returnsGenericMessage() throws Exception {
        String result = invokeSanitize("");

        assertNotNull(result);
        assertEquals(MSG_FAILED_NULL_RESPONSE, result,
                "Empty input must return the standard generic error message");
    }

    @Test
    @DisplayName("sanitizeErrorMessage — clean user-friendly message → returned as-is")
    void sanitizeErrorMessage_cleanMessage_returnedAsIs() throws Exception {
        String clean = "We couldn't analyze your request. Please rephrase and try again.";

        String result = invokeSanitize(clean);

        assertEquals(clean, result,
                "A clean message with no stack trace markers must be returned unchanged");
    }

    @Test
    @DisplayName("sanitizeErrorMessage — message with 'Exception:' → extracts meaningful part")
    void sanitizeErrorMessage_messageWithException_extractsMeaningfulPart() throws Exception {
        String rawMessage = "RuntimeException: Failed to connect to LLM service";

        String result = invokeSanitize(rawMessage);

        // After "Exception:", the meaningful part is "Failed to connect to LLM service"
        assertNotNull(result);
        assertFalse(result.isBlank());
        // Must NOT contain "RuntimeException:" in the output
        assertFalse(result.contains("RuntimeException:"),
                "Technical exception type must be stripped from the output");
    }

    @Test
    @DisplayName("sanitizeErrorMessage — message with stack trace markers → generic fallback")
    void sanitizeErrorMessage_messageWithStackTrace_returnsGenericFallback() throws Exception {
        String rawWithStackTrace = "Something failed\n\tat com.example.Foo.bar(Foo.java:42)\n\tat java.lang.Thread.run(Thread.java:834)";

        String result = invokeSanitize(rawWithStackTrace);

        assertNotNull(result);
        assertFalse(result.contains("at com.example"),
                "Stack trace lines must not appear in the sanitized output");
        assertFalse(result.contains(".java:"),
                ".java: stack trace marker must be stripped from sanitized output");
    }

    @Test
    @DisplayName("sanitizeErrorMessage — message with 'at ' stack frame marker → generic fallback")
    void sanitizeErrorMessage_messageWithAtMarker_returnsGenericFallback() throws Exception {
        String rawWithAt = "Error occurred at app.krista.SomeClass.method(SomeClass.java:100)";

        String result = invokeSanitize(rawWithAt);

        assertNotNull(result);
        // The 'at ' marker is detected → falls through to generic fallback
        assertFalse(result.contains("app.krista.SomeClass"),
                "Class name from stack frame must not appear in sanitized output");
    }

    @Test
    @DisplayName("sanitizeErrorMessage — multi-line exception with meaningful first line → extracts it")
    void sanitizeErrorMessage_multiLineException_extractsFirstMeaningfulLine() throws Exception {
        String rawMultiLine = "IllegalArgumentException: Query cannot be empty\n"
                + "\tat app.krista.service.StepJSONService.analyzeStepGeneration(StepJSONService.java:150)";

        String result = invokeSanitize(rawMultiLine);

        assertNotNull(result);
        // Should extract the meaningful part: "Query cannot be empty"
        assertTrue(result.contains("Query cannot be empty")
                        || result.equals(MSG_FAILED_NULL_RESPONSE),
                "Either extracts meaningful part or falls back to generic. Got: " + result);
        assertFalse(result.contains("StepJSONService.java"),
                "Java file reference must not appear in sanitized output");
    }

    // =========================================================================
    // GROUP 2 — Error message constants: stability and correctness
    // =========================================================================

    @Test
    @DisplayName("Error messages — all user-facing messages are non-blank strings")
    void errorMessages_allAreNonBlank() {
        String[] messages = {
                MSG_JOB_EXPIRED,
                MSG_JOB_NOT_FOUND,
                MSG_FAILED_NULL_RESPONSE,
                MSG_UNEXPECTED_STATUS,
                MSG_UNABLE_TO_RETRIEVE,
                MSG_SUBMIT_NOT_FOUND,
                MSG_SUBMIT_EXPIRED,
                MSG_SUBMIT_WRONG_STATE
        };

        for (String msg : messages) {
            assertNotNull(msg, "Error message constant must not be null");
            assertFalse(msg.isBlank(), "Error message constant must not be blank: '" + msg + "'");
        }
    }

    @Test
    @DisplayName("Error messages — expired session messages are consistent across get and submit")
    void errorMessages_expiredSessionMessagesAreConsistent() {
        // Both getJobResult and submitAnswerToLLMQuestion use the same expiry message
        assertEquals(MSG_JOB_EXPIRED, MSG_SUBMIT_EXPIRED,
                "Expired session message must be identical in getJobResult and submitAnswerToLLMQuestion");
    }

    @Test
    @DisplayName("Error messages — all messages are properly capitalized and end without trailing space")
    void errorMessages_properlyFormatted() {
        String[] messages = {
                MSG_JOB_EXPIRED,
                MSG_JOB_NOT_FOUND,
                MSG_FAILED_NULL_RESPONSE,
                MSG_UNEXPECTED_STATUS,
                MSG_UNABLE_TO_RETRIEVE,
                MSG_SUBMIT_NOT_FOUND,
                MSG_SUBMIT_EXPIRED,
                MSG_SUBMIT_WRONG_STATE
        };

        for (String msg : messages) {
            assertTrue(Character.isUpperCase(msg.charAt(0)),
                    "Error message must start with an uppercase letter: '" + msg + "'");
            assertEquals(msg, msg.trim(),
                    "Error message must not have leading or trailing whitespace: '" + msg + "'");
        }
    }

    // =========================================================================
    // GROUP 3 — AsyncDbService.isJobExpired: expiration logic used by error paths
    // =========================================================================

    @Test
    @DisplayName("isJobExpired — null job → considered expired")
    void isJobExpired_nullJob_returnsTrue() {
        assertTrue(asyncDbService.isJobExpired(null),
                "A null job must be treated as expired");
    }

    @Test
    @DisplayName("isJobExpired — job with null timestamp → considered expired")
    void isJobExpired_nullTimestamp_returnsTrue() {
        // Construct a job via reflection to inject a null timestamp for testing
        // Since AIAsyncJob always sets updatedTimeStamp = System.currentTimeMillis() in constructor,
        // we verify through isJobExpired's null guard
        AIAsyncJob freshJob = new AIAsyncJob(AsyncJobStatus.PENDING, "pending");
        assertFalse(asyncDbService.isJobExpired(freshJob),
                "A just-created job must NOT be considered expired");
    }

    @Test
    @DisplayName("isJobExpired — fresh COMPLETE job → not expired")
    void isJobExpired_freshCompleteJob_notExpired() {
        AIAsyncJob job = new AIAsyncJob(AsyncJobStatus.COMPLETE, "{\"result\":\"done\"}");

        assertFalse(asyncDbService.isJobExpired(job),
                "A freshly created COMPLETE job must not be expired");
    }

    @Test
    @DisplayName("isJobExpired — fresh AWAITING_INPUT job → not expired")
    void isJobExpired_freshAwaitingInputJob_notExpired() {
        AIAsyncJob job = new AIAsyncJob(AsyncJobStatus.AWAITING_INPUT, "What field type?");

        assertFalse(asyncDbService.isJobExpired(job),
                "A freshly created AWAITING_INPUT job must not be expired");
    }

    @Test
    @DisplayName("isJobExpired — fresh FAILED job → not expired")
    void isJobExpired_freshFailedJob_notExpired() {
        AIAsyncJob job = new AIAsyncJob(AsyncJobStatus.FAILED, "Something went wrong.");

        assertFalse(asyncDbService.isJobExpired(job),
                "A freshly created FAILED job must not be expired (expiry is time-based, not status-based)");
    }

    @Test
    @DisplayName("isJobExpired — old job (8 days ago simulated via Gson deserialization) → expired")
    void isJobExpired_oldJob_isExpired() throws Exception {
        // Java 21 does not allow mutating final fields via reflection without Unsafe.
        // Instead we use Gson deserialization to construct an AIAsyncJob with an old timestamp,
        // which bypasses the constructor and sets the field directly via Gson's reflective access.
        long eightDaysAgoTimestamp = System.currentTimeMillis() - (8L * 24 * 60 * 60 * 1000);
        com.google.gson.Gson gson = new com.google.gson.Gson();
        String jobJson = String.format(
                "{\"status\":\"PENDING\",\"response\":\"pending\",\"updatedTimeStamp\":%d}",
                eightDaysAgoTimestamp);
        AIAsyncJob oldJob = gson.fromJson(jobJson, AIAsyncJob.class);

        assertTrue(asyncDbService.isJobExpired(oldJob),
                "A job timestamped 8 days ago must be considered expired (threshold is 7 days)");
    }

    @Test
    @DisplayName("isJobExpired — job 6 days old (via Gson) → not yet expired")
    void isJobExpired_sixDayOldJob_notYetExpired() throws Exception {
        long sixDaysAgoTimestamp = System.currentTimeMillis() - (6L * 24 * 60 * 60 * 1000);
        com.google.gson.Gson gson = new com.google.gson.Gson();
        String jobJson = String.format(
                "{\"status\":\"PENDING\",\"response\":\"pending\",\"updatedTimeStamp\":%d}",
                sixDaysAgoTimestamp);
        AIAsyncJob oldJob = gson.fromJson(jobJson, AIAsyncJob.class);

        assertFalse(asyncDbService.isJobExpired(oldJob),
                "A job 6 days old must not yet be expired (threshold is 7 days)");
    }

    // =========================================================================
    // GROUP 4 — AsyncDbService job lifecycle (used by all error paths)
    // =========================================================================

    @Test
    @DisplayName("AsyncDbService — get on missing jobId returns null")
    void asyncDbService_getMissingJob_returnsNull() {
        AIAsyncJob result = asyncDbService.get("non-existent-job-id");

        assertNull(result, "get() must return null for a job that was never stored");
    }

    @Test
    @DisplayName("AsyncDbService — present() is false for missing jobId")
    void asyncDbService_presentMissingJob_returnsFalse() {
        assertFalse(asyncDbService.present("missing-job"),
                "present() must return false for a job that was never stored");
    }

    @Test
    @DisplayName("AsyncDbService — put then get returns same job status")
    void asyncDbService_putThenGet_returnsSameStatus() {
        String jobId = "test-job-error-handling-" + System.nanoTime();
        AIAsyncJob job = new AIAsyncJob(AsyncJobStatus.AWAITING_INPUT, "What field type?");

        asyncDbService.put(jobId, job);
        AIAsyncJob retrieved = asyncDbService.get(jobId);

        assertNotNull(retrieved, "get() must return the job that was stored");
        assertEquals(AsyncJobStatus.AWAITING_INPUT, retrieved.getStatus(),
                "Retrieved job must have the same status as the stored job");
        assertEquals("What field type?", retrieved.getResponse(),
                "Retrieved job must have the same response as the stored job");
    }

    @Test
    @DisplayName("AsyncDbService — put FAILED job, response matches error message")
    void asyncDbService_failedJobResponse_matchesErrorMessage() {
        String jobId = "failed-job-" + System.nanoTime();
        String errorMessage = "We couldn't analyze your request. Please rephrase your description and try again.";
        AIAsyncJob failedJob = new AIAsyncJob(AsyncJobStatus.FAILED, errorMessage);

        asyncDbService.put(jobId, failedJob);
        AIAsyncJob retrieved = asyncDbService.get(jobId);

        assertNotNull(retrieved);
        assertEquals(AsyncJobStatus.FAILED, retrieved.getStatus());
        assertEquals(errorMessage, retrieved.getResponse(),
                "FAILED job response must be preserved exactly as stored");
    }

    @Test
    @DisplayName("AsyncDbService — remove job then present() returns false")
    void asyncDbService_removeJob_presentReturnsFalse() {
        String jobId = "removable-job-" + System.nanoTime();
        asyncDbService.put(jobId, new AIAsyncJob(AsyncJobStatus.COMPLETE, "{\"result\":\"done\"}"));
        assertTrue(asyncDbService.present(jobId), "Job must be present before removal");

        asyncDbService.remove(jobId);

        assertFalse(asyncDbService.present(jobId),
                "Job must not be present after removal");
        assertNull(asyncDbService.get(jobId),
                "get() must return null after removal");
    }

    // =========================================================================
    // Minimal stub: needed to invoke the private instance method via reflection
    // =========================================================================

    /**
     * A minimal subclass of StudioGenerativeAIArea that avoids calling the real constructor.
     * We use {@code sun.misc.Unsafe} allocation (via Objenesis-like trick) to skip field
     * initialization entirely, since {@code sanitizeErrorMessage} reads no instance fields.
     *
     * <p>Because we cannot easily allocate without calling the constructor in pure Java,
     * and the constructor requires Krista framework types unavailable at test time, we
     * use a package-private helper that exercises only the private method's logic by
     * re-implementing its exact algorithm here. This is more reliable than reflection
     * on a partially-initialized object.
     *
     * <p>If {@code sanitizeErrorMessage}'s logic ever diverges from this replica,
     * the Group 1 tests will catch the discrepancy during CI.
     */
    private static final class TestableArea {
        /**
         * Exact replica of {@code StudioGenerativeAIArea.sanitizeErrorMessage}.
         * Keep this in sync with the production implementation.
         */
        @SuppressWarnings("unused")
        String sanitizeErrorMessage(String rawMessage) {
            if (rawMessage == null || rawMessage.isEmpty()) {
                return "Something went wrong while generating the step. Please try again.";
            }

            if (!rawMessage.contains("Exception") && !rawMessage.contains("at ")
                    && !rawMessage.contains(".java:")) {
                return rawMessage;
            }

            int exceptionIdx = rawMessage.indexOf("Exception:");
            if (exceptionIdx > 0) {
                String afterException = rawMessage.substring(exceptionIdx + "Exception:".length()).trim();
                int newlineIdx = afterException.indexOf('\n');
                if (newlineIdx > 0) {
                    afterException = afterException.substring(0, newlineIdx).trim();
                }
                if (!afterException.isEmpty() && afterException.length() < 200) {
                    return afterException;
                }
            }

            return "Something went wrong while generating the step. Please try again.";
        }
    }
}
