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

import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import app.krista.extensions.ai.studio_ai.step_json_builder.AttributeRegistry;
import app.krista.extensions.ai.studio_ai.step_json_builder.AttributeValueParser;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.KristaFieldTypeMap.KRISTA_FIELD_MAP;
import static app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.ListFieldPickOptionsBuilder.isPickTypeField;
import static app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.ManageInfoUtils.*;


/**
 * Builder class for handling List field operations in ManageInfo step.
 * Extracts List-related building logic from ManageInfoStepBuilder.
 * This class handles:
 * - Building regular List field structures
 * - Building List of MultiField structures  
 * - Building List of Entity structures
 */
public class ListFieldBuilder {

    private static final Logger LOGGER = LoggerFactory.getLogger(ListFieldBuilder.class);

    /**
     * Callback interface for methods that need to delegate back to ManageInfoStepBuilder.
     * This allows ListFieldBuilder to call methods that haven't been extracted yet.
     */
    public interface ListFieldCallback {
        void buildMultiFieldStructure(ObjectNode fieldObj, Map<String, Object> fieldDef);

        void buildListOfMultiFieldActions(ObjectNode jsonNode, Map<String, Object> infoItem, List<Map<String, Object>> fieldDefinitions);

        void buildListOfEntityActions(ObjectNode jsonNode, Map<String, Object> infoItem, List<Map<String, Object>> entitySubFields, Map<String, Object> optionsSettings);

        void buildListActions(ObjectNode jsonNode, Map<String, Object> infoItem, String innerFieldType, Map<String, Object> optionsSettings);

        void buildItemField(ObjectNode jsonNode, List<Map<String, Object>> fieldDefinitions);

        void buildItemFieldForSimpleList(ObjectNode jsonNode, String innerFieldType);

        void buildItemFieldForEntity(ObjectNode jsonNode, String entityName, List<Map<String, Object>> entitySubFields, Map<String, Object> entityMetadata);

        String detectEntityFromContextVariable(String fieldName, List<AIContextVariable> contextVariables, Map<String, Object> optionsSettings);

        Map<String, Object> extractEntityMetadataFromOptionsSettings(String entityName, Map<String, Object> optionsSettings);

        Map<String, Object> extractEntityMetadataFromContextVariable(String fieldName, List<AIContextVariable> contextVariables);
    }

    private final ListFieldCallback callback;

    public ListFieldBuilder(ListFieldCallback callback) {
        this.callback = callback;
    }

    /**
     * Main entry point for building List field structures.
     * Routes to appropriate builder based on innerFieldType.
     */
    public void buildListField(ObjectNode fieldNode, ObjectNode jsonNode, Map<String, Object> infoItem,
                               List<Map<String, Object>> identifiedEntities, Map<String, Object> optionsSettings,
                               List<AIContextVariable> contextVariables) {
        String innerFieldType = getStringValue(infoItem, "innerFieldType");
        Object innerFieldTypeObj = infoItem.get("innerFieldType");

        if (innerFieldTypeObj instanceof Map) {
            @SuppressWarnings("unchecked")
            Map<String, Object> innerFieldTypeMap = (Map<String, Object>) innerFieldTypeObj;
            String fieldTypeInMap = getStringValue(innerFieldTypeMap, "fieldType");

            // Check if this is a PickOne/PickList/Checkboxes with options (not a MultiField/Entity)
            if (isPickTypeField(fieldTypeInMap)) {
                LOGGER.info("Detected List of {} with options - routing to buildListWithPickOptions", fieldTypeInMap);
                ListFieldPickOptionsBuilder.buildListWithPickOptions(fieldNode, jsonNode, infoItem, innerFieldTypeMap, fieldTypeInMap, callback, optionsSettings);
            } else if ("MultiField".equalsIgnoreCase(fieldTypeInMap) || "Entity".equalsIgnoreCase(fieldTypeInMap)) {
                // This is a MultiField or Entity
                buildListOfMultiField(fieldNode, jsonNode, infoItem, innerFieldTypeMap,
                        identifiedEntities, optionsSettings, contextVariables);
            } else {
                // Simple type with attributes in map format (e.g., {"fieldType": "Text", "attributes": {"maxLength": 100}})
                LOGGER.info("Detected List of simple type {} with inner-field attributes - routing to buildRegularListField", fieldTypeInMap);
                buildRegularListField(fieldNode, jsonNode, infoItem, fieldTypeInMap != null ? fieldTypeInMap : innerFieldType, optionsSettings);
            }
        } else {
            buildRegularListField(fieldNode, jsonNode, infoItem, innerFieldType, optionsSettings);
        }
    }

    /**
     * Builds a regular List field with simple inner type (Text, Number, etc.).
     * Also handles Complex field types (DateTimeRange, DateRange, Address, Location).
     */
    @SuppressWarnings("unchecked")
    public void buildRegularListField(ObjectNode fieldNode, ObjectNode jsonNode, Map<String, Object> infoItem, String innerFieldType, Map<String, Object> optionsSettings) {
        // Check if this is a Complex field type that needs special handling
        if (ListFieldComplexTypeBuilder.isComplexFieldType(innerFieldType)) {
            LOGGER.info("Detected List of Complex type: {} - routing to buildListOfComplexField", innerFieldType);
            ListFieldComplexTypeBuilder.buildListOfComplexField(fieldNode, jsonNode, infoItem, innerFieldType, callback, optionsSettings);
            return;
        }

        // Extract inner-field attributes from map format if present
        Map<String, Object> innerFieldAttrs = null;
        String innerTooltip = null;
        String innerVisualWidth = null;
        List<String> innerSynonyms = null;
        Object innerFieldTypeObj = infoItem.get("innerFieldType");
        if (innerFieldTypeObj instanceof Map) {
            Map<String, Object> innerFieldTypeMap = (Map<String, Object>) innerFieldTypeObj;
            Object attrsObj = innerFieldTypeMap.get("attributes");
            if (attrsObj instanceof Map) {
                innerFieldAttrs = (Map<String, Object>) attrsObj;
            }
            innerTooltip = getStringValue(innerFieldTypeMap, "tooltip");
            innerVisualWidth = getStringValue(innerFieldTypeMap, "visualWidth");
            Object synObj = innerFieldTypeMap.get("synonyms");
            if (synObj instanceof List) {
                innerSynonyms = (List<String>) synObj;
            }
        }

        // Regular simple field types (Text, Number, Date, etc.)
        ObjectNode attributesNode = fieldNode.putObject("attributes");
        ObjectNode innerFieldNode = attributesNode.putObject("field");

        innerFieldNode.put("fieldType", innerFieldType != null ? KRISTA_FIELD_MAP.get(innerFieldType) : "com.krista.fields.Text");
        innerFieldNode.put("required", true);
        innerFieldNode.putArray("nlpHints");

        if ("MultiField".equalsIgnoreCase(innerFieldType)) {
            ObjectNode innerAttributesNode = innerFieldNode.putObject("attributes");
            innerAttributesNode.putArray("fields");
        } else {
            ObjectNode innerAttributesNode = innerFieldNode.putObject("attributes");
            // Apply type-specific defaults first
            innerAttributesNode.put("visualWidth", "S");
            if ("Text".equalsIgnoreCase(innerFieldType) || "Paragraph".equalsIgnoreCase(innerFieldType)) {
                innerAttributesNode.put("trim", true);
            }

            // Validate and apply LLM-provided inner-field attributes on top of defaults
            if (innerFieldAttrs != null && !innerFieldAttrs.isEmpty()) {
                AttributeRegistry registry = AttributeRegistry.getInstance();
                for (Map.Entry<String, Object> entry : innerFieldAttrs.entrySet()) {
                    if (registry.isAttributeSupported(innerFieldType, entry.getKey())) {
                        String expectedType = registry.getAttributeType(innerFieldType, entry.getKey());
                        Object parsed = AttributeValueParser.parseAttributeValue(entry.getKey(), entry.getValue(), expectedType);
                        if (parsed != null) {
                            innerAttributesNode.putPOJO(entry.getKey(), parsed);
                            LOGGER.info("Applied validated inner-field attribute '{}' = {} for List inner type '{}'",
                                    entry.getKey(), parsed, innerFieldType);
                        }
                    } else {
                        LOGGER.warn("Inner-field attribute '{}' not supported for type '{}' - skipping",
                                entry.getKey(), innerFieldType);
                    }
                }
            }

            // Apply universal overrides
            if (innerTooltip != null && !innerTooltip.isBlank()) {
                innerAttributesNode.put("toolTip", innerTooltip);
            }
            if (innerVisualWidth != null && !innerVisualWidth.isBlank()) {
                innerAttributesNode.put("visualWidth", innerVisualWidth);
            }

            // Add options array for PickOne/PickList/Checkboxes fields
            if (isPickTypeField(innerFieldType)) {
                addPickOptionsToAttributes(innerAttributesNode, infoItem);
            }
        }

        // Build inner field options with synonyms support
        if (innerSynonyms != null && !innerSynonyms.isEmpty()) {
            // Create a synthetic infoItem with synonyms for FieldOptionsBuilder
            Map<String, Object> syntheticItem = new java.util.HashMap<>();
            syntheticItem.put("synonyms", innerSynonyms);
            FieldOptionsBuilder.addFieldOptions(innerFieldNode, true, syntheticItem);
            LOGGER.info("Applied {} inner-field synonym(s) for List inner type '{}'", innerSynonyms.size(), innerFieldType);
        } else {
            addFieldOptions(innerFieldNode);
        }

        boolean requiredValue = getRequiredValue(infoItem);
        addFieldOptions(fieldNode, requiredValue);

        if (!jsonNode.has("parentMap")) {
            jsonNode.putObject("parentMap");
        }
        jsonNode.put("allowSystemDelete", false);

        callback.buildListActions(jsonNode, infoItem, innerFieldType, optionsSettings);
        callback.buildItemFieldForSimpleList(jsonNode, innerFieldType);
    }


    /**
     * Builds a List of MultiField structure.
     * Routes to buildListOfEntity if innerFieldType is Entity.
     */
    public void buildListOfMultiField(ObjectNode fieldNode, ObjectNode jsonNode, Map<String, Object> infoItem,
                                      Map<String, Object> innerFieldTypeObj,
                                      List<Map<String, Object>> identifiedEntities, Map<String, Object> optionsSettings,
                                      List<AIContextVariable> contextVariables) {
        String innerFieldTypeValue = getStringValue(innerFieldTypeObj, "fieldType");
        if ("Entity".equalsIgnoreCase(innerFieldTypeValue)) {
            LOGGER.info("Detected List of Entity - routing to buildListOfEntity");
            ListFieldEntityBuilder.buildListOfEntity(fieldNode, jsonNode, infoItem, innerFieldTypeObj, identifiedEntities, optionsSettings, contextVariables, callback);
            return;
        }

        ListFieldMultiFieldBuilder.buildListOfMultiField(fieldNode, jsonNode, infoItem, innerFieldTypeObj, callback);
    }
}

