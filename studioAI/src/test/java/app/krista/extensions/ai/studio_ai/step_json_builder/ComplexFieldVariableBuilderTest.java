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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link ComplexFieldVariableBuilder}.
 *
 * <p>Covers {@code buildListVariable} and {@code buildMultiFieldVariable} for:
 * simple inner types, inner types with defaultValues, MultiField subfield structures,
 * List of MultiField, and basic edge cases.</p>
 *
 * <p>No LLM calls, no containers — all assertions operate on the returned
 * {@code Map<String, Object>} directly. EntityService-dependent paths are out of scope
 * for these tests (null service → empty attributes is tested explicitly).</p>
 */
@DisplayName("ComplexFieldVariableBuilder")
class ComplexFieldVariableBuilderTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(ComplexFieldVariableBuilderTest.class);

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
    private Map<String, Object> innerField(Map<String, Object> result) {
        return (Map<String, Object>) attributes(result).get("field");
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
    // Group 1 — buildListVariable: simple inner types
    // =========================================================================

    @Nested
    @DisplayName("buildListVariable — simple inner types")
    class BuildListVariableSimple {

        @Test
        @DisplayName("List of Text should have fieldType com.krista.fields.List and inner Text field")
        void shouldBuildListOfText() {
            // Given
            Map<String, Object> options = new HashMap<>();
            options.put("dataType", "Text");

            // When
            Map<String, Object> result = ComplexFieldVariableBuilder.buildListVariable(
                    "Tags", options, true, null);

            // Then
            assertNotNull(result, "List of Text result must not be null");
            assertEquals("Tags", result.get("label"));
            assertNotNull(result.get("localId"), "localId must be present");
            assertEquals(false, result.get("readOnly"));
            assertEquals(false, result.get("hidden"));

            Map<String, Object> fieldNode = field(result);
            assertNotNull(fieldNode, "field must be present");
            assertEquals("com.krista.fields.List", fieldNode.get("fieldType"),
                    "outer fieldType must be com.krista.fields.List");

            Map<String, Object> innerFieldNode = innerField(result);
            assertNotNull(innerFieldNode, "attributes.field (inner field) must be present");
            assertEquals("com.krista.fields.Text", innerFieldNode.get("fieldType"),
                    "inner field must have fieldType com.krista.fields.Text");
        }

        @Test
        @DisplayName("List of Number should have inner Number field")
        void shouldBuildListOfNumber() {
            Map<String, Object> options = new HashMap<>();
            options.put("dataType", "Number");

            Map<String, Object> result = ComplexFieldVariableBuilder.buildListVariable(
                    "Scores", options, true, null);

            assertNotNull(result);
            assertEquals("com.krista.fields.List", field(result).get("fieldType"));
            assertEquals("com.krista.fields.Number", innerField(result).get("fieldType"),
                    "inner field must have fieldType com.krista.fields.Number");
        }

        @Test
        @DisplayName("List of Email should have inner Email field")
        void shouldBuildListOfEmail() {
            Map<String, Object> options = new HashMap<>();
            options.put("dataType", "Email");

            Map<String, Object> result = ComplexFieldVariableBuilder.buildListVariable(
                    "Contacts", options, false, null);

            assertNotNull(result);
            assertEquals("com.krista.fields.Email", innerField(result).get("fieldType"),
                    "inner field must have fieldType com.krista.fields.Email");
        }

        @Test
        @DisplayName("isRequired=false should set outer field.options.required.value=false")
        void shouldSetRequiredFalseOnOuterField() {
            Map<String, Object> options = new HashMap<>();
            options.put("dataType", "Text");

            Map<String, Object> result = ComplexFieldVariableBuilder.buildListVariable(
                    "OptionalList", options, false, null);

            assertNotNull(result);
            Map<String, Object> req = required(result);
            assertNotNull(req);
            assertEquals(Boolean.FALSE, req.get("value"),
                    "outer field required.value must be false when isRequired=false");
        }
    }

    // =========================================================================
    // Group 2 — buildListVariable: with defaultValue
    // =========================================================================

    @Nested
    @DisplayName("buildListVariable — with defaultValue")
    class BuildListVariableWithDefaultValue {

        @Test
        @DisplayName("List of Text with defaultValue ['red','blue'] should set array expression")
        void shouldApplyTextListDefaultValue() {
            // Given
            Map<String, Object> options = new HashMap<>();
            options.put("dataType", "Text");
            FieldProperties props = FieldProperties.withDefaultValue(List.of("red", "blue"));

            // When
            Map<String, Object> result = ComplexFieldVariableBuilder.buildListVariable(
                    "Colors", options, true, props);

            // Then
            assertNotNull(result);
            Object rootDefaultValue = result.get("defaultValue");
            assertNotNull(rootDefaultValue, "Root defaultValue must be set from FieldProperties");
            @SuppressWarnings("unchecked")
            Map<String, Object> dvExpr = (Map<String, Object>) rootDefaultValue;
            String expression = (String) dvExpr.get("expression");
            assertNotNull(expression, "defaultValue expression must not be null");
            assertTrue(expression.startsWith("["),
                    "List defaultValue expression must start with [");
            assertTrue(expression.contains("\"red\""),
                    "List defaultValue expression must contain 'red'");
            assertTrue(expression.contains("\"blue\""),
                    "List defaultValue expression must contain 'blue'");
        }

        @Test
        @DisplayName("List of Number with defaultValue [1,2,3] should set numeric array expression")
        void shouldApplyNumberListDefaultValue() {
            // Given
            Map<String, Object> options = new HashMap<>();
            options.put("dataType", "Number");
            FieldProperties props = FieldProperties.withDefaultValue(List.of(1.0, 2.0, 3.0));

            // When
            Map<String, Object> result = ComplexFieldVariableBuilder.buildListVariable(
                    "Quantities", options, true, props);

            // Then
            assertNotNull(result);
            Object rootDefaultValue = result.get("defaultValue");
            assertNotNull(rootDefaultValue, "Root defaultValue must be set");
            @SuppressWarnings("unchecked")
            Map<String, Object> dvExpr = (Map<String, Object>) rootDefaultValue;
            String expression = (String) dvExpr.get("expression");
            assertNotNull(expression);
            assertTrue(expression.startsWith("["),
                    "Number list expression must start with [");
        }
    }

    // =========================================================================
    // Group 3 — buildMultiFieldVariable: basic structure
    // =========================================================================

    @Nested
    @DisplayName("buildMultiFieldVariable — basic structure")
    class BuildMultiFieldVariableBasic {

        @Test
        @DisplayName("MultiField with Name(Text) and Age(Number) should have correct fieldType and two subfields")
        void shouldBuildMultiFieldWithTwoSubfields() {
            // Given
            Map<String, Object> nameField = new HashMap<>();
            nameField.put("name", "Name");
            nameField.put("dataType", "Text");

            Map<String, Object> ageField = new HashMap<>();
            ageField.put("name", "Age");
            ageField.put("dataType", "Number");

            Map<String, Object> options = new HashMap<>();
            options.put("fields", List.of(nameField, ageField));

            // When
            Map<String, Object> result = ComplexFieldVariableBuilder.buildMultiFieldVariable(
                    "PersonInfo", options, true, null);

            // Then
            assertNotNull(result, "MultiField result must not be null");
            assertEquals("PersonInfo", result.get("label"));

            Map<String, Object> fieldNode = field(result);
            assertNotNull(fieldNode);
            assertEquals("com.krista.fields.MultiField", fieldNode.get("fieldType"),
                    "outer fieldType must be com.krista.fields.MultiField");

            Map<String, Object> attrs = attributes(result);
            assertNotNull(attrs);
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> fieldsArray = (List<Map<String, Object>>) attrs.get("fields");
            assertNotNull(fieldsArray, "attributes.fields must be present");
            assertEquals(2, fieldsArray.size(), "Must have exactly 2 named subfields");

            // Verify Name subfield
            Map<String, Object> nameSubfield = fieldsArray.stream()
                    .filter(f -> "Name".equals(f.get("name")))
                    .findFirst()
                    .orElse(null);
            assertNotNull(nameSubfield, "Name subfield must be present");
            assertEquals("NamedField", nameSubfield.get("type"),
                    "Subfield must have type=NamedField");
            assertEquals("com.krista.fields.Text", nameSubfield.get("fieldType"),
                    "Name subfield must map to com.krista.fields.Text");

            // Verify Age subfield
            Map<String, Object> ageSubfield = fieldsArray.stream()
                    .filter(f -> "Age".equals(f.get("name")))
                    .findFirst()
                    .orElse(null);
            assertNotNull(ageSubfield, "Age subfield must be present");
            assertEquals("com.krista.fields.Number", ageSubfield.get("fieldType"),
                    "Age subfield must map to com.krista.fields.Number");
        }

        @Test
        @DisplayName("isRequired=true should set outer field.options.required.value=true")
        void shouldSetRequiredTrueOnMultiField() {
            Map<String, Object> subField = new HashMap<>();
            subField.put("name", "Title");
            subField.put("dataType", "Text");
            Map<String, Object> options = new HashMap<>();
            options.put("fields", List.of(subField));

            Map<String, Object> result = ComplexFieldVariableBuilder.buildMultiFieldVariable(
                    "Record", options, true, null);

            assertNotNull(result);
            Map<String, Object> req = required(result);
            assertNotNull(req);
            assertEquals(Boolean.TRUE, req.get("value"),
                    "required.value must be true when isRequired=true");
        }
    }

    // =========================================================================
    // Group 4 — buildMultiFieldVariable: with defaultValue
    // =========================================================================

    @Nested
    @DisplayName("buildMultiFieldVariable — with defaultValue")
    class BuildMultiFieldVariableWithDefaultValue {

        @Test
        @DisplayName("MultiField with defaultValue {Name:'John', Age:25} should set parenthesised JSON expression")
        void shouldApplyMultiFieldDefaultValue() {
            // Given
            Map<String, Object> nameField = new HashMap<>();
            nameField.put("name", "Name");
            nameField.put("dataType", "Text");

            Map<String, Object> ageField = new HashMap<>();
            ageField.put("name", "Age");
            ageField.put("dataType", "Number");

            Map<String, Object> options = new HashMap<>();
            options.put("fields", List.of(nameField, ageField));

            Map<String, Object> defaultVal = new HashMap<>();
            defaultVal.put("Name", "John");
            defaultVal.put("Age", 25.0);

            FieldProperties props = FieldProperties.withDefaultValue(defaultVal);

            // When
            Map<String, Object> result = ComplexFieldVariableBuilder.buildMultiFieldVariable(
                    "PersonInfo", options, true, props);

            // Then
            assertNotNull(result);
            Object rootDefaultValue = result.get("defaultValue");
            assertNotNull(rootDefaultValue, "Root defaultValue must be set");
            @SuppressWarnings("unchecked")
            Map<String, Object> dvExpr = (Map<String, Object>) rootDefaultValue;
            String expression = (String) dvExpr.get("expression");
            assertNotNull(expression);
            assertTrue(expression.startsWith("("),
                    "MultiField defaultValue expression must start with (");
            assertTrue(expression.endsWith(")"),
                    "MultiField defaultValue expression must end with )");
            assertTrue(expression.contains("\"Name\""),
                    "Expression must contain Name key");
            assertTrue(expression.contains("\"John\""),
                    "Expression must contain John value");
        }
    }

    // =========================================================================
    // Group 5 — buildListVariable: List of MultiField
    // =========================================================================

    @Nested
    @DisplayName("buildListVariable — List of MultiField")
    class BuildListOfMultiField {

        @Test
        @DisplayName("List of MultiField should have inner MultiField with fields array")
        void shouldBuildListOfMultiField() {
            // Given
            Map<String, Object> nameField = new HashMap<>();
            nameField.put("name", "Name");
            nameField.put("dataType", "Text");

            Map<String, Object> innerOptions = new HashMap<>();
            innerOptions.put("fields", List.of(nameField));

            Map<String, Object> options = new HashMap<>();
            options.put("dataType", "MultiField");
            options.put("options", innerOptions);

            // When
            Map<String, Object> result = ComplexFieldVariableBuilder.buildListVariable(
                    "People", options, true, null);

            // Then
            assertNotNull(result, "List of MultiField result must not be null");
            assertEquals("com.krista.fields.List", field(result).get("fieldType"),
                    "Outer fieldType must be com.krista.fields.List");

            Map<String, Object> inner = innerField(result);
            assertNotNull(inner, "Inner field must be present in attributes");
            assertEquals("com.krista.fields.MultiField", inner.get("fieldType"),
                    "Inner field must be com.krista.fields.MultiField");

            @SuppressWarnings("unchecked")
            Map<String, Object> innerAttrs = (Map<String, Object>) inner.get("attributes");
            assertNotNull(innerAttrs, "Inner MultiField must have attributes");
            assertNotNull(innerAttrs.get("fields"),
                    "Inner MultiField attributes must contain fields array");
        }
    }

    // =========================================================================
    // Group 6 — Edge cases
    // =========================================================================

    @Nested
    @DisplayName("Edge cases")
    class EdgeCases {

        @Test
        @DisplayName("buildMultiFieldVariable with empty fields array should produce empty fields list")
        void shouldHandleEmptyFieldsArray() {
            Map<String, Object> options = new HashMap<>();
            options.put("fields", new ArrayList<>());

            // Should not throw — empty fields means no subfields
            Map<String, Object> result = ComplexFieldVariableBuilder.buildMultiFieldVariable(
                    "Empty", options, true, null);

            assertNotNull(result, "Empty fields array must not cause null result");
            assertEquals("com.krista.fields.MultiField", field(result).get("fieldType"));

            @SuppressWarnings("unchecked")
            List<Map<String, Object>> fieldsArray = (List<Map<String, Object>>)
                    attributes(result).get("fields");
            assertNotNull(fieldsArray);
            assertTrue(fieldsArray.isEmpty(), "Empty options.fields must produce empty fields array");
        }

        @Test
        @DisplayName("buildListVariable result should have localId starting with FIELD_")
        void listVariableShouldHaveFieldPrefixedLocalId() {
            Map<String, Object> options = new HashMap<>();
            options.put("dataType", "Text");

            Map<String, Object> result = ComplexFieldVariableBuilder.buildListVariable(
                    "Items", options, true, null);

            assertNotNull(result);
            String localId = (String) result.get("localId");
            assertNotNull(localId);
            assertTrue(localId.startsWith("FIELD_"),
                    "localId must start with FIELD_ but was: " + localId);
        }

        @Test
        @DisplayName("buildMultiFieldVariable result should have root-level translations")
        void multiFieldShouldHaveRootTranslations() {
            Map<String, Object> nameField = new HashMap<>();
            nameField.put("name", "Title");
            nameField.put("dataType", "Text");
            Map<String, Object> options = new HashMap<>();
            options.put("fields", List.of(nameField));

            Map<String, Object> result = ComplexFieldVariableBuilder.buildMultiFieldVariable(
                    "Record", options, true, null);

            assertNotNull(result);
            assertNotNull(result.get("translations"),
                    "Result must have root-level translations");
        }

        @Test
        @DisplayName("buildListVariable with null options should default inner type to Text and succeed")
        void shouldDefaultToTextWhenOptionsNull() {
            // When options is null, extractInnerDataType defaults to "Text" — no exception thrown
            Map<String, Object> result = ComplexFieldVariableBuilder.buildListVariable(
                    "Items", null, true, null);

            assertNotNull(result, "Null options must not cause null result — defaults to List of Text");
            assertEquals("com.krista.fields.List", field(result).get("fieldType"),
                    "Outer field must still be com.krista.fields.List");
            Map<String, Object> inner = innerField(result);
            assertNotNull(inner, "Inner field must be present even with null options");
            assertEquals("com.krista.fields.Text", inner.get("fieldType"),
                    "Inner field must default to com.krista.fields.Text when options is null");
        }
    }
}
