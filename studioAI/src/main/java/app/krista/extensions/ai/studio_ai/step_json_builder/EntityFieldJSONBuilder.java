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
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.KristaFieldTypeMap.KRISTA_FIELD_MAP;

/**
 * Builds Entity, List-of-Entity, and MultiField-with-Entity field JSON structures
 * for use in Krista workflow step configurations.
 *
 * <p>This class is the single source of truth for any field JSON that wraps an
 * {@code com.krista.fields.EntityReference} or contains one as an inner field.
 * All other field types are handled by {@link FieldJSONBuilder}.</p>
 *
 * <p>Thread safety: all public methods are stateless and safe for concurrent use.</p>
 */
public class EntityFieldJSONBuilder {

    private static final Logger LOGGER = LoggerFactory.getLogger(EntityFieldJSONBuilder.class);

    private EntityFieldJSONBuilder() {
    }

    // -------------------------------------------------------------------------
    // Public API
    // -------------------------------------------------------------------------

    /**
     * Generates a new Entity field JSON for the "Person Makes A Request" step.
     *
     * <p>Creates an EntityReference field with the proper entityTypeDomain structure
     * that references a domain entity. The generated JSON matches the structure defined
     * in person_makes_request_entity.txt examples.</p>
     *
     * @param variableName   The display name/label for the Entity field
     * @param entityMetadata Entity metadata containing entityId, entityName, registry,
     *                       and optionally storeInvokerId
     * @param isRequired     Whether the field is required
     * @return Map representing the Entity field JSON, or null if an error occurs
     */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> getNewEntityVariable(
            String variableName,
            Map<String, Object> entityMetadata,
            boolean isRequired) {

        LOGGER.debug("getNewEntityVariable - name='{}', isRequired={}", variableName, isRequired);

        if (entityMetadata == null) {
            LOGGER.error("entityMetadata is null for variable '{}'", variableName);
            return null;
        }

        try {
            ObjectMapper objectMapper = new ObjectMapper();
            ObjectNode rootNode = objectMapper.createObjectNode();

            rootNode.put("localId", FieldJSONBuilder.generateRandomAlphanumeric());
            rootNode.put("label", variableName);

            ObjectNode fieldNode = rootNode.putObject("field");
            fieldNode.put("type", "Field");
            fieldNode.put("fieldType", "com.krista.fields.EntityReference");

            ObjectNode attributesNode = fieldNode.putObject("attributes");
            populateEntityReferenceAttributes(attributesNode, entityMetadata, variableName);
            buildEntityTypeDomainForSingleEntity(attributesNode, entityMetadata);
            applyStoreInvokerId(attributesNode, entityMetadata, variableName);

            buildFieldOptions(fieldNode, isRequired);
            buildTranslations(fieldNode);
            buildRootTail(rootNode);

            String jsonString = objectMapper.writeValueAsString(rootNode);
            Map<String, Object> result = Constants.GSON.fromJson(jsonString, Map.class);

            LOGGER.debug("Entity field JSON generated for '{}', entity='{}'",
                    variableName, entityMetadata.get("entityName"));
            return result;

        } catch (Exception e) {
            LOGGER.error("Error generating Entity field JSON for '{}': {}", variableName, e.getMessage(), e);
            return null;
        }
    }

    /**
     * Generates a new List of Entity field JSON for the "Person Makes A Request" step.
     *
     * <p>Creates a List field with an inner EntityReference field containing the proper
     * entityTypeDomain structure. The generated JSON matches the structure defined in
     * person_makes_request_entity.txt examples 3 and 4.</p>
     *
     * @param variableName   The display name/label for the List field
     * @param entityMetadata Entity metadata for the inner Entity type
     * @param isRequired     Whether the field is required
     * @return Map representing the List of Entity field JSON, or null if an error occurs
     */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> getNewListOfEntityVariable(
            String variableName,
            Map<String, Object> entityMetadata,
            boolean isRequired) {

        LOGGER.debug("getNewListOfEntityVariable - name='{}', isRequired={}", variableName, isRequired);

        if (entityMetadata == null) {
            LOGGER.error("entityMetadata is null for List of Entity variable '{}'", variableName);
            return null;
        }

        try {
            ObjectMapper objectMapper = new ObjectMapper();
            ObjectNode rootNode = objectMapper.createObjectNode();

            rootNode.put("localId", FieldJSONBuilder.generateRandomAlphanumeric());
            rootNode.put("label", variableName);

            ObjectNode fieldNode = rootNode.putObject("field");
            fieldNode.put("type", "Field");
            fieldNode.put("fieldType", "com.krista.fields.List");

            ObjectNode attributesNode = fieldNode.putObject("attributes");
            ObjectNode innerFieldNode = attributesNode.putObject("field");
            innerFieldNode.put("type", "Field");
            innerFieldNode.put("fieldType", "com.krista.fields.EntityReference");

            ObjectNode innerAttributesNode = innerFieldNode.putObject("attributes");
            populateEntityReferenceAttributes(innerAttributesNode, entityMetadata, variableName);
            applyStoreInvokerIdForList(innerAttributesNode, entityMetadata, variableName);
            buildEntityTypeDomainForListOfEntity(innerAttributesNode, entityMetadata);

            buildFieldOptions(innerFieldNode, isRequired);
            buildTranslations(innerFieldNode);
            buildFieldOptions(fieldNode, isRequired);
            buildTranslations(fieldNode);
            buildRootTail(rootNode);

            String jsonString = objectMapper.writeValueAsString(rootNode);
            Map<String, Object> result = Constants.GSON.fromJson(jsonString, Map.class);

            LOGGER.debug("List of Entity field JSON generated for '{}'", variableName);
            return result;

        } catch (Exception e) {
            LOGGER.error("Error generating List of Entity field JSON for '{}': {}", variableName, e.getMessage(), e);
            return null;
        }
    }

    /**
     * Generates a new MultiField with Entity subfield(s) JSON for the "Person Makes A Request" step.
     *
     * <p>Creates a MultiField with NamedField entries. Entity subfields get the full
     * entityTypeDomain structure while non-Entity subfields use standard field types.
     * The generated JSON matches the structure defined in person_makes_request_entity.txt
     * examples 5 and 6.</p>
     *
     * @param variableName    The display name/label for the MultiField
     * @param processedFields List of processed field metadata (from EntityVariableHelper)
     * @param isRequired      Whether the field is required
     * @return Map representing the MultiField JSON, or null if an error occurs
     */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> getNewMultiFieldWithEntityVariable(
            String variableName,
            List<Map<String, Object>> processedFields,
            boolean isRequired) {

        LOGGER.debug("getNewMultiFieldWithEntityVariable - name='{}', fields count={}",
                variableName, processedFields != null ? processedFields.size() : 0);

        if (processedFields == null || processedFields.isEmpty()) {
            LOGGER.error("processedFields is null or empty for MultiField '{}'", variableName);
            return null;
        }

        try {
            ObjectMapper objectMapper = new ObjectMapper();
            ObjectNode rootNode = objectMapper.createObjectNode();

            rootNode.put("localId", FieldJSONBuilder.generateRandomAlphanumeric());
            rootNode.put("label", variableName);

            ObjectNode fieldNode = rootNode.putObject("field");
            fieldNode.put("type", "Field");
            fieldNode.put("fieldType", "com.krista.fields.MultiField");

            ObjectNode attributesNode = fieldNode.putObject("attributes");
            buildMultiFieldSubfields(attributesNode, processedFields, isRequired);

            buildFieldOptions(fieldNode, isRequired);
            buildTranslations(fieldNode);
            buildRootTail(rootNode);

            String jsonString = objectMapper.writeValueAsString(rootNode);
            Map<String, Object> result = Constants.GSON.fromJson(jsonString, Map.class);

            LOGGER.debug("MultiField with Entity JSON generated for '{}'", variableName);
            return result;

        } catch (Exception e) {
            LOGGER.error("Error generating MultiField JSON for '{}': {}", variableName, e.getMessage(), e);
            return null;
        }
    }

    // -------------------------------------------------------------------------
    // Private helpers — entity type domain
    // -------------------------------------------------------------------------

    /**
     * Builds the entityTypeDomain structure for a single Entity field.
     * Uses invokerId (not catalogId) for workspace entity lookup.
     */
    @SuppressWarnings("unchecked")
    private static void buildEntityTypeDomainForSingleEntity(
            ObjectNode attributesNode,
            Map<String, Object> entityMetadata) {

        ObjectNode entityTypeDomain = attributesNode.putObject("entityTypeDomain");
        entityTypeDomain.put("type", "EntityType");
        entityTypeDomain.put("entityId", (String) entityMetadata.get("entityId"));
        entityTypeDomain.put("entityName", (String) entityMetadata.get("entityName"));

        Map<String, String> registry = (Map<String, String>) entityMetadata.get("registry");
        if (registry == null) {
            return;
        }

        ObjectNode registryNode = entityTypeDomain.putObject("registry");
        registryNode.put("ecosystemId", registry.get("ecosystemId"));
        registryNode.put("domainId", registry.get("domainId"));

        if (registry.containsKey("invokerId")) {
            registryNode.put("invokerId", registry.get("invokerId"));
        } else {
            registryNode.put("catalogId", registry.get("catalogId"));
        }
    }

    /**
     * Builds the entityTypeDomain structure for List of Entity fields.
     * For workspace entities, includes both catalogId and invokerId in registry.
     */
    @SuppressWarnings("unchecked")
    private static void buildEntityTypeDomainForListOfEntity(
            ObjectNode attributesNode,
            Map<String, Object> entityMetadata) {

        ObjectNode entityTypeDomain = attributesNode.putObject("entityTypeDomain");
        entityTypeDomain.put("type", "EntityType");
        entityTypeDomain.put("entityId", (String) entityMetadata.get("entityId"));
        entityTypeDomain.put("entityName", (String) entityMetadata.get("entityName"));

        Map<String, String> registry = (Map<String, String>) entityMetadata.get("registry");
        if (registry == null) {
            return;
        }

        ObjectNode registryNode = entityTypeDomain.putObject("registry");
        registryNode.put("ecosystemId", registry.get("ecosystemId"));
        registryNode.put("domainId", registry.get("domainId"));

        // For List of Entity, always include catalogId (from top-level or registry)
        String catalogId = (String) entityMetadata.get("catalogId");
        if (catalogId != null) {
            registryNode.put("catalogId", catalogId);
        } else if (registry.containsKey("catalogId")) {
            registryNode.put("catalogId", registry.get("catalogId"));
        }

        if (registry.containsKey("invokerId")) {
            registryNode.put("invokerId", registry.get("invokerId"));
        }
    }

    /**
     * Builds the entityTypeDomain structure for MultiField entity subfields.
     * Includes catalogId and invokerId when present.
     */
    @SuppressWarnings("unchecked")
    private static void buildEntityTypeDomainForSubfield(
            ObjectNode attributesNode,
            Map<String, Object> entityMetadata) {

        ObjectNode entityTypeDomain = attributesNode.putObject("entityTypeDomain");
        entityTypeDomain.put("type", "EntityType");
        entityTypeDomain.put("entityId", (String) entityMetadata.get("entityId"));
        entityTypeDomain.put("entityName", (String) entityMetadata.get("entityName"));

        Map<String, String> registry = (Map<String, String>) entityMetadata.get("registry");
        if (registry == null) {
            return;
        }

        ObjectNode registryNode = entityTypeDomain.putObject("registry");
        registryNode.put("ecosystemId", registry.get("ecosystemId"));
        registryNode.put("domainId", registry.get("domainId"));

        if (registry.containsKey("catalogId")) {
            registryNode.put("catalogId", registry.get("catalogId"));
        }
        if (registry.containsKey("invokerId")) {
            registryNode.put("invokerId", registry.get("invokerId"));
        }
    }

    // -------------------------------------------------------------------------
    // Private helpers — node construction
    // -------------------------------------------------------------------------

    /**
     * Populates the standard EntityReference attributes (invokeAsUser, alwaysSynthesizeInTestMode,
     * visualWidth) onto the given attributes node.
     */
    private static void populateEntityReferenceAttributes(
            ObjectNode attributesNode,
            Map<String, Object> entityMetadata,
            String variableName) {

        attributesNode.put("invokeAsUser", true);
        attributesNode.put("alwaysSynthesizeInTestMode", true);
        attributesNode.put("visualWidth", "M");
    }

    /**
     * Applies the storeInvokerId from entityMetadata to a single Entity field's attributes.
     * Sets the outer invokerId to null when no storeInvokerId is present.
     */
    private static void applyStoreInvokerId(
            ObjectNode attributesNode,
            Map<String, Object> entityMetadata,
            String variableName) {

        String storeInvokerId = (String) entityMetadata.get("storeInvokerId");
        if (storeInvokerId != null) {
            attributesNode.put("invokerId", storeInvokerId);
            LOGGER.debug("Added store source invokerId '{}' for entity '{}'", storeInvokerId, variableName);
        } else {
            attributesNode.putNull("invokerId");
            LOGGER.debug("No storeInvokerId for entity '{}', outer invokerId set to null", variableName);
        }
    }

    /**
     * Applies the storeInvokerId from entityMetadata to a List of Entity inner field's attributes.
     * Sets the outer invokerId to null when no storeInvokerId is present.
     */
    private static void applyStoreInvokerIdForList(
            ObjectNode attributesNode,
            Map<String, Object> entityMetadata,
            String variableName) {

        String storeInvokerId = (String) entityMetadata.get("storeInvokerId");
        if (storeInvokerId != null) {
            attributesNode.put("invokerId", storeInvokerId);
            LOGGER.debug("Added store source invokerId '{}' for List of Entity '{}'", storeInvokerId, variableName);
        } else {
            attributesNode.putNull("invokerId");
            LOGGER.debug("No storeInvokerId for List of Entity '{}', inner invokerId set to null", variableName);
        }
    }

    /**
     * Iterates processedFields and appends a NamedField ObjectNode for each entry
     * to the MultiField's fields array.
     */
    @SuppressWarnings("unchecked")
    private static void buildMultiFieldSubfields(
            ObjectNode attributesNode,
            List<Map<String, Object>> processedFields,
            boolean isRequired) {

        var fieldsArray = attributesNode.putArray("fields");

        for (Map<String, Object> fieldMeta : processedFields) {
            String fieldName = (String) fieldMeta.get("name");
            String dataType = (String) fieldMeta.get("dataType");
            Map<String, Object> entityMetadata = (Map<String, Object>) fieldMeta.get("entityMetadata");

            ObjectNode namedFieldNode = fieldsArray.addObject();
            namedFieldNode.put("type", "NamedField");
            namedFieldNode.put("name", fieldName);

            if ("Entity".equalsIgnoreCase(dataType) && entityMetadata != null) {
                buildEntitySubfield(namedFieldNode, entityMetadata);
            } else {
                buildStandardSubfield(namedFieldNode, dataType);
            }

            buildFieldOptions(namedFieldNode, isRequired);
            buildTranslations(namedFieldNode);
        }
    }

    /**
     * Populates a NamedField node as an EntityReference subfield with entityTypeDomain.
     */
    private static void buildEntitySubfield(ObjectNode namedFieldNode, Map<String, Object> entityMetadata) {
        namedFieldNode.put("fieldType", "com.krista.fields.EntityReference");

        ObjectNode subAttributesNode = namedFieldNode.putObject("attributes");
        subAttributesNode.put("invokeAsUser", true);
        subAttributesNode.put("alwaysSynthesizeInTestMode", true);
        subAttributesNode.put("visualWidth", "M");

        buildEntityTypeDomainForSubfield(subAttributesNode, entityMetadata);
    }

    /**
     * Populates a NamedField node as a standard (non-Entity) subfield.
     */
    private static void buildStandardSubfield(ObjectNode namedFieldNode, String dataType) {
        String kristaFieldType = KRISTA_FIELD_MAP.getOrDefault(dataType, "com.krista.fields.Text");
        namedFieldNode.put("fieldType", kristaFieldType);

        ObjectNode subAttributesNode = namedFieldNode.putObject("attributes");
        subAttributesNode.put("visualWidth", "S");
        subAttributesNode.put("trim", true);
    }

    /**
     * Builds the standard options structure (required + nlpHints) for a field node.
     */
    private static void buildFieldOptions(ObjectNode fieldNode, boolean isRequired) {
        ObjectNode optionsNode = fieldNode.putObject("options");

        ObjectNode requiredNode = optionsNode.putObject("required");
        requiredNode.put("value", isRequired);
        requiredNode.put("fieldType", "Boolean");

        ObjectNode nlpHintsNode = optionsNode.putObject("nlpHints");
        nlpHintsNode.putArray("value");
        nlpHintsNode.put("fieldType", "TypedValue[]");
    }

    /**
     * Builds the standard translations structure for a field node.
     */
    private static void buildTranslations(ObjectNode fieldNode) {
        ObjectNode translationsNode = fieldNode.putObject("translations");
        translationsNode.put("type", "com.krista.model.translation.MultiTranslationMap");
        translationsNode.putObject("translations");
    }

    /**
     * Appends the root-level tail fields common to all entity field types:
     * readOnly, hidden, additionalNlpHints, displayLabel, and root translations.
     */
    private static void buildRootTail(ObjectNode rootNode) {
        rootNode.put("readOnly", false);
        rootNode.put("hidden", false);
        rootNode.putArray("additionalNlpHints");
        rootNode.put("displayLabel", "");

        ObjectNode rootTranslationsNode = rootNode.putObject("translations");
        rootTranslationsNode.put("type", "com.krista.model.translation.MultiTranslationMap");
        rootTranslationsNode.putObject("translations");
    }
}
