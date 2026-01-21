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

import app.krista.extensions.ai.studio_ai.ArgumentProvider;
import app.krista.extensions.ai.studio_ai.ValueTypeResolver;
import app.krista.extensions.ai.studio_ai.constants.FunctionCategoryResolver;
import app.krista.extensions.ai.studio_ai.deserializers.ConversationStepDeserializer;
import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import app.krista.extensions.ai.studio_ai.dto.ConversationStep;
import app.krista.extensions.ai.studio_ai.prompts.NestedFormulaPrompt;
import app.krista.extensions.ai.studio_ai.prompts.PromptBuilder;
import app.krista.extensions.ai.studio_ai.service.LLMService;
import app.krista.ksdk.entities.Entities;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.Constants.*;
import static app.krista.extensions.ai.studio_ai.utils.StepUtils.isContextVariablePresent;

@SuppressWarnings("unchecked")
public class LOOPStepBuilder implements StepJSONBuilder {

    private final String stepJSON;

    private static final String FORMULA_BUILDER_WRAP = """
            {
              "argLabel": "arg1",
              "children": [
                {
                  "argLabel": "arg1",
                  "children": [
                    {
                      "argLabel": "arg2",
                      "children": null,
                      "type": "Expression",
                      "valueType": "Boolean"
                    }
                  ],
                  "operator": "EQ",
                  "type": "Condition",
                  "valueType": "Boolean"
                }
              ],
              "operator": "AND",
              "type": "ConditionGroup",
              "valueType": "Boolean"
            }""";

    private static final String LIST_VARIABLE = "listVariable";

    private static final Logger LOGGER = LoggerFactory.getLogger(LOOPStepBuilder.class);


    public LOOPStepBuilder(String stepJSON) {
        this.stepJSON = stepJSON;
    }

    @Override
    public String get(Map<String, Object> context, List<AIContextVariable> contextVariables, Map<String, Object> optionsSettings, String query, LLMService llmService, Entities registry) {
        Gson gson = new GsonBuilder()
                .registerTypeAdapter(ConversationStep.class, new ConversationStepDeserializer())
                .create();
        ConversationStep step = gson.fromJson(stepJSON, ConversationStep.class);
        try {
            String condition = context.get(CONDITION) == null ? null : context.get(CONDITION).toString();
            String listVariable = (String) context.get(LIST_VARIABLE);

            if (condition != null || context.isEmpty()) {
                step.setLoopingType(CONDITION);

                // Handle true/false conditions
                if ("true".equals(condition) || "false".equals(condition)) {
                    step.setSwitchConstant(condition);
                } else if (condition != null && isContextVariablePresent(contextVariables, condition)) {
                    step.setSwitchVariable(condition);
                } else {
                    // Get expression for the condition
                    Map<String, Object> expression = getExpression(query, contextVariables, optionsSettings, llmService);
                    step.setCondition(expression);
                }
                Object maxLoopCount = context.get("maxLoopCount");
                step.setMaxLoopCount(maxLoopCount);
            } else if (listVariable != null) {
                // Handle collection-based looping
                if (isContextVariablePresent(contextVariables, listVariable)) {
                    step.addLOOPVariable(listVariable, contextVariables);
                    step.setLoopingType("collection");
                } else {
                    LOGGER.warn("List variable '{}' not found in context variables.", listVariable);
                }
            }
            String title = (String) context.get(TITLE);
            step.setNewTitle(title);
            return gson.toJson(step);
        } catch (Exception cause) {
            LOGGER.error("Error generating ConversationStep for query: {}. Error: {}", query, cause.getMessage(), cause);
            return gson.toJson(step);  // Still return a partial result to avoid breaking flow
        }

    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> getExpression(String query, List<AIContextVariable> contextVariables, Map<String, Object> optionsSettings, LLMService llmService) {
        String prompt = NestedFormulaPrompt.get(query, contextVariables);

        // call LLM
        String answer = llmService.getAnswerFromLLM(List.of(prompt), query);

        Map<String, Object> category = GSON.fromJson(answer, Map.class);

        if (category.get(FUNCTION_NAME) == null || category.get(FUNCTION_NAME).toString().isBlank() || category.get("type") == null) {
            return null;
        }

        Map<String, Object> formula = GSON.fromJson(FORMULA_BUILDER_WRAP, Map.class);
        List<Map<String, Object>> children = (List<Map<String, Object>>) formula.get(CHILDREN);
        List<Map<String, Object>> subChildren = (List<Map<String, Object>>) children.getFirst().get(CHILDREN);
        Map<String, Object> expression = getArgumentExpression(category, "arg1", contextVariables, optionsSettings, llmService);
        String type = (String) category.get("type");
        if (expression == null) {
            return null;
        }
        if ("constant".equalsIgnoreCase(type) || "variable".equalsIgnoreCase(type)) {
            Map<String, Object> exp = Map.of(
                    "type", "Expression",
                    "valueType", "Text",
                    "argLabel", "arg1",
                    "children", List.of(expression)
            );
            subChildren.addFirst(exp);
        } else {
            subChildren.addFirst(expression);
        }

        return formula;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> getArgumentExpression(Map<String, Object> arg, String argLabel, List<AIContextVariable> contextVariables, Map<String, Object> optionsSettings, LLMService llmService) {
        String type = (String) arg.get("type");
        if (type == null) {
            return null;
        }
        switch (type.toLowerCase()) {
            case "constant":
                return ArgumentProvider.getConstant(ValueTypeResolver.get("Constant", (String) arg.get(FUNCTION_NAME)), argLabel, arg.get(FUNCTION_NAME));
            case "variable":
                String variableName = (String) arg.get(FUNCTION_NAME);
                try {
                    return ArgumentProvider.getVariable(argLabel, variableName, contextVariables);
                } catch (Exception cause) {
                    LOGGER.error("Failed to get variable: {}, argLabel: {}, error: {}", variableName, argLabel, cause.getMessage(), cause);
                    return null;
                }
            case "function":
                String functionName = (String) arg.get(FUNCTION_NAME);
                PromptBuilder promptBuilder = FunctionCategoryResolver.get(functionName, contextVariables, arg.toString());
                String answer = llmService.getAnswerFromLLM(List.of(promptBuilder.build()), arg.toString());
                Map<String, Object> function = GSON.fromJson(answer, Map.class);
                if (function.isEmpty()) {
                    LOGGER.error("getArgumentExpression: Got empty response from GPT in case of function {}", arg);
                    return null;
                }
                function = resolveFunctionForDate(optionsSettings, functionName, answer, function);
                Map<String, Object> children = ((List<Map<String, Object>>) function.get("children")).getFirst();
                if (children != null) {
                    children.put("argLabel", argLabel);
                    function.put("children", List.of(children));
                }
                List<Map<String, Object>> arguments = (List<Map<String, Object>>) arg.get("arguments");
                if (arguments == null) {
                    return function;
                }
                handleFunctionArgument(arguments, function, contextVariables, optionsSettings, llmService);
                return function;
        }
        LOGGER.error("LOOPStepBuilder: return null from getArgumentExpression");
        return null;
    }

    private static Map<String, Object> resolveFunctionForDate(Map<String, Object> optionsSettings, String functionName, String answer, Map<String, Object> function) {
        if (FunctionCategoryResolver.get(functionName).equals(FunctionCategoryResolver.FunctionCategory.DATE)) {
            Map<String, Object> map = GSON.fromJson(answer, Map.class);
            Map<String, String> dateMap = (Map<String, String>) map.get("dateMap");
            String expression = GSON.toJson(map.get("expression"));
            if (dateMap != null && !dateMap.isEmpty()) {
                for (Map.Entry<String, String> entry : dateMap.entrySet()) {
                    String zone = (String) optionsSettings.get("KristaTimeZone");
                    ZoneId zoneId = zone == null ? ZoneId.of("UTC") : ZoneId.of(zone);
                    DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm").withZone(zoneId);
                    LocalDateTime localDateTime = LocalDateTime.parse(entry.getValue(), formatter);

                    long epochTime = localDateTime.atZone(zoneId).toEpochSecond() * 1000;
                    expression = expression.replaceAll("\"" + entry.getKey() + "\"", String.valueOf(epochTime));
                }
            }
            function = GSON.fromJson(expression, Map.class);
        }
        return function;
    }

    @SuppressWarnings("unchecked")
    private static void handleFunctionArgument(List<Map<String, Object>> arguments, Map<String, Object> function, List<AIContextVariable> contextVariables, Map<String, Object> optionsSettings, LLMService llmService) {
        int argNumber = 0;
        for (Map<String, Object> arg : arguments) {
            if ("constant".equalsIgnoreCase(arg.get("type").toString())) {
                argNumber += 1;
                continue;
            }
            Map<String, Object> function1 = ((List<Map<String, Object>>) function.get(CHILDREN)).getFirst();
            String argLabel = (String) ((List<Map<String, Object>>) function1.get(CHILDREN)).get(argNumber).get("argLabel");
            if (argLabel == null) {
                argLabel = "arg" + argNumber;
            }
            Map<String, Object> argumentExpression = getArgumentExpression(arg, argLabel, contextVariables, optionsSettings, llmService);
            if ("function".equalsIgnoreCase(arg.get("type").toString())) {
                assert argumentExpression != null;
                ((List<Map<String, Object>>) function1.get(CHILDREN)).set(argNumber, ((List<Map<String, Object>>) argumentExpression.get(CHILDREN)).getFirst());

            } else {
                ((List<Map<String, Object>>) function1.get(CHILDREN)).set(argNumber, argumentExpression);
            }
            argNumber += 1;
        }
    }
}
