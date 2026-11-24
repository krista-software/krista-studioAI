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

import app.krista.extensions.ai.studio_ai.step_json_builder.AttributeRegistry;
import app.krista.extensions.ai.studio_ai.step_json_builder.AttributeValueParser;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.FieldOptionsBuilder.getRequiredValue;

/**
 * Utility class for building field attributes and options.
 * Extracted from ManageInfoUtils to reduce file size.
 */
public final class FieldAttributesBuilder {
    private static final Logger LOGGER = LoggerFactory.getLogger(FieldAttributesBuilder.class);

    private FieldAttributesBuilder() {
        // Utility class - prevent instantiation
    }

    /**
     * Extracts options array from infoItem for PickOne/PickList/Checkboxes fields.
     *
     * @param infoItem The infoItem containing field data
     * @return List of available options, or empty list if not found
     */
    @SuppressWarnings("unchecked")
    public static List<String> extractOptionsFromInfoItem(Map<String, Object> infoItem) {
        if (infoItem == null) {
            return new ArrayList<>();
        }
        Object optionsObj = infoItem.get("options");
        if (optionsObj instanceof List) {
            return (List<String>) optionsObj;
        }
        return new ArrayList<>();
    }

    /**
     * Adds options array to attributes node for PickOne/PickList/Checkboxes fields.
     * Extracts options from the field definition and adds them to the attributes.options array.
     *
     * @param attributesNode The attributes JSON node to add options to
     * @param fieldDef       The field definition containing the options array
     */
    @SuppressWarnings("unchecked")
    public static void addPickOptionsToAttributes(ObjectNode attributesNode, Map<String, Object> fieldDef) {
        if (fieldDef == null || attributesNode == null) {
            return;
        }
        Object optionsObj = fieldDef.get("options");
        if (optionsObj instanceof List<?> optionsList) {
            if (!optionsList.isEmpty()) {
                ArrayNode optionsArray = attributesNode.putArray("options");
                for (Object option : optionsList) {
                    if (option instanceof String) {
                        optionsArray.add((String) option);
                    } else if (option instanceof Map) {
                        // Handle options in format: {"text": "Option1"}
                        Map<String, Object> optionMap = (Map<String, Object>) option;
                        Object textValue = optionMap.get("text");
                        if (textValue instanceof String) {
                            optionsArray.add((String) textValue);
                        }
                    }
                }
                LOGGER.debug("Added {} options to field attributes", optionsList.size());
            }
        }
    }

    /**
     * Builds standard field structure with default options.
     * Convenience method that calls buildStandardField with null infoItem and fieldType.
     *
     * @param fieldNode The field JSON node to build
     */
    public static void buildStandardField(ObjectNode fieldNode) {
        buildStandardField(fieldNode, null, null);
    }

    /**
     * Builds standard field structure with attributes and options.
     * For PickOne, PickList, and Checkboxes fields, adds the options array to attributes.
     *
     * <p>The FIELD_CONTEXT LLM path returns {@code options} as a comma-separated String
     * (e.g. {@code "Male, Female, Other"}), while other paths (AI_ASSIST, MultiField sub-fields)
     * may return a {@code List<String>}. Both forms are accepted.</p>
     *
     * @param fieldNode The field JSON node to build
     * @param infoItem  The infoItem containing field data (may contain options for PickOne/PickList)
     * @param fieldType The field type (PickOne, PickList, Checkboxes, etc.)
     */
    @SuppressWarnings("unchecked")
    public static void buildStandardField(ObjectNode fieldNode, Map<String, Object> infoItem, String fieldType) {
        ObjectNode attributesNode = null;

        // Add field attributes for PickOne/PickList/Checkboxes with options
        if (fieldType != null && infoItem != null &&
                (fieldType.equalsIgnoreCase("PickOne") ||
                        fieldType.equalsIgnoreCase("PickList") ||
                        fieldType.equalsIgnoreCase("Checkboxes"))) {

            List<String> resolvedOptions = resolvePickOptions(infoItem.get("options"), fieldType);
            if (!resolvedOptions.isEmpty()) {
                attributesNode = fieldNode.putObject("attributes");
                ArrayNode optionsArray = attributesNode.putArray("options");
                for (String option : resolvedOptions) {
                    optionsArray.add(option);
                }
                LOGGER.debug("Added {} options to {} field attributes", resolvedOptions.size(), fieldType);
            }
        }

        // Apply type-specific defaults BEFORE LLM attributes (so LLM overrides take precedence)
        if (fieldType != null) {
            switch (fieldType) {
                case "Date":
                    attributesNode = fieldNode.putObject("attributes");
                    attributesNode.put("includeTimeOfDay", true);
                    attributesNode.put("allowPast", true);
                    attributesNode.put("allowToday", true);
                    attributesNode.put("allowFuture", true);
                    break;
                case "DateRange":
                    attributesNode = fieldNode.putObject("attributes");
                    attributesNode.put("allowPast", true);
                    attributesNode.put("allowToday", true);
                    attributesNode.put("allowFuture", true);
                    attributesNode.put("defaultTimeSpan", 1);
                    break;
                case "DateTimeRange":
                    attributesNode = fieldNode.putObject("attributes");
                    attributesNode.put("allowPast", true);
                    attributesNode.put("allowFuture", true);
                    attributesNode.put("defaultTimeSpan", 1);
                    break;
                default:
                    break;
            }
        }

        // Extract optional field properties from infoItem (if present)
        if (infoItem != null) {
            // Ensure attributes node exists if we have optional properties
            Object tooltipObj = infoItem.get("tooltip");
            Object visualWidthObj = infoItem.get("visualWidth");
            Object attributesObj = infoItem.get("attributes");
            Object allowContextLookupObj = infoItem.get("allowContextLookup");

            if (tooltipObj != null || visualWidthObj != null || attributesObj != null || allowContextLookupObj != null) {
                if (attributesNode == null) {
                    attributesNode = fieldNode.putObject("attributes");
                }

                // Add tooltip (toolTip in JSON, tooltip in LLM response)
                if (tooltipObj instanceof String) {
                    attributesNode.put("toolTip", (String) tooltipObj);
                    LOGGER.debug("Added tooltip: {}", tooltipObj);
                }

                // Add visualWidth
                if (visualWidthObj instanceof String) {
                    String visualWidth = ((String) visualWidthObj).toUpperCase();
                    // Validate visual width values (S, M, L, XL)
                    if (visualWidth.matches("^(S|M|L|XL)$")) {
                        attributesNode.put("visualWidth", visualWidth);
                        LOGGER.debug("Added visualWidth: {}", visualWidth);
                    } else {
                        LOGGER.warn("Invalid visualWidth value: {}. Must be S, M, L, or XL", visualWidth);
                    }
                }

                // Add custom attributes (minValue, maxValue, maxLength, etc.) with validation
                if (attributesObj instanceof Map) {
                    addCustomAttributes(attributesNode, (Map<String, Object>) attributesObj, fieldType);
                }

                // Add allowContextLookup
                if (allowContextLookupObj instanceof Boolean) {
                    attributesNode.put("allowContextLookup", (Boolean) allowContextLookupObj);
                    LOGGER.debug("Added allowContextLookup: {}", allowContextLookupObj);
                } else if (allowContextLookupObj instanceof String) {
                    attributesNode.put("allowContextLookup", Boolean.parseBoolean((String) allowContextLookupObj));
                    LOGGER.debug("Added allowContextLookup (from string): {}", allowContextLookupObj);
                }
            }
        }

        // Add field options (required, nlpHints, defaultValue) - standard for all fields
        // Extract required value from infoItem, default to true
        boolean requiredValue = getRequiredValue(infoItem);
        FieldOptionsBuilder.addFieldOptions(fieldNode, requiredValue, infoItem);
    }

    /**
     * Applies outer field properties (tooltip, visualWidth, custom attributes) from an infoItem
     * to an already-built field node. Used for List and MultiField types where the field structure
     * is built by dedicated builders but outer properties still need to be applied.
     *
     * <p>This method reuses the existing {@code attributes} node on the fieldNode if it exists,
     * preserving inner structure (e.g., the nested {@code field} entry for List or {@code fields}
     * array for MultiField). If no {@code attributes} node exists, one is created.</p>
     *
     * <p>Follows the same pattern as {@code FieldJSONBuilder.applyFieldProperties()} used in
     * CST_1010/CST_1040 steps, applying attributes generically without hardcoding.</p>
     *
     * @param fieldNode The field JSON node that already has its structure built
     * @param infoItem  The infoItem containing optional properties (tooltip, visualWidth, attributes)
     * @param fieldType The field type (List, MultiField, etc.) used for attribute validation
     */
    @SuppressWarnings("unchecked")
    public static void applyOuterFieldProperties(ObjectNode fieldNode, Map<String, Object> infoItem, String fieldType) {
        if (infoItem == null || fieldNode == null) {
            return;
        }

        Object tooltipObj = infoItem.get("tooltip");
        Object visualWidthObj = infoItem.get("visualWidth");
        Object attributesObj = infoItem.get("attributes");
        Object allowContextLookupObj = infoItem.get("allowContextLookup");

        if (tooltipObj == null && visualWidthObj == null && attributesObj == null && allowContextLookupObj == null) {
            return; // Nothing to apply
        }

        // Reuse existing attributes node if present, otherwise create one
        ObjectNode attributesNode = (ObjectNode) fieldNode.get("attributes");
        if (attributesNode == null) {
            attributesNode = fieldNode.putObject("attributes");
        }

        // Apply custom attributes FIRST (lower priority) - same order as FieldJSONBuilder
        if (attributesObj instanceof Map) {
            addCustomAttributes(attributesNode, (Map<String, Object>) attributesObj, fieldType);
        }

        // Apply visualWidth (higher priority - overrides custom attributes)
        if (visualWidthObj instanceof String) {
            String visualWidth = ((String) visualWidthObj).toUpperCase();
            if (visualWidth.matches("^(S|M|L|XL)$")) {
                attributesNode.put("visualWidth", visualWidth);
                LOGGER.debug("Set visualWidth to '{}' for {} field (overriding any custom attribute)", visualWidth, fieldType);
            } else {
                LOGGER.warn("Invalid visualWidth '{}' for {} field - must be S, M, L, or XL", visualWidth, fieldType);
            }
        }

        // Apply tooltip (higher priority - overrides custom attributes)
        // LLM sends "tooltip", JSON needs "toolTip"
        if (tooltipObj instanceof String) {
            attributesNode.put("toolTip", (String) tooltipObj);
            LOGGER.debug("Set toolTip to '{}' for {} field (overriding any custom attribute)", tooltipObj, fieldType);
        }

        // Apply allowContextLookup
        if (allowContextLookupObj instanceof Boolean) {
            attributesNode.put("allowContextLookup", (Boolean) allowContextLookupObj);
            LOGGER.debug("Set allowContextLookup to '{}' for {} field", allowContextLookupObj, fieldType);
        } else if (allowContextLookupObj instanceof String) {
            attributesNode.put("allowContextLookup", Boolean.parseBoolean((String) allowContextLookupObj));
            LOGGER.debug("Set allowContextLookup (from string) to '{}' for {} field", allowContextLookupObj, fieldType);
        }
    }

    /**
     * Resolves the pick options for PickOne / PickList / Checkboxes from whatever
     * the LLM returned in the {@code options} field of an infoItem.
     *
     * <p>The FIELD_CONTEXT prompt asks the LLM to return options as a comma-separated
     * String (e.g. {@code "Male, Female, Other"}). The AI_ASSIST path and some list
     * builders produce a {@code List<String>} directly. Both forms are tolerated so
     * that this class is resilient to future prompt variations.</p>
     *
     * <p>Blank entries are silently ignored.</p>
     *
     * @param optionsObj  Raw value of the {@code options} key from an infoItem map
     * @param fieldType   Field type (for logging only)
     * @return Non-null, possibly empty list of trimmed option strings
     */
    @SuppressWarnings("unchecked")
    static List<String> resolvePickOptions(Object optionsObj, String fieldType) {
        if (optionsObj == null) {
            return new ArrayList<>();
        }

        if (optionsObj instanceof List) {
            List<Object> rawList = (List<Object>) optionsObj;
            List<String> result = new ArrayList<>(rawList.size());
            for (Object item : rawList) {
                if (item == null) {
                    continue;
                }
                String trimmed = item.toString().trim();
                if (!trimmed.isEmpty()) {
                    result.add(trimmed);
                }
            }
            LOGGER.debug("Resolved {} {} options from List", result.size(), fieldType);
            return result;
        }

        if (optionsObj instanceof String rawString) {
            String trimmed = rawString.trim();
            if (trimmed.isEmpty()) {
                return new ArrayList<>();
            }
            List<String> result = new ArrayList<>();
            for (String part : trimmed.split(",")) {
                String option = part.trim();
                if (!option.isEmpty()) {
                    result.add(option);
                }
            }
            LOGGER.debug("Resolved {} {} options from comma-separated String \"{}\"",
                    result.size(), fieldType, trimmed);
            return result;
        }

        LOGGER.warn("Unexpected options type {} for {} field — options will be empty",
                optionsObj.getClass().getSimpleName(), fieldType);
        return new ArrayList<>();
    }

    /**
     * Adds custom attributes with validation.
     */
    private static void addCustomAttributes(ObjectNode attributesNode, Map<String, Object> customAttributes, String fieldType) {
        AttributeRegistry registry = AttributeRegistry.getInstance();

        for (Map.Entry<String, Object> entry : customAttributes.entrySet()) {
            String attrName = entry.getKey();
            Object attrValue = entry.getValue();

            // Skip tooltip and visualWidth if they're in attributes (use top-level instead)
            if ("tooltip".equalsIgnoreCase(attrName) || "toolTip".equalsIgnoreCase(attrName) ||
                    "visualWidth".equalsIgnoreCase(attrName)) {
                continue;
            }

            // Validate attribute is supported for this field type
            if (!registry.isAttributeSupported(fieldType, attrName)) {
                LOGGER.warn("Attribute '{}' is not supported for field type '{}' - skipping", attrName, fieldType);
                continue;
            }

            // Parse value using AttributeValueParser for proper type handling
            // (handles Gson Double→Integer conversion, Map types like allowedRange, etc.)
            String expectedType = registry.getAttributeType(fieldType, attrName);
            Object parsedValue = AttributeValueParser.parseAttributeValue(attrName, attrValue, expectedType);

            if (parsedValue == null) {
                LOGGER.warn("Failed to parse attribute '{}' for field type '{}' - skipping", attrName, fieldType);
                continue;
            }

            // Write parsed value to JSON with proper type
            if (parsedValue instanceof Integer) {
                attributesNode.put(attrName, (Integer) parsedValue);
            } else if (parsedValue instanceof Double) {
                attributesNode.put(attrName, (Double) parsedValue);
            } else if (parsedValue instanceof Boolean) {
                attributesNode.put(attrName, (Boolean) parsedValue);
            } else if (parsedValue instanceof String) {
                attributesNode.put(attrName, (String) parsedValue);
            } else if (parsedValue instanceof Map) {
                // DateRange objects (allowedRange, typicalRange) - Map<String, Long>
                ObjectNode rangeNode = attributesNode.putObject(attrName);
                for (Map.Entry<?, ?> rangeEntry : ((Map<?, ?>) parsedValue).entrySet()) {
                    if (rangeEntry.getValue() instanceof Long) {
                        rangeNode.put(rangeEntry.getKey().toString(), (Long) rangeEntry.getValue());
                    } else if (rangeEntry.getValue() instanceof Number) {
                        rangeNode.put(rangeEntry.getKey().toString(), ((Number) rangeEntry.getValue()).longValue());
                    }
                }
            } else if (parsedValue instanceof List) {
                // Text[] attributes (testSamples, options, etc.)
                ArrayNode arrayNode = attributesNode.putArray(attrName);
                for (Object item : (List<?>) parsedValue) {
                    if (item instanceof String) {
                        arrayNode.add((String) item);
                    }
                }
            }
            LOGGER.debug("Added validated custom attribute '{}' = {} for field type '{}'", attrName, parsedValue, fieldType);
        }
    }
}

