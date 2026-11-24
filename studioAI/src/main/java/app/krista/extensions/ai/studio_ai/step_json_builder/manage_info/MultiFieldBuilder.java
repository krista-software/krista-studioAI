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

    private Map<String, Object> optionsSettings; // Store optionsSettings for timezone access
    private List<AIContextVariable> contextVariables; // Store context variables for entity metadata lookup
    private AIContextVariable parentMultiFieldVar; // The parent MultiField context variable being processed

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
        buildMultiField(fieldNode, jsonNode, infoItem, identifiedEntities, optionsSettings, null);
    }

    @SuppressWarnings("unchecked")
    public void buildMultiField(ObjectNode fieldNode, ObjectNode jsonNode, Map<String, Object> infoItem,
                                List<Map<String, Object>> identifiedEntities, Map<String, Object> optionsSettings,
                                List<AIContextVariable> contextVariables) {
        LOGGER.info("Processing standalone MultiField");

        // Store optionsSettings for timezone access in nested methods
        this.optionsSettings = optionsSettings;
        this.contextVariables = contextVariables;

        // Find the parent MultiField context variable for name resolution
        this.parentMultiFieldVar = findParentMultiFieldInContext(infoItem, contextVariables);
        if (this.parentMultiFieldVar != null) {
            LOGGER.info("Found parent MultiField context variable: '{}'", this.parentMultiFieldVar.getName());
        }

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

                // Resolve field name against context variables to get exact casing
                String resolvedName = resolveFieldNameFromContext(fieldName, "");
                LOGGER.info("Processing subfield '{}' (resolved: '{}') of type '{}'", fieldName, resolvedName, innerFieldType);

                buildMultiFieldSubFieldStructure(fieldsArray, innerField, resolvedName, innerFieldType, 0,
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
                    LOGGER.info("No name provided for nested MultiField, using default: '{}'", nestedFieldName);
                } else {
                    nestedFieldName = resolveFieldNameFromContext(nestedFieldName, "");
                }

                buildMultiFieldSubFieldStructure(fieldsArray, nestedMultiFieldDef, nestedFieldName, nestedFieldType, 0,
                        identifiedEntities, optionsSettings);

                Object innerFieldsObj = nestedMultiFieldDef.get("innerFieldType");
                if (innerFieldsObj instanceof List) {
                    List<Map<String, Object>> innerFields = (List<Map<String, Object>>) innerFieldsObj;
                    LOGGER.info("Processing {} inner fields of nested MultiField '{}'", innerFields.size(), nestedFieldName);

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

        // CRITICAL FIX: Only create parentMap if it doesn't already exist
        // EntityFieldBuilder.buildNestedParentMap() may have already built it for entity subfields
        if (!jsonNode.has("parentMap")) {
            jsonNode.putObject("parentMap");
        }

        // Only set allowSystemDelete if not already set
        if (!jsonNode.has("allowSystemDelete")) {
            jsonNode.put("allowSystemDelete", false);
        }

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

        LOGGER.info("Building field structure for '{}' of type '{}' at depth {}", fieldName, fieldType, depth);

        ObjectNode fieldObj = fieldsArray.addObject();
        fieldObj.put("name", fieldName);

        String kristaFieldType = "Entity".equalsIgnoreCase(fieldType) ?
                "com.krista.fields.EntityReference" : KRISTA_FIELD_MAP.get(fieldType);
        fieldObj.put("fieldType", kristaFieldType);

        if ("Entity".equalsIgnoreCase(fieldType)) {
            buildEntitySubField(fieldObj, fieldDef, fieldName, identifiedEntities, optionsSettings);
        } else if ("EntityReference".equalsIgnoreCase(fieldType)) {
            buildEntityReferenceSubField(fieldObj, fieldDef, fieldName);
        } else if ("MultiField".equalsIgnoreCase(fieldType)) {
            buildNestedMultiFieldStructure(fieldObj, fieldDef, fieldName, depth, identifiedEntities, optionsSettings);
        } else if ("List".equalsIgnoreCase(fieldType)) {
            buildListSubFieldStructure(fieldObj, fieldDef, fieldName, depth, identifiedEntities, optionsSettings);
        } else if (isComplexFieldType(fieldType)) {
            buildComplexFieldSubFieldStructure(fieldObj, fieldName, fieldType);
        } else {
            buildSimpleFieldStructure(fieldObj, fieldDef, fieldName, fieldType);
        }

        LOGGER.info("Completed field structure for '{}' at depth {}", fieldName, depth);
    }

    /**
     * Builds Entity subfield structure with metadata enrichment.
     */
    private void buildEntitySubField(ObjectNode fieldObj, Map<String, Object> fieldDef, String fieldName,
                                     List<Map<String, Object>> identifiedEntities, Map<String, Object> optionsSettings) {
        LOGGER.info("Processing Entity subfield '{}' - enriching with metadata", fieldName);

        String entityName = getStringValue(fieldDef, ENTITY_NAME);
        if (entityName != null && identifiedEntities != null && optionsSettings != null) {
            Map<String, Object> matchedEntity = null;
            String trimmedEntityName = entityName.trim();
            for (Map<String, Object> entity : identifiedEntities) {
                String candidateName = (String) entity.get(ENTITY_NAME);
                if (candidateName != null && trimmedEntityName.equalsIgnoreCase(candidateName.trim())) {
                    matchedEntity = entity;
                    break;
                }
            }

            if (matchedEntity != null) {
                try {
                    // Extract LLM's choice of definition source from fieldDef (if present)
                    String preferredInvokerId = getStringValue(fieldDef, INVOKER_ID);
                    String preferredCatalogId = getStringValue(fieldDef, CATALOG_ID);
                    String storeInvokerId = getStringValue(fieldDef, STORE_INVOKER_ID);

                    Map<String, Object> entityMetadata = EntityMetadataUtils.extractEntityMetadata(
                            entityName,
                            (String) matchedEntity.get(CATALOG_TYPE),
                            (String) matchedEntity.get(ECOSYSTEM_NAME),
                            (String) matchedEntity.get(DOMAIN_NAME),
                            optionsSettings,
                            preferredInvokerId,  // Pass LLM's choice if present
                            preferredCatalogId   // Pass LLM's choice if present
                    );

                    if (entityMetadata != null) {
                        // Add storeInvokerId if present (store source - optional)
                        if (storeInvokerId != null) {
                            entityMetadata.put(STORE_INVOKER_ID, storeInvokerId);
                            LOGGER.info("Using LLM-identified storeInvokerId: {} for entity subfield '{}'", storeInvokerId, fieldName);
                        }
                        ObjectNode attributesNode = fieldObj.putObject("attributes");
                        EntityInfoItemAIAssistBuilder.buildEntityAttributes(attributesNode, entityMetadata);
                        callback.addFieldOptions(fieldObj);
                        LOGGER.info("Successfully enriched Entity subfield '{}' with metadata", fieldName);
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
        LOGGER.info("Processing nested MultiField '{}'", fieldName);

        ObjectNode fieldAttributesNode = fieldObj.putObject("attributes");
        ArrayNode nestedFieldsArray = fieldAttributesNode.putArray("fields");

        Object nestedInnerFieldTypeObj = fieldDef.get("innerFieldType");
        if (nestedInnerFieldTypeObj instanceof List) {
            List<Map<String, Object>> nestedFields = (List<Map<String, Object>>) nestedInnerFieldTypeObj;
            LOGGER.info("Nested MultiField '{}' contains {} subfields", fieldName, nestedFields.size());

            for (Map<String, Object> nestedFieldDef : nestedFields) {
                String nestedFieldName = getStringValue(nestedFieldDef, "name");
                String nestedFieldType = getStringValue(nestedFieldDef, "fieldType");
                // Resolve name against context: fieldName is the parent MultiField name
                nestedFieldName = resolveFieldNameFromContext(nestedFieldName, fieldName);
                buildMultiFieldSubFieldStructure(nestedFieldsArray, nestedFieldDef, nestedFieldName, nestedFieldType,
                        depth + 1, identifiedEntities, optionsSettings);
            }
        } else {
            LOGGER.info("Nested MultiField '{}' has no subfields - creating empty fields array", fieldName);
        }

        callback.addFieldOptions(fieldObj);
    }

    /**
     * Builds List field structure within MultiField.
     * Validates and applies LLM-provided inner-field attributes on top of type defaults.
     */
    @SuppressWarnings("unchecked")
    private void buildListSubFieldStructure(ObjectNode fieldObj, Map<String, Object> fieldDef, String fieldName,
                                            int depth, List<Map<String, Object>> identifiedEntities,
                                            Map<String, Object> optionsSettings) {
        LOGGER.info("Processing List field '{}'", fieldName);

        ObjectNode fieldAttributesNode = fieldObj.putObject("attributes");
        ObjectNode innerFieldNode = fieldAttributesNode.putObject("field");

        Object innerFieldTypeObj = fieldDef.get("innerFieldType");

        // Handle missing innerFieldType - default to Text
        if (innerFieldTypeObj == null) {
            LOGGER.warn("List field '{}' is missing innerFieldType - defaulting to Text", fieldName);
            innerFieldNode.put("fieldType", "com.krista.fields.Text");
            innerFieldNode.put("required", true);
            innerFieldNode.putArray("nlpHints");

            ObjectNode innerAttributesNode = innerFieldNode.putObject("attributes");
            innerAttributesNode.put("visualWidth", "S");
            innerAttributesNode.put("trim", true);
            return;
        }

        if (innerFieldTypeObj instanceof Map) {
            Map<String, Object> innerFieldTypeMap = (Map<String, Object>) innerFieldTypeObj;
            String innerType = getStringValue(innerFieldTypeMap, "fieldType");

            if ("Entity".equalsIgnoreCase(innerType)) {
                buildListOfEntityInnerField(innerFieldNode, innerFieldTypeMap, fieldName, identifiedEntities, optionsSettings);
            } else {
                LOGGER.info("Processing List with inner type '{}' for field '{}'", innerType, fieldName);
                innerFieldNode.put("fieldType", KRISTA_FIELD_MAP.getOrDefault(innerType, "com.krista.fields.Text"));
                innerFieldNode.put("required", true);
                innerFieldNode.putArray("nlpHints");

                ObjectNode innerAttributesNode = innerFieldNode.putObject("attributes");
                // Apply type-specific defaults first
                innerAttributesNode.put("visualWidth", "S");
                if ("Text".equalsIgnoreCase(innerType) || "Paragraph".equalsIgnoreCase(innerType)) {
                    innerAttributesNode.put("trim", true);
                }
                if ("PickOne".equalsIgnoreCase(innerType) ||
                        "PickList".equalsIgnoreCase(innerType) ||
                        "Checkboxes".equalsIgnoreCase(innerType)) {
                    callback.addPickOptionsToAttributes(innerAttributesNode, innerFieldTypeMap);
                }

                // Validate and apply LLM-provided inner-field attributes on top of defaults
                Object attrsObj = innerFieldTypeMap.get("attributes");
                if (attrsObj instanceof Map) {
                    Map<String, Object> innerAttrs = (Map<String, Object>) attrsObj;
                    AttributeRegistry registry = AttributeRegistry.getInstance();
                    for (Map.Entry<String, Object> entry : innerAttrs.entrySet()) {
                        if (registry.isAttributeSupported(innerType, entry.getKey())) {
                            String expectedType = registry.getAttributeType(innerType, entry.getKey());
                            Object parsed = AttributeValueParser.parseAttributeValue(entry.getKey(), entry.getValue(), expectedType);
                            if (parsed != null) {
                                innerAttributesNode.putPOJO(entry.getKey(), parsed);
                                LOGGER.info("Applied validated inner-field attribute '{}' = {} for List inner type '{}' in field '{}'",
                                        entry.getKey(), parsed, innerType, fieldName);
                            }
                        } else {
                            LOGGER.warn("Inner-field attribute '{}' not supported for type '{}' in List field '{}' - skipping",
                                    entry.getKey(), innerType, fieldName);
                        }
                    }
                }

                // Apply universal overrides (tooltip, visualWidth)
                String innerTooltip = getStringValue(innerFieldTypeMap, "tooltip");
                if (innerTooltip != null && !innerTooltip.isBlank()) {
                    innerAttributesNode.put("toolTip", innerTooltip);
                }
                String innerVisualWidth = getStringValue(innerFieldTypeMap, "visualWidth");
                if (innerVisualWidth != null && !innerVisualWidth.isBlank()) {
                    innerAttributesNode.put("visualWidth", innerVisualWidth);
                }

                // Build field options with synonyms support
                Object synObj = innerFieldTypeMap.get("synonyms");
                if (synObj instanceof List && !((List<?>) synObj).isEmpty()) {
                    java.util.Map<String, Object> syntheticItem = new java.util.HashMap<>();
                    syntheticItem.put("synonyms", synObj);
                    FieldOptionsBuilder.addFieldOptions(innerFieldNode, true, syntheticItem);
                    LOGGER.info("Applied {} inner-field synonym(s) for List inner type '{}' in field '{}'",
                            ((List<?>) synObj).size(), innerType, fieldName);
                } else {
                    callback.addFieldOptions(innerFieldNode);
                }
            }
        } else {
            String listInnerFieldType = (String) innerFieldTypeObj;
            LOGGER.info("Processing List with simple inner type '{}' for field '{}'", listInnerFieldType, fieldName);

            innerFieldNode.put("fieldType", KRISTA_FIELD_MAP.getOrDefault(listInnerFieldType, "com.krista.fields.Text"));
            innerFieldNode.put("required", true);
            innerFieldNode.putArray("nlpHints");

            ObjectNode innerAttributesNode = innerFieldNode.putObject("attributes");
            // Apply type-specific defaults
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
        LOGGER.info("Processing List of Entity inside MultiField for field '{}'", fieldName);

        innerFieldNode.put("fieldType", "com.krista.fields.EntityReference");
        innerFieldNode.put("required", true);
        innerFieldNode.putArray("nlpHints");

        String entityName = getStringValue(innerFieldTypeMap, ENTITY_NAME);
        if (entityName != null && identifiedEntities != null && optionsSettings != null) {
            Map<String, Object> matchedEntity = null;
            String trimmedEntityName = entityName.trim();
            for (Map<String, Object> entity : identifiedEntities) {
                String candidateName = (String) entity.get(ENTITY_NAME);
                if (candidateName != null && trimmedEntityName.equalsIgnoreCase(candidateName.trim())) {
                    matchedEntity = entity;
                    break;
                }
            }

            if (matchedEntity != null) {
                try {
                    // Extract LLM's choice of definition source from innerFieldTypeMap (if present)
                    String preferredInvokerId = getStringValue(innerFieldTypeMap, INVOKER_ID);
                    String preferredCatalogId = getStringValue(innerFieldTypeMap, CATALOG_ID);
                    String storeInvokerId = getStringValue(innerFieldTypeMap, STORE_INVOKER_ID);

                    Map<String, Object> entityMetadata = EntityMetadataUtils.extractEntityMetadata(
                            entityName,
                            (String) matchedEntity.get(CATALOG_TYPE),
                            (String) matchedEntity.get(ECOSYSTEM_NAME),
                            (String) matchedEntity.get(DOMAIN_NAME),
                            optionsSettings,
                            preferredInvokerId,  // Pass LLM's choice if present
                            preferredCatalogId   // Pass LLM's choice if present
                    );

                    if (entityMetadata != null) {
                        // Add storeInvokerId if present (store source - optional)
                        if (storeInvokerId != null) {
                            entityMetadata.put(STORE_INVOKER_ID, storeInvokerId);
                            LOGGER.info("Using LLM-identified storeInvokerId: {} for List of Entity '{}'", storeInvokerId, fieldName);
                        }
                        ObjectNode innerAttributesNode = innerFieldNode.putObject("attributes");
                        EntityInfoItemAIAssistBuilder.buildEntityAttributes(innerAttributesNode, entityMetadata);
                        LOGGER.info("Successfully enriched List of Entity '{}' with metadata for entity '{}'",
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
     * Builds EntityReference subfield structure for existing entities in context.
     * Looks up entity metadata from context variables.
     */
    private void buildEntityReferenceSubField(ObjectNode fieldObj, Map<String, Object> fieldDef, String fieldName) {
        LOGGER.info("Processing EntityReference subfield '{}' - looking up metadata from context", fieldName);

        ObjectNode attributesNode = fieldObj.putObject("attributes");

        // Try to find entity metadata from context variables
        if (contextVariables != null) {
            AIContextVariable entityVar = findEntityReferenceInContext(fieldName, contextVariables);
            if (entityVar != null) {
                Map<String, Object> entityMetadata = EntityInfoItemAIAssistBuilder.extractEntityMetadataFromContext(entityVar);
                if (entityMetadata != null) {
                    // Use addNullInvokerId=false for MultiField subfield entries (no invokerId:null)
                    EntityInfoItemAIAssistBuilder.buildEntityAttributes(attributesNode, entityMetadata, false);
                    callback.addFieldOptions(fieldObj);
                    LOGGER.info("Successfully enriched EntityReference subfield '{}' with metadata from context", fieldName);
                    return;
                }
            }
        }

        // Fallback: minimal EntityReference attributes
        LOGGER.warn("EntityReference '{}' metadata not found in context, using minimal attributes", fieldName);
        attributesNode.put("visualWidth", "M");
        callback.addFieldOptions(fieldObj);
    }

    /**
     * Finds an EntityReference context variable by name, searching recursively through subfields.
     */
    private static AIContextVariable findEntityReferenceInContext(String fieldName, List<AIContextVariable> contextVariables) {
        if (fieldName == null || contextVariables == null) return null;
        for (AIContextVariable var : contextVariables) {
            if (var.getName() != null && var.getName().equalsIgnoreCase(fieldName)
                    && "EntityReference".equalsIgnoreCase(var.getFieldType())) {
                return var;
            }
            if (var.getSubAIContextVariables() != null) {
                AIContextVariable found = findEntityReferenceInContext(fieldName, var.getSubAIContextVariables());
                if (found != null) return found;
            }
        }
        return null;
    }

    /**
     * Builds complex field structure (Address, DateRange, DateTimeRange, Location) with type-specific attributes.
     */
    private void buildComplexFieldStructure(ObjectNode fieldObj, String fieldName, String fieldType) {
        LOGGER.info("Processing complex field '{}' of type '{}'", fieldName, fieldType);

        ObjectNode attributesNode = fieldObj.putObject("attributes");
        switch (fieldType) {
            case "DateRange":
                attributesNode.put("allowPast", true);
                attributesNode.put("allowToday", true);
                attributesNode.put("allowFuture", true);
                attributesNode.put("defaultTimeSpan", 1);
                break;
            case "DateTimeRange":
                attributesNode.put("allowPast", true);
                attributesNode.put("allowFuture", true);
                attributesNode.put("defaultTimeSpan", 1);
                break;
            case "Address":
            case "Location":
                // Address and Location have empty attributes
                break;
            default:
                break;
        }
        callback.addFieldOptions(fieldObj);
    }

    /**
     * Checks if a field type is a complex field (Address, Location, DateRange, DateTimeRange).
     */
    private static boolean isComplexFieldType(String fieldType) {
        return fieldType != null && (
                fieldType.equalsIgnoreCase("Address") ||
                        fieldType.equalsIgnoreCase("Location") ||
                        fieldType.equalsIgnoreCase("DateRange") ||
                        fieldType.equalsIgnoreCase("DateTimeRange")
        );
    }

    // Alias for buildComplexFieldStructure used in buildMultiFieldSubFieldStructure
    private void buildComplexFieldSubFieldStructure(ObjectNode fieldObj, String fieldName, String fieldType) {
        buildComplexFieldStructure(fieldObj, fieldName, fieldType);
    }

    /**
     * Builds simple field structure (Text, Number, Email, etc.).
     * Validates and applies LLM-provided inner-field attributes on top of type defaults.
     */
    @SuppressWarnings("unchecked")
    private void buildSimpleFieldStructure(ObjectNode fieldObj, Map<String, Object> fieldDef,
                                           String fieldName, String fieldType) {
        LOGGER.info("Processing simple field '{}' of type '{}'", fieldName, fieldType);

        ObjectNode fieldAttributesNode = fieldObj.putObject("attributes");
        // Apply type-specific defaults first
        fieldAttributesNode.put("visualWidth", "S");
        if ("Text".equalsIgnoreCase(fieldType) || "Paragraph".equalsIgnoreCase(fieldType)) {
            fieldAttributesNode.put("trim", true);
        }
        if (fieldType.equalsIgnoreCase("PickOne") ||
                fieldType.equalsIgnoreCase("PickList") ||
                fieldType.equalsIgnoreCase("Checkboxes")) {
            callback.addPickOptionsToAttributes(fieldAttributesNode, fieldDef);
        }

        // Validate and apply LLM-provided inner-field attributes on top of defaults
        Object attrsObj = fieldDef.get("attributes");
        if (attrsObj instanceof Map) {
            Map<String, Object> innerAttrs = (Map<String, Object>) attrsObj;
            AttributeRegistry registry = AttributeRegistry.getInstance();
            for (Map.Entry<String, Object> entry : innerAttrs.entrySet()) {
                if (registry.isAttributeSupported(fieldType, entry.getKey())) {
                    String expectedType = registry.getAttributeType(fieldType, entry.getKey());
                    Object parsed = AttributeValueParser.parseAttributeValue(entry.getKey(), entry.getValue(), expectedType);
                    if (parsed != null) {
                        fieldAttributesNode.putPOJO(entry.getKey(), parsed);
                        LOGGER.info("Applied validated inner-field attribute '{}' = {} for subfield '{}' ({})",
                                entry.getKey(), parsed, fieldName, fieldType);
                    }
                } else {
                    LOGGER.warn("Inner-field attribute '{}' not supported for type '{}' on subfield '{}' - skipping",
                            entry.getKey(), fieldType, fieldName);
                }
            }
        }

        // Apply universal overrides (tooltip, visualWidth)
        String innerTooltip = getStringValue(fieldDef, "tooltip");
        if (innerTooltip != null && !innerTooltip.isBlank()) {
            fieldAttributesNode.put("toolTip", innerTooltip);
        }
        String innerVisualWidth = getStringValue(fieldDef, "visualWidth");
        if (innerVisualWidth != null && !innerVisualWidth.isBlank()) {
            fieldAttributesNode.put("visualWidth", innerVisualWidth);
        }

        // Build field options with synonyms support
        Object synObj = fieldDef.get("synonyms");
        if (synObj instanceof List && !((List<?>) synObj).isEmpty()) {
            java.util.Map<String, Object> syntheticItem = new java.util.HashMap<>();
            syntheticItem.put("synonyms", synObj);
            FieldOptionsBuilder.addFieldOptions(fieldObj, true, syntheticItem);
            LOGGER.info("Applied {} inner-field synonym(s) for subfield '{}' ({})", ((List<?>) synObj).size(), fieldName, fieldType);
        } else {
            callback.addFieldOptions(fieldObj);
        }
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

        // Resolve field name against context variables to get exact casing
        String resolvedFieldName = resolveFieldNameFromContext(fieldName, parentPath);
        String fieldPath = parentPath.isEmpty() ? resolvedFieldName : parentPath + "." + resolvedFieldName;

        LOGGER.info("[MULTIFIELD-SUBFIELD] Processing subFieldValues for '{}' (type: {}, valueType: {}, hasValue: {}) at depth {}",
                fieldPath, fieldType, fieldValueType, fieldValueObj != null, depth);

        // Delegate to MultiFieldSubFieldValueProcessor
        MultiFieldSubFieldValueProcessor.SubFieldValueCallback recursiveCallback = this::buildMultiFieldSubFieldValues;

        boolean isComplex = isComplexFieldType(fieldType);
        LOGGER.info("[MULTIFIELD-SUBFIELD] Field '{}' - isComplexFieldType: {}", fieldPath, isComplex);

        if ("Entity".equalsIgnoreCase(fieldType) || "EntityReference".equalsIgnoreCase(fieldType)) {
            LOGGER.info("[MULTIFIELD-SUBFIELD] Routing '{}' to processEntitySubFieldValues", fieldPath);
            MultiFieldSubFieldValueProcessor.processEntitySubFieldValues(subFieldValuesNode, fieldDef, fieldPath, depth, recursiveCallback);
        } else if ("MultiField".equalsIgnoreCase(fieldType)) {
            LOGGER.info("[MULTIFIELD-SUBFIELD] Routing '{}' to processNestedMultiFieldSubFieldValues", fieldPath);
            MultiFieldSubFieldValueProcessor.processNestedMultiFieldSubFieldValues(subFieldValuesNode, fieldDef, fieldPath, depth, recursiveCallback);
        } else if ("List".equalsIgnoreCase(fieldType)) {
            LOGGER.info("[MULTIFIELD-SUBFIELD] Routing '{}' to processListSubFieldValues", fieldPath);
            MultiFieldSubFieldValueProcessor.processListSubFieldValues(subFieldValuesNode, fieldDef, fieldPath, fieldValueObj, this.optionsSettings);
        } else if (isComplexFieldType(fieldType)) {
            LOGGER.info("[MULTIFIELD-SUBFIELD] Routing '{}' to processComplexFieldSubFieldValues (Complex field detected)", fieldPath);
            MultiFieldSubFieldValueProcessor.processComplexFieldSubFieldValues(subFieldValuesNode, fieldDef, fieldPath, depth, recursiveCallback, this.optionsSettings);
        } else if (("PickList".equalsIgnoreCase(fieldType) || "Checkboxes".equalsIgnoreCase(fieldType)) && fieldValueObj != null) {
            LOGGER.info("[MULTIFIELD-SUBFIELD] Routing '{}' to processPickListSubFieldValues", fieldPath);
            MultiFieldSubFieldValueProcessor.processPickListSubFieldValues(subFieldValuesNode, fieldPath, fieldValueObj);
        } else if (fieldValueObj != null) {
            LOGGER.info("[MULTIFIELD-SUBFIELD] Routing '{}' to processSimpleSubFieldValues", fieldPath);
            MultiFieldSubFieldValueProcessor.processSimpleSubFieldValues(subFieldValuesNode, fieldPath, fieldType, fieldValueObj, fieldValueType);
        } else {
            LOGGER.info("[MULTIFIELD-SUBFIELD] Skipping subFieldValue for '{}' - no value provided", fieldPath);
        }
    }

    /**
     * Resolves a field name from the LLM against context variables to get the exact casing.
     * The LLM may return "address" but the context variable has "Address".
     * Uses the parentPath to navigate to the correct level in the context variable tree.
     *
     * @param llmFieldName The field name from LLM output
     * @param parentPath   The parent path (e.g., "" for top-level, "Mail" for Mail subfields)
     * @return The exact field name from context variables, or the original LLM name if not found
     */
    private String resolveFieldNameFromContext(String llmFieldName, String parentPath) {
        if (llmFieldName == null || parentMultiFieldVar == null) {
            return llmFieldName;
        }

        // Find the parent context variable to search its subfields
        AIContextVariable parentVar;

        if (parentPath == null || parentPath.isEmpty()) {
            // Top-level field: search the MultiField variable's direct subfields
            parentVar = parentMultiFieldVar;
        } else {
            // Nested field: navigate the parentPath from the MultiField root
            parentVar = navigateToPath(parentMultiFieldVar, parentPath);
        }

        if (parentVar != null) {
            AIContextVariable resolved = ContextVariableUtils.findSubfield(parentVar, llmFieldName);
            if (resolved != null && resolved.getName() != null) {
                if (!resolved.getName().equals(llmFieldName)) {
                    LOGGER.info("Resolved field name '{}' → '{}' from context variables", llmFieldName, resolved.getName());
                }
                return resolved.getName();
            }
        }

        return llmFieldName;
    }

    /**
     * Finds the parent MultiField context variable that this builder is processing.
     * Uses the variableName from infoItem to find the exact matching context variable.
     */
    private static AIContextVariable findParentMultiFieldInContext(Map<String, Object> infoItem,
                                                                    List<AIContextVariable> contextVariables) {
        if (contextVariables == null || infoItem == null) {
            return null;
        }

        String variableName = getStringValue(infoItem, "variableName");
        if (variableName != null) {
            // variableName may contain dots (e.g., "Entity.SubField") — use path lookup
            AIContextVariable found = ContextVariableUtils.findContextVariableByPath(variableName, contextVariables);
            if (found != null) {
                return found;
            }
        }

        // Fallback: use fieldName from infoItem
        String fieldName = getStringValue(infoItem, "fieldName");
        if (fieldName != null) {
            AIContextVariable found = ContextVariableUtils.findContextVariableByPath(fieldName, contextVariables);
            if (found != null) {
                return found;
            }
        }

        return null;
    }

    /**
     * Navigates from a root context variable to a nested path.
     * E.g., from UserDetails root, path "Mail" returns the Mail subfield.
     * E.g., from UserDetails root, path "Mail.To" returns the To subfield inside Mail.
     */
    private static AIContextVariable navigateToPath(AIContextVariable root, String path) {
        if (root == null || path == null || path.isEmpty()) {
            return root;
        }

        String[] segments = path.split("\\.");
        AIContextVariable current = root;

        for (String segment : segments) {
            AIContextVariable found = ContextVariableUtils.findSubfield(current, segment);
            if (found == null) {
                return null;
            }
            current = found;
        }

        return current;
    }
}

