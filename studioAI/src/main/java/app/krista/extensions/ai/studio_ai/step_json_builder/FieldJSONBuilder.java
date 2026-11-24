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
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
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

    /**
     * Generates a new variable field JSON with optional field properties.
     *
     * @param variableName The display name/label for the field
     * @param variableType The field type (e.g., "Number", "Text", "PickOne")
     * @param options      Field options (e.g., PickOne options array)
     * @param isRequired   Whether the field is required
     * @param fieldProps   Optional field properties (defaultValue, synonyms, tooltip, visualWidth)
     * @return Map representing the field JSON, or null if an error occurs
     */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> getNewVariable(String variableName, String variableType, Object options, boolean isRequired, FieldProperties fieldProps) {
        try {
            String fieldJsonString = new_json.replaceAll("<<VARIABLE_NAME>>", variableName)
                    .replaceAll("<<FIELD_ID>>", generateRandomAlphanumeric())
                    .replaceAll("<<KRISTA_FIELD_TYPE>>", KRISTA_FIELD_MAP.get(variableType))
                    .replace("<<REQUIRED>>", String.valueOf(isRequired))
                    .replaceAll("<<FIELD_OPTIONS>>", getOptions(variableType, options));

            Map<String, Object> result = Constants.GSON.fromJson(fieldJsonString, Map.class);

            // Apply type-specific defaults BEFORE fieldProps (so user overrides take precedence)
            if (result != null) {
                applyTypeDefaults(result, variableType);
            }

            if (fieldProps != null && result != null) {
                applyFieldProperties(result, variableType, fieldProps);
            }

            return result;
        } catch (Exception cause) {
            LOGGER.error("Error generating field JSON for variableName: {}, variableType: {}. Error: {}", variableName, variableType, cause.getMessage(), cause);
            return null;
        }
    }

    /**
     * Applies type-specific default attributes for date-related field types.
     * These defaults are applied BEFORE custom attributes so user overrides take precedence.
     */
    @SuppressWarnings("unchecked")
    private static void applyTypeDefaults(Map<String, Object> fieldJson, String variableType) {
        if (variableType == null) return;

        Map<String, Object> field = (Map<String, Object>) fieldJson.get("field");
        if (field == null) return;

        Map<String, Object> attributes = (Map<String, Object>) field.get("attributes");
        if (attributes == null) return;

        switch (variableType) {
            case "Date":
                attributes.put("includeTimeOfDay", true);
                attributes.put("allowPast", true);
                attributes.put("allowToday", true);
                attributes.put("allowFuture", true);
                LOGGER.debug("Applied {} type defaults: includeTimeOfDay=true, allowPast=true, allowToday=true, allowFuture=true", variableType);
                break;
            case "DateRange":
                attributes.put("allowPast", true);
                attributes.put("allowToday", true);
                attributes.put("allowFuture", true);
                attributes.put("defaultTimeSpan", 1);
                LOGGER.debug("Applied DateRange type defaults: allowPast=true, allowToday=true, allowFuture=true, defaultTimeSpan=1");
                break;
            case "DateTimeRange":
                attributes.put("allowPast", true);
                attributes.put("allowFuture", true);
                attributes.put("defaultTimeSpan", 1);
                LOGGER.debug("Applied DateTimeRange type defaults: allowPast=true, allowFuture=true, defaultTimeSpan=1");
                break;
            default:
                break;
        }
    }

    @SuppressWarnings("unchecked")
    private static void applyFieldProperties(Map<String, Object> fieldJson, String variableType, FieldProperties props) {
        Map<String, Object> field = (Map<String, Object>) fieldJson.get("field");
        if (field == null) return;

        Map<String, Object> attributes = (Map<String, Object>) field.get("attributes");
        Map<String, Object> fieldOptions = (Map<String, Object>) field.get("options");

        // Apply custom attributes FIRST (lower priority)
        if (props.hasAttributes() && attributes != null) {
            ObjectMapper mapper = new ObjectMapper();
            ObjectNode attributesNode = mapper.valueToTree(attributes);
            applyCustomAttributes(attributesNode, props);
            // Convert back to Map with proper type safety
            Map<String, Object> updatedAttributes = mapper.convertValue(attributesNode,
                    new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() {
                    });
            field.put("attributes", updatedAttributes);
            // Update reference to modified attributes
            attributes = updatedAttributes;
            LOGGER.debug("Applied {} custom attributes", props.getAttributes().size());
        }

        // Apply visualWidth (higher priority - overrides attributes.visualWidth)
        if (props.getVisualWidth() != null && attributes != null) {
            attributes.put("visualWidth", props.getVisualWidth());
            LOGGER.debug("Set visualWidth to '{}' (overriding any custom attribute)", props.getVisualWidth());
        }

        // Apply tooltip (higher priority - overrides attributes.toolTip)
        if (props.getTooltip() != null && attributes != null) {
            attributes.put("toolTip", props.getTooltip());
            LOGGER.debug("Set toolTip to '{}' (overriding any custom attribute)", props.getTooltip());
        }

        // Apply allowContextLookup
        if (props.getAllowContextLookup() != null && attributes != null) {
            attributes.put("allowContextLookup", props.getAllowContextLookup());
            LOGGER.debug("Set allowContextLookup to '{}'", props.getAllowContextLookup());
        }

        // Apply synonyms (nlpHints)
        if (props.getSynonyms() != null && !props.getSynonyms().isEmpty() && fieldOptions != null) {
            Map<String, Object> nlpHints = (Map<String, Object>) fieldOptions.get("nlpHints");
            if (nlpHints != null) {
                List<Map<String, Object>> nlpValue = new ArrayList<>();
                Map<String, Object> synonymEntry = new HashMap<>();
                synonymEntry.put("value", props.getSynonyms());
                synonymEntry.put("valueType", "com.krista.net.nlp.Synonyms");
                nlpValue.add(synonymEntry);
                nlpHints.put("value", nlpValue);
                LOGGER.debug("Set synonyms: {}", props.getSynonyms());
            }
        }

        // Apply defaultValue (with context variable support)
        if (props.getDefaultValue() != null) {

            addDefaultValue(fieldJson, variableType, props);
        }

        // Apply displayLabel (root level - same as defaultValue, readOnly, hidden)
        if (props.getDisplayLabel() != null) {
            fieldJson.put("displayLabel", props.getDisplayLabel());
            LOGGER.debug("Set displayLabel to '{}'", props.getDisplayLabel());
        }
    }

    @SuppressWarnings("unchecked")
    private static void addDefaultValue(Map<String, Object> fieldJson, String variableType, FieldProperties props) {

        Object defaultValue = props.getDefaultValue();
        List<AIContextVariable> ctxVars = props.getContextVariables();
        String explicitType = props.getDefaultValueType();

        Map<String, Object> expression = DefaultValueBuilder.buildExpression(
                defaultValue, variableType, ctxVars, explicitType);
        if (expression == null) return;

        Map<String, Object> field = (Map<String, Object>) fieldJson.get("field");
        if (field != null) {

            Map<String, Object> fieldOptions = (Map<String, Object>) field.get("options");
            if (fieldOptions != null) {

                Map<String, Object> defaultValueOption = DefaultValueBuilder.buildDefaultValueOption(
                        defaultValue, variableType, ctxVars, explicitType);
                if (defaultValueOption != null) {

                    fieldOptions.put("defaultValue", defaultValueOption);
                }
            }
        }
        fieldJson.put("defaultValue", expression);
        LOGGER.debug("Added defaultValue to field JSON for type '{}': {} (valueType: {})",
                variableType, defaultValue, explicitType);
    }

    static String generateRandomAlphanumeric() {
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

    /**
     * Applies custom attributes from FieldProperties to the field's attributes node.
     *
     * <p>Merges custom attributes into the existing attributes object. Custom attributes
     * take precedence over default values.</p>
     *
     * @param attributesNode The attributes node to merge custom attributes into
     * @param fieldProps     FieldProperties containing custom attributes
     */
    private static void applyCustomAttributes(ObjectNode attributesNode, FieldProperties fieldProps) {
        if (fieldProps == null || !fieldProps.hasAttributes()) {
            return;
        }

        Map<String, Object> customAttributes = fieldProps.getAttributes();
        ObjectMapper mapper = new ObjectMapper();

        for (Map.Entry<String, Object> entry : customAttributes.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();

            // Convert value to JsonNode and add to attributes
            attributesNode.set(key, mapper.valueToTree(value));
        }
    }
}

