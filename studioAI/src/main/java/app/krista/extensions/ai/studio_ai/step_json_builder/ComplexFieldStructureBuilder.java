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

import app.krista.extensions.ai.studio_ai.constants.Constants;
import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.KristaFieldTypeMap.KRISTA_FIELD_MAP;
import static app.krista.extensions.ai.studio_ai.constants.KristaFieldTypeMap.YIELD_MAP;

/**
 * Builder for complex field structures (List and MultiField) with nested field definitions.
 * Handles unlimited nesting levels for List→MultiField, MultiField→List, MultiField→MultiField, List→List.
 *
 * <p>This class was extracted from FieldJSONBuilder to maintain the 500-line class limit.
 * It uses ObjectMapper-based JSON construction for complex nested structures, while FieldJSONBuilder
 * uses template-based generation for simple fields.</p>
 */
public class ComplexFieldStructureBuilder {

    private static final Logger LOGGER = LoggerFactory.getLogger(ComplexFieldStructureBuilder.class);

    /**
     * Generates complete field structure for Inform a Person step, including proper handling
     * of List and MultiField types with their inner field definitions.
     *
     * <p>This method builds field structures by extracting information from AIContextVariable.subAIContextVariables:
     * <ul>
     *   <li>Simple fields (Text, Number, etc.): Uses standard template</li>
     *   <li>List fields: Builds attributes.field with inner field definition from first subAIContextVariable</li>
     *   <li>MultiField fields: Builds attributes.fields array with all subfield definitions from subAIContextVariables</li>
     *   <li>Nested structures: Handles List→MultiField, MultiField→List, MultiField→MultiField, List→List recursively</li>
     * </ul>
     *
     * @param variableName      The display name/label for the field
     * @param contextVariable   The AIContextVariable containing field type and structure information
     * @param contextVariables  All available context variables for expression building
     * @return Complete field structure as Map, or null if error occurs
     */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> getCompleteFieldStructure(String variableName, AIContextVariable contextVariable, List<AIContextVariable> contextVariables) {
        try {
            if (contextVariable == null) {
                LOGGER.warn("Null contextVariable for variableName: {}", variableName);
                return null;
            }

            String variableType = contextVariable.getFieldType();
            if (variableType == null) {
                LOGGER.warn("Null fieldType for variableName: {}", variableName);
                return null;
            }

            LOGGER.info("Building complete field structure for '{}' of type '{}'", variableName, variableType);

            // Entity/EntityReference types need entityTypeDomain from metaData
            if (isEntityFieldType(variableType)) {
                return buildEntityFieldStructure(variableName, contextVariable, contextVariables);
            }

            // For simple field types, use the existing template-based approach
            if (!isComplexFieldType(variableType)) {
                LOGGER.debug("Simple field type '{}' - using template approach", variableType);
                Object options = null;
                if (contextVariable.getMetaData() != null) {
                    options = contextVariable.getMetaData().get("options");
                }
                return FieldJSONBuilder.get(variableName, variableType, options, contextVariables);
            }

            // For complex types (List, MultiField), build structure using ObjectMapper
            ObjectMapper objectMapper = new ObjectMapper();
            ObjectNode rootNode = objectMapper.createObjectNode();

            // Build root level fields
            String localId = FieldJSONBuilder.generateRandomAlphanumeric();
            rootNode.put("localId", localId);
            rootNode.put("label", variableName);

            // Build the field node
            ObjectNode fieldNode = rootNode.putObject("field");
            fieldNode.put("type", "Field");
            fieldNode.put("fieldType", KRISTA_FIELD_MAP.get(variableType));

            // Build field structure based on type
            if ("List".equalsIgnoreCase(variableType)) {
                buildListFieldStructure(fieldNode, contextVariable, contextVariables);
            } else if ("MultiField".equalsIgnoreCase(variableType)) {
                buildMultiFieldStructure(fieldNode, contextVariable, contextVariables);
            }

            // Build expression and yieldValue for defaultValue
            List<String> fieldNames = new LinkedList<>(Arrays.asList(variableName.split("\\.")));
            String expression = FieldJSONBuilder.getSubVarsExpression(fieldNames, contextVariables, variableName);
            // Unescape for ObjectMapper (getSubVarsExpression returns escaped quotes for template replacement)
            expression = expression.replace("\\\\\"", "\"");

            // For MultiField, build custom yieldValue based on first subfield type
            String yieldValue;
            if ("MultiField".equalsIgnoreCase(variableType)) {
                yieldValue = buildMultiFieldYieldValue(contextVariable);
            } else {
                yieldValue = YIELD_MAP.getOrDefault(variableType, "Text");
            }

            // Build field options with defaultValue
            buildFieldOptions(fieldNode, true, expression, yieldValue, contextVariables);

            // Build field translations
            buildTranslations(fieldNode);

            // Build defaultValue at root level
            ObjectNode defaultValueNode = rootNode.putObject("defaultValue");
            defaultValueNode.put("type", "Expression");
            defaultValueNode.put("expression", expression);
            defaultValueNode.put("yieldValue", yieldValue);
            defaultValueNode.put("language", "Variable");
            defaultValueNode.putArray("consumedVariables");

            // Root level additional fields
            rootNode.put("readOnly", false);
            rootNode.put("hidden", false);
            rootNode.putArray("additionalNlpHints");
            rootNode.put("displayLabel", "");

            // Root level translations
            ObjectNode rootTranslationsNode = rootNode.putObject("translations");
            rootTranslationsNode.put("type", "com.krista.model.translation.MultiTranslationMap");
            rootTranslationsNode.putObject("translations");

            // Convert to Map
            String jsonString = objectMapper.writeValueAsString(rootNode);
            Map<String, Object> result = Constants.GSON.fromJson(jsonString, Map.class);

            LOGGER.info("Successfully built complete field structure for '{}'", variableName);
            return result;

        } catch (Exception e) {
            LOGGER.error("Error generating complete field structure for variableName: {}, error: {}", variableName, e.getMessage(), e);
            return null;
        }
    }


    /**
     * Checks if the field type is complex (List or MultiField) requiring special structure building.
     *
     * @param fieldType The field type to check
     * @return true if the field type is List or MultiField, false otherwise
     */
    private static boolean isComplexFieldType(String fieldType) {
        return "List".equalsIgnoreCase(fieldType) || "MultiField".equalsIgnoreCase(fieldType);
    }

    private static boolean isEntityFieldType(String fieldType) {
        return "Entity".equalsIgnoreCase(fieldType) || "EntityReference".equalsIgnoreCase(fieldType);
    }

    /**
     * Populates entity-specific attributes (entityTypeDomain, invokerId, invokeAsUser, etc.)
     * on an attributes node, using entityTypeDomain from the context variable's metaData.
     * Used for Entity/EntityReference types that appear as:
     * <ul>
     *   <li>Inner field of a List (e.g., List of Entity)</li>
     *   <li>Subfield of a MultiField</li>
     * </ul>
     * Returns {@code true} if entity attributes were populated, {@code false} if metaData was missing.
     */
    @SuppressWarnings("unchecked")
    private static boolean populateEntityAttributes(ObjectNode attributesNode, AIContextVariable contextVariable) {
        Map<String, Object> metaData = contextVariable.getMetaData();
        if (metaData == null || metaData.isEmpty()) {
            return false;
        }
        Map<String, Object> entityTypeDomain = (Map<String, Object>) metaData.get("entityTypeDomain");
        if (entityTypeDomain == null) {
            return false;
        }

        // Extract invokerId from registry for the top-level invokerId attribute
        String invokerId = null;
        Map<String, Object> registry = (Map<String, Object>) entityTypeDomain.get("registry");
        if (registry != null) {
            invokerId = (String) registry.get("invokerId");
        }

        // Standard entity field attributes (matches EntityFieldJSONBuilder output for top-level entities)
        attributesNode.put("invokeAsUser", false);
        attributesNode.put("alwaysSynthesizeInTestMode", true);
        attributesNode.put("visualWidth", "L");

        // Build entityTypeDomain node
        ObjectNode entityTypeDomainNode = attributesNode.putObject("entityTypeDomain");
        entityTypeDomainNode.put("type", "EntityType");
        Object entityId = entityTypeDomain.get("entityId");
        if (entityId != null) entityTypeDomainNode.put("entityId", entityId.toString());
        Object entityName = entityTypeDomain.get("entityName");
        if (entityName != null) entityTypeDomainNode.put("entityName", entityName.toString());

        if (registry != null) {
            ObjectNode registryNode = entityTypeDomainNode.putObject("registry");
            for (Map.Entry<String, Object> entry : registry.entrySet()) {
                if (entry.getValue() != null) {
                    registryNode.put(entry.getKey(), entry.getValue().toString());
                }
            }
        }

        if (invokerId != null) {
            attributesNode.put("invokerId", invokerId);
        }

        return true;
    }

    /**
     * Builds field structure for Entity/EntityReference types in Inform A Person.
     * Uses entityTypeDomain from the context variable's metaData (provided by webmono3)
     * and adds defaultValue expression to reference the existing variable.
     *
     * <p>This combines two concerns:
     * <ul>
     *   <li>Entity identity (entityTypeDomain) — from {@link EntityFieldJSONBuilder}</li>
     *   <li>Variable reference (defaultValue expression) — same pattern as List/MultiField above</li>
     * </ul>
     */
    @SuppressWarnings("unchecked")
    private static Map<String, Object> buildEntityFieldStructure(String variableName, AIContextVariable contextVariable,
                                                                  List<AIContextVariable> contextVariables) {

        Map<String, Object> metaData = contextVariable.getMetaData();
        Map<String, Object> entityTypeDomain = null;
        if (metaData != null) {
            entityTypeDomain = (Map<String, Object>) metaData.get("entityTypeDomain");
        }

        if (entityTypeDomain == null) {
            LOGGER.warn("Entity variable '{}' has no entityTypeDomain in metaData — cannot build proper entity field", variableName);
            return null;
        }

        // Delegate to EntityFieldJSONBuilder to get the proper entity structure
        Map<String, Object> entityField = EntityFieldJSONBuilder.getNewEntityVariable(variableName, entityTypeDomain, false);
        if (entityField == null) {
            LOGGER.warn("EntityFieldJSONBuilder returned null for '{}' — falling back", variableName);
            return null;
        }

        // Add defaultValue expression to reference the existing variable
        // EntityFieldJSONBuilder builds for CREATE (Ask A Person); Inform A Person needs REFERENCE
        List<String> fieldNames = new LinkedList<>(Arrays.asList(variableName.split("\\.")));
        String expression = FieldJSONBuilder.getSubVarsExpression(fieldNames, contextVariables, variableName);
        expression = expression.replace("\\\\\"", "\"");
        String yieldValue = YIELD_MAP.getOrDefault(contextVariable.getFieldType(), "?");

        // Add defaultValue at field.options level
        Map<String, Object> field = (Map<String, Object>) entityField.get("field");
        if (field != null) {
            Map<String, Object> options = (Map<String, Object>) field.get("options");
            if (options != null) {
                Map<String, Object> defaultValueOption = new LinkedHashMap<>();
                Map<String, Object> valueNode = new LinkedHashMap<>();
                valueNode.put("type", "Expression");
                valueNode.put("expression", expression);
                valueNode.put("yieldValue", yieldValue);
                valueNode.put("language", "Variable");
                valueNode.put("consumedVariables", new ArrayList<>());
                defaultValueOption.put("value", valueNode);
                defaultValueOption.put("fieldType", "Expression");
                options.put("defaultValue", defaultValueOption);
            }
        }

        // Add defaultValue at root level (same pattern as List/MultiField)
        Map<String, Object> rootDefaultValue = new LinkedHashMap<>();
        rootDefaultValue.put("type", "Expression");
        rootDefaultValue.put("expression", expression);
        rootDefaultValue.put("yieldValue", yieldValue);
        rootDefaultValue.put("language", "Variable");
        rootDefaultValue.put("consumedVariables", new ArrayList<>());
        entityField.put("defaultValue", rootDefaultValue);

        LOGGER.info("Built Entity field structure for '{}' with entityTypeDomain", variableName);
        return entityField;
    }

    /**
     * Builds the yieldValue for a MultiField based on its first subfield type.
     * Format: "Map<FirstFieldYieldType, ?>"
     *
     * @param contextVariable The MultiField context variable
     * @return The yieldValue string (e.g., "Map<Text, ?>" or "Map<?, ?>" if no subfields)
     */
    private static String buildMultiFieldYieldValue(AIContextVariable contextVariable) {
        List<AIContextVariable> subVars = contextVariable.getSubAIContextVariables();
        if (subVars == null || subVars.isEmpty()) {
            return "Map<?, ?>";
        }

        AIContextVariable firstSubfield = subVars.getFirst();
        String firstFieldType = firstSubfield.getFieldType();
        String firstFieldYieldType = YIELD_MAP.getOrDefault(firstFieldType, "?");

        return "Map<" + firstFieldYieldType + ", ?>";
    }

    /**
     * Builds List field structure with inner field definition from subAIContextVariables.
     *
     * @param fieldNode        The field node to build structure into
     * @param contextVariable  The List context variable
     * @param contextVariables All context variables for expression building
     */
    private static void buildListFieldStructure(ObjectNode fieldNode, AIContextVariable contextVariable, List<AIContextVariable> contextVariables) {
        LOGGER.info("Building List field structure for '{}'", contextVariable.getName());

        ObjectNode attributesNode = fieldNode.putObject("attributes");
        ObjectNode innerFieldNode = attributesNode.putObject("field");

        // Get inner field type from first subAIContextVariable
        List<AIContextVariable> subVars = contextVariable.getSubAIContextVariables();
        if (subVars == null || subVars.isEmpty()) {
            LOGGER.warn("List field '{}' has no subAIContextVariables - creating empty Text field", contextVariable.getName());
            innerFieldNode.put("type", "Field");
            innerFieldNode.put("fieldType", "com.krista.fields.Text");
            ObjectNode innerAttributesNode = innerFieldNode.putObject("attributes");
            innerAttributesNode.put("visualWidth", "S");
            innerAttributesNode.put("trim", true);
            buildFieldOptions(innerFieldNode, true);
            buildTranslations(innerFieldNode);
            return;
        }

        AIContextVariable innerTypeVar = subVars.getFirst();
        String innerFieldType = innerTypeVar.getFieldType();
        LOGGER.info("List inner field type: '{}'", innerFieldType);

        innerFieldNode.put("type", "Field");
        String kristaFieldType = KRISTA_FIELD_MAP.get(innerFieldType);
        innerFieldNode.put("fieldType", kristaFieldType);

        // Build inner field structure based on type
        if ("MultiField".equalsIgnoreCase(innerFieldType)) {
            buildMultiFieldStructure(innerFieldNode, innerTypeVar, contextVariables);
        } else if ("List".equalsIgnoreCase(innerFieldType)) {
            // Nested List (List of List)
            buildListFieldStructure(innerFieldNode, innerTypeVar, contextVariables);
        } else if (isEntityFieldType(innerFieldType)) {
            // List of Entity/EntityReference — populate entity attributes from metaData
            ObjectNode innerAttributesNode = innerFieldNode.putObject("attributes");
            if (!populateEntityAttributes(innerAttributesNode, innerTypeVar)) {
                LOGGER.warn("Inner Entity field of List '{}' has no entityTypeDomain — using defaults", contextVariable.getName());
                addSimpleFieldDefaults(innerAttributesNode, innerFieldType);
            }
        } else {
            // Check if this is a complex field type (DateTimeRange, DateRange, Address, Location)
            ObjectNode innerAttributesNode = innerFieldNode.putObject("attributes");

            if (isComplexInnerFieldType(innerFieldType)) {
                addComplexFieldAttributes(innerAttributesNode, innerFieldType);
            } else {
                // Simple field — use type-aware defaults consistent with ComplexFieldAttributeBuilder
                addSimpleFieldDefaults(innerAttributesNode, innerFieldType);
            }
            // Add options for PickOne/Checkboxes/PickList fields
            addPickOptionsFromMetaData(innerAttributesNode, innerTypeVar);
        }

        // Build inner field options and translations
        buildFieldOptions(innerFieldNode, true);
        buildTranslations(innerFieldNode);

        // CRITICAL: Log the final innerFieldNode structure to see if fieldType is still present
        LOGGER.info("[LIST-STRUCTURE] ✓ Completed building List structure for '{}'. InnerFieldNode keys: {}",
                contextVariable.getName(), innerFieldNode.fieldNames());
    }

    /**
     * Checks if the field type is a Complex field type (DateTimeRange, DateRange, Address, Location).
     * These types have predefined subfield structures and require special attribute handling.
     *
     * @param fieldType The field type to check (e.g., "DateTimeRange", "Address")
     * @return true if the field type is a complex type, false otherwise
     */
    private static boolean isComplexInnerFieldType(String fieldType) {
        if (fieldType == null) {
            return false;
        }
        return "DateTimeRange".equalsIgnoreCase(fieldType) ||
                "DateRange".equalsIgnoreCase(fieldType) ||
                "Address".equalsIgnoreCase(fieldType) ||
                "Location".equalsIgnoreCase(fieldType);
    }

    /**
     * Adds type-specific attributes for complex field types.
     * Matches the logic in ListFieldBuilder.addComplexFieldAttributes() to ensure consistency
     * between ManageInfo field structures and Inform A Person form field structures.
     *
     * @param attributesNode The attributes node to populate
     * @param fieldType      The complex field type (e.g., "DateTimeRange", "DateRange")
     */
    private static void addComplexFieldAttributes(ObjectNode attributesNode, String fieldType) {
        switch (fieldType) {
            case "DateRange":
                // DateRange: no visualWidth, no includeTimeOfDay per platform invariants
                attributesNode.put("allowPast", true);
                attributesNode.put("allowToday", true);
                attributesNode.put("allowFuture", true);
                attributesNode.put("defaultTimeSpan", 1);
                break;
            case "DateTimeRange":
                // DateTimeRange: visualWidth "M", no allowToday per platform invariants
                attributesNode.put("allowPast", true);
                attributesNode.put("allowFuture", true);
                attributesNode.put("defaultTimeSpan", 1);
                attributesNode.put("visualWidth", "M");
                break;
            case "Location":
                attributesNode.put("allowMapSelection", true);
                break;
            default:
                attributesNode.put("visualWidth", "M");
                break;
        }
    }

    /**
     * Adds type-aware default attributes for simple (non-container, non-complex) field types.
     * Consistent with {@link ComplexFieldAttributeBuilder#buildSimpleAttributes} to ensure
     * Inform A Person renders fields with the same defaults as Ask A Person / Person Makes A Request.
     *
     * @param attributesNode the attributes node to populate
     * @param fieldType      the simple field type (e.g., "Text", "Number", "Date")
     */
    private static void addSimpleFieldDefaults(ObjectNode attributesNode, String fieldType) {
        if (fieldType == null) {
            attributesNode.put("visualWidth", "S");
            return;
        }
        switch (fieldType.toLowerCase()) {
            case "text":
            case "paragraph":
            case "richtext":
            case "propernoun":
            case "person":
            case "identifier":
                attributesNode.put("visualWidth", "S");
                attributesNode.put("trim", true);
                break;
            case "date":
            case "time":
                attributesNode.put("visualWidth", "S");
                attributesNode.put("includeTimeOfDay", true);
                attributesNode.put("allowPast", true);
                attributesNode.put("allowToday", true);
                attributesNode.put("allowFuture", true);
                break;
            case "label":
                attributesNode.put("visualWidth", "L");
                attributesNode.put("displayText", true);
                attributesNode.put("displayImage", false);
                break;
            case "rating":
                attributesNode.put("visualWidth", "S");
                attributesNode.put("ratingIcon", "Star");
                break;
            default:
                attributesNode.put("visualWidth", "S");
                break;
        }
    }

    /**
     * Builds MultiField structure with fields array from subAIContextVariables.
     *
     * @param fieldNode        The field node to build structure into
     * @param contextVariable  The MultiField context variable
     * @param contextVariables All context variables for expression building
     */
    private static void buildMultiFieldStructure(ObjectNode fieldNode, AIContextVariable contextVariable, List<AIContextVariable> contextVariables) {
        LOGGER.info("Building MultiField structure for '{}'", contextVariable.getName());

        ObjectNode attributesNode = fieldNode.putObject("attributes");
        com.fasterxml.jackson.databind.node.ArrayNode fieldsArray = attributesNode.putArray("fields");

        // Get subfields from subAIContextVariables
        List<AIContextVariable> subVars = contextVariable.getSubAIContextVariables();
        if (subVars == null || subVars.isEmpty()) {
            LOGGER.info("MultiField '{}' has no subAIContextVariables - creating empty fields array", contextVariable.getName());
            return;
        }

        // Build each subfield
        for (AIContextVariable subVar : subVars) {
            ObjectNode subfieldNode = fieldsArray.addObject();
            subfieldNode.put("type", "NamedField");
            subfieldNode.put("name", subVar.getName());
            subfieldNode.put("fieldType", KRISTA_FIELD_MAP.get(subVar.getFieldType()));

            String subfieldType = subVar.getFieldType();

            // Build subfield structure based on type
            if ("MultiField".equalsIgnoreCase(subfieldType)) {
                // Nested MultiField
                buildMultiFieldStructure(subfieldNode, subVar, contextVariables);
            } else if ("List".equalsIgnoreCase(subfieldType)) {
                // List within MultiField
                buildListFieldStructure(subfieldNode, subVar, contextVariables);
            } else if (isEntityFieldType(subfieldType)) {
                // Entity/EntityReference subfield of MultiField — populate entity attributes from metaData
                ObjectNode subfieldAttributesNode = subfieldNode.putObject("attributes");
                if (!populateEntityAttributes(subfieldAttributesNode, subVar)) {
                    LOGGER.warn("Entity subfield of MultiField '{}' has no entityTypeDomain — using defaults", contextVariable.getName());
                    addSimpleFieldDefaults(subfieldAttributesNode, subfieldType);
                }
            } else {
                // Simple subfield — use type-aware defaults
                ObjectNode subfieldAttributesNode = subfieldNode.putObject("attributes");
                // Add options for PickOne/Checkboxes/PickList subfields
                addSimpleFieldDefaults(subfieldAttributesNode, subfieldType);
                addPickOptionsFromMetaData(subfieldAttributesNode, subVar);
            }

            // Build subfield options and translations
            buildFieldOptions(subfieldNode, true);
            buildTranslations(subfieldNode);
        }
    }

    /**
     * Extracts options from AIContextVariable metaData and adds them to the attributes node
     * for PickOne, PickList, and Checkboxes field types.
     *
     * @param attributesNode   The attributes node to add options to
     * @param contextVariable  The context variable containing metaData with options
     */
    @SuppressWarnings("unchecked")
    private static void addPickOptionsFromMetaData(ObjectNode attributesNode, AIContextVariable contextVariable) {
        String fieldType = contextVariable.getFieldType();
        if (!"PickOne".equalsIgnoreCase(fieldType) && !"PickList".equalsIgnoreCase(fieldType) && !"Checkboxes".equalsIgnoreCase(fieldType)) {
            return;
        }
        if (contextVariable.getMetaData() != null && contextVariable.getMetaData().containsKey("options")) {
            Object optionsObj = contextVariable.getMetaData().get("options");
            if (optionsObj instanceof List) {
                List<String> optionsList = (List<String>) optionsObj;
                if (!optionsList.isEmpty()) {
                    com.fasterxml.jackson.databind.node.ArrayNode optionsArray = attributesNode.putArray("options");
                    for (String option : optionsList) {
                        optionsArray.add(option);
                    }
                    LOGGER.debug("Added {} options for '{}' field '{}'", optionsList.size(), fieldType, contextVariable.getName());
                }
            }
        }
    }

    /**
     * Builds the options structure for a field node.
     *
     * @param fieldNode  The field node to add options to
     * @param isRequired Whether the field is required
     */
    private static void buildFieldOptions(ObjectNode fieldNode, boolean isRequired) {
        buildFieldOptions(fieldNode, isRequired, null, null, null);
    }


    /**
     * Builds the options structure for a field node with optional defaultValue.
     *
     * @param fieldNode        The field node to add options to
     * @param isRequired       Whether the field is required
     * @param expression       The expression for defaultValue (null to skip defaultValue)
     * @param yieldValue       The yieldValue for defaultValue
     * @param contextVariables Context variables for expression building
     */
    private static void buildFieldOptions(ObjectNode fieldNode, boolean isRequired, String expression, String yieldValue, List<AIContextVariable> contextVariables) {
        ObjectNode optionsNode = fieldNode.putObject("options");

        // Required field
        ObjectNode requiredNode = optionsNode.putObject("required");
        requiredNode.put("value", isRequired);
        requiredNode.put("fieldType", "Boolean");

        // DefaultValue field (only if expression is provided)
        if (expression != null && yieldValue != null) {
            ObjectNode defaultValueNode = optionsNode.putObject("defaultValue");
            ObjectNode valueNode = defaultValueNode.putObject("value");
            valueNode.put("type", "Expression");
            valueNode.put("expression", expression);
            valueNode.put("yieldValue", yieldValue);
            valueNode.put("language", "Variable");
            valueNode.putArray("consumedVariables");
            defaultValueNode.put("fieldType", "Expression");
        }

        // NlpHints field
        ObjectNode nlpHintsNode = optionsNode.putObject("nlpHints");
        nlpHintsNode.putArray("value");
        nlpHintsNode.put("fieldType", "TypedValue[]");
    }

    /**
     * Builds the translations structure for a field node.
     *
     * @param fieldNode The field node to add translations to
     */
    private static void buildTranslations(ObjectNode fieldNode) {
        ObjectNode translationsNode = fieldNode.putObject("translations");
        translationsNode.put("type", "com.krista.model.translation.MultiTranslationMap");
        translationsNode.putObject("translations");
    }
}

