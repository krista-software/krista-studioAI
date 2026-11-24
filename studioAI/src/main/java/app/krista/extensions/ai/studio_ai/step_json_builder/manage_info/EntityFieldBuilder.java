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
                    } else if (isComplexFieldType(parentVar.getFieldType())) {
                        buildComplexFieldParentMapEntry(parentMap, parentKey, parentVar);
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
    @SuppressWarnings("unchecked")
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
            // Build entityTypeDomain and registry — no storeInvokerId for parentMap reference entries
            ManageInfoUtils.buildEntityTypeDomainAndRegistry(attributesNode, entityMetadata, false);
        } else {
            LOGGER.warn("Entity metadata not found in context variable or optionsSettings for: {}", parentVar.getName());
            attributesNode.putObject(ENTITY_TYPE_DOMAIN);
        }

        // Add field options using utility method
        ManageInfoUtils.addFieldOptions(entityNode);
    }

    /**
     * Builds a single Complex Field entry in the parentMap.
     * Handles Address, Location, DateRange, DateTimeRange.
     *
     * @param parentMap Parent map to add entry to
     * @param parentKey Key for this parent entry (e.g., "current.address")
     * @param parentVar Context variable for the parent field
     */
    public static void buildComplexFieldParentMapEntry(ObjectNode parentMap, String parentKey, AIContextVariable parentVar) {
        ObjectNode complexFieldNode = parentMap.putObject(parentKey);

        // Get full Krista field type
        String fieldType = parentVar.getFieldType();
        String fullFieldType = getFullKristaFieldType(fieldType);

        complexFieldNode.put("fieldType", fullFieldType);
        complexFieldNode.put("required", true);
        complexFieldNode.putArray("nlpHints");

        // Add empty attributes and options
        complexFieldNode.putObject("attributes");

        // Add field options using utility method
        ManageInfoUtils.addFieldOptions(complexFieldNode);

        LOGGER.info("Built complex field parentMap entry for: {} (type: {})", parentKey, fullFieldType);
    }

    /**
     * Checks if a field type is a complex field (Address, Location, DateRange, DateTimeRange).
     *
     * @param fieldType The field type to check
     * @return true if complex field type, false otherwise
     */
    private static boolean isComplexFieldType(String fieldType) {
        return fieldType != null && (
                fieldType.equalsIgnoreCase("Address") ||
                        fieldType.equalsIgnoreCase("Location") ||
                        fieldType.equalsIgnoreCase("DateRange") ||
                        fieldType.equalsIgnoreCase("DateTimeRange")
        );
    }

    /**
     * Adds type-specific attributes for complex field types in parentMap subfield entries.
     * Address → empty, DateRange → allowPast/allowToday/allowFuture/defaultTimeSpan, etc.
     */
    private static void addComplexFieldAttributes(ObjectNode fieldAttrs, String fieldType) {
        if (fieldType == null) return;
        switch (fieldType) {
            case "DateRange":
                fieldAttrs.put("allowPast", true);
                fieldAttrs.put("allowToday", true);
                fieldAttrs.put("allowFuture", true);
                fieldAttrs.put("defaultTimeSpan", 1);
                break;
            case "DateTimeRange":
                fieldAttrs.put("allowPast", true);
                fieldAttrs.put("allowFuture", true);
                fieldAttrs.put("defaultTimeSpan", 1);
                break;
            case "Address":
            case "Location":
                // Address and Location have empty attributes in parentMap
                break;
            default:
                break;
        }
    }

    /**
     * Builds the inner field type definition for List subfields in parentMap.
     * Produces: {"field": {"type": "Field", "fieldType": "com.krista.fields.X", "attributes": {...}, "options": {...}, "translations": {...}}}
     */
    private static void buildListInnerFieldAttribute(ObjectNode listAttrs, AIContextVariable listVar) {
        List<AIContextVariable> innerVars = listVar.getSubAIContextVariables();
        if (innerVars == null || innerVars.isEmpty()) {
            listAttrs.put("visualWidth", "S");
            return;
        }

        AIContextVariable innerVar = innerVars.get(0);
        String innerFieldType = innerVar.getFieldType();
        String kristaInnerType = KRISTA_FIELD_MAP.get(innerFieldType);

        ObjectNode fieldDef = listAttrs.putObject("field");
        fieldDef.put("type", "Field");
        fieldDef.put("fieldType", kristaInnerType != null ? kristaInnerType : "com.krista.fields.Text");

        ObjectNode innerAttrs = fieldDef.putObject("attributes");
        innerAttrs.put("visualWidth", "S");
        if ("Text".equalsIgnoreCase(innerFieldType)) {
            innerAttrs.put("trim", true);
        }

        // Add options
        ManageInfoUtils.addFieldOptions(fieldDef);

        // Add translations
        ObjectNode translations = fieldDef.putObject("translations");
        translations.put("type", "com.krista.model.translation.MultiTranslationMap");
        translations.putObject("translations");
    }

    /**
     * Gets the full Krista field type from simple field type name.
     *
     * @param fieldType Simple field type (e.g., "Address")
     * @return Full Krista field type (e.g., "com.krista.fields.Address")
     */
    private static String getFullKristaFieldType(String fieldType) {
        if (fieldType == null) {
            return "com.krista.fields.Text";
        }

        // Check if already full type
        if (fieldType.startsWith("com.krista.fields.")) {
            return fieldType;
        }

        // Build full type
        return "com.krista.fields." + fieldType;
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
                        // Use addNullInvokerId=false for parentMap entries (no invokerId:null)
                        EntityInfoItemAIAssistBuilder.buildEntityAttributes(fieldAttrs, entityMetadata, false);
                    }
                } else if (isComplexFieldType(fieldType)) {
                    // Address, Location, DateRange, DateTimeRange — add type-specific attributes
                    addComplexFieldAttributes(fieldAttrs, fieldType);
                } else if ("List".equalsIgnoreCase(fieldType)) {
                    // List — add inner field type definition
                    buildListInnerFieldAttribute(fieldAttrs, subField);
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
                    // Use addNullInvokerId=false for parentMap entries (no invokerId:null)
                    EntityInfoItemAIAssistBuilder.buildEntityAttributes(nestedFieldAttrs, entityMetadata, false);
                }
            } else if (isComplexFieldType(nestedFieldType)) {
                // Address, Location, DateRange, DateTimeRange — add type-specific attributes
                addComplexFieldAttributes(nestedFieldAttrs, nestedFieldType);
            } else if ("List".equalsIgnoreCase(nestedFieldType)) {
                // List — add inner field type definition
                buildListInnerFieldAttribute(nestedFieldAttrs, nestedSubField);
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
