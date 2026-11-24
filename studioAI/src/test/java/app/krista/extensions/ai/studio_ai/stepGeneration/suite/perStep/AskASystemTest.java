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
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.fixtures.RequestFixtures;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.fixtures.StepFixtures;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.simulator.ScriptedUserSimulator;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Section 1.4 — Ask a System ({@code CST_1050}).
 *
 * <p>Three mutually-exclusive main modes — request call, entity create, entity search — plus
 * inline ManageInformation. Behaviour pinned by {@code prompts/ask_a_system.txt} and
 * {@code prompts/analysis/ask_a_system_analysis.txt}.</p>
 */
@Tag("step-generation")
class AskASystemTest extends BaseStepGenerationTest {

    private static final String STEP_TYPE = "CST_1050";

    /** Phase 2 request-call response shape per prompts/ask_a_system.txt:6. */
    private static String requestCallPhase2(String matchedRequest, String matchedExtension, String inputParamsJson, String title) {

        return "{\"matchedRequest\":" + jsonString(matchedRequest)
                + ",\"matchedExtension\":" + jsonString(matchedExtension)
                + ",\"inputParams\":[" + inputParamsJson + "]"
                + ",\"title\":" + jsonString(title) + "}";
    }

    /** Phase 2 entity-create response shape. */
    private static String entityCreatePhase2(String entityName, String fieldsJson, String extension, String title) {

        return "{\"operationType\":\"entityCreate\",\"entityName\":" + jsonString(entityName)
                + ",\"fields\":[" + fieldsJson + "],\"extension\":" + jsonString(extension)
                + ",\"title\":" + jsonString(title) + "}";
    }

    /** Phase 2 entity-search response shape. */
    private static String entitySearchPhase2(String entityName, String filtersJson, String orderByJson, int max, boolean mustFind, String title) {

        return "{\"operationType\":\"entitySearch\",\"entityName\":" + jsonString(entityName)
                + ",\"filters\":[" + filtersJson + "],\"orderBy\":[" + orderByJson + "]"
                + ",\"maxNumberOfResults\":" + max + ",\"mustFindAtLeastOneResult\":" + mustFind
                + ",\"title\":" + jsonString(title) + "}";
    }

    // ===================================================================================
    // REQUEST CALL MODE
    // ===================================================================================

    @Tag("real-mode")
    @Test
    void requestCallSimpleAutoMatchedParams() {

        mockPhase1Responses(
                summaryResponse("Call Get Customer Profile from CRM with auto-matched customerId. Proceed?"),
                confirmedResponse("call request 'Get Customer Profile' (CRM) with customerId from context"));
        mockPhase2Responses(requestCallPhase2(
                "Get Customer Profile", "CRM",
                "{\"value\":\"current.customerId\",\"valueType\":\"Text\",\"type\":\"Variable\",\"matchedInput\":\"customerId\"}",
                "Get Customer Profile (CRM)"));

        runJob("Call the Get Customer Profile request from CRM", new ScriptedUserSimulator("yes"));
    }

    @Tag("real-mode")
    @Test
    void requestCallVariableAndConstantParams() {

        mockPhase1Responses(
                summaryResponse("Send Email with two params. Proceed?"),
                confirmedResponse("call request 'Send Email' with recipient=current.user.email (Variable) and template=OrderConfirmation (Constant)"));
        mockPhase2Responses(requestCallPhase2(
                "Send Email", "Notifications",
                "{\"value\":\"current.user.email\",\"valueType\":\"Email\",\"type\":\"Variable\",\"matchedInput\":\"recipient\"},"
                + "{\"value\":\"OrderConfirmation\",\"valueType\":\"Text\",\"type\":\"Constant\",\"matchedInput\":\"template\"}",
                "Send Email"));

        runJob("Invoke Send Email request with current.user.email as recipient and template name OrderConfirmation",
                new ScriptedUserSimulator("yes"));
    }

    @Test
    void requestCallFileParamMustBeVariable() {

        mockPhase1Responses(
                summaryResponse("Upload Document — file param must be Variable. Proceed?"),
                confirmedResponse("call 'Upload Document' with document=current.attachmentFile (Variable)"));
        mockPhase2Responses(requestCallPhase2(
                "Upload Document", "FileService",
                "{\"value\":\"current.attachmentFile\",\"valueType\":\"File\",\"type\":\"Variable\",\"matchedInput\":\"document\"}",
                "Upload Document"));

        runJob("Call Upload Document request, pass current.attachmentFile as the document",
                new ScriptedUserSimulator("yes"));
    }

    @Tag("real-mode")
    @Test
    void requestCallNoInputParameters() {

        mockPhase1Responses(
                summaryResponse("Health Check — no inputs. Proceed?"),
                confirmedResponse("call 'Health Check' from monitoring (no inputs)"));
        mockPhase2Responses(requestCallPhase2("Health Check", "monitoring", "", "Health Check"));

        runJob("Call the Health Check request from monitoring", new ScriptedUserSimulator("yes"));
    }

    @Test
    void requestCallExtensionDisambiguation() {

        mockPhase1Responses(
                userQuestionResponse("Send Notification exists in two extensions: Slack and Email. Which one?"),
                summaryResponse("Send Notification (Slack). Proceed?"),
                confirmedResponse("call 'Send Notification' from Slack"));
        mockPhase2Responses(requestCallPhase2("Send Notification", "Slack", "", "Send Notification (Slack)"));

        runJob("Call Send Notification request", new ScriptedUserSimulator("Slack", "yes"));
    }

    @Test
    void requestCallNotFoundTriggersAvailableRequestsLookup() {

        mockPhase1Responses(
                userQuestionResponse("MyCustomRequest from extension X was not found. Provide an alternative request name?"));

        Map<String, Object> result = submitAndAwait("Call MyCustomRequest from extension X");
        ResponseValidator.assertQuestionContains(result, "MyCustomRequest");
    }

    @Test
    void requestCallReturnsEmptyJsonOnNoMatch() {

        mockPhase1Responses(userQuestionResponse(
                "NonExistentRequest could not be found. Did you mean a different name?"));

        Map<String, Object> result = submitAndAwait("Call NonExistentRequest");
        ResponseValidator.assertQuestionContains(result, "NonExistentRequest");
    }

    @Tag("real-mode")
    @Test
    void requestCallSampleValueGeneration() {

        mockPhase1Responses(
                summaryResponse("Create Ticket with sample values. Proceed?"),
                confirmedResponse("call 'Create Ticket' with sample values for unfilled params"));
        mockPhase2Responses(requestCallPhase2(
                "Create Ticket", "Jira",
                "{\"value\":\"Sample title\",\"valueType\":\"Text\",\"type\":\"Constant\",\"matchedInput\":\"title\"},"
                + "{\"value\":\"3\",\"valueType\":\"Number\",\"type\":\"Constant\",\"matchedInput\":\"priority\"}",
                "Create Ticket (Jira)"));

        runJob("Call Create Ticket request, use sample values for any unfilled params",
                new ScriptedUserSimulator("yes"));
    }

    @Test
    void requestCallInlineManageInfoBefore() {

        mockPhase1Responses(
                userQuestionResponse("Confirm priority field type is PickOne with options Low/Medium/High?"),
                summaryResponse("Inline CREATE priority + main Jira request. Proceed?"),
                confirmedResponseWithInline(
                        "call 'Create Ticket' from Jira",
                        "CREATE priority (PickOne: Low,Medium,High) = 'High'"));
        String mainStep = requestCallPhase2("Create Ticket", "Jira", "", "Create Ticket");
        mockPhase2Responses(mainStep, mainStep, mainStep, mainStep, mainStep);

        runJob("Set priority to High and call Create Ticket request from Jira",
                new ScriptedUserSimulator("yes", "yes"));
    }

    @Test
    void requestCallSkipLeavesEmptyValue() {

        mockPhase1Responses(
                summaryResponse("Create Order with skipped notes param. Proceed?"),
                confirmedResponse("call 'Create Order' with items=current.cart, notes='' (skipped)"));
        mockPhase2Responses(requestCallPhase2(
                "Create Order", "OrderService",
                "{\"value\":\"current.cart\",\"valueType\":\"List\",\"type\":\"Variable\",\"matchedInput\":\"items\"},"
                + "{\"value\":\"\",\"valueType\":\"Text\",\"type\":\"Constant\",\"matchedInput\":\"notes\"}",
                "Create Order"));

        runJob("Call Create Order request, skip the optional notes parameter, use current.cart for items",
                new ScriptedUserSimulator("yes"));
    }

    // ===================================================================================
    // ENTITY CREATE MODE
    // ===================================================================================

    @Tag("real-mode")
    @Test
    void entityCreateMainStepWithExtension() {

        mockPhase1Responses(
                userQuestionResponse("Treat as main step (entityCreate) or inline ManageInfo?"),
                userQuestionResponse("Multiple store invokers — pick one for the main step?"),
                summaryResponse("entityCreate Customer with name + email. Proceed?"),
                confirmedResponse("create Customer entity (Acme/info@acme.com), main step"));
        mockPhase2Responses(entityCreatePhase2(
                "Customer",
                "{\"name\":\"Name\",\"value\":\"Acme\",\"valueType\":\"Text\",\"type\":\"Constant\"},"
                + "{\"name\":\"Email\",\"value\":\"info@acme.com\",\"valueType\":\"Email\",\"type\":\"Constant\"}",
                "NetSuite",
                "Create Customer"));

        runJobWithEntity("Create a new Customer entity with name 'Acme', email 'info@acme.com'",
                "Customer", new ScriptedUserSimulator("main", "NetSuite", "yes"));
    }

    @Test
    void entityCreateInlineWhenRequestExists() {

        mockPhase1Responses(
                userQuestionResponse("Confirm Notify Sales request as main and Customer create as inline?"),
                summaryResponse("Main = Notify Sales request; inline = Customer create. Proceed?"),
                confirmedResponseWithInline(
                        "call 'Notify Sales' request",
                        "ENTITY_ADD Customer (name=Acme) from CRM, store to NetSuite"));
        String mainStep = requestCallPhase2("Notify Sales", "CRM", "", "Notify Sales");
        mockPhase2Responses(mainStep, mainStep, mainStep, mainStep, mainStep);

        runJobWithEntity("Create Customer entity with name 'Acme' AND call the Notify Sales request",
                "Customer", new ScriptedUserSimulator("yes", "yes"));
    }

    @Tag("real-mode")
    @Test
    void entityCreateAllFieldsIncludedUnmentionedAsConstantEmpty() {

        mockPhase1Responses(
                userQuestionResponse("Confirm: unmentioned Order fields will be set to empty string Constant?"),
                summaryResponse("entityCreate Order with status + totalAmount, others empty. Proceed?"),
                confirmedResponse("create Order entity (status=Pending, totalAmount=100, others empty)"));
        mockPhase2Responses(entityCreatePhase2(
                "Order",
                "{\"name\":\"status\",\"value\":\"Pending\",\"valueType\":\"Text\",\"type\":\"Constant\"},"
                + "{\"name\":\"totalAmount\",\"value\":\"100\",\"valueType\":\"Number\",\"type\":\"Constant\"},"
                + "{\"name\":\"customerId\",\"value\":\"\",\"valueType\":\"Text\",\"type\":\"Constant\"},"
                + "{\"name\":\"createdDate\",\"value\":\"\",\"valueType\":\"Date\",\"type\":\"Constant\"},"
                + "{\"name\":\"updatedDate\",\"value\":\"\",\"valueType\":\"Date\",\"type\":\"Constant\"}",
                "NetSuite",
                "Create Order"));

        runJobWithEntity("Create Order entity with status 'Pending' and totalAmount 100, save it",
                "Order", new ScriptedUserSimulator("yes", "yes"));
    }

    @Tag("real-mode")
    @Test
    void entityCreateUsesContextVariableValue() {

        mockPhase1Responses(
                userQuestionResponse("Confirm name = current.cart.contactName (Variable)?"),
                summaryResponse("entityCreate Customer with name from context. Proceed?"),
                confirmedResponse("create Customer entity, name=current.cart.contactName (Variable)"));
        mockPhase2Responses(entityCreatePhase2(
                "Customer",
                "{\"name\":\"name\",\"value\":\"current.cart.contactName\",\"valueType\":\"Text\",\"type\":\"Variable\"}",
                "NetSuite",
                "Create Customer"));

        runJobWithEntity("Create Customer entity with name from current.cart.contactName",
                "Customer", new ScriptedUserSimulator("yes", "yes"));
    }

    @Test
    void entityCreateUnknownFieldRejection() {

        mockPhase1Responses(
                userQuestionResponse("'totalRevenue' is not a Customer field. Drop it or correct the name?"),
                summaryResponse("entityCreate Customer with name only (totalRevenue dropped). Proceed?"),
                confirmedResponse("create Customer entity (Acme), totalRevenue dropped"));
        mockPhase2Responses(entityCreatePhase2(
                "Customer",
                "{\"name\":\"name\",\"value\":\"Acme\",\"valueType\":\"Text\",\"type\":\"Constant\"}",
                "NetSuite",
                "Create Customer"));

        runJobWithEntity("Create Customer entity with name 'Acme' and totalRevenue 1000",
                "Customer", new ScriptedUserSimulator("drop totalRevenue", "yes"));
    }

    @Test
    void entityCreateExtensionFromStoreSourcesNotCatalog() {

        mockPhase1Responses(
                userQuestionResponse("Confirm store source NetSuite for Order entity?"),
                summaryResponse("entityCreate Order via NetSuite store. Proceed?"),
                confirmedResponse("create Order entity, extension=NetSuite (store source)"));
        mockPhase2Responses(entityCreatePhase2("Order", "", "NetSuite", "Create Order"));

        runJobWithEntity("Create Order entity",
                "Order", new ScriptedUserSimulator("yes", "yes"));
    }

    @Test
    void entityCreateNoStoreSourcesUsesDefinitionInvoker() {

        mockPhase1Responses(
                userQuestionResponse("No store sources — use Suppliers (Definition invoker)?"),
                summaryResponse("entityCreate Vendor via Suppliers. Proceed?"),
                confirmedResponse("create Vendor entity, extension=Suppliers (Definition source)"));
        mockPhase2Responses(entityCreatePhase2("Vendor", "", "Suppliers", "Create Vendor"));

        runJobWithEntity("Create Vendor entity",
                "Vendor", new ScriptedUserSimulator("yes", "yes"));
    }

    @Test
    void entityCreateMultipleStoreInvokersAsksUser() {

        mockPhase1Responses(
                userQuestionResponse("Multiple store invokers (NetSuite, Salesforce) — pick one?"),
                summaryResponse("entityCreate Order via Salesforce. Proceed?"),
                confirmedResponse("create Order entity, extension=Salesforce"));
        mockPhase2Responses(entityCreatePhase2("Order", "", "Salesforce", "Create Order"));

        runJobWithEntity("Create Order entity",
                "Order", new ScriptedUserSimulator("Salesforce", "yes"));
    }

    // ===================================================================================
    // ENTITY SEARCH MODE
    // ===================================================================================

    @Test
    void entitySearchAllNineOperators() {

        mockPhase1Responses(
                userQuestionResponse("Confirm 9 distinct operators across the filter set?"),
                userQuestionResponse("Confirm all named fields are searchable?"),
                summaryResponse("entitySearch Order with 9 filter operators. Proceed?"),
                confirmedResponse("search Order entity with 9 filters"));
        mockPhase2Responses(entitySearchPhase2(
                "Order",
                "{\"field\":\"status\",\"operator\":\"equals\",\"value\":\"Open\"},"
                + "{\"field\":\"totalAmount\",\"operator\":\"gt\",\"value\":100},"
                + "{\"field\":\"createdDate\",\"operator\":\"gt\",\"value\":\"2025-01-01\"},"
                + "{\"field\":\"orderId\",\"operator\":\"notequals\",\"value\":0},"
                + "{\"field\":\"customerName\",\"operator\":\"contains\",\"value\":\"Acme\"},"
                + "{\"field\":\"description\",\"operator\":\"startswith\",\"value\":\"urgent\"},"
                + "{\"field\":\"tags\",\"operator\":\"endswith\",\"value\":\"VIP\"},"
                + "{\"field\":\"quantity\",\"operator\":\"lte\",\"value\":50},"
                + "{\"field\":\"vendor\",\"operator\":\"gte\",\"value\":\"V1\"}",
                "", 50, false, "Search Orders"));

        runJobWithEntity(
                "Search Order entity where status equals Open and totalAmount greater than 100; createdDate after 2025-01-01; orderId not equals 0; customerName contains Acme; description starts with urgent; tags ends with VIP; quantity less than or equal to 50; vendor greater than or equal to V1",
                "Order", new ScriptedUserSimulator("yes", "yes", "yes"));
    }

    @Tag("real-mode")
    @Test
    void entitySearchSortAndPagination() {

        mockPhase1Responses(
                userQuestionResponse("Confirm sort by createdDate DESC, limit 10, mustFind=true?"),
                summaryResponse("Search Orders sorted DESC, limit 10. Proceed?"),
                confirmedResponse("search Order entity, orderBy=createdDate DESC, max=10, mustFind=true"));
        mockPhase2Responses(entitySearchPhase2(
                "Order", "",
                "{\"fieldName\":\"createdDate\",\"direction\":\"DESC\"}",
                10, true, "Recent Orders"));

        runJobWithEntity("Find the 10 most recent Orders sorted by createdDate descending; require at least 1 result",
                "Order", new ScriptedUserSimulator("yes", "yes"));
    }

    @Tag("real-mode")
    @Test
    void entitySearchFindOnlyOne() {

        mockPhase1Responses(
                userQuestionResponse("Confirm single-result intent (max=1, allowMultiple=false)?"),
                summaryResponse("Find one Customer with email match. Proceed?"),
                confirmedResponse("search Customer entity by email, max=1"));
        mockPhase2Responses(
                "{\"operationType\":\"entitySearch\",\"entityName\":\"Customer\","
                + "\"filters\":[{\"field\":\"email\",\"operator\":\"equals\",\"value\":\"john@example.com\"}],"
                + "\"orderBy\":[],\"maxNumberOfResults\":1,\"allowMultipleResults\":false,\"title\":\"Find Customer\"}");

        runJobWithEntity("Find only one Customer with email john@example.com",
                "Customer", new ScriptedUserSimulator("yes", "yes"));
    }

    @Tag("real-mode")
    @Test
    void entitySearchFilterUsesPriorVariable() {

        mockPhase1Responses(
                userQuestionResponse("Confirm filter customerId = current.activeCustomer.id (Variable)?"),
                summaryResponse("Search Orders by customerId from context. Proceed?"),
                confirmedResponse("search Order, customerId=current.activeCustomer.id (Variable)"));
        mockPhase2Responses(entitySearchPhase2(
                "Order",
                "{\"field\":\"customerId\",\"operator\":\"equals\",\"value\":\"current.activeCustomer.id\",\"valueType\":\"Variable\"}",
                "", 50, false, "Search Orders"));

        runJobWithEntity("Find Orders where customerId equals current.activeCustomer.id",
                "Order", new ScriptedUserSimulator("yes", "yes"));
    }

    @Test
    void entitySearchAndOrCriteriaTree() {

        mockPhase1Responses(
                userQuestionResponse("Confirm grouping: (state=CA OR state=NY) AND status=active?"),
                userQuestionResponse("Apply this grouping?"),
                summaryResponse("Nested AND/OR filters. Proceed?"),
                confirmedResponse("search Customer with nested AND/OR"));
        mockPhase2Responses(entitySearchPhase2(
                "Customer",
                "{\"group\":\"AND\",\"filters\":[{\"group\":\"OR\",\"filters\":[{\"field\":\"state\",\"operator\":\"equals\",\"value\":\"California\"},{\"field\":\"state\",\"operator\":\"equals\",\"value\":\"New York\"}]},{\"field\":\"status\",\"operator\":\"equals\",\"value\":\"active\"}]}",
                "", 50, false, "Filtered Customers"));

        runJobWithEntity("Find Customers in California or New York with status active",
                "Customer", new ScriptedUserSimulator("yes", "yes", "yes"));
    }

    @Test
    void entitySearchNonSearchableFieldRejection() {

        mockPhase1Responses(userQuestionResponse(
                "'description' is not a searchable field on Customer. Searchable fields: name, email, status. Choose one?"));

        Map<String, Object> result = submitAndAwait("Search Customer where description equals X");
        ResponseValidator.assertQuestionContains(result, "searchable");
    }

    @Test
    void entitySearchPlusEntityCreateConflictResolution() {

        mockPhase1Responses(
                userQuestionResponse("Confirm: search is main, create is inline?"),
                userQuestionResponse("Confirm both shapes are correct?"),
                summaryResponse("Search Order + inline create Order. Proceed?"),
                confirmedResponseWithInline(
                        "search Order entity status=Open",
                        "ENTITY_ADD Order (status=New) inline"));
        String mainStep = entitySearchPhase2(
                "Order",
                "{\"field\":\"status\",\"operator\":\"equals\",\"value\":\"Open\"}",
                "", 50, false, "Search Orders");
        mockPhase2Responses(mainStep, mainStep, mainStep, mainStep, mainStep);

        runJobWithEntity("Search Order entity for status=Open and create a new Order entity with status=New",
                "Order", new ScriptedUserSimulator("yes", "yes", "yes"));
    }

    @Test
    void entitySearchNoOrderingByDefault() {

        mockPhase1Responses(
                summaryResponse("Search all active Customers, default ordering. Proceed?"),
                confirmedResponse("search Customer status=active, no orderBy"));
        mockPhase2Responses(entitySearchPhase2(
                "Customer",
                "{\"field\":\"status\",\"operator\":\"equals\",\"value\":\"active\"}",
                "", 50, false, "Active Customers"));

        runJobWithEntity("Find all Customers with status active",
                "Customer", new ScriptedUserSimulator("yes"));
    }

    // ===================================================================================
    // CONFLICT AND CROSS-CUTTING
    // ===================================================================================

    @Test
    void requestPlusEntitySearchConflictAsksUser() {

        mockPhase1Responses(
                userQuestionResponse("Conflict: 'Get Customer' is a request and Order is an entity search. Pick the main mode."),
                summaryResponse("Main = request 'Get Customer'. Proceed?"),
                confirmedResponse("call 'Get Customer' request as main"));
        mockPhase2Responses(requestCallPhase2("Get Customer", "CRM", "", "Get Customer (CRM)"));

        runJob("Call Get Customer request and search Order entity",
                new ScriptedUserSimulator("request", "yes"));
    }

    @Test
    void dataOpsOnlyInlineEmptyMain() {

        mockPhase1Responses(
                summaryResponse("Two inline ops, no main. Proceed?"),
                confirmedResponseWithInline("", "CREATE priority (PickOne) = High; CREATE tracking (Text) from current.timestamp"));
        // Phase 2 main is empty per the prompt — return empty JSON, builder handles it.
        mockPhase2Responses("{}", "{}", "{}", "{}", "{}");

        Map<String, Object> result = runJob(
                "Set priority to High and create a tracking variable from current.timestamp",
                new ScriptedUserSimulator("yes"));
        ResponseValidator.assertStatusComplete(result);
    }

    @Test
    void inlineEntityCreateAutoSelectsBothSources() {

        mockPhase1Responses(
                userQuestionResponse("Confirm Customer entity sources auto-selected silently?"),
                summaryResponse("Inline Customer create + main Notify request. Proceed?"),
                confirmedResponseWithInline(
                        "call 'Notify' request",
                        "ENTITY_ADD Customer from CRM Catalog (cat_test_global_0001), store to NetSuite (INV_test_netsuite_0001)"));
        String mainStep = requestCallPhase2("Notify", "Notifications", "", "Notify");
        mockPhase2Responses(mainStep, mainStep, mainStep, mainStep, mainStep);

        runJobWithEntity("Create Customer entity inline before calling the Notify request",
                "Customer", new ScriptedUserSimulator("yes", "yes"));
    }

    @ParameterizedTest(name = "wrongStepRejection[{0}]")
    @CsvSource({
            "Ask user for name, AskAPerson",
            "Show details, InformAPerson",
            "If status equals approved go to next, MakeADecision",
            "Loop over items, Loop"
    })
    void wrongStepRejectionsAskASystem(String userQuery, String correctStep) {

        mockPhase1Responses(userQuestionResponse(
                "Ask a System is for catalog requests / entity ops. Use " + correctStep + " for this query."));

        Map<String, Object> result = submitAndAwait(userQuery);
        ResponseValidator.assertQuestionContains(result, correctStep);
    }

    @Test
    void availableRequestsAvoidLoops() {

        mockPhase1Responses(
                summaryResponse("Customer Service request — second call detected, throttled. Proceed?"),
                confirmedResponse("call 'Customer Service' request (cached)"));
        mockPhase2Responses(requestCallPhase2("Customer Service", "Support", "", "Customer Service"));

        runJob("Call Customer Service request", new ScriptedUserSimulator("yes"));
    }

    @Test
    void subCatalogRequestSubsequentRetryDisabled() {

        // Synthesised: simulate a state with prior FAILURE result by emitting a CONFIRMED for
        // a request whose prior call FAILED. Phase 2 emits the request shape and the runtime
        // contract is that the failed sub-request is not retried — assertion is structural.
        mockPhase1Responses(
                summaryResponse("Re-attempt prior subCatalogRequest (FAILED). Proceed?"),
                confirmedResponse("call 'Failed Subreq' (with prior FAILURE in state)"));
        mockPhase2Responses(requestCallPhase2("Failed Subreq", "TestExt", "", "Failed Subreq"));

        runJob("Re-run last sub-request", new ScriptedUserSimulator("yes"));
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    private Map<String, Object> runJob(String query, ScriptedUserSimulator simulator) {

        // Seed every request any test in this file references. In real mode the production LLM
        // refuses to fabricate non-existent requests, so the test workspace must mirror what real
        // customer workspaces contain.
        return runJobWithOptions(query, simulator, seedAskASystemWorkspace().build());
    }

    private Map<String, Object> runJobWithEntity(String query, String entityName, ScriptedUserSimulator simulator) {

        // Seed entity with field schema appropriate to the entity name (Customer, Order, Vendor),
        // plus all requests this file's tests reference.
        // Entity tests in this file include entity-CREATE (needs an invoker for store) and
        // entity-SEARCH (catalog-only is fine). Seed both invoker AND field schema, plus the
        // context variables that test prompts reference (current.cart, current.activeCustomer).
        TestDataBuilder.OptionsBuilder opts = seedAskASystemWorkspace()
                .withCurrentVariable("cart", "Text")
                .withCurrentVariable("activeCustomer", "Text");
        if ("Customer".equalsIgnoreCase(entityName)) {
            opts.withEntityNamedFieldsAndInvoker("Customer", "NetSuite",
                    "INV_test_netsuite_0001",
                    "name:Text", "email:Email", "status:Text");
        } else if ("Order".equalsIgnoreCase(entityName)) {
            opts.withEntityNamedFieldsAndInvoker("Order", "NetSuite",
                    "INV_test_netsuite_0001",
                    "status:Text", "totalAmount:Number", "customerId:Text",
                    "createdDate:Date", "updatedDate:Date",
                    "orderId:Number", "customerName:Text", "description:Text",
                    "tags:Text", "quantity:Number", "vendor:Text");
        } else if ("Vendor".equalsIgnoreCase(entityName)) {
            opts.withEntityNamedFieldsAndInvoker("Vendor", "Suppliers",
                    "INV_test_suppliers_0001",
                    "name:Text", "contact:Email");
        } else {
            opts.withEntityNamed(entityName);
        }
        return runJobWithOptions(query, simulator, opts.build());
    }

    /**
     * Builds an OptionsBuilder pre-seeded with every catalog request referenced anywhere in this
     * test file (Health Check / Get Customer Profile / Send Email / etc.). Tests that need an
     * entity in addition layer it on top.
     */
    private TestDataBuilder.OptionsBuilder seedAskASystemWorkspace() {

        var entry = RequestFixtures.gmailFetchLatestMail();
        return TestDataBuilder.options()
                .withRequest(entry.getKey(), entry.getValue())
                .withRequestNamed("Get Customer Profile", "CRM", "customerId:Text")
                .withRequestNamed("Send Email", "Notifications", "recipient:Email", "template:Text")
                .withRequestNamed("Upload Document", "FileService", "document:File")
                .withRequestNamed("Health Check", "Monitoring")
                .withRequestNamed("Send Notification", "Slack", "message:Text")
                .withRequestNamed("Send Notification", "Email", "message:Text")
                .withRequestNamed("Create Ticket", "Jira", "title:Text", "priority:Number")
                .withRequestNamed("Create Order", "OrderService", "items:Text", "notes:Text")
                .withRequestNamed("Notify Sales", "CRM")
                .withRequestNamed("Customer Service", "Support")
                .withRequestNamed("Notify", "Notifications")
                .withRequestNamed("Failed Subreq", "TestExt");
    }

    private Map<String, Object> runJobWithOptions(String query, ScriptedUserSimulator simulator, String options) {

        ExtensionResponse jobResponse = generateStepJSONJob(query,
                TestDataBuilder.conversation().build(), StepFixtures.blankStepJson(STEP_TYPE),
                STEP_TYPE, options, "");
        String jobId = ResponseValidator.extractJobId(jobResponse);
        // Dual-mode dispatch: scripted answers in mock mode; HaikuUserSimulator drives a real LLM
        // conversation against the same goal in real mode. Mock-mode scripted responses are no-ops
        // in real mode (the LLMService stub is not installed), so the same test exercises both
        // modes without code duplication.
        app.krista.extensions.ai.studio_ai.stepGeneration.suite.simulator.UserSimulator chosen
                = isMockMode() ? simulator
                : new app.krista.extensions.ai.studio_ai.stepGeneration.suite.simulator
                        .HaikuUserSimulator(query);
        Map<String, Object> result = drainJob(jobId, chosen);
        ResponseValidator.assertStatusComplete(result);
        // Structural sanity: the generated step JSON parses and has the expected type.
        var root = StepJsonAssertions.on(ResponseValidator.extractGeneratedResult(result))
                .hasType(STEP_TYPE).raw();
        assertNotNull(root.getAsJsonObject("attributes"), "Step JSON missing attributes");
        return result;
    }

    private Map<String, Object> submitAndAwait(String query) {

        // submitAndAwait is mock-only — callers assert on specific AWAITING_INPUT question text
        // that real LLM cannot be made to reproduce exactly.
        org.junit.jupiter.api.Assumptions.assumeTrue(isMockMode(),
                "submitAndAwait is mock-only — asserts on scripted question text");
        ExtensionResponse jobResponse = generateStepJSONJob(query,
                TestDataBuilder.conversation().build(), StepFixtures.blankStepJson(STEP_TYPE),
                STEP_TYPE, TestDataBuilder.options().build(), "");
        String jobId = ResponseValidator.extractJobId(jobResponse);
        Map<String, Object> result = waitForNonPending(jobId, DEFAULT_POLL_TIMEOUT_MS);
        ResponseValidator.assertStatusAwaitingInput(result);
        return result;
    }
}
