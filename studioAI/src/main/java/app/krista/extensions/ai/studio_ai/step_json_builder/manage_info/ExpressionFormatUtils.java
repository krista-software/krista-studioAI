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

import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import app.krista.extensions.ai.studio_ai.service.LLMService;
import com.google.gson.Gson;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;

/**
 * Utility class for formatting expressions in ManageInfo step.
 * Handles Phone, PickOne, PickList, and List expression formatting.
 * <p>
 * Extracted from ManageInfoUtils to reduce class size while maintaining exact same functionality.
 */
public final class ExpressionFormatUtils {
    private static final Logger LOGGER = LoggerFactory.getLogger(ExpressionFormatUtils.class);

    private ExpressionFormatUtils() {
        // Utility class - prevent instantiation
    }


    /**
     * Formats a phone number value into the proper expression format.
     * <p>
     * The LLM is instructed via prompts to return phone numbers in the format:
     * ({countryCode:X,nationalNumber:Y})
     * <p>
     * This method validates the format and provides fallback formatting for legacy data.
     * <p>
     * Expected LLM output:
     * - With country code: "({countryCode:91,nationalNumber:9888876544})"
     * - Without country code: "({countryCode:0,nationalNumber:9888876544})"
     *
     * @param phoneValue The phone number value from LLM (should already be formatted)
     * @return Formatted phone expression like ({countryCode:91,nationalNumber:9888876544})
     */
    public static String formatPhoneExpression(String phoneValue) {
        if (phoneValue == null || phoneValue.isEmpty()) {
            return "({countryCode:0,nationalNumber:0})";
        }

        // If already in correct format (LLM followed prompt), return as-is
        if (phoneValue.startsWith("({") && phoneValue.endsWith("})")) {
            LOGGER.debug("Phone value already in correct format: {}", phoneValue);
            return phoneValue;
        }

        // Fallback: LLM didn't follow prompt or legacy data - extract digits and use countryCode:0
        LOGGER.warn("Phone value not in expected format '({{countryCode:X,nationalNumber:Y}})': {}. Using fallback formatting.", phoneValue);
        String digits = phoneValue.replaceAll("[^0-9]", "");
        if (digits.isEmpty()) {
            return "({countryCode:0,nationalNumber:0})";
        }

        return "({countryCode:0,nationalNumber:" + digits + "})";
    }


    /**
     * Formats a PickOne value and validates it against available options.
     * If the value is not in the options, uses the first available option as default.
     *
     * @param fieldValue       The field value
     * @param availableOptions List of available options (can be empty)
     * @return Formatted expression with quoted value
     */
    public static String formatPickOneExpression(String fieldValue, List<String> availableOptions) {
        if (fieldValue == null || fieldValue.isEmpty()) {
            // Use first option as default if available
            if (availableOptions != null && !availableOptions.isEmpty()) {
                String defaultValue = availableOptions.get(0);
                LOGGER.debug("PickOne value is empty, using first option as default: '{}'", defaultValue);
                return "\"" + defaultValue + "\"";
            }
            return "\"\"";
        }

        String trimmedValue = fieldValue.trim();
        // Remove existing quotes if present
        if (trimmedValue.startsWith("\"") && trimmedValue.endsWith("\"")) {
            trimmedValue = trimmedValue.substring(1, trimmedValue.length() - 1);
        }

        // Validate against available options (case-insensitive)
        if (availableOptions != null && !availableOptions.isEmpty()) {
            String matchedOption = findMatchingOption(trimmedValue, availableOptions);
            if (matchedOption != null) {
                LOGGER.debug("PickOne value '{}' matched option '{}'", trimmedValue, matchedOption);
                return "\"" + matchedOption + "\"";
            } else {
                // Value not in options - use first option as default
                String defaultValue = availableOptions.get(0);
                LOGGER.warn("PickOne value '{}' not found in options {}, using first option: '{}'",
                        trimmedValue, availableOptions, defaultValue);
                return "\"" + defaultValue + "\"";
            }
        }

        // No options available - use value as-is
        return "\"" + trimmedValue + "\"";
    }

    /**
     * Finds a matching option in the available options list (case-insensitive).
     *
     * @param value            The value to find
     * @param availableOptions List of available options
     * @return The matched option (with original case) or null if not found
     */
    public static String findMatchingOption(String value, List<String> availableOptions) {
        if (value == null || availableOptions == null) {
            return null;
        }
        for (String option : availableOptions) {
            if (option.equalsIgnoreCase(value)) {
                return option;
            }
        }
        return null;
    }

    /**
     * Parses comma-separated values and removes surrounding quotes.
     * Helper method to eliminate code duplication in value parsing.
     *
     * @param commaSeparatedString The comma-separated string to parse
     * @return List of cleaned values (trimmed, quotes removed, empty values filtered)
     */
    private static List<String> parseCommaSeparatedValues(String commaSeparatedString) {
        List<String> parsedValues = new ArrayList<>();
        if (commaSeparatedString == null || commaSeparatedString.isEmpty()) {
            return parsedValues;
        }

        String[] values = commaSeparatedString.split(",");
        for (String value : values) {
            String cleanValue = value.trim();
            // Remove surrounding quotes if present
            if (cleanValue.startsWith("\"") && cleanValue.endsWith("\"") && cleanValue.length() > 1) {
                cleanValue = cleanValue.substring(1, cleanValue.length() - 1);
            }
            if (!cleanValue.isEmpty()) {
                parsedValues.add(cleanValue);
            }
        }
        return parsedValues;
    }

    /**
     * Builds a list expression from an array of string values.
     * Helper method to eliminate code duplication in list expression building.
     *
     * @param values Array of string values to format
     * @return Formatted list expression like (["value1","value2"])
     */
    private static String buildListExpression(String[] values) {
        StringBuilder listExpression = new StringBuilder("([");
        for (int i = 0; i < values.length; i++) {
            if (i > 0) {
                listExpression.append(",");
            }
            listExpression.append("\"").append(values[i].trim()).append("\"");
        }
        listExpression.append("])");
        return listExpression.toString();
    }

    /**
     * Builds a list expression from a List of string values.
     * Helper method to eliminate code duplication in list expression building.
     *
     * @param values List of string values to format
     * @return Formatted list expression like (["value1","value2"])
     */
    private static String buildListExpression(List<String> values) {
        StringBuilder listExpression = new StringBuilder("([");
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) {
                listExpression.append(",");
            }
            listExpression.append("\"").append(values.get(i)).append("\"");
        }
        listExpression.append("])");
        return listExpression.toString();
    }

    /**
     * Formats a PickList/Checkboxes value without validation.
     * Overloaded version that doesn't require available options.
     *
     * @param fieldValue The field value (can be comma-separated string, array string, or single value)
     * @return Formatted array expression like ["option1","option2"]
     */
    public static String formatPickListExpression(String fieldValue) {
        return formatPickListExpression(fieldValue, new ArrayList<>());
    }

    /**
     * Formats a PickList/Checkboxes value into the proper array expression format: ["option1","option2"]
     * Validates each value against available options. Invalid values are filtered out.
     *
     * @param fieldValue       The field value (can be comma-separated string, array string, or single value)
     * @param availableOptions List of available options for validation (can be empty)
     * @return Formatted array expression like ["option1","option2"]
     */
    public static String formatPickListExpression(String fieldValue, List<String> availableOptions) {
        if (fieldValue == null || fieldValue.isEmpty()) {
            return "[]";
        }

        String trimmedValue = fieldValue.trim();
        List<String> parsedValues;

        // If already in array format, parse it
        if (trimmedValue.startsWith("[") && trimmedValue.endsWith("]")) {
            String inner = trimmedValue.substring(1, trimmedValue.length() - 1).trim();
            parsedValues = parseCommaSeparatedValues(inner);
        } else {
            // Handle comma-separated values
            parsedValues = parseCommaSeparatedValues(trimmedValue);
        }

        // Validate and filter values against available options
        List<String> validatedValues = new ArrayList<>();
        if (availableOptions != null && !availableOptions.isEmpty()) {
            for (String value : parsedValues) {
                String matchedOption = findMatchingOption(value, availableOptions);
                if (matchedOption != null) {
                    validatedValues.add(matchedOption);
                } else {
                    LOGGER.warn("PickList value '{}' not found in options {}, skipping", value, availableOptions);
                }
            }
            // If all values were invalid, use first option as default
            if (validatedValues.isEmpty() && !parsedValues.isEmpty()) {
                String defaultValue = availableOptions.get(0);
                LOGGER.warn("No valid PickList values found, using first option as default: '{}'", defaultValue);
                validatedValues.add(defaultValue);
            }
        } else {
            // No options available - use all parsed values as-is
            validatedValues.addAll(parsedValues);
        }

        // Build the array expression
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < validatedValues.size(); i++) {
            if (i > 0) {
                sb.append(",");
            }
            sb.append("\"").append(validatedValues.get(i)).append("\"");
        }
        sb.append("]");

        LOGGER.debug("Formatted PickList value '{}' as '{}' (validated against options: {})",
                fieldValue, sb, availableOptions);
        return sb.toString();
    }

    /**
     * Formats a list value into the proper list expression format: ([\"a\",\"b\",\"c\"])
     *
     * @param valueObj The value object (can be String, List, or other)
     * @return Formatted list expression
     */
    public static String formatListExpression(Object valueObj) {
        if (valueObj == null) {
            return "([])";
        }

        String valueStr = valueObj.toString();

        // Check if already in JSON array format
        if (valueStr.startsWith("[") && valueStr.endsWith("]")) {
            return "(" + valueStr + ")";
        }

        // Check if comma-separated values
        if (valueStr.contains(",")) {
            String[] values = valueStr.split(",\\s*");
            return buildListExpression(values);
        }

        // Single value
        return "([\"" + valueStr.trim() + "\"])";
    }

    /**
     * Formats a list of values into the proper list expression format: ([\"a\",\"b\",\"c\"])
     * Used for deep nesting scenarios where values are extracted from actions array.
     *
     * @param values List of string values
     * @return Formatted list expression
     */
    public static String formatListExpressionFromValues(List<String> values) {
        if (values == null || values.isEmpty()) {
            return "([])";
        }
        return buildListExpression(values);
    }

    /**
     * Processes the value field from an infoItem and creates a KristaExpression map.
     * Handles different fieldValueTypes: constant, context_variable, formula.
     *
     * @param infoItem         The infoItem containing fieldValue and fieldValueType
     * @param query            The user query (used for phone formatting)
     * @param contextVariables List of context variables
     * @param optionsSettings  Options settings
     * @param llmService       LLM service for formula processing
     * @param gson             GSON instance for JSON serialization
     * @return Map representing the KristaExpression, or null if value is missing
     */
    public static Map<String, Object> processValue(
            Map<String, Object> infoItem, String query, List<AIContextVariable> contextVariables,
            Map<String, Object> optionsSettings, LLMService llmService,
            Gson gson, BiFunction<String, List<AIContextVariable>, Map<String, Object>> getCategoryFn,
            CategoryArgumentExpressionFunction getArgumentExpressionFn) {

        String fieldValue = (String) infoItem.get("fieldValue");
        String fieldValueType = (String) infoItem.get("fieldValueType");
        String fieldType = ManageInfoUtils.getStringValue(infoItem, "fieldType");

        if (fieldValue == null || fieldValue.isEmpty() || fieldValueType == null) {
            return null;
        }

        String expression = null;
        String language = null;
        String yieldValue = "Text";
        java.util.List<String> consumedVariables = new java.util.ArrayList<>();

        switch (fieldValueType.toLowerCase()) {
            case "constant":
                assert fieldType != null;
                if (fieldType.equalsIgnoreCase("Text") ||
                        fieldType.equalsIgnoreCase("Paragraph") ||
                        fieldType.equalsIgnoreCase("RichText") ||
                        fieldType.equalsIgnoreCase("Label")) {
                    language = "RichText";
                    expression = fieldValue;
                } else if (fieldType.equalsIgnoreCase("Phone")) {
                    language = "Constant";
                    expression = formatPhoneExpression(fieldValue);
                } else if (fieldType.equalsIgnoreCase("PickList") || fieldType.equalsIgnoreCase("Checkboxes")) {
                    language = "Constant";
                    java.util.List<String> availableOptions = ManageInfoUtils.extractOptionsFromInfoItem(infoItem);
                    expression = formatPickListExpression(fieldValue, availableOptions);
                } else if (fieldType.equalsIgnoreCase("PickOne")) {
                    language = "Constant";
                    java.util.List<String> availableOptions = ManageInfoUtils.extractOptionsFromInfoItem(infoItem);
                    expression = formatPickOneExpression(fieldValue, availableOptions);
                } else {
                    language = "Constant";
                    if (ManageInfoUtils.needsQuotesForConstant(fieldType)) {
                        expression = "\"" + fieldValue + "\"";
                    } else {
                        expression = fieldValue;
                    }
                }
                yieldValue = app.krista.extensions.ai.studio_ai.constants.KristaFieldTypeMap.YIELD_MAP.get(fieldType);
                break;

            case "context_variable":
                expression = ManageInfoUtils.getScopeVariable(fieldValue);
                language = "Variable";
                break;

            case "formula":
                java.util.Map<String, Object> category = getCategoryFn.apply(query, contextVariables);
                java.util.Map<String, Object> formulaExpression = getArgumentExpressionFn.apply(category, "arg1", contextVariables, optionsSettings, llmService);
                LOGGER.info("Evaluate expression: {}", formulaExpression);
                expression = gson.toJson(formulaExpression);
                language = "Formula";
                yieldValue = app.krista.extensions.ai.studio_ai.constants.KristaFieldTypeMap.YIELD_MAP.get(fieldType);
                break;

            default:
                throw new IllegalArgumentException("Unsupported fieldValueType: " + fieldValueType);
        }

        java.util.Map<String, Object> kristaExpression = new java.util.HashMap<>();
        kristaExpression.put("expression", expression);
        kristaExpression.put("yieldValue", yieldValue);
        kristaExpression.put("language", language);
        kristaExpression.put("consumedVariables", consumedVariables);
        return kristaExpression;
    }

    /**
     * Escapes double quotes in a string value for safe inclusion in expressions.
     *
     * @param value The value to escape
     * @return Value with escaped quotes
     */
    public static String escapeQuotes(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\"", "\\\"");
    }

    /**
     * Functional interface for getArgumentExpression callback.
     */
    @FunctionalInterface
    public interface CategoryArgumentExpressionFunction {
        Map<String, Object> apply(
                Map<String, Object> category,
                String argName,
                List<AIContextVariable> contextVariables,
                Map<String, Object> optionsSettings,
                LLMService llmService);
    }
}

