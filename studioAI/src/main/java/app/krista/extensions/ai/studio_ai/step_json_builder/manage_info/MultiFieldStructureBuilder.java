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

import static app.krista.extensions.ai.studio_ai.constants.KristaFieldTypeMap.KRISTA_FIELD_MAP;
import static app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.ManageInfoUtils.getStringValue;

/**
 * Builder for MultiField structure generation.
 * Handles recursive MultiField and nested List structures.
 */
public class MultiFieldStructureBuilder {

    private static final Logger LOGGER = LoggerFactory.getLogger(MultiFieldStructureBuilder.class);
    private static final int MAX_NESTING_DEPTH = 20;

    /**
     * Callback interface for delegating to ManageInfoStepBuilder methods.
     */
    public interface MultiFieldStructureCallback {
        void addFieldOptions(ObjectNode fieldObj);
        void addPickOptionsToAttributes(ObjectNode attributesNode, Map<String, Object> fieldDef);
    }

    private final MultiFieldStructureCallback callback;

    public MultiFieldStructureBuilder(MultiFieldStructureCallback callback) {
        this.callback = callback;
    }

    /**
     * Builds the complete MultiField structure with unlimited nesting support.
     *
     * @param fieldObj The JSON object to build the MultiField structure into
     * @param fieldDef The field definition containing the structure information
     */
    public void buildMultiFieldStructure(ObjectNode fieldObj, Map<String, Object> fieldDef) {
        buildMultiFieldStructure(fieldObj, fieldDef, 0, "");
    }

    /**
     * Internal recursive method with depth tracking and infinite loop prevention.
     *
     * @param fieldObj The JSON object to build the MultiField structure into
     * @param fieldDef The field definition containing the structure information
     * @param depth    Current nesting depth (for logging and loop prevention)
     * @param path     Current field path (for logging and debugging)
     */
    @SuppressWarnings("unchecked")
    private void buildMultiFieldStructure(ObjectNode fieldObj, Map<String, Object> fieldDef, int depth, String path) {
        String fieldName = getStringValue(fieldDef, "name");
        String currentPath = path.isEmpty() ? fieldName : path + "." + fieldName;

        // SAFETY: Prevent infinite loops with maximum depth limit
        if (depth > MAX_NESTING_DEPTH) {
            LOGGER.error("SAFETY STOP: Maximum nesting depth ({}) exceeded at path '{}'. Possible infinite loop or extremely deep structure.",
                    MAX_NESTING_DEPTH, currentPath);
            // Create empty fields array to prevent JSON structure corruption
            ObjectNode fieldAttributesNode = fieldObj.putObject("attributes");
            fieldAttributesNode.putArray("fields");
            return;
        }

        LOGGER.info("Building MultiField structure at depth {} for path '{}'", depth, currentPath);

        Object innerFieldTypeObj = fieldDef.get("innerFieldType");

        if (innerFieldTypeObj instanceof List) {
            List<Map<String, Object>> nestedFieldDefinitions = (List<Map<String, Object>>) innerFieldTypeObj;
            LOGGER.info("MultiField '{}' contains {} nested field definitions", currentPath, nestedFieldDefinitions.size());

            // This MultiField has nested field definitions
            ObjectNode fieldAttributesNode = fieldObj.putObject("attributes");
            ArrayNode fieldsArray = fieldAttributesNode.putArray("fields");

            for (int i = 0; i < nestedFieldDefinitions.size(); i++) {
                Map<String, Object> nestedFieldDef = nestedFieldDefinitions.get(i);
                ObjectNode nestedFieldObj = fieldsArray.addObject();
                String nestedFieldName = getStringValue(nestedFieldDef, "name");
                String nestedFieldType = getStringValue(nestedFieldDef, "fieldType");

                LOGGER.info("Processing nested field [{}/{}]: name='{}', type='{}' at path '{}'",
                        i + 1, nestedFieldDefinitions.size(), nestedFieldName, nestedFieldType, currentPath);

                nestedFieldObj.put("name", nestedFieldName);
                nestedFieldObj.put("fieldType", KRISTA_FIELD_MAP.get(nestedFieldType));

                // RECURSIVE CALL: Handle any level of nesting
                if ("MultiField".equalsIgnoreCase(nestedFieldType)) {
                    LOGGER.info("Recursing into nested MultiField '{}' at depth {}", nestedFieldName, depth + 1);
                    // This nested field is also a MultiField - recurse!
                    buildMultiFieldStructure(nestedFieldObj, nestedFieldDef, depth + 1, currentPath);
                } else if ("List".equalsIgnoreCase(nestedFieldType)) {
                    LOGGER.info("Processing nested List field '{}' at depth {}", nestedFieldName, depth + 1);
                    // Handle nested List fields
                    buildNestedListStructure(nestedFieldObj, nestedFieldDef, depth + 1, currentPath);
                } else {
                    LOGGER.info("Processing regular field '{}' of type '{}' at depth {}", nestedFieldName, nestedFieldType, depth);
                    // Regular field - add type defaults then LLM overrides
                    ObjectNode nestedFieldAttributesNode = nestedFieldObj.putObject("attributes");
                    nestedFieldAttributesNode.put("visualWidth", "S");
                    if (nestedFieldType.equalsIgnoreCase("Text") || nestedFieldType.equalsIgnoreCase("Paragraph")) {
                        nestedFieldAttributesNode.put("trim", true);
                    }
                    // Add options array for PickOne/PickList/Checkboxes fields
                    if (nestedFieldType.equalsIgnoreCase("PickOne") ||
                            nestedFieldType.equalsIgnoreCase("PickList") ||
                            nestedFieldType.equalsIgnoreCase("Checkboxes")) {
                        callback.addPickOptionsToAttributes(nestedFieldAttributesNode, nestedFieldDef);
                    }
                    // Validate and apply LLM-provided inner-field attributes
                    applyInnerFieldAttributes(nestedFieldAttributesNode, nestedFieldDef, nestedFieldName, nestedFieldType);
                }

                // Add options for all nested fields
                callback.addFieldOptions(nestedFieldObj);
            }

            LOGGER.info("Successfully built MultiField structure for '{}' with {} nested fields at depth {}",
                    currentPath, nestedFieldDefinitions.size(), depth);
        } else {
            LOGGER.info("MultiField '{}' has no nested definitions - creating empty fields array", currentPath);
            // MultiField without nested definitions - create empty fields array
            ObjectNode fieldAttributesNode = fieldObj.putObject("attributes");
            fieldAttributesNode.putArray("fields");
        }
    }

    /**
     * Handles nested List structures within MultiField.
     *
     * @param fieldObj The JSON object to build the List structure into
     * @param fieldDef The field definition containing the List structure information
     * @param depth    Current nesting depth (for logging and loop prevention)
     * @param path     Current field path (for logging and debugging)
     */
    @SuppressWarnings("unchecked")
    private void buildNestedListStructure(ObjectNode fieldObj, Map<String, Object> fieldDef, int depth, String path) {
        String fieldName = getStringValue(fieldDef, "name");
        String currentPath = path + "." + fieldName + "[List]";

        // SAFETY: Check depth limit (same as MultiField)
        if (depth > MAX_NESTING_DEPTH) {
            LOGGER.error("SAFETY STOP: Maximum nesting depth ({}) exceeded for List at path '{}'. Possible infinite loop.",
                    MAX_NESTING_DEPTH, currentPath);
            // Create minimal List structure to prevent JSON corruption
            ObjectNode fieldAttributesNode = fieldObj.putObject("attributes");
            ObjectNode innerFieldNode = fieldAttributesNode.putObject("field");
            innerFieldNode.put("fieldType", "com.krista.fields.Text");
            innerFieldNode.put("required", true);
            innerFieldNode.putArray("nlpHints");
            return;
        }

        LOGGER.info("Building nested List structure at depth {} for path '{}'", depth, currentPath);

        ObjectNode fieldAttributesNode = fieldObj.putObject("attributes");
        ObjectNode innerFieldNode = fieldAttributesNode.putObject("field");

        Object nestedInnerFieldTypeObj = fieldDef.get("innerFieldType");

        if (nestedInnerFieldTypeObj instanceof Map) {
            // List of MultiField - recursively build the nested MultiField
            Map<String, Object> nestedInnerFieldTypeMap = (Map<String, Object>) nestedInnerFieldTypeObj;
            String nestedFieldType = getStringValue(nestedInnerFieldTypeMap, "fieldType");

            LOGGER.info("List '{}' contains nested {} at depth {}", currentPath, nestedFieldType, depth);

            innerFieldNode.put("fieldType", KRISTA_FIELD_MAP.get(nestedFieldType));
            innerFieldNode.put("required", true);
            innerFieldNode.putArray("nlpHints");

            // RECURSIVE CALL: Handle nested MultiField within List
            if ("MultiField".equalsIgnoreCase(nestedFieldType)) {
                LOGGER.info("Recursing into nested MultiField within List '{}' at depth {}", currentPath, depth + 1);
                buildMultiFieldStructure(innerFieldNode, nestedInnerFieldTypeMap, depth + 1, currentPath);
            } else {
                LOGGER.info("List '{}' contains simple nested type '{}' at depth {}", currentPath, nestedFieldType, depth);
            }

            // Add options for the nested field
            callback.addFieldOptions(innerFieldNode);

            LOGGER.info("Successfully built nested List structure for '{}' at depth {}", currentPath, depth);
        } else {
            // List of simple type
            String nestedListItemType = getStringValue(fieldDef, "innerFieldType");
            LOGGER.info("List '{}' contains simple type '{}' at depth {}", currentPath, nestedListItemType, depth);

            innerFieldNode.put("fieldType", KRISTA_FIELD_MAP.get(nestedListItemType));
            innerFieldNode.put("required", true);
            innerFieldNode.putArray("nlpHints");

            ObjectNode innerAttributesNode = innerFieldNode.putObject("attributes");
            innerAttributesNode.put("visualWidth", "S");
            if ("Text".equalsIgnoreCase(nestedListItemType) || "Paragraph".equalsIgnoreCase(nestedListItemType)) {
                innerAttributesNode.put("trim", true);
            }
            // Validate and apply LLM-provided inner-field attributes
            applyInnerFieldAttributes(innerAttributesNode, fieldDef, fieldName, nestedListItemType);

            callback.addFieldOptions(innerFieldNode);
        }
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

