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
import app.krista.extensions.ai.studio_ai.utils.InfoItemProcessor.ProcessedField;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link InfoItemProcessor}.
 * Tests cover processing of regular info items and AI_Assist type items.
 */
class InfoItemProcessorTest {

    // ==================== ProcessedField Tests ====================

    @Test
    void testProcessedField_Constructor_SetsAllFields() {
        ProcessedField field = new ProcessedField("SET", "userName", "Text");

        assertEquals("SET", field.getOperationType());
        assertEquals("userName", field.getFieldName());
        assertEquals("Text", field.getFieldType());
    }

    @Test
    void testProcessedField_Constructor_AllowsNullValues() {
        ProcessedField field = new ProcessedField(null, null, null);

        assertNull(field.getOperationType());
        assertNull(field.getFieldName());
        assertNull(field.getFieldType());
    }

    // ==================== processInfoItem - Null/Empty Input Tests ====================

    @Test
    void testProcessInfoItem_NullInfoItem_DoesNotInvokeConsumer() {
        List<ProcessedField> results = new ArrayList<>();
        Consumer<ProcessedField> consumer = results::add;

        InfoItemProcessor.processInfoItem(null, consumer);

        assertTrue(results.isEmpty(), "Consumer should not be invoked for null infoItem");
    }

    @Test
    void testProcessInfoItem_NullConsumer_DoesNotThrowException() {
        Map<String, Object> infoItem = createRegularInfoItem("SET", "field1", "Text");

        assertDoesNotThrow(() -> InfoItemProcessor.processInfoItem(infoItem, null));
    }

    @Test
    void testProcessInfoItem_BothNull_DoesNotThrowException() {
        assertDoesNotThrow(() -> InfoItemProcessor.processInfoItem(null, null));
    }

    // ==================== processInfoItem - Regular Info Item Tests ====================

    @Test
    void testProcessInfoItem_RegularItem_ProcessesSuccessfully() {
        Map<String, Object> infoItem = createRegularInfoItem("SET", "userName", "Text");
        List<ProcessedField> results = new ArrayList<>();

        InfoItemProcessor.processInfoItem(infoItem, results::add);

        assertEquals(1, results.size());
        ProcessedField result = results.get(0);
        assertEquals("SET", result.getOperationType());
        assertEquals("userName", result.getFieldName());
        assertEquals("Text", result.getFieldType());
    }

    @Test
    void testProcessInfoItem_RegularItem_WithDifferentOperationType() {
        Map<String, Object> infoItem = createRegularInfoItem("CLEAR", "email", "Email");
        List<ProcessedField> results = new ArrayList<>();

        InfoItemProcessor.processInfoItem(infoItem, results::add);

        assertEquals(1, results.size());
        ProcessedField result = results.get(0);
        assertEquals("CLEAR", result.getOperationType());
        assertEquals("email", result.getFieldName());
        assertEquals("Email", result.getFieldType());
    }

    @Test
    void testProcessInfoItem_RegularItem_NullOperationType() {
        Map<String, Object> infoItem = createRegularInfoItem(null, "fieldName", "Number");
        List<ProcessedField> results = new ArrayList<>();

        InfoItemProcessor.processInfoItem(infoItem, results::add);

        assertEquals(1, results.size());
        assertNull(results.get(0).getOperationType());
    }

    @Test
    void testProcessInfoItem_RegularItem_MissingField_DoesNotInvokeConsumer() {
        Map<String, Object> infoItem = new HashMap<>();
        infoItem.put(Constants.OPERATION_TYPE, "SET");
        // No "field" key
        List<ProcessedField> results = new ArrayList<>();

        InfoItemProcessor.processInfoItem(infoItem, results::add);

        assertTrue(results.isEmpty(), "Consumer should not be invoked when field is missing");
    }

    @Test
    void testProcessInfoItem_RegularItem_NullFieldName_DoesNotInvokeConsumer() {
        Map<String, Object> field = new HashMap<>();
        field.put("name", null);
        field.put("fieldType", "Text");

        Map<String, Object> infoItem = new HashMap<>();
        infoItem.put(Constants.OPERATION_TYPE, "SET");
        infoItem.put("field", field);

        List<ProcessedField> results = new ArrayList<>();
        InfoItemProcessor.processInfoItem(infoItem, results::add);

        assertTrue(results.isEmpty(), "Consumer should not be invoked when fieldName is null");
    }

    @Test
    void testProcessInfoItem_RegularItem_NullFieldType_DoesNotInvokeConsumer() {
        Map<String, Object> field = new HashMap<>();
        field.put("name", "userName");
        field.put("fieldType", null);

        Map<String, Object> infoItem = new HashMap<>();
        infoItem.put(Constants.OPERATION_TYPE, "SET");
        infoItem.put("field", field);

        List<ProcessedField> results = new ArrayList<>();
        InfoItemProcessor.processInfoItem(infoItem, results::add);

        assertTrue(results.isEmpty(), "Consumer should not be invoked when fieldType is null");
    }

    // ==================== processInfoItem - AI_Assist Info Item Tests ====================

    @Test
    void testProcessInfoItem_AIAssist_SinglePredictionField() {
        Map<String, Object> infoItem = createAIAssistInfoItem(
                List.of(createPredictionField("SET", "result", "Text"))
        );
        List<ProcessedField> results = new ArrayList<>();

        InfoItemProcessor.processInfoItem(infoItem, results::add);

        assertEquals(1, results.size());
        ProcessedField result = results.get(0);
        assertEquals("SET", result.getOperationType());
        assertEquals("result", result.getFieldName());
        assertEquals("Text", result.getFieldType());
    }

    @Test
    void testProcessInfoItem_AIAssist_MultiplePredictionFields() {
        Map<String, Object> infoItem = createAIAssistInfoItem(
                List.of(
                        createPredictionField("SET", "field1", "Text"),
                        createPredictionField("CLEAR", "field2", "Number"),
                        createPredictionField("SET", "field3", "Date")
                )
        );
        List<ProcessedField> results = new ArrayList<>();

        InfoItemProcessor.processInfoItem(infoItem, results::add);

        assertEquals(3, results.size());

        assertEquals("SET", results.get(0).getOperationType());
        assertEquals("field1", results.get(0).getFieldName());
        assertEquals("Text", results.get(0).getFieldType());

        assertEquals("CLEAR", results.get(1).getOperationType());
        assertEquals("field2", results.get(1).getFieldName());
        assertEquals("Number", results.get(1).getFieldType());

        assertEquals("SET", results.get(2).getOperationType());
        assertEquals("field3", results.get(2).getFieldName());
        assertEquals("Date", results.get(2).getFieldType());
    }

    @Test
    void testProcessInfoItem_AIAssist_EmptyPredictionFieldList() {
        Map<String, Object> infoItem = createAIAssistInfoItem(List.of());
        List<ProcessedField> results = new ArrayList<>();

        InfoItemProcessor.processInfoItem(infoItem, results::add);

        assertTrue(results.isEmpty(), "Consumer should not be invoked for empty predictionFieldList");
    }

    @Test
    void testProcessInfoItem_AIAssist_NullPredictionFieldList() {
        Map<String, Object> aiAssist = new HashMap<>();
        aiAssist.put(Constants.PREDICTION_FIELD_LIST, null);

        Map<String, Object> infoItem = new HashMap<>();
        infoItem.put(Constants.INFO_TYPE, Constants.AI_ASSIST);
        infoItem.put(Constants.AI_ASSIST_FIELD, aiAssist);

        List<ProcessedField> results = new ArrayList<>();
        InfoItemProcessor.processInfoItem(infoItem, results::add);

        assertTrue(results.isEmpty(), "Consumer should not be invoked for null predictionFieldList");
    }

    @Test
    void testProcessInfoItem_AIAssist_NullAiAssistField() {
        Map<String, Object> infoItem = new HashMap<>();
        infoItem.put(Constants.INFO_TYPE, Constants.AI_ASSIST);
        infoItem.put(Constants.AI_ASSIST_FIELD, null);

        List<ProcessedField> results = new ArrayList<>();
        InfoItemProcessor.processInfoItem(infoItem, results::add);

        assertTrue(results.isEmpty(), "Consumer should not be invoked for null aiAssist field");
    }

    @Test
    void testProcessInfoItem_AIAssist_MissingAiAssistField() {
        Map<String, Object> infoItem = new HashMap<>();
        infoItem.put(Constants.INFO_TYPE, Constants.AI_ASSIST);
        // No aiAssist field

        List<ProcessedField> results = new ArrayList<>();
        InfoItemProcessor.processInfoItem(infoItem, results::add);

        assertTrue(results.isEmpty(), "Consumer should not be invoked when aiAssist field is missing");
    }

    @Test
    void testProcessInfoItem_AIAssist_PredictionFieldWithInvalidField() {
        Map<String, Object> invalidPredictionField = new HashMap<>();
        invalidPredictionField.put(Constants.OPERATION_TYPE, "SET");
        invalidPredictionField.put("field", null);

        Map<String, Object> infoItem = createAIAssistInfoItem(List.of(invalidPredictionField));
        List<ProcessedField> results = new ArrayList<>();

        InfoItemProcessor.processInfoItem(infoItem, results::add);

        assertTrue(results.isEmpty(), "Consumer should not be invoked for prediction field with null field");
    }

    @Test
    void testProcessInfoItem_AIAssist_MixedValidAndInvalidPredictionFields() {
        Map<String, Object> validField = createPredictionField("SET", "validField", "Text");

        Map<String, Object> invalidField = new HashMap<>();
        invalidField.put(Constants.OPERATION_TYPE, "SET");
        invalidField.put("field", null);

        Map<String, Object> infoItem = createAIAssistInfoItem(List.of(validField, invalidField));
        List<ProcessedField> results = new ArrayList<>();

        InfoItemProcessor.processInfoItem(infoItem, results::add);

        assertEquals(1, results.size(), "Only valid prediction fields should be processed");
        assertEquals("validField", results.get(0).getFieldName());
    }

    // ==================== processInfoItem - InfoType Handling Tests ====================

    @Test
    void testProcessInfoItem_NonAIAssistInfoType_ProcessedAsRegular() {
        Map<String, Object> infoItem = createRegularInfoItem("SET", "field1", "Text");
        infoItem.put(Constants.INFO_TYPE, "SomeOtherType");

        List<ProcessedField> results = new ArrayList<>();
        InfoItemProcessor.processInfoItem(infoItem, results::add);

        assertEquals(1, results.size());
        assertEquals("field1", results.get(0).getFieldName());
    }

    @Test
    void testProcessInfoItem_NullInfoType_ProcessedAsRegular() {
        Map<String, Object> infoItem = createRegularInfoItem("SET", "field1", "Text");
        infoItem.put(Constants.INFO_TYPE, null);

        List<ProcessedField> results = new ArrayList<>();
        InfoItemProcessor.processInfoItem(infoItem, results::add);

        assertEquals(1, results.size());
        assertEquals("field1", results.get(0).getFieldName());
    }

    @Test
    void testProcessInfoItem_MissingInfoType_ProcessedAsRegular() {
        Map<String, Object> infoItem = createRegularInfoItem("SET", "field1", "Text");
        // No infoType key

        List<ProcessedField> results = new ArrayList<>();
        InfoItemProcessor.processInfoItem(infoItem, results::add);

        assertEquals(1, results.size());
        assertEquals("field1", results.get(0).getFieldName());
    }

    // ==================== Helper Methods ====================

    private Map<String, Object> createRegularInfoItem(String operationType, String fieldName, String fieldType) {
        Map<String, Object> field = new HashMap<>();
        field.put("name", fieldName);
        field.put("fieldType", fieldType);

        Map<String, Object> infoItem = new HashMap<>();
        infoItem.put(Constants.OPERATION_TYPE, operationType);
        infoItem.put("field", field);

        return infoItem;
    }

    private Map<String, Object> createPredictionField(String operationType, String fieldName, String fieldType) {
        Map<String, Object> field = new HashMap<>();
        field.put("name", fieldName);
        field.put("fieldType", fieldType);

        Map<String, Object> predictionField = new HashMap<>();
        predictionField.put(Constants.OPERATION_TYPE, operationType);
        predictionField.put("field", field);

        return predictionField;
    }

    private Map<String, Object> createAIAssistInfoItem(List<Map<String, Object>> predictionFields) {
        Map<String, Object> aiAssist = new HashMap<>();
        aiAssist.put(Constants.PREDICTION_FIELD_LIST, predictionFields);

        Map<String, Object> infoItem = new HashMap<>();
        infoItem.put(Constants.INFO_TYPE, Constants.AI_ASSIST);
        infoItem.put(Constants.AI_ASSIST_FIELD, aiAssist);

        return infoItem;
    }
}

