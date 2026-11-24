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

import app.krista.extensions.ai.studio_ai.utils.FieldAttributesCache;
import app.krista.extensions.ai.studio_ai.utils.FieldSchemaCompressor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

/**
 * Registry for field type attributes validation and lookup.
 *
 * <p>Provides access to supported attributes for each field type.
 * Used to validate that attributes requested by LLM are actually supported by the field type.</p>
 *
 * <p>Thread-safe singleton pattern for performance.</p>
 *
 * <p><b>Example Usage:</b></p>
 * <pre>
 * AttributeRegistry registry = AttributeRegistry.getInstance();
 *
 * // Check if attribute is supported
 * boolean supported = registry.isAttributeSupported("Text", "maxLength");
 *
 * // Get attribute type
 * String type = registry.getAttributeType("Number", "minValue"); // Returns "Double"
 *
 * // Get all attributes for a field type
 * Map&lt;String, String&gt; attrs = registry.getSupportedAttributes("Email");
 * </pre>
 */
public final class AttributeRegistry {

    private static final Logger LOGGER = LoggerFactory.getLogger(AttributeRegistry.class);

    private static volatile AttributeRegistry INSTANCE;

    private static final Set<String> COMPRESSED_DOC_SKIP_TYPES = Set.of(
            "Label", "TypedFreeform", "UnknownEntity", "Account",
            "ContentStream", "Table", "Selection", "Schedule"
    );

    /** Case-insensitive map: "text", "Text", "TEXT" all resolve to the same entry. */
    private final Map<String, Map<String, String>> allFieldsWithAttributes;

    /**
     * Normalized (lowercase, spaces removed) key → original registry key.
     * Enables lookup by camelCase variants: "DateRange" → "Date range", "PickOne" → "Pick one".
     */
    private final Map<String, String> normalizedKeyIndex;

    /**
     * Private constructor - use getInstance() instead.
     * Initializes the registry from FieldAttributesCache.
     */
    private AttributeRegistry() {
        LOGGER.info("Initializing AttributeRegistry - START");
        LOGGER.info("Getting field attributes from cache...");
        Map<String, Map<String, String>> cachedAttributes = FieldAttributesCache.get();

        // Defensive: if cache returns null, try to populate it
        if (cachedAttributes == null) {
            LOGGER.warn("FieldAttributesCache.get() returned null! Attempting to populate cache...");
            boolean refreshSuccess = FieldAttributesCache.refresh();
            if (refreshSuccess) {
                cachedAttributes = FieldAttributesCache.get();
            }
        }

        // Store in a case-insensitive TreeMap so .get("text"), .get("Text"), .get("TEXT") all work
        Map<String, Map<String, String>> caseInsensitiveMap = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        if (cachedAttributes != null) {
            caseInsensitiveMap.putAll(cachedAttributes);
            LOGGER.info("Cache populated successfully");
        } else {
            LOGGER.error("FieldAttributesCache unavailable — attribute registry will be empty.");
        }
        this.allFieldsWithAttributes = caseInsensitiveMap;

        // Build normalized index: "daterange" → "Date range", "picklist" → "Pick list", etc.
        Map<String, String> normIndex = new HashMap<>();
        for (String key : caseInsensitiveMap.keySet()) {
            normIndex.put(normalizeKey(key), key);
        }
        this.normalizedKeyIndex = Collections.unmodifiableMap(normIndex);

        LOGGER.info("Field attributes retrieved from cache successfully");

        int totalFieldTypes = allFieldsWithAttributes.size();
        LOGGER.info("AttributeRegistry initialized with {} field types", totalFieldTypes);

        // Log detailed attribute information for each field type
        if (allFieldsWithAttributes != null && !allFieldsWithAttributes.isEmpty()) {
//            LOGGER.info("=== Field Types and Their Supported Attributes ===");
            allFieldsWithAttributes.forEach((fieldType, attributes) -> {
                if (attributes != null && !attributes.isEmpty()) {
                    StringBuilder attrList = new StringBuilder();
                    attributes.forEach((attrName, attrType) -> {
                        if (!attrList.isEmpty()) attrList.append(", ");
                        attrList.append(attrName).append(" (").append(attrType).append(")");
                    });
//                    LOGGER.info("  {} [{}]: {}", fieldType, attributes.size(), attrList);
                } else {
//                    LOGGER.info("  {}: No attributes", fieldType);
                }
            });
//            LOGGER.info("=== End of Field Attributes ===");
        }
    }

    /**
     * Gets the singleton instance of AttributeRegistry.
     * Thread-safe lazy initialization.
     *
     * @return The singleton AttributeRegistry instance
     */
    public static AttributeRegistry getInstance() {
        if (INSTANCE == null) {
            synchronized (AttributeRegistry.class) {
                if (INSTANCE == null) {
                    INSTANCE = new AttributeRegistry();
                }
            }
        }
        return INSTANCE;
    }

    /**
     * Normalizes a field type name for space+case-insensitive lookup.
     * "Date range" → "daterange", "Pick one" → "pickone", "DateRange" → "daterange".
     */
    private static String normalizeKey(String s) {
        return s.toLowerCase(java.util.Locale.ROOT).replaceAll("\\s+", "");
    }

    /**
     * Resolves a caller-supplied field type name to the canonical registry key.
     * Handles both exact matches and camelCase-vs-spaced variants:
     *   "DateRange"  → "Date range"
     *   "daterange"  → "Date range"
     *   "Text"       → "Text"  (direct hit)
     *
     * @param fieldType The field type supplied by the caller
     * @return The canonical registry key, or null if not found
     */
    private String resolveKey(String fieldType) {
        if (fieldType == null) return null;
        if (allFieldsWithAttributes.containsKey(fieldType)) return fieldType;  // TreeMap handles case
        return normalizedKeyIndex.get(normalizeKey(fieldType));                 // handles spaces
    }

    /**
     * Gets all supported attributes for a specific field type.
     *
     * @param fieldType The field type (e.g., "Text", "Number", "DateRange")
     * @return Map of attribute names to their types, or empty map if field type not found
     */
    public Map<String, String> getSupportedAttributes(String fieldType) {
        if (fieldType == null || fieldType.isEmpty()) {
            LOGGER.warn("getSupportedAttributes called with null/empty fieldType");
            return new HashMap<>();
        }

        String key = resolveKey(fieldType);
        Map<String, String> attributes = key != null ? allFieldsWithAttributes.get(key) : null;
        if (attributes == null) {
            LOGGER.debug("No attributes found for field type: {}", fieldType);
            return new HashMap<>();
        }

        return new HashMap<>(attributes); // Return defensive copy
    }

    /**
     * Checks if a specific attribute is supported for a field type.
     *
     * @param fieldType     The field type (e.g., "Text", "Number", "DateRange")
     * @param attributeName The attribute name (e.g., "maxLength", "minValue")
     * @return true if the attribute is supported, false otherwise
     */
    public boolean isAttributeSupported(String fieldType, String attributeName) {
        if (fieldType == null || attributeName == null) {
            return false;
        }

        String key = resolveKey(fieldType);
        Map<String, String> attributes = key != null ? allFieldsWithAttributes.get(key) : null;
        if (attributes == null) {
            LOGGER.debug("isAttributeSupported: No attributes found for field type: {}", fieldType);
            return false;
        }

        return attributes.containsKey(attributeName);
    }

    /**
     * Gets the expected type for a specific attribute of a field type.
     *
     * @param fieldType     The field type (e.g., "Text", "Number", "DateRange")
     * @param attributeName The attribute name (e.g., "maxLength", "minValue")
     * @return The attribute type (e.g., "Integer", "Boolean", "Text"), or null if not found
     */
    public String getAttributeType(String fieldType, String attributeName) {
        if (fieldType == null || attributeName == null) {
            return null;
        }

        String key = resolveKey(fieldType);
        Map<String, String> attributes = key != null ? allFieldsWithAttributes.get(key) : null;
        if (attributes == null) {
            return null;
        }

        return attributes.get(attributeName);
    }

    /**
     * Gets all field types registered in the system.
     *
     * @return Map of all field types with their attributes
     */
    public Map<String, Map<String, String>> getAllFieldsWithAttributes() {
        // Return defensive copy to prevent external modification
        Map<String, Map<String, String>> copy = new HashMap<>();
        for (Map.Entry<String, Map<String, String>> entry : allFieldsWithAttributes.entrySet()) {
            copy.put(entry.getKey(), new HashMap<>(entry.getValue()));
        }
        return copy;
    }

    /**
     * Generates formatted documentation text for all field attributes.
     * Used for LLM prompts to inform the AI about available attributes.
     *
     * <p>Format:</p>
     * <pre>
     * Text:
     *   - maxLength (Integer): Maximum character length
     *   - minLength (Integer): Minimum character length
     * Number:
     *   - minValue (Double): Minimum numeric value
     *   - maxValue (Double): Maximum numeric value
     * </pre>
     *
     * @return Formatted string documenting all field types and their attributes
     */
    public String generateAttributeDocumentation() {
        StringBuilder doc = new StringBuilder();
        doc.append("Available Field Attributes by Type:\n\n");
        LOGGER.info("allFieldsWithAttributes: {}", allFieldsWithAttributes);

        for (Map.Entry<String, Map<String, String>> fieldEntry : allFieldsWithAttributes.entrySet()) {
            String fieldType = fieldEntry.getKey();
            Map<String, String> attributes = fieldEntry.getValue();

            if (attributes == null || attributes.isEmpty()) {
                continue;
            }

            doc.append(fieldType).append(":\n");
            for (Map.Entry<String, String> attrEntry : attributes.entrySet()) {
                String attrName = attrEntry.getKey();
                String attrType = attrEntry.getValue();
                doc.append("  - ").append(attrName)
                        .append(" (").append(attrType).append(")\n");
            }
            doc.append("\n");
        }

        return doc.toString();
    }

    /**
     * Generates formatted documentation text for a specific subset of field types.
     * Used in Phase 2 to inject only the attribute schema for field types actually
     * present in the current step's CREATE operations (as reported by Phase 1 CONFIRMED).
     *
     * <p>Lookup is <b>case-insensitive</b>: "text", "TEXT", and "Text" all resolve to "Text".
     * Falls back to full documentation when the list is null or empty.</p>
     *
     * @param fieldTypes List of field type names to include (e.g., ["Text", "number"])
     * @return Formatted string documenting only the matched field types and their attributes
     */
    public String generateDocumentationForTypes(List<String> fieldTypes) {
        if (fieldTypes == null || fieldTypes.isEmpty()) {
            return generateAttributeDocumentation();
        }

        StringBuilder doc = new StringBuilder();
        doc.append("Available Field Attributes by Type:\n\n");

        for (String fieldType : fieldTypes) {
            if (fieldType == null) continue;
            // resolveKey handles case + space variants: "DateRange" → "Date range", "picklist" → "Pick list"
            String key = resolveKey(fieldType);
            Map<String, String> attributes = key != null ? allFieldsWithAttributes.get(key) : null;
            if (attributes == null || attributes.isEmpty()) {
                LOGGER.debug("generateDocumentationForTypes: no attributes found for '{}'", fieldType);
                continue;
            }
            doc.append(fieldType).append(":\n");
            for (Map.Entry<String, String> attrEntry : attributes.entrySet()) {
                doc.append("  - ").append(attrEntry.getKey())
                        .append(" (").append(attrEntry.getValue()).append(")\n");
            }
            doc.append("\n");
        }

        return doc.toString();
    }

    /**
     * Generates a compact attribute summary for analysis prompts (Phase 1).
     * Uses FieldSchemaCompressor to group field types by shared attributes,
     * skipping internal/unsupported types to minimise token usage.
     *
     * @return Compact multi-line string, e.g.:
     *         "**Common attrs (all types):** allowContextLookup, toolTip, visualWidth\n\n`Currency, Number`: minValue, maxValue, ..."
     */
    public String generateCompressedDocumentation() {
        return FieldSchemaCompressor.compress(allFieldsWithAttributes, COMPRESSED_DOC_SKIP_TYPES);
    }


    /**
     * Resolves the attribute schema documentation to inject into the prompt.
     * Uses filtered schema when Phase 1 provided specific field types; skips schema
     * entirely when Phase 1 indicated no attributes are needed; falls back to full
     * schema when no Phase 1 data is available (backward-compatible).
     */
    @SuppressWarnings("unchecked")
    public static String resolveAttributeDocumentation(Map<String, Object> options) {
        if (options == null) {
            return AttributeRegistry.getInstance().generateAttributeDocumentation();
        }
        Object fieldTypesObj = options.get("attributeFieldTypes");
        if (fieldTypesObj instanceof List) {
            List<String> fieldTypes = (List<String>) fieldTypesObj;
            if (fieldTypes.isEmpty()) {
                return ""; // Phase 1 indicated no field attributes needed
            }
            return AttributeRegistry.getInstance().generateDocumentationForTypes(fieldTypes);
        }
        return AttributeRegistry.getInstance().generateAttributeDocumentation();
    }

}

