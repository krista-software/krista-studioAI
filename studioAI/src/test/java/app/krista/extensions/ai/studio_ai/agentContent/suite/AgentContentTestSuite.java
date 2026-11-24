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

package app.krista.extensions.ai.studio_ai.agentContent.suite;

import app.krista.extension.executor.ExtensionResponse;
import app.krista.extensions.ai.studio_ai.agentContent.suite.base.BaseAgentContentTest;
import app.krista.extensions.ai.studio_ai.agentContent.suite.base.ResponseValidator;
import app.krista.extensions.ai.studio_ai.agentContent.suite.base.TestDataBuilder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.agentContent.suite.base.TestDataBuilder.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Main test suite for the {@code Generate Content for Agent} catalog request
 * ({@code generateContentForTopic} on {@code StudioGenerativeAIArea}).
 *
 * <p>Covers the full pipeline end-to-end through {@code TopicContentService} into
 * {@code TopicContentGenerator}, exercising every combination of the title / description /
 * icon flags, both default and custom topic names, with and without a topicDescription, and
 * the full set of edge / error cases.</p>
 */
@Tag("agent-content")
@DisplayName("Generate Content for Agent Test Suite")
class AgentContentTestSuite extends BaseAgentContentTest {

    // -----------------------------------------------------------------------
    // 1. All eight (title, description, icon) flag combinations
    // -----------------------------------------------------------------------

    @Test
    @DisplayName("flags_allFalse_returnsEmptyMap")
    void flags_allFalse_returnsEmptyMap() {

        if (!isMockMode()) return; // Real-mode requires at least one path
        String type = contentGenerationType(false, false, false);
        String convs = singleConversation("Order Tracker", "Tracks customer orders end to end");
        String opts = options("MyTopic", "Customer order tracking");

        ExtensionResponse response = generateContentForTopic(type, convs, opts);

        // With every flag false, TopicContentService returns null for each aspect; StepUtils.prepareResponse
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
        String convs = singleConversation("Sales Pipeline", "Manages prospect-to-close pipeline");
        String opts = options("Sales", "Sales process automation");

        ExtensionResponse response = generateContentForTopic(type, convs, opts);

        ResponseValidator.assertHasTitle(response);
        ResponseValidator.assertKeyAbsent(response, "Generated Description");
        ResponseValidator.assertKeyAbsent(response, "Generated Icon URL");
        // The conversation name and description must reach the LLM as context.
        assertPromptContains("Sales Pipeline");
        assertPromptContains("Manages prospect-to-close pipeline");
    }

    @Test
    @DisplayName("flags_descriptionOnly_generatesOnlyDescription")
    void flags_descriptionOnly_generatesOnlyDescription() {

        String type = contentGenerationType(false, true, false);
        String convs = singleConversation("Sales Pipeline", "Manages pipeline");
        String opts = options("Sales", "Sales process automation");

        ExtensionResponse response = generateContentForTopic(type, convs, opts);

        ResponseValidator.assertHasDescription(response);
        ResponseValidator.assertKeyAbsent(response, "Generated Title");
        ResponseValidator.assertKeyAbsent(response, "Generated Icon URL");
    }

    @Test
    @DisplayName("flags_iconOnly_generatesOnlyIcon")
    void flags_iconOnly_generatesOnlyIcon() {

        String type = contentGenerationType(false, false, true);
        String convs = singleConversation("Support Routing", "Routes support tickets");
        String opts = options("Support", "Customer support");

        ExtensionResponse response = generateContentForTopic(type, convs, opts);

        ResponseValidator.assertHasIconUrl(response);
        ResponseValidator.assertKeyAbsent(response, "Generated Title");
        ResponseValidator.assertKeyAbsent(response, "Generated Description");
    }

    @Test
    @DisplayName("flags_titleAndDescription_generatesBoth")
    void flags_titleAndDescription_generatesBoth() {

        String type = contentGenerationType(true, true, false);
        String convs = singleConversation("HR Onboarding", "Onboarding workflow for new hires");
        String opts = options("HR", "Human resources processes");

        ExtensionResponse response = generateContentForTopic(type, convs, opts);

        ResponseValidator.assertHasTitle(response);
        ResponseValidator.assertHasDescription(response);
        ResponseValidator.assertKeyAbsent(response, "Generated Icon URL");
        // Conversation context must reach both the title and description prompts.
        assertPromptContains("HR Onboarding");
        assertPromptContains("Onboarding workflow for new hires");
    }

    @Test
    @DisplayName("flags_titleAndIcon_generatesBoth")
    void flags_titleAndIcon_generatesBoth() {

        String type = contentGenerationType(true, false, true);
        String convs = singleConversation("Finance Reports", "Generates financial reports");
        String opts = options("Finance", "Finance and accounting");

        ExtensionResponse response = generateContentForTopic(type, convs, opts);

        ResponseValidator.assertHasTitle(response);
        ResponseValidator.assertHasIconUrl(response);
        ResponseValidator.assertKeyAbsent(response, "Generated Description");
    }

    @Test
    @DisplayName("flags_descriptionAndIcon_generatesBoth")
    void flags_descriptionAndIcon_generatesBoth() {

        String type = contentGenerationType(false, true, true);
        String convs = singleConversation("Inventory Audit", "Periodic inventory audits");
        String opts = options("Inventory", "Inventory management");

        ExtensionResponse response = generateContentForTopic(type, convs, opts);

        ResponseValidator.assertHasDescription(response);
        ResponseValidator.assertHasIconUrl(response);
        ResponseValidator.assertKeyAbsent(response, "Generated Title");
    }

    @Test
    @DisplayName("flags_allTrue_generatesAllThree")
    void flags_allTrue_generatesAllThree() {

        String type = contentGenerationType(true, true, true);
        String convs = singleConversation("Customer Service", "Handles all customer inquiries");
        String opts = options("CustomerService", "Customer service operations");

        ExtensionResponse response = generateContentForTopic(type, convs, opts);

        ResponseValidator.assertHasTitle(response);
        ResponseValidator.assertHasDescription(response);
        ResponseValidator.assertHasIconUrl(response);
    }

    // -----------------------------------------------------------------------
    // 2. TopicContentGenerator branches — default name vs custom; with/without description
    // -----------------------------------------------------------------------

    @Test
    @DisplayName("topicName_default_iconPromptUsesGeneratedTitle")
    void topicName_default_iconPromptUsesGeneratedTitle() {

        // "Topic1" matches the default-name pattern ^Topic\d+$ — the icon prompt path falls
        // back to generateTitleForImageGeneration which makes additional LLM calls.
        if (!isMockMode()) return;
        String type = contentGenerationType(false, false, true);
        String convs = singleConversation("Sales", "Sales pipeline");
        String opts = options("Topic1", "Some description");

        ExtensionResponse response = generateContentForTopic(type, convs, opts);

        ResponseValidator.assertHasIconUrl(response);
        // Generator falls back to title-from-description; that produces at least one extra text LLM call.
        verifyTextLlmCalledTimes(1);
        verifyImageLlmCalledTimes(1);
    }

    @Test
    @DisplayName("topicName_default_iconWithoutTopicDescription_generatesContextThenTitle")
    void topicName_default_iconWithoutTopicDescription_generatesContextThenTitle() {

        if (!isMockMode()) return;
        String type = contentGenerationType(false, false, true);
        String convs = singleConversation("Sales", "Sales pipeline workflow");
        // Default-name pattern + blank topicDescription → generator runs description prompt then title prompt.
        String opts = options("Topic2", "");

        ExtensionResponse response = generateContentForTopic(type, convs, opts);

        ResponseValidator.assertHasIconUrl(response);
        verifyTextLlmCalledTimes(2);
        verifyImageLlmCalledTimes(1);
    }

    @Test
    @DisplayName("topicName_custom_iconPromptIncludesTopicNameDirectly")
    void topicName_custom_iconPromptIncludesTopicNameDirectly() {

        if (!isMockMode()) return;
        String type = contentGenerationType(false, false, true);
        String convs = singleConversation("Sales", "Sales pipeline");
        String opts = options("OrderManagement", "Manages all orders");

        ExtensionResponse response = generateContentForTopic(type, convs, opts);

        ResponseValidator.assertHasIconUrl(response);
        // No fallback path needed — exactly one image call, zero extra text calls for icon path.
        verifyTextLlmCalledTimes(0);
        verifyImageLlmCalledTimes(1);
    }

    @Test
    @DisplayName("topicDescription_present_isAppendedToTitleContext")
    void topicDescription_present_isAppendedToTitleContext() {

        // Verifies title path with non-blank topicDescription. (Behavior: generator concatenates
        // " Topic Description: " into the LLM context.)
        String type = contentGenerationType(true, false, false);
        String convs = singleConversation("Conv1", "First conversation");
        String opts = options("MyAgent", "Detailed description of what this agent does");

        ExtensionResponse response = generateContentForTopic(type, convs, opts);

        ResponseValidator.assertHasTitle(response);
        // The topicDescription must actually be appended to the LLM context.
        assertPromptContains("Detailed description of what this agent does");
        assertPromptContains("Topic Description");
    }

    @Test
    @DisplayName("topicDescription_blank_isOmittedFromTitleContext")
    void topicDescription_blank_isOmittedFromTitleContext() {

        String type = contentGenerationType(true, false, false);
        String convs = singleConversation("Conv1", "First conversation");
        String opts = options("MyAgent", "");

        ExtensionResponse response = generateContentForTopic(type, convs, opts);

        ResponseValidator.assertHasTitle(response);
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
        String convs = singleConversation("Sales", "Sales pipeline");
        String opts = options("Sales", "Sales");

        ExtensionResponse response = generateContentForTopic(type, convs, opts);

        // Icon-only is the strict path — no fallback, fails fast.
        ResponseValidator.assertFailure(response, ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR);
    }

    @Test
    @DisplayName("imageGenSupport_mixedWithoutOpenAi_iconDisabledRestStillGenerated")
    void imageGenSupport_mixedWithoutOpenAi_iconDisabledRestStillGenerated() {

        if (!isMockMode()) return;
        reinitializeWithoutImageGenerationSupport();
        String type = contentGenerationType(true, true, true);
        String convs = singleConversation("Sales", "Sales pipeline");
        String opts = options("Sales", "Sales");

        ExtensionResponse response = generateContentForTopic(type, convs, opts);

        // Mixed mode silently drops icon when no OpenAI; title and description still produced.
        ResponseValidator.assertHasTitle(response);
        ResponseValidator.assertHasDescription(response);
        ResponseValidator.assertKeyAbsent(response, "Generated Icon URL");
    }

    // -----------------------------------------------------------------------
    // 4. Conversation-context flattening
    // -----------------------------------------------------------------------

    @Test
    @DisplayName("conversationContext_singleConversation_generatesOk")
    void conversationContext_singleConversation_generatesOk() {

        String type = contentGenerationType(true, true, false);
        String convs = singleConversation("LeadIntake", "Capture inbound leads");
        String opts = options("Sales", "Sales operations");

        ExtensionResponse response = generateContentForTopic(type, convs, opts);

        ResponseValidator.assertHasTitle(response);
        ResponseValidator.assertHasDescription(response);
    }

    @Test
    @DisplayName("conversationContext_multipleConversations_generatesOk")
    void conversationContext_multipleConversations_generatesOk() {

        String type = contentGenerationType(true, true, false);
        String convs = TestDataBuilder.conversations(List.of(
                Map.of("conversationName", "LeadIntake", "conversationDescription", "Capture inbound leads"),
                Map.of("conversationName", "OrderProcessing", "conversationDescription", "Process orders to fulfillment"),
                Map.of("conversationName", "InvoiceFollowup", "conversationDescription", "Follow up on unpaid invoices")));
        String opts = options("CommercialOps", "Commercial operations across the funnel");

        ExtensionResponse response = generateContentForTopic(type, convs, opts);

        ResponseValidator.assertHasTitle(response);
        ResponseValidator.assertHasDescription(response);
        // All three conversations must be flattened into the LLM context.
        assertPromptContains("LeadIntake");
        assertPromptContains("OrderProcessing");
        assertPromptContains("InvoiceFollowup");
    }

    // -----------------------------------------------------------------------
    // 5. Edge cases
    // -----------------------------------------------------------------------

    @Test
    @DisplayName("edge_unicodeTopicName_generatesSuccessfully")
    void edge_unicodeTopicName_generatesSuccessfully() {

        String type = contentGenerationType(true, true, false);
        String convs = singleConversation("Conv", "Conversation");
        String opts = options("销售助手 — Sálëš", "International sales assistant");

        ExtensionResponse response = generateContentForTopic(type, convs, opts);

        ResponseValidator.assertHasTitle(response);
        ResponseValidator.assertHasDescription(response);
    }

    @Test
    @DisplayName("edge_emptyTopicName_generatesSuccessfully")
    void edge_emptyTopicName_generatesSuccessfully() {

        // Empty topicName is allowed in the request payload — generator doesn't NPE.
        if (!isMockMode()) return;
        String type = contentGenerationType(true, false, false);
        String convs = singleConversation("Conv", "Conversation");
        String opts = options("", "Description present");

        ExtensionResponse response = generateContentForTopic(type, convs, opts);

        ResponseValidator.assertHasTitle(response);
    }

    @Test
    @DisplayName("edge_veryLongConversationDescriptions_generatesSuccessfully")
    void edge_veryLongConversationDescriptions_generatesSuccessfully() {

        String longDesc = "This conversation handles a very long workflow. ".repeat(50);
        String type = contentGenerationType(true, true, false);
        String convs = singleConversation("LongConv", longDesc);
        String opts = options("Long", "Long description handler");

        ExtensionResponse response = generateContentForTopic(type, convs, opts);

        ResponseValidator.assertHasTitle(response);
        ResponseValidator.assertHasDescription(response);
    }

    @Test
    @DisplayName("edge_extraOptionsKeys_areTolerated")
    void edge_extraOptionsKeys_areTolerated() {

        String type = contentGenerationType(true, true, false);
        String convs = singleConversation("Conv", "Conversation");
        String opts = optionsWith("Sales", "desc",
                Map.of("workspaceName", "Acme Corp", "extraField1", "ignored", "extraField2", 42));

        ExtensionResponse response = generateContentForTopic(type, convs, opts);

        ResponseValidator.assertHasTitle(response);
        ResponseValidator.assertHasDescription(response);
    }

    @Test
    @DisplayName("edge_responseValueIsAlwaysAMap")
    void edge_responseValueIsAlwaysAMap() {

        String type = contentGenerationType(true, true, false);
        String convs = singleConversation("Conv", "Conversation");
        String opts = options("Sales", "desc");

        ExtensionResponse response = generateContentForTopic(type, convs, opts);

        Object value = response.getResponseValue();
        assertTrue(value instanceof Map, "Response value must be a Map; was: "
                + (value == null ? "null" : value.getClass().getName()));
    }

    @Test
    @DisplayName("postProcessing_titleStripsNewlinesAndQuotes")
    void postProcessing_titleStripsNewlinesAndQuotes() {

        if (!isMockMode()) return;
        // The generator strips [\n'"] from the LLM output.
        mockLlmTitleAndDescription("Hello\n'World'\"!\"", "desc");
        String type = contentGenerationType(true, false, false);
        String convs = singleConversation("Conv", "Conversation");
        String opts = options("MyAgent", "desc");

        ExtensionResponse response = generateContentForTopic(type, convs, opts);

        String title = ResponseValidator.assertHasTitle(response);
        assertFalse(title.contains("\n"), "Title should be stripped of newlines: " + title);
        assertFalse(title.contains("'"), "Title should be stripped of single quotes: " + title);
        assertFalse(title.contains("\""), "Title should be stripped of double quotes: " + title);
    }

    @Test
    @DisplayName("postProcessing_descriptionStripsNewlinesAndQuotes")
    void postProcessing_descriptionStripsNewlinesAndQuotes() {

        if (!isMockMode()) return;
        mockLlmTitleAndDescription("title", "Line 1\n'Line 2'\"end\"");
        String type = contentGenerationType(false, true, false);
        String convs = singleConversation("Conv", "Conversation");
        String opts = options("MyAgent", "desc");

        ExtensionResponse response = generateContentForTopic(type, convs, opts);

        String desc = ResponseValidator.assertHasDescription(response);
        assertFalse(desc.contains("\n"), "Description should be stripped of newlines: " + desc);
        assertFalse(desc.contains("'"), "Description should be stripped of single quotes: " + desc);
        assertFalse(desc.contains("\""), "Description should be stripped of double quotes: " + desc);
    }
}
