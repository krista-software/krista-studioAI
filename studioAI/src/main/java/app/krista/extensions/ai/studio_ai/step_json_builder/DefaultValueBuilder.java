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

import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.ManageInfoUtils;
import app.krista.extensions.ai.studio_ai.validation.VariableDefaultValidator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

import static app.krista.extensions.ai.studio_ai.constants.KristaFieldTypeMap.YIELD_MAP;

/**
 * Helper class for building defaultValue expression structures for field JSON.
 *
 * <p>Converts raw default values from LLM response into the proper Expression structure
 * required by the Krista field JSON format.</p>
 *
 * <p>Supports two types of default values:</p>
 * <ul>
 *   <li><b>Constant:</b> Direct values (e.g., "John", 25, true, ["Option1", "Option2"])</li>
 *   <li><b>Variable:</b> References to existing context variables (e.g., "Name" → vars.inScope("current").get("Name"))</li>
 * </ul>
 *
 * <p>Expression structure:</p>
 * <pre>
 * {
 *   "type": "Expression",
 *   "expression": "...",
 *   "yieldValue": "...",
 *   "language": "Constant" | "Variable",
 *   "consumedVariables": []
 * }
 * </pre>
 *
 * <p>Type-specific formatting is delegated to {@link DefaultValueFormatter}.</p>
 */
public final class DefaultValueBuilder {

    private static final Logger LOGGER = LoggerFactory.getLogger(DefaultValueBuilder.class);

    private DefaultValueBuilder() {
        // Utility class - prevent instantiation
    }

    /**
     * Builds the defaultValue structure for field options with context variable support.
     *
     * @param rawValue         The raw default value from LLM response
     * @param variableType     The field type (e.g., "Number", "Text", "PickOne")
     * @param contextVariables List of available context variables (for Variable type detection)
     * @return Map containing the defaultValue structure, or null if rawValue is null
     */
    public static Map<String, Object> buildDefaultValueOption(Object rawValue, String variableType,
                                                              List<AIContextVariable> contextVariables,
                                                              String explicitValueType) {
        if (rawValue == null) {
            return null;
        }

        Map<String, Object> expression = buildExpression(rawValue, variableType, contextVariables, explicitValueType);
        if (expression == null) {
            return null;
        }

        Map<String, Object> defaultValueOption = new HashMap<>();
        defaultValueOption.put("value", expression);
        defaultValueOption.put("fieldType", "Expression");
        return defaultValueOption;
    }

    /**
     * Builds the defaultValue structure for field options (backward compatibility - Constant only).
     */
    public static Map<String, Object> buildDefaultValueOption(Object rawValue, String variableType) {
        return buildDefaultValueOption(rawValue, variableType, null, null);
    }

    /**
     * Builds the root-level defaultValue Expression structure with context variable support.
     *
     * @param rawValue         The raw default value from LLM response
     * @param variableType     The field type (e.g., "Number", "Text", "PickOne")
     * @param contextVariables List of available context variables (for Variable type detection)
     * @return Map containing the Expression structure, or null if rawValue is null
     */
    public static Map<String, Object> buildExpression(Object rawValue, String variableType, List<AIContextVariable> contextVariables) {
        return buildExpression(rawValue, variableType, contextVariables, null);
    }

    /**
     * Builds expression with explicit defaultValueType from LLM.
     * When defaultValueType is "CONTEXT_VARIABLE", forces variable resolution regardless of detection.
     */
    public static Map<String, Object> buildExpression(Object rawValue, String variableType,
                                                      List<AIContextVariable> contextVariables,
                                                      String explicitValueType) {

        if (rawValue == null) {
            return null;
        }

        LOGGER.debug("Building expression for type '{}' with value: {}, explicitValueType: {}",
                variableType, rawValue, explicitValueType);

        // If LLM explicitly declared CONTEXT_VARIABLE, trust it
        if ("CONTEXT_VARIABLE".equalsIgnoreCase(explicitValueType) && rawValue instanceof String) {

            LOGGER.info("Explicit CONTEXT_VARIABLE for defaultValue: {}", rawValue);
            return buildVariableExpression(rawValue.toString(), variableType, contextVariables);
        }

        // Fallback: detect from context variable matching
        String valueType = detectValueType(rawValue, contextVariables);
        LOGGER.debug("Detected value type: {}", valueType);

        if ("Variable".equals(valueType)) {
            return buildVariableExpression(rawValue.toString(), variableType, contextVariables);
        } else {
            return buildConstantExpression(rawValue, variableType);
        }
    }

    /**
     * Builds the root-level defaultValue Expression structure (backward compatibility - Constant only).
     *
     * @param rawValue     The raw default value from LLM response
     * @param variableType The field type (e.g., "Number", "Text", "PickOne")
     * @return Map containing the Expression structure, or null if rawValue is null
     */
    public static Map<String, Object> buildExpression(Object rawValue, String variableType) {
        return buildExpression(rawValue, variableType, null, null);
    }

    /**
     * Builds expression with inner item type awareness (for List of Date/DateRange etc.).
     *
     * @param rawValue      The raw default value from LLM response
     * @param variableType  The field type (e.g., "List")
     * @param innerItemType The inner item type for List fields (e.g., "DateRange", "Date")
     * @return Map containing the Expression structure, or null if rawValue is null
     */
    public static Map<String, Object> buildExpressionWithInnerType(Object rawValue, String variableType, String innerItemType) {
        if (rawValue == null) {
            return null;
        }
        return buildConstantExpressionWithInnerType(rawValue, variableType, innerItemType);
    }

    /**
     * Builds expression with inner item type awareness and subfield schema for type-aware
     * conversion of nested types (e.g., Date fields inside MultiField inside List).
     *
     * @param rawValue       The raw default value from LLM response
     * @param variableType   The field type (e.g., "List", "MultiField")
     * @param innerItemType  The inner item type for List fields (e.g., "MultiField", "Date"), or null
     * @param subfieldSchema Schema describing subfield types for type-aware conversion, or null
     * @return Map containing the Expression structure, or null if rawValue is null
     */
    public static Map<String, Object> buildExpressionWithInnerType(
            Object rawValue, String variableType, String innerItemType, Map<String, Object> subfieldSchema) {
        if (rawValue == null) {
            return null;
        }
        return buildConstantExpressionWithSchema(rawValue, variableType, innerItemType, subfieldSchema);
    }

    /**
     * Detects whether the raw value is a Constant or Variable reference.
     *
     * <p>Detection logic:</p>
     * <ul>
     *   <li>If rawValue is a String and matches a context variable name → Variable</li>
     *   <li>If rawValue is a String with "current." prefix → Variable</li>
     *   <li>Otherwise → Constant</li>
     * </ul>
     *
     * @param rawValue         The raw default value
     * @param contextVariables List of available context variables
     * @return "Variable" or "Constant"
     */
    private static String detectValueType(Object rawValue, List<AIContextVariable> contextVariables) {
        if (contextVariables == null || contextVariables.isEmpty()) {
            return "Constant";
        }
        if (!(rawValue instanceof String)) {
            return "Constant";
        }

        String strValue = rawValue.toString().trim();

        if (strValue.startsWith("current.")) {
            LOGGER.debug("Detected Variable reference with 'current.' prefix: {}", strValue);
            return "Variable";
        }

        if (isDirectVariableMatch(strValue, contextVariables)) {
            return "Variable";
        }

        if (strValue.contains(".") && isSubfieldVariableMatch(strValue, contextVariables)) {
            return "Variable";
        }

        return "Constant";
    }

    private static boolean isDirectVariableMatch(String strValue, List<AIContextVariable> contextVariables) {
        for (AIContextVariable contextVar : contextVariables) {
            if (contextVar.getName() != null && contextVar.getName().equals(strValue)) {
                LOGGER.debug("Detected Variable reference matching context variable: {}", strValue);
                return true;
            }
        }
        return false;
    }

    private static boolean isSubfieldVariableMatch(String strValue, List<AIContextVariable> contextVariables) {
        String baseName = strValue.substring(0, strValue.indexOf('.'));
        String subPath = strValue.substring(strValue.indexOf('.') + 1);
        for (AIContextVariable contextVar : contextVariables) {
            if (contextVar.getName() != null && contextVar.getName().equals(baseName)
                    && hasSubField(contextVar, subPath)) {
                LOGGER.debug("Detected Variable reference matching subfield: {}", strValue);
                return true;
            }
        }
        return false;
    }

    /**
     * Builds a Variable-type Expression structure.
     *
     * @param variableName     The variable name (e.g., "Name" or "current.Name")
     * @param variableType     The field type
     * @param contextVariables List of context variables
     * @return Map containing the Variable Expression structure
     */
    private static Map<String, Object> buildVariableExpression(String variableName, String variableType, List<AIContextVariable> contextVariables) {
        String cleanVariableName = variableName.startsWith("current.")
                ? variableName.substring("current.".length())
                : variableName;

        // Silent type compatibility check — wrapped in try-catch so it can never block step generation
        if (!isVariableDefaultCompatible(cleanVariableName, variableType, contextVariables)) {
            return null;
        }

        String resolvedName = resolveDeepSubfieldPath(cleanVariableName, contextVariables);
        LOGGER.debug("Resolved variable path: '{}' → '{}'", cleanVariableName, resolvedName);

        String expression = ManageInfoUtils.getScopeVariable(resolvedName, contextVariables);
        String yieldValue = YIELD_MAP.getOrDefault(variableType, "Text");

        Map<String, Object> result = new HashMap<>();
        result.put("type", "Expression");
        result.put("expression", expression);
        result.put("yieldValue", yieldValue);
        result.put("language", "Variable");
        result.put("consumedVariables", List.of());

        LOGGER.debug("Built Variable expression: {}", result);
        return result;
    }

    /**
     * Type-compatibility gate for variable defaults. Only rejects when we have
     * CLEAR evidence of a type mismatch (variable found AND types are incompatible).
     *
     * <p>When the variable cannot be resolved cleanly (unusual paths, dotted names,
     * partial subfield paths), we trust the LLM and return {@code true} — the
     * downstream deep-path resolver and expression builder handle those cases.
     *
     * <p>Never throws — any unexpected error logs a debug message and returns
     * {@code true} so step generation proceeds.
     */
    private static boolean isVariableDefaultCompatible(String cleanVariableName, String variableType,
                                                       List<AIContextVariable> contextVariables) {
        try {
            if (contextVariables == null || contextVariables.isEmpty()) {
                return true;
            }

            VariableDefaultValidator.MatchResult match =
                    VariableDefaultValidator.findVariableByName(cleanVariableName, contextVariables);

            // Variable not found in context — trust the LLM/downstream resolver, don't block
            if (match == null) {
                LOGGER.debug("Default variable '{}' not found by validator — trusting downstream resolver",
                        cleanVariableName);
                return true;
            }

            String sourceType = match.variable().getFieldType();
            if (!VariableDefaultValidator.isTypeCompatible(sourceType, variableType)) {
                LOGGER.warn("Default variable '{}' ({}) not compatible with target type '{}' — dropping default",
                        match.dotPath(), sourceType, variableType);
                return false;
            }

            LOGGER.debug("Default variable '{}' ({}) compatible with target '{}'",
                    match.dotPath(), sourceType, variableType);
            return true;

        } catch (Exception e) {
            LOGGER.debug("Variable default compatibility check skipped due to error: {}", e.getMessage());
            return true;
        }
    }

    /**
     * Checks if a context variable has a subfield matching the given name.
     */
    private static boolean hasSubField(AIContextVariable contextVar, String subFieldName) {
        if (contextVar.getSubAIContextVariables() == null) {
            return false;
        }
        for (AIContextVariable sub : contextVar.getSubAIContextVariables()) {
            if (sub.getName() != null && sub.getName().equals(subFieldName)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Resolves a partial dot path to the full path by searching recursively.
     * E.g., "Personal Information.city" → "Personal Information.address.city"
     * when city is at Personal Information → address → city.
     * Returns the original path if it's already valid or can't be resolved.
     */
    private static String resolveDeepSubfieldPath(String variableName, List<AIContextVariable> contextVariables) {
        if (variableName == null || contextVariables == null || !variableName.contains(".")) {
            return variableName;
        }

        String[] parts = variableName.split("\\.", 2);
        String baseName = parts[0];
        String leafName = parts[1];

        AIContextVariable baseVar = findBaseVariable(baseName, contextVariables);
        if (baseVar == null || baseVar.getSubAIContextVariables() == null) {
            return variableName;
        }

        if (hasSubField(baseVar, leafName)) {
            return variableName;
        }

        String resolvedSuffix = findDeepSubfieldPath(baseVar.getSubAIContextVariables(), leafName);
        if (resolvedSuffix != null) {
            LOGGER.info("Resolved partial path '{}' to full path '{}.{}'", variableName, baseName, resolvedSuffix);
            return baseName + "." + resolvedSuffix;
        }

        return variableName;
    }

    private static AIContextVariable findBaseVariable(String baseName, List<AIContextVariable> contextVariables) {
        for (AIContextVariable cv : contextVariables) {
            if (cv.getName() != null && cv.getName().equals(baseName)) {
                return cv;
            }
        }
        return null;
    }

    /**
     * Recursively searches subfields for a leaf name and returns the full path from this level.
     */
    private static String findDeepSubfieldPath(List<AIContextVariable> subFields, String leafName) {
        if (subFields == null) {
            return null;
        }
        for (AIContextVariable sub : subFields) {
            if (sub.getName() != null && sub.getName().equals(leafName)) {
                return sub.getName();
            }
            if (sub.getSubAIContextVariables() != null) {
                String deeper = findDeepSubfieldPath(sub.getSubAIContextVariables(), leafName);
                if (deeper != null) {
                    return sub.getName() + "." + deeper;
                }
            }
        }
        return null;
    }

    /**
     * Builds a Constant-type Expression structure.
     *
     * @param rawValue     The raw default value
     * @param variableType The field type
     * @return Map containing the Constant Expression structure
     */
    private static Map<String, Object> buildConstantExpression(Object rawValue, String variableType) {
        String expression = DefaultValueFormatter.formatExpression(rawValue, variableType);
        String yieldValue = YIELD_MAP.getOrDefault(variableType, "Text");

        Map<String, Object> result = new HashMap<>();
        result.put("type", "Expression");
        result.put("expression", expression);
        result.put("yieldValue", yieldValue);
        result.put("language", "Constant");
        result.put("consumedVariables", List.of());

        LOGGER.debug("Built Constant expression: {}", result);
        return result;
    }

    /**
     * Builds a Constant expression with inner item type awareness (for List of Date/DateRange).
     */
    private static Map<String, Object> buildConstantExpressionWithInnerType(Object rawValue, String variableType, String innerItemType) {
        String expression;
        if ("List".equals(variableType) && innerItemType != null) {
            expression = DefaultValueFormatter.formatListExpression(rawValue, innerItemType);
        } else {
            expression = DefaultValueFormatter.formatExpression(rawValue, variableType);
        }
        String yieldValue = YIELD_MAP.getOrDefault(variableType, "Text");

        Map<String, Object> result = new HashMap<>();
        result.put("type", "Expression");
        result.put("expression", expression);
        result.put("yieldValue", yieldValue);
        result.put("language", "Constant");
        result.put("consumedVariables", List.of());

        LOGGER.debug("Built Constant expression with innerType '{}': {}", innerItemType, result);
        return result;
    }

    /**
     * Builds a Constant expression with subfield schema for type-aware conversion
     * of nested structures (e.g., Date fields inside MultiField get converted to epoch).
     */
    private static Map<String, Object> buildConstantExpressionWithSchema(
            Object rawValue, String variableType, String innerItemType, Map<String, Object> subfieldSchema) {
        String expression = resolveSchemaExpression(rawValue, variableType, innerItemType, subfieldSchema);
        String yieldValue = YIELD_MAP.getOrDefault(variableType, "Text");

        Map<String, Object> result = new HashMap<>();
        result.put("type", "Expression");
        result.put("expression", expression);
        result.put("yieldValue", yieldValue);
        result.put("language", "Constant");
        result.put("consumedVariables", List.of());

        LOGGER.debug("Built Constant expression with innerType '{}' and schema: {}", innerItemType, result);
        return result;
    }

    /**
     * Package-private forwarding method retained for backward compatibility with tests.
     * Delegates to {@link DefaultValueFormatter#toJsonExpression(Object)}.
     */
    static String toJsonExpression(Object value) {
        return DefaultValueFormatter.toJsonExpression(value);
    }

    private static String resolveSchemaExpression(Object rawValue, String variableType,
                                                   String innerItemType, Map<String, Object> subfieldSchema) {
        if ("List".equals(variableType) && innerItemType != null) {
            if (subfieldSchema != null && DefaultValueFormatter.isMultiFieldLikeType(innerItemType)) {
                return DefaultValueFormatter.formatListExpression(rawValue, innerItemType, subfieldSchema);
            }
            return DefaultValueFormatter.formatListExpression(rawValue, innerItemType);
        }
        if (subfieldSchema != null && DefaultValueFormatter.isMultiFieldLikeType(variableType)) {
            return DefaultValueFormatter.formatMultiFieldExpression(rawValue, subfieldSchema);
        }
        return DefaultValueFormatter.formatExpression(rawValue, variableType);
    }
}
