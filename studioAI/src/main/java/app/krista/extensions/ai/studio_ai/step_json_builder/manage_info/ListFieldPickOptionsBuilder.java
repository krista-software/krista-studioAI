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

import app.krista.extensions.ai.studio_ai.step_json_builder.AttributeRegistry;
import app.krista.extensions.ai.studio_ai.step_json_builder.AttributeValueParser;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.KristaFieldTypeMap.KRISTA_FIELD_MAP;
import static app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.ManageInfoUtils.*;

/**
 * Utility class for building List fields with PickOne/PickList/Checkboxes inner types that have options.
 */
public class ListFieldPickOptionsBuilder {

    private static final Logger LOGGER = LoggerFactory.getLogger(ListFieldPickOptionsBuilder.class);

    private ListFieldPickOptionsBuilder() {
        // Utility class - prevent instantiation
    }

    /**
     * Checks if the field type is PickOne, PickList, or Checkboxes.
     */
    public static boolean isPickTypeField(String fieldType) {
        if (fieldType == null) {
            return false;
        }
        return "PickOne".equalsIgnoreCase(fieldType) ||
                "PickList".equalsIgnoreCase(fieldType) ||
                "Checkboxes".equalsIgnoreCase(fieldType);
    }

    /**
     * Builds a List field with PickOne/PickList/Checkboxes inner type that has options.
     * Handles LLM responses where innerFieldType is a Map with fieldType and options.
     */
    public static void buildListWithPickOptions(ObjectNode fieldNode, ObjectNode jsonNode, Map<String, Object> infoItem,
                                                Map<String, Object> innerFieldTypeMap, String fieldType, 
                                                ListFieldBuilder.ListFieldCallback callback, Map<String, Object> optionsSettings) {
        LOGGER.info("Building List of {} with options", fieldType);

        ObjectNode attributesNode = fieldNode.putObject("attributes");
        ObjectNode innerFieldNode = attributesNode.putObject("field");

        innerFieldNode.put("fieldType", KRISTA_FIELD_MAP.get(fieldType));
        innerFieldNode.putNull("defaultValue");
        innerFieldNode.put("required", true);
        innerFieldNode.putArray("nlpHints");

        ObjectNode innerAttributesNode = innerFieldNode.putObject("attributes");
        // Apply type-specific defaults first
        innerAttributesNode.put("visualWidth", "S");

        // Add options array from innerFieldTypeMap
        addPickOptionsToAttributes(innerAttributesNode, innerFieldTypeMap);

        // Validate and apply LLM-provided inner-field attributes on top of defaults
        applyInnerFieldAttributes(innerAttributesNode, innerFieldTypeMap, fieldType);

        addFieldOptions(innerFieldNode);

        boolean requiredValue = getRequiredValue(infoItem);
        addFieldOptions(fieldNode, requiredValue);

        // Only create empty parentMap if it doesn't already exist
        if (!jsonNode.has("parentMap")) {
            jsonNode.putObject("parentMap");
        }
        jsonNode.put("allowSystemDelete", false);

        callback.buildListActions(jsonNode, infoItem, fieldType, optionsSettings);
        buildItemFieldForPickList(jsonNode, fieldType, innerFieldTypeMap);

        LOGGER.info("Successfully completed List of {} with options", fieldType);
    }

    /**
     * Builds itemField for List of PickOne/PickList/Checkboxes with options.
     */
    private static void buildItemFieldForPickList(ObjectNode jsonNode, String fieldType, Map<String, Object> innerFieldTypeMap) {
        ObjectNode itemField = jsonNode.putObject("itemField");

        // Get the Krista field type (e.g., "com.krista.fields.Checkboxes")
        String kristaFieldType = KRISTA_FIELD_MAP.get(fieldType);

        // Extract the simple name from the Krista field type
        String simpleName = kristaFieldType != null && kristaFieldType.contains(".")
                ? kristaFieldType.substring(kristaFieldType.lastIndexOf('.') + 1)
                : fieldType;

        itemField.put("name", simpleName);
        itemField.put("fieldType", kristaFieldType);

        ObjectNode attributesNode = itemField.putObject("attributes");
        // Apply type-specific defaults first
        attributesNode.put("visualWidth", "S");

        // Add options array from innerFieldTypeMap
        addPickOptionsToAttributes(attributesNode, innerFieldTypeMap);

        // Validate and apply LLM-provided inner-field attributes on top of defaults
        applyInnerFieldAttributes(attributesNode, innerFieldTypeMap, fieldType);

        addFieldOptions(itemField);
    }

    /**
     * Validates and applies LLM-provided inner-field attributes on top of existing defaults.
     * Extracts {@code attributes}, {@code tooltip}, and {@code visualWidth} from the inner field type map
     * and applies validated values to the attributes node.
     *
     * @param attributesNode    the attributes node to apply overrides to
     * @param innerFieldTypeMap the inner field type map containing optional attributes/tooltip/visualWidth
     * @param fieldType         the field type (for attribute validation)
     */
    @SuppressWarnings("unchecked")
    private static void applyInnerFieldAttributes(ObjectNode attributesNode, Map<String, Object> innerFieldTypeMap,
                                                   String fieldType) {
        if (innerFieldTypeMap == null || fieldType == null) return;

        Object attrsObj = innerFieldTypeMap.get("attributes");
        if (attrsObj instanceof Map) {
            Map<String, Object> innerAttrs = (Map<String, Object>) attrsObj;
            AttributeRegistry registry = AttributeRegistry.getInstance();
            for (Map.Entry<String, Object> entry : innerAttrs.entrySet()) {
                if (registry.isAttributeSupported(fieldType, entry.getKey())) {
                    String expectedType = registry.getAttributeType(fieldType, entry.getKey());
                    Object parsed = AttributeValueParser.parseAttributeValue(entry.getKey(), entry.getValue(), expectedType);
                    if (parsed != null) {
                        attributesNode.putPOJO(entry.getKey(), parsed);
                        LOGGER.info("Applied validated inner-field attribute '{}' = {} for pick type '{}'",
                                entry.getKey(), parsed, fieldType);
                    }
                } else {
                    LOGGER.warn("Inner-field attribute '{}' not supported for type '{}' - skipping",
                            entry.getKey(), fieldType);
                }
            }
        }

        // Apply universal overrides
        String tooltip = getStringValue(innerFieldTypeMap, "tooltip");
        if (tooltip != null && !tooltip.isBlank()) {
            attributesNode.put("toolTip", tooltip);
        }
        String visualWidth = getStringValue(innerFieldTypeMap, "visualWidth");
        if (visualWidth != null && !visualWidth.isBlank()) {
            attributesNode.put("visualWidth", visualWidth);
        }
    }
}

