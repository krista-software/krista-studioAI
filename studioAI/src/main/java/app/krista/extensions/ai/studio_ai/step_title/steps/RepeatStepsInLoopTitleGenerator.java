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

import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.Constants.*;

public class RepeatStepsInLoopTitleGenerator extends BaseStepTitleGenerator {

    public RepeatStepsInLoopTitleGenerator(ConversationStep conversationStep, ConversationDefinition conversationDefinition,
                                           Map<String, Object> options, LLMService llmService) {
        super(conversationStep, conversationDefinition, options, llmService);
    }

    @Override
    public String generateStepTitle() {
        String title = getTitleForLoopingType();
        return title.isBlank() ? "Repeat paths until specified condition is true" : title;
    }

    @Override
    public String extractAttributes() {
        JsonObject attributesJson = new JsonObject();
        if (hasAttribute(LOOPING_TYPE) && CONDITION.equals(getAttributeValue(LOOPING_TYPE))) {
            Map<?, ?> expression = getAttributeValue(CONDITION);
            attributesJson.addProperty(CONDITION, (String) expression.get(EXPRESSION));
        }
        return attributesJson.toString();
    }

    /**
     * Retrieves the title for the looping type based on the attribute value.
     *
     * @return The title for the looping type.
     */
    private String getTitleForLoopingType() {
        if (hasAttribute(LOOPING_TYPE)) {
            String loopingType = getAttributeValue(LOOPING_TYPE);
            if (COLLECTION.equals(loopingType)) {
                return getTitleForCollectionType();
            } else if (CONDITION.equals(loopingType)) {
                return getTitleForConditionType();
            }
        }
        return "";
    }

    /**
     * Retrieves the title for the condition type based on the attribute value.
     *
     * @return The title for the condition type.
     */
    private String getTitleForConditionType() {
        Map<?, ?> condition = getAttributeValue(CONDITION);
        String language = (String) condition.get("language");
        String expression = condition.get(EXPRESSION).toString();
        if ("Variable".equals(language) || "Constant".equals(language)) {
            String extractedValue = extractStringValue(expression);
            return "Repeat paths until " + (extractedValue.isEmpty() ? "specify condition is true" : extractedValue + " is true");
        } else if ("Formula".equals(language)) {
            String titleForExpression = getResponseFromLLM(expression, PROMPT_FOR_CONDITION);
            return "Repeat paths until " + (titleForExpression.isEmpty() ? "specify condition is true" : titleForExpression);
        }
        return "";
    }


    /**
     * Retrieves the title for the collection type based on the attribute value.
     *
     * @return The title for the collection type.
     */
    private String getTitleForCollectionType() {
        Map<?, ?> expression = getAttributeValue(COLLECTION);
        String extractedValue = extractStringValue(expression.get(EXPRESSION).toString());
        return "Iterate over on each item " + (extractedValue.isEmpty() ? "" : "in " + extractedValue);
    }
}