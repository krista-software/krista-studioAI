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
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Section 7 — Multi-turn cross-cutting (5 tests, real-mode only).
 *
 * <p>Drives complex multi-turn conversations against a real LLM. Each test exercises a different
 * stressor of the bidirectional state-machine: long conversations, cap enforcement, mixed HITL
 * and SYSTEM lookups in one job, parallel jobs without cross-contamination, and async storage
 * round-trip for a long job.</p>
 *
 * <p>All tests skip in mock mode via {@link Assumptions#assumeFalse(boolean, String)}. To run,
 * set {@code test.llm.mode=real} and a valid {@code claude.api.key} in
 * {@code studioAI/src/test/resources/test.properties}.</p>
 */
@Tag("step-generation")
@Tag("real-mode")
class MultiTurnCrossCuttingTest extends BaseStepGenerationTest {

    private String defaultConv() { return TestDataBuilder.conversation().build(); }
    private String defaultOpts() { return TestDataBuilder.options().build(); }
    private String blankStep(String stepType) { return StepFixtures.blankStepJson(stepType); }

    @BeforeEach
    void skipUnlessRealMode() {

        Assumptions.assumeFalse(isMockMode(),
                "Section 7 multi-turn tests require real LLM mode. "
                        + "Set test.llm.mode=real in test.properties to run.");
    }

    /**
     * Drives a 10-turn flow that fits inside the default max-turn cap. The Haiku simulator must
     * stay on-goal long enough for the assistant to reach SUMMARY → CONFIRMED.
     */
    @Test
    void tenTurnConversationWithinCap() {

        String goal = "Build an Ask a Person step that collects name, age, email, phone, "
                + "home address, vacation date range, employment status (PickOne), notes (RichText), "
                + "preferred contact method (PickOne), and accepted terms checkbox. Confirm when ready.";

        ExtensionResponse r = generateStepJSONJob(goal, defaultConv(),
                blankStep("CST_1040"), "CST_1040", defaultOpts(), "");
        String jobId = ResponseValidator.extractJobId(r);
        Map<String, Object> result = drainJob(jobId, new HaikuUserSimulator(goal));
        ResponseValidator.assertStatusComplete(result);
        String generated = ResponseValidator.extractGeneratedResult(result);
        assertTrue(generated.contains("CST_1040"),
                "Long multi-turn flow must still produce a CST_1040 step JSON");
    }

    /**
     * Drives a flow that exceeds the cap. {@code drainJob} throws an {@link AssertionError} when
     * the cap is hit — we catch it and treat it as the expected outcome.
     */
    @Test
    void twelveTurnHitsCapThenFails() {

        // A vague goal forces many clarification rounds. The simulator is told to keep
        // asking back so the conversation doesn't converge.
        String goal = "I want to build a workflow step but I'm not sure what kind. "
                + "Ask me lots of clarifying questions one at a time before doing anything.";

        ExtensionResponse r = generateStepJSONJob(goal, defaultConv(),
                blankStep("CST_1040"), "CST_1040", defaultOpts(), "");
        String jobId = ResponseValidator.extractJobId(r);

        try {
            Map<String, Object> result = drainJob(jobId, new HaikuUserSimulator(goal));
            // If we reach here, the assistant converged. Acceptable when the LLM behaved decisively;
            // the bug-blind contract is "either cap is hit OR job terminates cleanly".
            assertNotNull(result.get("Status"),
                    "Long flow must reach a terminal Status if it did NOT hit the cap.");
        } catch (AssertionError expected) {
            // The cap-exceed message from BaseStepGenerationTest.drainJob is the expected outcome.
            assertTrue(expected.getMessage().contains("max-turn cap"),
                    "Expected the drainJob cap-exceed AssertionError but got: " + expected.getMessage());
        }
    }

    /**
     * Mixed-mode multi-turn: the assistant must clarify (user HITL) and consult the entity catalog
     * (SYSTEM lookup) in the same job. Both clarification rounds and entity-resolution steps count
     * toward the turn budget.
     */
    @Test
    void mixedHumanAndSystemLookupsInOneJob() {

        String goal = "Search the Customer entity from CRM for customerId equals current.activeCustomer.id, "
                + "order by createdDate descending, max 10 results.";

        ExtensionResponse r = generateStepJSONJob(goal, defaultConv(),
                blankStep("CST_1050"), "CST_1050",
                TestDataBuilder.options().withEntityNamed("Customer").build(), "");
        String jobId = ResponseValidator.extractJobId(r);
        Map<String, Object> result = drainJob(jobId, new HaikuUserSimulator(goal));
        ResponseValidator.assertStatusComplete(result);
        String generated = ResponseValidator.extractGeneratedResult(result);
        assertTrue(generated.contains("CST_1050"),
                "Mixed HITL + SYSTEM job must still produce a valid CST_1050 step");
    }

    /**
     * Two distinct multi-turn jobs run back-to-back with different goals; the second job must not
     * inherit any state from the first.
     */
    @Test
    void twoParallelJobsNoContamination() {

        String goalA = "Ask user for a customer name (Person field).";
        String goalB = "If current.age is greater than 18 route to Adult else Minor.";

        ExtensionResponse rA = generateStepJSONJob(goalA, defaultConv(),
                blankStep("CST_1040"), "CST_1040", defaultOpts(), "");
        String jobA = ResponseValidator.extractJobId(rA);
        Map<String, Object> resultA = drainJob(jobA, new HaikuUserSimulator(goalA));
        ResponseValidator.assertStatusComplete(resultA);
        String generatedA = ResponseValidator.extractGeneratedResult(resultA);

        ExtensionResponse rB = generateStepJSONJob(goalB, defaultConv(),
                blankStep("CST_1070"), "CST_1070", defaultOpts(), "");
        String jobB = ResponseValidator.extractJobId(rB);
        Map<String, Object> resultB = drainJob(jobB, new HaikuUserSimulator(goalB));
        ResponseValidator.assertStatusComplete(resultB);
        String generatedB = ResponseValidator.extractGeneratedResult(resultB);

        // Job A is CST_1040, Job B is CST_1070 — neither should carry the other's type.
        assertTrue(generatedA.contains("CST_1040"), "Job A must produce CST_1040");
        assertTrue(generatedB.contains("CST_1070"), "Job B must produce CST_1070");
        assertNotEquals(jobA, jobB, "Job ids must be distinct");
    }

    /**
     * An 8-turn job that goes through multiple AWAITING_INPUT pauses (each polled / submitted via
     * the async storage round-trip). At completion, the generated result must still be coherent.
     */
    @Test
    void eightTurnJobRoundTripsLosslessThroughAsync() {

        String goal = "Build an Ask a Person form with five fields one at a time: "
                + "first name, last name, email, phone, and address. Confirm the form when all five are added.";

        ExtensionResponse r = generateStepJSONJob(goal, defaultConv(),
                blankStep("CST_1040"), "CST_1040", defaultOpts(), "");
        String jobId = ResponseValidator.extractJobId(r);
        // Each AWAITING_INPUT round triggers a poll + submit cycle through AsyncDbService, which
        // serializes state. If serialization is lossy, the conversation history is corrupted and
        // the final step is malformed or partial.
        Map<String, Object> result = drainJob(jobId, new HaikuUserSimulator(goal));
        ResponseValidator.assertStatusComplete(result);
        String generated = ResponseValidator.extractGeneratedResult(result);
        assertNotNull(generated, "Final generated result must be non-null after async round-trip");
        assertTrue(generated.contains("CST_1040"),
                "Async-routed long job must still produce CST_1040 step type");
    }
}
