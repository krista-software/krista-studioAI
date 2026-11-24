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
import app.krista.extensions.ai.studio_ai.validation.VariableDefaultValidator;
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
     * Formats a DateRange/DateTimeRange value into the proper expression format: ({from:timestamp,to:timestamp})
     * Parses JSON like {"from":"24-11-2025 15:00:00","to":"26-11-2025 19:00:00"}
     *
     * <p><b>BUG-001 FIX:</b> Returns empty string when fieldValue is null/empty to avoid generating
     * unwanted default values like ({from:0,to:0}).</p>
     *
     * <p><b>Refactored:</b> Uses DateRangeParser utility to eliminate code duplication.</p>
     *
     * @param fieldValue The field value (JSON string with from/to dates)
     * @param optionsSettings Options settings containing timezone
     * @return Formatted expression like ({from:1770285060000,to:1771062660000}), or empty string if no value
     */
    public static String formatDateRangeExpression(String fieldValue, Map<String, Object> optionsSettings) {
        if (fieldValue == null || fieldValue.trim().isEmpty()) {
            return "";
        }

        try {
            // Use DateRangeParser to parse and convert (eliminates duplication)
            DateRangeParser.DateRangeResult result = DateRangeParser.parseAndConvertToTimestamps(fieldValue, optionsSettings);

            // Build expression string
            String from = result.getFromTimestampAsString();
            String to = result.getToTimestampAsString();

            return "({from:" + from + ",to:" + to + "})";
        } catch (Exception e) {
            LOGGER.error("[DATE-CONVERSION] Failed to parse DateRange value '{}': {}", fieldValue, e.getMessage());
            return "";
        }
    }

    /**
     * Formats a Date/DateTime/Time value into timestamp format.
     * Converts date string like "24-11-2025 15:00:00" to epoch milliseconds.
     *
     * <p><b>BUG-001 FIX:</b> Returns empty string when fieldValue is null/empty to avoid generating
     * unwanted default timestamp value "0".</p>
     *
     * @param fieldValue The field value (date string)
     * @param fieldType The field type (Date, DateTime, Time)
     * @param optionsSettings Options settings containing timezone
     * @return Timestamp as string (e.g., "1770285060000"), or empty string if no value
     */
    public static String formatDateTimeExpression(String fieldValue, String fieldType, Map<String, Object> optionsSettings) {
        if (fieldValue == null || fieldValue.trim().isEmpty()) {
            return "";
        }

        try {
            // Date-only fields use UTC — the platform stores date-only values at UTC midnight.
            // DateTime and Time fields use the workspace timezone (they represent a specific moment).
            java.time.ZoneId zoneId;
            if ("Date".equalsIgnoreCase(fieldType)) {
                zoneId = java.time.ZoneOffset.UTC;
            } else {
                String zone = optionsSettings != null ? (String) optionsSettings.get("KristaTimeZone") : null;
                zoneId = zone == null ? java.time.ZoneId.systemDefault() : java.time.ZoneId.of(zone);
            }

            // Convert to timestamp
            Long timestamp = app.krista.extensions.ai.studio_ai.utils.DateUtils.parseToEpochMillis(fieldValue, zoneId);
            if (timestamp != null) {
                LOGGER.debug("[DATE-CONVERSION] Converted {} '{}' → {}", fieldType, fieldValue, timestamp);
                return String.valueOf(timestamp);
            } else {
                LOGGER.error("[DATE-CONVERSION] Failed to convert {} value '{}'", fieldType, fieldValue);
                return "";
            }
        } catch (Exception e) {
            LOGGER.error("[DATE-CONVERSION] Exception converting {} value '{}': {}", fieldType, fieldValue, e.getMessage());
            return "";
        }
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
                String defaultValue = availableOptions.getFirst();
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
                String defaultValue = availableOptions.getFirst();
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
                String defaultValue = availableOptions.getFirst();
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
     * Handles special cases like Phone objects and MultiField objects.
     *
     * @param valueObj The value object (can be String, List, or other)
     * @return Formatted list expression
     */
    public static String formatListExpression(Object valueObj) {
        if (valueObj == null) {
            return "([])";
        }

        String valueStr = valueObj.toString();

        // PHONE FIX: Check if this is a Phone array (JSON array containing countryCode/nationalNumber)
        // Phone arrays are already properly formatted and should NOT be wrapped with (...)
        // Example: [{"countryCode":1,"nationalNumber":2125551234}] should stay as-is
        if (valueStr.startsWith("[") && valueStr.endsWith("]") &&
                valueStr.contains("countryCode") && valueStr.contains("nationalNumber")) {
            LOGGER.debug("Phone array detected - returning as-is without wrapping: {}", valueStr);
            return valueStr;
        }

        // EMAIL FIX: Check if this is an Email array (contains @ symbol)
        // Email arrays should NOT be wrapped with (...) - use plain array format
        // Example: ["sample1@example.com","sample2@example.com"] should stay as-is
        if (valueStr.startsWith("[") && valueStr.endsWith("]") && valueStr.contains("@")) {
            LOGGER.debug("Email array detected - returning as-is without wrapping: {}", valueStr);
            return valueStr;
        }

        // NESTED ARRAY FIX: Check if this is a nested array (List of Checkboxes/PickList)
        // Nested arrays should NOT be wrapped with (...) - use plain array format
        // Example: [["Option1","Option2"],["Option3"]] should stay as-is
        if (valueStr.startsWith("[[") && valueStr.endsWith("]]")) {
            LOGGER.debug("Nested array detected (List of Checkboxes) - returning as-is without wrapping: {}", valueStr);
            return valueStr;
        }

        // Check if already in JSON array format (for non-Phone/Email/Nested arrays)
        if (valueStr.startsWith("[") && valueStr.endsWith("]")) {
            return "(" + valueStr + ")";
        }

        // Check if this is a list of Phone objects
        // Pattern: ({countryCode:X,nationalNumber:Y}),({countryCode:X,nationalNumber:Y}),...
        if (valueStr.contains("({countryCode:") && valueStr.contains(",nationalNumber:")) {
            return formatPhoneListExpression(valueStr);
        }

        // Check if comma-separated values (but not inside structured objects)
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
     * Handles special cases like Phone objects.
     *
     * @param values List of string values
     * @return Formatted list expression
     */
    public static String formatListExpressionFromValues(List<String> values) {
        if (values == null || values.isEmpty()) {
            return "([])";
        }

        // Check if all values are Phone objects
        boolean allPhones = values.stream()
                .allMatch(v -> v != null && v.contains("({countryCode:") && v.contains(",nationalNumber:"));

        if (allPhones) {
            // Combine all phone values and format as phone list
            String combinedPhones = String.join(",", values);
            return formatPhoneListExpression(combinedPhones);
        }

        return buildListExpression(values);
    }

    /**
     * Formats a list of Phone objects into proper JSON array format.
     * Input: ({countryCode:1,nationalNumber:2345678901}),({countryCode:91,nationalNumber:9876543210}),...
     * Output: ([{"countryCode":1,"nationalNumber":2345678901},{"countryCode":91,"nationalNumber":9876543210}])
     *
     * @param phoneListStr Comma-separated phone objects
     * @return Formatted phone list expression
     */
    private static String formatPhoneListExpression(String phoneListStr) {
        if (phoneListStr == null || phoneListStr.isEmpty()) {
            return "([])";
        }

        // Pattern to match phone objects: ({countryCode:X,nationalNumber:Y})
        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile(
                "\\(\\{countryCode:(\\d+),nationalNumber:(\\d+)}\\)"
        );
        java.util.regex.Matcher matcher = pattern.matcher(phoneListStr);

        StringBuilder jsonArray = new StringBuilder("[");
        boolean first = true;

        while (matcher.find()) {
            if (!first) {
                jsonArray.append(",");
            }
            first = false;

            String countryCode = matcher.group(1);
            String nationalNumber = matcher.group(2);

            jsonArray.append("{\"countryCode\":")
                    .append(countryCode)
                    .append(",\"nationalNumber\":")
                    .append(nationalNumber)
                    .append("}");
        }

        jsonArray.append("]");

        return "(" + jsonArray + ")";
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

        // CRITICAL FIX: fieldValue can be String OR Boolean (for Switch fields)
        // Get as Object first, then convert to String
        Object fieldValueObj = infoItem.get("fieldValue");
        String fieldValue = fieldValueObj != null ? String.valueOf(fieldValueObj) : null;
        String fieldValueType = (String) infoItem.get("fieldValueType");
        String fieldType = ManageInfoUtils.getStringValue(infoItem, "fieldType");

        if (fieldValue == null || fieldValue.isEmpty() || fieldValueType == null) {
            return null;
        }

        String expression;
        String language;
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
                } else if (fieldType.equalsIgnoreCase("Percentage")) {
                    language = "Constant";
                    expression = formatPercentageValue(fieldValue);
                } else if (fieldType.equalsIgnoreCase("DateRange") || fieldType.equalsIgnoreCase("DateTimeRange")) {
                    language = "Constant";
                    expression = formatDateRangeExpression(fieldValue, optionsSettings);
                } else if (fieldType.equalsIgnoreCase("Date") || fieldType.equalsIgnoreCase("DateTime") || fieldType.equalsIgnoreCase("Time")) {
                    language = "Constant";
                    expression = formatDateTimeExpression(fieldValue, fieldType, optionsSettings);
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
                // Validate: check if the referenced variable actually exists in context
                if (!ManageInfoUtils.variableExistsInContext(fieldValue, contextVariables)) {
                    LOGGER.warn("[CONTEXT_VARIABLE] Variable '{}' NOT FOUND in context variables - LLM may have hallucinated this reference", fieldValue);
                }
                // Type compatibility check — if source variable type doesn't match target fieldType,
                // return null to drop this value silently (non-blocking).
                if (!isContextVariableTypeCompatible(fieldValue, fieldType, contextVariables)) {
                    return null;
                }
                String resolvedFieldValue = ManageInfoUtils.resolveFullVariablePath(fieldValue, contextVariables);
                LOGGER.info("[CONTEXT_VARIABLE] Resolved '{}' → '{}'", fieldValue, resolvedFieldValue);
                // Use scope-aware version to resolve correct scope (e.g., "env" for active user)
                expression = ManageInfoUtils.getScopeVariable(resolvedFieldValue, contextVariables);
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
     * Type-compatibility gate for CONTEXT_VARIABLE values in ManageInfo.
     * Only rejects when we have CLEAR evidence of a type mismatch (variable found
     * AND types are incompatible). Never throws — any unexpected error returns
     * {@code true} so step generation proceeds (non-blocking by design).
     */
    private static boolean isContextVariableTypeCompatible(String variableName, String targetFieldType,
                                                           List<AIContextVariable> contextVariables) {
        try {
            if (contextVariables == null || contextVariables.isEmpty() || targetFieldType == null) {
                return true;
            }

            VariableDefaultValidator.MatchResult match =
                    VariableDefaultValidator.findVariableByName(variableName, contextVariables);

            if (match == null) {
                LOGGER.debug("[CONTEXT_VARIABLE] Variable '{}' not found by validator — trusting downstream resolver",
                        variableName);
                return true;
            }

            String sourceType = match.variable().getFieldType();
            if (!VariableDefaultValidator.isTypeCompatible(sourceType, targetFieldType)) {
                LOGGER.warn("[CONTEXT_VARIABLE] Source '{}' ({}) not compatible with target fieldType '{}' — dropping value",
                        match.dotPath(), sourceType, targetFieldType);
                return false;
            }

            return true;

        } catch (Exception e) {
            LOGGER.debug("[CONTEXT_VARIABLE] Compatibility check skipped due to error: {}", e.getMessage());
            return true;
        }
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

