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

import app.krista.extensions.ai.studio_ai.dto.ChildConversationVariables;
import app.krista.extensions.ai.studio_ai.dto.ChildVariable;
import app.krista.ksdk.workspace.ConversationDetail;
import app.krista.ksdk.workspace.StepDetail;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Extracts input and output variables from a child conversation's step definitions.
 *
 * <p>Walks all steps in a {@link ConversationDetail} and extracts variables based on step type:</p>
 * <ul>
 *   <li><b>CST_1010</b> (Person Makes a Request): form fields → INPUT + OUTPUT</li>
 *   <li><b>CST_1040</b> (Ask a Person): form fields → OUTPUT</li>
 *   <li><b>CST_1050</b> (Ask a System): request.outputParameters or entityRequest.field → OUTPUT</li>
 *   <li><b>CST_1060</b> (Response Received): responseOutputMapping → OUTPUT</li>
 *   <li><b>CST_1075</b> (Call Another Conv): outputVariableMapping → OUTPUT</li>
 *   <li><b>CST_1130</b> (Manage Information): infoItems (Add only) → OUTPUT</li>
 *   <li>Any step with manageInfoConfig.preProcessingItems (Add only) → OUTPUT</li>
 * </ul>
 *
 * <p>Nested structures (List, MultiField, EntityReference, DateRange) are resolved
 * by {@link ChildVariableNestingResolver} to arbitrary depth.</p>
 */
public final class ChildConversationVariableExtractor {

    private static final Logger LOGGER = LoggerFactory.getLogger(ChildConversationVariableExtractor.class);

    private static final String CST_1010 = "CST_1010";
    private static final String CST_1040 = "CST_1040";
    private static final String CST_1050 = "CST_1050";
    private static final String CST_1060 = "CST_1060";
    private static final String CST_1075 = "CST_1075";
    private static final String CST_1130 = "CST_1130";

    private ChildConversationVariableExtractor() {

        // Utility class — no instances.
    }

    /**
     * Extracts input and output variables from the given conversation detail.
     *
     * @param detail the child conversation detail with steps
     * @return extracted variables, never null
     */
    public static ChildConversationVariables extract(ConversationDetail detail) {

        if (detail == null || detail.getSteps() == null || detail.getSteps().isEmpty()) {

            LOGGER.info("No steps found in conversation '{}' — returning empty variables",
                    detail != null ? detail.getConversationName() : "null");
            return new ChildConversationVariables(
                    detail != null ? detail.getConversationName() : "", new ArrayList<>(), new ArrayList<>());
        }

        LinkedHashMap<String, ChildVariable> inputMap = new LinkedHashMap<>();
        LinkedHashMap<String, ChildVariable> outputMap = new LinkedHashMap<>();

        List<? extends StepDetail> steps = detail.getSteps();
        LOGGER.info("Walking {} steps for conversation '{}'", steps.size(), detail.getConversationName());

        for (StepDetail step : steps) {

            String stepType = step.getStepType();
            String stepName = step.getStepName();
            Map<String, Object> attributes = step.getAttributes();
            Map<String, Object> manageInfoConfig = step.getManageInfoConfig();

            LOGGER.info("  Step '{}' (type={}): attributes={}, manageInfoConfig={}",
                    stepName, stepType,
                    attributes != null ? attributes.keySet() : "null",
                    manageInfoConfig != null ? manageInfoConfig.keySet() : "null");

            extractByStepType(stepType, attributes, inputMap, outputMap);
            extractFromManageInfoConfig(manageInfoConfig, outputMap);
        }

        List<ChildVariable> inputs = new ArrayList<>(inputMap.values());
        List<ChildVariable> outputs = new ArrayList<>(outputMap.values());

        LOGGER.info("Extracted variables for '{}': {} inputs, {} outputs",
                detail.getConversationName(), inputs.size(), outputs.size());

        return new ChildConversationVariables(detail.getConversationName(), inputs, outputs);
    }

    /**
     * Dispatches extraction to the appropriate handler based on step type.
     */
    private static void extractByStepType(String stepType, Map<String, Object> attributes,
                                           LinkedHashMap<String, ChildVariable> inputMap,
                                           LinkedHashMap<String, ChildVariable> outputMap) {

        if (stepType == null || attributes == null) {

            LOGGER.info("    Skipping step: stepType={}, attributes={}", stepType, attributes == null ? "null" : "present");
            return;
        }

        switch (stepType) {

            case CST_1010 -> {
                LOGGER.info("    Extracting form fields (CST_1010 — Person Makes a Request)");
                extractFormFields(attributes, inputMap, outputMap, true);
            }
            case CST_1040 -> {
                LOGGER.info("    Extracting form fields (CST_1040 — Ask a Person)");
                extractFormFields(attributes, null, outputMap, false);
            }
            case CST_1050 -> {
                LOGGER.info("    Extracting request parameters (CST_1050 — Ask a System)");
                extractAskASystemOutputs(attributes, outputMap);
            }
            case CST_1060 -> {
                LOGGER.info("    Extracting responseOutputMapping (CST_1060 — Response Received)");
                extractResponseOutputMapping(attributes, outputMap);
            }
            case CST_1075 -> {
                LOGGER.info("    Extracting outputVariableMapping (CST_1075 — Call Another Conv)");
                extractCallAnotherConvOutputMapping(attributes, outputMap);
            }
            case CST_1130 -> {
                LOGGER.info("    Extracting infoItems (CST_1130 — Manage Information)");
                extractManageInfoItems(attributes, outputMap);
            }
            default -> LOGGER.info("    No variable extraction for step type '{}'", stepType);
        }
    }

    /**
     * Extracts variables from form page fields (CST_1010 and CST_1040).
     * Navigates: {@code attributes.form.pages[].pageFields[].label + field.fieldType}
     *
     * @param attributes the step attributes
     * @param inputMap   input variable accumulator (null if this step only produces outputs)
     * @param outputMap  output variable accumulator
     * @param isStarter  true for CST_1010 (form fields are both input and output)
     */
    @SuppressWarnings("unchecked")
    private static void extractFormFields(Map<String, Object> attributes,
                                           LinkedHashMap<String, ChildVariable> inputMap,
                                           LinkedHashMap<String, ChildVariable> outputMap,
                                           boolean isStarter) {

        Object formObj = attributes.get("form");
        if (!(formObj instanceof Map<?, ?> form)) {

            LOGGER.info("    No 'form' found in attributes (keys: {})", attributes.keySet());
            return;
        }

        Object pagesObj = ((Map<String, Object>) form).get("pages");
        if (!(pagesObj instanceof List<?> pages)) {

            return;
        }

        for (Object pageObj : pages) {

            if (!(pageObj instanceof Map<?, ?> page)) {

                continue;
            }

            Object pageFieldsObj = ((Map<String, Object>) page).get("pageFields");
            if (!(pageFieldsObj instanceof List<?> pageFields)) {

                continue;
            }

            for (Object pageFieldObj : pageFields) {

                if (!(pageFieldObj instanceof Map<?, ?> pageField)) {

                    continue;
                }

                Map<String, Object> pageFieldMap = (Map<String, Object>) pageField;
                String label = safeString(pageFieldMap, "label");
                if (label == null || label.isBlank()) {

                    continue;
                }

                Object fieldObj = pageFieldMap.get("field");
                if (!(fieldObj instanceof Map<?, ?> field)) {

                    continue;
                }

                String fieldType = safeString(field, "fieldType");
                Object attrObj = ((Map<?, ?>) field).get("attributes");
                Map<String, Object> fieldAttributes = attrObj instanceof Map<?, ?> attrMap
                        ? (Map<String, Object>) attrMap : null;

                ChildVariable variable = ChildVariableNestingResolver.resolve(label, fieldType, fieldAttributes);
                LOGGER.info("    Found form field: '{}' (type={})", label, fieldType);

                if (isStarter && inputMap != null) {

                    addIfAbsent(inputMap, variable);
                }
                addIfAbsent(outputMap, variable);
            }
        }
    }

    /**
     * Extracts output variables from Ask a System step (CST_1050).
     * Two possible structures:
     * <ul>
     *   <li><b>Regular request</b>: {@code attributes.request.outputParameters[].name + field.fieldType}</li>
     *   <li><b>Entity request</b>: {@code attributes.entityRequest.field.name + field.fieldType}</li>
     * </ul>
     */
    @SuppressWarnings("unchecked")
    private static void extractAskASystemOutputs(Map<String, Object> attributes,
                                                  LinkedHashMap<String, ChildVariable> outputMap) {

        // Try regular request first: attributes.request.outputParameters[]
        Object requestObj = attributes.get("request");
        if (requestObj instanceof Map<?, ?> request) {

            Object outputParamsObj = ((Map<String, Object>) request).get("outputParameters");
            if (outputParamsObj instanceof List<?> outputParams && !outputParams.isEmpty()) {

                LOGGER.info("    request.outputParameters has {} entries", outputParams.size());
                for (Object paramObj : outputParams) {

                    if (!(paramObj instanceof Map<?, ?> param)) {

                        continue;
                    }

                    String paramName = safeString(param, "name");
                    if (paramName == null || paramName.isBlank()) {

                        continue;
                    }

                    // Get fieldType from param.field.fieldType (preferred) or param.valueType
                    String fieldType = null;
                    Object fieldObj = ((Map<String, Object>) param).get("field");
                    if (fieldObj instanceof Map<?, ?> field) {

                        fieldType = safeString(field, "fieldType");
                    }

                    if (fieldType == null) {

                        fieldType = safeString(param, "valueType");
                    }

                    Object fieldAttributes = null;
                    if (fieldObj instanceof Map<?, ?> field) {

                        Object attrObj = ((Map<?, ?>) field).get("attributes");
                        fieldAttributes = attrObj instanceof Map<?, ?> ? attrObj : null;
                    }

                    LOGGER.info("    Found output parameter from request: '{}' (type={})", paramName, fieldType);
                    ChildVariable variable = ChildVariableNestingResolver.resolve(
                            paramName, fieldType, (Map<String, Object>) fieldAttributes);
                    addIfAbsent(outputMap, variable);
                }
            } else {

                LOGGER.info("    request found but no outputParameters (keys: {})",
                        ((Map<?, ?>) request).keySet());
            }
        }

        // Try entity request: attributes.entityRequest.field
        Object entityRequestObj = attributes.get("entityRequest");
        if (entityRequestObj instanceof Map<?, ?> entityRequest) {

            Object fieldObj = ((Map<String, Object>) entityRequest).get("field");
            if (fieldObj instanceof Map<?, ?> field) {

                String fieldName = safeString(field, "name");
                String fieldType = safeString(field, "fieldType");
                Object attrObj = ((Map<?, ?>) field).get("attributes");
                Map<String, Object> fieldAttributes = attrObj instanceof Map<?, ?> attrMap
                        ? (Map<String, Object>) attrMap : null;

                if (fieldName != null && !fieldName.isBlank()) {

                    LOGGER.info("    Found output from entityRequest: '{}' (type={})", fieldName, fieldType);
                    ChildVariable variable = ChildVariableNestingResolver.resolve(
                            fieldName, fieldType, fieldAttributes);
                    addIfAbsent(outputMap, variable);
                }
            } else {

                LOGGER.info("    entityRequest found but no field (keys: {})",
                        ((Map<?, ?>) entityRequest).keySet());
            }
        }

        if (requestObj == null && entityRequestObj == null) {

            LOGGER.info("    No 'request' or 'entityRequest' found in CST_1050 attributes (keys: {})",
                    attributes.keySet());
        }
    }

    /**
     * Extracts output variables from Response Received step (CST_1060).
     * Navigates: {@code attributes.responseOutputMapping} — a map of outputName → current.varName
     */
    @SuppressWarnings("unchecked")
    private static void extractResponseOutputMapping(Map<String, Object> attributes,
                                                      LinkedHashMap<String, ChildVariable> outputMap) {

        Object mappingObj = attributes.get("responseOutputMapping");
        if (!(mappingObj instanceof Map<?, ?> mapping)) {

            LOGGER.info("    No 'responseOutputMapping' found in CST_1060 attributes (keys: {})", attributes.keySet());
            return;
        }

        LOGGER.info("    responseOutputMapping has {} entries: {}", mapping.size(), mapping.keySet());
        for (Object key : mapping.keySet()) {

            String varName = key != null ? key.toString() : null;
            if (varName != null && !varName.isBlank()) {

                LOGGER.info("    Found output variable from responseOutputMapping: '{}'", varName);
                addIfAbsent(outputMap, new ChildVariable(varName, "Text"));
            }
        }
    }

    /**
     * Extracts output variables from Call Another Conversation step (CST_1075).
     * Navigates: {@code attributes.outputVariableMapping} — a map of current.X → current.Y
     *
     * <p>Does NOT recurse into the grandchild conversation's variables.</p>
     */
    @SuppressWarnings("unchecked")
    private static void extractCallAnotherConvOutputMapping(Map<String, Object> attributes,
                                                             LinkedHashMap<String, ChildVariable> outputMap) {

        Object mappingObj = attributes.get("outputVariableMapping");
        if (!(mappingObj instanceof Map<?, ?> mapping)) {

            LOGGER.info("    No 'outputVariableMapping' found in CST_1075 attributes (keys: {})", attributes.keySet());
            return;
        }

        LOGGER.info("    outputVariableMapping has {} entries: {}", mapping.size(), mapping.keySet());
        for (Object key : mapping.keySet()) {

            String fullPath = key != null ? key.toString() : null;
            if (fullPath == null || fullPath.isBlank()) {

                continue;
            }

            String varName = fullPath.startsWith("current.") ? fullPath.substring("current.".length()) : fullPath;
            LOGGER.info("    Found output variable from outputVariableMapping: '{}'", varName);
            addIfAbsent(outputMap, new ChildVariable(varName, "Text"));
        }
    }

    /**
     * Extracts output variables from Manage Information step (CST_1130).
     * Navigates: {@code attributes.infoItems[].field} — only "Add" operations create new variables.
     */
    @SuppressWarnings("unchecked")
    private static void extractManageInfoItems(Map<String, Object> attributes,
                                                LinkedHashMap<String, ChildVariable> outputMap) {

        Object itemsObj = attributes.get("infoItems");
        if (!(itemsObj instanceof List<?> items)) {

            LOGGER.info("    No 'infoItems' found in CST_1130 attributes (keys: {})", attributes.keySet());
            return;
        }

        LOGGER.info("    infoItems has {} entries", items.size());
        extractAddOperationFields(items, outputMap);
    }

    /**
     * Extracts output variables from manageInfoConfig.preProcessingItems on any step.
     * Only "Add" operations create new variables.
     */
    @SuppressWarnings("unchecked")
    private static void extractFromManageInfoConfig(Map<String, Object> manageInfoConfig,
                                                     LinkedHashMap<String, ChildVariable> outputMap) {

        if (manageInfoConfig == null) {

            return;
        }

        Object preItems = manageInfoConfig.get("preProcessingItems");
        if (preItems instanceof List<?> items && !items.isEmpty()) {

            LOGGER.info("    manageInfoConfig.preProcessingItems has {} entries", items.size());
            extractAddOperationFields(items, outputMap);
        }

        Object postItems = manageInfoConfig.get("postProcessingItems");
        if (postItems instanceof List<?> items && !items.isEmpty()) {

            LOGGER.info("    manageInfoConfig.postProcessingItems has {} entries", items.size());
            extractAddOperationFields(items, outputMap);
        }
    }

    /**
     * Extracts fields from info items where {@code operationType} is "Add".
     * Navigates: {@code item.field.name + item.field.fieldType + item.field.attributes}
     */
    @SuppressWarnings("unchecked")
    private static void extractAddOperationFields(List<?> items,
                                                   LinkedHashMap<String, ChildVariable> outputMap) {

        for (Object itemObj : items) {

            if (!(itemObj instanceof Map<?, ?> item)) {

                continue;
            }

            Map<String, Object> itemMap = (Map<String, Object>) item;
            String operationType = safeString(itemMap, "operationType");
            if (!"Add".equalsIgnoreCase(operationType)) {

                LOGGER.info("    Skipping info item with operationType='{}' (only 'Add' creates variables)", operationType);
                continue;
            }

            Object fieldObj = itemMap.get("field");
            if (!(fieldObj instanceof Map<?, ?> field)) {

                continue;
            }

            String fieldName = safeString(field, "name");
            String fieldType = safeString(field, "fieldType");
            Object attrObj = ((Map<?, ?>) field).get("attributes");
            Map<String, Object> fieldAttributes = attrObj instanceof Map<?, ?> attrMap
                    ? (Map<String, Object>) attrMap : null;

            if (fieldName == null || fieldName.isBlank()) {

                continue;
            }

            LOGGER.info("    Found Add operation field: '{}' (type={})", fieldName, fieldType);
            ChildVariable variable = ChildVariableNestingResolver.resolve(fieldName, fieldType, fieldAttributes);
            addIfAbsent(outputMap, variable);
        }
    }

    /**
     * Adds a variable to the map if no variable with the same name already exists.
     * Logs a duplicate if skipped.
     *
     * @param map      the accumulator map (keyed by variable name)
     * @param variable the variable to add
     */
    private static void addIfAbsent(LinkedHashMap<String, ChildVariable> map, ChildVariable variable) {

        if (map.containsKey(variable.getName())) {

            LOGGER.info("Duplicate variable '{}' skipped (already extracted from earlier step)", variable.getName());
            return;
        }

        map.put(variable.getName(), variable);
    }

    /**
     * Safely extracts a String value from a map, handling both plain Strings and
     * KSDK Map-wrapped values like {@code {logicalName: "com.krista.fields.Text"}}.
     *
     * <p>The KSDK {@code StepDetail.getAttributes()} may return field types as Map objects
     * with a {@code logicalName} key instead of plain Strings. This method handles both formats.</p>
     *
     * @param map the source map
     * @param key the key to look up
     * @return the string value, or null if not found
     */
    @SuppressWarnings("unchecked")
    static String safeString(Map<?, ?> map, String key) {

        Object value = map.get(key);
        if (value == null) {

            return null;
        }

        if (value instanceof String str) {

            return str;
        }

        // KSDK returns field types as Map: {logicalName: "com.krista.fields.List"}
        if (value instanceof Map<?, ?> mapValue) {

            Object logicalName = mapValue.get("logicalName");
            if (logicalName != null) {

                return logicalName.toString();
            }
        }

        return value.toString();
    }
}
