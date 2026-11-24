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

package app.krista.extensions.ai.studio_ai.utils;

import app.krista.ksdk.entities.Entities;
import app.krista.model.entity.EntityAttributeField;
import app.krista.model.entity.EntityDefinition;
import app.krista.model.entity.EntityType;
import app.krista.model.entity.impl.RegistryReferences;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.Constants.*;

/**
 * Formats request input parameters for LLM prompts.
 * Extracts subfields and options from complex field types (MultiField, List, Entity, PickOne, etc.).
 * Handles deeply nested structures recursively.
 */
public class RequestInputParamsFormatter {
    private static final Logger LOGGER = LoggerFactory.getLogger(RequestInputParamsFormatter.class);

    // Fixed subfield structures for standard field types
    private static final Map<String, String> FIXED_SUBFIELDS = Map.of(
            "DateTimeRange", "[{\"name\": \"from\", \"type\": \"DateTime\"},{\"name\": \"to\", \"type\": \"DateTime\"}]",
            "DateRange", "[{\"name\": \"from\", \"type\": \"DateTime\"},{\"name\": \"to\", \"type\": \"DateTime\"}]",
            "Location", "[{\"name\": \"dateTime\", \"type\": \"Number\"},{\"name\": \"latitude\", \"type\": \"Number\"},{\"name\": \"longitude\", \"type\": \"Number\"}]",
            "Address", "[{\"name\": \"street\", \"type\": \"Text\"},{\"name\": \"street2\", \"type\": \"Text\"},{\"name\": \"city\", \"type\": \"Text\"},{\"name\": \"state\", \"type\": \"Text\"},{\"name\": \"country\", \"type\": \"Text\"},{\"name\": \"postalCode\", \"type\": \"Text\"}]"
    );

    private RequestInputParamsFormatter() {
        // Utility class
    }

    /**
     * Formats input parameters for LLM prompts, including subfields for complex types.
     *
     * @param params   Simplified inputs map with {type, name}
     * @param request  Full request object containing inputParameters with complete field structure
     * @param registry Entities registry for fetching entity definitions (optional, can be null)
     * @return JSON-formatted string of input parameters with subfields
     */
    @SuppressWarnings("unchecked")
    public static String formatInputParams(Map<String, Map<String, String>> params, Map<String, Object> request, Entities registry) {
        if (params == null || params.isEmpty()) {
            return "[]";
        }

        StringBuilder result = new StringBuilder("[");
        boolean first = true;

        for (Map<String, String> param : params.values()) {
            String paramName = param.get("name");
            String paramType = param.get("type");

            if (paramName == null || paramType == null) {
                LOGGER.warn("Skipping parameter with null name or type: name='{}', type='{}'", paramName, paramType);
                continue;
            }

            if (!first) {
                result.append(",");
            }
            first = false;

            LOGGER.debug("Processing param: name='{}', type='{}'", paramName, paramType);

            // Simplify type by removing package prefix
            String simplifiedType = simplifyFieldType(paramType);

            result.append("{\"name\": \"").append(paramName).append("\", \"type\": \"").append(simplifiedType).append("\"");

            // Extract subfields/options for complex types
            if (request != null) {
                List<Map<String, Object>> inputParameters = (List<Map<String, Object>>) request.get("inputParameters");
                if (inputParameters != null && !inputParameters.isEmpty()) {
                    Map<String, Object> extracted = extractSubfieldsAndOptions(paramName, paramType, inputParameters, registry);
                    if (extracted != null) {
                        if (extracted.containsKey("subfields")) {
                            result.append(", \"subfields\": ").append(extracted.get("subfields"));
                        }
                        if (extracted.containsKey("options")) {
                            result.append(", \"options\": ").append(extracted.get("options"));
                        }
                    }
                }
            }

            result.append("}");
        }

        result.append("]");
        String finalResult = result.toString();
        return finalResult;
    }

    /**
     * Simplifies field type by removing package prefix.
     * Example: com.krista.fields.MultiField → MultiField
     */
    private static String simplifyFieldType(String fieldType) {
        if (fieldType == null || fieldType.isEmpty()) {
            return fieldType;
        }
        int lastDotIndex = fieldType.lastIndexOf('.');
        return (lastDotIndex >= 0) ? fieldType.substring(lastDotIndex + 1) : fieldType;
    }

    /**
     * Extracts subfields and options from the full inputParameters array.
     */
    @SuppressWarnings("unchecked")
    private static Map<String, Object> extractSubfieldsAndOptions(String paramName, String paramType, List<Map<String, Object>> inputParameters, app.krista.ksdk.entities.Entities registry) {
        try {
            for (Map<String, Object> inputParam : inputParameters) {
                String name = (String) inputParam.get("name");
                if (paramName.equals(name)) {
                    Map<String, Object> field = (Map<String, Object>) inputParam.get("field");
                    if (field != null) {
                        Map<String, Object> attributes = (Map<String, Object>) field.get("attributes");
                        if (attributes != null) {
                            return FieldExtractor.extractFromAttributes(paramType, attributes, field, registry);
                        }
                    }
                    return null;
                }
            }
        } catch (Exception e) {
            LOGGER.warn("Error extracting subfields/options for param '{}': {}", paramName, e.getMessage());
        }
        return null;
    }

    /**
     * Inner class for extracting field information (subfields, options) from attributes.
     */
    private static class FieldExtractor {

        /**
         * Extracts subfields and options based on field type.
         */
        @SuppressWarnings("unchecked")
        static Map<String, Object> extractFromAttributes(String paramType, Map<String, Object> attributes, Map<String, Object> field, app.krista.ksdk.entities.Entities registry) {
            Map<String, Object> result = new HashMap<>();

            try {
                // Handle PickOne/PickList/Checkboxes: Extract options
                if (isSelectionType(paramType)) {
                    String optionsJson = extractOptions(attributes, field);
                    if (optionsJson != null) {
                        result.put("options", optionsJson);
                    }
                    return result.isEmpty() ? null : result;
                }

                // Handle complex types with subfields
                String subfieldsJson = extractSubfields(paramType, attributes, registry);
                if (subfieldsJson != null) {
                    result.put("subfields", subfieldsJson);
                }

                return result.isEmpty() ? null : result;

            } catch (Exception e) {
                LOGGER.warn("Error extracting from attributes for type '{}': {}", paramType, e.getMessage());
                return null;
            }
        }

        /**
         * Case-insensitive check if field type contains a substring.
         */
        private static boolean containsIgnoreCase(String fieldType, String substring) {
            if (fieldType == null || substring == null) {
                return false;
            }
            return fieldType.toLowerCase().contains(substring.toLowerCase());
        }

        /**
         * Checks if field type is a selection type (PickOne, PickList, Checkboxes).
         * Uses case-insensitive matching.
         */
        private static boolean isSelectionType(String paramType) {
            return containsIgnoreCase(paramType, "PickOne") ||
                    containsIgnoreCase(paramType, "PickList") ||
                    containsIgnoreCase(paramType, "Checkboxes");
        }

        /**
         * Checks if field type is a complex type with subfields.
         * Uses case-insensitive matching.
         */
        private static boolean isComplexType(String paramType) {
            return containsIgnoreCase(paramType, "MultiField") ||
                    containsIgnoreCase(paramType, "Entity") ||
                    containsIgnoreCase(paramType, "List") ||
                    containsIgnoreCase(paramType, "Address") ||
                    containsIgnoreCase(paramType, "DateTimeRange") ||
                    containsIgnoreCase(paramType, "DateRange") ||
                    containsIgnoreCase(paramType, "Location");
        }

        /**
         * Extracts subfields based on field type.
         * Uses case-insensitive type matching.
         */
        @SuppressWarnings("unchecked")
        private static String extractSubfields(String paramType, Map<String, Object> attributes, Entities registry) {
            // Entity - fetch from registry
            if (containsIgnoreCase(paramType, "EntityReference")) {
                return extractEntitySubfields(attributes, registry);
            }

            // MultiField
            if (containsIgnoreCase(paramType, "MultiField")) {
                return extractComplexFieldSubfields(attributes);
            }

            // List
            if (containsIgnoreCase(paramType, "List")) {
                return extractListSubfields(attributes);
            }

            // Fixed structure types - check using constant map
            return getFixedSubfields(paramType);
        }

        /**
         * Extracts entity subfields from the Entities registry.
         * Uses entityTypeDomain from attributes to fetch entity definition.
         */
        @SuppressWarnings("unchecked")
        private static String extractEntitySubfields(Map<String, Object> attributes, Entities entitiesRegistry) {
            LOGGER.info("extractEntitySubfields() called - registry available: {}", entitiesRegistry != null);

            if (entitiesRegistry == null) {
                LOGGER.warn("Entity registry not available, skipping entity subfield extraction");
                return null;
            }

            try {
                // Get entityTypeDomain from attributes
                Map<String, Object> entityTypeDomain = (Map<String, Object>) attributes.get("entityTypeDomain");
                LOGGER.info("entityTypeDomain from attributes: {}", entityTypeDomain);

                if (entityTypeDomain == null) {
                    LOGGER.warn("No entityTypeDomain found in attributes");
                    return null;
                }

                // Extract required fields from entityTypeDomain
                String entityId = (String) entityTypeDomain.get(ENTITY_ID);
                String entityName = (String) entityTypeDomain.get("entityName");
                Map<String, Object> registryObj = (Map<String, Object>) entityTypeDomain.get("registry");

                if (entityId == null || entityId.isEmpty()) {
                    LOGGER.debug("No entityId found in entityTypeDomain");
                    return null;
                }

                if (entityName == null || entityName.isEmpty()) {
                    LOGGER.debug("No entityName found in entityTypeDomain");
                    return null;
                }

                if (registryObj == null) {
                    LOGGER.debug("No registry found in entityTypeDomain");
                    return null;
                }

                // Extract ecosystemId and domainId from registry
                String ecosystemId = (String) registryObj.get(ECOSYSTEM_ID);
                String domainId = (String) registryObj.get(DOMAIN_ID);

                if (ecosystemId == null || domainId == null) {
                    LOGGER.debug("Missing ecosystemId or domainId in registry");
                    return null;
                }

                LOGGER.info("Fetching entity definition for entityId: {}, entityName: {}, ecosystemId: {}, domainId: {}",
                        entityId, entityName, ecosystemId, domainId);

                Map<String, String> registry = new HashMap<>();
                registry.put(ECOSYSTEM_ID, ecosystemId);
                registry.put(DOMAIN_ID, domainId);

                // Fetch entity definition from registry
                EntityType entityType = new EntityType(entityName, entityId, RegistryReferences.wrap(registry));
                EntityDefinition entityDefinition = entitiesRegistry.getEntityDefinition(entityType);
                if (entityDefinition == null) {
                    LOGGER.debug("Entity definition not found for entityId: {}", entityId);
                    return null;
                }

                // Extract fieldsProperties from entity definition
                Map<String, EntityAttributeField> fieldsProperties = entityDefinition.getAttributeFields();
                if (fieldsProperties == null || fieldsProperties.isEmpty()) {
                    LOGGER.debug("No fieldsProperties found in entity definition");
                    return null;
                }

                // Build subfields JSON
                StringBuilder subfieldJson = new StringBuilder("[");
                int index = 0;
                for (Map.Entry<String, EntityAttributeField> entry : fieldsProperties.entrySet()) {
                    if (index > 0) subfieldJson.append(",");

                    String fieldName = entry.getKey();
                    EntityAttributeField field = entry.getValue();
                    String fieldType = field.getFieldType();
                    String simplifiedType = simplifyFieldType(fieldType);

                    subfieldJson.append("{\"name\": \"").append(fieldName).append("\", \"type\": \"").append(simplifiedType).append("\"}");
                    index++;
                }
                subfieldJson.append("]");

                LOGGER.info("Extracted entity subfields: {}", subfieldJson);
                return subfieldJson.toString();

            } catch (Exception e) {
                LOGGER.warn("Error extracting entity subfields: {}", e.getMessage());
                return null;
            }
        }

        /**
         * Gets fixed subfields for standard field types (Address, DateTimeRange, Location, etc.).
         * Uses case-insensitive matching to handle variations in field type naming.
         */
        private static String getFixedSubfields(String fieldType) {
            if (fieldType == null) {
                return null;
            }

            String lowerFieldType = fieldType.toLowerCase();
            for (Map.Entry<String, String> entry : FIXED_SUBFIELDS.entrySet()) {
                if (lowerFieldType.contains(entry.getKey().toLowerCase())) {
                    return entry.getValue();
                }
            }
            return null;
        }

        /**
         * Extracts options for PickOne/PickList/Checkboxes fields.
         */
        @SuppressWarnings("unchecked")
        private static String extractOptions(Map<String, Object> attributes, Map<String, Object> field) {
            try {
                // Try attributes.options first, then field.options
                Object optionsObj = attributes.get("options");
                if (optionsObj == null && field != null) {
                    optionsObj = field.get("options");
                }

                if (optionsObj instanceof List) {
                    List<String> options = (List<String>) optionsObj;
                    if (!options.isEmpty()) {
                        StringBuilder optionsJson = new StringBuilder("[");
                        for (int i = 0; i < options.size(); i++) {
                            if (i > 0) optionsJson.append(",");
                            optionsJson.append("\"").append(options.get(i)).append("\"");
                        }
                        optionsJson.append("]");
                        return optionsJson.toString();
                    }
                }
            } catch (Exception e) {
                LOGGER.debug("Could not extract options: {}", e.getMessage());
            }
            return null;
        }

        /**
         * Extracts subfields for MultiField/Entity types (handles nested structures).
         */
        @SuppressWarnings("unchecked")
        private static String extractComplexFieldSubfields(Map<String, Object> attributes) {
            try {
                List<Map<String, Object>> fields = (List<Map<String, Object>>) attributes.get("fields");
                if (fields == null || fields.isEmpty()) {
                    return null;
                }

                return getFieldMetaData(fields);
            } catch (Exception e) {
                LOGGER.debug("Could not extract complex field subfields: {}", e.getMessage());
            }
            return null;
        }

        private static String getFieldMetaData(List<Map<String, Object>> fields) {
            StringBuilder subfieldJson = new StringBuilder("[");
            for (int i = 0; i < fields.size(); i++) {
                if (i > 0) subfieldJson.append(",");

                Map<String, Object> namedField = fields.get(i);
                String fieldName = (String) namedField.get("name");
                String fieldType = (String) namedField.get("fieldType");
                String simplifiedType = simplifyFieldType(fieldType);

                subfieldJson.append("{\"name\": \"").append(fieldName).append("\", \"type\": \"").append(simplifiedType).append("\"");

                // Recursively extract nested subfields and options
                appendNestedData(subfieldJson, namedField, fieldType);

                subfieldJson.append("}");
            }
            subfieldJson.append("]");
            return subfieldJson.toString();
        }

        /**
         * Extracts subfields for List type (handles nested structures).
         */
        @SuppressWarnings("unchecked")
        private static String extractListSubfields(Map<String, Object> attributes) {
            try {
                Map<String, Object> innerField = (Map<String, Object>) attributes.get("field");
                if (innerField == null) {
                    return null;
                }

                String innerFieldType = (String) innerField.get("fieldType");
                if (innerFieldType == null) {
                    return null;
                }

                String simplifiedInnerType = simplifyFieldType(innerFieldType);
                StringBuilder subfieldJson = new StringBuilder("[{\"name\": \"item\", \"type\": \"").append(simplifiedInnerType).append("\"");

                // Recursively extract nested subfields and options
                appendNestedData(subfieldJson, innerField, innerFieldType);

                subfieldJson.append("}]");
                return subfieldJson.toString();
            } catch (Exception e) {
                LOGGER.debug("Could not extract List subfields: {}", e.getMessage());
            }
            return null;
        }


        /**
         * Appends nested subfields and options to the JSON string builder.
         * Handles recursive extraction for deeply nested structures.
         */
        @SuppressWarnings("unchecked")
        private static void appendNestedData(StringBuilder json, Map<String, Object> field, String fieldType) {
            try {
                Map<String, Object> attributes = (Map<String, Object>) field.get("attributes");
                if (attributes == null) {
                    return;
                }

                // Extract nested options for selection types
                if (isSelectionType(fieldType)) {
                    String nestedOptions = extractOptions(attributes, field);
                    if (nestedOptions != null) {
                        json.append(", \"options\": ").append(nestedOptions);
                    }
                    return;
                }

                // Extract nested subfields for complex types
                if (isComplexType(fieldType)) {
                    String nestedSubfields = extractNestedSubfields(field, fieldType, attributes);
                    if (nestedSubfields != null) {
                        json.append(", \"subfields\": ").append(nestedSubfields);
                    }
                }
            } catch (Exception e) {
                LOGGER.debug("Could not append nested data for type '{}': {}", fieldType, e.getMessage());
            }
        }

        /**
         * Recursively extracts nested subfields for complex field types.
         * Uses case-insensitive type matching.
         */
        @SuppressWarnings("unchecked")
        private static String extractNestedSubfields(Map<String, Object> field, String fieldType, Map<String, Object> attributes) {
            // MultiField or Entity
            if (containsIgnoreCase(fieldType, "MultiField") || containsIgnoreCase(fieldType, "Entity")) {
                List<Map<String, Object>> fields = (List<Map<String, Object>>) attributes.get("fields");
                if (fields != null && !fields.isEmpty()) {
                    return getFieldMetaData(fields);
                }
            }

            // List
            if (containsIgnoreCase(fieldType, "List")) {
                Map<String, Object> innerField = (Map<String, Object>) attributes.get("field");
                if (innerField != null) {
                    String innerFieldType = (String) innerField.get("fieldType");
                    if (innerFieldType != null) {
                        String simplifiedInnerType = simplifyFieldType(innerFieldType);
                        StringBuilder subfieldJson = new StringBuilder("[{\"name\": \"item\", \"type\": \"").append(simplifiedInnerType).append("\"");

                        // Recursively extract deeper nested data
                        appendNestedData(subfieldJson, innerField, innerFieldType);

                        subfieldJson.append("}]");
                        return subfieldJson.toString();
                    }
                }
            }

            // Fixed structure types - use constant map
            return getFixedSubfields(fieldType);
        }
    }
}

