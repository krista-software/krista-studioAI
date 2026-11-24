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
import app.krista.extensions.ai.studio_ai.service.EntityService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Builds field {@code attributes} and {@code options} objects for List and MultiField variables.
 *
 * <p>Extracted from {@link ComplexFieldVariableBuilder} to keep class sizes within limits.
 * All methods are package-private statics — callers must be in the same package.</p>
 *
 * <p>Responsibilities:</p>
 * <ul>
 *   <li>Type-specific default attributes per field type (text, date, picker, file, …)</li>
 *   <li>Merging LLM-provided overrides on top of type defaults</li>
 *   <li>Building {@code required} / {@code defaultValue} / {@code nlpHints} options block</li>
 *   <li>Building the {@code translations} stub</li>
 *   <li>Parsing raw options objects to {@code Map<String, Object>}</li>
 * </ul>
 */
final class ComplexFieldAttributeBuilder {

    private static final Logger LOGGER = LoggerFactory.getLogger(ComplexFieldAttributeBuilder.class);

    static final String TRANSLATION_MAP_TYPE = "com.krista.model.translation.MultiTranslationMap";

    private ComplexFieldAttributeBuilder() {
        // Utility class – do not instantiate
    }

    // -------------------------------------------------------------------------
    // Attribute builders (per field type)
    // -------------------------------------------------------------------------

    /**
     * Builds the {@code attributes} object for simple (non-container) field types.
     * Type-specific defaults are set first; {@code llmOverrides} (custom attributes,
     * visualWidth, toolTip from the LLM response) are merged last and take priority.
     *
     * @param mapper       Jackson ObjectMapper instance
     * @param dataType     field type name
     * @param options      structural options (picker choices for PickOne/Checkboxes; null for others)
     * @param llmOverrides flat map of LLM-provided overrides to merge; may be {@code null}
     * @return populated attributes node
     */
    static ObjectNode buildSimpleAttributes(
            ObjectMapper mapper, String dataType, Object options, Map<String, Object> llmOverrides) {
        ObjectNode attrs = mapper.createObjectNode();
        if (dataType == null) {
            return attrs;
        }
        switch (dataType.toLowerCase()) {
            case "text":
            case "paragraph":
            case "richtext":
            case "propernoun":
            case "person":
            case "identifier":
                attrs.put("visualWidth", "S");
                attrs.put("trim", true);
                break;
            case "email":
            case "switch":
            case "number":
            case "currency":
            case "percentage":
            case "unit":
            case "calculation":
                attrs.put("visualWidth", "S");
                break;
            case "pickone":
            case "checkboxes":
            case "picklist":
                buildPickListAttributes(mapper, attrs, options);
                break;
            case "label":
                attrs.put("visualWidth", "L");
                attrs.put("displayText", true);
                attrs.put("displayImage", false);
                break;
            case "rating":
                attrs.put("visualWidth", "S");
                attrs.put("ratingIcon", "Star");
                break;
            default:
                buildDateOrMediaAttributes(mapper, attrs, dataType);
                break;
        }
        // Merge LLM overrides on top of defaults — validate custom attributes, pass universal props through
        if (llmOverrides != null && !llmOverrides.isEmpty()) {
            Map<String, Object> customAttributes = new HashMap<>(llmOverrides);
            // Remove universal properties (always valid for all types)
            Object toolTip = customAttributes.remove("toolTip");
            Object visualWidth = customAttributes.remove("visualWidth");
            // Remove synonyms (handled separately in options.nlpHints, not in attributes)
            customAttributes.remove("synonyms");
            // Remove defaultValue (handled separately in options.defaultValue, not in attributes)
            customAttributes.remove("defaultValue");
            // Remove allowContextLookup (handled as universal property on container/entity branches)
            customAttributes.remove("allowContextLookup");

            // Validate custom attributes through FieldAttributeValidator
            if (!customAttributes.isEmpty()) {
                Map<String, Object> validated = FieldAttributeValidator.validate(dataType, customAttributes);
                if (validated != null) {
                    for (Map.Entry<String, Object> entry : validated.entrySet()) {
                        attrs.set(entry.getKey(), mapper.valueToTree(entry.getValue()));
                    }
                    LOGGER.info("buildSimpleAttributes: applied {} validated attribute(s) for type '{}'",
                            validated.size(), dataType);
                }
            }

            // Apply universal overrides (always valid)
            if (toolTip != null) {
                attrs.set("toolTip", mapper.valueToTree(toolTip));
            }
            if (visualWidth != null) {
                attrs.set("visualWidth", mapper.valueToTree(visualWidth));
            }
        }
        return attrs;
    }

    /** Populates PickOne / Checkboxes / PickList attributes with the picker choices. */
    private static void buildPickListAttributes(ObjectMapper mapper, ObjectNode attrs, Object options) {
        attrs.put("visualWidth", "S");
        ArrayNode pickOptions = mapper.createArrayNode();
        extractPickOneOptions(options).forEach(pickOptions::add);
        attrs.set("options", pickOptions);
    }

    /** Populates date-related and media field attributes with standard defaults. */
    private static void buildDateOrMediaAttributes(ObjectMapper mapper, ObjectNode attrs, String dataType) {
        switch (dataType.toLowerCase()) {
            case "date":
            case "time":
                attrs.put("visualWidth", "S");
                attrs.put("includeTimeOfDay", true);
                attrs.put("allowPast", true);
                attrs.put("allowToday", true);
                attrs.put("allowFuture", true);
                break;
            case "daterange":
                attrs.put("allowPast", true);
                attrs.put("allowToday", true);
                attrs.put("allowFuture", true);
                attrs.put("defaultTimeSpan", 1);
                break;
            case "datetimerange":
                attrs.put("allowPast", true);
                attrs.put("allowFuture", true);
                attrs.put("defaultTimeSpan", 1);
                attrs.put("visualWidth", "M");
                break;
            case "location":
                attrs.put("allowMapSelection", true);
                break;
            case "file":
                buildFileAttributes(mapper, attrs);
                break;
            default:
                LOGGER.warn("buildDateOrMediaAttributes: unknown type '{}', using empty attributes", dataType);
                break;
        }
    }

    /** Populates File field attributes with standard defaults (types, sizes, multi-upload). */
    private static void buildFileAttributes(ObjectMapper mapper, ObjectNode attrs) {
        attrs.put("visualWidth", "S");
        attrs.put("multipleFileUpload", false);
        attrs.put("minFileSizeUnit", "KB");
        attrs.put("maxFileSizeUnit", "MB");
        ArrayNode fileTypes = mapper.createArrayNode();
        fileTypes.add("Document");
        fileTypes.add("Image gallery");
        fileTypes.add("Camera");
        fileTypes.add("Contact");
        fileTypes.add("Audio");
        attrs.set("fileTypes", fileTypes);
    }

    // -------------------------------------------------------------------------
    // Options / translations builders
    // -------------------------------------------------------------------------

    /**
     * Builds the {@code options} object: {@code required} + optional Switch {@code defaultValue}
     * + {@code nlpHints}.
     * Switch fields get a {@code defaultValue} of {@code false} (Boolean constant expression).
     *
     * @param mapper     Jackson ObjectMapper instance
     * @param isRequired whether the field is required
     * @param dataType   field type name (used to detect Switch)
     * @return populated options node
     */
    static ObjectNode buildFieldOptions(ObjectMapper mapper, boolean isRequired, String dataType) {
        ObjectNode opts = mapper.createObjectNode();
        ObjectNode required = mapper.createObjectNode();
        required.put("value", isRequired);
        required.put("fieldType", "Boolean");
        opts.set("required", required);
        if ("Switch".equalsIgnoreCase(dataType)) {
            ObjectNode defaultExpr = mapper.createObjectNode();
            defaultExpr.put("type", "Expression");
            defaultExpr.put("expression", "false");
            defaultExpr.put("yieldValue", "Boolean");
            defaultExpr.put("language", "Constant");
            defaultExpr.putArray("consumedVariables");
            ObjectNode defaultValue = mapper.createObjectNode();
            defaultValue.set("value", defaultExpr);
            defaultValue.put("fieldType", "Expression");
            opts.set("defaultValue", defaultValue);
        }
        ObjectNode nlpHints = mapper.createObjectNode();
        nlpHints.putArray("value");
        nlpHints.put("fieldType", "TypedValue[]");
        opts.set("nlpHints", nlpHints);
        return opts;
    }

    /**
     * Builds a {@code translations} stub ({@code MultiTranslationMap} with empty translations).
     *
     * @param mapper Jackson ObjectMapper instance
     * @return translations node
     */
    static ObjectNode buildTranslations(ObjectMapper mapper) {
        ObjectNode translations = mapper.createObjectNode();
        translations.put("type", TRANSLATION_MAP_TYPE);
        translations.set("translations", mapper.createObjectNode());
        return translations;
    }

    // -------------------------------------------------------------------------
    // Shared utility
    // -------------------------------------------------------------------------

    /**
     * Extracts picker choices for PickOne / Checkboxes / PickList fields.
     * Handles two forms: a direct {@code List<String>}, or a {@code Map} with an
     * {@code "options"} key containing the choices array.
     */
    private static List<String> extractPickOneOptions(Object options) {
        if (options instanceof List) {
            List<String> result = new ArrayList<>();
            for (Object o : (List<?>) options) {
                if (o instanceof String) result.add((String) o);
            }
            return result;
        }
        Map<String, Object> map = toOptionsMap(options);
        if (map == null) return Collections.emptyList();
        Object opts = map.get("options");
        if (!(opts instanceof List)) return Collections.emptyList();
        List<String> result = new ArrayList<>();
        for (Object o : (List<?>) opts) {
            if (o instanceof String) result.add((String) o);
        }
        return result;
    }

    /**
     * Converts an options object (Map or JSON String) to a {@code Map<String, Object>}.
     * Returns {@code null} if the input is null or cannot be parsed as a map.
     */
    @SuppressWarnings("unchecked")
    static Map<String, Object> toOptionsMap(Object options) {
        if (options == null) return null;
        if (options instanceof Map) return (Map<String, Object>) options;
        if (options instanceof String) {
            try {
                return Constants.GSON.fromJson((String) options, Map.class);
            } catch (Exception e) {
                LOGGER.warn("toOptionsMap: failed to parse options string: {}", e.getMessage());
                return null;
            }
        }
        LOGGER.warn("toOptionsMap: unexpected options type: {}", options.getClass().getSimpleName());
        return null;
    }

    // -------------------------------------------------------------------------
    // Entity attribute builder
    // -------------------------------------------------------------------------

    /**
     * Populates {@code attributes} for an Entity/EntityReference field node at any nesting depth.
     * Resolves entity metadata via {@link EntityService} and builds the {@code entityTypeDomain}
     * structure with the standard EntityReference flags ({@code invokeAsUser},
     * {@code alwaysSynthesizeInTestMode}, {@code visualWidth:"M"}).
     *
     * <p>If resolution fails for any reason (null service, unknown entity, etc.), an empty
     * attributes node is set and a warning is logged — the builder never throws.</p>
     */
    @SuppressWarnings("unchecked")
    static void buildEntityAttributes(ObjectMapper mapper, ObjectNode node, Object options,
                                      Map<String, Object> optionsSettings, EntityService entityService) {
        if (entityService == null || optionsSettings == null) {
            LOGGER.warn("buildEntityAttributes: entityService or optionsSettings unavailable, using empty attributes");
            node.set("attributes", mapper.createObjectNode());
            return;
        }
        Map<String, Object> optionsMap = toOptionsMap(options);
        String entityName = resolveEntityName(optionsMap);
        if (entityName == null) {
            LOGGER.warn("buildEntityAttributes: entityName not found in options, using empty attributes");
            node.set("attributes", mapper.createObjectNode());
            return;
        }
        Map<String, Object> entityMetadata = entityService.extractEntityMetadata(entityName, optionsSettings);
        if (entityMetadata == null) {
            LOGGER.warn("buildEntityAttributes: entity '{}' not found in registry, using empty attributes", entityName);
            node.set("attributes", mapper.createObjectNode());
            return;
        }
        ObjectNode attrs = buildEntityAttrsNode(mapper, entityName, entityMetadata);
        node.set("attributes", attrs);
        LOGGER.info("buildEntityAttributes: built EntityReference attributes for entity '{}'", entityName);
    }

    private static String resolveEntityName(Map<String, Object> optionsMap) {
        if (optionsMap == null) return null;
        Object en = optionsMap.get("entityName");
        return en instanceof String ? (String) en : null;
    }

    private static ObjectNode buildEntityAttrsNode(ObjectMapper mapper, String entityName,
                                                   Map<String, Object> entityMetadata) {
        ObjectNode attrs = mapper.createObjectNode();
        attrs.put("invokeAsUser", true);
        attrs.put("alwaysSynthesizeInTestMode", true);
        attrs.put("visualWidth", "M");
        ObjectNode entityTypeDomain = buildEntityTypeDomain(mapper, entityName, entityMetadata);
        attrs.set("entityTypeDomain", entityTypeDomain);
        return attrs;
    }

    @SuppressWarnings("unchecked")
    private static ObjectNode buildEntityTypeDomain(ObjectMapper mapper, String entityName,
                                                    Map<String, Object> entityMetadata) {
        ObjectNode entityTypeDomain = mapper.createObjectNode();
        entityTypeDomain.put("type", "EntityType");
        Object entityId = entityMetadata.get("entityId");
        if (entityId != null) entityTypeDomain.put("entityId", entityId.toString());
        Object resolvedEntityName = entityMetadata.get("entityName");
        entityTypeDomain.put("entityName", resolvedEntityName != null ? resolvedEntityName.toString() : entityName);
        Object registryObj = entityMetadata.get("registry");
        if (registryObj instanceof Map) {
            entityTypeDomain.set("registry", buildRegistryNode(mapper, (Map<String, Object>) registryObj));
        }
        return entityTypeDomain;
    }

    private static ObjectNode buildRegistryNode(ObjectMapper mapper, Map<String, Object> registry) {
        ObjectNode registryNode = mapper.createObjectNode();
        Object ecosystemId = registry.get("ecosystemId");
        Object domainId = registry.get("domainId");
        Object catalogId = registry.get("catalogId");
        Object invokerId = registry.get("invokerId");
        if (ecosystemId != null) registryNode.put("ecosystemId", ecosystemId.toString());
        if (domainId != null) registryNode.put("domainId", domainId.toString());
        if (catalogId != null) registryNode.put("catalogId", catalogId.toString());
        if (invokerId != null) registryNode.put("invokerId", invokerId.toString());
        return registryNode;
    }
}
