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

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Fluent assertions for the {@link ExtensionResponse} returned by the catalog methods and for
 * the underlying job-result map produced by polling.
 *
 * <p>Two layers:</p>
 * <ul>
 *   <li>{@code assertSuccess}, {@code assertFailure} — operate on the wrapper itself.</li>
 *   <li>{@code assertStatus*}, {@code assertHas*}, {@code assertGeneratedResult*} — operate on
 *       the {@code Map<String, Object>} the suite extracts from the wrapper or builds via
 *       {@code BaseStepGenerationTest.drainJob}.</li>
 * </ul>
 */
public final class ResponseValidator {

    private static final String STATUS_KEY = "Status";
    private static final String QUESTION_KEY = "Question";
    private static final String GENERATED_KEY = "Generated result";
    private static final String JOB_ID_KEY = "Job Id";
    private static final String ERROR_KEY = "Error Message";

    private ResponseValidator() {

    }

    /**
     * Asserts the wrapper carries {@link ExtensionResponse.Result#SUCCESS}.
     *
     * @param response the catalog response
     */
    public static void assertSuccess(ExtensionResponse response) {

        assertNotNull(response, "ExtensionResponse must not be null");
        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult(),
                "Expected SUCCESS but the catalog method returned " + response.getResult());
    }

    /**
     * Asserts the wrapper carries {@link ExtensionResponse.Result#FAILURE}.
     *
     * @param response the catalog response
     */
    public static void assertFailure(ExtensionResponse response) {

        assertNotNull(response, "ExtensionResponse must not be null");
        assertEquals(ExtensionResponse.Result.FAILURE, response.getResult(),
                "Expected FAILURE but the catalog method returned " + response.getResult());
    }

    /**
     * Asserts the wrapper carries {@code SUCCESS} and returns the response value as a map.
     *
     * @param response the catalog response
     * @return the response value map
     */
    public static Map<String, Object> assertSuccessMap(ExtensionResponse response) {

        assertSuccess(response);
        Map<String, Object> value = response.getResponseValue();
        assertNotNull(value, "responseValue must not be null on a SUCCESS response");
        return value;
    }

    /**
     * Asserts the supplied result map is in the {@code COMPLETE} state.
     *
     * @param result the job result map
     */
    public static void assertStatusComplete(Map<String, Object> result) {

        assertNotNull(result, "result map must not be null");
        assertEquals("COMPLETE", result.get(STATUS_KEY),
                "Expected job status COMPLETE but got " + result.get(STATUS_KEY)
                        + " (error: " + result.get(ERROR_KEY) + ")");
    }

    /**
     * Asserts the supplied result map is in the {@code AWAITING_INPUT} state.
     *
     * @param result the job result map
     */
    public static void assertStatusAwaitingInput(Map<String, Object> result) {

        assertNotNull(result);
        assertEquals("AWAITING_INPUT", result.get(STATUS_KEY),
                "Expected job status AWAITING_INPUT but got " + result.get(STATUS_KEY));
    }

    /**
     * Asserts the supplied result map is in the {@code FAILED} state.
     *
     * @param result the job result map
     */
    public static void assertStatusFailed(Map<String, Object> result) {

        assertNotNull(result);
        assertEquals("FAILED", result.get(STATUS_KEY),
                "Expected job status FAILED but got " + result.get(STATUS_KEY));
    }

    /**
     * Asserts the supplied result map carries a {@code Question} field with the substring
     * provided.
     *
     * @param result    the job result map
     * @param substring substring expected in the question text
     */
    public static void assertQuestionContains(Map<String, Object> result, String substring) {

        assertNotNull(result);
        Object question = result.get(QUESTION_KEY);
        assertNotNull(question, "Expected a Question on AWAITING_INPUT result but found none");
        String text = String.valueOf(question);
        assertTrue(text.contains(substring),
                "Question did not contain '" + substring + "'. Got: " + text);
    }

    /**
     * Asserts the supplied result map carries a {@code Job Id} matching the expected id.
     *
     * @param result        the response map from {@code generateStepJSONJob}
     * @param expectedJobId job id expected
     */
    public static void assertJobIdEquals(Map<String, Object> result, String expectedJobId) {

        assertNotNull(result);
        assertEquals(expectedJobId, result.get(JOB_ID_KEY),
                "Job id mismatch on response map");
    }

    /**
     * Returns the {@code Job Id} field from a generateStepJSONJob response map. Fails the test
     * if the field is absent or blank.
     *
     * @param response the catalog response from {@code generateStepJSONJob}
     * @return the job id
     */
    public static String extractJobId(ExtensionResponse response) {

        Map<String, Object> value = assertSuccessMap(response);
        Object jobId = value.get(JOB_ID_KEY);
        if (jobId == null || jobId.toString().isBlank()) {
            fail("Response did not carry a Job Id field. Map keys: " + value.keySet());
        }
        return jobId.toString();
    }

    /**
     * Returns the {@code Generated result} field as a string. Fails the test if absent.
     *
     * @param result the COMPLETE-status job result map
     * @return the generated step JSON string
     */
    public static String extractGeneratedResult(Map<String, Object> result) {

        Object generated = result.get(GENERATED_KEY);
        if (generated == null) {
            fail("COMPLETE result did not carry a 'Generated result' field. Map keys: " + result.keySet());
        }
        return generated.toString();
    }

    /**
     * Asserts the {@code Error Message} on a FAILED result contains the expected substring.
     *
     * @param result   the FAILED-status job result map
     * @param substring substring expected in the error message
     */
    public static void assertErrorContains(Map<String, Object> result, String substring) {

        assertNotNull(result);
        Object error = result.get(ERROR_KEY);
        assertNotNull(error, "Expected Error Message on FAILED result but found none");
        String text = String.valueOf(error);
        assertTrue(text.contains(substring),
                "Error message did not contain '" + substring + "'. Got: " + text);
    }
}
