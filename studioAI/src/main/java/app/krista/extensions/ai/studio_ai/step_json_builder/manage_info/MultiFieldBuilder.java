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

import static app.krista.extensions.ai.studio_ai.constants.Constants.*;
import static app.krista.extensions.ai.studio_ai.constants.KristaFieldTypeMap.KRISTA_FIELD_MAP;
import static app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.ManageInfoUtils.*;

/**
 * Builder for standalone MultiField structures in ManageInfo step.
 * Handles building field structure and subFieldValues for MultiField operations.
 */
public class MultiFieldBuilder {

    private static final Logger LOGGER = LoggerFactory.getLogger(MultiFieldBuilder.class);
    private static final int MAX_NESTING_DEPTH = 20;

    private final MultiFieldBuilderCallback callback;

    /**
     * Callback interface for operations that require access to parent builder.
     */
    public interface MultiFieldBuilderCallback {
        void addFieldOptions(ObjectNode fieldObj);
        void addFieldOptions(ObjectNode fieldObj, boolean required);
        void addPickOptionsToAttributes(ObjectNode attributesNode, Map<String, Object> fieldDef);
    }

    public MultiFieldBuilder(MultiFieldBuilderCallback callback) {
        this.callback = callback;
    }

    /**
     * Builds the complete MultiField structure including nested fields and subFieldValues.
     *
     * @param fieldNode          The field JSON node to build the MultiField structure into
     * @param jsonNode           The root JSON node for adding parentMap, allowSystemDelete, and subFieldValues
     * @param infoItem           The infoItem containing field definitions and values
     * @param identifiedEntities List of identified entities for enriching Entity subfields
     * @param optionsSettings    Options settings containing entity metadata
     */
    @SuppressWarnings("unchecked")
    public void buildMultiField(ObjectNode fieldNode, ObjectNode jsonNode, Map<String, Object> infoItem,
                                List<Map<String, Object>> identifiedEntities, Map<String, Object> optionsSettings) {
        LOGGER.info("Processing standalone MultiField");

        ObjectNode attributesNode = fieldNode.putObject("attributes");
        ArrayNode fieldsArray = attributesNode.putArray("fields");

        Object innerFieldTypeObj = infoItem.get("innerFieldType");
        ObjectNode subFieldValuesNode = jsonNode.putObject("subFieldValues");

        if (innerFieldTypeObj instanceof List) {
            List<Map<String, Object>> innerFields = (List<Map<String, Object>>) innerFieldTypeObj;
            LOGGER.info("Processing {} subfields in standalone MultiField", innerFields.size());

            for (Map<String, Object> innerField : innerFields) {
                String fieldName = getStringValue(innerField, "name");
                String innerFieldType = getStringValue(innerField, "fieldType");

                LOGGER.debug("Processing subfield '{}' of type '{}'", fieldName, innerFieldType);

                buildMultiFieldSubFieldStructure(fieldsArray, innerField, fieldName, innerFieldType, 0,
                        identifiedEntities, optionsSettings);
                buildMultiFieldSubFieldValues(subFieldValuesNode, innerField, "", 0);
            }
        } else if (innerFieldTypeObj instanceof Map) {
            Map<String, Object> nestedMultiFieldDef = (Map<String, Object>) innerFieldTypeObj;
            String nestedFieldType = getStringValue(nestedMultiFieldDef, "fieldType");

            if ("MultiField".equalsIgnoreCase(nestedFieldType)) {
                LOGGER.info("Processing nested MultiField as single object");

                String nestedFieldName = getStringValue(nestedMultiFieldDef, "name");
                if (nestedFieldName == null || nestedFieldName.isEmpty()) {
                    nestedFieldName = "MultiField1";
                    LOGGER.debug("No name provided for nested MultiField, using default: '{}'", nestedFieldName);
                }

                buildMultiFieldSubFieldStructure(fieldsArray, nestedMultiFieldDef, nestedFieldName, nestedFieldType, 0,
                        identifiedEntities, optionsSettings);

                Object innerFieldsObj = nestedMultiFieldDef.get("innerFieldType");
                if (innerFieldsObj instanceof List) {
                    List<Map<String, Object>> innerFields = (List<Map<String, Object>>) innerFieldsObj;
                    LOGGER.debug("Processing {} inner fields of nested MultiField '{}'", innerFields.size(), nestedFieldName);

                    for (Map<String, Object> innerFieldDef : innerFields) {
                        buildMultiFieldSubFieldValues(subFieldValuesNode, innerFieldDef, nestedFieldName, 0);
                    }
                }
            } else {
                LOGGER.warn("innerFieldType is a Map but not a MultiField - creating empty structure");
            }
        } else {
            LOGGER.warn("innerFieldType is not a List or Map for standalone MultiField - creating empty structure");
        }

        boolean requiredValue = getRequiredValue(infoItem);
        callback.addFieldOptions(fieldNode, requiredValue);

        jsonNode.putObject("parentMap");
        jsonNode.put("allowSystemDelete", false);

        LOGGER.info("Completed standalone MultiField processing with required={}", requiredValue);
    }

    /**
     * Recursively builds the field structure for a subfield within a standalone MultiField.
     */
    @SuppressWarnings("unchecked")
    public void buildMultiFieldSubFieldStructure(ArrayNode fieldsArray, Map<String, Object> fieldDef,
                                                  String fieldName, String fieldType, int depth,
                                                  List<Map<String, Object>> identifiedEntities,
                                                  Map<String, Object> optionsSettings) {
        if (depth > MAX_NESTING_DEPTH) {
            LOGGER.error("SAFETY STOP: Maximum nesting depth ({}) exceeded for MultiField subfield '{}'.",
                    MAX_NESTING_DEPTH, fieldName);
            return;
        }

        LOGGER.debug("Building field structure for '{}' of type '{}' at depth {}", fieldName, fieldType, depth);

        ObjectNode fieldObj = fieldsArray.addObject();
        fieldObj.put("name", fieldName);

        String kristaFieldType = "Entity".equalsIgnoreCase(fieldType) ?
                "com.krista.fields.EntityReference" : KRISTA_FIELD_MAP.get(fieldType);
        fieldObj.put("fieldType", kristaFieldType);

        if ("Entity".equalsIgnoreCase(fieldType)) {
            buildEntitySubField(fieldObj, fieldDef, fieldName, identifiedEntities, optionsSettings);
        } else if ("MultiField".equalsIgnoreCase(fieldType)) {
            buildNestedMultiFieldStructure(fieldObj, fieldDef, fieldName, depth, identifiedEntities, optionsSettings);
        } else if ("List".equalsIgnoreCase(fieldType)) {
            buildListSubFieldStructure(fieldObj, fieldDef, fieldName, depth, identifiedEntities, optionsSettings);
        } else {
            buildSimpleFieldStructure(fieldObj, fieldDef, fieldName, fieldType);
        }

        LOGGER.debug("Completed field structure for '{}' at depth {}", fieldName, depth);
    }

    /**
     * Builds Entity subfield structure with metadata enrichment.
     */
    private void buildEntitySubField(ObjectNode fieldObj, Map<String, Object> fieldDef, String fieldName,
                                     List<Map<String, Object>> identifiedEntities, Map<String, Object> optionsSettings) {
        LOGGER.debug("Processing Entity subfield '{}' - enriching with metadata", fieldName);

        String entityName = getStringValue(fieldDef, ENTITY_NAME);
        if (entityName != null && identifiedEntities != null && optionsSettings != null) {
            Map<String, Object> matchedEntity = null;
            for (Map<String, Object> entity : identifiedEntities) {
                if (entityName.equalsIgnoreCase((String) entity.get(ENTITY_NAME))) {
                    matchedEntity = entity;
                    break;
                }
            }

            if (matchedEntity != null) {
                try {
                    Map<String, Object> entityMetadata = EntityMetadataUtils.extractEntityMetadata(
                            entityName,
                            (String) matchedEntity.get(CATALOG_TYPE),
                            (String) matchedEntity.get(ECOSYSTEM_NAME),
                            (String) matchedEntity.get(DOMAIN_NAME),
                            optionsSettings
                    );

                    if (entityMetadata != null) {
                        ObjectNode attributesNode = fieldObj.putObject("attributes");
                        EntityInfoItemAIAssistBuilder.buildEntityAttributes(attributesNode, entityMetadata);
                        callback.addFieldOptions(fieldObj);
                        LOGGER.debug("Successfully enriched Entity subfield '{}' with metadata", fieldName);
                    } else {
                        LOGGER.warn("Failed to extract metadata for Entity '{}'", entityName);
                    }
                } catch (Exception e) {
                    LOGGER.error("Error enriching Entity subfield '{}': {}", fieldName, e.getMessage(), e);
                }
            } else {
                LOGGER.warn("Entity '{}' not found in identified entities", entityName);
            }
        } else {
            LOGGER.warn("Missing entityName or metadata for Entity subfield '{}'", fieldName);
        }
    }

    /**
     * Builds nested MultiField structure recursively.
     */
    @SuppressWarnings("unchecked")
    private void buildNestedMultiFieldStructure(ObjectNode fieldObj, Map<String, Object> fieldDef, String fieldName,
                                                 int depth, List<Map<String, Object>> identifiedEntities,
                                                 Map<String, Object> optionsSettings) {
        LOGGER.debug("Processing nested MultiField '{}'", fieldName);

        ObjectNode fieldAttributesNode = fieldObj.putObject("attributes");
        ArrayNode nestedFieldsArray = fieldAttributesNode.putArray("fields");

        Object nestedInnerFieldTypeObj = fieldDef.get("innerFieldType");
        if (nestedInnerFieldTypeObj instanceof List) {
            List<Map<String, Object>> nestedFields = (List<Map<String, Object>>) nestedInnerFieldTypeObj;
            LOGGER.debug("Nested MultiField '{}' contains {} subfields", fieldName, nestedFields.size());

            for (Map<String, Object> nestedFieldDef : nestedFields) {
                String nestedFieldName = getStringValue(nestedFieldDef, "name");
                String nestedFieldType = getStringValue(nestedFieldDef, "fieldType");
                buildMultiFieldSubFieldStructure(nestedFieldsArray, nestedFieldDef, nestedFieldName, nestedFieldType,
                        depth + 1, identifiedEntities, optionsSettings);
            }
        } else {
            LOGGER.debug("Nested MultiField '{}' has no subfields - creating empty fields array", fieldName);
        }

        callback.addFieldOptions(fieldObj);
    }

    /**
     * Builds List field structure within MultiField.
     */
    @SuppressWarnings("unchecked")
    private void buildListSubFieldStructure(ObjectNode fieldObj, Map<String, Object> fieldDef, String fieldName,
                                            int depth, List<Map<String, Object>> identifiedEntities,
                                            Map<String, Object> optionsSettings) {
        LOGGER.debug("Processing List field '{}'", fieldName);

        ObjectNode fieldAttributesNode = fieldObj.putObject("attributes");
        ObjectNode innerFieldNode = fieldAttributesNode.putObject("field");

        Object innerFieldTypeObj = fieldDef.get("innerFieldType");

        if (innerFieldTypeObj instanceof Map) {
            Map<String, Object> innerFieldTypeMap = (Map<String, Object>) innerFieldTypeObj;
            String innerType = getStringValue(innerFieldTypeMap, "fieldType");

            if ("Entity".equalsIgnoreCase(innerType)) {
                buildListOfEntityInnerField(innerFieldNode, innerFieldTypeMap, fieldName, identifiedEntities, optionsSettings);
            } else {
                LOGGER.debug("Processing List with complex inner type '{}' for field '{}'", innerType, fieldName);
                innerFieldNode.put("fieldType", KRISTA_FIELD_MAP.getOrDefault(innerType, "com.krista.fields.Text"));
                innerFieldNode.put("required", true);
                innerFieldNode.putArray("nlpHints");

                ObjectNode innerAttributesNode = innerFieldNode.putObject("attributes");
                innerAttributesNode.put("visualWidth", "S");

                callback.addFieldOptions(innerFieldNode);
            }
        } else {
            String listInnerFieldType = (String) innerFieldTypeObj;
            LOGGER.debug("Processing List with simple inner type '{}' for field '{}'", listInnerFieldType, fieldName);

            innerFieldNode.put("fieldType", KRISTA_FIELD_MAP.getOrDefault(listInnerFieldType, "com.krista.fields.Text"));
            innerFieldNode.put("required", true);
            innerFieldNode.putArray("nlpHints");

            ObjectNode innerAttributesNode = innerFieldNode.putObject("attributes");
            innerAttributesNode.put("visualWidth", "S");
            if ("Text".equalsIgnoreCase(listInnerFieldType) || "Paragraph".equalsIgnoreCase(listInnerFieldType)) {
                innerAttributesNode.put("trim", true);
            }
            if (listInnerFieldType.equalsIgnoreCase("PickOne") ||
                    listInnerFieldType.equalsIgnoreCase("PickList") ||
                    listInnerFieldType.equalsIgnoreCase("Checkboxes")) {
                callback.addPickOptionsToAttributes(innerAttributesNode, fieldDef);
            }

            callback.addFieldOptions(innerFieldNode);
        }

        callback.addFieldOptions(fieldObj);
    }

    /**
     * Builds List of Entity inner field structure.
     */
    @SuppressWarnings("unchecked")
    private void buildListOfEntityInnerField(ObjectNode innerFieldNode, Map<String, Object> innerFieldTypeMap,
                                              String fieldName, List<Map<String, Object>> identifiedEntities,
                                              Map<String, Object> optionsSettings) {
        LOGGER.debug("Processing List of Entity inside MultiField for field '{}'", fieldName);

        innerFieldNode.put("fieldType", "com.krista.fields.EntityReference");
        innerFieldNode.put("required", true);
        innerFieldNode.putArray("nlpHints");

        String entityName = getStringValue(innerFieldTypeMap, ENTITY_NAME);
        if (entityName != null && identifiedEntities != null && optionsSettings != null) {
            Map<String, Object> matchedEntity = null;
            for (Map<String, Object> entity : identifiedEntities) {
                if (entityName.equalsIgnoreCase((String) entity.get(ENTITY_NAME))) {
                    matchedEntity = entity;
                    break;
                }
            }

            if (matchedEntity != null) {
                try {
                    Map<String, Object> entityMetadata = EntityMetadataUtils.extractEntityMetadata(
                            entityName,
                            (String) matchedEntity.get(CATALOG_TYPE),
                            (String) matchedEntity.get(ECOSYSTEM_NAME),
                            (String) matchedEntity.get(DOMAIN_NAME),
                            optionsSettings
                    );

                    if (entityMetadata != null) {
                        ObjectNode innerAttributesNode = innerFieldNode.putObject("attributes");
                        EntityInfoItemAIAssistBuilder.buildEntityAttributes(innerAttributesNode, entityMetadata);
                        LOGGER.debug("Successfully enriched List of Entity '{}' with metadata for entity '{}'",
                                fieldName, entityName);
                    } else {
                        LOGGER.warn("Failed to extract metadata for List of Entity '{}' with entity '{}'",
                                fieldName, entityName);
                        ObjectNode innerAttributesNode = innerFieldNode.putObject("attributes");
                        innerAttributesNode.put("visualWidth", "M");
                    }
                } catch (Exception e) {
                    LOGGER.error("Error enriching List of Entity '{}': {}", fieldName, e.getMessage(), e);
                    ObjectNode innerAttributesNode = innerFieldNode.putObject("attributes");
                    innerAttributesNode.put("visualWidth", "M");
                }
            } else {
                LOGGER.warn("Entity '{}' not found in identified entities for List field '{}'", entityName, fieldName);
                ObjectNode innerAttributesNode = innerFieldNode.putObject("attributes");
                innerAttributesNode.put("visualWidth", "M");
            }
        } else {
            LOGGER.warn("Missing entityName or metadata for List of Entity field '{}'", fieldName);
            ObjectNode innerAttributesNode = innerFieldNode.putObject("attributes");
            innerAttributesNode.put("visualWidth", "M");
        }

        callback.addFieldOptions(innerFieldNode);
    }

    /**
     * Builds simple field structure (Text, Number, Email, etc.).
     */
    private void buildSimpleFieldStructure(ObjectNode fieldObj, Map<String, Object> fieldDef,
                                           String fieldName, String fieldType) {
        LOGGER.debug("Processing simple field '{}' of type '{}'", fieldName, fieldType);

        ObjectNode fieldAttributesNode = fieldObj.putObject("attributes");
        fieldAttributesNode.put("visualWidth", "S");
        if ("Text".equalsIgnoreCase(fieldType) || "Paragraph".equalsIgnoreCase(fieldType)) {
            fieldAttributesNode.put("trim", true);
        }
        if (fieldType.equalsIgnoreCase("PickOne") ||
                fieldType.equalsIgnoreCase("PickList") ||
                fieldType.equalsIgnoreCase("Checkboxes")) {
            callback.addPickOptionsToAttributes(fieldAttributesNode, fieldDef);
        }

        callback.addFieldOptions(fieldObj);
    }

    /**
     * Recursively builds subFieldValues entries for fields within a standalone MultiField.
     */
    @SuppressWarnings("unchecked")
    public void buildMultiFieldSubFieldValues(ObjectNode subFieldValuesNode, Map<String, Object> fieldDef,
                                               String parentPath, int depth) {
        if (depth > MAX_NESTING_DEPTH) {
            LOGGER.error("SAFETY STOP: Maximum nesting depth ({}) exceeded for subFieldValues.", MAX_NESTING_DEPTH);
            return;
        }

        String fieldName = getStringValue(fieldDef, "name");
        String fieldType = getStringValue(fieldDef, "fieldType");
        Object fieldValueObj = fieldDef.get("fieldValue");
        String fieldValueType = getStringValue(fieldDef, "fieldValueType");

        // Convert field name to camelCase for dot notation (e.g., "City" -> "city", "PostalCode" -> "postalCode")
        String camelCaseFieldName = toCamelCase(fieldName);
        String fieldPath = parentPath.isEmpty() ? camelCaseFieldName : parentPath + "." + camelCaseFieldName;

        LOGGER.debug("Processing subFieldValues for '{}' (type: {}, valueType: {}) at depth {}",
                fieldPath, fieldType, fieldValueType, depth);

        // Delegate to MultiFieldSubFieldValueProcessor
        MultiFieldSubFieldValueProcessor.SubFieldValueCallback recursiveCallback = this::buildMultiFieldSubFieldValues;

        if ("Entity".equalsIgnoreCase(fieldType) || "EntityReference".equalsIgnoreCase(fieldType)) {
            MultiFieldSubFieldValueProcessor.processEntitySubFieldValues(subFieldValuesNode, fieldDef, fieldPath, depth, recursiveCallback);
        } else if ("MultiField".equalsIgnoreCase(fieldType)) {
            MultiFieldSubFieldValueProcessor.processNestedMultiFieldSubFieldValues(subFieldValuesNode, fieldDef, fieldPath, depth, recursiveCallback);
        } else if ("List".equalsIgnoreCase(fieldType)) {
            MultiFieldSubFieldValueProcessor.processListSubFieldValues(subFieldValuesNode, fieldDef, fieldPath, fieldValueObj);
        } else if (isComplexFieldType(fieldType)) {
            // Handle complex fields (Address, Location, DateRange, DateTimeRange) with innerFieldType
            MultiFieldSubFieldValueProcessor.processComplexFieldSubFieldValues(subFieldValuesNode, fieldDef, fieldPath, depth, recursiveCallback);
        } else if (("PickList".equalsIgnoreCase(fieldType) || "Checkboxes".equalsIgnoreCase(fieldType)) && fieldValueObj != null) {
            MultiFieldSubFieldValueProcessor.processPickListSubFieldValues(subFieldValuesNode, fieldPath, fieldValueObj);
        } else if (fieldValueObj != null) {
            MultiFieldSubFieldValueProcessor.processSimpleSubFieldValues(subFieldValuesNode, fieldPath, fieldType, fieldValueObj, fieldValueType);
        } else {
            LOGGER.debug("Skipping subFieldValue for '{}' - no value provided", fieldPath);
        }
    }
}

