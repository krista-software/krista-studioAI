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
import com.google.gson.reflect.TypeToken;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Type;
import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.KristaFieldTypeMap.YIELD_MAP;
import static app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.ExpressionFormatUtils.*;

/**
 * Handles expression building for entity field values.
 * Extracted from EntitySubFieldValueBuilder to comply with class size limits.
 *
 * This class contains all expression generation logic for different field types.
 */
public class EntityFieldExpressionBuilder {

    private static final Logger LOGGER = LoggerFactory.getLogger(EntityFieldExpressionBuilder.class);
    private static final Type MAP_TYPE = new TypeToken<Map<String, Object>>() {}.getType();

    private final DateTimeConverter dateTimeConverter;
    private final Map<String, Map<String, String>> fieldValuesMap;
    private final Map<String, List<Map<String, Object>>> innerFieldTypeCache;

    /**
     * Constructor - receives dependencies from EntitySubFieldValueBuilder.
     *
     * @param dateTimeConverter Date/time conversion utility
     * @param fieldValuesMap Field values extracted from LLM
     * @param innerFieldTypeCache Cache of innerFieldType structures
     */
    public EntityFieldExpressionBuilder(DateTimeConverter dateTimeConverter,
                                        Map<String, Map<String, String>> fieldValuesMap,
                                        Map<String, List<Map<String, Object>>> innerFieldTypeCache) {
        this.dateTimeConverter = dateTimeConverter;
        this.fieldValuesMap = fieldValuesMap;
        this.innerFieldTypeCache = innerFieldTypeCache;
    }

    /**
     * Builds a single subFieldValue entry for an entity field.
     * Handles both Structure1 (ADD operations) and Structure2 (UPDATE operations) formats.
     *
     * @param subFieldValue The JSON node to populate
     * @param fieldName The name of the field (used for innerFieldType lookup for List fields)
     * @param fieldType The field type
     * @param fieldValueData The field value data from LLM
     * @param fieldOptions The field options (for PickOne, PickList, etc.)
     */
    public void buildSingleSubFieldValue(ObjectNode subFieldValue, String fieldName, String fieldType,
                                         Map<String, String> fieldValueData, List<String> fieldOptions) {
        LOGGER.debug("    buildSingleSubFieldValue: fieldName={}, fieldType={}, hasValueData={}, hasOptions={}",
                fieldName, fieldType, fieldValueData != null, fieldOptions != null && !fieldOptions.isEmpty());

        String simpleFieldType = FieldTypeUtils.extractSimpleFieldType(fieldType);
        String yieldValue = YIELD_MAP.getOrDefault(simpleFieldType, "Text");

        // Handle Structure2 format (LLM already provided expression, language, yieldValue)
        if (fieldValueData != null && fieldValueData.get("language") != null && fieldValueData.get("yieldValue") != null) {
            String expression = fieldValueData.get("fieldValue") != null ? fieldValueData.get("fieldValue") : "";
            String llmYieldValue = fieldValueData.get("yieldValue");
            String llmLanguage = fieldValueData.get("language");

            LOGGER.info("    → Structure2 format detected: expression='{}', yieldValue='{}'", expression, llmYieldValue);

            // Fix 1: Date/DateTime/Time - convert dd-MM-yyyy string to epoch milliseconds
            if (!expression.isEmpty() && ("Date".equalsIgnoreCase(llmYieldValue) ||
                    "DateTime".equalsIgnoreCase(llmYieldValue) ||
                    "Time".equalsIgnoreCase(llmYieldValue))) {
                Long timestamp = dateTimeConverter.convertDateStringToTimestamp(expression, llmYieldValue);
                if (timestamp != null) {
                    expression = String.valueOf(timestamp);
                    llmYieldValue = "Long";
                    LOGGER.info("[STRUCTURE2-DATE] Converted date '{}' to epoch: {}", fieldValueData.get("fieldValue"), expression);
                } else {
                    LOGGER.warn("[STRUCTURE2-DATE] Failed to convert date '{}' - using as-is", expression);
                }
            }
            // Fix 2: DateRange/DateTimeRange - parse JSON and convert from/to to epoch
            else if (!expression.isEmpty() && expression.startsWith("{") &&
                    ("DateRange".equalsIgnoreCase(llmYieldValue) || "DateTimeRange".equalsIgnoreCase(llmYieldValue))) {
                try {
                    com.google.gson.Gson gson = new com.google.gson.Gson();
                    Map<String, Object> dateRangeMap = gson.fromJson(expression, MAP_TYPE);
                    String fromStr = dateRangeMap.get("from") != null ? dateRangeMap.get("from").toString() : null;
                    String toStr = dateRangeMap.get("to") != null ? dateRangeMap.get("to").toString() : null;
                    String from = "0";
                    String to = "0";
                    if (fromStr != null && !fromStr.isEmpty()) {
                        Long fromTs = dateTimeConverter.convertDateStringToTimestamp(fromStr, "DateTime");
                        from = fromTs != null ? String.valueOf(fromTs) : "0";
                    }
                    if (toStr != null && !toStr.isEmpty()) {
                        Long toTs = dateTimeConverter.convertDateStringToTimestamp(toStr, "DateTime");
                        to = toTs != null ? String.valueOf(toTs) : "0";
                    }
                    expression = "({from:" + from + ",to:" + to + "})";
                    llmYieldValue = "com.krista.net.model.fieldschemas.DateRange";
                    LOGGER.info("[STRUCTURE2-DATERANGE] Converted to: {}", expression);
                } catch (Exception e) {
                    LOGGER.error("[STRUCTURE2-DATERANGE] Failed to parse DateRange JSON '{}': {}", expression, e.getMessage());
                    expression = "";
                }
            }
            subFieldValue.put("expression", expression);
            subFieldValue.put("yieldValue", llmYieldValue);
            subFieldValue.put("language", llmLanguage);
            subFieldValue.putArray("consumedVariables");
            return;
        }

        // Handle Structure1 format - process value based on field type
        FieldExpressionResult result = buildFieldExpression(fieldName, simpleFieldType, fieldValueData, fieldOptions, yieldValue);

        subFieldValue.put("expression", result.expression);
        subFieldValue.put("yieldValue", result.yieldValue);
        subFieldValue.put("language", result.language);
        subFieldValue.putArray("consumedVariables");

        LOGGER.debug("    ✓ Created subFieldValue: expr='{}', yield='{}', lang='{}'",
                result.expression, result.yieldValue, result.language);
    }

    /**
     * Builds the expression, language, and yieldValue for a field based on its type and value.
     *
     * @param fieldName The field name (used for innerFieldType lookup for List fields)
     * @param simpleFieldType The simple field type (extracted from full type)
     * @param fieldValueData The field value data from LLM
     * @param fieldOptions The field options (for PickOne, PickList, etc.)
     * @param defaultYieldValue The default yield value
     * @return FieldExpressionResult containing expression, language, and yieldValue
     */
    private FieldExpressionResult buildFieldExpression(String fieldName, String simpleFieldType, Map<String, String> fieldValueData,
                                                       List<String> fieldOptions, String defaultYieldValue) {
        if (fieldValueData == null) {
            return new FieldExpressionResult("", "Constant", defaultYieldValue);
        }

        String value = fieldValueData.get("fieldValue");
        String valueType = fieldValueData.get("fieldValueType");
        String llmFieldType = fieldValueData.get("fieldType");

        // DEBUG: Log field type information for List fields
        if ("List".equalsIgnoreCase(simpleFieldType) || "List".equalsIgnoreCase(llmFieldType)) {
            LOGGER.info("🔍 DEBUG List field: fieldName='{}', simpleFieldType='{}', llmFieldType='{}', value='{}'",
                    fieldName, simpleFieldType, llmFieldType, value);
        }

        if (value == null || value.isEmpty()) {
            return new FieldExpressionResult("", "Constant", defaultYieldValue);
        }

        // Context variable
        if ("CONTEXT_VARIABLE".equalsIgnoreCase(valueType)) {
            return new FieldExpressionResult(ManageInfoUtils.getScopeVariable(value), "Variable", defaultYieldValue);
        }

        // Phone
        if ("Phone".equalsIgnoreCase(simpleFieldType)) {
            return new FieldExpressionResult(formatPhoneExpression(value), "Constant", defaultYieldValue);
        }

        if ("Percentage".equalsIgnoreCase(simpleFieldType)) {
            return new FieldExpressionResult(value, "Constant", defaultYieldValue);
        }

        // Unit - extract numeric value only (e.g., "12.5 kg" → "12.5")
        if ("Unit".equalsIgnoreCase(simpleFieldType)) {
            return new FieldExpressionResult(extractNumericValue(value), "Constant", defaultYieldValue);
        }

        // PickOne
        if ("PickOne".equalsIgnoreCase(simpleFieldType)) {
            return new FieldExpressionResult(formatPickOneExpression(value, fieldOptions), "Constant", defaultYieldValue);
        }

        // PickList/Checkboxes
        if ("PickList".equalsIgnoreCase(simpleFieldType) || "Checkboxes".equalsIgnoreCase(simpleFieldType)) {
            return new FieldExpressionResult(formatPickListExpression(value, fieldOptions), "Constant", defaultYieldValue);
        }

        // Date/DateTime/Time
        if (FieldTypeUtils.isDateTimeField(simpleFieldType)) {
            Long timestamp = dateTimeConverter.convertDateStringToTimestamp(value, simpleFieldType);
            if (timestamp != null) {
                String yield = YIELD_MAP.getOrDefault(simpleFieldType, "Long");
                return new FieldExpressionResult(String.valueOf(timestamp), "Constant", yield);
            }
            return new FieldExpressionResult(value, "Constant", defaultYieldValue);
        }

        // CRITICAL FIX: List - check innerFieldType for special handling (Date/Phone conversion)
        if ("List".equalsIgnoreCase(llmFieldType) || FieldTypeUtils.isListFieldType(simpleFieldType)) {
            LOGGER.info("🎯 List field detected - calling buildListFieldExpression for field '{}'", fieldName);
            return buildListFieldExpression(fieldName, value, defaultYieldValue);
        }

        // Text/Paragraph/RichText
        if ("Text".equalsIgnoreCase(simpleFieldType) || "Paragraph".equalsIgnoreCase(simpleFieldType) ||
                "RichText".equalsIgnoreCase(simpleFieldType)) {
            return new FieldExpressionResult(value, "RichText", defaultYieldValue);
        }

        // Latitude/Longitude
        if ("Latitude".equalsIgnoreCase(simpleFieldType) || "Longitude".equalsIgnoreCase(simpleFieldType)) {
            return new FieldExpressionResult(value, "RichText", "Text");
        }

        // Text-like fields (Email, City, Street, etc.)
        if (FieldTypeUtils.isTextLikeField(simpleFieldType)) {
            return new FieldExpressionResult("\"" + escapeQuotes(value) + "\"", "Constant", defaultYieldValue);
        }

        // Default
        return new FieldExpressionResult(value, "Constant", defaultYieldValue);
    }

    /**
     * Extracts numeric value from Unit field value.
     * Example: "12.5 kg" → "12.5"
     *
     * @param value The value to extract from
     * @return The numeric part as a string
     */
    private String extractNumericValue(String value) {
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
     * Builds expression for List fields with special handling for innerFieldType.
     * Handles date/time conversion and phone formatting based on innerFieldType.
     *
     * @param fieldName The field name (used to lookup innerFieldType), can be null
     * @param value The list value (comma-separated or already formatted)
     * @param defaultYieldValue The default yield value
     * @return FieldExpressionResult with properly formatted list expression
     */
    private FieldExpressionResult buildListFieldExpression(String fieldName, String value, String defaultYieldValue) {
        try {
            // Extract innerFieldType from cache (only if fieldName is available)
            String innerFieldType = null;
            if (fieldName != null) {
                innerFieldType = extractInnerFieldType(fieldName);
            }

            if (innerFieldType != null) {
                LOGGER.info("List field '{}' has innerFieldType: {}", fieldName, innerFieldType);

                // Handle Date/DateTime/Time conversion
                if (FieldTypeUtils.isDateTimeField(innerFieldType)) {
                    LOGGER.info("Converting List of {} to timestamps for field '{}'", innerFieldType, fieldName);
                    String expression = DateTimeListConverter.convertListOfDateTimeToExpression(
                            value, innerFieldType, dateTimeConverter.getZoneId());
                    // CRITICAL: Strip outer parens - expected format is [1,2,3] not ([1,2,3])
                    expression = stripOuterParens(expression);
                    LOGGER.info("List of {} expression (after stripping parens): {}", innerFieldType, expression);
                    return new FieldExpressionResult(expression, "Constant", "?[]");
                }
            }

            // Default list formatting (handles Phone and other types)
            String expression = formatListExpression(value);
            // CRITICAL: Strip outer parens - expected format is [...] not ([...])
            expression = stripOuterParens(expression);
            LOGGER.debug("List field '{}' expression (after stripping parens): {}", fieldName != null ? fieldName : "unknown", expression);
            return new FieldExpressionResult(expression, "Constant", "?[]");

        } catch (Exception e) {
            LOGGER.error("Error building list expression for field '{}': {}", fieldName != null ? fieldName : "unknown", e.getMessage(), e);
            // Fallback to simple list formatting
            String expression = formatListExpression(value);
            expression = stripOuterParens(expression);
            return new FieldExpressionResult(expression, "Constant", "?[]");
        }
    }

    /**
     * Extracts innerFieldType for a List field.
     *
     * CRITICAL: FieldValueExtractor stores simple innerFieldType (e.g., "Date", "Phone") in fieldValuesMap,
     * NOT in innerFieldTypeCache. innerFieldTypeCache is only used for complex types (List of MultiField, etc.).
     *
     * @param fieldName The field name to lookup
     * @return The innerFieldType string (e.g., "Date", "Phone") or null
     */
    private String extractInnerFieldType(String fieldName) {
        if (fieldName == null) {
            LOGGER.info("🔍 extractInnerFieldType: fieldName is null");
            return null;
        }

        LOGGER.info("🔍 extractInnerFieldType: Looking up innerFieldType for field '{}'", fieldName);
        LOGGER.info("🔍 fieldValuesMap keys: {}", fieldValuesMap != null ? fieldValuesMap.keySet() : "null");

        // FIRST: Check fieldValuesMap for simple innerFieldType (e.g., "Date", "Phone", "Text")
        // This is where FieldValueExtractor stores simple innerFieldType values (FieldValueExtractor.java line 198)
        Map<String, String> fieldValueData = fieldValuesMap.get(fieldName);
        LOGGER.info("🔍 fieldValueData for '{}': {}", fieldName, fieldValueData);
        if (fieldValueData != null) {
            String innerFieldType = fieldValueData.get("innerFieldType");
            LOGGER.info("🔍 innerFieldType value from fieldValueData: '{}'", innerFieldType);
            if (innerFieldType != null) {
                LOGGER.info("✓ Found simple innerFieldType for field '{}': {}", fieldName, innerFieldType);
                return innerFieldType;
            }
        }

        // SECOND: Check innerFieldTypeCache for complex types (List of MultiField, List of Entity)
        if (innerFieldTypeCache != null) {
            List<Map<String, Object>> innerFields = innerFieldTypeCache.get(fieldName);
            if (innerFields != null && !innerFields.isEmpty()) {
                // For List fields, innerFieldType cache contains a single entry with the inner type
                // Example: [{fieldType: "Date"}] or [{name: "ListDate", fieldType: "List", innerFieldType: "Date"}]
                Map<String, Object> firstEntry = innerFields.get(0);

                // Check if innerFieldType is directly specified
                Object innerFieldTypeObj = firstEntry.get("innerFieldType");
                if (innerFieldTypeObj != null) {
                    String innerType = innerFieldTypeObj.toString();
                    LOGGER.info("✓ Found innerFieldType '{}' for List field '{}' in innerFieldTypeCache", innerType, fieldName);
                    return innerType;
                }

                // Fallback: check fieldType (for simple structure)
                Object fieldTypeObj = firstEntry.get("fieldType");
                if (fieldTypeObj != null && !"List".equalsIgnoreCase(fieldTypeObj.toString())) {
                    String innerType = fieldTypeObj.toString();
                    LOGGER.info("✓ Using fieldType '{}' as innerFieldType for List field '{}'", innerType, fieldName);
                    return innerType;
                }
            }
        }

        LOGGER.debug("✗ No innerFieldType found for field '{}'", fieldName);
        return null;
    }

    /**
     * Strips outer parentheses from list expressions.
     * Converts "([...])" to "[...]" to match expected format.
     *
     * @param expression The expression to process
     * @return Expression without outer parens
     */
    private String stripOuterParens(String expression) {
        if (expression == null || expression.isEmpty()) {
            return expression;
        }

        String trimmed = expression.trim();

        // Check if wrapped in outer parens: ([...])
        if (trimmed.startsWith("([") && trimmed.endsWith("])")) {
            String stripped = trimmed.substring(1, trimmed.length() - 1); // Remove outer ( and )
            LOGGER.debug("Stripped outer parens: '{}' → '{}'", expression, stripped);
            return stripped;
        }

        return expression;
    }

    /**
     * Simple data class to hold expression building results.
     */
    private static class FieldExpressionResult {
        final String expression;
        final String language;
        final String yieldValue;

        FieldExpressionResult(String expression, String language, String yieldValue) {
            this.expression = expression;
            this.language = language;
            this.yieldValue = yieldValue;
        }
    }
}

