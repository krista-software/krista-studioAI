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

import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.google.gson.Gson;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.text.DecimalFormat;
import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.KristaFieldTypeMap.YIELD_MAP;
import static app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.ManageInfoUtils.*;

/**
 * Builder class for handling List action operations in ManageInfo step.
 * Extracts action-building logic from ManageInfoStepBuilder.
 * This class handles:
 * - Building actions for List of MultiField
 * - Building actions for List of Entity
 * - Building actions for regular List fields
 */
public class ListActionBuilder {

    private static final Logger LOGGER = LoggerFactory.getLogger(ListActionBuilder.class);
    private static final Gson GSON = new Gson();

    /**
     * Callback interface for methods that need to delegate back to ManageInfoStepBuilder.
     */
    public interface ListActionCallback {
        void processFieldValuesList(ObjectNode itemSubFieldValues, List<Map<String, Object>> fieldValues);
        void processFieldValuesList(ObjectNode itemSubFieldValues, List<Map<String, Object>> fieldValues, List<Map<String, Object>> fieldDefinitions);
        void processJsonStringValue(ObjectNode itemSubFieldValues, String jsonValue, List<Map<String, Object>> fieldDefinitions);
    }

    private final ListActionCallback callback;

    public ListActionBuilder(ListActionCallback callback) {
        this.callback = callback;
    }

    /**
     * Builds actions array for List of MultiField with itemSubFieldValues.
     */
    @SuppressWarnings("unchecked")
    public void buildListOfMultiFieldActions(ObjectNode jsonNode, Map<String, Object> infoItem, List<Map<String, Object>> fieldDefinitions) {
        Object actionsObj = infoItem.get("actions");
        if (actionsObj instanceof List) {
            List<?> actionsList = (List<?>) actionsObj;
            ArrayNode actionsArray = jsonNode.putArray("actions");

            for (Object actionObj : actionsList) {
                Map<String, Object> actionItem;

                // DEFENSIVE PROGRAMMING: Handle both JSON String and Map formats from LLM
                if (actionObj instanceof String) {
                    LOGGER.debug("Parsing action from JSON string: {}", actionObj);
                    try {
                        actionItem = GSON.fromJson((String) actionObj, Map.class);
                    } catch (Exception e) {
                        LOGGER.error("Failed to parse action JSON string: {}", actionObj, e);
                        continue;
                    }
                } else if (actionObj instanceof Map) {
                    actionItem = (Map<String, Object>) actionObj;
                } else {
                    LOGGER.warn("Unexpected action format: {} - {}", actionObj.getClass().getSimpleName(), actionObj);
                    continue;
                }

                ObjectNode action = actionsArray.addObject();

                String subType = getStringValue(actionItem, "subType");
                String mappedActionType = subType != null ? StringUtils.capitalize(subType.toLowerCase()) : "Add";
                action.put("actionType", mappedActionType);

                String position = getStringValue(actionItem, "position");
                Object indexObj = actionItem.get("index");
                int indexInt = (indexObj instanceof Number) ? ((Number) indexObj).intValue() : 0;

                String normalizedPosition = normalizePosition(position, indexInt);
                action.put("position", normalizedPosition);

                // Always use integer type for index to avoid serialization as 0.0
                action.put("index", indexInt);

                ObjectNode itemSubFieldValues = action.putObject("itemSubFieldValues");
                Object valueObj = actionItem.get("value");

                LOGGER.debug("Processing itemSubFieldValues for action. Value type: {}, Value: {}",
                        valueObj != null ? valueObj.getClass().getSimpleName() : "null", valueObj);

                try {
                    if (valueObj instanceof List) {
                        LOGGER.debug("Processing List format (new expected format)");
                        List<Map<String, Object>> fieldValues = (List<Map<String, Object>>) valueObj;
                        callback.processFieldValuesList(itemSubFieldValues, fieldValues, fieldDefinitions);
                    } else if (valueObj instanceof String) {
                        LOGGER.debug("Processing String format (old format fallback) with field definitions");
                        callback.processJsonStringValue(itemSubFieldValues, (String) valueObj, fieldDefinitions);
                    } else if (valueObj != null) {
                        LOGGER.warn("Unexpected value format for itemSubFieldValues: {} - {}",
                                valueObj.getClass().getSimpleName(), valueObj);
                        callback.processJsonStringValue(itemSubFieldValues, valueObj.toString(), fieldDefinitions);
                    } else {
                        LOGGER.debug("Null value for itemSubFieldValues - this is normal for some action types");
                    }
                } catch (Exception e) {
                    LOGGER.error("Error processing itemSubFieldValues for action: {}. Continuing with empty itemSubFieldValues.",
                            e.getMessage(), e);
                }

                if ("Replace".equalsIgnoreCase(mappedActionType)) {
                    ObjectNode valueNode = action.putObject("value");
                    valueNode.put("expression", "");
                    valueNode.put("yieldValue", "Map<Text, ?>");
                    valueNode.put("language", "Variable");
                    valueNode.putArray("consumedVariables");
                    action.putNull("existingValue");
                } else if ("Add".equalsIgnoreCase(mappedActionType)) {
                    action.putNull("value");
                    action.putNull("existingValue");
                }
            }
        }
    }

    /**
     * Builds actions array for List of Entity with itemSubFieldValues.
     */
    @SuppressWarnings("unchecked")
    public void buildListOfEntityActions(ObjectNode jsonNode, Map<String, Object> infoItem, List<Map<String, Object>> entitySubFields, Map<String, Object> optionsSettings) {
        Object actionsObj = infoItem.get("actions");
        if (actionsObj instanceof List) {
            List<?> actionsList = (List<?>) actionsObj;
            ArrayNode actionsArray = jsonNode.putArray("actions");

            for (Object actionObj : actionsList) {
                if (actionObj instanceof Map) {
                    Map<String, Object> action = (Map<String, Object>) actionObj;
                    ObjectNode actionNode = actionsArray.addObject();

                    String actionType = getStringValue(action, "subType");
                    actionNode.put("actionType", actionType != null ? StringUtils.capitalize(actionType.toLowerCase()) : "Add");

                    String position = getStringValue(action, "position");
                    int indexInt = getIntValue(action, "index", 0);
                    actionNode.put("position", normalizePosition(position, indexInt));
                    actionNode.put("index", indexInt);

                    ObjectNode itemSubFieldValues = actionNode.putObject("itemSubFieldValues");

                    Object valueObj = action.get("value");
                    if (valueObj instanceof List) {
                        List<Map<String, Object>> valueList = (List<Map<String, Object>>) valueObj;

                        for (Map<String, Object> fieldValue : valueList) {
                            String fieldName = getStringValue(fieldValue, "name");
                            String fieldValueStr = getStringValue(fieldValue, "value");
                            String fieldType = getStringValue(fieldValue, "type");
                            String fieldValueType = getStringValue(fieldValue, "fieldValueType");

                            if (fieldName != null && fieldValueStr != null) {
                                ObjectNode fieldValueNode = itemSubFieldValues.putObject(fieldName);

                                // CONTEXT_VARIABLE / Variable: build scope variable reference
                                if ("CONTEXT_VARIABLE".equalsIgnoreCase(fieldValueType) || "Variable".equalsIgnoreCase(fieldValueType)) {
                                    String expression = getScopeVariable(fieldValueStr);
                                    fieldValueNode.put("expression", expression);
                                    fieldValueNode.put("yieldValue", getYieldValue(fieldType));
                                    fieldValueNode.put("language", "Variable");
                                    fieldValueNode.putArray("consumedVariables");
                                    LOGGER.info("[CONTEXT_VARIABLE] Entity subfield '{}' = '{}' (Variable)", fieldName, expression);
                                    continue;
                                }

                                // Convert date/time fields to epoch milliseconds
                                String expression = fieldValueStr;
                                String language = isNumeric(fieldValueStr) ? "Constant" : "RichText";

                                if (isDateTimeField(fieldType)) {
                                    // For Date/DateTime/Time fields, convert to epoch milliseconds
                                    expression = formatDateTimeExpression(fieldValueStr, fieldType, optionsSettings);
                                    language = "Constant";
                                    LOGGER.debug("[DATE-CONVERSION] Converted {} field '{}': '{}' → '{}'",
                                            fieldType, fieldName, fieldValueStr, expression);
                                }

                                fieldValueNode.put("expression", expression);
                                fieldValueNode.put("yieldValue", getYieldValue(fieldType));
                                fieldValueNode.put("language", language);
                                fieldValueNode.putArray("consumedVariables");
                            }
                        }
                    }
                }
            }
        } else {
            jsonNode.putArray("actions");
        }
    }

    /**
     * Builds actions array for regular List fields (non-MultiField, non-Entity).
     */
    @SuppressWarnings("unchecked")
    public void buildListActions(ObjectNode jsonNode, Map<String, Object> infoItem, String innerFieldType, Map<String, Object> optionsSettings) {
        Object actionsObj = infoItem.get("actions");
        if (actionsObj != null) {
            try {
                List<Object> listValues;

                if (actionsObj instanceof List) {
                    listValues = (List<Object>) actionsObj;
                } else if (actionsObj instanceof String) {
                    String actionsStr = (String) actionsObj;
                    if (actionsStr.isEmpty()) {
                        return;
                    }
                    listValues = GSON.fromJson(actionsStr, List.class);
                } else {
                    LOGGER.warn("Unexpected actions type: {}", actionsObj.getClass().getSimpleName());
                    return;
                }

                ArrayNode actionsArray = jsonNode.putArray("actions");

                for (Object value : listValues) {
                    Map<String, Object> actionItem = (Map<String, Object>) value;
                    String actionType = getStringValue(actionItem, "type");
                    String subType = getStringValue(actionItem, "subType");
                    Boolean variableExist = (Boolean) actionItem.get("variableExists");
                    Object valueObj = actionItem.get("value");

                    if ((!"Remove".equalsIgnoreCase(subType) && valueObj == null) ||
                            (actionType != null && actionType.equalsIgnoreCase("Variable") && !variableExist)) {
                        continue;
                    }

                    String actionValue = "";
                    if (valueObj != null) {
                        if (valueObj instanceof Number) {
                            DecimalFormat df = new DecimalFormat("#");
                            actionValue = df.format(((Number) valueObj).longValue());
                        } else if (valueObj instanceof List && isPickTypeField(innerFieldType)) {
                            // Handle PickOne/PickList/Checkboxes when LLM returns MultiField-like array structure
                            // Extract the actual value from the array: [{name: "field", value: "val", type: "PickList"}]
                            actionValue = extractPickListValueFromArray((List<?>) valueObj);
                        } else {
                            actionValue = String.valueOf(valueObj);
                        }
                    }

                    String actionPosition = getStringValue(actionItem, "position");
                    Object indexObj = actionItem.get("index");
                    int indexInt = (indexObj instanceof Number) ? ((Number) indexObj).intValue() : 0;

                    LOGGER.info("Action SubType: {}, Action Value: {}, Action Position: {}", subType, actionValue, actionPosition);
                    ObjectNode action = actionsArray.addObject();

                    String mappedActionType = subType != null ? StringUtils.capitalize(subType.toLowerCase()) : "Add";
                    action.put("actionType", mappedActionType);

                    String normalizedPosition = normalizePosition(actionPosition, indexInt);
                    action.put("position", normalizedPosition);

                    if ("Add".equalsIgnoreCase(mappedActionType) || "Replace".equalsIgnoreCase(mappedActionType)) {
                        ObjectNode valueNode = action.putObject("value");
                        if (actionType != null && actionType.equalsIgnoreCase("Variable")) {
                            valueNode.put("expression", getScopeVariable(actionValue));
                            valueNode.put("language", "Variable");
                        } else {
                            String expression;
                            String language;

                            if (innerFieldType != null && (innerFieldType.equalsIgnoreCase("Text") ||
                                    innerFieldType.equalsIgnoreCase("Paragraph") ||
                                    innerFieldType.equalsIgnoreCase("RichText") ||
                                    innerFieldType.equalsIgnoreCase("Label"))) {
                                language = "RichText";
                                expression = actionValue;
                            } else if (isPickTypeField(innerFieldType)) {
                                // For PickOne/PickList/Checkboxes, format as array
                                language = "Constant";
                                expression = formatPickListExpression(actionValue);
                            } else if ("Percentage".equalsIgnoreCase(innerFieldType)) {
                                // LLM returns decimal format (0.1 for 10%, 5.0 for 500%) — pass through
                                language = "Constant";
                                expression = formatPercentageValue(actionValue);
                            } else if (isDateTimeField(innerFieldType)) {
                                // For Date/DateTime/Time fields, convert to epoch milliseconds
                                language = "Constant";
                                expression = formatDateTimeExpression(actionValue, innerFieldType, optionsSettings);
                            } else {
                                language = "Constant";
                                if (actionValue != null && !actionValue.startsWith("\"") && needsQuotesForConstant(innerFieldType)) {
                                    expression = "\"" + actionValue + "\"";
                                } else {
                                    expression = actionValue;
                                }
                            }

                            valueNode.put("expression", expression);
                            valueNode.put("language", language);
                        }
                        valueNode.put("yieldValue", YIELD_MAP.getOrDefault(innerFieldType, "Text"));
                        valueNode.putArray("consumedVariables");
                    }

                    // Add existingValue before index to match expected field order
                    if ("Add".equalsIgnoreCase(mappedActionType) || "Replace".equalsIgnoreCase(mappedActionType)) {
                        action.putNull("existingValue");
                    }

                    // Always use integer type for index to avoid serialization as 0.0
                    action.put("index", indexInt);

                    action.putObject("itemSubFieldValues");
                }
            } catch (Exception e) {
                LOGGER.error("Failed to parse actions for List field: {}", actionsObj, e);
            }
        }
    }

    /**
     * Checks if a field type is PickOne, PickList, or Checkboxes.
     */
    private static boolean isPickTypeField(String fieldType) {
        return fieldType != null && (
                fieldType.equalsIgnoreCase("PickOne") ||
                fieldType.equalsIgnoreCase("PickList") ||
                fieldType.equalsIgnoreCase("Checkboxes")
        );
    }

    /**
     * Checks if a field type is Date, DateTime, or Time.
     */
    private static boolean isDateTimeField(String fieldType) {
        return fieldType != null && (
                fieldType.equalsIgnoreCase("Date") ||
                fieldType.equalsIgnoreCase("DateTime") ||
                fieldType.equalsIgnoreCase("Time")
        );
    }

    /**
     * Formats a Date/DateTime/Time value into timestamp format.
     * Delegates to ExpressionFormatUtils to avoid code duplication.
     *
     * @param value The date/time string to format
     * @param fieldType The field type (Date, DateTime, Time)
     * @param optionsSettings Options settings containing timezone
     * @return Formatted timestamp expression
     */
    private static String formatDateTimeExpression(String value, String fieldType, Map<String, Object> optionsSettings) {
        return ExpressionFormatUtils.formatDateTimeExpression(value, fieldType, optionsSettings);
    }

    /**
     * Extracts the actual PickList value from a MultiField-like array structure.
     * Handles cases where LLM returns: [{name: "field", value: "val", type: "PickList"}]
     * Returns the value field from the first element.
     */
    @SuppressWarnings("unchecked")
    private static String extractPickListValueFromArray(List<?> valueList) {
        if (valueList == null || valueList.isEmpty()) {
            return "";
        }

        Object firstElement = valueList.get(0);
        if (firstElement instanceof Map) {
            Map<String, Object> fieldMap = (Map<String, Object>) firstElement;
            Object value = fieldMap.get("value");
            if (value != null) {
                return String.valueOf(value);
            }
        }

        // Fallback: if structure is unexpected, return the whole list as string
        return String.valueOf(valueList);
    }

    /**
     * Formats a PickList/Checkboxes value as an array expression.
     * Delegates to ExpressionFormatUtils to avoid code duplication.
     *
     * @param value The value to format
     * @return Formatted array expression like ["Option 1","Option 2"]
     */
    private static String formatPickListExpression(String value) {
        return ExpressionFormatUtils.formatPickListExpression(value);
    }

    /**
     * Formats percentage value for expression. LLM returns decimal format directly
     * (e.g., 0.1 for 10%, 5.0 for 500%) — no conversion needed, just validate.
     *
     * @param value The percentage value in decimal format (e.g., "0.1", "5.0")
     * @return The validated value as string
     */
    private static String formatPercentageValue(String value) {
        if (value == null || value.isEmpty()) {
            return "0";
        }
        try {
            double num = Double.parseDouble(value.trim());
            return String.valueOf(num);
        } catch (NumberFormatException e) {
            LOGGER.warn("Invalid percentage value: '{}' - using as-is", value);
            return value;
        }
    }
}
