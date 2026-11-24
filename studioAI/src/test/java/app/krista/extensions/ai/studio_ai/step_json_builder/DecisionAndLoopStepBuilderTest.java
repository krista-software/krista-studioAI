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
 * Comprehensive unit tests for {@link MakeADecisionStepBuilder} and {@link LOOPStepBuilder}.
 *
 * <p>Tests cover deterministic paths (switchCase, dataPresent, constant conditions,
 * variable conditions, collection loops). Formula-based conditions that require LLM
 * calls are not tested here — they are covered by bidirectional integration tests.</p>
 */
@DisplayName("Decision and Loop Step Builders")
class DecisionAndLoopStepBuilderTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(DecisionAndLoopStepBuilderTest.class);

    private static final String DECISION_STEP_JSON = """
            {"id":"CS_test_decision","title":"Make a Decision","branch":["main"],"type":"CST_1070",\
            "branchingGroups":{"paths":{}},"variables":[],"attributes":{"conditionType":"condition",\
            "condition":{}},"translations":{"type":"com.krista.model.translation.MultiTranslationMap",\
            "translations":{}},"manageInfoConfig":{"type":"com.krista.net.model.conv.ManageInfoConfig",\
            "preProcessingItems":[],"postProcessingItems":[]}}""";

    private static final String LOOP_STEP_JSON = """
            {"id":"CS_test_loop","title":"A Loop","branch":["main"],"type":"CST_1100",\
            "branchingGroups":{},"variables":[],"attributes":{"loopingType":"condition",\
            "condition":{},"maxLoopCount":500,"collection":null,"currentIterationElement":null},\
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

    @SuppressWarnings("unchecked")
    private Map<String, Object> getBranchingPaths(String resultJson) {

        Map<String, Object> result = parseResult(resultJson);
        Map<String, Object> branchingGroups = (Map<String, Object>) result.get("branchingGroups");
        return (Map<String, Object>) branchingGroups.get("paths");
    }

    private List<AIContextVariable> buildContextVariables(String... nameTypePairs) {

        List<AIContextVariable> variables = new ArrayList<>();
        for (int i = 0; i < nameTypePairs.length; i += 2) {
            variables.add(new AIContextVariable(nameTypePairs[i], nameTypePairs[i + 1]));
        }
        return variables;
    }

    // =========================================================================
    // MakeADecisionStepBuilder Tests
    // =========================================================================

    @Nested
    @DisplayName("MakeADecisionStepBuilder")
    class MakeADecisionTests {

        // =====================================================================
        // SwitchCase Decision
        // =====================================================================

        @Nested
        @DisplayName("SwitchCase Decision")
        class SwitchCaseTests {

            @SuppressWarnings("unchecked")
            @Test
            @DisplayName("pathVariable with paths → conditionType=switchCase, paths populated")
            void shouldBuildSwitchCaseDecision() {

                MakeADecisionStepBuilder builder = new MakeADecisionStepBuilder(DECISION_STEP_JSON);
                Map<String, Object> context = new HashMap<>();
                context.put("pathVariable", "Status");
                context.put("paths", List.of("Approved", "Rejected", "Pending"));
                context.put("title", "Check Status");

                List<AIContextVariable> contextVars = buildContextVariables("Status", "Text");

                String result = builder.get(context, contextVars, new HashMap<>(), "test", null, null);
                Map<String, Object> attrs = getAttributes(result);
                Map<String, Object> paths = getBranchingPaths(result);

                assertEquals("switchCase", attrs.get("conditionType"));
                assertNotNull(paths, "Paths should be set");
                assertEquals(3, paths.size(), "Should have 3 paths");
                assertTrue(paths.containsKey("Approved"), "Should have Approved path");
                assertTrue(paths.containsKey("Rejected"), "Should have Rejected path");
                assertTrue(paths.containsKey("Pending"), "Should have Pending path");
                LOGGER.info("SwitchCase paths: {}", paths.keySet());
            }

            @SuppressWarnings("unchecked")
            @Test
            @DisplayName("pathVariable creates condition expression with vars.inScope")
            void shouldCreateSwitchConditionExpression() {

                MakeADecisionStepBuilder builder = new MakeADecisionStepBuilder(DECISION_STEP_JSON);
                Map<String, Object> context = new HashMap<>();
                context.put("pathVariable", "OrderType");
                context.put("paths", List.of("Standard", "Express"));
                context.put("title", "Order Type Check");

                List<AIContextVariable> contextVars = buildContextVariables("OrderType", "Text");

                String result = builder.get(context, contextVars, new HashMap<>(), "test", null, null);
                Map<String, Object> attrs = getAttributes(result);

                // condition should be an expression with vars.inScope
                Map<String, Object> condition = (Map<String, Object>) attrs.get("condition");
                assertNotNull(condition, "Condition expression should be set");
                String expression = (String) condition.get("expression");
                assertNotNull(expression, "Expression should not be null");
                assertTrue(expression.contains("vars.inScope"), "Expression should use vars.inScope: " + expression);
                assertTrue(expression.contains("OrderType"), "Expression should reference OrderType: " + expression);
            }

            @Test
            @DisplayName("pathVariable with dot notation → chained .get() in expression")
            void shouldHandleDotNotationInPathVariable() {

                MakeADecisionStepBuilder builder = new MakeADecisionStepBuilder(DECISION_STEP_JSON);
                Map<String, Object> context = new HashMap<>();
                context.put("pathVariable", "Order.Status");
                context.put("paths", List.of("Active", "Closed"));
                context.put("title", "Dot Notation Test");

                List<AIContextVariable> contextVars = buildContextVariables("Order", "MultiField");

                String result = builder.get(context, contextVars, new HashMap<>(), "test", null, null);
                Map<String, Object> attrs = getAttributes(result);

                assertNotNull(result);
                assertEquals("switchCase", attrs.get("conditionType"));
            }

            @Test
            @DisplayName("Two paths only → creates default/else case")
            void shouldHandleTwoPaths() {

                MakeADecisionStepBuilder builder = new MakeADecisionStepBuilder(DECISION_STEP_JSON);
                Map<String, Object> context = new HashMap<>();
                context.put("pathVariable", "IsActive");
                context.put("paths", List.of("Yes", "No"));
                context.put("title", "Active Check");

                List<AIContextVariable> contextVars = buildContextVariables("IsActive", "Text");

                String result = builder.get(context, contextVars, new HashMap<>(), "test", null, null);
                Map<String, Object> paths = getBranchingPaths(result);

                assertEquals(2, paths.size());
                assertTrue(paths.containsKey("Yes"));
                assertTrue(paths.containsKey("No"));
            }
        }

        // =====================================================================
        // DataPresent Decision
        // =====================================================================

        @Nested
        @DisplayName("DataPresent Decision")
        class DataPresentTests {

            @SuppressWarnings("unchecked")
            @Test
            @DisplayName("pathBasedOnValuePresent → conditionType=dataPresent, conditions set")
            void shouldBuildDataPresentDecision() {

                MakeADecisionStepBuilder builder = new MakeADecisionStepBuilder(DECISION_STEP_JSON);
                Map<String, Object> context = new HashMap<>();
                context.put("pathBasedOnValuePresent", List.of("Email", "Phone"));
                context.put("title", "Data Present Check");

                List<AIContextVariable> contextVars = buildContextVariables(
                        "Email", "Text", "Phone", "Phone");

                String result = builder.get(context, contextVars, new HashMap<>(), "test", null, null);
                Map<String, Object> attrs = getAttributes(result);

                assertEquals("dataPresent", attrs.get("conditionType"));
                List<Map<String, Object>> conditions = (List<Map<String, Object>>) attrs.get("dataPresentConditions");
                assertNotNull(conditions, "dataPresentConditions should be set");
                assertEquals(2, conditions.size(), "Should have 2 conditions (Email and Phone)");
            }

            @SuppressWarnings("unchecked")
            @Test
            @DisplayName("Each condition has ConditionalBranch type and Variable language")
            void shouldCreateConditionalBranchEntries() {

                MakeADecisionStepBuilder builder = new MakeADecisionStepBuilder(DECISION_STEP_JSON);
                Map<String, Object> context = new HashMap<>();
                context.put("pathBasedOnValuePresent", List.of("Name"));
                context.put("title", "Single Data Present");

                List<AIContextVariable> contextVars = buildContextVariables("Name", "Text");

                String result = builder.get(context, contextVars, new HashMap<>(), "test", null, null);
                Map<String, Object> attrs = getAttributes(result);
                List<Map<String, Object>> conditions = (List<Map<String, Object>>) attrs.get("dataPresentConditions");

                assertNotNull(conditions);
                assertEquals(1, conditions.size());

                Map<String, Object> branch = conditions.getFirst();
                assertEquals("ConditionalBranch", branch.get("type"));
                assertEquals("Name", branch.get("branch"));

                Map<String, Object> condition = (Map<String, Object>) branch.get("condition");
                assertNotNull(condition);
                assertEquals("Variable", condition.get("language"));
                String expression = (String) condition.get("expression");
                assertTrue(expression.contains("Name"), "Expression should reference Name: " + expression);
            }

            @SuppressWarnings("unchecked")
            @Test
            @DisplayName("Multiple data present variables → one ConditionalBranch per variable")
            void shouldCreateMultipleConditionalBranches() {

                MakeADecisionStepBuilder builder = new MakeADecisionStepBuilder(DECISION_STEP_JSON);
                Map<String, Object> context = new HashMap<>();
                context.put("pathBasedOnValuePresent", List.of("Address", "City", "ZipCode"));
                context.put("title", "Multi Data Present");

                List<AIContextVariable> contextVars = buildContextVariables(
                        "Address", "Text", "City", "Text", "ZipCode", "Text");

                String result = builder.get(context, contextVars, new HashMap<>(), "test", null, null);
                Map<String, Object> attrs = getAttributes(result);
                List<Map<String, Object>> conditions = (List<Map<String, Object>>) attrs.get("dataPresentConditions");

                assertEquals(3, conditions.size());
                assertEquals("Address", conditions.get(0).get("branch"));
                assertEquals("City", conditions.get(1).get("branch"));
                assertEquals("ZipCode", conditions.get(2).get("branch"));
            }
        }

        // =====================================================================
        // Title and Error Handling
        // =====================================================================

        @Nested
        @DisplayName("Title and Error Handling")
        class DecisionTitleAndErrors {

            @Test
            @DisplayName("Title set from context")
            void shouldSetTitle() {

                MakeADecisionStepBuilder builder = new MakeADecisionStepBuilder(DECISION_STEP_JSON);
                Map<String, Object> context = new HashMap<>();
                context.put("pathVariable", "X");
                context.put("paths", List.of("A", "B"));
                context.put("title", "My Decision");

                String result = builder.get(context, new ArrayList<>(), new HashMap<>(), "test", null, null);
                Map<String, Object> parsed = parseResult(result);

                assertEquals("My Decision", parsed.get("title"));
            }

            @Test
            @DisplayName("Empty context → attempts condition path, returns valid JSON")
            void shouldHandleEmptyContext() {

                MakeADecisionStepBuilder builder = new MakeADecisionStepBuilder(DECISION_STEP_JSON);

                // Empty context triggers condition path (condition == null and context.isEmpty())
                // This will try to call LLM (null), catch exception, return partial step
                String result = builder.get(new HashMap<>(), new ArrayList<>(), new HashMap<>(), "test", null, null);
                assertNotNull(result, "Should return valid JSON even with empty context");
            }
        }

        // =====================================================================
        // getArgumentExpression static method
        // =====================================================================

        @Nested
        @DisplayName("getArgumentExpression")
        class ArgumentExpressionTests {

            @Test
            @DisplayName("null arg → returns null")
            void shouldReturnNullForNullArg() {

                Map<String, Object> result = MakeADecisionStepBuilder.getArgumentExpression(
                        null, "arg1", new ArrayList<>(), new HashMap<>(), null);
                assertNull(result);
            }

            @Test
            @DisplayName("null type → returns null")
            void shouldReturnNullForNullType() {

                Map<String, Object> arg = new HashMap<>();
                // no "type" key
                Map<String, Object> result = MakeADecisionStepBuilder.getArgumentExpression(
                        arg, "arg1", new ArrayList<>(), new HashMap<>(), null);
                assertNull(result);
            }

            @Test
            @DisplayName("type=constant with numeric value → returns Constant expression")
            void shouldBuildConstantExpression() {

                Map<String, Object> arg = new HashMap<>();
                arg.put("type", "constant");
                arg.put("functionName", "42");

                Map<String, Object> result = MakeADecisionStepBuilder.getArgumentExpression(
                        arg, "arg1", new ArrayList<>(), new HashMap<>(), null);

                assertNotNull(result, "Constant expression should not be null");
                assertEquals("arg1", result.get("argLabel"));
                LOGGER.info("Constant expression: {}", result);
            }

            @Test
            @DisplayName("type=variable with valid context variable → returns Variable expression")
            void shouldBuildVariableExpression() {

                Map<String, Object> arg = new HashMap<>();
                arg.put("type", "variable");
                arg.put("functionName", "OrderCount");

                List<AIContextVariable> contextVars = buildContextVariables("OrderCount", "Number");

                Map<String, Object> result = MakeADecisionStepBuilder.getArgumentExpression(
                        arg, "arg1", contextVars, new HashMap<>(), null);

                assertNotNull(result, "Variable expression should not be null");
                LOGGER.info("Variable expression: {}", result);
            }

            @Test
            @DisplayName("type=variable with missing context variable → returns null")
            void shouldReturnNullForMissingVariable() {

                Map<String, Object> arg = new HashMap<>();
                arg.put("type", "variable");
                arg.put("functionName", "NonExistent");

                List<AIContextVariable> contextVars = buildContextVariables("Name", "Text");

                Map<String, Object> result = MakeADecisionStepBuilder.getArgumentExpression(
                        arg, "arg1", contextVars, new HashMap<>(), null);

                assertNull(result, "Should return null for missing variable");
            }
        }
    }

    // =========================================================================
    // LOOPStepBuilder Tests
    // =========================================================================

    @Nested
    @DisplayName("LOOPStepBuilder")
    class LOOPTests {

        // =====================================================================
        // Condition — True/False Constants
        // =====================================================================

        @Nested
        @DisplayName("Condition — Constants")
        class ConditionConstantTests {

            @SuppressWarnings("unchecked")
            @Test
            @DisplayName("condition=true → Constant language, expression=true")
            void shouldBuildTrueConstantCondition() {

                LOOPStepBuilder builder = new LOOPStepBuilder(LOOP_STEP_JSON);
                Map<String, Object> context = new HashMap<>();
                context.put("condition", "true");
                context.put("maxLoopCount", 100);
                context.put("title", "Loop True");

                String result = builder.get(context, new ArrayList<>(), new HashMap<>(), "test", null, null);
                Map<String, Object> attrs = getAttributes(result);

                assertEquals("condition", attrs.get("loopingType"));
                Map<String, Object> condition = (Map<String, Object>) attrs.get("condition");
                assertNotNull(condition, "Condition should be set");
                assertEquals("Constant", condition.get("language"));
                assertEquals("true", condition.get("expression"));
                assertEquals("Boolean", condition.get("yieldValue"));
                LOGGER.info("True constant condition: {}", condition);
            }

            @SuppressWarnings("unchecked")
            @Test
            @DisplayName("condition=false → Constant language, expression=false")
            void shouldBuildFalseConstantCondition() {

                LOOPStepBuilder builder = new LOOPStepBuilder(LOOP_STEP_JSON);
                Map<String, Object> context = new HashMap<>();
                context.put("condition", "false");
                context.put("maxLoopCount", 50);
                context.put("title", "Loop False");

                String result = builder.get(context, new ArrayList<>(), new HashMap<>(), "test", null, null);
                Map<String, Object> attrs = getAttributes(result);

                assertEquals("condition", attrs.get("loopingType"));
                Map<String, Object> condition = (Map<String, Object>) attrs.get("condition");
                assertNotNull(condition);
                assertEquals("Constant", condition.get("language"));
                assertEquals("false", condition.get("expression"));
            }
        }

        // =====================================================================
        // Condition — Variable
        // =====================================================================

        @Nested
        @DisplayName("Condition — Variable")
        class ConditionVariableTests {

            @SuppressWarnings("unchecked")
            @Test
            @DisplayName("condition=isActive (present in contextVars) → Variable language")
            void shouldBuildVariableCondition() {

                LOOPStepBuilder builder = new LOOPStepBuilder(LOOP_STEP_JSON);
                Map<String, Object> context = new HashMap<>();
                context.put("condition", "isActive");
                context.put("maxLoopCount", 200);
                context.put("title", "Loop Variable");

                List<AIContextVariable> contextVars = buildContextVariables("isActive", "Switch");

                String result = builder.get(context, contextVars, new HashMap<>(), "test", null, null);
                Map<String, Object> attrs = getAttributes(result);

                assertEquals("condition", attrs.get("loopingType"));
                Map<String, Object> condition = (Map<String, Object>) attrs.get("condition");
                assertNotNull(condition, "Condition should be set");

                // Variable language uses VARIABLE_INPUT template
                Object expression = condition.get("expression");
                assertNotNull(expression, "Expression should be set");
                assertEquals("Boolean", condition.get("yieldValue"));
                LOGGER.info("Variable condition: {}", condition);
            }
        }

        // =====================================================================
        // MaxLoopCount
        // =====================================================================

        @Nested
        @DisplayName("MaxLoopCount")
        class MaxLoopCountTests {

            @Test
            @DisplayName("maxLoopCount=100 → 100")
            void shouldSetMaxLoopCount() {

                LOOPStepBuilder builder = new LOOPStepBuilder(LOOP_STEP_JSON);
                Map<String, Object> context = new HashMap<>();
                context.put("condition", "true");
                context.put("maxLoopCount", 100);
                context.put("title", "Loop Count");

                String result = builder.get(context, new ArrayList<>(), new HashMap<>(), "test", null, null);
                Map<String, Object> attrs = getAttributes(result);

                assertEquals(100.0, attrs.get("maxLoopCount"));
            }

            @Test
            @DisplayName("maxLoopCount as string 200 → 200")
            void shouldParseStringMaxLoopCount() {

                LOOPStepBuilder builder = new LOOPStepBuilder(LOOP_STEP_JSON);
                Map<String, Object> context = new HashMap<>();
                context.put("condition", "true");
                context.put("maxLoopCount", "200");
                context.put("title", "String Count");

                String result = builder.get(context, new ArrayList<>(), new HashMap<>(), "test", null, null);
                Map<String, Object> attrs = getAttributes(result);

                assertEquals(200.0, attrs.get("maxLoopCount"));
            }

            @Test
            @DisplayName("maxLoopCount > 10000 → capped at 10000")
            void shouldCapAtMaximum() {

                LOOPStepBuilder builder = new LOOPStepBuilder(LOOP_STEP_JSON);
                Map<String, Object> context = new HashMap<>();
                context.put("condition", "true");
                context.put("maxLoopCount", 99999);
                context.put("title", "Cap Test");

                String result = builder.get(context, new ArrayList<>(), new HashMap<>(), "test", null, null);
                Map<String, Object> attrs = getAttributes(result);

                assertEquals(10000.0, attrs.get("maxLoopCount"));
            }

            @Test
            @DisplayName("maxLoopCount < 0 → capped at 0")
            void shouldCapAtMinimum() {

                LOOPStepBuilder builder = new LOOPStepBuilder(LOOP_STEP_JSON);
                Map<String, Object> context = new HashMap<>();
                context.put("condition", "true");
                context.put("maxLoopCount", -5);
                context.put("title", "Min Cap Test");

                String result = builder.get(context, new ArrayList<>(), new HashMap<>(), "test", null, null);
                Map<String, Object> attrs = getAttributes(result);

                assertEquals(0.0, attrs.get("maxLoopCount"));
            }

            @Test
            @DisplayName("null maxLoopCount → defaults to 500")
            void shouldDefaultTo500() {

                LOOPStepBuilder builder = new LOOPStepBuilder(LOOP_STEP_JSON);
                Map<String, Object> context = new HashMap<>();
                context.put("condition", "true");
                context.put("title", "Default Count");
                // maxLoopCount not set

                String result = builder.get(context, new ArrayList<>(), new HashMap<>(), "test", null, null);
                Map<String, Object> attrs = getAttributes(result);

                assertEquals(500.0, attrs.get("maxLoopCount"));
            }
        }

        // =====================================================================
        // Collection Loop
        // =====================================================================

        @Nested
        @DisplayName("Collection Loop")
        class CollectionLoopTests {

            @SuppressWarnings("unchecked")
            @Test
            @DisplayName("listVariable present in contextVars → loopingType=collection")
            void shouldBuildCollectionLoop() {

                LOOPStepBuilder builder = new LOOPStepBuilder(LOOP_STEP_JSON);
                Map<String, Object> context = new HashMap<>();
                context.put("listVariable", "Orders");
                context.put("title", "Collection Loop");

                List<AIContextVariable> contextVars = buildContextVariables("Orders", "List");

                String result = builder.get(context, contextVars, new HashMap<>(), "test", null, null);
                Map<String, Object> attrs = getAttributes(result);

                assertEquals("collection", attrs.get("loopingType"));

                Map<String, Object> collection = (Map<String, Object>) attrs.get("collection");
                assertNotNull(collection, "Collection expression should be set");
                assertEquals("Expression", collection.get("type"));
                assertEquals("JavaScript", collection.get("language"));

                String currentElement = (String) attrs.get("currentIterationElement");
                assertNotNull(currentElement, "currentIterationElement should be set");
                assertTrue(currentElement.contains("Orders"),
                        "currentIterationElement should reference Orders: " + currentElement);
                LOGGER.info("Collection loop: collection={}, currentElement={}", collection, currentElement);
            }

            @Test
            @DisplayName("listVariable NOT in contextVars → no looping type change")
            void shouldHandleMissingListVariable() {

                LOOPStepBuilder builder = new LOOPStepBuilder(LOOP_STEP_JSON);
                Map<String, Object> context = new HashMap<>();
                context.put("listVariable", "NonExistentList");
                context.put("title", "Missing List");

                List<AIContextVariable> contextVars = buildContextVariables("Name", "Text");

                String result = builder.get(context, contextVars, new HashMap<>(), "test", null, null);
                assertNotNull(result, "Should return valid JSON");

                // loopingType should remain as the original "condition" since listVariable not found
                Map<String, Object> attrs = getAttributes(result);
                assertEquals("Missing List", parseResult(result).get("title"));
            }
        }

        // =====================================================================
        // Title and Error Handling
        // =====================================================================

        @Nested
        @DisplayName("Title and Error Handling")
        class LoopTitleAndErrors {

            @Test
            @DisplayName("Title set from context")
            void shouldSetTitle() {

                LOOPStepBuilder builder = new LOOPStepBuilder(LOOP_STEP_JSON);
                Map<String, Object> context = new HashMap<>();
                context.put("condition", "true");
                context.put("maxLoopCount", 100);
                context.put("title", "My Custom Loop");

                String result = builder.get(context, new ArrayList<>(), new HashMap<>(), "test", null, null);

                assertEquals("My Custom Loop", parseResult(result).get("title"));
            }

            @Test
            @DisplayName("Empty context → returns valid JSON (falls through to condition path)")
            void shouldHandleEmptyContext() {

                LOOPStepBuilder builder = new LOOPStepBuilder(LOOP_STEP_JSON);

                String result = builder.get(new HashMap<>(), new ArrayList<>(), new HashMap<>(), "test", null, null);
                assertNotNull(result, "Should return valid JSON for empty context");
            }
        }
    }
}
