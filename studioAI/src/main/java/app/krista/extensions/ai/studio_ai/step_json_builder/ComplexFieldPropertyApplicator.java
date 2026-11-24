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

package app.krista.extensions.ai.studio_ai.step_json_builder;

import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import app.krista.extensions.ai.studio_ai.dto.ConversationStep;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Applies {@link FieldProperties} overrides to built complex field maps, extracts type schemas,
 * and navigates step form structures to find and modify the last-added page field.
 *
 * <p>Also handles population of inner-field options (synonyms and defaultValue expressions) on
 * Jackson {@code ObjectNode} instances produced during recursive field-node construction in
 * {@link ComplexFieldVariableBuilder}.</p>
 *
 * <p>This is a utility class — all methods are static and it cannot be instantiated.
 * Methods are package-private to allow use within the {@code step_json_builder} package
 * without exposing them as public API.</p>
 *
 * <p>Extracted from {@link ComplexFieldVariableBuilder} to keep that class under the 500-line limit.</p>
 */
class ComplexFieldPropertyApplicator {

    private static final Logger LOGGER = LoggerFactory.getLogger(ComplexFieldPropertyApplicator.class);

    private ComplexFieldPropertyApplicator() {
        // Utility class – do not instantiate
    }

    // -------------------------------------------------------------------------
    // Field properties application
    // -------------------------------------------------------------------------

    /**
     * Applies {@link FieldProperties} overrides to the root pageField result map.
     * Handles: {@code defaultValue} (root + field options), {@code displayLabel},
     * {@code synonyms} (root level), and {@code tooltip}, {@code visualWidth},
     * {@code attributes} (outer field attributes level).
     *
     * <p>Package-private so step builders can apply field properties to entity-path pageFields.</p>
     *
     * @param result     the root pageField map to mutate; ignored if {@code null}
     * @param fieldProps the overrides to apply; ignored if {@code null} or has no properties
     */
    @SuppressWarnings("unchecked")
    static void applyFieldProperties(Map<String, Object> result, FieldProperties fieldProps) {
        if (fieldProps == null || result == null || !fieldProps.hasAnyProperty()) {
            return;
        }
        applyDisplayLabel(result, fieldProps);
        Map<String, Object> field = (Map<String, Object>) result.get("field");
        if (field == null) return;
        applySynonyms(field, fieldProps);
        Map<String, Object> attributes = (Map<String, Object>) field.get("attributes");
        if (attributes == null) return;
        applyCustomAttributes(attributes, fieldProps);
        applyVisualWidth(attributes, fieldProps);
        applyTooltip(attributes, fieldProps);
        if (fieldProps.getDefaultValue() != null) {
            addDefaultValue(result, field, fieldProps);
        }
    }

    /**
     * Applies field properties to the last pageField added to the step, if a new field was added
     * since the given count. Used for entity paths (P1/P2/P3) that don't natively support FieldProperties.
     *
     * @param step          the conversation step containing form pages
     * @param fieldProps    the field properties to apply (tooltip, visualWidth, displayLabel, synonyms, attributes)
     * @param previousCount the pageField count before the entity helper call
     */
    static void applyFieldPropertiesToLastAdded(ConversationStep step, FieldProperties fieldProps, int previousCount) {
        if (fieldProps == null || !fieldProps.hasAnyProperty()) return;
        if (getPageFieldCount(step) <= previousCount) return;
        Map<String, Object> lastPageField = getLastPageField(step);
        if (lastPageField != null) {
            applyFieldProperties(lastPageField, fieldProps);
        }
    }

    /**
     * Returns the current count of pageFields in the step's form pages.
     *
     * @param step the conversation step; returns 0 if {@code null}
     * @return the number of pageFields in the first form page, or 0 if the structure is absent
     */
    @SuppressWarnings("unchecked")
    static int getPageFieldCount(ConversationStep step) {
        if (step == null) return 0;
        Map<String, Object> attrs = step.getAttributes();
        if (attrs == null) return 0;
        Map<String, Object> form = (Map<String, Object>) attrs.get("form");
        if (form == null) return 0;
        List<Map<String, Object>> pages = (List<Map<String, Object>>) form.get("pages");
        if (pages == null || pages.isEmpty()) return 0;
        List<Object> pageFields = (List<Object>) pages.getFirst().get("pageFields");
        return pageFields == null ? 0 : pageFields.size();
    }

    /**
     * Retrieves the last pageField from the step's form pages, or null if no pageFields exist.
     *
     * @param step the conversation step; returns {@code null} if {@code null}
     * @return the last pageField map, or {@code null} if the structure is absent or empty
     */
    @SuppressWarnings("unchecked")
    static Map<String, Object> getLastPageField(ConversationStep step) {
        if (step == null) return null;
        Map<String, Object> attrs = step.getAttributes();
        if (attrs == null) return null;
        Map<String, Object> form = (Map<String, Object>) attrs.get("form");
        if (form == null) return null;
        List<Map<String, Object>> pages = (List<Map<String, Object>>) form.get("pages");
        if (pages == null || pages.isEmpty()) return null;
        List<Object> pageFields = (List<Object>) pages.getFirst().get("pageFields");
        if (pageFields == null || pageFields.isEmpty()) return null;
        Object last = pageFields.getLast();
        return last instanceof Map ? (Map<String, Object>) last : null;
    }

    // -------------------------------------------------------------------------
    // Schema extraction
    // -------------------------------------------------------------------------

    /**
     * Extracts the inner item type from a List field's {@code attributes.field.fieldType}.
     * Example: {@code "com.krista.fields.DateRange"} → {@code "DateRange"}.
     *
     * @param field the field Map with {@code fieldType}, {@code attributes}, etc.
     * @return the simple inner type name, or {@code null} if not a List or structure is absent
     */
    @SuppressWarnings("unchecked")
    static String extractInnerItemType(Map<String, Object> field) {
        Map<String, Object> attributes = (Map<String, Object>) field.get("attributes");
        if (attributes == null) return null;
        Map<String, Object> innerField = (Map<String, Object>) attributes.get("field");
        if (innerField == null) return null;
        String innerFieldType = (String) innerField.get("fieldType");
        if (innerFieldType == null) return null;
        return innerFieldType.substring(innerFieldType.lastIndexOf('.') + 1);
    }

    /**
     * Extracts a schema describing the types of subfields in a field structure.
     * Used to enable type-aware defaultValue conversion for nested structures
     * (e.g., Date fields inside MultiField get converted to epoch timestamps).
     *
     * <p>Schema format: Map where keys are subfield names and values are either:</p>
     * <ul>
     *   <li>a String: simple type name (e.g., "Date", "Text")</li>
     *   <li>a Map with "type", and optionally "fields" (for nested MultiField) or
     *       "innerType"/"innerFields" (for List)</li>
     * </ul>
     *
     * @param field the field Map with fieldType, attributes, etc.
     * @return schema Map, or {@code null} if the field has no typed subfields
     */
    @SuppressWarnings("unchecked")
    static Map<String, Object> extractSubfieldSchema(Map<String, Object> field) {
        if (field == null) return null;
        String fieldType = (String) field.get("fieldType");
        if (fieldType == null) return null;
        String simpleType = fieldType.substring(fieldType.lastIndexOf('.') + 1);
        Map<String, Object> attributes = (Map<String, Object>) field.get("attributes");
        if (attributes == null) return null;
        if (isMultiOrEntity(simpleType)) {
            return extractSchemaFromFields(attributes);
        }
        if ("List".equals(simpleType)) {
            return extractSubfieldSchemaFromListInner(attributes);
        }
        return null;
    }

    // -------------------------------------------------------------------------
    // Private helpers — applyFieldProperties sub-steps
    // -------------------------------------------------------------------------

    private static void applyDisplayLabel(Map<String, Object> result, FieldProperties fieldProps) {
        String displayLabel = fieldProps.getDisplayLabel();
        if (displayLabel != null && !displayLabel.isBlank()) {
            result.put("displayLabel", displayLabel);
            LOGGER.info("applyFieldProperties: applied displayLabel='{}'", displayLabel);
        }
    }

    @SuppressWarnings("unchecked")
    private static void applySynonyms(Map<String, Object> field, FieldProperties fieldProps) {
        List<String> synonyms = fieldProps.getSynonyms();
        if (synonyms == null || synonyms.isEmpty()) return;
        Map<String, Object> fieldOptions = (Map<String, Object>) field.get("options");
        if (fieldOptions == null) return;
        Map<String, Object> nlpHints = (Map<String, Object>) fieldOptions.get("nlpHints");
        if (nlpHints == null) return;
        List<Map<String, Object>> nlpValue = new ArrayList<>();
        Map<String, Object> synonymEntry = new HashMap<>();
        synonymEntry.put("value", synonyms);
        synonymEntry.put("valueType", "com.krista.net.nlp.Synonyms");
        nlpValue.add(synonymEntry);
        nlpHints.put("value", nlpValue);
        LOGGER.info("applyFieldProperties: applied {} synonyms to field.options.nlpHints", synonyms.size());
    }

    private static void applyCustomAttributes(Map<String, Object> attributes, FieldProperties fieldProps) {
        if (!fieldProps.hasAttributes()) return;
        boolean isContainer = attributes.containsKey("field") || attributes.containsKey("fields");
        if (!isContainer) {
            attributes.putAll(fieldProps.getAttributes());
            LOGGER.info("applyFieldProperties: merged {} custom attribute(s)", fieldProps.getAttributes().size());
        } else {
            LOGGER.info("applyFieldProperties: skipping custom attributes for List/MultiField container");
        }
    }

    private static void applyVisualWidth(Map<String, Object> attributes, FieldProperties fieldProps) {
        if (fieldProps.getVisualWidth() != null) {
            attributes.put("visualWidth", fieldProps.getVisualWidth());
            LOGGER.info("applyFieldProperties: applied visualWidth='{}'", fieldProps.getVisualWidth());
        }
    }

    private static void applyTooltip(Map<String, Object> attributes, FieldProperties fieldProps) {
        if (fieldProps.getTooltip() != null) {
            attributes.put("toolTip", fieldProps.getTooltip());
            LOGGER.info("applyFieldProperties: applied toolTip");
        }
    }

    /**
     * Adds a defaultValue Expression to a complex field's root pageField and field options.
     * Supports both constant values and context variable references.
     */
    @SuppressWarnings("unchecked")
    private static void addDefaultValue(Map<String, Object> pageField, Map<String, Object> field,
                                        FieldProperties fieldProps) {
        Object rawValue = fieldProps.getDefaultValue();
        String fieldType = (String) field.get("fieldType");
        String simpleType = fieldType != null
                ? fieldType.substring(fieldType.lastIndexOf('.') + 1)
                : "Text";
        Map<String, Object> expression = resolveDefaultValueExpression(rawValue, simpleType, field, fieldProps);
        if (expression == null) return;
        pageField.put("defaultValue", expression);
        Map<String, Object> fieldOptions = (Map<String, Object>) field.get("options");
        if (fieldOptions != null) {
            Map<String, Object> defaultValueOption = new HashMap<>();
            defaultValueOption.put("value", expression);
            defaultValueOption.put("fieldType", "Expression");
            fieldOptions.put("defaultValue", defaultValueOption);
        }
        LOGGER.info("applyFieldProperties: applied defaultValue for type '{}' (valueType: {})",
                simpleType, fieldProps.getDefaultValueType());
    }

    private static Map<String, Object> resolveDefaultValueExpression(Object rawValue, String simpleType,
                                                                      Map<String, Object> field,
                                                                      FieldProperties fieldProps) {
        if (fieldProps.isContextVariable()) {
            return DefaultValueBuilder.buildExpression(
                    rawValue, simpleType, fieldProps.getContextVariables(), fieldProps.getDefaultValueType());
        }
        return buildConstantExpression(rawValue, simpleType, field);
    }

    private static Map<String, Object> buildConstantExpression(Object rawValue, String simpleType,
                                                               Map<String, Object> field) {
        String innerItemType = null;
        if ("List".equals(simpleType)) {
            innerItemType = extractInnerItemType(field);
        }
        Map<String, Object> subfieldSchema = extractSubfieldSchema(field);
        if (innerItemType != null || subfieldSchema != null) {
            return DefaultValueBuilder.buildExpressionWithInnerType(rawValue, simpleType, innerItemType, subfieldSchema);
        }
        return DefaultValueBuilder.buildExpression(rawValue, simpleType);
    }

    // -------------------------------------------------------------------------
    // Private helpers — schema extraction
    // -------------------------------------------------------------------------

    @SuppressWarnings("unchecked")
    private static Map<String, Object> extractSubfieldSchemaFromListInner(Map<String, Object> attributes) {
        Map<String, Object> innerField = (Map<String, Object>) attributes.get("field");
        if (innerField == null) return null;
        String innerFieldType = (String) innerField.get("fieldType");
        if (innerFieldType == null) return null;
        String innerSimpleType = innerFieldType.substring(innerFieldType.lastIndexOf('.') + 1);
        if (!isMultiOrEntity(innerSimpleType)) return null;
        Map<String, Object> innerAttrs = (Map<String, Object>) innerField.get("attributes");
        return innerAttrs != null ? extractSchemaFromFields(innerAttrs) : null;
    }

    /**
     * Extracts subfield type schema from a field's {@code attributes.fields[]} array.
     *
     * @param attributes the attributes map containing a {@code fields} list
     * @return a map from subfield name to type descriptor, or {@code null} if the structure is absent
     */
    @SuppressWarnings("unchecked")
    private static Map<String, Object> extractSchemaFromFields(Map<String, Object> attributes) {
        Object fieldsObj = attributes.get("fields");
        if (!(fieldsObj instanceof List<?> fieldsList)) return null;
        Map<String, Object> schema = new LinkedHashMap<>();
        for (Object fieldObj : fieldsList) {
            if (!(fieldObj instanceof Map<?, ?>)) continue;
            Map<String, Object> sf = (Map<String, Object>) fieldObj;
            String sfName = (String) sf.get("name");
            String sfFieldType = (String) sf.get("fieldType");
            if (sfName == null || sfFieldType == null) continue;
            String sfSimpleType = sfFieldType.substring(sfFieldType.lastIndexOf('.') + 1);
            addFieldToSchema(schema, sf, sfName, sfSimpleType);
        }
        return schema.isEmpty() ? null : schema;
    }

    @SuppressWarnings("unchecked")
    private static void addFieldToSchema(Map<String, Object> schema, Map<String, Object> sf,
                                         String sfName, String sfSimpleType) {
        if (isMultiOrEntity(sfSimpleType)) {
            schema.put(sfName, buildMultiOrEntityDescriptor(sf, sfSimpleType));
        } else if ("List".equals(sfSimpleType)) {
            schema.put(sfName, buildListDescriptor(sf));
        } else {
            schema.put(sfName, sfSimpleType);
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> buildMultiOrEntityDescriptor(Map<String, Object> sf, String sfSimpleType) {
        Map<String, Object> descriptor = new LinkedHashMap<>();
        descriptor.put("type", sfSimpleType);
        Map<String, Object> sfAttrs = (Map<String, Object>) sf.get("attributes");
        if (sfAttrs != null) {
            Map<String, Object> nestedSchema = extractSchemaFromFields(sfAttrs);
            if (nestedSchema != null) {
                descriptor.put("fields", nestedSchema);
            }
        }
        return descriptor;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> buildListDescriptor(Map<String, Object> sf) {
        Map<String, Object> descriptor = new LinkedHashMap<>();
        descriptor.put("type", "List");
        Map<String, Object> sfAttrs = (Map<String, Object>) sf.get("attributes");
        if (sfAttrs == null) return descriptor;
        Map<String, Object> innerField = (Map<String, Object>) sfAttrs.get("field");
        if (innerField == null) return descriptor;
        String innerType = (String) innerField.get("fieldType");
        if (innerType == null) return descriptor;
        String innerSimple = innerType.substring(innerType.lastIndexOf('.') + 1);
        descriptor.put("innerType", innerSimple);
        addInnerFieldsIfMultiOrEntity(descriptor, innerField, innerSimple);
        return descriptor;
    }

    @SuppressWarnings("unchecked")
    private static void addInnerFieldsIfMultiOrEntity(Map<String, Object> descriptor,
                                                       Map<String, Object> innerField, String innerSimple) {
        if (!isMultiOrEntity(innerSimple)) return;
        Map<String, Object> innerAttrs = (Map<String, Object>) innerField.get("attributes");
        if (innerAttrs == null) return;
        Map<String, Object> innerSchema = extractSchemaFromFields(innerAttrs);
        if (innerSchema != null) {
            descriptor.put("innerFields", innerSchema);
        }
    }

    private static boolean isMultiOrEntity(String simpleType) {
        return "MultiField".equals(simpleType)
                || "Entity".equals(simpleType)
                || "EntityReference".equals(simpleType);
    }

    // -------------------------------------------------------------------------
    // Inner-field options population (synonyms + defaultValue on ObjectNode)
    // -------------------------------------------------------------------------

    /**
     * Populates field options (synonyms and defaultValue) from LLM overrides onto the
     * already-constructed {@code fieldOptions} ObjectNode. Synonyms go into nlpHints;
     * defaultValue is expressed as a typed Expression node.
     * Entity/EntityReference defaultValues are skipped — not supported in Ask A Person.
     *
     * @param mapper         Jackson ObjectMapper instance
     * @param fieldOptions   the fieldOptions node to mutate
     * @param dataType       the field type (e.g., "Text", "List")
     * @param options        the structural options for this field (used to resolve inner type for List)
     * @param llmOverrides   flat map of LLM-provided overrides; ignored if {@code null}
     * @param optionsSettings settings map used to resolve context variables; may be {@code null}
     */
    @SuppressWarnings("unchecked")
    static void applyFieldNodeOptions(ObjectMapper mapper, ObjectNode fieldOptions, String dataType,
                                      Object options, Map<String, Object> llmOverrides,
                                      Map<String, Object> optionsSettings) {
        if (llmOverrides == null) return;
        applySynonymsToFieldOptions(fieldOptions, dataType, llmOverrides);
        applyDefaultValueToFieldOptions(mapper, fieldOptions, dataType, options, llmOverrides, optionsSettings);
    }

    private static void applySynonymsToFieldOptions(ObjectNode fieldOptions, String dataType,
                                                    Map<String, Object> llmOverrides) {
        Object synonyms = llmOverrides.get("synonyms");
        if (!(synonyms instanceof List) || ((List<?>) synonyms).isEmpty()) return;
        ObjectNode nlpHintsNode = (ObjectNode) fieldOptions.get("nlpHints");
        if (nlpHintsNode == null) return;
        ArrayNode nlpValueArray = nlpHintsNode.putArray("value");
        ObjectNode synonymEntry = nlpValueArray.addObject();
        ArrayNode synonymsArray = synonymEntry.putArray("value");
        for (Object s : (List<?>) synonyms) {
            synonymsArray.add(s.toString());
        }
        synonymEntry.put("valueType", "com.krista.net.nlp.Synonyms");
        LOGGER.info("buildGenericFieldNode: applied {} synonym(s) for inner field type '{}'",
                ((List<?>) synonyms).size(), dataType);
    }

    /**
     * Applies a defaultValue Expression to fieldOptions when llmOverrides contains one.
     * Entity/EntityReference types are skipped — they do not support defaultValues in Ask A Person.
     */
    @SuppressWarnings("unchecked")
    private static void applyDefaultValueToFieldOptions(ObjectMapper mapper, ObjectNode fieldOptions,
                                                        String dataType, Object options,
                                                        Map<String, Object> llmOverrides,
                                                        Map<String, Object> optionsSettings) {
        Object defaultValue = llmOverrides.get("defaultValue");
        if (defaultValue == null) return;
        if ("Entity".equalsIgnoreCase(dataType) || "EntityReference".equalsIgnoreCase(dataType)) return;
        String innerDefaultValueType = llmOverrides.get("defaultValueType") instanceof String
                ? (String) llmOverrides.get("defaultValueType") : null;
        List<AIContextVariable> ctxVars = optionsSettings != null
                ? (List<AIContextVariable>) optionsSettings.get("_contextVariables") : null;
        Map<String, Object> expression = resolveInnerDefaultExpression(
                defaultValue, dataType, options, innerDefaultValueType, ctxVars);
        if (expression == null) return;
        ObjectNode defaultValueNode = buildExpressionNode(mapper, expression);
        fieldOptions.set("defaultValue", defaultValueNode);
        LOGGER.info("buildGenericFieldNode: applied defaultValue for inner field type '{}'", dataType);
    }

    private static Map<String, Object> resolveInnerDefaultExpression(Object defaultValue, String dataType,
                                                                      Object options, String valueType,
                                                                      List<AIContextVariable> ctxVars) {
        if ("CONTEXT_VARIABLE".equalsIgnoreCase(valueType)) {
            return DefaultValueBuilder.buildExpression(defaultValue, dataType, ctxVars, valueType);
        }
        if ("List".equalsIgnoreCase(dataType)) {
            String innerType = ComplexFieldVariableBuilder.extractInnerDataType(options);
            return DefaultValueBuilder.buildExpressionWithInnerType(defaultValue, dataType, innerType);
        }
        return DefaultValueBuilder.buildExpression(defaultValue, dataType, ctxVars, valueType);
    }

    private static ObjectNode buildExpressionNode(ObjectMapper mapper, Map<String, Object> expression) {
        ObjectNode defaultValueNode = mapper.createObjectNode();
        defaultValueNode.put("fieldType", "Expression");
        ObjectNode valueNode = defaultValueNode.putObject("value");
        valueNode.put("type", "Expression");
        valueNode.put("expression", (String) expression.get("expression"));
        valueNode.put("yieldValue", (String) expression.get("yieldValue"));
        valueNode.put("language", (String) expression.get("language"));
        valueNode.putArray("consumedVariables");
        return defaultValueNode;
    }
}
