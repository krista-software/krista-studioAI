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

package app.krista.extensions.ai.studio_ai.utils;

import app.krista.extension.executor.ExtensionResponse;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.utils.DateUtils.FORMATTER_WITH_SECONDS;


public class ExtensionUtils {

    private ExtensionUtils() {
    }

    /**
     * Creates a standardized error response for extension failures.
     *
     * @param message       the error message
     * @param exceptionType the type of exception that occurred
     * @param stackTrace    the stack trace as a string, or null if not available
     * @param responseValue additional response data to include
     * @return an ExtensionResponse with FAILURE result and error details
     */
    public static ExtensionResponse createErrorResponse(String message, ExtensionResponse.Error.ExceptionType exceptionType, String stackTrace, Map<String, Object> responseValue) {
        ExtensionResponse.Error error = new ExtensionResponse.Error(message, System.currentTimeMillis(), exceptionType, stackTrace);
        return new ExtensionResponse(ExtensionResponse.Result.FAILURE, responseValue, error, null, null);
    }

    /**
     * Builds a date context string with the current date, day of week, and epoch time for the specified timezone.
     * This context is used to provide temporal information to the LLM.
     *
     * @param zonedId the timezone to use for the date context
     * @return a formatted string containing the current date, day of week, and epoch milliseconds
     */
    /**
     * Builds a human-readable explanation of which files were ignored and why,
     * suitable for inclusion in the LLM user prompt.
     */
    public static String buildIgnoredFilesExplanation(Map<String, String> ignoredFileMap) {

        if (ignoredFileMap == null || ignoredFileMap.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder("\nIgnored files:\n");
        sb.append("\n Some files were ignored due to the following reasons:\n");
        for (Map.Entry<String, String> entry : ignoredFileMap.entrySet()) {
            sb.append("- ").append(entry.getKey()).append("-> ").append(entry.getValue()).append("\n");
        }
        sb.append("Record its filename and reason only in the explanation and reduce confidence score");
        return sb.toString();
    }

    public static String buildDateContext(ZoneId zonedId) {
        ZonedDateTime nowZoned = ZonedDateTime.now(zonedId);
        Instant now = nowZoned.toInstant();

        String formattedDateTime = FORMATTER_WITH_SECONDS.format(nowZoned);
        String dayOfWeek = nowZoned.getDayOfWeek().toString();

        return String.format(
                "Today's date is: %s (%s). Epoch time in milliseconds: %d",
                formattedDateTime,
                dayOfWeek,
                now.toEpochMilli()
        );
    }
}
