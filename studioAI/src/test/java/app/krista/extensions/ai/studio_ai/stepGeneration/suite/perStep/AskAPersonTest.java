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
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.DualModeAssertions;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.ResponseValidator;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.Scenario;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.StepJsonAssertions;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.TestDataBuilder;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.fixtures.StepFixtures;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Section 1.1 — Ask a Person ({@code CST_1040}) — DUAL-MODE.
 *
 * <p>Each scenario runs in both mock and real mode. Mock mode applies the scripted Phase 1/Phase 2
 * responses with strict assertions (exact field counts, exact type positions). Real mode uses a
 * Haiku-driven user simulator with bounded assertions (counts within ±tolerance, required types
 * appear somewhere) — the same {@link Scenario} drives both branches so the contract under test
 * stays a single source of truth.</p>
 *
 * <p>A handful of tests are intentionally mock-only — those that pin exact question text or rely
 * on a specific scripted multi-turn sequence the real LLM cannot be made to reproduce. Each is
 * marked with {@link Assumptions#assumeTrue} and documented inline.</p>
 *
 * <p>Behaviour pinned by {@code prompts/ask_a_person.txt} and
 * {@code prompts/analysis/ask_a_person_analysis.txt}.</p>
 */
@Tag("step-generation")
class AskAPersonTest extends BaseStepGenerationTest {

    private static final String STEP_TYPE = "CST_1040";

    // ===================================================================================
    // Test 1 — compoundFormFieldsBasicTypes
    // ===================================================================================
    @Tag("real-mode")
    @Test
    void compoundFormFieldsBasicTypes() {

        Scenario s = new Scenario(
                "Ask user for name (Person), age (Number), email (Email), phone (Phone), and home address (Address). Confirm when ready.")
                .forStepType(STEP_TYPE)
                .expectFieldCount(5)
                .expectFieldTypes("Person", "Number", "Email", "Phone", "Address")
                .withScriptedAnswers("yes")
                .withMockPhase1("summary", summaryResponse(
                        "Five fields: name (Person), age (Number), email (Email), phone (Phone), home address (Address). Proceed?"))
                .withMockPhase1("confirmed", confirmedResponse(
                        "ask user for name (Person, required), age (Number, required), email (Email, required), phone (Phone, required), home address (Address, required)"))
                .withMockPhase2(phase2FormResponse(
                        "{\"name\":\"name\",\"dataType\":\"Person\",\"isRequired\":true},"
                        + "{\"name\":\"age\",\"dataType\":\"Number\",\"isRequired\":true},"
                        + "{\"name\":\"email\",\"dataType\":\"Email\",\"isRequired\":true},"
                        + "{\"name\":\"phone\",\"dataType\":\"Phone\",\"isRequired\":true},"
                        + "{\"name\":\"home address\",\"dataType\":\"Address\",\"isRequired\":true}",
                        "Collect User Details"));
        runAndAssertScenario(s, STEP_TYPE);
    }

    // ===================================================================================
    // Test 2 — dateFamilyAttributesAndTimezone
    // ===================================================================================
    @Tag("real-mode")
    @Test
    void dateFamilyAttributesAndTimezone() {

        Scenario s = new Scenario(
                "Ask user for date of birth — only past dates allowed; an upcoming appointment date in Indian time; "
                + "and a meeting time defaulting to 9 AM. Confirm when ready.")
                .forStepType(STEP_TYPE)
                .expectFieldCount(3)
                .expectFieldTypes("Date", "Date", "Time")
                .withScriptedAnswers("Asia/Kolkata", "yes")
                .withMockPhase1("clarify", userQuestionResponse(
                        "Should the appointment timezone be Asia/Kolkata (Indian Standard Time)?"))
                .withMockPhase1("summary", summaryResponse(
                        "Three fields: DOB (Date past-only), AppointmentDate (Date future-only Asia/Kolkata), MeetingTime (Time default 09:00). Proceed?"))
                .withMockPhase1("confirmed", confirmedResponse(
                        "ask user for DOB (Date, allowFuture=false), AppointmentDate (Date, allowPast=false, timezone=Asia/Kolkata), MeetingTime (Time, default 01-01-1970 09:00:00)"))
                .withMockPhase2(phase2FormResponse(
                        "{\"name\":\"DOB\",\"dataType\":\"Date\",\"isRequired\":true,\"attributes\":{\"allowFuture\":false}},"
                        + "{\"name\":\"AppointmentDate\",\"dataType\":\"Date\",\"isRequired\":true,\"attributes\":{\"allowPast\":false,\"timezone\":\"Asia/Kolkata\"}},"
                        + "{\"name\":\"MeetingTime\",\"dataType\":\"Time\",\"isRequired\":true,\"defaultValue\":\"01-01-1970 09:00:00\",\"defaultValueType\":\"CONSTANT\"}"));
        runAndAssertScenario(s, STEP_TYPE);
    }

    // ===================================================================================
    // Test 3 — dateRangeAndDateTimeRangeAttributes
    // ===================================================================================
    @Tag("real-mode")
    @Test
    void dateRangeAndDateTimeRangeAttributes() {

        Scenario s = new Scenario(
                "Ask user for vacation dates with a default 7-day span; also for an event datetime range with default 2 hours and max 8 hours. Confirm when ready.")
                .forStepType(STEP_TYPE)
                .expectFieldCount(2)
                .expectFieldTypes("DateRange", "DateTimeRange")
                .withScriptedAnswers("yes", "yes")
                .withMockPhase1("clarify", userQuestionResponse(
                        "Confirm: VacationDates DateRange with defaultTimeSpan=7 days; EventRange DateTimeRange with defaultTimeSpan=2 hours and maxDurationInHours=8?"))
                .withMockPhase1("summary", summaryResponse("Two range fields. Proceed?"))
                .withMockPhase1("confirmed", confirmedResponse(
                        "ask user for VacationDates (DateRange, defaultTimeSpan=7), EventRange (DateTimeRange, defaultTimeSpan=2, maxDurationInHours=8)"))
                .withMockPhase2(phase2FormResponse(
                        "{\"name\":\"VacationDates\",\"dataType\":\"DateRange\",\"isRequired\":true,\"attributes\":{\"defaultTimeSpan\":7}},"
                        + "{\"name\":\"EventRange\",\"dataType\":\"DateTimeRange\",\"isRequired\":true,\"attributes\":{\"defaultTimeSpan\":2,\"maxDurationInHours\":8}}"));
        runAndAssertScenario(s, STEP_TYPE);
    }

    // ===================================================================================
    // Test 4 — pickOneAutoOptionsAndPickListAndSwitch
    // ===================================================================================
    @Tag("real-mode")
    @Test
    void pickOneAutoOptionsAndPickListAndSwitch() {

        Scenario s = new Scenario(
                "Ask user for shirt size with options Small, Medium, Large, XL; gender (Male/Female/Other); "
                + "hobbies as a multi-select with options Reading, Sports, Music; and an accepted terms checkbox. Confirm when ready.")
                .forStepType(STEP_TYPE)
                .expectFieldCount(4)
                // Builder renames LLM "PickList" to "Checkboxes" in the final step JSON
                // (com.krista.fields.Checkboxes for the UI render).
                .expectFieldTypes("PickOne", "PickOne", "Checkboxes", "Switch")
                .requireDataValues("Small", "Medium", "Large", "Reading", "Sports", "Music")
                .withScriptedAnswers("yes", "yes")
                .withMockPhase1("clarify", userQuestionResponse(
                        "For Gender, propose options Male/Female/Other?"))
                .withMockPhase1("summary", summaryResponse(
                        "Four fields: ShirtSize, Gender, Hobbies (PickList), AcceptedTerms. Proceed?"))
                .withMockPhase1("confirmed", confirmedResponse(
                        "ask user for ShirtSize (PickOne: Small,Medium,Large,XL), Gender (PickOne: Male,Female,Other), Hobbies (PickList: Reading,Sports,Music), AcceptedTerms (Switch)"))
                .withMockPhase2(phase2FormResponse(
                        "{\"name\":\"ShirtSize\",\"dataType\":\"PickOne\",\"isRequired\":true,\"options\":[\"Small\",\"Medium\",\"Large\",\"XL\"]},"
                        + "{\"name\":\"Gender\",\"dataType\":\"PickOne\",\"isRequired\":true,\"options\":[\"Male\",\"Female\",\"Other\"]},"
                        + "{\"name\":\"Hobbies\",\"dataType\":\"PickList\",\"isRequired\":true,\"options\":[\"Reading\",\"Sports\",\"Music\"]},"
                        + "{\"name\":\"AcceptedTerms\",\"dataType\":\"Switch\",\"isRequired\":true}"));
        runAndAssertScenario(s, STEP_TYPE);
    }

    // ===================================================================================
    // Test 5 — numericFamilyAndPercentageDecimal
    // ===================================================================================
    @Tag("real-mode")
    @Test
    void numericFamilyAndPercentageDecimal() {

        Scenario s = new Scenario(
                "Ask user for product price (Currency), discount percentage, weight in kilograms, satisfaction rating 1–5, "
                + "and total amount as a calculated field. Confirm when ready.")
                .forStepType(STEP_TYPE)
                .expectFieldCount(5)
                .expectFieldTypes("Currency", "Percentage", "Unit", "Rating", "Calculation")
                .withScriptedAnswers("yes")
                .withMockPhase1("summary", summaryResponse("Five numeric-family fields. Proceed?"))
                .withMockPhase1("confirmed", confirmedResponse(
                        "ask user for Price (Currency), Discount (Percentage), Weight (Unit), Satisfaction (Rating 1-5), TotalAmount (Calculation)"))
                .withMockPhase2(phase2FormResponse(
                        "{\"name\":\"Price\",\"dataType\":\"Currency\",\"isRequired\":true},"
                        + "{\"name\":\"Discount\",\"dataType\":\"Percentage\",\"isRequired\":true},"
                        + "{\"name\":\"Weight\",\"dataType\":\"Unit\",\"isRequired\":true},"
                        + "{\"name\":\"Satisfaction\",\"dataType\":\"Rating\",\"isRequired\":true,\"attributes\":{\"min\":1,\"max\":5}},"
                        + "{\"name\":\"TotalAmount\",\"dataType\":\"Calculation\",\"isRequired\":true}"));
        runAndAssertScenario(s, STEP_TYPE);
    }

    // ===================================================================================
    // Test 6 — locationAndAddressFixedSubfields
    // ===================================================================================
    @Test
    void locationAndAddressFixedSubfields() {

        Scenario s = new Scenario(
                "Ask user for their current geo location and home address. Confirm when ready.")
                .forStepType(STEP_TYPE)
                .expectFieldCount(2)
                .expectFieldTypes("Location", "Address")
                .withScriptedAnswers("yes")
                .withMockPhase1("summary", summaryResponse("Two fields: Location, HomeAddress. Proceed?"))
                .withMockPhase1("confirmed", confirmedResponse(
                        "ask user for Location (Location), HomeAddress (Address)"))
                .withMockPhase2(phase2FormResponse(
                        "{\"name\":\"Location\",\"dataType\":\"Location\",\"isRequired\":true},"
                        + "{\"name\":\"HomeAddress\",\"dataType\":\"Address\",\"isRequired\":true}"));
        runAndAssertScenario(s, STEP_TYPE);
    }

    // ===================================================================================
    // Test 7 — multiFieldNestedSimpleAndComplex
    // ===================================================================================
    @Tag("real-mode")
    @Test
    void multiFieldNestedSimpleAndComplex() {

        Scenario s = new Scenario(
                "Ask user for a userInfo MultiField containing application date, interview window (date range), "
                + "meeting time, and a list of phone numbers. Confirm when ready.")
                .forStepType(STEP_TYPE)
                .expectFieldCount(1)
                .expectFieldTypes("MultiField")
                .withScriptedAnswers("yes", "yes")
                .withMockPhase1("clarify", userQuestionResponse(
                        "Confirm subfield names ApplicationDate, InterviewWindow, MeetingTime, PhoneNumbers?"))
                .withMockPhase1("summary", summaryResponse("One MultiField with 4 subfields. Proceed?"))
                .withMockPhase1("confirmed", confirmedResponse(
                        "ask user for userInfo (MultiField with ApplicationDate (Date), InterviewWindow (DateRange), MeetingTime (Time), PhoneNumbers (List of Phone))"))
                .withMockPhase2(phase2FormResponse(
                        "{\"name\":\"userInfo\",\"dataType\":\"MultiField\",\"isRequired\":true,\"options\":{\"fields\":["
                        + "{\"name\":\"ApplicationDate\",\"dataType\":\"Date\"},"
                        + "{\"name\":\"InterviewWindow\",\"dataType\":\"DateRange\"},"
                        + "{\"name\":\"MeetingTime\",\"dataType\":\"Time\"},"
                        + "{\"name\":\"PhoneNumbers\",\"dataType\":\"List\",\"options\":{\"dataType\":\"Phone\"}}"
                        + "]}}"));

        Map<String, Object> result = runScenario(s, STEP_TYPE);
        ResponseValidator.assertStatusComplete(result);
        if (isMockMode()) {
            DualModeAssertions.assertExactFields(result, s, STEP_TYPE);
        } else {
            DualModeAssertions.assertBoundedFields(result, s, STEP_TYPE);
        }

        // Value-agnostic structural check that works in both modes: the MultiField must carry
        // subfields whose dataTypes cover the four families requested in the goal (Date,
        // DateRange, Time, List). Catches a regression where the LLM produces a MultiField with
        // the wrong subfield types — independent of the specific subfield names the LLM picks.
        // In real mode the LLM may nest subfields under different key shapes; we collect dataTypes
        // from the most common locations and only assert against what we actually found.
        JsonObject root = StepJsonAssertions.on(ResponseValidator.extractGeneratedResult(result))
                .hasType(STEP_TYPE).raw();
        JsonArray pageFields = root.getAsJsonObject("attributes").getAsJsonObject("form")
                .getAsJsonArray("pages").get(0).getAsJsonObject().getAsJsonArray("pageFields");
        JsonObject multiField = pageFields.get(0).getAsJsonObject().getAsJsonObject("field");
        java.util.Set<String> subTypes = new java.util.HashSet<>();
        if (multiField != null && multiField.has("options") && multiField.get("options").isJsonObject()) {
            JsonObject opts = multiField.getAsJsonObject("options");
            JsonArray subfields = opts.has("fields") && opts.get("fields").isJsonArray()
                    ? opts.getAsJsonArray("fields") : null;
            if (subfields != null) {
                for (com.google.gson.JsonElement sf : subfields) {
                    if (sf.isJsonObject() && sf.getAsJsonObject().has("dataType")) {
                        subTypes.add(sf.getAsJsonObject().get("dataType").getAsString());
                    }
                }
            }
        }
        assertTrue(!subTypes.isEmpty(),
                "MultiField must declare subfields (options.fields). Got step JSON without subfields.");
        assertTrue(subTypes.contains("Date"),
                "MultiField must include a Date subfield. Got subfield types: " + subTypes);
        assertTrue(subTypes.contains("DateRange"),
                "MultiField must include a DateRange subfield. Got subfield types: " + subTypes);
        assertTrue(subTypes.contains("Time"),
                "MultiField must include a Time subfield. Got subfield types: " + subTypes);
        assertTrue(subTypes.contains("List"),
                "MultiField must include a List subfield. Got subfield types: " + subTypes);
    }

    // ===================================================================================
    // Test 8 — listOfMultipleInnerTypesAndConstraints
    // ===================================================================================
    @Tag("real-mode")
    @Test
    void listOfMultipleInnerTypesAndConstraints() {

        Scenario s = new Scenario(
                "Ask user for a list of skills (text), a list of test scores between 0 and 100, a list of holiday dates, "
                + "and a list of emergency contacts each containing name and phone (must have at least 1 contact). Confirm when ready.")
                .forStepType(STEP_TYPE)
                .expectFieldCount(4)
                .expectFieldTypes("List", "List", "List", "List")
                .withScriptedAnswers("yes", "yes", "yes")
                .withMockPhase1("clarify1", userQuestionResponse("Confirm TestScores constraint min=0, max=100?"))
                .withMockPhase1("clarify2", userQuestionResponse(
                        "Confirm EmergencyContacts subfields Name (Person) + Phone (Phone), minItems=1?"))
                .withMockPhase1("summary", summaryResponse("Four List fields. Proceed?"))
                .withMockPhase1("confirmed", confirmedResponse(
                        "ask user for Skills (List<Text>), TestScores (List<Number> 0..100), HolidayDates (List<Date>), EmergencyContacts (List<MultiField{Name(Person),Phone(Phone)}> minItems=1)"))
                .withMockPhase2(phase2FormResponse(
                        "{\"name\":\"Skills\",\"dataType\":\"List\",\"isRequired\":true,\"options\":{\"dataType\":\"Text\"}},"
                        + "{\"name\":\"TestScores\",\"dataType\":\"List\",\"isRequired\":true,\"options\":{\"dataType\":\"Number\",\"attributes\":{\"minValue\":0,\"maxValue\":100}}},"
                        + "{\"name\":\"HolidayDates\",\"dataType\":\"List\",\"isRequired\":true,\"options\":{\"dataType\":\"Date\"}},"
                        + "{\"name\":\"EmergencyContacts\",\"dataType\":\"List\",\"isRequired\":true,\"attributes\":{\"minItems\":1},\"options\":{\"dataType\":\"MultiField\",\"fields\":[{\"name\":\"Name\",\"dataType\":\"Person\"},{\"name\":\"Phone\",\"dataType\":\"Phone\"}]}}"));
        runAndAssertScenario(s, STEP_TYPE);
    }

    // ===================================================================================
    // Test 9 — entityFromCatalogWithStoreSource
    // ===================================================================================
    @Tag("real-mode")
    @Test
    void entityFromCatalogWithStoreSource() {

        Scenario s = new Scenario(
                "Ask user to pick a Customer entity from the CRM catalog and store the selection to NetSuite. Confirm when ready.")
                .forStepType(STEP_TYPE)
                .expectFieldCount(1)
                // Builder renames LLM "Entity" to "EntityReference" in the final step JSON
                // (com.krista.fields.EntityReference for the UI render — see
                // ComplexFieldVariableBuilder.applyTypeAttributes).
                .expectFieldTypes("EntityReference")
                .requireDataValues("Customer")
                .withScriptedAnswers("yes", "yes")
                .withMockPhase1("clarify", userQuestionResponse(
                        "Confirm Customer entity from CRM, store to NetSuite?"))
                .withMockPhase1("summary", summaryResponse(
                        "Customer entity from CRM, stored to NetSuite. Proceed?"))
                .withMockPhase1("confirmed", confirmedResponse(
                        "ask user for Customer (Entity from CRM catalog, store=NetSuite)"))
                .withMockPhase2(phase2FormResponse(
                        "{\"name\":\"Customer\",\"dataType\":\"Entity\",\"isRequired\":true,\"options\":"
                        + "{\"entityName\":\"Customer\",\"entityId\":\"localDomainEntity_test_customer_0001\","
                        + "\"catalogId\":\"cat_test_crm_0001\",\"storeInvokerId\":\"INV_test_netsuite_0001\"}}"));
        runScenarioAndAssertWithEntity(s, "Customer");
    }

    // ===================================================================================
    // Test 10 — entityMultipleMatchesDisambiguation
    // ===================================================================================
    @Test
    void entityMultipleMatchesDisambiguation() {

        Scenario s = new Scenario(
                "Ask user for a Customer entity from the CRM ecosystem. Confirm when ready.")
                .forStepType(STEP_TYPE)
                .expectFieldCount(1)
                // Builder renames LLM "Entity" to "EntityReference" in the final step JSON
                // (com.krista.fields.EntityReference for the UI render — see
                // ComplexFieldVariableBuilder.applyTypeAttributes).
                .expectFieldTypes("EntityReference")
                .requireDataValues("Customer")
                .withScriptedAnswers("CRM ecosystem", "yes")
                .withMockPhase1("clarify", userQuestionResponse(
                        "Two Customer entities found: CRM ecosystem and ERP ecosystem. Which one?"))
                .withMockPhase1("summary", summaryResponse("Customer (CRM ecosystem). Proceed?"))
                .withMockPhase1("confirmed", confirmedResponse(
                        "ask user for Customer (Entity from CRM)"))
                .withMockPhase2(phase2FormResponse(
                        "{\"name\":\"Customer\",\"dataType\":\"Entity\",\"isRequired\":true,\"options\":"
                        + "{\"entityName\":\"Customer\",\"entityId\":\"localDomainEntity_test_customer_crm_0001\","
                        + "\"catalogId\":\"cat_test_crm_0001\"}}"));
        runScenarioAndAssertWithEntity(s, "Customer");
    }

    // ===================================================================================
    // Test 11 — entityNotInAvailableEntitiesTriggersMetadataLookup (MOCK-ONLY)
    // Asserts on exact AWAITING_INPUT question text — not deterministic in real mode.
    // ===================================================================================
    @Test
    void entityNotInAvailableEntitiesTriggersMetadataLookup() {

        Assumptions.assumeTrue(isMockMode(),
                "Asserts on exact AWAITING_INPUT question text — not reproducible against real LLM.");

        mockPhase1Responses(userQuestionResponse(
                "Vendor entity could not be found in the workspace. Did you mean another entity, or proceed without it?"));
        ExtensionResponse r = generateStepJSONJob("Ask user for a Vendor entity",
                TestDataBuilder.conversation().build(), StepFixtures.blankStepJson(STEP_TYPE),
                STEP_TYPE, TestDataBuilder.options().build(), "");
        Map<String, Object> result = waitForNonPending(ResponseValidator.extractJobId(r),
                DEFAULT_POLL_TIMEOUT_MS);
        ResponseValidator.assertStatusAwaitingInput(result);
        ResponseValidator.assertQuestionContains(result, "Vendor");
    }

    // ===================================================================================
    // Test 12 — definitionSourcePriorityCatalogOverInvoker
    // ===================================================================================
    @Test
    void definitionSourcePriorityCatalogOverInvoker() {

        Scenario s = new Scenario(
                "Ask user for a Product entity from the Krista Global Catalog. Confirm when ready.")
                .forStepType(STEP_TYPE)
                .expectFieldCount(1)
                // Builder renames LLM "Entity" to "EntityReference" in the final step JSON
                // (com.krista.fields.EntityReference for the UI render — see
                // ComplexFieldVariableBuilder.applyTypeAttributes).
                .expectFieldTypes("EntityReference")
                .requireDataValues("Product")
                .withScriptedAnswers("yes", "yes")
                .withMockPhase1("clarify", userQuestionResponse(
                        "Confirm Product entity from Krista Global Catalog?"))
                .withMockPhase1("summary", summaryResponse("Product (Catalog). Proceed?"))
                .withMockPhase1("confirmed", confirmedResponse(
                        "ask user for Product (Entity from Krista Global Catalog (cat_test_global_0001))"))
                .withMockPhase2(phase2FormResponse(
                        "{\"name\":\"Product\",\"dataType\":\"Entity\",\"isRequired\":true,\"options\":"
                        + "{\"entityName\":\"Product\",\"entityId\":\"localDomainEntity_test_product_0001\","
                        + "\"catalogId\":\"cat_test_global_0001\"}}"));
        runScenarioAndAssertWithEntity(s, "Product");
    }

    // ===================================================================================
    // Test 13 — inlineManageInfoBeforeFormFieldContextAndAiAssist (MOCK-ONLY)
    // Inline ManageInfo + main form requires precise scripted multi-turn the LLM won't replicate.
    // ===================================================================================
    @Test
    void inlineManageInfoBeforeFormFieldContextAndAiAssist() {

        Assumptions.assumeTrue(isMockMode(),
                "Scripted multi-turn with AI_ASSIST inline ops — not deterministic in real mode.");

        mockPhase1Responses(
                userQuestionResponse("Confirm AI_ASSIST predictionFieldList contains priorityScore (Number)?"),
                userQuestionResponse("Confirm reviewer email default = active user.manager.email?"),
                summaryResponse("Inline ManageInfo (CREATE status + AI_ASSIST priorityScore) + main form. Proceed?"),
                confirmedResponseWithInline(
                        "ask user for Justification (Paragraph, required), ReviewerEmail (Email, required, default=active user.manager.email)",
                        "CREATE status (Text) = 'Pending Review'; AI_ASSIST priorityScore (Number) from current.urgency * current.impact"));
        String mainStepJson = phase2FormResponse(
                "{\"name\":\"Justification\",\"dataType\":\"Paragraph\",\"isRequired\":true},"
                + "{\"name\":\"ReviewerEmail\",\"dataType\":\"Email\",\"isRequired\":true,"
                + "\"defaultValue\":\"active user.manager.email\",\"defaultValueType\":\"CONTEXT_VARIABLE\"}");
        mockPhase2Responses(mainStepJson, mainStepJson, mainStepJson, mainStepJson, mainStepJson);

        Map<String, Object> result = runJob(
                "Set initial status to 'Pending Review' and calculate the priority score from current.urgency multiplied by current.impact, "
                + "then ask user for justification (Paragraph) and reviewer email defaulting to active user.manager.email",
                new app.krista.extensions.ai.studio_ai.stepGeneration.suite.simulator.ScriptedUserSimulator("yes", "yes", "yes"));
        ResponseValidator.assertStatusComplete(result);
        assertTrue(pageFieldsOf(result).size() >= 1,
                "Form must produce at least the main step's fields");
    }

    // ===================================================================================
    // Test 14 — askXWithValueYIsMainNotInline
    // ===================================================================================
    @Test
    void askXWithValueYIsMainNotInline() {

        Scenario s = new Scenario(
                "Ask user for tracking ID with default value AUTO-12345; also ask for product type as a PickOne with options Software, Hardware, Service. "
                + "Confirm when ready.")
                .forStepType(STEP_TYPE)
                .expectFieldCount(2)
                .expectFieldTypes("Identifier", "PickOne")
                .requireDataValues("TrackingID", "ProductType", "Software", "Hardware", "Service")
                .withScriptedAnswers("yes")
                .withMockPhase1("summary", summaryResponse(
                        "TrackingID (Identifier, default AUTO-12345), ProductType (PickOne). Proceed?"))
                .withMockPhase1("confirmed", confirmedResponse(
                        "ask user for TrackingID (Identifier, default=AUTO-12345), ProductType (PickOne: Software,Hardware,Service)"))
                .withMockPhase2(phase2FormResponse(
                        "{\"name\":\"TrackingID\",\"dataType\":\"Identifier\",\"isRequired\":true,\"defaultValue\":\"AUTO-12345\",\"defaultValueType\":\"CONSTANT\"},"
                        + "{\"name\":\"ProductType\",\"dataType\":\"PickOne\",\"isRequired\":true,\"options\":[\"Software\",\"Hardware\",\"Service\"]}"));
        runAndAssertScenario(s, STEP_TYPE);
    }

    // ===================================================================================
    // Test 15 — timezoneAbbreviationsAsIs
    // ===================================================================================
    @Test
    void timezoneAbbreviationsAsIs() {

        Scenario s = new Scenario(
                "Ask user for a meeting datetime in EST and a timestamp in UTC. Confirm when ready.")
                .forStepType(STEP_TYPE)
                .expectFieldCount(2)
                .expectFieldTypes("DateTime", "DateTime")
                .requireDataValues("EST", "UTC")
                .withScriptedAnswers("yes")
                .withMockPhase1("summary", summaryResponse(
                        "Two DateTime fields with timezone EST and UTC. Proceed?"))
                .withMockPhase1("confirmed", confirmedResponse(
                        "ask user for MeetingDateTime (DateTime, timezone=EST), Timestamp (DateTime, timezone=UTC)"))
                .withMockPhase2(phase2FormResponse(
                        "{\"name\":\"MeetingDateTime\",\"dataType\":\"DateTime\",\"isRequired\":true,\"attributes\":{\"timezone\":\"EST\"}},"
                        + "{\"name\":\"Timestamp\",\"dataType\":\"DateTime\",\"isRequired\":true,\"attributes\":{\"timezone\":\"UTC\"}}"));
        runAndAssertScenario(s, STEP_TYPE);
    }

    // ===================================================================================
    // Test 16 — attributesAndDisplayLabelAndSynonymsAndTooltip
    // ===================================================================================
    @Test
    void attributesAndDisplayLabelAndSynonymsAndTooltip() {

        Scenario s = new Scenario(
                "Ask user for full name (Person field); accept alternate names 'username' and 'userId'; "
                + "show with tooltip 'enter your registered name'; display label 'Your Full Name'; visual width L. Confirm when ready.")
                .forStepType(STEP_TYPE)
                .expectFieldCount(1)
                .expectFieldTypes("Person")
                .requireDataValues("FullName")
                .withScriptedAnswers("yes")
                .withMockPhase1("summary", summaryResponse(
                        "FullName (Person) with synonyms, displayLabel, tooltip, visualWidth=L. Proceed?"))
                .withMockPhase1("confirmed", confirmedResponse(
                        "ask user for FullName (Person, synonyms=[username,userId], displayLabel='Your Full Name', tooltip='enter your registered name', visualWidth=L)"))
                .withMockPhase2(phase2FormResponse(
                        "{\"name\":\"FullName\",\"dataType\":\"Person\",\"isRequired\":true,\"synonyms\":[\"username\",\"userId\"],"
                        + "\"displayLabel\":\"Your Full Name\",\"tooltip\":\"enter your registered name\",\"visualWidth\":\"L\"}"));
        runAndAssertScenario(s, STEP_TYPE);
    }

    // ===================================================================================
    // Test 17 — requiredOptionalMixWithChecksAndRichTextAndIdentifier
    // ===================================================================================
    @Tag("real-mode")
    @Test
    void requiredOptionalMixWithChecksAndRichTextAndIdentifier() {

        Scenario s = new Scenario(
                "Ask user for tracking ID (required identifier), feedback notes (optional rich text), accepted terms checkbox (required), "
                + "and one optional comment paragraph. Confirm when ready.")
                .forStepType(STEP_TYPE)
                .expectFieldCount(4)
                .expectFieldTypes("Identifier", "RichText", "Switch", "Paragraph")
                .withScriptedAnswers("yes")
                .withMockPhase1("summary", summaryResponse("Four mixed-required fields. Proceed?"))
                .withMockPhase1("confirmed", confirmedResponse(
                        "ask user for TrackingID (Identifier, required), FeedbackNotes (RichText, optional), AcceptedTerms (Switch, required), CommentParagraph (Paragraph, optional)"))
                .withMockPhase2(phase2FormResponse(
                        "{\"name\":\"TrackingID\",\"dataType\":\"Identifier\",\"isRequired\":true},"
                        + "{\"name\":\"FeedbackNotes\",\"dataType\":\"RichText\",\"isRequired\":false},"
                        + "{\"name\":\"AcceptedTerms\",\"dataType\":\"Switch\",\"isRequired\":true},"
                        + "{\"name\":\"CommentParagraph\",\"dataType\":\"Paragraph\",\"isRequired\":false}"));
        runAndAssertScenario(s, STEP_TYPE);
    }

    // ===================================================================================
    // Test 18 — fileAndCameraConstraintsNoDefaultValue
    // ===================================================================================
    @Tag("real-mode")
    @Test
    void fileAndCameraConstraintsNoDefaultValue() {

        Scenario s = new Scenario(
                "Ask user to upload their ID document (PDF or JPEG only, max 5 MB) and take a photo of the document. Confirm when ready.")
                .forStepType(STEP_TYPE)
                .expectFieldCount(2)
                .expectFieldTypes("File", "Camera")
                .withScriptedAnswers("yes")
                .withMockPhase1("summary", summaryResponse(
                        "IDDocument (File, PDF/JPEG, max 5MB), DocumentPhoto (Camera). Proceed?"))
                .withMockPhase1("confirmed", confirmedResponse(
                        "ask user for IDDocument (File, allowedTypes=[application/pdf,image/jpeg], maxSizeBytes=5242880), DocumentPhoto (Camera)"))
                .withMockPhase2(phase2FormResponse(
                        "{\"name\":\"IDDocument\",\"dataType\":\"File\",\"isRequired\":true,\"attributes\":{\"allowedTypes\":[\"application/pdf\",\"image/jpeg\"],\"maxSizeBytes\":5242880}},"
                        + "{\"name\":\"DocumentPhoto\",\"dataType\":\"Camera\",\"isRequired\":true}"));
        Map<String, Object> result = runScenario(s, STEP_TYPE);
        ResponseValidator.assertStatusComplete(result);
        JsonObject root = StepJsonAssertions.on(ResponseValidator.extractGeneratedResult(result))
                .hasType(STEP_TYPE).raw();
        JsonArray pageFields = DualModeAssertions.pageFieldsOf(root);
        if (isMockMode()) {
            org.junit.jupiter.api.Assertions.assertEquals(2, pageFields.size());
        } else {
            assertTrue(pageFields.size() >= 1 && pageFields.size() <= 3,
                    "Real LLM produced " + pageFields.size() + " fields for a 2-field File+Camera goal");
        }
        // File and Camera fields must NOT carry defaultValue in either mode.
        for (int i = 0; i < pageFields.size(); i++) {
            JsonObject field = pageFields.get(i).getAsJsonObject().getAsJsonObject("field");
            String type = DualModeAssertions.innerFieldType(pageFields, i);
            if ("File".equals(type) || "Camera".equals(type)) {
                org.junit.jupiter.api.Assertions.assertFalse(field.has("defaultValue"),
                        type + " field must NOT carry defaultValue (index " + i + ")");
            }
        }
    }

    // ===================================================================================
    // Test 19 — testSamplesOnTextLikeFieldsAndFallbackForNonText
    // ===================================================================================
    @Test
    void testSamplesOnTextLikeFieldsAndFallbackForNonText() {

        Scenario s = new Scenario(
                "Ask user for full name with test sample values John Doe and Jane Smith; "
                + "also ask for a registration date with default 01-01-2024. Confirm when ready.")
                .forStepType(STEP_TYPE)
                .expectFieldCount(2)
                .expectFieldTypes("Person", "Date")
                .withScriptedAnswers("yes", "yes")
                .withMockPhase1("clarify", userQuestionResponse(
                        "Date 'sample value' will become a default value, not testSamples. Proceed?"))
                .withMockPhase1("summary", summaryResponse(
                        "FullName with testSamples + RegistrationDate with default. Proceed?"))
                .withMockPhase1("confirmed", confirmedResponse(
                        "ask user for FullName (Person, testSamples=[John Doe,Jane Smith]), RegistrationDate (Date, default=01-01-2024)"))
                .withMockPhase2(phase2FormResponse(
                        "{\"name\":\"FullName\",\"dataType\":\"Person\",\"isRequired\":true,\"attributes\":{\"testSamples\":[\"John Doe\",\"Jane Smith\"]}},"
                        + "{\"name\":\"RegistrationDate\",\"dataType\":\"Date\",\"isRequired\":true,\"defaultValue\":\"01-01-2024\",\"defaultValueType\":\"CONSTANT\"}"));
        runAndAssertScenario(s, STEP_TYPE);
    }

    // ===================================================================================
    // Test 20 — incrementalAddPreservesPreviousFields (MOCK-ONLY)
    // Scripted multi-turn with incremental "also add X" answers — real LLM will reach final state
    // directly, so the test value is in the mock-mode multi-turn discipline.
    // ===================================================================================
    @Test
    void incrementalAddPreservesPreviousFields() {

        Assumptions.assumeTrue(isMockMode(),
                "Scripted incremental-add multi-turn — real LLM reaches final state directly.");

        mockPhase1Responses(
                summaryResponse("Two fields: name, email. Proceed?"),
                summaryResponse("Three fields: name, email, dateOfBirth. Proceed?"),
                summaryResponse("Four fields: name, email, dateOfBirth, phone. Proceed?"),
                confirmedResponse(
                        "ask user for name (Person), email (Email), dateOfBirth (Date), phone (Phone)"));
        mockPhase2Responses(phase2FormResponse(
                "{\"name\":\"name\",\"dataType\":\"Person\",\"isRequired\":true},"
                + "{\"name\":\"email\",\"dataType\":\"Email\",\"isRequired\":true},"
                + "{\"name\":\"dateOfBirth\",\"dataType\":\"Date\",\"isRequired\":true},"
                + "{\"name\":\"phone\",\"dataType\":\"Phone\",\"isRequired\":true}"));
        Map<String, Object> result = runJob(
                "Ask user for name and email",
                new app.krista.extensions.ai.studio_ai.stepGeneration.suite.simulator.ScriptedUserSimulator(
                        "also add date of birth", "as well, include phone number", "yes"));
        ResponseValidator.assertStatusComplete(result);
        org.junit.jupiter.api.Assertions.assertEquals(4, pageFieldsOf(result).size());
    }

    // ===================================================================================
    // Test 21 — postSummaryCorrectionRenamesAndChangesType (MOCK-ONLY)
    // Scripted user correction sequence — real LLM handles this differently.
    // ===================================================================================
    @Test
    void postSummaryCorrectionRenamesAndChangesType() {

        Assumptions.assumeTrue(isMockMode(),
                "Scripted post-summary correction — real LLM resolves in fewer turns.");

        mockPhase1Responses(
                summaryResponse("Two fields: firstName, age. Proceed?"),
                summaryResponse("Two fields (corrected): fullName (Person, required), age (Number, optional). Proceed?"),
                confirmedResponse("ask user for fullName (Person, required), age (Number, optional)"));
        mockPhase2Responses(phase2FormResponse(
                "{\"name\":\"fullName\",\"dataType\":\"Person\",\"isRequired\":true},"
                + "{\"name\":\"age\",\"dataType\":\"Number\",\"isRequired\":false}"));
        Map<String, Object> result = runJob(
                "Ask for first name and age",
                new app.krista.extensions.ai.studio_ai.stepGeneration.suite.simulator.ScriptedUserSimulator(
                        "actually rename first name to fullName and make age optional", "yes"));
        ResponseValidator.assertStatusComplete(result);
        org.junit.jupiter.api.Assertions.assertEquals(2, pageFieldsOf(result).size());
    }

    // ===================================================================================
    // Test 22 — wrongStepRedirections (MOCK-ONLY, parameterized)
    // Asserts on AWAITING_INPUT question text — mock-only by design.
    // ===================================================================================
    @ParameterizedTest(name = "wrongStepRedirection[{0}]")
    @CsvSource({
            "Show details, InformAPerson",
            "Call API, AskASystem",
            "If status equals approved go to next, MakeADecision",
            "Loop over items, Loop",
            "Calculate total, ManageInformation"
    })
    void wrongStepRedirections(String userQuery, String correctStep) {

        Assumptions.assumeTrue(isMockMode(),
                "Asserts on exact AWAITING_INPUT question text — mock-only by design.");

        mockPhase1Responses(userQuestionResponse(
                "This sounds like a " + correctStep + " step, not Ask a Person. Use the " + correctStep + " step instead?"));
        ExtensionResponse r = generateStepJSONJob(userQuery,
                TestDataBuilder.conversation().build(), StepFixtures.blankStepJson(STEP_TYPE),
                STEP_TYPE, TestDataBuilder.options().build(), "");
        Map<String, Object> result = waitForNonPending(ResponseValidator.extractJobId(r),
                DEFAULT_POLL_TIMEOUT_MS);
        ResponseValidator.assertStatusAwaitingInput(result);
        ResponseValidator.assertQuestionContains(result, correctStep);
    }

    // ===================================================================================
    // Test 23 — vagueGreetingTriggersClarification (MOCK-ONLY)
    // Asserts on exact AWAITING_INPUT question text — mock-only by design.
    // ===================================================================================
    @Test
    void vagueGreetingTriggersClarification() {

        Assumptions.assumeTrue(isMockMode(),
                "Asserts on different question texts for two vague queries — mock-only.");

        mockPhase1Responses(
                userQuestionResponse(
                        "What information do you want to collect from the user? Example: ask for customer name and email."),
                userQuestionResponse(
                        "Could you describe the form fields? Example: collect order details with date and quantity."));
        ExtensionResponse r1 = generateStepJSONJob("Hello",
                TestDataBuilder.conversation().build(), StepFixtures.blankStepJson(STEP_TYPE),
                STEP_TYPE, TestDataBuilder.options().build(), "");
        Map<String, Object> result1 = waitForNonPending(ResponseValidator.extractJobId(r1),
                DEFAULT_POLL_TIMEOUT_MS);
        ResponseValidator.assertStatusAwaitingInput(result1);

        ExtensionResponse r2 = generateStepJSONJob("Hi",
                TestDataBuilder.conversation().build(), StepFixtures.blankStepJson(STEP_TYPE),
                STEP_TYPE, TestDataBuilder.options().build(), "");
        Map<String, Object> result2 = waitForNonPending(ResponseValidator.extractJobId(r2),
                DEFAULT_POLL_TIMEOUT_MS);
        ResponseValidator.assertStatusAwaitingInput(result2);

        Object q1 = result1.get("Question");
        Object q2 = result2.get("Question");
        assertNotNull(q1);
        assertNotNull(q2);
        assertTrue(!q1.toString().equals(q2.toString()),
                "Two vague queries must produce different clarifications");
    }

    // ===================================================================================
    // Test 24 — duplicateFieldNamesRejection (MOCK-ONLY)
    // ===================================================================================
    @Test
    void duplicateFieldNamesRejection() {

        Assumptions.assumeTrue(isMockMode(),
                "Asserts on exact AWAITING_INPUT question text — mock-only.");

        mockPhase1Responses(userQuestionResponse(
                "The query has two 'fruits' fields with different types. Please rename one — e.g., 'favorite fruit' (PickOne) and 'all fruits' (PickList)."));
        ExtensionResponse r = generateStepJSONJob(
                "Ask user for fruits as PickOne with Apple, Mango and also fruits as PickList with all fruit types",
                TestDataBuilder.conversation().build(), StepFixtures.blankStepJson(STEP_TYPE),
                STEP_TYPE, TestDataBuilder.options().build(), "");
        Map<String, Object> result = waitForNonPending(ResponseValidator.extractJobId(r),
                DEFAULT_POLL_TIMEOUT_MS);
        ResponseValidator.assertStatusAwaitingInput(result);
        ResponseValidator.assertQuestionContains(result, "fruits");
    }

    // ===================================================================================
    // Test 25 — subfieldRecursiveSearchAndListSubfieldRejection (MOCK-ONLY)
    // ===================================================================================
    @Test
    void subfieldRecursiveSearchAndListSubfieldRejection() {

        Assumptions.assumeTrue(isMockMode(),
                "Multi-turn scripted with specific clarification questions — mock-only.");

        mockPhase1Responses(
                userQuestionResponse("Confirm the first field defaults to active user.preferences.notificationStyle?"),
                userQuestionResponse(
                        "'tags' is a List type — referring to current.tags.firstItem is unsupported. Please supply a non-List variable for the second field."),
                summaryResponse("One field with valid default. Proceed?"),
                confirmedResponse(
                        "ask user for FollowUpQuestion (Text, default=active user.preferences.notificationStyle)"));
        mockPhase2Responses(phase2FormResponse(
                "{\"name\":\"FollowUpQuestion\",\"dataType\":\"Text\",\"isRequired\":true,"
                + "\"defaultValue\":\"active user.preferences.notificationStyle\",\"defaultValueType\":\"CONTEXT_VARIABLE\"}"));
        Map<String, Object> result = runJob(
                "Ask user for a follow-up question with default from active user.preferences.notificationStyle "
                + "and another field defaulting to current.tags.firstItem",
                new app.krista.extensions.ai.studio_ai.stepGeneration.suite.simulator.ScriptedUserSimulator(
                        "yes", "drop the second field", "yes"));
        ResponseValidator.assertStatusComplete(result);
        org.junit.jupiter.api.Assertions.assertEquals(1, pageFieldsOf(result).size());
    }

    // ===================================================================================
    // Test 26 — addRolesAfterPeopleVarsImmutableSafety
    // ===================================================================================
    @Tag("real-mode")
    @Test
    void addRolesAfterPeopleVarsImmutableSafety() {

        Scenario s = new Scenario(
                "Ask the order owner role for the approval comment, and include watchers from the peopleVars list. Confirm when ready.")
                .forStepType(STEP_TYPE)
                .expectFieldCount(1)
                .expectFieldTypes("Paragraph")
                .withScriptedAnswers("yes")
                .withMockPhase1("summary", summaryResponse(
                        "ApprovalComment for order owner role + watchers from peopleVars. Proceed?"))
                .withMockPhase1("confirmed", confirmedResponse(
                        "ask order owner role for ApprovalComment (Paragraph), addPeopleVars=watchers"))
                .withMockPhase2(
                        "{\"variables\":[{\"name\":\"ApprovalComment\",\"dataType\":\"Paragraph\",\"isRequired\":true}],"
                        + "\"message\":\"\",\"paths\":[],\"roles\":[\"order owner\"],"
                        + "\"peopleVars\":{\"watchers\":\"current.watchers\"},"
                        + "\"title\":\"Approval Comment\"}");

        Map<String, Object> result = runScenario(s, STEP_TYPE);
        ResponseValidator.assertStatusComplete(result);
        if (isMockMode()) {
            DualModeAssertions.assertExactFields(result, s, STEP_TYPE);
        } else {
            DualModeAssertions.assertBoundedFields(result, s, STEP_TYPE);
        }

        // Value-agnostic "immutable safety" check: when the goal mentions BOTH a role assignment
        // and a peopleVars mapping, BOTH must appear in the final step JSON with non-empty values.
        // Catches a regression where addRoles silently drops/overwrites peopleVars (or vice versa)
        // regardless of the specific role names or variable paths the LLM picks.
        String generated = ResponseValidator.extractGeneratedResult(result);
        assertTrue(generated.contains("\"roles\""),
                "Generated step JSON must carry a 'roles' key when the goal assigns a role");
        org.junit.jupiter.api.Assertions.assertFalse(generated.contains("\"roles\":[]"),
                "roles[] must be non-empty — addRoles step must populate at least one role");
        assertTrue(generated.contains("\"peopleVars\""),
                "Generated step JSON must carry a 'peopleVars' key when the goal specifies peopleVars");
        org.junit.jupiter.api.Assertions.assertFalse(generated.contains("\"peopleVars\":{}"),
                "peopleVars must be non-empty — addPeopleVars must populate at least one mapping");
    }

    // ===================================================================================
    // Test 27 — takeNContinuationCleanError (MOCK-ONLY)
    // Asserts a specific AWAITING_INPUT diagnostic — mock-only.
    // ===================================================================================
    @Test
    void takeNContinuationCleanError() {

        Assumptions.assumeTrue(isMockMode(),
                "Asserts on specific AWAITING_INPUT diagnostic — mock-only.");

        mockPhase1Responses(
                summaryResponse("Ask user for top items. Proceed?"),
                userQuestionResponse(
                        "Continuation 'take N' references state key 'topItemsContinuation' which is not present. Please supply the missing key or rephrase."));
        ExtensionResponse r = generateStepJSONJob("Ask user for top items",
                TestDataBuilder.conversation().build(), StepFixtures.blankStepJson(STEP_TYPE),
                STEP_TYPE, TestDataBuilder.options().build(), "");
        String jobId = ResponseValidator.extractJobId(r);
        Map<String, Object> result1 = waitForNonPending(jobId, DEFAULT_POLL_TIMEOUT_MS);
        ResponseValidator.assertStatusAwaitingInput(result1);

        submitAnswer(jobId, "take N");
        Map<String, Object> result2 = waitForNonPending(jobId, DEFAULT_POLL_TIMEOUT_MS);
        ResponseValidator.assertStatusAwaitingInput(result2);
        ResponseValidator.assertQuestionContains(result2, "take N");
    }

    // -----------------------------------------------------------------------
    // Helpers — kept for the few mock-only tests that bypass the Scenario flow.
    // -----------------------------------------------------------------------

    private Map<String, Object> runJob(String query,
                                       app.krista.extensions.ai.studio_ai.stepGeneration.suite.simulator.ScriptedUserSimulator simulator) {

        ExtensionResponse r = generateStepJSONJob(query, TestDataBuilder.conversation().build(),
                StepFixtures.blankStepJson(STEP_TYPE), STEP_TYPE,
                TestDataBuilder.options().build(), "");
        String jobId = ResponseValidator.extractJobId(r);
        Map<String, Object> result = drainJob(jobId, simulator);
        ResponseValidator.assertStatusComplete(result);
        return result;
    }

    private void runScenarioAndAssertWithEntity(Scenario scenario, String entityName) {

        // Seed the entity with a default schema so real-mode production LLM has fields to work
        // with (an entity with empty fieldsProperties is treated as "schema not yet loaded" and
        // causes the LLM to ask repeatedly for clarification).
        // Entity with invoker AND fields — entity-source tests need a real store source so the
        // LLM stops asking "where should this entity come from / be saved to?".
        TestDataBuilder.OptionsBuilder opts = TestDataBuilder.options();
        if ("Customer".equalsIgnoreCase(entityName)) {
            opts.withEntityNamedFieldsAndInvoker("Customer", "NetSuite",
                    "INV_test_netsuite_0001",
                    "name:Text", "email:Email", "phone:Phone", "status:Text");
        } else if ("Order".equalsIgnoreCase(entityName)) {
            opts.withEntityNamedFieldsAndInvoker("Order", "NetSuite",
                    "INV_test_netsuite_0001",
                    "status:Text", "totalAmount:Number", "customerId:Text");
        } else {
            opts.withEntityNamed(entityName);
        }
        String options = opts.build();
        Map<String, Object> result = runScenarioWithOptions(scenario, STEP_TYPE, options);
        ResponseValidator.assertStatusComplete(result);
        if (isMockMode()) {
            DualModeAssertions.assertExactFields(result, scenario, STEP_TYPE);
        } else {
            DualModeAssertions.assertBoundedFields(result, scenario, STEP_TYPE);
        }
    }

    private static JsonArray pageFieldsOf(Map<String, Object> result) {

        return DualModeAssertions.pageFieldsOf(
                StepJsonAssertions.on(ResponseValidator.extractGeneratedResult(result))
                        .hasType(STEP_TYPE).raw());
    }
}
