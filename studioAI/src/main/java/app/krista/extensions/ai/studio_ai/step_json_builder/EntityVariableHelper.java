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

import app.krista.extensions.ai.studio_ai.dto.ConversationStep;
import app.krista.extensions.ai.studio_ai.service.EntityService;
import com.google.gson.Gson;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.Constants.*;

/**
 * Helper class for handling Entity variable creation in step builders.
 *
 * <p>Provides shared logic for creating Entity fields with proper entityTypeDomain structure.
 * Used by PersonMakesARequestStepBuilder, AskAPersonStepBuilder, and other step builders
 * that need to create Entity variables.</p>
 *
 * <p><b>Supported Entity Scenarios:</b></p>
 * <ul>
 *   <li>Simple Entity field (dataType: "Entity")</li>
 *   <li>List of Entity field (dataType: "List" with innerType "Entity")</li>
 *   <li>MultiField with Entity subfield(s)</li>
 * </ul>
 *
 * @see ConversationStep#createEntityVariable
 * @see ConversationStep#createListOfEntityVariable
 * @see ConversationStep#createMultiFieldWithEntityVariable
 */
public final class EntityVariableHelper {

    private static final Logger LOGGER = LoggerFactory.getLogger(EntityVariableHelper.class);
    private static final String DATA_TYPE_ENTITY = "Entity";
    private static final String DATA_TYPE_LIST = "List";
    private static final String DATA_TYPE_MULTIFIELD = "MultiField";
    private static final String ENTITY_NAME_KEY = "entityName";
    private static final String ENTITY_ID_KEY = "entityId";
    private static final String DATA_TYPE_KEY = "dataType";
    private static final String FIELDS_KEY = "fields";

    private EntityVariableHelper() {
        // Utility class - prevent instantiation
    }

    /**
     * Handles Entity variable creation with proper entityTypeDomain structure.
     *
     * @param step            ConversationStep to add the entity variable to
     * @param varName         Variable/label name
     * @param options         Options from LLM response (should contain entityName)
     * @param isRequired      Whether the field is required
     * @param optionsSettings Options settings containing entity metadata
     * @param entityService   EntityService for metadata lookup
     */
    @SuppressWarnings("unchecked")
    public static void handleEntityVariable(ConversationStep step, String varName, Object options,
                                             boolean isRequired, Map<String, Object> optionsSettings,
                                             EntityService entityService) {
        LOGGER.info("Processing Entity variable: {}", varName);

        // Extract entityName from options
        LOGGER.info("[ENTITY-VARIABLE] Extracting entityName from options for variable '{}'", varName);
        LOGGER.info("[ENTITY-VARIABLE] Options: {}", options);
        String entityName = extractEntityName(options, varName);
        LOGGER.info("[ENTITY-VARIABLE] Extracted entityName: '{}'", entityName);

        if (entityName == null) {
            LOGGER.warn("[ENTITY-VARIABLE] Could not determine entityName for Entity variable '{}', skipping field creation", varName);
            return; // Don't create any field
        }

        // Extract entityId, invokerId, catalogId, and storeInvokerId from LLM response options
        Map<String, Object> optionsMap = parseOptionsToMap(options);
        String llmEntityId = optionsMap != null ? (String) optionsMap.get(ENTITY_ID_KEY) : null;
        String llmInvokerId = optionsMap != null ? (String) optionsMap.get(INVOKER_ID) : null;
        String llmCatalogId = optionsMap != null ? (String) optionsMap.get(CATALOG_ID) : null;
        String llmStoreInvokerId = optionsMap != null ? (String) optionsMap.get(STORE_INVOKER_ID) : null;

        LOGGER.info("[ENTITY-VARIABLE] LLM provided entity sources - entityId: {}, invokerId: {}, catalogId: {}, storeInvokerId: {}",
                llmEntityId, llmInvokerId, llmCatalogId, llmStoreInvokerId);

        LOGGER.info("[ENTITY-VARIABLE] Looking up entity metadata for: '{}' (entityId: '{}')", entityName, llmEntityId);

        // Get entity metadata from optionsSettings (use entityId for precise matching when available)
        Map<String, Object> entityMetadata = entityService.extractEntityMetadata(entityName, llmEntityId, optionsSettings);

        if (entityMetadata == null) {
            LOGGER.warn("[ENTITY-VARIABLE] Entity '{}' not found in optionsSettings, skipping field creation for variable '{}'", entityName, varName);
            return; // Don't create any field
        }

        // Apply LLM-selected definition source (invokerId or catalogId) to registry
        // This is similar to how ManageInfo handles it in ListFieldBuilder.java lines 607-628
        @SuppressWarnings("unchecked")
        Map<String, Object> registry = (Map<String, Object>) entityMetadata.get(REGISTRY);
        if (registry != null && (llmInvokerId != null || llmCatalogId != null)) {
            if (llmInvokerId != null) {
                // LLM chose invoker as definition source - use ONLY invokerId
                registry.put(INVOKER_ID, llmInvokerId);
                registry.remove(CATALOG_ID); // Remove catalogId to avoid conflict
                LOGGER.info("[ENTITY-VARIABLE] Applied LLM-selected invokerId to registry: {}", llmInvokerId);
            } else if (llmCatalogId != null) {
                // LLM chose catalog as definition source - use ONLY catalogId
                registry.put(CATALOG_ID, llmCatalogId);
                registry.remove(INVOKER_ID); // Remove invokerId to avoid conflict
                LOGGER.info("[ENTITY-VARIABLE] Applied LLM-selected catalogId to registry: {}", llmCatalogId);
            }
        }

        // Add storeInvokerId if present (store source - optional)
        if (llmStoreInvokerId != null) {
            entityMetadata.put(STORE_INVOKER_ID, llmStoreInvokerId);
            LOGGER.info("[ENTITY-VARIABLE] Added store source invokerId: {}", llmStoreInvokerId);
        }

        LOGGER.info("Found entity metadata for '{}': entityId={}, registry={}",
                entityName, entityMetadata.get("entityId"), entityMetadata.get("registry"));

        // Create Entity variable with proper structure
        step.createEntityVariable(varName, entityMetadata, isRequired);
        LOGGER.info("Added Entity variable: {} referencing entity: {}", varName, entityName);
    }

    /**
     * Checks if the given dataType is an Entity type.
     *
     * @param dataType The dataType string to check
     * @return true if the dataType is "Entity" (case-insensitive)
     */
    public static boolean isEntityType(String dataType) {
        return DATA_TYPE_ENTITY.equalsIgnoreCase(dataType);
    }

    /**
     * Checks if the given dataType is a List type.
     *
     * @param dataType The dataType string to check
     * @return true if the dataType is "List" (case-insensitive)
     */
    public static boolean isListType(String dataType) {
        return DATA_TYPE_LIST.equalsIgnoreCase(dataType);
    }

    /**
     * Checks if the given dataType is a MultiField type.
     *
     * @param dataType The dataType string to check
     * @return true if the dataType is "MultiField" (case-insensitive)
     */
    public static boolean isMultiFieldType(String dataType) {
        return DATA_TYPE_MULTIFIELD.equalsIgnoreCase(dataType);
    }

    /**
     * Checks if a List variable contains Entity as its inner type.
     *
     * <p>Expected options format from LLM:</p>
     * <pre>{"dataType": "Entity", "entityName": "Student"}</pre>
     *
     * @param options Options from LLM response
     * @return true if the List contains Entity inner type
     */
    @SuppressWarnings("unchecked")
    public static boolean isListOfEntity(Object options) {
        if (options == null) {
            return false;
        }

        Map<String, Object> optionsMap = parseOptionsToMap(options);
        if (optionsMap == null) {
            return false;
        }

        Object innerDataType = optionsMap.get(DATA_TYPE_KEY);
        return innerDataType != null && DATA_TYPE_ENTITY.equalsIgnoreCase(innerDataType.toString());
    }

    /**
     * Checks if a MultiField variable contains any Entity subfields.
     *
     * <p>Expected options format from LLM:</p>
     * <pre>{"fields": [{"name": "Student", "dataType": "Entity", "entityName": "Student"}, ...]}</pre>
     *
     * @param options Options from LLM response
     * @return true if the MultiField contains at least one Entity subfield
     */
    @SuppressWarnings("unchecked")
    public static boolean hasEntitySubfield(Object options) {
        if (options == null) {
            return false;
        }

        Map<String, Object> optionsMap = parseOptionsToMap(options);
        if (optionsMap == null) {
            return false;
        }

        Object fieldsObj = optionsMap.get(FIELDS_KEY);
        if (!(fieldsObj instanceof List)) {
            return false;
        }

        List<Map<String, Object>> fields = (List<Map<String, Object>>) fieldsObj;
        for (Map<String, Object> field : fields) {
            Object fieldDataType = field.get(DATA_TYPE_KEY);
            if (fieldDataType != null && DATA_TYPE_ENTITY.equalsIgnoreCase(fieldDataType.toString())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Handles List of Entity variable creation with proper nested EntityReference structure.
     *
     * <p>Creates a List field with an inner EntityReference field containing the proper
     * entityTypeDomain structure. The generated JSON matches the structure in
     * person_makes_request_entity.txt examples 3 and 4.</p>
     *
     * @param step            ConversationStep to add the variable to
     * @param varName         Variable/label name
     * @param options         Options from LLM response (should contain entityName)
     * @param isRequired      Whether the field is required
     * @param optionsSettings Options settings containing entity metadata
     * @param entityService   EntityService for metadata lookup
     */
    @SuppressWarnings("unchecked")
    public static void handleListOfEntityVariable(ConversationStep step, String varName, Object options,
                                                   boolean isRequired, Map<String, Object> optionsSettings,
                                                   EntityService entityService) {
        LOGGER.info("Processing List of Entity variable: {}", varName);

        // Extract entityName from options
        String entityName = extractEntityName(options, varName);
        if (entityName == null) {
            LOGGER.warn("Could not determine entityName for List of Entity variable '{}', skipping field creation", varName);
            return; // Don't create any field
        }

        // Extract entityId, invokerId, catalogId, and storeInvokerId from LLM response options
        Map<String, Object> optionsMap = parseOptionsToMap(options);
        String llmEntityId = optionsMap != null ? (String) optionsMap.get(ENTITY_ID_KEY) : null;
        String llmInvokerId = optionsMap != null ? (String) optionsMap.get(INVOKER_ID) : null;
        String llmCatalogId = optionsMap != null ? (String) optionsMap.get(CATALOG_ID) : null;
        String llmStoreInvokerId = optionsMap != null ? (String) optionsMap.get(STORE_INVOKER_ID) : null;

        LOGGER.info("[LIST-OF-ENTITY] LLM provided entity sources - entityId: {}, invokerId: {}, catalogId: {}, storeInvokerId: {}",
                llmEntityId, llmInvokerId, llmCatalogId, llmStoreInvokerId);

        LOGGER.info("Looking up entity metadata for List inner type: {} (entityId: {})", entityName, llmEntityId);

        // Get entity metadata from optionsSettings (use entityId for precise matching when available)
        Map<String, Object> entityMetadata = entityService.extractEntityMetadata(entityName, llmEntityId, optionsSettings);

        if (entityMetadata == null) {
            LOGGER.warn("Entity '{}' not found in optionsSettings, skipping field creation for List of Entity variable '{}'", entityName, varName);
            return; // Don't create any field
        }

        // Apply LLM-selected definition source (invokerId or catalogId) to registry
        @SuppressWarnings("unchecked")
        Map<String, Object> registry = (Map<String, Object>) entityMetadata.get(REGISTRY);
        if (registry != null && (llmInvokerId != null || llmCatalogId != null)) {
            if (llmInvokerId != null) {
                // LLM chose invoker as definition source - use ONLY invokerId
                registry.put(INVOKER_ID, llmInvokerId);
                registry.remove(CATALOG_ID); // Remove catalogId to avoid conflict
                LOGGER.info("[LIST-OF-ENTITY] Applied LLM-selected invokerId to registry: {}", llmInvokerId);
            } else if (llmCatalogId != null) {
                // LLM chose catalog as definition source - use ONLY catalogId
                registry.put(CATALOG_ID, llmCatalogId);
                registry.remove(INVOKER_ID); // Remove invokerId to avoid conflict
                LOGGER.info("[LIST-OF-ENTITY] Applied LLM-selected catalogId to registry: {}", llmCatalogId);
            }
        }

        // Add storeInvokerId if present (store source - optional)
        if (llmStoreInvokerId != null) {
            entityMetadata.put(STORE_INVOKER_ID, llmStoreInvokerId);
            LOGGER.info("[LIST-OF-ENTITY] Added store source invokerId: {}", llmStoreInvokerId);
        }

        LOGGER.info("Found entity metadata for '{}': entityId={}, registry={}",
                entityName, entityMetadata.get("entityId"), entityMetadata.get("registry"));

        // Create List of Entity variable with proper structure
        step.createListOfEntityVariable(varName, entityMetadata, isRequired);
        LOGGER.info("Added List of Entity variable: {} referencing entity: {}", varName, entityName);
    }

    /**
     * Handles MultiField with Entity subfield(s) variable creation.
     *
     * <p>Creates a MultiField with proper NamedField entries. Entity subfields get the full
     * entityTypeDomain structure while non-Entity subfields use standard field types.
     * The generated JSON matches the structure in person_makes_request_entity.txt examples 5 and 6.</p>
     *
     * @param step            ConversationStep to add the variable to
     * @param varName         Variable/label name
     * @param options         Options from LLM response (should contain fields array)
     * @param isRequired      Whether the field is required
     * @param optionsSettings Options settings containing entity metadata
     * @param entityService   EntityService for metadata lookup
     */
    @SuppressWarnings("unchecked")
    public static void handleMultiFieldWithEntityVariable(ConversationStep step, String varName, Object options,
                                                           boolean isRequired, Map<String, Object> optionsSettings,
                                                           EntityService entityService) {
        LOGGER.info("Processing MultiField with Entity subfield(s): {}", varName);

        Map<String, Object> optionsMap = parseOptionsToMap(options);
        if (optionsMap == null) {
            LOGGER.warn("Could not parse options for MultiField '{}', skipping field creation", varName);
            return; // Don't create any field
        }

        Object fieldsObj = optionsMap.get(FIELDS_KEY);
        if (!(fieldsObj instanceof List)) {
            LOGGER.warn("No fields array found in options for MultiField '{}', skipping field creation", varName);
            return; // Don't create any field
        }

        List<Map<String, Object>> fields = (List<Map<String, Object>>) fieldsObj;
        List<Map<String, Object>> processedFields = new ArrayList<>();

        for (Map<String, Object> field : fields) {
            String fieldName = (String) field.get("name");
            String fieldDataType = (String) field.get(DATA_TYPE_KEY);

            if (fieldName == null || fieldDataType == null) {
                LOGGER.warn("Skipping invalid field in MultiField: name={}, dataType={}", fieldName, fieldDataType);
                continue;
            }

            if (DATA_TYPE_ENTITY.equalsIgnoreCase(fieldDataType)) {
                // Entity subfield - get metadata and create proper structure
                String entityName = extractEntityNameFromField(field, fieldName);
                String subfieldEntityId = field.get(ENTITY_ID_KEY) != null ? field.get(ENTITY_ID_KEY).toString() : null;
                Map<String, Object> entityMetadata = entityService.extractEntityMetadata(entityName, subfieldEntityId, optionsSettings);

                if (entityMetadata != null) {
                    LOGGER.info("Found entity metadata for subfield '{}': entity='{}'", fieldName, entityName);
                    processedFields.add(createEntitySubfieldMetadata(fieldName, entityMetadata));
                } else {
                    LOGGER.warn("Entity '{}' not found for subfield '{}', skipping this subfield", entityName, fieldName);
                    // Skip this subfield - don't add it to processedFields
                }
            } else {
                // Non-Entity subfield - use standard field type
                processedFields.add(createBasicSubfieldMetadata(fieldName, fieldDataType));
            }
        }

        if (processedFields.isEmpty()) {
            LOGGER.warn("No valid fields processed for MultiField '{}', skipping field creation", varName);
            return; // Don't create any field
        }

        // Create MultiField with processed fields
        step.createMultiFieldWithEntityVariable(varName, processedFields, isRequired);
        LOGGER.info("Added MultiField with Entity subfield(s): {} with {} fields", varName, processedFields.size());
    }

    /**
     * Extracts entityName from options object.
     *
     * @param options Options from LLM response (can be Map or String)
     * @param varName Variable name as fallback
     * @return Entity name, or null if not found
     */
    @SuppressWarnings("unchecked")
    public static String extractEntityName(Object options, String varName) {
        if (options == null) {
            // Use variable name as entity name if no options provided
            return varName;
        }

        Map<String, Object> optionsMap = parseOptionsToMap(options);
        if (optionsMap != null && optionsMap.containsKey(ENTITY_NAME_KEY)) {
            return optionsMap.get(ENTITY_NAME_KEY).toString();
        }

        // Fallback to variable name
        return varName;
    }

    /**
     * Parses options object to a Map, handling both Map and JSON String formats.
     *
     * @param options Options from LLM response
     * @return Parsed Map or null if parsing fails
     */
    @SuppressWarnings("unchecked")
    private static Map<String, Object> parseOptionsToMap(Object options) {
        if (options instanceof Map) {
            return (Map<String, Object>) options;
        } else if (options instanceof String) {
            try {
                return new Gson().fromJson((String) options, Map.class);
            } catch (Exception e) {
                LOGGER.debug("Options is not a valid JSON string: {}", options);
            }
        }
        return null;
    }

    /**
     * Extracts entityName from a field definition in MultiField options.
     *
     * @param field     Field definition map
     * @param fieldName Field name as fallback
     * @return Entity name
     */
    private static String extractEntityNameFromField(Map<String, Object> field, String fieldName) {
        Object entityNameObj = field.get(ENTITY_NAME_KEY);
        if (entityNameObj != null) {
            return entityNameObj.toString();
        }
        // Fallback to field name
        return fieldName;
    }

    /**
     * Creates metadata for an Entity subfield within a MultiField.
     *
     * <p>The returned map contains the entity metadata needed by
     * ConversationStep.createMultiFieldWithEntityVariable() to build the proper
     * NamedField structure with entityTypeDomain.</p>
     *
     * @param fieldName      Name of the subfield
     * @param entityMetadata Entity metadata from EntityService
     * @return Map containing subfield metadata
     */
    private static Map<String, Object> createEntitySubfieldMetadata(String fieldName, Map<String, Object> entityMetadata) {
        return Map.of(
            "name", fieldName,
            "dataType", DATA_TYPE_ENTITY,
            "entityMetadata", entityMetadata
        );
    }

    /**
     * Creates metadata for a non-Entity subfield within a MultiField.
     *
     * @param fieldName Name of the subfield
     * @param dataType  Data type of the subfield
     * @return Map containing subfield metadata
     */
    private static Map<String, Object> createBasicSubfieldMetadata(String fieldName, String dataType) {
        return Map.of(
            "name", fieldName,
            "dataType", dataType
        );
    }
}

