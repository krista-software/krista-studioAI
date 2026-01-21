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
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.Constants.*;
import static app.krista.extensions.ai.studio_ai.constants.KristaFieldTypeMap.KRISTA_FIELD_MAP;

/**
 * Builder class for Entity field structures in ManageInfo step.
 * Handles building of Entity parentMap, Entity subfield attributes, and Entity-related operations.
 * <p>
 * This class is extracted from ManageInfoStepBuilder to reduce class size while
 * maintaining exact same functionality.
 */
public class EntityFieldBuilder {
    private static final Logger LOGGER = LoggerFactory.getLogger(EntityFieldBuilder.class);

    private EntityFieldBuilder() {
        // Utility class - prevent instantiation
    }

    /**
     * Builds nested parentMap for multi-level variable paths (e.g., "studentDetails.student.name").
     * Creates parentMap entries for each level except the last segment.
     *
     * @param jsonNode           The root JSON node to add parentMap to
     * @param variableName       The full variable path (e.g., "studentDetails.student.name")
     * @param contextVariables   List of context variables
     * @param optionsSettings    Options settings containing entity metadata
     * @param identifiedEntities List of identified entities
     */
    public static void buildNestedParentMap(ObjectNode jsonNode, String variableName, List<AIContextVariable> contextVariables,
                                            Map<String, Object> optionsSettings, List<Map<String, Object>> identifiedEntities) {
        try {
            ObjectNode parentMap = jsonNode.putObject("parentMap");
            String[] segments = variableName.split("\\.");

            // Build parentMap entries for each level (except the last segment which is the field being updated)
            for (int i = 1; i < segments.length; i++) {
                String pathToParent = String.join(".", Arrays.copyOfRange(segments, 0, i));
                AIContextVariable parentVar = findContextVariableByPath(pathToParent, contextVariables);

                if (parentVar != null) {
                    String scope = parentVar.getScope();
                    if (scope == null || scope.isEmpty()) {
                        scope = "current";
                    }
                    String parentKey = scope + "." + pathToParent;

                    if ("EntityReference".equalsIgnoreCase(parentVar.getFieldType())) {
                        buildEntityParentMapEntry(parentMap, parentKey, parentVar, optionsSettings);
                    } else if ("MultiField".equalsIgnoreCase(parentVar.getFieldType())) {
                        buildMultiFieldParentMapEntry(parentMap, parentKey, parentVar, optionsSettings, identifiedEntities);
                    }
                }
            }

            jsonNode.put("allowSystemDelete", false);
            LOGGER.info("Successfully built nested parentMap for: {}", variableName);

        } catch (Exception e) {
            LOGGER.error("Error building nested parentMap: {}", e.getMessage(), e);
            jsonNode.putObject("parentMap");
        }
    }

    /**
     * Finds a context variable by its path (e.g., "studentDetails.student").
     * Delegates to ContextVariableUtils.
     */
    public static AIContextVariable findContextVariableByPath(String path, List<AIContextVariable> contextVariables) {
        return ContextVariableUtils.findContextVariableByPath(path, contextVariables);
    }

    /**
     * Finds entity metadata in optionsSettings by entity name.
     *
     * @param entityName      The name of the entity to find
     * @param optionsSettings Options settings containing workspaceEntitiesMetaData
     * @return Entity metadata map, or null if not found
     */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> findEntityMetadataInOptionsSettings(String entityName, Map<String, Object> optionsSettings) {
        try {
            // Extract workspaceEntitiesMetaData using utility method
            List<Map<String, Object>> entities = ManageInfoUtils.extractWorkspaceEntitiesMetaData(optionsSettings);
            if (entities == null) {
                LOGGER.warn("No workspaceEntitiesMetaData found in optionsSettings");
                return null;
            }

            for (Map<String, Object> entity : entities) {
                String currentEntityName = (String) entity.get(ENTITY_NAME);
                if (entityName.equalsIgnoreCase(currentEntityName)) {
                    LOGGER.debug("Found entity '{}' in workspaceEntitiesMetaData", entityName);
                    EntityService entityService = new EntityService(null);
                    return entityService.buildEntityMetadataFromWorkspaceEntitiesMetaData(entity);
                }
            }

            LOGGER.debug("Entity '{}' not found in workspaceEntitiesMetaData", entityName);
            return null;

        } catch (Exception e) {
            LOGGER.error("Error finding entity metadata in workspaceEntitiesMetaData: {}", e.getMessage(), e);
            return null;
        }
    }

    /**
     * Builds a single Entity entry in the parentMap.
     * First tries to get entity metadata from the context variable (parentVar.metaData),
     * then falls back to optionsSettings if not found.
     */
    public static void buildEntityParentMapEntry(ObjectNode parentMap, String parentKey, AIContextVariable parentVar,
                                                 Map<String, Object> optionsSettings) {
        ObjectNode entityNode = parentMap.putObject(parentKey);
        entityNode.put("fieldType", "com.krista.fields.EntityReference");
        entityNode.put("required", true);
        entityNode.putArray("nlpHints");

        ObjectNode attributesNode = entityNode.putObject("attributes");
        attributesNode.put(INVOKE_AS_USER, true);
        attributesNode.put(ALWAYS_SYNTHESIZE_IN_TEST_MODE, true);
        attributesNode.put("visualWidth", "M");

        // First try to get entity metadata from context variable
        Map<String, Object> entityMetadata = null;
        if (parentVar.getMetaData() != null && !parentVar.getMetaData().isEmpty()) {
            Object entityTypeDomainObj = parentVar.getMetaData().get(ENTITY_TYPE_DOMAIN);
            if (entityTypeDomainObj instanceof Map) {
                entityMetadata = (Map<String, Object>) entityTypeDomainObj;
                LOGGER.info("Found entity metadata in context variable for: {}", parentVar.getName());
            }
        }

        // Fallback to optionsSettings if not found in context variable
        if (entityMetadata == null) {
            String entityName = parentVar.getName();
            entityMetadata = findEntityMetadataInOptionsSettings(entityName, optionsSettings);
            if (entityMetadata != null) {
                LOGGER.info("Found entity metadata in optionsSettings for: {}", entityName);
            }
        }

        if (entityMetadata != null) {
            ObjectNode entityTypeDomainNode = attributesNode.putObject(ENTITY_TYPE_DOMAIN);
            entityTypeDomainNode.put(ENTITY_ID, (String) entityMetadata.get(ENTITY_ID));
            entityTypeDomainNode.put(ENTITY_NAME, (String) entityMetadata.get(ENTITY_NAME));

            Map<String, Object> registry = (Map<String, Object>) entityMetadata.get(REGISTRY);
            if (registry != null) {
                ObjectNode registryNode = entityTypeDomainNode.putObject(REGISTRY);
                registryNode.put(ECOSYSTEM_ID, (String) registry.get(ECOSYSTEM_ID));
                registryNode.put(DOMAIN_ID, (String) registry.get(DOMAIN_ID));
                if (registry.containsKey(INVOKER_ID)) {
                    registryNode.put(INVOKER_ID, (String) registry.get(INVOKER_ID));
                } else {
                    registryNode.put(CATALOG_ID, (String) registry.get(CATALOG_ID));
                }
            }

            String storeInvokerId = (String) entityMetadata.get(STORE_INVOKER_ID);
            if (storeInvokerId != null) {
                attributesNode.put(INVOKER_ID, storeInvokerId);
                LOGGER.info("Added store source invokerId: {} for entity: {}", storeInvokerId, parentVar.getName());
            }
        } else {
            LOGGER.warn("Entity metadata not found in context variable or optionsSettings for: {}", parentVar.getName());
            attributesNode.putObject(ENTITY_TYPE_DOMAIN);
        }

        // Add field options using utility method
        ManageInfoUtils.addFieldOptions(entityNode);
    }

    /**
     * Builds a single MultiField entry in the parentMap.
     * Recursively handles nested MultiFields.
     */
    @SuppressWarnings("unchecked")
    public static void buildMultiFieldParentMapEntry(ObjectNode parentMap, String parentKey, AIContextVariable parentVar,
                                                     Map<String, Object> optionsSettings, List<Map<String, Object>> identifiedEntities) {
        ObjectNode multiFieldNode = parentMap.putObject(parentKey);
        multiFieldNode.put("fieldType", "com.krista.fields.MultiField");
        multiFieldNode.put("required", true);
        multiFieldNode.putArray("nlpHints");

        ObjectNode attributesNode = multiFieldNode.putObject("attributes");
        ArrayNode fieldsArray = attributesNode.putArray("fields");

        List<AIContextVariable> subFields = parentVar.getSubAIContextVariables();
        if (subFields != null) {
            for (AIContextVariable subField : subFields) {
                ObjectNode fieldObj = fieldsArray.addObject();
                fieldObj.put("name", subField.getName());

                String fieldType = subField.getFieldType();
                String kristaFieldType = "EntityReference".equalsIgnoreCase(fieldType) ?
                        "com.krista.fields.EntityReference" : KRISTA_FIELD_MAP.get(fieldType);
                fieldObj.put("fieldType", kristaFieldType);

                ObjectNode fieldAttrs = fieldObj.putObject("attributes");

                // RECURSIVE HANDLING: If subfield is a MultiField, recursively build its nested structure
                if ("MultiField".equalsIgnoreCase(fieldType) && subField.getSubAIContextVariables() != null) {
                    ArrayNode nestedFieldsArray = fieldAttrs.putArray("fields");
                    buildNestedMultiFieldStructure(nestedFieldsArray, subField, optionsSettings, identifiedEntities);
                } else if ("EntityReference".equalsIgnoreCase(fieldType)) {
                    Map<String, Object> entityMetadata = EntityInfoItemAIAssistBuilder.extractEntityMetadataFromContext(subField);
                    if (entityMetadata != null) {
                        EntityInfoItemAIAssistBuilder.buildEntityAttributes(fieldAttrs, entityMetadata);
                    }
                } else {
                    fieldAttrs.put("visualWidth", "S");
                    if ("Text".equalsIgnoreCase(fieldType)) {
                        fieldAttrs.put("trim", true);
                    }
                }

                // Add field options using utility method
                ManageInfoUtils.addFieldOptions(fieldObj);
            }
        }

        // Add field options using utility method
        ManageInfoUtils.addFieldOptions(multiFieldNode);
    }

    /**
     * Recursively builds nested MultiField structure for parentMap.
     * This handles cases like MultiField -> MultiField -> Text/Number/etc.
     */
    @SuppressWarnings("unchecked")
    private static void buildNestedMultiFieldStructure(ArrayNode fieldsArray, AIContextVariable multiFieldVar,
                                                       Map<String, Object> optionsSettings, List<Map<String, Object>> identifiedEntities) {
        List<AIContextVariable> nestedSubFields = multiFieldVar.getSubAIContextVariables();
        if (nestedSubFields == null) {
            return;
        }

        for (AIContextVariable nestedSubField : nestedSubFields) {
            ObjectNode nestedFieldObj = fieldsArray.addObject();
            nestedFieldObj.put("name", nestedSubField.getName());

            String nestedFieldType = nestedSubField.getFieldType();
            String kristaFieldType = "EntityReference".equalsIgnoreCase(nestedFieldType) ?
                    "com.krista.fields.EntityReference" : KRISTA_FIELD_MAP.get(nestedFieldType);
            nestedFieldObj.put("fieldType", kristaFieldType);

            ObjectNode nestedFieldAttrs = nestedFieldObj.putObject("attributes");

            // RECURSIVE CALL: If this nested subfield is also a MultiField, recurse further
            if ("MultiField".equalsIgnoreCase(nestedFieldType) && nestedSubField.getSubAIContextVariables() != null) {
                ArrayNode deeperNestedFieldsArray = nestedFieldAttrs.putArray("fields");
                buildNestedMultiFieldStructure(deeperNestedFieldsArray, nestedSubField, optionsSettings, identifiedEntities);
            } else if ("EntityReference".equalsIgnoreCase(nestedFieldType)) {
                Map<String, Object> entityMetadata = EntityInfoItemAIAssistBuilder.extractEntityMetadataFromContext(nestedSubField);
                if (entityMetadata != null) {
                    EntityInfoItemAIAssistBuilder.buildEntityAttributes(nestedFieldAttrs, entityMetadata);
                }
            } else {
                nestedFieldAttrs.put("visualWidth", "S");
                if ("Text".equalsIgnoreCase(nestedFieldType)) {
                    nestedFieldAttrs.put("trim", true);
                }
            }

            // Add field options using utility method
            ManageInfoUtils.addFieldOptions(nestedFieldObj);
        }
    }
}
