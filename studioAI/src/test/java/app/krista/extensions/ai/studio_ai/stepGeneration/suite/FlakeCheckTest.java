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
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.ResponseValidator;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.TestDataBuilder;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.fixtures.StepFixtures;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.simulator.HaikuUserSimulator;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Tag;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Section 12 — Flake check (9 tests, real-mode only).
 *
 * <p>Three sensitive flows × three repetitions each — the same scenario run thrice to catch
 * non-determinism in the multi-turn pathway. A test that passes 3/3 times against the real LLM
 * is unlikely to be flaky; a test that passes inconsistently surfaces a latent race or
 * non-deterministic prompt-handling bug.</p>
 *
 * <p>Each scenario uses {@link RepeatedTest @RepeatedTest(3)}, so 3 scenarios × 3 reps = 9 test
 * executions.</p>
 */
@Tag("step-generation")
@Tag("real-mode")
class FlakeCheckTest extends BaseStepGenerationTest {

    private String defaultConv() { return TestDataBuilder.conversation().build(); }
    private String defaultOpts() {
        // Seed the context variables and workspace data referenced by repeated flake-check
        // scenarios — current.amount (decision), Customer entity (entity search).
        return TestDataBuilder.options()
                .withCurrentVariable("amount", "Currency")
                .withEntityNamedFieldsAndInvoker("Customer", "NetSuite",
                        "INV_test_netsuite_0001",
                        "name:Text", "email:Email", "status:Text")
                .build();
    }
    private String blankStep(String stepType) { return StepFixtures.blankStepJson(stepType); }

    @BeforeEach
    void skipUnlessRealMode() {

        Assumptions.assumeFalse(isMockMode(),
                "Flake-check tests require real LLM mode. "
                        + "Set test.llm.mode=real in test.properties to run.");
    }

    /**
     * AskAPerson multi-turn — the most common flow. Repeated 3× to catch LLM non-determinism in
     * the SUMMARY-then-CONFIRMED handshake.
     */
    @RepeatedTest(3)
    void askAPersonMultiTurnStable() {

        String goal = "Ask user for full name (Person), date of birth (Date, past dates only), "
                + "and email (Email). Confirm when ready.";

        ExtensionResponse r = generateStepJSONJob(goal, defaultConv(),
                blankStep("CST_1040"), "CST_1040", defaultOpts(), "");
        Map<String, Object> result = drainJob(ResponseValidator.extractJobId(r),
                new HaikuUserSimulator(goal));
        ResponseValidator.assertStatusComplete(result);
        String generated = ResponseValidator.extractGeneratedResult(result);
        assertTrue(generated.contains("CST_1040"),
                "Repeated AskAPerson run must consistently produce CST_1040");
    }

    /**
     * AskASystem with an entity lookup — exercises the entity-resolution Phase 1 path. Repeated
     * 3× to catch flakiness in entity matching.
     */
    @RepeatedTest(3)
    void askASystemWithEntityStable() {

        String goal = "Search Customer entity from CRM where status equals 'active' and "
                + "limit to 10 results. Confirm when ready.";

        ExtensionResponse r = generateStepJSONJob(goal, defaultConv(),
                blankStep("CST_1050"), "CST_1050",
                TestDataBuilder.options().withEntityNamed("Customer").build(), "");
        Map<String, Object> result = drainJob(ResponseValidator.extractJobId(r),
                new HaikuUserSimulator(goal));
        ResponseValidator.assertStatusComplete(result);
        String generated = ResponseValidator.extractGeneratedResult(result);
        assertTrue(generated.contains("CST_1050"),
                "Repeated AskASystem run must consistently produce CST_1050");
    }

    /**
     * MakeADecision — exercises the formula/expression construction path. Repeated 3× to catch
     * non-deterministic formula building.
     */
    @RepeatedTest(3)
    void makeADecisionStable() {

        String goal = "If current.amount is greater than 1000 then HighValue else Standard. "
                + "Confirm when ready.";

        ExtensionResponse r = generateStepJSONJob(goal, defaultConv(),
                blankStep("CST_1070"), "CST_1070", defaultOpts(), "");
        Map<String, Object> result = drainJob(ResponseValidator.extractJobId(r),
                new HaikuUserSimulator(goal));
        ResponseValidator.assertStatusComplete(result);
        String generated = ResponseValidator.extractGeneratedResult(result);
        assertTrue(generated.contains("CST_1070"),
                "Repeated MakeADecision run must consistently produce CST_1070");
    }
}
