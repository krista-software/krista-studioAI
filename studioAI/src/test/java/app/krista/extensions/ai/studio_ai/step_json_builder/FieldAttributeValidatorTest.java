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

import app.krista.extensions.ai.studio_ai.utils.FieldAttributesCache;
import app.krista.model.field.spi.FieldMetadataProvider;
import org.junit.jupiter.api.*;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link FieldAttributeValidator}.
 *
 * <p>{@link FieldAttributeValidator#validate} depends on {@link AttributeRegistry}, which in
 * turn reads from {@link FieldAttributesCache}. Before each test class run the cache is
 * seeded via {@link FieldAttributesCache#initialize(FieldMetadataProvider)} with a minimal
 * schema that covers every field type exercised in these tests. The {@link AttributeRegistry}
 * singleton is also reset via reflection so that each test suite starts with a fresh instance
 * backed by the test schema.</p>
 */
@DisplayName("FieldAttributeValidator")
class FieldAttributeValidatorTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(FieldAttributeValidatorTest.class);

    @Mock
    private FieldMetadataProvider fieldMetadataProvider;

    private AutoCloseable mocks;

    /**
     * Minimal attribute schema used in tests:
     * <ul>
     *   <li>Text  — maxLength (Integer), minLength (Integer)</li>
     *   <li>Number — minValue (Double), maxValue (Double)</li>
     *   <li>Email — maxLength (Integer)</li>
     *   <li>Percentage — minValue (Double), maxValue (Double)</li>
     * </ul>
     */
    private static Map<String, Map<String, String>> buildTestSchema() {
        Map<String, Map<String, String>> schema = new HashMap<>();

        Map<String, String> textAttrs = new HashMap<>();
        textAttrs.put("maxLength", "Integer");
        textAttrs.put("minLength", "Integer");
        schema.put("Text", textAttrs);

        Map<String, String> numberAttrs = new HashMap<>();
        numberAttrs.put("minValue", "Double");
        numberAttrs.put("maxValue", "Double");
        schema.put("Number", numberAttrs);

        Map<String, String> emailAttrs = new HashMap<>();
        emailAttrs.put("maxLength", "Integer");
        schema.put("Email", emailAttrs);

        Map<String, String> percentageAttrs = new HashMap<>();
        percentageAttrs.put("minValue", "Double");
        percentageAttrs.put("maxValue", "Double");
        schema.put("Percentage", percentageAttrs);

        return schema;
    }

    /**
     * Resets the AttributeRegistry singleton via reflection so each test class
     * starts with a registry instance backed by the test schema.
     */
    private static void resetAttributeRegistrySingleton() throws Exception {
        Field instanceField = AttributeRegistry.class.getDeclaredField("INSTANCE");
        instanceField.setAccessible(true);
        instanceField.set(null, null);
    }

    @BeforeEach
    void setUp() throws Exception {
        mocks = MockitoAnnotations.openMocks(this);

        // Seed FieldAttributesCache with test schema
        FieldAttributesCache.clear();
        when(fieldMetadataProvider.getAllFieldsWithAttributeTypes()).thenReturn(buildTestSchema());
        FieldAttributesCache.initialize(fieldMetadataProvider);

        // Reset AttributeRegistry singleton so it picks up the fresh cache
        resetAttributeRegistrySingleton();
    }

    @AfterEach
    void tearDown() throws Exception {
        mocks.close();
        FieldAttributesCache.clear();
        resetAttributeRegistrySingleton();
    }

    // =========================================================================
    // Group 1 — Date field defaults (Date/DateTime/Time)
    // =========================================================================

    @Nested
    @DisplayName("Date field defaults")
    class DateFieldDefaults {

        @Test
        @DisplayName("Date with null attributes should return all four Date defaults true")
        void shouldReturnDateDefaultsForNullAttributes() {
            Map<String, Object> result = FieldAttributeValidator.validate("Date", null);

            assertNotNull(result, "Date with null attributes must return default map");
            assertEquals(Boolean.TRUE, result.get("includeTimeOfDay"),
                    "includeTimeOfDay must default to true");
            assertEquals(Boolean.TRUE, result.get("allowPast"),
                    "allowPast must default to true");
            assertEquals(Boolean.TRUE, result.get("allowToday"),
                    "allowToday must default to true");
            assertEquals(Boolean.TRUE, result.get("allowFuture"),
                    "allowFuture must default to true");
        }

        @Test
        @DisplayName("DateTime with null attributes should return all four Date defaults true")
        void shouldReturnDateDefaultsForDateTimeWithNullAttributes() {
            Map<String, Object> result = FieldAttributeValidator.validate("DateTime", null);

            assertNotNull(result);
            assertEquals(Boolean.TRUE, result.get("includeTimeOfDay"));
            assertEquals(Boolean.TRUE, result.get("allowPast"));
            assertEquals(Boolean.TRUE, result.get("allowToday"));
            assertEquals(Boolean.TRUE, result.get("allowFuture"));
        }

        @Test
        @DisplayName("Time with null attributes should return all four Date defaults true")
        void shouldReturnDateDefaultsForTimeWithNullAttributes() {
            Map<String, Object> result = FieldAttributeValidator.validate("Time", null);

            assertNotNull(result);
            assertEquals(Boolean.TRUE, result.get("includeTimeOfDay"));
            assertEquals(Boolean.TRUE, result.get("allowPast"));
            assertEquals(Boolean.TRUE, result.get("allowToday"));
            assertEquals(Boolean.TRUE, result.get("allowFuture"));
        }

        @Test
        @DisplayName("Text with null attributes should return null (no defaults)")
        void shouldReturnNullForNonDateTypeWithNullAttributes() {
            Map<String, Object> result = FieldAttributeValidator.validate("Text", null);

            assertNull(result, "Non-date type with null attributes must return null");
        }
    }

    // =========================================================================
    // Group 2 — Date field attribute overrides
    // =========================================================================

    @Nested
    @DisplayName("Date field attribute overrides")
    class DateFieldOverrides {

        @Test
        @DisplayName("Date with allowFuture=false should override default allowFuture=true")
        void shouldAllowOverridingAllowFuture() {
            Map<String, Object> rawAttrs = new HashMap<>();
            rawAttrs.put("allowFuture", false);

            Map<String, Object> result = FieldAttributeValidator.validate("Date", rawAttrs);

            assertNotNull(result);
            assertEquals(Boolean.TRUE, result.get("includeTimeOfDay"),
                    "includeTimeOfDay must remain true");
            assertEquals(Boolean.TRUE, result.get("allowPast"),
                    "allowPast must remain true");
            assertEquals(Boolean.TRUE, result.get("allowToday"),
                    "allowToday must remain true");
            assertEquals(Boolean.FALSE, result.get("allowFuture"),
                    "allowFuture must be overridden to false");
        }

        @Test
        @DisplayName("Date with timezone attribute should include timezone alongside defaults")
        void shouldIncludeTimezoneAlongDefaults() {
            Map<String, Object> rawAttrs = new HashMap<>();
            rawAttrs.put("timezone", "America/New_York");

            Map<String, Object> result = FieldAttributeValidator.validate("Date", rawAttrs);

            assertNotNull(result);
            assertEquals(Boolean.TRUE, result.get("includeTimeOfDay"),
                    "includeTimeOfDay must still be present");
            assertEquals("America/New_York", result.get("timezone"),
                    "timezone must be included");
        }

        @Test
        @DisplayName("Date with includeTimeOfDay=false should override default true")
        void shouldAllowOverridingIncludeTimeOfDay() {
            Map<String, Object> rawAttrs = new HashMap<>();
            rawAttrs.put("includeTimeOfDay", false);

            Map<String, Object> result = FieldAttributeValidator.validate("Date", rawAttrs);

            assertNotNull(result);
            assertEquals(Boolean.FALSE, result.get("includeTimeOfDay"),
                    "includeTimeOfDay must be overridden to false");
        }
    }

    // =========================================================================
    // Group 3 — Standard attribute validation
    // =========================================================================

    @Nested
    @DisplayName("Standard attribute validation")
    class StandardAttributeValidation {

        @Test
        @DisplayName("Text with maxLength=100 should pass (supported attribute)")
        void shouldValidateTextMaxLength() {
            Map<String, Object> rawAttrs = new HashMap<>();
            rawAttrs.put("maxLength", 100);

            Map<String, Object> result = FieldAttributeValidator.validate("Text", rawAttrs);

            assertNotNull(result, "Supported Text attribute must not return null");
            assertNotNull(result.get("maxLength"),
                    "maxLength must be present in validated attributes");
        }

        @Test
        @DisplayName("Text with minValue=5 should be dropped (not supported for Text)")
        void shouldDropUnsupportedAttributeForText() {
            Map<String, Object> rawAttrs = new HashMap<>();
            rawAttrs.put("minValue", 5);

            Map<String, Object> result = FieldAttributeValidator.validate("Text", rawAttrs);

            // minValue is not in the Text schema — must be dropped
            // result may be null (no valid attrs remain) or non-null without minValue
            if (result != null) {
                assertNull(result.get("minValue"),
                        "minValue must be dropped for Text field type");
            }
        }

        @Test
        @DisplayName("Number with minValue=0 and maxValue=100 should both pass")
        void shouldValidateNumberMinMaxValues() {
            Map<String, Object> rawAttrs = new HashMap<>();
            rawAttrs.put("minValue", 0.0);
            rawAttrs.put("maxValue", 100.0);

            Map<String, Object> result = FieldAttributeValidator.validate("Number", rawAttrs);

            assertNotNull(result, "Number with valid attributes must not return null");
            assertNotNull(result.get("minValue"), "minValue must be present");
            assertNotNull(result.get("maxValue"), "maxValue must be present");
        }

        @Test
        @DisplayName("Email with allowedDomains=['gmail.com'] should pass (special handling)")
        void shouldValidateEmailAllowedDomains() {
            Map<String, Object> rawAttrs = new HashMap<>();
            rawAttrs.put("allowedDomains", java.util.List.of("gmail.com", "yahoo.com"));

            Map<String, Object> result = FieldAttributeValidator.validate("Email", rawAttrs);

            assertNotNull(result,
                    "Email with allowedDomains must return validated attributes");
            assertNotNull(result.get("allowedDomains"),
                    "allowedDomains must be present for Email type");
        }

        @Test
        @DisplayName("Percentage with minValue and maxValue should both pass")
        void shouldValidatePercentageMinMaxValues() {
            Map<String, Object> rawAttrs = new HashMap<>();
            rawAttrs.put("minValue", 0.0);
            rawAttrs.put("maxValue", 1.0);

            Map<String, Object> result = FieldAttributeValidator.validate("Percentage", rawAttrs);

            assertNotNull(result, "Percentage with valid attributes must not return null");
            assertNotNull(result.get("minValue"), "minValue must be present for Percentage");
            assertNotNull(result.get("maxValue"), "maxValue must be present for Percentage");
        }
    }

    // =========================================================================
    // Group 4 — Edge cases
    // =========================================================================

    @Nested
    @DisplayName("Edge cases")
    class EdgeCases {

        @Test
        @DisplayName("Null fieldType should return null")
        void shouldReturnNullForNullFieldType() {
            Map<String, Object> rawAttrs = new HashMap<>();
            rawAttrs.put("maxLength", 100);

            Map<String, Object> result = FieldAttributeValidator.validate(null, rawAttrs);

            assertNull(result, "Null fieldType must return null");
        }

        @Test
        @DisplayName("Non-date type with empty rawAttributes should return null")
        void shouldReturnNullForEmptyRawAttributes() {
            Map<String, Object> result = FieldAttributeValidator.validate("Text", new HashMap<>());

            assertNull(result, "Empty rawAttributes for non-date type must return null");
        }

        @Test
        @DisplayName("Text with only unknown attribute names should return null (all dropped)")
        void shouldReturnNullWhenAllAttributesDropped() {
            Map<String, Object> rawAttrs = new HashMap<>();
            rawAttrs.put("unknownAttributeXYZ", "someValue");

            Map<String, Object> result = FieldAttributeValidator.validate("Text", rawAttrs);

            assertNull(result, "All-invalid attributes must result in null (nothing validated)");
        }

        @Test
        @DisplayName("Date with empty rawAttributes should return defaults only")
        void shouldReturnDateDefaultsForEmptyAttributes() {
            Map<String, Object> result = FieldAttributeValidator.validate("Date", new HashMap<>());

            assertNotNull(result, "Date with empty attributes must still return defaults");
            assertEquals(Boolean.TRUE, result.get("includeTimeOfDay"));
            assertEquals(Boolean.TRUE, result.get("allowPast"));
        }
    }
}
