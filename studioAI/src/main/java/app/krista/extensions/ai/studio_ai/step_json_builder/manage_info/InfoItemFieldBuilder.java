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
import app.krista.extensions.ai.studio_ai.service.LLMService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.google.gson.Gson;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.Constants.GSON;
import static app.krista.extensions.ai.studio_ai.step_json_builder.MakeADecisionStepBuilder.getArgumentExpression;
import static app.krista.extensions.ai.studio_ai.step_json_builder.MakeADecisionStepBuilder.getCategory;
import static app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.ManageInfoUtils.*;

/**
 * Utility class for building standard fields and value conversions in InfoItems.
 * Extracted from ManageInfoStepBuilder to reduce file size.
 */
public final class InfoItemFieldBuilder {
    private static final Logger LOGGER = LoggerFactory.getLogger(InfoItemFieldBuilder.class);

    private InfoItemFieldBuilder() {
        // Utility class - prevent instantiation
    }

    /**
     * Builds standard fields (infoType, operationType, frame, variable) for an infoItem.
     */
    public static void buildStandardFields(ObjectNode jsonNode, Map<String, Object> infoItem, String fieldType,
                                           List<AIContextVariable> contextVariables) {
        // Set standard fields
        String infoType = getStringValue(infoItem, "infoType");
        if (infoType != null && infoType.equalsIgnoreCase("Field")) {
            jsonNode.put("infoType", getInfoType(fieldType));
        } else if (infoType != null && infoType.equalsIgnoreCase("Simple")) {
            // For Complex field types (DateRange, DateTimeRange, Address, Location), use "Complex" infoType
            // even if LLM returned "Simple" for subfield operations
            if (isComplexFieldType(fieldType)) {
                jsonNode.put("infoType", "Complex");
            } else if (fieldType != null && fieldType.equalsIgnoreCase("List")) {
                // For List field types, use "List" infoType even if LLM returned "Simple"
                // This ensures proper list action generation for "set to" queries
                jsonNode.put("infoType", "List");
            } else {
                // Preserve "Simple" infoType (used for Entity subfield operations)
                jsonNode.put("infoType", "Simple");
            }
        } else if (infoType != null && infoType.equalsIgnoreCase("Complex")) {
            // Preserve "Complex" infoType (used for Complex field UPDATE operations with subFieldValues)
            jsonNode.put("infoType", "Complex");
        } else {
            jsonNode.put("infoType", "Context");
        }

        jsonNode.put("operationType", StringUtils.capitalize(getStringValue(infoItem, "operationType").toLowerCase()));

        String frameValue = getStringValue(infoItem, "frame");
        if (frameValue != null && !frameValue.isEmpty()) {
            jsonNode.put("frame", frameValue);
        }

        String variableName = getStringValue(infoItem, "variableName");
        String operationType = getStringValue(infoItem, "operationType");

        // Resolve scope from context variables (e.g., "env" for conversation title, "current" for regular variables)
        String scope = ManageInfoUtils.resolveScope(variableName, contextVariables);

        // Only set variable for UPDATE/DELETE operations (where variableName exists)
        // ADD operations don't need a variable path - the field.name identifies the new field
        if (variableName != null) {
            jsonNode.put("variable", scope + "." + variableName);
        }
    }

    /**
     * Converts fieldValue to actions array for List fields when LLM returns Simple infoType.
     * This handles "set to" queries where LLM returns a comma-separated value instead of actions array.
     * Example: "set previous discounts to: 10%, 15%, 20%" → fieldValue="10, 15, 20"
     * For Phone fields: "({countryCode:0,nationalNumber:123}), ({countryCode:1,nationalNumber:456})" → 2 actions
     * Converts to: actions=[{subType:"Add", value:"10", position:"Beginning", index:0}, ...]
     */
    public static void convertFieldValueToActionsForList(Map<String, Object> infoItem) {
        // Check if actions already exist - if so, no conversion needed
        if (infoItem.containsKey("actions")) {
            LOGGER.debug("Actions array already exists - skipping fieldValue conversion");
            return;
        }

        // Get fieldValue and check if it exists
        Object fieldValueObj = infoItem.get("fieldValue");
        if (fieldValueObj == null || fieldValueObj.toString().trim().isEmpty()) {
            LOGGER.debug("No fieldValue found - skipping conversion");
            return;
        }

        String fieldValue = fieldValueObj.toString().trim();
        String innerFieldType = getStringValue(infoItem, "innerFieldType");

        LOGGER.info("Converting fieldValue '{}' to actions array for List of {}", fieldValue, innerFieldType);

        // Parse values - Phone fields need special handling due to internal commas
        String[] values;
        boolean isPhone = "Phone".equalsIgnoreCase(innerFieldType);

        if (isPhone) {
            // Phone values contain internal commas: ({countryCode:0,nationalNumber:123})
            // Split on "), (" pattern instead of just comma
            LOGGER.debug("Detected Phone field - using Phone-aware splitting");
            values = splitPhoneValues(fieldValue);
        } else {
            // Regular comma-separated values
            values = fieldValue.split(",");
        }

        List<Map<String, Object>> actions = new ArrayList<>();

        for (String value : values) {
            String trimmedValue = value.trim();
            if (trimmedValue.isEmpty()) {
                continue;
            }

            // Create action object
            Map<String, Object> action = new HashMap<>();
            action.put("subType", "Add");  // "set to" means Add operations
            action.put("value", trimmedValue);
            action.put("position", "Beginning");
            action.put("index", 0);
            action.put("type", "Constant");
            action.put("variableExists", false);

            actions.add(action);
            LOGGER.debug("Created action: subType=Add, value='{}', position=Beginning", trimmedValue);
        }

        // Replace fieldValue with actions array in infoItem
        infoItem.remove("fieldValue");
        infoItem.put("actions", actions);

        LOGGER.info("Successfully converted fieldValue to {} actions for List field", actions.size());
    }

    /**
     * Splits Phone field values that contain internal commas.
     * Phone format: ({countryCode:X,nationalNumber:Y})
     * Multiple phones: "({countryCode:0,nationalNumber:123}), ({countryCode:1,nationalNumber:456})"
     *
     * Split on "), (" gives:
     *   parts[0] = "({countryCode:0,nationalNumber:123}"  → needs ")" at end
     *   parts[1] = "{countryCode:1,nationalNumber:456})" → needs "(" at start
     *
     * @param fieldValue The comma-separated Phone values
     * @return Array of individual Phone values
     */
    private static String[] splitPhoneValues(String fieldValue) {
        // Split on "), (" pattern to separate Phone values
        // This preserves internal commas within each Phone structure
        String[] parts = fieldValue.split("\\),\\s*\\(");

        // Fix the first and last elements to restore the parentheses
        if (parts.length > 0) {
            // First element: add closing ")" if missing (it already has "}")
            if (!parts[0].endsWith(")")) {
                parts[0] = parts[0] + ")";
            }

            // Last element: add opening "(" if missing (it already has "{")
            if (parts.length > 1 && !parts[parts.length - 1].startsWith("(")) {
                parts[parts.length - 1] = "(" + parts[parts.length - 1];
            }

            // Middle elements: add both opening "(" and closing ")"
            for (int i = 1; i < parts.length - 1; i++) {
                if (!parts[i].startsWith("(")) {
                    parts[i] = "(" + parts[i];
                }
                if (!parts[i].endsWith(")")) {
                    parts[i] = parts[i] + ")";
                }
            }
        }

        LOGGER.debug("Split Phone fieldValue into {} values", parts.length);
        return parts;
    }

    /**
     * Builds the value field for an infoItem.
     * For Label fields, creates textExpression instead of value.
     * For all other fields, creates value.
     */
    public static void buildValueField(ObjectNode jsonNode, Map<String, Object> infoItem, String query,
                                       List<AIContextVariable> contextVariables, Map<String, Object> optionsSettings,
                                       LLMService llmService, ObjectMapper objectMapper) {
        Map<String, Object> processedValueMap = ExpressionFormatUtils.processValue(
                infoItem, query, contextVariables, optionsSettings, llmService, GSON,
                (q, cv) -> getCategory(q, cv, llmService),
                (cat, arg, cv, os, lm) -> getArgumentExpression(cat, arg, cv, os, lm));

        if (processedValueMap != null) {
            ObjectNode valueNode = objectMapper.valueToTree(processedValueMap);
            String fieldType = getStringValue(infoItem, "fieldType");
            if ("Label".equalsIgnoreCase(fieldType)) {
                jsonNode.set("textExpression", valueNode);
            } else {
                jsonNode.set("value", valueNode);
            }
        }
    }
}

