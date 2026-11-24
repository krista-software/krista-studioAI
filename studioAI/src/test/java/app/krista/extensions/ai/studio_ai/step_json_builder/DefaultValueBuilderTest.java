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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link DefaultValueBuilder}.
 *
 * <p>Covers every formatExpression branch (simple types, complex types, date/time types),
 * variable-reference detection, and the inner-type-aware list builder.</p>
 *
 * <p>No mocks are used — all tests call the public static API directly.</p>
 */
@DisplayName("DefaultValueBuilder")
class DefaultValueBuilderTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(DefaultValueBuilderTest.class);

    // =========================================================================
    // Group 1 — buildExpression for simple scalar types
    // =========================================================================

    @Nested
    @DisplayName("buildExpression — simple scalar types")
    class SimpleScalarTypes {

        @Test
        @DisplayName("Should return null when rawValue is null")
        void shouldReturnNullForNullValue() {
            assertNull(DefaultValueBuilder.buildExpression(null, "Text"));
        }

        @Test
        @DisplayName("Text 'John' should produce Constant expression with quoted value")
        void shouldBuildTextExpression() {
            // When
            Map<String, Object> expr = DefaultValueBuilder.buildExpression("John", "Text");

            // Then
            assertNotNull(expr);
            assertEquals("Expression", expr.get("type"));
            assertEquals("\"John\"", expr.get("expression"));
            assertEquals("Text", expr.get("yieldValue"));
            assertEquals("Constant", expr.get("language"));
        }

        @Test
        @DisplayName("Number integer 25 should produce expression '25.0' or '25' with yieldValue Double")
        void shouldBuildNumberIntegerExpression() {
            Map<String, Object> expr = DefaultValueBuilder.buildExpression(25, "Number");

            assertNotNull(expr);
            assertEquals("Double", expr.get("yieldValue"));
            assertEquals("Constant", expr.get("language"));
            // Expression is the string representation of the number
            String expression = (String) expr.get("expression");
            assertNotNull(expression);
            assertDoesNotThrow(() -> Double.parseDouble(expression),
                    "Number expression must be parseable as Double");
        }

        @Test
        @DisplayName("Number 100.50 should produce Double expression")
        void shouldBuildNumberDecimalExpression() {
            Map<String, Object> expr = DefaultValueBuilder.buildExpression(100.50, "Number");

            assertNotNull(expr);
            assertEquals("Double", expr.get("yieldValue"));
            String expression = (String) expr.get("expression");
            assertDoesNotThrow(() -> Double.parseDouble(expression));
        }

        @Test
        @DisplayName("Currency 99.99 should produce Double expression")
        void shouldBuildCurrencyExpression() {
            Map<String, Object> expr = DefaultValueBuilder.buildExpression(99.99, "Currency");

            assertNotNull(expr);
            assertEquals("Double", expr.get("yieldValue"));
            assertEquals("Constant", expr.get("language"));
        }

        @Test
        @DisplayName("Percentage 0.10 should produce Double expression")
        void shouldBuildPercentageExpression() {
            Map<String, Object> expr = DefaultValueBuilder.buildExpression(0.10, "Percentage");

            assertNotNull(expr);
            assertEquals("Double", expr.get("yieldValue"));
            String expression = (String) expr.get("expression");
            assertDoesNotThrow(() -> Double.parseDouble(expression));
        }

        @Test
        @DisplayName("Switch true should produce Boolean expression 'true'")
        void shouldBuildSwitchTrueExpression() {
            Map<String, Object> expr = DefaultValueBuilder.buildExpression(true, "Switch");

            assertNotNull(expr);
            assertEquals("true", expr.get("expression"));
            assertEquals("Boolean", expr.get("yieldValue"));
            assertEquals("Constant", expr.get("language"));
        }

        @Test
        @DisplayName("Switch false should produce Boolean expression 'false'")
        void shouldBuildSwitchFalseExpression() {
            Map<String, Object> expr = DefaultValueBuilder.buildExpression(false, "Switch");

            assertNotNull(expr);
            assertEquals("false", expr.get("expression"));
            assertEquals("Boolean", expr.get("yieldValue"));
        }

        @Test
        @DisplayName("Email 'test@email.com' should produce quoted Text expression")
        void shouldBuildEmailExpression() {
            Map<String, Object> expr = DefaultValueBuilder.buildExpression("test@email.com", "Email");

            assertNotNull(expr);
            assertEquals("\"test@email.com\"", expr.get("expression"));
            assertEquals("Text", expr.get("yieldValue"));
            assertEquals("Constant", expr.get("language"));
        }

        @Test
        @DisplayName("PickOne 'Option1' should produce quoted Text expression")
        void shouldBuildPickOneExpression() {
            Map<String, Object> expr = DefaultValueBuilder.buildExpression("Option1", "PickOne");

            assertNotNull(expr);
            assertEquals("\"Option1\"", expr.get("expression"));
            assertEquals("Text", expr.get("yieldValue"));
        }

        @Test
        @DisplayName("Rating 4 should produce Integer expression")
        void shouldBuildRatingExpression() {
            Map<String, Object> expr = DefaultValueBuilder.buildExpression(4, "Rating");

            assertNotNull(expr);
            assertEquals("Integer", expr.get("yieldValue"));
            String expression = (String) expr.get("expression");
            assertNotNull(expression);
            assertDoesNotThrow(() -> Double.parseDouble(expression));
        }
    }

    // =========================================================================
    // Group 2 — buildExpression for complex types
    // =========================================================================

    @Nested
    @DisplayName("buildExpression — complex types")
    class ComplexTypes {

        @Test
        @DisplayName("Phone map should produce ({countryCode:91,nationalNumber:9888876544})")
        void shouldBuildPhoneExpression() {
            // Given
            Map<String, Object> phone = new LinkedHashMap<>();
            phone.put("countryCode", 91);
            phone.put("nationalNumber", 9888876544L);

            // When
            Map<String, Object> expr = DefaultValueBuilder.buildExpression(phone, "Phone");

            // Then
            assertNotNull(expr);
            String expression = (String) expr.get("expression");
            assertNotNull(expression);
            assertTrue(expression.startsWith("({countryCode:"), "Phone expression must start with ({countryCode:");
            assertTrue(expression.contains("nationalNumber:"), "Phone expression must contain nationalNumber:");
            assertTrue(expression.endsWith(")"), "Phone expression must end with )");
        }

        @Test
        @DisplayName("Address map should produce parenthesised JSON expression")
        void shouldBuildAddressExpression() {
            // Given
            Map<String, Object> address = new LinkedHashMap<>();
            address.put("street", "123 Main");
            address.put("city", "NYC");

            // When
            Map<String, Object> expr = DefaultValueBuilder.buildExpression(address, "Address");

            // Then
            assertNotNull(expr);
            String expression = (String) expr.get("expression");
            assertNotNull(expression);
            assertTrue(expression.startsWith("("), "Address expression must start with (");
            assertTrue(expression.endsWith(")"), "Address expression must end with )");
            assertTrue(expression.contains("\"street\""), "Address expression must contain street key");
            assertTrue(expression.contains("123 Main"), "Address expression must contain street value");
        }

        @Test
        @DisplayName("Location map should produce parenthesised JSON expression")
        void shouldBuildLocationExpression() {
            // Given
            Map<String, Object> location = new LinkedHashMap<>();
            location.put("latitude", 40.7);
            location.put("longitude", -74.0);

            // When
            Map<String, Object> expr = DefaultValueBuilder.buildExpression(location, "Location");

            // Then
            assertNotNull(expr);
            String expression = (String) expr.get("expression");
            assertTrue(expression.startsWith("("));
            assertTrue(expression.endsWith(")"));
            assertTrue(expression.contains("latitude"), "Location expression must contain latitude");
        }

        @Test
        @DisplayName("PickList list should produce array expression with quoted elements")
        void shouldBuildPickListExpression() {
            Map<String, Object> expr = DefaultValueBuilder.buildExpression(
                    List.of("A", "B"), "PickList");

            assertNotNull(expr);
            String expression = (String) expr.get("expression");
            assertEquals("[\"A\",\"B\"]", expression);
            assertEquals("Text[]", expr.get("yieldValue"));
        }

        @Test
        @DisplayName("Checkboxes list should produce array expression with quoted elements")
        void shouldBuildCheckboxesExpression() {
            Map<String, Object> expr = DefaultValueBuilder.buildExpression(
                    List.of("X", "Y", "Z"), "Checkboxes");

            assertNotNull(expr);
            assertEquals("[\"X\",\"Y\",\"Z\"]", expr.get("expression"));
            assertEquals("Text[]", expr.get("yieldValue"));
        }

        @Test
        @DisplayName("MultiField map should produce parenthesised JSON expression")
        void shouldBuildMultiFieldExpression() {
            // Given
            Map<String, Object> multiField = new LinkedHashMap<>();
            multiField.put("Name", "John");
            multiField.put("Age", 25.0);

            // When
            Map<String, Object> expr = DefaultValueBuilder.buildExpression(multiField, "MultiField");

            // Then
            assertNotNull(expr);
            String expression = (String) expr.get("expression");
            assertNotNull(expression);
            assertTrue(expression.startsWith("("), "MultiField expression must start with (");
            assertTrue(expression.endsWith(")"), "MultiField expression must end with )");
            assertTrue(expression.contains("\"Name\""), "MultiField expression must contain Name key");
            assertTrue(expression.contains("\"John\""), "MultiField expression must contain John value");
        }

        @Test
        @DisplayName("List of strings should produce JSON array expression")
        void shouldBuildListExpression() {
            Map<String, Object> expr = DefaultValueBuilder.buildExpression(
                    List.of("a", "b", "c"), "List");

            assertNotNull(expr);
            String expression = (String) expr.get("expression");
            assertNotNull(expression);
            assertTrue(expression.startsWith("["), "List expression must start with [");
            assertTrue(expression.endsWith("]"), "List expression must end with ]");
            assertTrue(expression.contains("\"a\""), "List expression must contain quoted 'a'");
        }
    }

    // =========================================================================
    // Group 3 — buildExpression for Date/Time types
    // =========================================================================

    @Nested
    @DisplayName("buildExpression — Date/Time types")
    class DateTimeTypes {

        @Test
        @DisplayName("Date string 'dd-MM-yyyy HH:mm:ss' should produce valid epoch millisecond string")
        void shouldConvertDateStringToEpoch() {
            Map<String, Object> expr = DefaultValueBuilder.buildExpression(
                    "01-01-2026 00:00:00", "Date");

            assertNotNull(expr);
            String expression = (String) expr.get("expression");
            assertNotNull(expression, "Date expression must not be null");
            assertDoesNotThrow(() -> Long.parseLong(expression),
                    "Date expression must be a valid long epoch ms: " + expression);
            long epoch = Long.parseLong(expression);
            assertTrue(epoch > 0, "Epoch must be positive");
        }

        @Test
        @DisplayName("Date string '17-08-2001' should produce valid epoch millisecond string")
        void shouldConvertShortDateStringToEpoch() {
            Map<String, Object> expr = DefaultValueBuilder.buildExpression("17-08-2001", "Date");

            assertNotNull(expr);
            String expression = (String) expr.get("expression");
            assertDoesNotThrow(() -> Long.parseLong(expression),
                    "Date '17-08-2001' must produce valid long epoch ms");
            long epoch = Long.parseLong(expression);
            assertTrue(epoch > 0);
            assertEquals("Long", expr.get("yieldValue"));
        }

        @Test
        @DisplayName("Time '14:30' should produce valid epoch millisecond string")
        void shouldConvertTimeStringToEpoch() {
            Map<String, Object> expr = DefaultValueBuilder.buildExpression("14:30", "Time");

            assertNotNull(expr);
            String expression = (String) expr.get("expression");
            assertDoesNotThrow(() -> Long.parseLong(expression),
                    "Time '14:30' must produce valid long epoch ms");
            long epoch = Long.parseLong(expression);
            assertTrue(epoch > 0);
            assertEquals("Long", expr.get("yieldValue"));
        }

        @Test
        @DisplayName("DateRange map should produce ({from:epochMs,to:epochMs}) expression")
        void shouldConvertDateRangeMapToExpression() {
            // Given
            Map<String, Object> dateRange = new LinkedHashMap<>();
            dateRange.put("from", "01-01-2026 00:00:00");
            dateRange.put("to", "31-01-2026 23:59:59");

            // When
            Map<String, Object> expr = DefaultValueBuilder.buildExpression(dateRange, "DateRange");

            // Then
            assertNotNull(expr);
            String expression = (String) expr.get("expression");
            assertNotNull(expression);
            assertTrue(expression.startsWith("({from:"),
                    "DateRange expression must start with ({from: but was: " + expression);
            assertTrue(expression.contains(",to:"),
                    "DateRange expression must contain ,to:");
            assertTrue(expression.endsWith("})"),
                    "DateRange expression must end with })");

            // Verify the epoch values are valid longs
            String inner = expression.substring(2, expression.length() - 2); // remove ({ and })
            String[] parts = inner.split(",to:");
            assertEquals(2, parts.length, "DateRange expression must have from and to parts");
            String fromEpoch = parts[0].replace("from:", "").trim();
            String toEpoch = parts[1].trim();
            assertDoesNotThrow(() -> Long.parseLong(fromEpoch), "from epoch must be valid long: " + fromEpoch);
            assertDoesNotThrow(() -> Long.parseLong(toEpoch), "to epoch must be valid long: " + toEpoch);
        }
    }

    // =========================================================================
    // Group 4 — buildExpression with variable reference detection
    // =========================================================================

    @Nested
    @DisplayName("buildExpression — variable reference detection")
    class VariableReferenceDetection {

        @Test
        @DisplayName("String matching a context variable name should produce Variable language")
        void shouldDetectVariableReference() {
            // Given
            AIContextVariable nameVar = new AIContextVariable("Name", "Text");
            List<AIContextVariable> contextVars = List.of(nameVar);

            // When
            Map<String, Object> expr = DefaultValueBuilder.buildExpression("Name", "Text", contextVars);

            // Then
            assertNotNull(expr);
            assertEquals("Variable", expr.get("language"),
                    "Expression matching a context variable must have language=Variable");
            String expression = (String) expr.get("expression");
            assertNotNull(expression);
            assertTrue(expression.contains("vars.inScope"),
                    "Variable expression must reference vars.inScope but was: " + expression);
        }

        @Test
        @DisplayName("String with 'current.' prefix should produce Variable language")
        void shouldDetectCurrentPrefixAsVariable() {
            // Given
            AIContextVariable nameVar = new AIContextVariable("Name", "Text");
            List<AIContextVariable> contextVars = List.of(nameVar);

            // When
            Map<String, Object> expr = DefaultValueBuilder.buildExpression("current.Name", "Text", contextVars);

            // Then
            assertNotNull(expr);
            assertEquals("Variable", expr.get("language"));
        }

        @Test
        @DisplayName("String not matching any context variable should produce Constant language")
        void shouldNotMatchNonVariableString() {
            // Given
            AIContextVariable nameVar = new AIContextVariable("Name", "Text");
            List<AIContextVariable> contextVars = List.of(nameVar);

            // When
            Map<String, Object> expr = DefaultValueBuilder.buildExpression("John", "Text", contextVars);

            // Then
            assertNotNull(expr);
            assertEquals("Constant", expr.get("language"),
                    "Non-matching string must produce Constant language");
            assertEquals("\"John\"", expr.get("expression"));
        }

        @Test
        @DisplayName("Null contextVariables should always produce Constant language")
        void shouldDefaultToConstantWithNullContextVars() {
            Map<String, Object> expr = DefaultValueBuilder.buildExpression("Name", "Text", null);

            assertNotNull(expr);
            assertEquals("Constant", expr.get("language"),
                    "Null context variables must always produce Constant");
        }

        @Test
        @DisplayName("Empty contextVariables list should always produce Constant language")
        void shouldDefaultToConstantWithEmptyContextVars() {
            Map<String, Object> expr = DefaultValueBuilder.buildExpression("Name", "Text", List.of());

            assertNotNull(expr);
            assertEquals("Constant", expr.get("language"),
                    "Empty context variables list must always produce Constant");
        }
    }

    // =========================================================================
    // Group 5 — buildExpressionWithInnerType for List of specific types
    // =========================================================================

    @Nested
    @DisplayName("buildExpressionWithInnerType — List with inner type")
    class ListWithInnerType {

        @Test
        @DisplayName("List of DateRange items should convert each item to ({from:epoch,to:epoch})")
        void shouldConvertListOfDateRange() {
            // Given
            Map<String, Object> range1 = new LinkedHashMap<>();
            range1.put("from", "01-01-2026 00:00:00");
            range1.put("to", "31-01-2026 23:59:59");
            Map<String, Object> range2 = new LinkedHashMap<>();
            range2.put("from", "01-02-2026 00:00:00");
            range2.put("to", "28-02-2026 23:59:59");

            // When
            Map<String, Object> expr = DefaultValueBuilder.buildExpressionWithInnerType(
                    List.of(range1, range2), "List", "DateRange");

            // Then
            assertNotNull(expr);
            String expression = (String) expr.get("expression");
            assertNotNull(expression);
            assertTrue(expression.startsWith("["),
                    "List of DateRange expression must start with [");
            assertTrue(expression.endsWith("]"),
                    "List of DateRange expression must end with ]");
            assertTrue(expression.contains("({from:"),
                    "Each DateRange item must be converted to ({from:epoch format");
        }

        @Test
        @DisplayName("List of Date items should convert each to epoch timestamp")
        void shouldConvertListOfDate() {
            // When
            Map<String, Object> expr = DefaultValueBuilder.buildExpressionWithInnerType(
                    List.of("01-01-2026 00:00:00", "15-06-2026 12:00:00"), "List", "Date");

            // Then
            assertNotNull(expr);
            String expression = (String) expr.get("expression");
            assertNotNull(expression);
            assertTrue(expression.startsWith("["), "List expression must start with [");
            // Each item should be an epoch number, not a quoted string
            String inner = expression.substring(1, expression.length() - 1);
            String[] items = inner.split(",");
            for (String item : items) {
                assertDoesNotThrow(() -> Long.parseLong(item.trim()),
                        "Each Date item in List must be epoch ms: " + item);
            }
        }

        @Test
        @DisplayName("List of Text should produce normal JSON array with quoted strings")
        void shouldBuildListOfText() {
            Map<String, Object> expr = DefaultValueBuilder.buildExpressionWithInnerType(
                    List.of("red", "blue", "green"), "List", "Text");

            assertNotNull(expr);
            String expression = (String) expr.get("expression");
            assertNotNull(expression);
            assertTrue(expression.contains("\"red\""), "List of Text must quote elements");
        }
    }

    // =========================================================================
    // Group 6 — toJsonExpression (package-private, tested indirectly via
    //           buildExpression for complex types that call it internally)
    // =========================================================================

    @Nested
    @DisplayName("toJsonExpression — internal serialisation")
    class ToJsonExpression {

        @Test
        @DisplayName("Null should serialise to 'null'")
        void shouldSerialiseNull() {
            assertEquals("null", DefaultValueBuilder.toJsonExpression(null));
        }

        @Test
        @DisplayName("Integer 5 stored as Double 5.0 should serialise to '5' not '5.0'")
        void shouldSerialiseWholeDoubleAsLong() {
            // Gson parses JSON numbers as Double — 5.0 must become "5"
            assertEquals("5", DefaultValueBuilder.toJsonExpression(5.0));
        }

        @Test
        @DisplayName("Boolean true should serialise to 'true'")
        void shouldSerialiseBooleanTrue() {
            assertEquals("true", DefaultValueBuilder.toJsonExpression(Boolean.TRUE));
        }

        @Test
        @DisplayName("String 'hello' should serialise to '\"hello\"'")
        void shouldSerialiseString() {
            assertEquals("\"hello\"", DefaultValueBuilder.toJsonExpression("hello"));
        }

        @Test
        @DisplayName("List of mixed values should serialise to proper JSON array")
        void shouldSerialiseList() {
            List<Object> list = List.of("a", 1.0, Boolean.TRUE);
            String result = DefaultValueBuilder.toJsonExpression(list);
            assertEquals("[\"a\",1,true]", result);
        }

        @Test
        @DisplayName("Map should serialise to proper JSON object")
        void shouldSerialiseMap() {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("key", "value");
            map.put("num", 42.0);
            String result = DefaultValueBuilder.toJsonExpression(map);
            assertEquals("{\"key\":\"value\",\"num\":42}", result);
        }
    }

    // =========================================================================
    // Group 7 — buildDefaultValueOption
    // =========================================================================

    @Nested
    @DisplayName("buildDefaultValueOption")
    class BuildDefaultValueOption {

        @Test
        @DisplayName("Should return null when rawValue is null")
        void shouldReturnNullForNullValue() {
            assertNull(DefaultValueBuilder.buildDefaultValueOption(null, "Text"));
        }

        @Test
        @DisplayName("Should wrap expression in value/fieldType structure")
        void shouldWrapExpressionInOption() {
            Map<String, Object> option = DefaultValueBuilder.buildDefaultValueOption("John", "Text");

            assertNotNull(option);
            assertEquals("Expression", option.get("fieldType"));
            assertNotNull(option.get("value"), "value key must be present in defaultValueOption");
            @SuppressWarnings("unchecked")
            Map<String, Object> innerExpr = (Map<String, Object>) option.get("value");
            assertEquals("Expression", innerExpr.get("type"));
            assertEquals("\"John\"", innerExpr.get("expression"));
        }

        @Test
        @DisplayName("CONTEXT_VARIABLE with contextVars → fieldType=Expression and language=Variable in value")
        void shouldWrapContextVariableExpressionInOption() {

            // Given
            AIContextVariable emailVar = new AIContextVariable("CustomerEmail", "Email");
            List<AIContextVariable> contextVars = List.of(emailVar);

            // When
            Map<String, Object> option = DefaultValueBuilder.buildDefaultValueOption(
                    "CustomerEmail", "Email", contextVars, "CONTEXT_VARIABLE");

            // Then
            assertNotNull(option);
            assertEquals("Expression", option.get("fieldType"),
                    "fieldType must be 'Expression' for CONTEXT_VARIABLE default");
            @SuppressWarnings("unchecked")
            Map<String, Object> innerExpr = (Map<String, Object>) option.get("value");
            assertNotNull(innerExpr, "value must be present in defaultValueOption");
            assertEquals("Variable", innerExpr.get("language"),
                    "language must be 'Variable' for CONTEXT_VARIABLE default");
            String expression = (String) innerExpr.get("expression");
            assertNotNull(expression);
            assertTrue(expression.contains("vars.inScope"),
                    "expression must contain vars.inScope but was: " + expression);
            assertTrue(expression.contains("CustomerEmail"),
                    "expression must reference CustomerEmail but was: " + expression);
            LOGGER.info("CONTEXT_VARIABLE option expression: {}", expression);
        }
    }

    // =========================================================================
    // Group 8 — buildExpression with explicit CONTEXT_VARIABLE type
    // =========================================================================

    @Nested
    @DisplayName("buildExpression — explicit CONTEXT_VARIABLE type")
    class ExplicitContextVariableType {

        /**
         * Builds a minimal set of context variables used across multiple tests in this group.
         *
         * Variables:
         * - "CustomerName" (Text, scope: current)
         * - "active user" (Account, scope: env) with subfield "Name" (Text)
         * - "PersonalInfo" (MultiField, scope: current) with subfield "address" (MultiField)
         *   which itself has subfield "city" (City)
         */
        private List<AIContextVariable> buildTestContextVariables() {

            AIContextVariable customerName = new AIContextVariable(
                    "CustomerName", "Text", "current", null, null);

            AIContextVariable activeUserName = new AIContextVariable("Name", "Text");
            AIContextVariable activeUser = new AIContextVariable(
                    "active user", "Account", "env", null, List.of(activeUserName));

            AIContextVariable city = new AIContextVariable("city", "City");
            AIContextVariable address = new AIContextVariable(
                    "address", "MultiField", List.of(city));
            AIContextVariable personalInfo = new AIContextVariable(
                    "PersonalInfo", "MultiField", "current", null, List.of(address));

            return List.of(customerName, activeUser, personalInfo);
        }

        @Test
        @DisplayName("Explicit CONTEXT_VARIABLE — simple name → language=Variable, expression uses current scope")
        void shouldBuildVariableExpressionForExplicitContextVariable() {

            // Given
            List<AIContextVariable> contextVars = buildTestContextVariables();

            // When
            Map<String, Object> expr = DefaultValueBuilder.buildExpression(
                    "CustomerName", "Text", contextVars, "CONTEXT_VARIABLE");

            // Then
            assertNotNull(expr);
            assertEquals("Variable", expr.get("language"),
                    "Explicit CONTEXT_VARIABLE must produce language=Variable");
            String expression = (String) expr.get("expression");
            assertNotNull(expression);
            assertTrue(expression.contains("vars.inScope(\"current\")"),
                    "CustomerName (current scope) must use vars.inScope(\"current\") but was: " + expression);
            assertTrue(expression.contains("get(\"CustomerName\")"),
                    "Expression must reference CustomerName but was: " + expression);
            LOGGER.info("Explicit CONTEXT_VARIABLE expression: {}", expression);
        }

        @Test
        @DisplayName("Explicit CONTEXT_VARIABLE with dot path (env scope) → vars.inScope(\"env\").get(...).get(...)")
        void shouldBuildVariableExpressionWithDotPathAndEnvScope() {

            // Given
            List<AIContextVariable> contextVars = buildTestContextVariables();

            // When
            Map<String, Object> expr = DefaultValueBuilder.buildExpression(
                    "active user.Name", "Text", contextVars, "CONTEXT_VARIABLE");

            // Then
            assertNotNull(expr);
            assertEquals("Variable", expr.get("language"),
                    "Explicit CONTEXT_VARIABLE dot-path must produce language=Variable");
            String expression = (String) expr.get("expression");
            assertNotNull(expression);
            assertTrue(expression.contains("vars.inScope(\"env\")"),
                    "active user has env scope so expression must use vars.inScope(\"env\") but was: " + expression);
            assertTrue(expression.contains("get(\"active user\")"),
                    "Expression must include .get(\"active user\") but was: " + expression);
            assertTrue(expression.contains("get(\"Name\")"),
                    "Expression must include .get(\"Name\") but was: " + expression);
            LOGGER.info("Env-scoped dot-path expression: {}", expression);
        }

        @Test
        @DisplayName("Explicit CONSTANT → language=Constant regardless of context variable match")
        void shouldBuildConstantExpressionWhenExplicitTypeIsConstant() {

            // Given — CustomerName exists in contextVars but the explicit type is CONSTANT
            List<AIContextVariable> contextVars = buildTestContextVariables();

            // When
            Map<String, Object> expr = DefaultValueBuilder.buildExpression(
                    "John", "Text", contextVars, "CONSTANT");

            // Then
            assertNotNull(expr);
            assertEquals("Constant", expr.get("language"),
                    "Explicit CONSTANT must always produce language=Constant");
            assertEquals("\"John\"", expr.get("expression"),
                    "Constant expression for Text must be quoted value");
        }

        @Test
        @DisplayName("Fallback detection — value matches context variable name → language=Variable")
        void shouldDetectVariableByFallbackWhenExplicitTypeIsNull() {

            // Given — CustomerName exists in contextVars; no explicit type
            List<AIContextVariable> contextVars = buildTestContextVariables();

            // When
            Map<String, Object> expr = DefaultValueBuilder.buildExpression(
                    "CustomerName", "Text", contextVars, null);

            // Then
            assertNotNull(expr);
            assertEquals("Variable", expr.get("language"),
                    "Fallback detection must find CustomerName in contextVars and return Variable");
            String expression = (String) expr.get("expression");
            assertTrue(expression.contains("vars.inScope"),
                    "Fallback Variable expression must contain vars.inScope but was: " + expression);
        }

        @Test
        @DisplayName("Fallback detection — value not in context variables → language=Constant")
        void shouldFallbackToConstantWhenValueNotInContextVariables() {

            // Given — "John" is not a context variable name
            List<AIContextVariable> contextVars = buildTestContextVariables();

            // When
            Map<String, Object> expr = DefaultValueBuilder.buildExpression(
                    "John", "Text", contextVars, null);

            // Then
            assertNotNull(expr);
            assertEquals("Constant", expr.get("language"),
                    "Fallback detection for unknown value must produce Constant");
            assertEquals("\"John\"", expr.get("expression"));
        }

        @Test
        @DisplayName("Null contextVariables with explicit CONTEXT_VARIABLE → Variable expression with default current scope")
        void shouldProduceVariableExpressionWhenContextVarsNullButExplicitTypeSet() {

            // When — no contextVariables provided but CONTEXT_VARIABLE is explicitly declared
            Map<String, Object> expr = DefaultValueBuilder.buildExpression(
                    "SomeName", "Text", null, "CONTEXT_VARIABLE");

            // Then
            assertNotNull(expr);
            assertEquals("Variable", expr.get("language"),
                    "Explicit CONTEXT_VARIABLE must produce Variable even with null contextVariables");
            String expression = (String) expr.get("expression");
            assertNotNull(expression);
            // With no context variables to resolve scope, falls back to "current"
            assertTrue(expression.contains("vars.inScope(\"current\")"),
                    "Should default to current scope when contextVariables is null but was: " + expression);
            assertTrue(expression.contains("get(\"SomeName\")"),
                    "Expression must reference the provided variable name but was: " + expression);
        }

        @Test
        @DisplayName("Deep subfield path resolution — partial path resolved to full path")
        void shouldResolveDeepSubfieldPathToFullPath() {

            // Given — "PersonalInfo.city" is partial; city is nested at PersonalInfo → address → city
            List<AIContextVariable> contextVars = buildTestContextVariables();

            // When
            Map<String, Object> expr = DefaultValueBuilder.buildExpression(
                    "PersonalInfo.city", "City", contextVars, "CONTEXT_VARIABLE");

            // Then
            assertNotNull(expr);
            assertEquals("Variable", expr.get("language"),
                    "Deep subfield path must produce language=Variable");
            String expression = (String) expr.get("expression");
            assertNotNull(expression);
            assertTrue(expression.contains("PersonalInfo"),
                    "Expression must reference PersonalInfo but was: " + expression);
            assertTrue(expression.contains("city"),
                    "Expression must reference city but was: " + expression);
            // The resolved full path must include the intermediate 'address' segment
            assertTrue(expression.contains("address"),
                    "Resolved expression must include intermediate 'address' segment but was: " + expression);
            LOGGER.info("Deep subfield resolved expression: {}", expression);
        }
    }
}
