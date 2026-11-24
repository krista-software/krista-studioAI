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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link DateConversionUtils}.
 *
 * <p>Covers field-type classification via {@code isDateTimeField} and both conversion
 * paths: {@code convertWithZone} (explicit ZoneId) and {@code convertWithSystemDefault}
 * (system timezone, also handles pre-existing numeric timestamps).</p>
 *
 * <p>No mocks are used — all tests exercise the public static API directly against
 * real {@link app.krista.extensions.ai.studio_ai.utils.DateUtils} logic.</p>
 */
@DisplayName("DateConversionUtils")
class DateConversionUtilsTest {

    // =========================================================================
    // Group 1 — isDateTimeField
    // =========================================================================

    @Nested
    @DisplayName("isDateTimeField")
    class IsDateTimeField {

        @Test
        @DisplayName("null field type → false")
        void nullFieldType() {
            assertFalse(DateConversionUtils.isDateTimeField(null));
        }

        @Test
        @DisplayName("\"date\" (lowercase) → true")
        void lowerCaseDate() {
            assertTrue(DateConversionUtils.isDateTimeField("date"));
        }

        @Test
        @DisplayName("\"Date\" (title-case) → true")
        void titleCaseDate() {
            assertTrue(DateConversionUtils.isDateTimeField("Date"));
        }

        @Test
        @DisplayName("\"datetime\" (all lowercase) → true")
        void lowerCaseDateTime() {
            assertTrue(DateConversionUtils.isDateTimeField("datetime"));
        }

        @Test
        @DisplayName("\"DateTime\" (mixed-case) → true")
        void mixedCaseDateTime() {
            assertTrue(DateConversionUtils.isDateTimeField("DateTime"));
        }

        @Test
        @DisplayName("\"time\" (lowercase) → true")
        void lowerCaseTime() {
            assertTrue(DateConversionUtils.isDateTimeField("time"));
        }

        @Test
        @DisplayName("\"Time\" (title-case) → true")
        void titleCaseTime() {
            assertTrue(DateConversionUtils.isDateTimeField("Time"));
        }

        @Test
        @DisplayName("\"text\" → false")
        void textFieldType() {
            assertFalse(DateConversionUtils.isDateTimeField("text"));
        }

        @Test
        @DisplayName("\"Number\" → false")
        void numberFieldType() {
            assertFalse(DateConversionUtils.isDateTimeField("Number"));
        }

        @Test
        @DisplayName("\"DateRange\" → false (not a datetime field)")
        void dateRangeFieldType() {
            assertFalse(DateConversionUtils.isDateTimeField("DateRange"),
                "DateRange is a compound type and must NOT be treated as a datetime field");
        }

        @Test
        @DisplayName("empty string → false")
        void emptyString() {
            assertFalse(DateConversionUtils.isDateTimeField(""));
        }
    }

    // =========================================================================
    // Group 2 — convertWithZone
    // =========================================================================

    @Nested
    @DisplayName("convertWithZone")
    class ConvertWithZone {

        private static final ZoneId UTC = ZoneId.of("UTC");

        // Epoch millis for 01-01-2025 00:00:00 UTC: verified via
        //   LocalDateTime.of(2025,1,1,0,0,0).atZone(ZoneOffset.UTC).toInstant().toEpochMilli()
        private static final long EPOCH_2025_01_01_UTC = 1_735_689_600_000L;

        // Upper bound for sanity checks: 01-01-2100 00:00:00 UTC
        private static final long EPOCH_2100_01_01_UTC = 4_102_444_800_000L;

        @Test
        @DisplayName("null date string → null")
        void nullDateString() {
            assertNull(DateConversionUtils.convertWithZone(null, UTC));
        }

        @Test
        @DisplayName("empty string → null")
        void emptyDateString() {
            assertNull(DateConversionUtils.convertWithZone("", UTC));
        }

        @Test
        @DisplayName("blank string (spaces only) → null")
        void blankDateString() {
            assertNull(DateConversionUtils.convertWithZone("   ", UTC));
        }

        @Test
        @DisplayName("\"01-01-2025 00:00:00\" with UTC → exact epoch 1735689600000")
        void deterministicTimestamp() {
            Long result = DateConversionUtils.convertWithZone("01-01-2025 00:00:00", UTC);
            assertNotNull(result, "Valid datetime string must produce a non-null timestamp");
            assertEquals(EPOCH_2025_01_01_UTC, result,
                "01-01-2025 00:00:00 UTC must produce exactly 1735689600000 ms");
        }

        @Test
        @DisplayName("\"15-02-2026 10:00:00\" (with-seconds format) → non-null reasonable timestamp")
        void dateTimeWithSeconds() {
            Long result = DateConversionUtils.convertWithZone("15-02-2026 10:00:00", UTC);
            assertNotNull(result, "dd-MM-yyyy HH:mm:ss format must be parsed");
            assertTrue(result > 0, "Timestamp must be positive");
            assertTrue(result < EPOCH_2100_01_01_UTC, "Timestamp must be before year 2100");
        }

        @Test
        @DisplayName("\"15-02-2026\" (date-only format) with UTC → non-null timestamp at midnight UTC")
        void dateOnly() {
            Long result = DateConversionUtils.convertWithZone("15-02-2026", UTC);
            assertNotNull(result, "dd-MM-yyyy date-only format must be parsed");
            assertTrue(result > 0, "Timestamp must be positive");
            assertTrue(result < EPOCH_2100_01_01_UTC, "Timestamp must be before year 2100");
        }

        @Test
        @DisplayName("\"invalid-date\" → null (unparseable input)")
        void invalidDateString() {
            assertNull(DateConversionUtils.convertWithZone("invalid-date", UTC),
                "Unparseable date string must return null rather than throwing");
        }
    }

    // =========================================================================
    // Group 3 — convertWithSystemDefault
    // =========================================================================

    @Nested
    @DisplayName("convertWithSystemDefault")
    class ConvertWithSystemDefault {

        @Test
        @DisplayName("null → null")
        void nullValue() {
            assertNull(DateConversionUtils.convertWithSystemDefault(null));
        }

        @Test
        @DisplayName("empty string → null")
        void emptyValue() {
            assertNull(DateConversionUtils.convertWithSystemDefault(""));
        }

        @Test
        @DisplayName("blank string (spaces only) → null")
        void blankValue() {
            assertNull(DateConversionUtils.convertWithSystemDefault("   "));
        }

        @Test
        @DisplayName("numeric string \"1735689600000\" → 1735689600000L (already-a-timestamp fast path)")
        void alreadyNumericTimestamp() {
            Long result = DateConversionUtils.convertWithSystemDefault("1735689600000");
            assertNotNull(result);
            assertEquals(1_735_689_600_000L, result,
                "A numeric string must be returned as-is without any date parsing");
        }

        @Test
        @DisplayName("\"15-02-2026 10:00:00\" (date string) → non-null timestamp")
        void dateStringConversion() {
            Long result = DateConversionUtils.convertWithSystemDefault("15-02-2026 10:00:00");
            assertNotNull(result, "A valid date string must be converted to a timestamp using system default zone");
            assertTrue(result > 0, "Converted timestamp must be positive");
        }

        @Test
        @DisplayName("\"invalid\" → null (unparseable, non-numeric)")
        void invalidValue() {
            assertNull(DateConversionUtils.convertWithSystemDefault("invalid"),
                "An unparseable non-numeric string must return null rather than throwing");
        }
    }
}
