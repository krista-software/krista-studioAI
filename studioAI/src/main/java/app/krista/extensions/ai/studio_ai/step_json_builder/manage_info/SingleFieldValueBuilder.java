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
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Type;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.KristaFieldTypeMap.YIELD_MAP;
import static app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.ExpressionFormatUtils.*;
import static app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.FieldTypeUtils.*;

/**
 * Builder for single field values in Entity subFieldValues.
 * Handles expression generation for individual fields with proper type conversion.
 */
public class SingleFieldValueBuilder {

    private static final Logger LOGGER = LoggerFactory.getLogger(SingleFieldValueBuilder.class);
    private static final Gson GSON = new Gson();
    private static final Type MAP_TYPE = new TypeToken<Map<String, Object>>() {}.getType();

    /**
     * Builds a single subFieldValue entry with proper expression, yieldValue, and language.
     * Handles both Structure1 (fieldValue/fieldValueType) and Structure2 (expression/language/yieldValue) formats from LLM.
     *
     * @param subFieldValue The ObjectNode to populate with expression/yieldValue/language
     * @param fieldName The field name
     * @param fieldType The field type (may be fully qualified class name)
     * @param fieldValueData The field value data from LLM (may contain fieldValue, fieldValueType, language, yieldValue)
     * @param fieldOptions The field options (for PickOne/PickList fields)
     * @param zoneId The timezone for date/time conversion
     * @param fieldValuesMap The field values map from LLM response (for List inner type lookup)
     * @param currentEntityFields The current entity fields metadata (for List inner type lookup)
     * @param listFieldProcessor The list field processor for List field operations
     */
    public void buildSingleSubFieldValue(ObjectNode subFieldValue, String fieldName, String fieldType,
                                         Map<String, String> fieldValueData, List<String> fieldOptions,
                                         ZoneId zoneId, Map<String, Map<String, String>> fieldValuesMap,
                                         List<Map<String, Object>> currentEntityFields,
                                         ListFieldProcessor listFieldProcessor) {
        LOGGER.debug("    buildSingleSubFieldValue: fieldName={}, fieldType={}, hasValueData={}, hasOptions={}",
                   fieldName, fieldType, fieldValueData != null, fieldOptions != null && !fieldOptions.isEmpty());

        // Normalize field type: extract simple name from fully qualified class name
        // e.g., "com.krista.fields.Text" -> "Text", "com.krista.fields.Number" -> "Number"
        String simpleFieldType = extractSimpleFieldType(fieldType);
        LOGGER.debug("    Simple field type: {}", simpleFieldType);

        String expression;
        String language;
        String yieldValue = YIELD_MAP.getOrDefault(simpleFieldType, "Text");
        LOGGER.debug("    YieldValue: {}", yieldValue);

        if (fieldValueData != null) {
            // CRITICAL: Check if this is Structure2 format (already has language and yieldValue from LLM)
            String llmLanguage = fieldValueData.get("language");
            String llmYieldValue = fieldValueData.get("yieldValue");

            if (llmLanguage != null && llmYieldValue != null) {
                // Structure2: LLM already provided expression, language, yieldValue
                expression = fieldValueData.get("fieldValue");
                language = llmLanguage;
                yieldValue = llmYieldValue;

                LOGGER.info("    → Structure2 format detected: expression='{}', language='{}', yieldValue='{}'",
                          expression, language, yieldValue);

                // CRITICAL FIX: Structure2 needs special processing for certain field types
                // Phone, Date, DateTimeRange need conversion even in Structure2 format

                // Fix 1: Phone field - convert to proper Phone format
                if ("Phone".equalsIgnoreCase(llmYieldValue) && expression != null) {
                    LOGGER.info("[STRUCTURE2-PHONE] Converting Phone expression: {}", expression);
                    expression = formatPhoneExpression(expression);
                    yieldValue = "com.krista.net.model.fieldschemas.PhoneNumber";
                    LOGGER.info("[STRUCTURE2-PHONE] ✓ Converted to: {}", expression);
                }

                // Fix 2: Date/DateTime/Time fields - convert to timestamp
                else if (("Date".equalsIgnoreCase(llmYieldValue) ||
                          "DateTime".equalsIgnoreCase(llmYieldValue) ||
                          "Time".equalsIgnoreCase(llmYieldValue)) && expression != null) {
                    LOGGER.info("[STRUCTURE2-DATE] Converting Date/DateTime/Time expression: {}", expression);
                    Long timestamp = DateConversionUtils.convertWithZone(expression, zoneId);
                    if (timestamp != null) {
                        expression = String.valueOf(timestamp);
                        yieldValue = "Long";
                        LOGGER.info("[STRUCTURE2-DATE] ✓ Converted to timestamp: {}", expression);
                    } else {
                        LOGGER.warn("[STRUCTURE2-DATE] ✗ Failed to convert date - using as-is");
                    }
                }

                // Fix 3: DateTimeRange field - parse JSON and build proper structure
                else if ("DateTimeRange".equalsIgnoreCase(llmYieldValue) && expression != null && expression.startsWith("{")) {
                    LOGGER.info("[STRUCTURE2-DATERANGE] Parsing DateTimeRange JSON: {}", expression);
                    try {
                        // Parse JSON: {"from":"13-02-2026 10:00:00","to":"14-02-2026 18:00:00"}
                        Map<String, Object> dateRangeMap = GSON.fromJson(expression, MAP_TYPE);
                        String fromStr = (String) dateRangeMap.get("from");
                        String toStr = (String) dateRangeMap.get("to");

                        String from = "0";
                        String to = "0";

                        if (fromStr != null && !fromStr.isEmpty()) {
                            Long fromTimestamp = DateConversionUtils.convertWithZone(fromStr, zoneId);
                            from = fromTimestamp != null ? String.valueOf(fromTimestamp) : "0";
                        }

                        if (toStr != null && !toStr.isEmpty()) {
                            Long toTimestamp = DateConversionUtils.convertWithZone(toStr, zoneId);
                            to = toTimestamp != null ? String.valueOf(toTimestamp) : "0";
                        }

                        expression = "({from:" + from + ",to:" + to + "})";
                        yieldValue = "com.krista.net.model.fieldschemas.DateRange";
                        LOGGER.info("[STRUCTURE2-DATERANGE] ✓ Converted to: {}", expression);
                    } catch (Exception e) {
                        LOGGER.error("[STRUCTURE2-DATERANGE] ✗ Failed to parse JSON: {}", e.getMessage());
                        // Fallback: use empty expression
                        expression = "";
                    }
                }

                // Fix 4: MultiField - This should NOT happen in Structure2 if subFields are properly cached
                // But if it does, we need to handle it gracefully
                else if ("MultiField".equalsIgnoreCase(llmYieldValue) && expression != null && expression.startsWith("{")) {
                    LOGGER.warn("[STRUCTURE2-MULTIFIELD] MultiField in Structure2 format - this indicates missing subFields in entity metadata");
                    LOGGER.warn("[STRUCTURE2-MULTIFIELD] Expression: {}", expression);
                    LOGGER.warn("[STRUCTURE2-MULTIFIELD] This will create a single JSON entry instead of dot-notation entries");
                    // Keep the JSON as-is - this is a fallback behavior
                    // The proper fix is to ensure entity metadata includes subFields
                    yieldValue = "Object";
                }


                // Fix 5: List field - convert inner date values to timestamps
                else if ("?[]".equals(llmYieldValue) && expression != null) {
                    LOGGER.info("[STRUCTURE2-LIST] Detected List field in Structure2 format");

                    // Get inner field type from entity metadata or LLM cache
                    String innerFieldType = listFieldProcessor.getListInnerFieldType(fieldName, fieldValuesMap, currentEntityFields);
                    LOGGER.info("[STRUCTURE2-LIST] Field '{}' has inner type: {}", fieldName, innerFieldType);

                    // Only convert if inner type is Date/DateTime/Time
                    if (innerFieldType != null &&
                        ("Date".equalsIgnoreCase(innerFieldType) ||
                         "DateTime".equalsIgnoreCase(innerFieldType) ||
                         "Time".equalsIgnoreCase(innerFieldType))) {

                        LOGGER.info("[STRUCTURE2-LIST] Converting List of {} expression: {}", innerFieldType, expression);
                        String convertedExpression = listFieldProcessor.convertListDateExpression(expression, innerFieldType, zoneId);
                        if (convertedExpression != null) {
                            expression = convertedExpression;
                            LOGGER.info("[STRUCTURE2-LIST] ✓ Converted to timestamps: {}", expression);
                        } else {
                            LOGGER.warn("[STRUCTURE2-LIST] ✗ Failed to convert List expression - using as-is");
                        }
                    } else {
                        LOGGER.debug("[STRUCTURE2-LIST] Inner type '{}' does not need conversion", innerFieldType);
                    }
                }

                // For Structure2, use processed values
                subFieldValue.put("expression", expression != null ? expression : "");
                subFieldValue.put("yieldValue", yieldValue);
                subFieldValue.put("language", language);
                subFieldValue.putArray("consumedVariables");
                return;
            }

            // Structure1: Process value normally
            String value = fieldValueData.get("fieldValue");
            String valueType = fieldValueData.get("fieldValueType");
            String llmFieldType = fieldValueData.get("fieldType");

            LOGGER.debug("    Field value: '{}', valueType: {}, llmFieldType: {}", value, valueType, llmFieldType);

            if (value != null && !value.isEmpty()) {
                if ("CONTEXT_VARIABLE".equalsIgnoreCase(valueType)) {
                    expression = ManageInfoUtils.getScopeVariable(value);
                    language = "Variable";
                    LOGGER.debug("    → CONTEXT_VARIABLE path");
                } else if ("Phone".equalsIgnoreCase(simpleFieldType)) {
                    expression = formatPhoneExpression(value);
                    language = "Constant";
                    LOGGER.debug("    → Phone path: {}", expression);
                } else if ("Percentage".equalsIgnoreCase(simpleFieldType)) {
                    // manage_info.txt instructs LLM to output DECIMAL directly (e.g., 0.10 for 10%)
                    // so use the value as-is without dividing by 100
                    expression = value;
                    language = "Constant";
                    LOGGER.debug("    → Percentage path (decimal as-is): {}", expression);
                } else if ("PickOne".equalsIgnoreCase(simpleFieldType)) {
                    expression = formatPickOneExpression(value, fieldOptions);
                    language = "Constant";
                    LOGGER.debug("    → PickOne path: {}", expression);
                } else if ("PickList".equalsIgnoreCase(simpleFieldType) || "Checkboxes".equalsIgnoreCase(simpleFieldType)) {
                    expression = formatPickListExpression(value, fieldOptions);
                    language = "Constant";
                    LOGGER.debug("    → PickList/Checkboxes path: {}", expression);
                } else if (DateConversionUtils.isDateTimeField(simpleFieldType)) {
                    // Convert date string to timestamp for Date/DateTime/Time fields
                    LOGGER.info("[DATE-CONVERSION] Detected date/time field of type '{}' with value '{}'", simpleFieldType, value);
                    Long timestamp = DateConversionUtils.convertWithZone(value, zoneId);
                    if (timestamp != null) {
                        expression = String.valueOf(timestamp);
                        yieldValue = YIELD_MAP.getOrDefault(simpleFieldType, "Long");
                        language = "Constant";
                        LOGGER.info("[DATE-CONVERSION] ✓ Successfully converted '{}' → {} for field type '{}'",
                            value, timestamp, simpleFieldType);
                    } else {
                        // Fallback if conversion fails
                        LOGGER.error("[DATE-CONVERSION] ✗ FAILED to convert date string '{}' to timestamp for field type '{}' - using as-is",
                            value, simpleFieldType);
                        expression = value;
                        language = "Constant";
                    }
                } else if ("List".equalsIgnoreCase(llmFieldType) || isListFieldType(simpleFieldType)) {
                    expression = formatListExpression(value);
                    language = "Constant";
                    LOGGER.debug("    → List path: {}", expression);
                } else if ("Text".equalsIgnoreCase(simpleFieldType) || "Paragraph".equalsIgnoreCase(simpleFieldType) ||
                        "RichText".equalsIgnoreCase(simpleFieldType) || "Label".equalsIgnoreCase(simpleFieldType)) {
                    expression = value;
                    language = "RichText";
                    LOGGER.debug("    → Text/Paragraph/RichText/Label path");
                } else if (isTextLikeField(simpleFieldType)) {
                    // CRITICAL FIX: Email, City, Street, State, Country, PostalCode, etc. should be quoted strings
                    expression = "\"" + escapeQuotes(value) + "\"";
                    language = "Constant";
                    LOGGER.debug("    → Text-like field ({}) path: {}", simpleFieldType, expression);
                } else {
                    expression = value;
                    language = "Constant";
                    LOGGER.debug("    → Default constant path");
                }
            } else {
                LOGGER.debug("    Value is null or empty - using empty expression (no default values)");
                expression = "";
                language = "Constant";
            }
        } else {
            LOGGER.debug("    No field value data - using empty expression (no default values)");
            expression = "";
            language = "Constant";
        }

        subFieldValue.put("expression", expression);
        subFieldValue.put("yieldValue", yieldValue);
        subFieldValue.put("language", language);
        subFieldValue.putArray("consumedVariables");

        LOGGER.debug("    ✓ Created subFieldValue: expr='{}', yield='{}', lang='{}'", expression, yieldValue, language);
    }
}
