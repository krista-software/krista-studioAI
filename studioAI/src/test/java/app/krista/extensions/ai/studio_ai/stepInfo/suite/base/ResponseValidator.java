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

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Structural validation helpers for {@link ExtensionResponse} objects produced by
 * the {@code generateStepInfo} catalog request.
 *
 * <p>The response value is always a {@code Map<String,Object>} with at most three keys:
 * {@code "path"}, {@code "Generated Step Title"}, {@code "Generated Step Description"}.
 * These helpers make the structural shape assertions explicit and one-call.</p>
 */
public final class ResponseValidator {

    private ResponseValidator() {
    }

    /**
     * Asserts the response is SUCCESS and returns its value map.
     *
     * @param response the extension response under test
     * @return the {@code responseValue} map (never null)
     */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> assertSuccess(ExtensionResponse response) {

        assertNotNull(response, "Response is null");
        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult(),
                "Expected SUCCESS but got FAILURE. Error: "
                        + (response.getError() != null ? response.getError().getErrorMessage() : "none"));
        Map<String, Object> value = (Map<String, Object>) response.getResponseValue();
        assertNotNull(value, "Response value map is null");
        return value;
    }

    /**
     * Asserts the response is FAILURE with the given exception type.
     *
     * @param response     the extension response under test
     * @param expectedType the expected error exception type
     */
    public static void assertFailure(ExtensionResponse response, ExtensionResponse.Error.ExceptionType expectedType) {

        assertNotNull(response, "Response is null");
        assertEquals(ExtensionResponse.Result.FAILURE, response.getResult(),
                "Expected FAILURE but got SUCCESS. Value: " + response.getResponseValue());
        assertNotNull(response.getError(), "Error should not be null for FAILURE response");
        assertEquals(expectedType, response.getError().getExceptionType(),
                "Wrong error type. Message: " + response.getError().getErrorMessage());
    }

    /**
     * Asserts the response contains a non-blank {@code Generated Step Title}.
     *
     * @param response the extension response under test
     * @return the title string
     */
    public static String assertHasTitle(ExtensionResponse response) {

        Map<String, Object> value = assertSuccess(response);
        Object title = value.get("Generated Step Title");
        assertNotNull(title, "Generated Step Title is missing. Keys: " + value.keySet());
        String titleStr = title.toString();
        assertFalse(titleStr.isBlank(), "Generated Step Title is blank");
        return titleStr;
    }

    /**
     * Asserts the response contains a non-blank {@code Generated Step Description}.
     *
     * @param response the extension response under test
     * @return the description string
     */
    public static String assertHasDescription(ExtensionResponse response) {

        Map<String, Object> value = assertSuccess(response);
        Object desc = value.get("Generated Step Description");
        assertNotNull(desc, "Generated Step Description is missing. Keys: " + value.keySet());
        String descStr = desc.toString();
        assertFalse(descStr.isBlank(), "Generated Step Description is blank");
        return descStr;
    }

    /**
     * Asserts the response contains both title and description (the typical happy path).
     *
     * @param response the extension response under test
     */
    public static void assertHasTitleAndDescription(ExtensionResponse response) {

        assertHasTitle(response);
        assertHasDescription(response);
    }

    /**
     * Asserts the {@code path} key in the response is the expected value (or empty for no filter).
     *
     * @param response     the extension response under test
     * @param expectedPath expected path value, or {@code ""} for no filter
     */
    public static void assertPath(ExtensionResponse response, String expectedPath) {

        Map<String, Object> value = assertSuccess(response);
        Object path = value.get("path");
        assertEquals(expectedPath, path == null ? "" : path.toString(),
                "Path key mismatch. Full response: " + value);
    }

    /**
     * Asserts the response is the special "path validation failure" payload — SUCCESS at the
     * outer level, with the error message embedded in {@code Generated Step Description}.
     *
     * @param response       the extension response under test
     * @param expectedPath   the path that failed validation
     * @param expectedSubstr expected substring inside the description error message
     */
    public static void assertPathValidationFailure(ExtensionResponse response, String expectedPath, String expectedSubstr) {

        Map<String, Object> value = assertSuccess(response);
        assertEquals(expectedPath, value.get("path"), "Path key mismatch on validation failure");
        Object desc = value.get("Generated Step Description");
        assertNotNull(desc, "Path validation failure must populate Generated Step Description");
        assertTrue(desc.toString().contains(expectedSubstr),
                "Description should contain '" + expectedSubstr + "' but was: " + desc);
        Object title = value.get("Generated Step Title");
        assertEquals("", title == null ? "" : title.toString(),
                "Title should be empty when path validation fails");
    }

    /**
     * Asserts the response value map does NOT contain the given key (e.g. when only Title was
     * requested, Description should be absent).
     *
     * @param response the extension response under test
     * @param key      the key that should be absent
     */
    public static void assertKeyAbsent(ExtensionResponse response, String key) {

        Map<String, Object> value = assertSuccess(response);
        assertFalse(value.containsKey(key),
                "Key '" + key + "' should be absent but was present with value: " + value.get(key));
    }
}
