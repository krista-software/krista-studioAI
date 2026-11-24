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

package app.krista.extensions.ai.studio_ai.step_title.steps;

import app.krista.extensions.ai.studio_ai.dto.ConversationDefinition;
import app.krista.extensions.ai.studio_ai.dto.ConversationStep;
import app.krista.extensions.ai.studio_ai.service.LLMService;
import app.krista.extensions.ai.studio_ai.step_title.InlineManageInfoDetector;
import app.krista.extensions.ai.studio_ai.step_title.PathDataExtractor;
import app.krista.extensions.ai.studio_ai.step_title.StepDescriptionContext;
import com.google.gson.JsonObject;

import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.Constants.*;

@SuppressWarnings("unchecked")
public class MakeADecisionTitleGenerator extends BaseStepTitleGenerator {

    public MakeADecisionTitleGenerator(ConversationStep conversationStep,
                                       ConversationDefinition conversationDefinition,
                                       Map<String, Object> options,
                                       LLMService llmService,
                                       String pathFilter) {
        super(conversationStep, conversationDefinition, options, llmService, pathFilter);
    }

    @Override
    public String generateStepTitle() {
        String title = getTitleForDecisionStep();
        if (title.isBlank()) {
            title = getResponseFromLLM();
        }
        return title;
    }

    @Override
    public String extractAttributes() {
        JsonObject attributesJson = getTitleAndDescriptionAppendedPrompt();
        if (hasAttribute(CONDITION_TYPE)) {
            String conditionType = getStringAttribute(CONDITION_TYPE);
            attributesJson.addProperty(CONDITION_TYPE, conditionType);
        }
        return attributesJson.toString();
    }

    /**
     * Retrieves the title for the decision step based on the condition type.
     *
     * @return The title for the decision step.
     */
    private String getTitleForDecisionStep() {
        if (hasAttribute(CONDITION_TYPE)) {
            String conditionType = getStringAttribute(CONDITION_TYPE);
            return switch (conditionType) {
                case DATA_PRESENT -> getTitleForDataPresentInMakeADecision();
                case SWITCH_CASE -> getTitleForSwitchCaseInMakeADecision();
                case DECISION_TABLE -> getTitleForDecisionTable();
                case IF_ELSE -> getTitleForIfElseInMakeADecision();
                default -> throw new IllegalStateException("Unexpected value: " + conditionType);
            };
        } else if (hasAttribute(CONDITION)) {
            return getTitleForIfElseInMakeADecision();
        }
        return "";
    }

    /**
     * Generates the title for a decision based on a decision table.
     *
     * @return The title for the decision table step.
     */
    private String getTitleForDecisionTable() {
        StringBuilder title = new StringBuilder("Make a decision based on decision table");
        if (hasAttribute(DECISION_TABLE)) {
            Map<?, ?> decisionTable = getAttributeValue(DECISION_TABLE);
            if (decisionTable != null) {
                Object inputsObj = decisionTable.get("inputs");
                if (inputsObj instanceof List) {
                    title.append(" with inputs ");
                    ((List<?>) inputsObj).forEach(input -> title.append(removePrefix(String.valueOf(input))).append(","));
                    return title.substring(0, title.length() - 1);
                }
            }
        }
        return title.toString();
    }


    /**
     * Generates the title for a decision based on an if-else condition.
     *
     * @return The title for the if-else decision step.
     */
    private String getTitleForIfElseInMakeADecision() {
        Map<?, ?> condition = getAttributeValue(CONDITION);
        if (condition == null || condition.get(EXPRESSION) == null) {
            return "Make a decision based on specify condition";
        }
        String titleForExpression = getResponseFromLLM(String.valueOf(condition.get(EXPRESSION)),
                PROMPT_FOR_CONDITION);
        return "Make a decision based on " +
                (titleForExpression.isEmpty() ? "specify condition" : titleForExpression);
    }

    /**
     * Generates the title for a decision based on a switch-case condition.
     *
     * @return The title for the switch-case decision step.
     */
    private String getTitleForSwitchCaseInMakeADecision() {
        Map<?, ?> condition = getAttributeValue(CONDITION);
        if (condition == null || condition.get(EXPRESSION) == null) {
            return "Make a decision based on data";
        }
        String extractedValue = extractStringValue(String.valueOf(condition.get(EXPRESSION)));
        return "Make a decision based on " + (extractedValue.isEmpty() ? "data" : "value of " + extractedValue);
    }


    /**
     * Generates the title for a decision based on the presence of data.
     *
     * @return The title for the data presence decision step.
     */
    private String getTitleForDataPresentInMakeADecision() {
        StringBuilder title = new StringBuilder("Make a decision based on presence of ");
        if (hasAttribute(DATA_PRESENT_CONDITIONS)) {
            List<Map<?, ?>> conditionalBranches = getAttributeValue(DATA_PRESENT_CONDITIONS);
            if (conditionalBranches != null && !conditionalBranches.isEmpty()) {
                for (Map<?, ?> conditionalBranch : conditionalBranches) {
                    Object branch = conditionalBranch.get(BRANCH);
                    title.append(branch != null ? String.valueOf(branch) : "unknown").append(", ");
                }
                return title.substring(0, title.length() - 2);
            }
        }
        return title + "data";
    }

    @Override
    public String generateStepDescription() {
        return getResponseFromLLMForDescription();
    }

    /**
     * Extracts structured description information for Make A Decision step.
     * Includes condition type, condition details, paths with nested steps, and inline manage info.
     *
     * @return Structured data string for LLM prompt
     */
    @Override
    protected String extractDescriptionInformation() {
        StringBuilder info = new StringBuilder();

        // If pathFilter is provided, only show path-specific details
        if (pathFilter != null && !pathFilter.isEmpty()) {
            String pathSummary = PathDataExtractor.extractSinglePathSummary(
                    conversationStep, conversationDefinition, pathFilter, options);
            if (!pathSummary.isEmpty()) {
                info.append(pathSummary);
            } else {
                info.append("No actions.");
            }
            return info.toString();
        }

        // Full step description - extract structured data
        info.append("Step Type: Make A Decision\n");

        String title = getTitle();
        if (!title.isEmpty()) {
            info.append("Title: ").append(title).append("\n");
        }

        // Extract condition type
        if (hasAttribute(CONDITION_TYPE)) {
            String conditionType = getStringAttribute(CONDITION_TYPE);
            info.append("Condition Type: ").append(conditionType).append("\n");
        }

        // Extract simplified condition
        String simplifiedCondition = extractSimplifiedCondition();
        if (!simplifiedCondition.isEmpty()) {
            info.append("Condition: ").append(simplifiedCondition).append("\n");
        }

        // Extract inline manage info operations
        List<String> inlineOps = InlineManageInfoDetector.detectInlineManageInfo(conversationStep);
        if (!inlineOps.isEmpty()) {
            info.append("Also performs: ").append(String.join(", ", inlineOps)).append("\n");
        }

        // Extract path information
        List<StepDescriptionContext.PathContext> paths = PathDataExtractor.extractPathContexts(
                conversationStep, conversationDefinition, null, options);
        if (!paths.isEmpty()) {
            info.append("\nDecision Paths:\n");
            for (StepDescriptionContext.PathContext path : paths) {
                info.append("- Path '").append(path.getPathName()).append("': ");
                info.append(path.getSummary()).append("\n");
            }
        }

        return info.toString();
    }

    /**
     * Extracts a simplified, user-friendly version of the decision condition.
     *
     * @return Simplified condition string
     */
    private String extractSimplifiedCondition() {
        if (hasAttribute(CONDITION)) {
            Map<?, ?> condition = getAttributeValue(CONDITION);
            if (condition != null) {
                Object expressionObj = condition.get(EXPRESSION);
                if (expressionObj != null) {
                    String expression = String.valueOf(expressionObj);
                    return expression.replaceAll("current\\.", "").replaceAll("input\\.", "");
                }
            }
        }

        if (hasAttribute(DECISION_TABLE)) {
            Map<?, ?> decisionTable = getAttributeValue(DECISION_TABLE);
            if (decisionTable != null) {
                Object inputsObj = decisionTable.get("inputs");
                if (inputsObj instanceof List) {
                    List<?> inputs = (List<?>) inputsObj;
                    StringBuilder sb = new StringBuilder("Decision table with inputs: ");
                    for (int i = 0; i < inputs.size(); i++) {
                        if (i > 0) sb.append(", ");
                        sb.append(String.valueOf(inputs.get(i)));
                    }
                    return sb.toString();
                }
            }
        }

        if (hasAttribute(DATA_PRESENT_CONDITIONS)) {
            List<Map<?, ?>> conditionalBranches = getAttributeValue(DATA_PRESENT_CONDITIONS);
            if (conditionalBranches != null && !conditionalBranches.isEmpty()) {
                StringBuilder branches = new StringBuilder("Presence of ");
                for (Map<?, ?> conditionalBranch : conditionalBranches) {
                    Object branch = conditionalBranch.get(BRANCH);
                    branches.append(branch != null ? String.valueOf(branch) : "unknown").append(", ");
                }
                return branches.substring(0, branches.length() - 2);
            }
        }

        return "";
    }

}
