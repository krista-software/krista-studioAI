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
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Section 1.3 — Inform a Person ({@code CST_1030}).
 *
 * <p>Display-only step. Renders existing variables to active user or a named role.
 * Behaviour pinned by {@code prompts/inform_a_person.txt} and
 * {@code prompts/analysis/inform_a_person_analysis.txt}.</p>
 */
@Tag("step-generation")
class InformAPersonTest extends BaseStepGenerationTest {

    private static final String STEP_TYPE = "CST_1030";

    private static String informResponse(String message, String[] variables, String title) {

        StringBuilder vars = new StringBuilder("[");
        for (int i = 0; i < variables.length; i++) {
            if (i > 0) vars.append(",");
            vars.append(jsonString(variables[i]));
        }
        vars.append("]");
        return "{\"variables\":" + vars + ",\"message\":" + jsonString(message)
                + ",\"roles\":[],\"title\":" + jsonString(title) + "}";
    }

    private static String informResponseWithRoles(String message, String[] variables, String[] roles, String title) {

        StringBuilder vars = new StringBuilder("[");
        for (int i = 0; i < variables.length; i++) {
            if (i > 0) vars.append(",");
            vars.append(jsonString(variables[i]));
        }
        vars.append("]");
        StringBuilder rs = new StringBuilder("[");
        for (int i = 0; i < roles.length; i++) {
            if (i > 0) rs.append(",");
            rs.append(jsonString(roles[i]));
        }
        rs.append("]");
        return "{\"variables\":" + vars + ",\"message\":" + jsonString(message)
                + ",\"roles\":" + rs + ",\"title\":" + jsonString(title) + "}";
    }

    // ===================================================================================
    // Test 46 — displaySingleSimpleVariable
    // ===================================================================================
    @Tag("real-mode")
    @Test
    void displaySingleSimpleVariable() {

        mockPhase1Responses(
                summaryResponse("Show order.total to active user. Proceed?"),
                confirmedResponse("inform active user about order.total"));
        mockPhase2Responses(informResponse(
                "Your order total is <<krista variable>>order.total<</krista variable>>.",
                new String[]{},
                "Order Total"));

        Map<String, Object> result = runJob(
                "Show the user their order total",
                new ScriptedUserSimulator("yes"));
        // Mock mode: assert the specific variable path from the scripted Phase 2 stub.
        // Real mode: skip — the real LLM picks its own variable naming.
        if (isMockMode()) {
            String generated = ResponseValidator.extractGeneratedResult(result);
            assertTrue(generated.contains("order.total"),
                    "Step JSON must reference order.total either inline or in variables");
        }
    }

    // ===================================================================================
    // Test 47 — displayInlineCalculateThenShow
    // ===================================================================================
    @Test
    void displayInlineCalculateThenShow() {

        mockPhase1Responses(
                userQuestionResponse("Confirm AI_ASSIST predictionFieldList totalTax (Currency) from current.subtotal × 0.18?"),
                summaryResponse("Inline AI_ASSIST + display totalTax. Proceed?"),
                confirmedResponseWithInline(
                        "inform active user totalTax",
                        "AI_ASSIST totalTax (Currency) from current.subtotal * 0.18"));
        String mainStep = informResponse(
                "Your tax is <<krista variable>>totalTax<</krista variable>>.",
                new String[]{},
                "Total Tax");
        // Cover any inline-driven extra Phase 2 LLM calls with the same mainStep response.
        mockPhase2Responses(mainStep, mainStep, mainStep, mainStep, mainStep);

        Map<String, Object> result = runJob(
                "Calculate total tax as subtotal × 0.18 and show it to active user",
                new ScriptedUserSimulator("yes", "yes"));
        ResponseValidator.assertStatusComplete(result);
    }

    // ===================================================================================
    // Test 48 — displayMultipleVariablesInMessageNoDuplicates
    // ===================================================================================
    @Tag("real-mode")
    @Test
    void displayMultipleVariablesInMessageNoDuplicates() {

        mockPhase1Responses(
                summaryResponse("Three variables in message. Proceed?"),
                confirmedResponse("inform user with eligibility, score, explanation in message"));
        mockPhase2Responses(informResponse(
                "Eligibility: <<krista variable>>eligibility<</krista variable>>, "
                        + "Score: <<krista variable>>score<</krista variable>>, "
                        + "Note: <<krista variable>>explanation<</krista variable>>",
                new String[]{},
                "Loan Eligibility"));

        Map<String, Object> result = runJob(
                "Inform user about loan eligibility — show eligibility result, score, and explanation message in message itself",
                new ScriptedUserSimulator("yes"));
        // Mock mode: assert the specific variable names from the scripted Phase 2 stub.
        // Real mode: skip — the real LLM may use different variable naming.
        if (isMockMode()) {
            String generated = ResponseValidator.extractGeneratedResult(result);
            assertTrue(generated.contains("eligibility") && generated.contains("score") && generated.contains("explanation"),
                    "Message must reference all three variables");
        }
    }

    // ===================================================================================
    // Test 49 — displayToRoleCaseInsensitiveValidation
    // ===================================================================================
    @Tag("real-mode")
    @Test
    void displayToRoleCaseInsensitiveValidation() {

        mockPhase1Responses(
                summaryResponse("Show summary to role Manager (case-canonical). Proceed?"),
                confirmedResponse("inform Manager role of orderSummary"));
        mockPhase2Responses(informResponseWithRoles(
                "Order summary: <<krista variable>>orderSummary<</krista variable>>",
                new String[]{},
                new String[]{"Manager"},
                "Notify Manager"));

        Map<String, Object> result = runJob(
                "Show the order summary to role manager",
                new ScriptedUserSimulator("yes"));
        ResponseValidator.assertStatusComplete(result);
    }

    // ===================================================================================
    // Test 50 — displayInvalidRoleTriggersQuestion
    // ===================================================================================
    @Test
    void displayInvalidRoleTriggersQuestion() {

        mockPhase1Responses(userQuestionResponse(
                "Role 'NonExistentRole' is not configured for this conversation. Available roles: Manager, Supervisor. Pick one?"));

        Map<String, Object> result = submitAndAwait("Show the summary to role NonExistentRole");
        ResponseValidator.assertQuestionContains(result, "NonExistentRole");
    }

    // ===================================================================================
    // Test 51 — displayEmptyContextRolesWhenRoleSpecified
    // ===================================================================================
    @Test
    void displayEmptyContextRolesWhenRoleSpecified() {

        mockPhase1Responses(userQuestionResponse(
                "No roles are configured for this conversation. Add a role definition first or omit the role to inform active user instead."));

        Map<String, Object> result = submitAndAwait("Show to role Manager");
        ResponseValidator.assertQuestionContains(result, "No roles");
    }

    // ===================================================================================
    // Test 52 — displayComplexTypesGoToVariablesArrayNotMessage
    // ===================================================================================
    @Tag("real-mode")
    @Test
    void displayComplexTypesGoToVariablesArrayNotMessage() {

        mockPhase1Responses(
                summaryResponse("Address (complex) and orders (List) → variables[]. Proceed?"),
                confirmedResponse("inform active user, address & orders in variables[]"));
        mockPhase2Responses(informResponse(
                "Here are the address and order details below.",
                new String[]{"address", "orders"},
                "Order Summary"));

        Map<String, Object> result = runJob(
                "Inform user about their full address details and order list",
                new ScriptedUserSimulator("yes"));
        ResponseValidator.assertStatusComplete(result);
    }

    // ===================================================================================
    // Test 53 — displayWithSubfieldDotNotationInMessage
    // ===================================================================================
    @Tag("real-mode")
    @Test
    void displayWithSubfieldDotNotationInMessage() {

        mockPhase1Responses(
                summaryResponse("Show customer.name and order.total. Proceed?"),
                confirmedResponse("inform active user with customer.name and order.total"));
        mockPhase2Responses(informResponse(
                "Hello <<krista variable>>customer.name<</krista variable>>, your total is <<krista variable>>order.total<</krista variable>>.",
                new String[]{},
                "Order Update"));

        Map<String, Object> result = runJob(
                "Inform user about their order — show customer name and order total",
                new ScriptedUserSimulator("yes"));
        // Mock mode: assert the exact dotted path from the scripted Phase 2 stub.
        // Real mode: skip — the real LLM may use any variable reference form.
        if (isMockMode()) {
            String generated = ResponseValidator.extractGeneratedResult(result);
            assertTrue(generated.contains("customer.name"),
                    "Subfield reference must use full dot-path (customer.name) form");
        }
    }

    // ===================================================================================
    // Test 54 — displayInlineCreateThenShowFieldContext
    // ===================================================================================
    @Test
    void displayInlineCreateThenShowFieldContext() {

        mockPhase1Responses(
                userQuestionResponse("Confirm confirmationToken (Text) created from current.userId + timestamp?"),
                summaryResponse("Inline CREATE confirmationToken + display. Proceed?"),
                confirmedResponseWithInline(
                        "inform active user with confirmationToken",
                        "FIELD_CONTEXT confirmationToken (Text) from current.userId + timestamp"));
        String mainStep = informResponse(
                "Your token: <<krista variable>>confirmationToken<</krista variable>>",
                new String[]{},
                "Token Issued");
        mockPhase2Responses(mainStep, mainStep, mainStep, mainStep, mainStep);

        Map<String, Object> result = runJob(
                "Create a confirmation token from current.userId and timestamp, then show the token to active user",
                new ScriptedUserSimulator("yes", "yes"));
        ResponseValidator.assertStatusComplete(result);
    }

    // ===================================================================================
    // Test 55 — displayRejectionWhenOnlyDataNoDisplay
    // ===================================================================================
    @Test
    void displayRejectionWhenOnlyDataNoDisplay() {

        mockPhase1Responses(userQuestionResponse(
                "This query is a calculation with no display intent — use the ManageInformation step type instead."));

        Map<String, Object> result = submitAndAwait("Calculate the total tax");
        ResponseValidator.assertQuestionContains(result, "ManageInformation");
    }

    // ===================================================================================
    // Test 56 — displayRejectionForCollectInputAndCallApi (3 sub-cases)
    // ===================================================================================
    @ParameterizedTest(name = "displayRejection[{0}]")
    @CsvSource({
            "Ask user for name, AskAPerson",
            "Call API, AskASystem",
            "If status is approved go to next, MakeADecision"
    })
    void displayRejectionForCollectInputAndCallApi(String userQuery, String correctStep) {

        mockPhase1Responses(userQuestionResponse(
                "Inform a Person is for displaying existing data only. Use " + correctStep + " for this query."));

        Map<String, Object> result = submitAndAwait(userQuery);
        ResponseValidator.assertQuestionContains(result, correctStep);
    }

    // ===================================================================================
    // Test 57 — displayActiveUserDefaultAndConversationTitle
    // ===================================================================================
    @Tag("real-mode")
    @Test
    void displayActiveUserDefaultAndConversationTitle() {

        mockPhase1Responses(
                summaryResponse("Welcome message including conversation title. Proceed?"),
                confirmedResponse("inform active user with welcome message including conversation title"));
        mockPhase2Responses(informResponse(
                "Welcome to <<krista variable>>conversation title<</krista variable>>!",
                new String[]{},
                "Welcome"));

        Map<String, Object> result = runJob(
                "Display 'Welcome to {{conversation title}}!'",
                new ScriptedUserSimulator("yes"));
        // Mock mode: assert the env variable reference from the scripted Phase 2 stub.
        // Real mode: skip — the real LLM may phrase the reference differently.
        if (isMockMode()) {
            String generated = ResponseValidator.extractGeneratedResult(result);
            assertTrue(generated.contains("conversation title"),
                    "Message must reference the conversation title env variable");
        }
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    private Map<String, Object> runJob(String query, ScriptedUserSimulator simulator) {

        ExtensionResponse jobResponse = generateStepJSONJob(query,
                TestDataBuilder.conversation().build(), StepFixtures.blankStepJson(STEP_TYPE),
                STEP_TYPE, TestDataBuilder.options().build(), "");
        String jobId = ResponseValidator.extractJobId(jobResponse);
        // Dual-mode: scripted answers in mock; HaikuUserSimulator in real mode.
        app.krista.extensions.ai.studio_ai.stepGeneration.suite.simulator.UserSimulator chosen
                = isMockMode() ? simulator
                : new app.krista.extensions.ai.studio_ai.stepGeneration.suite.simulator
                        .HaikuUserSimulator(query);
        Map<String, Object> result = drainJob(jobId, chosen);
        ResponseValidator.assertStatusComplete(result);
        // Quick structural check: parsed step JSON has the expected type.
        JsonObject root = StepJsonAssertions.on(ResponseValidator.extractGeneratedResult(result))
                .hasType(STEP_TYPE).raw();
        assertNotNull(root.getAsJsonObject("attributes"), "Step JSON missing attributes");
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
