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

import java.util.*;

/**
 * Metadata and definitions for complex field types (Address, DateRange, Location, etc.).
 * This class centralizes all complex field type information to avoid duplication.
 */
public class ComplexFieldMetadata {

    // Complex field types that require special handling with innerFieldType expansion
    // IMPORTANT: Only Address, DateRange, DateTimeRange, Location need special handling
    // MultiField is already handled by existing logic (dot notation without parent entry)
    // List fields need special handling to convert actions array to list expression
    public static final Set<String> COMPLEX_FIELD_TYPES = Set.of(
            "Address", "DateRange", "DateTimeRange", "Location", "MultiField", "List"
    );

    // YieldValue mappings for complex field types (parent entries)
    // NOTE: MultiField is NOT in this map because it doesn't need a parent entry
    public static final Map<String, String> COMPLEX_FIELD_YIELD_VALUES = Map.of(
            "DateRange", "com.krista.net.model.fieldschemas.DateRange",
            "DateTimeRange", "com.krista.net.model.fieldschemas.DateTimeRange",
            "Location", "com.krista.net.model.fieldschemas.Location",
            "Address", "com.krista.net.model.fieldschemas.Address"
    );

    // Predefined subfield structures for built-in complex types that don't have subFields in KSDK
    // IMPORTANT: These names must match EXACTLY what KSDK expects (camelCase)
    // Reference: solve_a_problem_system.txt line 420 for Address format
    public static final Map<String, List<Map<String, Object>>> BUILTIN_COMPLEX_SUBFIELDS = new HashMap<>();

    static {
        // Address subfields - camelCase names matching KSDK format
        BUILTIN_COMPLEX_SUBFIELDS.put("Address", List.of(
                Map.of("name", "street", "fieldType", "Street"),
                Map.of("name", "street2", "fieldType", "Street2"),
                Map.of("name", "city", "fieldType", "City"),
                Map.of("name", "state", "fieldType", "State"),
                Map.of("name", "postalCode", "fieldType", "PostalCode"),
                Map.of("name", "country", "fieldType", "Country")
        ));
        // DateRange subfields - lowercase names
        BUILTIN_COMPLEX_SUBFIELDS.put("DateRange", List.of(
                Map.of("name", "from", "fieldType", "Date"),
                Map.of("name", "to", "fieldType", "Date")
        ));
        // DateTimeRange subfields - lowercase names
        BUILTIN_COMPLEX_SUBFIELDS.put("DateTimeRange", List.of(
                Map.of("name", "from", "fieldType", "DateTime"),
                Map.of("name", "to", "fieldType", "DateTime")
        ));
        // Location subfields - latitude/longitude are special (no quotes), address/city/state/etc are Text
        // First 3 are required: latitude, longitude, address
        BUILTIN_COMPLEX_SUBFIELDS.put("Location", List.of(
                Map.of("name", "latitude", "fieldType", "Latitude"),
                Map.of("name", "longitude", "fieldType", "Longitude"),
                Map.of("name", "address", "fieldType", "Text"),
                Map.of("name", "city", "fieldType", "Text"),
                Map.of("name", "state", "fieldType", "Text"),
                Map.of("name", "country", "fieldType", "Text"),
                Map.of("name", "zip", "fieldType", "Text"),
                Map.of("name", "area", "fieldType", "Text")
        ));
    }

    /**
     * Checks if the given field type is a complex type that requires innerFieldType expansion.
     * Complex types: Address, DateRange, DateTimeRange, Location, MultiField, List
     *
     * @param fieldType The field type to check (simple or fully qualified)
     * @return true if complex type, false otherwise
     */
    public static boolean isComplexFieldType(String fieldType) {
        if (fieldType == null) {
            return false;
        }
        String simpleType = FieldTypeUtils.extractSimpleFieldType(fieldType);
        return COMPLEX_FIELD_TYPES.contains(simpleType);
    }

    /**
     * Gets the yieldValue for a complex field type (used for parent entries like DateRange).
     *
     * @param fieldType The complex field type
     * @return YieldValue string for the complex type, or null if not a complex type
     */
    public static String getComplexFieldYieldValue(String fieldType) {
        if (fieldType == null) {
            return null;
        }
        String simpleType = FieldTypeUtils.extractSimpleFieldType(fieldType);
        return COMPLEX_FIELD_YIELD_VALUES.get(simpleType);
    }

    /**
     * Gets the built-in subfield definitions for a complex field type.
     *
     * @param fieldType The complex field type
     * @return List of subfield definitions, or null if not a built-in complex type
     */
    public static List<Map<String, Object>> getBuiltInSubFields(String fieldType) {
        if (fieldType == null) {
            return null;
        }
        String simpleType = FieldTypeUtils.extractSimpleFieldType(fieldType);
        return BUILTIN_COMPLEX_SUBFIELDS.get(simpleType);
    }

    /**
     * Normalizes subfield names for built-in complex types.
     * LLM returns PascalCase (Street, City, From, To) but KSDK expects camelCase (street, city, from, to).
     *
     * @param parentFieldType The parent field type (Address, DateRange, etc.)
     * @param llmSubFieldName The subfield name from LLM (PascalCase)
     * @return The normalized subfield name (camelCase) for KSDK
     */
    public static String normalizeBuiltInSubFieldName(String parentFieldType, String llmSubFieldName) {
        if (llmSubFieldName == null) return null;

        String simpleType = FieldTypeUtils.extractSimpleFieldType(parentFieldType);

        // Only normalize for built-in complex types
        if (!BUILTIN_COMPLEX_SUBFIELDS.containsKey(simpleType)) {
            return llmSubFieldName; // Not a built-in type, use as-is
        }

        // Get the built-in definition for this type
        List<Map<String, Object>> builtinSubFields = BUILTIN_COMPLEX_SUBFIELDS.get(simpleType);
        if (builtinSubFields == null) {
            return llmSubFieldName;
        }

        // Find matching subfield (case-insensitive) and return the correct KSDK name
        for (Map<String, Object> subField : builtinSubFields) {
            String ksdkName = (String) subField.get("name");
            if (ksdkName != null && ksdkName.equalsIgnoreCase(llmSubFieldName)) {
                return ksdkName; // Return the correct camelCase name
            }
        }

        // No match found - use LLM name as-is (shouldn't happen for built-in types)
        return llmSubFieldName;
    }

    private ComplexFieldMetadata() {
        // Private constructor to prevent instantiation
    }
}

