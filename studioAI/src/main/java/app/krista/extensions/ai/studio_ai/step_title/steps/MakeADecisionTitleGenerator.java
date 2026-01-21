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
import com.google.gson.JsonObject;

import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.Constants.*;

@SuppressWarnings("unchecked")
public class MakeADecisionTitleGenerator extends BaseStepTitleGenerator {

    public MakeADecisionTitleGenerator(ConversationStep conversationStep,
                                       ConversationDefinition conversationDefinition,
                                       Map<String, Object> options,
                                       LLMService llmService) {
        super(conversationStep, conversationDefinition, options, llmService);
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
            String conditionType = getAttributeValue(CONDITION_TYPE);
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
            String conditionType = getAttributeValue(CONDITION_TYPE);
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
            title.append(" with inputs ");
            ((List<String>) decisionTable.get("inputs")).forEach(input -> title.append(removePrefix(input)).append(","));
            return title.substring(0, title.length() - 1);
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
        String titleForExpression = getResponseFromLLM(condition.get(EXPRESSION).toString(),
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
        String extractedValue = extractStringValue(condition.get(EXPRESSION).toString());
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
            List<Map<?, ?>> conditionalBranches =
                    getAttributeValue(DATA_PRESENT_CONDITIONS);
            for (Map<?, ?> conditionalBranch : conditionalBranches) {
                title.append(conditionalBranch.get(BRANCH)).append(", ");
            }
            title = new StringBuilder(title.substring(0, title.length() - 2));
            return title.toString();
        } else {
            return title + " data";
        }
    }

}
