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

import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link FieldProperties} and its inner {@link FieldProperties.Builder}.
 *
 * <p>All properties are optional — null values must not affect unrelated properties.
 * Builder method contracts verified include type coercion (synonyms from non-List ignored,
 * allowContextLookup from String, visualWidth normalisation and validation).</p>
 */
@DisplayName("FieldProperties")
class FieldPropertiesTest {

    // =========================================================================
    // Group 1 — Builder creates properties with all fields
    // =========================================================================

    @Nested
    @DisplayName("Builder — full property set")
    class FullPropertySet {

        @Test
        @DisplayName("Should store every builder field when all are provided")
        void shouldStoreAllBuilderFields() {
            // Given
            Object defaultValue = "hello";
            List<String> synonyms = List.of("hi", "hey");
            String tooltip = "Enter your name";
            String displayLabel = "Full Name";
            Map<String, Object> attrs = Map.of("maxLength", 100);

            // When
            FieldProperties props = FieldProperties.builder()
                    .defaultValue(defaultValue)
                    .synonyms(synonyms)
                    .tooltip(tooltip)
                    .visualWidth("M")
                    .displayLabel(displayLabel)
                    .allowContextLookup(true)
                    .attributes(attrs)
                    .build();

            // Then
            assertEquals(defaultValue, props.getDefaultValue(), "defaultValue must be stored");
            assertEquals(synonyms, props.getSynonyms(), "synonyms must be stored");
            assertEquals(tooltip, props.getTooltip(), "tooltip must be stored");
            assertEquals("M", props.getVisualWidth(), "visualWidth must be stored");
            assertEquals(displayLabel, props.getDisplayLabel(), "displayLabel must be stored");
            assertTrue(props.getAllowContextLookup(), "allowContextLookup must be stored");
            assertEquals(attrs, props.getAttributes(), "attributes must be stored");
        }
    }

    // =========================================================================
    // Group 2 — visualWidth validation and normalisation
    // =========================================================================

    @Nested
    @DisplayName("visualWidth validation")
    class VisualWidthValidation {

        @Test
        @DisplayName("Should accept 'S' as valid visualWidth")
        void shouldAcceptS() {
            FieldProperties props = FieldProperties.builder().visualWidth("S").build();
            assertEquals("S", props.getVisualWidth());
        }

        @Test
        @DisplayName("Should accept 'M' as valid visualWidth")
        void shouldAcceptM() {
            FieldProperties props = FieldProperties.builder().visualWidth("M").build();
            assertEquals("M", props.getVisualWidth());
        }

        @Test
        @DisplayName("Should accept 'L' as valid visualWidth")
        void shouldAcceptL() {
            FieldProperties props = FieldProperties.builder().visualWidth("L").build();
            assertEquals("L", props.getVisualWidth());
        }

        @Test
        @DisplayName("Should accept 'XL' as valid visualWidth")
        void shouldAcceptXL() {
            FieldProperties props = FieldProperties.builder().visualWidth("XL").build();
            assertEquals("XL", props.getVisualWidth());
        }

        @Test
        @DisplayName("Should reject 'Z' as invalid visualWidth and leave it null")
        void shouldRejectZ() {
            FieldProperties props = FieldProperties.builder().visualWidth("Z").build();
            assertNull(props.getVisualWidth(), "Invalid visualWidth 'Z' must be rejected");
        }

        @Test
        @DisplayName("Should uppercase lowercase 's' to 'S'")
        void shouldUppercaseLowerS() {
            FieldProperties props = FieldProperties.builder().visualWidth("s").build();
            assertEquals("S", props.getVisualWidth(), "lowercase 's' must be normalised to 'S'");
        }

        @Test
        @DisplayName("Should uppercase 'xl' to 'XL'")
        void shouldUppercaseXl() {
            FieldProperties props = FieldProperties.builder().visualWidth("xl").build();
            assertEquals("XL", props.getVisualWidth(), "lowercase 'xl' must be normalised to 'XL'");
        }
    }

    // =========================================================================
    // Group 3 — Factory convenience methods
    // =========================================================================

    @Nested
    @DisplayName("Factory methods")
    class FactoryMethods {

        @Test
        @DisplayName("empty() should return properties with all fields null")
        void emptyShouldHaveNoProperties() {
            FieldProperties props = FieldProperties.empty();
            assertNull(props.getDefaultValue());
            assertNull(props.getSynonyms());
            assertNull(props.getTooltip());
            assertNull(props.getVisualWidth());
            assertNull(props.getDisplayLabel());
            assertNull(props.getAllowContextLookup());
            assertFalse(props.hasAttributes(), "empty() must have no attributes");
        }

        @Test
        @DisplayName("withDefaultValue() should set only defaultValue")
        void withDefaultValueShouldSetOnlyDefaultValue() {
            FieldProperties props = FieldProperties.withDefaultValue("test-value");
            assertEquals("test-value", props.getDefaultValue());
            assertNull(props.getSynonyms());
            assertNull(props.getTooltip());
            assertNull(props.getVisualWidth());
        }
    }

    // =========================================================================
    // Group 4 — hasAnyProperty and hasAttributes
    // =========================================================================

    @Nested
    @DisplayName("Property presence checks")
    class PropertyPresenceChecks {

        @Test
        @DisplayName("hasAnyProperty() should return false when no property is set")
        void shouldReturnFalseWhenNoPropertySet() {
            FieldProperties props = FieldProperties.empty();
            assertFalse(props.hasAnyProperty());
        }

        @Test
        @DisplayName("hasAnyProperty() should return true when defaultValue is set")
        void shouldReturnTrueWhenDefaultValueSet() {
            FieldProperties props = FieldProperties.withDefaultValue("x");
            assertTrue(props.hasAnyProperty());
        }

        @Test
        @DisplayName("hasAnyProperty() should return true when tooltip is set")
        void shouldReturnTrueWhenTooltipSet() {
            FieldProperties props = FieldProperties.builder().tooltip("a tip").build();
            assertTrue(props.hasAnyProperty());
        }

        @Test
        @DisplayName("hasAttributes() should return false when attributes map is null")
        void shouldReturnFalseWhenAttributesNull() {
            FieldProperties props = FieldProperties.empty();
            assertFalse(props.hasAttributes());
        }

        @Test
        @DisplayName("hasAttributes() should return false when attributes map is empty")
        void shouldReturnFalseWhenAttributesEmpty() {
            FieldProperties props = FieldProperties.builder().attributes(Map.of()).build();
            assertFalse(props.hasAttributes());
        }

        @Test
        @DisplayName("hasAttributes() should return true when attributes map has entries")
        void shouldReturnTrueWhenAttributesNonEmpty() {
            FieldProperties props = FieldProperties.builder()
                    .attributes(Map.of("maxLength", 100))
                    .build();
            assertTrue(props.hasAttributes());
        }
    }

    // =========================================================================
    // Group 5 — synonyms coercion
    // =========================================================================

    @Nested
    @DisplayName("synonyms coercion")
    class SynonymsCoercion {

        @Test
        @DisplayName("Should store synonyms when provided as List")
        void shouldStoreSynonymsAsList() {
            List<String> synonymList = List.of("alias1", "alias2");
            FieldProperties props = FieldProperties.builder().synonyms(synonymList).build();
            assertEquals(synonymList, props.getSynonyms());
        }

        @Test
        @DisplayName("Should ignore synonyms when provided as non-List value")
        void shouldIgnoreSynonymsFromNonList() {
            FieldProperties props = FieldProperties.builder()
                    .synonyms("not-a-list")
                    .build();
            assertNull(props.getSynonyms(), "Non-List synonyms must be ignored");
        }
    }

    // =========================================================================
    // Group 6 — allowContextLookup coercion
    // =========================================================================

    @Nested
    @DisplayName("allowContextLookup coercion")
    class AllowContextLookupCoercion {

        @Test
        @DisplayName("Should store Boolean true directly")
        void shouldStoreBooleanTrue() {
            FieldProperties props = FieldProperties.builder().allowContextLookup(true).build();
            assertTrue(props.getAllowContextLookup());
        }

        @Test
        @DisplayName("Should store Boolean false directly")
        void shouldStoreBooleanFalse() {
            FieldProperties props = FieldProperties.builder().allowContextLookup(false).build();
            assertFalse(props.getAllowContextLookup());
        }

        @Test
        @DisplayName("Should convert String 'true' to Boolean true")
        void shouldConvertStringTrue() {
            FieldProperties props = FieldProperties.builder().allowContextLookup("true").build();
            assertTrue(props.getAllowContextLookup(), "String 'true' must be converted to Boolean true");
        }

        @Test
        @DisplayName("Should convert String 'false' to Boolean false")
        void shouldConvertStringFalse() {
            FieldProperties props = FieldProperties.builder().allowContextLookup("false").build();
            assertFalse(props.getAllowContextLookup(), "String 'false' must be converted to Boolean false");
        }
    }

    // =========================================================================
    // Group 7 — isContextVariable and contextVariables
    // =========================================================================

    @Nested
    @DisplayName("isContextVariable and contextVariables")
    class ContextVariableSupport {

        @Test
        @DisplayName("isContextVariable() returns true when defaultValueType is CONTEXT_VARIABLE")
        void shouldReturnTrueForContextVariableType() {

            FieldProperties props = FieldProperties.builder()
                    .defaultValue("CustomerName")
                    .defaultValueType("CONTEXT_VARIABLE")
                    .build();

            assertTrue(props.isContextVariable(),
                    "isContextVariable() must return true when defaultValueType is CONTEXT_VARIABLE");
        }

        @Test
        @DisplayName("isContextVariable() returns true when defaultValueType is context_variable (lowercase)")
        void shouldReturnTrueForLowercaseContextVariableType() {

            FieldProperties props = FieldProperties.builder()
                    .defaultValue("CustomerName")
                    .defaultValueType("context_variable")
                    .build();

            assertTrue(props.isContextVariable(),
                    "isContextVariable() must be case-insensitive and return true for lowercase type");
        }

        @Test
        @DisplayName("isContextVariable() returns false when defaultValueType is null")
        void shouldReturnFalseForNullDefaultValueType() {

            FieldProperties props = FieldProperties.builder()
                    .defaultValue("John")
                    .build();

            assertFalse(props.isContextVariable(),
                    "isContextVariable() must return false when defaultValueType is null");
        }

        @Test
        @DisplayName("isContextVariable() returns false when defaultValueType is CONSTANT")
        void shouldReturnFalseForConstantType() {

            FieldProperties props = FieldProperties.builder()
                    .defaultValue("John")
                    .defaultValueType("CONSTANT")
                    .build();

            assertFalse(props.isContextVariable(),
                    "isContextVariable() must return false when defaultValueType is CONSTANT");
        }

        @Test
        @DisplayName("contextVariables stored via builder and returned by getter")
        void shouldStoreAndReturnContextVariables() {

            List<AIContextVariable> contextVars = List.of(
                    new AIContextVariable("CustomerName", "Text"),
                    new AIContextVariable("CustomerEmail", "Email")
            );

            FieldProperties props = FieldProperties.builder()
                    .contextVariables(contextVars)
                    .build();

            assertNotNull(props.getContextVariables(),
                    "contextVariables must not be null when set via builder");
            assertEquals(2, props.getContextVariables().size(),
                    "contextVariables must return all stored variables");
            assertEquals("CustomerName", props.getContextVariables().get(0).getName());
            assertEquals("CustomerEmail", props.getContextVariables().get(1).getName());
        }

        @Test
        @DisplayName("contextVariables is null when not set via builder")
        void shouldReturnNullContextVariablesWhenNotSet() {

            FieldProperties props = FieldProperties.empty();

            assertNull(props.getContextVariables(),
                    "contextVariables must be null when not provided to builder");
        }

        @Test
        @DisplayName("getDefaultValueType() returns the stored type string")
        void shouldReturnDefaultValueTypeString() {

            FieldProperties props = FieldProperties.builder()
                    .defaultValueType("CONTEXT_VARIABLE")
                    .build();

            assertEquals("CONTEXT_VARIABLE", props.getDefaultValueType(),
                    "getDefaultValueType() must return the stored type string");
        }
    }
}
