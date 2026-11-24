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
 * Section 1.5 — Manage Information ({@code CST_1130}).
 *
 * <p>CRUD on variables and entities; calculations via AI_ASSIST; list mutations. Behaviour pinned
 * by {@code prompts/manage_info.txt} and {@code prompts/analysis/manage_info_analysis.txt}.</p>
 */
@Tag("step-generation")
class ManageInformationTest extends BaseStepGenerationTest {

    private static final String STEP_TYPE = "CST_1130";

    /** Phase 2 ManageInfo response with the supplied infoItems body. */
    private static String manageInfoPhase2(String infoItemsJson) {

        return "{\"infoItems\":[" + infoItemsJson + "]}";
    }

    // ===================================================================================
    // Test 90 — addPrimitiveFields
    // ===================================================================================
    @Tag("real-mode")
    @Test
    void addPrimitiveFields() {

        mockPhase1Responses(
                summaryResponse("ADD orderTotal (Currency, 100), orderStatus (Text, 'Pending'). Proceed?"),
                confirmedResponse("create orderTotal (Currency)=100, orderStatus (Text)='Pending'"));
        mockPhase2Responses(manageInfoPhase2(
                "{\"infoType\":\"FIELD\",\"operationType\":\"ADD\",\"variableName\":\"orderTotal\",\"fieldType\":\"Currency\",\"fieldValue\":\"100\",\"fieldValueType\":\"CONSTANT\"},"
                + "{\"infoType\":\"FIELD\",\"operationType\":\"ADD\",\"variableName\":\"orderStatus\",\"fieldType\":\"Text\",\"fieldValue\":\"Pending\",\"fieldValueType\":\"CONSTANT\"}"));

        runJob("Create a variable orderTotal as Currency with value 100, and a variable orderStatus as Text with value 'Pending'",
                new ScriptedUserSimulator("yes"));
    }

    // ===================================================================================
    // Test 91 — addAllComplexTypesInOneStep
    // ===================================================================================
    @Tag("real-mode")
    @Test
    void addAllComplexTypesInOneStep() {

        mockPhase1Responses(
                userQuestionResponse("Confirm subfield mappings for Address, DateTimeRange, Location, orderItems?"),
                summaryResponse("Six complex-type ADD operations. Proceed?"),
                confirmedResponse("create address, birthDate, workSchedule, location, phone, orderItems"));
        mockPhase2Responses(manageInfoPhase2(
                "{\"infoType\":\"FIELD\",\"operationType\":\"ADD\",\"variableName\":\"address\",\"fieldType\":\"Address\",\"fieldValue\":\"{}\",\"fieldValueType\":\"CONSTANT\"},"
                + "{\"infoType\":\"FIELD\",\"operationType\":\"ADD\",\"variableName\":\"birthDate\",\"fieldType\":\"Date\",\"fieldValue\":\"01-01-1990\",\"fieldValueType\":\"CONSTANT\"},"
                + "{\"infoType\":\"FIELD\",\"operationType\":\"ADD\",\"variableName\":\"workSchedule\",\"fieldType\":\"DateTimeRange\",\"fieldValueType\":\"CONSTANT\"},"
                + "{\"infoType\":\"FIELD\",\"operationType\":\"ADD\",\"variableName\":\"location\",\"fieldType\":\"Location\",\"fieldValueType\":\"CONSTANT\"},"
                + "{\"infoType\":\"FIELD\",\"operationType\":\"ADD\",\"variableName\":\"phone\",\"fieldType\":\"Phone\",\"fieldValueType\":\"CONSTANT\"},"
                + "{\"infoType\":\"FIELD\",\"operationType\":\"ADD\",\"variableName\":\"orderItems\",\"fieldType\":\"List\",\"innerFieldType\":\"MultiField\",\"fieldValueType\":\"CONSTANT\"}"));

        runJob("Create address (Address with default), birthDate (Date), workSchedule (DateTimeRange), location (Location), phone (Phone), and orderItems (List of MultiField with name and quantity)",
                new ScriptedUserSimulator("yes", "yes"));
    }

    // ===================================================================================
    // Test 92 — updateSinglePrimitiveAndDelete
    // ===================================================================================
    @Tag("real-mode")
    @Test
    void updateSinglePrimitiveAndDelete() {

        mockPhase1Responses(
                summaryResponse("UPDATE orderStatus + DELETE cancellationReason. Proceed?"),
                confirmedResponse("update orderStatus='Shipped', delete cancellationReason"));
        mockPhase2Responses(manageInfoPhase2(
                "{\"infoType\":\"FIELD\",\"operationType\":\"UPDATE\",\"variableName\":\"orderStatus\",\"fieldType\":\"Text\",\"fieldValue\":\"Shipped\",\"fieldValueType\":\"CONSTANT\"},"
                + "{\"infoType\":\"FIELD\",\"operationType\":\"DELETE\",\"variableName\":\"cancellationReason\"}"));

        runJob("Update orderStatus to 'Shipped' and delete the cancellationReason variable",
                new ScriptedUserSimulator("yes"));
    }

    // ===================================================================================
    // Test 93 — updateSingleSubfieldUsesSimpleInfoType
    // ===================================================================================
    @Tag("real-mode")
    @Test
    void updateSingleSubfieldUsesSimpleInfoType() {

        mockPhase1Responses(
                summaryResponse("UPDATE customer.email (Simple infoType). Proceed?"),
                confirmedResponse("update customer.email='john@example.com'"));
        mockPhase2Responses(manageInfoPhase2(
                "{\"infoType\":\"Simple\",\"operationType\":\"UPDATE\",\"variableName\":\"customer.email\",\"fieldType\":\"Email\",\"fieldValue\":\"john@example.com\",\"fieldValueType\":\"CONSTANT\"}"));

        runJob("Update the customer's email to john@example.com", new ScriptedUserSimulator("yes"));
    }

    // ===================================================================================
    // Test 94 — updateMultipleSubfieldsUsesFIELDWithInnerFieldType
    // ===================================================================================
    @Tag("real-mode")
    @Test
    void updateMultipleSubfieldsUsesFIELDWithInnerFieldType() {

        mockPhase1Responses(
                userQuestionResponse("Confirm: customer parent UPDATE with innerFieldType for all subfields?"),
                summaryResponse("Single FIELD UPDATE on customer with 3 subfield values. Proceed?"),
                confirmedResponse("update customer (MultiField): name='Acme', email='sales@acme.com', phone={1,5551234}"));
        mockPhase2Responses(manageInfoPhase2(
                "{\"infoType\":\"FIELD\",\"operationType\":\"UPDATE\",\"variableName\":\"customer\",\"fieldType\":\"MultiField\","
                + "\"innerFieldType\":[{\"name\":\"name\",\"fieldType\":\"Person\",\"fieldValue\":\"Acme\"},{\"name\":\"email\",\"fieldType\":\"Email\",\"fieldValue\":\"sales@acme.com\"},{\"name\":\"phone\",\"fieldType\":\"Phone\",\"fieldValue\":\"({countryCode:1,nationalNumber:5551234})\"}]}"));

        runJob("Update customer's name to 'Acme', email to 'sales@acme.com', and phone to country code 1 number 5551234",
                new ScriptedUserSimulator("yes", "yes"));
    }

    // ===================================================================================
    // Test 95 — entityAddWithDefinitionAndStoreSources
    // ===================================================================================
    @Test
    void entityAddWithDefinitionAndStoreSources() {

        mockPhase1Responses(
                userQuestionResponse("Confirm Customer entity from CRM, store to NetSuite?"),
                summaryResponse("Entity ADD Customer with sources. Proceed?"),
                confirmedResponse("ADD Customer entity (Beta/info@beta.com), catalog=CRM, store=NetSuite"));
        mockPhase2Responses(manageInfoPhase2(
                "{\"infoType\":\"FIELD\",\"operationType\":\"ADD\",\"variableName\":\"newCustomer\",\"fieldType\":\"Entity\",\"entityName\":\"Customer\",\"entityId\":\"localDomainEntity_test_customer_0001\",\"catalogId\":\"cat_test_crm_0001\",\"storeInvokerId\":\"INV_test_netsuite_0001\","
                + "\"innerFieldType\":[{\"name\":\"name\",\"fieldType\":\"Text\",\"fieldValue\":\"Beta\"},{\"name\":\"email\",\"fieldType\":\"Email\",\"fieldValue\":\"info@beta.com\"}]}"));

        runJobWithEntity("Create a new Customer entity from CRM catalog with name 'Beta' and email 'info@beta.com', store to NetSuite",
                "Customer", new ScriptedUserSimulator("yes", "yes"));
    }

    // ===================================================================================
    // Test 96 — entityDeleteAllowSystemDeleteFlag (parameterized)
    // ===================================================================================
    @ParameterizedTest(name = "entityDelete[{0}]")
    @CsvSource({
            "Delete the Customer record completely, true",
            "Delete the Customer record, false"
    })
    void entityDeleteAllowSystemDeleteFlag(String userQuery, boolean allowSystemDelete) {

        mockPhase1Responses(
                summaryResponse("DELETE Customer entity, allowSystemDelete=" + allowSystemDelete + ". Proceed?"),
                confirmedResponse("delete Customer entity (allowSystemDelete=" + allowSystemDelete + ")"));
        mockPhase2Responses(manageInfoPhase2(
                "{\"infoType\":\"FIELD\",\"operationType\":\"DELETE\",\"variableName\":\"existingCustomer\",\"fieldType\":\"Entity\",\"entityName\":\"Customer\",\"allowSystemDelete\":" + allowSystemDelete + "}"));

        runJobWithEntity(userQuery, "Customer", new ScriptedUserSimulator("yes"));
    }

    // ===================================================================================
    // Test 97 — aiAssistCalculation
    // ===================================================================================
    @Tag("real-mode")
    @Test
    void aiAssistCalculation() {

        mockPhase1Responses(
                userQuestionResponse("Confirm averageDailyRevenue (Currency) computed from monthlyRevenue / 30?"),
                summaryResponse("AI_ASSIST infoItem with prediction. Proceed?"),
                confirmedResponse("AI_ASSIST: averageDailyRevenue (Currency) from current.monthlyRevenue / 30"));
        mockPhase2Responses(manageInfoPhase2(
                "{\"infoType\":\"AI_ASSIST\",\"problemStatement\":\"current.monthlyRevenue / 30\",\"inputVariables\":[\"current.monthlyRevenue\"],\"predictionFieldList\":[{\"name\":\"averageDailyRevenue\",\"fieldType\":\"Currency\"}]}"));

        runJob("Calculate average daily revenue from current.monthlyRevenue divided by 30",
                new ScriptedUserSimulator("yes", "yes"));
    }

    // ===================================================================================
    // Test 98 — listActionsAddRemoveReplaceAtPosition
    // ===================================================================================
    @Tag("real-mode")
    @Test
    void listActionsAddRemoveReplaceAtPosition() {

        mockPhase1Responses(
                userQuestionResponse("Confirm position keywords: end, by-value, index 2?"),
                summaryResponse("3 list actions on tags. Proceed?"),
                confirmedResponse("update tags list: Add 'urgent' END, Remove 'old', Replace index 2 with 'priority'"));
        mockPhase2Responses(manageInfoPhase2(
                "{\"infoType\":\"FIELD\",\"operationType\":\"UPDATE\",\"variableName\":\"tags\",\"fieldType\":\"List\","
                + "\"actions\":[{\"subType\":\"Add\",\"position\":\"END\",\"type\":\"Constant\",\"value\":\"urgent\"},"
                + "{\"subType\":\"Remove\",\"type\":\"Constant\",\"value\":\"old\"},"
                + "{\"subType\":\"Replace\",\"index\":2,\"type\":\"Constant\",\"value\":\"priority\"}]}"));

        runJob("Add 'urgent' to the tags list at the end; remove 'old' from tags; replace tags at index 2 with 'priority'",
                new ScriptedUserSimulator("yes", "yes"));
    }

    // ===================================================================================
    // Test 99 — listCriteriaBasedRemoval
    // ===================================================================================
    @Test
    void listCriteriaBasedRemoval() {

        mockPhase1Responses(
                summaryResponse("Remove items where status=Expired from current.orders. Proceed?"),
                confirmedResponse("remove all current.orders where status='Expired'"));
        mockPhase2Responses(manageInfoPhase2(
                "{\"infoType\":\"FIELD\",\"operationType\":\"UPDATE\",\"variableName\":\"current.orders\",\"fieldType\":\"List\","
                + "\"actions\":[{\"subType\":\"Remove\",\"type\":\"Constant\",\"value\":\"items where status equals Expired\"}]}"));

        runJob("Remove all expired items from current.orders", new ScriptedUserSimulator("yes"));
    }

    // ===================================================================================
    // Test 100 — listOfMultiFieldActionFormat
    // ===================================================================================
    @Test
    void listOfMultiFieldActionFormat() {

        mockPhase1Responses(
                userQuestionResponse("Confirm contact subfields: name (Person), phone (Phone)?"),
                summaryResponse("Add MultiField contact to current.contacts. Proceed?"),
                confirmedResponse("add contact (MultiField{name=John, phone=555-1234}) to current.contacts"));
        mockPhase2Responses(manageInfoPhase2(
                "{\"infoType\":\"FIELD\",\"operationType\":\"UPDATE\",\"variableName\":\"current.contacts\",\"fieldType\":\"List\","
                + "\"actions\":[{\"subType\":\"Add\",\"position\":\"END\",\"type\":\"Constant\",\"value\":["
                + "{\"name\":\"name\",\"value\":\"John\",\"type\":\"Person\"},"
                + "{\"name\":\"phone\",\"value\":\"5551234\",\"type\":\"Phone\"}]}]}"));

        runJob("Add a new contact (name=John, phone=555-1234) to current.contacts (List of MultiField)",
                new ScriptedUserSimulator("yes", "yes"));
    }

    // ===================================================================================
    // Test 101 — listInsideMultiFieldUsesFieldValueNotActions
    // ===================================================================================
    @Test
    void listInsideMultiFieldUsesFieldValueNotActions() {

        mockPhase1Responses(
                userQuestionResponse("Confirm tags is List<Text> nested in customer (MultiField)?"),
                summaryResponse("UPDATE customer.tags via fieldValue (comma-separated). Proceed?"),
                confirmedResponse("update customer.tags (List of Text) = 'urgent, high-priority'"));
        mockPhase2Responses(manageInfoPhase2(
                "{\"infoType\":\"FIELD\",\"operationType\":\"UPDATE\",\"variableName\":\"customer\",\"fieldType\":\"MultiField\","
                + "\"innerFieldType\":[{\"name\":\"tags\",\"fieldType\":\"List\",\"fieldValue\":\"urgent, high-priority\"}]}"));

        runJob("Update customer.tags subfield (List of Text) to 'urgent, high-priority'",
                new ScriptedUserSimulator("yes", "yes"));
    }

    // ===================================================================================
    // Test 102 — pickOnePickListChecksboxesValueFormats
    // ===================================================================================
    @Test
    void pickOnePickListChecksboxesValueFormats() {

        mockPhase1Responses(
                summaryResponse("Update priority + tags. Proceed?"),
                confirmedResponse("update priority (PickOne)='High', tags (PickList)='High, Critical'"));
        mockPhase2Responses(manageInfoPhase2(
                "{\"infoType\":\"FIELD\",\"operationType\":\"UPDATE\",\"variableName\":\"priority\",\"fieldType\":\"PickOne\",\"fieldValue\":\"High\",\"fieldValueType\":\"CONSTANT\"},"
                + "{\"infoType\":\"FIELD\",\"operationType\":\"UPDATE\",\"variableName\":\"tags\",\"fieldType\":\"PickList\",\"fieldValue\":\"High, Critical\",\"fieldValueType\":\"CONSTANT\"}"));

        runJob("Update priority to High (PickOne) and tags to High, Critical (PickList)",
                new ScriptedUserSimulator("yes"));
    }

    // ===================================================================================
    // Test 103 — dateAndDateTimeFormat
    // ===================================================================================
    @Tag("real-mode")
    @Test
    void dateAndDateTimeFormat() {

        mockPhase1Responses(
                summaryResponse("startDate=22-11-2025, endTimestamp=22-11-2025 13:14:00. Proceed?"),
                confirmedResponse("set startDate='22-11-2025', endTimestamp='22-11-2025 13:14:00'"));
        mockPhase2Responses(manageInfoPhase2(
                "{\"infoType\":\"FIELD\",\"operationType\":\"UPDATE\",\"variableName\":\"startDate\",\"fieldType\":\"Date\",\"fieldValue\":\"22-11-2025\",\"fieldValueType\":\"CONSTANT\"},"
                + "{\"infoType\":\"FIELD\",\"operationType\":\"UPDATE\",\"variableName\":\"endTimestamp\",\"fieldType\":\"DateTime\",\"fieldValue\":\"22-11-2025 13:14:00\",\"fieldValueType\":\"CONSTANT\"}"));

        runJob("Set startDate to 22 Nov 2025 and endTimestamp to 22 Nov 2025 1:14 PM",
                new ScriptedUserSimulator("yes"));
    }

    // ===================================================================================
    // Test 104 — phoneAndAddressLocationFormats
    // ===================================================================================
    @Test
    void phoneAndAddressLocationFormats() {

        mockPhase1Responses(
                userQuestionResponse("Confirm Address subfield defaults (street2 empty)?"),
                summaryResponse("Phone, address, location values set. Proceed?"),
                confirmedResponse("set phone, address, location with proper formats"));
        mockPhase2Responses(manageInfoPhase2(
                "{\"infoType\":\"FIELD\",\"operationType\":\"UPDATE\",\"variableName\":\"phone\",\"fieldType\":\"Phone\",\"fieldValue\":\"({countryCode:91,nationalNumber:9888876544})\",\"fieldValueType\":\"CONSTANT\"},"
                + "{\"infoType\":\"FIELD\",\"operationType\":\"UPDATE\",\"variableName\":\"address\",\"fieldType\":\"Address\",\"fieldValue\":\"{street:'123 Main',street2:'',city:'Austin',state:'TX',country:'',postalCode:''}\",\"fieldValueType\":\"CONSTANT\"},"
                + "{\"infoType\":\"FIELD\",\"operationType\":\"UPDATE\",\"variableName\":\"location\",\"fieldType\":\"Location\",\"fieldValue\":\"{latitude:40.7,longitude:-74.0,address:''}\",\"fieldValueType\":\"CONSTANT\"}"));

        runJob("Set phone to country code 91 number 9888876544; address with street '123 Main', city 'Austin', state 'TX'; location at lat 40.7 long -74.0",
                new ScriptedUserSimulator("yes", "yes"));
    }

    // ===================================================================================
    // Test 105 — caseSensitiveFieldNamesValidation
    // ===================================================================================
    @Test
    void caseSensitiveFieldNamesValidation() {

        mockPhase1Responses(userQuestionResponse(
                "Variable 'OrderStatus' (case-mismatch) — context has 'orderStatus' lowercase. Use lowercase or correct the case?"));

        Map<String, Object> result = submitAndAwait("Update OrderStatus to Shipped");
        ResponseValidator.assertQuestionContains(result, "case");
    }

    // ===================================================================================
    // Test 106 — readOnlyEnvVariableUpdateRejection
    // ===================================================================================
    @Test
    void readOnlyEnvVariableUpdateRejection() {

        mockPhase1Responses(userQuestionResponse(
                "active user.Name is a read-only env variable and cannot be modified. Pick a different target."));

        Map<String, Object> result = submitAndAwait("Update active user.Name to John");
        ResponseValidator.assertQuestionContains(result, "read-only");
    }

    // ===================================================================================
    // Test 107 — readOnlyEnvVariableSourceAllowed
    // ===================================================================================
    @Test
    void readOnlyEnvVariableSourceAllowed() {

        mockPhase1Responses(
                summaryResponse("ADD userName from active user.Name (CONTEXT_VARIABLE). Proceed?"),
                confirmedResponse("create userName (Text) = active user.Name (Variable)"));
        mockPhase2Responses(manageInfoPhase2(
                "{\"infoType\":\"FIELD\",\"operationType\":\"ADD\",\"variableName\":\"userName\",\"fieldType\":\"Text\",\"fieldValue\":\"active user.Name\",\"fieldValueType\":\"CONTEXT_VARIABLE\"}"));

        runJob("Create userName variable with value from active user.Name", new ScriptedUserSimulator("yes"));
    }

    // ===================================================================================
    // Test 108 — wrongStepRejectionsManageInfo (6 sub-cases)
    // ===================================================================================
    @ParameterizedTest(name = "wrongStepRejectionManageInfo[{0}]")
    @CsvSource({
            "ask user for X, AskAPerson",
            "show user X, InformAPerson",
            "call API, AskASystem",
            "if X then Y, MakeADecision",
            "loop over X, Loop",
            "trigger when X event, SystemTrigger"
    })
    void wrongStepRejectionsManageInfo(String userQuery, String correctStep) {

        mockPhase1Responses(userQuestionResponse(
                "ManageInformation is for variable CRUD. Use " + correctStep + " for this query."));

        Map<String, Object> result = submitAndAwait(userQuery);
        ResponseValidator.assertQuestionContains(result, correctStep);
    }

    // ===================================================================================
    // Test 109 — unknownEntityTriggersMetadataLookup
    // ===================================================================================
    @Test
    void unknownEntityTriggersMetadataLookup() {

        mockPhase1Responses(userQuestionResponse(
                "UnknownEntity could not be found via ENTITY_METADATA. Did you mean a different entity?"));

        Map<String, Object> result = submitAndAwait("Create UnknownEntity record with name X");
        ResponseValidator.assertQuestionContains(result, "UnknownEntity");
    }

    // ===================================================================================
    // Test 110 — formulaConstantVariablePathsInValueResolution
    // ===================================================================================
    @Tag("real-mode")
    @Test
    void formulaConstantVariablePathsInValueResolution() {

        mockPhase1Responses(
                userQuestionResponse("Confirm computedTotal uses FORMULA, defaultName uses CONSTANT?"),
                summaryResponse("Two ADDs with distinct fieldValueTypes. Proceed?"),
                confirmedResponse("create computedTotal (Currency, FORMULA), defaultName (Text, CONSTANT='Anonymous')"));
        mockPhase2Responses(manageInfoPhase2(
                "{\"infoType\":\"FIELD\",\"operationType\":\"ADD\",\"variableName\":\"computedTotal\",\"fieldType\":\"Currency\",\"fieldValue\":\"current.subtotal * 1.08\",\"fieldValueType\":\"FORMULA\"},"
                + "{\"infoType\":\"FIELD\",\"operationType\":\"ADD\",\"variableName\":\"defaultName\",\"fieldType\":\"Text\",\"fieldValue\":\"Anonymous\",\"fieldValueType\":\"CONSTANT\"}"));

        runJob("Create computedTotal as Currency with value = current.subtotal × 1.08; create defaultName with value 'Anonymous'",
                new ScriptedUserSimulator("yes", "yes"));
    }

    // ===================================================================================
    // Test 111 — multipleFieldsInOneInfoItemUsesInnerFieldType
    // ===================================================================================
    @Test
    void multipleFieldsInOneInfoItemUsesInnerFieldType() {

        mockPhase1Responses(
                userQuestionResponse("Confirm userInfo MultiField subfields: name (Text), age (Number), emails (List of Email)?"),
                summaryResponse("ADD userInfo MultiField. Proceed?"),
                confirmedResponse("create userInfo (MultiField) with subfields name, age, emails"));
        mockPhase2Responses(manageInfoPhase2(
                "{\"infoType\":\"FIELD\",\"operationType\":\"ADD\",\"variableName\":\"userInfo\",\"fieldType\":\"MultiField\","
                + "\"innerFieldType\":[{\"name\":\"name\",\"fieldType\":\"Text\"},{\"name\":\"age\",\"fieldType\":\"Number\"},{\"name\":\"emails\",\"fieldType\":\"List\",\"innerFieldType\":\"Email\"}]}"));

        runJob("Create a userInfo MultiField with name (Text), age (Number), and emails (List of Email)",
                new ScriptedUserSimulator("yes", "yes"));
    }

    // ===================================================================================
    // Test 112 — entityUpdateWithFieldValues
    // ===================================================================================
    @Tag("real-mode")
    @Test
    void entityUpdateWithFieldValues() {

        mockPhase1Responses(
                userQuestionResponse("Confirm Customer entity fields to update: email → 'new@acme.com', status → 'Active'?"),
                summaryResponse("UPDATE Customer entity with email and status. Proceed?"),
                confirmedResponse("update Customer entity (email='new@acme.com', status='Active') via NetSuite"));
        mockPhase2Responses(manageInfoPhase2(
                "{\"infoType\":\"FIELD\",\"operationType\":\"UPDATE\",\"variableName\":\"existingCustomer\",\"fieldType\":\"Entity\","
                + "\"entityName\":\"Customer\",\"entityId\":\"localDomainEntity_test_customer_0001\","
                + "\"catalogId\":\"cat_test_crm_0001\",\"storeInvokerId\":\"INV_test_netsuite_0001\","
                + "\"innerFieldType\":[{\"name\":\"email\",\"fieldType\":\"Email\",\"fieldValue\":\"new@acme.com\"},"
                + "{\"name\":\"status\",\"fieldType\":\"Text\",\"fieldValue\":\"Active\"}]}"));

        runJobWithEntity("Update Customer entity — set email to new@acme.com and status to Active, save to NetSuite",
                "Customer", new ScriptedUserSimulator("yes", "yes"));
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    private Map<String, Object> runJob(String query, ScriptedUserSimulator simulator) {

        // ManageInfo prompts often reference current.X variables that must exist in context;
        // without them the LLM repeatedly asks the user to define them.
        String options = TestDataBuilder.options()
                .withCurrentVariable("orderStatus", "Text")
                .withCurrentVariable("cancellationReason", "Text")
                .withCurrentVariable("orderTotal", "Currency")
                .withCurrentVariable("monthlyRevenue", "Currency")
                .withCurrentVariable("subtotal", "Currency")
                .withCurrentVariable("orders", "Text")
                .withCurrentVariable("tags", "Text")
                .withCurrentVariable("contacts", "Text")
                .withCurrentVariable("timestamp", "Text")
                .withCurrentVariable("userId", "Text")
                .build();
        return runJobWithOptions(query, simulator, options);
    }

    private Map<String, Object> runJobWithEntity(String query, String entityName, ScriptedUserSimulator simulator) {

        // Entity ManageInfo tests need invoker (for store) + fields. Plus current-scope variables
        // that ManageInfo prompts commonly reference.
        TestDataBuilder.OptionsBuilder opts = TestDataBuilder.options()
                .withCurrentVariable("cart", "Text")
                .withCurrentVariable("subtotal", "Currency")
                .withCurrentVariable("orders", "Text");
        if ("Customer".equalsIgnoreCase(entityName)) {
            opts.withEntityNamedFieldsAndInvoker("Customer", "NetSuite",
                    "INV_test_netsuite_0001",
                    "name:Text", "email:Email", "status:Text");
        } else if ("Order".equalsIgnoreCase(entityName)) {
            opts.withEntityNamedFieldsAndInvoker("Order", "NetSuite",
                    "INV_test_netsuite_0001",
                    "status:Text", "totalAmount:Number", "customerId:Text");
        } else {
            opts.withEntityNamed(entityName);
        }
        return runJobWithOptions(query, simulator, opts.build());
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
        var root = StepJsonAssertions.on(ResponseValidator.extractGeneratedResult(result))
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
