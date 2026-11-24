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
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.google.gson.Gson;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.ZoneId;
import java.util.*;

import static app.krista.extensions.ai.studio_ai.constants.Constants.*;
import static app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.EntityMetadataUtils.extractEntityMetadata;
import static app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.ManageInfoUtils.getStringValue;
import static app.krista.extensions.ai.studio_ai.utils.StepUtils.findVariableInContext;
import static app.krista.extensions.ai.studio_ai.utils.StepUtils.findVariableInNestedContext;
import static app.krista.extensions.ai.studio_ai.utils.StepUtils.getBooleanValue;

/**
 * Builder class responsible for handling Entity field operations in the Manage Info step.
 * This class detects entity references in user queries and generates the appropriate
 * JSON structures for entity-related operations (Create, Update, Delete).
 */
public class EntityInfoItemBuilder {

    private static final Logger LOGGER = LoggerFactory.getLogger(EntityInfoItemBuilder.class);
    private static final Gson GSON = new Gson();
    private final EntitySubFieldValueBuilder subFieldValueBuilder = new EntitySubFieldValueBuilder();

    /**
     * Set the timezone for date/time parsing in entity fields.
     */
    public void setZoneId(ZoneId zoneId) {
        subFieldValueBuilder.setZoneId(zoneId != null ? zoneId : DEFAULT_ZONE);
    }

    /**
     * Builds a complete Entity infoItem from LLM response data.
     * Generates the full JSON structure matching the examples in entity_infoItems.txt.
     *
     * @param infoItem         Basic infoItem from LLM (contains entityName, operationType, fieldName, innerFieldType, etc.)
     * @param identifiedEntity Identified entity metadata (entityName, catalogType, ecosystemName, domainName)
     * @param optionsSettings  Options settings containing full entity data
     * @param contextVariables Context variables (for extracting entity metadata from context for Update operations)
     * @return Complete entity infoItem as JSON string, or null if error
     */
    @SuppressWarnings("unchecked")
    public String buildEntityInfoItem(
            Map<String, Object> infoItem,
            Map<String, String> identifiedEntity,
            Map<String, Object> optionsSettings,
            List<AIContextVariable> contextVariables) {

        LOGGER.info("Building entity infoItem for: {}", identifiedEntity.get(ENTITY_NAME));

        // Get operation type to determine metadata source
        String operationType = getStringValue(infoItem, "operationType");
        operationType = StringUtils.capitalize(operationType.toLowerCase());

        try {
            Map<String, Object> entityMetadata;

            // For UPDATE/DELETE operations: Extract entity metadata from context variable's metaData.entityTypeDomain
            if ("Update".equals(operationType) || "Delete".equals(operationType)) {
                LOGGER.info("{} operation: Extracting entity metadata from context variable", operationType);
                String fieldName = getStringValue(infoItem, "fieldName");
                String variableName = getStringValue(infoItem, "variableName");

                // Use variableName (full path) if available, otherwise use fieldName
                String lookupPath = (variableName != null && !variableName.isEmpty()) ? variableName : fieldName;

                if (lookupPath != null && contextVariables != null) {
                    AIContextVariable contextVar = null;

                    // Check if this is a subfield operation (variableName contains dot)
                    if (lookupPath.contains(".")) {
                        // Extract parent and subfield names
                        String[] parts = lookupPath.split("\\.", 2);
                        String parentName = parts[0];
                        String subfieldName = parts[1];

                        LOGGER.info("Subfield operation detected: parent='{}', subfield='{}'", parentName, subfieldName);

                        // Find parent in context
                        AIContextVariable parentVar = findVariableInContext(parentName, contextVariables);
                        if (parentVar != null && parentVar.getSubAIContextVariables() != null) {
                            // Find the subfield within the parent
                            for (AIContextVariable subVar : parentVar.getSubAIContextVariables()) {
                                if (subfieldName.equals(subVar.getName())) {
                                    contextVar = subVar;
                                    LOGGER.info("Found EntityReference subfield '{}' within parent '{}'", subfieldName, parentName);
                                    break;
                                }
                            }
                        }

                        if (contextVar == null) {
                            LOGGER.warn("Subfield '{}' NOT FOUND in parent '{}'", subfieldName, parentName);
                        }
                    } else {
                        // Direct field operation (no dot notation)
                        contextVar = findVariableInContext(lookupPath, contextVariables);
                        if (contextVar != null) {
                            LOGGER.info("Found context variable '{}' with fieldType: {}", lookupPath, contextVar.getFieldType());
                        } else {
                            // Fallback: search nested subfields (e.g., entity inside MultiField)
                            contextVar = findVariableInNestedContext(lookupPath, contextVariables);
                            if (contextVar != null) {
                                LOGGER.info("Found context variable '{}' as nested subfield with fieldType: {}", lookupPath, contextVar.getFieldType());
                            } else {
                                LOGGER.warn("Context variable '{}' NOT FOUND in context", lookupPath);
                            }
                        }
                    }

                    if (contextVar != null) {
                        if (contextVar.getMetaData() != null) {
                            Map<String, Object> metaData = contextVar.getMetaData();
                            LOGGER.info("Context variable '{}' has metaData: {}", lookupPath, metaData.keySet());

                            if (metaData.containsKey(ENTITY_TYPE_DOMAIN)) {
                                LOGGER.info("Found entity metadata in context variable: {}", lookupPath);
                                entityMetadata = EntityInfoItemAIAssistBuilder.extractEntityMetadataFromContext(contextVar);
                                if (entityMetadata == null) {
                                    LOGGER.error("Failed to extract entity metadata from context variable: {}", lookupPath);
                                    return null;
                                }
                                // Skip to building the infoItem
                                return buildEntityInfoItemFromMetadata(infoItem, entityMetadata, operationType, contextVariables, optionsSettings);
                            } else {
                                LOGGER.warn("Context variable '{}' metaData does NOT contain key '{}'", lookupPath, ENTITY_TYPE_DOMAIN);
                            }
                        } else {
                            LOGGER.warn("Context variable '{}' has NULL metaData", lookupPath);
                        }
                    }
                }

                // For DELETE operations, entity metadata MUST come from context - cannot fallback
                if ("Delete".equals(operationType)) {
                    LOGGER.error("DELETE operation requires entity metadata from context variable, but not found for field: {}", lookupPath);
                    LOGGER.error("Context variable '{}' either doesn't exist or doesn't have metaData.entityTypeDomain", lookupPath);
                    return null;
                }

                // For UPDATE operations, can fallback to identifiedEntities
                LOGGER.warn("UPDATE operation but entity metadata not found in context variable, falling back to identifiedEntities");
            }

            // For CREATE operations or fallback: Use identifiedEntities
            LOGGER.info("CREATE operation or fallback: Extracting entity metadata from identifiedEntities");

            // Get invokerId or catalogId from LLM infoItem (definition source)
            String preferredInvokerId = getStringValue(infoItem, INVOKER_ID);
            String preferredCatalogId = getStringValue(infoItem, CATALOG_ID);

            // Get storeInvokerId from LLM infoItem (store source, optional)
            String storeInvokerId = getStringValue(infoItem, STORE_INVOKER_ID);

            if (preferredInvokerId != null) {
                LOGGER.info("Using LLM-identified invokerId (definition source): {} for entity: {}", preferredInvokerId, identifiedEntity.get(ENTITY_NAME));
            } else if (preferredCatalogId != null) {
                LOGGER.info("Using LLM-identified catalogId: {} for entity: {}", preferredCatalogId, identifiedEntity.get(ENTITY_NAME));
            }

            if (storeInvokerId != null) {
                LOGGER.info("Using LLM-identified storeInvokerId (store source): {} for entity: {}", storeInvokerId, identifiedEntity.get(ENTITY_NAME));
            } else {
                LOGGER.info("No storeInvokerId provided by LLM for entity: {}", identifiedEntity.get(ENTITY_NAME));
            }

            // Check if identifiedEntity already has enriched fields (from KSDK)
            String fieldsJson = identifiedEntity.get("fields");
            String entityId = identifiedEntity.get(ENTITY_ID);

            if (fieldsJson != null && !fieldsJson.isEmpty() && !fieldsJson.equals("null") && entityId != null) {
                LOGGER.info("Using enriched entity metadata from KSDK for: {}", identifiedEntity.get(ENTITY_NAME));

                entityMetadata = new HashMap<>();
                entityMetadata.put(ENTITY_ID, entityId);
                entityMetadata.put(ENTITY_NAME, identifiedEntity.get(ENTITY_NAME));

                // Parse fields JSON
                try {
                    List<Map<String, Object>> fields = GSON.fromJson(fieldsJson, List.class);
                    entityMetadata.put("fields", fields);
                    LOGGER.info("Loaded {} fields from enriched entity data", fields != null ? fields.size() : 0);
                } catch (Exception e) {
                    LOGGER.warn("Failed to parse enriched fields JSON, will fallback to extractEntityMetadata: {}", e.getMessage());
                    entityMetadata.put("fields", new ArrayList<>());
                }

                // Build registry from identifiedEntity
                Map<String, String> registry = new HashMap<>();
                registry.put(ECOSYSTEM_ID, identifiedEntity.get(ECOSYSTEM_ID));
                registry.put(DOMAIN_ID, identifiedEntity.get(DOMAIN_ID));

                // registry.invokerId = DEFINITION SOURCE (which invoker defines the entity)
                if (preferredInvokerId != null) {
                    registry.put(INVOKER_ID, preferredInvokerId);
                } else if (preferredCatalogId != null) {
                    registry.put(CATALOG_ID, preferredCatalogId);
                }

                entityMetadata.put(REGISTRY, registry);

                if (storeInvokerId != null) {
                    entityMetadata.put(STORE_INVOKER_ID, storeInvokerId);
                }

            } else {
                // Fallback: Extract entity metadata from optionsSettings with preferred invokerId/catalogId
                LOGGER.info("Enriched fields not available, extracting metadata from optionsSettings");
                entityMetadata = extractEntityMetadata(
                        identifiedEntity.get(ENTITY_NAME),
                        identifiedEntity.get(CATALOG_TYPE),
                        identifiedEntity.get(ECOSYSTEM_NAME),
                        identifiedEntity.get(DOMAIN_NAME),
                        optionsSettings,
                        preferredInvokerId,  // Pass the LLM-identified invokerId (definition source)
                        preferredCatalogId   // Pass the LLM-identified catalogId (definition source)
                );

                if (entityMetadata == null) {
                    LOGGER.error("Failed to extract entity metadata for: {}", identifiedEntity.get(ENTITY_NAME));
                    return null;
                }

                // Add storeInvokerId if present (store source - optional)
                if (storeInvokerId != null) {
                    entityMetadata.put(STORE_INVOKER_ID, storeInvokerId);
                }
            }

            // Build the infoItem from metadata
            return buildEntityInfoItemFromMetadata(infoItem, entityMetadata, operationType, contextVariables, optionsSettings);

        } catch (Exception e) {
            LOGGER.error("Error building entity infoItem: {}", e.getMessage(), e);
            return null;
        }
    }

    /**
     * Builds the complete Entity infoItem JSON from entity metadata.
     * This is a helper method extracted to avoid code duplication between CREATE and UPDATE paths.
     *
     * @param infoItem         Basic infoItem from LLM
     * @param entityMetadata   Entity metadata (from identifiedEntities or context variable)
     * @param operationType    Operation type (Create, Update, Delete)
     * @param contextVariables Context variables (for building parentMap)
     * @param optionsSettings  Options settings (for building parentMap)
     * @return Complete entity infoItem as JSON string
     */
    private String buildEntityInfoItemFromMetadata(Map<String, Object> infoItem, Map<String, Object> entityMetadata,
                                                   String operationType, List<AIContextVariable> contextVariables, Map<String, Object> optionsSettings) {

        // ========== COMPREHENSIVE ENTITY METADATA LOGGING ==========
        LOGGER.info("========== ENTITY METADATA RECEIVED ==========");
        LOGGER.info("Entity Name: {}", entityMetadata.get(ENTITY_NAME));
        LOGGER.info("Entity ID: {}", entityMetadata.get(ENTITY_ID));
        LOGGER.info("Operation Type: {}", operationType);

        // Log all fields with their types and check for subfield information
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> fields = (List<Map<String, Object>>) entityMetadata.get("fields");
        if (fields != null && !fields.isEmpty()) {
            LOGGER.info("Entity has {} fields:", fields.size());
            for (int i = 0; i < fields.size(); i++) {
                Map<String, Object> field = fields.get(i);
                String fieldName = (String) field.get(NAME);
                String fieldType = (String) field.get(FIELD_TYPE);

                LOGGER.info("  Field {}: name='{}', type='{}'", i + 1, fieldName, fieldType);

                // CRITICAL: Check if subfield information is available for complex fields
                if (isComplexFieldType(fieldType)) {
                    LOGGER.warn("    ⚠️  COMPLEX FIELD DETECTED: {}", fieldType);

                    // Check if subfield definitions are available
                    if (field.containsKey("subFields") || field.containsKey("fields") || field.containsKey("innerFields")) {
                        LOGGER.info("    ✅ Subfield definitions AVAILABLE: {}", field.keySet());
                        LOGGER.info("    Subfield data: {}", field);
                    } else {
                        LOGGER.error("    ❌ NO SUBFIELD DEFINITIONS - LLM will have to guess subfield names!");
                        LOGGER.error("    Available keys in field metadata: {}", field.keySet());
                        LOGGER.error("    This will cause incorrect subfield names like 'sampleField1', 'sampleField2'");
                    }
                }
            }
        } else {
            LOGGER.warn("⚠️  Entity has NO fields metadata!");
        }
        LOGGER.info("==============================================");

        try {
            ObjectMapper objectMapper = new ObjectMapper();
            ObjectNode jsonNode = objectMapper.createObjectNode();

            // Build root level fields
            jsonNode.put("infoType", "Entity");
            jsonNode.put("operationType", operationType);

            // Build field section
            buildEntityField(jsonNode, infoItem, entityMetadata);

            // Add variable for Update/Delete operations (use meaningful field name from LLM)
            if ("Update".equals(operationType) || "Delete".equals(operationType)) {
                String variableName = getStringValue(infoItem, "variableName");
                String fieldName = getStringValue(infoItem, "fieldName");

                // Use variableName if available (handles dot notation for subfields), otherwise use fieldName
                // Resolve scope from contextVariables (e.g., "env" for env-scoped variables, "current" otherwise)
                if (variableName != null && !variableName.isEmpty()) {
                    String scope = ManageInfoUtils.resolveScope(variableName, contextVariables);
                    jsonNode.put("variable", scope + "." + variableName);
                } else if (fieldName != null && !fieldName.isEmpty()) {
                    String scope = ManageInfoUtils.resolveScope(fieldName, contextVariables);
                    jsonNode.put("variable", scope + "." + fieldName);
                } else {
                    jsonNode.put("variable", "current.Entity1");
                }
            }

            // For subfield operations (variableName contains dot), build parentMap with parent structure
            String variableName = getStringValue(infoItem, "variableName");
            if (variableName != null && variableName.contains(".") && contextVariables != null) {
                LOGGER.info("Building parentMap for subfield operation: {}", variableName);
                EntityFieldBuilder.buildNestedParentMap(jsonNode, variableName, contextVariables, optionsSettings, null);
            } else {
                jsonNode.putObject("parentMap");
            }

            // Add allowSystemDelete flag for Delete operations (before subFieldValues)
            if ("Delete".equals(operationType)) {
                String variableNameForCheck = getStringValue(infoItem, "variableName");
                boolean isSubfieldOp = variableNameForCheck != null && variableNameForCheck.contains(".");

                if (!isSubfieldOp) {
                    boolean allowSystemDelete = getBooleanValue(infoItem, "allowSystemDelete", false);
                    jsonNode.put("allowSystemDelete", allowSystemDelete);
                }
            }

            buildEntityValueField(jsonNode, infoItem);
            subFieldValueBuilder.buildSubFieldValues(jsonNode, infoItem, entityMetadata, operationType);

            String finalJson = jsonNode.toString();

            // ========== FINAL STRUCTURE COMPARISON LOGGING ==========
            LOGGER.info("========== GENERATED ENTITY STEP JSON ==========");
            LOGGER.info("Operation: {}", operationType);
            LOGGER.info("Entity: {}", entityMetadata.get(ENTITY_NAME));
            try {
                // Pretty print for easy comparison
                ObjectMapper prettyMapper = new ObjectMapper();
                Object jsonObject = prettyMapper.readValue(finalJson, Object.class);
                String prettyJson = prettyMapper.writerWithDefaultPrettyPrinter().writeValueAsString(jsonObject);
                LOGGER.info("Generated JSON Structure:\n{}", prettyJson);
            } catch (Exception e) {
                LOGGER.warn("Could not pretty-print JSON, showing raw: {}", finalJson);
            }
            LOGGER.info("================================================");

            return finalJson;

        } catch (Exception e) {
            LOGGER.error("Error building entity infoItem from metadata: {}", e.getMessage(), e);
            return null;
        }
    }

    /**
     * Builds the value field for entity infoItem when referencing an existing entity.
     * The value field contains the entity reference expression (e.g., variable reference or entity ID).
     *
     * <p>Structure:</p>
     * <pre>
     * "value": {
     *   "expression": "vars.inScope(\"current\").get(\"existingUser\")" or "entityId_123",
     *   "yieldValue": "EntityReference",
     *   "language": "Variable" or "Constant",
     *   "consumedVariables": []
     * }
     * </pre>
     *
     * @param jsonNode The root JSON node
     * @param infoItem The infoItem from LLM containing fieldValue and fieldValueType
     */
    private void buildEntityValueField(ObjectNode jsonNode, Map<String, Object> infoItem) {
        String fieldValue = getStringValue(infoItem, "fieldValue");
        String fieldValueType = getStringValue(infoItem, "fieldValueType");

        // Only add value field if both fieldValue and fieldValueType are provided
        if (fieldValue == null || fieldValue.isEmpty() || fieldValueType == null || fieldValueType.isEmpty()) {
            LOGGER.debug("No value field for entity - fieldValue or fieldValueType not provided");
            return;
        }

        ObjectNode valueNode = jsonNode.putObject("value");

        String expression;
        String language;

        // Determine expression and language based on fieldValueType
        if ("CONTEXT_VARIABLE".equalsIgnoreCase(fieldValueType) || "Variable".equalsIgnoreCase(fieldValueType)) {
            // Reference to existing entity variable - use getScopeVariable for correct scope and chained .get()
            expression = ManageInfoUtils.getScopeVariable(fieldValue);
            language = "Variable";
            LOGGER.info("Entity value: referencing variable '{}'", fieldValue);
        } else {
            // Constant value (entity ID or other identifier)
            expression = "\"" + fieldValue.replace("\"", "\\\"") + "\"";
            language = "Constant";
            LOGGER.info("Entity value: constant '{}'", fieldValue);
        }

        valueNode.put("expression", expression);
        valueNode.put("yieldValue", "EntityReference");
        valueNode.put("language", language);
        valueNode.putArray("consumedVariables");

        LOGGER.debug("Built entity value field: expression='{}', language='{}'", expression, language);
    }

    /**
     * Builds the field section of entity infoItem.
     * Field name should be meaningful and unique (e.g., "student", "teacher", "employee")
     * LLM provides the field name based on context.
     *
     * <p>REFACTORED: Now uses shared methods from EntityInfoItemAIAssistBuilder to avoid code duplication
     * and ensure consistent entity structure across FIELD_CONTEXT and AI_ASSIST modes.</p>
     */
    private void buildEntityField(ObjectNode jsonNode, Map<String, Object> infoItem, Map<String, Object> entityMetadata) {
        ObjectNode fieldNode = jsonNode.putObject("field");

        // Set field name from LLM response (should be meaningful and unique)
        String fieldName = getStringValue(infoItem, "fieldName");
        if (fieldName == null || fieldName.isEmpty()) {
            LOGGER.warn("No fieldName provided by LLM, using default 'Entity1'");
            fieldName = "Entity1";
        }
        fieldNode.put("name", fieldName);

        // Set fieldType
        fieldNode.put("fieldType", "com.krista.fields.EntityReference");

        // Build attributes using shared method (includes entityTypeDomain with null-safe registry handling)
        ObjectNode attributesNode = fieldNode.putObject("attributes");
        EntityInfoItemAIAssistBuilder.buildEntityAttributes(attributesNode, entityMetadata);

        // Build options using shared method
        ObjectNode optionsNode = fieldNode.putObject("options");
        EntityInfoItemAIAssistBuilder.buildEntityOptions(optionsNode);
    }

    /**
     * Checks if a field type is a complex field that contains subfields.
     * Complex fields include: MultiField, Address, DateRange, DateTimeRange, etc.
     *
     * @param fieldType The field type to check
     * @return true if the field type is complex and should have subfield definitions
     */
    private boolean isComplexFieldType(String fieldType) {
        if (fieldType == null) return false;

        String normalizedType = fieldType.toLowerCase();
        return normalizedType.contains("multifield") ||
               normalizedType.contains("address") ||
               normalizedType.contains("daterange") ||
               normalizedType.contains("datetimerange") ||
               normalizedType.contains("timerange");
    }
}