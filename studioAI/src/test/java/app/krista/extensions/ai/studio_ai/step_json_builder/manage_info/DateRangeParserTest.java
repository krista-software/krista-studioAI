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

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link DateRangeParser} and its inner {@link DateRangeParser.DateRangeResult}.
 *
 * <p>Covers: all {@code DateRangeResult} accessors and string-formatting helpers;
 * the full parsing pipeline of {@code parseAndConvertToTimestamps} including null/blank
 * input guards, invalid JSON tolerance, empty JSON objects, partial ranges (from-only),
 * deterministic UTC timestamp assertions, and timezone fallback behaviour.</p>
 *
 * <p>No mocks are used — all tests exercise the public static API directly.</p>
 */
@DisplayName("DateRangeParser")
class DateRangeParserTest {

    // =========================================================================
    // Group 1 — DateRangeResult accessors and string helpers
    // =========================================================================

    @Nested
    @DisplayName("DateRangeResult — accessors and string helpers")
    class DateRangeResultAccessors {

        @Test
        @DisplayName("All accessors return the values supplied to the constructor")
        void shouldStoreAllConstructorArguments() {
            // Given
            Long fromTs  = 1_735_689_600_000L;
            Long toTs    = 1_735_776_000_000L;
            String fromVal = "01-01-2025 00:00:00";
            String toVal   = "02-01-2025 00:00:00";

            // When
            DateRangeParser.DateRangeResult result =
                new DateRangeParser.DateRangeResult(fromTs, toTs, fromVal, toVal, true, true);

            // Then
            assertEquals(fromTs,  result.getFromTimestamp(),  "getFromTimestamp must return fromTimestamp");
            assertEquals(toTs,    result.getToTimestamp(),    "getToTimestamp must return toTimestamp");
            assertEquals(fromVal, result.getFromValue(),      "getFromValue must return fromValue");
            assertEquals(toVal,   result.getToValue(),        "getToValue must return toValue");
            assertTrue(result.hasFromValue(), "hasFromValue must reflect constructor argument");
            assertTrue(result.hasToValue(),   "hasToValue must reflect constructor argument");
        }

        @Test
        @DisplayName("hasFromValue() and hasToValue() return false when constructed with false")
        void shouldReflectFalsePresenceFlags() {
            DateRangeParser.DateRangeResult result =
                new DateRangeParser.DateRangeResult(null, null, null, null, false, false);

            assertFalse(result.hasFromValue());
            assertFalse(result.hasToValue());
        }

        @Test
        @DisplayName("getFromTimestampAsString() returns String.valueOf(timestamp) when non-null")
        void fromTimestampAsStringNonNull() {
            DateRangeParser.DateRangeResult result =
                new DateRangeParser.DateRangeResult(1_735_689_600_000L, null, null, null, true, false);

            assertEquals("1735689600000", result.getFromTimestampAsString());
        }

        @Test
        @DisplayName("getFromTimestampAsString() returns \"0\" when fromTimestamp is null")
        void fromTimestampAsStringNull() {
            DateRangeParser.DateRangeResult result =
                new DateRangeParser.DateRangeResult(null, null, null, null, false, false);

            assertEquals("0", result.getFromTimestampAsString());
        }

        @Test
        @DisplayName("getToTimestampAsString() returns String.valueOf(timestamp) when non-null")
        void toTimestampAsStringNonNull() {
            DateRangeParser.DateRangeResult result =
                new DateRangeParser.DateRangeResult(null, 1_735_776_000_000L, null, null, false, true);

            assertEquals("1735776000000", result.getToTimestampAsString());
        }

        @Test
        @DisplayName("getToTimestampAsString() returns \"0\" when toTimestamp is null")
        void toTimestampAsStringNull() {
            DateRangeParser.DateRangeResult result =
                new DateRangeParser.DateRangeResult(null, null, null, null, false, false);

            assertEquals("0", result.getToTimestampAsString());
        }
    }

    // =========================================================================
    // Group 2 — parseAndConvertToTimestamps: null / blank / invalid guards
    // =========================================================================

    @Nested
    @DisplayName("parseAndConvertToTimestamps — null, blank, and invalid JSON guards")
    class NullBlankAndInvalidInput {

        @Test
        @DisplayName("null jsonValue → empty result with no from/to")
        void nullJsonValue() {
            DateRangeParser.DateRangeResult result =
                DateRangeParser.parseAndConvertToTimestamps(null, null);

            assertEmptyResult(result);
        }

        @Test
        @DisplayName("empty string jsonValue → empty result")
        void emptyJsonValue() {
            DateRangeParser.DateRangeResult result =
                DateRangeParser.parseAndConvertToTimestamps("", null);

            assertEmptyResult(result);
        }

        @Test
        @DisplayName("blank string (spaces only) → empty result")
        void blankJsonValue() {
            DateRangeParser.DateRangeResult result =
                DateRangeParser.parseAndConvertToTimestamps("   ", null);

            assertEmptyResult(result);
        }

        @Test
        @DisplayName("non-JSON string \"not json\" → empty result (exception caught internally)")
        void invalidJsonString() {
            DateRangeParser.DateRangeResult result =
                DateRangeParser.parseAndConvertToTimestamps("not json", null);

            assertEmptyResult(result);
        }

        @Test
        @DisplayName("\"{}\" (empty JSON object) → empty result")
        void emptyJsonObject() {
            DateRangeParser.DateRangeResult result =
                DateRangeParser.parseAndConvertToTimestamps("{}", null);

            assertEmptyResult(result);
        }

        // Reusable helper — asserts no timestamps and no presence flags
        private void assertEmptyResult(DateRangeParser.DateRangeResult result) {
            assertNotNull(result, "Result must never be null");
            assertNull(result.getFromTimestamp(),  "fromTimestamp must be null for empty/invalid input");
            assertNull(result.getToTimestamp(),    "toTimestamp must be null for empty/invalid input");
            assertNull(result.getFromValue(),      "fromValue must be null for empty/invalid input");
            assertNull(result.getToValue(),        "toValue must be null for empty/invalid input");
            assertFalse(result.hasFromValue(),     "hasFromValue must be false for empty/invalid input");
            assertFalse(result.hasToValue(),       "hasToValue must be false for empty/invalid input");
        }
    }

    // =========================================================================
    // Group 3 — parseAndConvertToTimestamps: valid full range with UTC timezone
    // =========================================================================

    @Nested
    @DisplayName("parseAndConvertToTimestamps — valid full range with UTC timezone")
    class ValidFullRange {

        // Deterministic epoch values for UTC:
        //   01-01-2025 00:00:00 UTC → 1735689600000
        //   02-01-2025 00:00:00 UTC → 1735776000000  (01-01-2025 + 86400000 ms)
        private static final long EPOCH_2025_01_01_UTC = 1_735_689_600_000L;
        private static final long EPOCH_2025_01_02_UTC = 1_735_776_000_000L;

        private static final String FULL_RANGE_JSON =
            "{\"from\":\"01-01-2025 00:00:00\",\"to\":\"02-01-2025 00:00:00\"}";

        private Map<String, Object> utcOptions() {
            Map<String, Object> opts = new HashMap<>();
            opts.put("KristaTimeZone", "UTC");
            return opts;
        }

        @Test
        @DisplayName("Both hasFromValue and hasToValue are true for a complete range")
        void presenceFlagsAreTrue() {
            DateRangeParser.DateRangeResult result =
                DateRangeParser.parseAndConvertToTimestamps(FULL_RANGE_JSON, utcOptions());

            assertTrue(result.hasFromValue(), "hasFromValue must be true when 'from' key is present");
            assertTrue(result.hasToValue(),   "hasToValue must be true when 'to' key is present");
        }

        @Test
        @DisplayName("fromTimestamp matches exact UTC epoch for 01-01-2025 00:00:00")
        void fromTimestampIsExact() {
            DateRangeParser.DateRangeResult result =
                DateRangeParser.parseAndConvertToTimestamps(FULL_RANGE_JSON, utcOptions());

            assertNotNull(result.getFromTimestamp(), "fromTimestamp must not be null");
            assertEquals(EPOCH_2025_01_01_UTC, result.getFromTimestamp(),
                "01-01-2025 00:00:00 UTC must produce exactly 1735689600000 ms");
        }

        @Test
        @DisplayName("toTimestamp matches exact UTC epoch for 02-01-2025 00:00:00")
        void toTimestampIsExact() {
            DateRangeParser.DateRangeResult result =
                DateRangeParser.parseAndConvertToTimestamps(FULL_RANGE_JSON, utcOptions());

            assertNotNull(result.getToTimestamp(), "toTimestamp must not be null");
            assertEquals(EPOCH_2025_01_02_UTC, result.getToTimestamp(),
                "02-01-2025 00:00:00 UTC must produce exactly 1735776000000 ms");
        }

        @Test
        @DisplayName("fromValue and toValue preserve the original date strings from JSON")
        void originalValuesArePreserved() {
            DateRangeParser.DateRangeResult result =
                DateRangeParser.parseAndConvertToTimestamps(FULL_RANGE_JSON, utcOptions());

            assertEquals("01-01-2025 00:00:00", result.getFromValue());
            assertEquals("02-01-2025 00:00:00", result.getToValue());
        }
    }

    // =========================================================================
    // Group 4 — parseAndConvertToTimestamps: partial range (from only)
    // =========================================================================

    @Nested
    @DisplayName("parseAndConvertToTimestamps — partial range (from-only)")
    class PartialRangeFromOnly {

        private static final String FROM_ONLY_JSON =
            "{\"from\":\"01-01-2025 00:00:00\"}";

        private Map<String, Object> utcOptions() {
            Map<String, Object> opts = new HashMap<>();
            opts.put("KristaTimeZone", "UTC");
            return opts;
        }

        @Test
        @DisplayName("hasFromValue is true, hasToValue is false when 'to' key is absent")
        void presenceFlagsCorrect() {
            DateRangeParser.DateRangeResult result =
                DateRangeParser.parseAndConvertToTimestamps(FROM_ONLY_JSON, utcOptions());

            assertTrue(result.hasFromValue(),  "hasFromValue must be true when 'from' is present");
            assertFalse(result.hasToValue(),   "hasToValue must be false when 'to' key is missing");
        }

        @Test
        @DisplayName("fromTimestamp is non-null, toTimestamp is null")
        void timestampNullity() {
            DateRangeParser.DateRangeResult result =
                DateRangeParser.parseAndConvertToTimestamps(FROM_ONLY_JSON, utcOptions());

            assertNotNull(result.getFromTimestamp(), "fromTimestamp must not be null");
            assertNull(result.getToTimestamp(),      "toTimestamp must be null when 'to' is absent");
        }

        @Test
        @DisplayName("toValue is null and getToTimestampAsString() returns \"0\"")
        void toValueNullAndStringHelperReturnsZero() {
            DateRangeParser.DateRangeResult result =
                DateRangeParser.parseAndConvertToTimestamps(FROM_ONLY_JSON, utcOptions());

            assertNull(result.getToValue());
            assertEquals("0", result.getToTimestampAsString());
        }
    }

    // =========================================================================
    // Group 5 — parseAndConvertToTimestamps: timezone handling
    // =========================================================================

    @Nested
    @DisplayName("parseAndConvertToTimestamps — timezone handling")
    class TimezoneHandling {

        private static final String RANGE_JSON =
            "{\"from\":\"01-01-2025 00:00:00\",\"to\":\"02-01-2025 00:00:00\"}";

        @Test
        @DisplayName("null optionsSettings → uses system default timezone, still parses successfully")
        void nullOptionsSettings() {
            DateRangeParser.DateRangeResult result =
                DateRangeParser.parseAndConvertToTimestamps(RANGE_JSON, null);

            // We cannot assert the exact epoch because system timezone is unknown, but parsing
            // must succeed and both timestamps must be non-null.
            assertNotNull(result.getFromTimestamp(),
                "Parsing must succeed with null optionsSettings using system default timezone");
            assertNotNull(result.getToTimestamp(),
                "Parsing must succeed with null optionsSettings using system default timezone");
            assertTrue(result.hasFromValue());
            assertTrue(result.hasToValue());
        }

        @Test
        @DisplayName("Invalid timezone in optionsSettings → falls back to system default, still parses")
        void invalidTimezoneInOptions() {
            Map<String, Object> badOpts = new HashMap<>();
            badOpts.put("KristaTimeZone", "NotARealTimezone/Invalid");

            DateRangeParser.DateRangeResult result =
                DateRangeParser.parseAndConvertToTimestamps(RANGE_JSON, badOpts);

            // Fallback to system default must have occurred; parsing must not throw.
            assertNotNull(result.getFromTimestamp(),
                "Invalid timezone must fall back to system default without throwing");
            assertNotNull(result.getToTimestamp(),
                "Invalid timezone must fall back to system default without throwing");
        }

        @Test
        @DisplayName("optionsSettings without 'KristaTimeZone' key → uses system default timezone")
        void optionsSettingsWithoutTimezoneKey() {
            Map<String, Object> noTzOpts = new HashMap<>();
            noTzOpts.put("SomeOtherKey", "SomeValue");

            DateRangeParser.DateRangeResult result =
                DateRangeParser.parseAndConvertToTimestamps(RANGE_JSON, noTzOpts);

            assertNotNull(result.getFromTimestamp(),
                "Missing KristaTimeZone key must fall back to system default");
            assertNotNull(result.getToTimestamp(),
                "Missing KristaTimeZone key must fall back to system default");
        }
    }
}
