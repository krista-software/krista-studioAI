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

import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Comprehensive deterministic unit tests for {@link ManageInfoUtils}.
 * All methods under test are pure/stateless, so no test infrastructure or mocks are needed.
 */
class ManageInfoUtilsTest {

    // ---------------------------------------------------------------------------
    // getStringValue
    // ---------------------------------------------------------------------------

    @Nested
    class GetStringValue {

        @Test
        void keyExistsWithStringValue_returnsString() {

            Map<String, Object> map = Map.of("key", "hello");

            assertEquals("hello", ManageInfoUtils.getStringValue(map, "key"));
        }

        @Test
        void keyExistsWithIntegerValue_returnsToString() {

            Map<String, Object> map = Map.of("key", 123);

            assertEquals("123", ManageInfoUtils.getStringValue(map, "key"));
        }

        @Test
        void keyMissing_returnsNull() {

            Map<String, Object> map = Map.of("other", "value");

            assertNull(ManageInfoUtils.getStringValue(map, "key"));
        }

        @Test
        void valueIsNull_returnsNull() {

            Map<String, Object> map = new HashMap<>();
            map.put("key", null);

            assertNull(ManageInfoUtils.getStringValue(map, "key"));
        }
    }

    // ---------------------------------------------------------------------------
    // getIntValue
    // ---------------------------------------------------------------------------

    @Nested
    class GetIntValue {

        @Test
        void keyWithInteger_returnsIntValue() {

            Map<String, Object> map = Map.of("key", 42);

            assertEquals(42, ManageInfoUtils.getIntValue(map, "key", -1));
        }

        @Test
        void keyWithDouble_returnsIntValue() {

            Map<String, Object> map = Map.of("key", 3.7);

            assertEquals(3, ManageInfoUtils.getIntValue(map, "key", -1));
        }

        @Test
        void keyWithNumericString_returnsParsedInt() {

            Map<String, Object> map = Map.of("key", "100");

            assertEquals(100, ManageInfoUtils.getIntValue(map, "key", -1));
        }

        @Test
        void keyWithNonNumericString_returnsDefaultValue() {

            Map<String, Object> map = Map.of("key", "abc");

            assertEquals(-1, ManageInfoUtils.getIntValue(map, "key", -1));
        }

        @Test
        void keyMissing_returnsDefaultValue() {

            Map<String, Object> map = Map.of("other", 99);

            assertEquals(-1, ManageInfoUtils.getIntValue(map, "key", -1));
        }
    }

    // ---------------------------------------------------------------------------
    // isNumeric
    // ---------------------------------------------------------------------------

    @Nested
    class IsNumeric {

        @Test
        void nullInput_returnsFalse() {

            assertFalse(ManageInfoUtils.isNumeric(null));
        }

        @Test
        void emptyString_returnsFalse() {

            assertFalse(ManageInfoUtils.isNumeric(""));
        }

        @Test
        void whitespaceOnly_returnsFalse() {

            assertFalse(ManageInfoUtils.isNumeric("   "));
        }

        @Test
        void integerString_returnsTrue() {

            assertTrue(ManageInfoUtils.isNumeric("123"));
        }

        @Test
        void decimalString_returnsTrue() {

            assertTrue(ManageInfoUtils.isNumeric("3.14"));
        }

        @Test
        void negativeIntegerString_returnsTrue() {

            assertTrue(ManageInfoUtils.isNumeric("-5"));
        }

        @Test
        void alphabeticString_returnsFalse() {

            assertFalse(ManageInfoUtils.isNumeric("abc"));
        }

        @Test
        void multipleDecimalPoints_returnsFalse() {

            assertFalse(ManageInfoUtils.isNumeric("12.34.56"));
        }
    }

    // ---------------------------------------------------------------------------
    // getYieldValue
    // ---------------------------------------------------------------------------

    @Nested
    class GetYieldValue {

        @Test
        void nullFieldType_returnsText() {

            assertEquals("Text", ManageInfoUtils.getYieldValue(null));
        }

        @Test
        void numberFieldType_returnsDouble() {

            assertEquals("Double", ManageInfoUtils.getYieldValue("Number"));
        }

        @Test
        void currencyFieldType_returnsDouble() {

            assertEquals("Double", ManageInfoUtils.getYieldValue("Currency"));
        }

        @Test
        void switchFieldType_returnsBoolean() {

            assertEquals("Boolean", ManageInfoUtils.getYieldValue("Switch"));
        }

        @Test
        void booleanFieldType_returnsBoolean() {

            assertEquals("Boolean", ManageInfoUtils.getYieldValue("Boolean"));
        }

        @Test
        void dateFieldType_returnsDate() {

            assertEquals("Date", ManageInfoUtils.getYieldValue("Date"));
        }

        @Test
        void timeFieldType_returnsTime() {

            assertEquals("Time", ManageInfoUtils.getYieldValue("Time"));
        }

        @Test
        void dateTimeFieldType_returnsDateTime() {

            assertEquals("DateTime", ManageInfoUtils.getYieldValue("DateTime"));
        }

        @Test
        void textFieldType_returnsText() {

            assertEquals("Text", ManageInfoUtils.getYieldValue("Text"));
        }

        @Test
        void emailFieldType_returnsText() {

            assertEquals("Text", ManageInfoUtils.getYieldValue("Email"));
        }

        @Test
        void unknownFieldType_returnsText() {

            assertEquals("Text", ManageInfoUtils.getYieldValue("anything"));
        }
    }

    // ---------------------------------------------------------------------------
    // toCamelCase
    // ---------------------------------------------------------------------------

    @Nested
    class ToCamelCase {

        @Test
        void nullInput_returnsNull() {

            assertNull(ManageInfoUtils.toCamelCase(null));
        }

        @Test
        void emptyString_returnsEmptyString() {

            assertEquals("", ManageInfoUtils.toCamelCase(""));
        }

        @Test
        void singleUppercaseChar_returnsLowercase() {

            assertEquals("a", ManageInfoUtils.toCamelCase("A"));
        }

        @Test
        void titleCaseWord_returnsLowercaseFirst() {

            assertEquals("street", ManageInfoUtils.toCamelCase("Street"));
        }

        @Test
        void multiWordPascalCase_lowercasesFirstChar() {

            assertEquals("postalCode", ManageInfoUtils.toCamelCase("PostalCode"));
        }

        @Test
        void alreadyLowercase_returnsUnchanged() {

            assertEquals("already", ManageInfoUtils.toCamelCase("already"));
        }
    }

    // ---------------------------------------------------------------------------
    // getVariable
    // ---------------------------------------------------------------------------

    @Nested
    class GetVariable {

        @Test
        void nullInput_returnsNull() {

            assertNull(ManageInfoUtils.getVariable(null));
        }

        @Test
        void simpleVariableName_returnsCurrentPrefixed() {

            assertEquals("current.myVar", ManageInfoUtils.getVariable("myVar"));
        }

        @Test
        void alphanumericVariableName_returnsCurrentPrefixed() {

            assertEquals("current.text1", ManageInfoUtils.getVariable("text1"));
        }
    }

    // ---------------------------------------------------------------------------
    // getScopeVariable (single-arg)
    // ---------------------------------------------------------------------------

    @Nested
    class GetScopeVariableSingleArg {

        @Test
        void nullInput_returnsNull() {

            assertNull(ManageInfoUtils.getScopeVariable(null));
        }

        @Test
        void simpleVariableName_returnsCurrentScopeExpression() {

            assertEquals(
                    "vars.inScope(\"current\").get(\"text1\")",
                    ManageInfoUtils.getScopeVariable("text1")
            );
        }

        @Test
        void dotNotationPath_returnsChainedGetExpression() {

            assertEquals(
                    "vars.inScope(\"current\").get(\"active user\").get(\"Name\")",
                    ManageInfoUtils.getScopeVariable("active user.Name")
            );
        }
    }

    // ---------------------------------------------------------------------------
    // getScopeVariable (two-arg: variableName + contextVariables)
    // ---------------------------------------------------------------------------

    @Nested
    class GetScopeVariableTwoArg {

        @Test
        void nullVariableName_returnsNull() {

            List<AIContextVariable> context = List.of(new AIContextVariable("text1", "Text"));

            assertNull(ManageInfoUtils.getScopeVariable(null, context));
        }

        @Test
        void variableWithNoScope_usesCurrentScope() {

            List<AIContextVariable> context = List.of(new AIContextVariable("text1", "Text"));

            assertEquals(
                    "vars.inScope(\"current\").get(\"text1\")",
                    ManageInfoUtils.getScopeVariable("text1", context)
            );
        }

        @Test
        void variableWithEnvScope_usesEnvScope() {

            AIContextVariable activeUser = new AIContextVariable(
                    "active user", "Text", "env", null, null
            );
            List<AIContextVariable> context = List.of(activeUser);

            assertEquals(
                    "vars.inScope(\"env\").get(\"active user\")",
                    ManageInfoUtils.getScopeVariable("active user", context)
            );
        }

        @Test
        void dotNotationWithEnvScopedBase_usesEnvScopeWithChainedGets() {

            AIContextVariable activeUser = new AIContextVariable(
                    "active user", "Text", "env", null, null
            );
            List<AIContextVariable> context = List.of(activeUser);

            assertEquals(
                    "vars.inScope(\"env\").get(\"active user\").get(\"Name\")",
                    ManageInfoUtils.getScopeVariable("active user.Name", context)
            );
        }

        @Test
        void unknownVariableWithEmptyContext_usesCurrentScope() {

            assertEquals(
                    "vars.inScope(\"current\").get(\"unknown\")",
                    ManageInfoUtils.getScopeVariable("unknown", Collections.emptyList())
            );
        }
    }

    // ---------------------------------------------------------------------------
    // resolveScope
    // ---------------------------------------------------------------------------

    @Nested
    class ResolveScope {

        @Test
        void nullVariableName_returnsCurrent() {

            List<AIContextVariable> context = List.of(new AIContextVariable("text1", "Text"));

            assertEquals("current", ManageInfoUtils.resolveScope(null, context));
        }

        @Test
        void nullContextVariables_returnsCurrent() {

            assertEquals("current", ManageInfoUtils.resolveScope("text1", null));
        }

        @Test
        void variableWithEmptyScope_returnsCurrent() {

            AIContextVariable var = new AIContextVariable("text1", "Text", "", null, null);
            List<AIContextVariable> context = List.of(var);

            assertEquals("current", ManageInfoUtils.resolveScope("text1", context));
        }

        @Test
        void variableWithNullScope_returnsCurrent() {

            // Two-arg constructor leaves scope null
            AIContextVariable var = new AIContextVariable("text1", "Text");
            List<AIContextVariable> context = List.of(var);

            assertEquals("current", ManageInfoUtils.resolveScope("text1", context));
        }

        @Test
        void variableWithEnvScope_returnsEnv() {

            AIContextVariable activeUser = new AIContextVariable(
                    "active user", "Text", "env", null, null
            );
            List<AIContextVariable> context = List.of(activeUser);

            assertEquals("env", ManageInfoUtils.resolveScope("active user", context));
        }

        @Test
        void dotNotationExtractsBaseNameForScopeLookup() {

            AIContextVariable activeUser = new AIContextVariable(
                    "active user", "Text", "env", null, null
            );
            List<AIContextVariable> context = List.of(activeUser);

            assertEquals("env", ManageInfoUtils.resolveScope("active user.Name", context));
        }
    }

    // ---------------------------------------------------------------------------
    // resolveFullVariablePath
    // ---------------------------------------------------------------------------

    @Nested
    class ResolveFullVariablePath {

        @Test
        void nullVariableName_returnsNull() {

            List<AIContextVariable> context = List.of(new AIContextVariable("text1", "Text"));

            assertNull(ManageInfoUtils.resolveFullVariablePath(null, context));
        }

        @Test
        void pass1ExactRootMatch_returnsVariableAsIs() {

            List<AIContextVariable> context = List.of(new AIContextVariable("text1", "Text"));

            assertEquals("text1", ManageInfoUtils.resolveFullVariablePath("text1", context));
        }

        @Test
        void pass2ExactSubfieldMatch_returnsFullDotPath() {

            AIContextVariable sub = new AIContextVariable("customer_order", "Text");
            AIContextVariable root = new AIContextVariable("Customer details", "MultiField", List.of(sub));
            List<AIContextVariable> context = List.of(root);

            assertEquals(
                    "Customer details.customer_order",
                    ManageInfoUtils.resolveFullVariablePath("customer_order", context)
            );
        }

        @Test
        void pass3CaseInsensitiveRootMatch_returnsActualRootName() {

            List<AIContextVariable> context = List.of(new AIContextVariable("Text1", "Text"));

            assertEquals("Text1", ManageInfoUtils.resolveFullVariablePath("text1", context));
        }

        @Test
        void pass4CaseInsensitiveSubfieldMatch_returnsFullDotPath() {

            AIContextVariable sub = new AIContextVariable("customer_order", "Text");
            AIContextVariable root = new AIContextVariable("Customer details", "MultiField", List.of(sub));
            List<AIContextVariable> context = List.of(root);

            assertEquals(
                    "Customer details.customer_order",
                    ManageInfoUtils.resolveFullVariablePath("Customer_Order", context)
            );
        }

        @Test
        void notFoundAnywhere_returnsOriginalName() {

            List<AIContextVariable> context = List.of(new AIContextVariable("text1", "Text"));

            assertEquals("nonexistent", ManageInfoUtils.resolveFullVariablePath("nonexistent", context));
        }

        @Test
        void alreadyHasDotPath_skipsResolutionAndReturnsAsIs() {

            List<AIContextVariable> context = List.of(new AIContextVariable("already", "Text"));

            assertEquals(
                    "already.dotted.path",
                    ManageInfoUtils.resolveFullVariablePath("already.dotted.path", context)
            );
        }

        @Test
        void nullContextVariables_returnsVariableNameUnchanged() {

            assertEquals("text1", ManageInfoUtils.resolveFullVariablePath("text1", null));
        }
    }

    // ---------------------------------------------------------------------------
    // variableExistsInContext
    // ---------------------------------------------------------------------------

    @Nested
    class VariableExistsInContext {

        @Test
        void nullVariableName_returnsFalse() {

            List<AIContextVariable> context = List.of(new AIContextVariable("text1", "Text"));

            assertFalse(ManageInfoUtils.variableExistsInContext(null, context));
        }

        @Test
        void nullContextVariables_returnsFalse() {

            assertFalse(ManageInfoUtils.variableExistsInContext("text1", null));
        }

        @Test
        void exactRootMatch_returnsTrue() {

            List<AIContextVariable> context = List.of(new AIContextVariable("text1", "Text"));

            assertTrue(ManageInfoUtils.variableExistsInContext("text1", context));
        }

        @Test
        void caseInsensitiveRootMatch_returnsTrue() {

            List<AIContextVariable> context = List.of(new AIContextVariable("text1", "Text"));

            assertTrue(ManageInfoUtils.variableExistsInContext("TEXT1", context));
        }

        @Test
        void subfieldMatch_returnsTrue() {

            AIContextVariable sub = new AIContextVariable("customer_order", "Text");
            AIContextVariable root = new AIContextVariable("Customer details", "MultiField", List.of(sub));
            List<AIContextVariable> context = List.of(root);

            assertTrue(ManageInfoUtils.variableExistsInContext("customer_order", context));
        }

        @Test
        void notFound_returnsFalse() {

            List<AIContextVariable> context = List.of(new AIContextVariable("text1", "Text"));

            assertFalse(ManageInfoUtils.variableExistsInContext("nonexistent", context));
        }

        @Test
        void dottedPathChecksBaseNameAtRoot_returnsTrue() {

            List<AIContextVariable> context = List.of(new AIContextVariable("dotted", "MultiField", Collections.emptyList()));

            assertTrue(ManageInfoUtils.variableExistsInContext("dotted.path", context));
        }
    }

    // ---------------------------------------------------------------------------
    // getInfoType
    // ---------------------------------------------------------------------------

    @Nested
    class GetInfoType {

        @Test
        void nullFieldType_returnsNull() {

            assertNull(ManageInfoUtils.getInfoType(null));
        }

        @Test
        void addressFieldType_returnsComplex() {

            assertEquals("Complex", ManageInfoUtils.getInfoType("Address"));
        }

        @Test
        void dateRangeFieldType_returnsComplex() {

            assertEquals("Complex", ManageInfoUtils.getInfoType("DateRange"));
        }

        @Test
        void dateTimeRangeFieldType_returnsComplex() {

            assertEquals("Complex", ManageInfoUtils.getInfoType("DateTimeRange"));
        }

        @Test
        void locationFieldType_returnsComplex() {

            assertEquals("Complex", ManageInfoUtils.getInfoType("Location"));
        }

        @Test
        void multiFieldFieldType_returnsComplex() {

            assertEquals("Complex", ManageInfoUtils.getInfoType("MultiField"));
        }

        @Test
        void listFieldType_returnsList() {

            assertEquals("List", ManageInfoUtils.getInfoType("List"));
        }

        @Test
        void entityFieldType_returnsEntity() {

            assertEquals("Entity", ManageInfoUtils.getInfoType("Entity"));
        }

        @Test
        void textFieldType_returnsSimple() {

            assertEquals("Simple", ManageInfoUtils.getInfoType("Text"));
        }

        @Test
        void numberFieldType_returnsSimple() {

            assertEquals("Simple", ManageInfoUtils.getInfoType("Number"));
        }

        @Test
        void emailFieldType_returnsSimple() {

            assertEquals("Simple", ManageInfoUtils.getInfoType("Email"));
        }
    }

    // ---------------------------------------------------------------------------
    // needsQuotesForConstant
    // ---------------------------------------------------------------------------

    @Nested
    class NeedsQuotesForConstant {

        @Test
        void nullFieldType_returnsFalse() {

            assertFalse(ManageInfoUtils.needsQuotesForConstant(null));
        }

        @Test
        void personFieldType_returnsTrue() {

            assertTrue(ManageInfoUtils.needsQuotesForConstant("Person"));
        }

        @Test
        void emailFieldType_returnsTrue() {

            assertTrue(ManageInfoUtils.needsQuotesForConstant("Email"));
        }

        @Test
        void properNounFieldType_returnsTrue() {

            assertTrue(ManageInfoUtils.needsQuotesForConstant("ProperNoun"));
        }

        @Test
        void identifierFieldType_returnsTrue() {

            assertTrue(ManageInfoUtils.needsQuotesForConstant("Identifier"));
        }

        @Test
        void streetFieldType_returnsTrue() {

            assertTrue(ManageInfoUtils.needsQuotesForConstant("Street"));
        }

        @Test
        void street2FieldType_returnsTrue() {

            assertTrue(ManageInfoUtils.needsQuotesForConstant("Street2"));
        }

        @Test
        void cityFieldType_returnsTrue() {

            assertTrue(ManageInfoUtils.needsQuotesForConstant("City"));
        }

        @Test
        void stateFieldType_returnsTrue() {

            assertTrue(ManageInfoUtils.needsQuotesForConstant("State"));
        }

        @Test
        void postalCodeFieldType_returnsTrue() {

            assertTrue(ManageInfoUtils.needsQuotesForConstant("PostalCode"));
        }

        @Test
        void countryFieldType_returnsTrue() {

            assertTrue(ManageInfoUtils.needsQuotesForConstant("Country"));
        }

        @Test
        void pickOneFieldType_returnsTrue() {

            assertTrue(ManageInfoUtils.needsQuotesForConstant("PickOne"));
        }

        @Test
        void numberFieldType_returnsFalse() {

            assertFalse(ManageInfoUtils.needsQuotesForConstant("Number"));
        }

        @Test
        void textFieldType_returnsFalse() {

            assertFalse(ManageInfoUtils.needsQuotesForConstant("Text"));
        }

        @Test
        void dateFieldType_returnsFalse() {

            assertFalse(ManageInfoUtils.needsQuotesForConstant("Date"));
        }
    }

    // ---------------------------------------------------------------------------
    // isComplexFieldType
    // ---------------------------------------------------------------------------

    @Nested
    class IsComplexFieldType {

        @Test
        void nullFieldType_returnsFalse() {

            assertFalse(ManageInfoUtils.isComplexFieldType(null));
        }

        @Test
        void addressFieldType_returnsTrue() {

            assertTrue(ManageInfoUtils.isComplexFieldType("Address"));
        }

        @Test
        void dateRangeFieldType_returnsTrue() {

            assertTrue(ManageInfoUtils.isComplexFieldType("DateRange"));
        }

        @Test
        void dateTimeRangeFieldType_returnsTrue() {

            assertTrue(ManageInfoUtils.isComplexFieldType("DateTimeRange"));
        }

        @Test
        void locationFieldType_returnsTrue() {

            assertTrue(ManageInfoUtils.isComplexFieldType("Location"));
        }

        @Test
        void multiFieldFieldType_returnsFalse() {

            // MultiField is NOT in isComplexFieldType — distinct from getInfoType
            assertFalse(ManageInfoUtils.isComplexFieldType("MultiField"));
        }

        @Test
        void textFieldType_returnsFalse() {

            assertFalse(ManageInfoUtils.isComplexFieldType("Text"));
        }
    }

    // ---------------------------------------------------------------------------
    // getComplexFieldYieldValue
    // ---------------------------------------------------------------------------

    @Nested
    class GetComplexFieldYieldValue {

        @Test
        void nullType_returnsAddressDefault() {

            assertEquals(
                    "com.krista.net.model.fieldschemas.Address",
                    ManageInfoUtils.getComplexFieldYieldValue(null)
            );
        }

        @Test
        void addressType_returnsAddressYieldValue() {

            assertEquals(
                    "com.krista.net.model.fieldschemas.Address",
                    ManageInfoUtils.getComplexFieldYieldValue("Address")
            );
        }

        @Test
        void dateRangeType_returnsDateRangeYieldValue() {

            assertEquals(
                    "com.krista.net.model.fieldschemas.DateRange",
                    ManageInfoUtils.getComplexFieldYieldValue("DateRange")
            );
        }

        @Test
        void dateTimeRangeType_returnsDateTimeRangeYieldValue() {

            assertEquals(
                    "com.krista.net.model.fieldschemas.DateTimeRange",
                    ManageInfoUtils.getComplexFieldYieldValue("DateTimeRange")
            );
        }

        @Test
        void locationType_returnsLocationYieldValue() {

            assertEquals(
                    "com.krista.net.model.fieldschemas.Location",
                    ManageInfoUtils.getComplexFieldYieldValue("Location")
            );
        }

        @Test
        void customType_appendsTypeToPackagePath() {

            assertEquals(
                    "com.krista.net.model.fieldschemas.CustomType",
                    ManageInfoUtils.getComplexFieldYieldValue("CustomType")
            );
        }
    }

    // ---------------------------------------------------------------------------
    // normalizePosition
    // ---------------------------------------------------------------------------

    @Nested
    class NormalizePosition {

        @Test
        void nullPosition_returnsBeginning() {

            assertEquals("Beginning", ManageInfoUtils.normalizePosition(null, 0));
        }

        @Test
        void fixedAtIndexZero_returnsBeginning() {

            assertEquals("Beginning", ManageInfoUtils.normalizePosition("FIXED", 0));
        }

        @Test
        void fixedAtIndexNonZero_returnsFixed() {

            assertEquals("Fixed", ManageInfoUtils.normalizePosition("FIXED", 1));
        }

        @Test
        void endPosition_returnsEnd() {

            assertEquals("End", ManageInfoUtils.normalizePosition("END", 0));
        }

        @Test
        void beginningPosition_returnsBeginning() {

            assertEquals("Beginning", ManageInfoUtils.normalizePosition("BEGINNING", 0));
        }

        @Test
        void lowercaseEnd_normalizesToEnd() {

            assertEquals("End", ManageInfoUtils.normalizePosition("end", 0));
        }

        @Test
        void unknownPosition_capitalizesFirstLetter() {

            assertEquals("Something", ManageInfoUtils.normalizePosition("something", 0));
        }
    }

    // ---------------------------------------------------------------------------
    // findContextVariable
    // ---------------------------------------------------------------------------

    @Nested
    class FindContextVariable {

        @Test
        void nullList_returnsNull() {

            assertNull(ManageInfoUtils.findContextVariable(null, "text1"));
        }

        @Test
        void nullName_returnsNull() {

            List<AIContextVariable> context = List.of(new AIContextVariable("text1", "Text"));

            assertNull(ManageInfoUtils.findContextVariable(context, null));
        }

        @Test
        void nameExistsInList_returnsVariable() {

            AIContextVariable expected = new AIContextVariable("text1", "Text");
            List<AIContextVariable> context = List.of(expected);

            AIContextVariable result = ManageInfoUtils.findContextVariable(context, "text1");

            assertNotNull(result);
            assertEquals("text1", result.getName());
        }

        @Test
        void nameMissingFromList_returnsNull() {

            List<AIContextVariable> context = List.of(new AIContextVariable("text1", "Text"));

            assertNull(ManageInfoUtils.findContextVariable(context, "missing"));
        }

        @Test
        void matchIsCaseSensitive_wrongCaseReturnsNull() {

            List<AIContextVariable> context = List.of(new AIContextVariable("text1", "Text"));

            // findContextVariable uses exact (case-sensitive) equality
            assertNull(ManageInfoUtils.findContextVariable(context, "Text1"));
        }
    }

    // ---------------------------------------------------------------------------
    // shouldFormatAsList
    // ---------------------------------------------------------------------------

    @Nested
    class ShouldFormatAsList {

        @Test
        void nullValue_returnsFalse() {

            assertFalse(ManageInfoUtils.shouldFormatAsList(null, "fruits", "Text"));
        }

        @Test
        void nullFieldName_returnsFalse() {

            assertFalse(ManageInfoUtils.shouldFormatAsList("apple,banana", null, "Text"));
        }

        @Test
        void commaValueWithFruitsFieldName_returnsTrue() {

            assertTrue(ManageInfoUtils.shouldFormatAsList("apple,banana", "fruits", "Text"));
        }

        @Test
        void commaValueWithItemsFieldName_returnsTrue() {

            assertTrue(ManageInfoUtils.shouldFormatAsList("apple,banana", "items", "Text"));
        }

        @Test
        void commaValueWithFavFieldName_returnsTrue() {

            assertTrue(ManageInfoUtils.shouldFormatAsList("apple,banana", "favFruits", "Text"));
        }

        @Test
        void jsonArrayValueWithListIndicatorFieldName_returnsTrue() {

            assertTrue(ManageInfoUtils.shouldFormatAsList("[\"a\",\"b\"]", "myList", "Text"));
        }

        @Test
        void singleValueWithListFieldName_returnsFalse() {

            // No comma, no JSON array — not a list regardless of field name
            assertFalse(ManageInfoUtils.shouldFormatAsList("single", "fruits", "Text"));
        }

        @Test
        void emailValueWithEmailsFieldName_returnsFalse() {

            // Contains '@' so looksLikeSimpleList is false, and "emails" has no list indicator keywords
            assertFalse(ManageInfoUtils.shouldFormatAsList("test@email.com", "emails", "Text"));
        }
    }
}
