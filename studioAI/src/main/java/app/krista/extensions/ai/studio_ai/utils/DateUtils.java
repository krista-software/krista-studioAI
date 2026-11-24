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

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.Constants.FROM;
import static app.krista.extensions.ai.studio_ai.constants.Constants.TO;

public final class DateUtils {

    private static final Logger LOGGER = LoggerFactory.getLogger(DateUtils.class);

    public static final DateTimeFormatter FORMATTER_WITH_SECONDS = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm:ss");
    public static final DateTimeFormatter FORMATTER_NO_SECONDS = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm");
    public static final DateTimeFormatter FORMATTER_DATE_ONLY = DateTimeFormatter.ofPattern("dd-MM-yyyy");
    public static final DateTimeFormatter FORMATTER_TIME_ONLY = DateTimeFormatter.ofPattern("HH:mm:ss");

    // ISO formats — LLM scripts often output dates in ISO format despite prompt instructions
    private static final DateTimeFormatter FORMATTER_ISO_DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter FORMATTER_ISO_T_DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");
    private static final DateTimeFormatter FORMATTER_ISO_DATE_ONLY = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter FORMATTER_US_DATE = DateTimeFormatter.ofPattern("MM/dd/yyyy");

    private static final List<DateTimeFormatter> PARSERS = List.of(
            FORMATTER_WITH_SECONDS, FORMATTER_NO_SECONDS, FORMATTER_DATE_ONLY,
            FORMATTER_ISO_DATE_TIME, FORMATTER_ISO_T_DATE_TIME, FORMATTER_ISO_DATE_ONLY, FORMATTER_US_DATE,
            FORMATTER_TIME_ONLY
    );

    private DateUtils() {
    }

    /**
     * Parses a date/time string to epoch milliseconds.
     * Supports date, datetime, and time-only formats.
     * For time-only values (e.g., "12:30:00"), uses current date with the specified time.
     */
    public static Long parseToEpochMillis(String dateStr, ZoneId zoneId) {
        if (dateStr == null || dateStr.isBlank()) return null;

        try {
            return Instant.parse(dateStr).toEpochMilli();
        } catch (DateTimeParseException ignored) {
        }

        for (DateTimeFormatter formatter : PARSERS) {
            try {
                if (formatter == FORMATTER_DATE_ONLY
                    || formatter == FORMATTER_ISO_DATE_ONLY
                    || formatter == FORMATTER_US_DATE) {

                    return LocalDate.parse(dateStr, formatter).atStartOfDay(zoneId).toInstant().toEpochMilli();
                } else if (formatter == FORMATTER_TIME_ONLY) {
                    return LocalTime.parse(dateStr, formatter).atDate(LocalDate.now(zoneId)).atZone(zoneId).toInstant().toEpochMilli();
                } else {
                    return LocalDateTime.parse(dateStr, formatter).atZone(zoneId).toInstant().toEpochMilli();
                }
            } catch (DateTimeParseException ignored) {
            }
        }
        LOGGER.debug("Could not parse date: {}", dateStr);
        return null;
    }

    /**
     * Formats an epoch millisecond value to a string.
     */
    public static String formatFromEpoch(Object value, ZoneId zoneId) {
        if (value == null) return null;
        try {
            long epochMillis = value instanceof Number n ? n.longValue() : Long.parseLong(value.toString());
            return Instant.ofEpochMilli(epochMillis).atZone(zoneId).format(FORMATTER_WITH_SECONDS);
        } catch (Exception e) {
            LOGGER.warn("Invalid epoch value: {}", value);
            return String.valueOf(value);
        }
    }

    /**
     * Formats a date range map.
     */
    public static Map<String, Object> formatRange(Map<String, Object> rangeMap, ZoneId zoneId) {
        return Map.of(
                FROM, formatFromEpoch(rangeMap.get(FROM), zoneId),
                TO, formatFromEpoch(rangeMap.get(TO), zoneId)
        );
    }
}
