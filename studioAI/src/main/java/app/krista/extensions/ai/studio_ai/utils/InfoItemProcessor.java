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

package app.krista.extensions.ai.studio_ai.utils;

import app.krista.extensions.ai.studio_ai.constants.Constants;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Utility class for processing Manage Information step info items.
 * Handles both regular info items and AI_Assist type items with prediction fields.
 */
public class InfoItemProcessor {

    /**
     * Represents a processed field from an info item.
     * Contains the operation type, field name, and field type.
     */
    public static class ProcessedField {
        private final String operationType;
        private final String fieldName;
        private final String fieldType;

        public ProcessedField(String operationType, String fieldName, String fieldType) {
            this.operationType = operationType;
            this.fieldName = fieldName;
            this.fieldType = fieldType;
        }

        public String getOperationType() {
            return operationType;
        }

        public String getFieldName() {
            return fieldName;
        }

        public String getFieldType() {
            return fieldType;
        }
    }

    /**
     * Processes a single info item and extracts field information.
     * Handles two types of info items:
     * 1. AI_Assist type: Contains aiAssist object with predictionFieldList
     * 2. Regular type: Contains direct field information
     *
     * @param infoItem      the info item map to process
     * @param fieldConsumer consumer that receives each processed field
     */
    @SuppressWarnings("unchecked")
    public static void processInfoItem(Map<String, Object> infoItem, Consumer<ProcessedField> fieldConsumer) {
        if (infoItem == null || fieldConsumer == null) {
            return;
        }

        String infoType = GsonSafeUtils.getString(infoItem, Constants.INFO_TYPE);

        if (Constants.AI_ASSIST.equals(infoType)) {
            processAIAssistInfoItem(infoItem, fieldConsumer);
        } else {
            processRegularInfoItem(infoItem, fieldConsumer);
        }
    }

    /**
     * Processes an AI_Assist type info item.
     * AI_Assist items contain an aiAssist object with a predictionFieldList array.
     * Each prediction field contains operation type and field information.
     *
     * @param infoItem      the AI_Assist info item to process
     * @param fieldConsumer consumer that receives each processed field
     */
    @SuppressWarnings("unchecked")
    private static void processAIAssistInfoItem(Map<String, Object> infoItem, Consumer<ProcessedField> fieldConsumer) {
        Map<String, Object> aiAssist = (Map<String, Object>) infoItem.get(Constants.AI_ASSIST_FIELD);
        if (aiAssist == null) {
            return;
        }

        List<Map<String, Object>> predictionFieldList =
                (List<Map<String, Object>>) aiAssist.get(Constants.PREDICTION_FIELD_LIST);
        if (predictionFieldList == null) {
            return;
        }

        for (Map<String, Object> predictionField : predictionFieldList) {
            ProcessedField processedField = extractFieldFromMap(predictionField);
            if (processedField != null) {
                fieldConsumer.accept(processedField);
            }
        }
    }

    /**
     * Processes a regular (non-AI_Assist) info item.
     * Regular items contain direct field information.
     *
     * @param infoItem      the regular info item to process
     * @param fieldConsumer consumer that receives the processed field
     */
    private static void processRegularInfoItem(Map<String, Object> infoItem, Consumer<ProcessedField> fieldConsumer) {
        ProcessedField processedField = extractFieldFromMap(infoItem);
        if (processedField != null) {
            fieldConsumer.accept(processedField);
        }
    }

    /**
     * Extracts field information from a map containing operationType and field data.
     *
     * @param fieldMap the map containing field information
     * @return ProcessedField object or null if extraction fails
     */
    @SuppressWarnings("unchecked")
    private static ProcessedField extractFieldFromMap(Map<String, Object> fieldMap) {
        if (fieldMap == null) {
            return null;
        }

        String operationType = GsonSafeUtils.getString(fieldMap, Constants.OPERATION_TYPE);
        Map<String, Object> field = (Map<String, Object>) fieldMap.get("field");

        if (field == null) {
            return null;
        }

        String fieldName = GsonSafeUtils.getString(field, "name");
        String fieldType = GsonSafeUtils.getString(field, "fieldType");

        if (fieldName == null || fieldType == null) {
            return null;
        }

        return new ProcessedField(operationType, fieldName, fieldType);
    }
}

