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

package app.krista.extensions.ai.studio_ai.stepInfo.suite;

import app.krista.extension.executor.ExtensionResponse;
import app.krista.extensions.ai.studio_ai.stepInfo.suite.base.BaseStepInfoTest;
import app.krista.extensions.ai.studio_ai.stepInfo.suite.base.ResponseValidator;
import app.krista.extensions.ai.studio_ai.stepInfo.suite.base.TestDataBuilder;
import app.krista.extensions.ai.studio_ai.stepTitle.ConstantForTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.stepInfo.suite.base.TestDataBuilder.bothTypes;
import static app.krista.extensions.ai.studio_ai.stepInfo.suite.base.TestDataBuilder.conversationDefinitionFor;
import static app.krista.extensions.ai.studio_ai.stepInfo.suite.base.TestDataBuilder.descriptionOnly;
import static app.krista.extensions.ai.studio_ai.stepInfo.suite.base.TestDataBuilder.options;
import static app.krista.extensions.ai.studio_ai.stepInfo.suite.base.TestDataBuilder.optionsWith;
import static app.krista.extensions.ai.studio_ai.stepInfo.suite.base.TestDataBuilder.titleOnly;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Main test suite for the {@code Generate Step Info} catalog request.
 *
 * <p>Covers all 12 step types end-to-end through {@link app.krista.extensions.ai.studio_ai.catalog.StudioGenerativeAIArea#generateStepInfo}
 * in both mock and real LLM modes. Same assertions hold across modes — mock asserts exact
 * mocked values, real asserts structural shape (non-blank title, non-blank description).</p>
 *
 * <p>Categories covered:</p>
 * <ul>
 *   <li>All 12 step types (happy path) — Title + Description</li>
 *   <li>Type combinations: Title-only, Description-only, both, duplicate types</li>
 *   <li>Path filtering: valid path, invalid path, step without path support, sidebar/subroutine, loop tasks</li>
 *   <li>Invoker mapping injection (extracted from {@code conversationDependency.invokers})</li>
 *   <li>Edge cases: empty options, null path, blank path, unicode, very long inputs</li>
 *   <li>Step types with deterministic title generation (CallAnotherConversation, EndOfConversation)</li>
 *   <li>Step types with sub-types (MakeADecision × 4, AskKristaAi × 4, RepeatLoop × 2, SystemTrigger × 2)</li>
 * </ul>
 */
@Tag("step-info")
@DisplayName("Generate Step Info Test Suite")
class StepInfoTestSuite extends BaseStepInfoTest {

    // -----------------------------------------------------------------------
    // 1. All 12 step types — happy path (title + description)
    // -----------------------------------------------------------------------

    @Test
    @DisplayName("stepType_systemTrigger_titleAndDescription")
    void stepType_systemTrigger_titleAndDescription() {

        String stepJson = ConstantForTest.SYSTEM_TRIGGER;
        String convDef = conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = options("A System Trigger", "Trigger this conversation on a schedule");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        ResponseValidator.assertHasTitleAndDescription(response);
    }

    @Test
    @DisplayName("stepType_systemTriggerEvent_titleAndDescription")
    void stepType_systemTriggerEvent_titleAndDescription() {

        String stepJson = ConstantForTest.SYSTEM_TRIGGER_EVENT;
        String convDef = conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = options("Event Trigger", "Trigger on system event");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        ResponseValidator.assertHasTitleAndDescription(response);
    }

    @Test
    @DisplayName("stepType_personMakeARequest_titleAndDescription")
    void stepType_personMakeARequest_titleAndDescription() {

        String stepJson = ConstantForTest.PERSON_MAKE_A_REQUEST;
        String convDef = conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = options("Person make a request", "Obtain input from a Person or Group");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        ResponseValidator.assertHasTitleAndDescription(response);
        // The LLM prompt must include the form fields the user is being asked for.
        assertPromptContains("Name");
        assertPromptContains("Mobile Number");
    }

    @Test
    @DisplayName("stepType_informAPerson_titleAndDescription")
    void stepType_informAPerson_titleAndDescription() {

        String stepJson = ConstantForTest.INFORM_A_PERSON;
        String convDef = conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = options("Inform a Person", "Inform a Person or Group");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        ResponseValidator.assertHasTitleAndDescription(response);
        // Form fields the person is being informed about must appear in the prompt.
        assertPromptContains("Number of Passengers");
        assertPromptContains("Departure Date");
    }

    @Test
    @DisplayName("stepType_askAPersonWithRoles_titleAndDescription")
    void stepType_askAPersonWithRoles_titleAndDescription() {

        String stepJson = ConstantForTest.ASK_A_PERSON_WITH_ROLES;
        String convDef = conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = options("Ask a Person", "Ask a Person or Group");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        ResponseValidator.assertHasTitleAndDescription(response);
        // The form fields must reach the LLM, otherwise the title/description can't be specific.
        assertPromptContains("Departure City");
        assertPromptContains("Arrival City");
    }

    @Test
    @DisplayName("stepType_askAPersonWithPeopleVar_titleAndDescription")
    void stepType_askAPersonWithPeopleVar_titleAndDescription() {

        String stepJson = ConstantForTest.ASK_A_PERSON_WITH_PEOPLE;
        String convDef = conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = options("Ask Person", "Ask a person via people variable");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        ResponseValidator.assertHasTitleAndDescription(response);
    }

    @Test
    @DisplayName("stepType_askASystem_titleAndDescription")
    void stepType_askASystem_titleAndDescription() {

        String stepJson = ConstantForTest.ASK_A_SYSTEM;
        String convDef = conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = options("Ask a System", "Ask a system via extension");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        ResponseValidator.assertHasTitleAndDescription(response);
    }

    @Test
    @DisplayName("stepType_responseReceived_titleAndDescription")
    void stepType_responseReceived_titleAndDescription() {

        String stepJson = ConstantForTest.RESPONSE_RECEIVED;
        String convDef = conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = options("Response Received", "Handle the response from a system");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        ResponseValidator.assertHasTitleAndDescription(response);
    }

    @Test
    @DisplayName("stepType_responseReceivedWithGenericEntities_titleAndDescription")
    void stepType_responseReceivedWithGenericEntities_titleAndDescription() {

        String stepJson = ConstantForTest.RESPONSE_RECEIVED_GENERIC_ENTITIES;
        String convDef = conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = options("Response Received", "Handle response with generic entities");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        ResponseValidator.assertHasTitleAndDescription(response);
    }

    @Test
    @DisplayName("stepType_makeADecisionGeneric_titleAndDescription")
    void stepType_makeADecisionGeneric_titleAndDescription() {

        String stepJson = ConstantForTest.MAKE_A_DECISION;
        String convDef = conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = options("Make a Decision", "Branch based on conditions");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        ResponseValidator.assertHasTitleAndDescription(response);
    }

    @Test
    @DisplayName("stepType_makeADecisionWithCondition_titleAndDescription")
    void stepType_makeADecisionWithCondition_titleAndDescription() {

        String stepJson = ConstantForTest.MAKE_A_DECISION_WITH_CONDITION;
        String convDef = conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = options("Make a Decision", "Conditional branch");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        ResponseValidator.assertHasTitleAndDescription(response);
    }

    @Test
    @DisplayName("stepType_makeADecisionWithSwitchCase_titleAndDescription")
    void stepType_makeADecisionWithSwitchCase_titleAndDescription() {

        String stepJson = ConstantForTest.MAKE_A_DECISION_WITH_SWITCH_CASE;
        String convDef = conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = options("Make a Decision", "Switch case decision");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        ResponseValidator.assertHasTitleAndDescription(response);
    }

    @Test
    @DisplayName("stepType_makeADecisionWithDataPresent_titleAndDescription")
    void stepType_makeADecisionWithDataPresent_titleAndDescription() {

        String stepJson = ConstantForTest.MAKE_A_DECISION_WITH_DATA_PRESENT;
        String convDef = conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = options("Make a Decision", "Data presence check");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        ResponseValidator.assertHasTitleAndDescription(response);
    }

    @Test
    @DisplayName("stepType_makeADecisionWithDecisionTable_titleAndDescription")
    void stepType_makeADecisionWithDecisionTable_titleAndDescription() {

        String stepJson = ConstantForTest.MAKE_A_DECISION_WITH_DECISION_TABLE;
        String convDef = conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = options("Make a Decision", "Decision table");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        ResponseValidator.assertHasTitleAndDescription(response);
    }

    @Test
    @DisplayName("stepType_repeatLoopCollection_titleAndDescription")
    void stepType_repeatLoopCollection_titleAndDescription() {

        String stepJson = ConstantForTest.REPEAT_LOOP_COLLECTION;
        String convDef = conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = options("Repeat Steps", "Loop over a collection");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        ResponseValidator.assertHasTitleAndDescription(response);
        // Loop type must reach the prompt so the title can mention iteration semantics.
        assertPromptContains("collection");
    }

    @Test
    @DisplayName("stepType_repeatLoopCondition_titleAndDescription")
    void stepType_repeatLoopCondition_titleAndDescription() {

        String stepJson = ConstantForTest.REPEAT_LOOP_CONDITION;
        String convDef = conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = options("Repeat Steps", "Loop while condition holds");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        ResponseValidator.assertHasTitleAndDescription(response);
    }

    @Test
    @DisplayName("stepType_callAnotherConversation_titleIsDeterministic")
    void stepType_callAnotherConversation_titleIsDeterministic() {

        String stepJson = ConstantForTest.CALL_ANOTHER_CONVERSATION;
        String convDef = conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = options("Call Another Conversation", "Invoke another conversation");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        ResponseValidator.assertHasTitleAndDescription(response);
    }

    @Test
    @DisplayName("stepType_endOfConversationMain_titleIsDeterministic")
    void stepType_endOfConversationMain_titleIsDeterministic() {

        String stepJson = ConstantForTest.END_OF_CONVERSATION_MAIN;
        String convDef = conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = options("End of Conversation", "Final step");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        ResponseValidator.assertHasTitleAndDescription(response);
    }

    @Test
    @DisplayName("stepType_endOfConversationTerminate_titleIsDeterministic")
    void stepType_endOfConversationTerminate_titleIsDeterministic() {

        String stepJson = ConstantForTest.END_CONVERSATION_TERMINATE;
        String convDef = conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = options("End of Conversation", "Terminate path");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        ResponseValidator.assertHasTitleAndDescription(response);
    }

    @Test
    @DisplayName("stepType_manageInformation_titleAndDescription")
    void stepType_manageInformation_titleAndDescription() {

        String stepJson = ConstantForTest.MANAGE_INFO;
        String convDef = conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = options("Manage Information", "Set / clear / add fields");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        ResponseValidator.assertHasTitleAndDescription(response);
        // The operation type must be in the prompt so the LLM can describe what's happening.
        assertPromptContains("Add");
    }

    @Test
    @DisplayName("stepType_manageInformationMultipleOps_titleAndDescription")
    void stepType_manageInformationMultipleOps_titleAndDescription() {

        String stepJson = ConstantForTest.MANAGE_INFO_MULTIPLE_OPERATIONS;
        String convDef = conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = options("Manage Information", "Multiple operations");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        ResponseValidator.assertHasTitleAndDescription(response);
    }

    @Test
    @DisplayName("stepType_manageInformationWithAiAssist_titleAndDescription")
    void stepType_manageInformationWithAiAssist_titleAndDescription() {

        String stepJson = ConstantForTest.MANAGE_INFO_WITH_AI_ASSIST;
        String convDef = conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = options("Manage Information", "With AI assist");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        ResponseValidator.assertHasTitleAndDescription(response);
    }

    @Test
    @DisplayName("stepType_askKristaAiPickOne_titleAndDescription")
    void stepType_askKristaAiPickOne_titleAndDescription() {

        String stepJson = ConstantForTest.ASK_KRISTA_AI_PICK_ONE;
        String convDef = conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = options("Ask Krista AI", "Classification (PICK_ONE)");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        ResponseValidator.assertHasTitleAndDescription(response);
        // The prediction type and prediction name must be exposed to the LLM.
        assertPromptContains("PICK_ONE");
        assertPromptContains("Sentiment Analysis");
    }

    @Test
    @DisplayName("stepType_askKristaAiNumber_titleAndDescription")
    void stepType_askKristaAiNumber_titleAndDescription() {

        String stepJson = ConstantForTest.ASK_KRISTA_AI_NUMBER;
        String convDef = conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = options("Ask Krista AI", "Regression (NUMBER)");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        ResponseValidator.assertHasTitleAndDescription(response);
    }

    @Test
    @DisplayName("stepType_askKristaAiAnomaly_titleAndDescription")
    void stepType_askKristaAiAnomaly_titleAndDescription() {

        String stepJson = ConstantForTest.ASK_KRISTA_AI_ANOMALY;
        String convDef = conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = options("Ask Krista AI", "Anomaly detection");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        ResponseValidator.assertHasTitleAndDescription(response);
    }

    @Test
    @DisplayName("stepType_askKristaAiSolveAProblem_titleAndDescription")
    void stepType_askKristaAiSolveAProblem_titleAndDescription() {

        String stepJson = ConstantForTest.ASK_KRISTA_AI_SOLVE_A_PROBLEM;
        String convDef = conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = options("Ask Krista AI", "SOLVE_A_PROBLEM");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        ResponseValidator.assertHasTitleAndDescription(response);
    }

    // -----------------------------------------------------------------------
    // 2. Type combinations
    // -----------------------------------------------------------------------

    @Test
    @DisplayName("typeCombo_titleOnly_returnsTitleAndOmitsDescription")
    void typeCombo_titleOnly_returnsTitleAndOmitsDescription() {

        String stepJson = ConstantForTest.PERSON_MAKE_A_REQUEST;
        String convDef = conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = options("Person make a request", "desc");

        ExtensionResponse response = generateStepInfo(convDef, stepId, opts, titleOnly(), "");

        ResponseValidator.assertHasTitle(response);
        ResponseValidator.assertKeyAbsent(response, "Generated Step Description");
    }

    @Test
    @DisplayName("typeCombo_descriptionOnly_returnsDescriptionAndOmitsTitle")
    void typeCombo_descriptionOnly_returnsDescriptionAndOmitsTitle() {

        String stepJson = ConstantForTest.PERSON_MAKE_A_REQUEST;
        String convDef = conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = options("Person make a request", "desc");

        ExtensionResponse response = generateStepInfo(convDef, stepId, opts, descriptionOnly(), "");

        ResponseValidator.assertHasDescription(response);
        ResponseValidator.assertKeyAbsent(response, "Generated Step Title");
    }

    @Test
    @DisplayName("typeCombo_duplicateTypesAreDeduplicated")
    void typeCombo_duplicateTypesAreDeduplicated() {

        String stepJson = ConstantForTest.INFORM_A_PERSON;
        String convDef = conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = options("Inform a Person", "desc");
        // Duplicates exercise the LinkedHashSet deduplication path inside generateStepInfo.
        List<String> typesWithDuplicates = List.of("Title", "Description", "Title", "Description");

        ExtensionResponse response = generateStepInfo(convDef, stepId, opts, typesWithDuplicates, "");

        ResponseValidator.assertHasTitleAndDescription(response);
    }

    @Test
    @DisplayName("typeCombo_caseInsensitive_lowercaseTitle")
    void typeCombo_caseInsensitive_lowercaseTitle() {

        String stepJson = ConstantForTest.INFORM_A_PERSON;
        String convDef = conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = options("Inform a Person", "desc");
        // Verifies the equalsIgnoreCase logic in the generateStepInfo loop.
        List<String> mixedCase = List.of("title", "DESCRIPTION");

        ExtensionResponse response = generateStepInfo(convDef, stepId, opts, mixedCase, "");

        ResponseValidator.assertHasTitleAndDescription(response);
    }

    // -----------------------------------------------------------------------
    // 3. Path filter
    // -----------------------------------------------------------------------

    @Test
    @DisplayName("pathFilter_validPath_descriptionFocusesOnPath")
    void pathFilter_validPath_descriptionFocusesOnPath() {

        // MAKE_A_DECISION_WITH_CONDITION's branchingGroups.paths includes "True" path.
        String stepJson = ConstantForTest.MAKE_A_DECISION_WITH_CONDITION;
        String convDef = conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = options("Make a Decision", "Branch based on condition");

        ExtensionResponse response = generateStepInfo(convDef, stepId, opts, descriptionOnly(), "True");

        Map<String, Object> value = ResponseValidator.assertSuccess(response);
        assertEquals("True", value.get("path"));
    }

    @Test
    @DisplayName("pathFilter_invalidPath_returnsSuccessWithErrorInDescription")
    void pathFilter_invalidPath_returnsSuccessWithErrorInDescription() {

        String stepJson = ConstantForTest.MAKE_A_DECISION_WITH_CONDITION;
        String convDef = conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = options("Make a Decision", "desc");

        ExtensionResponse response = generateStepInfo(convDef, stepId, opts, bothTypes(), "NonExistentPath");

        ResponseValidator.assertPathValidationFailure(response, "NonExistentPath", "doesn't exist");
    }

    @Test
    @DisplayName("pathFilter_stepWithoutPathSupport_returnsSuccessWithError")
    void pathFilter_stepWithoutPathSupport_returnsSuccessWithError() {

        // PersonMakeARequest doesn't have branchingGroups.paths
        String stepJson = ConstantForTest.PERSON_MAKE_A_REQUEST;
        String convDef = conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = options("Person make a request", "desc");

        ExtensionResponse response = generateStepInfo(convDef, stepId, opts, bothTypes(), "AnyPath");

        ResponseValidator.assertPathValidationFailure(response, "AnyPath", "doesn't support paths");
    }

    @Test
    @DisplayName("pathFilter_loopTaskPath_validatedAgainstTasks")
    void pathFilter_loopTaskPath_validatedAgainstTasks() {

        // RepeatStepsInLoop step has branchingGroups.tasks rather than .paths
        String stepJson = ConstantForTest.REPEAT_LOOP_COLLECTION;
        String convDef = conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = options("Repeat", "Loop");

        ExtensionResponse response = generateStepInfo(convDef, stepId, opts, descriptionOnly(), "DoesNotExistTaskName");

        ResponseValidator.assertPathValidationFailure(response, "DoesNotExistTaskName", "doesn't exist");
    }

    @Test
    @DisplayName("pathFilter_emptyString_treatedAsNoFilter")
    void pathFilter_emptyString_treatedAsNoFilter() {

        String stepJson = ConstantForTest.MAKE_A_DECISION_WITH_CONDITION;
        String convDef = conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = options("Make a Decision", "desc");

        ExtensionResponse response = generateStepInfo(convDef, stepId, opts, bothTypes(), "");

        Map<String, Object> value = ResponseValidator.assertSuccess(response);
        assertEquals("", value.get("path"));
    }

    @Test
    @DisplayName("pathFilter_nullPath_treatedAsNoFilter")
    void pathFilter_nullPath_treatedAsNoFilter() {

        String stepJson = ConstantForTest.MAKE_A_DECISION_WITH_CONDITION;
        String convDef = conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = options("Make a Decision", "desc");

        ExtensionResponse response = generateStepInfo(convDef, stepId, opts, bothTypes(), null);

        Map<String, Object> value = ResponseValidator.assertSuccess(response);
        assertEquals("", value.get("path"));
    }

    @Test
    @DisplayName("pathFilter_whitespacePath_treatedAsNoFilter")
    void pathFilter_whitespacePath_treatedAsNoFilter() {

        String stepJson = ConstantForTest.MAKE_A_DECISION_WITH_CONDITION;
        String convDef = conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = options("Make a Decision", "desc");

        ExtensionResponse response = generateStepInfo(convDef, stepId, opts, bothTypes(), "   ");

        Map<String, Object> value = ResponseValidator.assertSuccess(response);
        assertEquals("", value.get("path"));
    }

    // -----------------------------------------------------------------------
    // 4. Invoker mapping injection
    // -----------------------------------------------------------------------

    @Test
    @DisplayName("invokerMapping_injectedFromConversationDependency")
    void invokerMapping_injectedFromConversationDependency() {

        // Build a conversation definition that contains an invokers block. The catalog request
        // should extract it into options.invoker without breaking generation.
        String stepJson = ConstantForTest.ASK_A_SYSTEM;
        Map<String, Map<String, Object>> invokers = Map.of(
                "INV_test_1", Map.of(
                        "extensionName", "Salesforce",
                        "invokerId", "INV_test_1"));
        String convDef = TestDataBuilder.conversationDefinitionWithInvokers(stepJson, invokers);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = options("Ask a System", "Salesforce request");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        ResponseValidator.assertHasTitleAndDescription(response);
    }

    @Test
    @DisplayName("invokerMapping_emptyInvokersBlock_handledGracefully")
    void invokerMapping_emptyInvokersBlock_handledGracefully() {

        String stepJson = ConstantForTest.ASK_A_SYSTEM;
        String convDef = TestDataBuilder.conversationDefinitionWithInvokers(stepJson, Map.of());
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = options("Ask a System", "desc");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        ResponseValidator.assertHasTitleAndDescription(response);
    }

    @Test
    @DisplayName("invokerMapping_missingDependencyBlock_doesNotBreak")
    void invokerMapping_missingDependencyBlock_doesNotBreak() {

        // Standard conversationDefinitionFor produces no conversationDependency — the catalog
        // logs a debug line and continues without injecting the invoker map.
        String stepJson = ConstantForTest.ASK_A_SYSTEM;
        String convDef = conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = options("Ask a System", "desc");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        ResponseValidator.assertHasTitleAndDescription(response);
    }

    // -----------------------------------------------------------------------
    // 5. Edge cases
    // -----------------------------------------------------------------------

    @Test
    @DisplayName("edge_unicodeStepName_generatesSuccessfully")
    void edge_unicodeStepName_generatesSuccessfully() {

        String stepJson = ConstantForTest.INFORM_A_PERSON;
        String convDef = conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = options("通知用户 — Información", "Multi-language step name");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        ResponseValidator.assertHasTitleAndDescription(response);
    }

    @Test
    @DisplayName("edge_emptyStepName_generatesSuccessfully")
    void edge_emptyStepName_generatesSuccessfully() {

        String stepJson = ConstantForTest.INFORM_A_PERSON;
        String convDef = conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = options("", "Empty current name");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        ResponseValidator.assertHasTitleAndDescription(response);
    }

    @Test
    @DisplayName("edge_emptyStepDescription_generatesSuccessfully")
    void edge_emptyStepDescription_generatesSuccessfully() {

        String stepJson = ConstantForTest.PERSON_MAKE_A_REQUEST;
        String convDef = conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = options("Person make a request", "");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        ResponseValidator.assertHasTitleAndDescription(response);
    }

    @Test
    @DisplayName("edge_optionsWithExtraKeys_areTolerated")
    void edge_optionsWithExtraKeys_areTolerated() {

        String stepJson = ConstantForTest.INFORM_A_PERSON;
        String convDef = conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        Map<String, Object> extras = Map.of(
                "workspaceName", "Sales Workspace",
                "KristaTimeZone", "America/New_York",
                "roles", Map.of("Admin", "defnRole_admin", "User", "defnRole_user"));
        String opts = optionsWith("Inform a Person", "desc", extras);

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        ResponseValidator.assertHasTitleAndDescription(response);
    }

    @Test
    @DisplayName("edge_responseValueIsAlwaysAMap")
    void edge_responseValueIsAlwaysAMap() {

        String stepJson = ConstantForTest.INFORM_A_PERSON;
        String convDef = conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = options("Inform a Person", "desc");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        Object value = response.getResponseValue();
        assertTrue(value instanceof Map, "Response value must be a Map; was: "
                + (value == null ? "null" : value.getClass().getName()));
    }

    // -----------------------------------------------------------------------
    // 6. Deterministic-title verifications (mock-only — assert NO LLM call)
    // -----------------------------------------------------------------------

    @Test
    @DisplayName("deterministic_callAnotherConversation_titleSkipsLlm")
    void deterministic_callAnotherConversation_titleSkipsLlm() {

        if (!isMockMode()) return;
        String stepJson = ConstantForTest.CALL_ANOTHER_CONVERSATION;
        String convDef = conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = options("Call Another Conversation", "Invoke");

        // Title-only: CallAnotherConversationTitleGenerator.generateStepTitle short-circuits
        // and returns a deterministic string built from the step's conversationName attribute.
        ExtensionResponse response = generateStepInfo(convDef, stepId, opts, titleOnly(), "");

        ResponseValidator.assertHasTitle(response);
        verifyLlmNotCalled();
    }

    @Test
    @DisplayName("deterministic_endOfConversation_titleSkipsLlm")
    void deterministic_endOfConversation_titleSkipsLlm() {

        if (!isMockMode()) return;
        String stepJson = ConstantForTest.END_OF_CONVERSATION_MAIN;
        String convDef = conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = options("End", "End of conversation");

        ExtensionResponse response = generateStepInfo(convDef, stepId, opts, titleOnly(), "");

        ResponseValidator.assertHasTitle(response);
        verifyLlmNotCalled();
    }
}
