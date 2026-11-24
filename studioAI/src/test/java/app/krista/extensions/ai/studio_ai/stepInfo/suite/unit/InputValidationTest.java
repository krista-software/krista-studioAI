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

package app.krista.extensions.ai.studio_ai.stepInfo.suite.unit;

import app.krista.extension.executor.ExtensionResponse;
import app.krista.extensions.ai.studio_ai.stepInfo.suite.base.BaseStepInfoTest;
import app.krista.extensions.ai.studio_ai.stepInfo.suite.base.ResponseValidator;
import app.krista.extensions.ai.studio_ai.stepInfo.suite.base.TestDataBuilder;
import app.krista.extensions.ai.studio_ai.stepTitle.ConstantForTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

/**
 * Validation tests for malformed or missing inputs at the {@code generateStepInfo} entry point.
 *
 * <p>The catalog request wraps every code path in a try/catch and converts thrown exceptions
 * into {@code FAILURE} responses with {@code SYSTEM_ERROR} type. These tests assert that
 * shape on each kind of bad input.</p>
 */
@Tag("step-info")
@DisplayName("Input Validation")
class InputValidationTest extends BaseStepInfoTest {

    @Test
    @DisplayName("validation_unknownStepId_failsWithSystemError")
    void validation_unknownStepId_failsWithSystemError() {

        String convDef = TestDataBuilder.conversationDefinitionFor(ConstantForTest.INFORM_A_PERSON);
        String opts = TestDataBuilder.options("Inform", "desc");

        ExtensionResponse response = generateStepInfo(convDef, "CS_does_not_exist", opts,
                TestDataBuilder.bothTypes(), "");

        ResponseValidator.assertFailure(response, ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR);
    }

    @Test
    @DisplayName("validation_malformedConversationDefinitionJson_failsWithSystemError")
    void validation_malformedConversationDefinitionJson_failsWithSystemError() {

        String malformed = "{ this is not valid json";

        ExtensionResponse response = generateStepInfo(malformed, "CS_any", "{}", TestDataBuilder.bothTypes(), "");

        ResponseValidator.assertFailure(response, ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR);
    }

    @Test
    @DisplayName("validation_malformedOptionsJson_failsWithSystemError")
    void validation_malformedOptionsJson_failsWithSystemError() {

        String stepJson = ConstantForTest.INFORM_A_PERSON;
        String convDef = TestDataBuilder.conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);

        ExtensionResponse response = generateStepInfo(convDef, stepId, "{ broken: json,", TestDataBuilder.bothTypes(), "");

        ResponseValidator.assertFailure(response, ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR);
    }

    @Test
    @DisplayName("validation_emptyStepsArray_failsWithSystemError")
    void validation_emptyStepsArray_failsWithSystemError() {

        String convDef = "{\"id\":{\"id\":\"CD_x\"},\"title\":\"t\",\"description\":\"d\","
                + "\"mainStepId\":{\"id\":\"CS_x\"},\"steps\":[]}";

        ExtensionResponse response = generateStepInfo(convDef, "CS_x", "{}", TestDataBuilder.bothTypes(), "");

        ResponseValidator.assertFailure(response, ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR);
    }

    @Test
    @DisplayName("validation_emptyTypeList_returnsOnlyPathKey")
    void validation_emptyTypeList_returnsOnlyPathKey() {

        String stepJson = ConstantForTest.INFORM_A_PERSON;
        String convDef = TestDataBuilder.conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = TestDataBuilder.options("Inform", "desc");

        // No types requested → for-loop body never executes; response contains only "path".
        ExtensionResponse response = generateStepInfo(convDef, stepId, opts, List.of(), "");

        ResponseValidator.assertSuccess(response);
        ResponseValidator.assertKeyAbsent(response, "Generated Step Title");
        ResponseValidator.assertKeyAbsent(response, "Generated Step Description");
    }

    @Test
    @DisplayName("validation_unknownTypeValue_isIgnored")
    void validation_unknownTypeValue_isIgnored() {

        String stepJson = ConstantForTest.INFORM_A_PERSON;
        String convDef = TestDataBuilder.conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = TestDataBuilder.options("Inform", "desc");
        // The for-loop only matches "Title" / "Description"; unknown values are silently ignored.
        List<String> bogus = List.of("Banana", "ChartType");

        ExtensionResponse response = generateStepInfo(convDef, stepId, opts, bogus, "");

        ResponseValidator.assertSuccess(response);
        ResponseValidator.assertKeyAbsent(response, "Generated Step Title");
        ResponseValidator.assertKeyAbsent(response, "Generated Step Description");
    }

    @Test
    @DisplayName("validation_typeListMixedKnownAndUnknown_processesKnown")
    void validation_typeListMixedKnownAndUnknown_processesKnown() {

        String stepJson = ConstantForTest.INFORM_A_PERSON;
        String convDef = TestDataBuilder.conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = TestDataBuilder.options("Inform", "desc");
        List<String> mixed = List.of("Title", "WhateverThisIs");

        ExtensionResponse response = generateStepInfo(convDef, stepId, opts, mixed, "");

        ResponseValidator.assertHasTitle(response);
        ResponseValidator.assertKeyAbsent(response, "Generated Step Description");
    }

    @Test
    @DisplayName("validation_typeAsRawString_failsWithSystemError")
    void validation_typeAsRawString_failsWithSystemError() {

        // The catalog method declares type as Object and casts to List<String>. A raw String
        // throws ClassCastException at the cast site.
        String stepJson = ConstantForTest.INFORM_A_PERSON;
        String convDef = TestDataBuilder.conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = TestDataBuilder.options("Inform", "desc");

        ExtensionResponse response = generateStepInfo(convDef, stepId, opts, "Title", "");

        ResponseValidator.assertFailure(response, ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR);
    }

    @Test
    @DisplayName("validation_optionsAsEmptyJson_acceptedWithDefaults")
    void validation_optionsAsEmptyJson_acceptedWithDefaults() {

        String stepJson = ConstantForTest.INFORM_A_PERSON;
        String convDef = TestDataBuilder.conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);

        // BaseStepTitleGenerator.getTitle() / getDescription() default to "" when the options
        // map is missing the keys — generation should still succeed.
        ExtensionResponse response = generateStepInfo(convDef, stepId, "{}", TestDataBuilder.bothTypes(), "");

        ResponseValidator.assertHasTitleAndDescription(response);
    }
}
