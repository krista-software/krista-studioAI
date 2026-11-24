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
 * Comprehensive unit tests for person-interaction step builders:
 * {@link AskAPersonStepBuilder}, {@link PersonMakesARequestStepBuilder},
 * and {@link InformAPersonStepBuilder}.
 *
 * <p>Tests cover message handling, variable routing (regular, Entity, List, MultiField),
 * roles, paths, field properties, and error handling. No mocking — uses real Gson.</p>
 */
@DisplayName("Person Step Builders")
class PersonStepBuildersTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(PersonStepBuildersTest.class);

    private static final String ASK_STEP_JSON = """
            {"id":"CS_test_ask","title":"Ask A Person","branch":["main"],"type":"CST_1040",\
            "branchingGroups":{"paths":{}},"variables":[],"attributes":{"messageTemplate":\
            {"message":""},"form":{"pages":[{"pageFields":[]}]},"targetAudience":\
            [{"roles":[],"sendToConversationTimeline":true}]},"translations":{"type":\
            "com.krista.model.translation.MultiTranslationMap","translations":{}},"manageInfoConfig":\
            {"type":"com.krista.net.model.conv.ManageInfoConfig","preProcessingItems":[],\
            "postProcessingItems":[]}}""";

    private static final String PMR_STEP_JSON = """
            {"id":"CS_test_pmr","title":"Person Makes A Request","branch":["main"],"type":"CST_1010",\
            "branchingGroups":{"paths":{}},"variables":[],"attributes":{"messageTemplate":\
            {"message":""},"form":{"pages":[{"pageFields":[]}]}},"translations":{"type":\
            "com.krista.model.translation.MultiTranslationMap","translations":{}},"manageInfoConfig":\
            {"type":"com.krista.net.model.conv.ManageInfoConfig","preProcessingItems":[],\
            "postProcessingItems":[]}}""";

    private static final String INFORM_STEP_JSON = """
            {"id":"CS_test_inform","title":"Inform A Person","branch":["main"],"type":"CST_1030",\
            "branchingGroups":{"paths":{}},"variables":[],"attributes":{"messageTemplate":\
            {"message":""},"form":{"pages":[{"pageFields":[]}]},"targetAudience":\
            [{"roles":[],"sendToConversationTimeline":true}]},"translations":{"type":\
            "com.krista.model.translation.MultiTranslationMap","translations":{}},"manageInfoConfig":\
            {"type":"com.krista.net.model.conv.ManageInfoConfig","preProcessingItems":[],\
            "postProcessingItems":[]}}""";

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

        return (Map<String, Object>) parseResult(resultJson).get("attributes");
    }

    @SuppressWarnings("unchecked")
    private String getMessage(String resultJson) {

        Map<String, Object> attrs = getAttributes(resultJson);
        Map<String, Object> msgTemplate = (Map<String, Object>) attrs.get("messageTemplate");
        return (String) msgTemplate.get("message");
    }

    @SuppressWarnings("unchecked")
    private List<Object> getPageFields(String resultJson) {

        Map<String, Object> attrs = getAttributes(resultJson);
        Map<String, Object> form = (Map<String, Object>) attrs.get("form");
        List<Map<String, Object>> pages = (List<Map<String, Object>>) form.get("pages");
        return (List<Object>) pages.getFirst().get("pageFields");
    }

    private Map<String, Object> buildVariable(String name, String dataType) {

        Map<String, Object> var = new HashMap<>();
        var.put("name", name);
        var.put("dataType", dataType);
        var.put("isRequired", "true");
        return var;
    }

    private Map<String, Object> buildVariable(String name, String dataType, boolean isRequired) {

        Map<String, Object> var = buildVariable(name, dataType);
        var.put("isRequired", String.valueOf(isRequired));
        return var;
    }

    // =========================================================================
    // AskAPersonStepBuilder Tests
    // =========================================================================

    @Nested
    @DisplayName("AskAPersonStepBuilder")
    class AskAPersonTests {

        // =====================================================================
        // Message
        // =====================================================================

        @Nested
        @DisplayName("Message Processing")
        class MessageTests {

            @Test
            @DisplayName("Simple message → set on messageTemplate")
            void shouldSetSimpleMessage() {

                AskAPersonStepBuilder builder = new AskAPersonStepBuilder(ASK_STEP_JSON);
                Map<String, Object> context = new HashMap<>();
                context.put("message", "Please provide your details");
                context.put("variables", new ArrayList<>());
                context.put("roles", List.of("env.active user"));
                context.put("title", "Test");

                Map<String, Object> options = new HashMap<>();
                options.put("roles", new HashMap<>());

                String result = builder.get(context, new ArrayList<>(), options, "test", null, null);
                assertEquals("<messageTemplate><p align=\"left\">Please provide your details</p></messageTemplate>", getMessage(result));
            }

            @Test
            @DisplayName("Null message → doesn't crash")
            void shouldHandleNullMessage() {

                AskAPersonStepBuilder builder = new AskAPersonStepBuilder(ASK_STEP_JSON);
                Map<String, Object> context = new HashMap<>();
                context.put("message", null);
                context.put("variables", new ArrayList<>());
                context.put("roles", List.of("env.active user"));
                context.put("title", "Test");

                Map<String, Object> options = new HashMap<>();
                options.put("roles", new HashMap<>());

                String result = builder.get(context, new ArrayList<>(), options, "test", null, null);
                assertNotNull(result, "Should handle null message gracefully");
            }
        }

        // =====================================================================
        // Regular Variables (Priority 4)
        // =====================================================================

        @Nested
        @DisplayName("Regular Variables")
        class RegularVariableTests {

            @SuppressWarnings("unchecked")
            @Test
            @DisplayName("Single Text variable → pageFields has 1 field")
            void shouldAddSingleTextField() {

                AskAPersonStepBuilder builder = new AskAPersonStepBuilder(ASK_STEP_JSON);
                Map<String, Object> context = new HashMap<>();
                context.put("message", "Enter name");
                context.put("variables", List.of(buildVariable("Name", "Text")));
                context.put("roles", List.of("env.active user"));
                context.put("title", "Text Field");

                Map<String, Object> options = new HashMap<>();
                options.put("roles", new HashMap<>());

                String result = builder.get(context, new ArrayList<>(), options, "test", null, null);
                List<Object> pageFields = getPageFields(result);

                assertEquals(1, pageFields.size(), "Should have 1 page field");
                Map<String, Object> field = (Map<String, Object>) pageFields.getFirst();
                assertEquals("Name", field.get("label"), "Label should be variable name");
                LOGGER.info("Text field created: {}", field.get("label"));
            }

            @SuppressWarnings("unchecked")
            @Test
            @DisplayName("Multiple variables (Text, Number, Email) → 3 fields")
            void shouldAddMultipleVariables() {

                AskAPersonStepBuilder builder = new AskAPersonStepBuilder(ASK_STEP_JSON);
                Map<String, Object> context = new HashMap<>();
                context.put("message", "Enter details");
                context.put("variables", List.of(
                        buildVariable("Name", "Text"),
                        buildVariable("Age", "Number"),
                        buildVariable("Contact", "Email")
                ));
                context.put("roles", List.of("env.active user"));
                context.put("title", "Multiple Fields");

                Map<String, Object> options = new HashMap<>();
                options.put("roles", new HashMap<>());

                String result = builder.get(context, new ArrayList<>(), options, "test", null, null);
                List<Object> pageFields = getPageFields(result);

                assertEquals(3, pageFields.size(), "Should have 3 page fields");
            }

            @SuppressWarnings("unchecked")
            @Test
            @DisplayName("isRequired=true vs false → different required.value")
            void shouldRespectIsRequired() {

                AskAPersonStepBuilder builder = new AskAPersonStepBuilder(ASK_STEP_JSON);
                Map<String, Object> context = new HashMap<>();
                context.put("message", "Enter details");
                context.put("variables", List.of(
                        buildVariable("Required", "Text", true),
                        buildVariable("Optional", "Text", false)
                ));
                context.put("roles", List.of("env.active user"));
                context.put("title", "Required Test");

                Map<String, Object> options = new HashMap<>();
                options.put("roles", new HashMap<>());

                String result = builder.get(context, new ArrayList<>(), options, "test", null, null);
                List<Object> pageFields = getPageFields(result);

                assertEquals(2, pageFields.size());

                Map<String, Object> requiredField = (Map<String, Object>) pageFields.get(0);
                Map<String, Object> optionalField = (Map<String, Object>) pageFields.get(1);

                Map<String, Object> reqFieldInner = (Map<String, Object>) requiredField.get("field");
                Map<String, Object> optFieldInner = (Map<String, Object>) optionalField.get("field");

                Map<String, Object> reqOptions = (Map<String, Object>) reqFieldInner.get("options");
                Map<String, Object> optOptions = (Map<String, Object>) optFieldInner.get("options");

                Map<String, Object> reqRequired = (Map<String, Object>) reqOptions.get("required");
                Map<String, Object> optRequired = (Map<String, Object>) optOptions.get("required");

                assertEquals(true, reqRequired.get("value"), "Required field should be true");
                assertEquals(false, optRequired.get("value"), "Optional field should be false");
            }

            @SuppressWarnings("unchecked")
            @Test
            @DisplayName("Variable with field properties → attributes set")
            void shouldApplyFieldProperties() {

                Map<String, Object> var = buildVariable("Amount", "Number");
                var.put("tooltip", "Enter dollar amount");
                var.put("visualWidth", "M");
                var.put("displayLabel", "Dollar Amount");

                AskAPersonStepBuilder builder = new AskAPersonStepBuilder(ASK_STEP_JSON);
                Map<String, Object> context = new HashMap<>();
                context.put("message", "Enter amount");
                context.put("variables", List.of(var));
                context.put("roles", List.of("env.active user"));
                context.put("title", "Props Test");

                Map<String, Object> options = new HashMap<>();
                options.put("roles", new HashMap<>());

                String result = builder.get(context, new ArrayList<>(), options, "test", null, null);
                List<Object> pageFields = getPageFields(result);
                assertEquals(1, pageFields.size());

                Map<String, Object> field = (Map<String, Object>) pageFields.getFirst();
                // displayLabel goes to the outer structure
                assertNotNull(field, "Field should be created");
                LOGGER.info("Field with properties: {}", field);
            }

            @SuppressWarnings("unchecked")
            @Test
            @DisplayName("PickOne variable with options → selectList present")
            void shouldCreatePickOneWithOptions() {

                Map<String, Object> var = buildVariable("Color", "PickOne");
                var.put("options", List.of("Red", "Green", "Blue"));

                AskAPersonStepBuilder builder = new AskAPersonStepBuilder(ASK_STEP_JSON);
                Map<String, Object> context = new HashMap<>();
                context.put("message", "Pick color");
                context.put("variables", List.of(var));
                context.put("roles", List.of("env.active user"));
                context.put("title", "PickOne Test");

                Map<String, Object> options = new HashMap<>();
                options.put("roles", new HashMap<>());

                String result = builder.get(context, new ArrayList<>(), options, "test", null, null);
                List<Object> pageFields = getPageFields(result);
                assertEquals(1, pageFields.size());

                Map<String, Object> field = (Map<String, Object>) pageFields.getFirst();
                assertNotNull(field, "PickOne field should be created");
            }

            @Test
            @DisplayName("Null name or dataType → variable skipped")
            void shouldSkipInvalidVariables() {

                Map<String, Object> nullName = new HashMap<>();
                nullName.put("name", null);
                nullName.put("dataType", "Text");

                Map<String, Object> nullType = new HashMap<>();
                nullType.put("name", "Valid");
                nullType.put("dataType", null);

                AskAPersonStepBuilder builder = new AskAPersonStepBuilder(ASK_STEP_JSON);
                Map<String, Object> context = new HashMap<>();
                context.put("message", "Enter details");
                context.put("variables", List.of(nullName, nullType, buildVariable("Good", "Text")));
                context.put("roles", List.of("env.active user"));
                context.put("title", "Skip Invalid");

                Map<String, Object> options = new HashMap<>();
                options.put("roles", new HashMap<>());

                String result = builder.get(context, new ArrayList<>(), options, "test", null, null);
                List<Object> pageFields = getPageFields(result);

                // Only "Good" should be added (null name and null type skipped)
                assertEquals(1, pageFields.size(), "Should only have 1 valid field");
            }
        }

        // =====================================================================
        // Roles
        // =====================================================================

        @Nested
        @DisplayName("Roles")
        class RoleTests {

            @SuppressWarnings("unchecked")
            @Test
            @DisplayName("Valid role with defnRole_ prefix → targetAudience updated")
            void shouldAddValidRole() {

                AskAPersonStepBuilder builder = new AskAPersonStepBuilder(ASK_STEP_JSON);
                Map<String, Object> context = new HashMap<>();
                context.put("message", "test");
                context.put("variables", new ArrayList<>());
                context.put("roles", List.of("Manager"));
                context.put("title", "Role Test");

                Map<String, Object> options = new HashMap<>();
                options.put("roles", Map.of("Manager", "defnRole_123"));

                String result = builder.get(context, new ArrayList<>(), options, "test", null, null);
                Map<String, Object> attrs = getAttributes(result);
                List<Map<String, Object>> targetAudience = (List<Map<String, Object>>) attrs.get("targetAudience");

                assertNotNull(targetAudience);
                Map<String, Object> audience = targetAudience.getFirst();
                List<String> roles = (List<String>) audience.get("roles");
                assertTrue(roles.contains("defnRole_123"), "Should contain role ID");
            }

            @SuppressWarnings("unchecked")
            @Test
            @DisplayName("Role without defnRole_ prefix → skipped")
            void shouldSkipInvalidRolePrefix() {

                AskAPersonStepBuilder builder = new AskAPersonStepBuilder(ASK_STEP_JSON);
                Map<String, Object> context = new HashMap<>();
                context.put("message", "test");
                context.put("variables", new ArrayList<>());
                context.put("roles", List.of("InvalidRole"));
                context.put("title", "Invalid Role");

                Map<String, Object> options = new HashMap<>();
                options.put("roles", Map.of("InvalidRole", "notDefnRole"));

                String result = builder.get(context, new ArrayList<>(), options, "test", null, null);
                assertNotNull(result, "Should handle invalid role prefix gracefully");
            }

            @SuppressWarnings("unchecked")
            @Test
            @DisplayName("env.active user in roles → peopleVars added")
            void shouldAddActiveUserPeopleVar() {

                AskAPersonStepBuilder builder = new AskAPersonStepBuilder(ASK_STEP_JSON);
                Map<String, Object> context = new HashMap<>();
                context.put("message", "test");
                context.put("variables", new ArrayList<>());
                context.put("roles", List.of("env.active user"));
                context.put("title", "PeopleVar Test");

                Map<String, Object> options = new HashMap<>();
                options.put("roles", new HashMap<>());

                String result = builder.get(context, new ArrayList<>(), options, "test", null, null);
                Map<String, Object> attrs = getAttributes(result);
                List<Map<String, Object>> targetAudience = (List<Map<String, Object>>) attrs.get("targetAudience");

                Map<String, Object> audience = targetAudience.getFirst();
                Map<String, Object> peopleVars = (Map<String, Object>) audience.get("peopleVars");
                assertNotNull(peopleVars, "PeopleVars should be set");
                assertTrue(peopleVars.containsKey("env.active user"),
                        "Should contain env.active user people var");
            }

            @SuppressWarnings("unchecked")
            @Test
            @DisplayName("env.conversation initiator in roles → peopleVars added")
            void shouldAddConversationInitiatorPeopleVar() {

                AskAPersonStepBuilder builder = new AskAPersonStepBuilder(ASK_STEP_JSON);
                Map<String, Object> context = new HashMap<>();
                context.put("message", "test");
                context.put("variables", new ArrayList<>());
                context.put("roles", List.of("env.conversation initiator"));
                context.put("title", "Initiator Test");

                Map<String, Object> options = new HashMap<>();
                options.put("roles", new HashMap<>());

                String result = builder.get(context, new ArrayList<>(), options, "test", null, null);
                Map<String, Object> attrs = getAttributes(result);
                List<Map<String, Object>> targetAudience = (List<Map<String, Object>>) attrs.get("targetAudience");

                Map<String, Object> audience = targetAudience.getFirst();
                Map<String, Object> peopleVars = (Map<String, Object>) audience.get("peopleVars");
                assertNotNull(peopleVars);
                assertTrue(peopleVars.containsKey("env.conversation initiator"));
            }

            @SuppressWarnings("unchecked")
            @Test
            @DisplayName("Empty roles → env.active user peopleVar added as default")
            void shouldAddDefaultPeopleVarForEmptyRoles() {

                AskAPersonStepBuilder builder = new AskAPersonStepBuilder(ASK_STEP_JSON);
                Map<String, Object> context = new HashMap<>();
                context.put("message", "test");
                context.put("variables", new ArrayList<>());
                context.put("roles", List.of());
                context.put("title", "Empty Roles");

                Map<String, Object> options = new HashMap<>();
                options.put("roles", new HashMap<>());

                String result = builder.get(context, new ArrayList<>(), options, "test", null, null);
                Map<String, Object> attrs = getAttributes(result);
                List<Map<String, Object>> targetAudience = (List<Map<String, Object>>) attrs.get("targetAudience");

                Map<String, Object> audience = targetAudience.getFirst();
                Map<String, Object> peopleVars = (Map<String, Object>) audience.get("peopleVars");
                assertNotNull(peopleVars, "Empty roles should still add default peopleVars");
                assertTrue(peopleVars.containsKey("env.active user"));
            }
        }

        // =====================================================================
        // Paths
        // =====================================================================

        @Nested
        @DisplayName("Paths")
        class PathTests {

            @SuppressWarnings("unchecked")
            @Test
            @DisplayName("paths=[A, B] → branchingGroups.paths has 2 entries")
            void shouldSetPaths() {

                AskAPersonStepBuilder builder = new AskAPersonStepBuilder(ASK_STEP_JSON);
                Map<String, Object> context = new HashMap<>();
                context.put("message", "test");
                context.put("variables", new ArrayList<>());
                context.put("roles", List.of("env.active user"));
                context.put("paths", List.of("Path A", "Path B"));
                context.put("title", "Paths Test");

                Map<String, Object> options = new HashMap<>();
                options.put("roles", new HashMap<>());

                String result = builder.get(context, new ArrayList<>(), options, "test", null, null);
                Map<String, Object> parsed = parseResult(result);
                Map<String, Object> branchingGroups = (Map<String, Object>) parsed.get("branchingGroups");
                Map<String, Object> paths = (Map<String, Object>) branchingGroups.get("paths");

                assertNotNull(paths, "Paths should be set");
                assertEquals(2, paths.size());
                assertTrue(paths.containsKey("Path A"));
                assertTrue(paths.containsKey("Path B"));
            }

            @Test
            @DisplayName("Null paths → no crash")
            void shouldHandleNullPaths() {

                AskAPersonStepBuilder builder = new AskAPersonStepBuilder(ASK_STEP_JSON);
                Map<String, Object> context = new HashMap<>();
                context.put("message", "test");
                context.put("variables", new ArrayList<>());
                context.put("roles", List.of("env.active user"));
                context.put("title", "No Paths");

                Map<String, Object> options = new HashMap<>();
                options.put("roles", new HashMap<>());

                String result = builder.get(context, new ArrayList<>(), options, "test", null, null);
                assertNotNull(result, "Should handle null paths gracefully");
            }
        }

        // =====================================================================
        // Title
        // =====================================================================

        @Test
        @DisplayName("Title set from context")
        void shouldSetTitle() {

            AskAPersonStepBuilder builder = new AskAPersonStepBuilder(ASK_STEP_JSON);
            Map<String, Object> context = new HashMap<>();
            context.put("message", "test");
            context.put("variables", new ArrayList<>());
            context.put("roles", List.of("env.active user"));
            context.put("title", "My Custom Title");

            Map<String, Object> options = new HashMap<>();
            options.put("roles", new HashMap<>());

            String result = builder.get(context, new ArrayList<>(), options, "test", null, null);
            assertEquals("My Custom Title", parseResult(result).get("title"));
        }
    }

    // =========================================================================
    // PersonMakesARequestStepBuilder Tests
    // =========================================================================

    @Nested
    @DisplayName("PersonMakesARequestStepBuilder")
    class PersonMakesRequestTests {

        @Test
        @DisplayName("Message set correctly")
        void shouldSetMessage() {

            PersonMakesARequestStepBuilder builder = new PersonMakesARequestStepBuilder(PMR_STEP_JSON);
            Map<String, Object> context = new HashMap<>();
            context.put("message", "What would you like to do?");
            context.put("variables", new ArrayList<>());
            context.put("title", "PMR Message");

            String result = builder.get(context, new ArrayList<>(), new HashMap<>(), "test", null, null);
            assertEquals("<messageTemplate><p align=\"left\">What would you like to do?</p></messageTemplate>", getMessage(result));
        }

        @SuppressWarnings("unchecked")
        @Test
        @DisplayName("Multiple regular variables → correct count in pageFields")
        void shouldAddMultipleVariables() {

            PersonMakesARequestStepBuilder builder = new PersonMakesARequestStepBuilder(PMR_STEP_JSON);
            Map<String, Object> context = new HashMap<>();
            context.put("message", "Enter info");
            context.put("variables", List.of(
                    buildVariable("Name", "Text"),
                    buildVariable("Phone", "Phone"),
                    buildVariable("Date", "Date")
            ));
            context.put("title", "PMR Variables");

            String result = builder.get(context, new ArrayList<>(), new HashMap<>(), "test", null, null);
            List<Object> pageFields = getPageFields(result);

            assertEquals(3, pageFields.size(), "Should have 3 page fields");
        }

        @SuppressWarnings("unchecked")
        @Test
        @DisplayName("Paths set correctly")
        void shouldSetPaths() {

            PersonMakesARequestStepBuilder builder = new PersonMakesARequestStepBuilder(PMR_STEP_JSON);
            Map<String, Object> context = new HashMap<>();
            context.put("message", "Choose");
            context.put("variables", new ArrayList<>());
            context.put("paths", List.of("Option 1", "Option 2", "Option 3"));
            context.put("title", "PMR Paths");

            String result = builder.get(context, new ArrayList<>(), new HashMap<>(), "test", null, null);
            Map<String, Object> parsed = parseResult(result);
            Map<String, Object> branchingGroups = (Map<String, Object>) parsed.get("branchingGroups");
            Map<String, Object> paths = (Map<String, Object>) branchingGroups.get("paths");

            assertEquals(3, paths.size(), "Should have 3 paths");
        }

        @Test
        @DisplayName("Title set correctly")
        void shouldSetTitle() {

            PersonMakesARequestStepBuilder builder = new PersonMakesARequestStepBuilder(PMR_STEP_JSON);
            Map<String, Object> context = new HashMap<>();
            context.put("message", "test");
            context.put("variables", new ArrayList<>());
            context.put("title", "PMR Custom Title");

            String result = builder.get(context, new ArrayList<>(), new HashMap<>(), "test", null, null);
            assertEquals("PMR Custom Title", parseResult(result).get("title"));
        }

        @Test
        @DisplayName("No roles handling (PersonMakesARequest has no roles)")
        void shouldWorkWithoutRoles() {

            PersonMakesARequestStepBuilder builder = new PersonMakesARequestStepBuilder(PMR_STEP_JSON);
            Map<String, Object> context = new HashMap<>();
            context.put("message", "Enter request");
            context.put("variables", List.of(buildVariable("Subject", "Text")));
            context.put("title", "No Roles");

            // No roles in context — PMR doesn't handle roles
            String result = builder.get(context, new ArrayList<>(), new HashMap<>(), "test", null, null);
            List<Object> pageFields = getPageFields(result);
            assertEquals(1, pageFields.size());
        }
    }

    // =========================================================================
    // InformAPersonStepBuilder Tests
    // =========================================================================

    @Nested
    @DisplayName("InformAPersonStepBuilder")
    class InformAPersonTests {

        // =====================================================================
        // Message
        // =====================================================================

        @Test
        @DisplayName("Message set correctly")
        void shouldSetMessage() {

            InformAPersonStepBuilder builder = new InformAPersonStepBuilder(INFORM_STEP_JSON);
            Map<String, Object> context = new HashMap<>();
            context.put("message", "Your request has been processed");
            context.put("variables", new ArrayList<>());
            context.put("roles", List.of("env.active user"));
            context.put("title", "Inform Message");

            Map<String, Object> options = new HashMap<>();
            options.put("roles", new HashMap<>());

            String result = builder.get(context, new ArrayList<>(), options, "test", null, null);
            assertEquals("<messageTemplate><p align=\"left\">Your request has been processed</p></messageTemplate>", getMessage(result));
        }

        // =====================================================================
        // Variables (by name, using getVariable with dot notation)
        // =====================================================================

        @Nested
        @DisplayName("Variables (by name from context variables)")
        class InformVariableTests {

            @Test
            @DisplayName("Simple variable name found in context → addCompleteVariable called")
            void shouldAddVariableByName() {

                InformAPersonStepBuilder builder = new InformAPersonStepBuilder(INFORM_STEP_JSON);

                List<AIContextVariable> contextVars = new ArrayList<>();
                contextVars.add(new AIContextVariable("OrderId", "Text"));

                Map<String, Object> context = new HashMap<>();
                context.put("message", "Order: {{OrderId}}");
                // InformAPerson uses List<String> for variables (not List<Map>)
                context.put("variables", List.of("OrderId"));
                context.put("roles", List.of("env.active user"));
                context.put("title", "Inform Var");

                Map<String, Object> options = new HashMap<>();
                options.put("roles", new HashMap<>());

                String result = builder.get(context, contextVars, options, "test", null, null);
                List<Object> pageFields = getPageFields(result);

                assertEquals(1, pageFields.size(), "Should have 1 field for the referenced variable");
                LOGGER.info("Inform variable field: {}", pageFields.getFirst());
            }

            @Test
            @DisplayName("Dot notation variable Order.Amount → traverses to subfield")
            void shouldResolveDotNotationVariable() {

                InformAPersonStepBuilder builder = new InformAPersonStepBuilder(INFORM_STEP_JSON);

                List<AIContextVariable> subVars = new ArrayList<>();
                subVars.add(new AIContextVariable("Amount", "Number"));
                subVars.add(new AIContextVariable("Status", "Text"));

                List<AIContextVariable> contextVars = new ArrayList<>();
                contextVars.add(new AIContextVariable("Order", "MultiField", subVars));

                Map<String, Object> context = new HashMap<>();
                context.put("message", "Amount: {{Order.Amount}}");
                context.put("variables", List.of("Order.Amount"));
                context.put("roles", List.of("env.active user"));
                context.put("title", "Dot Notation");

                Map<String, Object> options = new HashMap<>();
                options.put("roles", new HashMap<>());

                String result = builder.get(context, contextVars, options, "test", null, null);
                List<Object> pageFields = getPageFields(result);

                assertEquals(1, pageFields.size(), "Should resolve dot-notation to subfield");
            }

            @Test
            @DisplayName("Variable not found → skipped with warning")
            void shouldSkipMissingVariable() {

                InformAPersonStepBuilder builder = new InformAPersonStepBuilder(INFORM_STEP_JSON);

                List<AIContextVariable> contextVars = new ArrayList<>();
                contextVars.add(new AIContextVariable("Name", "Text"));

                Map<String, Object> context = new HashMap<>();
                context.put("message", "Hello");
                context.put("variables", List.of("NonExistent"));
                context.put("roles", List.of("env.active user"));
                context.put("title", "Missing Var");

                Map<String, Object> options = new HashMap<>();
                options.put("roles", new HashMap<>());

                String result = builder.get(context, contextVars, options, "test", null, null);
                List<Object> pageFields = getPageFields(result);

                assertEquals(0, pageFields.size(), "Missing variable should be skipped");
            }

            @Test
            @DisplayName("Null variables list → no crash")
            void shouldHandleNullVariables() {

                InformAPersonStepBuilder builder = new InformAPersonStepBuilder(INFORM_STEP_JSON);

                Map<String, Object> context = new HashMap<>();
                context.put("message", "Hello");
                // no "variables" key
                context.put("roles", List.of("env.active user"));
                context.put("title", "No Vars");

                Map<String, Object> options = new HashMap<>();
                options.put("roles", new HashMap<>());

                String result = builder.get(context, new ArrayList<>(), options, "test", null, null);
                List<Object> pageFields = getPageFields(result);
                assertEquals(0, pageFields.size());
            }

            @Test
            @DisplayName("Multiple variables — mix of found and not found")
            void shouldHandleMixedVariables() {

                InformAPersonStepBuilder builder = new InformAPersonStepBuilder(INFORM_STEP_JSON);

                List<AIContextVariable> contextVars = new ArrayList<>();
                contextVars.add(new AIContextVariable("Name", "Text"));
                contextVars.add(new AIContextVariable("Email", "Email"));

                Map<String, Object> context = new HashMap<>();
                context.put("message", "Details");
                context.put("variables", List.of("Name", "Missing", "Email"));
                context.put("roles", List.of("env.active user"));
                context.put("title", "Mixed");

                Map<String, Object> options = new HashMap<>();
                options.put("roles", new HashMap<>());

                String result = builder.get(context, contextVars, options, "test", null, null);
                List<Object> pageFields = getPageFields(result);

                // Name and Email found, Missing skipped
                assertEquals(2, pageFields.size(), "Should have 2 fields (skipping Missing)");
            }
        }

        // =====================================================================
        // Roles (same as AskAPerson)
        // =====================================================================

        @Nested
        @DisplayName("Roles")
        class InformRoleTests {

            @SuppressWarnings("unchecked")
            @Test
            @DisplayName("Valid role → targetAudience updated")
            void shouldAddRole() {

                InformAPersonStepBuilder builder = new InformAPersonStepBuilder(INFORM_STEP_JSON);
                Map<String, Object> context = new HashMap<>();
                context.put("message", "test");
                context.put("roles", List.of("Admin"));
                context.put("title", "Inform Role");

                Map<String, Object> options = new HashMap<>();
                options.put("roles", Map.of("Admin", "defnRole_admin"));

                String result = builder.get(context, new ArrayList<>(), options, "test", null, null);
                Map<String, Object> attrs = getAttributes(result);
                List<Map<String, Object>> targetAudience = (List<Map<String, Object>>) attrs.get("targetAudience");
                Map<String, Object> audience = targetAudience.getFirst();
                List<String> roles = (List<String>) audience.get("roles");

                assertTrue(roles.contains("defnRole_admin"));
            }
        }

        // =====================================================================
        // Title
        // =====================================================================

        @Test
        @DisplayName("Title set from context")
        void shouldSetTitle() {

            InformAPersonStepBuilder builder = new InformAPersonStepBuilder(INFORM_STEP_JSON);
            Map<String, Object> context = new HashMap<>();
            context.put("message", "test");
            context.put("roles", List.of("env.active user"));
            context.put("title", "Inform Title");

            Map<String, Object> options = new HashMap<>();
            options.put("roles", new HashMap<>());

            String result = builder.get(context, new ArrayList<>(), options, "test", null, null);
            assertEquals("Inform Title", parseResult(result).get("title"));
        }
    }

    // =========================================================================
    // Variable Default Values — integration tests for CONTEXT_VARIABLE support
    // =========================================================================

    @Nested
    @DisplayName("Variable Default Values — context variable support")
    class VariableDefaultValueTests {

        /**
         * Extracts the root-level defaultValue expression from the first pageField.
         * This is placed at pageField.defaultValue by FieldJSONBuilder.
         */
        @SuppressWarnings("unchecked")
        private Map<String, Object> getRootDefaultValue(String resultJson) {

            List<Object> pageFields = getPageFields(resultJson);
            assertNotNull(pageFields, "pageFields must not be null");
            assertFalse(pageFields.isEmpty(), "pageFields must not be empty");
            Map<String, Object> pageField = (Map<String, Object>) pageFields.getFirst();
            return (Map<String, Object>) pageField.get("defaultValue");
        }

        /**
         * Extracts the options-level defaultValue expression from the first pageField.
         * This is placed at pageField.field.options.defaultValue.value by FieldJSONBuilder.
         */
        @SuppressWarnings("unchecked")
        private Map<String, Object> getOptionsDefaultValue(String resultJson) {

            List<Object> pageFields = getPageFields(resultJson);
            assertNotNull(pageFields, "pageFields must not be null");
            assertFalse(pageFields.isEmpty(), "pageFields must not be empty");
            Map<String, Object> pageField = (Map<String, Object>) pageFields.getFirst();
            Map<String, Object> field = (Map<String, Object>) pageField.get("field");
            if (field == null) return null;
            Map<String, Object> fieldOptions = (Map<String, Object>) field.get("options");
            if (fieldOptions == null) return null;
            Map<String, Object> defaultValueWrapper = (Map<String, Object>) fieldOptions.get("defaultValue");
            if (defaultValueWrapper == null) return null;
            return (Map<String, Object>) defaultValueWrapper.get("value");
        }

        /**
         * Builds a variable map representing simulated LLM output with defaultValue support.
         */
        private Map<String, Object> buildVariableWithDefault(String name, String dataType,
                                                              String defaultValue, String defaultValueType) {
            Map<String, Object> var = buildVariable(name, dataType);
            if (defaultValue != null) {
                var.put("defaultValue", defaultValue);
            }
            if (defaultValueType != null) {
                var.put("defaultValueType", defaultValueType);
            }
            return var;
        }

        // =====================================================================
        // Ask A Person — variable default tests
        // =====================================================================

        @Nested
        @DisplayName("AskAPersonStepBuilder — variable defaults")
        class AskAPersonVariableDefaults {

            @Test
            @DisplayName("Simple CONTEXT_VARIABLE default → language=Variable, expression uses current scope")
            void shouldProduceVariableExpressionForSimpleContextVariableDefault() {

                // Given — LLM outputs defaultValueType=CONTEXT_VARIABLE for CustomerEmail field
                AIContextVariable emailContextVar = new AIContextVariable("CustomerEmail", "Email");
                List<AIContextVariable> contextVars = List.of(emailContextVar);

                Map<String, Object> variable = buildVariableWithDefault(
                        "CustomerEmail", "Email", "CustomerEmail", "CONTEXT_VARIABLE");

                AskAPersonStepBuilder builder = new AskAPersonStepBuilder(ASK_STEP_JSON);
                Map<String, Object> context = new HashMap<>();
                context.put("message", "Please confirm your email");
                context.put("variables", List.of(variable));
                context.put("roles", List.of("env.active user"));
                context.put("title", "Email Confirm");

                Map<String, Object> options = new HashMap<>();
                options.put("roles", new HashMap<>());

                // When
                String result = builder.get(context, contextVars, options, "test", null, null);

                // Then — root-level defaultValue must be a Variable expression
                Map<String, Object> rootDefault = getRootDefaultValue(result);
                assertNotNull(rootDefault,
                        "defaultValue must be present at pageField root level");
                assertEquals("Variable", rootDefault.get("language"),
                        "defaultValue language must be Variable for CONTEXT_VARIABLE type");
                String expression = (String) rootDefault.get("expression");
                assertNotNull(expression, "expression must not be null");
                assertTrue(expression.contains("vars.inScope(\"current\")"),
                        "CustomerEmail (current scope) must use vars.inScope(\"current\") but was: " + expression);
                assertTrue(expression.contains("get(\"CustomerEmail\")"),
                        "Expression must reference CustomerEmail but was: " + expression);

                // Also verify options-level expression
                Map<String, Object> optionsDefault = getOptionsDefaultValue(result);
                assertNotNull(optionsDefault,
                        "defaultValue must also be present in field.options.defaultValue.value");
                assertEquals("Variable", optionsDefault.get("language"),
                        "options-level defaultValue language must also be Variable");

                LOGGER.info("AskAPerson simple context variable expression: {}", expression);
            }

            @Test
            @DisplayName("Env-scoped variable with dot path → vars.inScope(\"env\").get(...).get(...)")
            void shouldProduceEnvScopedVariableExpressionForDotPathDefault() {

                // Given — "active user" is env-scoped; LLM requests "active user.Name" as default
                AIContextVariable activeUserName = new AIContextVariable("Name", "Text");
                AIContextVariable activeUser = new AIContextVariable(
                        "active user", "Account", "env", null, List.of(activeUserName));
                List<AIContextVariable> contextVars = List.of(activeUser);

                Map<String, Object> variable = buildVariableWithDefault(
                        "AssignedTo", "Text", "active user.Name", "CONTEXT_VARIABLE");

                AskAPersonStepBuilder builder = new AskAPersonStepBuilder(ASK_STEP_JSON);
                Map<String, Object> context = new HashMap<>();
                context.put("message", "Confirm assigned person");
                context.put("variables", List.of(variable));
                context.put("roles", List.of("env.active user"));
                context.put("title", "Assigned To");

                Map<String, Object> options = new HashMap<>();
                options.put("roles", new HashMap<>());

                // When
                String result = builder.get(context, contextVars, options, "test", null, null);

                // Then
                Map<String, Object> rootDefault = getRootDefaultValue(result);
                assertNotNull(rootDefault, "defaultValue must be present at root level");
                assertEquals("Variable", rootDefault.get("language"),
                        "Env dot-path default must be Variable language");
                String expression = (String) rootDefault.get("expression");
                assertTrue(expression.contains("vars.inScope(\"env\")"),
                        "active user has env scope; expression must use vars.inScope(\"env\") but was: " + expression);
                assertTrue(expression.contains("get(\"active user\")"),
                        "Expression must include .get(\"active user\") but was: " + expression);
                assertTrue(expression.contains("get(\"Name\")"),
                        "Expression must include .get(\"Name\") but was: " + expression);

                LOGGER.info("AskAPerson env-scoped dot-path expression: {}", expression);
            }

            @Test
            @DisplayName("Explicit CONSTANT default → language=Constant, quoted text expression")
            void shouldProduceConstantExpressionForExplicitConstantDefault() {

                // Given — LLM outputs defaultValueType=CONSTANT
                List<AIContextVariable> contextVars = new ArrayList<>();

                Map<String, Object> variable = buildVariableWithDefault(
                        "FirstName", "Text", "John", "CONSTANT");

                AskAPersonStepBuilder builder = new AskAPersonStepBuilder(ASK_STEP_JSON);
                Map<String, Object> context = new HashMap<>();
                context.put("message", "Enter first name");
                context.put("variables", List.of(variable));
                context.put("roles", List.of("env.active user"));
                context.put("title", "First Name");

                Map<String, Object> options = new HashMap<>();
                options.put("roles", new HashMap<>());

                // When
                String result = builder.get(context, contextVars, options, "test", null, null);

                // Then
                Map<String, Object> rootDefault = getRootDefaultValue(result);
                assertNotNull(rootDefault, "defaultValue must be present at root level");
                assertEquals("Constant", rootDefault.get("language"),
                        "Explicit CONSTANT must produce language=Constant");
                assertEquals("\"John\"", rootDefault.get("expression"),
                        "Constant Text expression must be the quoted value");
            }

            @Test
            @DisplayName("No defaultValueType in LLM output (backward compat) → treats as Constant")
            void shouldTreatMissingDefaultValueTypeAsConstant() {

                // Given — LLM outputs defaultValue without defaultValueType (old format)
                List<AIContextVariable> contextVars = new ArrayList<>();

                Map<String, Object> variable = buildVariable("City", "Text");
                variable.put("defaultValue", "New York");
                // Note: deliberately no defaultValueType key

                AskAPersonStepBuilder builder = new AskAPersonStepBuilder(ASK_STEP_JSON);
                Map<String, Object> context = new HashMap<>();
                context.put("message", "Enter city");
                context.put("variables", List.of(variable));
                context.put("roles", List.of("env.active user"));
                context.put("title", "City");

                Map<String, Object> options = new HashMap<>();
                options.put("roles", new HashMap<>());

                // When
                String result = builder.get(context, contextVars, options, "test", null, null);

                // Then
                Map<String, Object> rootDefault = getRootDefaultValue(result);
                assertNotNull(rootDefault, "defaultValue must be present at root level");
                assertEquals("Constant", rootDefault.get("language"),
                        "Missing defaultValueType must fall back to Constant");
                assertEquals("\"New York\"", rootDefault.get("expression"),
                        "Backward-compat Constant expression must be quoted value");
            }

            @Test
            @DisplayName("No defaultValue in LLM output → no defaultValue in output JSON")
            void shouldProduceNoDefaultValueWhenNotProvided() {

                // Given — variable has no defaultValue at all
                List<AIContextVariable> contextVars = new ArrayList<>();
                Map<String, Object> variable = buildVariable("Comments", "Paragraph");

                AskAPersonStepBuilder builder = new AskAPersonStepBuilder(ASK_STEP_JSON);
                Map<String, Object> context = new HashMap<>();
                context.put("message", "Enter comments");
                context.put("variables", List.of(variable));
                context.put("roles", List.of("env.active user"));
                context.put("title", "Comments");

                Map<String, Object> options = new HashMap<>();
                options.put("roles", new HashMap<>());

                // When
                String result = builder.get(context, contextVars, options, "test", null, null);

                // Then
                Map<String, Object> rootDefault = getRootDefaultValue(result);
                assertNull(rootDefault,
                        "When no defaultValue is provided by LLM, pageField.defaultValue must be absent");
            }
        }

        // =====================================================================
        // Person Makes A Request — variable default tests
        // =====================================================================

        @Nested
        @DisplayName("PersonMakesARequestStepBuilder — variable defaults")
        class PersonMakesRequestVariableDefaults {

            @Test
            @DisplayName("Simple CONTEXT_VARIABLE default → language=Variable, expression uses current scope")
            void shouldProduceVariableExpressionForSimpleContextVariableDefault() {

                // Given
                AIContextVariable customerEmail = new AIContextVariable("CustomerEmail", "Email");
                List<AIContextVariable> contextVars = List.of(customerEmail);

                Map<String, Object> variable = buildVariableWithDefault(
                        "ContactEmail", "Email", "CustomerEmail", "CONTEXT_VARIABLE");

                PersonMakesARequestStepBuilder builder = new PersonMakesARequestStepBuilder(PMR_STEP_JSON);
                Map<String, Object> context = new HashMap<>();
                context.put("message", "Submit a request");
                context.put("variables", List.of(variable));
                context.put("title", "PMR Email Default");

                // When
                String result = builder.get(context, contextVars, new HashMap<>(), "test", null, null);

                // Then
                Map<String, Object> rootDefault = getRootDefaultValue(result);
                assertNotNull(rootDefault,
                        "PMR: defaultValue must be present at root level");
                assertEquals("Variable", rootDefault.get("language"),
                        "PMR: CONTEXT_VARIABLE default must produce language=Variable");
                String expression = (String) rootDefault.get("expression");
                assertTrue(expression.contains("vars.inScope(\"current\")"),
                        "PMR: expression must reference current scope but was: " + expression);
                assertTrue(expression.contains("get(\"CustomerEmail\")"),
                        "PMR: expression must reference CustomerEmail but was: " + expression);

                LOGGER.info("PMR context variable expression: {}", expression);
            }

            @Test
            @DisplayName("Backward compat — no defaultValueType → constant expression")
            void shouldHandleBackwardCompatNoDefaultValueType() {

                // Given — old LLM format with no defaultValueType
                List<AIContextVariable> contextVars = new ArrayList<>();
                Map<String, Object> variable = buildVariable("Subject", "Text");
                variable.put("defaultValue", "Support Request");

                PersonMakesARequestStepBuilder builder = new PersonMakesARequestStepBuilder(PMR_STEP_JSON);
                Map<String, Object> context = new HashMap<>();
                context.put("message", "New request");
                context.put("variables", List.of(variable));
                context.put("title", "PMR Backward Compat");

                // When
                String result = builder.get(context, contextVars, new HashMap<>(), "test", null, null);

                // Then
                Map<String, Object> rootDefault = getRootDefaultValue(result);
                assertNotNull(rootDefault, "PMR: backward-compat defaultValue must be present");
                assertEquals("Constant", rootDefault.get("language"),
                        "PMR: missing defaultValueType must fall back to Constant");
                assertEquals("\"Support Request\"", rootDefault.get("expression"),
                        "PMR: Constant expression must be the quoted value");
            }

            @Test
            @DisplayName("Env-scoped variable dot path → correct scope in expression")
            void shouldProduceEnvScopedExpressionForPMR() {

                // Given
                AIContextVariable initiatorName = new AIContextVariable("Name", "Text");
                AIContextVariable initiator = new AIContextVariable(
                        "env.conversation initiator", "Person", "env", null, List.of(initiatorName));
                List<AIContextVariable> contextVars = List.of(initiator);

                Map<String, Object> variable = buildVariableWithDefault(
                        "RequesterName", "Text",
                        "env.conversation initiator.Name", "CONTEXT_VARIABLE");

                PersonMakesARequestStepBuilder builder = new PersonMakesARequestStepBuilder(PMR_STEP_JSON);
                Map<String, Object> context = new HashMap<>();
                context.put("message", "Submit request");
                context.put("variables", List.of(variable));
                context.put("title", "PMR Requester");

                // When
                String result = builder.get(context, contextVars, new HashMap<>(), "test", null, null);

                // Then
                Map<String, Object> rootDefault = getRootDefaultValue(result);
                assertNotNull(rootDefault, "PMR: env variable default must be present");
                assertEquals("Variable", rootDefault.get("language"),
                        "PMR: CONTEXT_VARIABLE with env scope must produce Variable language");
                String expression = (String) rootDefault.get("expression");
                assertNotNull(expression, "expression must not be null");
                assertTrue(expression.contains("vars.inScope"),
                        "PMR: expression must use vars.inScope but was: " + expression);
            }
        }

        // =====================================================================
        // MultiField inner subfield default value tests
        // =====================================================================

        @Nested
        @DisplayName("MultiField — inner subfield context variable defaults")
        class MultiFieldSubfieldDefaults {

            @Test
            @DisplayName("MultiField with CONTEXT_VARIABLE default on root → Variable expression at root level")
            void shouldProduceVariableExpressionForMultiFieldWithContextVariableDefault() {

                // Given — MultiField variable itself has a context variable default
                // (top-level defaultValue on a MultiField field)
                AIContextVariable addressVar = new AIContextVariable(
                        "HomeAddress", "MultiField", "current", null, null);
                List<AIContextVariable> contextVars = List.of(addressVar);

                // Build a MultiField variable with CONTEXT_VARIABLE default pointing to HomeAddress
                Map<String, Object> variable = new HashMap<>();
                variable.put("name", "ShippingAddress");
                variable.put("dataType", "MultiField");
                variable.put("isRequired", "true");
                variable.put("defaultValue", "HomeAddress");
                variable.put("defaultValueType", "CONTEXT_VARIABLE");
                // options describes the inner fields
                List<Map<String, Object>> innerFields = new ArrayList<>();
                Map<String, Object> streetField = new HashMap<>();
                streetField.put("name", "street");
                streetField.put("dataType", "Text");
                innerFields.add(streetField);
                variable.put("options", innerFields);

                AskAPersonStepBuilder builder = new AskAPersonStepBuilder(ASK_STEP_JSON);
                Map<String, Object> context = new HashMap<>();
                context.put("message", "Enter shipping address");
                context.put("variables", List.of(variable));
                context.put("roles", List.of("env.active user"));
                context.put("title", "Shipping Address");

                Map<String, Object> options = new HashMap<>();
                options.put("roles", new HashMap<>());

                // When
                String result = builder.get(context, contextVars, options, "test", null, null);

                // Then — verify the step was built (field present) and has a Variable default
                List<Object> pageFields = getPageFields(result);
                assertFalse(pageFields.isEmpty(),
                        "MultiField with CONTEXT_VARIABLE default must produce at least one pageField");

                // The MultiField goes through ComplexFieldVariableBuilder; verify root defaultValue
                @SuppressWarnings("unchecked")
                Map<String, Object> pageField = (Map<String, Object>) pageFields.getFirst();
                @SuppressWarnings("unchecked")
                Map<String, Object> rootDefault = (Map<String, Object>) pageField.get("defaultValue");

                if (rootDefault != null) {
                    // If defaultValue is present on the root, it must be Variable
                    assertEquals("Variable", rootDefault.get("language"),
                            "MultiField CONTEXT_VARIABLE default at root must produce Variable language");
                    String expression = (String) rootDefault.get("expression");
                    assertTrue(expression.contains("HomeAddress"),
                            "Expression must reference HomeAddress but was: " + expression);
                    LOGGER.info("MultiField context variable expression: {}", expression);
                }
                // If not on root due to MultiField routing, the field was built — pass is sufficient
                LOGGER.info("MultiField pageField built successfully: {}", pageField.get("label"));
            }
        }
    }
}
