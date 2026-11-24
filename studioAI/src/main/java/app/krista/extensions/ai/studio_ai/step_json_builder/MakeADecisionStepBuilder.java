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
import app.krista.extensions.ai.studio_ai.constants.Constants;
import app.krista.extensions.ai.studio_ai.constants.FunctionCategoryResolver;
import app.krista.extensions.ai.studio_ai.cost.LLMCallType;
import app.krista.extensions.ai.studio_ai.cost.LLMCostTracker;
import app.krista.extensions.ai.studio_ai.deserializers.ConversationStepDeserializer;
import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import app.krista.extensions.ai.studio_ai.dto.ConversationStep;
import app.krista.extensions.ai.studio_ai.prompts.NestedFormulaPrompt;
import app.krista.extensions.ai.studio_ai.prompts.PromptBuilder;
import app.krista.extensions.ai.studio_ai.service.LLMService;
import app.krista.extensions.ai.studio_ai.utils.LenientJsonParser;
import app.krista.ksdk.entities.Entities;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.Constants.*;

@SuppressWarnings("unchecked")
public class MakeADecisionStepBuilder implements StepJSONBuilder {
    private final String stepJson;
    private static final String PATH_VARIABLE = "pathVariable";
    private static final String PATHS = "paths";
    private static final String PATH_BASED_ON_VALUE_PRESENT = "pathBasedOnValuePresent";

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
    private static final Logger LOGGER = LoggerFactory.getLogger(MakeADecisionStepBuilder.class);

    public MakeADecisionStepBuilder(String stepJson) {
        this.stepJson = stepJson;
    }

    @SuppressWarnings("unchecked")
    @Override
    public String get(Map<String, Object> context, List<AIContextVariable> contextVariables, Map<String, Object> optionsSettings, String query, LLMService llmService, Entities registry) {
        Gson gson = new GsonBuilder()
                .registerTypeAdapter(ConversationStep.class, new ConversationStepDeserializer())
                .disableHtmlEscaping()
                .create();
        ConversationStep step = gson.fromJson(stepJson, ConversationStep.class);
        try {

            // condition
            String condition = (String) context.get(Constants.CONDITION);
            if (condition != null || context.isEmpty()) {
                // TODO: implement condition handler
                Map<String, Object> expression = getExpression(query, contextVariables, optionsSettings, llmService);
                step.setCondition(expression);
            }

            // path based on value
            String pathVariable = (String) context.get(PATH_VARIABLE);
            if (pathVariable != null) {
                List<String> paths = (List<String>) context.get(PATHS);
                step.setConditionType("switchCase");
                step.setSwitchTypeCondition(pathVariable);
                step.setPaths(paths);
            }

            // path based on presence of value
            List<String> pathBasedOnValuePresent = (List<String>) context.get(PATH_BASED_ON_VALUE_PRESENT);
            if (pathBasedOnValuePresent != null) {
                step.setConditionType("dataPresent");
                step.setDataPresentCondition(pathBasedOnValuePresent);
            }
            String title = (String) context.get(TITLE);
            step.setNewTitle(title);
            return gson.toJson(step);
        } catch (Exception e) {
            LOGGER.error("Error generating ConversationStep for query: {}. Error: {}", query, e.getMessage(), e);
            return gson.toJson(step);  // Return partial result in case of error
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> getExpression(String query, List<AIContextVariable> contextVariables, Map<String, Object> optionsSettings, LLMService llmService) {
        Map<String, Object> category = getCategory(query, contextVariables, llmService);
        if (category == null) return null;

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

    public static Map<String, Object> getCategory(String query, List<AIContextVariable> contextVariables, LLMService llmService) {
        String prompt = NestedFormulaPrompt.get(query, contextVariables);

        // Tag the nested-formula resolution LLM call for cost tracking
        LLMCostTracker.setCallType(LLMCallType.STEP_GENERATION);
        // call LLM
        String answer = llmService.getAnswerFromLLM(List.of(prompt), query);

        Map<String, Object> category = LenientJsonParser.parseLenientJsonToMap(answer);

        if (category.get(FUNCTION_NAME) == null || category.get(FUNCTION_NAME).toString().isBlank() || category.get("type") == null) {
            return null;
        }
        return category;
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> getArgumentExpression(Map<String, Object> arg, String argLabel, List<AIContextVariable> contextVariables, Map<String, Object> optionsSettings, LLMService llmService) {
        if(arg == null) {
            return null;
        }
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
                // Tag the function-category resolution LLM call for cost tracking
                LLMCostTracker.setCallType(LLMCallType.STEP_GENERATION);
                String answer = llmService.getAnswerFromLLM(List.of(promptBuilder.build()), arg.toString());
                Map<String, Object> function = LenientJsonParser.parseLenientJsonToMap(answer);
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
        LOGGER.error("MakeADecisionStepBuilder: return null from getArgumentExpression");
        return null;
    }

    @SuppressWarnings("unchecked")
    private static void handleFunctionArgument(List<Map<String, Object>> arguments, Map<String, Object> function, List<AIContextVariable> contextVariables, Map<String, Object> optionsSettings, LLMService llmService) {
        int argNumber = 0;
        for (Map<String, Object> arg : arguments) {
            if ("constant".equalsIgnoreCase(arg.get("type").toString())) {
                argNumber += 1;
                continue;
            }
            Map<String, Object> function1 = ((List<Map<String, Object>>) function.get("children")).getFirst();
            String argLabel = (String) ((List<Map<String, Object>>) function1.get("children")).get(argNumber).get("argLabel");
            if (argLabel == null) {
                argLabel = "arg" + argNumber;
            }
            Map<String, Object> argumentExpression = getArgumentExpression(arg, argLabel, contextVariables, optionsSettings, llmService);
            if (argumentExpression == null) {
                continue;
            }
            if ("function".equalsIgnoreCase(arg.get("type").toString())) {
                ((List<Map<String, Object>>) function1.get("children")).set(argNumber, ((List<Map<String, Object>>) argumentExpression.get("children")).getFirst());

            } else {
                ((List<Map<String, Object>>) function1.get("children")).set(argNumber, argumentExpression);
            }
            argNumber += 1;
        }
    }

    private static Map<String, Object> resolveFunctionForDate(Map<String, Object> optionsSettings, String functionName, String answer, Map<String, Object> function) {
        if (FunctionCategoryResolver.get(functionName).equals(FunctionCategoryResolver.FunctionCategory.DATE)) {
            Map<String, Object> map = LenientJsonParser.parseLenientJsonToMap(answer);
            Map<String, String> dateMap = (Map<String, String>) map.get("dateMap");
            String expression = GSON.toJson(map.get("expression"));
            if (dateMap != null && !dateMap.isEmpty()) {
                for (Map.Entry<String, String> entry : dateMap.entrySet()) {
                    String zone = (String) optionsSettings.get("KristaTimeZone");
                    ZoneId zoneId = zone == null ? ZoneId.of("UTC") : ZoneId.of(zone);
                    DateTimeFormatter formatterDateTime = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm").withZone(zoneId);
                    DateTimeFormatter formatterDateTimeWithSeconds = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm:ss").withZone(zoneId);
                    DateTimeFormatter formatterDateOnly = DateTimeFormatter.ofPattern("dd-MM-yyyy").withZone(zoneId);

                    long epochTime = -1;
                    try {
                        // Try parsing as date with time (no seconds)
                        LocalDateTime localDateTime = LocalDateTime.parse(entry.getValue(), formatterDateTime);
                        epochTime = localDateTime.atZone(zoneId).toEpochSecond() * 1000;
                    } catch (DateTimeParseException e1) {
                        try {
                            // Try parsing as date with time (with seconds)
                            LocalDateTime localDateTime = LocalDateTime.parse(entry.getValue(), formatterDateTimeWithSeconds);
                            epochTime = localDateTime.atZone(zoneId).toEpochSecond() * 1000;
                        } catch (DateTimeParseException e2) {
                            try {
                                // Try parsing as date only
                                LocalDate localDate = LocalDate.parse(entry.getValue(), formatterDateOnly);
                                epochTime = localDate.atStartOfDay(zoneId).toEpochSecond() * 1000;
                            } catch (DateTimeParseException e3) {
                                LOGGER.error("Failed to parse date: {}", entry.getValue(), e3);
                            }
                        }
                    }
                    if (epochTime != -1) {
                        expression = expression.replaceAll("\"" + entry.getKey() + "\"", String.valueOf(epochTime));
                    }
                }
            }
            function = GSON.fromJson(expression, Map.class);
        }
        return function;
    }
}
