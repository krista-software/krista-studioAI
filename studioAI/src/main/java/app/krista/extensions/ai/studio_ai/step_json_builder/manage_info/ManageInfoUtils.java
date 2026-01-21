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
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.Constants.WORKSPACE_ENTITIES_METADATA;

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
     *
     * @param variableName The variable name
     * @return The scope variable reference
     */
    public static String getScopeVariable(String variableName) {
        if (variableName == null) {
            return null;
        }
        return "vars.inScope(\"current\").get(\"" + variableName + "\")";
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
     *
     * @param infoItem The infoItem containing field data
     * @return List of available options, or empty list if not found
     */
    @SuppressWarnings("unchecked")
    public static List<String> extractOptionsFromInfoItem(Map<String, Object> infoItem) {
        if (infoItem == null) {
            return new ArrayList<>();
        }
        Object optionsObj = infoItem.get("options");
        if (optionsObj instanceof List) {
            return (List<String>) optionsObj;
        }
        return new ArrayList<>();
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
     *
     * @param position The position from LLM response
     * @param index    The index value (0-based from LLM)
     * @return Normalized position string
     */
    public static String normalizePosition(String position, int index) {
        if (position == null) {
            return "End";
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
     * Builds standard field structure with default options.
     * Convenience method that calls buildStandardField with null infoItem and fieldType.
     *
     * @param fieldNode The field JSON node to build
     */
    public static void buildStandardField(com.fasterxml.jackson.databind.node.ObjectNode fieldNode) {
        buildStandardField(fieldNode, null, null);
    }

    /**
     * Builds standard field structure with attributes and options.
     * For PickOne, PickList, and Checkboxes fields, adds the options array to attributes.
     *
     * @param fieldNode The field JSON node to build
     * @param infoItem  The infoItem containing field data (may contain options for PickOne/PickList)
     * @param fieldType The field type (PickOne, PickList, Checkboxes, etc.)
     */
    @SuppressWarnings("unchecked")
    public static void buildStandardField(com.fasterxml.jackson.databind.node.ObjectNode fieldNode, Map<String, Object> infoItem, String fieldType) {
        // Add field attributes for PickOne/PickList/Checkboxes with options
        if (fieldType != null && infoItem != null &&
                (fieldType.equalsIgnoreCase("PickOne") ||
                        fieldType.equalsIgnoreCase("PickList") ||
                        fieldType.equalsIgnoreCase("Checkboxes"))) {

            // Extract options from infoItem
            Object optionsObj = infoItem.get("options");
            if (optionsObj instanceof java.util.List) {
                java.util.List<String> optionsList = (java.util.List<String>) optionsObj;
                if (!optionsList.isEmpty()) {
                    com.fasterxml.jackson.databind.node.ObjectNode attributesNode = fieldNode.putObject("attributes");
                    com.fasterxml.jackson.databind.node.ArrayNode optionsArray = attributesNode.putArray("options");
                    for (String option : optionsList) {
                        optionsArray.add(option);
                    }
                    LOGGER.debug("Added {} options to {} field attributes", optionsList.size(), fieldType);
                }
            }
        }

        // Add field options (required, nlpHints) - standard for all fields
        // Extract required value from infoItem, default to true
        boolean requiredValue = getRequiredValue(infoItem);
        addFieldOptions(fieldNode, requiredValue);
    }

    /**
     * Adds options array to attributes node for PickOne/PickList/Checkboxes fields.
     * Extracts options from the field definition and adds them to the attributes.options array.
     *
     * @param attributesNode The attributes JSON node to add options to
     * @param fieldDef       The field definition containing the options array
     */
    @SuppressWarnings("unchecked")
    public static void addPickOptionsToAttributes(com.fasterxml.jackson.databind.node.ObjectNode attributesNode, Map<String, Object> fieldDef) {
        if (fieldDef == null || attributesNode == null) {
            return;
        }
        Object optionsObj = fieldDef.get("options");
        if (optionsObj instanceof List<?> optionsList) {
            if (!optionsList.isEmpty()) {
                com.fasterxml.jackson.databind.node.ArrayNode optionsArray = attributesNode.putArray("options");
                for (Object option : optionsList) {
                    if (option instanceof String) {
                        optionsArray.add((String) option);
                    } else if (option instanceof Map) {
                        // Handle options in format: {"text": "Option1"}
                        Map<String, Object> optionMap = (Map<String, Object>) option;
                        Object textValue = optionMap.get("text");
                        if (textValue instanceof String) {
                            optionsArray.add((String) textValue);
                        }
                    }
                }
                LOGGER.debug("Added {} options to field attributes", optionsList.size());
            }
        }
    }

    /**
     * Gets the required value from an info item.
     * Defaults to true if not specified or if the value is not a valid boolean.
     *
     * @param infoItem The info item map
     * @return true if required (default), false only if explicitly set to false
     */
    public static boolean getRequiredValue(Map<String, Object> infoItem) {
        if (infoItem == null) {
            return true; // Default to required
        }
        Object requiredObj = infoItem.get("required");
        if (requiredObj == null) {
            return true; // Default to required if not specified
        }
        if (requiredObj instanceof Boolean) {
            return (Boolean) requiredObj;
        }
        if (requiredObj instanceof String) {
            return !("false".equalsIgnoreCase((String) requiredObj));
        }
        return true; // Default to required for any other type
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
     * This is a common pattern used throughout the codebase for building field structures.
     *
     * @param fieldNode     The field node to add options to
     * @param requiredValue The value for the required field (true/false)
     */
    public static void addFieldOptions(com.fasterxml.jackson.databind.node.ObjectNode fieldNode, boolean requiredValue) {
        com.fasterxml.jackson.databind.node.ObjectNode optionsNode = fieldNode.putObject("options");
        com.fasterxml.jackson.databind.node.ObjectNode requiredNode = optionsNode.putObject("required");
        requiredNode.put("fieldType", "Boolean");
        requiredNode.put("value", requiredValue);

        com.fasterxml.jackson.databind.node.ObjectNode nlpHintsNode = optionsNode.putObject("nlpHints");
        nlpHintsNode.put("fieldType", "TypedValue[]");
        nlpHintsNode.putArray("value");
    }

    /**
     * Adds standard field options with required=true (default).
     * Convenience overload for the common case.
     *
     * @param fieldNode The field node to add options to
     */
    public static void addFieldOptions(com.fasterxml.jackson.databind.node.ObjectNode fieldNode) {
        addFieldOptions(fieldNode, true);
    }

    /**
     * Extracts field definitions from AIContextVariable's subAIContextVariables.
     * Converts subAIContextVariables into a list of field definition maps with name and fieldType.
     *
     * <p>This is a common pattern used when extracting entity fields or MultiField subfields
     * from context variables.</p>
     *
     * <p>Output structure:</p>
     * <pre>
     * [
     *   {"name": "fieldName1", "fieldType": "Text"},
     *   {"name": "fieldName2", "fieldType": "Number"}
     * ]
     * </pre>
     *
     * @param contextVar The AIContextVariable containing subAIContextVariables
     * @return List of field definition maps, or empty list if no subfields
     */
    public static List<Map<String, Object>> extractFieldDefinitionsFromSubVariables(AIContextVariable contextVar) {
        List<Map<String, Object>> fields = new ArrayList<>();

        if (contextVar == null) {
            return fields;
        }

        if (contextVar.getSubAIContextVariables() != null && !contextVar.getSubAIContextVariables().isEmpty()) {
            for (AIContextVariable subVar : contextVar.getSubAIContextVariables()) {
                Map<String, Object> fieldDef = new HashMap<>();
                fieldDef.put("name", subVar.getName());
                fieldDef.put("fieldType", subVar.getFieldType());
                fields.add(fieldDef);
            }
        }

        return fields;
    }

    /**
     * Extracts workspaceEntitiesMetaData list from optionsSettings.
     * This is a common pattern used when accessing entity metadata from optionsSettings.
     *
     * @param optionsSettings The optionsSettings map containing workspaceEntitiesMetaData
     * @return List of entity metadata maps, or null if not found or empty
     */
    @SuppressWarnings("unchecked")
    public static List<Map<String, Object>> extractWorkspaceEntitiesMetaData(Map<String, Object> optionsSettings) {
        if (optionsSettings == null) {
            return null;
        }

        Object metadataObj = optionsSettings.get(WORKSPACE_ENTITIES_METADATA);
        if (metadataObj == null) {
            return null;
        }

        List<Map<String, Object>> entities = (List<Map<String, Object>>) metadataObj;
        if (entities == null || entities.isEmpty()) {
            return null;
        }

        return entities;
    }
}

