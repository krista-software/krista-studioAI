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

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Utility methods for working with field types.
 * Handles field type extraction, normalization, and classification.
 */
public class FieldTypeUtils {


    // Predefined subfield structures for built-in complex types that don't have subFields in KSDK
    // IMPORTANT: These names must match EXACTLY what KSDK expects (camelCase)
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
        // Location subfields - lowercase names
        BUILTIN_COMPLEX_SUBFIELDS.put("Location", List.of(
                Map.of("name", "latitude", "fieldType", "Number"),
                Map.of("name", "longitude", "fieldType", "Number")
        ));
    }

    /**
     * Extracts the simple field type name from a fully qualified class name.
     * Examples:
     * - "com.krista.fields.Text" → "Text"
     * - "com.krista.fields.Number" → "Number"
     * - "Text" → "Text" (already simple)
     *
     * @param fieldType The field type (may be simple or fully qualified)
     * @return Simple field type name
     */
    public static String extractSimpleFieldType(String fieldType) {
        if (fieldType == null) {
            return null;
        }

        // If it's a fully qualified class name (contains dots), extract the simple name
        if (fieldType.contains(".")) {
            int lastDotIndex = fieldType.lastIndexOf('.');
            return fieldType.substring(lastDotIndex + 1);
        }

        // Already a simple name
        return fieldType;
    }

    /**
     * Check if a field type is a date/time field that needs timestamp conversion.
     *
     * @param fieldType The field type to check
     * @return true if the field is a Date, DateTime, or Time field
     */
    public static boolean isDateTimeField(String fieldType) {
        if (fieldType == null) {
            return false;
        }
        String type = fieldType.toLowerCase();
        return type.equals("date") || type.equals("datetime") || type.equals("time");
    }

    /**
     * Checks if a field type is a text-like field that should be quoted.
     * Text-like fields: Email, City, Street, State, Country, PostalCode, ZipCode, Person, Identifier, ProperNoun, etc.
     *
     * @param fieldType The field type to check
     * @return true if the field should be treated as a quoted text field
     */
    public static boolean isTextLikeField(String fieldType) {
        if (fieldType == null) {
            return false;
        }
        String type = fieldType.toLowerCase();
        return type.equals("email") || type.equals("city") || type.equals("street") ||
                type.equals("street2") || type.equals("state") || type.equals("country") ||
                type.equals("postalcode") || type.equals("zipcode") || type.equals("url") ||
                type.equals("phone") || type.equals("person") || type.equals("identifier") ||
                type.equals("propernoun");
    }

    /**
     * Checks if a field type is a list-based field.
     *
     * @param fieldType The field type to check
     * @return true if the field is a list type
     */
    public static boolean isListFieldType(String fieldType) {
        if (fieldType == null) {
            return false;
        }
        String type = fieldType.toLowerCase();
        return type.equals("picklist") || type.equals("checkboxes");
    }

    private FieldTypeUtils() {
        // Private constructor to prevent instantiation
    }
}

