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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Section 2.3 — Inform a Person ({@code CST_1030}) Phase 2 shape verification.
 *
 * <p>Display-only step. Each test pins one observable contract of the final step JSON.</p>
 */
@Tag("step-generation")
@Tag("real-mode")
class InformAPersonPhase2ShapeTest extends BaseStepGenerationTest {

    private static final String STEP_TYPE = "CST_1030";

    private static String informPhase2(String variablesJsonArray, String message,
                                       String rolesJsonArray, String title) {

        return "{\"variables\":[" + variablesJsonArray + "],"
                + "\"message\":" + jsonString(message) + ","
                + "\"roles\":[" + rolesJsonArray + "],"
                + "\"title\":" + jsonString(title) + "}";
    }

    @Test
    void messageKristaVariableTagsTransformedNotLeftRaw() {

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("inform"));
        mockPhase2Responses(informPhase2(
                "",
                "Order total: <<krista variable>>order.total<</krista variable>>",
                "",
                "Order Total"));

        Map<String, Object> result = runShape("Inform user with order total");
        String generated = ResponseValidator.extractGeneratedResult(result);
        // The structural contract (no raw tags) holds in both modes.
        assertFalse(generated.contains("<<krista variable>>"),
                "Raw <<krista variable>> tags must NOT remain in the generated message");
        // Mock mode: assert the specific variable path from the scripted Phase 2 stub.
        // Real mode: skip — the real LLM may use a different variable reference.
        if (isMockMode()) {
            assertTrue(generated.contains("order.total"),
                    "Variable reference must survive (inline or in variables[])");
        }
    }

    @Test
    void variableInMessageNotDuplicatedInVariablesArray() {

        // Mock-only: asserts that the builder does not duplicate the variable name from the mock
        // Phase 2 stub. In real mode the real LLM generates its own variable naming.
        Assumptions.assumeTrue(isMockMode(),
                "Asserts on builder round-trip of mock Phase 2 stub values — mock-only.");

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("inform"));
        mockPhase2Responses(informPhase2(
                "",
                "Tax: <<krista variable>>totalTax<</krista variable>>",
                "",
                "Tax Display"));

        Map<String, Object> result = runShape("Inform user with totalTax");
        String generated = ResponseValidator.extractGeneratedResult(result);
        int firstIdx = generated.indexOf("totalTax");
        int lastIdx = generated.lastIndexOf("totalTax");
        assertTrue(firstIdx >= 0, "totalTax must be present");
        assertTrue(firstIdx == lastIdx,
                "totalTax must appear exactly once — found duplicate at index " + lastIdx);
    }

    @Test
    void messageTemplatePresentInAttributes() {

        // CST_1030's standard step JSON carries attributes.messageTemplate. Verify it survives.
        mockPhase1Responses(summaryResponse("F"), confirmedResponse("inform"));
        mockPhase2Responses(informPhase2("", "Hi there", "", "Greeting"));

        Map<String, Object> result = runShape("Inform user");
        String generated = ResponseValidator.extractGeneratedResult(result);
        assertTrue(generated.contains("messageTemplate"),
                "Inform step JSON must carry attributes.messageTemplate");
    }

    @Test
    void dotNotationPathPreserved() {

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("inform"));
        mockPhase2Responses(informPhase2(
                "",
                "Hi <<krista variable>>customer.name<</krista variable>>",
                "",
                "Greeting"));

        Map<String, Object> result = runShape("Greet customer.name");
        String generated = ResponseValidator.extractGeneratedResult(result);
        // Mock mode: assert the exact dotted path from the scripted Phase 2 stub.
        // Real mode: skip — the real LLM may use a different reference form.
        if (isMockMode()) {
            assertTrue(generated.contains("customer.name"),
                    "Dotted subfield path must be preserved verbatim");
        }
    }

    private Map<String, Object> runShape(String query) {

        ExtensionResponse r = generateStepJSONJob(query, TestDataBuilder.conversation().build(),
                StepFixtures.blankStepJson(STEP_TYPE), STEP_TYPE,
                TestDataBuilder.options().build(), "");
        String jobId = ResponseValidator.extractJobId(r);
        app.krista.extensions.ai.studio_ai.stepGeneration.suite.simulator.UserSimulator chosen
                = isMockMode() ? new ScriptedUserSimulator("yes")
                : new app.krista.extensions.ai.studio_ai.stepGeneration.suite.simulator.HaikuUserSimulator(query);
        Map<String, Object> result = drainJob(jobId, chosen);
        ResponseValidator.assertStatusComplete(result);
        return result;
    }
}
