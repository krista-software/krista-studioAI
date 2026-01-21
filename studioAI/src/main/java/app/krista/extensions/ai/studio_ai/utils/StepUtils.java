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

package app.krista.extensions.ai.studio_ai.utils;

import app.krista.extensions.ai.studio_ai.constants.Constants;
import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import com.fasterxml.jackson.core.type.TypeReference;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static app.krista.extensions.ai.studio_ai.constants.KristaFieldTypeMap.KRISTA_FIELD_MAP;

public class StepUtils {

    private StepUtils() {
    }


    /**
     * Prepares a response map containing the generated title, description, and icon URL.
     *
     * @param title       The generated title for the response.
     * @param description The generated description for the response.
     * @param iconUrl     The generated icon URL for the response.
     * @return A map containing the generated title, description, and icon URL.
     */
    public static Map<String, Object> prepareResponse(String title, String description, String iconUrl) {
        Map<String, Object> response = new HashMap<>();
        if (title != null) {
            response.put("Generated Title", title);
        }
        if (description != null) {
            response.put("Generated Description", description);
        }
        if (iconUrl != null) {
            response.put("Generated Icon URL", iconUrl);
        }
        return response;
    }

    /**
     * Builds a list of context variables of conversation from the extracted context map.
     *
     * @param extractedContext A map containing the extracted context with keys and values.
     * @return A list of context variables.
     */
    public static List<AIContextVariable> buildContextVariables(Map<String, String> extractedContext) {
        List<AIContextVariable> variables = new ArrayList<>();
        extractedContext.forEach((key, value) -> {
            String logicalName = value.substring(value.lastIndexOf('.') + 1);
            variables.add(new AIContextVariable(key, logicalName, "Current", Map.of(), new ArrayList<>()));
        });
        variables.addAll(getEnvVariables());
        return variables;
    }

    private static List<AIContextVariable> getEnvVariables() {
        String json = "[ { \"name\": \"conversation initiator\", \"type\": \"Account\", \"scope\": \"env\", \"subContextVariables\": [ { \"name\": \"AccountId\", \"type\": \"Text\", \"scope\": \"env\", \"subContextVariables\": [] }, { \"name\": \"Email\", \"type\": \"Email\", \"scope\": \"env\", \"subContextVariables\": [] }, { \"name\": \"Manager\", \"type\": \"Account\", \"scope\": \"env\", \"subContextVariables\": [ { \"name\": \"AccountId\", \"type\": \"Text\", \"scope\": \"env\", \"subContextVariables\": [] }, { \"name\": \"Email\", \"type\": \"Email\", \"scope\": \"env\", \"subContextVariables\": [] }, { \"name\": \"Manager\", \"type\": \"Account\", \"scope\": \"env\", \"subContextVariables\": [] }, { \"name\": \"Name\", \"type\": \"Text\", \"scope\": \"env\", \"subContextVariables\": [] } ] }, { \"name\": \"Name\", \"type\": \"Text\", \"scope\": \"env\", \"subContextVariables\": [] } ] }, { \"name\": \"active user\", \"type\": \"Account\", \"scope\": \"env\", \"subContextVariables\": [ { \"name\": \"AccountId\", \"type\": \"Text\", \"scope\": \"env\", \"subContextVariables\": [] }, { \"name\": \"Email\", \"type\": \"Email\", \"scope\": \"env\", \"subContextVariables\": [] }, { \"name\": \"Manager\", \"type\": \"Account\", \"scope\": \"env\", \"subContextVariables\": [ { \"name\": \"AccountId\", \"type\": \"Text\", \"scope\": \"env\", \"subContextVariables\": [] }, { \"name\": \"Email\", \"type\": \"Email\", \"scope\": \"env\", \"subContextVariables\": [] }, { \"name\": \"Manager\", \"type\": \"Account\", \"scope\": \"env\", \"subContextVariables\": [] }, { \"name\": \"Name\", \"type\": \"Text\", \"scope\": \"env\", \"subContextVariables\": [] } ] }, { \"name\": \"Name\", \"type\": \"Text\", \"scope\": \"env\", \"subContextVariables\": [] } ] }, { \"name\": \"conversation title\", \"type\": \"Text\", \"scope\": \"env\", \"subContextVariables\": [] }, { \"name\": \"on behalf of\", \"type\": \"Text\", \"scope\": \"env\", \"subContextVariables\": [] }, { \"name\": \"conversation mode\", \"type\": \"Text\", \"scope\": \"env\", \"subContextVariables\": [] } ]";
        try {
            return Constants.OBJECT_MAPPER.readValue(json, new TypeReference<>() {
            });
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    /**
     * Finds placeholders enclosed in <<krista variable>> tags, matches them with
     * context variables or predefined mappings, and replaces them with the appropriate
     * Krista field templates.
     *
     * @param message          The input message containing placeholders.
     * @param contextVariables List of available {@link AIContextVariable} objects.
     * @return The processed message with placeholders replaced.
     */
    public static String processMessage(String message, List<AIContextVariable> contextVariables) {
        Pattern pattern = Pattern.compile("<<krista variable>>([^<]*)<</krista variable>>");
        Matcher matcher = pattern.matcher(message);
        StringBuilder result = new StringBuilder();

        while (matcher.find()) {
            String variableName = matcher.group(1).trim();
            String replacement = findValue(variableName, contextVariables);
            replacement = Matcher.quoteReplacement(replacement);
            matcher.appendReplacement(result, replacement);
        }
        matcher.appendTail(result);
        return result.toString();
    }

    /**
     * Finds the corresponding value for a given key from either the provided context variables
     * or predefined Krista variable mappings. If no match is found, returns the key as is.
     *
     * @param key              The name of the variable to find.
     * @param contextVariables A list of context variables that may contain the key.
     * @return A string representing the Krista field expression or the original key if not found.
     */
    private static String findValue(String key, List<AIContextVariable> contextVariables) {
        if (contextVariables != null && key != null) {
            List<String> fieldNames = Arrays.asList(key.split("\\."));
            for (AIContextVariable variable : contextVariables) {
                if (variable.getName().equalsIgnoreCase(fieldNames.getFirst())) {
                    AIContextVariable currentVariable = variable;

                    for (int i = 1; i < fieldNames.size(); i++) {
                        String currentField = fieldNames.get(i);
                        if (currentVariable.getSubAIContextVariables() != null) {
                            Optional<AIContextVariable> subField = currentVariable.getSubAIContextVariables().stream()
                                    .filter(sub -> sub.getName().equalsIgnoreCase(currentField))
                                    .findFirst();
                            if (subField.isPresent()) {
                                currentVariable = subField.get();
                            } else {
                                return key;
                            }
                        } else {
                            return key;
                        }
                    }
                    Map<String, AIContextVariable> contextVariableMap = getContextVariableMap(contextVariables, key);
                    return getSubVarsExpression(fieldNames.subList(0, fieldNames.size() - 1), currentVariable, contextVariableMap);
                }
            }
        }
        return key;
    }

    /**
     * Generates a Krista field expression for a given sub-variable within a scope.
     *
     * @param fieldNames         A list of field names in the variable hierarchy.
     * @param subVariable        The sub-variable for which to generate the expression.
     * @param contextVariableMap A map of available context variables.
     * @return A formatted Krista field expression string.
     */
    private static String getSubVarsExpression(List<String> fieldNames, AIContextVariable subVariable, Map<String, AIContextVariable> contextVariableMap) {
        if (subVariable == null) {
            return "";
        }

        String effectiveScope = (subVariable.getScope() == null || subVariable.getScope().isBlank()) ? "current" : subVariable.getScope();
        StringBuilder expression = new StringBuilder("vars.inScope(\\\"" + effectiveScope + "\\\")");
        if (fieldNames != null && !fieldNames.isEmpty()) {
            fieldNames.forEach(field -> {
                AIContextVariable variable = getContextVariableByName(contextVariableMap, field);
                if (variable != null) {
                    expression.append(".get(\\\"").append(variable.getName()).append("\\\")");
                }
            });
        }
        expression.append(".get(\\\"").append(subVariable.getName()).append("\\\")");
        return "<krista-field ref=\"" + expression + "\" name=\"" + subVariable.getName() + "\" fieldtype=\""
                + KRISTA_FIELD_MAP.get(subVariable.getFieldType()) + "\" attributes=\"{}\"></krista-field>";
    }

    /**
     * Retrieves a context variable by name from a given map, ignoring case.
     *
     * @param contextVariableMap A map of context variables.
     * @param field              The variable name to retrieve.
     * @return The matching {@link AIContextVariable} or null if not found.
     */
    public static AIContextVariable getContextVariableByName(Map<String, AIContextVariable> contextVariableMap, String field) {
        return contextVariableMap.entrySet()
                .stream()
                .filter(entry -> entry.getKey().equalsIgnoreCase(field))
                .map(Map.Entry::getValue)
                .findFirst()
                .orElse(null);
    }


    /**
     * Creates a hierarchical map of context variables based on a given variable name.
     *
     * @param variables    A list of available context variables.
     * @param variableName The variable name for which to create a context map.
     * @return A map of hierarchical {@link AIContextVariable} objects.
     */
    public static Map<String, AIContextVariable> getContextVariableMap(List<AIContextVariable> variables, String variableName) {
        if (variables == null || variables.isEmpty() || variableName == null || variableName.isBlank()) {
            return Collections.emptyMap();
        }
        List<String> fieldNames = Arrays.asList(variableName.split("\\."));
        AIContextVariable currentVariable = findVariableByName(variables, fieldNames.getFirst());

        if (currentVariable == null) return Collections.emptyMap();

        Map<String, AIContextVariable> result = new HashMap<>();
        result.put(currentVariable.getName(), currentVariable);

        for (int i = 1; i < fieldNames.size(); i++) {
            if (currentVariable.getSubAIContextVariables() != null) {
                currentVariable = findVariableByName(currentVariable.getSubAIContextVariables(), fieldNames.get(i));
                if (currentVariable == null) break;
                result.put(currentVariable.getName(), currentVariable);
            } else {
                return result;
            }
        }
        return result;
    }

    /**
     * Finds a variable by name in a given list, ignoring case.
     *
     * @param variables The list of available context variables.
     * @param name      The variable name to search for.
     * @return The matching {@link AIContextVariable} or null if not found.
     */
    public static AIContextVariable findVariableByName(List<AIContextVariable> variables, String name) {
        if (variables == null) return null;
        return variables.stream()
                .filter(variable -> variable.getName().equalsIgnoreCase(name))
                .findFirst()
                .orElse(null);
    }

    /**
     * Checks if a given context variable is present in the list.
     *
     * @param variables    The list of available context variables.
     * @param variableName The variable name to check.
     * @return True if the variable is found, otherwise false.
     */
    public static boolean isContextVariablePresent(List<AIContextVariable> variables, String variableName) {
        if (variables == null || variables.isEmpty() || variableName == null || variableName.isBlank()) {
            return false;
        }
        List<String> fieldNames = Arrays.asList(variableName.split("\\."));
        AIContextVariable currentVariable = findVariableByName(variables, fieldNames.getFirst());

        if (currentVariable == null) return false;

        for (int i = 1; i < fieldNames.size(); i++) {
            if (currentVariable.getSubAIContextVariables() == null) return false;
            currentVariable = findVariableByName(currentVariable.getSubAIContextVariables(), fieldNames.get(i));
            if (currentVariable == null) return false;
        }
        return true;
    }

    /**
     * Finds a variable in the context variables list by name.
     * Supports both simple names and scoped names (e.g., "current.variableName").
     *
     * @param variableName     The variable name to find (can be nested like "StudentMultiField.student")
     * @param contextVariables List of context variables
     * @return The matching AIContextVariable, or null if not found
     */
    public static AIContextVariable findVariableInContext(String variableName, List<AIContextVariable> contextVariables) {
        if (variableName == null || contextVariables == null) {
            return null;
        }

        // Remove scope prefix if present (e.g., "current.StudentMultiField.student" -> "StudentMultiField.student")
        String pathWithoutScope = variableName;
        if (variableName.startsWith("current.") || variableName.startsWith("env.")) {
            pathWithoutScope = variableName.substring(variableName.indexOf('.') + 1);
        }

        // Split the path into parts (e.g., "StudentMultiField.student" -> ["StudentMultiField", "student"])
        String[] pathParts = pathWithoutScope.split("\\.");

        // Start with top-level context variables
        List<AIContextVariable> currentLevel = contextVariables;
        AIContextVariable result = null;

        // Navigate through each part of the path
        for (String part : pathParts) {
            result = null;
            for (AIContextVariable var : currentLevel) {
                if (part.equals(var.getName())) {
                    result = var;
                    break;
                }
            }

            if (result == null) {
                // Path not found
                return null;
            }

            // Move to the next level (subAIContextVariables)
            if (result.getSubAIContextVariables() != null && !result.getSubAIContextVariables().isEmpty()) {
                currentLevel = result.getSubAIContextVariables();
            }
        }

        return result;
    }

    /**
     * Helper method to safely get boolean value from map with default.
     *
     * @param map          The map to get value from
     * @param key          The key to look up
     * @param defaultValue The default value if key not found or value is null
     * @return The boolean value
     */
    public static boolean getBooleanValue(Map<String, Object> map, String key, boolean defaultValue) {
        Object value = map.get(key);
        if (value == null) {
            return defaultValue;
        }
        if (value instanceof Boolean) {
            return (Boolean) value;
        }
        // Handle string representations
        String strValue = value.toString().toLowerCase();
        return "true".equals(strValue) || "1".equals(strValue);
    }

}

