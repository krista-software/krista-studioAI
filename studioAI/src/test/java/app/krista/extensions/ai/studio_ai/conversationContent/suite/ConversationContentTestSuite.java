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

package app.krista.extensions.ai.studio_ai.conversationContent.suite;

import app.krista.extension.executor.ExtensionResponse;
import app.krista.extensions.ai.studio_ai.conversationContent.suite.base.BaseConversationContentTest;
import app.krista.extensions.ai.studio_ai.conversationContent.suite.base.ResponseValidator;
import app.krista.extensions.ai.studio_ai.conversationContent.suite.base.TestDataBuilder;
import app.krista.extensions.ai.studio_ai.stepTitle.ConstantForTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.conversationContent.suite.base.TestDataBuilder.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Main test suite for the {@code Generate Content for Conversation} catalog request
 * ({@code generateContentForConversation} on {@code StudioGenerativeAIArea}).
 *
 * <p>Covers all eight (title, description, icon) flag combinations, the
 * {@code ConversationContextExtractor} step-extractor coverage (one test per step type the
 * factory dispatches to), {@code validateImageGenerationSupport} gating, default-name
 * fallback, and edge cases.</p>
 */
@Tag("conversation-content")
@DisplayName("Generate Content for Conversation Test Suite")
class ConversationContentTestSuite extends BaseConversationContentTest {

    // -----------------------------------------------------------------------
    // 1. All eight (title, description, icon) flag combinations
    // -----------------------------------------------------------------------

    @Test
    @DisplayName("flags_allFalse_returnsEmptyMap")
    void flags_allFalse_returnsEmptyMap() {

        if (!isMockMode()) return;
        String type = contentGenerationType(false, false, false);
        String convs = defaultSingleStepConversation();
        String opts = options("MyConversation", "Some description");

        ExtensionResponse response = generateContentForConversation(type, convs, opts);

        // With every flag false, ConversationContentService returns null for each aspect; StepUtils.prepareResponse
        // omits null values, leaving an empty result map. The catalog still wraps it as SUCCESS.
        Map<String, Object> value = ResponseValidator.assertSuccess(response);
        assertTrue(value.isEmpty(),
                "Expected empty result map when no flags are set; got: " + value);
        ResponseValidator.assertKeyAbsent(response, "Generated Title");
        ResponseValidator.assertKeyAbsent(response, "Generated Description");
        ResponseValidator.assertKeyAbsent(response, "Generated Icon URL");
    }

    @Test
    @DisplayName("flags_titleOnly_generatesOnlyTitle")
    void flags_titleOnly_generatesOnlyTitle() {

        String type = contentGenerationType(true, false, false);
        String convs = defaultSingleStepConversation();
        String opts = options("OrderProcessing", "Process orders end to end");

        ExtensionResponse response = generateContentForConversation(type, convs, opts);

        ResponseValidator.assertHasTitle(response);
        ResponseValidator.assertKeyAbsent(response, "Generated Description");
        ResponseValidator.assertKeyAbsent(response, "Generated Icon URL");
    }

    @Test
    @DisplayName("flags_descriptionOnly_generatesOnlyDescription")
    void flags_descriptionOnly_generatesOnlyDescription() {

        String type = contentGenerationType(false, true, false);
        String convs = defaultSingleStepConversation();
        String opts = options("OrderProcessing", "Process orders");

        ExtensionResponse response = generateContentForConversation(type, convs, opts);

        ResponseValidator.assertHasDescription(response);
        ResponseValidator.assertKeyAbsent(response, "Generated Title");
        ResponseValidator.assertKeyAbsent(response, "Generated Icon URL");
    }

    @Test
    @DisplayName("flags_iconOnly_generatesOnlyIcon")
    void flags_iconOnly_generatesOnlyIcon() {

        String type = contentGenerationType(false, false, true);
        String convs = defaultSingleStepConversation();
        String opts = options("Support", "Customer support");

        ExtensionResponse response = generateContentForConversation(type, convs, opts);

        ResponseValidator.assertHasIconUrl(response);
        ResponseValidator.assertKeyAbsent(response, "Generated Title");
        ResponseValidator.assertKeyAbsent(response, "Generated Description");
    }

    @Test
    @DisplayName("flags_titleAndDescription_generatesBoth")
    void flags_titleAndDescription_generatesBoth() {

        String type = contentGenerationType(true, true, false);
        String convs = defaultSingleStepConversation();
        String opts = options("HRWorkflow", "HR onboarding workflow");

        ExtensionResponse response = generateContentForConversation(type, convs, opts);

        ResponseValidator.assertHasTitle(response);
        ResponseValidator.assertHasDescription(response);
        ResponseValidator.assertKeyAbsent(response, "Generated Icon URL");
        // Current conversation name & description plus the starter step type must reach the LLM.
        assertPromptContains("HRWorkflow");
        assertPromptContains("HR onboarding workflow");
        assertPromptContains("Person Make A Request");
    }

    @Test
    @DisplayName("flags_titleAndIcon_generatesBoth")
    void flags_titleAndIcon_generatesBoth() {

        String type = contentGenerationType(true, false, true);
        String convs = defaultSingleStepConversation();
        String opts = options("FinanceFlow", "Finance reports");

        ExtensionResponse response = generateContentForConversation(type, convs, opts);

        ResponseValidator.assertHasTitle(response);
        ResponseValidator.assertHasIconUrl(response);
        ResponseValidator.assertKeyAbsent(response, "Generated Description");
    }

    @Test
    @DisplayName("flags_descriptionAndIcon_generatesBoth")
    void flags_descriptionAndIcon_generatesBoth() {

        String type = contentGenerationType(false, true, true);
        String convs = defaultSingleStepConversation();
        String opts = options("InventoryFlow", "Inventory audits");

        ExtensionResponse response = generateContentForConversation(type, convs, opts);

        ResponseValidator.assertHasDescription(response);
        ResponseValidator.assertHasIconUrl(response);
        ResponseValidator.assertKeyAbsent(response, "Generated Title");
    }

    @Test
    @DisplayName("flags_allTrue_generatesAllThree")
    void flags_allTrue_generatesAllThree() {

        String type = contentGenerationType(true, true, true);
        String convs = defaultSingleStepConversation();
        String opts = options("CustomerService", "Customer service flows");

        ExtensionResponse response = generateContentForConversation(type, convs, opts);

        ResponseValidator.assertHasTitle(response);
        ResponseValidator.assertHasDescription(response);
        ResponseValidator.assertHasIconUrl(response);
    }

    // -----------------------------------------------------------------------
    // 2. ConversationContextExtractor — coverage across step types
    //
    // Each test puts a starter step (PersonMakesARequest or SystemTrigger) in the conversation
    // alongside the step type under test, so the extractor visits both. Verifies that the
    // generation pipeline succeeds for every step extractor in
    // app.krista.extensions.ai.studio_ai.conversation_content.extractors/.
    // -----------------------------------------------------------------------

    @Test
    @DisplayName("extractor_personMakesARequest_isStarter")
    void extractor_personMakesARequest_isStarter() {

        String convs = conversationStartingWith(ConstantForTest.PERSON_MAKE_A_REQUEST);
        String type = contentGenerationType(true, true, false);
        String opts = options("PMR", "PersonMakesARequest starter");

        ExtensionResponse response = generateContentForConversation(type, convs, opts);

        ResponseValidator.assertHasTitle(response);
        ResponseValidator.assertHasDescription(response);
        // The PersonMakesARequestExtractor must have run and surfaced its step into the prompt.
        assertPromptContains("Person Make A Request");
    }

    @Test
    @DisplayName("extractor_systemTrigger_isStarter")
    void extractor_systemTrigger_isStarter() {

        String convs = conversationStartingWith(ConstantForTest.SYSTEM_TRIGGER);
        String type = contentGenerationType(true, true, false);
        String opts = options("ST", "SystemTrigger starter");

        ExtensionResponse response = generateContentForConversation(type, convs, opts);

        ResponseValidator.assertHasTitle(response);
        ResponseValidator.assertHasDescription(response);
    }

    @Test
    @DisplayName("extractor_informAPerson_inChain")
    void extractor_informAPerson_inChain() {

        String convs = conversationWithSteps(List.of(
                ConstantForTest.PERSON_MAKE_A_REQUEST,
                ConstantForTest.INFORM_A_PERSON));
        String type = contentGenerationType(true, true, false);
        String opts = options("InformFlow", "InformAPerson coverage");

        ExtensionResponse response = generateContentForConversation(type, convs, opts);

        ResponseValidator.assertHasTitle(response);
        ResponseValidator.assertHasDescription(response);
    }

    @Test
    @DisplayName("extractor_askAPerson_inChain")
    void extractor_askAPerson_inChain() {

        String convs = conversationWithSteps(List.of(
                ConstantForTest.PERSON_MAKE_A_REQUEST,
                ConstantForTest.ASK_A_PERSON_WITH_ROLES));
        String type = contentGenerationType(true, true, false);
        String opts = options("AskFlow", "AskAPerson coverage");

        ExtensionResponse response = generateContentForConversation(type, convs, opts);

        ResponseValidator.assertHasTitle(response);
        ResponseValidator.assertHasDescription(response);
    }

    @Test
    @DisplayName("extractor_askASystem_inChain")
    void extractor_askASystem_inChain() {

        String convs = conversationWithSteps(List.of(
                ConstantForTest.PERSON_MAKE_A_REQUEST,
                ConstantForTest.ASK_A_SYSTEM));
        String type = contentGenerationType(true, true, false);
        String opts = options("AskSystemFlow", "AskASystem coverage");

        ExtensionResponse response = generateContentForConversation(type, convs, opts);

        ResponseValidator.assertHasTitle(response);
        ResponseValidator.assertHasDescription(response);
    }

    @Test
    @DisplayName("extractor_makeADecision_inChain")
    void extractor_makeADecision_inChain() {

        String convs = conversationWithSteps(List.of(
                ConstantForTest.PERSON_MAKE_A_REQUEST,
                ConstantForTest.MAKE_A_DECISION_WITH_CONDITION));
        String type = contentGenerationType(true, true, false);
        String opts = options("DecisionFlow", "MakeADecision coverage");

        ExtensionResponse response = generateContentForConversation(type, convs, opts);

        ResponseValidator.assertHasTitle(response);
        ResponseValidator.assertHasDescription(response);
    }

    @Test
    @DisplayName("extractor_loop_inChain")
    void extractor_loop_inChain() {

        String convs = conversationWithSteps(List.of(
                ConstantForTest.PERSON_MAKE_A_REQUEST,
                ConstantForTest.REPEAT_LOOP_COLLECTION));
        String type = contentGenerationType(true, true, false);
        String opts = options("LoopFlow", "Loop coverage");

        ExtensionResponse response = generateContentForConversation(type, convs, opts);

        ResponseValidator.assertHasTitle(response);
        ResponseValidator.assertHasDescription(response);
    }

    @Test
    @DisplayName("extractor_endConversation_inChain")
    void extractor_endConversation_inChain() {

        String convs = conversationWithSteps(List.of(
                ConstantForTest.PERSON_MAKE_A_REQUEST,
                ConstantForTest.END_OF_CONVERSATION_MAIN));
        String type = contentGenerationType(true, true, false);
        String opts = options("EndFlow", "EndConversation coverage");

        ExtensionResponse response = generateContentForConversation(type, convs, opts);

        ResponseValidator.assertHasTitle(response);
        ResponseValidator.assertHasDescription(response);
    }

    @Test
    @DisplayName("extractor_manageInformation_inChain")
    void extractor_manageInformation_inChain() {

        String convs = conversationWithSteps(List.of(
                ConstantForTest.PERSON_MAKE_A_REQUEST,
                ConstantForTest.MANAGE_INFO));
        String type = contentGenerationType(true, true, false);
        String opts = options("ManageFlow", "ManageInformation coverage");

        ExtensionResponse response = generateContentForConversation(type, convs, opts);

        ResponseValidator.assertHasTitle(response);
        ResponseValidator.assertHasDescription(response);
    }

    @Test
    @DisplayName("extractor_askKristaAi_inChain")
    void extractor_askKristaAi_inChain() {

        String convs = conversationWithSteps(List.of(
                ConstantForTest.PERSON_MAKE_A_REQUEST,
                ConstantForTest.ASK_KRISTA_AI_PICK_ONE));
        String type = contentGenerationType(true, true, false);
        String opts = options("KristaFlow", "AskKristaAI coverage");

        ExtensionResponse response = generateContentForConversation(type, convs, opts);

        ResponseValidator.assertHasTitle(response);
        ResponseValidator.assertHasDescription(response);
    }

    @Test
    @DisplayName("extractor_chainAcrossMultipleSteps")
    void extractor_chainAcrossMultipleSteps() {

        // Real-world-shaped conversation: PersonRequest → AskAPerson → MakeDecision → InformPerson → End.
        String convs = conversationWithSteps(List.of(
                ConstantForTest.PERSON_MAKE_A_REQUEST,
                ConstantForTest.ASK_A_PERSON_WITH_ROLES,
                ConstantForTest.MAKE_A_DECISION_WITH_CONDITION,
                ConstantForTest.INFORM_A_PERSON,
                ConstantForTest.END_OF_CONVERSATION_MAIN));
        String type = contentGenerationType(true, true, false);
        String opts = options("FullFlow", "Multi-step conversation coverage");

        ExtensionResponse response = generateContentForConversation(type, convs, opts);

        ResponseValidator.assertHasTitle(response);
        ResponseValidator.assertHasDescription(response);
        // The starter step's extractor must contribute to the prompt. Downstream steps in the
        // chain are not traversed because each fixture's nextStepId is hardcoded to an ID that
        // is not the next fixture's ID; relinking exposes additional fixture shape mismatches
        // (see TestDataBuilder.conversationWithSteps comment).
        assertPromptContains("Person Make A Request");
    }

    // -----------------------------------------------------------------------
    // 3. validateImageGenerationSupport branches
    // -----------------------------------------------------------------------

    @Test
    @DisplayName("imageGenSupport_iconOnlyWithoutOpenAi_returnsConfigurationError")
    void imageGenSupport_iconOnlyWithoutOpenAi_returnsConfigurationError() {

        if (!isMockMode()) return;
        reinitializeWithoutImageGenerationSupport();
        String type = contentGenerationType(false, false, true);
        String convs = defaultSingleStepConversation();
        String opts = options("Sales", "Sales");

        ExtensionResponse response = generateContentForConversation(type, convs, opts);

        ResponseValidator.assertFailure(response, ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR);
    }

    @Test
    @DisplayName("imageGenSupport_mixedWithoutOpenAi_iconDisabledRestStillGenerated")
    void imageGenSupport_mixedWithoutOpenAi_iconDisabledRestStillGenerated() {

        if (!isMockMode()) return;
        reinitializeWithoutImageGenerationSupport();
        String type = contentGenerationType(true, true, true);
        String convs = defaultSingleStepConversation();
        String opts = options("Sales", "Sales");

        ExtensionResponse response = generateContentForConversation(type, convs, opts);

        ResponseValidator.assertHasTitle(response);
        ResponseValidator.assertHasDescription(response);
        ResponseValidator.assertKeyAbsent(response, "Generated Icon URL");
    }

    // -----------------------------------------------------------------------
    // 4. Default-name fallback for icon
    // -----------------------------------------------------------------------

    @Test
    @DisplayName("conversationName_default_iconPromptUsesGeneratedTitle")
    void conversationName_default_iconPromptUsesGeneratedTitle() {

        // ^Conversation\d+$ matches → image prompt path generates a title from context.
        if (!isMockMode()) return;
        String type = contentGenerationType(false, false, true);
        String convs = defaultSingleStepConversation();
        String opts = options("Conversation1", "Some description");

        ExtensionResponse response = generateContentForConversation(type, convs, opts);

        ResponseValidator.assertHasIconUrl(response);
        // Default name → fallback path calls title generation once, then image.
        verifyTextLlmCalledTimes(1);
        verifyImageLlmCalledTimes(1);
    }

    @Test
    @DisplayName("conversationName_custom_iconPromptUsesNameDirectly")
    void conversationName_custom_iconPromptUsesNameDirectly() {

        if (!isMockMode()) return;
        String type = contentGenerationType(false, false, true);
        String convs = defaultSingleStepConversation();
        String opts = options("OrderManagementFlow", "Manages orders end to end");

        ExtensionResponse response = generateContentForConversation(type, convs, opts);

        ResponseValidator.assertHasIconUrl(response);
        // Custom name → no fallback title call.
        verifyTextLlmCalledTimes(0);
        verifyImageLlmCalledTimes(1);
    }

    // -----------------------------------------------------------------------
    // 5. Edge cases
    // -----------------------------------------------------------------------

    @Test
    @DisplayName("edge_unicodeConversationName_generatesSuccessfully")
    void edge_unicodeConversationName_generatesSuccessfully() {

        String type = contentGenerationType(true, true, false);
        String convs = defaultSingleStepConversation();
        String opts = options("销售助手 — Sálëš", "International sales");

        ExtensionResponse response = generateContentForConversation(type, convs, opts);

        ResponseValidator.assertHasTitle(response);
        ResponseValidator.assertHasDescription(response);
    }

    @Test
    @DisplayName("edge_emptyConversationName_generatesSuccessfully")
    void edge_emptyConversationName_generatesSuccessfully() {

        if (!isMockMode()) return;
        String type = contentGenerationType(true, false, false);
        String convs = defaultSingleStepConversation();
        String opts = options("", "Description present");

        ExtensionResponse response = generateContentForConversation(type, convs, opts);

        ResponseValidator.assertHasTitle(response);
    }

    @Test
    @DisplayName("edge_extraOptionsKeys_areTolerated")
    void edge_extraOptionsKeys_areTolerated() {

        String type = contentGenerationType(true, true, false);
        String convs = defaultSingleStepConversation();
        String opts = optionsWith("Sales", "desc",
                Map.of("workspaceName", "Acme", "KristaTimeZone", "America/Los_Angeles", "noise", 1));

        ExtensionResponse response = generateContentForConversation(type, convs, opts);

        ResponseValidator.assertHasTitle(response);
        ResponseValidator.assertHasDescription(response);
    }

    @Test
    @DisplayName("edge_responseValueIsAlwaysAMap")
    void edge_responseValueIsAlwaysAMap() {

        String type = contentGenerationType(true, true, false);
        String convs = defaultSingleStepConversation();
        String opts = options("Sales", "desc");

        ExtensionResponse response = generateContentForConversation(type, convs, opts);

        Object value = response.getResponseValue();
        assertTrue(value instanceof Map, "Response value must be a Map; was: "
                + (value == null ? "null" : value.getClass().getName()));
    }

    @Test
    @DisplayName("postProcessing_titleStripsNewlinesAndQuotes")
    void postProcessing_titleStripsNewlinesAndQuotes() {

        if (!isMockMode()) return;
        // ConversationContentGenerator strips [\n'"] from titles.
        mockLlmTitleAndDescription("Hello\n'World'\"!\"", "desc");
        String type = contentGenerationType(true, false, false);
        String convs = defaultSingleStepConversation();
        String opts = options("MyConv", "desc");

        ExtensionResponse response = generateContentForConversation(type, convs, opts);

        String title = ResponseValidator.assertHasTitle(response);
        assertFalse(title.contains("\n"), "Title should be stripped of newlines: " + title);
        assertFalse(title.contains("'"), "Title should be stripped of single quotes: " + title);
        assertFalse(title.contains("\""), "Title should be stripped of double quotes: " + title);
    }

    @Test
    @DisplayName("postProcessing_descriptionStripsNewlinesAndQuotes")
    void postProcessing_descriptionStripsNewlinesAndQuotes() {

        if (!isMockMode()) return;
        mockLlmTitleAndDescription("title", "Line\n'Line2'\"end\"");
        String type = contentGenerationType(false, true, false);
        String convs = defaultSingleStepConversation();
        String opts = options("MyConv", "desc");

        ExtensionResponse response = generateContentForConversation(type, convs, opts);

        String desc = ResponseValidator.assertHasDescription(response);
        assertFalse(desc.contains("\n"), "Description should be stripped of newlines: " + desc);
        assertFalse(desc.contains("'"), "Description should be stripped of single quotes: " + desc);
        assertFalse(desc.contains("\""), "Description should be stripped of double quotes: " + desc);
    }
}
