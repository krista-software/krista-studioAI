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
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.Constants.*;
import static app.krista.extensions.ai.studio_ai.utils.StepUtils.findVariableInContext;

/**
 * Utility class for building prediction fields in AI Assist InfoItems.
 * Handles all field types: simple, Entity, List, and MultiField.
 */
public final class PredictionFieldBuilder {

    private static final Logger LOGGER = LoggerFactory.getLogger(PredictionFieldBuilder.class);

    /**
     * Private constructor to prevent instantiation of utility class.
     */
    private PredictionFieldBuilder() {
        throw new UnsupportedOperationException("Utility class - cannot be instantiated");
    }

    /**
     * Build a complete field structure from prediction definition.
     * Handles all field types: simple, Entity, List, and MultiField.
     *
     * @param prediction         Field prediction from LLM
     * @param fieldType          Field type
     * @param operationType      CREATE or UPDATE
     * @param contextVariables   All available context variables
     * @param identifiedEntities Identified entities
     * @param optionsSettings    Options settings
     * @return Complete field ObjectNode
     */
    public static ObjectNode buildField(
            Map<String, Object> prediction,
            String fieldType,
            String operationType,
            List<AIContextVariable> contextVariables,
            List<Map<String, String>> identifiedEntities,
            Map<String, Object> optionsSettings) {
        ObjectNode field = OBJECT_MAPPER.createObjectNode();

        // Null safety check
        if (prediction == null) {
            LOGGER.warn("Null prediction in buildField");
            field.put("name", "unknown");
            field.put("fieldType", "com.krista.fields.Text");
            return field;
        }

        // Field name can be "fieldName" (top-level) or "name" (nested in MultiField)
        String fieldName = (String) prediction.get("fieldName");
        if (fieldName == null) {
            fieldName = (String) prediction.get("name");
        }

        if (fieldName == null) {
            LOGGER.warn("Null fieldName in prediction");
            fieldName = "unknown";
        }

        LOGGER.info("Building field: name={}, fieldType={}, operationType={}", fieldName, fieldType, operationType);

        field.put("name", fieldName);
        field.put("fieldType", FieldStructureBuilder.getKristaFieldType(fieldType));

        // Handle complex types recursively
        if ("Entity".equalsIgnoreCase(fieldType) || "EntityReference".equalsIgnoreCase(fieldType)) {
            buildEntityField(field, prediction, operationType, contextVariables, identifiedEntities, optionsSettings);
        } else if ("List".equalsIgnoreCase(fieldType)) {
            LOGGER.info("Calling buildListFieldStructure for field: {}", fieldName);
            ListFieldStructureBuilder.buildListFieldStructure(field, prediction, contextVariables, identifiedEntities, optionsSettings);
            // Apply outer field properties (tooltip, visualWidth, allowContextLookup, custom attributes)
            applyOuterFieldProperties(field, prediction, fieldType);
        } else if ("MultiField".equalsIgnoreCase(fieldType)) {
            LOGGER.info("Calling buildMultiFieldStructure for field: {}", fieldName);
            buildMultiFieldStructure(field, prediction, contextVariables, identifiedEntities, optionsSettings);
            // Apply outer field properties (tooltip, visualWidth, allowContextLookup, custom attributes)
            applyOuterFieldProperties(field, prediction, fieldType);
        } else {
            LOGGER.info("Building simple field: {}", fieldName);
            buildSimpleField(field, fieldType, prediction);
        }

        // Add options (all fields need this)
        addFieldOptions(field, prediction);

        return field;
    }

    /**
     * Build Entity/EntityReference field.
     */
    private static void buildEntityField(
            ObjectNode field,
            Map<String, Object> prediction,
            String operationType,
            List<AIContextVariable> contextVariables,
            List<Map<String, String>> identifiedEntities,
            Map<String, Object> optionsSettings) {

        String fieldName = (String) prediction.get("fieldName");
        if (fieldName == null) {
            fieldName = (String) prediction.get("name");
        }

        LOGGER.info("Processing Entity field: {}, operationType: {}", fieldName, operationType);

        if (OPERATION_TYPE_UPDATE.equals(operationType)) {
            buildEntityFieldForUpdate(field, prediction, contextVariables);
        } else {
            buildEntityFieldForCreate(field, prediction, identifiedEntities, optionsSettings);
        }
    }

    /**
     * Build Entity field for UPDATE operation (get metadata from context).
     */
    private static void buildEntityFieldForUpdate(
            ObjectNode field,
            Map<String, Object> prediction,
            List<AIContextVariable> contextVariables) {

        // Check if this is a subfield within MultiField (contextVariable passed from buildMultiFieldStructure)
        AIContextVariable contextVar = (AIContextVariable) prediction.get("contextVariable");

        if (contextVar == null) {
            // Not a subfield - look up by variableName
            String variableName = (String) prediction.get(VARIABLE_NAME);
            if (variableName != null) {
                contextVar = findVariableInContext(variableName, contextVariables);
                if (contextVar != null) {
                    LOGGER.info("Found context variable '{}' for Entity field UPDATE", variableName);
                } else {
                    LOGGER.warn("Context variable not found for Update operation: {}", variableName);
                }
            } else {
                LOGGER.warn("variableName is null for Update operation");
            }
        } else {
            LOGGER.info("Using context variable from MultiField subfield: {}", contextVar.getName());
        }

        if (contextVar != null && contextVar.getMetaData() != null) {
            Map<String, Object> metaData = contextVar.getMetaData();
            if (metaData.containsKey(ENTITY_TYPE_DOMAIN)) {
                LOGGER.info("UPDATE operation: Extracting entity metadata from context variable metaData");
                Map<String, Object> entityMetadata = EntityInfoItemAIAssistBuilder.extractEntityMetadataFromContext(contextVar);
                if (entityMetadata != null) {
                    // Build attributes directly from context metadata
                    ObjectNode attributes = field.putObject(ATTRIBUTES);
                    EntityInfoItemAIAssistBuilder.buildEntityAttributes(attributes, entityMetadata);
                    LOGGER.info("Successfully built Entity field from context metadata for Update operation");
                } else {
                    LOGGER.warn("Failed to extract entity metadata from context variable for Update operation");
                }
            } else {
                LOGGER.warn("Context variable missing entityTypeDomain in metaData for Update operation");
            }
        } else if (contextVar != null) {
            LOGGER.warn("Context variable missing metaData for Update operation: {}", contextVar.getName());
        }
    }

    /**
     * Build simple field (Text, Number, Date, etc.).
     * Extracts optional field properties (tooltip, visualWidth, allowContextLookup, custom attributes)
     * from the prediction, matching the same behavior as normal ManageInfo's FieldAttributesBuilder.
     */
    @SuppressWarnings("unchecked")
    private static void buildSimpleField(ObjectNode field, String fieldType, Map<String, Object> prediction) {
        // Simple field - add standard attributes
        ObjectNode attributes = field.putObject(ATTRIBUTES);
        attributes.put(VISUAL_WIDTH, "S");
        if ("Text".equalsIgnoreCase(fieldType) || "Paragraph".equalsIgnoreCase(fieldType)) {
            attributes.put(TRIM, true);
        }

        // Apply type-specific defaults BEFORE LLM attributes (so LLM overrides take precedence)
        if (fieldType != null) {
            switch (fieldType) {
                case "Date":
                    attributes.put("includeTimeOfDay", true);
                    attributes.put("allowPast", true);
                    attributes.put("allowToday", true);
                    attributes.put("allowFuture", true);
                    break;
                case "DateRange":
                    attributes.put("allowPast", true);
                    attributes.put("allowToday", true);
                    attributes.put("allowFuture", true);
                    attributes.put("defaultTimeSpan", 1);
                    break;
                case "DateTimeRange":
                    attributes.put("allowPast", true);
                    attributes.put("allowFuture", true);
                    attributes.put("defaultTimeSpan", 1);
                    break;
                default:
                    break;
            }
        }

        // Add options array for PickOne/PickList/Checkboxes fields
        if ("PickOne".equalsIgnoreCase(fieldType) ||
                "PickList".equalsIgnoreCase(fieldType) ||
                "Checkboxes".equalsIgnoreCase(fieldType)) {
            addPickOptionsToAttributes(attributes, prediction);
        }

        // Apply optional field properties from LLM prediction (same as normal ManageInfo)
        applyOptionalFieldProperties(attributes, prediction, fieldType);
    }

    /**
     * Build MultiField structure from LLM output.
     * Package-private to allow access from ListFieldStructureBuilder.
     */
    @SuppressWarnings("unchecked")
    static void buildMultiFieldStructure(
            ObjectNode field,
            Map<String, Object> fieldDef,
            List<AIContextVariable> contextVariables,
            List<Map<String, String>> identifiedEntities,
            Map<String, Object> optionsSettings) {
        // Get the fields list - could be from "fields" or "listItemFields"
        List<Map<String, Object>> fieldsList = (List<Map<String, Object>>) fieldDef.get("fields");
        if (fieldsList == null) {
            fieldsList = (List<Map<String, Object>>) fieldDef.get("listItemFields");
        }

        // Determine if this is an UPDATE operation by checking if variableName exists
        String variableName = (String) fieldDef.get("variableName");
        String operationType = (variableName != null && !variableName.isEmpty()) ? OPERATION_TYPE_UPDATE : OPERATION_TYPE_CREATE;

        // For UPDATE operations, if fields list not provided by LLM, extract from context variable
        if ((fieldsList == null || fieldsList.isEmpty()) && OPERATION_TYPE_UPDATE.equals(operationType) && variableName != null) {
            AIContextVariable multiFieldContextVar = findVariableInContext(variableName, contextVariables);
            if (multiFieldContextVar != null && multiFieldContextVar.getSubAIContextVariables() != null) {
                LOGGER.info("UPDATE operation on MultiField '{}', extracting fields from context variable", variableName);
                fieldsList = convertSubAIContextVariablesToFieldsList(multiFieldContextVar.getSubAIContextVariables());
            }
        }

        if (fieldsList == null || fieldsList.isEmpty()) {
            return;
        }

        // For UPDATE operations, find the MultiField context variable to extract subfield metadata
        AIContextVariable multiFieldContextVar = null;
        if (OPERATION_TYPE_UPDATE.equals(operationType) && variableName != null) {
            multiFieldContextVar = findVariableInContext(variableName, contextVariables);
            LOGGER.info("UPDATE operation on MultiField '{}', found context variable: {}", variableName, multiFieldContextVar != null);
        }

        ObjectNode attributesNode = field.putObject("attributes");
        ArrayNode fieldsArray = attributesNode.putArray("fields");

        // Recursively build each subfield
        for (Map<String, Object> subFieldDef : fieldsList) {
            String subFieldName = (String) subFieldDef.get("name");
            String subFieldType = (String) subFieldDef.get("fieldType");

            // For UPDATE operations with EntityReference subfields, extract metadata from context variable
            if (OPERATION_TYPE_UPDATE.equals(operationType) &&
                    ("EntityReference".equalsIgnoreCase(subFieldType) || "Entity".equalsIgnoreCase(subFieldType)) &&
                    multiFieldContextVar != null) {

                // Find the EntityReference subfield in the context variable
                AIContextVariable entitySubfield = findEntitySubfield(multiFieldContextVar, subFieldName);

                // Add entityName to subFieldDef so buildField can extract metadata from context
                if (entitySubfield != null && entitySubfield.getMetaData() != null) {
                    enrichSubFieldWithEntityMetadata(subFieldDef, entitySubfield);
                }
            }

            // Build the complete subfield using buildField (which handles recursion properly)
            ObjectNode subFieldObj = buildField(subFieldDef, subFieldType, operationType, contextVariables, identifiedEntities, optionsSettings);

            // Add the built field to the fields array
            fieldsArray.add(subFieldObj);
        }
    }

    /**
     * Convert subAIContextVariables to fields list for MultiField structure building.
     * Used when LLM doesn't provide fields list for UPDATE operations.
     * Package-private to allow access from ListFieldStructureBuilder.
     */
    static List<Map<String, Object>> convertSubAIContextVariablesToFieldsList(List<AIContextVariable> subVars) {
        List<Map<String, Object>> fieldsList = new ArrayList<>();
        for (AIContextVariable subVar : subVars) {
            Map<String, Object> fieldDef = new HashMap<>();
            fieldDef.put("name", subVar.getName());
            fieldDef.put("fieldType", subVar.getFieldType());

            // For nested MultiField/List, include subAIContextVariables so they can be processed recursively
            if (subVar.getSubAIContextVariables() != null && !subVar.getSubAIContextVariables().isEmpty()) {
                fieldDef.put("fields", convertSubAIContextVariablesToFieldsList(subVar.getSubAIContextVariables()));
            }

            // Include metaData for PickOne/Checkboxes/etc
            if (subVar.getMetaData() != null) {
                fieldDef.put("metaData", subVar.getMetaData());
            }

            fieldsList.add(fieldDef);
        }
        return fieldsList;
    }

    /**
     * Find EntityReference subfield in MultiField context variable.
     */
    private static AIContextVariable findEntitySubfield(AIContextVariable multiFieldContextVar, String subFieldName) {
        if (multiFieldContextVar.getSubAIContextVariables() == null) {
            return null;
        }

        for (AIContextVariable subVar : multiFieldContextVar.getSubAIContextVariables()) {
            if (subFieldName.equals(subVar.getName())) {
                LOGGER.info("Found EntityReference subfield '{}' in context variable", subFieldName);
                return subVar;
            }
        }
        return null;
    }

    /**
     * Enrich subfield definition with entity metadata from context variable.
     */
    @SuppressWarnings("unchecked")
    private static void enrichSubFieldWithEntityMetadata(Map<String, Object> subFieldDef, AIContextVariable entitySubfield) {
        Map<String, Object> entityTypeDomain = (Map<String, Object>) entitySubfield.getMetaData().get("entityTypeDomain");
        if (entityTypeDomain != null) {
            String entityName = (String) entityTypeDomain.get("entityName");
            if (entityName != null) {
                subFieldDef.put("entityName", entityName);
                subFieldDef.put("contextVariable", entitySubfield);
                LOGGER.info("Added entityName '{}' to subFieldDef for UPDATE operation", entityName);
            }
        }
    }

    /**
     * Apply outer field properties (tooltip, visualWidth, allowContextLookup, custom attributes)
     * to an already-built field node. Used for List and MultiField types where the field structure
     * is built by dedicated builders but outer properties still need to be applied.
     * Matches the same behavior as normal ManageInfo's FieldAttributesBuilder.applyOuterFieldProperties().
     *
     * @param field      The field node that already has its structure built
     * @param prediction The prediction map from LLM containing optional properties
     * @param fieldType  The field type (List, MultiField, etc.)
     */
    private static void applyOuterFieldProperties(ObjectNode field, Map<String, Object> prediction, String fieldType) {
        if (prediction == null || field == null) {
            return;
        }

        Object tooltipObj = prediction.get("tooltip");
        Object visualWidthObj = prediction.get("visualWidth");
        Object attributesObj = prediction.get("attributes");
        Object allowContextLookupObj = prediction.get("allowContextLookup");

        if (tooltipObj == null && visualWidthObj == null && attributesObj == null && allowContextLookupObj == null) {
            return; // Nothing to apply
        }

        // Reuse existing attributes node if present, otherwise create one
        ObjectNode attributesNode = (ObjectNode) field.get(ATTRIBUTES);
        if (attributesNode == null) {
            attributesNode = field.putObject(ATTRIBUTES);
        }

        applyOptionalFieldProperties(attributesNode, prediction, fieldType);
    }

    /**
     * Apply optional field properties from LLM prediction to the field attributes.
     * Handles tooltip, visualWidth, allowContextLookup, and custom attributes.
     * Matches the same behavior as normal ManageInfo's FieldAttributesBuilder.
     *
     * @param attributes The attributes node to apply properties to
     * @param prediction The prediction map from LLM
     * @param fieldType  The field type for attribute validation
     */
    @SuppressWarnings("unchecked")
    private static void applyOptionalFieldProperties(ObjectNode attributes, Map<String, Object> prediction, String fieldType) {
        if (prediction == null || attributes == null) {
            return;
        }

        // Apply custom attributes FIRST (lower priority)
        Object attributesObj = prediction.get("attributes");
        if (attributesObj instanceof Map) {
            Map<String, Object> customAttributes = (Map<String, Object>) attributesObj;
            app.krista.extensions.ai.studio_ai.step_json_builder.AttributeRegistry registry =
                    app.krista.extensions.ai.studio_ai.step_json_builder.AttributeRegistry.getInstance();

            for (Map.Entry<String, Object> entry : customAttributes.entrySet()) {
                String attrName = entry.getKey();
                Object attrValue = entry.getValue();

                // Skip tooltip and visualWidth (applied separately with higher priority)
                if ("tooltip".equalsIgnoreCase(attrName) || "toolTip".equalsIgnoreCase(attrName) ||
                        "visualWidth".equalsIgnoreCase(attrName)) {
                    continue;
                }

                if (!registry.isAttributeSupported(fieldType, attrName)) {
                    LOGGER.warn("AI Assist: Attribute '{}' not supported for field type '{}' - skipping", attrName, fieldType);
                    continue;
                }

                if (attrValue instanceof Integer) {
                    attributes.put(attrName, (Integer) attrValue);
                } else if (attrValue instanceof Double) {
                    attributes.put(attrName, (Double) attrValue);
                } else if (attrValue instanceof Boolean) {
                    attributes.put(attrName, (Boolean) attrValue);
                } else if (attrValue instanceof String) {
                    attributes.put(attrName, (String) attrValue);
                }
                LOGGER.debug("AI Assist: Applied custom attribute '{}' = {} for field type '{}'", attrName, attrValue, fieldType);
            }
        }

        // Apply visualWidth (higher priority - overrides custom attributes)
        Object visualWidthObj = prediction.get("visualWidth");
        if (visualWidthObj instanceof String) {
            String visualWidth = ((String) visualWidthObj).toUpperCase();
            if (visualWidth.matches("^(S|M|L|XL)$")) {
                attributes.put(VISUAL_WIDTH, visualWidth);
                LOGGER.debug("AI Assist: Set visualWidth to '{}'", visualWidth);
            }
        }

        // Apply tooltip (higher priority - overrides custom attributes)
        Object tooltipObj = prediction.get("tooltip");
        if (tooltipObj instanceof String) {
            attributes.put("toolTip", (String) tooltipObj);
            LOGGER.debug("AI Assist: Set toolTip to '{}'", tooltipObj);
        }

        // Apply allowContextLookup
        Object allowContextLookupObj = prediction.get("allowContextLookup");
        if (allowContextLookupObj instanceof Boolean) {
            attributes.put("allowContextLookup", (Boolean) allowContextLookupObj);
            LOGGER.debug("AI Assist: Set allowContextLookup to '{}'", allowContextLookupObj);
        } else if (allowContextLookupObj instanceof String) {
            attributes.put("allowContextLookup", Boolean.parseBoolean((String) allowContextLookupObj));
            LOGGER.debug("AI Assist: Set allowContextLookup (from string) to '{}'", allowContextLookupObj);
        }
    }

    /**
     * Add options to field (required and nlpHints).
     */
    private static void addFieldOptions(ObjectNode field, Map<String, Object> prediction) {
        // Extract required value from prediction, default to true
        boolean requiredValue = getRequiredValue(prediction);
        ObjectNode options = field.putObject(OPTIONS);
        ObjectNode required = options.putObject(REQUIRED);
        required.put(FIELD_TYPE, "Boolean");
        required.put(VALUE, requiredValue);

        ObjectNode nlpHints = options.putObject(NLP_HINTS);
        nlpHints.put(FIELD_TYPE, "TypedValue[]");
        nlpHints.putArray(VALUE);
    }

    /**
     * Extract required value from prediction.
     */
    private static boolean getRequiredValue(Map<String, Object> prediction) {
        Object requiredObj = prediction.get(REQUIRED);
        if (requiredObj instanceof Boolean) {
            return (Boolean) requiredObj;
        }
        // Default to true if not specified
        return true;
    }

    /**
     * Add pick options to attributes for PickOne/PickList/Checkboxes fields.
     */
    @SuppressWarnings("unchecked")
    private static void addPickOptionsToAttributes(ObjectNode attributes, Map<String, Object> prediction) {
        List<String> options = (List<String>) prediction.get("options");
        if (options != null && !options.isEmpty()) {
            com.fasterxml.jackson.databind.node.ArrayNode optionsArray = attributes.putArray("options");
            for (String option : options) {
                optionsArray.add(option);
            }
        }
    }

    /**
     * Build Entity field for CREATE operation (get metadata from identifiedEntities).
     */
    private static void buildEntityFieldForCreate(
            ObjectNode field,
            Map<String, Object> prediction,
            List<Map<String, String>> identifiedEntities,
            Map<String, Object> optionsSettings) {

        LOGGER.info("CREATE operation: Extracting entity metadata from identifiedEntities");
        String entityName = (String) prediction.get("entityName");
        if (entityName != null && !entityName.isEmpty()) {
            // Extract invokerId/catalogId/storeInvokerId from LLM response
            String llmInvokerId = (String) prediction.get("invokerId");
            String llmCatalogId = (String) prediction.get("catalogId");
            String llmStoreInvokerId = (String) prediction.get("storeInvokerId");

            EntityInfoItemAIAssistBuilder.enrichEntityField(field, entityName, identifiedEntities, optionsSettings,
                    llmInvokerId, llmCatalogId, llmStoreInvokerId);
        } else {
            LOGGER.warn("Entity field missing entityName in prediction for Create operation");
        }
    }
}
