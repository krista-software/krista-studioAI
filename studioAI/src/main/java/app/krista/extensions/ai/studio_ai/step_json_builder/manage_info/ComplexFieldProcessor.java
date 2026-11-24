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

package app.krista.extensions.ai.studio_ai.step_json_builder.manage_info;

import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Handles processing of complex fields (Address, DateRange, MultiField, List, etc.)
 * and generates dot notation entries in subFieldValues.
 *
 * Extracted from EntitySubFieldValueBuilder to reduce file size.
 */
public class ComplexFieldProcessor {

    private static final Logger LOGGER = LoggerFactory.getLogger(ComplexFieldProcessor.class);
    private static final String DEFAULT_EMPTY_LIST_EXPRESSION = "([]);";

    private final Map<String, List<Map<String, Object>>> ksdkSubFieldsCache;
    private final Map<String, List<String>> fieldOptionsCache;
    private final Map<String, Map<String, String>> fieldValuesMap;
    private final DateTimeConverter dateTimeConverter;
    private final SubFieldValueBuilder subFieldValueBuilder;

    /**
     * Context object to pass dependencies to ComplexFieldProcessor.
     */
    public static class ProcessorContext {
        public final Map<String, List<Map<String, Object>>> ksdkSubFieldsCache;
        public final Map<String, List<String>> fieldOptionsCache;
        public final Map<String, Map<String, String>> fieldValuesMap;
        public final DateTimeConverter dateTimeConverter;
        public final SubFieldValueBuilder subFieldValueBuilder;

        public ProcessorContext(
                Map<String, List<Map<String, Object>>> ksdkSubFieldsCache,
                Map<String, List<String>> fieldOptionsCache,
                Map<String, Map<String, String>> fieldValuesMap,
                DateTimeConverter dateTimeConverter,
                SubFieldValueBuilder subFieldValueBuilder) {
            this.ksdkSubFieldsCache = ksdkSubFieldsCache;
            this.fieldOptionsCache = fieldOptionsCache;
            this.fieldValuesMap = fieldValuesMap;
            this.dateTimeConverter = dateTimeConverter;
            this.subFieldValueBuilder = subFieldValueBuilder;
        }
    }

    /**
     * Interface for building single subfield values.
     * This allows EntitySubFieldValueBuilder to pass its buildSingleSubFieldValue method.
     */
    public interface SubFieldValueBuilder {
        void buildSingleSubFieldValue(ObjectNode subFieldValue, String fieldType,
                                       Map<String, String> fieldValueData, List<String> fieldOptions);
    }

    public ComplexFieldProcessor(ProcessorContext context) {
        this.ksdkSubFieldsCache = context.ksdkSubFieldsCache;
        this.fieldOptionsCache = context.fieldOptionsCache;
        this.fieldValuesMap = context.fieldValuesMap;
        this.dateTimeConverter = context.dateTimeConverter;
        this.subFieldValueBuilder = context.subFieldValueBuilder;
    }

    /**
     * Recursively processes complex fields (Address, DateRange, MultiField, etc.) and generates
     * dot notation entries in subFieldValues.
     *
     * @param subFieldValues The ObjectNode to populate with subfield entries
     * @param fieldPath Current field path (e.g., "Address1", "Multi field1.Address1")
     * @param fieldType The complex field type
     * @param innerFields List of subfield definitions from LLM innerFieldType
     * @param parentOptions Options for the parent field (for PickOne/PickList defaults)
     */
    @SuppressWarnings("unchecked")
    public void processComplexField(ObjectNode subFieldValues, String fieldPath, String fieldType,
                                     List<Map<String, Object>> innerFields, List<String> parentOptions) {
        // Edge case: null or empty innerFields
        if (innerFields == null || innerFields.isEmpty()) {
            LOGGER.debug("processComplexField: No innerFields for '{}' (type: {})", fieldPath, fieldType);
            return;
        }

        // Edge case: null fieldPath or fieldType
        if (fieldPath == null || fieldType == null) {
            LOGGER.warn("processComplexField: null fieldPath or fieldType - skipping");
            return;
        }

        String simpleFieldType = FieldTypeUtils.extractSimpleFieldType(fieldType);
        LOGGER.info("=== Processing complex field: path='{}', type='{}', subfields={} ===",
                fieldPath, simpleFieldType, innerFields.size());

        // SPECIAL CASE: List fields with actions array
        if ("List".equals(simpleFieldType)) {
            processListField(subFieldValues, fieldPath);
            return;
        }

        // Step 1: For DateRange/DateTimeRange, create parent entry with combined expression
        if ("DateRange".equals(simpleFieldType) || "DateTimeRange".equals(simpleFieldType)) {
            processDateRangeParent(subFieldValues, fieldPath, fieldType, innerFields);
        } else {
            LOGGER.debug("  STEP 1: Skipped (not DateRange/DateTimeRange)");
        }

        // Step 2: Process each subfield (for all complex types including DateRange)
        processSubFields(subFieldValues, fieldPath, fieldType, innerFields);

        LOGGER.info("=== ✓ Completed processing complex field: '{}' ===", fieldPath);
    }

    /**
     * Processes List field type.
     */
    private void processListField(ObjectNode subFieldValues, String fieldPath) {
        LOGGER.info("  SPECIAL CASE: List field detected - using converted list expression from fieldValuesMap");

        // For List fields, the actions array has already been converted to a list expression
        // in extractFieldValuesFromLLM. We just need to get it from fieldValuesMap.
        Map<String, String> valueData = fieldValuesMap.get(fieldPath);
        String listExpression = valueData != null ? valueData.get("fieldValue") : null;

        if (listExpression != null && !listExpression.isEmpty()) {
            ObjectNode listEntry = subFieldValues.putObject(fieldPath);
            String formattedExpression = ExpressionFormatUtils.formatListExpression(listExpression);
            listEntry.put("expression", formattedExpression);
            listEntry.put("yieldValue", "?[]");
            listEntry.put("language", "Constant");
            listEntry.putArray("consumedVariables");

            LOGGER.info("  ✓ Created List field entry: '{}' with expression: {}", fieldPath, formattedExpression);
        } else {
            LOGGER.warn("  ✗ List field '{}' has no values - creating empty list", fieldPath);
            ObjectNode listEntry = subFieldValues.putObject(fieldPath);
            listEntry.put("expression", DEFAULT_EMPTY_LIST_EXPRESSION);
            listEntry.put("yieldValue", "?[]");
            listEntry.put("language", "Constant");
            listEntry.putArray("consumedVariables");
        }

        LOGGER.info("=== ✓ Completed processing List field: '{}' ===", fieldPath);
    }



    /**
     * Processes DateRange/DateTimeRange parent entry.
     * Extracts values from fieldValuesMap and injects them into innerFields before processing.
     */
    private void processDateRangeParent(ObjectNode subFieldValues, String fieldPath, String fieldType,
                                         List<Map<String, Object>> innerFields) {
        LOGGER.info("  STEP 1: Creating parent entry for DateRange/DateTimeRange");

        enrichInnerFieldsWithDateRangeValues(innerFields, fieldPath);

        String parentExpression = dateTimeConverter.buildDateRangeParentExpression(innerFields);
        String yieldValue = ComplexFieldMetadata.getComplexFieldYieldValue(fieldType);

        LOGGER.debug("  Parent expression: {}", parentExpression);
        LOGGER.debug("  Parent yieldValue: {}", yieldValue);

        ObjectNode parentEntry = subFieldValues.putObject(fieldPath);
        parentEntry.put("expression", parentExpression);
        parentEntry.put("yieldValue", yieldValue);
        parentEntry.put("language", "Constant");
        parentEntry.putArray("consumedVariables");

        LOGGER.info("  ✓ Created DateRange parent entry: '{}'", fieldPath);
    }

    /**
     * Enriches innerFields with actual from/to values from fieldValuesMap.
     * This method extracts the JSON value from fieldValuesMap, parses it,
     * and injects the from/to date strings into the innerFields list.
     *
     * @param innerFields The list of subfield definitions to enrich
     * @param fieldPath The field path to look up in fieldValuesMap
     */
    private void enrichInnerFieldsWithDateRangeValues(List<Map<String, Object>> innerFields, String fieldPath) {
        if (innerFields == null || innerFields.isEmpty()) {
            LOGGER.debug("  enrichInnerFieldsWithDateRangeValues: innerFields is null/empty - skipping");
            return;
        }

        // Check if fieldValuesMap contains a value for this field
        Map<String, String> valueData = fieldValuesMap.get(fieldPath);
        if (valueData == null || valueData.get("fieldValue") == null) {
            LOGGER.debug("  enrichInnerFieldsWithDateRangeValues: No value in fieldValuesMap for '{}' - skipping", fieldPath);
            return;
        }

        String jsonValue = valueData.get("fieldValue");
        LOGGER.info("  enrichInnerFieldsWithDateRangeValues: Found JSON value for '{}': {}", fieldPath, jsonValue);

        // Parse the JSON value to extract from/to date strings
        Map<String, String> dateValues = parseDateRangeJson(jsonValue);
        if (dateValues.isEmpty()) {
            LOGGER.warn("  enrichInnerFieldsWithDateRangeValues: Failed to parse JSON value - skipping");
            return;
        }

        String fromValue = dateValues.get("from");
        String toValue = dateValues.get("to");
        LOGGER.info("  enrichInnerFieldsWithDateRangeValues: Parsed from='{}', to='{}'", fromValue, toValue);

        // Inject values into innerFields
        for (Map<String, Object> subField : innerFields) {
            String name = (String) subField.get("name");
            if (name == null) {
                continue;
            }

            if ("From".equalsIgnoreCase(name) && fromValue != null) {
                subField.put("fieldValue", fromValue);
                LOGGER.debug("  ✓ Injected 'from' value into innerFields: {}", fromValue);
            } else if ("To".equalsIgnoreCase(name) && toValue != null) {
                subField.put("fieldValue", toValue);
                LOGGER.debug("  ✓ Injected 'to' value into innerFields: {}", toValue);
            }
        }
    }

    /**
     * Parses DateRange/DateTimeRange JSON value and extracts from/to date strings.
     * Handles JSON format: {"from":"12-02-2026 10:00:00","to":"13-02-2026 18:00:00"}
     *
     * @param jsonValue JSON string containing from/to dates
     * @return Map with "from" and "to" keys containing date strings
     */
    @SuppressWarnings("unchecked")
    private Map<String, String> parseDateRangeJson(String jsonValue) {
        Map<String, String> result = new HashMap<>();

        if (jsonValue == null || jsonValue.trim().isEmpty()) {
            LOGGER.debug("  parseDateRangeJson: Empty JSON value");
            return result;
        }

        try {
            // Remove surrounding quotes if present
            String cleanJson = jsonValue.trim();
            if (cleanJson.startsWith("\"") && cleanJson.endsWith("\"")) {
                cleanJson = cleanJson.substring(1, cleanJson.length() - 1);
            }

            // Parse JSON using Gson
            com.google.gson.Gson gson = new com.google.gson.Gson();
            Map<String, Object> jsonMap = gson.fromJson(cleanJson, Map.class);

            if (jsonMap != null) {
                Object fromObj = jsonMap.get("from");
                Object toObj = jsonMap.get("to");

                if (fromObj != null) {
                    result.put("from", String.valueOf(fromObj));
                    LOGGER.debug("  parseDateRangeJson: Extracted from='{}'", result.get("from"));
                }
                if (toObj != null) {
                    result.put("to", String.valueOf(toObj));
                    LOGGER.debug("  parseDateRangeJson: Extracted to='{}'", result.get("to"));
                }
            } else {
                LOGGER.warn("  parseDateRangeJson: Failed to parse JSON - result is null");
            }
        } catch (Exception e) {
            LOGGER.error("  parseDateRangeJson: Exception parsing JSON '{}': {}", jsonValue, e.getMessage(), e);
        }

        return result;
    }

    /**
     * Processes all subfields of a complex field.
     */
    @SuppressWarnings("unchecked")
    private void processSubFields(ObjectNode subFieldValues, String fieldPath, String fieldType,
                                   List<Map<String, Object>> innerFields) {
        LOGGER.info("  STEP 2: Processing {} subfields", innerFields.size());

        int subFieldIndex = 0;
        for (Map<String, Object> subField : innerFields) {
            subFieldIndex++;
            LOGGER.debug("  --- Subfield {}/{} ---", subFieldIndex, innerFields.size());

            String subFieldName = (String) subField.get("name");
            String subFieldType = (String) subField.get("fieldType");
            String subFieldValue = (String) subField.get("fieldValue");
            String subFieldValueType = (String) subField.get("fieldValueType");
            Object subFieldInnerType = subField.get("innerFieldType");

            LOGGER.debug("  Subfield data: name='{}', type='{}', value='{}', valueType='{}', hasInnerType={}",
                    subFieldName, subFieldType, subFieldValue, subFieldValueType, subFieldInnerType != null);

            // Edge case: null subfield name or type
            if (subFieldName == null || subFieldType == null) {
                LOGGER.warn("  ✗ Skipping subfield with null name or type in '{}'. SubField data: {}",
                        fieldPath, subField);
                continue;
            }

            // Normalize subfield name for built-in complex types (Address, DateRange, etc.)
            // LLM returns PascalCase (Street, From) but KSDK expects camelCase (street, from)
            String normalizedSubFieldName = ComplexFieldMetadata.normalizeBuiltInSubFieldName(fieldType, subFieldName);

            // Build dot notation path: "Address1.street", "Multi field1.Address1.city"
            String subFieldPath = fieldPath + "." + normalizedSubFieldName;
            LOGGER.debug("  Subfield path: '{}' (original name: '{}')", subFieldPath, subFieldName);

            // Check if this subfield is also a complex type (recursive case)
            if (ComplexFieldMetadata.isComplexFieldType(subFieldType)) {
                processComplexSubField(subFieldValues, fieldPath, subFieldPath, subFieldType,
                        subFieldValue, subFieldValueType, subFieldInnerType, subFieldName);
            } else {
                processSimpleSubField(subFieldValues, subFieldPath, subFieldType,
                        subFieldValue, subFieldValueType, subField);
            }
        }
    }

    /**
     * Processes a complex subfield (recursive case).
     */
    @SuppressWarnings("unchecked")
    private void processComplexSubField(ObjectNode subFieldValues, String fieldPath, String subFieldPath,
                                         String subFieldType, String subFieldValue, String subFieldValueType,
                                         Object subFieldInnerType, String subFieldName) {
        LOGGER.debug("  Subfield '{}' is a complex type: {}", subFieldName, subFieldType);

        // Try to get nested subfields from multiple sources
        List<Map<String, Object>> nestedInnerFields = null;

        // Priority 1: LLM innerFieldType
        if (subFieldInnerType instanceof List && !((List<?>) subFieldInnerType).isEmpty()) {
            nestedInnerFields = (List<Map<String, Object>>) subFieldInnerType;
            LOGGER.debug("  Using LLM innerFieldType for nested field");
        }

        // Priority 2: KSDK cache (for nested MultiField)
        if (nestedInnerFields == null || nestedInnerFields.isEmpty()) {
            nestedInnerFields = ksdkSubFieldsCache.get(subFieldPath);
            if (nestedInnerFields != null) {
                LOGGER.debug("  Using KSDK cache for nested field: {}", subFieldPath);
            }
        }

        // Priority 3: Built-in definitions
        if (nestedInnerFields == null || nestedInnerFields.isEmpty()) {
            nestedInnerFields = ComplexFieldMetadata.getBuiltInSubFields(subFieldType);
            if (nestedInnerFields != null) {
                LOGGER.debug("  Using built-in definitions for nested field: {}", FieldTypeUtils.extractSimpleFieldType(subFieldType));
            }
        }

        if (nestedInnerFields != null && !nestedInnerFields.isEmpty()) {
            LOGGER.info("  → RECURSIVE: Complex field '{}' (type: {}) with {} nested subfields",
                    subFieldPath, subFieldType, nestedInnerFields.size());
            processComplexField(subFieldValues, subFieldPath, subFieldType, nestedInnerFields, null);
        } else {
            LOGGER.warn("  ✗ Complex field '{}' has no subfields - treating as simple field", subFieldPath);
            // Fallback to simple field
            Map<String, String> valueData = new HashMap<>();
            valueData.put("fieldValue", subFieldValue);
            valueData.put("fieldValueType", subFieldValueType != null ? subFieldValueType : "CONSTANT");
            valueData.put("fieldType", subFieldType);

            ObjectNode subFieldEntry = subFieldValues.putObject(subFieldPath);
            subFieldValueBuilder.buildSingleSubFieldValue(subFieldEntry, subFieldType, valueData, null);
        }
    }

    /**
     * Processes a simple subfield.
     */
    @SuppressWarnings("unchecked")
    private void processSimpleSubField(ObjectNode subFieldValues, String subFieldPath, String subFieldType,
                                        String subFieldValue, String subFieldValueType, Map<String, Object> subField) {
        LOGGER.debug("  Subfield '{}' is a simple type: {}", subFieldPath, subFieldType);

        // Get options for this subfield (for PickOne/PickList)
        List<String> subFieldOptions = fieldOptionsCache.get(subFieldPath);
        if (subFieldOptions == null) {
            // Try to get from subField metadata
            Object optionsObj = subField.get("options");
            if (optionsObj instanceof List) {
                subFieldOptions = (List<String>) optionsObj;
            }
        }

        // Simple subfield - create entry with expression
        Map<String, String> valueData = new HashMap<>();
        valueData.put("fieldValue", subFieldValue);
        valueData.put("fieldValueType", subFieldValueType != null ? subFieldValueType : "CONSTANT");
        valueData.put("fieldType", subFieldType);

        ObjectNode subFieldEntry = subFieldValues.putObject(subFieldPath);
        subFieldValueBuilder.buildSingleSubFieldValue(subFieldEntry, subFieldType, valueData, subFieldOptions);

        LOGGER.info("  → ✓ Created simple subfield entry: '{}' (type: {}, value: '{}')",
                subFieldPath, subFieldType,
                subFieldValue != null ? subFieldValue : "<null>");
    }
}