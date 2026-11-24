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
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.EntityFieldBuilder.buildNestedParentMap;
import static app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.EntityFieldBuilder.findContextVariableByPath;
import static app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.ManageInfoUtils.*;
import static app.krista.extensions.ai.studio_ai.constants.KristaFieldTypeMap.KRISTA_FIELD_MAP;

/**
 * Utility class for building field sections in InfoItems.
 * Extracted from ManageInfoStepBuilder to reduce file size.
 */
public final class FieldSectionBuilder {
    private static final Logger LOGGER = LoggerFactory.getLogger(FieldSectionBuilder.class);

    private FieldSectionBuilder() {
        // Utility class - prevent instantiation
    }

    /**
     * Builds the field section for an infoItem.
     * Handles subfield operations, complex fields, lists, and multifields.
     */
    public static void buildFieldSection(ObjectNode jsonNode, Map<String, Object> infoItem, String fieldType,
                                         List<AIContextVariable> contextVariables, Map<String, Object> optionsSettings,
                                         List<Map<String, Object>> identifiedEntities,
                                         ListFieldBuilder listFieldBuilder,
                                         MultiFieldBuilder multiFieldBuilder) {
        ObjectNode fieldNode = jsonNode.putObject("field");
        String fieldName = getStringValue(infoItem, "fieldName");
        fieldNode.put("name", fieldName != null ? fieldName : "defaultFieldName");
        fieldNode.put("fieldType", fieldType != null ? KRISTA_FIELD_MAP.get(fieldType) : "Text");

        // Check if this is a subfield operation (variableName contains dot)
        String variableName = getStringValue(infoItem, "variableName");
        boolean isSubfieldOperation = false;
        String fullVariablePath = variableName;

        if (variableName != null && variableName.contains(".")) {
            isSubfieldOperation = true;
            LOGGER.info("Building subfield structure: variableName='{}', fieldType='{}'", variableName, fieldType);
        } else if (variableName != null && contextVariables != null) {
            // Auto-detect if this field is actually a subfield of an Entity/MultiField
            // This handles cases where LLM returns just "Hobies" instead of "StudentEntity.Hobies"
            String detectedFullPath = ContextVariableUtils.detectSubfieldFullPath(variableName, contextVariables);
            if (detectedFullPath != null) {
                isSubfieldOperation = true;
                fullVariablePath = detectedFullPath;
                LOGGER.info("Auto-detected subfield: '{}' → '{}'", variableName, fullVariablePath);

                // Update the variable in jsonNode to use the full path with resolved scope
                String scope = ManageInfoUtils.resolveScope(fullVariablePath, contextVariables);
                jsonNode.put("variable", scope + "." + fullVariablePath);
            }
        }

        if (isSubfieldOperation) {
            // Build field attributes from context variable
            buildSubfieldAttributes(fieldNode, fullVariablePath, fieldName, contextVariables, optionsSettings);

            // Build parentMap with nested structure
            buildNestedParentMap(jsonNode, fullVariablePath, contextVariables, optionsSettings, identifiedEntities);
        }

        // Build field structure based on type
        // For Complex fields (Address, Location, etc.), always build subFieldValues even for subfield operations
        // For List fields, always build actions even for subfield operations (e.g., StudentEntity.Hobies)
        // For MultiField, always build subFieldValues even for subfield operations (e.g., allFields.Multi field for view)
        // For other types, only build if not a subfield operation
        if (isComplexFieldType(fieldType)) {
            // Complex fields need subFieldValues built from innerFieldType
            FieldValueProcessor.buildComplexField(fieldNode, jsonNode, infoItem, optionsSettings);
        } else if (fieldType.equalsIgnoreCase("List")) {
            // List fields need actions array built, even when they are subfields
            // Example: StudentEntity.Hobies (List is a subfield of Entity)
            listFieldBuilder.buildListField(fieldNode, jsonNode, infoItem, identifiedEntities, optionsSettings, contextVariables);
            // Apply outer field properties (tooltip, visualWidth, custom attributes) from infoItem
            FieldAttributesBuilder.applyOuterFieldProperties(fieldNode, infoItem, fieldType);
        } else if (fieldType.equalsIgnoreCase("MultiField")) {
            // MultiField needs subFieldValues built from innerFieldType, even for subfield operations
            // Example: allFields.Multi field for view (MultiField is a subfield of Entity)
            multiFieldBuilder.buildMultiField(fieldNode, jsonNode, infoItem, identifiedEntities, optionsSettings, contextVariables);
            // Apply outer field properties (tooltip, visualWidth, custom attributes) from infoItem
            FieldAttributesBuilder.applyOuterFieldProperties(fieldNode, infoItem, fieldType);
        } else if (!isSubfieldOperation) {
            // For other field types, only build structure if not a subfield operation
            // Pass infoItem and fieldType to handle PickOne/PickList/Checkboxes options
            buildStandardField(fieldNode, infoItem, fieldType);
        }
    }

    /**
     * Build field attributes for a subfield operation.
     * Extracts attributes from the context variable's subfield definition.
     */
    private static void buildSubfieldAttributes(ObjectNode fieldNode, String variableName, String fieldName,
                                                List<AIContextVariable> contextVariables, Map<String, Object> optionsSettings) {
        // Find the subfield in context to get its attributes
        AIContextVariable subfieldVar = findContextVariableByPath(variableName, contextVariables);

        if (subfieldVar != null) {
            LOGGER.info("Found subfield in context: name='{}', fieldType='{}'", subfieldVar.getName(), subfieldVar.getFieldType());

            // Build attributes based on field type
            ObjectNode attributesNode = fieldNode.putObject("attributes");

            // For EntityReference subfields, add entityTypeDomain
            if ("EntityReference".equalsIgnoreCase(subfieldVar.getFieldType()) && subfieldVar.getMetaData() != null) {
                Map<String, Object> entityMetadata = EntityInfoItemAIAssistBuilder.extractEntityMetadataFromContext(subfieldVar);
                if (entityMetadata != null) {
                    EntityInfoItemAIAssistBuilder.buildEntityAttributes(attributesNode, entityMetadata);
                }
            } else if (isComplexFieldType(subfieldVar.getFieldType())) {
                // For Complex fields (DateRange, DateTimeRange, Address, Location), add default attributes
                addComplexFieldAttributesInternal(attributesNode, subfieldVar.getFieldType());
            } else if (isStructuralSubfieldType(subfieldVar.getFieldType())) {
                // Structural subfields of Address/Location/DateRange (City, Street, State, etc.)
                // have empty attributes — layout is controlled by the parent
            } else {
                // Add visualWidth for standalone simple fields (Text, Number, etc.)
                attributesNode.put("visualWidth", "S");

                // For Text fields, add trim attribute
                if ("Text".equalsIgnoreCase(subfieldVar.getFieldType())) {
                    attributesNode.put("trim", true);
                }
            }

            // Add field options (required only, no nlpHints for target subfield)
            addSubfieldOptions(fieldNode);
        } else {
            LOGGER.warn("Subfield not found in context: {}", variableName);
            // Add default attributes
            ObjectNode attributesNode = fieldNode.putObject("attributes");
            attributesNode.put("visualWidth", "S");
            addSubfieldOptions(fieldNode);
        }
    }

    /**
     * Adds simplified field options for the target subfield being updated.
     * Only includes required (no nlpHints) since this is the field being operated on.
     */
    private static void addSubfieldOptions(ObjectNode fieldNode) {
        ObjectNode optionsNode = fieldNode.putObject("options");
        ObjectNode requiredNode = optionsNode.putObject("required");
        requiredNode.put("fieldType", "Boolean");
        requiredNode.put("value", true);
    }

    /**
     * Checks if a field type is a structural subfield of a complex type (Address, Location, DateRange).
     * These fields have empty attributes since layout is controlled by the parent.
     */
    private static boolean isStructuralSubfieldType(String fieldType) {
        if (fieldType == null) return false;
        switch (fieldType) {
            // Address subfields
            case "Street":
            case "Street2":
            case "City":
            case "State":
            case "PostalCode":
            case "Country":
                return true;
            default:
                return false;
        }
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
}

