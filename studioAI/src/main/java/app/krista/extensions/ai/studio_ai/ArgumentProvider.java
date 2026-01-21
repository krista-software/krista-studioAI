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

package app.krista.extensions.ai.studio_ai;

import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;

import java.util.*;

import static app.krista.extensions.ai.studio_ai.constants.Constants.*;
import static app.krista.extensions.ai.studio_ai.constants.KristaFieldTypeMap.YIELD_MAP;
import static app.krista.extensions.ai.studio_ai.utils.StepUtils.getContextVariableMap;

public class ArgumentProvider {

    private ArgumentProvider() {
    }

    /**
     * Retrieves a structured variable map based on the provided name and context variables.
     *
     * @param argLabel         A label for the argument.
     * @param name             The name of the variable, potentially containing dot-separated subfields.
     * @param contextVariables A list of {@link AIContextVariable} objects to map fields.
     * @return A map containing variable details, including type, value type, label, scope, and hierarchy.
     * @throws IllegalArgumentException If no matching context variables are found or the last field is missing.
     */
    public static Map<String, Object> getVariable(String argLabel, String name, List<AIContextVariable> contextVariables) {
        Map<String, AIContextVariable> contextVariableMap = getContextVariableMap(contextVariables, name);
        List<String> fieldNames = Arrays.asList(name.split("\\."));

        if (contextVariableMap.isEmpty()) {
            throw new IllegalArgumentException("No matching context variables found for name: " + name);
        }

        String lastField = fieldNames.getLast();
        AIContextVariable lastVariable = contextVariableMap.get(lastField);

        if (lastVariable == null) {
            throw new IllegalArgumentException("No variable found for the last field: " + lastField);
        }
        String lastValueType = extractSimpleType(YIELD_MAP.getOrDefault(lastVariable.getFieldType(), "Text"));
        Map<String, Object> part = buildPartHierarchy(fieldNames, contextVariableMap);
        return Map.of(
                TYPE, "Variable",
                VALUE_TYPE, lastValueType,
                ARG_LABEL, argLabel,
                SCOPE, "current",
                PART, part
        );
    }

    /**
     * Builds a hierarchical map from a list of field names using their corresponding context variables.
     *
     * @param fieldNames         List of field names defining the hierarchy.
     * @param contextVariableMap Map of field names to {@link AIContextVariable} objects.
     * @return A nested {@code Map<String, Object>} representing the hierarchy, or an empty map if the last field is missing.
     */
    private static Map<String, Object> buildPartHierarchy(List<String> fieldNames, Map<String, AIContextVariable> contextVariableMap) {
        if (fieldNames == null || fieldNames.isEmpty()) {
            return Collections.emptyMap();
        }
        String lastField = fieldNames.getLast();
        if (lastField == null || lastField.isEmpty()) {
            return Collections.emptyMap();
        }
        AIContextVariable lastVariable = contextVariableMap.get(lastField);
        if (lastVariable == null) {
            return Collections.emptyMap();
        }

        String valueYieldType = extractSimpleType(YIELD_MAP.getOrDefault(lastVariable.getFieldType(), "Text"));
        Map<String, Object> part = createPartMap(lastField, lastVariable.getFieldType(), valueYieldType, null);

        for (int i = fieldNames.size() - 2; i >= 0; i--) {
            String field = fieldNames.get(i);
            AIContextVariable variable = contextVariableMap.get(field);

            if (variable == null) break;

            String subValueYieldType = extractSimpleType(YIELD_MAP.getOrDefault(variable.getFieldType(), "Text"));
            part = createPartMap(field, variable.getFieldType(), subValueYieldType, part);
        }
        return part;
    }

    private static Map<String, Object> createPartMap(String name, String type, String valueType, Map<String, Object> nestedPart) {
        Map<String, Object> partMap = new HashMap<>();
        partMap.put(TYPE, determinePartType(type));
        partMap.put(VALUE_TYPE, valueType);
        partMap.put(NAME, name);
        if (nestedPart != null) {
            partMap.put(PART, nestedPart);
        }
        return partMap;
    }

    private static String determinePartType(String valueType) {
        if ("List".equals(valueType)) return "Range";
        return canHaveSubFields(valueType) ? "Object" : "Simple";
    }

    private static boolean canHaveSubFields(String valueType) {
        return valueType != null && List.of("MultiField", "Entity", "EntityReference", "Table", "DateTimeRange", "DateRange", "Location", "Address").contains(valueType);
    }

    private static String extractSimpleType(String type) {
        return type.substring(type.lastIndexOf('.') + 1);
    }

    public static Map<String, Object> getConstant(String valueType, String argLabel, Object value) {
        return new HashMap<>(Map.of(
                TYPE, "Constant",
                VALUE_TYPE, valueType,
                ARG_LABEL, argLabel,
                VALUE, value
        ));
    }
}
