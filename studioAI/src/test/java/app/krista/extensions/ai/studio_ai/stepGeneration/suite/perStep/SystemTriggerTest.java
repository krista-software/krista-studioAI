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
 * Section 1.8 — System Trigger ({@code CST_1020}).
 *
 * <p>Conversation starter triggered by a schedule or by a wait-for-event request. No inline
 * ManageInformation. Phase 2 emits one of two shapes — time-based or event-based — per
 * {@code prompts/system_trigger.txt}.</p>
 */
@Tag("step-generation")
class SystemTriggerTest extends BaseStepGenerationTest {

    private static final String STEP_TYPE = "CST_1020";

    private static String timeBasedTrigger(String time, String[] days, String[] months, String title) {

        StringBuilder ds = new StringBuilder("[");
        for (int i = 0; i < days.length; i++) { if (i > 0) ds.append(","); ds.append(jsonString(days[i])); }
        ds.append("]");
        StringBuilder ms = new StringBuilder("[");
        for (int i = 0; i < months.length; i++) { if (i > 0) ms.append(","); ms.append(jsonString(months[i])); }
        ms.append("]");
        return "{\"title\":" + jsonString(title) + ",\"time\":" + jsonString(time)
                + ",\"timeBasedRepetition\":true,\"months\":" + ms + ",\"days\":" + ds + "}";
    }

    private static String eventBasedTrigger(String matchedRequest, String matchedExtension, String title) {

        return "{\"title\":" + jsonString(title)
                + ",\"matchedRequest\":" + jsonString(matchedRequest)
                + ",\"matchedExtension\":" + jsonString(matchedExtension)
                + ",\"inputParams\":[]}";
    }

    @Tag("real-mode")
    @Test
    void timeBasedDailyAtTime() {

        mockPhase1Responses(
                summaryResponse("Trigger every day at 9 AM. Proceed?"),
                confirmedResponse("time-based trigger: time=00-09-00, days=[], months=[]"));
        mockPhase2Responses(timeBasedTrigger("00-09-00", new String[]{}, new String[]{}, "Trigger at 9 AM daily"));
        runJob("Trigger every day at 9 AM", new ScriptedUserSimulator("yes"));
    }

    @Tag("real-mode")
    @Test
    void timeBasedSpecificDays() {

        mockPhase1Responses(
                summaryResponse("Trigger Mon and Fri at 5 PM. Proceed?"),
                confirmedResponse("time-based: time=00-17-00, days=[Mon,Fri]"));
        mockPhase2Responses(timeBasedTrigger("00-17-00", new String[]{"Mon", "Fri"}, new String[]{}, "Trigger at 5 PM Mon/Fri"));
        runJob("Trigger every Monday and Friday at 5 PM", new ScriptedUserSimulator("yes"));
    }

    @Tag("real-mode")
    @Test
    void timeBasedInterval() {

        mockPhase1Responses(
                summaryResponse("Trigger every 30 minutes. Proceed?"),
                confirmedResponse("time-based interval: time=00-00-30"));
        mockPhase2Responses(timeBasedTrigger("00-00-30", new String[]{}, new String[]{}, "Trigger every 30 minutes"));
        runJob("Trigger every 30 minutes", new ScriptedUserSimulator("yes"));
    }

    @Tag("real-mode")
    @Test
    void timeBasedSpecificDayOfMonthCron() {

        mockPhase1Responses(
                summaryResponse("Trigger on 15th at 2:30 PM. Proceed?"),
                confirmedResponse("time-based DD=15, time=15-14-30"));
        mockPhase2Responses(timeBasedTrigger("15-14-30", new String[]{}, new String[]{}, "Trigger 15th at 2:30 PM"));
        runJob("Trigger on the 15th of every month at 2:30 PM", new ScriptedUserSimulator("yes"));
    }

    @Test
    void timeBasedSelectedMonths() {

        mockPhase1Responses(
                summaryResponse("Trigger Mon at 9 AM in Q1. Proceed?"),
                confirmedResponse("time-based: time=00-09-00, days=[Mon], months=[Jan,Feb,Mar]"));
        mockPhase2Responses(timeBasedTrigger("00-09-00", new String[]{"Mon"},
                new String[]{"Jan", "Feb", "Mar"}, "Trigger Q1 Mondays"));
        runJob("Trigger every Monday at 9 AM in Q1 only (January, February, March)", new ScriptedUserSimulator("yes"));
    }

    @Tag("real-mode")
    @Test
    void eventBasedSingleRequest() {

        mockPhase1Responses(
                summaryResponse("Trigger on New Order Received from CRM. Proceed?"),
                confirmedResponse("event-based: matchedRequest='New Order Received', extension=CRM"));
        mockPhase2Responses(eventBasedTrigger("New Order Received", "CRM", "Trigger on New Order Received (CRM)"));
        runJob("Trigger when New Order Received request is called from CRM", new ScriptedUserSimulator("yes"));
    }

    @Test
    void eventBasedRequestNotInList() {

        mockPhase1Responses(userQuestionResponse(
                "MyEvent request was not found in workspace via AVAILABLE_REQUESTS. Provide an alternative?"));
        Map<String, Object> result = submitAndAwait("Trigger when MyEvent request is called");
        ResponseValidator.assertQuestionContains(result, "MyEvent");
    }

    @Test
    void eventBasedRejectsNonWaitForEvent() {

        mockPhase1Responses(userQuestionResponse(
                "Get Customer is a query-system request. SystemTrigger only accepts wait-for-event requests."));
        Map<String, Object> result = submitAndAwait("Trigger when Get Customer query is called");
        ResponseValidator.assertQuestionContains(result, "wait-for-event");
    }

    @Test
    void inlineManageInfoRejection() {

        mockPhase1Responses(userQuestionResponse(
                "SystemTrigger does not support inline ManageInformation. Either drop the counter create or split into a separate ManageInformation step."));
        Map<String, Object> result = submitAndAwait("Trigger every Monday at 9 AM and create a counter variable to 0");
        ResponseValidator.assertQuestionContains(result, "inline");
    }

    @ParameterizedTest(name = "wrongStepRejectionSystemTrigger[{0}]")
    @CsvSource({
            "Ask user X, AskAPerson",
            "Show details, InformAPerson",
            "Call API, AskASystem",
            "If X then Y, MakeADecision"
    })
    void wrongStepRejectionsSystemTrigger(String userQuery, String correctStep) {

        mockPhase1Responses(userQuestionResponse(
                "SystemTrigger is for schedule / event triggers. Use " + correctStep + " for this query."));
        Map<String, Object> result = submitAndAwait(userQuery);
        ResponseValidator.assertQuestionContains(result, correctStep);
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    private Map<String, Object> runJob(String query, ScriptedUserSimulator simulator) {

        // Event-based trigger tests reference wait-for-event requests by name. Real-mode
        // production LLM only accepts wait-for-event requests that exist in the workspace.
        String options = TestDataBuilder.options()
                .withRequestNamedTyped("New Order Received", "CRM", "WAIT_FOR_EVENT")
                .withRequestNamedTyped("My Event", "TestExt", "WAIT_FOR_EVENT")
                .build();
        ExtensionResponse jobResponse = generateStepJSONJob(query,
                TestDataBuilder.conversation().build(), StepFixtures.blankStepJson(STEP_TYPE),
                STEP_TYPE, options, "");
        String jobId = ResponseValidator.extractJobId(jobResponse);
        // Dual-mode: scripted answers in mock; HaikuUserSimulator in real mode.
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

        org.junit.jupiter.api.Assumptions.assumeTrue(isMockMode(),
                "submitAndAwait callers assert scripted question text — mock-only");
        ExtensionResponse jobResponse = generateStepJSONJob(query,
                TestDataBuilder.conversation().build(), StepFixtures.blankStepJson(STEP_TYPE),
                STEP_TYPE, TestDataBuilder.options().build(), "");
        String jobId = ResponseValidator.extractJobId(jobResponse);
        Map<String, Object> result = waitForNonPending(jobId, DEFAULT_POLL_TIMEOUT_MS);
        ResponseValidator.assertStatusAwaitingInput(result);
        return result;
    }
}
