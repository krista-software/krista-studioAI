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

import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;


/**
 * Builds subFieldValues for Entity infoItems.
 * Handles expression generation for different field types within entities.
 */
public class EntitySubFieldValueBuilder {

    private static final Logger LOGGER = LoggerFactory.getLogger(EntitySubFieldValueBuilder.class);

    private final DateTimeConverter dateTimeConverter = new DateTimeConverter();
    private final FieldValueExtractor fieldValueExtractor = new FieldValueExtractor();
    private ComplexFieldProcessor complexFieldProcessor;
    private EntityFieldExpressionBuilder expressionBuilder;

    /**
     * Set the timezone for date/time parsing.
     */
    public void setZoneId(ZoneId zoneId) {
        dateTimeConverter.setZoneId(zoneId);
    }

    // Separate cache for KSDK subFields (not cleared by LLM extraction)
    private final Map<String, List<Map<String, Object>>> ksdkSubFieldsCache = new HashMap<>();

    // Separate cache for entity field options (PickOne, PickList, Checkboxes)
    private final Map<String, List<String>> fieldOptionsCache = new HashMap<>();

    // Field values map extracted from LLM response (cleared for each buildSubFieldValues call)
    private Map<String, Map<String, String>> fieldValuesMap = new HashMap<>();

    /**
     * Builds subFieldValues for entity infoItem.
     * For Add operations: includes all entity fields (with or without values)
     * For Update operations: includes only fields that are being updated
     */
    @SuppressWarnings("unchecked")
    public void buildSubFieldValues(ObjectNode jsonNode, Map<String, Object> infoItem,
                                    Map<String, Object> entityMetadata, String operationType) {
        LOGGER.info("========== START buildSubFieldValues ==========");
        LOGGER.info("Operation Type: {}", operationType);
        LOGGER.info("InfoItem keys: {}", infoItem != null ? infoItem.keySet() : "null");
        LOGGER.info("Entity metadata keys: {}", entityMetadata != null ? entityMetadata.keySet() : "null");

        ObjectNode subFieldValues = jsonNode.putObject("subFieldValues");

        if ("Delete".equals(operationType)) {
            LOGGER.info("Delete operation - skipping subFieldValues generation");
            LOGGER.info("========== END buildSubFieldValues ==========");
            return;
        }

        List<Map<String, Object>> entityFields = (List<Map<String, Object>>) entityMetadata.get("fields");
        if (entityFields == null || entityFields.isEmpty()) {
            LOGGER.warn("No fields found in entity metadata");
            LOGGER.info("========== END buildSubFieldValues ==========");
            return;
        }

        LOGGER.info("Entity has {} fields", entityFields.size());
        LOGGER.debug("Entity field names: {}", entityFields.stream()
                .map(f -> f.get("name"))
                .collect(java.util.stream.Collectors.toList()));

        // Clear caches for fresh processing
        ksdkSubFieldsCache.clear();
        fieldOptionsCache.clear();
        innerFieldTypeCache.clear();
        fieldValuesMap.clear();

        // NOTE: EntityFieldExpressionBuilder initialization moved to AFTER field extraction
        // to ensure it gets the populated fieldValuesMap (see line ~110)

        // Initialize ComplexFieldProcessor with context
        // Use wrapper method that matches SubFieldValueBuilder interface (4 params without fieldName)
        ComplexFieldProcessor.ProcessorContext context = new ComplexFieldProcessor.ProcessorContext(
                ksdkSubFieldsCache,
                fieldOptionsCache,
                fieldValuesMap,
                dateTimeConverter,
                this::buildSingleSubFieldValueWrapper
        );
        complexFieldProcessor = new ComplexFieldProcessor(context);

        // STEP 1: Pre-populate KSDK cache with subFields from entity metadata
        populateKsdkSubFieldsCache(entityFields);

        // STEP 2: Extract field values from LLM response (populates innerFieldTypeCache)
        FieldValueExtractor.ExtractionResult extractionResult = fieldValueExtractor.extractFieldValuesFromLLM(infoItem);
        fieldValuesMap = extractionResult.fieldValuesMap;
        innerFieldTypeCache.putAll(extractionResult.innerFieldTypeCache);
        LOGGER.info("Extracted {} field values from LLM", fieldValuesMap.size());

        fieldValuesMap = normalizeFieldNames(fieldValuesMap, entityFields);
        LOGGER.info("After normalization: {} field values", fieldValuesMap.size());

        // CRITICAL: Initialize EntityFieldExpressionBuilder AFTER field extraction and normalization
        // so it gets the populated fieldValuesMap with innerFieldType data
        expressionBuilder = new EntityFieldExpressionBuilder(dateTimeConverter, fieldValuesMap, innerFieldTypeCache);
        LOGGER.info("Initialized EntityFieldExpressionBuilder with {} field values and {} innerFieldType entries",
                fieldValuesMap.size(), innerFieldTypeCache.size());

        boolean isUpdateOperation = "Update".equals(operationType);
        LOGGER.info("Is Update Operation: {}", isUpdateOperation);

        int processedCount = 0;
        int skippedCount = 0;
        int complexFieldCount = 0;
        int simpleFieldCount = 0;

        for (Map<String, Object> entityField : entityFields) {
            String fieldName = (String) entityField.get("name");
            String fieldType = (String) entityField.get("fieldType");

            if (fieldName == null || fieldType == null) {
                LOGGER.warn("Skipping field with null name or type: {}", entityField);
                skippedCount++;
                continue;
            }

            LOGGER.debug("---------- Processing field: '{}' (type: {}) ----------", fieldName, fieldType);

            Map<String, String> fieldValueData = fieldValuesMap.get(fieldName);
            LOGGER.debug("Field value data present: {}", fieldValueData != null);

            LOGGER.info("Processing entity field '{}' (type: {}), has value data: {}",
                    fieldName, fieldType, fieldValueData != null);
            if (fieldValueData != null) {
                LOGGER.info("  Field value data: fieldValue='{}', fieldValueType='{}'",
                        fieldValueData.get("fieldValue"), fieldValueData.get("fieldValueType"));
            }

            if (isUpdateOperation && fieldValueData == null) {
                LOGGER.debug("Skipping field '{}' for Update - not in innerFieldType", fieldName);
                skippedCount++;
                continue;
            }

            // CRITICAL: Check if this is a complex field type that needs special handling
            if (ComplexFieldMetadata.isComplexFieldType(fieldType)) {
                complexFieldCount++;
                LOGGER.info("COMPLEX FIELD DETECTED: '{}' (type: {})", fieldName, fieldType);

                // Get innerFieldType structure from cache (uses priority: LLM > KSDK > Built-in)
                List<Map<String, Object>> innerFields = getInnerFieldsFromCache(fieldName, fieldType);

                if (innerFields != null && !innerFields.isEmpty()) {
                    LOGGER.info("✓ Complex field '{}' has {} subfields - using complex field logic",
                            fieldName, innerFields.size());
                    LOGGER.debug("Subfield names: {}", innerFields.stream()
                            .map(f -> f.get("name"))
                            .collect(java.util.stream.Collectors.toList()));

                    // Get options from cache for this field
                    List<String> fieldOptions = fieldOptionsCache.get(fieldName);
                    complexFieldProcessor.processComplexField(subFieldValues, fieldName, fieldType, innerFields, fieldOptions);
                    processedCount++;
                } else {
                    LOGGER.warn("✗ Complex field '{}' (type: {}) has no subfields - FALLBACK to simple field logic",
                            fieldName, fieldType);
                    // Fallback to simple field processing
                    List<String> fieldOptions = fieldOptionsCache.get(fieldName);
                    if (fieldOptions == null) {
                        @SuppressWarnings("unchecked")
                        List<String> opts = (List<String>) entityField.get("options");
                        fieldOptions = opts;
                    }
                    ObjectNode subFieldValue = subFieldValues.putObject(fieldName);
                    expressionBuilder.buildSingleSubFieldValue(subFieldValue, fieldName, fieldType, fieldValueData, fieldOptions);
                    processedCount++;
                }
            } else {
                simpleFieldCount++;
                LOGGER.debug("Simple field: '{}' (type: {}) - using EXISTING simple field logic", fieldName, fieldType);
                // Simple field - use existing logic (NO CHANGE)
                @SuppressWarnings("unchecked")
                List<String> fieldOptions = (List<String>) entityField.get("options");
                ObjectNode subFieldValue = subFieldValues.putObject(fieldName);
                expressionBuilder.buildSingleSubFieldValue(subFieldValue, fieldName, fieldType, fieldValueData, fieldOptions);
                processedCount++;
            }
        }

        LOGGER.info("========== SUMMARY ==========");
        LOGGER.info("Total fields: {}", entityFields.size());
        LOGGER.info("Processed: {}", processedCount);
        LOGGER.info("Skipped: {}", skippedCount);
        LOGGER.info("Complex fields: {}", complexFieldCount);
        LOGGER.info("Simple fields: {}", simpleFieldCount);
        LOGGER.info("========== END buildSubFieldValues ==========");
    }

    /**
     * Wrapper method for ComplexFieldProcessor that matches SubFieldValueBuilder interface.
     * Delegates to EntityFieldExpressionBuilder.
     * This method doesn't have access to fieldName, so List fields won't get innerFieldType handling.
     * This is acceptable because ComplexFieldProcessor handles complex fields (Address, DateRange, MultiField)
     * which don't need List innerFieldType logic.
     */
    private void buildSingleSubFieldValueWrapper(ObjectNode subFieldValue, String fieldType,
                                                  Map<String, String> fieldValueData, List<String> fieldOptions) {
        // Delegate to EntityFieldExpressionBuilder with null fieldName (ComplexFieldProcessor doesn't provide it)
        expressionBuilder.buildSingleSubFieldValue(subFieldValue, null, fieldType, fieldValueData, fieldOptions);
    }

    private Map<String, Map<String, String>> normalizeFieldNames(Map<String, Map<String, String>> fieldValuesMap,
                                                                 List<Map<String, Object>> entityFields) {
        LOGGER.debug("Normalizing field names...");
        try {
            Map<String, String> canonicalMap = new HashMap<>();
            for (Map<String, Object> ef : entityFields) {
                String n = (String) ef.get("name");
                if (n != null) canonicalMap.put(n.toLowerCase(), n);
            }
            LOGGER.debug("Canonical field names: {}", canonicalMap.values());

            Map<String, Map<String, String>> normalized = new LinkedHashMap<>();
            for (Map.Entry<String, Map<String, String>> e : fieldValuesMap.entrySet()) {
                String key = e.getKey();
                String canonical = key != null ? canonicalMap.getOrDefault(key.toLowerCase(), key) : key;
                if (!normalized.containsKey(canonical)) {
                    normalized.put(canonical, e.getValue());
                    if (!key.equals(canonical)) {
                        LOGGER.debug("Normalized '{}' → '{}'", key, canonical);
                    }
                }
            }
            LOGGER.debug("Normalization complete: {} → {} fields", fieldValuesMap.size(), normalized.size());
            return normalized;
        } catch (Exception e) {
            LOGGER.error("Field name normalization failed: {}", e.getMessage(), e);
            return fieldValuesMap;
        }
    }

    /**
     * Stores structured innerFieldType data for complex fields from LLM response.
     * Key: field name, Value: List of subfield definitions from LLM
     * NOTE: This cache is cleared in buildSubFieldValues, not here, to preserve KSDK data
     */
    private Map<String, List<Map<String, Object>>> innerFieldTypeCache = new HashMap<>();

    /**
     * Populates the KSDK subFields cache from entity metadata.
     * Also caches field options for PickOne/PickList/Checkboxes fields.
     */
    @SuppressWarnings("unchecked")
    private void populateKsdkSubFieldsCache(List<Map<String, Object>> entityFields) {
        for (Map<String, Object> field : entityFields) {
            String fieldName = (String) field.get("name");
            String fieldType = (String) field.get("fieldType");

            if (fieldName == null || fieldType == null) continue;

            // Cache options for PickOne/PickList/Checkboxes
            // EntityService puts options directly in the field map (not in attributeValues)
            Object optionsObj = field.get("options");
            if (optionsObj instanceof List) {
                fieldOptionsCache.put(fieldName, (List<String>) optionsObj);
                LOGGER.info("  ✅ Cached options for '{}': {}", fieldName, optionsObj);
            }

            String simpleType = FieldTypeUtils.extractSimpleFieldType(fieldType);

            if (ComplexFieldMetadata.isComplexFieldType(fieldType)) {
                LOGGER.debug("Processing complex field for KSDK cache: {} (type: {})", fieldName, simpleType);

                // Try to get subFields from KSDK metadata
                Object subFieldsObj = field.get("subFields");
                if (subFieldsObj == null) subFieldsObj = field.get("fields");
                if (subFieldsObj == null) subFieldsObj = field.get("innerFields");

                if (subFieldsObj instanceof List) {
                    List<Map<String, Object>> subFieldsList = (List<Map<String, Object>>) subFieldsObj;
                    ksdkSubFieldsCache.put(fieldName, subFieldsList);
                    LOGGER.info("  ✅ KSDK subFields cached for '{}': {} subfields", fieldName, subFieldsList.size());

                    // Recursively cache nested complex fields
                    for (Map<String, Object> subField : subFieldsList) {
                        String subFieldName = (String) subField.get("name");
                        String subFieldType = (String) subField.get("fieldType");
                        if (subFieldName != null && ComplexFieldMetadata.isComplexFieldType(subFieldType)) {
                            // Check for nested subFields
                            Object nestedSubFields = subField.get("subFields");
                            if (nestedSubFields == null) {
                                // For nested MultiField, check attributeValues.fields
                                Object subFieldAttrValues = subField.get("attributeValues");
                                if (subFieldAttrValues instanceof Map) {
                                    nestedSubFields = ((Map<String, Object>) subFieldAttrValues).get("fields");
                                }
                            }
                            if (nestedSubFields instanceof List) {
                                String nestedKey = fieldName + "." + subFieldName;
                                ksdkSubFieldsCache.put(nestedKey, (List<Map<String, Object>>) nestedSubFields);
                                LOGGER.info("  ✅ KSDK nested subFields cached for '{}': {} subfields",
                                        nestedKey, ((List<?>) nestedSubFields).size());
                            }
                        }
                    }
                } else {
                    // Use built-in subfield definitions for known complex types
                    List<Map<String, Object>> builtinSubFields = ComplexFieldMetadata.getBuiltInSubFields(fieldType);
                    if (builtinSubFields != null) {
                        ksdkSubFieldsCache.put(fieldName, builtinSubFields);
                        LOGGER.info("  ✅ Built-in subFields used for '{}' ({}): {} subfields",
                                fieldName, simpleType, builtinSubFields.size());
                    } else {
                        LOGGER.warn("  ⚠️ No subFields available for '{}' ({})", fieldName, simpleType);
                    }
                }
            }
        }
    }

    /**
     * Retrieves the cached innerFieldType structure for a complex field.
     * Priority: 1) LLM innerFieldType cache, 2) KSDK subFields cache, 3) Built-in definitions
     *
     * @param fieldName The field name to look up
     * @param fieldType The field type (used for built-in fallback)
     * @return List of subfield definitions, or null if not found
     */
    /**
     * Gets innerFields from cache with proper priority and merging logic.
     * For built-in complex types (Location, Address, DateRange, DateTimeRange):
     *   - Merges LLM values with built-in structure to ensure all subfields are present
     * For other types (MultiField, List, Entity):
     *   - Uses standard priority: LLM > KSDK > Built-in
     *
     * @param fieldName The field name to look up
     * @param fieldType The field type (used for built-in fallback)
     * @return List of subfield definitions, or null if not found
     */
    private List<Map<String, Object>> getInnerFieldsFromCache(String fieldName, String fieldType) {
        String simpleType = FieldTypeUtils.extractSimpleFieldType(fieldType);

        // SPECIAL HANDLING: For built-in complex types, merge LLM values with built-in structure
        // This ensures all required/optional subfields are present even if LLM only returns some
        if (isBuiltInComplexType(simpleType)) {
            List<Map<String, Object>> builtinSubFields = ComplexFieldMetadata.getBuiltInSubFields(fieldType);
            List<Map<String, Object>> llmInnerFields = innerFieldTypeCache.get(fieldName);

            if (builtinSubFields != null) {
                if (llmInnerFields != null && !llmInnerFields.isEmpty()) {
                    // Merge: built-in structure + LLM values
                    List<Map<String, Object>> merged = mergeBuiltInWithLLMValues(builtinSubFields, llmInnerFields);
                    LOGGER.info("Merged built-in subFields with LLM values for '{}' ({}): {} subfields (LLM had {})",
                            fieldName, simpleType, merged.size(), llmInnerFields.size());
                    return merged;
                } else {
                    // No LLM values, use built-in structure only
                    LOGGER.debug("Using built-in subFields for '{}' ({}): {} subfields (no LLM values)",
                            fieldName, simpleType, builtinSubFields.size());
                    return builtinSubFields;
                }
            }
        }

        // STANDARD PRIORITY: For non-built-in types (MultiField, List, Entity, custom types)
        // Priority 1: LLM innerFieldType (has actual values from user query)
        List<Map<String, Object>> llmInnerFields = innerFieldTypeCache.get(fieldName);
        if (llmInnerFields != null && !llmInnerFields.isEmpty()) {
            LOGGER.debug("Using LLM innerFieldType for '{}': {} subfields", fieldName, llmInnerFields.size());
            return llmInnerFields;
        }

        // Priority 2: KSDK subFields (has correct field structure)
        List<Map<String, Object>> ksdkSubFields = ksdkSubFieldsCache.get(fieldName);
        if (ksdkSubFields != null && !ksdkSubFields.isEmpty()) {
            LOGGER.debug("Using KSDK subFields for '{}': {} subfields", fieldName, ksdkSubFields.size());
            return ksdkSubFields;
        }

        // Priority 3: Built-in definitions for known complex types
        List<Map<String, Object>> builtinSubFields = ComplexFieldMetadata.getBuiltInSubFields(fieldType);
        if (builtinSubFields != null) {
            LOGGER.debug("Using built-in subFields for '{}' ({}): {} subfields",
                    fieldName, simpleType, builtinSubFields.size());
            return builtinSubFields;
        }

        LOGGER.warn("No subFields found for '{}' ({})", fieldName, fieldType);
        return null;
    }

    /**
     * Checks if the field type is a built-in complex type that needs merging.
     * Built-in types: Location, Address, DateRange, DateTimeRange
     *
     * @param simpleFieldType The simple field type (e.g., "Location", "Address")
     * @return true if it's a built-in complex type
     */
    private boolean isBuiltInComplexType(String simpleFieldType) {
        return "Location".equals(simpleFieldType) ||
               "Address".equals(simpleFieldType) ||
               "DateRange".equals(simpleFieldType) ||
               "DateTimeRange".equals(simpleFieldType);
    }

    /**
     * Merges built-in subfield structure with LLM-provided values.
     * For each built-in subfield, checks if LLM provided a value and includes it.
     * This ensures all required/optional subfields are present in the final structure.
     *
     * @param builtinSubFields The complete built-in subfield structure
     * @param llmInnerFields The LLM-provided subfields with values
     * @return Merged list with all built-in subfields + LLM values where available
     */
    private List<Map<String, Object>> mergeBuiltInWithLLMValues(
            List<Map<String, Object>> builtinSubFields,
            List<Map<String, Object>> llmInnerFields) {

        // Create a map of LLM values by subfield name for quick lookup
        Map<String, Map<String, Object>> llmValuesByName = new HashMap<>();
        for (Map<String, Object> llmField : llmInnerFields) {
            String name = (String) llmField.get("name");
            if (name != null) {
                // Normalize name to lowercase for case-insensitive matching
                llmValuesByName.put(name.toLowerCase(), llmField);
            }
        }

        // Build merged list: all built-in subfields + LLM values where available
        List<Map<String, Object>> merged = new ArrayList<>();
        for (Map<String, Object> builtinField : builtinSubFields) {
            String builtinName = (String) builtinField.get("name");
            if (builtinName == null) continue;

            // Check if LLM provided a value for this subfield (case-insensitive)
            Map<String, Object> llmField = llmValuesByName.get(builtinName.toLowerCase());

            if (llmField != null) {
                // LLM has a value for this subfield - use LLM's complete data
                merged.add(new HashMap<>(llmField));
                LOGGER.debug("  Merged subfield '{}': using LLM value", builtinName);
            } else {
                // LLM doesn't have a value - use built-in structure only (no value)
                merged.add(new HashMap<>(builtinField));
                LOGGER.debug("  Merged subfield '{}': using built-in structure (no LLM value)", builtinName);
            }
        }

        return merged;
    }

}
