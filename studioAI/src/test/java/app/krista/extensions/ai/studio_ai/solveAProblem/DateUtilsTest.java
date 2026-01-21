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

package app.krista.extensions.ai.studio_ai.solveAProblem;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import java.time.ZoneId;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.utils.DateUtils.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

@Disabled
class DateUtilsTest {

    @Test
    void testParseToEpochMillis_ValidDateWithSeconds() {
        Long epoch = parseToEpochMillis("17-07-2025 17:44:00", ZoneId.of("UTC"));
        assertEquals(1752774240000L, epoch); // Epoch for 17-07-2025 17:44:00 UTC
    }

    @Test
    void testParseToEpochMillis_ValidDateOnly() {
        Long epoch = parseToEpochMillis("17-07-2025", ZoneId.of("UTC"));
        assertEquals(1752710400000L, epoch); // Epoch for 17-07-2025 00:00:00 UTC
    }

    @Test
    void testParseToEpochMillis_InvalidDate() {
        Long epoch = parseToEpochMillis("invalid", ZoneId.of("UTC"));
        assertNull(epoch);
    }

    @Test
    void testFormatFromEpoch_ValidEpoch() {
        String result = formatFromEpoch(1752747840000L, ZoneId.of("UTC"));
        assertEquals("17-07-2025 10:24:00", result);
    }

    @Test
    void testFormatRange_ValidRange() {
        Map<String, Object> range = Map.of("from", 1752747840000L, "to", 1752834240000L);
        Map<String, Object> result = formatRange(range, ZoneId.of("UTC"));
        assertEquals("17-07-2025 10:24:00", result.get("from"));
        assertEquals("18-07-2025 10:24:00", result.get("to"));
    }

    @Test
    void testFormatFromEpoch_InvalidValue() {
        String result = formatFromEpoch("invalid", ZoneId.of("UTC"));
        assertEquals("invalid", result);
    }

    @Test
    void testParseToEpochMillis_LeapYearDate() {
        Long epoch = parseToEpochMillis("29-02-2024 00:00:00", ZoneId.of("UTC"));
        assertEquals(1709164800000L, epoch); // Epoch for 29-02-2024 00:00:00 UTC
    }

    @Test
    void testParseToEpochMillis_DifferentTimeZone() {
        Long epoch = parseToEpochMillis("18-07-2025 11:52:00", ZoneId.of("Asia/Kolkata")); // IST
        assertEquals(1752819720000L, epoch); // Same as UTC 06:22:00
    }

    @Test
    void testParseToEpochMillis_EmptyString() {
        Long epoch = parseToEpochMillis("", ZoneId.of("UTC"));
        assertNull(epoch);
    }

    @Test
    void testFormatFromEpoch_NullEpoch() {
        assertNull(formatFromEpoch(null, ZoneId.of("UTC")));
    }
}
