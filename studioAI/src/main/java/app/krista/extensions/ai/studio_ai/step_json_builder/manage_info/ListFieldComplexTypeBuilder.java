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

import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.KristaFieldTypeMap.KRISTA_FIELD_MAP;
import static app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.ManageInfoUtils.*;

/**
 * Utility class for building List fields with Complex inner types (DateTimeRange, DateRange, Address, Location).
 */
public class ListFieldComplexTypeBuilder {

    private static final Logger LOGGER = LoggerFactory.getLogger(ListFieldComplexTypeBuilder.class);

    private ListFieldComplexTypeBuilder() {
        // Utility class - prevent instantiation
    }

    /**
     * Checks if the field type is a Complex field type (DateTimeRange, DateRange, Address, Location).
     */
    public static boolean isComplexFieldType(String fieldType) {
        if (fieldType == null) {
            return false;
        }
        return "DateTimeRange".equalsIgnoreCase(fieldType) ||
                "DateRange".equalsIgnoreCase(fieldType) ||
                "Address".equalsIgnoreCase(fieldType) ||
                "Location".equalsIgnoreCase(fieldType);
    }

    /**
     * Builds a List of Complex field type (DateTimeRange, DateRange, Address, Location).
     */
    public static void buildListOfComplexField(ObjectNode fieldNode, ObjectNode jsonNode, Map<String, Object> infoItem,
                                               String innerFieldType, ListFieldBuilder.ListFieldCallback callback,
                                               Map<String, Object> optionsSettings) {
        LOGGER.info("Building List of Complex type: {}", innerFieldType);

        ObjectNode attributesNode = fieldNode.putObject("attributes");
        ObjectNode innerFieldNode = attributesNode.putObject("field");

        String kristaFieldType = KRISTA_FIELD_MAP.get(innerFieldType);
        if (kristaFieldType == null) {
            LOGGER.error("No Krista field type mapping found for Complex type: {}", innerFieldType);
            kristaFieldType = "com.krista.fields.Text";
        }

        innerFieldNode.put("fieldType", kristaFieldType);
        innerFieldNode.put("required", true);
        innerFieldNode.putArray("nlpHints");

        ObjectNode innerAttributesNode = innerFieldNode.putObject("attributes");
        addComplexFieldAttributesInternal(innerAttributesNode, innerFieldType);

        // Apply LLM-provided inner-field attribute overrides if present
        applyLlmInnerFieldAttributes(innerAttributesNode, infoItem, innerFieldType);

        addFieldOptions(innerFieldNode);

        boolean requiredValue = getRequiredValue(infoItem);
        addFieldOptions(fieldNode, requiredValue);

        if (!jsonNode.has("parentMap")) {
            jsonNode.putObject("parentMap");
        }
        jsonNode.put("allowSystemDelete", false);

        buildComplexFieldActions(jsonNode, infoItem, innerFieldType, callback);
        buildItemFieldForComplexType(jsonNode, innerFieldType);

        LOGGER.info("Successfully completed List of Complex type: {}", innerFieldType);
    }

    /**
     * Builds actions for List of Complex field types.
     */
    @SuppressWarnings("unchecked")
    private static void buildComplexFieldActions(ObjectNode jsonNode, Map<String, Object> infoItem,
                                                  String innerFieldType, ListFieldBuilder.ListFieldCallback callback) {
        if (infoItem == null || innerFieldType == null) {
            LOGGER.warn("Cannot build complex field actions - infoItem or innerFieldType is null");
            return;
        }

        Object actionsObj = infoItem.get("actions");
        if (actionsObj == null) {
            LOGGER.info("No actions found for List of {} - creating empty actions array", innerFieldType);
            jsonNode.putArray("actions");
            return;
        }

        List<Map<String, Object>> actions;
        try {
            actions = (List<Map<String, Object>>) actionsObj;
        } catch (ClassCastException e) {
            LOGGER.error("actions is not a List<Map> for List of {}: {}", innerFieldType, e.getMessage());
            jsonNode.putArray("actions");
            return;
        }

        if (actions.isEmpty()) {
            LOGGER.info("Empty actions array for List of {}", innerFieldType);
            jsonNode.putArray("actions");
            return;
        }

        LOGGER.info("Building {} actions for List of {}", actions.size(), innerFieldType);

        // Delegate to buildListOfMultiFieldActions since the structure is the same
        callback.buildListOfMultiFieldActions(jsonNode, infoItem, getComplexFieldDefinitions(innerFieldType));
    }

    /**
     * Gets the predefined field definitions for Complex field types.
     */
    public static List<Map<String, Object>> getComplexFieldDefinitions(String fieldType) {
        if (fieldType == null) {
            return List.of();
        }

        switch (fieldType) {
            case "DateTimeRange":
                return List.of(
                        Map.of("name", "from", "fieldType", "DateTime"),
                        Map.of("name", "to", "fieldType", "DateTime")
                );
            case "DateRange":
                return List.of(
                        Map.of("name", "from", "fieldType", "Date"),
                        Map.of("name", "to", "fieldType", "Date")
                );
            case "Address":
                return List.of(
                        Map.of("name", "street", "fieldType", "Street"),
                        Map.of("name", "street2", "fieldType", "Street2"),
                        Map.of("name", "city", "fieldType", "City"),
                        Map.of("name", "state", "fieldType", "State"),
                        Map.of("name", "postalCode", "fieldType", "PostalCode"),
                        Map.of("name", "country", "fieldType", "Country")
                );
            case "Location":
                return List.of(
                        Map.of("name", "latitude", "fieldType", "Number"),
                        Map.of("name", "longitude", "fieldType", "Number"),
                        Map.of("name", "dateTime", "fieldType", "DateTime"),
                        Map.of("name", "address", "fieldType", "Text")
                );
            default:
                LOGGER.warn("Unknown complex field type: {}", fieldType);
                return List.of();
        }
    }

    /**
     * Builds the itemField for List of Complex field types.
     */
    private static void buildItemFieldForComplexType(ObjectNode jsonNode, String innerFieldType) {
        if (innerFieldType == null) {
            LOGGER.error("innerFieldType is null in buildItemFieldForComplexType");
            return;
        }

        ObjectNode itemField = jsonNode.putObject("itemField");

        String kristaFieldType = KRISTA_FIELD_MAP.get(innerFieldType);
        if (kristaFieldType == null) {
            LOGGER.error("No Krista field type mapping found for: {}", innerFieldType);
            kristaFieldType = "com.krista.fields.Text";
        }

        itemField.put("name", innerFieldType);
        itemField.put("fieldType", kristaFieldType);

        ObjectNode attributesNode = itemField.putObject("attributes");
        addComplexFieldAttributesInternal(attributesNode, innerFieldType);

        addFieldOptions(itemField);

        LOGGER.info("Built itemField for List of {}", innerFieldType);
    }

    /**
     * Adds attributes specific to Complex field types.
     */
    private static void addComplexFieldAttributesInternal(ObjectNode attributesNode, String fieldType) {
        if (fieldType == null) {
            return;
        }

        switch (fieldType) {
            case "DateRange":
                attributesNode.put("allowPast", true);
                attributesNode.put("allowToday", true);
                attributesNode.put("allowFuture", true);
                attributesNode.put("defaultTimeSpan", 1);
                attributesNode.put("visualWidth", "M");
                break;
            case "DateTimeRange":
                attributesNode.put("allowPast", true);
                attributesNode.put("allowFuture", true);
                attributesNode.put("defaultTimeSpan", 1);
                attributesNode.put("visualWidth", "M");
                break;
            case "Address":
                attributesNode.put("visualWidth", "M");
                break;
            case "Location":
                attributesNode.put("visualWidth", "M");
                break;
            default:
                attributesNode.put("visualWidth", "M");
                break;
        }
    }

    /**
     * Applies LLM-provided inner-field attributes on top of type-specific defaults.
     * Extracts attributes from the infoItem's innerFieldType map format when present.
     *
     * @param attributesNode the attributes node to apply overrides to
     * @param infoItem       the infoItem containing potential innerFieldType map with attributes
     * @param innerFieldType the field type (for attribute validation)
     */
    @SuppressWarnings("unchecked")
    private static void applyLlmInnerFieldAttributes(ObjectNode attributesNode, Map<String, Object> infoItem,
                                                      String innerFieldType) {
        if (infoItem == null) return;
        Object innerFieldTypeObj = infoItem.get("innerFieldType");
        if (!(innerFieldTypeObj instanceof Map)) return;

        Map<String, Object> innerFieldTypeMap = (Map<String, Object>) innerFieldTypeObj;
        Object attrsObj = innerFieldTypeMap.get("attributes");
        if (attrsObj instanceof Map) {
            Map<String, Object> innerAttrs = (Map<String, Object>) attrsObj;
            AttributeRegistry registry = AttributeRegistry.getInstance();
            for (Map.Entry<String, Object> entry : innerAttrs.entrySet()) {
                if (registry.isAttributeSupported(innerFieldType, entry.getKey())) {
                    String expectedType = registry.getAttributeType(innerFieldType, entry.getKey());
                    Object parsed = AttributeValueParser.parseAttributeValue(entry.getKey(), entry.getValue(), expectedType);
                    if (parsed != null) {
                        attributesNode.putPOJO(entry.getKey(), parsed);
                        LOGGER.info("Applied validated inner-field attribute '{}' = {} for complex type '{}'",
                                entry.getKey(), parsed, innerFieldType);
                    }
                } else {
                    LOGGER.warn("Inner-field attribute '{}' not supported for complex type '{}' - skipping",
                            entry.getKey(), innerFieldType);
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
