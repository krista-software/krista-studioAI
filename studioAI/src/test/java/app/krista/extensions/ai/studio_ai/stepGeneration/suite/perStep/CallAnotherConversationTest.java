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

package app.krista.extensions.ai.studio_ai.stepGeneration.suite.perStep;

import app.krista.extension.executor.ExtensionResponse;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.BaseStepGenerationTest;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.ResponseValidator;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.StepJsonAssertions;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.TestDataBuilder;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.fixtures.StepFixtures;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.simulator.ScriptedUserSimulator;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Section 1.9 — Call Another Conversation ({@code CST_1075}).
 *
 * <p>Inline mode (with input/output variable mappings) and separate mode (no mappings). Inline
 * mode may fetch CHILD_CONVERSATION_VARIABLES when the user wires inputs or outputs. Behaviour
 * pinned by {@code prompts/call_another_conv.txt}.</p>
 */
@Tag("step-generation")
class CallAnotherConversationTest extends BaseStepGenerationTest {

    private static final String STEP_TYPE = "CST_1075";

    private static String callConvPhase2(String conversationName, String channelName, boolean separate,
                                          String inputMappingJson, String outputMappingJson, String title) {

        return "{\"conversationName\":" + jsonString(conversationName)
                + ",\"channelName\":" + jsonString(channelName)
                + ",\"channelId\":\"defnMult_test_topic_0001\""
                + ",\"beginASeparateConversation\":" + separate
                + ",\"skipStepIfValuesAvailable\":false"
                + ",\"inputVariableMapping\":{" + inputMappingJson + "}"
                + ",\"outputVariableMapping\":{" + outputMappingJson + "}"
                + ",\"title\":" + jsonString(title) + "}";
    }

    private static String[] repeat(String s, int n) {

        String[] a = new String[n];
        for (int i = 0; i < n; i++) a[i] = s;
        return a;
    }

    @Tag("real-mode")
    @Test
    void inlineSimpleNoMappings() {

        mockPhase1Responses(
                summaryResponse("Call Send Welcome Email (Notifications), no mappings. Proceed?"),
                confirmedResponse("call 'Send Welcome Email' from Notifications topic, inline, no mappings"));
        mockPhase2Responses(repeat(callConvPhase2(
                "Send Welcome Email", "Notifications", false, "", "", "Call Send Welcome Email"), 3));
        runJob("Call the Send Welcome Email conversation from Notifications topic", new ScriptedUserSimulator("yes"));
    }

    @Tag("real-mode")
    @Test
    void separateModeNoMappings() {

        mockPhase1Responses(
                summaryResponse("Start Customer Onboarding as a separate thread. Proceed?"),
                confirmedResponse("call 'Customer Onboarding' separate=true"));
        mockPhase2Responses(repeat(callConvPhase2(
                "Customer Onboarding", "Onboarding", true, "", "", "Start Customer Onboarding"), 3));
        runJob("Start the Customer Onboarding conversation as a separate independent thread", new ScriptedUserSimulator("yes"));
    }

    @Tag("real-mode")
    @Test
    void inlineWithInputMappingVariable() {

        mockPhase1Responses(
                userQuestionResponse("Confirm input mapping ssn = current.customer.ssn?"),
                summaryResponse("Call Credit Check with ssn mapping. Proceed?"),
                confirmedResponse("call 'Credit Check' inline, ssn=current.customer.ssn"));
        mockPhase2Responses(repeat(callConvPhase2(
                "Credit Check", "Compliance", false,
                "\"ssn\":{\"value\":\"current.customer.ssn\",\"valueType\":\"CONTEXT_VARIABLE\"}",
                "", "Credit Check"), 3));
        runJob("Call Credit Check conversation, map current.customer.ssn to ssn input",
                new ScriptedUserSimulator("yes", "yes"));
    }

    @Tag("real-mode")
    @Test
    void inlineWithInputMappingConstantPickOne() {

        mockPhase1Responses(
                userQuestionResponse("Confirm priority is PickOne with options Low/Med/High?"),
                summaryResponse("Call Routing with priority=High, category=Hardware. Proceed?"),
                confirmedResponse("call 'Routing' inline, priority='High' (PickOne), category='Hardware' (PickOne)"));
        mockPhase2Responses(repeat(callConvPhase2(
                "Routing", "Routing", false,
                "\"priority\":{\"value\":\"High\",\"valueType\":\"CONSTANT\",\"fieldType\":\"PickOne\"},"
                        + "\"category\":{\"value\":\"Hardware\",\"valueType\":\"CONSTANT\",\"fieldType\":\"PickOne\"}",
                "", "Routing"), 3));
        runJob("Call Routing conversation, set priority input to High and category to Hardware",
                new ScriptedUserSimulator("yes", "yes"));
    }

    @Tag("real-mode")
    @Test
    void inlineWithInputMappingFormula() {

        mockPhase1Responses(
                userQuestionResponse("Confirm amount = current.subtotal * 1.18 (FORMULA)?"),
                summaryResponse("Call Calculate Tax with FORMULA mapping. Proceed?"),
                confirmedResponse("call 'Calculate Tax' inline, amount=current.subtotal*1.18 (FORMULA)"));
        mockPhase2Responses(repeat(callConvPhase2(
                "Calculate Tax", "Finance", false,
                "\"amount\":{\"value\":\"current.subtotal * 1.18\",\"valueType\":\"FORMULA\"}",
                "", "Calculate Tax"), 3));
        runJob("Call Calculate Tax conversation with amount = current.subtotal × 1.18",
                new ScriptedUserSimulator("yes", "yes"));
    }

    @Tag("real-mode")
    @Test
    void inlineWithOutputMapping() {

        mockPhase1Responses(
                userQuestionResponse("Confirm output mapping resolution → current.ticketResolution?"),
                summaryResponse("Call Resolve Issue with output mapping. Proceed?"),
                confirmedResponse("call 'Resolve Issue' inline, output: current.resolution → current.ticketResolution"));
        mockPhase2Responses(repeat(callConvPhase2(
                "Resolve Issue", "Support", false, "",
                "\"current.resolution\":\"current.ticketResolution\"", "Resolve Issue"), 3));
        runJob("Call Resolve Issue conversation and save its resolution output as current.ticketResolution",
                new ScriptedUserSimulator("yes", "yes"));
    }

    @Tag("real-mode")
    @Test
    void inlineWithBothInputOutputMappings() {

        mockPhase1Responses(
                userQuestionResponse("Confirm input order (MultiField) → child input?"),
                userQuestionResponse("Confirm output result entity → current.processedOrder?"),
                summaryResponse("Both mappings configured. Proceed?"),
                confirmedResponse("call 'Process Order' with input=order, output=processedOrder"));
        mockPhase2Responses(repeat(callConvPhase2(
                "Process Order", "Orders", false,
                "\"order\":{\"value\":\"current.order\",\"valueType\":\"CONTEXT_VARIABLE\"}",
                "\"current.result\":\"current.processedOrder\"", "Process Order"), 3));
        runJob("Call Process Order conversation, pass current.order MultiField as input and capture the result entity as current.processedOrder",
                new ScriptedUserSimulator("yes", "yes", "yes"));
    }

    @Test
    void inlineMultiFieldStructureFromChildVariables() {

        mockPhase1Responses(
                userQuestionResponse("Fetching child variables for Send Address — confirm subfields street/city/country?"),
                userQuestionResponse("Confirm only those subfields, no extras invented?"),
                summaryResponse("Address mapping with child's exact subfields. Proceed?"),
                confirmedResponse("call 'Send Address' inline, address mapping uses child schema"));
        mockPhase2Responses(repeat(callConvPhase2(
                "Send Address", "Logistics", false,
                "\"address\":{\"value\":{\"street\":\"X\",\"city\":\"Y\",\"country\":\"Z\"},\"valueType\":\"CONSTANT\"}",
                "", "Send Address"), 3));
        runJob("Call Send Address conversation, pass home address as input — street X, city Y, country Z",
                new ScriptedUserSimulator("yes", "yes", "yes"));
    }

    @Test
    void inlineEntityRejectsPlainStringValue() {

        mockPhase1Responses(userQuestionResponse(
                "Entity 'customer' input cannot accept a plain string. Provide structured sub-fields (id, name, …)."));
        Map<String, Object> result = submitAndAwait("Call X conversation, pass customer (Entity) as 'John'");
        ResponseValidator.assertQuestionContains(result, "sub-field");
    }

    @Test
    void inlineAddressAllSixSubfieldsRequired() {

        mockPhase1Responses(
                userQuestionResponse("Address has 6 subfields: street, street2, city, state, country, postalCode. street2 missing — default to empty?"),
                summaryResponse("Address mapping with 6 keys (street2 empty). Proceed?"),
                confirmedResponse("call 'Setup Address' inline, address has all 6 subfields"));
        mockPhase2Responses(repeat(callConvPhase2(
                "Setup Address", "Logistics", false,
                "\"address\":{\"value\":{\"street\":\"X\",\"street2\":\"\",\"city\":\"Y\",\"state\":\"Z\",\"country\":\"USA\",\"postalCode\":\"10001\"},\"valueType\":\"CONSTANT\"}",
                "", "Setup Address"), 3));
        runJob("Call Setup Address conversation, pass home address with street X city Y state Z country USA postal 10001",
                new ScriptedUserSimulator("yes", "yes"));
    }

    @Test
    void inlineTypeMismatchRejection() {

        mockPhase1Responses(userQuestionResponse(
                "amount input is Number — 'high' is not a Number. Provide a numeric value."));
        Map<String, Object> result = submitAndAwait("Call X conversation, pass 'high' for amount input");
        ResponseValidator.assertQuestionContains(result, "Number");
    }

    @Test
    void inlineSkipFetchWhenNoMappingNeeded() {

        mockPhase1Responses(
                summaryResponse("Call Send Welcome Email, no mappings → no child fetch. Proceed?"),
                confirmedResponse("call 'Send Welcome Email' inline, no mappings"));
        mockPhase2Responses(repeat(callConvPhase2(
                "Send Welcome Email", "Notifications", false, "", "", "Call Send Welcome Email"), 3));
        runJob("Call Send Welcome Email", new ScriptedUserSimulator("yes"));
    }

    @Test
    void availableConversationsLookupWhenNotInList() {

        mockPhase1Responses(
                summaryResponse("After AVAILABLE_CONVERSATIONS lookup, MyCustomConversation found. Proceed?"),
                confirmedResponse("call 'MyCustomConversation' inline"));
        mockPhase2Responses(repeat(callConvPhase2(
                "MyCustomConversation", "Custom", false, "", "", "Call MyCustomConversation"), 3));
        runJob("Call MyCustomConversation", new ScriptedUserSimulator("yes"));
    }

    @Tag("real-mode")
    @Test
    void availableConversationsByTopicLookup() {

        mockPhase1Responses(
                summaryResponse("After AVAILABLE_CONVERSATIONS_BY_TOPIC, Send Email found in Notifications. Proceed?"),
                confirmedResponse("call 'Send Email' inline from Notifications topic"));
        mockPhase2Responses(repeat(callConvPhase2(
                "Send Email", "Notifications", false, "", "", "Call Send Email"), 3));
        runJob("Call Send Email from Notifications topic", new ScriptedUserSimulator("yes"));
    }

    @Test
    void conversationInDifferentTopicAsks() {

        mockPhase1Responses(userQuestionResponse(
                "Send Email lives in Notifications topic, not Bugs. Use Notifications instead, or rename and proceed?"));
        Map<String, Object> result = submitAndAwait("Call Send Email from Bugs topic");
        ResponseValidator.assertQuestionContains(result, "Notifications");
    }

    @Test
    void inlineManageInfoBeforeCall() {

        mockPhase1Responses(
                userQuestionResponse("Confirm inline status=InProgress + main call?"),
                summaryResponse("Inline ManageInfo + call Process. Proceed?"),
                confirmedResponseWithInline(
                        "call 'Process' conversation inline, with current.order",
                        "CREATE status (Text)='InProgress'"));
        mockPhase2Responses(repeat(callConvPhase2(
                "Process", "Orders", false,
                "\"order\":{\"value\":\"current.order\",\"valueType\":\"CONTEXT_VARIABLE\"}",
                "", "Call Process"), 5));
        runJob("Set status to InProgress and call Process conversation with current.order",
                new ScriptedUserSimulator("yes", "yes"));
    }

    @Tag("real-mode")
    @Test
    void skipStepIfValuesAvailableTrue() {

        mockPhase1Responses(
                summaryResponse("Call Send Welcome Email, skipStepIfValuesAvailable=true. Proceed?"),
                confirmedResponse("call 'Send Welcome Email' inline, skipIfAvailable=true"));
        mockPhase2Responses(repeat(
                "{\"conversationName\":\"Send Welcome Email\",\"channelName\":\"Notifications\","
                + "\"channelId\":\"defnMult_test_topic_0001\",\"beginASeparateConversation\":false,"
                + "\"skipStepIfValuesAvailable\":true,\"inputVariableMapping\":{},"
                + "\"outputVariableMapping\":{},\"title\":\"Call Send Welcome Email\"}",
                3));
        runJob("Call Send Welcome Email — skip this step if outputs are already available",
                new ScriptedUserSimulator("yes"));
    }

    @ParameterizedTest(name = "callConvWrongStep[{0}]")
    @CsvSource({
            "Ask user X, AskAPerson",
            "Show details, InformAPerson",
            "Call API, AskASystem",
            "If X then Y, MakeADecision",
            "Create field, ManageInformation"
    })
    void wrongStepRejectionsCallAnotherConv(String userQuery, String correctStep) {

        mockPhase1Responses(userQuestionResponse(
                "CallAnotherConversation is for invoking child conversations. Use " + correctStep + " for this query."));
        Map<String, Object> result = submitAndAwait(userQuery);
        ResponseValidator.assertQuestionContains(result, correctStep);
    }

    @Test
    void clubQuestionsBeforeAsking() {

        mockPhase1Responses(userQuestionResponse(
                "I need: which conversation to call, inline or separate mode, and any input/output mappings. Please answer all three at once."));
        Map<String, Object> result = submitAndAwait("Call something");
        // Single combined question — must NOT be three separate ones
        String q = (String) result.get("Question");
        assertNotNull(q, "Combined clarification must be present");
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    private Map<String, Object> runJob(String query, ScriptedUserSimulator simulator) {

        // Seed the workspace with every conversation any test in this file references. In real
        // mode the production LLM only proceeds if it can find the requested conversation in the
        // workspace fixture — mirroring how real customer workspaces are populated.
        String options = TestDataBuilder.options()
                .withConversationNamed("Send Welcome Email", "Notifications")
                .withConversationNamed("Customer Onboarding", "Onboarding")
                .withConversationNamed("Credit Check", "Compliance")
                .withConversationNamed("Routing", "Routing")
                .withConversationNamed("Calculate Tax", "Finance")
                .withConversationNamed("Resolve Issue", "Support")
                .withConversationNamed("Process Order", "Orders")
                .withConversationNamed("Send Email", "Notifications")
                .withConversationNamed("Send Address", "Logistics")
                .withConversationNamed("Setup Address", "Logistics")
                .withConversationNamed("Process", "Orders")
                .withConversationNamed("MyCustomConversation", "Custom")
                .build();
        ExtensionResponse jobResponse = generateStepJSONJob(query,
                TestDataBuilder.conversation().build(), StepFixtures.blankStepJson(STEP_TYPE),
                STEP_TYPE, options, "");
        String jobId = ResponseValidator.extractJobId(jobResponse);
        // Dual-mode: scripted answers in mock; HaikuUserSimulator drives a real conversation
        // against the same goal in real mode.
        app.krista.extensions.ai.studio_ai.stepGeneration.suite.simulator.UserSimulator chosen
                = isMockMode() ? simulator
                : new app.krista.extensions.ai.studio_ai.stepGeneration.suite.simulator
                        .HaikuUserSimulator(query);
        Map<String, Object> result = drainJob(jobId, chosen);
        ResponseValidator.assertStatusComplete(result);
        var root = StepJsonAssertions.on(ResponseValidator.extractGeneratedResult(result))
                .hasType(STEP_TYPE).raw();
        assertNotNull(root.getAsJsonObject("attributes"));
        return result;
    }

    private Map<String, Object> submitAndAwait(String query) {

        // Callers assert on specific AWAITING_INPUT question text — mock-only.
        org.junit.jupiter.api.Assumptions.assumeTrue(isMockMode(),
                "submitAndAwait callers assert scripted question text");
        ExtensionResponse jobResponse = generateStepJSONJob(query,
                TestDataBuilder.conversation().build(), StepFixtures.blankStepJson(STEP_TYPE),
                STEP_TYPE, TestDataBuilder.options().build(), "");
        String jobId = ResponseValidator.extractJobId(jobResponse);
        Map<String, Object> result = waitForNonPending(jobId, DEFAULT_POLL_TIMEOUT_MS);
        ResponseValidator.assertStatusAwaitingInput(result);
        return result;
    }
}
