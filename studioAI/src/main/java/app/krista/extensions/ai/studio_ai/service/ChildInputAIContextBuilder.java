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

import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import app.krista.ksdk.workspace.ConversationDetail;
import app.krista.ksdk.workspace.StepDetail;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Builds {@link AIContextVariable} objects from a child conversation's CST_1010 form fields.
 *
 * <p>Produces the same structure as the frontend's {@code VariableState.getAIContextVariables()},
 * which is used by {@code TestSamplesForFieldsGenerator} and understood by the LLM for value generation.</p>
 *
 * <p>Handles all field types recursively:</p>
 * <ul>
 *   <li><b>Simple</b> (Text, Number, Switch, etc.): leaf AIContextVariable</li>
 *   <li><b>PickOne/PickList</b>: metaData contains options array</li>
 *   <li><b>EntityReference</b>: metaData contains entityTypeDomain; sub-fields added after enrichment</li>
 *   <li><b>List</b>: subAIContextVariables with single inner type entry (name="")</li>
 *   <li><b>MultiField</b>: subAIContextVariables for each sub-field (recursive)</li>
 *   <li><b>DateRange/DateTimeRange</b>: subAIContextVariables with from/to entries</li>
 * </ul>
 */
public final class ChildInputAIContextBuilder {

    private static final Logger LOGGER = LoggerFactory.getLogger(ChildInputAIContextBuilder.class);

    private static final String CST_1010 = "CST_1010";
    private static final String SCOPE_CURRENT = "current";
    private static final int MAX_DEPTH = 20;

    private ChildInputAIContextBuilder() {

        // Utility class — no instances.
    }

    /**
     * Builds AIContextVariable list from a child conversation's input fields (CST_1010 form fields).
     *
     * @param detail the child conversation detail
     * @return list of AIContextVariable for input fields, empty if no CST_1010 found
     */
    public static List<AIContextVariable> buildFromConversationDetail(ConversationDetail detail) {

        List<AIContextVariable> result = new ArrayList<>();

        if (detail == null || detail.getSteps() == null || detail.getSteps().isEmpty()) {

            LOGGER.info("No steps in conversation detail — returning empty AIContextVariable list");
            return result;
        }

        for (StepDetail step : detail.getSteps()) {

            if (!CST_1010.equals(step.getStepType())) {

                continue;
            }

            Map<String, Object> attributes = step.getAttributes();
            if (attributes == null) {

                continue;
            }

            List<AIContextVariable> formFieldVars = extractFormFieldsAsAIContext(attributes);
            result.addAll(formFieldVars);
            LOGGER.info("Built {} AIContextVariables from CST_1010 form fields", formFieldVars.size());
        }

        return result;
    }

    /**
     * Extracts form page fields and converts each to AIContextVariable.
     * Navigates: attributes.form.pages[].pageFields[].label + field
     */
    @SuppressWarnings("unchecked")
    private static List<AIContextVariable> extractFormFieldsAsAIContext(Map<String, Object> attributes) {

        List<AIContextVariable> result = new ArrayList<>();

        Object formObj = attributes.get("form");
        if (!(formObj instanceof Map<?, ?> form)) {

            return result;
        }

        Object pagesObj = ((Map<String, Object>) form).get("pages");
        if (!(pagesObj instanceof List<?> pages)) {

            return result;
        }

        for (Object pageObj : pages) {

            if (!(pageObj instanceof Map<?, ?> page)) {

                continue;
            }

            Object pageFieldsObj = ((Map<String, Object>) page).get("pageFields");
            if (!(pageFieldsObj instanceof List<?> pageFields)) {

                continue;
            }

            for (Object pageFieldObj : pageFields) {

                if (!(pageFieldObj instanceof Map<?, ?> pageField)) {

                    continue;
                }

                Map<String, Object> pageFieldMap = (Map<String, Object>) pageField;
                String label = safeString(pageFieldMap, "label");
                if (label == null || label.isBlank()) {

                    continue;
                }

                Object fieldObj = pageFieldMap.get("field");
                if (!(fieldObj instanceof Map<?, ?> field)) {

                    continue;
                }

                String fieldType = safeString(field, "fieldType");
                String simpleType = VariableExtractor.extractSimpleFieldType(fieldType);
                Object attrObj = ((Map<?, ?>) field).get("attributes");
                Map<String, Object> fieldAttributes = attrObj instanceof Map<?, ?> attrMap
                        ? (Map<String, Object>) attrMap : null;

                AIContextVariable variable = buildAIContextVariable(label, simpleType, fieldAttributes, 0);
                result.add(variable);
                LOGGER.info("Built AIContextVariable: name='{}', fieldType='{}'", label, simpleType);
            }
        }

        return result;
    }

    /**
     * Recursively builds an AIContextVariable from a field definition.
     * Handles all complex types (List, MultiField, EntityReference, DateRange) with depth tracking.
     *
     * @param name       the field name
     * @param simpleType the simple field type (e.g., "Text", "List", "EntityReference")
     * @param attributes the field's attributes map
     * @param depth      current recursion depth
     * @return the built AIContextVariable
     */
    @SuppressWarnings("unchecked")
    static AIContextVariable buildAIContextVariable(String name, String simpleType,
                                                     Map<String, Object> attributes, int depth) {

        if (depth >= MAX_DEPTH) {

            LOGGER.error("Max depth {} reached for field '{}' (type: {})", MAX_DEPTH, name, simpleType);
            return new AIContextVariable(name, simpleType);
        }

        // List → subAIContextVariables with single inner type entry (name="")
        if ("List".equalsIgnoreCase(simpleType)) {

            return buildListAIContext(name, attributes, depth);
        }

        // MultiField → subAIContextVariables for each sub-field
        if ("MultiField".equalsIgnoreCase(simpleType)) {

            return buildMultiFieldAIContext(name, attributes, depth);
        }

        // EntityReference → metaData with entityTypeDomain, sub-fields added later via enrichment
        if ("EntityReference".equalsIgnoreCase(simpleType) || "Entity".equalsIgnoreCase(simpleType)) {

            return buildEntityAIContext(name, attributes);
        }

        // DateRange/DateTimeRange → subAIContextVariables with from/to
        if ("DateRange".equalsIgnoreCase(simpleType) || "DateTimeRange".equalsIgnoreCase(simpleType)) {

            return buildDateRangeAIContext(name, simpleType);
        }

        // PickOne/PickList/Checkboxes → metaData with options
        if ("PickOne".equalsIgnoreCase(simpleType) || "PickList".equalsIgnoreCase(simpleType)
                || "Checkboxes".equalsIgnoreCase(simpleType)) {

            return buildPickAIContext(name, simpleType, attributes);
        }

        // Simple types (Text, Number, Switch, Email, Date, Phone, etc.)
        return new AIContextVariable(name, simpleType, SCOPE_CURRENT, null, null);
    }

    /**
     * Builds AIContextVariable for a List field.
     * Inner type represented as subAIContextVariable with name="" (matching frontend convention).
     */
    @SuppressWarnings("unchecked")
    private static AIContextVariable buildListAIContext(String name, Map<String, Object> attributes, int depth) {

        List<AIContextVariable> subVars = new ArrayList<>();

        if (attributes != null) {

            Object innerFieldObj = attributes.get("field");
            if (innerFieldObj instanceof Map<?, ?> innerField) {

                String innerFieldType = safeString(innerField, "fieldType");
                String innerSimpleType = VariableExtractor.extractSimpleFieldType(innerFieldType);
                Object innerAttrObj = ((Map<?, ?>) innerField).get("attributes");
                Map<String, Object> innerAttributes = innerAttrObj instanceof Map<?, ?> m
                        ? (Map<String, Object>) m : null;

                // Frontend uses empty string "" for List inner type name
                AIContextVariable innerVar = buildAIContextVariable("", innerSimpleType, innerAttributes, depth + 1);
                subVars.add(innerVar);
            }
        }

        return new AIContextVariable(name, "List", SCOPE_CURRENT, null, subVars);
    }

    /**
     * Builds AIContextVariable for a MultiField.
     * Each sub-field from attributes.fields[] becomes a subAIContextVariable (recursive).
     */
    @SuppressWarnings("unchecked")
    private static AIContextVariable buildMultiFieldAIContext(String name, Map<String, Object> attributes, int depth) {

        List<AIContextVariable> subVars = new ArrayList<>();

        if (attributes != null) {

            Object fieldsObj = attributes.get("fields");
            if (fieldsObj instanceof List<?> fieldsList) {

                for (Object fieldObj : fieldsList) {

                    if (!(fieldObj instanceof Map<?, ?> fieldMap)) {

                        continue;
                    }

                    String subFieldName = safeString(fieldMap, "name");
                    String subFieldType = safeString(fieldMap, "fieldType");
                    String subSimpleType = VariableExtractor.extractSimpleFieldType(subFieldType);
                    Object subAttrObj = ((Map<?, ?>) fieldMap).get("attributes");
                    Map<String, Object> subAttributes = subAttrObj instanceof Map<?, ?> m
                            ? (Map<String, Object>) m : null;

                    AIContextVariable subVar = buildAIContextVariable(
                            subFieldName, subSimpleType, subAttributes, depth + 1);
                    subVars.add(subVar);
                }
            }
        }

        return new AIContextVariable(name, "MultiField", SCOPE_CURRENT, null, subVars);
    }

    /**
     * Builds AIContextVariable for an EntityReference.
     * Stores full entityTypeDomain in metaData. Sub-fields are added later via entity enrichment.
     */
    @SuppressWarnings("unchecked")
    private static AIContextVariable buildEntityAIContext(String name, Map<String, Object> attributes) {

        Map<String, Object> metaData = null;

        if (attributes != null) {

            Object entityDomainObj = attributes.get("entityTypeDomain");
            if (entityDomainObj instanceof Map<?, ?> entityDomain) {

                metaData = new HashMap<>();
                metaData.put("entityTypeDomain", entityDomain);
                LOGGER.info("EntityReference '{}': stored entityTypeDomain in metaData", name);
            }
        }

        // Sub-fields will be populated by resolveEntitySubFieldsForAIContext() after enrichment
        return new AIContextVariable(name, "EntityReference", SCOPE_CURRENT, metaData, new ArrayList<>());
    }

    /**
     * Builds AIContextVariable for DateRange/DateTimeRange with from/to sub-fields.
     */
    private static AIContextVariable buildDateRangeAIContext(String name, String simpleType) {

        String subType = "DateTimeRange".equalsIgnoreCase(simpleType) ? "DateTime" : "Date";
        List<AIContextVariable> subVars = new ArrayList<>();
        subVars.add(new AIContextVariable("from", subType, SCOPE_CURRENT, null, null));
        subVars.add(new AIContextVariable("to", subType, SCOPE_CURRENT, null, null));

        return new AIContextVariable(name, simpleType, SCOPE_CURRENT, null, subVars);
    }

    /**
     * Builds AIContextVariable for PickOne/PickList/Checkboxes with options in metaData.
     */
    @SuppressWarnings("unchecked")
    private static AIContextVariable buildPickAIContext(String name, String simpleType,
                                                        Map<String, Object> attributes) {

        Map<String, Object> metaData = null;

        if (attributes != null) {

            Object optionsObj = attributes.get("options");
            if (optionsObj instanceof List<?> optionsList && !optionsList.isEmpty()) {

                List<String> options = new ArrayList<>();
                for (Object opt : optionsList) {

                    if (opt != null) {

                        options.add(opt.toString());
                    }
                }

                metaData = new HashMap<>();
                metaData.put("options", options);
            }
        }

        return new AIContextVariable(name, simpleType, SCOPE_CURRENT, metaData, null);
    }

    /**
     * Safely extracts a String value from a map, handling KSDK Map-wrapped values.
     * Reuses the same logic as ChildConversationVariableExtractor.safeString().
     */
    @SuppressWarnings("unchecked")
    private static String safeString(Map<?, ?> map, String key) {

        Object value = map.get(key);
        if (value == null) {

            return null;
        }

        if (value instanceof String str) {

            return str;
        }

        if (value instanceof Map<?, ?> mapValue) {

            Object logicalName = mapValue.get("logicalName");
            if (logicalName != null) {

                return logicalName.toString();
            }
        }

        return value.toString();
    }
}
