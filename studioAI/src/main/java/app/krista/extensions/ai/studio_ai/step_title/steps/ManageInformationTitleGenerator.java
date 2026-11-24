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

import app.krista.extensions.ai.studio_ai.constants.Constants;
import app.krista.extensions.ai.studio_ai.dto.ConversationDefinition;
import app.krista.extensions.ai.studio_ai.dto.ConversationStep;
import app.krista.extensions.ai.studio_ai.service.LLMService;
import app.krista.extensions.ai.studio_ai.utils.InfoItemProcessor;
import com.google.gson.JsonObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Generates titles for Manage Information steps.
 * Processes info items including AI_Assist type items with prediction fields.
 */
public class ManageInformationTitleGenerator extends BaseStepTitleGenerator {

    private static final Logger LOGGER = LoggerFactory.getLogger(ManageInformationTitleGenerator.class);

    public ManageInformationTitleGenerator(ConversationStep conversationStep,
                                           ConversationDefinition conversationDefinition,
                                           Map<String, Object> options,
                                           LLMService llmService,
                                           String pathFilter) {
        super(conversationStep, conversationDefinition, options, llmService, pathFilter);
    }

    @Override
    public String generateStepTitle() {
        return getResponseFromLLM();
    }

    @SuppressWarnings("unchecked")
    @Override
    public String extractAttributes() {
        List<Map<String, String>> items = new ArrayList<>();
        List<Map<String, Object>> infoItems = getAttributeValue(Constants.INFO_ITEMS);

        JsonObject attributesJson = getTitleAndDescriptionAppendedPrompt();

        if (infoItems != null) {
            for (Map<String, Object> infoItem : infoItems) {
                try {
                    InfoItemProcessor.processInfoItem(infoItem, processedField -> {
                        items.add(Map.of(
                            Constants.OPERATION_TYPE, processedField.getOperationType(),
                            "fieldName", processedField.getFieldName(),
                            "fieldType", processedField.getFieldType()
                        ));
                    });
                } catch (Exception e) {
                    LOGGER.warn("Failed to process info item for title generation: {}", e.getMessage(), e);
                }
            }
        }
        attributesJson.add("items", Constants.GSON.toJsonTree(items));
        return attributesJson.toString();
    }

    @Override
    public String generateStepDescription() {
        return getResponseFromLLMForDescription();
    }

    /**
     * Extracts structured description information for Manage Information step.
     * Includes operations (Create/Update/Delete), field names, and field types.
     *
     * @return Structured data string for LLM prompt
     */
    @SuppressWarnings("unchecked")
    @Override
    protected String extractDescriptionInformation() {
        StringBuilder info = new StringBuilder();
        info.append("Step Type: Manage Information\n");

        String title = getTitle();
        if (!title.isEmpty()) {
            info.append("Title: ").append(title).append("\n");
        }

        // Extract info items (operations, field names, field types)
        List<Map<String, Object>> infoItems = getAttributeValue(Constants.INFO_ITEMS);
        if (infoItems != null && !infoItems.isEmpty()) {
            List<String> operations = new ArrayList<>();
            for (Map<String, Object> infoItem : infoItems) {
                try {
                    InfoItemProcessor.processInfoItem(infoItem, processedField -> {
                        String operation = processedField.getOperationType();
                        String fieldName = processedField.getFieldName();
                        String fieldType = processedField.getFieldType();
                        operations.add(operation + ": " + fieldName + " (" + fieldType + ")");
                    });
                } catch (Exception e) {
                    LOGGER.warn("Failed to process info item for description: {}", e.getMessage(), e);
                }
            }
            if (!operations.isEmpty()) {
                info.append("Operations: ").append(String.join(", ", operations)).append("\n");
            }
        }

        return info.toString();
    }

}
