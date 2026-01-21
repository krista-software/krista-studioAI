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

package app.krista.extensions.ai.studio_ai.conversation_content.extractors;

import app.krista.extensions.ai.studio_ai.constants.Constants;
import app.krista.extensions.ai.studio_ai.conversation_content.StepInformationExtractor;
import app.krista.extensions.ai.studio_ai.dto.KristaConversationStep;
import app.krista.extensions.ai.studio_ai.utils.InfoItemProcessor;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;

/**
 * Extractor for Manage Information steps.
 * Processes info items including AI_Assist type items with prediction fields.
 */
public class ManageInformationExtractor extends StepInformationExtractor {

    private static final Logger LOGGER = LoggerFactory.getLogger(ManageInformationExtractor.class);

    public ManageInformationExtractor(Gson gson, Map<String, Object> options) {
        super(gson, options);
    }

    @SuppressWarnings("unchecked")
    @Override
    public void extractInformation(KristaConversationStep step, Map<String, Object> stepsContext) {
        JsonObject jsonObject = createBaseStepObject(step);
        List<Map<String, Object>> infoItems = getAttributeValue(step, Constants.INFO_ITEMS);

        if (infoItems != null) {
            JsonArray items = new JsonArray();
            for (Map<String, Object> infoItem : infoItems) {
                try {
                    InfoItemProcessor.processInfoItem(infoItem, processedField -> {
                        JsonObject item = new JsonObject();
                        item.addProperty(Constants.OPERATION_TYPE, processedField.getOperationType());
                        item.addProperty("fieldName", processedField.getFieldName());
                        item.addProperty("fieldType", processedField.getFieldType());
                        items.add(item);
                    });
                } catch (Exception e) {
                    LOGGER.warn("Failed to extract info item for conversation content: {}", e.getMessage(), e);
                }
            }
            jsonObject.add("items", items);
        }

        stepsContext.put("Manage Information", jsonObject);
    }
}