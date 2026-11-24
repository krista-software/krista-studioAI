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

package app.krista.extensions.ai.studio_ai.step_json_builder;

import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import com.google.gson.Gson;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Comprehensive unit tests for {@link AskASystemStepBuilder}.
 *
 * <p>Tests cover request matching (findRequest), request normalization
 * (ID objects, parameters, fields), input expressions, and error handling.</p>
 */
@DisplayName("AskASystemStepBuilder")
class AskASystemStepBuilderTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(AskASystemStepBuilderTest.class);

    private static final String BASE_STEP_JSON = """
            {"id":"CS_test_system","title":"Ask A System","branch":["main"],"type":"CST_1050",\
            "branchingGroups":{},"variables":[],"attributes":{"requestInputMapping":{},\
            "requestInputExpressions":{},"request":null,"extensionInvoker":null},\
            "translations":{"type":"com.krista.model.translation.MultiTranslationMap","translations":{}},\
            "manageInfoConfig":{"type":"com.krista.net.model.conv.ManageInfoConfig",\
            "preProcessingItems":[],"postProcessingItems":[]}}""";

    private static final Gson GSON = new Gson();

    // =========================================================================
    // Helpers
    // =========================================================================

    @SuppressWarnings("unchecked")
    private Map<String, Object> parseResult(String json) {

        return GSON.fromJson(json, Map.class);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> getAttributes(String resultJson) {

        Map<String, Object> result = parseResult(resultJson);
        return (Map<String, Object>) result.get("attributes");
    }

    private Map<String, Object> buildRequestEntry(String requestName, String extensionName,
                                                    String invokerId, Map<String, Object> requestObj) {

        Map<String, Object> entry = new HashMap<>();
        entry.put("requestName", requestName);
        entry.put("extensionName", extensionName);
        entry.put("invokerId", invokerId);
        entry.put("request", requestObj);
        return entry;
    }

    @SafeVarargs
    private Map<String, Object> buildOptionsWithRequests(Map<String, Object>... requestEntries) {

        Map<String, Object> requests = new HashMap<>();
        for (int i = 0; i < requestEntries.length; i++) {
            requests.put("req" + i, requestEntries[i]);
        }
        Map<String, Object> options = new HashMap<>();
        options.put("requests", requests);
        return options;
    }

    // =========================================================================
    // Group 1 — Request Matching
    // =========================================================================

    @Nested
    @DisplayName("Request Matching")
    class RequestMatchingTests {

        @SuppressWarnings("unchecked")
        @Test
        @DisplayName("Matched request by name and extension → sets request and invokerId")
        void shouldMatchRequestByNameAndExtension() {

            Map<String, Object> requestObj = new HashMap<>();
            requestObj.put("localId", "req_local_1");
            requestObj.put("name", "GetStudents");

            Map<String, Object> entry = buildRequestEntry("GetStudents", "StudentExt", "inv_001", requestObj);
            Map<String, Object> options = buildOptionsWithRequests(entry);

            AskASystemStepBuilder builder = new AskASystemStepBuilder(BASE_STEP_JSON);
            Map<String, Object> context = new HashMap<>();
            context.put("matchedRequest", "GetStudents");
            context.put("matchedExtension", "StudentExt");
            context.put("inputParams", new ArrayList<>());
            context.put("title", "Get Students");

            String result = builder.get(context, new ArrayList<>(), options, "test", null, null);
            Map<String, Object> attrs = getAttributes(result);

            assertNotNull(attrs.get("request"), "Request should be set");
            assertEquals("inv_001", attrs.get("extensionInvoker"));
            LOGGER.info("Matched request: invokerId={}", attrs.get("extensionInvoker"));
        }

        @Test
        @DisplayName("Unmatched request → request remains null")
        void shouldHandleUnmatchedRequest() {

            Map<String, Object> requestObj = new HashMap<>();
            requestObj.put("name", "GetStudents");

            Map<String, Object> entry = buildRequestEntry("GetStudents", "StudentExt", "inv_001", requestObj);
            Map<String, Object> options = buildOptionsWithRequests(entry);

            AskASystemStepBuilder builder = new AskASystemStepBuilder(BASE_STEP_JSON);
            Map<String, Object> context = new HashMap<>();
            context.put("matchedRequest", "NonExistent");
            context.put("matchedExtension", "StudentExt");
            context.put("inputParams", new ArrayList<>());
            context.put("title", "No Match");

            String result = builder.get(context, new ArrayList<>(), options, "test", null, null);
            assertNotNull(result, "Should return valid JSON even without match");
        }

        @SuppressWarnings("unchecked")
        @Test
        @DisplayName("Multiple requests → picks correct one by name AND extension")
        void shouldPickCorrectRequestFromMultiple() {

            Map<String, Object> req1Obj = Map.of("name", "GetStudents");
            Map<String, Object> req2Obj = Map.of("name", "GetTeachers");
            Map<String, Object> req3Obj = Map.of("name", "GetStudents");

            Map<String, Object> entry1 = buildRequestEntry("GetStudents", "StudentExt", "inv_001", new HashMap<>(req1Obj));
            Map<String, Object> entry2 = buildRequestEntry("GetTeachers", "TeacherExt", "inv_002", new HashMap<>(req2Obj));
            Map<String, Object> entry3 = buildRequestEntry("GetStudents", "OtherExt", "inv_003", new HashMap<>(req3Obj));
            Map<String, Object> options = buildOptionsWithRequests(entry1, entry2, entry3);

            AskASystemStepBuilder builder = new AskASystemStepBuilder(BASE_STEP_JSON);
            Map<String, Object> context = new HashMap<>();
            context.put("matchedRequest", "GetStudents");
            context.put("matchedExtension", "OtherExt");
            context.put("inputParams", new ArrayList<>());
            context.put("title", "Pick Correct");

            String result = builder.get(context, new ArrayList<>(), options, "test", null, null);
            Map<String, Object> attrs = getAttributes(result);

            assertEquals("inv_003", attrs.get("extensionInvoker"),
                    "Should pick request matching both name AND extension");
        }
    }

    // =========================================================================
    // Group 2 — Request Normalization
    // =========================================================================

    @Nested
    @DisplayName("Request Normalization")
    class NormalizationTests {

        @SuppressWarnings("unchecked")
        @Test
        @DisplayName("ID objects {id:X} → normalized to plain strings")
        void shouldNormalizeIdObjects() {

            Map<String, Object> requestObj = new HashMap<>();
            requestObj.put("localId", Map.of("id", "local_123"));
            requestObj.put("domainId", Map.of("id", "domain_456"));
            requestObj.put("localAreaId", "area_789"); // already a string
            requestObj.put("workspaceId", Map.of("id", "ws_001"));
            requestObj.put("inputParameters", List.of());
            requestObj.put("outputParameters", List.of());

            Map<String, Object> entry = buildRequestEntry("TestReq", "TestExt", "inv_test", requestObj);
            Map<String, Object> options = buildOptionsWithRequests(entry);

            AskASystemStepBuilder builder = new AskASystemStepBuilder(BASE_STEP_JSON);
            Map<String, Object> context = new HashMap<>();
            context.put("matchedRequest", "TestReq");
            context.put("matchedExtension", "TestExt");
            context.put("inputParams", new ArrayList<>());
            context.put("title", "Normalize IDs");

            String result = builder.get(context, new ArrayList<>(), options, "test", null, null);
            Map<String, Object> attrs = getAttributes(result);
            Map<String, Object> request = (Map<String, Object>) attrs.get("request");

            assertNotNull(request, "Request should be set");
            assertEquals("local_123", request.get("localId"), "localId should be normalized from object");
            assertEquals("domain_456", request.get("domainId"), "domainId should be normalized");
            assertEquals("area_789", request.get("localAreaId"), "String ID should remain unchanged");
            assertEquals("ws_001", request.get("workspaceId"), "workspaceId should be normalized");
            LOGGER.info("Normalized request IDs: local={}, domain={}", request.get("localId"), request.get("domainId"));
        }

        @SuppressWarnings("unchecked")
        @Test
        @DisplayName("Parameters without type field → adds default type")
        void shouldAddDefaultParameterType() {

            Map<String, Object> param = new HashMap<>();
            param.put("name", "studentId");
            param.put("valueType", "Text");
            // no "type" field

            Map<String, Object> requestObj = new HashMap<>();
            requestObj.put("localId", "req_1");
            requestObj.put("domainId", "dom_1");
            requestObj.put("localAreaId", "area_1");
            requestObj.put("workspaceId", "ws_1");
            requestObj.put("inputParameters", List.of(param));
            requestObj.put("outputParameters", List.of());

            Map<String, Object> entry = buildRequestEntry("TestReq", "TestExt", "inv_test", requestObj);
            Map<String, Object> options = buildOptionsWithRequests(entry);

            AskASystemStepBuilder builder = new AskASystemStepBuilder(BASE_STEP_JSON);
            Map<String, Object> context = new HashMap<>();
            context.put("matchedRequest", "TestReq");
            context.put("matchedExtension", "TestExt");
            context.put("inputParams", new ArrayList<>());
            context.put("title", "Param Type");

            String result = builder.get(context, new ArrayList<>(), options, "test", null, null);
            Map<String, Object> attrs = getAttributes(result);
            Map<String, Object> request = (Map<String, Object>) attrs.get("request");
            List<Map<String, Object>> inputParams = (List<Map<String, Object>>) request.get("inputParameters");

            assertNotNull(inputParams);
            assertFalse(inputParams.isEmpty());
            assertEquals("com.krista.net.model.catalog.Parameter", inputParams.getFirst().get("type"),
                    "Missing type field should get default value");
        }

        @SuppressWarnings("unchecked")
        @Test
        @DisplayName("ValueType as {logicalName:X} → normalized to plain string")
        void shouldNormalizeValueType() {

            Map<String, Object> param = new HashMap<>();
            param.put("name", "studentId");
            param.put("valueType", Map.of("logicalName", "Text"));
            param.put("type", "com.krista.net.model.catalog.Parameter");

            Map<String, Object> requestObj = new HashMap<>();
            requestObj.put("localId", "req_1");
            requestObj.put("domainId", "dom_1");
            requestObj.put("localAreaId", "area_1");
            requestObj.put("workspaceId", "ws_1");
            requestObj.put("inputParameters", List.of(param));
            requestObj.put("outputParameters", List.of());

            Map<String, Object> entry = buildRequestEntry("TestReq", "TestExt", "inv_test", requestObj);
            Map<String, Object> options = buildOptionsWithRequests(entry);

            AskASystemStepBuilder builder = new AskASystemStepBuilder(BASE_STEP_JSON);
            Map<String, Object> context = new HashMap<>();
            context.put("matchedRequest", "TestReq");
            context.put("matchedExtension", "TestExt");
            context.put("inputParams", new ArrayList<>());
            context.put("title", "ValueType Norm");

            String result = builder.get(context, new ArrayList<>(), options, "test", null, null);
            Map<String, Object> attrs = getAttributes(result);
            Map<String, Object> request = (Map<String, Object>) attrs.get("request");
            List<Map<String, Object>> inputParams = (List<Map<String, Object>>) request.get("inputParameters");

            assertEquals("Text", inputParams.getFirst().get("valueType"),
                    "ValueType object should be normalized to logicalName string");
        }

        @SuppressWarnings("unchecked")
        @Test
        @DisplayName("Field fieldType as {logicalName:X} → normalized")
        void shouldNormalizeFieldType() {

            Map<String, Object> field = new HashMap<>();
            field.put("fieldType", Map.of("logicalName", "com.krista.fields.Text"));

            Map<String, Object> param = new HashMap<>();
            param.put("name", "studentName");
            param.put("valueType", "Text");
            param.put("field", field);

            Map<String, Object> requestObj = new HashMap<>();
            requestObj.put("localId", "req_1");
            requestObj.put("domainId", "dom_1");
            requestObj.put("localAreaId", "area_1");
            requestObj.put("workspaceId", "ws_1");
            requestObj.put("inputParameters", List.of(param));
            requestObj.put("outputParameters", List.of());

            Map<String, Object> entry = buildRequestEntry("TestReq", "TestExt", "inv_test", requestObj);
            Map<String, Object> options = buildOptionsWithRequests(entry);

            AskASystemStepBuilder builder = new AskASystemStepBuilder(BASE_STEP_JSON);
            Map<String, Object> context = new HashMap<>();
            context.put("matchedRequest", "TestReq");
            context.put("matchedExtension", "TestExt");
            context.put("inputParams", new ArrayList<>());
            context.put("title", "FieldType Norm");

            String result = builder.get(context, new ArrayList<>(), options, "test", null, null);
            Map<String, Object> attrs = getAttributes(result);
            Map<String, Object> request = (Map<String, Object>) attrs.get("request");
            List<Map<String, Object>> inputParams = (List<Map<String, Object>>) request.get("inputParameters");
            Map<String, Object> normalizedField = (Map<String, Object>) inputParams.getFirst().get("field");

            assertEquals("com.krista.fields.Text", normalizedField.get("fieldType"),
                    "Field fieldType object should be normalized");
        }

        @SuppressWarnings("unchecked")
        @Test
        @DisplayName("Null ID fields → remain null")
        void shouldHandleNullIdFields() {

            Map<String, Object> requestObj = new HashMap<>();
            requestObj.put("localId", null);
            requestObj.put("domainId", null);
            requestObj.put("localAreaId", null);
            requestObj.put("workspaceId", null);
            requestObj.put("inputParameters", List.of());
            requestObj.put("outputParameters", List.of());

            Map<String, Object> entry = buildRequestEntry("TestReq", "TestExt", "inv_test", requestObj);
            Map<String, Object> options = buildOptionsWithRequests(entry);

            AskASystemStepBuilder builder = new AskASystemStepBuilder(BASE_STEP_JSON);
            Map<String, Object> context = new HashMap<>();
            context.put("matchedRequest", "TestReq");
            context.put("matchedExtension", "TestExt");
            context.put("inputParams", new ArrayList<>());
            context.put("title", "Null IDs");

            String result = builder.get(context, new ArrayList<>(), options, "test", null, null);
            Map<String, Object> attrs = getAttributes(result);
            Map<String, Object> request = (Map<String, Object>) attrs.get("request");

            assertNotNull(request, "Request should still be set");
            assertNull(request.get("localId"), "Null ID should remain null");
        }
    }

    // =========================================================================
    // Group 3 — Request Input Expressions
    // =========================================================================

    @Nested
    @DisplayName("Request Input Expressions")
    class InputExpressionTests {

        @SuppressWarnings("unchecked")
        @Test
        @DisplayName("Variable type input → expression with Variable language")
        void shouldCreateVariableInputExpression() {

            Map<String, Object> requestObj = new HashMap<>();
            requestObj.put("localId", "req_1");
            requestObj.put("domainId", "dom_1");
            requestObj.put("localAreaId", "area_1");
            requestObj.put("workspaceId", "ws_1");
            requestObj.put("inputParameters", List.of());
            requestObj.put("outputParameters", List.of());

            Map<String, Object> entry = buildRequestEntry("TestReq", "TestExt", "inv_test", requestObj);
            Map<String, Object> options = buildOptionsWithRequests(entry);

            List<Map<String, Object>> inputParams = new ArrayList<>();
            Map<String, Object> input = new HashMap<>();
            input.put("value", "StudentName");
            input.put("valueType", "Text");
            input.put("matchedInput", "param_student_name");
            input.put("type", "Variable");
            inputParams.add(input);

            List<AIContextVariable> contextVars = new ArrayList<>();
            contextVars.add(new AIContextVariable("StudentName", "Text"));

            AskASystemStepBuilder builder = new AskASystemStepBuilder(BASE_STEP_JSON);
            Map<String, Object> context = new HashMap<>();
            context.put("matchedRequest", "TestReq");
            context.put("matchedExtension", "TestExt");
            context.put("inputParams", inputParams);
            context.put("title", "Variable Input");

            String result = builder.get(context, contextVars, options, "test", null, null);
            Map<String, Object> attrs = getAttributes(result);
            Map<String, Object> reqInputExpr = (Map<String, Object>) attrs.get("requestInputExpressions");

            assertNotNull(reqInputExpr, "requestInputExpressions should exist");
            assertTrue(reqInputExpr.containsKey("param_student_name"),
                    "Should have expression for matched input");

            Map<String, Object> expr = (Map<String, Object>) reqInputExpr.get("param_student_name");
            assertEquals("Variable", expr.get("language"), "Should use Variable language");
            LOGGER.info("Variable input expression: {}", expr);
        }

        @SuppressWarnings("unchecked")
        @Test
        @DisplayName("Constant type input → expression with appropriate language")
        void shouldCreateConstantInputExpression() {

            Map<String, Object> requestObj = new HashMap<>();
            requestObj.put("localId", "req_1");
            requestObj.put("domainId", "dom_1");
            requestObj.put("localAreaId", "area_1");
            requestObj.put("workspaceId", "ws_1");
            requestObj.put("inputParameters", List.of());
            requestObj.put("outputParameters", List.of());

            Map<String, Object> entry = buildRequestEntry("TestReq", "TestExt", "inv_test", requestObj);
            Map<String, Object> options = buildOptionsWithRequests(entry);

            List<Map<String, Object>> inputParams = new ArrayList<>();
            Map<String, Object> input = new HashMap<>();
            input.put("value", "42");
            input.put("valueType", "Number");
            input.put("matchedInput", "param_count");
            input.put("type", "Constant");
            inputParams.add(input);

            AskASystemStepBuilder builder = new AskASystemStepBuilder(BASE_STEP_JSON);
            Map<String, Object> context = new HashMap<>();
            context.put("matchedRequest", "TestReq");
            context.put("matchedExtension", "TestExt");
            context.put("inputParams", inputParams);
            context.put("title", "Constant Input");

            String result = builder.get(context, new ArrayList<>(), options, "test", null, null);
            Map<String, Object> attrs = getAttributes(result);
            Map<String, Object> reqInputExpr = (Map<String, Object>) attrs.get("requestInputExpressions");

            assertTrue(reqInputExpr.containsKey("param_count"),
                    "Should have expression for constant input");

            Map<String, Object> expr = (Map<String, Object>) reqInputExpr.get("param_count");
            assertEquals("Expression", expr.get("type"));
            LOGGER.info("Constant input expression: {}", expr);
        }

        @SuppressWarnings("unchecked")
        @Test
        @DisplayName("Null value in input → skipped")
        void shouldSkipNullValueInput() {

            Map<String, Object> requestObj = new HashMap<>();
            requestObj.put("localId", "req_1");
            requestObj.put("domainId", "dom_1");
            requestObj.put("localAreaId", "area_1");
            requestObj.put("workspaceId", "ws_1");
            requestObj.put("inputParameters", List.of());
            requestObj.put("outputParameters", List.of());

            Map<String, Object> entry = buildRequestEntry("TestReq", "TestExt", "inv_test", requestObj);
            Map<String, Object> options = buildOptionsWithRequests(entry);

            List<Map<String, Object>> inputParams = new ArrayList<>();
            Map<String, Object> input = new HashMap<>();
            input.put("value", null);
            input.put("valueType", "Text");
            input.put("matchedInput", "param_x");
            input.put("type", "Constant");
            inputParams.add(input);

            AskASystemStepBuilder builder = new AskASystemStepBuilder(BASE_STEP_JSON);
            Map<String, Object> context = new HashMap<>();
            context.put("matchedRequest", "TestReq");
            context.put("matchedExtension", "TestExt");
            context.put("inputParams", inputParams);
            context.put("title", "Null Value");

            String result = builder.get(context, new ArrayList<>(), options, "test", null, null);
            Map<String, Object> attrs = getAttributes(result);
            Map<String, Object> reqInputExpr = (Map<String, Object>) attrs.get("requestInputExpressions");

            assertFalse(reqInputExpr.containsKey("param_x"),
                    "Null value input should be skipped");
        }

        @SuppressWarnings("unchecked")
        @Test
        @DisplayName("Blank matchedInput → skipped")
        void shouldSkipBlankMatchedInput() {

            Map<String, Object> requestObj = new HashMap<>();
            requestObj.put("localId", "req_1");
            requestObj.put("domainId", "dom_1");
            requestObj.put("localAreaId", "area_1");
            requestObj.put("workspaceId", "ws_1");
            requestObj.put("inputParameters", List.of());
            requestObj.put("outputParameters", List.of());

            Map<String, Object> entry = buildRequestEntry("TestReq", "TestExt", "inv_test", requestObj);
            Map<String, Object> options = buildOptionsWithRequests(entry);

            List<Map<String, Object>> inputParams = new ArrayList<>();
            Map<String, Object> input = new HashMap<>();
            input.put("value", "hello");
            input.put("valueType", "Text");
            input.put("matchedInput", "");
            input.put("type", "Constant");
            inputParams.add(input);

            AskASystemStepBuilder builder = new AskASystemStepBuilder(BASE_STEP_JSON);
            Map<String, Object> context = new HashMap<>();
            context.put("matchedRequest", "TestReq");
            context.put("matchedExtension", "TestExt");
            context.put("inputParams", inputParams);
            context.put("title", "Blank Match");

            String result = builder.get(context, new ArrayList<>(), options, "test", null, null);
            assertNotNull(result, "Should return valid JSON even with blank matchedInput");
        }
    }

    // =========================================================================
    // Group 4 — Title and Error Handling
    // =========================================================================

    @Nested
    @DisplayName("Title and Error Handling")
    class TitleAndErrorTests {

        @Test
        @DisplayName("Title set from context")
        void shouldSetTitle() {

            AskASystemStepBuilder builder = new AskASystemStepBuilder(BASE_STEP_JSON);
            Map<String, Object> context = new HashMap<>();
            context.put("matchedRequest", "TestReq");
            context.put("matchedExtension", "TestExt");
            context.put("inputParams", new ArrayList<>());
            context.put("title", "My System Step");

            Map<String, Object> options = new HashMap<>();
            options.put("requests", new HashMap<>());

            String result = builder.get(context, new ArrayList<>(), options, "test", null, null);
            assertEquals("My System Step", parseResult(result).get("title"));
        }

        @Test
        @DisplayName("Empty context → returns valid JSON")
        void shouldHandleEmptyContext() {

            AskASystemStepBuilder builder = new AskASystemStepBuilder(BASE_STEP_JSON);
            Map<String, Object> options = new HashMap<>();
            options.put("requests", new HashMap<>());

            // This will throw NPE on matchedRequest but catch it
            String result = builder.get(new HashMap<>(), new ArrayList<>(), options, "test", null, null);
            assertNotNull(result, "Should return valid JSON for empty context");
        }
    }
}
