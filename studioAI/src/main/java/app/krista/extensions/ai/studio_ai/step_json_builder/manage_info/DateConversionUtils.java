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

package app.krista.extensions.ai.studio_ai.step_json_builder.manage_info;

import app.krista.extensions.ai.studio_ai.utils.DateUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.ZoneId;

/**
 * Utility class for date/time field type checking and date string to timestamp conversion.
 * Provides centralized date conversion logic used across ManageInfo step builders.
 */
public class DateConversionUtils {

    private static final Logger LOGGER = LoggerFactory.getLogger(DateConversionUtils.class);

    private DateConversionUtils() {
        // Utility class - prevent instantiation
    }

    /**
     * Check if a field type is a date/time field that needs timestamp conversion.
     *
     * @param fieldType The field type to check (e.g., "Date", "DateTime", "Time")
     * @return true if the field type is a date/time field, false otherwise
     */
    public static boolean isDateTimeField(String fieldType) {
        if (fieldType == null) {
            return false;
        }
        String type = fieldType.toLowerCase();
        boolean isDateTime = type.equals("date") || type.equals("datetime") || type.equals("time");
        if (isDateTime) {
            LOGGER.debug("[DATE-CONVERSION] Field type '{}' identified as date/time field", fieldType);
        }
        return isDateTime;
    }

    /**
     * Convert a date string to Unix timestamp using a configurable timezone.
     * This method is used by EntitySubFieldValueBuilder which supports configurable timezones.
     *
     * @param dateStr The date string from LLM (e.g., "13-02-2026 10:00:00")
     * @param zoneId The timezone to use for conversion
     * @return Unix timestamp in milliseconds, or null if conversion fails
     */
    public static Long convertWithZone(String dateStr, ZoneId zoneId) {
        if (dateStr == null || dateStr.isBlank()) {
            LOGGER.warn("[DATE-CONVERSION] Empty date string provided");
            return null;
        }

        LOGGER.info("[DATE-CONVERSION] Converting date string '{}' using timezone: {}", dateStr, zoneId);

        try {
            Long timestamp = DateUtils.parseToEpochMillis(dateStr, zoneId);
            if (timestamp != null) {
                LOGGER.info("[DATE-CONVERSION] DateUtils.parseToEpochMillis('{}', {}) → {}",
                    dateStr, zoneId, timestamp);
                return timestamp;
            } else {
                LOGGER.error("[DATE-CONVERSION] DateUtils.parseToEpochMillis returned NULL for: '{}' with timezone: {}",
                    dateStr, zoneId);
                return null;
            }
        } catch (Exception e) {
            LOGGER.error("[DATE-CONVERSION] Exception converting date string '{}' to timestamp: {}",
                dateStr, e.getMessage(), e);
            return null;
        }
    }

    /**
     * Convert a date string to Unix timestamp using system default timezone.
     * This method is used by ListActionBuilder and MultiFieldSubFieldValueProcessor.
     * Handles BOTH date strings and values that are already timestamps.
     *
     * @param value The value from LLM (can be date string or timestamp)
     * @return Unix timestamp in milliseconds, or null if conversion fails
     */
    public static Long convertWithSystemDefault(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }

        // Check if value is already a timestamp (numeric)
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException e) {
            // Not a number, treat as date string
        }

        // Convert date string to timestamp using system default timezone
        try {
            return DateUtils.parseToEpochMillis(value, ZoneId.systemDefault());
        } catch (Exception ex) {
            LOGGER.error("Failed to convert date string '{}' to timestamp: {}", value, ex.getMessage());
            return null;
        }
    }
}

