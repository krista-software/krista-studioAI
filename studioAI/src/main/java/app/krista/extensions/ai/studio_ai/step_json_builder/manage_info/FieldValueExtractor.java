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

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Extracts field values from LLM responses.
 * Handles both Structure1 (innerFieldType) and Structure2 (subFieldValues) formats.
 */
public class FieldValueExtractor {

    private static final Logger LOGGER = LoggerFactory.getLogger(FieldValueExtractor.class);

    /**
     * Result class containing extracted field values and inner field type cache.
     */
    public static class ExtractionResult {
        public final Map<String, Map<String, String>> fieldValuesMap;
        public final Map<String, List<Map<String, Object>>> innerFieldTypeCache;

        public ExtractionResult(Map<String, Map<String, String>> fieldValuesMap,
                                Map<String, List<Map<String, Object>>> innerFieldTypeCache) {
            this.fieldValuesMap = fieldValuesMap;
            this.innerFieldTypeCache = innerFieldTypeCache;
        }
    }

    /**
     * Extracts field values from LLM response (both Structure1 and Structure2 formats).
     *
     * @param infoItem The infoItem from LLM response
     * @return ExtractionResult containing field values map and inner field type cache
     */
    public ExtractionResult extractFieldValuesFromLLM(Map<String, Object> infoItem) {
        Map<String, Map<String, String>> fieldValuesMap = new HashMap<>();
        Map<String, List<Map<String, Object>>> innerFieldTypeCache = new HashMap<>();

        try {
            // Edge case: null infoItem
            if (infoItem == null) {
                LOGGER.warn("extractFieldValuesFromLLM: infoItem is null");
                return new ExtractionResult(fieldValuesMap, innerFieldTypeCache);
            }

            // CRITICAL: Check for Structure2 (subFieldValues) first - this is the new format from prompt fix
            Object subFieldValuesObj = infoItem.get("subFieldValues");
            if (subFieldValuesObj instanceof Map) {
                return extractFromStructure2(subFieldValuesObj, fieldValuesMap, innerFieldTypeCache);
            }

            // Fallback to Structure1 (innerFieldType) - old format
            Object innerFieldTypeObj = infoItem.get("innerFieldType");
            if (innerFieldTypeObj instanceof List) {
                return extractFromStructure1(innerFieldTypeObj, fieldValuesMap, innerFieldTypeCache);
            } else if (innerFieldTypeObj != null) {
                LOGGER.debug("innerFieldType is not a List, type: {}", innerFieldTypeObj.getClass().getSimpleName());
            }
        } catch (Exception e) {
            LOGGER.error("Error extracting field values: {}", e.getMessage(), e);
        }
        return new ExtractionResult(fieldValuesMap, innerFieldTypeCache);
    }

    /**
     * Extracts field values from Structure2 format (subFieldValues).
     */
    @SuppressWarnings("unchecked")
    private ExtractionResult extractFromStructure2(Object subFieldValuesObj,
                                                   Map<String, Map<String, String>> fieldValuesMap,
                                                   Map<String, List<Map<String, Object>>> innerFieldTypeCache) {
        Map<String, Map<String, Object>> subFieldValues = (Map<String, Map<String, Object>>) subFieldValuesObj;
        LOGGER.info("Extracting field values from subFieldValues (Structure2): {} fields", subFieldValues.size());

        for (Map.Entry<String, Map<String, Object>> entry : subFieldValues.entrySet()) {
            String fieldName = entry.getKey();
            Map<String, Object> valueObj = entry.getValue();

            if (valueObj == null) {
                LOGGER.warn("Skipping field '{}' with null value object", fieldName);
                continue;
            }

            Map<String, String> valueData = new HashMap<>();

            // Extract expression, yieldValue, language from LLM response
            String expression = (String) valueObj.get("expression");
            String yieldValue = (String) valueObj.get("yieldValue");
            String language = (String) valueObj.get("language");

            LOGGER.debug("Field '{}': expression='{}', yieldValue='{}', language='{}'",
                    fieldName, expression, yieldValue, language);

            // Store as fieldValue for processing
            valueData.put("fieldValue", expression);
            valueData.put("fieldValueType", "CONSTANT"); // Structure2 always uses constants
            valueData.put("yieldValue", yieldValue);
            valueData.put("language", language);

            // Infer fieldType from yieldValue
            String fieldType = inferFieldTypeFromYieldValue(yieldValue);
            valueData.put("fieldType", fieldType);

            LOGGER.debug("Mapped field '{}' to fieldType '{}'", fieldName, fieldType);

            // SPECIAL CASE: MultiField with Map yieldValue
            // LLM returns: {"expression": "{\"Currency1\":500,\"Percentage1\":15}", "yieldValue": "Map"}
            // We need to parse this JSON and create innerFieldType structure
            if ("Map".equals(yieldValue) && expression != null && expression.startsWith("{")) {
                try {
                    LOGGER.info("Parsing MultiField expression for '{}': {}", fieldName, expression);
                    Map<String, Object> multiFieldData = parseMultiFieldExpression(expression);
                    if (!multiFieldData.isEmpty()) {
                        // Convert to innerFieldType format for complex field processing
                        List<Map<String, Object>> innerFields = new ArrayList<>();
                        for (Map.Entry<String, Object> mfEntry : multiFieldData.entrySet()) {
                            Map<String, Object> innerField = new HashMap<>();
                            innerField.put("name", mfEntry.getKey());
                            innerField.put("fieldValue", String.valueOf(mfEntry.getValue()));
                            innerField.put("fieldValueType", "CONSTANT");
                            // Will infer fieldType later from entity metadata
                            innerFields.add(innerField);
                        }
                        innerFieldTypeCache.put(fieldName, innerFields);
                        LOGGER.info("Cached {} subfields for MultiField '{}'", innerFields.size(), fieldName);
                    }
                } catch (Exception e) {
                    LOGGER.error("Failed to parse MultiField expression for '{}': {}", fieldName, e.getMessage());
                }
            }

            fieldValuesMap.put(fieldName, valueData);
        }

        LOGGER.info("Successfully extracted {} field values from subFieldValues", fieldValuesMap.size());
        return new ExtractionResult(fieldValuesMap, innerFieldTypeCache);
    }


    /**
     * Extracts field values from Structure1 format (innerFieldType).
     */
    @SuppressWarnings("unchecked")
    private ExtractionResult extractFromStructure1(Object innerFieldTypeObj,
                                                   Map<String, Map<String, String>> fieldValuesMap,
                                                   Map<String, List<Map<String, Object>>> innerFieldTypeCache) {
        List<Map<String, Object>> innerFields = (List<Map<String, Object>>) innerFieldTypeObj;
        LOGGER.info("Extracting field values from innerFieldType array with {} fields", innerFields.size());

        for (Map<String, Object> field : innerFields) {
            // Edge case: null field entry
            if (field == null) {
                LOGGER.warn("Skipping null field entry in innerFieldType");
                continue;
            }

            String name = (String) field.get("name");
            // CRITICAL FIX: Handle both String and ArrayList formats for fieldValue
            // DateRange/DateTimeRange can be: String "{"from":"...","to":"..."}" OR ArrayList [{name=from, value=...}, {name=to, value=...}]
            String fieldValue = convertFieldValueToString(field.get("fieldValue"), (String) field.get("fieldType"));
            String fieldValueType = (String) field.get("fieldValueType");
            String fieldType = (String) field.get("fieldType");
            Object innerFieldTypeValue = field.get("innerFieldType");
            Object actionsObj = field.get("actions");

            LOGGER.info("  Field '{}': fieldValue='{}', fieldValueType='{}', fieldType='{}'",
                    name, fieldValue, fieldValueType, fieldType);

            if (name != null) {
                Map<String, String> valueData = new HashMap<>();

                // CRITICAL FIX: For List fields with actions, convert actions to list expression
                if ("List".equalsIgnoreCase(fieldType) && actionsObj instanceof List && fieldValue == null) {
                    List<Map<String, Object>> actions = (List<Map<String, Object>>) actionsObj;
                    // Extract innerFieldType to check if it's Percentage (for percentage conversion)
                    String innerFieldTypeStr = innerFieldTypeValue != null ? innerFieldTypeValue.toString() : null;
                    String listExpression = convertActionsToListExpression(actions, innerFieldTypeStr);
                    valueData.put("fieldValue", listExpression);
                    LOGGER.info("Converted {} actions to list expression for field '{}' (innerFieldType: {}): {}",
                            actions.size(), name, innerFieldTypeStr, listExpression);
                } else {
                    valueData.put("fieldValue", fieldValue);
                }

                valueData.put("fieldValueType", fieldValueType != null ? fieldValueType : "CONSTANT");
                valueData.put("fieldType", fieldType);

                // CRITICAL: Store innerFieldType as structured data for complex fields
                if (innerFieldTypeValue != null) {
                    if (innerFieldTypeValue instanceof List) {
                        // Store the actual List structure for complex field processing
                        List<Map<String, Object>> innerList = (List<Map<String, Object>>) innerFieldTypeValue;
                        innerFieldTypeCache.put(name, innerList);
                        LOGGER.info("Cached innerFieldType for complex field '{}': {} subfields",
                                name, innerList.size());
                    } else {
                        // For simple types (e.g., List innerFieldType: "Text"), store as string
                        valueData.put("innerFieldType", innerFieldTypeValue.toString());
                        LOGGER.info("✓ Stored simple innerFieldType for field '{}': {}",
                                name, innerFieldTypeValue);
                    }
                }
                fieldValuesMap.put(name, valueData);
            } else {
                LOGGER.warn("Skipping field with null name in innerFieldType: {}", field);
            }
        }

        return new ExtractionResult(fieldValuesMap, innerFieldTypeCache);
    }

    /**
     * Infers field type from yieldValue returned by LLM in Structure2.
     * Maps yieldValue to corresponding field type.
     */
    private String inferFieldTypeFromYieldValue(String yieldValue) {
        if (yieldValue == null) {
            return "Text"; // Default
        }

        return switch (yieldValue) {
            case "Text", "RichText" -> "Text";
            case "Double" -> "Number";
            case "Long" -> "Date"; // Timestamps are Long
            case "?[]" -> "List";
            case "Map" -> "MultiField";
            case "Boolean" -> "Switch";
            default -> {
                LOGGER.warn("Unknown yieldValue '{}', defaulting to Text", yieldValue);
                yield "Text";
            }
        };
    }

    /**
     * Parses MultiField JSON expression from LLM into a Map.
     * Example: "{\"Currency1\":500,\"Percentage1\":15}" → Map with Currency1=500, Percentage1=15
     *
     * @param expression The JSON string expression from LLM
     * @return Map of field names to values
     */
    @SuppressWarnings("unchecked")
    private Map<String, Object> parseMultiFieldExpression(String expression) {
        Map<String, Object> result = new HashMap<>();

        if (expression == null || expression.trim().isEmpty()) {
            return result;
        }

        try {
            // Use Gson to parse JSON string
            com.google.gson.Gson gson = new com.google.gson.Gson();
            Map<String, Object> parsed = gson.fromJson(expression, Map.class);
            if (parsed != null) {
                result.putAll(parsed);
                LOGGER.debug("Successfully parsed MultiField expression: {} fields", result.size());
            }
        } catch (Exception e) {
            LOGGER.error("Failed to parse MultiField JSON expression '{}': {}", expression, e.getMessage());
        }

        return result;
    }

    /**
     * Converts List field actions array to a list expression.
     * For List of PickOne: [{"value": "a"}, {"value": "b"}] → "a, b" (flat list)
     * For List of Checkboxes: [{"value": "Option1, Option2"}, {"value": "Option3"}] → "[[\"Option1\",\"Option2\"],[\"Option3\"]]" (nested array)
     * For Percentage fields: [{"value": "10"}, {"value": "15"}] → "0.1, 0.15"
     *
     * @param actions The actions array from LLM response
     * @param innerFieldType The inner field type (e.g., "Text", "Percentage", "PickOne", "Checkboxes")
     * @return Comma-separated list of values OR nested array string for Checkboxes
     */
    private String convertActionsToListExpression(List<Map<String, Object>> actions, String innerFieldType) {
        if (actions == null || actions.isEmpty()) {
            return null;
        }

        boolean isPercentage = "Percentage".equalsIgnoreCase(innerFieldType);
        boolean isCheckboxes = "Checkboxes".equalsIgnoreCase(innerFieldType) || "PickList".equalsIgnoreCase(innerFieldType);

        // For Checkboxes/PickList: Build nested array format
        if (isCheckboxes) {
            List<String> nestedArrays = new ArrayList<>();

            for (Map<String, Object> action : actions) {
                Object valueObj = action.get("value");
                if (valueObj != null) {
                    String value = valueObj.toString();

                    // Split comma-separated values into array
                    String[] selections = value.split("\\s*,\\s*");
                    List<String> quotedSelections = new ArrayList<>();
                    for (String selection : selections) {
                        if (!selection.trim().isEmpty()) {
                            quotedSelections.add("\"" + selection.trim() + "\"");
                        }
                    }

                    // Create nested array: ["Option1","Option2"]
                    if (!quotedSelections.isEmpty()) {
                        nestedArrays.add("[" + String.join(",", quotedSelections) + "]");
                    }
                }
            }

            if (nestedArrays.isEmpty()) {
                return null;
            }

            // Return nested array format: [["Option1","Option2"],["Option3"]]
            String result = "[" + String.join(",", nestedArrays) + "]";
            LOGGER.debug("Converted {} Checkboxes actions to nested array: {}", actions.size(), result);
            return result;
        }

        // For other types (PickOne, Text, Number, etc.): Build flat list
        List<String> values = new ArrayList<>();

        for (Map<String, Object> action : actions) {
            Object valueObj = action.get("value");
            if (valueObj != null) {
                String value = valueObj.toString();

                values.add(value);
            }
        }

        if (values.isEmpty()) {
            return null;
        }

        // Return comma-separated values (will be formatted as list expression later)
        return String.join(", ", values);
    }

    /**
     * Converts fieldValue to String, handling both String and ArrayList formats.
     * DateRange/DateTimeRange fields can come in two formats from LLM:
     * 1. String format: {"from":"01-09-2025","to":"10-09-2025"}
     * 2. ArrayList format: [{name=from, value=01-09-2025, type=Date}, {name=to, value=10-09-2025, type=Date}]
     *
     * @param fieldValueObj The fieldValue object (can be String, ArrayList, or null)
     * @param fieldType The field type (DateRange, DateTimeRange, etc.)
     * @return String representation of the field value, or null if not convertible
     */
    @SuppressWarnings("unchecked")
    private String convertFieldValueToString(Object fieldValueObj, String fieldType) {
        // Case 1: null value
        if (fieldValueObj == null) {
            return null;
        }

        // Case 2: Already a String - return as-is
        if (fieldValueObj instanceof String) {
            return (String) fieldValueObj;
        }

        // Case 3: ArrayList format (DateRange/DateTimeRange from entity fields)
        if (fieldValueObj instanceof List) {
            List<Map<String, Object>> arrayList = (List<Map<String, Object>>) fieldValueObj;

            // Check if this is DateRange/DateTimeRange format
            if (isDateRangeArrayFormat(arrayList)) {
                String jsonString = convertDateRangeArrayToJson(arrayList);
                LOGGER.info("Converted ArrayList DateRange/DateTimeRange to JSON string: {}", jsonString);
                return jsonString;
            }

            // For other ArrayList formats, log warning and return null
            LOGGER.warn("Unexpected ArrayList format for fieldValue (fieldType: {}): {}", fieldType, arrayList);
            return null;
        }

        // Case 4: Unknown type - log warning and return string representation
        LOGGER.warn("Unexpected fieldValue type: {} (fieldType: {}), converting to string",
                fieldValueObj.getClass().getSimpleName(), fieldType);
        return fieldValueObj.toString();
    }

    /**
     * Checks if the ArrayList is in DateRange/DateTimeRange format.
     * Expected format: [{name=from, value=..., type=...}, {name=to, value=..., type=...}]
     */
    @SuppressWarnings("unchecked")
    private boolean isDateRangeArrayFormat(List<Map<String, Object>> arrayList) {
        if (arrayList == null || arrayList.size() != 2) {
            return false;
        }

        // Check if both elements have "name" and "value" keys
        for (Map<String, Object> item : arrayList) {
            if (item == null || !item.containsKey("name") || !item.containsKey("value")) {
                return false;
            }
        }

        // Check if names are "from" and "to"
        String name1 = (String) arrayList.get(0).get("name");
        String name2 = (String) arrayList.get(1).get("name");

        return ("from".equalsIgnoreCase(name1) && "to".equalsIgnoreCase(name2)) ||
                ("to".equalsIgnoreCase(name1) && "from".equalsIgnoreCase(name2));
    }

    /**
     * Converts DateRange/DateTimeRange ArrayList format to JSON string.
     * Input: [{name=from, value=01-09-2025, type=Date}, {name=to, value=10-09-2025, type=Date}]
     * Output: {"from":"01-09-2025","to":"10-09-2025"}
     */
    @SuppressWarnings("unchecked")
    private String convertDateRangeArrayToJson(List<Map<String, Object>> arrayList) {
        String fromValue = null;
        String toValue = null;

        for (Map<String, Object> item : arrayList) {
            String name = (String) item.get("name");
            Object value = item.get("value");

            if ("from".equalsIgnoreCase(name)) {
                fromValue = value != null ? value.toString() : null;
            } else if ("to".equalsIgnoreCase(name)) {
                toValue = value != null ? value.toString() : null;
            }
        }

        // Build JSON string
        StringBuilder json = new StringBuilder("{");
        if (fromValue != null) {
            json.append("\"from\":\"").append(fromValue).append("\"");
        }
        if (toValue != null) {
            if (fromValue != null) {
                json.append(",");
            }
            json.append("\"to\":\"").append(toValue).append("\"");
        }
        json.append("}");

        return json.toString();
    }
}