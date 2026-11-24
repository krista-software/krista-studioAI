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

import app.krista.extensions.ai.studio_ai.utils.DateUtils;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.Constants.DEFAULT_ZONE;
import static app.krista.extensions.ai.studio_ai.constants.KristaFieldTypeMap.YIELD_MAP;
import static app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.DateTimeListConverter.isDateRangeField;
import static app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.DateTimeListConverter.isDateTimeField;
import static app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.ExpressionFormatUtils.*;
import static app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.ManageInfoUtils.*;

/**
 * Processes subfield values for MultiField structures.
 * Handles Entity, nested MultiField, List, PickList, and simple field value processing.
 */
public class MultiFieldSubFieldValueProcessor {

    private static final Logger LOGGER = LoggerFactory.getLogger(MultiFieldSubFieldValueProcessor.class);

    private MultiFieldSubFieldValueProcessor() {
        // Utility class - prevent instantiation
    }

    /**
     * Processes Entity subfield values recursively.
     */
    @SuppressWarnings("unchecked")
    public static void processEntitySubFieldValues(ObjectNode subFieldValuesNode, Map<String, Object> fieldDef,
                                                   String fieldPath, int depth,
                                                   SubFieldValueCallback callback) {
        Object nestedInnerFieldTypeObj = fieldDef.get("innerFieldType");
        if (nestedInnerFieldTypeObj instanceof List) {
            List<Map<String, Object>> entityFields = (List<Map<String, Object>>) nestedInnerFieldTypeObj;
            LOGGER.debug("Processing Entity '{}' with {} subfields", fieldPath, entityFields.size());

            for (Map<String, Object> entityFieldDef : entityFields) {
                callback.buildMultiFieldSubFieldValues(subFieldValuesNode, entityFieldDef, fieldPath, depth + 1);
            }
        }
    }

    /**
     * Processes nested MultiField subfield values recursively.
     */
    @SuppressWarnings("unchecked")
    public static void processNestedMultiFieldSubFieldValues(ObjectNode subFieldValuesNode, Map<String, Object> fieldDef,
                                                             String fieldPath, int depth,
                                                             SubFieldValueCallback callback) {
        Object nestedInnerFieldTypeObj = fieldDef.get("innerFieldType");
        if (nestedInnerFieldTypeObj instanceof List) {
            List<Map<String, Object>> nestedFields = (List<Map<String, Object>>) nestedInnerFieldTypeObj;
            LOGGER.debug("Recursing into nested MultiField '{}' with {} subfields", fieldPath, nestedFields.size());

            for (Map<String, Object> nestedFieldDef : nestedFields) {
                callback.buildMultiFieldSubFieldValues(subFieldValuesNode, nestedFieldDef, fieldPath, depth + 1);
            }
        }
    }

    /**
     * Processes List subfield values.
     * @param optionsSettings Options settings containing timezone (can be null, will use system default)
     */
    @SuppressWarnings("unchecked")
    public static void processListSubFieldValues(ObjectNode subFieldValuesNode, Map<String, Object> fieldDef,
                                                 String fieldPath, Object fieldValueObj, Map<String, Object> optionsSettings) {
        // Extract inner field type to check if date/time conversion is needed
        String innerFieldType = null;
        Object innerFieldTypeObj = fieldDef.get("innerFieldType");
        if (innerFieldTypeObj instanceof String) {
            innerFieldType = (String) innerFieldTypeObj;
        } else if (innerFieldTypeObj instanceof Map) {
            Map<String, Object> innerFieldTypeMap = (Map<String, Object>) innerFieldTypeObj;
            innerFieldType = getStringValue(innerFieldTypeMap, "fieldType");
        }

        LOGGER.debug("Processing List field '{}' with innerFieldType: {}", fieldPath, innerFieldType);

        Object actionsObj = fieldDef.get("actions");
        if (actionsObj != null) {
            LOGGER.debug("Processing List field '{}' with actions", fieldPath);

            List<String> values = new ArrayList<>();
            if (actionsObj instanceof List) {
                List<Map<String, Object>> actionsList = (List<Map<String, Object>>) actionsObj;
                for (Map<String, Object> action : actionsList) {
                    Object valueObj = action.get("value");
                    if (valueObj != null) {
                        values.add(valueObj.toString());
                    }
                }
            }

            if (!values.isEmpty()) {
                String listExpression;

                // CRITICAL FIX: Handle date/time conversion for List of Date/DateTime/Time
                if (isDateTimeField(innerFieldType)) {
                    // Extract timezone from optionsSettings
                    String zone = optionsSettings != null ? (String) optionsSettings.get("KristaTimeZone") : null;
                    ZoneId zoneId = zone == null ? DEFAULT_ZONE : ZoneId.of(zone);

                    // Convert list of values to comma-separated string for DateTimeListConverter
                    String valuesStr = String.join(",", values);
                    listExpression = DateTimeListConverter.convertListOfDateTimeToExpression(valuesStr, innerFieldType, zoneId);
                    LOGGER.info("Converted List of {} to epoch milliseconds: {}", innerFieldType, listExpression);
                } else if (isDateRangeField(innerFieldType)) {
                    // CRITICAL FIX: Handle date/time range conversion for List of DateRange/DateTimeRange
                    // Extract timezone from optionsSettings
                    String zone = optionsSettings != null ? (String) optionsSettings.get("KristaTimeZone") : null;
                    ZoneId zoneId = zone == null ? DEFAULT_ZONE : ZoneId.of(zone);

                    // Convert list of values to comma-separated string for DateTimeListConverter
                    String valuesStr = String.join(",", values);
                    listExpression = DateTimeListConverter.convertListOfDateRangeToExpression(valuesStr, innerFieldType, zoneId);
                    LOGGER.info("Converted List of {} to epoch milliseconds: {}", innerFieldType, listExpression);
                } else {
                    listExpression = formatListExpressionFromValues(values);
                }

                ObjectNode fieldValueNode = subFieldValuesNode.putObject(fieldPath);
                fieldValueNode.put("expression", listExpression);
                fieldValueNode.put("yieldValue", "?[]");
                fieldValueNode.put("language", "Constant");
                fieldValueNode.putArray("consumedVariables");

                LOGGER.debug("Added subFieldValue for List '{}': {}", fieldPath, listExpression);
            }
        } else if (fieldValueObj != null) {
            LOGGER.debug("Processing List field '{}' with fieldValue", fieldPath);

            String listExpression;

            // CRITICAL FIX: Handle date/time conversion for List of Date/DateTime/Time
            if (isDateTimeField(innerFieldType)) {
                // Extract timezone from optionsSettings
                String zone = optionsSettings != null ? (String) optionsSettings.get("KristaTimeZone") : null;
                ZoneId zoneId = zone == null ? DEFAULT_ZONE : ZoneId.of(zone);

                listExpression = DateTimeListConverter.convertListOfDateTimeToExpression(fieldValueObj.toString(), innerFieldType, zoneId);
                LOGGER.debug("Converted List of {} to epoch milliseconds: {}", innerFieldType, listExpression);
            } else if (isDateRangeField(innerFieldType)) {
                // CRITICAL FIX: Handle date/time range conversion for List of DateRange/DateTimeRange
                listExpression = convertListOfDateRangeToExpressionFromString(fieldValueObj.toString(), innerFieldType, optionsSettings);
                LOGGER.debug("Converted List of {} to epoch milliseconds: {}", innerFieldType, listExpression);
            } else {
                listExpression = formatListExpression(fieldValueObj);
            }

            ObjectNode fieldValueNode = subFieldValuesNode.putObject(fieldPath);
            fieldValueNode.put("expression", listExpression);
            fieldValueNode.put("yieldValue", "?[]");
            fieldValueNode.put("language", "Constant");
            fieldValueNode.putArray("consumedVariables");

            LOGGER.debug("Added subFieldValue for List '{}': {}", fieldPath, listExpression);
        } else {
            LOGGER.debug("Skipping List field '{}' - no actions or fieldValue", fieldPath);
        }
    }

    /**
     * Processes complex field (Address, Location, DateRange, DateTimeRange) subfield values.
     * All complex types process individual subfields via callback, so only user-specified
     * subfields get values and unchanged subfields are preserved.
     *
     * @param optionsSettings Options settings containing timezone (can be null, will use system default)
     */
    @SuppressWarnings("unchecked")
    public static void processComplexFieldSubFieldValues(ObjectNode subFieldValuesNode, Map<String, Object> fieldDef,
                                                         String fieldPath, int depth,
                                                         SubFieldValueCallback callback,
                                                         Map<String, Object> optionsSettings) {
        String fieldType = getStringValue(fieldDef, "fieldType");
        Object fieldValueObj = fieldDef.get("fieldValue");

        LOGGER.info("[COMPLEX-FIELD] Processing Complex field '{}' of type '{}' with fieldValue: {} (type: {})",
                fieldPath, fieldType, fieldValueObj, fieldValueObj != null ? fieldValueObj.getClass().getSimpleName() : "null");
        LOGGER.info("[COMPLEX-FIELD] fieldDef keys: {}", fieldDef.keySet());

        // Process individual subfields via callback (same for all complex types: Address, Location, DateRange, DateTimeRange)
        // Only subfields with values will get entries — unchanged subfields are not touched
        Object innerFieldTypeObj = fieldDef.get("innerFieldType");
        if (innerFieldTypeObj instanceof List) {
            List<Map<String, Object>> subfields = (List<Map<String, Object>>) innerFieldTypeObj;
            LOGGER.info("[COMPLEX-FIELD] Processing {} individual subfields for '{}' of type '{}'",
                    subfields.size(), fieldPath, fieldType);

            for (Map<String, Object> subfieldDef : subfields) {
                callback.buildMultiFieldSubFieldValues(subFieldValuesNode, subfieldDef, fieldPath, depth + 1);
            }
        } else {
            LOGGER.debug("[COMPLEX-FIELD] No innerFieldType found for '{}' - no subfield values to process", fieldPath);
        }
    }

    /**
     * Builds DateRange/DateTimeRange expression from innerFieldType subfields.
     * Extracts From/To values from subfields and converts to ({from:timestamp,to:timestamp}) format.
     *
     * <p><b>Null Value Handling:</b> If both From and To values are null/empty, returns empty string
     * to avoid generating unwanted default values. This ensures fields without user-provided values
     * remain empty rather than showing placeholder timestamps.</p>
     *
     * @param innerFields List of subfield definitions containing From and To fields
     * @param optionsSettings Options settings containing timezone (can be null, will use system default)
     * @return Expression string in format ({from:timestamp,to:timestamp}), or empty string if no values provided
     */
    private static String buildDateRangeExpressionFromSubfields(List<Map<String, Object>> innerFields, Map<String, Object> optionsSettings) {
        if (innerFields == null || innerFields.isEmpty()) {
            LOGGER.warn("buildDateRangeExpressionFromSubfields: innerFields is null or empty");
            return "";
        }

        // Extract timezone
        java.time.ZoneId zoneId = java.time.ZoneId.systemDefault();
        if (optionsSettings != null) {
            String zone = (String) optionsSettings.get("KristaTimeZone");
            if (zone != null) {
                try {
                    zoneId = java.time.ZoneId.of(zone);
                } catch (Exception e) {
                    LOGGER.warn("[DATE-CONVERSION] Invalid timezone '{}', using system default", zone);
                }
            }
        }

        String fromValue = null;
        String toValue = null;

        // Extract From and To values from innerFields
        for (Map<String, Object> subField : innerFields) {
            String name = getStringValue(subField, "name");
            String fieldValue = getStringValue(subField, "fieldValue");

            if ("From".equalsIgnoreCase(name)) {
                fromValue = fieldValue;
                LOGGER.debug("Found 'From' value: {}", fromValue);
            } else if ("To".equalsIgnoreCase(name)) {
                toValue = fieldValue;
                LOGGER.debug("Found 'To' value: {}", toValue);
            }
        }

        // BUG-001 FIX: Check if both values are null/empty - return empty string to avoid default values
        boolean hasFromValue = fromValue != null && !fromValue.isEmpty();
        boolean hasToValue = toValue != null && !toValue.isEmpty();

        if (!hasFromValue && !hasToValue) {
            LOGGER.debug("[NULL-VALUE-DETECTION] Both From and To are null/empty - returning empty expression (no default values)");
            return "";
        }

        // Convert to timestamps (only if at least one value exists)
        String from = "0";
        String to = "0";

        if (hasFromValue) {
            LOGGER.info("[DATE-CONVERSION] Converting DateRange 'from' value: '{}' with timezone: {}", fromValue, zoneId);
            Long fromTimestamp = app.krista.extensions.ai.studio_ai.utils.DateUtils.parseToEpochMillis(fromValue, zoneId);
            if (fromTimestamp != null) {
                from = String.valueOf(fromTimestamp);
                LOGGER.info("[DATE-CONVERSION] ✓ Converted 'from' → {}", from);
            } else {
                LOGGER.error("[DATE-CONVERSION] ✗ FAILED to convert 'from' value - using 0");
            }
        }

        if (hasToValue) {
            LOGGER.info("[DATE-CONVERSION] Converting DateRange 'to' value: '{}' with timezone: {}", toValue, zoneId);
            Long toTimestamp = app.krista.extensions.ai.studio_ai.utils.DateUtils.parseToEpochMillis(toValue, zoneId);
            if (toTimestamp != null) {
                to = String.valueOf(toTimestamp);
                LOGGER.info("[DATE-CONVERSION] ✓ Converted 'to' → {}", to);
            } else {
                LOGGER.error("[DATE-CONVERSION] ✗ FAILED to convert 'to' value - using 0");
            }
        }

        String expression = "({from:" + from + ",to:" + to + "})";
        LOGGER.info("✓ Built DateRange/DateTimeRange expression from subfields: {}", expression);
        return expression;
    }

    /**
     * Builds DateRange/DateTimeRange expression from JSON string value.
     * Parses JSON like {"from":"24-11-2025 15:00:00","to":"26-11-2025 19:00:00"}
     * and converts to ({from:timestamp,to:timestamp}) format.
     *
     * <p><b>Refactored:</b> Uses DateRangeParser utility to eliminate code duplication.</p>
     *
     * @param optionsSettings Options settings containing timezone (can be null, will use system default)
     */
    private static String buildDateRangeExpression(String jsonValue, String fieldType, Map<String, Object> optionsSettings) {
        if (jsonValue == null || jsonValue.trim().isEmpty()) {
            LOGGER.debug("Empty JSON value for DateRange/DateTimeRange");
            return "";
        }

        try {
            // Use DateRangeParser to parse and convert (eliminates duplication)
            DateRangeParser.DateRangeResult result = DateRangeParser.parseAndConvertToTimestamps(jsonValue, optionsSettings);

            // Build expression string
            String from = result.getFromTimestampAsString();
            String to = result.getToTimestampAsString();

            String expression = "({from:" + from + ",to:" + to + "})";
            LOGGER.info("✓ Built DateRange/DateTimeRange expression: {}", expression);
            return expression;

        } catch (Exception e) {
            LOGGER.error("Failed to parse DateRange/DateTimeRange JSON value '{}': {}", jsonValue, e.getMessage(), e);
            return "";
        }
    }

    /**
     * Processes PickList/Checkboxes subfield values.
     */
    public static void processPickListSubFieldValues(ObjectNode subFieldValuesNode, String fieldPath, Object fieldValueObj) {
        LOGGER.debug("Processing PickList/Checkboxes field '{}' with value '{}'", fieldPath, fieldValueObj);

        ObjectNode fieldValueNode = subFieldValuesNode.putObject(fieldPath);
        String rawValue = fieldValueObj.toString();
        String expression = formatPickListExpression(rawValue);

        fieldValueNode.put("expression", expression);
        fieldValueNode.put("yieldValue", "Text[]");
        fieldValueNode.put("language", "Constant");
        fieldValueNode.putArray("consumedVariables");

        LOGGER.debug("Added subFieldValue for PickList/Checkboxes '{}': {}", fieldPath, expression);
    }

    /**
     * Processes simple field subfield values.
     */
    public static void processSimpleSubFieldValues(ObjectNode subFieldValuesNode, String fieldPath, String fieldType,
                                                   Object fieldValueObj, String fieldValueType) {
        if (fieldValueType == null) {
            fieldValueType = "CONSTANT";
            LOGGER.debug("fieldValueType is null for '{}', defaulting to CONSTANT", fieldPath);
        }

        LOGGER.debug("Adding subFieldValue for '{}' with value '{}'", fieldPath, fieldValueObj);

        ObjectNode fieldValueNode = subFieldValuesNode.putObject(fieldPath);

        String expression;
        String language;

        if ("context_variable".equalsIgnoreCase(fieldValueType)) {
            expression = getScopeVariable(fieldValueObj.toString());
            language = "Variable";
        } else {
            String rawValue = fieldValueObj.toString();

            if ("Text".equalsIgnoreCase(fieldType) || "Paragraph".equalsIgnoreCase(fieldType) ||
                    "RichText".equalsIgnoreCase(fieldType) || "Label".equalsIgnoreCase(fieldType)) {
                language = "RichText";
                expression = rawValue;
            } else if ("Percentage".equalsIgnoreCase(fieldType)) {
                language = "Constant";
                expression = formatPercentageValue(rawValue);
            } else if ("Unit".equalsIgnoreCase(fieldType)) {
                // UNIT FIELD FIX: Extract numeric value from strings like "50 kg" → "50"
                language = "Constant";
                expression = extractNumericValue(rawValue);
                LOGGER.debug("Unit field '{}': extracted numeric value '{}' from '{}'", fieldPath, expression, rawValue);
            } else if (DateConversionUtils.isDateTimeField(fieldType)) {
                // DATE CONVERSION: For Date/DateTime/Time fields, convert to timestamp
                language = "Constant";
                Long timestamp = DateConversionUtils.convertWithSystemDefault(rawValue);
                expression = timestamp != null ? String.valueOf(timestamp) : rawValue;
            } else {
                language = "Constant";
                if (needsQuotesForConstant(fieldType)) {
                    expression = "\"" + rawValue + "\"";
                } else {
                    expression = rawValue;
                }
            }
        }

        fieldValueNode.put("expression", expression);
        fieldValueNode.put("yieldValue", YIELD_MAP.getOrDefault(fieldType, "Text"));
        fieldValueNode.put("language", language);
        fieldValueNode.putArray("consumedVariables");

        LOGGER.debug("Added subFieldValue: {} = {}", fieldPath, fieldValueNode.get("expression"));
    }

    /**
     * Formats percentage value for expression. LLM returns decimal format directly
     * (e.g., 0.55 for 55%, 5.0 for 500%) — no conversion needed, just validate.
     *
     * @param value The percentage value in decimal format (e.g., "0.55", "5.0")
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

    /**
     * Converts a list of DateRange/DateTimeRange values from a single string value.
     * Input format: "([\"[{name=from, value=01-09-2024, type=Date}, {name=to, value=10-09-2024, type=Date}]\",\"[{name=from, value=15-10-2025, type=Date}, {name=to, value=20-10-2025, type=Date}]\"])"
     * Output: "([{\"from\":1770720000000,\"to\":1770806400000},{\"from\":1770807000000,\"to\":1770893400000}])"
     */
    private static String convertListOfDateRangeToExpressionFromString(String value, String innerFieldType, Map<String, Object> optionsSettings) {
        if (value == null || value.trim().isEmpty()) {
            return "([])";
        }

        // Extract timezone from optionsSettings
        String zone = optionsSettings != null ? (String) optionsSettings.get("KristaTimeZone") : null;
        ZoneId zoneId = zone == null ? DEFAULT_ZONE : ZoneId.of(zone);

        try {
            // Remove outer parentheses and brackets if present: "([...])" -> "..."
            String cleaned = value.trim();
            if (cleaned.startsWith("([") && cleaned.endsWith("])")) {
                cleaned = cleaned.substring(2, cleaned.length() - 2);
            } else if (cleaned.startsWith("[") && cleaned.endsWith("]")) {
                cleaned = cleaned.substring(1, cleaned.length() - 1);
            }

            if (cleaned.trim().isEmpty()) {
                return "([])";
            }

            // Parse each range object
            // Format: "\"[{name=from, value=01-09-2024, type=Date}, {name=to, value=10-09-2024, type=Date}]\",\"[{name=from, value=15-10-2025, type=Date}, {name=to, value=20-10-2025, type=Date}]\""
            List<String> convertedRanges = new ArrayList<>();

            // Split by "\",\"" to separate range objects
            String[] rangeStrings = cleaned.split("\",\"");

            for (String rangeStr : rangeStrings) {
                // Remove quotes
                String unquoted = rangeStr.replaceAll("^\"|\"$", "").trim();

                // Parse the range object: "[{name=from, value=01-09-2024, type=Date}, {name=to, value=10-09-2024, type=Date}]"
                String fromValue = extractValueFromRangeObject(unquoted, "from");
                String toValue = extractValueFromRangeObject(unquoted, "to");

                if (fromValue != null && toValue != null) {
                    // Convert to timestamps
                    Long fromTimestamp = DateUtils.parseToEpochMillis(fromValue, zoneId);
                    Long toTimestamp = DateUtils.parseToEpochMillis(toValue, zoneId);

                    if (fromTimestamp != null && toTimestamp != null) {
                        String convertedRange = "{\\\"from\\\":" + fromTimestamp + ",\\\"to\\\":" + toTimestamp + "}";
                        convertedRanges.add(convertedRange);
                        LOGGER.debug("Converted range: from='{}' ({}) to='{}' ({})", fromValue, fromTimestamp, toValue, toTimestamp);
                    } else {
                        LOGGER.warn("Failed to convert range timestamps: from='{}', to='{}'", fromValue, toValue);
                    }
                } else {
                    LOGGER.warn("Failed to extract from/to values from range: {}", unquoted);
                }
            }

            if (convertedRanges.isEmpty()) {
                return "([])";
            }

            // Format as array: [{...},{...}]
            String rangesStr = String.join(",", convertedRanges);
            return "([" + rangesStr + "])";

        } catch (Exception e) {
            LOGGER.error("Error converting list of date ranges from string '{}': {}", value, e.getMessage(), e);
            return "([])";
        }
    }

    /**
     * Extracts the value for a specific field (from/to) from a range object string.
     * Input: "[{name=from, value=01-09-2024, type=Date}, {name=to, value=10-09-2024, type=Date}]"
     * extractValueFromRangeObject(input, "from") -> "01-09-2024"
     * extractValueFromRangeObject(input, "to") -> "10-09-2024"
     */
    private static String extractValueFromRangeObject(String rangeStr, String fieldName) {
        try {
            String pattern = "\\{name=" + fieldName + ",\\s*value=([^,}]+)";
            java.util.regex.Pattern p = java.util.regex.Pattern.compile(pattern);
            java.util.regex.Matcher m = p.matcher(rangeStr);

            if (m.find()) {
                return m.group(1).trim();
            }

            LOGGER.warn("Could not find '{}' value in range object: {}", fieldName, rangeStr);
            return null;
        } catch (Exception e) {
            LOGGER.error("Error extracting '{}' from range object '{}': {}", fieldName, rangeStr, e.getMessage());
            return null;
        }
    }

    /**
     * Extracts numeric value from Unit field strings.
     * Examples:
     * - "50 kg" → "50"
     * - "100" → "100"
     * - "3.14 meters" → "3.14"
     * - "invalid" → "0" (fallback)
     *
     * @param value The raw value string (may contain unit suffix)
     * @return Numeric value as string
     */
    private static String extractNumericValue(String value) {
        if (value == null || value.trim().isEmpty()) {
            LOGGER.warn("Empty value for Unit field, using 0");
            return "0";
        }

        String trimmed = value.trim();

        // Try to parse the entire string as a number first
        try {
            Double.parseDouble(trimmed);
            return trimmed; // Already a pure number
        } catch (NumberFormatException e) {
            // Contains non-numeric characters, extract the numeric part
        }

        // Extract numeric part (including decimals) from the beginning
        // Regex: optional minus, digits, optional decimal point and more digits
        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile("^(-?\\d+\\.?\\d*)");
        java.util.regex.Matcher matcher = pattern.matcher(trimmed);

        if (matcher.find()) {
            String numericPart = matcher.group(1);
            LOGGER.info("Extracted numeric value '{}' from Unit field value '{}'", numericPart, value);
            return numericPart;
        }

        // Fallback: no numeric value found
        LOGGER.warn("Could not extract numeric value from '{}', using 0", value);
        return "0";
    }

    /**
     * Callback interface for recursive subfield value building.
     */
    public interface SubFieldValueCallback {
        void buildMultiFieldSubFieldValues(ObjectNode subFieldValuesNode, Map<String, Object> fieldDef,
                                           String parentPath, int depth);
    }

}

