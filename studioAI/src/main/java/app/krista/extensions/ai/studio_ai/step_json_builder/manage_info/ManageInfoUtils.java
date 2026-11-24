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
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;


/**
 * Utility class containing common helper methods for ManageInfo step building.
 * These are stateless utility methods extracted from ManageInfoStepBuilder.
 */
public final class ManageInfoUtils {
    private static final Logger LOGGER = LoggerFactory.getLogger(ManageInfoUtils.class);

    private ManageInfoUtils() {
        // Utility class - prevent instantiation
    }

    /**
     * Gets a string value from a map.
     *
     * @param map The map to get the value from
     * @param key The key to look up
     * @return The string value or null if not found
     */
    public static String getStringValue(Map<String, Object> map, String key) {
        Object value = map.get(key);
        return value != null ? value.toString() : null;
    }

    /**
     * Gets an integer value from a map with a default value.
     *
     * @param map          The map to get the value from
     * @param key          The key to look up
     * @param defaultValue The default value if key not found or not an integer
     * @return The integer value or default value
     */
    public static int getIntValue(Map<String, Object> map, String key, int defaultValue) {
        Object value = map.get(key);
        if (value instanceof Number) {
            return ((Number) value).intValue();
        } else if (value instanceof String) {
            try {
                return Integer.parseInt((String) value);
            } catch (NumberFormatException e) {
                return defaultValue;
            }
        }
        return defaultValue;
    }

    /**
     * Checks if a string represents a numeric value.
     *
     * @param str The string to check
     * @return true if the string is numeric, false otherwise
     */
    public static boolean isNumeric(String str) {
        if (str == null || str.trim().isEmpty()) {
            return false;
        }
        try {
            Double.parseDouble(str);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /**
     * Gets the yield value type for a field type.
     *
     * @param fieldType The field type (e.g., "Text", "Number", "Email")
     * @return The yield value type (e.g., "Text", "Double", "Text")
     */
    public static String getYieldValue(String fieldType) {
        if (fieldType == null) {
            return "Text";
        }

        switch (fieldType.toLowerCase()) {
            case "number":
            case "currency":
                return "Double";
            case "switch":
            case "boolean":
                return "Boolean";
            case "date":
                return "Date";
            case "time":
                return "Time";
            case "datetime":
                return "DateTime";
            default:
                return "Text";
        }
    }

    /**
     * Converts a string to camelCase by making the first character lowercase.
     * Used for Address subfield names: "Street" -> "street", "PostalCode" -> "postalCode"
     *
     * @param str The string to convert
     * @return The camelCase version of the string
     */
    public static String toCamelCase(String str) {
        if (str == null || str.isEmpty()) {
            return str;
        }
        if (str.length() == 1) {
            return str.toLowerCase();
        }
        return Character.toLowerCase(str.charAt(0)) + str.substring(1);
    }

    /**
     * Gets the variable reference with "current." prefix.
     *
     * @param variableName The variable name
     * @return The variable reference (e.g., "current.myVar")
     */
    public static String getVariable(String variableName) {
        if (variableName == null) {
            return null;
        }
        return "current." + variableName;
    }

    /**
     * Gets the scope variable reference using vars.inScope format.
     * For dot-notation paths (e.g., "active user.Name"), produces chained .get() calls:
     * vars.inScope("current").get("active user").get("Name")
     *
     * @param variableName The variable name (may include dot notation)
     * @return The scope variable reference
     */
    public static String getScopeVariable(String variableName) {
        if (variableName == null) {
            return null;
        }
        return buildScopeExpression("current", variableName);
    }

    /**
     * Gets the scope variable reference using vars.inScope format, resolving the correct scope
     * from context variables. For env-scoped variables (e.g., "active user"), uses "env" scope.
     * For dot-notation paths, produces chained .get() calls:
     * vars.inScope("env").get("active user").get("Name")
     *
     * @param variableName     The variable name (may include dot notation for subfields)
     * @param contextVariables The list of context variables for scope resolution
     * @return The scope variable reference with correct scope
     */
    public static String getScopeVariable(String variableName, List<AIContextVariable> contextVariables) {
        if (variableName == null) {
            return null;
        }

        String scope = resolveScope(variableName, contextVariables);
        return buildScopeExpression(scope, variableName);
    }

    /**
     * Resolves the variable scope from context variables.
     * Returns the scope string (e.g., "env" for environment-scoped variables like "active user",
     * "current" for regular step-level variables).
     *
     * @param variableName     The variable name (may include dot notation for subfields)
     * @param contextVariables The list of context variables for scope resolution
     * @return The scope string ("current" by default, "env" for env-scoped variables)
     */
    public static String resolveScope(String variableName, List<AIContextVariable> contextVariables) {
        if (variableName == null || contextVariables == null) {
            return "current";
        }
        // Extract base variable name (before any dot) to look up scope
        String baseName = variableName.contains(".") ? variableName.substring(0, variableName.indexOf('.')) : variableName;
        for (AIContextVariable cv : contextVariables) {
            if (baseName.equals(cv.getName()) && cv.getScope() != null && !cv.getScope().isEmpty()) {
                return cv.getScope();
            }
        }
        return "current";
    }

    /**
     * Builds a vars.inScope expression with chained .get() calls for dot-notation paths.
     * "active user.Name" with scope "env" → vars.inScope("env").get("active user").get("Name")
     * "text1" with scope "current" → vars.inScope("current").get("text1")
     */
    private static String buildScopeExpression(String scope, String variableName) {
        StringBuilder sb = new StringBuilder("vars.inScope(\"").append(scope).append("\")");
        if (variableName.contains(".")) {
            String[] parts = variableName.split("\\.");
            for (String part : parts) {
                sb.append(".get(\"").append(part).append("\")");
            }
        } else {
            sb.append(".get(\"").append(variableName).append("\")");
        }
        return sb.toString();
    }

    /**
     * Resolves a variable name to its full dot-notation path by searching context variable subfields.
     * If the variable exists at the top level, returns it as-is.
     * If not found at top level, searches through MultiField/Entity subfields to find the full path.
     * This handles the case where the LLM returns just the leaf name (e.g., "customer_order")
     * instead of the full path (e.g., "Customer details.customer_order").
     *
     * @param variableName     The variable name from LLM (may be leaf-only)
     * @param contextVariables The list of context variables
     * @return The full dot-notation path, or the original name if not found
     */
    public static String resolveFullVariablePath(String variableName, List<AIContextVariable> contextVariables) {
        if (variableName == null || contextVariables == null || variableName.contains(".")) {
            return variableName; // Already has a dot path or can't resolve
        }

        // Pass 1: Check if it exists at root level (exact case match)
        for (AIContextVariable cv : contextVariables) {
            if (variableName.equals(cv.getName())) {
                return variableName; // Found at root level
            }
        }

        // Pass 2: Search subfields (exact case match)
        for (AIContextVariable cv : contextVariables) {
            if (cv.getSubAIContextVariables() != null && !cv.getSubAIContextVariables().isEmpty()) {
                String fullPath = findInSubfields(variableName, cv.getName(), cv.getSubAIContextVariables(), false);
                if (fullPath != null) {
                    LOGGER.info("Resolved subfield variable '{}' to full path: '{}'", variableName, fullPath);
                    return fullPath;
                }
            }
        }

        // Pass 3: Case-insensitive fallback - check root level
        for (AIContextVariable cv : contextVariables) {
            if (variableName.equalsIgnoreCase(cv.getName())) {
                LOGGER.info("Resolved variable '{}' to '{}' (case-insensitive match at root)", variableName, cv.getName());
                return cv.getName();
            }
        }

        // Pass 4: Case-insensitive fallback - search subfields
        for (AIContextVariable cv : contextVariables) {
            if (cv.getSubAIContextVariables() != null && !cv.getSubAIContextVariables().isEmpty()) {
                String fullPath = findInSubfields(variableName, cv.getName(), cv.getSubAIContextVariables(), true);
                if (fullPath != null) {
                    LOGGER.info("Resolved subfield variable '{}' to full path: '{}' (case-insensitive)", variableName, fullPath);
                    return fullPath;
                }
            }
        }

        LOGGER.warn("Variable '{}' not found in context variables (neither top-level nor subfield)", variableName);
        return variableName; // Not found anywhere, return as-is
    }

    /**
     * Checks if a variable name exists in the context variables (top-level or subfield).
     *
     * @param variableName     The variable name to check
     * @param contextVariables The list of context variables
     * @return true if the variable exists, false otherwise
     */
    public static boolean variableExistsInContext(String variableName, List<AIContextVariable> contextVariables) {
        if (variableName == null || contextVariables == null) {
            return false;
        }

        // For dot-notation paths, check if the root exists
        String baseName = variableName.contains(".") ? variableName.substring(0, variableName.indexOf('.')) : variableName;

        // Check top-level (case-insensitive)
        for (AIContextVariable cv : contextVariables) {
            if (baseName.equalsIgnoreCase(cv.getName())) {
                return true;
            }
        }

        // If no dot path, also search subfields
        if (!variableName.contains(".")) {
            for (AIContextVariable cv : contextVariables) {
                if (cv.getSubAIContextVariables() != null && !cv.getSubAIContextVariables().isEmpty()) {
                    if (findInSubfields(variableName, cv.getName(), cv.getSubAIContextVariables(), true) != null) {
                        return true;
                    }
                }
            }
        }

        return false;
    }

    /**
     * Recursively searches subfields for a variable name and returns the full dot-notation path.
     *
     * @param target         The variable name to find
     * @param parentPath     The current parent path being built
     * @param subVars        The subfields to search
     * @param ignoreCase     Whether to use case-insensitive matching
     * @return The full dot-notation path if found, null otherwise
     */
    private static String findInSubfields(String target, String parentPath, List<AIContextVariable> subVars, boolean ignoreCase) {
        for (AIContextVariable sv : subVars) {
            String currentPath = parentPath + "." + sv.getName();
            boolean matches = ignoreCase ? target.equalsIgnoreCase(sv.getName()) : target.equals(sv.getName());
            if (matches) {
                return currentPath;
            }
            if (sv.getSubAIContextVariables() != null && !sv.getSubAIContextVariables().isEmpty()) {
                String found = findInSubfields(target, currentPath, sv.getSubAIContextVariables(), ignoreCase);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    /**
     * Gets the info type category for a field type.
     *
     * @param fieldType The field type
     * @return The info type category (Simple, Complex, List, Entity)
     */
    public static String getInfoType(String fieldType) {
        if (fieldType == null) {
            return null;
        }
        if (fieldType.equalsIgnoreCase("Address") ||
                fieldType.equalsIgnoreCase("DateRange") ||
                fieldType.equalsIgnoreCase("DateTimeRange") ||
                fieldType.equalsIgnoreCase("Location")) {
            return "Complex";
        } else if (fieldType.equalsIgnoreCase("List")) {
            return "List";
        } else if (fieldType.equalsIgnoreCase("MultiField")) {
            return "Complex";
        } else if (fieldType.equalsIgnoreCase("Entity")) {
            return "Entity";
        } else {
            return "Simple";
        }
    }

    /**
     * Checks if a field type needs quotes when using Constant language.
     *
     * @param fieldType The field type
     * @return true if the field type needs quotes
     */
    public static boolean needsQuotesForConstant(String fieldType) {
        if (fieldType == null) {
            return false;
        }

        // String-based field types that need quotes when using Constant language
        return fieldType.equalsIgnoreCase("Person") ||
                fieldType.equalsIgnoreCase("Email") ||
                fieldType.equalsIgnoreCase("ProperNoun") ||
                fieldType.equalsIgnoreCase("Identifier") ||
                fieldType.equalsIgnoreCase("Street") ||
                fieldType.equalsIgnoreCase("Street2") ||
                fieldType.equalsIgnoreCase("City") ||
                fieldType.equalsIgnoreCase("State") ||
                fieldType.equalsIgnoreCase("PostalCode") ||
                fieldType.equalsIgnoreCase("Country") ||
                fieldType.equalsIgnoreCase("PickOne"); // PickOne values need quotes
    }

    /**
     * Finds a context variable by name.
     *
     * @param contextVariables The list of context variables
     * @param name             The name to search for
     * @return The matching context variable or null
     */
    public static AIContextVariable findContextVariable(List<AIContextVariable> contextVariables, String name) {
        if (contextVariables == null || name == null) {
            return null;
        }

        for (AIContextVariable var : contextVariables) {
            if (name.equals(var.getName())) {
                return var;
            }
        }

        return null;
    }

    /**
     * Extracts options array from infoItem for PickOne/PickList/Checkboxes fields.
     * Delegates to FieldAttributesBuilder.
     */
    public static List<String> extractOptionsFromInfoItem(Map<String, Object> infoItem) {
        return FieldAttributesBuilder.extractOptionsFromInfoItem(infoItem);
    }

    /**
     * Determines if a field type is a complex field type (Address, DateRange, DateTimeRange, Location).
     * Complex fields have subfields that need special handling.
     *
     * @param fieldType The field type to check
     * @return true if the field type is a complex field type
     */
    public static boolean isComplexFieldType(String fieldType) {
        return fieldType != null && (
                fieldType.equalsIgnoreCase("Address") ||
                        fieldType.equalsIgnoreCase("DateRange") ||
                        fieldType.equalsIgnoreCase("DateTimeRange") ||
                        fieldType.equalsIgnoreCase("Location")
        );
    }

    /**
     * Get the yieldValue for a complex field type.
     *
     * @param type The complex field type
     * @return The appropriate yieldValue string
     */
    public static String getComplexFieldYieldValue(String type) {
        if (type == null) {
            return "com.krista.net.model.fieldschemas.Address";
        }
        switch (type.toLowerCase()) {
            case "address":
                return "com.krista.net.model.fieldschemas.Address";
            case "daterange":
                return "com.krista.net.model.fieldschemas.DateRange";
            case "datetimerange":
                return "com.krista.net.model.fieldschemas.DateTimeRange";
            case "location":
                return "com.krista.net.model.fieldschemas.Location";
            default:
                return "com.krista.net.model.fieldschemas." + type;
        }
    }

    /**
     * Normalizes position value from LLM response to expected format.
     * LLM may return "FIXED", "END", "BEGINNING" etc. but system expects "Beginning", "End", "Fixed".
     * When position is "FIXED" with index 0, converts to "Beginning" for first element.
     * Default position is "Beginning" when not specified by user.
     *
     * @param position The position from LLM response
     * @param index    The index value (0-based from LLM)
     * @return Normalized position string
     */
    public static String normalizePosition(String position, int index) {
        if (position == null) {
            return "Beginning";  // Changed default from "End" to "Beginning"
        }

        String normalizedPosition = position.trim().toUpperCase();

        // When FIXED with index 0, use "Beginning" for first element
        if ("FIXED".equals(normalizedPosition) && index == 0) {
            return "Beginning";
        }

        // Map to expected values
        switch (normalizedPosition) {
            case "FIXED":
                return "Fixed";
            case "END":
                return "End";
            case "BEGINNING":
                return "Beginning";
            default:
                return StringUtils.capitalize(position.toLowerCase());
        }
    }

    /**
     * Builds standard field structure with attributes and options.
     * Delegates to FieldAttributesBuilder.
     */
    public static void buildStandardField(com.fasterxml.jackson.databind.node.ObjectNode fieldNode, Map<String, Object> infoItem, String fieldType) {
        FieldAttributesBuilder.buildStandardField(fieldNode, infoItem, fieldType);
    }

    /**
     * Adds options array to attributes node for PickOne/PickList/Checkboxes fields.
     * Delegates to FieldAttributesBuilder.
     */
    public static void addPickOptionsToAttributes(com.fasterxml.jackson.databind.node.ObjectNode attributesNode, Map<String, Object> fieldDef) {
        FieldAttributesBuilder.addPickOptionsToAttributes(attributesNode, fieldDef);
    }

    /**
     * Gets the required value from an info item.
     * Delegates to FieldOptionsBuilder.
     */
    public static boolean getRequiredValue(Map<String, Object> infoItem) {
        return FieldOptionsBuilder.getRequiredValue(infoItem);
    }

    /**
     * Determines if a value should be formatted as a list expression based on field name and value patterns.
     *
     * @param value     The value to check
     * @param fieldName The field name
     * @param type      The field type
     * @return true if the value should be formatted as a list
     */
    public static boolean shouldFormatAsList(String value, String fieldName, String type) {
        if (value == null || fieldName == null) {
            return false;
        }

        // Check if the field name suggests it's a list field based on common patterns
        String lowerFieldName = fieldName.toLowerCase();
        boolean hasListIndicator = lowerFieldName.contains("fruits") ||
                lowerFieldName.contains("list") ||
                lowerFieldName.contains("items") ||
                lowerFieldName.contains("fav") ||
                lowerFieldName.endsWith("fruits") ||
                (lowerFieldName.contains(".") && lowerFieldName.substring(lowerFieldName.lastIndexOf(".") + 1).contains("fruits"));

        // Check if the value pattern suggests it's a list
        boolean hasCommaValues = value.contains(",");
        boolean isJsonArray = value.startsWith("[") && value.endsWith("]");

        // Additional check: if value looks like a simple list pattern (a, b, c)
        boolean looksLikeSimpleList = hasCommaValues && value.matches("^[a-zA-Z0-9\\s,]+$") && !value.contains("@");

        return (hasCommaValues || isJsonArray) && (hasListIndicator || looksLikeSimpleList);
    }

    /**
     * Adds standard field options (required and nlpHints) to a field node.
     * Delegates to FieldOptionsBuilder.
     */
    public static void addFieldOptions(com.fasterxml.jackson.databind.node.ObjectNode fieldNode, boolean requiredValue) {
        FieldOptionsBuilder.addFieldOptions(fieldNode, requiredValue);
    }

    /**
     * Adds standard field options with required=true (default).
     * Delegates to FieldOptionsBuilder.
     */
    public static void addFieldOptions(com.fasterxml.jackson.databind.node.ObjectNode fieldNode) {
        FieldOptionsBuilder.addFieldOptions(fieldNode);
    }

    /**
     * Adds standard field options (required, nlpHints, and optionally defaultValue) to a field node.
     * Delegates to FieldOptionsBuilder.
     */
    public static void addFieldOptions(com.fasterxml.jackson.databind.node.ObjectNode fieldNode, boolean requiredValue, Map<String, Object> infoItem) {
        FieldOptionsBuilder.addFieldOptions(fieldNode, requiredValue, infoItem);
    }

    /**
     * Extracts field definitions from AIContextVariable's subAIContextVariables.
     * Delegates to EntityMetadataBuilder.
     */
    public static List<Map<String, Object>> extractFieldDefinitionsFromSubVariables(AIContextVariable contextVar) {
        return EntityMetadataBuilder.extractFieldDefinitionsFromSubVariables(contextVar);
    }

    /**
     * Extracts entity metadata list from optionsSettings.
     * Delegates to EntityMetadataBuilder.
     */
    public static List<Map<String, Object>> extractWorkspaceEntitiesMetaData(Map<String, Object> optionsSettings) {
        return EntityMetadataBuilder.extractWorkspaceEntitiesMetaData(optionsSettings);
    }

    /**
     * Builds entityTypeDomain and registry structures within an attributes node.
     * Delegates to EntityMetadataBuilder.
     */
    public static void buildEntityTypeDomainAndRegistry(ObjectNode attributesNode, Map<String, Object> entityMetadata, boolean includeStoreInvokerId) {
        EntityMetadataBuilder.buildEntityTypeDomainAndRegistry(attributesNode, entityMetadata, includeStoreInvokerId);
    }
}

