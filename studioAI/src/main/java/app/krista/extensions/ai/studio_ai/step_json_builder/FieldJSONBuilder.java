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

import app.krista.extensions.ai.studio_ai.constants.Constants;
import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import org.slf4j.Logger;

import java.util.*;
import java.util.stream.Collectors;

import static app.krista.extensions.ai.studio_ai.constants.KristaFieldTypeMap.KRISTA_FIELD_MAP;
import static app.krista.extensions.ai.studio_ai.constants.KristaFieldTypeMap.YIELD_MAP;
import static app.krista.extensions.ai.studio_ai.utils.StepUtils.getContextVariableByName;
import static app.krista.extensions.ai.studio_ai.utils.StepUtils.getContextVariableMap;

public class FieldJSONBuilder {

    private static final String CHARACTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";

    private static final String json = """
            {
              "localId": "<<FIELD_ID>>",
              "label": "<<VARIABLE_NAME>>",
              "field": {
                "type": "Field",
                "fieldType": "<<KRISTA_FIELD_TYPE>>",
                "attributes": {
                  "visualWidth": "S",
                  "trim": true,
                  "options": <<FIELD_OPTIONS>>\
                },
                "options": {
                  "required": {
                    "value": true,
                    "fieldType": "Boolean"
                  },
                  "defaultValue": {
                    "value": {
                      "type": "Expression",
                      "expression": "<<VARS_EXPRESSION>>",
                      "yieldValue": "<<YIELD_TYPE>>",
                      "language": "Variable",
                      "consumedVariables": []
                    },
                    "fieldType": "Expression"
                  },
                  "nlpHints": {
                    "value": [],
                    "fieldType": "TypedValue[]"
                  }
                },
                "translations": {
                  "type": "com.krista.model.translation.MultiTranslationMap",
                  "translations": {}
                }
              },
              "defaultValue": {
                "type": "Expression",
                "expression": "<<VARS_EXPRESSION>>",
                "yieldValue": "<<YIELD_TYPE>>",
                "language": "Variable",
                "consumedVariables": []
              },
              "readOnly": false,
              "hidden": false,
              "additionalNlpHints": [],
              "displayLabel": "",
              "translations": {
                "type": "com.krista.model.translation.MultiTranslationMap",
                "translations": {}
              }
            }""";

    private static final String new_json = """
            {
              "localId": "<<FIELD_ID>>",
              "label": "<<VARIABLE_NAME>>",
              "field": {
                "type": "Field",
                "fieldType": "<<KRISTA_FIELD_TYPE>>",
                "attributes": {
                  "visualWidth": "S",
                  "trim": true,
                  "options": <<FIELD_OPTIONS>>\
                },
                "options": {
                  "required": {
                    "fieldType": "Boolean",
                    "value": <<REQUIRED>>
                  },
                  "nlpHints": {
                    "value": [],
                    "fieldType": "TypedValue[]"
                  }
                },
                "translations": {
                  "type": "com.krista.model.translation.MultiTranslationMap",
                  "translations": {}
                }
              },
              "readOnly": false,
              "hidden": false,
              "additionalNlpHints": [],
              "displayLabel": "",
              "translations": {
                "type": "com.krista.model.translation.MultiTranslationMap",
                "translations": {}
              }
            }""";

    private static final Logger LOGGER = org.slf4j.LoggerFactory.getLogger(FieldJSONBuilder.class);

    @SuppressWarnings("unchecked")
    public static Map<String, Object> get(String variableName, String variableType, Object options, List<AIContextVariable> contextVariables) {
        try {
            List<String> fieldNames = new LinkedList<>(Arrays.asList(variableName.split("\\.")));
            String fieldJsonString = json.replaceAll("<<VARIABLE_NAME>>", fieldNames.getLast())
                    .replaceAll("<<VARS_EXPRESSION>>", getSubVarsExpression(fieldNames, contextVariables, variableName))
                    .replaceAll("<<FIELD_ID>>", generateRandomAlphanumeric())
                    .replaceAll("<<KRISTA_FIELD_TYPE>>", KRISTA_FIELD_MAP.get(variableType))
                    .replaceAll("<<YIELD_TYPE>>", YIELD_MAP.getOrDefault(variableType, "Text"))
                    .replaceAll("<<FIELD_OPTIONS>>", getOptions(variableType, options));
            return Constants.GSON.fromJson(fieldJsonString, Map.class);
        } catch (Exception cause) {
            LOGGER.error("Error generating field JSON for variableName: {}, variableType: {}. Error: {}", variableName, variableType, cause.getMessage(), cause);
            return null;
        }

    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> getNewVariable(String variableName, String variableType, Object options, boolean isRequired) {
        try {
            String fieldJsonString = new_json.replaceAll("<<VARIABLE_NAME>>", variableName)
                    .replaceAll("<<FIELD_ID>>", generateRandomAlphanumeric())
                    .replaceAll("<<KRISTA_FIELD_TYPE>>", KRISTA_FIELD_MAP.get(variableType))
                    .replace("<<REQUIRED>>", String.valueOf(isRequired))
                    .replaceAll("<<FIELD_OPTIONS>>", getOptions(variableType, options));

            return Constants.GSON.fromJson(fieldJsonString, Map.class);
        } catch (Exception cause) {
            LOGGER.error("Error generating field JSON for variableName: {}, variableType: {}. Error: {}", variableName, variableType, cause.getMessage(), cause);
            return null;
        }


    }

    private static String generateRandomAlphanumeric() {
        int length = 32;
        LOGGER.info("Generating random alphanumeric string of length: {}", length);
        StringBuilder result = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            result.append(CHARACTERS.charAt(new Random().nextInt(CHARACTERS.length())));
        }
        String randomString = "FIELD_" + result;
        LOGGER.info("Generated random alphanumeric string: {}", randomString);
        return randomString;

    }

    private static String getOptions(String fieldType, Object options) {
        if (options == null) {
            return "[]";
        }
        if ("PickOne".equals(fieldType) || "Checkboxes".equals(fieldType) || "PickList".equals(fieldType)) {
            return handlePickOneOptions(options);
        }
        return "[]";
    }

    @SuppressWarnings("unchecked")
    private static String handlePickOneOptions(Object options) {
        List<String> pickOneOptions = (List<String>) options;
        if (pickOneOptions.isEmpty()) {
            return "[]";
        }
        return pickOneOptions.stream()
                .map(s -> "\"" + s + "\"")  // Add double quotes around each element
                .collect(Collectors.joining(", ", "[", "]"));
    }

    /**
     * Constructs a variable expression string based on the provided field names and context variables.
     *
     * @param fieldNames       A list of field names representing the variable hierarchy.
     * @param contextVariables A list of {@link AIContextVariable} objects for resolving variable mappings.
     * @param variableName     The base variable name.
     * @return A formatted variable expression string or an empty string if input parameters are invalid.
     */
    public static String getSubVarsExpression(List<String> fieldNames, List<AIContextVariable> contextVariables, String variableName) {
        if (fieldNames == null || fieldNames.isEmpty() || variableName == null || variableName.isBlank()) {
            return "";
        }

        Map<String, AIContextVariable> contextVariableMap = getContextVariableMap(contextVariables, variableName);
        if (contextVariableMap.isEmpty()) {
            return "";
        }

        AIContextVariable lastVariable = contextVariableMap.get(fieldNames.getLast());
        String effectiveScope = (lastVariable != null && lastVariable.getScope() != null && !lastVariable.getScope().isBlank())
                ? lastVariable.getScope() : "current";

        StringBuilder expression = new StringBuilder("vars.inScope(\\\\\"" + effectiveScope + "\\\\\")");
        for (String field : fieldNames) {
            AIContextVariable variable = getContextVariableByName(contextVariableMap, field);
            if (variable != null) {
                expression.append(".get(\\\\\"").append(variable.getName()).append("\\\\\")");
            }
        }
        return expression.toString();
    }
}
