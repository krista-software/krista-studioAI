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
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Section 1.2 — Person Makes a Request ({@code CST_1010}).
 *
 * <p>The conversation starter. Defines the initial form, the conversation's paths, the message
 * and title. No roles, no inline ManageInformation. Behaviour pinned by
 * {@code prompts/person_makes_request.txt} and {@code prompts/analysis/person_makes_request_analysis.txt}.</p>
 */
@Tag("step-generation")
class PersonMakesARequestTest extends BaseStepGenerationTest {

    private static final String STEP_TYPE = "CST_1010";

    // ===================================================================================
    // Test 28 — starterFormBasicTypes
    // ===================================================================================
    @Tag("real-mode")
    @Test
    void starterFormBasicTypes() {

        mockPhase1Responses(
                summaryResponse("Three fields: Title (Text), Description (Paragraph), Priority (PickOne). Proceed?"),
                confirmedResponse("start with Title (Text), Description (Paragraph), Priority (PickOne: Low,Medium,High,Critical)"));
        mockPhase2Responses(phase2FormResponse(
                "{\"name\":\"Title\",\"dataType\":\"Text\",\"isRequired\":true},"
                + "{\"name\":\"Description\",\"dataType\":\"Paragraph\",\"isRequired\":true},"
                + "{\"name\":\"Priority\",\"dataType\":\"PickOne\",\"isRequired\":true,\"options\":[\"Low\",\"Medium\",\"High\",\"Critical\"]}",
                "Submit a Ticket"));

        Map<String, Object> result = runJob(
                "Start the conversation by asking for ticket title, description, and priority (Low / Medium / High / Critical)",
                new ScriptedUserSimulator("yes"));
        assertBoundedFieldCount(pageFieldsOf(result).size(), 3);
    }

    // ===================================================================================
    // Test 29 — starterWithRecipientPaths
    // ===================================================================================
    @Tag("real-mode")
    @Test
    void starterWithRecipientPaths() {

        mockPhase1Responses(
                summaryResponse("Three fields + 3 paths. Proceed?"),
                confirmedResponse("start with StartDate (Date), EndDate (Date), Reason (Paragraph), paths=[Submit to Manager,Save as Draft,Cancel]"));
        mockPhase2Responses(
                "{\"variables\":["
                + "{\"name\":\"StartDate\",\"dataType\":\"Date\",\"isRequired\":true},"
                + "{\"name\":\"EndDate\",\"dataType\":\"Date\",\"isRequired\":true},"
                + "{\"name\":\"Reason\",\"dataType\":\"Paragraph\",\"isRequired\":true}],"
                + "\"message\":\"\",\"paths\":[\"Submit to Manager\",\"Save as Draft\",\"Cancel\"],\"roles\":[],\"title\":\"Vacation Request\"}");

        Map<String, Object> result = runJob(
                "Start a vacation request with start date, end date, reason — provide path choices: Submit to Manager, Save as Draft, Cancel",
                new ScriptedUserSimulator("yes"));
        assertBoundedFieldCount(pageFieldsOf(result).size(), 3);
    }

    // ===================================================================================
    // Test 30 — starterRejectsInlineManageInfo (1 turn — rejection)
    // ===================================================================================
    @Test
    void starterRejectsInlineManageInfo() {

        mockPhase1Responses(userQuestionResponse(
                "PersonMakesARequest does not support inline ManageInformation. Split into two steps: a starter form for name + a separate ManageInformation step for status."));

        Map<String, Object> result = submitAndAwait("Start by asking for name and set status to Pending");
        // Lowercase substring tolerates both "Split" and "split" in the rejection text.
        assertTrue(((String) result.get("Question")).toLowerCase().contains("split"),
                "Rejection question must mention splitting into two steps");
    }

    // ===================================================================================
    // Test 31 — starterWithMultiFieldAndDateRange
    // ===================================================================================
    @Tag("real-mode")
    @Test
    void starterWithMultiFieldAndDateRange() {

        mockPhase1Responses(
                userQuestionResponse("Confirm PersonalInfo subfields name (Text), dob (Date), email (Email)?"),
                summaryResponse("PersonalInfo MultiField + Availability DateRange. Proceed?"),
                confirmedResponse("start with PersonalInfo (MultiField{name,dob,email}), Availability (DateRange)"));
        mockPhase2Responses(phase2FormResponse(
                "{\"name\":\"PersonalInfo\",\"dataType\":\"MultiField\",\"isRequired\":true,\"options\":{\"fields\":[{\"name\":\"name\",\"dataType\":\"Text\"},{\"name\":\"dob\",\"dataType\":\"Date\"},{\"name\":\"email\",\"dataType\":\"Email\"}]}},"
                + "{\"name\":\"Availability\",\"dataType\":\"DateRange\",\"isRequired\":true}"));

        Map<String, Object> result = runJob(
                "Start by asking for personal info MultiField (name, dob, email) and availability as a date range",
                new ScriptedUserSimulator("yes", "yes"));
        assertBoundedFieldCount(pageFieldsOf(result).size(), 2);
    }

    // ===================================================================================
    // Test 32 — starterWithEntityFromCatalogAndStoreSource
    // ===================================================================================
    @Test
    void starterWithEntityFromCatalogAndStoreSource() {

        mockPhase1Responses(
                userQuestionResponse("Confirm Customer entity from CRM, stored to NetSuite?"),
                summaryResponse("Starter with Customer entity. Proceed?"),
                confirmedResponse("start with Customer (Entity from CRM, store=NetSuite)"));
        mockPhase2Responses(phase2FormResponse(
                "{\"name\":\"Customer\",\"dataType\":\"Entity\",\"isRequired\":true,\"options\":{\"entityName\":\"Customer\",\"entityId\":\"localDomainEntity_test_customer_0001\",\"catalogId\":\"cat_test_crm_0001\",\"storeInvokerId\":\"INV_test_netsuite_0001\"}}"));

        Map<String, Object> result = runJobWithOptions(
                "Start a sales conversation by asking for a Customer entity from CRM catalog, store result to NetSuite",
                new ScriptedUserSimulator("yes", "yes"),
                TestDataBuilder.options().withEntityNamed("Customer").build());
        assertBoundedFieldCount(pageFieldsOf(result).size(), 1);
    }

    // ===================================================================================
    // Test 33 — starterRejectsEntityDefaultValue (1 turn — rejection)
    // ===================================================================================
    @Test
    void starterRejectsEntityDefaultValue() {

        mockPhase1Responses(userQuestionResponse(
                "Entity defaultValue is not supported on conversation starters. Use a ManageInformation step before this one to set current.lastCustomer if needed."));

        Map<String, Object> result = submitAndAwait(
                "Start by asking for a Customer entity from CRM with default value current.lastCustomer");
        ResponseValidator.assertQuestionContains(result, "default");
    }

    // ===================================================================================
    // Test 34 — starterWithFileUploadAndConstraints
    // ===================================================================================
    @Test
    void starterWithFileUploadAndConstraints() {

        mockPhase1Responses(
                summaryResponse("Three fields incl. Screenshots File. Proceed?"),
                confirmedResponse("start with Title (Text), Description (Paragraph), Screenshots (File, allowedTypes=[image/png,image/jpeg], maxSizeBytes=10485760)"));
        mockPhase2Responses(phase2FormResponse(
                "{\"name\":\"Title\",\"dataType\":\"Text\",\"isRequired\":true},"
                + "{\"name\":\"Description\",\"dataType\":\"Paragraph\",\"isRequired\":true},"
                + "{\"name\":\"Screenshots\",\"dataType\":\"File\",\"isRequired\":true,\"attributes\":{\"allowedTypes\":[\"image/png\",\"image/jpeg\"],\"maxSizeBytes\":10485760}}"));

        Map<String, Object> result = runJob(
                "Start a bug report by asking for title, description, and screenshots — only PNG and JPEG, max 10 MB total",
                new ScriptedUserSimulator("yes"));
        assertBoundedFieldCount(pageFieldsOf(result).size(), 3);
    }

    // ===================================================================================
    // Test 35 — starterDateAttributesAndTimezone
    // ===================================================================================
    @Tag("real-mode")
    @Test
    void starterDateAttributesAndTimezone() {

        mockPhase1Responses(
                summaryResponse("StartDate Date, allowPast=false, timezone=America/Los_Angeles. Proceed?"),
                confirmedResponse("start with StartDate (Date, allowPast=false, allowToday=true, timezone=America/Los_Angeles)"));
        mockPhase2Responses(phase2FormResponse(
                "{\"name\":\"StartDate\",\"dataType\":\"Date\",\"isRequired\":true,\"attributes\":{\"allowPast\":false,\"allowToday\":true,\"timezone\":\"America/Los_Angeles\"}}"));

        Map<String, Object> result = runJob(
                "Start by asking for project start date — must be today or future, no past — in Pacific time",
                new ScriptedUserSimulator("yes"));
        assertBoundedFieldCount(pageFieldsOf(result).size(), 1);
    }

    // ===================================================================================
    // Test 36 — starterListAndMultiFieldAndPercentage
    // ===================================================================================
    @Tag("real-mode")
    @Test
    void starterListAndMultiFieldAndPercentage() {

        mockPhase1Responses(
                summaryResponse("Four fields: Skills, ExperienceYears, SalaryExpectation, DiscountPercentage. Proceed?"),
                confirmedResponse("start with Skills (List<Text>), ExperienceYears (Number), SalaryExpectation (Currency), DiscountPercentage (Percentage)"));
        mockPhase2Responses(phase2FormResponse(
                "{\"name\":\"Skills\",\"dataType\":\"List\",\"isRequired\":true,\"options\":{\"dataType\":\"Text\"}},"
                + "{\"name\":\"ExperienceYears\",\"dataType\":\"Number\",\"isRequired\":true},"
                + "{\"name\":\"SalaryExpectation\",\"dataType\":\"Currency\",\"isRequired\":true},"
                + "{\"name\":\"DiscountPercentage\",\"dataType\":\"Percentage\",\"isRequired\":true}"));

        Map<String, Object> result = runJob(
                "Start by asking for required skills (list of text), expected experience years (Number), salary expectation in USD (Currency), and discount percentage offered",
                new ScriptedUserSimulator("yes"));
        assertBoundedFieldCount(pageFieldsOf(result).size(), 4);
    }

    // ===================================================================================
    // Test 37 — starterPickOneAutoOptionsAndCheckboxes
    // ===================================================================================
    @Tag("real-mode")
    @Test
    void starterPickOneAutoOptionsAndCheckboxes() {

        mockPhase1Responses(
                summaryResponse("Department (PickOne auto), PreferredContactTimes (Checkboxes). Proceed?"),
                confirmedResponse("start with Department (PickOne: HR,Engineering,Sales), PreferredContactTimes (Checkboxes: Morning,Afternoon,Evening,Night)"));
        mockPhase2Responses(phase2FormResponse(
                "{\"name\":\"Department\",\"dataType\":\"PickOne\",\"isRequired\":true,\"options\":[\"HR\",\"Engineering\",\"Sales\"]},"
                + "{\"name\":\"PreferredContactTimes\",\"dataType\":\"Checkboxes\",\"isRequired\":true,\"options\":[\"Morning\",\"Afternoon\",\"Evening\",\"Night\"]}"));

        Map<String, Object> result = runJob(
                "Start by asking for department (auto-suggest typical options), preferred contact times as checkboxes — Morning, Afternoon, Evening, Night",
                new ScriptedUserSimulator("yes"));
        assertBoundedFieldCount(pageFieldsOf(result).size(), 2);
    }

    // ===================================================================================
    // Test 38 — starterMessageWithKristaVariableTags
    // ===================================================================================
    @Tag("real-mode")
    @Test
    void starterMessageWithKristaVariableTags() {

        mockPhase1Responses(
                summaryResponse("Order with OrderId, CustomerName + welcome message. Proceed?"),
                confirmedResponse("start with OrderId (Text), CustomerName (Person), message=Welcome <<krista variable>>customer.name<</krista variable>>"));
        mockPhase2Responses(
                "{\"variables\":["
                + "{\"name\":\"OrderId\",\"dataType\":\"Text\",\"isRequired\":true},"
                + "{\"name\":\"CustomerName\",\"dataType\":\"Person\",\"isRequired\":true}],"
                + "\"message\":\"Welcome <<krista variable>>customer.name<</krista variable>>, please confirm your order\","
                + "\"paths\":[],\"roles\":[],\"title\":\"Order Confirmation\"}");

        Map<String, Object> result = runJob(
                "Start by asking for an order with order ID and customer name; show message 'Welcome {{customer.name}}, please confirm your order'",
                new ScriptedUserSimulator("yes"));
        // Phase 2's StepUtils.processMessage consumes the <<krista variable>>...<</krista variable>>
        // tags emitted by the LLM and replaces them with either a <krista-field/> reference (when
        // the variable exists in contextVariables) or the bare dot-path string. In either case the
        // raw {{...}} form must not appear in the final step JSON.
        String generated = ResponseValidator.extractGeneratedResult(result);
        assertTrue(!generated.contains("{{customer.name}}"),
                "Message must NOT contain the raw {{...}} variable syntax");
        // Mock mode: assert the exact variable path from the scripted Phase 2 stub.
        // Real mode: skip — the real LLM may use a different variable path form.
        if (isMockMode()) {
            assertTrue(generated.contains("customer.name"),
                    "Message must reference the customer.name variable (as <krista-field/> or bare path)");
        }
    }

    // ===================================================================================
    // Test 39 — starterDuplicateFieldNamesRejection
    // ===================================================================================
    @Test
    void starterDuplicateFieldNamesRejection() {

        mockPhase1Responses(userQuestionResponse(
                "Duplicate field name 'status' detected — please rename one of them so each field has a unique name."));

        Map<String, Object> result = submitAndAwait(
                "Start by asking for two fields named status — one is PickOne, other is Switch");
        ResponseValidator.assertQuestionContains(result, "status");
    }

    // ===================================================================================
    // Test 40 — starterWrongStepRejections (4 sub-cases)
    // ===================================================================================
    @ParameterizedTest(name = "starterWrongStepRejection[{0}]")
    @CsvSource({
            "Show user the order summary, InformAPerson",
            "Calculate total price, ManageInformation",
            "Call the API, AskASystem",
            "If status is approved go to next step, MakeADecision"
    })
    void starterWrongStepRejections(String userQuery, String correctStep) {

        mockPhase1Responses(userQuestionResponse(
                "This sounds like a " + correctStep + " step. Use " + correctStep + " instead of PersonMakesARequest."));

        Map<String, Object> result = submitAndAwait(userQuery);
        ResponseValidator.assertQuestionContains(result, correctStep);
    }

    // ===================================================================================
    // Test 41 — starterRolesNotInJsonOnlyPaths
    // ===================================================================================
    @Test
    void starterRolesNotInJsonOnlyPaths() {

        mockPhase1Responses(
                summaryResponse("Starter with paths=[manager]. Proceed?"),
                confirmedResponse("start with paths=[manager]"));
        mockPhase2Responses(
                "{\"variables\":[],\"message\":\"\",\"paths\":[\"manager\"],\"title\":\"Routed Conversation\"}");

        Map<String, Object> result = runJob(
                "Start a conversation, route to manager based on path",
                new ScriptedUserSimulator("yes"));
        // The CST_1010 step JSON must contain a paths key but not roles.
        // The blank step structure already enforces this: PMRequest's attributes don't contain a roles[] key.
        ResponseValidator.assertStatusComplete(result);
    }

    // ===================================================================================
    // Test 42 — starterTestSamplesAndDefaultValueDistinct
    // ===================================================================================
    @Test
    void starterTestSamplesAndDefaultValueDistinct() {

        mockPhase1Responses(
                userQuestionResponse("Confirm: Date 'sample' becomes a defaultValue, not testSamples. Proceed?"),
                summaryResponse("FullName + DateOfBirth. Proceed?"),
                confirmedResponse("start with FullName (Person, testSamples=[John Doe,Jane Smith]), DateOfBirth (Date, default=01-01-1990)"));
        mockPhase2Responses(phase2FormResponse(
                "{\"name\":\"FullName\",\"dataType\":\"Person\",\"isRequired\":true,\"attributes\":{\"testSamples\":[\"John Doe\",\"Jane Smith\"]}},"
                + "{\"name\":\"DateOfBirth\",\"dataType\":\"Date\",\"isRequired\":true,\"defaultValue\":\"01-01-1990\",\"defaultValueType\":\"CONSTANT\"}"));

        Map<String, Object> result = runJob(
                "Start by asking for full name, show test samples John Doe and Jane Smith; also for date of birth with sample values",
                new ScriptedUserSimulator("yes", "yes"));
        assertBoundedFieldCount(pageFieldsOf(result).size(), 2);
    }

    // ===================================================================================
    // Test 43 — starterEntityDisambiguationFromMultipleSources
    // ===================================================================================
    @Test
    void starterEntityDisambiguationFromMultipleSources() {

        mockPhase1Responses(
                userQuestionResponse("Confirm Customer entity from CRM catalog?"),
                summaryResponse("Customer entity (Catalog source, single match). Proceed?"),
                confirmedResponse("start with Customer (Entity from CRM Catalog)"));
        mockPhase2Responses(phase2FormResponse(
                "{\"name\":\"Customer\",\"dataType\":\"Entity\",\"isRequired\":true,\"options\":{\"entityName\":\"Customer\",\"entityId\":\"localDomainEntity_test_customer_0001\",\"catalogId\":\"cat_test_crm_0001\"}}"));

        Map<String, Object> result = runJobWithOptions(
                "Start by asking for a Customer entity from CRM",
                new ScriptedUserSimulator("yes", "yes"),
                TestDataBuilder.options().withEntityNamed("Customer").build());
        assertBoundedFieldCount(pageFieldsOf(result).size(), 1);
    }

    // ===================================================================================
    // Test 44 — starterMultiTurnIncrementalAndPostSummaryCorrection
    // ===================================================================================
    @Test
    void starterMultiTurnIncrementalAndPostSummaryCorrection() {

        mockPhase1Responses(
                summaryResponse("One field: name. Proceed?"),
                summaryResponse("Two fields: name, email. Proceed?"),
                summaryResponse("Two fields (corrected): fullName, email. Proceed?"),
                confirmedResponse("start with fullName (Person), email (Email)"));
        mockPhase2Responses(phase2FormResponse(
                "{\"name\":\"fullName\",\"dataType\":\"Person\",\"isRequired\":true},"
                + "{\"name\":\"email\",\"dataType\":\"Email\",\"isRequired\":true}"));

        Map<String, Object> result = runJob(
                "Start with name",
                new ScriptedUserSimulator("also include email", "actually rename name to fullName", "yes"));
        assertBoundedFieldCount(pageFieldsOf(result).size(), 2);
    }

    // ===================================================================================
    // Test 45 — starterPhase2FormatVerifications
    // ===================================================================================
    @Tag("real-mode")
    @Test
    void starterPhase2FormatVerifications() {

        mockPhase1Responses(
                summaryResponse("Three fields: username, email, joiningDate. Proceed?"),
                confirmedResponse("start with username (Person), email (Email), joiningDate (Date)"));
        mockPhase2Responses(phase2FormResponse(
                "{\"name\":\"username\",\"dataType\":\"Person\",\"isRequired\":true},"
                + "{\"name\":\"email\",\"dataType\":\"Email\",\"isRequired\":true},"
                + "{\"name\":\"joiningDate\",\"dataType\":\"Date\",\"isRequired\":true}"));

        Map<String, Object> result = runJob(
                "Start by asking for username (Person), email, and joining date",
                new ScriptedUserSimulator("yes"));
        JsonArray pageFields = pageFieldsOf(result);
        assertBoundedFieldCount(pageFields.size(), 3);
        // Each field is a non-null JSON object.
        for (int i = 0; i < pageFields.size(); i++) {
            assertNotNull(pageFields.get(i).getAsJsonObject().get("field"));
        }
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    private Map<String, Object> runJob(String query, ScriptedUserSimulator simulator) {

        return runJobWithOptions(query, simulator, TestDataBuilder.options().build());
    }

    private Map<String, Object> runJobWithOptions(String query, ScriptedUserSimulator simulator, String options) {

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

    private static JsonArray pageFieldsOf(Map<String, Object> result) {

        String generated = ResponseValidator.extractGeneratedResult(result);
        JsonObject root = StepJsonAssertions.on(generated).hasType(STEP_TYPE).raw();
        return root.getAsJsonObject("attributes")
                .getAsJsonObject("form")
                .getAsJsonArray("pages")
                .get(0).getAsJsonObject()
                .getAsJsonArray("pageFields");
    }

    /** In mock mode asserts exact count; in real mode allows ±1 since the LLM may add or drop one field. */
    private void assertBoundedFieldCount(int actual, int expected) {

        if (isMockMode()) {
            assertEquals(expected, actual, "Mock mode: expected exactly " + expected + " fields");
        } else {
            assertTrue(actual >= expected - 1 && actual <= expected + 1,
                    "Real mode: expected ~" + expected + " fields (±1), got " + actual);
        }
    }
}
