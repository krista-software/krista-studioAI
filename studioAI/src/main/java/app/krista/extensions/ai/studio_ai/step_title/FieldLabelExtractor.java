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

package app.krista.extensions.ai.studio_ai.step_title;

import app.krista.extensions.ai.studio_ai.constants.Constants;
import app.krista.extensions.ai.studio_ai.dto.ConversationStep;
import app.krista.extensions.ai.studio_ai.utils.InfoItemProcessor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Utility class to extract user-friendly field labels from conversation steps.
 * Handles form fields, infoItems, and other field sources.
 */
public class FieldLabelExtractor {

    private static final Logger LOGGER = LoggerFactory.getLogger(FieldLabelExtractor.class);

    /**
     * Extracts field labels from form fields in the conversation step.
     *
     * @param conversationStep The conversation step
     * @return List of field labels
     */
    @SuppressWarnings("unchecked")
    public static List<String> extractFormFieldLabels(ConversationStep conversationStep) {
        List<String> fieldLabels = new ArrayList<>();

        if (conversationStep == null || conversationStep.getAttributes() == null) {
            return fieldLabels;
        }

        Map<String, Object> attributes = conversationStep.getAttributes();
        if (!attributes.containsKey("form")) {
            return fieldLabels;
        }

        Map<String, Object> form = (Map<String, Object>) attributes.get("form");
        if (form == null || !form.containsKey(Constants.PAGES)) {
            return fieldLabels;
        }

        List<Map<String, Object>> pages = (List<Map<String, Object>>) form.get(Constants.PAGES);
        for (Map<String, Object> page : pages) {
            if (page.containsKey("pageFields") && page.get("pageFields") instanceof List) {
                List<Map<String, Object>> pageFields = (List<Map<String, Object>>) page.get("pageFields");
                for (Map<String, Object> pageField : pageFields) {
                    if (pageField.containsKey("label")) {
                        String label = (String) pageField.get("label");
                        if (label != null && !label.trim().isEmpty()) {
                            fieldLabels.add(label);
                        }
                    }
                }
            }
        }

        return fieldLabels;
    }

    /**
     * Extracts field names from infoItems in the conversation step.
     *
     * @param conversationStep The conversation step
     * @return List of field names
     */
    @SuppressWarnings("unchecked")
    public static List<String> extractInfoItemFieldNames(ConversationStep conversationStep) {
        List<String> fieldNames = new ArrayList<>();

        if (conversationStep == null || conversationStep.getAttributes() == null) {
            return fieldNames;
        }

        Map<String, Object> attributes = conversationStep.getAttributes();
        if (!attributes.containsKey(Constants.INFO_ITEMS)) {
            return fieldNames;
        }

        List<Map<String, Object>> infoItems = (List<Map<String, Object>>) attributes.get(Constants.INFO_ITEMS);
        if (infoItems == null || infoItems.isEmpty()) {
            return fieldNames;
        }

        for (Map<String, Object> infoItem : infoItems) {
            try {
                InfoItemProcessor.processInfoItem(infoItem, processedField -> {
                    String fieldName = processedField.getFieldName();
                    if (fieldName != null && !fieldName.trim().isEmpty()) {
                        fieldNames.add(fieldName);
                    }
                });
            } catch (Exception e) {
                LOGGER.warn("Failed to extract field name from infoItem: {}", e.getMessage());
            }
        }

        return fieldNames;
    }

    /**
     * Extracts all field labels from the conversation step (form fields + infoItems).
     *
     * @param conversationStep The conversation step
     * @return List of all field labels
     */
    public static List<String> extractAllFieldLabels(ConversationStep conversationStep) {
        List<String> allFields = new ArrayList<>();
        allFields.addAll(extractFormFieldLabels(conversationStep));
        allFields.addAll(extractInfoItemFieldNames(conversationStep));
        return allFields;
    }
}

