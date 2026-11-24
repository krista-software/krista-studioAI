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

package app.krista.extensions.ai.studio_ai.service;

import app.krista.extensions.ai.studio_ai.dto.ChildVariable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Resolves nested field structure from step attribute maps for complex types
 * like List, MultiField, and EntityReference.
 *
 * <p>Handles arbitrary nesting depth (e.g. List of MultiField of List of EntityReference)
 * with a depth limit of {@value #MAX_NESTING_DEPTH} to prevent infinite recursion.</p>
 *
 * <p>Field attribute structure (from step JSON):</p>
 * <ul>
 *   <li><b>List</b>: inner type at {@code field.attributes.field.fieldType}</li>
 *   <li><b>MultiField</b>: sub-fields at {@code field.attributes.fields[]} — each has name + fieldType</li>
 *   <li><b>EntityReference</b>: entity name at {@code field.attributes.entityTypeDomain.entityName}</li>
 *   <li><b>DateRange/DateTimeRange</b>: built-in sub-fields (from, to)</li>
 * </ul>
 */
public final class ChildVariableNestingResolver {

    private static final Logger LOGGER = LoggerFactory.getLogger(ChildVariableNestingResolver.class);

    /** Maximum nesting depth to prevent infinite recursion. Matches existing codebase guards. */
    private static final int MAX_NESTING_DEPTH = 20;

    private ChildVariableNestingResolver() {

        // Utility class — no instances.
    }

    /**
     * Resolves the full nested structure for a field, returning a {@link ChildVariable}
     * with sub-fields populated for complex types.
     *
     * @param name       the field/variable name
     * @param fieldType  the fully qualified or simple field type
     * @param attributes the field's attributes map (may contain nested definitions)
     * @return a ChildVariable with nested sub-fields for complex types, or a leaf variable for simple types
     */
    public static ChildVariable resolve(String name, String fieldType, Map<String, Object> attributes) {

        String simpleType = VariableExtractor.extractSimpleFieldType(fieldType);
        return resolveAtDepth(name, simpleType, attributes, 0);
    }

    /**
     * Recursive resolver with depth tracking. Dispatches to the appropriate handler
     * based on the simple field type.
     *
     * @param name       the field name
     * @param simpleType the simple field type (e.g. "List", "MultiField", "Text")
     * @param attributes the field's attributes map
     * @param depth      current nesting depth
     * @return resolved ChildVariable
     */
    private static ChildVariable resolveAtDepth(String name, String simpleType,
                                                 Map<String, Object> attributes, int depth) {

        if (depth >= MAX_NESTING_DEPTH) {

            LOGGER.error("Max nesting depth {} reached for field '{}' (type: {})", MAX_NESTING_DEPTH, name, simpleType);
            return new ChildVariable(name, simpleType);
        }

        if (!VariableExtractor.isComplexFieldType(simpleType)) {

            List<String> options = extractOptions(attributes);
            if (!options.isEmpty()) {

                LOGGER.info("Extracted {} options for '{}' ({}): {}", options.size(), name, simpleType, options);
            }

            return new ChildVariable(name, simpleType, new ArrayList<>(), options);
        }

        if ("List".equalsIgnoreCase(simpleType)) {

            return resolveList(name, attributes, depth);
        }

        if ("MultiField".equalsIgnoreCase(simpleType)) {

            return resolveMultiField(name, attributes, depth);
        }

        if ("EntityReference".equalsIgnoreCase(simpleType) || "Entity".equalsIgnoreCase(simpleType)) {

            return resolveEntityReference(name, simpleType, attributes);
        }

        if ("DateRange".equalsIgnoreCase(simpleType) || "DateTimeRange".equalsIgnoreCase(simpleType)) {

            return resolveDateRange(name, simpleType);
        }

        return new ChildVariable(name, simpleType);
    }

    /**
     * Resolves a List field. Extracts the inner type from {@code attributes.field}
     * and recurses if the inner type is complex.
     *
     * @param name       the list field name
     * @param attributes the list field's attributes (contains "field" key for inner type)
     * @param depth      current nesting depth
     * @return ChildVariable with inner type as a sub-field
     */
    @SuppressWarnings("unchecked")
    private static ChildVariable resolveList(String name, Map<String, Object> attributes, int depth) {

        if (attributes == null) {

            return new ChildVariable(name, "List");
        }

        Object innerFieldObj = attributes.get("field");
        if (!(innerFieldObj instanceof Map<?, ?> innerField)) {

            return new ChildVariable(name, "List");
        }

        String innerFieldType = ChildConversationVariableExtractor.safeString(innerField, "fieldType");
        String innerSimpleType = VariableExtractor.extractSimpleFieldType(innerFieldType);
        Object innerAttrObj = ((Map<?, ?>) innerField).get("attributes");
        Map<String, Object> innerAttributes = innerAttrObj instanceof Map<?, ?> m ? (Map<String, Object>) m : null;

        ChildVariable innerVariable = resolveAtDepth("item", innerSimpleType, innerAttributes, depth + 1);
        List<ChildVariable> subFields = new ArrayList<>();
        subFields.add(innerVariable);

        return new ChildVariable(name, "List", subFields);
    }

    /**
     * Resolves a MultiField. Extracts sub-fields from {@code attributes.fields[]}
     * and recurses for each sub-field that is a complex type.
     *
     * @param name       the multi-field name
     * @param attributes the multi-field's attributes (contains "fields" array)
     * @param depth      current nesting depth
     * @return ChildVariable with all sub-fields populated
     */
    @SuppressWarnings("unchecked")
    private static ChildVariable resolveMultiField(String name, Map<String, Object> attributes, int depth) {

        if (attributes == null) {

            return new ChildVariable(name, "MultiField");
        }

        Object fieldsObj = attributes.get("fields");
        if (!(fieldsObj instanceof List<?> fieldsList)) {

            return new ChildVariable(name, "MultiField");
        }

        List<ChildVariable> subFields = new ArrayList<>();
        for (Object fieldObj : fieldsList) {

            if (!(fieldObj instanceof Map<?, ?> fieldMap)) {

                continue;
            }

            String subFieldName = ChildConversationVariableExtractor.safeString(fieldMap, "name");
            String subFieldType = ChildConversationVariableExtractor.safeString(fieldMap, "fieldType");
            String subSimpleType = VariableExtractor.extractSimpleFieldType(subFieldType);
            Object subAttrObj = ((Map<?, ?>) fieldMap).get("attributes");
            Map<String, Object> subAttributes = subAttrObj instanceof Map<?, ?> m ? (Map<String, Object>) m : null;

            ChildVariable subVariable = resolveAtDepth(subFieldName, subSimpleType, subAttributes, depth + 1);
            subFields.add(subVariable);
        }

        return new ChildVariable(name, "MultiField", subFields);
    }

    /**
     * Resolves an EntityReference field. Extracts the entity name from
     * {@code attributes.entityTypeDomain.entityName} if available.
     *
     * @param name       the entity field name
     * @param simpleType the simple type ("EntityReference" or "Entity")
     * @param attributes the field attributes (may contain entityTypeDomain)
     * @return ChildVariable with entity name encoded in the type
     */
    @SuppressWarnings("unchecked")
    private static ChildVariable resolveEntityReference(String name, String simpleType,
                                                         Map<String, Object> attributes) {

        if (attributes == null) {

            return new ChildVariable(name, simpleType);
        }

        Object entityDomainObj = attributes.get("entityTypeDomain");
        if (!(entityDomainObj instanceof Map<?, ?> entityDomain)) {

            return new ChildVariable(name, simpleType);
        }

        String entityName = ChildConversationVariableExtractor.safeString((Map<?, ?>) entityDomain, "entityName");
        String entityId = ChildConversationVariableExtractor.safeString((Map<?, ?>) entityDomain, "entityId");

        if (entityName != null && !entityName.isBlank()) {

            LOGGER.info("Resolved EntityReference '{}': entityName='{}', entityId='{}'", name, entityName, entityId);
            return new ChildVariable(name, "EntityRef(" + entityName + ")",
                    new ArrayList<>(), new ArrayList<>(), entityId);
        }

        return new ChildVariable(name, simpleType);
    }

    /**
     * Extracts PickOne/PickList options from field attributes.
     * Options are stored at {@code attributes.options} as a list of strings.
     *
     * @param attributes the field's attributes map (may be null)
     * @return list of option strings, empty if not found or not applicable
     */
    @SuppressWarnings("unchecked")
    private static List<String> extractOptions(Map<String, Object> attributes) {

        if (attributes == null) {

            return new ArrayList<>();
        }

        Object optionsObj = attributes.get("options");
        if (!(optionsObj instanceof List<?> optionsList) || optionsList.isEmpty()) {

            return new ArrayList<>();
        }

        List<String> options = new ArrayList<>();
        for (Object option : optionsList) {

            if (option != null) {

                options.add(option.toString());
            }
        }

        return options;
    }

    /**
     * Resolves a DateRange or DateTimeRange field with built-in sub-fields (from, to).
     *
     * @param name       the date range field name
     * @param simpleType "DateRange" or "DateTimeRange"
     * @return ChildVariable with from/to sub-fields
     */
    private static ChildVariable resolveDateRange(String name, String simpleType) {

        List<ChildVariable> subFields = new ArrayList<>();
        String subType = "DateTimeRange".equalsIgnoreCase(simpleType) ? "DateTime" : "Date";
        subFields.add(new ChildVariable("from", subType));
        subFields.add(new ChildVariable("to", subType));

        return new ChildVariable(name, simpleType, subFields);
    }
}
