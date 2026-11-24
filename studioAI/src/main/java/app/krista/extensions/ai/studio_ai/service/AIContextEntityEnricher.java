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

import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Resolves EntityReference sub-fields for {@link AIContextVariable} objects
 * by looking up entity field definitions from workspace entity metadata.
 *
 * <p>Handles the full enrichment flow: search → enrich → extract fieldsProperties → build sub-fields.
 * Recurses into nested structures (List of Entity, MultiField with Entity, etc.).</p>
 */
public final class AIContextEntityEnricher {

    private static final Logger LOGGER = LoggerFactory.getLogger(AIContextEntityEnricher.class);

    private static final String SCOPE_CURRENT = "current";

    private AIContextEntityEnricher() {

        // Utility class — no instances.
    }

    /**
     * Resolves EntityReference sub-fields in the AIContextVariable list.
     * For each EntityReference, looks up entity fields from workspaceEntitiesMetaData and adds as subAIContextVariables.
     * Recurses into nested structures.
     *
     * @param variables       the AIContextVariable list to enrich (modified in-place)
     * @param optionsSettings contains workspaceEntitiesMetaData
     * @param systemDataProvider for fetching entity metadata if not cached
     */
    @SuppressWarnings("unchecked")
    public static void resolveEntitySubFields(List<AIContextVariable> variables,
                                               Map<String, Object> optionsSettings,
                                               SystemDataProvider systemDataProvider) {

        if (variables == null || variables.isEmpty()) {

            return;
        }

        for (int i = 0; i < variables.size(); i++) {

            AIContextVariable var = variables.get(i);
            String type = var.getFieldType();

            if ("EntityReference".equalsIgnoreCase(type) || "Entity".equalsIgnoreCase(type)) {

                String entityName = extractFromMetaData(var, "entityName");
                String entityId = extractFromMetaData(var, "entityId");

                if (entityName != null) {

                    List<AIContextVariable> entityFields = lookupEntityFields(
                            entityId, entityName, optionsSettings, systemDataProvider);

                    if (!entityFields.isEmpty()) {

                        variables.set(i, new AIContextVariable(
                                var.getName(), var.getFieldType(), SCOPE_CURRENT,
                                var.getMetaData(), entityFields));
                        LOGGER.info("Resolved {} entity sub-fields for AIContextVariable '{}' ({})",
                                entityFields.size(), var.getName(), entityName);
                    }
                }
            }

            if (var.getSubAIContextVariables() != null && !var.getSubAIContextVariables().isEmpty()) {

                resolveEntitySubFields(var.getSubAIContextVariables(), optionsSettings, systemDataProvider);
            }
        }
    }

    /**
     * Extracts a value from AIContextVariable's metaData.entityTypeDomain.
     */
    private static String extractFromMetaData(AIContextVariable var, String key) {

        if (var.getMetaData() == null) {

            return null;
        }

        Object etdObj = var.getMetaData().get("entityTypeDomain");
        if (etdObj instanceof Map<?, ?> etd) {

            Object val = etd.get(key);
            return val != null ? val.toString() : null;
        }

        return null;
    }

    /**
     * Looks up entity fields from metadata and converts to AIContextVariable list.
     * If not in cache, searches and enriches via systemDataProvider.
     */
    @SuppressWarnings("unchecked")
    private static List<AIContextVariable> lookupEntityFields(String entityId, String entityName,
                                                               Map<String, Object> optionsSettings,
                                                               SystemDataProvider systemDataProvider) {

        List<AIContextVariable> result = new ArrayList<>();

        Object metaObj = optionsSettings.get("workspaceEntitiesMetaData");
        List<Map<String, Object>> entityMetaList = null;
        if (metaObj instanceof List<?> list && !list.isEmpty()) {

            entityMetaList = (List<Map<String, Object>>) list;
        }

        Map<String, Object> matchedEntity = findEntity(entityId, entityName, entityMetaList);

        // If not found, search and enrich
        if (matchedEntity == null && systemDataProvider != null) {

            LOGGER.info("Entity '{}' not in cache, searching via systemDataProvider", entityName);
            List<Map<String, Object>> searchResults =
                    systemDataProvider.searchEntities(entityName, optionsSettings);

            if (!searchResults.isEmpty()) {

                com.google.gson.Gson gson = new com.google.gson.Gson();
                EntityDataMerger.mergeEntityMetadata(gson, gson.toJson(searchResults), optionsSettings);

                List<Map<String, String>> identifiedEntities = buildIdentifiedEntities(searchResults);
                List<Map<String, String>> enriched =
                        systemDataProvider.enrichEntitiesWithFullDefinitions(identifiedEntities, optionsSettings);

                if (enriched != null && !enriched.isEmpty()) {

                    mergeEnrichedFieldsProperties(enriched, optionsSettings);
                }

                Object updatedMeta = optionsSettings.get("workspaceEntitiesMetaData");
                if (updatedMeta instanceof List<?> updatedList && !updatedList.isEmpty()) {

                    entityMetaList = (List<Map<String, Object>>) updatedList;
                    matchedEntity = findEntity(entityId, entityName, entityMetaList);
                }
            }
        }

        if (matchedEntity == null) {

            LOGGER.info("No entity metadata found for '{}' (id={})", entityName, entityId);
            return result;
        }

        return extractFieldsAsAIContext(matchedEntity, entityName);
    }

    /**
     * Extracts fieldsProperties from entity metadata and converts to AIContextVariable list.
     */
    @SuppressWarnings("unchecked")
    private static List<AIContextVariable> extractFieldsAsAIContext(Map<String, Object> entity, String entityName) {

        List<AIContextVariable> result = new ArrayList<>();

        Object fieldsObj = entity.get("fieldsProperties");
        if (!(fieldsObj instanceof List<?> fieldsList)) {

            LOGGER.info("Entity '{}' found but has no fieldsProperties", entityName);
            return result;
        }

        for (Object fieldObj : fieldsList) {

            if (!(fieldObj instanceof Map<?, ?> fieldProp)) {

                continue;
            }

            String fieldName = fieldProp.get("fieldName") != null ? fieldProp.get("fieldName").toString() : null;
            Object fieldDefObj = fieldProp.get("field");
            if (fieldName == null || !(fieldDefObj instanceof Map<?, ?> fieldDef)) {

                continue;
            }

            String fieldType = fieldDef.get("fieldType") != null ? fieldDef.get("fieldType").toString() : null;
            String simpleType = VariableExtractor.extractSimpleFieldType(fieldType);

            Object attrObj = fieldDef.get("attributes");
            Map<String, Object> fieldAttributes = attrObj instanceof Map<?, ?> attrMap
                    ? (Map<String, Object>) attrMap : null;

            AIContextVariable fieldVar = ChildInputAIContextBuilder.buildAIContextVariable(
                    fieldName, simpleType, fieldAttributes, 1);
            result.add(fieldVar);
        }

        LOGGER.info("Resolved entity '{}' with {} fields as AIContextVariables", entityName, result.size());
        return result;
    }

    /**
     * Builds identifiedEntities list for enrichment API.
     */
    private static List<Map<String, String>> buildIdentifiedEntities(List<Map<String, Object>> searchResults) {

        List<Map<String, String>> identifiedEntities = new ArrayList<>();
        for (Map<String, Object> entity : searchResults) {

            Map<String, String> identified = new HashMap<>();
            identified.put("entityName", entity.get("entityName") != null ? entity.get("entityName").toString() : "");
            identified.put("ecosystemName", entity.get("ecosystemName") != null ? entity.get("ecosystemName").toString() : "");
            identified.put("domainName", entity.get("domainName") != null ? entity.get("domainName").toString() : "");
            identified.put("catalogId", entity.get("catalogId") != null ? entity.get("catalogId").toString() : "");
            identified.put("domainId", entity.get("domainId") != null ? entity.get("domainId").toString() : "");
            identified.put("ecosystemId", entity.get("ecosystemId") != null ? entity.get("ecosystemId").toString() : "");
            identifiedEntities.add(identified);
        }

        return identifiedEntities;
    }

    /**
     * Finds an entity in the metadata list by entityId (precise) or entityName (fallback).
     */
    private static Map<String, Object> findEntity(String entityId, String entityName,
                                                    List<Map<String, Object>> entityMetaList) {

        if (entityMetaList == null) {

            return null;
        }

        for (Map<String, Object> entity : entityMetaList) {

            if (entityId != null && !entityId.isEmpty()) {

                Object idObj = entity.get("entityId");
                if (idObj != null && entityId.equals(idObj.toString())) {

                    return entity;
                }
            }

            Object nameObj = entity.get("entityName");
            if (nameObj != null && entityName.equalsIgnoreCase(nameObj.toString())) {

                return entity;
            }
        }

        return null;
    }

    /**
     * Merges enriched entity field definitions into workspaceEntitiesMetaData.
     * Converts enriched "fields" JSON string to "fieldsProperties" format.
     */
    @SuppressWarnings("unchecked")
    private static void mergeEnrichedFieldsProperties(List<Map<String, String>> enrichedEntities,
                                                       Map<String, Object> optionsSettings) {

        com.google.gson.Gson gson = new com.google.gson.Gson();

        for (Map<String, String> enriched : enrichedEntities) {

            String fieldsJson = enriched.get("fields");
            if (fieldsJson == null || fieldsJson.isEmpty()) {

                continue;
            }

            List<Map<String, Object>> rawFields = gson.fromJson(fieldsJson, List.class);
            List<Map<String, Object>> fieldsProperties = new ArrayList<>();

            for (Map<String, Object> rawField : rawFields) {

                Map<String, Object> fieldProperty = new HashMap<>();
                fieldProperty.put("fieldName", rawField.get("name"));

                Map<String, Object> fieldDef = new HashMap<>();
                String rawFieldType = rawField.get("fieldType") != null ? rawField.get("fieldType").toString() : null;
                if (rawFieldType != null && !rawFieldType.contains(".")) {

                    fieldDef.put("fieldType", "com.krista.fields." + rawFieldType);
                } else {

                    fieldDef.put("fieldType", rawFieldType);
                }

                if (rawField.containsKey("attributes")) {

                    fieldDef.put("attributes", rawField.get("attributes"));
                }

                fieldProperty.put("field", fieldDef);
                fieldsProperties.add(fieldProperty);
            }

            Object metaObj = optionsSettings.get("workspaceEntitiesMetaData");
            if (metaObj instanceof List<?> metaList) {

                for (Object entityObj : metaList) {

                    if (entityObj instanceof Map<?, ?> entityMap) {

                        String storedName = entityMap.get("entityName") != null
                                ? entityMap.get("entityName").toString() : "";
                        String enrichedName = enriched.get("entityName");

                        if (enrichedName != null && enrichedName.equalsIgnoreCase(storedName)) {

                            ((Map<String, Object>) entityMap).put("fieldsProperties", fieldsProperties);
                            LOGGER.info("Added {} fieldsProperties to entity '{}'",
                                    fieldsProperties.size(), enrichedName);
                            break;
                        }
                    }
                }
            }
        }
    }
}
