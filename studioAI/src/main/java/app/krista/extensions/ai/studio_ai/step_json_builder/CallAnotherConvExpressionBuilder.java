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

package app.krista.extensions.ai.studio_ai.step_json_builder;

import app.krista.extensions.ai.studio_ai.constants.KristaFieldTypeMap;
import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.DateRangeParser;
import app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.ExpressionFormatUtils;
import app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.ManageInfoUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Builds Expression objects for Call Another Conversation inputVariableMapping.
 *
 * <p>Reads the simplified LLM output (value + valueType + fieldType per parameter)
 * and builds proper Expression objects using the same formatting utilities as ManageInfo:</p>
 * <ul>
 *   <li>{@code AskASystemEntityExpressionBuilder} — formatValueForFieldType, getYieldValueForFieldType,
 *       getLanguageForFieldType</li>
 *   <li>{@code ExpressionFormatUtils} — Phone, PickOne, PickList, Date, List formatting</li>
 *   <li>{@code ManageInfoUtils} — variable resolution (getScopeVariable, resolveFullVariablePath)</li>
 * </ul>
 *
 * <p>Each built Expression object:</p>
 * <pre>
 * {
 *   "type": "Expression",
 *   "expression": "formatted value or variable reference",
 *   "yieldValue": "Text|Double|Long|Boolean|...",
e *   "language": "RichText|Constant|Variable",
 *   "consumedVariables": []
 * }
 * </pre>
 */
public class CallAnotherConvExpressionBuilder {

    private static final Logger LOGGER = LoggerFactory.getLogger(CallAnotherConvExpressionBuilder.class);

    private static final String EXPRESSION_TYPE = "Expression";
    private static final String LANGUAGE_VARIABLE = "Variable";
    private static final String LANGUAGE_CONSTANT = "Constant";

    private static final String VALUE_TYPE_CONTEXT_VARIABLE = "CONTEXT_VARIABLE";

    private CallAnotherConvExpressionBuilder() {

        // Utility class — no instances.
    }

    /**
     * Builds the complete inputVariableMapping from simplified LLM output.
     * Each LLM entry has: value, valueType (CONSTANT or CONTEXT_VARIABLE — FORMULA is rejected upstream), fieldType, and optionally options.
     * This method builds proper Expression objects using ManageInfo formatting utilities.
     *
     * @param llmInputMapping  the inputVariableMapping from LLM output (simplified format)
     * @param contextVariables available context variables for variable resolution
     * @param optionsSettings  system data (timezone, child conversation variables, etc.)
     * @return the built inputVariableMapping with properly formatted Expression objects
     */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> buildInputVariableMapping(Map<String, Object> llmInputMapping,
                                                                 List<AIContextVariable> contextVariables,
                                                                 Map<String, Object> optionsSettings) {

        Map<String, Object> result = new LinkedHashMap<>();

        for (Map.Entry<String, Object> entry : llmInputMapping.entrySet()) {

            String parameterName = entry.getKey();
            Object value = entry.getValue();

            if (!(value instanceof Map<?, ?> paramMap)) {

                LOGGER.error("Invalid format for parameter '{}': expected Map, got {}",
                        parameterName, value != null ? value.getClass().getSimpleName() : "null");
                continue;
            }

            Map<String, Object> paramData = (Map<String, Object>) paramMap;
            Map<String, Object> expression = buildExpressionFromParam(
                    parameterName, paramData, contextVariables, optionsSettings);
            result.put(parameterName, expression);

            LOGGER.info("Built expression for input parameter '{}': language={}, yieldValue={}, expression='{}'",
                    parameterName, expression.get("language"), expression.get("yieldValue"), expression.get("expression"));
        }

        return result;
    }

    /**
     * Builds a single Expression object from the simplified LLM parameter data.
     * Routes by valueType: CONTEXT_VARIABLE → resolve path, otherwise → CONSTANT.
     * FORMULA / JavaScript / scripts are NOT supported — Phase 1 rejects them; if one
     * still reaches here (malformed input) it is safely coerced to CONSTANT rather than
     * silently emitting a script Expression.
     *
     * @param paramName        the parameter name (for logging)
     * @param paramData        LLM data: {value, valueType, fieldType, options?}
     * @param contextVariables available context variables
     * @param optionsSettings  system data (timezone, etc.)
     * @return the built Expression object
     */
    private static Map<String, Object> buildExpressionFromParam(String paramName,
                                                                  Map<String, Object> paramData,
                                                                  List<AIContextVariable> contextVariables,
                                                                  Map<String, Object> optionsSettings) {

        String rawValue = getStringOrEmpty(paramData, "value");
        String valueType = getStringOrEmpty(paramData, "valueType");
        String fieldType = getStringOrEmpty(paramData, "fieldType");
        List<String> options = extractOptionsList(paramData);

        LOGGER.info("Processing parameter '{}': value='{}', valueType='{}', fieldType='{}', options={}",
                paramName, rawValue, valueType, fieldType, options.isEmpty() ? "none" : options);

        if (VALUE_TYPE_CONTEXT_VARIABLE.equalsIgnoreCase(valueType)
                || LANGUAGE_VARIABLE.equalsIgnoreCase(valueType)) {

            return buildVariableExpression(rawValue, fieldType, contextVariables);
        }

        // Default: CONSTANT (covers CONSTANT, any unknown valueType, or stray FORMULA)
        return buildConstantExpression(rawValue, fieldType, options, optionsSettings);
    }

    // ─────────────────────────────────────────────────────────────────────
    // CONSTANT: format value based on field type using ManageInfo utilities
    // ─────────────────────────────────────────────────────────────────────

    /**
     * Builds an Expression for a constant value. Uses the same formatting utilities as ManageInfo:
     * <ul>
     *   <li>Date/DateTime/Time → epoch ms with timezone</li>
     *   <li>DateRange/DateTimeRange → ({from:epochMs,to:epochMs})</li>
     *   <li>Phone → ({countryCode:X,nationalNumber:Y})</li>
     *   <li>PickOne → validated against options, quoted</li>
     *   <li>PickList/Checkboxes → validated against options, array format</li>
     *   <li>List → (["val1","val2"]) format via ExpressionFormatUtils</li>
     *   <li>MultiField → JSON array [{name,value,type}] pass-through</li>
     * </ul>
     *
     * @param value           the literal value from LLM
     * @param fieldType       the field type (Text, Number, Date, PickOne, List, MultiField, etc.)
     * @param options         available options for PickOne/PickList (empty for other types)
     * @param optionsSettings system data (timezone for date conversion, etc.)
     * @return the Expression object with correctly formatted value
     */
    private static Map<String, Object> buildConstantExpression(String value, String fieldType,
                                                                List<String> options,
                                                                Map<String, Object> optionsSettings) {

        String formattedValue = formatConstantValue(value, fieldType, options, optionsSettings);
        String yieldValue = resolveYieldValue(fieldType);
        String language = AskASystemEntityExpressionBuilder.getLanguageForFieldType(fieldType);

        // RichText is for templates with <krista-field> tags — not for plain constants.
        // Wrap string value in quotes to make a valid JS string literal and use Constant language.
        if ("RichText".equals(language)) {

            language = LANGUAGE_CONSTANT;
            formattedValue = "\"" + formattedValue + "\"";
        }


        LOGGER.info("  Constant: fieldType='{}', formatted='{}', yieldValue='{}', language='{}'",
                fieldType, formattedValue, yieldValue, language);

        return buildExpressionMap(formattedValue, yieldValue, language, List.of());
    }

    /**
     * Formats a constant value based on field type. Handles ALL types including complex ones.
     * Delegates to proven ManageInfo utilities for each type.
     *
     * @param value           the raw value from LLM
     * @param fieldType       the field type
     * @param options         PickOne/PickList options
     * @param optionsSettings system data (timezone, etc.)
     * @return the formatted expression value
     */
    private static String formatConstantValue(String value, String fieldType,
                                               List<String> options,
                                               Map<String, Object> optionsSettings) {

        if (value == null || value.isEmpty() || fieldType == null) {

            return value;
        }

        String type = fieldType.toLowerCase();

        // Simple types handled by AskASystemEntityExpressionBuilder:
        // Date/DateTime/Time→epoch, Phone→structured, PickOne→validated, PickList→validated
        if (isSimpleFormattedType(type)) {

            return AskASystemEntityExpressionBuilder.formatValueForFieldType(value, fieldType, optionsSettings, options);
        }

        // List → format using ExpressionFormatUtils (handles Phone arrays, Email arrays, nested arrays, etc.)
        if ("list".equals(type)) {

            String formatted = ExpressionFormatUtils.formatListExpression(value);
            LOGGER.info("  List formatting: '{}' → '{}'", value, formatted);
            return formatted;
        }

        // DateRange/DateTimeRange → parse from/to, convert to timestamps
        if ("daterange".equals(type) || "datetimerange".equals(type)) {

            return formatDateRange(value, optionsSettings);
        }

        // Entity/EntityReference/MultiField/Address → wrap in (...) for valid JS object literal.
        // Without wrapping, JS interprets {..} as a block statement → SyntaxError.
        // Same pattern as Phone ({countryCode:X,...}) and DateRange ({from:X,to:X}).
        if ("entity".equals(type) || "entityreference".equals(type)
                || "multifield".equals(type) || "address".equals(type)) {

            String wrapped = "(" + value + ")";
            LOGGER.info("  {} constant: wrapped for JS evaluation: '{}'", fieldType, wrapped);
            return wrapped;
        }

        // All other types (Text, Number, Percentage, Switch, etc.) → value as-is
        return value;
    }

    /**
     * Checks if the field type is handled by AskASystemEntityExpressionBuilder.formatValueForFieldType().
     */
    private static boolean isSimpleFormattedType(String lowerType) {

        return "date".equals(lowerType) || "datetime".equals(lowerType) || "time".equals(lowerType)
                || "phone".equals(lowerType)
                || "pickone".equals(lowerType)
                || "picklist".equals(lowerType) || "checkboxes".equals(lowerType);
    }

    /**
     * Formats a DateRange/DateTimeRange value by parsing the from/to JSON and converting dates to timestamps.
     * Uses {@link DateRangeParser} (same as ManageInfo).
     *
     * @param value           JSON string like {"from":"15-03-2024","to":"20-03-2024"}
     * @param optionsSettings system data containing timezone
     * @return formatted expression like ({from:1710460800000,to:1710892800000})
     */
    private static String formatDateRange(String value, Map<String, Object> optionsSettings) {

        try {

            DateRangeParser.DateRangeResult result = DateRangeParser.parseAndConvertToTimestamps(value, optionsSettings);
            String from = result.getFromTimestampAsString();
            String to = result.getToTimestampAsString();
            String formatted = "({from:" + from + ",to:" + to + "})";
            LOGGER.info("  DateRange formatting: '{}' → '{}'", value, formatted);
            return formatted;

        } catch (Exception e) {

            LOGGER.error("  DateRange formatting failed for '{}': {}", value, e.getMessage());
            return value;
        }
    }

    // ─────────────────────────────────────────────────────────────────────
    // CONTEXT_VARIABLE: resolve variable path and scope
    // ─────────────────────────────────────────────────────────────────────

    /**
     * Builds an Expression for a variable reference. Resolves the variable path using ManageInfoUtils.
     *
     * @param variableRef      the variable reference (e.g., "current.ticketId")
     * @param fieldType        the target field type
     * @param contextVariables available context variables
     * @return the Expression object with resolved scope expression
     */
    private static Map<String, Object> buildVariableExpression(String variableRef, String fieldType,
                                                                List<AIContextVariable> contextVariables) {

        // Strip "current." prefix if present — ManageInfoUtils resolves from the variable name
        String variableName = variableRef.startsWith("current.")
                ? variableRef.substring("current.".length()) : variableRef;

        String resolvedPath = ManageInfoUtils.resolveFullVariablePath(variableName, contextVariables);
        String scopeExpression = ManageInfoUtils.getScopeVariable(
                resolvedPath != null ? resolvedPath : variableName, contextVariables);

        List<String> consumedVariables = new ArrayList<>();
        if (resolvedPath != null && !resolvedPath.isEmpty()) {

            consumedVariables.add(resolvedPath);
        }

        String yieldValue = resolveYieldValue(fieldType);

        LOGGER.info("  Variable: '{}' → resolved='{}', scope='{}'", variableRef, resolvedPath, scopeExpression);

        return buildExpressionMap(scopeExpression, yieldValue, LANGUAGE_VARIABLE, consumedVariables);
    }

    // ─────────────────────────────────────────────────────────────────────
    // HELPERS
    // ─────────────────────────────────────────────────────────────────────

    /**
     * Constructs the final Expression map with all required fields.
     */
    private static Map<String, Object> buildExpressionMap(String expression, String yieldValue,
                                                           String language, List<String> consumedVariables) {

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("type", EXPRESSION_TYPE);
        result.put("expression", expression != null ? expression : "");
        result.put("yieldValue", yieldValue);
        result.put("language", language);
        result.put("consumedVariables", consumedVariables);
        return result;
    }

    /**
     * Resolves yieldValue using {@link KristaFieldTypeMap#YIELD_MAP} for comprehensive type coverage.
     * YIELD_MAP handles all field types correctly (Phone→PhoneNumber class, PickList→Text[], Date→Long, etc.).
     * Falls back to {@code AskASystemEntityExpressionBuilder.getYieldValueForFieldType()} if not found in YIELD_MAP.
     *
     * @param fieldType the simple field type name
     * @return the resolved yieldValue
     */
    private static String resolveYieldValue(String fieldType) {

        if (fieldType == null || fieldType.isEmpty()) {

            return "Text";
        }

        String mapped = KristaFieldTypeMap.YIELD_MAP.get(fieldType);
        if (mapped != null) {

            return mapped;
        }

        // Fallback: try AskASystem's simpler mapping (handles case-insensitive basics)
        return AskASystemEntityExpressionBuilder.getYieldValueForFieldType(fieldType);
    }

    /**
     * Extracts the options list from LLM param data for PickOne/PickList fields.
     *
     * @param paramData the LLM parameter data
     * @return list of options, or empty list if not present
     */
    @SuppressWarnings("unchecked")
    private static List<String> extractOptionsList(Map<String, Object> paramData) {

        Object optionsObj = paramData.get("options");
        if (!(optionsObj instanceof List<?> optionsList)) {

            return new ArrayList<>();
        }

        List<String> options = new ArrayList<>();
        for (Object option : optionsList) {

            if (option != null) {

                options.add(option.toString());
            }
        }

        return options;
    }

    /**
     * Safely extracts a string value from a map.
     */
    private static String getStringOrEmpty(Map<String, Object> map, String key) {

        Object value = map.get(key);
        return value != null ? value.toString() : "";
    }
}
