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

public class RepeatStepsInLoopTitleGenerator extends BaseStepTitleGenerator {

    public RepeatStepsInLoopTitleGenerator(ConversationStep conversationStep, ConversationDefinition conversationDefinition,
                                           Map<String, Object> options, LLMService llmService, String pathFilter) {
        super(conversationStep, conversationDefinition, options, llmService, pathFilter);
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
            if (expression != null && expression.containsKey(EXPRESSION)) {
                attributesJson.addProperty(CONDITION, String.valueOf(expression.get(EXPRESSION)));
            }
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
            String loopingType = getStringAttribute(LOOPING_TYPE);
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
        if (condition == null || !condition.containsKey(EXPRESSION)) {
            return "Repeat paths until specify condition is true";
        }
        String language = condition.get("language") != null ? String.valueOf(condition.get("language")) : null;
        Object expressionObj = condition.get(EXPRESSION);
        String expression = expressionObj != null ? String.valueOf(expressionObj) : "";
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
        Map<?, ?> collection = getAttributeValue(COLLECTION);
        if (collection == null || !collection.containsKey(EXPRESSION)) {
            return "Iterate over on each item";
        }
        String extractedValue = extractStringValue(collection.get(EXPRESSION).toString());
        return "Iterate over on each item " + (extractedValue.isEmpty() ? "" : "in " + extractedValue);
    }

    @Override
    public String generateStepDescription() {
        return getResponseFromLLMForDescription();
    }

    /**
     * Extracts structured description information for Repeat Steps In Loop step.
     * Includes loop type, condition/collection, loop path steps, and inline manage info.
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
                info.append("Each iteration: ").append(pathSummary);
            } else {
                info.append("No actions in each iteration.");
            }
            return info.toString();
        }

        // Full step description - extract structured data
        info.append("Step Type: Repeat Steps In Loop\n");

        String title = getTitle();
        if (!title.isEmpty()) {
            info.append("Title: ").append(title).append("\n");
        }

        // Extract loop type and details
        if (hasAttribute(LOOPING_TYPE)) {
            String loopingType = getStringAttribute(LOOPING_TYPE);
            info.append("Loop Type: ").append(loopingType).append("\n");

            if (CONDITION.equals(loopingType)) {
                Map<?, ?> condition = getAttributeValue(CONDITION);
                if (condition != null && condition.containsKey(EXPRESSION)) {
                    String expression = condition.get(EXPRESSION).toString();
                    // Simplify expression
                    String simplified = expression.replaceAll("current\\.", "").replaceAll("input\\.", "");
                    info.append("Loop Condition: ").append(simplified).append("\n");
                }
            } else if (COLLECTION.equals(loopingType)) {
                Map<?, ?> collection = getAttributeValue(COLLECTION);
                if (collection != null && collection.containsKey(EXPRESSION)) {
                    String expression = collection.get(EXPRESSION).toString();
                    String simplified = expression.replaceAll("current\\.", "").replaceAll("input\\.", "");
                    info.append("Looping Over: ").append(simplified).append("\n");
                }
            }
        }

        if (hasAttribute("maxLoopCount")) {
            Object maxLoopCount = getAttributeValue("maxLoopCount");
            info.append("Max Iterations: ").append(maxLoopCount).append("\n");
        }

        // Extract inline manage info operations
        List<String> inlineOps = InlineManageInfoDetector.detectInlineManageInfo(conversationStep);
        if (!inlineOps.isEmpty()) {
            info.append("Also performs: ").append(String.join(", ", inlineOps)).append("\n");
        }

        // Extract loop path information
        List<StepDescriptionContext.PathContext> paths = PathDataExtractor.extractPathContexts(
                conversationStep, conversationDefinition, null, options);
        if (!paths.isEmpty()) {
            info.append("\nLoop Path Steps:\n");
            for (StepDescriptionContext.PathContext path : paths) {
                info.append("- ").append(path.getPathName()).append(": ");
                info.append(path.getSummary()).append("\n");
            }
        }

        return info.toString();
    }
}