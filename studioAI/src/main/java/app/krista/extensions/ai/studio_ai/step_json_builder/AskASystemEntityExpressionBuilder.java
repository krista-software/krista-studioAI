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

import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.EntityMetadataUtils;
import app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.ExpressionFormatUtils;
import app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.ManageInfoUtils;
import com.google.gson.Gson;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.Constants.*;

/**
 * Handles entity resolution, field value expression building, filter building, and clause building
 * for Ask A System entity operations. Extracted from AskASystemEntityBuilder for file size compliance.
 * All methods are package-private static — called by AskASystemEntityBuilder.
 */
final class AskASystemEntityExpressionBuilder {

    private static final Logger LOGGER = LoggerFactory.getLogger(AskASystemEntityExpressionBuilder.class);
    private static final Gson METADATA_GSON = new Gson();
    private static final String SOURCE_TYPE_INVOKER = "invoker";
    private static final String SOURCE_TYPE_CATALOG = "catalog";

    private AskASystemEntityExpressionBuilder() {
    }


    /**
     * Resolves the invoker ID to use for extensionInvoker and attributes.invokerId.
     * Priority: storeInvokerId → definitionSourceId (invoker) → entity direct invokers → metadata JSON.
     */
    @SuppressWarnings("unchecked")
    static String resolveInvokerId(Map<String, Object> estimatedConfig, Map<String, Object> rawEntity) {

        String storeInvokerId = (String) estimatedConfig.get("storeInvokerId");
        if (storeInvokerId != null) {
            LOGGER.info("[ENTITY-RESOLVER] Using storeInvokerId: {}", storeInvokerId);
            return storeInvokerId;
        }

        String definitionSourceId = (String) estimatedConfig.get("definitionSourceId");
        String definitionSourceType = (String) estimatedConfig.get("definitionSourceType");
        if (definitionSourceId != null && SOURCE_TYPE_INVOKER.equals(definitionSourceType)) {
            LOGGER.info("[ENTITY-RESOLVER] Using definitionSourceId (invoker): {}", definitionSourceId);
            return definitionSourceId;
        }

        if (rawEntity != null) {
            List<Map<String, Object>> invokers = (List<Map<String, Object>>) rawEntity.get(INVOKERS);
            if (invokers != null && !invokers.isEmpty()) {
                String invokerId = (String) invokers.get(0).get(INVOKER_ID);
                if (invokerId != null) {
                    LOGGER.info("[ENTITY-RESOLVER] Using first invoker from entity direct list: {}", invokerId);
                    return invokerId;
                }
            }

            String invokerFromMetadata = extractInvokerFromMetadataJson(rawEntity);
            if (invokerFromMetadata != null) {
                LOGGER.info("[ENTITY-RESOLVER] Using invoker from metadata JSON: {}", invokerFromMetadata);
                return invokerFromMetadata;
            }
        }

        String entityName = (String) estimatedConfig.get("entityName");
        LOGGER.warn("[ENTITY-RESOLVER] No invoker found for entity '{}'", entityName);
        return null;
    }

    /**
     * Extracts an invoker ID from the entity's "metadata" JSON string.
     * Priority: first store source > first invoker from definition sources.
     */
    @SuppressWarnings("unchecked")
    static String extractInvokerFromMetadataJson(Map<String, Object> rawEntity) {

        Object metadataObj = rawEntity.get("metadata");
        if (!(metadataObj instanceof String metadataStr) || metadataStr.isEmpty()) {
            return null;
        }

        try {
            Map<String, Object> metadata = METADATA_GSON.fromJson(metadataStr, Map.class);

            String storeInvoker = extractFirstInvokerIdFromSources(
                    (List<Map<String, Object>>) metadata.get("storeSources"));
            if (storeInvoker != null) {
                LOGGER.info("[ENTITY-RESOLVER] Found store source invoker from metadata: {}", storeInvoker);
                return storeInvoker;
            }

            String defInvoker = extractFirstInvokerIdFromSources(
                    (List<Map<String, Object>>) metadata.get("definitionSources"));
            if (defInvoker != null) {
                LOGGER.info("[ENTITY-RESOLVER] Found definition source invoker from metadata: {}", defInvoker);
                return defInvoker;
            }
        } catch (Exception e) {
            LOGGER.warn("[ENTITY-RESOLVER] Failed to parse metadata JSON: {}", e.getMessage());
        }

        return null;
    }

    /**
     * Extracts the first invoker ID from a list of sources (storeSources or definitionSources).
     */
    @SuppressWarnings("unchecked")
    static String extractFirstInvokerIdFromSources(List<Map<String, Object>> sources) {

        if (sources == null || sources.isEmpty()) return null;

        for (Map<String, Object> source : sources) {
            String type = (String) source.get("type");
            if (SOURCE_TYPE_INVOKER.equals(type)) {
                Map<String, Object> info = (Map<String, Object>) source.get("info");
                if (info != null) {
                    String id = (String) info.get("id");
                    if (id != null) return id;
                }
            }
        }
        return null;
    }

    /**
     * Finds the raw entity data from optionsSettings.
     * Matches by entityId first (exact, unique), then falls back to name + definitionSourceId.
     */
    @SuppressWarnings("unchecked")
    static Map<String, Object> findRawEntity(String entityName, String definitionSourceId,
                                             String definitionSourceType,
                                             Map<String, Object> optionsSettings) {

        if (entityName == null) return null;
        try {
            List<Map<String, Object>> entities = ManageInfoUtils.extractWorkspaceEntitiesMetaData(optionsSettings);
            if (entities == null) return null;

            // Primary: match by entityId from config (passed via estimatedConfig.entityId)
            // This is checked in the calling code — here we do name-based matching as before

            List<Map<String, Object>> nameMatches = new ArrayList<>();
            for (Map<String, Object> entity : entities) {
                String currentName = (String) entity.get(ENTITY_NAME);
                if (entityName.equalsIgnoreCase(currentName)) {
                    nameMatches.add(entity);
                }
            }

            LOGGER.info("[ENTITY-RESOLVER] findRawEntity('{}') found {} name matches", entityName, nameMatches.size());

            if (nameMatches.isEmpty()) return null;
            if (nameMatches.size() == 1) return nameMatches.get(0);

            if (definitionSourceId != null) {
                for (Map<String, Object> entity : nameMatches) {
                    if (entityMatchesDefinitionSource(entity, definitionSourceId, definitionSourceType)) {
                        LOGGER.info("[ENTITY-RESOLVER] findRawEntity('{}') matched by definitionSourceId: {}",
                                entityName, definitionSourceId);
                        return entity;
                    }
                }
                LOGGER.warn("[ENTITY-RESOLVER] findRawEntity('{}') — no entity matched definitionSourceId '{}', falling back to first",
                        entityName, definitionSourceId);
            }

            return nameMatches.get(0);
        } catch (Exception e) {
            LOGGER.warn("[ENTITY-RESOLVER] Could not find raw entity: {}", e.getMessage());
        }
        return null;
    }

    /**
     * Finds the raw entity data by entityId (exact match). Used when entityId is available from CONFIRMED query.
     */
    @SuppressWarnings("unchecked")
    static Map<String, Object> findRawEntityByEntityId(String entityId, Map<String, Object> optionsSettings) {

        if (entityId == null || optionsSettings == null) return null;
        try {
            List<Map<String, Object>> entities = ManageInfoUtils.extractWorkspaceEntitiesMetaData(optionsSettings);
            if (entities == null) return null;

            for (Map<String, Object> entity : entities) {
                if (entityId.equals(entity.get(ENTITY_ID))) {
                    LOGGER.info("[ENTITY-RESOLVER] findRawEntityByEntityId matched: entityId='{}', name='{}'",
                            entityId, entity.get(ENTITY_NAME));
                    return entity;
                }
            }
            LOGGER.warn("[ENTITY-RESOLVER] entityId '{}' not found in workspace entities", entityId);
        } catch (Exception e) {
            LOGGER.warn("[ENTITY-RESOLVER] Could not find raw entity by entityId: {}", e.getMessage());
        }
        return null;
    }

    /**
     * Checks if an entity's catalog/invoker data matches the given definitionSourceId.
     */
    @SuppressWarnings("unchecked")
    static boolean entityMatchesDefinitionSource(Map<String, Object> entity,
                                                 String definitionSourceId,
                                                 String definitionSourceType) {

        if (definitionSourceId == null) return false;

        if (SOURCE_TYPE_CATALOG.equals(definitionSourceType)) {
            String catalogId = (String) entity.get(CATALOG_ID);
            return definitionSourceId.equals(catalogId);
        }

        if (SOURCE_TYPE_INVOKER.equals(definitionSourceType)) {
            List<Map<String, Object>> invokers = (List<Map<String, Object>>) entity.get(INVOKERS);
            if (invokers != null) {
                for (Map<String, Object> inv : invokers) {
                    if (definitionSourceId.equals(inv.get(INVOKER_ID))) {
                        return true;
                    }
                }
            }
            String invokerFromMetadata = extractInvokerFromMetadataJson(entity);
            return definitionSourceId.equals(invokerFromMetadata);
        }

        return false;
    }

    /**
     * Resolves full entity metadata from optionsSettings.
     * Uses entityId for exact match when available, falls back to name + definitionSourceId.
     */
    @SuppressWarnings("unchecked")
    static Map<String, Object> resolveEntityMetadata(String entityName, String definitionSourceId,
                                                     String definitionSourceType,
                                                     Map<String, Object> optionsSettings) {

        return resolveEntityMetadata(entityName, definitionSourceId, definitionSourceType, optionsSettings, null);
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> resolveEntityMetadata(String entityName, String definitionSourceId,
                                                     String definitionSourceType,
                                                     Map<String, Object> optionsSettings,
                                                     String entityId) {

        try {
            String preferredInvokerId = SOURCE_TYPE_INVOKER.equals(definitionSourceType) ? definitionSourceId : null;
            String preferredCatalogId = SOURCE_TYPE_CATALOG.equals(definitionSourceType) ? definitionSourceId : null;

            List<Map<String, Object>> entities = ManageInfoUtils.extractWorkspaceEntitiesMetaData(optionsSettings);
            if (entities == null) return null;

            // Primary: match by entityId (exact, unique)
            if (entityId != null && !entityId.isEmpty()) {
                for (Map<String, Object> entity : entities) {
                    if (entityId.equals(entity.get(ENTITY_ID))) {
                        LOGGER.info("[ENTITY-RESOLVER] resolveEntityMetadata matched by entityId: '{}'", entityId);
                        return EntityMetadataUtils.buildMetadataFromWorkspaceEntitiesMetaData(
                                entity, preferredInvokerId, preferredCatalogId);
                    }
                }
                LOGGER.warn("[ENTITY-RESOLVER] entityId '{}' not found — falling back to name match", entityId);
            }

            // Fallback: name + definitionSourceId matching
            if (entityName == null) return null;

            List<Map<String, Object>> nameMatches = new ArrayList<>();
            for (Map<String, Object> entity : entities) {
                String currentName = (String) entity.get(ENTITY_NAME);
                if (entityName.equalsIgnoreCase(currentName)) {
                    nameMatches.add(entity);
                }
            }

            LOGGER.info("[ENTITY-RESOLVER] resolveEntityMetadata('{}') found {} name matches", entityName, nameMatches.size());

            if (nameMatches.isEmpty()) {
                LOGGER.warn("[ENTITY-RESOLVER] Entity '{}' not found in optionsSettings", entityName);
                return null;
            }

            Map<String, Object> matched = nameMatches.get(0);
            if (nameMatches.size() > 1 && definitionSourceId != null) {
                for (Map<String, Object> entity : nameMatches) {
                    if (entityMatchesDefinitionSource(entity, definitionSourceId, definitionSourceType)) {
                        matched = entity;
                        LOGGER.info("[ENTITY-RESOLVER] resolveEntityMetadata('{}') matched by definitionSourceId: {}",
                                entityName, definitionSourceId);
                        break;
                    }
                }
            }
            return EntityMetadataUtils.buildMetadataFromWorkspaceEntitiesMetaData(
                    matched, preferredInvokerId, preferredCatalogId);
        } catch (Exception e) {
            LOGGER.warn("[ENTITY-RESOLVER] Could not resolve entity metadata: {}", e.getMessage());
        }
        return null;
    }

    /**
     * Builds subFieldValues from fields for entity create.
     */
    @SuppressWarnings("unchecked")
    static Map<String, Object> buildSubFieldValues(Map<String, Object> estimatedConfig,
                                                   List<AIContextVariable> contextVariables,
                                                   Map<String, Object> optionsSettings) {

        Map<String, Object> subFieldValues = new LinkedHashMap<>();

        List<Map<String, Object>> fields = (List<Map<String, Object>>) estimatedConfig.get("fields");
        if (fields == null || fields.isEmpty()) {
            LOGGER.warn("[ENTITY-CREATE] No fields in estimatedConfig");
            return subFieldValues;
        }

        Map<String, List<String>> fieldOptionsMap = new HashMap<>();
        Map<String, String> fieldTypeMap = resolveFieldTypes(estimatedConfig, optionsSettings, fieldOptionsMap);

        for (Map<String, Object> field : fields) {
            String name = (String) field.get("name");
            Object rawValue = field.get("value");
            String value = toCleanString(rawValue);
            String valueType = (String) field.getOrDefault("valueType", "Constant");

            if (name == null) continue;

            String fieldType = (String) field.get("fieldType");
            if (fieldType == null) {
                fieldType = fieldTypeMap.getOrDefault(name, "Text");
            }

            String normalizedType = fieldType.toLowerCase();

            if ("multifield".equals(normalizedType)) {
                buildMultiFieldEntries(subFieldValues, name, rawValue, value, fieldTypeMap);
                continue;
            }

            if ("list".equals(normalizedType)) {
                buildListEntry(subFieldValues, name, rawValue, value, valueType, contextVariables);
                continue;
            }

            // Simple fields
            List<String> fieldOptions = fieldOptionsMap.get(name);
            Map<String, Object> expression = buildSimpleExpression(value, valueType, fieldType, contextVariables, optionsSettings, fieldOptions);
            subFieldValues.put(name, expression);
            LOGGER.debug("[ENTITY-CREATE] SubFieldValue '{}': type='{}', expression='{}', language='{}'",
                    name, fieldType, expression.get("expression"), expression.get("language"));
        }

        return subFieldValues;
    }

    @SuppressWarnings("unchecked")
    private static void buildMultiFieldEntries(Map<String, Object> subFieldValues, String name,
                                               Object rawValue, String value,
                                               Map<String, String> fieldTypeMap) {

        Map<String, Object> parentExpr = new LinkedHashMap<>();
        parentExpr.put("expression", "");
        parentExpr.put("yieldValue", "Map<Text, ?>");
        parentExpr.put("language", "Constant");
        parentExpr.put("consumedVariables", new ArrayList<>());
        subFieldValues.put(name, parentExpr);

        if (rawValue == null) return;

        try {
            Map<String, Object> subFields;
            if (rawValue instanceof Map) {
                subFields = (Map<String, Object>) rawValue;
            } else {
                subFields = new Gson().fromJson(value, Map.class);
            }
            if (subFields != null) {
                for (Map.Entry<String, Object> sub : subFields.entrySet()) {
                    String subName = sub.getKey();
                    String subValue = toCleanString(sub.getValue());
                    String subFieldType = fieldTypeMap.getOrDefault(name + "." + subName, "Text");
                    Map<String, Object> subExpr = new LinkedHashMap<>();
                    subExpr.put("expression", subValue);
                    subExpr.put("yieldValue", getYieldValueForFieldType(subFieldType));
                    subExpr.put("language", getLanguageForFieldType(subFieldType));
                    subExpr.put("consumedVariables", new ArrayList<>());
                    subFieldValues.put(name + "." + subName, subExpr);
                    LOGGER.debug("[ENTITY-CREATE] MultiField subfield '{}.{}': expression='{}'", name, subName, subValue);
                }
            }
        } catch (Exception e) {
            LOGGER.warn("[ENTITY-CREATE] Failed to parse MultiField value for '{}': {}", name, e.getMessage());
        }
    }

    private static void buildListEntry(Map<String, Object> subFieldValues, String name,
                                       Object rawValue, String value, String valueType,
                                       List<AIContextVariable> contextVariables) {

        Map<String, Object> expression = new LinkedHashMap<>();
        if ("Variable".equalsIgnoreCase(valueType)) {
            String resolvedName = ManageInfoUtils.resolveFullVariablePath(value, contextVariables);
            String scopeExpression = ManageInfoUtils.getScopeVariable(resolvedName, contextVariables);
            expression.put("expression", scopeExpression);
            expression.put("language", "Variable");
        } else {
            String listFormatted = ExpressionFormatUtils.formatListExpression(rawValue);
            expression.put("expression", listFormatted);
            expression.put("language", "Constant");
        }
        expression.put("yieldValue", "?[]");
        expression.put("consumedVariables", new ArrayList<>());
        subFieldValues.put(name, expression);
        LOGGER.debug("[ENTITY-CREATE] List field '{}': expression='{}'", name, expression.get("expression"));
    }

    private static Map<String, Object> buildSimpleExpression(String value, String valueType, String fieldType,
                                                               List<AIContextVariable> contextVariables,
                                                               Map<String, Object> optionsSettings,
                                                               List<String> fieldOptions) {

        Map<String, Object> expression = new LinkedHashMap<>();

        if ("Variable".equalsIgnoreCase(valueType)) {
            String resolvedName = ManageInfoUtils.resolveFullVariablePath(value, contextVariables);
            String scopeExpression = ManageInfoUtils.getScopeVariable(resolvedName, contextVariables);
            expression.put("expression", scopeExpression);
            expression.put("yieldValue", getYieldValueForFieldType(fieldType));
            expression.put("language", "Variable");
            expression.put("consumedVariables", new ArrayList<>());
        } else {
            String formattedValue = formatValueForFieldType(value, fieldType, optionsSettings, fieldOptions);
            expression.put("expression", formattedValue);
            expression.put("yieldValue", getYieldValueForFieldType(fieldType));
            expression.put("language", getLanguageForFieldType(fieldType));
            expression.put("consumedVariables", new ArrayList<>());
        }

        return expression;
    }

    /**
     * Resolves field name → fieldType map from entity metadata in optionsSettings.
     * Also populates fieldOptionsMap with PickOne/PickList options if available.
     */
    @SuppressWarnings("unchecked")
    static Map<String, String> resolveFieldTypes(Map<String, Object> estimatedConfig,
                                                 Map<String, Object> optionsSettings) {

        return resolveFieldTypes(estimatedConfig, optionsSettings, null);
    }

    @SuppressWarnings("unchecked")
    static Map<String, String> resolveFieldTypes(Map<String, Object> estimatedConfig,
                                                 Map<String, Object> optionsSettings,
                                                 Map<String, List<String>> fieldOptionsMap) {

        Map<String, String> fieldTypeMap = new HashMap<>();
        try {
            String entityName = (String) estimatedConfig.get("entityName");
            String entityId = (String) estimatedConfig.get("entityId");
            String definitionSourceId = (String) estimatedConfig.get("definitionSourceId");
            String definitionSourceType = (String) estimatedConfig.get("definitionSourceType");

            Map<String, Object> metadata = resolveEntityMetadata(
                    entityName, definitionSourceId, definitionSourceType, optionsSettings, entityId);

            if (metadata != null) {
                List<Map<String, Object>> metadataFields = (List<Map<String, Object>>) metadata.get("fields");
                if (metadataFields != null) {
                    for (Map<String, Object> f : metadataFields) {
                        String name = (String) f.get("name");
                        String type = (String) f.get("fieldType");
                        if (name != null && type != null) {
                            fieldTypeMap.put(name, type);
                        }
                        // Extract options for PickOne/PickList/Checkboxes
                        if (fieldOptionsMap != null && name != null) {
                            Object opts = f.get("options");
                            if (opts instanceof List) {
                                fieldOptionsMap.put(name, (List<String>) opts);
                            }
                        }
                    }
                }
            }
        } catch (Exception e) {
            LOGGER.warn("[ENTITY-RESOLVER] Could not resolve field types: {}", e.getMessage());
        }
        return fieldTypeMap;
    }


    /**
     * Builds filters from estimatedConfig for entity search.
     */
    @SuppressWarnings("unchecked")
    static List<Map<String, Object>> buildFilters(Map<String, Object> estimatedConfig, List<AIContextVariable> contextVariables, Map<String, String> fieldTypeMap, Map<String, Object> optionsSettings) {

        List<Map<String, Object>> filtersList = new ArrayList<>();
        List<Map<String, Object>> filters = (List<Map<String, Object>>) estimatedConfig.get("filters");
        if (filters == null || filters.isEmpty()) {
            LOGGER.info("[ENTITY-SEARCH] No filters in estimatedConfig");
            return filtersList;
        }

        for (Map<String, Object> filter : filters) {
            Map<String, Object> filterEntry = new LinkedHashMap<>();
            filterEntry.put("fieldName", filter.get("fieldName"));
            filterEntry.put("operator", filter.getOrDefault("operator", "equals"));
            if (filter.containsKey("value") && filter.get("value") != null) {
                String fieldName = (String) filter.get("fieldName");
                String fieldType = fieldTypeMap.getOrDefault(fieldName, "Text");
                String valueType = (String) filter.getOrDefault("valueType", "Constant");
                Object value = filter.get("value");
                Map<String, Object> expression = new LinkedHashMap<>();
                if ("Variable".equalsIgnoreCase(valueType) && value instanceof String) {
                    String resolvedName = ManageInfoUtils.resolveFullVariablePath((String) value, contextVariables);
                    String scopeExpression = ManageInfoUtils.getScopeVariable(resolvedName, contextVariables);
                    expression.put("expression", scopeExpression);
                    expression.put("yieldValue", getYieldValueForFieldType(fieldType));
                    expression.put("language", "Variable");
                    expression.put("consumedVariables", new ArrayList<>());
                } else {
                    String formattedValue = formatValueForFieldType(toCleanString(value), fieldType, optionsSettings);
                    expression.put("expression", formattedValue);
                    expression.put("yieldValue", getYieldValueForFieldType(fieldType));
                    expression.put("language", getLanguageForFieldType(fieldType));
                    expression.put("consumedVariables", new ArrayList<>());
                }
                filterEntry.put("value", expression);
            }
            filtersList.add(filterEntry);
        }
        return filtersList;
    }

    /**
     * Builds orderBy clauses from estimatedConfig for entity search.
     */
    @SuppressWarnings("unchecked")
    static List<Map<String, Object>> buildClauses(Map<String, Object> estimatedConfig) {

        List<Map<String, Object>> clausesList = new ArrayList<>();

        List<Map<String, Object>> orderBy = (List<Map<String, Object>>) estimatedConfig.get("orderBy");
        if (orderBy == null || orderBy.isEmpty()) {
            return clausesList;
        }

        for (Map<String, Object> order : orderBy) {
            String fieldName = (String) order.get("fieldName");
            String direction = (String) order.getOrDefault("direction", "ASC");
            Map<String, Object> clause = new LinkedHashMap<>();
            clause.put("fieldName", fieldName);
            clause.put("operator", "orderby");
            Map<String, Object> expression = new LinkedHashMap<>();
            expression.put("expression", "\"" + direction + "\"");
            expression.put("yieldValue", "Text");
            expression.put("language", "Constant");
            expression.put("consumedVariables", new ArrayList<>());
            clause.put("value", expression);
            clausesList.add(clause);
        }

        LOGGER.info("[ENTITY-SEARCH] Built {} orderBy clauses", clausesList.size());
        return clausesList;
    }


    /**
     * Formats a value based on field type — handles Date→epoch, Phone, Percentage, PickOne, PickList.
     */
    static String formatValueForFieldType(String value, String fieldType, Map<String, Object> optionsSettings) {

        return formatValueForFieldType(value, fieldType, optionsSettings, null);
    }

    static String formatValueForFieldType(String value, String fieldType, Map<String, Object> optionsSettings,
                                          List<String> fieldOptions) {

        if (value == null || value.isEmpty() || fieldType == null) return value;

        List<String> options = fieldOptions != null ? fieldOptions : new ArrayList<>();

        // Normalize: strip "com.krista.fields." prefix if present (metadata uses full qualified names)
        String normalizedType = fieldType.contains(".") ? fieldType.substring(fieldType.lastIndexOf('.') + 1) : fieldType;

        return switch (normalizedType.toLowerCase()) {
            case "date", "datetime", "time" -> {
                String epoch = ExpressionFormatUtils.formatDateTimeExpression(value, fieldType, optionsSettings);
                if (!epoch.isEmpty()) {
                    yield epoch;
                }
                // LLM may have already converted date to epoch despite prompt instructions.
                // For date-only fields, normalize the epoch to UTC midnight to match platform storage.
                if ("date".equalsIgnoreCase(fieldType) && value.matches("\\d{10,13}")) {
                    long epochMs = value.length() <= 10 ? Long.parseLong(value) * 1000 : Long.parseLong(value);
                    java.time.LocalDate dateInUtc = java.time.Instant.ofEpochMilli(epochMs)
                            .atZone(java.time.ZoneOffset.UTC).toLocalDate();
                    yield String.valueOf(dateInUtc.atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli());
                }
                yield value;
            }
            case "daterange", "datetimerange" -> ExpressionFormatUtils.formatDateRangeExpression(value, optionsSettings);
            case "currency" -> stripCurrencyFormatting(value);
            case "phone" -> ExpressionFormatUtils.formatPhoneExpression(value);
            case "pickone" -> ExpressionFormatUtils.formatPickOneExpression(value, options);
            case "picklist", "checkboxes" -> ExpressionFormatUtils.formatPickListExpression(value, options);
            default -> value;
        };
    }

    static String getYieldValueForFieldType(String fieldType) {

        if (fieldType == null) return "Text";
        // Use YIELD_MAP — try as-is first, then extract simple name from "com.krista.fields.X" prefix
        String mapped = app.krista.extensions.ai.studio_ai.constants.KristaFieldTypeMap.YIELD_MAP.get(fieldType);
        if (mapped == null && fieldType.contains(".")) {
            String simpleName = fieldType.substring(fieldType.lastIndexOf('.') + 1);
            mapped = app.krista.extensions.ai.studio_ai.constants.KristaFieldTypeMap.YIELD_MAP.get(simpleName);
        }
        return mapped != null ? mapped : "Text";
    }

    static String getLanguageForFieldType(String fieldType) {

        if (fieldType == null) return "RichText";
        String normalizedType = fieldType.contains(".") ? fieldType.substring(fieldType.lastIndexOf('.') + 1) : fieldType;
        return switch (normalizedType.toLowerCase()) {
            case "text", "paragraph", "richtext", "label", "person", "email", "propernoun", "identifier", "street", "city", "state", "postalcode", "country" -> "RichText";
            default -> "Constant";
        };
    }


    /**
     * Strips currency symbols, commas, and whitespace from a currency value.
     * LLM may output "INR 75,000" or "$1,234.56" — platform expects plain number like "75000".
     */
    private static String stripCurrencyFormatting(String value) {

        if (value == null || value.isEmpty()) return value;
        // Remove currency symbols, letters, commas, spaces — keep digits, dots, minus
        String stripped = value.replaceAll("[^\\d.\\-]", "");
        if (stripped.isEmpty()) return value;
        return stripped;
    }

    static String getStringOrDefault(Map<String, Object> map, String key, String defaultValue) {

        Object value = map.get(key);
        return value != null ? value.toString() : defaultValue;
    }

    static boolean getBooleanOrDefault(Map<String, Object> map, String key, boolean defaultValue) {

        Object value = map.get(key);
        if (value instanceof Boolean) return (Boolean) value;
        if (value instanceof String) return Boolean.parseBoolean((String) value);
        return defaultValue;
    }

    static int getIntOrDefault(Map<String, Object> map, String key, int defaultValue) {

        Object value = map.get(key);
        if (value instanceof Number) return ((Number) value).intValue();
        if (value instanceof String) {
            try {
                return Integer.parseInt((String) value);
            } catch (NumberFormatException e) {
                return defaultValue;
            }
        }
        return defaultValue;
    }

    /**
     * Converts a value to a clean string, handling Gson's Double conversion for integers.
     */
    static String toCleanString(Object value) {

        if (value == null) return "";
        if (value instanceof Double d) {
            if (d == Math.floor(d) && !Double.isInfinite(d)) {
                return String.valueOf(d.longValue());
            }
        }
        if (value instanceof Number n) {
            double d = n.doubleValue();
            if (d == Math.floor(d) && !Double.isInfinite(d)) {
                return String.valueOf(n.longValue());
            }
        }
        return value.toString();
    }
}
