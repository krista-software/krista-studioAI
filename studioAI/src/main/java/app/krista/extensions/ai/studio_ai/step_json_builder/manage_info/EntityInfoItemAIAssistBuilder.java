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
import app.krista.extensions.ai.studio_ai.service.EntityService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.Constants.*;

/**
 * Builder class responsible for handling Entity field operations in AI_ASSIST mode.
 * This class processes Entity fields in predictionFieldList, enriching them with
 * entity metadata from optionsSettings.
 *
 * <p>Key Responsibilities:</p>
 * <ul>
 *   <li>Detect Entity fields in predictionFieldList (Create/Update operations)</li>
 *   <li>Build complete Entity field structure with entityTypeDomain</li>
 *   <li>Extract entity metadata from optionsSettings</li>
 *   <li>Add entity structure to inputVariablesTypeMap for Update operations</li>
 * </ul>
 *
 * <p>Processing Flow:</p>
 * <ol>
 *   <li>Entity detection already done by EntityInfoItemBuilder.containsEntityReference()</li>
 *   <li>Entity identification already done by EntityInfoItemBuilder.identifyEntitiesInQuery()</li>
 *   <li>LLM returns simplified Entity structure with entityName field</li>
 *   <li>This builder enriches the structure with complete entity metadata</li>
 * </ol>
 *
 * @see EntityInfoItemBuilder for FIELD_CONTEXT mode Entity handling and entity detection/identification
 * @see ManageInfoAIAssistBuilder for AI_ASSIST mode general handling
 */
public class EntityInfoItemAIAssistBuilder {

    private static final Logger LOGGER = LoggerFactory.getLogger(EntityInfoItemAIAssistBuilder.class);
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    /**
     * Enriches an Entity field object with complete entity metadata.
     *
     * <p>This method is called from buildField() in ManageInfoAIAssistBuilder to enrich
     * an Entity field with entityTypeDomain, attributes, and options.</p>
     *
     * <p>The field object already has name and fieldType set. This method adds:</p>
     * <ul>
     *   <li>attributes.entityTypeDomain</li>
     *   <li>attributes.invokeAsUser, alwaysSynthesizeInTestMode, visualWidth</li>
     *   <li>options.required, nlpHints</li>
     * </ul>
     *
     * @param field              The field ObjectNode to enrich (already has name and fieldType)
     * @param entityName         The entity name from LLM response
     * @param identifiedEntities List of identified entities with metadata
     * @param optionsSettings    The optionsSettings Map containing entity metadata (not used currently, metadata comes from identifiedEntities)
     */
    public static void enrichEntityField(
            ObjectNode field,
            String entityName,
            List<Map<String, String>> identifiedEntities,
            Map<String, Object> optionsSettings) {
        LOGGER.info("Enriching Entity field with metadata for entity: {}", entityName);

        try {
            // Find basic entity info from identified entities using EntityService common utility
            Map<String, String> identifiedEntity = EntityService.findEntityInIdentifiedList(entityName, identifiedEntities);
            if (identifiedEntity == null) {
                LOGGER.warn("Entity not found in identified entities list: {}", entityName);
                return;
            }

            // Get invokerId (definition source) and storeInvokerId (store source) from identified entity
            String preferredInvokerId = identifiedEntity.get(INVOKER_ID);
            String storeInvokerId = identifiedEntity.get(STORE_INVOKER_ID);

            if (preferredInvokerId != null) {
                LOGGER.info("Using LLM-identified invokerId (definition source): {} for entity: {}", preferredInvokerId, entityName);
            }
            if (storeInvokerId != null) {
                LOGGER.info("Using LLM-identified storeInvokerId (store source): {} for entity: {}", storeInvokerId, entityName);
            }

            // Extract FULL entity metadata from optionsSettings (includes entityId, registry, etc.)
            // Pass preferredInvokerId to ensure correct definition source is used in registry
            Map<String, Object> fullEntityMetadata = EntityMetadataUtils.extractEntityMetadata(
                    identifiedEntity.get(ENTITY_NAME),
                    identifiedEntity.get(CATALOG_TYPE),
                    identifiedEntity.get(ECOSYSTEM_NAME),
                    identifiedEntity.get(DOMAIN_NAME),
                    optionsSettings,
                    preferredInvokerId  // Pass the LLM-identified invokerId (definition source)
            );

            if (fullEntityMetadata == null) {
                LOGGER.error("Failed to extract full entity metadata for: {}", entityName);
                return;
            }

            // Add storeInvokerId if present (store source - optional)
            if (storeInvokerId != null) {
                fullEntityMetadata.put(STORE_INVOKER_ID, storeInvokerId);
            }

            // Build attributes with entityTypeDomain
            ObjectNode attributes = field.has("attributes")
                    ? (ObjectNode) field.get("attributes")
                    : field.putObject("attributes");
            buildEntityAttributes(attributes, fullEntityMetadata);

            // Build options (will be added by buildField, but we can ensure they exist)
            // Note: buildField in ManageInfoAIAssistBuilder already adds options, so we don't override

            LOGGER.info("Successfully enriched Entity field for: {}", entityName);

        } catch (Exception e) {
            LOGGER.error("Error enriching Entity field: {}", e.getMessage(), e);
        }
    }
    
    /**
     * Adds Entity structure to inputVariablesTypeMap for Update operations.
     *
     * <p>This method is called when an Entity variable is referenced in inputVariables
     * for Update operations. It adds the complete entity structure with subfields to
     * the inputVariablesTypeMap.</p>
     *
     * <p>Matches Example 2 in entity_ai_assist.txt where StudentEntity is in inputVariablesTypeMap.</p>
     *
     * <p>Output structure:</p>
     * <pre>
     * {
     *   "name": "StudentEntity",
     *   "fieldType": "EntityReference",
     *   "scope": "current",
     *   "subAIContextVariables": [
     *     {"name": "name", "fieldType": "Text", "scope": "current", "subAIContextVariables": []},
     *     {"name": "age", "fieldType": "Number", "scope": "current", "subAIContextVariables": []}
     *   ]
     * }
     * </pre>
     *
     * @param entityVariable The AIContextVariable representing the entity
     * @param entityMetadata The entity metadata containing field definitions
     * @return ObjectNode representing the entity in inputVariablesTypeMap format
     */
    public static ObjectNode buildEntityInputVariableTypeMap(AIContextVariable entityVariable, Map<String, Object> entityMetadata) {
        LOGGER.info("Building Entity inputVariablesTypeMap entry for: {}", entityVariable.getName());

        try {
            ObjectNode entityNode = OBJECT_MAPPER.createObjectNode();

            entityNode.put("name", entityVariable.getName());
            entityNode.put("fieldType", "EntityReference");
            entityNode.put("scope", entityVariable.getScope() != null ? entityVariable.getScope() : "current");

            // Build subAIContextVariables from entity field definitions
            ArrayNode subVariables = entityNode.putArray("subAIContextVariables");
            buildEntitySubAIContextVariables(subVariables, entityMetadata);

            // Add metaData with entityTypeDomain
            ObjectNode metaDataNode = entityNode.putObject("metaData");
            ObjectNode entityTypeDomainNode = metaDataNode.putObject(ENTITY_TYPE_DOMAIN);

            // Add entityId, entityName, and registry
            entityTypeDomainNode.put(ENTITY_ID, (String) entityMetadata.get(ENTITY_ID));
            entityTypeDomainNode.put(ENTITY_NAME, (String) entityMetadata.get(ENTITY_NAME));

            // Build registry
            @SuppressWarnings("unchecked")
            Map<String, String> registry = (Map<String, String>) entityMetadata.get(REGISTRY);
            if (registry != null) {
                ObjectNode registryNode = entityTypeDomainNode.putObject(REGISTRY);
                registryNode.put(ECOSYSTEM_ID, registry.get(ECOSYSTEM_ID));
                registryNode.put(DOMAIN_ID, registry.get(DOMAIN_ID));

                // Use invokerId for workspace entities, catalogId for catalog entities
                if (registry.containsKey(INVOKER_ID)) {
                    registryNode.put(INVOKER_ID, registry.get(INVOKER_ID));
                } else if (registry.containsKey(CATALOG_ID)) {
                    registryNode.put(CATALOG_ID, registry.get(CATALOG_ID));
                }
            }

            LOGGER.info("Successfully built Entity inputVariablesTypeMap entry with metaData");
            return entityNode;

        } catch (Exception e) {
            LOGGER.error("Error building Entity inputVariablesTypeMap entry: {}", e.getMessage(), e);
            return OBJECT_MAPPER.createObjectNode();
        }
    }

    /**
     * Builds subAIContextVariables array from entity field definitions.
     *
     * <p>This method converts entity field definitions into AIContextVariable format
     * for use in inputVariablesTypeMap.</p>
     *
     * @param subVariables   The ArrayNode to populate with subAIContextVariables
     * @param entityMetadata The entity metadata containing field definitions
     */
    @SuppressWarnings("unchecked")
    private static void buildEntitySubAIContextVariables(ArrayNode subVariables, Map<String, Object> entityMetadata) {
        List<Map<String, Object>> fields = (List<Map<String, Object>>) entityMetadata.get("fields");
        if (fields == null || fields.isEmpty()) {
            LOGGER.warn("No fields found in entity metadata");
            return;
        }

        for (Map<String, Object> fieldDef : fields) {
            ObjectNode subVar = subVariables.addObject();

            String fieldName = (String) fieldDef.get("name");
            String fieldType = (String) fieldDef.get("fieldType");

            subVar.put("name", fieldName);
            subVar.put("fieldType", fieldType);
            subVar.put("scope", "current");
            subVar.putArray("subAIContextVariables");
            subVar.putNull("metaData");
        }
    }

    /**
     * Builds Entity attributes including entityTypeDomain.
     *
     * <p>This method constructs the attributes object for Entity fields, including
     * the entityTypeDomain structure with registry information.</p>
     *
     * <p>This method is shared by both AI_ASSIST and FIELD_CONTEXT modes to ensure
     * consistent entity attribute structure across all routing modes.</p>
     *
     * <p>For catalog entities (entities source), output structure:</p>
     * <pre>
     * {
     *   INVOKE_AS_USER: true,
     *   ALWAYS_SYNTHESIZE_IN_TEST_MODE: true,
     *   "visualWidth": "M",
     *   ENTITY_TYPE_DOMAIN: {
     *     ENTITY_ID: "localDomainEntity_...",
     *     ENTITY_NAME: "Student",
     *     REGISTRY: {
     *       ECOSYSTEM_ID: "...",
     *       DOMAIN_ID: "...",
     *       CATALOG_ID: "..."
     *     }
     *   }
     * }
     * </pre>
     *
     * <p>For workspace entities (workspaceEntities source), output structure:</p>
     * <pre>
     * {
     *   INVOKE_AS_USER: true,
     *   ALWAYS_SYNTHESIZE_IN_TEST_MODE: true,
     *   "visualWidth": "M",
     *   ENTITY_TYPE_DOMAIN: {
     *     ENTITY_ID: "localDomainEntity_...",
     *     ENTITY_NAME: "Company",
     *     REGISTRY: {
     *       ECOSYSTEM_ID: "...",
     *       DOMAIN_ID: "...",
     *       INVOKER_ID: "INV_..." // Definition source (which invoker defines the entity)
     *     }
     *   },
     *   INVOKER_ID: "INV_..." // Store source (where to store the entity) - ONLY if user explicitly asked
     * }
     * </pre>
     *
     * <p>IMPORTANT: The outer invokerId (store source) is ONLY added if user explicitly asks to store in a specific extension.
     * By default, it is null/not set. The registry.invokerId (definition source) is always set for workspace entities.</p>
     *
     * @param attributes     The attributes ObjectNode to populate
     * @param entityMetadata The entity metadata containing entityId, entityName, registry, and optionally storeInvokerId
     */
    public static void buildEntityAttributes(ObjectNode attributes, Map<String, Object> entityMetadata) {
        // Standard Entity attributes
        attributes.put(INVOKE_AS_USER, true);
        attributes.put(ALWAYS_SYNTHESIZE_IN_TEST_MODE, true);
        attributes.put("visualWidth", "M");

        // Build entityTypeDomain
        ObjectNode entityTypeDomain = attributes.putObject(ENTITY_TYPE_DOMAIN);

        String entityId = (String) entityMetadata.get(ENTITY_ID);
        String entityName = (String) entityMetadata.get(ENTITY_NAME);

        entityTypeDomain.put(ENTITY_ID, entityId);
        entityTypeDomain.put(ENTITY_NAME, entityName);

        // Build registry - check if this is from workspaceEntities (has invokerId) or entities (has catalogId)
        @SuppressWarnings("unchecked")
        Map<String, String> registry = (Map<String, String>) entityMetadata.get(REGISTRY);
        if (registry != null) {
            ObjectNode registryNode = entityTypeDomain.putObject(REGISTRY);
            registryNode.put(ECOSYSTEM_ID, registry.get(ECOSYSTEM_ID));
            registryNode.put(DOMAIN_ID, registry.get(DOMAIN_ID));

            // registry.invokerId = DEFINITION SOURCE (which invoker defines the entity)
            // Use invokerId for workspaceEntities, catalogId for catalog entities
            if (registry.containsKey(INVOKER_ID)) {
                registryNode.put(INVOKER_ID, registry.get(INVOKER_ID));
            } else {
                registryNode.put(CATALOG_ID, registry.get(CATALOG_ID));
            }
        }

        // Outer invokerId = STORE SOURCE (where to store the entity)
        // ONLY set if user explicitly asked to store in a specific extension (storeInvokerId is set)
        // By default, this is null
        String storeInvokerId = (String) entityMetadata.get(STORE_INVOKER_ID);
        if (storeInvokerId != null) {
            attributes.put(INVOKER_ID, storeInvokerId);
            LOGGER.info("Added store source invokerId: {} for entity: {}", storeInvokerId, entityName);
        } else {
            attributes.putNull(INVOKER_ID);
            LOGGER.debug("No store source specified for entity: {}, outer invokerId set to null", entityName);
        }
    }

    /**
     * Builds Entity options (required, nlpHints).
     *
     * <p>This method is shared by both AI_ASSIST and FIELD_CONTEXT modes to ensure
     * consistent entity options structure across all routing modes.</p>
     *
     * <p>Output structure:</p>
     * <pre>
     * {
     *   "required": {"fieldType": "Boolean", "value": true},
     *   "nlpHints": {"fieldType": "TypedValue[]", "value": []}
     * }
     * </pre>
     *
     * @param options The options ObjectNode to populate
     */
    public static void buildEntityOptions(ObjectNode options) {
        ObjectNode required = options.putObject("required");
        required.put("fieldType", "Boolean");
        required.put("value", true);

        ObjectNode nlpHints = options.putObject("nlpHints");
        nlpHints.put("fieldType", "TypedValue[]");
        nlpHints.putArray("value");
    }


    /**
     * Checks if a context variable represents an Entity type.
     *
     * <p>This method checks if the fieldType is "EntityReference" which indicates
     * an entity variable in the context.</p>
     *
     * @param contextVar The AIContextVariable to check
     * @return true if the variable is an Entity type, false otherwise
     */
    public static boolean isEntityVariable(AIContextVariable contextVar) {
        return "EntityReference".equalsIgnoreCase(contextVar.getFieldType());
    }

    /**
     * Extracts entity metadata from AIContextVariable's metaData field.
     *
     * <p>For Entity variables in context, the metadata contains entityTypeDomain
     * information including entityId, entityName, and registry.</p>
     *
     * @param contextVar The AIContextVariable representing an entity
     * @return Entity metadata map, or null if not found
     */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> extractEntityMetadataFromContext(AIContextVariable contextVar) {
        if (contextVar.getMetaData() == null || contextVar.getMetaData().isEmpty()) {
            LOGGER.warn("No metadata found in context variable: {}", contextVar.getName());
            return null;
        }

        Map<String, Object> metaData = contextVar.getMetaData();

        // Check if entityTypeDomain exists in metadata
        if (!metaData.containsKey(ENTITY_TYPE_DOMAIN)) {
            LOGGER.warn("No entityTypeDomain found in context variable metadata: {}", contextVar.getName());
            return null;
        }

        // Extract entityTypeDomain
        Map<String, Object> entityTypeDomain = (Map<String, Object>) metaData.get(ENTITY_TYPE_DOMAIN);

        // Build entity metadata structure
        Map<String, Object> entityMetadata = new HashMap<>();
        entityMetadata.put(ENTITY_ID, entityTypeDomain.get(ENTITY_ID));
        entityMetadata.put(ENTITY_NAME, entityTypeDomain.get(ENTITY_NAME));
        entityMetadata.put(REGISTRY, entityTypeDomain.get(REGISTRY));

        // Add fields if available (from subAIContextVariables) using utility method
        List<Map<String, Object>> fields = ManageInfoUtils.extractFieldDefinitionsFromSubVariables(contextVar);
        if (!fields.isEmpty()) {
            entityMetadata.put("fields", fields);
        }

        return entityMetadata;
    }
}

