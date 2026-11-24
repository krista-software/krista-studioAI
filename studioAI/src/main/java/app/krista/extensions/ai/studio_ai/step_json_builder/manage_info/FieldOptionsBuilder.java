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

import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;

/**
 * Utility class for building field options (required, nlpHints, defaultValue).
 * Extracted from ManageInfoUtils to reduce file size.
 */
public final class FieldOptionsBuilder {
    private static final Logger LOGGER = LoggerFactory.getLogger(FieldOptionsBuilder.class);

    private FieldOptionsBuilder() {
        // Utility class - prevent instantiation
    }

    /**
     * Adds standard field options (required and nlpHints) to a field node.
     * This is a common pattern used throughout the codebase for building field structures.
     * Note: This overload does not support synonyms. Use the overload with infoItem parameter for synonyms support.
     *
     * @param fieldNode     The field node to add options to
     * @param requiredValue The value for the required field (true/false)
     */
    public static void addFieldOptions(ObjectNode fieldNode, boolean requiredValue) {
        addFieldOptions(fieldNode, requiredValue, null);
    }

    /**
     * Adds standard field options with required=true (default).
     * Convenience overload for the common case.
     *
     * @param fieldNode The field node to add options to
     */
    public static void addFieldOptions(ObjectNode fieldNode) {
        addFieldOptions(fieldNode, true);
    }

    /**
     * Adds standard field options (required, nlpHints, and optionally defaultValue) to a field node.
     * Extracts defaultValue from infoItem if present.
     *
     * @param fieldNode     The field node to add options to
     * @param requiredValue The value for the required field (true/false)
     * @param infoItem      The infoItem containing optional defaultValue
     */
    public static void addFieldOptions(ObjectNode fieldNode, boolean requiredValue, Map<String, Object> infoItem) {
        ObjectNode optionsNode = fieldNode.putObject("options");
        ObjectNode requiredNode = optionsNode.putObject("required");
        requiredNode.put("fieldType", "Boolean");
        requiredNode.put("value", requiredValue);

        // Add defaultValue if present in infoItem
        if (infoItem != null && infoItem.containsKey("defaultValue")) {
            Object defaultValue = infoItem.get("defaultValue");
            if (defaultValue != null) {
                ObjectNode defaultValueNode = optionsNode.putObject("defaultValue");
                defaultValueNode.put("fieldType", "Expression");

                ObjectNode valueNode = defaultValueNode.putObject("value");
                valueNode.put("type", "Expression");
                valueNode.put("language", "Constant");
                valueNode.putArray("consumedVariables");

                // Determine yieldValue based on defaultValue type
                String yieldValue = "Text";
                if (defaultValue instanceof Number) {
                    yieldValue = "Double";
                    valueNode.put("expression", defaultValue.toString());
                    valueNode.put("yieldValue", yieldValue);
                } else if (defaultValue instanceof Boolean) {
                    yieldValue = "Boolean";
                    valueNode.put("expression", defaultValue.toString());
                    valueNode.put("yieldValue", yieldValue);
                } else {
                    // String or other types
                    valueNode.put("expression", defaultValue.toString());
                    valueNode.put("yieldValue", yieldValue);
                }

                LOGGER.debug("Added defaultValue: {} (yieldValue: {})", defaultValue, yieldValue);
            }
        }

        // Add nlpHints with synonyms support
        ObjectNode nlpHintsNode = optionsNode.putObject("nlpHints");
        nlpHintsNode.put("fieldType", "TypedValue[]");

        // Extract synonyms from infoItem if present
        if (infoItem != null && infoItem.containsKey("synonyms")) {
            Object synonymsObj = infoItem.get("synonyms");
            if (synonymsObj instanceof List) {
                @SuppressWarnings("unchecked")
                List<String> synonymsList = (List<String>) synonymsObj;
                if (!synonymsList.isEmpty()) {
                    ArrayNode nlpValueArray = nlpHintsNode.putArray("value");
                    ObjectNode synonymEntry = nlpValueArray.addObject();

                    ArrayNode synonymsArray = synonymEntry.putArray("value");
                    for (String synonym : synonymsList) {
                        synonymsArray.add(synonym);
                    }
                    synonymEntry.put("valueType", "com.krista.net.nlp.Synonyms");

                    LOGGER.debug("Added {} synonyms to nlpHints", synonymsList.size());
                } else {
                    nlpHintsNode.putArray("value");
                }
            } else {
                nlpHintsNode.putArray("value");
            }
        } else {
            nlpHintsNode.putArray("value");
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
}

