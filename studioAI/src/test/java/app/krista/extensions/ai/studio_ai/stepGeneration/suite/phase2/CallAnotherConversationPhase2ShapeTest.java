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

package app.krista.extensions.ai.studio_ai.stepGeneration.suite.phase2;

import app.krista.extension.executor.ExtensionResponse;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.BaseStepGenerationTest;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.ResponseValidator;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.TestDataBuilder;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.fixtures.StepFixtures;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.simulator.ScriptedUserSimulator;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Section 2.9 — Call Another Conversation ({@code CST_1075}) Phase 2 shape verification.
 *
 * <p>Top-level attribute keys: {@code conversationName}, {@code channelName}, {@code channelId},
 * {@code beginASeparateConversation}, {@code skipStepIfValuesAvailable},
 * {@code inputVariableMapping}, {@code outputVariableMapping}.</p>
 */
@Tag("step-generation")
@Tag("real-mode")
class CallAnotherConversationPhase2ShapeTest extends BaseStepGenerationTest {

    private static final String STEP_TYPE = "CST_1075";

    private static String callConvPhase2(String conversationName, String channelName, boolean separate,
                                         String inputMappingJson, String outputMappingJson,
                                         String title) {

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
        for (int i = 0; i < n; i++) {
            a[i] = s;
        }
        return a;
    }

    @Test
    void allRequiredAttributeKeysPresent() {

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("call conv"));
        mockPhase2Responses(repeat(callConvPhase2(
                "Send Welcome", "Notifications", false, "", "", "Call Send Welcome"), 3));

        Map<String, Object> result = runShape("Call Send Welcome");
        String generated = ResponseValidator.extractGeneratedResult(result);
        for (String key : new String[]{"conversationName", "channelName", "channelId",
                "beginASeparateConversation", "skipStepIfValuesAvailable",
                "inputVariableMapping", "outputVariableMapping"}) {
            assertTrue(generated.contains(key),
                    "CallAnotherConversation step JSON must carry '" + key + "' key in attributes");
        }
    }

    @Test
    void conversationNameRoundTrips() {

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("call conv"));
        mockPhase2Responses(repeat(callConvPhase2(
                "Credit Check", "Compliance", false, "", "", "Credit Check"), 3));

        Map<String, Object> result = runShape("Call Credit Check");
        String generated = ResponseValidator.extractGeneratedResult(result);
        assertTrue(generated.contains("Credit Check"),
                "conversationName must round-trip to attributes");
    }

    @Test
    void channelIdRoundTrips() {

        // Mock-only: asserts that the builder round-trips the channelId from the mock Phase 2 stub.
        // In real mode the real LLM resolves its own channelId from the workspace data.
        Assumptions.assumeTrue(isMockMode(),
                "Asserts on builder round-trip of mock Phase 2 stub values — mock-only.");

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("call conv"));
        mockPhase2Responses(repeat(callConvPhase2(
                "Send Welcome", "Notifications", false, "", "", "Call Send Welcome"), 3));

        Map<String, Object> result = runShape("Call Send Welcome");
        String generated = ResponseValidator.extractGeneratedResult(result);
        assertTrue(generated.contains("defnMult_test_topic_0001"),
                "channelId must round-trip to attributes");
    }

    @Test
    void separateModeReflectedInAttributes() {

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("separate conv"));
        mockPhase2Responses(repeat(callConvPhase2(
                "Customer Onboarding", "Onboarding", true, "", "",
                "Start Customer Onboarding"), 3));

        Map<String, Object> result = runShape("Start Customer Onboarding as separate thread");
        String generated = ResponseValidator.extractGeneratedResult(result);
        assertTrue(generated.contains("\"beginASeparateConversation\":true")
                        || generated.contains("\"beginASeparateConversation\" : true"),
                "Separate mode must set beginASeparateConversation=true in attributes");
    }

    @Test
    void titlePreservedAtTopLevel() {

        // Mock-only: asserts that the builder round-trips the specific title from the mock Phase 2
        // stub. In real mode the real LLM generates its own title.
        Assumptions.assumeTrue(isMockMode(),
                "Asserts on builder round-trip of mock Phase 2 stub values — mock-only.");

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("call conv"));
        mockPhase2Responses(repeat(callConvPhase2(
                "Send Welcome", "Notifications", false, "", "",
                "Custom Call Title"), 3));

        Map<String, Object> result = runShape("Call Send Welcome");
        String generated = ResponseValidator.extractGeneratedResult(result);
        assertTrue(generated.contains("Custom Call Title"),
                "LLM-supplied title must round-trip to the top-level title field");
    }

    private Map<String, Object> runShape(String query) {

        // Seed the conversations referenced by tests in this file. Real-mode production LLM
        // refuses to fabricate non-existent target conversations.
        String options = TestDataBuilder.options()
                .withConversationNamed("Send Welcome", "Notifications")
                .withConversationNamed("Send Welcome Email", "Notifications")
                .withConversationNamed("Credit Check", "Compliance")
                .withConversationNamed("Customer Onboarding", "Onboarding")
                .withConversationNamed("Calculate Tax", "Finance")
                .build();
        ExtensionResponse r = generateStepJSONJob(query, TestDataBuilder.conversation().build(),
                StepFixtures.blankStepJson(STEP_TYPE), STEP_TYPE,
                options, "");
        String jobId = ResponseValidator.extractJobId(r);
        app.krista.extensions.ai.studio_ai.stepGeneration.suite.simulator.UserSimulator chosen
                = isMockMode() ? new ScriptedUserSimulator("yes")
                : new app.krista.extensions.ai.studio_ai.stepGeneration.suite.simulator.HaikuUserSimulator(query);
        Map<String, Object> result = drainJob(jobId, chosen);
        ResponseValidator.assertStatusComplete(result);
        return result;
    }
}
