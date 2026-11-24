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
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.Constants.*;
import static app.krista.extensions.ai.studio_ai.constants.KristaFieldTypeMap.KRISTA_FIELD_MAP;
import static app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.ManageInfoUtils.*;

/**
 * Utility class for building List fields with MultiField inner type.
 */
public class ListFieldMultiFieldBuilder {

    private static final Logger LOGGER = LoggerFactory.getLogger(ListFieldMultiFieldBuilder.class);

    private ListFieldMultiFieldBuilder() {
        // Utility class - prevent instantiation
    }

    /**
     * Builds a List of MultiField field structure.
     */
    @SuppressWarnings("unchecked")
    public static void buildListOfMultiField(ObjectNode fieldNode, ObjectNode jsonNode, Map<String, Object> infoItem,
                                             Map<String, Object> innerFieldTypeMap,
                                             ListFieldBuilder.ListFieldCallback callback) {
        LOGGER.info("Building List of MultiField");

        ObjectNode attributesNode = fieldNode.putObject("attributes");
        ObjectNode innerFieldNode = attributesNode.putObject("field");

        innerFieldNode.put("fieldType", "com.krista.fields.MultiField");
        innerFieldNode.put("required", true);
        innerFieldNode.putArray("nlpHints");

        ObjectNode innerAttributesNode = innerFieldNode.putObject("attributes");
        ArrayNode fieldsArray = innerAttributesNode.putArray("fields");

        Object innerFieldTypeObj = innerFieldTypeMap.get("innerFieldType");
        List<Map<String, Object>> fieldDefinitions = null;

        if (innerFieldTypeObj instanceof List) {
            fieldDefinitions = (List<Map<String, Object>>) innerFieldTypeObj;
            LOGGER.info("Found {} field definitions in List of MultiField", fieldDefinitions.size());
        } else {
            LOGGER.warn("innerFieldType is not a List for MultiField - using empty field definitions");
        }

        processFieldDefinitions(fieldsArray, fieldDefinitions, callback);

        addFieldOptions(innerFieldNode);

        boolean requiredValue = getRequiredValue(infoItem);
        addFieldOptions(fieldNode, requiredValue);

        if (!jsonNode.has("parentMap")) {
            jsonNode.putObject("parentMap");
        }
        jsonNode.put("allowSystemDelete", false);

        callback.buildListOfMultiFieldActions(jsonNode, infoItem, fieldDefinitions);
        callback.buildItemField(jsonNode, fieldDefinitions);

        LOGGER.info("Successfully completed List of MultiField");
    }

    /**
     * Processes field definitions for MultiField.
     */
    private static void processFieldDefinitions(ArrayNode fieldsArray, List<Map<String, Object>> fieldDefinitions,
                                                 ListFieldBuilder.ListFieldCallback callback) {
        if (fieldDefinitions == null) return;

        for (int i = 0; i < fieldDefinitions.size(); i++) {
            Map<String, Object> fieldDef = fieldDefinitions.get(i);

            if (fieldDef == null) {
                LOGGER.warn("Skipping null field definition at index {} in List of MultiField", i);
                continue;
            }

            ObjectNode fieldObj = fieldsArray.addObject();
            String fieldName = getStringValue(fieldDef, "name");
            String fieldType = getStringValue(fieldDef, "fieldType");

            if (fieldName == null || fieldName.trim().isEmpty()) {
                LOGGER.warn("Field definition at index {} has null/empty name, using default", i);
                fieldName = "field" + i;
            }
            if (fieldType == null || fieldType.trim().isEmpty()) {
                LOGGER.warn("Field definition '{}' at index {} has null/empty fieldType, defaulting to Text", fieldName, i);
                fieldType = "Text";
            }

            LOGGER.info("Processing field definition [{}/{}]: name='{}', type='{}'", i + 1, fieldDefinitions.size(), fieldName, fieldType);

            fieldObj.put("name", fieldName);
            fieldObj.put("fieldType", KRISTA_FIELD_MAP.get(fieldType));

            if ("List".equalsIgnoreCase(fieldType)) {
                processNestedListField(fieldObj, fieldDef);
            } else if ("MultiField".equalsIgnoreCase(fieldType)) {
                LOGGER.info("Starting recursive MultiField processing for field '{}' of type '{}'", fieldName, fieldType);
                callback.buildMultiFieldStructure(fieldObj, fieldDef);
                LOGGER.info("Completed recursive MultiField processing for field '{}'", fieldName);
            } else {
                processRegularField(fieldObj, fieldType, fieldDef);
            }

            addFieldOptions(fieldObj);
        }
    }

    /**
     * Processes a nested List field within a MultiField.
     */
    @SuppressWarnings("unchecked")
    private static void processNestedListField(ObjectNode fieldObj, Map<String, Object> fieldDef) {
        ObjectNode fieldAttributesNode = fieldObj.putObject("attributes");
        ObjectNode nestedInnerFieldNode = fieldAttributesNode.putObject("field");

        Object nestedInnerFieldTypeObj = fieldDef.get("innerFieldType");

        if (nestedInnerFieldTypeObj instanceof Map) {
            Map<String, Object> nestedInnerFieldTypeMap = (Map<String, Object>) nestedInnerFieldTypeObj;
            String nestedFieldType = getStringValue(nestedInnerFieldTypeMap, "fieldType");

            nestedInnerFieldNode.put("fieldType", KRISTA_FIELD_MAP.get(nestedFieldType));
            nestedInnerFieldNode.put("required", true);
            nestedInnerFieldNode.putArray("nlpHints");

            ObjectNode nestedInnerAttributesNode = nestedInnerFieldNode.putObject("attributes");
            ArrayNode nestedFieldsArray = nestedInnerAttributesNode.putArray("fields");

            List<Map<String, Object>> nestedFieldDefinitions = (List<Map<String, Object>>) nestedInnerFieldTypeMap.get("innerFieldType");

            if (nestedFieldDefinitions != null) {
                for (Map<String, Object> nestedFieldDef : nestedFieldDefinitions) {
                    ObjectNode nestedFieldObj = nestedFieldsArray.addObject();
                    String nestedFieldName = getStringValue(nestedFieldDef, "name");
                    String nestedFieldType2 = getStringValue(nestedFieldDef, "fieldType");

                    nestedFieldObj.put("name", nestedFieldName);

                    // Handle Entity type specially
                    if ("Entity".equalsIgnoreCase(nestedFieldType2)) {
                        nestedFieldObj.put("fieldType", "com.krista.fields.EntityReference");

                        // Extract LLM's entity source selection
                        String entityName = getStringValue(nestedFieldDef, ENTITY_NAME);
                        String llmInvokerId = getStringValue(nestedFieldDef, INVOKER_ID);
                        String llmCatalogId = getStringValue(nestedFieldDef, CATALOG_ID);
                        String llmStoreInvokerId = getStringValue(nestedFieldDef, STORE_INVOKER_ID);

                        LOGGER.info("Processing Entity '{}' in nested List with LLM selection - invokerId: {}, catalogId: {}, storeInvokerId: {}",
                                entityName, llmInvokerId, llmCatalogId, llmStoreInvokerId);

                    } else {
                        // Handle regular field types
                        nestedFieldObj.put("fieldType", KRISTA_FIELD_MAP.get(nestedFieldType2));

                        ObjectNode nestedFieldAttributesNode = nestedFieldObj.putObject("attributes");
                        // Apply type-specific defaults first
                        nestedFieldAttributesNode.put("visualWidth", "S");
                        if (nestedFieldType2.equalsIgnoreCase("Text") || nestedFieldType2.equalsIgnoreCase("Paragraph")) {
                            nestedFieldAttributesNode.put("trim", true);
                        }
                        // Validate and apply LLM-provided inner-field attributes
                        applyInnerFieldAttributes(nestedFieldAttributesNode, nestedFieldDef, nestedFieldName, nestedFieldType2);

                        addFieldOptions(nestedFieldObj);
                    }
                }
            }

            addFieldOptions(nestedInnerFieldNode);
        } else {
            String nestedListItemType = getStringValue(fieldDef, "innerFieldType");
            if (nestedListItemType == null || nestedListItemType.trim().isEmpty()) {
                LOGGER.error("CRITICAL: List field '{}' is missing innerFieldType. Defaulting to Text.", getStringValue(fieldDef, "name"));
                nestedListItemType = "Text";
            }
            String kristaFieldType = KRISTA_FIELD_MAP.get(nestedListItemType);
            if (kristaFieldType == null) {
                LOGGER.error("CRITICAL: Unknown field type '{}' for List field '{}'. Defaulting to Text.", nestedListItemType, getStringValue(fieldDef, "name"));
                kristaFieldType = "com.krista.fields.Text";
            }
            nestedInnerFieldNode.put("fieldType", kristaFieldType);
            nestedInnerFieldNode.put("required", false);
            nestedInnerFieldNode.putArray("nlpHints");

            ObjectNode nestedInnerAttributesNode = nestedInnerFieldNode.putObject("attributes");
            nestedInnerAttributesNode.put("visualWidth", "S");
            if ("Text".equalsIgnoreCase(nestedListItemType) || "Paragraph".equalsIgnoreCase(nestedListItemType)) {
                nestedInnerAttributesNode.put("trim", true);
            }

            addFieldOptions(nestedInnerFieldNode, false);
        }
    }

    /**
     * Processes a regular (non-List, non-MultiField) field.
     * Validates and applies LLM-provided inner-field attributes on top of type defaults.
     */
    private static void processRegularField(ObjectNode fieldObj, String fieldType, Map<String, Object> fieldDef) {
        String fieldName = getStringValue(fieldDef, "name");
        ObjectNode fieldAttributesNode = fieldObj.putObject("attributes");
        // Apply type-specific defaults first
        fieldAttributesNode.put("visualWidth", "S");
        if (fieldType.equalsIgnoreCase("Text") || fieldType.equalsIgnoreCase("Paragraph")) {
            fieldAttributesNode.put("trim", true);
        }
        if (fieldType.equalsIgnoreCase("PickOne") ||
                fieldType.equalsIgnoreCase("PickList") ||
                fieldType.equalsIgnoreCase("Checkboxes")) {
            addPickOptionsToAttributes(fieldAttributesNode, fieldDef);
        }
        // Validate and apply LLM-provided inner-field attributes
        applyInnerFieldAttributes(fieldAttributesNode, fieldDef, fieldName, fieldType);
    }

    /**
     * Validates and applies LLM-provided inner-field attributes on top of existing defaults.
     * Extracts {@code attributes}, {@code tooltip}, and {@code visualWidth} from the field definition
     * and applies validated values to the attributes node.
     *
     * @param attributesNode the attributes node to apply overrides to
     * @param fieldDef       the field definition containing optional attributes/tooltip/visualWidth
     * @param fieldName      the field name (for logging)
     * @param fieldType      the field type (for attribute validation)
     */
    @SuppressWarnings("unchecked")
    private static void applyInnerFieldAttributes(ObjectNode attributesNode, Map<String, Object> fieldDef,
                                                   String fieldName, String fieldType) {
        if (fieldDef == null || fieldType == null) return;

        Object attrsObj = fieldDef.get("attributes");
        if (attrsObj instanceof Map) {
            Map<String, Object> innerAttrs = (Map<String, Object>) attrsObj;
            AttributeRegistry registry = AttributeRegistry.getInstance();
            for (Map.Entry<String, Object> entry : innerAttrs.entrySet()) {
                if (registry.isAttributeSupported(fieldType, entry.getKey())) {
                    String expectedType = registry.getAttributeType(fieldType, entry.getKey());
                    Object parsed = AttributeValueParser.parseAttributeValue(entry.getKey(), entry.getValue(), expectedType);
                    if (parsed != null) {
                        attributesNode.putPOJO(entry.getKey(), parsed);
                        LOGGER.info("Applied validated inner-field attribute '{}' = {} for subfield '{}' ({})",
                                entry.getKey(), parsed, fieldName, fieldType);
                    }
                } else {
                    LOGGER.warn("Inner-field attribute '{}' not supported for type '{}' on subfield '{}' - skipping",
                            entry.getKey(), fieldType, fieldName);
                }
            }
        }

        // Apply universal overrides
        String tooltip = getStringValue(fieldDef, "tooltip");
        if (tooltip != null && !tooltip.isBlank()) {
            attributesNode.put("toolTip", tooltip);
        }
        String visualWidth = getStringValue(fieldDef, "visualWidth");
        if (visualWidth != null && !visualWidth.isBlank()) {
            attributesNode.put("visualWidth", visualWidth);
        }
    }
}


