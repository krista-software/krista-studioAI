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

package app.krista.extensions.ai.studio_ai.conversationContent.suite.base;

import app.krista.extension.executor.ExtensionResponse;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Structural validation helpers for {@link ExtensionResponse} objects produced by
 * {@code generateContentForConversation}.
 *
 * <p>Successful response value is a {@code Map<String,Object>} containing only the requested
 * keys: {@code "Generated Title"}, {@code "Generated Description"}, {@code "Generated Icon URL"}.
 * Keys whose values are null are omitted by {@code StepUtils.prepareResponse}.</p>
 */
public final class ResponseValidator {

    private ResponseValidator() {
    }

    /**
     * Asserts the response is SUCCESS and returns its value map.
     *
     * @param response the extension response under test
     * @return the response value map (never null)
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
     * @param expectedType expected error exception type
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
     * Asserts the response contains a non-blank {@code Generated Title}.
     *
     * @param response the extension response under test
     * @return the title string
     */
    public static String assertHasTitle(ExtensionResponse response) {

        Map<String, Object> value = assertSuccess(response);
        Object title = value.get("Generated Title");
        assertNotNull(title, "Generated Title is missing. Keys: " + value.keySet());
        String titleStr = title.toString();
        assertFalse(titleStr.isBlank(), "Generated Title is blank");
        return titleStr;
    }

    /**
     * Asserts the response contains a non-blank {@code Generated Description}.
     *
     * @param response the extension response under test
     * @return the description string
     */
    public static String assertHasDescription(ExtensionResponse response) {

        Map<String, Object> value = assertSuccess(response);
        Object desc = value.get("Generated Description");
        assertNotNull(desc, "Generated Description is missing. Keys: " + value.keySet());
        String descStr = desc.toString();
        assertFalse(descStr.isBlank(), "Generated Description is blank");
        return descStr;
    }

    /**
     * Asserts the response contains a non-blank {@code Generated Icon URL}.
     *
     * @param response the extension response under test
     * @return the icon URL / media ID string
     */
    public static String assertHasIconUrl(ExtensionResponse response) {

        Map<String, Object> value = assertSuccess(response);
        Object icon = value.get("Generated Icon URL");
        assertNotNull(icon, "Generated Icon URL is missing. Keys: " + value.keySet());
        String iconStr = icon.toString();
        assertFalse(iconStr.isBlank(), "Generated Icon URL is blank");
        return iconStr;
    }

    /**
     * Asserts the given key is absent from a SUCCESS response.
     *
     * @param response the extension response under test
     * @param key      the key that must not be present
     */
    public static void assertKeyAbsent(ExtensionResponse response, String key) {

        Map<String, Object> value = assertSuccess(response);
        assertFalse(value.containsKey(key),
                "Key '" + key + "' should be absent but was present with value: " + value.get(key));
    }
}
