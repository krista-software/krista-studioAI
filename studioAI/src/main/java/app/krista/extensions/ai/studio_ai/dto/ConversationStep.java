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

import app.krista.extensions.ai.studio_ai.constants.Constants;
import app.krista.extensions.ai.studio_ai.step_json_builder.FieldJSONBuilder;
import com.google.gson.JsonSyntaxException;
import org.slf4j.LoggerFactory;

import java.util.*;

import static app.krista.extensions.ai.studio_ai.constants.Constants.CONDITION;
import static app.krista.extensions.ai.studio_ai.constants.KristaFieldTypeMap.YIELD_MAP;
import static app.krista.extensions.ai.studio_ai.step_json_builder.FieldJSONBuilder.getSubVarsExpression;
import static app.krista.extensions.ai.studio_ai.utils.StepUtils.isContextVariablePresent;

public class ConversationStep {
    private static final org.slf4j.Logger LOGGER = LoggerFactory.getLogger(ConversationStep.class);

    private static final String COLLECTION = """
            {
              "type": "Expression",
              "expression": "<<VARS_EXPRESSION>>",
              "yieldValue": "?[]",
              "language": "JavaScript",
              "consumedVariables": []
            }""";

    private static final String CONSTANT_INPUT = """
            {
              "type": "Expression",
              "expression": "<<VARS_EXPRESSION>>",
              "yieldValue": "<<YIELD_VALUE>>",
              "language": "<<LANGUAGE>>",
              "consumedVariables": []
            }""";

    private static final String VARIABLE_INPUT = """
            {
              "type": "Expression",
              "expression": "<<VARS_EXPRESSION>>",
              "yieldValue": "<<YIELD_VALUE>>",
              "language": "Variable",
              "consumedVariables": []
            }""";

    private static final String EXPRESSION_SWITCH = """
            {
              "type": "Expression",
              "expression": "<<EXPRESSION>>",
              "yieldValue": "Text",
              "language": "JavaScript",
              "consumedVariables": []
            }""";

    private static final String CONDITION_BRANCH = """
            {
              "type": "ConditionalBranch",
              "branch": "<<VARIABLE_NAME>>",
              "condition": {
                "type": "Expression",
                "expression": "<<EXPRESSION>>",
                "yieldValue": "?",
                "language": "Variable",
                "consumedVariables": []
              }
            }""";

    private static final String EXPRESSION = """
            {
              "type": "Expression",
              "expression": "<<EXPRESSION>>",
              "yieldValue": "Boolean",
              "language": "Formula",
              "consumedVariables": []
            }""";

    private static final String CONSTANT_EXPRESSION = "{\n" +
            "  \"type\": \"Expression\",\n" +
            "  \"expression\": \"<<EXPRESSION>>\",\n" +
            "  \"yieldValue\": \"Boolean\",\n" +
            "  \"language\": \"Constant\",\n" +
            "  \"consumedVariables\": []\n" +
            "}";

    private static final String INFO_ITEM = "{\n" +
            "        \"infoType\": \"<<INFO_TYPE>>\",\n" +
            "        \"operationType\": \"<<OPERATION_TYPE>>\",\n" +
            "        \"variable\": \"<<VARIABLE>>\",\n" +
            "        \"frame\": \"<<FRAME>>\",\n" +
            "        \"allowSystemDelete\": \"false\",\n" +
            "        \"parentMap\": \"{}\",\n" +
            "        \"value\": \"<<VALUE>>\",\n" +
            "        \"field\": {\n" +
            "          \"name\": \"<<NAME>>\",\n" +
            "          \"fieldType\": \"<<FIELD_TYPE>>\",\n" +
            "          \"attributes\": {\n" +
            "            \"visualWidth\": \"S\",\n" +
            "            \"trim\": true\n" +
            "          },\n" +
            "          \"options\": {\n" +
            "            \"required\": {\n" +
            "              \"fieldType\": \"Boolean\",\n" +
            "              \"value\": true\n" +
            "            },\n" +
            "            \"nlpHints\": {\n" +
            "              \"fieldType\": \"TypedValue[]\",\n" +
            "              \"value\": [\n" +
            "                \n" +
            "              ]\n" +
            "            }\n" +
            "          }\n" +
            "        }";

    private static final String EXPRESSION_KEY = "<<EXPRESSION>>";
    private final String id;
    private String title;
    private final List<String> branch;
    private final String nextStepId;
    private final String type;
    private final Map<String, Object> attributes;
    private final Map<String, Object> branchingGroups;
    private final List<Object> requests;
    private final List<Object> variables;
    private final Map<String, Object> translations;
    private final Map<String, Object> manageInfoConfig;

    public ConversationStep(String id, String title, List<String> branch, String nextStepId, String type,
                            Map<String, Object> attributes, Map<String, Object> branchingGroups, List<Object> variables,
                            List<Object> requests, Map<String, Object> translations, Map<String, Object> manageInfoConfig) {
        this.id = id;
        this.title = title;
        this.branch = branch;
        this.nextStepId = nextStepId;
        this.type = type;
        this.attributes = attributes;
        this.branchingGroups = branchingGroups;
        this.variables = variables;
        this.requests = requests;
        this.translations = translations;
        this.manageInfoConfig = manageInfoConfig;
    }

    @SuppressWarnings("unchecked")
    public void setMessage(String message) {
        Map<String, Object> messageTemplate = (Map<String, Object>) attributes.get("messageTemplate");
        messageTemplate.put("message", message);
    }

    @SuppressWarnings("unchecked")
    public void addVariable(String variableName, String variableType, Object options, List<AIContextVariable> contextVariables) {
        Map<String, Object> form = (Map<String, Object>) attributes.get("form");
        List<Map<String, Object>> pages = (List<Map<String, Object>>) form.get("pages");
        List<Object> pageFields = (List<Object>) pages.getFirst().get("pageFields");
        pageFields.add(FieldJSONBuilder.get(variableName, variableType, options, contextVariables));
    }

    @SuppressWarnings("unchecked")
    public void createVariable(String variableName, String variableType, Object options, boolean isRequired) {
        Map<String, Object> form = (Map<String, Object>) attributes.get("form");
        List<Map<String, Object>> pages = (List<Map<String, Object>>) form.get("pages");
        List<Object> pageFields = (List<Object>) pages.getFirst().get("pageFields");
        pageFields.add(FieldJSONBuilder.getNewVariable(variableName, variableType, options, isRequired));
    }

    @SuppressWarnings("unchecked")
    public void addRoles(List<String> roleIds) {
        List<Map<String, Object>> targetAudience = (List<Map<String, Object>>) attributes.get("targetAudience");
        if (targetAudience == null) {
            targetAudience = List.of(Map.of("roles", roleIds, "sendToConversationTimeline", true));
            attributes.put("targetAudience", targetAudience);
        } else {
            Map<String, Object> audience = targetAudience.getFirst();
            audience.put("roles", roleIds);
            audience.put("sendToConversationTimeline", true);
        }
    }

    @SuppressWarnings("unchecked")
    public void addPeopleVars(String peopleVar) {
        List<Map<String, Object>> targetAudience = (List<Map<String, Object>>) attributes.get("targetAudience");
        if (targetAudience == null) {
            Map<String, Object> audience = new HashMap<>();
            audience.put("peopleVars", Map.of(peopleVar, "com.krista.entity.system.Account"));
            audience.put("sendToConversationTimeline", true);
            targetAudience = List.of(audience);
            attributes.put("targetAudience", targetAudience);
        } else {
            Map<String, Object> audience = targetAudience.getFirst();
            Map<String, Object> peopleVars = (Map<String, Object>) audience.get("peopleVars");
            HashMap<String, Object> newAudience = new HashMap<>(audience);
            if (peopleVars == null) {
                newAudience.put("peopleVars", Map.of(peopleVar, "com.krista.entity.system.Account"));
            } else {
                HashMap<String, Object> newPeopleVars = new HashMap<>(peopleVars);
                newPeopleVars.put(peopleVar, "com.krista.entity.system.Account");
                newAudience.put("peopleVars", newPeopleVars);
            }
            newAudience.put("sendToConversationTimeline", true);
            attributes.put("targetAudience", List.of(newAudience));
        }
    }

    public void addLOOPVariable(String listVariable, List<AIContextVariable> contextVariables) {
        List<String> fieldNames = new LinkedList<>(Arrays.asList(listVariable.split("\\.")));
        attributes.put("collection", Constants.GSON.fromJson(COLLECTION.replaceAll("<<VARS_EXPRESSION>>", getSubVarsExpression(fieldNames, contextVariables, listVariable)), Map.class));
        attributes.put("currentIterationElement", "current.current " + fieldNames.getLast());
    }

    private static String getVarsExpression(String variableName) {
        return "vars.inScope(\\\\\"current\\\\\").get(\\\\\"" + variableName + "\\\\\")";
    }

    @SuppressWarnings("unchecked")
    public void addCron(String cron) {
        List<Map<String, Object>> schedules = (List<Map<String, Object>>) attributes.get("schedules");
        schedules.getFirst().put("cron", cron);
    }

    @SuppressWarnings("unchecked")
    public void setRequestInputExpressions(List<AIContextVariable> contextVariables, List<Map<String, String>> inputs) {
        if (inputs == null || inputs.isEmpty()) {
            return;
        }
        Map<String, Object> requestInputExpressions = (Map<String, Object>) attributes.get("requestInputExpressions");
        for (Map<String, String> input : inputs) {
            String value = input.get("value");
            if (value == null || value.isBlank()) continue;

            String valueType = input.getOrDefault("valueType", "Text");
            valueType = valueType.substring(valueType.lastIndexOf('.') + 1);

            String matchedInput = input.get("matchedInput");
            if (matchedInput == null || matchedInput.isBlank()) continue;

            if ("Variable".equals(input.get("type"))) {
                if (isContextVariablePresent(contextVariables, value)) {
                    List<String> fieldNames = new LinkedList<>(Arrays.asList(input.get("value").split("\\.")));
                    String varsExpression = getSubVarsExpression(fieldNames, contextVariables, value);
                    String yieldValue = YIELD_MAP.getOrDefault(valueType, "Text");
                    requestInputExpressions.put(matchedInput, Constants.GSON.fromJson(VARIABLE_INPUT.replaceAll("<<VARS_EXPRESSION>>", varsExpression)
                            .replaceAll("<<YIELD_VALUE>>", yieldValue), Map.class));
                }
            } else {
                String language = switch (valueType.toLowerCase()) {
                    case "text", "paragraph", "richtext", "label" -> "RichText";
                    default -> "Constant";
                };
                requestInputExpressions.put(matchedInput, Constants.GSON.fromJson(
                        CONSTANT_INPUT.replaceAll("<<VARS_EXPRESSION>>", value)
                                .replaceAll("<<LANGUAGE>>", language)
                                .replaceAll("<<YIELD_VALUE>>", YIELD_MAP.getOrDefault(valueType, "Text")),
                        Map.class));
            }
        }
        attributes.put("requestInputExpressions", requestInputExpressions);
    }

    public void setRequest(Map<String, Object> request) {
        attributes.put("request", request);
    }

    public void setInvokerId(String invokerId) {
        attributes.put("extensionInvoker", invokerId);
    }

    public void addScheduleType(String scheduleType) {
        attributes.put("scheduleType", scheduleType);
    }

    public void setPaths(List<String> paths) {
        HashMap<String, Object> pathMap = new HashMap<>();
        paths.forEach(path -> pathMap.put(path, "CS_DUMMY_STEP_ID"));
        branchingGroups.put("paths", pathMap);
    }

    public void setConditionType(String conditionType) {
        attributes.put("conditionType", conditionType);
    }

    public void setSwitchTypeCondition(String variableName) {
        if (variableName == null) {
            attributes.put(CONDITION, "");
        }
        String expression = EXPRESSION_SWITCH.replaceAll(EXPRESSION_KEY, getVarsExpression(variableName));
        attributes.put(CONDITION, Constants.GSON.fromJson(expression, Map.class));
    }

    public void setDataPresentCondition(List<String> pathBasedOnValuePresent) {
        List<Map<String, Object>> data = new ArrayList<>();
        pathBasedOnValuePresent.forEach(value -> data.add(getConditionalBranch(value)));
        attributes.put("dataPresentConditions", data);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> getConditionalBranch(String variableName) {
        String condition = CONDITION_BRANCH.replaceAll("<<VARIABLE_NAME>>", variableName).replaceAll(EXPRESSION_KEY, getVarsExpression(variableName));
        return Constants.GSON.fromJson(condition, Map.class);
    }

    @SuppressWarnings("unchecked")
    public void setCondition(Map<String, Object> expression) {
        Map<String, Object> mp = new HashMap<>();
        try {
            mp = Constants.GSON.fromJson(EXPRESSION, Map.class);
            if (expression == null) {
                mp.put("expression", "");
            } else {
                mp.put("expression", Constants.GSON.toJson(expression));
            }
        } catch (JsonSyntaxException e) {
            LOGGER.error("Failed to parse EXPRESSION as JSON: {}", e.getMessage(), e);
            mp.put("expression", "");
        }
        attributes.put(CONDITION, mp);
    }

    public void setLoopingType(String type) {
        attributes.put("loopingType", type);
    }

    public String getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public void setNewTitle(String newTitle) {
        this.title = newTitle;
    }

    public ConversationStep setTitle(String title) {
        return new ConversationStep(id, title, branch, nextStepId, type, attributes,
                branchingGroups, variables, requests, translations, manageInfoConfig);
    }

    public String getType() {
        return type;
    }

    public Map<String, Object> getAttributes() {
        return attributes;
    }

    public List<Object> getVariables() {
        return variables;
    }

    public void setSwitchConstant(String bool) {
        String expression = CONSTANT_EXPRESSION.replaceAll(EXPRESSION_KEY, bool);
        attributes.put(CONDITION, Constants.GSON.fromJson(expression, Map.class));
    }

    public void setMaxLoopCount(Object maxLoopCount) {
        int count = parseMaxLoopCount(maxLoopCount);
        attributes.put("maxLoopCount", Math.min(10000, Math.max(0, count)));
    }

    private int parseMaxLoopCount(Object maxLoopCount) {
        if (maxLoopCount instanceof Number number) {
            return number.intValue();
        } else if (maxLoopCount instanceof String str) {
            try {
                return Integer.parseInt(str);
            } catch (NumberFormatException e) {
                LOGGER.error("Invalid maxLoopCount value: {}", str);
            }
        }
        return 500;
    }


    @SuppressWarnings("unchecked")
    public void setSwitchVariable(String variableName) {
        Map<String, Object> mp = Constants.GSON.fromJson(VARIABLE_INPUT, Map.class);
        List<String> fieldNames = new LinkedList<>(Arrays.asList(variableName.split("\\.")));
        StringBuilder expression = new StringBuilder("vars.inScope(\"current\")");
        fieldNames.forEach(field -> expression.append(".get(\"").append(field).append("\")"));
        mp.put("expression", expression);
        mp.put("yieldValue", "Boolean");
        attributes.put(CONDITION, mp);
    }

    public List<String> getBranch() {
        return branch;
    }

    public void setInfoItems(List<Map<String, Object>> infoItems) {
        attributes.put("infoItems", infoItems);
    }
}
