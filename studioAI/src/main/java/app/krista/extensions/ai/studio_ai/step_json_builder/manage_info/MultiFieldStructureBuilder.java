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

        LOGGER.debug("Building MultiField structure at depth {} for path '{}'", depth, currentPath);

        Object innerFieldTypeObj = fieldDef.get("innerFieldType");

        if (innerFieldTypeObj instanceof List) {
            List<Map<String, Object>> nestedFieldDefinitions = (List<Map<String, Object>>) innerFieldTypeObj;
            LOGGER.debug("MultiField '{}' contains {} nested field definitions", currentPath, nestedFieldDefinitions.size());

            // This MultiField has nested field definitions
            ObjectNode fieldAttributesNode = fieldObj.putObject("attributes");
            ArrayNode fieldsArray = fieldAttributesNode.putArray("fields");

            for (int i = 0; i < nestedFieldDefinitions.size(); i++) {
                Map<String, Object> nestedFieldDef = nestedFieldDefinitions.get(i);
                ObjectNode nestedFieldObj = fieldsArray.addObject();
                String nestedFieldName = getStringValue(nestedFieldDef, "name");
                String nestedFieldType = getStringValue(nestedFieldDef, "fieldType");

                LOGGER.debug("Processing nested field [{}/{}]: name='{}', type='{}' at path '{}'",
                        i + 1, nestedFieldDefinitions.size(), nestedFieldName, nestedFieldType, currentPath);

                nestedFieldObj.put("name", nestedFieldName);
                nestedFieldObj.put("fieldType", KRISTA_FIELD_MAP.get(nestedFieldType));

                // RECURSIVE CALL: Handle any level of nesting
                if ("MultiField".equalsIgnoreCase(nestedFieldType)) {
                    LOGGER.debug("Recursing into nested MultiField '{}' at depth {}", nestedFieldName, depth + 1);
                    // This nested field is also a MultiField - recurse!
                    buildMultiFieldStructure(nestedFieldObj, nestedFieldDef, depth + 1, currentPath);
                } else if ("List".equalsIgnoreCase(nestedFieldType)) {
                    LOGGER.debug("Processing nested List field '{}' at depth {}", nestedFieldName, depth + 1);
                    // Handle nested List fields
                    buildNestedListStructure(nestedFieldObj, nestedFieldDef, depth + 1, currentPath);
                } else {
                    LOGGER.debug("Processing regular field '{}' of type '{}' at depth {}", nestedFieldName, nestedFieldType, depth);
                    // Regular field - add simple attributes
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
                }

                // Add options for all nested fields
                callback.addFieldOptions(nestedFieldObj);
            }

            LOGGER.debug("Successfully built MultiField structure for '{}' with {} nested fields at depth {}",
                    currentPath, nestedFieldDefinitions.size(), depth);
        } else {
            LOGGER.debug("MultiField '{}' has no nested definitions - creating empty fields array", currentPath);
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

        LOGGER.debug("Building nested List structure at depth {} for path '{}'", depth, currentPath);

        ObjectNode fieldAttributesNode = fieldObj.putObject("attributes");
        ObjectNode innerFieldNode = fieldAttributesNode.putObject("field");

        Object nestedInnerFieldTypeObj = fieldDef.get("innerFieldType");

        if (nestedInnerFieldTypeObj instanceof Map) {
            // List of MultiField - recursively build the nested MultiField
            Map<String, Object> nestedInnerFieldTypeMap = (Map<String, Object>) nestedInnerFieldTypeObj;
            String nestedFieldType = getStringValue(nestedInnerFieldTypeMap, "fieldType");

            LOGGER.debug("List '{}' contains nested {} at depth {}", currentPath, nestedFieldType, depth);

            innerFieldNode.put("fieldType", KRISTA_FIELD_MAP.get(nestedFieldType));
            innerFieldNode.put("required", true);
            innerFieldNode.putArray("nlpHints");

            // RECURSIVE CALL: Handle nested MultiField within List
            if ("MultiField".equalsIgnoreCase(nestedFieldType)) {
                LOGGER.debug("Recursing into nested MultiField within List '{}' at depth {}", currentPath, depth + 1);
                buildMultiFieldStructure(innerFieldNode, nestedInnerFieldTypeMap, depth + 1, currentPath);
            } else {
                LOGGER.debug("List '{}' contains simple nested type '{}' at depth {}", currentPath, nestedFieldType, depth);
            }

            // Add options for the nested field
            callback.addFieldOptions(innerFieldNode);

            LOGGER.debug("Successfully built nested List structure for '{}' at depth {}", currentPath, depth);
        } else {
            // List of simple type
            String nestedListItemType = getStringValue(fieldDef, "innerFieldType");
            LOGGER.debug("List '{}' contains simple type '{}' at depth {}", currentPath, nestedListItemType, depth);

            innerFieldNode.put("fieldType", KRISTA_FIELD_MAP.get(nestedListItemType));
            innerFieldNode.put("required", true);
            innerFieldNode.putArray("nlpHints");

            ObjectNode innerAttributesNode = innerFieldNode.putObject("attributes");
            innerAttributesNode.put("visualWidth", "S");
            if ("Text".equalsIgnoreCase(nestedListItemType) || "Paragraph".equalsIgnoreCase(nestedListItemType)) {
                innerAttributesNode.put("trim", true);
            }

            callback.addFieldOptions(innerFieldNode);
        }
    }
}

