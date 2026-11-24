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
import app.krista.extensions.ai.studio_ai.constants.KristaFieldTypeMap;
import app.krista.extensions.ai.studio_ai.dto.ConversationStep;
import app.krista.extensions.ai.studio_ai.service.EntityService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.google.gson.reflect.TypeToken;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Type;
import java.util.*;

/**
 * Builds complete List and MultiField variable structures (pageField entries) for
 * Ask A Person (CST_1040) and Person Makes A Request (CST_1010) steps.
 *
 * <p>Unlike {@link ComplexFieldStructureBuilder} (which handles Inform A Person via
 * {@link app.krista.extensions.ai.studio_ai.dto.AIContextVariable}), this builder reads
 * directly from the LLM JSON response format ({@code Map<String, Object>} options).
 * Both builders produce the same output JSON structure.</p>
 *
 * <p>Type-specific defaults (e.g., {@code visualWidth:"S"}, {@code trim:true}) are applied
 * first; LLM-provided {@code attributes}, {@code visualWidth}, and {@code tooltip} override
 * them. This makes inner-field configurations fully dynamic based on the user's query.</p>
 *
 * <p>Attribute and options building is delegated to {@link ComplexFieldAttributeBuilder}.</p>
 *
 * <p>This is a utility class — all methods are static and it cannot be instantiated.</p>
 */
public class ComplexFieldVariableBuilder {

    private static final Logger LOGGER = LoggerFactory.getLogger(ComplexFieldVariableBuilder.class);
    private static final int MAX_NESTING_DEPTH = 20;
    private static final Type MAP_TYPE = new TypeToken<Map<String, Object>>() {}.getType();

    private ComplexFieldVariableBuilder() {
        // Utility class – do not instantiate
    }

    // -------------------------------------------------------------------------
    // Public API
    // -------------------------------------------------------------------------

    /**
     * Builds a complete List variable pageField entry (no entity resolution).
     *
     * @see #buildListVariable(String, Object, boolean, FieldProperties, Map, EntityService)
     */
    public static Map<String, Object> buildListVariable(
            String name, Object options, boolean isRequired, FieldProperties fieldProps) {
        return buildListVariable(name, options, isRequired, fieldProps, null, null);
    }

    /**
     * Builds a complete List variable pageField entry with entity resolution support for
     * Entity inner types at any nesting depth within the List structure.
     *
     * @param name            variable name from the LLM response
     * @param options         the variable's {@code options} object from the LLM response
     * @param isRequired      whether this field is required
     * @param fieldProps      optional display/hint overrides for the root field; may be {@code null}
     * @param optionsSettings options settings for entity metadata lookup; may be {@code null}
     * @param entityService   entity service for metadata resolution; may be {@code null}
     * @return a fully-formed pageField map ready to be added to the step's form page
     */
    public static Map<String, Object> buildListVariable(
            String name, Object options, boolean isRequired, FieldProperties fieldProps,
            Map<String, Object> optionsSettings, EntityService entityService) {
        return buildComplexVariable("List", name, options, isRequired, fieldProps, optionsSettings, entityService);
    }

    /**
     * Builds a complete MultiField variable pageField entry (no entity resolution).
     *
     * @see #buildMultiFieldVariable(String, Object, boolean, FieldProperties, Map, EntityService)
     */
    public static Map<String, Object> buildMultiFieldVariable(
            String name, Object options, boolean isRequired, FieldProperties fieldProps) {
        return buildMultiFieldVariable(name, options, isRequired, fieldProps, null, null);
    }

    /**
     * Builds a complete MultiField variable pageField entry with entity resolution support for
     * Entity subfields at any nesting depth within the MultiField structure.
     *
     * @param name            variable name from the LLM response
     * @param options         the variable's {@code options} object from the LLM response
     * @param isRequired      whether this field is required
     * @param fieldProps      optional display/hint overrides for the root field; may be {@code null}
     * @param optionsSettings options settings for entity metadata lookup; may be {@code null}
     * @param entityService   entity service for metadata resolution; may be {@code null}
     * @return a fully-formed pageField map ready to be added to the step's form page
     */
    public static Map<String, Object> buildMultiFieldVariable(
            String name, Object options, boolean isRequired, FieldProperties fieldProps,
            Map<String, Object> optionsSettings, EntityService entityService) {
        return buildComplexVariable("MultiField", name, options, isRequired, fieldProps, optionsSettings, entityService);
    }

    /** Shared orchestrator for List and MultiField variable building. */
    private static Map<String, Object> buildComplexVariable(
            String type, String name, Object options, boolean isRequired, FieldProperties fieldProps,
            Map<String, Object> optionsSettings, EntityService entityService) {
        name = sanitizeName(name, "build" + type + "Variable");
        ObjectMapper mapper = new ObjectMapper();
        try {

            // Thread contextVariables through optionsSettings for inner field variable default resolution
            if (fieldProps != null && fieldProps.getContextVariables() != null && optionsSettings != null) {

                optionsSettings.put("_contextVariables", fieldProps.getContextVariables());
            }
            ObjectNode rootNode = buildRootWrapper(mapper, name);
            ObjectNode fieldNode = buildGenericFieldNode(mapper, type, options, 0, isRequired, false, null, null,
                    optionsSettings, entityService);
            rootNode.set("field", fieldNode);
            String json = mapper.writeValueAsString(rootNode);
            Map<String, Object> result = Constants.GSON.fromJson(json, MAP_TYPE);
            ComplexFieldPropertyApplicator.applyFieldProperties(result, fieldProps);
            LOGGER.info("build{}Variable: built {} variable '{}'", type, type, name);
            return result;
        } catch (Exception e) {

            LOGGER.error("build{}Variable: failed for '{}': {}", type, name, e.getMessage(), e);
            throw new RuntimeException("Failed to build " + type + " variable: " + name, e);
        } finally {
            // Clean up transient key to avoid leaking into subsequent calls
            if (optionsSettings != null) {
                optionsSettings.remove("_contextVariables");
            }
        }
    }

    /**
     * Adds a pre-built complex field map to the step's form page fields.
     *
     * <p>Provides null safety at every level of the form structure — if any expected
     * node ({@code form}, {@code pages}, {@code pageFields}) is absent, the call is
     * silently ignored.</p>
     *
     * @param step     the ConversationStep to add the field to; ignored if {@code null}
     * @param fieldMap the fully-formed pageField map; ignored if {@code null}
     */
    @SuppressWarnings("unchecked")
    static void addComplexField(ConversationStep step, Map<String, Object> fieldMap) {
        if (fieldMap == null || step == null) return;
        Map<String, Object> attrs = step.getAttributes();
        if (attrs == null) return;
        Map<String, Object> form = (Map<String, Object>) attrs.get("form");
        if (form == null) return;
        List<Map<String, Object>> pages = (List<Map<String, Object>>) form.get("pages");
        if (pages == null || pages.isEmpty()) return;
        List<Object> pageFields = (List<Object>) pages.getFirst().get("pageFields");
        if (pageFields == null) return;
        pageFields.add(fieldMap);
    }

    // -------------------------------------------------------------------------
    // Core recursive builder
    // -------------------------------------------------------------------------

    /**
     * Recursively builds a single field node. Handles List, MultiField, Entity, and all leaf types.
     * Delegates attribute building to type-specific helpers and options population to
     * {@link ComplexFieldPropertyApplicator#applyFieldNodeOptions}.
     */
    private static ObjectNode buildGenericFieldNode(
            ObjectMapper mapper, String dataType, Object options,
            int depth, boolean isRequired, boolean isNamed, String subName,
            Map<String, Object> llmOverrides,
            Map<String, Object> optionsSettings, EntityService entityService) {
        if (depth > MAX_NESTING_DEPTH) {
            LOGGER.error("buildGenericFieldNode: exceeded max nesting depth {} for type '{}'",
                    MAX_NESTING_DEPTH, dataType);
            return mapper.createObjectNode();
        }
        if (dataType == null || dataType.isBlank()) {
            LOGGER.warn("buildGenericFieldNode: dataType null/blank at depth {}, defaulting to Text", depth);
            dataType = "Text";
        }
        ObjectNode node = mapper.createObjectNode();
        node.put("type", isNamed ? "NamedField" : "Field");
        if (isNamed) {
            node.put("name", subName != null ? subName : "Field");
        }
        node.put("fieldType",
                KristaFieldTypeMap.KRISTA_FIELD_MAP.getOrDefault(dataType, "com.krista.fields." + dataType));
        applyTypeAttributes(mapper, node, dataType, options, depth, llmOverrides, optionsSettings, entityService);
        ObjectNode fieldOptions = ComplexFieldAttributeBuilder.buildFieldOptions(mapper, isRequired, dataType);
        ComplexFieldPropertyApplicator.applyFieldNodeOptions(mapper, fieldOptions, dataType, options, llmOverrides, optionsSettings);
        node.set("options", fieldOptions);
        node.set("translations", ComplexFieldAttributeBuilder.buildTranslations(mapper));
        return node;
    }

    /**
     * Dispatches type-specific attribute building for a field node and applies any
     * LLM overrides appropriate for the type (container overrides or entity overrides).
     */
    private static void applyTypeAttributes(ObjectMapper mapper, ObjectNode node, String dataType, Object options,
                                            int depth, Map<String, Object> llmOverrides,
                                            Map<String, Object> optionsSettings, EntityService entityService) {
        if ("List".equalsIgnoreCase(dataType)) {
            buildListAttributes(mapper, node, options, depth, optionsSettings, entityService);
            applyContainerOverrides(mapper, node, llmOverrides);
        } else if ("MultiField".equalsIgnoreCase(dataType)) {
            buildMultiFieldAttributes(mapper, node, options, depth, optionsSettings, entityService);
            applyContainerOverrides(mapper, node, llmOverrides);
        } else if ("Entity".equalsIgnoreCase(dataType) || "EntityReference".equalsIgnoreCase(dataType)) {
            ComplexFieldAttributeBuilder.buildEntityAttributes(mapper, node, options, optionsSettings, entityService);
            applyEntityOverrides(mapper, node, llmOverrides);
            // Entity fields must use EntityReference fieldType for the UI to render correctly
            node.put("fieldType", "com.krista.fields.EntityReference");
        } else {
            node.set("attributes", ComplexFieldAttributeBuilder.buildSimpleAttributes(mapper, dataType, options, llmOverrides));
        }
    }

    /**
     * Applies universal overrides (toolTip, visualWidth, allowContextLookup) to an Entity field's
     * attributes node. Entity inner fields support these overrides but not the full container-override set.
     */
    private static void applyEntityOverrides(ObjectMapper mapper, ObjectNode node, Map<String, Object> llmOverrides) {
        if (llmOverrides == null) return;
        ObjectNode entityAttrs = (ObjectNode) node.get("attributes");
        if (entityAttrs == null) return;
        Object tip = llmOverrides.get("toolTip");
        if (tip != null) entityAttrs.set("toolTip", mapper.valueToTree(tip));
        Object vw = llmOverrides.get("visualWidth");
        if (vw != null) entityAttrs.set("visualWidth", mapper.valueToTree(vw));
        Object acl = llmOverrides.get("allowContextLookup");
        if (acl != null) entityAttrs.set("allowContextLookup", mapper.valueToTree(acl));
    }

    /**
     * Populates {@code attributes.field} for a List-type field node.
     * Extracts inner field properties (attributes, tooltip, visualWidth) from the options
     * descriptor so they are applied on top of type defaults for the inner field.
     */
    private static void buildListAttributes(ObjectMapper mapper, ObjectNode node, Object options, int depth,
                                            Map<String, Object> optionsSettings, EntityService entityService) {
        Map<String, Object> optionsMap = ComplexFieldAttributeBuilder.toOptionsMap(options);
        String innerDataType = extractInnerDataType(options);
        Object innerOptions = (optionsMap != null) ? optionsMap.get("options") : null;
        // Handle flattened format where "fields" is directly in optionsMap instead of nested under "options"
        if (innerOptions == null && optionsMap != null && "MultiField".equalsIgnoreCase(innerDataType)) {
            Object fields = optionsMap.get("fields");
            if (fields != null) {
                Map<String, Object> syntheticOptions = new HashMap<>();
                syntheticOptions.put("fields", fields);
                innerOptions = syntheticOptions;
                LOGGER.info("buildListAttributes: resolved flattened 'fields' as inner options for MultiField");
            }
        }
        // For Entity inner type, entityName is in the outer optionsMap rather than a nested "options" key
        if (innerOptions == null && optionsMap != null && "Entity".equalsIgnoreCase(innerDataType)) {
            innerOptions = optionsMap;
            LOGGER.info("buildListAttributes: using outer optionsMap as inner options for Entity inner type");
        }
        Map<String, Object> innerOverrides = extractLlmOverrides(optionsMap);
        Object innerRequiredObj = (optionsMap != null)
                ? optionsMap.getOrDefault("isRequired", !"Label".equalsIgnoreCase(innerDataType))
                : !"Label".equalsIgnoreCase(innerDataType);
        boolean innerRequired = Boolean.parseBoolean(innerRequiredObj.toString().trim());
        ObjectNode innerField = buildGenericFieldNode(
                mapper, innerDataType, innerOptions, depth + 1, innerRequired, false, null, innerOverrides,
                optionsSettings, entityService);
        ObjectNode attributes = mapper.createObjectNode();
        attributes.set("field", innerField);
        node.set("attributes", attributes);
    }

    /**
     * Populates {@code attributes.fields[]} for a MultiField-type field node.
     * Per-subfield attributes, tooltip, and visualWidth from the LLM response are extracted
     * and applied on top of type defaults for each named sub-field.
     */
    private static void buildMultiFieldAttributes(ObjectMapper mapper, ObjectNode node, Object options, int depth,
                                                  Map<String, Object> optionsSettings, EntityService entityService) {
        ObjectNode attributes = mapper.createObjectNode();
        ArrayNode fieldsArray = mapper.createArrayNode();
        List<Map<String, Object>> subFields = extractFieldsArray(options);
        for (Map<String, Object> subField : subFields) {
            String sfName = getStringValue(subField, "name");
            String sfDataType = getStringValue(subField, "dataType");
            if (sfDataType == null || sfDataType.isBlank()) {
                LOGGER.warn("buildMultiFieldAttributes: subField '{}' missing dataType, skipping", sfName);
                continue;
            }
            if (sfName == null) sfName = sfDataType;
            Object sfOptions = resolveEntitySubfieldOptions(subField, sfDataType, sfName);
            Map<String, Object> sfOverrides = extractLlmOverrides(subField);
            Object sfRequiredObj = subField.getOrDefault("isRequired", !"Label".equalsIgnoreCase(sfDataType));
            boolean sfRequired = Boolean.parseBoolean(sfRequiredObj.toString().trim());
            fieldsArray.add(buildGenericFieldNode(
                    mapper, sfDataType, sfOptions, depth + 1, sfRequired, true, sfName, sfOverrides,
                    optionsSettings, entityService));
        }
        attributes.set("fields", fieldsArray);
        node.set("attributes", attributes);
    }

    /**
     * Resolves the options object for an Entity subfield, ensuring the entityName is inside the
     * options map as required by {@code buildEntityAttributes}. If entityName is already in the
     * options map it is returned as-is; otherwise a synthetic options map is built from the
     * subField-level {@code entityName} key.
     */
    @SuppressWarnings("unchecked")
    private static Object resolveEntitySubfieldOptions(Map<String, Object> subField, String sfDataType, String sfName) {
        Object sfOptions = subField.get("options");
        if (!"Entity".equalsIgnoreCase(sfDataType)) return sfOptions;
        Map<String, Object> sfOptionsMap = sfOptions instanceof Map ? (Map<String, Object>) sfOptions : null;
        if (sfOptionsMap != null && sfOptionsMap.containsKey("entityName")) {
            LOGGER.info("buildMultiFieldAttributes: entityName found in options for subField '{}'", sfName);
            return sfOptions;
        }
        Map<String, Object> entityOptions = new HashMap<>();
        Object sfEntityName = subField.get("entityName");
        if (sfEntityName != null) entityOptions.put("entityName", sfEntityName.toString());
        LOGGER.info("buildMultiFieldAttributes: synthesized entity options for subField '{}' with entityName='{}'",
                sfName, sfEntityName);
        return entityOptions;
    }

    /**
     * Applies universal overrides (toolTip, visualWidth, allowContextLookup) from LLM-provided
     * overrides to a container node's attributes. These properties are valid on container types
     * (List, MultiField) alongside their structural key ({@code field} or {@code fields}).
     *
     * @param mapper       Jackson ObjectMapper instance
     * @param node         the container field node whose attributes should be updated
     * @param llmOverrides flat map of LLM-provided overrides; may be {@code null}
     */
    private static void applyContainerOverrides(ObjectMapper mapper, ObjectNode node,
                                                Map<String, Object> llmOverrides) {
        if (llmOverrides == null || llmOverrides.isEmpty()) return;
        ObjectNode attrs = (ObjectNode) node.get("attributes");
        if (attrs == null) return;
        Object toolTip = llmOverrides.get("toolTip");
        if (toolTip != null) {
            attrs.set("toolTip", mapper.valueToTree(toolTip));
            LOGGER.info("applyContainerOverrides: applied toolTip to container");
        }
        Object visualWidth = llmOverrides.get("visualWidth");
        if (visualWidth != null) {
            attrs.set("visualWidth", mapper.valueToTree(visualWidth));
            LOGGER.info("applyContainerOverrides: applied visualWidth to container");
        }
        Object allowContextLookup = llmOverrides.get("allowContextLookup");
        if (allowContextLookup != null) {
            attrs.set("allowContextLookup", mapper.valueToTree(allowContextLookup));
            LOGGER.info("applyContainerOverrides: applied allowContextLookup to container");
        }
    }

    // -------------------------------------------------------------------------
    // Root wrapper builder
    // -------------------------------------------------------------------------

    /**
     * Builds the root pageField wrapper: {@code localId}, {@code label}, {@code readOnly},
     * {@code hidden}, {@code additionalNlpHints}, {@code displayLabel}, {@code translations}.
     * The caller is responsible for setting the {@code field} key after building the field node.
     */
    private static ObjectNode buildRootWrapper(ObjectMapper mapper, String name) {
        ObjectNode root = mapper.createObjectNode();
        root.put("localId", FieldJSONBuilder.generateRandomAlphanumeric());
        root.put("label", name);
        root.put("readOnly", false);
        root.put("hidden", false);
        root.putArray("additionalNlpHints");
        root.put("displayLabel", "");
        root.set("translations", ComplexFieldAttributeBuilder.buildTranslations(mapper));
        return root;
    }

    // -------------------------------------------------------------------------
    // Extraction helpers
    // -------------------------------------------------------------------------

    /**
     * Extracts the inner {@code dataType} from a List field's options map.
     * Example: {@code {dataType: "Text", options: {}}} → {@code "Text"}
     * Package-private for use by {@link ComplexFieldPropertyApplicator}.
     */
    static String extractInnerDataType(Object options) {
        Map<String, Object> map = ComplexFieldAttributeBuilder.toOptionsMap(options);
        if (map == null) {
            LOGGER.warn("extractInnerDataType: options is null/unparseable, defaulting to Text");
            return "Text";
        }
        Object dt = map.get("dataType");
        return dt instanceof String ? (String) dt : "Text";
    }

    /**
     * Extracts the {@code fields[]} array from a MultiField's options map.
     * Returns an empty list if options is null or the {@code fields} key is missing/invalid.
     */
    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> extractFieldsArray(Object options) {
        Map<String, Object> map = ComplexFieldAttributeBuilder.toOptionsMap(options);
        if (map == null) {
            return Collections.emptyList();
        }
        Object fields = map.get("fields");
        if (!(fields instanceof List)) {
            return Collections.emptyList();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (Object f : (List<?>) fields) {
            if (f instanceof Map) {
                result.add((Map<String, Object>) f);
            }
        }
        return result;
    }

    /**
     * Extracts a flat overrides map from an LLM field descriptor map. Collects custom
     * {@code attributes}, display properties (tooltip, visualWidth), and behavioral flags
     * (allowContextLookup, synonyms, defaultValue, defaultValueType). These are merged
     * on top of type defaults in {@link ComplexFieldAttributeBuilder#buildSimpleAttributes}.
     *
     * @param descriptorMap the LLM descriptor map for a field (may be null)
     * @return a flat map of overrides, or {@code null} if none are present
     */
    @SuppressWarnings("unchecked")
    private static Map<String, Object> extractLlmOverrides(Map<String, Object> descriptorMap) {
        if (descriptorMap == null) return null;
        Map<String, Object> overrides = extractDisplayOverrides(descriptorMap);
        overrides = extractBehavioralOverrides(descriptorMap, overrides);
        return overrides;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> extractDisplayOverrides(Map<String, Object> descriptorMap) {
        Map<String, Object> overrides = null;
        Object attrs = descriptorMap.get("attributes");
        if (attrs instanceof Map) overrides = new HashMap<>((Map<String, Object>) attrs);
        String tooltip = getStringValue(descriptorMap, "tooltip");
        if (tooltip != null && !tooltip.isBlank()) {
            if (overrides == null) overrides = new HashMap<>();
            overrides.put("toolTip", tooltip);
        }
        String visualWidth = getStringValue(descriptorMap, "visualWidth");
        if (visualWidth != null && !visualWidth.isBlank()) {
            if (overrides == null) overrides = new HashMap<>();
            overrides.put("visualWidth", visualWidth);
        }
        return overrides;
    }

    private static Map<String, Object> extractBehavioralOverrides(Map<String, Object> descriptorMap,
                                                                   Map<String, Object> overrides) {
        overrides = putIfPresent(overrides, "allowContextLookup", descriptorMap.get("allowContextLookup"));
        Object synonyms = descriptorMap.get("synonyms");
        if (synonyms instanceof List && !((List<?>) synonyms).isEmpty()) {
            if (overrides == null) overrides = new HashMap<>();
            overrides.put("synonyms", synonyms);
        }
        overrides = putIfPresent(overrides, "defaultValue", descriptorMap.get("defaultValue"));
        overrides = putIfPresent(overrides, "defaultValueType", descriptorMap.get("defaultValueType"));
        return overrides;
    }

    private static Map<String, Object> putIfPresent(Map<String, Object> overrides, String key, Object value) {
        if (value == null) return overrides;
        if (overrides == null) overrides = new HashMap<>();
        overrides.put(key, value);
        return overrides;
    }

    // -------------------------------------------------------------------------
    // Utility helpers
    // -------------------------------------------------------------------------

    /** Safely extracts a String value from a map by key. Returns {@code null} if missing or non-String. */
    private static String getStringValue(Map<String, Object> map, String key) {
        if (map == null || key == null) return null;
        Object val = map.get(key);
        return val instanceof String ? (String) val : null;
    }

    /** Sanitizes a field name, warning and returning a fallback if null/blank. */
    private static String sanitizeName(String name, String callerMethod) {
        if (name == null || name.isBlank()) {
            LOGGER.warn("{}: name is null or blank, using 'unknown'", callerMethod);
            return "unknown";
        }
        return name;
    }
}
