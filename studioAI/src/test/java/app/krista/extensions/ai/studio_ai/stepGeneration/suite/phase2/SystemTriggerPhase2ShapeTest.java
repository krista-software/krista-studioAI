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
 * Section 2.8 — System Trigger ({@code CST_1020}) Phase 2 shape verification.
 *
 * <p>Two trigger modes — time-based (cron) and event-based (request match).</p>
 */
@Tag("step-generation")
@Tag("real-mode")
class SystemTriggerPhase2ShapeTest extends BaseStepGenerationTest {

    private static final String STEP_TYPE = "CST_1020";

    private static String timeBasedTrigger(String time, String daysJsonArray,
                                           String monthsJsonArray, String title) {

        return "{\"title\":" + jsonString(title)
                + ",\"time\":" + jsonString(time)
                + ",\"timeBasedRepetition\":true"
                + ",\"days\":[" + daysJsonArray + "]"
                + ",\"months\":[" + monthsJsonArray + "]}";
    }

    private static String eventBasedTrigger(String matchedRequest, String matchedExtension,
                                            String title) {

        return "{\"title\":" + jsonString(title)
                + ",\"matchedRequest\":" + jsonString(matchedRequest)
                + ",\"matchedExtension\":" + jsonString(matchedExtension)
                + ",\"inputParams\":[]}";
    }

    @Test
    void timeBasedTriggerProducesScheduleStructure() {

        // Time-based trigger emits attributes.scheduleType/schedules[] with cron expressions.
        mockPhase1Responses(summaryResponse("F"), confirmedResponse("time trigger"));
        mockPhase2Responses(timeBasedTrigger(
                "00-09-00", "\"Mon\",\"Fri\"", "", "Trigger Mon/Fri at 9 AM"));

        Map<String, Object> result = runShape("Trigger Mon and Fri at 9 AM");
        String generated = ResponseValidator.extractGeneratedResult(result);
        assertTrue(generated.contains("scheduleType"),
                "Time-based trigger attributes must carry scheduleType key");
        assertTrue(generated.contains("schedules"),
                "Time-based trigger attributes must carry schedules array");
        assertTrue(generated.contains("cron"),
                "schedules entries must carry a cron expression key");
        assertTrue(generated.contains("com.krista.net.model.scheduler.ScheduleInfo"),
                "schedules entry must carry the ScheduleInfo FQN type discriminator");
    }

    @Test
    void cronExpressionPresentInSchedule() {

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("time trigger"));
        mockPhase2Responses(timeBasedTrigger(
                "15-14-30", "", "", "Trigger 15th at 2:30 PM"));

        Map<String, Object> result = runShape("Trigger 15th of every month at 2:30 PM");
        String generated = ResponseValidator.extractGeneratedResult(result);
        assertTrue(generated.contains("\"cron\":\"") || generated.contains("\"cron\" : \""),
                "schedules entry must carry a non-empty cron string");
    }

    @Test
    void eventBasedTriggerProducesRequestMappingStructure() {

        // Event-based triggers convert matchedRequest/matchedExtension into
        // requestInputMapping/requestInputExpressions.
        mockPhase1Responses(summaryResponse("F"), confirmedResponse("event trigger"));
        mockPhase2Responses(eventBasedTrigger(
                "New Order Received", "CRM", "Trigger on New Order Received"));

        Map<String, Object> result = runShape("Trigger when new order received");
        String generated = ResponseValidator.extractGeneratedResult(result);
        assertTrue(generated.contains("requestInputMapping"),
                "Event-based trigger attributes must include requestInputMapping");
        assertTrue(generated.contains("requestInputExpressions"),
                "Event-based trigger attributes must include requestInputExpressions");
    }

    @Test
    void titlePreservedAtTopLevel() {

        // Mock-only: asserts that the builder round-trips the specific title from the mock Phase 2
        // stub. In real mode the real LLM generates its own title.
        Assumptions.assumeTrue(isMockMode(),
                "Asserts on builder round-trip of mock Phase 2 stub values — mock-only.");

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("trigger"));
        mockPhase2Responses(timeBasedTrigger(
                "00-09-00", "", "", "Distinct Trigger Title"));

        Map<String, Object> result = runShape("Daily at 9 AM");
        String generated = ResponseValidator.extractGeneratedResult(result);
        assertTrue(generated.contains("Distinct Trigger Title"),
                "LLM-supplied title must round-trip to the top-level title field");
    }

    private Map<String, Object> runShape(String query) {

        // Event-based trigger tests reference wait-for-event requests by name. Real-mode
        // production LLM only accepts wait-for-event requests that exist in the workspace.
        String options = TestDataBuilder.options()
                .withRequestNamedTyped("New Order Received", "CRM", "WAIT_FOR_EVENT")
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
