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

import java.util.List;

import static app.krista.extensions.ai.studio_ai.constants.Constants.OBJECT_MAPPER;
import static app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.FieldStructureBuilder.getKristaFieldType;

/**
 * Utility class for building parent maps in AI Assist InfoItems.
 * Handles hierarchical parent map construction for nested field updates.
 */
public final class ParentMapBuilder {

    private static final Logger LOGGER = LoggerFactory.getLogger(ParentMapBuilder.class);

    /**
     * Private constructor to prevent instantiation of utility class.
     */
    private ParentMapBuilder() {
        throw new UnsupportedOperationException("Utility class - cannot be instantiated");
    }

    /**
     * Build hierarchical parent map for nested field updates.
     * For example, updating "student.address.city" requires parent map entries for:
     * - "current.student" (root MultiField)
     * - "current.student.address" (nested MultiField)
     */
    public static ObjectNode buildHierarchicalParentMap(String variableName, AIContextVariable rootVar, String scope) {
        ObjectNode parentMap = OBJECT_MAPPER.createObjectNode();

        // Null safety checks
        if (variableName == null || rootVar == null || scope == null) {
            LOGGER.warn("Null parameter in buildHierarchicalParentMap: variableName={}, rootVar={}, scope={}",
                variableName, rootVar != null ? rootVar.getName() : "null", scope);
            return parentMap; // Return empty parent map
        }

        // Split the variable path (e.g., "student.address.city" -> ["student", "address", "city"])
        String[] pathParts = variableName.split("\\.");
        if (pathParts.length == 0) {
            LOGGER.warn("Empty path parts for variableName: {}", variableName);
            return parentMap;
        }

        // Build parent map entries for each level (except the last one, which is the field being updated)
        AIContextVariable currentVar = rootVar;
        StringBuilder currentPath = new StringBuilder(scope).append(".").append(pathParts[0]);

        // Add root level parent (e.g., "current.student")
        parentMap.set(currentPath.toString(), buildParentMapEntry(currentVar));

        // Navigate through nested levels and add each parent
        for (int i = 1; i < pathParts.length - 1; i++) {
            String fieldName = pathParts[i];

            // Find the subfield in current variable
            AIContextVariable subVar = ContextVariableUtils.findSubfield(currentVar, fieldName);
            if (subVar == null) {
                LOGGER.warn("Could not find subfield '{}' in variable '{}'", fieldName, currentVar.getName());
                break;
            }

            // Update current path (e.g., "current.student.address")
            currentPath.append(".").append(fieldName);

            // Add this level to parent map
            parentMap.set(currentPath.toString(), buildParentMapEntry(subVar));

            // Move to next level
            currentVar = subVar;
        }

        return parentMap;
    }

    /**
     * Build a single parent map entry for a context variable.
     */
    @SuppressWarnings("unchecked")
    public static ObjectNode buildParentMapEntry(AIContextVariable contextVar) {
        ObjectNode entry = OBJECT_MAPPER.createObjectNode();

        // Null safety check
        if (contextVar == null) {
            LOGGER.warn("Null contextVar in buildParentMapEntry, returning default entry");
            entry.put("fieldType", "com.krista.fields.Text"); // Default field type
            entry.putNull("defaultValue");
            entry.put("required", true);
            entry.putArray("nlpHints");
            entry.putObject("attributes").put("visualWidth", "S");
            entry.putObject("options");
            return entry;
        }

        entry.put("fieldType", getKristaFieldType(contextVar.getFieldType()));
        entry.putNull("defaultValue");
        entry.put("required", true);
        entry.putArray("nlpHints");

        // Build attributes
        ObjectNode attributes = entry.putObject("attributes");

        // Add subfields if MultiField
        if ("MultiField".equalsIgnoreCase(contextVar.getFieldType()) && contextVar.getSubAIContextVariables() != null) {
            ArrayNode fields = attributes.putArray("fields");
            for (AIContextVariable subVar : contextVar.getSubAIContextVariables()) {
                fields.add(buildSubFieldFromContext(subVar));
            }
        } else {
            attributes.put("visualWidth", "S");
            // Add options array for PickOne/PickList/Checkboxes fields from metaData
            String fieldType = contextVar.getFieldType();
            if ("PickOne".equalsIgnoreCase(fieldType) ||
                    "PickList".equalsIgnoreCase(fieldType) ||
                    "Checkboxes".equalsIgnoreCase(fieldType)) {
                addPickOptionsFromContextVariable(attributes, contextVar);
            }
        }

        // Build options using utility method
        ManageInfoUtils.addFieldOptions(entry);

        return entry;
    }

    /**
     * Build subfield from context variable for parent map.
     * Recursively handles nested MultiFields.
     */
    @SuppressWarnings("unchecked")
    private static ObjectNode buildSubFieldFromContext(AIContextVariable contextVar) {
        ObjectNode field = OBJECT_MAPPER.createObjectNode();

        // Null safety check
        if (contextVar == null) {
            LOGGER.warn("Null contextVar in buildSubFieldFromContext, returning default field");
            field.put("name", "unknown");
            field.put("fieldType", "com.krista.fields.Text");
            field.putObject("attributes").put("visualWidth", "S");
            field.putObject("options");
            return field;
        }

        field.put("name", contextVar.getName());
        field.put("fieldType", getKristaFieldType(contextVar.getFieldType()));

        ObjectNode attributes = field.putObject("attributes");

        // RECURSIVE HANDLING: If this subfield is itself a MultiField, recursively build its nested structure
        if ("MultiField".equalsIgnoreCase(contextVar.getFieldType()) && contextVar.getSubAIContextVariables() != null) {
            ArrayNode nestedFields = attributes.putArray("fields");
            for (AIContextVariable nestedSubVar : contextVar.getSubAIContextVariables()) {
                nestedFields.add(buildSubFieldFromContext(nestedSubVar)); // Recursive call
            }
        } else {
            attributes.put("visualWidth", "S");

            // Add trim for Text and Paragraph fields
            if ("Text".equalsIgnoreCase(contextVar.getFieldType()) || "Paragraph".equalsIgnoreCase(contextVar.getFieldType())) {
                attributes.put("trim", true);
            }

            // Add options array for PickOne/PickList/Checkboxes fields from metaData
            String fieldType = contextVar.getFieldType();
            if ("PickOne".equalsIgnoreCase(fieldType) ||
                    "PickList".equalsIgnoreCase(fieldType) ||
                    "Checkboxes".equalsIgnoreCase(fieldType)) {
                addPickOptionsFromContextVariable(attributes, contextVar);
            }
        }

        // Add options using utility method
        ManageInfoUtils.addFieldOptions(field);

        return field;
    }

    /**
     * Add pick options from context variable metaData.
     */
    @SuppressWarnings("unchecked")
    private static void addPickOptionsFromContextVariable(ObjectNode attributes, AIContextVariable contextVar) {
        if (contextVar.getMetaData() != null && contextVar.getMetaData().containsKey("options")) {
            Object optionsObj = contextVar.getMetaData().get("options");
            if (optionsObj instanceof List) {
                List<String> optionsList = (List<String>) optionsObj;
                if (!optionsList.isEmpty()) {
                    ArrayNode optionsArray = attributes.putArray("options");
                    for (String option : optionsList) {
                        optionsArray.add(option);
                    }
                }
            }
        }
    }
}

