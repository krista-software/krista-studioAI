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

package app.krista.extensions.ai.studio_ai.service;

import app.krista.ksdk.workspace.EntityMetaData;
import app.krista.model.entity.EntityAttributeField;
import app.krista.model.entity.EntityDefinition;
import com.google.gson.Gson;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.Constants.*;

/**
 * Utility class for enriching entities with field definitions from EntityDefinition.
 */
public class EntityFieldEnricher {

    private static final Logger LOGGER = LoggerFactory.getLogger(EntityFieldEnricher.class);
    private static final Gson GSON = new Gson();

    private EntityFieldEnricher() {
        // Utility class - prevent instantiation
    }

    /**
     * Adds field definitions from EntityDefinition and invokers from EntityMetaData to the identified entity.
     */
    @SuppressWarnings("unchecked")
    public static Map<String, String> enrichEntityWithFields(Map<String, String> identifiedEntity, EntityDefinition entityDefinition, EntityMetaData entityMetaDataObj, String entityId, String ecosystemId, String domainId, String catalogId) {
        Map<String, String> enrichedEntity = new HashMap<>(identifiedEntity);
        Map<String, EntityAttributeField> attributeFields = entityDefinition.getAttributeFields();

        // Print full entity attributes data with deep inspection
        LOGGER.info("========== FULL ENTITY ATTRIBUTES DATA ==========");
        LOGGER.info("Entity attributeFields count: {}", attributeFields != null ? attributeFields.size() : 0);
        if (attributeFields != null) {
            try {
                // Try JSON serialization first
                String attributesJson = GSON.toJson(attributeFields);
                LOGGER.info("Entity attributeFields (JSON): {}", attributesJson);
            } catch (Exception e) {
                LOGGER.warn("Could not serialize attributeFields to JSON: {}", e.getMessage());
                // Fallback: Deep inspection using reflection
                LOGGER.info("Using deep reflection inspection instead:");
                for (Map.Entry<String, EntityAttributeField> entry : attributeFields.entrySet()) {
                    String fieldName = entry.getKey();
                    EntityAttributeField field = entry.getValue();
                    LOGGER.info("  Field '{}' [{}]:", fieldName, field.getClass().getName());

                    // Inspect all available methods and properties
                    try {
                        java.lang.reflect.Method[] methods = field.getClass().getMethods();
                        for (java.lang.reflect.Method method : methods) {
                            // Only call getter methods (no parameters, starts with get/is)
                            if (method.getParameterCount() == 0 && (method.getName().startsWith("get") || method.getName().startsWith("is")) && !method.getName().equals("getClass")) {
                                try {
                                    Object value = method.invoke(field);
                                    if (value != null) {
                                        // Try to convert value to readable format
                                        String valueStr;
                                        if (value instanceof Map || value instanceof List) {
                                            try {
                                                valueStr = GSON.toJson(value);
                                            } catch (Exception ex) {
                                                valueStr = value.toString();
                                            }
                                        } else {
                                            valueStr = value.toString();
                                        }
                                        LOGGER.info("    {}: {}", method.getName(), valueStr);
                                    }
                                } catch (Exception ex) {
                                    // Skip methods that throw exceptions
                                }
                            }
                        }
                    } catch (Exception ex) {
                        LOGGER.warn("    Could not inspect field '{}': {}", fieldName, ex.getMessage());
                    }
                }
            }
        }
        LOGGER.info("==================================================");
        // Convert attributeFields map to a list of field definitions
        List<Map<String, Object>> fieldsList = new ArrayList<>();
        if (attributeFields != null && !attributeFields.isEmpty()) {
            LOGGER.info("========== KSDK ENTITY METADATA INSPECTION ==========");
            LOGGER.info("Entity: {}", identifiedEntity.get(ENTITY_NAME));
            LOGGER.info("Processing {} fields from KSDK", attributeFields.size());

            for (Map.Entry<String, EntityAttributeField> entry : attributeFields.entrySet()) {
                String fieldName = entry.getKey();
                EntityAttributeField field = entry.getValue();

                Map<String, Object> fieldDef = new HashMap<>();
                fieldDef.put(NAME, fieldName);
                fieldDef.put(FIELD_TYPE, field.getFieldType());

                LOGGER.info("  Field: {} (type: {})", fieldName, field.getFieldType());

                // Extract attributeValues map for comprehensive metadata
                Map<String, Object> attributeValuesMap = null;
                try {
                    java.lang.reflect.Method getAttributeValuesMethod = field.getClass().getMethod("getAttributeValues");
                    Object attributeValuesObj = getAttributeValuesMethod.invoke(field);
                    if (attributeValuesObj instanceof java.util.Map) {
                        attributeValuesMap = (java.util.Map<String, Object>) attributeValuesObj;
                    }
                } catch (Exception e) {
                    LOGGER.debug("    No getAttributeValues() for field '{}'", fieldName);
                }

                // 1. Extract MultiField subfields (for MultiField type)
                if (attributeValuesMap != null && attributeValuesMap.containsKey("fields")) {
                    Object fieldsObj = attributeValuesMap.get("fields");
                    if (fieldsObj != null) {
                        fieldDef.put("subFields", fieldsObj);
                        LOGGER.info("    ✓ Extracted subFields (MultiField) for '{}'", fieldName);
                    }
                }

                // 2. Extract innerFieldType (for List type)
                // CRITICAL FIX: For List fields, innerFieldType is at attributeValues.field.fieldType
                if (attributeValuesMap != null && attributeValuesMap.containsKey("field")) {
                    Object fieldObj = attributeValuesMap.get("field");
                    LOGGER.info("    [DEBUG] fieldObj type: {}, value: {}",
                        fieldObj != null ? fieldObj.getClass().getName() : "null", fieldObj);

                    // Try to extract fieldType using reflection (KSDK object)
                    if (fieldObj != null) {
                        try {
                            java.lang.reflect.Method getFieldTypeMethod = fieldObj.getClass().getMethod("getFieldType");
                            Object innerFieldTypeObj = getFieldTypeMethod.invoke(fieldObj);
                            if (innerFieldTypeObj != null) {
                                // Extract simple field type (e.g., "com.krista.fields.Date" -> "Date")
                                String innerFieldType = innerFieldTypeObj.toString();
                                String simpleInnerType = innerFieldType.contains(".")
                                        ? innerFieldType.substring(innerFieldType.lastIndexOf('.') + 1)
                                        : innerFieldType;
                                fieldDef.put("innerFieldType", simpleInnerType);
                                LOGGER.info("    ✓ Extracted innerFieldType (List) for '{}': {}", fieldName, simpleInnerType);
                            }
                        } catch (Exception e) {
                            LOGGER.debug("    Could not extract innerFieldType for '{}': {}", fieldName, e.getMessage());
                        }
                    }
                }

                // 3. Extract options (for PickOne/PickList/Checkboxes type)
                if (attributeValuesMap != null) {
                    // Try "options" first (KSDK uses this key)
                    Object optionsObj = attributeValuesMap.get("options");
                    if (optionsObj == null) {
                        // Fallback to "choices" for backward compatibility
                        optionsObj = attributeValuesMap.get("choices");
                    }
                    if (optionsObj != null && optionsObj instanceof java.util.List) {
                        fieldDef.put("options", optionsObj);
                        LOGGER.info("    ✓ Extracted options (PickOne/PickList/Checkboxes) for '{}': {}", fieldName, optionsObj);
                    }
                }

                // 4. Extract searchable flag (for entity search filter/orderby validation)
                // Path: field.getOptions() → Map → "searchable" → NamedValuedField.getValue() → Boolean
                // Fields with empty options or no "searchable" key → treated as not searchable
                try {
                    java.lang.reflect.Method getOptionsMethod = field.getClass().getMethod("getOptions");
                    Object fieldOptionsObj = getOptionsMethod.invoke(field);
                    if (fieldOptionsObj instanceof java.util.Map) {
                        java.util.Map<String, Object> fieldOptions = (java.util.Map<String, Object>) fieldOptionsObj;
                        Object searchableObj = fieldOptions.get("searchable");
                        if (searchableObj != null) {
                            java.lang.reflect.Method getValueMethod = searchableObj.getClass().getMethod("getValue");
                            Object searchableValue = getValueMethod.invoke(searchableObj);
                            if (searchableValue instanceof Boolean) {
                                fieldDef.put("searchable", searchableValue);
                                LOGGER.info("    Searchable: {} for field '{}'", searchableValue, fieldName);
                            }
                        }
                    }
                } catch (Exception e) {
                    LOGGER.debug("    Could not extract searchable for '{}': {}", fieldName, e.getMessage());
                }

                fieldsList.add(fieldDef);
            }
            LOGGER.info("====================================================");
        }

        enrichedEntity.put(ENTITY_ID, entityId);
        enrichedEntity.put(ECOSYSTEM_ID, ecosystemId);
        enrichedEntity.put(DOMAIN_ID, domainId);
        enrichedEntity.put(CATALOG_ID, catalogId);

        String fieldsJson = GSON.toJson(fieldsList);
        enrichedEntity.put(FIELDS, fieldsJson);

        // Process entity metadata (invokers, catalogs) from CatalogRequestEntityService
        if (entityMetaDataObj != null) {
            try {
                LOGGER.info("Processing entity metadata for '{}'", identifiedEntity.get(ENTITY_NAME));

                Map<String, Object> metadataForLLM = new java.util.HashMap<>();
                List<Object> definitionSources = new java.util.ArrayList<>();
                if (entityMetaDataObj.getSupportedCatalogs() != null) {
                    LOGGER.info("Found {} supported catalogs", entityMetaDataObj.getSupportedCatalogs().size());
                    for (Object catalog : entityMetaDataObj.getSupportedCatalogs()) {
                        if (catalog instanceof EntityMetaData.Info) {
                            EntityMetaData.Info info = (EntityMetaData.Info) catalog;
                            LOGGER.info("  - Catalog: {} ({})", info.getName(), info.getId());
                        } else {
                            LOGGER.info("  - Catalog: {}", catalog);
                        }
                        Map<String, Object> catalogInfo = new java.util.HashMap<>();
                        catalogInfo.put("type", "catalog");
                        catalogInfo.put("info", catalog);
                        definitionSources.add(catalogInfo);
                    }
                } else {
                    LOGGER.warn("getSupportedCatalogs() returned NULL");
                }
                if (entityMetaDataObj.getSupportedInvokers() != null) {
                    LOGGER.info("Found {} supported invokers", entityMetaDataObj.getSupportedInvokers().size());
                    for (Object invoker : entityMetaDataObj.getSupportedInvokers()) {
                        if (invoker instanceof EntityMetaData.Info) {
                            EntityMetaData.Info info = (EntityMetaData.Info) invoker;
                            LOGGER.info("  - Invoker: {} ({})", info.getName(), info.getId());
                        } else {
                            LOGGER.info("  - Invoker: {}", invoker);
                        }
                        Map<String, Object> invokerInfo = new java.util.HashMap<>();
                        invokerInfo.put("type", "invoker");
                        invokerInfo.put("info", invoker);
                        definitionSources.add(invokerInfo);
                    }
                } else {
                    LOGGER.warn("getSupportedInvokers() returned NULL");
                }

                // Store sources: storeInvokers
                List<Object> storeSources = new java.util.ArrayList<>();
                if (entityMetaDataObj.getStoreInvokers() != null) {
                    LOGGER.info("Found {} store invokers", entityMetaDataObj.getStoreInvokers().size());
                    for (Object invoker : entityMetaDataObj.getStoreInvokers()) {
                        if (invoker instanceof EntityMetaData.Info) {
                            EntityMetaData.Info info = (EntityMetaData.Info) invoker;
                            LOGGER.info("  - Store Invoker: {} ({})", info.getName(), info.getId());
                        } else {
                            LOGGER.info("  - Store Invoker: {}", invoker);
                        }
                        Map<String, Object> invokerInfo = new java.util.HashMap<>();
                        invokerInfo.put("type", "invoker");
                        invokerInfo.put("info", invoker);
                        storeSources.add(invokerInfo);
                    }
                } else {
                    LOGGER.warn("getStoreInvokers() returned NULL");
                }

                metadataForLLM.put("definitionSources", definitionSources);
                metadataForLLM.put("storeSources", storeSources);

                String metadataJson = GSON.toJson(metadataForLLM);
                enrichedEntity.put("metadata", metadataJson);
                LOGGER.info("Successfully added entity metadata for '{}': {} definition sources, {} store sources",
                        identifiedEntity.get(ENTITY_NAME), definitionSources.size(), storeSources.size());
                LOGGER.info("Metadata JSON: {}", metadataJson);

            } catch (Exception e) {
                LOGGER.warn("Failed to process entity metadata for '{}': {}",
                        identifiedEntity.get(ENTITY_NAME), e.getMessage(), e);
            }
        } else {
            LOGGER.warn("No entity metadata available for '{}'", identifiedEntity.get(ENTITY_NAME));
        }

        LOGGER.info("Successfully enriched entity '{}' with {} fields", identifiedEntity.get(ENTITY_NAME), fieldsList.size());
        LOGGER.info("Fields JSON for '{}': {}", identifiedEntity.get(ENTITY_NAME), fieldsJson);
        return enrichedEntity;
    }
}

