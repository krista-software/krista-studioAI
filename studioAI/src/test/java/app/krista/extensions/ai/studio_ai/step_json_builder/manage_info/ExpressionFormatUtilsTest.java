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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Deterministic unit tests for {@link ExpressionFormatUtils}.
 *
 * <p>Every test exercises only pure utility logic — no LLM service, no mocks.
 * All methods tested are {@code static}, side-effect-free, and produce
 * fully deterministic output for any given input.
 *
 * <p>Test organization follows the public API surface:
 * <ol>
 *   <li>{@link FormatPhoneExpressionTests} — phone expression formatting and fallbacks</li>
 *   <li>{@link FormatPickOneExpressionTests} — single-select validation and defaulting</li>
 *   <li>{@link FindMatchingOptionTests} — case-insensitive option lookup</li>
 *   <li>{@link FormatPickListExpressionNoArgsTests} — picklist without validation</li>
 *   <li>{@link FormatPickListExpressionWithOptionsTests} — picklist with option validation</li>
 *   <li>{@link FormatListExpressionTests} — list expression wrapping and bypass rules</li>
 *   <li>{@link FormatListExpressionFromValuesTests} — list expression from a {@link List}</li>
 *   <li>{@link EscapeQuotesTests} — double-quote escaping</li>
 *   <li>{@link FormatDateTimeExpressionTests} — date/time → epoch millisecond conversion</li>
 * </ol>
 */
@DisplayName("ExpressionFormatUtils")
class ExpressionFormatUtilsTest {

    // ─────────────────────────────────────────────────────────────────────────
    // 1. formatPhoneExpression
    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("formatPhoneExpression")
    class FormatPhoneExpressionTests {

        @Test
        @DisplayName("null → zero-value phone expression")
        void nullValue_returnsZeroPhone() {
            assertEquals(
                    "({countryCode:0,nationalNumber:0})",
                    ExpressionFormatUtils.formatPhoneExpression(null)
            );
        }

        @Test
        @DisplayName("empty string → zero-value phone expression")
        void emptyString_returnsZeroPhone() {
            assertEquals(
                    "({countryCode:0,nationalNumber:0})",
                    ExpressionFormatUtils.formatPhoneExpression("")
            );
        }

        @Test
        @DisplayName("already-correct format with country code → returned as-is")
        void alreadyFormattedWithCountryCode_returnedAsIs() {
            String input = "({countryCode:91,nationalNumber:9888876544})";
            assertEquals(input, ExpressionFormatUtils.formatPhoneExpression(input));
        }

        @Test
        @DisplayName("already-correct format with countryCode 0 → returned as-is")
        void alreadyFormattedWithCountryCodeZero_returnedAsIs() {
            String input = "({countryCode:0,nationalNumber:1234567890})";
            assertEquals(input, ExpressionFormatUtils.formatPhoneExpression(input));
        }

        @Test
        @DisplayName("hyphenated phone number → digit extraction fallback with countryCode 0")
        void hyphenatedPhone_extractsDigits() {
            // "+1-234-567-8901" → digits = "12345678901"
            assertEquals(
                    "({countryCode:0,nationalNumber:12345678901})",
                    ExpressionFormatUtils.formatPhoneExpression("+1-234-567-8901")
            );
        }

        @Test
        @DisplayName("alphabetic input with no digits → zero-value phone expression")
        void alphabeticNoDigits_returnsZeroPhone() {
            assertEquals(
                    "({countryCode:0,nationalNumber:0})",
                    ExpressionFormatUtils.formatPhoneExpression("abc")
            );
        }

        @Test
        @DisplayName("mixed text with digits → digits extracted, countryCode 0")
        void mixedTextWithDigits_extractsDigits() {
            // "phone: 555-1234" → digits = "5551234"
            assertEquals(
                    "({countryCode:0,nationalNumber:5551234})",
                    ExpressionFormatUtils.formatPhoneExpression("phone: 555-1234")
            );
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 2. formatPickOneExpression
    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("formatPickOneExpression")
    class FormatPickOneExpressionTests {

        private final List<String> redBlue = List.of("Red", "Blue");
        private final List<String> redBlueGreen = List.of("Red", "Blue", "Green");

        @Test
        @DisplayName("null fieldValue with options → first option as default")
        void nullValue_withOptions_returnsFirstOption() {
            assertEquals("\"Red\"", ExpressionFormatUtils.formatPickOneExpression(null, redBlue));
        }

        @Test
        @DisplayName("empty fieldValue with options → first option as default")
        void emptyValue_withOptions_returnsFirstOption() {
            assertEquals("\"Red\"", ExpressionFormatUtils.formatPickOneExpression("", redBlue));
        }

        @Test
        @DisplayName("null fieldValue with null options → empty quoted string")
        void nullValue_withNullOptions_returnsEmptyQuoted() {
            assertEquals("\"\"", ExpressionFormatUtils.formatPickOneExpression(null, null));
        }

        @Test
        @DisplayName("null fieldValue with empty options list → empty quoted string")
        void nullValue_withEmptyOptions_returnsEmptyQuoted() {
            assertEquals("\"\"", ExpressionFormatUtils.formatPickOneExpression(null, new ArrayList<>()));
        }

        @Test
        @DisplayName("exact match in options → quoted matched value")
        void exactMatch_returnsQuotedMatch() {
            assertEquals("\"Red\"", ExpressionFormatUtils.formatPickOneExpression("Red", redBlueGreen));
        }

        @Test
        @DisplayName("case-insensitive match → original option casing returned")
        void caseInsensitiveMatch_returnsOriginalCase() {
            // "red" should match "Red" and return "Red" (original case)
            assertEquals("\"Red\"", ExpressionFormatUtils.formatPickOneExpression("red", redBlueGreen));
        }

        @Test
        @DisplayName("value not in options → first option as default")
        void valueNotInOptions_returnsFirstOption() {
            assertEquals("\"Red\"", ExpressionFormatUtils.formatPickOneExpression("Yellow", redBlueGreen));
        }

        @Test
        @DisplayName("value already quoted → strips quotes, matches, returns quoted")
        void alreadyQuotedValue_stripsAndMatches() {
            assertEquals("\"Red\"", ExpressionFormatUtils.formatPickOneExpression("\"Red\"", redBlue));
        }

        @Test
        @DisplayName("valid value with null options → value used as-is (no validation)")
        void validValue_withNullOptions_usedAsIs() {
            assertEquals("\"Blue\"", ExpressionFormatUtils.formatPickOneExpression("Blue", null));
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 3. findMatchingOption
    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("findMatchingOption")
    class FindMatchingOptionTests {

        private final List<String> options = List.of("Red", "Blue", "Green");

        @Test
        @DisplayName("null value → null")
        void nullValue_returnsNull() {
            assertNull(ExpressionFormatUtils.findMatchingOption(null, options));
        }

        @Test
        @DisplayName("null options → null")
        void nullOptions_returnsNull() {
            assertNull(ExpressionFormatUtils.findMatchingOption("Red", null));
        }

        @Test
        @DisplayName("exact match → correct option returned")
        void exactMatch_returnsOption() {
            assertEquals("Red", ExpressionFormatUtils.findMatchingOption("Red", options));
        }

        @Test
        @DisplayName("case-insensitive match → original-cased option returned")
        void caseInsensitiveMatch_returnsOriginalCase() {
            assertEquals("Red", ExpressionFormatUtils.findMatchingOption("red", options));
        }

        @Test
        @DisplayName("no match in options → null")
        void noMatch_returnsNull() {
            assertNull(ExpressionFormatUtils.findMatchingOption("Yellow", options));
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 4. formatPickListExpression (no-arg overload — no validation)
    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("formatPickListExpression (no options)")
    class FormatPickListExpressionNoArgsTests {

        @Test
        @DisplayName("null → empty array")
        void nullValue_returnsEmptyArray() {
            assertEquals("[]", ExpressionFormatUtils.formatPickListExpression(null));
        }

        @Test
        @DisplayName("empty string → empty array")
        void emptyString_returnsEmptyArray() {
            assertEquals("[]", ExpressionFormatUtils.formatPickListExpression(""));
        }

        @Test
        @DisplayName("CSV string → JSON array of quoted values")
        void csvString_returnsJsonArray() {
            assertEquals("[\"Red\",\"Blue\"]", ExpressionFormatUtils.formatPickListExpression("Red,Blue"));
        }

        @Test
        @DisplayName("already-array string → parsed and re-emitted as JSON array")
        void alreadyArrayString_returnedNormalized() {
            assertEquals(
                    "[\"Red\",\"Blue\"]",
                    ExpressionFormatUtils.formatPickListExpression("[\"Red\",\"Blue\"]")
            );
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 5. formatPickListExpression (with options — validation active)
    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("formatPickListExpression (with options)")
    class FormatPickListExpressionWithOptionsTests {

        private final List<String> redBlueGreen = List.of("Red", "Blue", "Green");

        @Test
        @DisplayName("null → empty array regardless of options")
        void nullValue_returnsEmptyArray() {
            assertEquals("[]", ExpressionFormatUtils.formatPickListExpression(null, redBlueGreen));
        }

        @Test
        @DisplayName("empty string → empty array regardless of options")
        void emptyString_returnsEmptyArray() {
            assertEquals("[]", ExpressionFormatUtils.formatPickListExpression("", redBlueGreen));
        }

        @Test
        @DisplayName("array-format input, all valid → validated array returned")
        void arrayFormat_allValid_returnsValidatedArray() {
            assertEquals(
                    "[\"Red\",\"Blue\"]",
                    ExpressionFormatUtils.formatPickListExpression("[\"Red\",\"Blue\"]", redBlueGreen)
            );
        }

        @Test
        @DisplayName("CSV format, all valid → validated array returned")
        void csvFormat_allValid_returnsValidatedArray() {
            assertEquals(
                    "[\"Red\",\"Blue\"]",
                    ExpressionFormatUtils.formatPickListExpression("Red,Blue", redBlueGreen)
            );
        }

        @Test
        @DisplayName("CSV with surrounding spaces → trimmed and validated")
        void csvWithSpaces_trimmedAndValidated() {
            assertEquals(
                    "[\"Red\",\"Blue\"]",
                    ExpressionFormatUtils.formatPickListExpression("Red, Blue", redBlueGreen)
            );
        }

        @Test
        @DisplayName("all values invalid → first option used as default")
        void allValuesInvalid_returnsFirstOptionDefault() {
            assertEquals(
                    "[\"Red\"]",
                    ExpressionFormatUtils.formatPickListExpression("Yellow,Purple", redBlueGreen)
            );
        }

        @Test
        @DisplayName("mixed valid/invalid values → only valid values kept")
        void mixedValues_invalidFiltered() {
            assertEquals(
                    "[\"Red\"]",
                    ExpressionFormatUtils.formatPickListExpression("Red,Yellow", redBlueGreen)
            );
        }

        @Test
        @DisplayName("no options provided (empty list) → values passed through without validation")
        void emptyOptions_valuesPassedThrough() {
            assertEquals(
                    "[\"Red\",\"Blue\"]",
                    ExpressionFormatUtils.formatPickListExpression("Red,Blue", new ArrayList<>())
            );
        }

        @Test
        @DisplayName("single value, no options → single-element array")
        void singleValueNoOptions_returnsSingleElementArray() {
            assertEquals(
                    "[\"single\"]",
                    ExpressionFormatUtils.formatPickListExpression("single", new ArrayList<>())
            );
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 6. formatListExpression(Object)
    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("formatListExpression(Object)")
    class FormatListExpressionTests {

        @Test
        @DisplayName("null → empty list expression")
        void nullValue_returnsEmptyListExpression() {
            assertEquals("([])", ExpressionFormatUtils.formatListExpression(null));
        }

        @Test
        @DisplayName("phone JSON array → returned as-is (no wrapping)")
        void phoneJsonArray_returnedAsIs() {
            String input = "[{\"countryCode\":1,\"nationalNumber\":2125551234}]";
            assertEquals(input, ExpressionFormatUtils.formatListExpression(input));
        }

        @Test
        @DisplayName("email JSON array → returned as-is (no wrapping)")
        void emailJsonArray_returnedAsIs() {
            String input = "[\"sample1@example.com\",\"sample2@example.com\"]";
            assertEquals(input, ExpressionFormatUtils.formatListExpression(input));
        }

        @Test
        @DisplayName("nested array (List of Checkboxes) → returned as-is (no wrapping)")
        void nestedArray_returnedAsIs() {
            String input = "[[\"Option1\",\"Option2\"],[\"Option3\"]]";
            assertEquals(input, ExpressionFormatUtils.formatListExpression(input));
        }

        @Test
        @DisplayName("regular JSON array → wrapped with parentheses")
        void regularJsonArray_wrappedWithParens() {
            assertEquals(
                    "([\"a\",\"b\",\"c\"])",
                    ExpressionFormatUtils.formatListExpression("[\"a\",\"b\",\"c\"]")
            );
        }

        @Test
        @DisplayName("comma-separated string → each element quoted, wrapped in list expression")
        void commaSeparated_returnsListExpression() {
            assertEquals(
                    "([\"apple\",\"banana\",\"cherry\"])",
                    ExpressionFormatUtils.formatListExpression("apple,banana,cherry")
            );
        }

        @Test
        @DisplayName("single value → single-element list expression")
        void singleValue_returnsSingleElementListExpression() {
            assertEquals(
                    "([\"singleValue\"])",
                    ExpressionFormatUtils.formatListExpression("singleValue")
            );
        }

        @Test
        @DisplayName("phone list in expression format → converted to JSON array list expression")
        void phoneListExpression_convertedToJsonArrayListExpression() {
            String input = "({countryCode:1,nationalNumber:2345678901}),({countryCode:91,nationalNumber:9876543210})";
            String expected = "([{\"countryCode\":1,\"nationalNumber\":2345678901},{\"countryCode\":91,\"nationalNumber\":9876543210}])";
            assertEquals(expected, ExpressionFormatUtils.formatListExpression(input));
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 7. formatListExpressionFromValues(List<String>)
    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("formatListExpressionFromValues")
    class FormatListExpressionFromValuesTests {

        @Test
        @DisplayName("null list → empty list expression")
        void nullList_returnsEmptyListExpression() {
            assertEquals("([])", ExpressionFormatUtils.formatListExpressionFromValues(null));
        }

        @Test
        @DisplayName("empty list → empty list expression")
        void emptyList_returnsEmptyListExpression() {
            assertEquals("([])", ExpressionFormatUtils.formatListExpressionFromValues(new ArrayList<>()));
        }

        @Test
        @DisplayName("list of plain strings → quoted list expression")
        void plainStringList_returnsQuotedListExpression() {
            assertEquals(
                    "([\"apple\",\"banana\"])",
                    ExpressionFormatUtils.formatListExpressionFromValues(List.of("apple", "banana"))
            );
        }

        @Test
        @DisplayName("list of phone expression values → phone list detected and converted to JSON array")
        void phoneExpressionList_convertedToJsonPhoneArray() {
            // The list contains a single element which is the concatenated phone expression string
            // that the production code joins with ',' when allPhones=true
            List<String> phones = List.of(
                    "({countryCode:1,nationalNumber:123}),({countryCode:91,nationalNumber:456})"
            );
            String result = ExpressionFormatUtils.formatListExpressionFromValues(phones);

            // Result must be a phone list expression wrapping a JSON array
            assertTrue(result.startsWith("(["), "Expected phone list expression to start with '(['");
            assertTrue(result.endsWith("])"), "Expected phone list expression to end with '])'");
            assertTrue(result.contains("\"countryCode\""), "Expected JSON key countryCode in output");
            assertTrue(result.contains("\"nationalNumber\""), "Expected JSON key nationalNumber in output");
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 8. escapeQuotes
    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("escapeQuotes")
    class EscapeQuotesTests {

        @Test
        @DisplayName("null → empty string")
        void nullValue_returnsEmptyString() {
            assertEquals("", ExpressionFormatUtils.escapeQuotes(null));
        }

        @Test
        @DisplayName("empty string → empty string")
        void emptyString_returnsEmptyString() {
            assertEquals("", ExpressionFormatUtils.escapeQuotes(""));
        }

        @Test
        @DisplayName("string with no quotes → unchanged")
        void stringWithNoQuotes_returnsUnchanged() {
            assertEquals("hello", ExpressionFormatUtils.escapeQuotes("hello"));
        }

        @Test
        @DisplayName("string with embedded double quotes → quotes escaped with backslash")
        void stringWithDoubleQuotes_quotesEscaped() {
            // "say \"hello\"" → say \"hello\" (escaped)
            assertEquals("say \\\"hello\\\"", ExpressionFormatUtils.escapeQuotes("say \"hello\""));
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 9. formatDateTimeExpression
    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("formatDateTimeExpression")
    class FormatDateTimeExpressionTests {

        @Test
        @DisplayName("null fieldValue → empty string")
        void nullFieldValue_returnsEmptyString() {
            assertEquals(
                    "",
                    ExpressionFormatUtils.formatDateTimeExpression(null, "DateTime", null)
            );
        }

        @Test
        @DisplayName("empty string fieldValue → empty string")
        void emptyFieldValue_returnsEmptyString() {
            assertEquals(
                    "",
                    ExpressionFormatUtils.formatDateTimeExpression("", "DateTime", null)
            );
        }

        @Test
        @DisplayName("whitespace-only fieldValue → empty string")
        void whitespaceOnlyFieldValue_returnsEmptyString() {
            assertEquals(
                    "",
                    ExpressionFormatUtils.formatDateTimeExpression("   ", "DateTime", null)
            );
        }

        @Test
        @DisplayName("valid DateTime string with explicit UTC timezone → non-empty numeric epoch string")
        void validDateTime_utcTimezone_returnsEpochString() {
            Map<String, Object> options = new HashMap<>();
            options.put("KristaTimeZone", "UTC");

            String result = ExpressionFormatUtils.formatDateTimeExpression(
                    "15-02-2026 10:00:00", "DateTime", options
            );

            assertFalse(result.isEmpty(), "Expected non-empty epoch string for valid DateTime");
            // Must be parseable as a long (epoch millis)
            assertDoesNotThrow(
                    () -> Long.parseLong(result),
                    "Expected result to be a parseable long epoch value, got: " + result
            );
        }

        @Test
        @DisplayName("valid DateTime string with null optionsSettings → uses system default timezone, returns epoch")
        void validDateTime_nullOptions_usesSystemDefaultReturnsEpoch() {
            String result = ExpressionFormatUtils.formatDateTimeExpression(
                    "15-02-2026 10:00:00", "DateTime", null
            );

            assertFalse(result.isEmpty(), "Expected non-empty epoch string when optionsSettings is null");
            assertDoesNotThrow(
                    () -> Long.parseLong(result),
                    "Expected result to be a parseable long epoch value, got: " + result
            );
        }

        @Test
        @DisplayName("invalid date string → empty string (parse failure → graceful return)")
        void invalidDateString_returnsEmptyString() {
            assertEquals(
                    "",
                    ExpressionFormatUtils.formatDateTimeExpression("not-a-date", "DateTime", null)
            );
        }

        @Test
        @DisplayName("valid DateTime with UTC → epoch value is positive and reasonable (after year 2000)")
        void validDateTime_epochIsReasonable() {
            Map<String, Object> options = new HashMap<>();
            options.put("KristaTimeZone", "UTC");

            String result = ExpressionFormatUtils.formatDateTimeExpression(
                    "15-02-2026 10:00:00", "DateTime", options
            );

            long epoch = Long.parseLong(result);
            // Epoch millis for 2000-01-01 00:00:00 UTC = 946684800000
            assertTrue(epoch > 946684800000L, "Epoch should be after year 2000, got: " + epoch);
        }
    }
}
