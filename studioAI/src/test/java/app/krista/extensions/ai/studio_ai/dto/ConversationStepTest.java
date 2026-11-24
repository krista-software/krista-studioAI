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

package app.krista.extensions.ai.studio_ai.dto;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@Disabled
class ConversationStepTest {

    private ConversationStep conversationStep;
    private String id;
    private String title;
    private String type;
    private Map<String, Object> attributes;
    private Map<String, Object> branchingGroups;
    private List<Object> variables;

    @BeforeEach
    void setUp() {
        id = "testId";
        title = "testTitle";
        List<String> branch = new ArrayList<>();
        String nextStepId = "nextStepId";
        type = "testType";
        attributes = new HashMap<>();
        branchingGroups = new HashMap<>();
        List<Object> requests = new ArrayList<>();
        variables = new ArrayList<>();
        Map<String, Object> translations = new HashMap<>();
        Map<String, Object> manageInfoConfig = new HashMap<>();

        conversationStep = new ConversationStep(id, title, branch, nextStepId, type, attributes, branchingGroups, variables, requests, translations, manageInfoConfig);
    }

    @Test
    void testSetMessage() {
        Map<String, Object> messageTemplate = new HashMap<>();
        attributes.put("messageTemplate", messageTemplate);
        String message = "Hello World";

        conversationStep.setMessage(message);

        assertEquals("Hello World", messageTemplate.get("message"));
    }

    @Test
    void testAddVariable() {
        Map<String, Object> form = new HashMap<>();
        Map<String, Object> page = new HashMap<>();
        List<Map<String, Object>> pages = new ArrayList<>();
        List<Object> pageFields = new ArrayList<>();

        page.put("pageFields", pageFields);
        pages.add(page);
        form.put("pages", pages);
        attributes.put("form", form);

        conversationStep.addVariable("Text", "Text", null, new ArrayList<>());

        assertEquals(1, pageFields.size());
    }

    @SuppressWarnings("unchecked")
    @Test
    void testAddRoles_NewTargetAudience() {
        List<String> roleIds = Arrays.asList("role1", "role2");

        conversationStep.addRoles(roleIds);

        List<Map<String, Object>> targetAudience = (List<Map<String, Object>>) attributes.get("targetAudience");
        assertNotNull(targetAudience);
        assertEquals(roleIds, targetAudience.getFirst().get("roles"));
    }

    @Test
    void testAddRoles_ExistingTargetAudience() {
        List<Map<String, Object>> targetAudience = new ArrayList<>();
        Map<String, Object> audience = new HashMap<>();
        targetAudience.add(audience);
        attributes.put("targetAudience", targetAudience);

        List<String> roleIds = Arrays.asList("role1", "role2");

        conversationStep.addRoles(roleIds);

        assertEquals(roleIds, targetAudience.getFirst().get("roles"));
    }

    @SuppressWarnings("unchecked")
    @Test
    void testAddPeopleVars_NewTargetAudience() {
        String peopleVar = "person1";

        conversationStep.addPeopleVars(peopleVar);

        List<Map<String, Object>> targetAudience = (List<Map<String, Object>>) attributes.get("targetAudience");
        assertNotNull(targetAudience);
        Map<String, Object> audience = targetAudience.getFirst();
        Map<String, Object> peopleVars = (Map<String, Object>) audience.get("peopleVars");
        assertEquals("com.krista.entity.system.Account", peopleVars.get(peopleVar));
    }

    @Test
    void testAddLOOPVariable() {
        String listVariable = "listVariable";

        conversationStep.addLOOPVariable(listVariable, new ArrayList<>());

        assertEquals("current.current " + listVariable, attributes.get("currentIterationElement"));
        assertNotNull(attributes.get("collection"));
    }

    @Test
    void testAddCron() {
        List<Map<String, Object>> schedules = new ArrayList<>();
        Map<String, Object> schedule = new HashMap<>();
        schedules.add(schedule);
        attributes.put("schedules", schedules);

        String cron = "0 0 * * *";

        conversationStep.addCron(cron);

        assertEquals(cron, schedule.get("cron"));
    }

    @Test
    void testSetRequestInputExpressions() {
        List<Map<String, Object>> inputs = new ArrayList<>();
        Map<String, Object> input = new HashMap<>();
        input.put("matchedInput", "input1");
        input.put("value", "value1");
        inputs.add(input);

        List<AIContextVariable> contextVariables = new ArrayList<>();
        Map<String, Object> requestInputExpressions = new HashMap<>();
        attributes.put("requestInputExpressions", requestInputExpressions);

        conversationStep.setRequestInputExpressions(contextVariables, inputs,null);

        assertNotNull(requestInputExpressions.get("input1"));
    }

    @Test
    void testSetRequest() {
        Map<String, Object> request = new HashMap<>();
        request.put("key", "value");

        conversationStep.setRequest(request);

        assertEquals(request, attributes.get("request"));
    }

    @Test
    void testSetInvokerId() {
        String invokerId = "invoker123";

        conversationStep.setInvokerId(invokerId);

        assertEquals(invokerId, attributes.get("extensionInvoker"));
    }

    @Test
    void testAddScheduleType() {
        String scheduleType = "DAILY";

        conversationStep.addScheduleType(scheduleType);

        assertEquals(scheduleType, attributes.get("scheduleType"));
    }

    @SuppressWarnings("unchecked")
    @Test
    void testSetPaths() {
        List<String> paths = Arrays.asList("path1", "path2");

        conversationStep.setPaths(paths);

        Map<Object, Object> pathMap = (Map<Object, Object>) branchingGroups.get("paths");
        assertNotNull(pathMap);
        assertEquals("CS_DUMMY_STEP_ID", pathMap.get("path1"));
    }

    @Test
    void testSetConditionType() {
        String conditionType = "IF";

        conversationStep.setConditionType(conditionType);

        assertEquals(conditionType, attributes.get("conditionType"));
    }

    @Test
    void testSetSwitchTypeCondition() {
        String variableName = "variableName";

        conversationStep.setSwitchTypeCondition(variableName);

        assertNotNull(attributes.get("condition"));
    }

    @SuppressWarnings("unchecked")
    @Test
    void testSetDataPresentCondition() {
        List<String> pathBasedOnValuePresent = Arrays.asList("var1", "var2");

        conversationStep.setDataPresentCondition(pathBasedOnValuePresent);

        List<Map<String, Object>> data = (List<Map<String, Object>>) attributes.get("dataPresentConditions");
        assertNotNull(data);
        assertEquals(2, data.size());
    }

    @Test
    void testSetCondition() {
        Map<String, Object> expression = new HashMap<>();
        expression.put("key", "value");

        conversationStep.setCondition(expression);

        assertNotNull(attributes.get("condition"));
    }

    @Test
    void testGetId() {
        assertEquals(id, conversationStep.getId());
    }

    @Test
    void testGetTitle() {
        assertEquals(title, conversationStep.getTitle());
    }

    @Test
    void testGetType() {
        assertEquals(type, conversationStep.getType());
    }

    @Test
    void testGetAttributes() {
        assertEquals(attributes, conversationStep.getAttributes());
    }

    @Test
    void testGetVariables() {
        assertEquals(variables, conversationStep.getVariables());
    }

}
