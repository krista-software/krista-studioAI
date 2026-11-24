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
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.StepJsonAssertions;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.TestDataBuilder;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.fixtures.StepFixtures;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.simulator.ScriptedUserSimulator;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Section 2.4 — Ask a System ({@code CST_1050}) Phase 2 shape verification.
 *
 * <p>Three mutually-exclusive operation modes — {@code request call}, {@code entityCreate},
 * {@code entitySearch}. Each test pins one observable contract unique to that mode.</p>
 */
@Tag("step-generation")
@Tag("real-mode")
class AskASystemPhase2ShapeTest extends BaseStepGenerationTest {

    private static final String STEP_TYPE = "CST_1050";

    private static String requestCallPhase2(String matchedRequest, String matchedExtension,
                                            String inputParamsJson, String title) {

        return "{\"matchedRequest\":" + jsonString(matchedRequest)
                + ",\"matchedExtension\":" + jsonString(matchedExtension)
                + ",\"inputParams\":[" + inputParamsJson + "]"
                + ",\"title\":" + jsonString(title) + "}";
    }

    private static String entityCreatePhase2(String entityName, String fieldsJson,
                                             String extension, String title) {

        return "{\"operationType\":\"entityCreate\",\"entityName\":" + jsonString(entityName)
                + ",\"fields\":[" + fieldsJson + "],\"extension\":" + jsonString(extension)
                + ",\"title\":" + jsonString(title) + "}";
    }

    private static String entitySearchPhase2(String entityName, String filtersJson,
                                             String orderByJson, int max, String title) {

        return "{\"operationType\":\"entitySearch\",\"entityName\":" + jsonString(entityName)
                + ",\"filters\":[" + filtersJson + "],\"orderBy\":[" + orderByJson + "]"
                + ",\"maxNumberOfResults\":" + max
                + ",\"title\":" + jsonString(title) + "}";
    }

    @Test
    void requestCallProducesAttributesStructure() {

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("call"));
        mockPhase2Responses(requestCallPhase2(
                "Send Email", "Notifications",
                "{\"value\":\"current.user.email\",\"valueType\":\"Email\","
                + "\"type\":\"Variable\",\"matchedInput\":\"recipient\"}",
                "Send Email Step"));

        Map<String, Object> result = runShape("Call Send Email with current.user.email");
        String generated = ResponseValidator.extractGeneratedResult(result);
        // CST_1050 always carries requestInputMapping and requestInputExpressions in attributes.
        assertTrue(generated.contains("requestInputMapping"),
                "Ask-a-System attributes must include requestInputMapping");
        assertTrue(generated.contains("requestInputExpressions"),
                "Ask-a-System attributes must include requestInputExpressions");
    }

    @Test
    void entityCreatePathReachesCompletion() {

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("create entity"));
        mockPhase2Responses(entityCreatePhase2(
                "Customer",
                "{\"name\":\"Name\",\"value\":\"Acme\",\"valueType\":\"Text\",\"type\":\"Constant\"}",
                "NetSuite", "Create Customer"));

        Map<String, Object> result = runShapeWithOptions("Create Customer entity",
                TestDataBuilder.options().withEntityNamedAndFields("Customer", "name:Text", "email:Email", "status:Text").build());
        StepJsonAssertions.on(ResponseValidator.extractGeneratedResult(result))
                .hasType(STEP_TYPE)
                .hasKey("attributes");
    }

    @Test
    void entitySearchPathReachesCompletion() {

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("search"));
        mockPhase2Responses(entitySearchPhase2(
                "Order",
                "{\"field\":\"status\",\"operator\":\"equals\",\"value\":\"Open\"}",
                "", 50, "Search Orders"));

        Map<String, Object> result = runShapeWithOptions("Search Order status=Open",
                TestDataBuilder.options().withEntityNamedAndFields("Order", "status:Text", "totalAmount:Number", "customerId:Text").build());
        String generated = ResponseValidator.extractGeneratedResult(result);
        StepJsonAssertions.on(generated).hasType(STEP_TYPE);
        assertNotNull(generated, "Generated step JSON must be non-null");
    }

    @Test
    void blankStepStructuralKeysPreserved() {

        // CST_1050's blank fixture carries invokeAsUser, sourceCode, useImplementation. The builder
        // must preserve all these keys (downstream UI / engine consumers read them).
        mockPhase1Responses(summaryResponse("F"), confirmedResponse("call"));
        mockPhase2Responses(requestCallPhase2("Get X", "Ext", "", "Get X"));

        Map<String, Object> result = runShape("Call Get X");
        String generated = ResponseValidator.extractGeneratedResult(result);
        for (String key : new String[]{"invokeAsUser", "sourceCode", "useImplementation", "translations"}) {
            assertTrue(generated.contains(key),
                    "Ask-a-System attributes must include " + key + " key");
        }
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    private Map<String, Object> runShape(String query) {

        // Seed common requests + Order entity. Real-mode tests in this class drive Phase 1 + 2
        // end-to-end and need the LLM to find the referenced request/entity in the workspace.
        String options = TestDataBuilder.options()
                .withRequestNamed("Get Customer", "CRM", "customerId:Text")
                .withRequestNamed("Send Email", "Notifications", "recipient:Email")
                .withRequestNamed("Health Check", "Monitoring")
                .withEntityNamedFieldsAndInvoker("Customer", "NetSuite",
                        "INV_test_netsuite_0001",
                        "name:Text", "email:Email", "status:Text")
                .withEntityNamedFieldsAndInvoker("Order", "NetSuite",
                        "INV_test_netsuite_0001",
                        "status:Text", "totalAmount:Number", "customerId:Text")
                .withCurrentVariable("cart", "Text")
                .withCurrentVariable("activeCustomer", "Text")
                .build();
        return runShapeWithOptions(query, options);
    }

    private Map<String, Object> runShapeWithOptions(String query, String options) {

        ExtensionResponse r = generateStepJSONJob(query, TestDataBuilder.conversation().build(),
                StepFixtures.blankStepJson(STEP_TYPE), STEP_TYPE, options, "");
        String jobId = ResponseValidator.extractJobId(r);
        app.krista.extensions.ai.studio_ai.stepGeneration.suite.simulator.UserSimulator chosen
                = isMockMode() ? new ScriptedUserSimulator("yes")
                : new app.krista.extensions.ai.studio_ai.stepGeneration.suite.simulator.HaikuUserSimulator(query);
        Map<String, Object> result = drainJob(jobId, chosen);
        ResponseValidator.assertStatusComplete(result);
        return result;
    }
}
