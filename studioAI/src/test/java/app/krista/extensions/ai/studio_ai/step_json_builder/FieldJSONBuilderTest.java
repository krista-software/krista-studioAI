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

package app.krista.extensions.ai.studio_ai.step_json_builder;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link FieldJSONBuilder}.
 *
 * <p>Tests cover {@code getNewVariable} — which is the primary method used for step generation.
 * All tests use real KRISTA_FIELD_MAP lookups and produce deterministic JSON maps without
 * any mocks.</p>
 *
 * <p>The result map structure is:
 * <pre>
 * {
 *   "localId": "FIELD_...",
 *   "label": "&lt;variableName&gt;",
 *   "field": {
 *     "fieldType": "com.krista.fields.X",
 *     "attributes": { "visualWidth": "S", ... },
 *     "options": { "required": { "value": true/false }, "nlpHints": {...} },
 *     "translations": {...}
 *   },
 *   "readOnly": false,
 *   "hidden": false,
 *   "displayLabel": "",
 *   "translations": {...}
 * }
 * </pre>
 * </p>
 */
@DisplayName("FieldJSONBuilder")
class FieldJSONBuilderTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(FieldJSONBuilderTest.class);

    // =========================================================================
    // Helpers
    // =========================================================================

    @SuppressWarnings("unchecked")
    private Map<String, Object> field(Map<String, Object> result) {
        return (Map<String, Object>) result.get("field");
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> attributes(Map<String, Object> result) {
        return (Map<String, Object>) field(result).get("attributes");
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> fieldOptions(Map<String, Object> result) {
        return (Map<String, Object>) field(result).get("options");
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> required(Map<String, Object> result) {
        return (Map<String, Object>) fieldOptions(result).get("required");
    }

    // =========================================================================
    // Group 1 — getNewVariable: all simple field types
    // =========================================================================

    @Nested
    @DisplayName("getNewVariable — simple field types")
    class SimpleFieldTypes {

        @Test
        @DisplayName("Text field should map to com.krista.fields.Text")
        void shouldBuildTextField() {
            Map<String, Object> result = FieldJSONBuilder.getNewVariable(
                    "FirstName", "Text", null, true, null);

            assertNotNull(result, "Text field result must not be null");
            assertEquals("FirstName", result.get("label"));
            assertEquals("com.krista.fields.Text", field(result).get("fieldType"));
            assertNotNull(result.get("localId"), "localId must be present");
            assertEquals(false, result.get("readOnly"));
            assertEquals(false, result.get("hidden"));
            assertNotNull(result.get("displayLabel"), "displayLabel must be present");
            assertNotNull(field(result).get("translations"), "translations must be present");
        }

        @Test
        @DisplayName("Number field should map to com.krista.fields.Number")
        void shouldBuildNumberField() {
            Map<String, Object> result = FieldJSONBuilder.getNewVariable(
                    "Age", "Number", null, true, null);

            assertNotNull(result);
            assertEquals("com.krista.fields.Number", field(result).get("fieldType"));
        }

        @Test
        @DisplayName("Email field should map to com.krista.fields.Email")
        void shouldBuildEmailField() {
            Map<String, Object> result = FieldJSONBuilder.getNewVariable(
                    "EmailAddress", "Email", null, true, null);

            assertNotNull(result);
            assertEquals("com.krista.fields.Email", field(result).get("fieldType"));
        }

        @Test
        @DisplayName("Phone field should map to com.krista.fields.Phone")
        void shouldBuildPhoneField() {
            Map<String, Object> result = FieldJSONBuilder.getNewVariable(
                    "PhoneNum", "Phone", null, false, null);

            assertNotNull(result);
            assertEquals("com.krista.fields.Phone", field(result).get("fieldType"));
        }

        @Test
        @DisplayName("Switch field should map to com.krista.fields.Switch")
        void shouldBuildSwitchField() {
            Map<String, Object> result = FieldJSONBuilder.getNewVariable(
                    "IsActive", "Switch", null, true, null);

            assertNotNull(result);
            assertEquals("com.krista.fields.Switch", field(result).get("fieldType"));
        }

        @Test
        @DisplayName("Date field should map to com.krista.fields.Date")
        void shouldBuildDateField() {
            Map<String, Object> result = FieldJSONBuilder.getNewVariable(
                    "BirthDate", "Date", null, true, null);

            assertNotNull(result);
            assertEquals("com.krista.fields.Date", field(result).get("fieldType"));
        }

        @Test
        @DisplayName("Currency field should map to com.krista.fields.Currency")
        void shouldBuildCurrencyField() {
            Map<String, Object> result = FieldJSONBuilder.getNewVariable(
                    "Price", "Currency", null, true, null);

            assertNotNull(result);
            assertEquals("com.krista.fields.Currency", field(result).get("fieldType"));
        }

        @Test
        @DisplayName("Percentage field should map to com.krista.fields.Percentage")
        void shouldBuildPercentageField() {
            Map<String, Object> result = FieldJSONBuilder.getNewVariable(
                    "TaxRate", "Percentage", null, false, null);

            assertNotNull(result);
            assertEquals("com.krista.fields.Percentage", field(result).get("fieldType"));
        }

        @Test
        @DisplayName("Rating field should map to com.krista.fields.Rating")
        void shouldBuildRatingField() {
            Map<String, Object> result = FieldJSONBuilder.getNewVariable(
                    "Stars", "Rating", null, false, null);

            assertNotNull(result);
            assertEquals("com.krista.fields.Rating", field(result).get("fieldType"));
        }

        @Test
        @DisplayName("Paragraph field should map to com.krista.fields.Paragraph")
        void shouldBuildParagraphField() {
            Map<String, Object> result = FieldJSONBuilder.getNewVariable(
                    "Notes", "Paragraph", null, false, null);

            assertNotNull(result);
            assertEquals("com.krista.fields.Paragraph", field(result).get("fieldType"));
        }

        @Test
        @DisplayName("Person field should map to com.krista.fields.Person")
        void shouldBuildPersonField() {
            Map<String, Object> result = FieldJSONBuilder.getNewVariable(
                    "AssignedTo", "Person", null, false, null);

            assertNotNull(result);
            assertEquals("com.krista.fields.Person", field(result).get("fieldType"));
        }

        @Test
        @DisplayName("Identifier field should map to com.krista.fields.Identifier")
        void shouldBuildIdentifierField() {
            Map<String, Object> result = FieldJSONBuilder.getNewVariable(
                    "TrackingId", "Identifier", null, false, null);

            assertNotNull(result);
            assertEquals("com.krista.fields.Identifier", field(result).get("fieldType"));
        }

        @Test
        @DisplayName("PickList should map to com.krista.fields.Checkboxes (same as Checkboxes)")
        void shouldMapPickListToCheckboxes() {
            Map<String, Object> result = FieldJSONBuilder.getNewVariable(
                    "Tags", "PickList", List.of("A", "B"), true, null);

            assertNotNull(result);
            assertEquals("com.krista.fields.Checkboxes", field(result).get("fieldType"),
                    "PickList must map to com.krista.fields.Checkboxes per KRISTA_FIELD_MAP");
        }
    }

    // =========================================================================
    // Group 2 — getNewVariable: isRequired flag
    // =========================================================================

    @Nested
    @DisplayName("getNewVariable — required flag")
    class RequiredFlag {

        @Test
        @DisplayName("isRequired=true should set field.options.required.value = true")
        void shouldSetRequiredTrue() {
            Map<String, Object> result = FieldJSONBuilder.getNewVariable(
                    "Name", "Text", null, true, null);

            assertNotNull(result);
            Map<String, Object> req = required(result);
            assertNotNull(req, "required option must be present");
            assertEquals(Boolean.TRUE, req.get("value"),
                    "required.value must be true when isRequired=true");
            assertEquals("Boolean", req.get("fieldType"));
        }

        @Test
        @DisplayName("isRequired=false should set field.options.required.value = false")
        void shouldSetRequiredFalse() {
            Map<String, Object> result = FieldJSONBuilder.getNewVariable(
                    "Notes", "Text", null, false, null);

            assertNotNull(result);
            Map<String, Object> req = required(result);
            assertNotNull(req);
            assertEquals(Boolean.FALSE, req.get("value"),
                    "required.value must be false when isRequired=false");
        }
    }

    // =========================================================================
    // Group 3 — getNewVariable: with FieldProperties
    // =========================================================================

    @Nested
    @DisplayName("getNewVariable — FieldProperties applied")
    class FieldPropertiesApplied {

        @Test
        @DisplayName("defaultValue should add defaultValue to root and field.options")
        void shouldApplyDefaultValue() {
            FieldProperties props = FieldProperties.withDefaultValue("John");
            Map<String, Object> result = FieldJSONBuilder.getNewVariable(
                    "FirstName", "Text", null, true, props);

            assertNotNull(result);
            // Root-level defaultValue
            assertNotNull(result.get("defaultValue"),
                    "Root-level defaultValue must be set when FieldProperties.defaultValue is provided");
            // field.options.defaultValue
            Map<String, Object> opts = fieldOptions(result);
            assertNotNull(opts.get("defaultValue"),
                    "field.options.defaultValue must be set when FieldProperties.defaultValue is provided");
        }

        @Test
        @DisplayName("synonyms should populate field.options.nlpHints.value")
        void shouldApplySynonyms() {
            FieldProperties props = FieldProperties.builder()
                    .synonyms(List.of("alias1", "alias2"))
                    .build();
            Map<String, Object> result = FieldJSONBuilder.getNewVariable(
                    "Tag", "Text", null, true, props);

            assertNotNull(result);
            Map<String, Object> opts = fieldOptions(result);
            @SuppressWarnings("unchecked")
            Map<String, Object> nlpHints = (Map<String, Object>) opts.get("nlpHints");
            assertNotNull(nlpHints);
            Object nlpValue = nlpHints.get("value");
            assertNotNull(nlpValue, "nlpHints.value must be set when synonyms are provided");
            assertInstanceOf(List.class, nlpValue, "nlpHints.value must be a List");
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> nlpList = (List<Map<String, Object>>) nlpValue;
            assertFalse(nlpList.isEmpty(), "nlpHints.value must not be empty when synonyms provided");
        }

        @Test
        @DisplayName("tooltip should set field.attributes.toolTip")
        void shouldApplyTooltip() {
            FieldProperties props = FieldProperties.builder()
                    .tooltip("Enter your first name")
                    .build();
            Map<String, Object> result = FieldJSONBuilder.getNewVariable(
                    "Name", "Text", null, true, props);

            assertNotNull(result);
            assertEquals("Enter your first name", attributes(result).get("toolTip"),
                    "field.attributes.toolTip must be set from FieldProperties.tooltip");
        }

        @Test
        @DisplayName("visualWidth 'L' should override default 'S' in field.attributes.visualWidth")
        void shouldApplyVisualWidth() {
            FieldProperties props = FieldProperties.builder()
                    .visualWidth("L")
                    .build();
            Map<String, Object> result = FieldJSONBuilder.getNewVariable(
                    "Description", "Text", null, true, props);

            assertNotNull(result);
            assertEquals("L", attributes(result).get("visualWidth"),
                    "visualWidth 'L' must override default 'S'");
        }

        @Test
        @DisplayName("displayLabel should set root-level displayLabel")
        void shouldApplyDisplayLabel() {
            FieldProperties props = FieldProperties.builder()
                    .displayLabel("Full Name")
                    .build();
            Map<String, Object> result = FieldJSONBuilder.getNewVariable(
                    "Name", "Text", null, true, props);

            assertNotNull(result);
            assertEquals("Full Name", result.get("displayLabel"),
                    "Root displayLabel must be set from FieldProperties.displayLabel");
        }

        @Test
        @DisplayName("allowContextLookup should set field.attributes.allowContextLookup")
        void shouldApplyAllowContextLookup() {
            FieldProperties props = FieldProperties.builder()
                    .allowContextLookup(true)
                    .build();
            Map<String, Object> result = FieldJSONBuilder.getNewVariable(
                    "Name", "Text", null, true, props);

            assertNotNull(result);
            assertEquals(Boolean.TRUE, attributes(result).get("allowContextLookup"),
                    "field.attributes.allowContextLookup must be set from FieldProperties");
        }

        @Test
        @DisplayName("custom attributes should merge into field.attributes")
        void shouldApplyCustomAttributes() {
            FieldProperties props = FieldProperties.builder()
                    .attributes(Map.of("maxLength", 100))
                    .build();
            Map<String, Object> result = FieldJSONBuilder.getNewVariable(
                    "Name", "Text", null, true, props);

            assertNotNull(result);
            Object maxLength = attributes(result).get("maxLength");
            assertNotNull(maxLength, "Custom attribute maxLength must be merged into field.attributes");
        }

        @Test
        @DisplayName("Null FieldProperties should not throw and return valid result")
        void shouldHandleNullFieldProps() {
            Map<String, Object> result = FieldJSONBuilder.getNewVariable(
                    "Name", "Text", null, true, null);

            assertNotNull(result, "Null FieldProperties must not cause null result");
            assertEquals("Name", result.get("label"));
        }
    }

    // =========================================================================
    // Group 4 — getNewVariable: type-specific date defaults
    // =========================================================================

    @Nested
    @DisplayName("getNewVariable — Date type defaults")
    class DateTypeDefaults {

        @Test
        @DisplayName("Date field should have includeTimeOfDay=true, allowPast=true, allowToday=true, allowFuture=true")
        void shouldAddDateDefaults() {
            Map<String, Object> result = FieldJSONBuilder.getNewVariable(
                    "StartDate", "Date", null, true, null);

            assertNotNull(result);
            Map<String, Object> attrs = attributes(result);
            assertEquals(Boolean.TRUE, attrs.get("includeTimeOfDay"),
                    "Date field must have includeTimeOfDay=true");
            assertEquals(Boolean.TRUE, attrs.get("allowPast"),
                    "Date field must have allowPast=true");
            assertEquals(Boolean.TRUE, attrs.get("allowToday"),
                    "Date field must have allowToday=true");
            assertEquals(Boolean.TRUE, attrs.get("allowFuture"),
                    "Date field must have allowFuture=true");
        }

        @Test
        @DisplayName("DateRange field should have allowPast=true, allowToday=true, allowFuture=true, defaultTimeSpan=1")
        void shouldAddDateRangeDefaults() {
            Map<String, Object> result = FieldJSONBuilder.getNewVariable(
                    "EventPeriod", "DateRange", null, true, null);

            assertNotNull(result);
            Map<String, Object> attrs = attributes(result);
            assertEquals(Boolean.TRUE, attrs.get("allowPast"),
                    "DateRange field must have allowPast=true");
            assertEquals(Boolean.TRUE, attrs.get("allowToday"),
                    "DateRange field must have allowToday=true");
            assertEquals(Boolean.TRUE, attrs.get("allowFuture"),
                    "DateRange field must have allowFuture=true");
            // defaultTimeSpan is stored as Number (Double) by Gson
            Object defaultTimeSpan = attrs.get("defaultTimeSpan");
            assertNotNull(defaultTimeSpan, "DateRange field must have defaultTimeSpan");
        }

        @Test
        @DisplayName("DateTimeRange field should have allowPast=true, allowFuture=true, defaultTimeSpan=1")
        void shouldAddDateTimeRangeDefaults() {
            Map<String, Object> result = FieldJSONBuilder.getNewVariable(
                    "ReservationPeriod", "DateTimeRange", null, true, null);

            assertNotNull(result);
            Map<String, Object> attrs = attributes(result);
            assertEquals(Boolean.TRUE, attrs.get("allowPast"),
                    "DateTimeRange field must have allowPast=true");
            assertEquals(Boolean.TRUE, attrs.get("allowFuture"),
                    "DateTimeRange field must have allowFuture=true");
            assertNotNull(attrs.get("defaultTimeSpan"),
                    "DateTimeRange field must have defaultTimeSpan");
            // DateTimeRange does NOT have allowToday
            assertNull(attrs.get("includeTimeOfDay"),
                    "DateTimeRange must not have includeTimeOfDay");
        }

        @Test
        @DisplayName("Text field must NOT have date defaults")
        void shouldNotAddDateDefaultsToTextField() {
            Map<String, Object> result = FieldJSONBuilder.getNewVariable(
                    "Name", "Text", null, true, null);

            assertNotNull(result);
            Map<String, Object> attrs = attributes(result);
            assertNull(attrs.get("includeTimeOfDay"),
                    "Text field must not have includeTimeOfDay");
            assertNull(attrs.get("allowPast"),
                    "Text field must not have allowPast");
            assertNull(attrs.get("allowFuture"),
                    "Text field must not have allowFuture");
        }

        @Test
        @DisplayName("Number field must NOT have date defaults")
        void shouldNotAddDateDefaultsToNumberField() {
            Map<String, Object> result = FieldJSONBuilder.getNewVariable(
                    "Amount", "Number", null, true, null);

            assertNotNull(result);
            Map<String, Object> attrs = attributes(result);
            assertNull(attrs.get("allowPast"), "Number field must not have allowPast");
            assertNull(attrs.get("allowToday"), "Number field must not have allowToday");
        }
    }

    // =========================================================================
    // Group 5 — getNewVariable: PickOne/Checkboxes/PickList options
    // =========================================================================

    @Nested
    @DisplayName("getNewVariable — picker options")
    class PickerOptions {

        @Test
        @DisplayName("PickOne with options list should set field.attributes.options array")
        void shouldSetPickOneOptions() {
            List<String> options = List.of("Yes", "No");
            Map<String, Object> result = FieldJSONBuilder.getNewVariable(
                    "Approved", "PickOne", options, true, null);

            assertNotNull(result);
            Map<String, Object> attrs = attributes(result);
            Object fieldOptions = attrs.get("options");
            assertNotNull(fieldOptions, "PickOne attributes.options must be set");
            assertInstanceOf(List.class, fieldOptions);
            @SuppressWarnings("unchecked")
            List<String> optionsList = (List<String>) fieldOptions;
            assertTrue(optionsList.contains("Yes"), "options must contain 'Yes'");
            assertTrue(optionsList.contains("No"), "options must contain 'No'");
        }

        @Test
        @DisplayName("Checkboxes with options list should set field.attributes.options array")
        void shouldSetCheckboxesOptions() {
            List<String> options = List.of("A", "B", "C");
            Map<String, Object> result = FieldJSONBuilder.getNewVariable(
                    "Categories", "Checkboxes", options, false, null);

            assertNotNull(result);
            assertEquals("com.krista.fields.Checkboxes", field(result).get("fieldType"));
            Object fieldOptions = attributes(result).get("options");
            assertNotNull(fieldOptions, "Checkboxes attributes.options must be set");
            @SuppressWarnings("unchecked")
            List<String> optionsList = (List<String>) fieldOptions;
            assertEquals(3, optionsList.size());
        }

        @Test
        @DisplayName("Null options for non-picker type should not throw")
        void shouldHandleNullOptionsForNonPickerType() {
            Map<String, Object> result = FieldJSONBuilder.getNewVariable(
                    "Notes", "Text", null, true, null);

            assertNotNull(result, "Null options for Text type must not throw");
        }
    }

    // =========================================================================
    // Group 6 — getNewVariable: edge cases
    // =========================================================================

    @Nested
    @DisplayName("getNewVariable — edge cases")
    class EdgeCases {

        @Test
        @DisplayName("Null variableType should return null (KRISTA_FIELD_MAP.get(null) throws NPE)")
        void shouldReturnNullForNullVariableType() {
            // KRISTA_FIELD_MAP is Map.ofEntries which throws NPE on null key —
            // FieldJSONBuilder catches the exception and returns null
            Map<String, Object> result = FieldJSONBuilder.getNewVariable(
                    "Name", null, null, true, null);

            assertNull(result, "Null variableType must return null result");
        }

        @Test
        @DisplayName("Unknown variableType should return null")
        void shouldReturnNullForUnknownVariableType() {
            Map<String, Object> result = FieldJSONBuilder.getNewVariable(
                    "Name", "UnknownFieldType99", null, true, null);

            assertNull(result, "Unknown variableType must return null result");
        }

        @Test
        @DisplayName("localId should start with 'FIELD_' prefix")
        void localIdShouldHaveFieldPrefix() {
            Map<String, Object> result = FieldJSONBuilder.getNewVariable(
                    "Name", "Text", null, true, null);

            assertNotNull(result);
            String localId = (String) result.get("localId");
            assertNotNull(localId);
            assertTrue(localId.startsWith("FIELD_"),
                    "localId must start with 'FIELD_' but was: " + localId);
        }

        @Test
        @DisplayName("Each call should generate a unique localId")
        void shouldGenerateUniqueLocalIds() {
            Map<String, Object> r1 = FieldJSONBuilder.getNewVariable("A", "Text", null, true, null);
            Map<String, Object> r2 = FieldJSONBuilder.getNewVariable("A", "Text", null, true, null);

            assertNotNull(r1);
            assertNotNull(r2);
            assertNotEquals(r1.get("localId"), r2.get("localId"),
                    "Each call must generate a distinct localId");
        }
    }
}
