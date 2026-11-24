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

package app.krista.extensions.ai.studio_ai.stepGeneration.suite;

import app.krista.extension.executor.ExtensionResponse;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.BaseStepGenerationTest;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.DualModeAssertions;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.ResponseValidator;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.Scenario;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.StepJsonAssertions;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.TestDataBuilder;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.fixtures.StepFixtures;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.simulator.HaikuUserSimulator;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Section 11 — Provider parity (10 tests, real-mode only).
 *
 * <p>Five canonical scenarios × two providers (Claude, OpenAI). Each test verifies the step JSON
 * produced by the real LLM satisfies the structural and semantic contracts customers rely on —
 * step type code, top-level keys, attributes structure, manageInfoConfig presence, and the
 * canonical data values appearing in the output. Both providers must produce equivalent
 * structural shapes for the same goal.</p>
 *
 * <p>Provider selection: set {@code test.llm.provider=Claude} or {@code test.llm.provider=OpenAI}
 * in {@code test.properties}. To run the full 10-test matrix, execute the suite twice — once per
 * provider. Tests for the non-configured provider skip via {@link Assumptions}.</p>
 */
@Tag("step-generation")
@Tag("real-mode")
class ProviderParityTest extends BaseStepGenerationTest {

    @BeforeEach
    void skipUnlessRealMode() {

        Assumptions.assumeFalse(isMockMode(),
                "Provider parity tests require real LLM mode. Set test.llm.mode=real in test.properties.");
    }

    private void assumeProviderMatches(String provider) {

        String configured = CONFIG.getLlmProvider();
        Assumptions.assumeTrue(configured.equalsIgnoreCase(provider),
                "Skipping " + provider + " — configured provider is " + configured
                        + ". Set test.llm.provider=" + provider + " to run.");
    }

    @ParameterizedTest(name = "askAPersonOnProvider[{0}]")
    @ValueSource(strings = {"Claude", "OpenAI"})
    void askAPersonProducesValidStepOnProvider(String provider) {

        assumeProviderMatches(provider);
        Scenario s = new Scenario(
                "Ask user for full name (Person), email (Email), and phone (Phone). Confirm when ready.")
                .forStepType("CST_1040")
                .expectFieldCount(3)
                .expectFieldTypes("Person", "Email", "Phone")
                .withRealModeFieldCountTolerance(1)
                .requireDataValues("Person", "Email", "Phone");

        Map<String, Object> result = runProviderScenario(s, "CST_1040", null);
        DualModeAssertions.assertBoundedFields(result, s, "CST_1040");
    }

    @ParameterizedTest(name = "askASystemOnProvider[{0}]")
    @ValueSource(strings = {"Claude", "OpenAI"})
    void askASystemWithEntityLookupOnProvider(String provider) {

        assumeProviderMatches(provider);
        Scenario s = new Scenario(
                "Search the Order entity where status equals 'Open' and total greater than 100; "
                + "return at most 20 results sorted by createdDate descending. Confirm when ready.")
                .forStepType("CST_1050")
                .requireGeneratedContains("CST_1050", "manageInfoConfig", "requestInputMapping");

        Map<String, Object> result = runProviderScenario(s, "CST_1050", "Order");
        DualModeAssertions.assertBoundedFields(result, s, "CST_1050");
        // Provider-parity-specific: the produced attributes carry the canonical AskASystem keys
        // regardless of which provider generated the response.
        JsonObject root = StepJsonAssertions.on(ResponseValidator.extractGeneratedResult(result))
                .hasType("CST_1050").raw();
        JsonObject attrs = root.getAsJsonObject("attributes");
        assertTrue(attrs.has("requestInputMapping"),
                provider + " AskASystem must produce attributes.requestInputMapping");
        assertTrue(attrs.has("requestInputExpressions"),
                provider + " AskASystem must produce attributes.requestInputExpressions");
    }

    @ParameterizedTest(name = "makeADecisionOnProvider[{0}]")
    @ValueSource(strings = {"Claude", "OpenAI"})
    void makeADecisionOnProvider(String provider) {

        assumeProviderMatches(provider);
        Scenario s = new Scenario(
                "If current.age is greater than 18 route to Adult else Minor. Confirm when ready.")
                .forStepType("CST_1070")
                .requireGeneratedContains("CST_1070", "condition", "manageInfoConfig", "branchingGroups");

        Map<String, Object> result = runProviderScenario(s, "CST_1070", null);
        DualModeAssertions.assertBoundedFields(result, s, "CST_1070");
        // Decision must carry the Expression DTO in attributes.condition for both providers.
        JsonObject root = StepJsonAssertions.on(ResponseValidator.extractGeneratedResult(result))
                .hasType("CST_1070").raw();
        JsonObject attrs = root.getAsJsonObject("attributes");
        assertTrue(attrs.has("condition"),
                provider + " Decision must produce attributes.condition Expression DTO");
    }

    @ParameterizedTest(name = "loopOnProvider[{0}]")
    @ValueSource(strings = {"Claude", "OpenAI"})
    void loopOnProvider(String provider) {

        assumeProviderMatches(provider);
        Scenario s = new Scenario(
                "Iterate over current.orderItems and process each one. Confirm when ready.")
                .forStepType("CST_1100")
                .requireGeneratedContains("CST_1100", "loopingType", "maxLoopCount", "manageInfoConfig");

        Map<String, Object> result = runProviderScenario(s, "CST_1100", null);
        DualModeAssertions.assertBoundedFields(result, s, "CST_1100");
    }

    @ParameterizedTest(name = "callAnotherConversationOnProvider[{0}]")
    @ValueSource(strings = {"Claude", "OpenAI"})
    void callAnotherConversationOnProvider(String provider) {

        assumeProviderMatches(provider);
        Scenario s = new Scenario(
                "Call the Send Welcome Email conversation from the Notifications topic. Confirm when ready.")
                .forStepType("CST_1075")
                .requireGeneratedContains("CST_1075", "conversationName", "channelName",
                        "inputVariableMapping", "outputVariableMapping", "manageInfoConfig");

        Map<String, Object> result = runProviderScenario(s, "CST_1075", null);
        DualModeAssertions.assertBoundedFields(result, s, "CST_1075");
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    private Map<String, Object> runProviderScenario(Scenario scenario, String stepType, String entityName) {

        // Seed the workspace with the conversations + entities every parameterized scenario in
        // this class references. Real-mode production LLM refuses to fabricate non-existent
        // workspace data.
        TestDataBuilder.OptionsBuilder b = TestDataBuilder.options()
                .withConversationNamed("Send Welcome Email", "Notifications");
        if ("Customer".equalsIgnoreCase(entityName)) {
            b.withEntityNamedAndFields("Customer", "name:Text", "email:Email", "status:Text");
        } else if ("Order".equalsIgnoreCase(entityName)) {
            b.withEntityNamedAndFields("Order", "status:Text", "totalAmount:Number");
        } else if (entityName != null) {
            b.withEntityNamed(entityName);
        }
        String options = b.build();
        ExtensionResponse r = generateStepJSONJob(scenario.goal(),
                TestDataBuilder.conversation().build(),
                StepFixtures.blankStepJson(stepType), stepType, options, "");
        Map<String, Object> result = drainJob(ResponseValidator.extractJobId(r),
                new HaikuUserSimulator(scenario.goal()));
        ResponseValidator.assertStatusComplete(result);
        return result;
    }
}
