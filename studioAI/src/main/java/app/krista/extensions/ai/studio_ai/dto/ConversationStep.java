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

package app.krista.extensions.ai.studio_ai.dto;

import app.krista.extensions.ai.studio_ai.constants.Constants;
import app.krista.extensions.ai.studio_ai.step_json_builder.ComplexFieldStructureBuilder;
import app.krista.extensions.ai.studio_ai.step_json_builder.EntityFieldJSONBuilder;
import app.krista.extensions.ai.studio_ai.step_json_builder.FieldJSONBuilder;
import app.krista.extensions.ai.studio_ai.step_json_builder.FieldProperties;
import app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.DateConversionUtils;
import app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.ManageInfoUtils;
import com.google.gson.JsonSyntaxException;
import org.slf4j.LoggerFactory;

import java.time.ZoneId;
import java.util.*;

import static app.krista.extensions.ai.studio_ai.constants.Constants.CONDITION;
import static app.krista.extensions.ai.studio_ai.constants.KristaFieldTypeMap.YIELD_MAP;
import static app.krista.extensions.ai.studio_ai.step_json_builder.FieldJSONBuilder.getSubVarsExpression;
import static app.krista.extensions.ai.studio_ai.utils.StepUtils.isContextVariablePresent;

public class ConversationStep {
    private static final org.slf4j.Logger LOGGER = LoggerFactory.getLogger(ConversationStep.class);

    private static final String COLLECTION = """
            {
              "type": "Expression",
              "expression": "<<VARS_EXPRESSION>>",
              "yieldValue": "?[]",
              "language": "JavaScript",
              "consumedVariables": []
            }""";


    private static final String VARIABLE_INPUT = """
            {
              "type": "Expression",
              "expression": "<<VARS_EXPRESSION>>",
              "yieldValue": "<<YIELD_VALUE>>",
              "language": "Variable",
              "consumedVariables": []
            }""";

    private static final String EXPRESSION_SWITCH = """
            {
              "type": "Expression",
              "expression": "<<EXPRESSION>>",
              "yieldValue": "Text",
              "language": "JavaScript",
              "consumedVariables": []
            }""";

    private static final String CONDITION_BRANCH = """
            {
              "type": "ConditionalBranch",
              "branch": "<<VARIABLE_NAME>>",
              "condition": {
                "type": "Expression",
                "expression": "<<EXPRESSION>>",
                "yieldValue": "?",
                "language": "Variable",
                "consumedVariables": []
              }
            }""";

    private static final String EXPRESSION = """
            {
              "type": "Expression",
              "expression": "<<EXPRESSION>>",
              "yieldValue": "Boolean",
              "language": "Formula",
              "consumedVariables": []
            }""";

    private static final String CONSTANT_EXPRESSION = "{\n" +
            "  \"type\": \"Expression\",\n" +
            "  \"expression\": \"<<EXPRESSION>>\",\n" +
            "  \"yieldValue\": \"Boolean\",\n" +
            "  \"language\": \"Constant\",\n" +
            "  \"consumedVariables\": []\n" +
            "}";

    private static final String EXPRESSION_KEY = "<<EXPRESSION>>";
    private final String id;
    private String title;
    private final List<String> branch;
    private final String nextStepId;
    private final String type;
    private final Map<String, Object> attributes;
    private final Map<String, Object> branchingGroups;
    private final List<Object> requests;
    private final List<Object> variables;
    private final Map<String, Object> translations;
    private Map<String, Object> manageInfoConfig;

    public ConversationStep(String id, String title, List<String> branch, String nextStepId, String type,
                            Map<String, Object> attributes, Map<String, Object> branchingGroups, List<Object> variables,
                            List<Object> requests, Map<String, Object> translations, Map<String, Object> manageInfoConfig) {
        this.id = id;
        this.title = title;
        this.branch = branch;
        this.nextStepId = nextStepId;
        this.type = type;
        this.attributes = attributes;
        this.branchingGroups = branchingGroups;
        this.variables = variables;
        this.requests = requests;
        this.translations = translations;
        this.manageInfoConfig = manageInfoConfig;
    }

    @SuppressWarnings("unchecked")
    public void setMessage(String message) {
        Map<String, Object> messageTemplate = (Map<String, Object>) attributes.get("messageTemplate");
        messageTemplate.put("message", message);
    }

    @SuppressWarnings("unchecked")
    public void addVariable(String variableName, String variableType, Object options, List<AIContextVariable> contextVariables) {
        Map<String, Object> form = (Map<String, Object>) attributes.get("form");
        List<Map<String, Object>> pages = (List<Map<String, Object>>) form.get("pages");
        List<Object> pageFields = (List<Object>) pages.getFirst().get("pageFields");
        pageFields.add(FieldJSONBuilder.get(variableName, variableType, options, contextVariables));
    }

    /**
     * Adds a variable with complete field structure to the step's form page fields.
     * This method uses ComplexFieldStructureBuilder.getCompleteFieldStructure() which properly handles
     * List and MultiField types by building their inner field definitions from AIContextVariable.subAIContextVariables.
     *
     * <p>Used by Inform a Person step to ensure List and MultiField variables are displayed correctly
     * with their complete nested structure.</p>
     *
     * @param variableName     The display name/label for the field
     * @param contextVariable  The AIContextVariable containing field type and structure information
     * @param contextVariables All available context variables for expression building
     */
    @SuppressWarnings("unchecked")
    public void addCompleteVariable(String variableName, AIContextVariable contextVariable, List<AIContextVariable> contextVariables) {
        Map<String, Object> form = (Map<String, Object>) attributes.get("form");
        List<Map<String, Object>> pages = (List<Map<String, Object>>) form.get("pages");
        List<Object> pageFields = (List<Object>) pages.getFirst().get("pageFields");

        Map<String, Object> fieldStructure = ComplexFieldStructureBuilder.getCompleteFieldStructure(variableName, contextVariable, contextVariables);
        if (fieldStructure != null) {
            pageFields.add(fieldStructure);
            LOGGER.debug("Added complete field structure for variable '{}'", variableName);
        } else {
            LOGGER.error("ComplexFieldStructureBuilder.getCompleteFieldStructure() returned null for '{}'", variableName);
        }
    }

    public void createVariable(String variableName, String variableType, Object options, boolean isRequired) {
        createVariable(variableName, variableType, options, isRequired, (FieldProperties) null);
    }

    public void createVariable(String variableName, String variableType, Object options, boolean isRequired, Object defaultValue) {
        FieldProperties props = defaultValue != null ? FieldProperties.withDefaultValue(defaultValue) : null;
        createVariable(variableName, variableType, options, isRequired, props);
    }

    /**
     * Creates a new variable field with optional field properties.
     *
     * @param variableName The display name/label for the field
     * @param variableType The field type (e.g., "Number", "Text", "PickOne")
     * @param options      Field options (e.g., PickOne options array)
     * @param isRequired   Whether the field is required
     * @param fieldProps   Optional field properties (defaultValue, synonyms, tooltip, visualWidth)
     */
    @SuppressWarnings("unchecked")
    public void createVariable(String variableName, String variableType, Object options, boolean isRequired, FieldProperties fieldProps) {
        Map<String, Object> form = (Map<String, Object>) attributes.get("form");
        List<Map<String, Object>> pages = (List<Map<String, Object>>) form.get("pages");
        List<Object> pageFields = (List<Object>) pages.getFirst().get("pageFields");
        pageFields.add(FieldJSONBuilder.getNewVariable(variableName, variableType, options, isRequired, fieldProps));
    }

    /**
     * Creates an Entity variable field and adds it to the step's form page fields.
     *
     * <p>This method is specifically for Entity fields which require special handling
     * with entityTypeDomain structure containing entity metadata (entityId, entityName, registry).</p>
     *
     * @param variableName   The display name/label for the Entity field
     * @param entityMetadata Entity metadata containing entityId, entityName, registry, and optionally invokerId
     * @param isRequired     Whether the field is required
     */
    @SuppressWarnings("unchecked")
    public void createEntityVariable(String variableName, Map<String, Object> entityMetadata, boolean isRequired) {
        LOGGER.debug("Creating Entity variable: name='{}', isRequired={}", variableName, isRequired);

        Map<String, Object> form = (Map<String, Object>) attributes.get("form");
        List<Map<String, Object>> pages = (List<Map<String, Object>>) form.get("pages");
        List<Object> pageFields = (List<Object>) pages.getFirst().get("pageFields");

        Map<String, Object> entityField = EntityFieldJSONBuilder.getNewEntityVariable(variableName, entityMetadata, isRequired);
        if (entityField != null) {
            pageFields.add(entityField);
            LOGGER.debug("Entity field '{}' added successfully", variableName);
        } else {
            LOGGER.error("EntityFieldJSONBuilder.getNewEntityVariable() returned null for '{}'", variableName);
        }
    }

    /**
     * Creates a List of Entity variable field and adds it to the step's form page fields.
     *
     * <p>This method creates a List field with an inner EntityReference field containing
     * the proper entityTypeDomain structure. Used when dataType is "List" with innerType "Entity".</p>
     *
     * <p>Example query: "ask for list of student entity"</p>
     *
     * @param variableName   The display name/label for the List field
     * @param entityMetadata Entity metadata for the inner Entity type
     * @param isRequired     Whether the field is required
     * @see EntityFieldJSONBuilder#getNewListOfEntityVariable
     */
    @SuppressWarnings("unchecked")
    public void createListOfEntityVariable(String variableName, Map<String, Object> entityMetadata, boolean isRequired) {
        LOGGER.debug("Creating List of Entity variable: name='{}', isRequired={}", variableName, isRequired);

        Map<String, Object> form = (Map<String, Object>) attributes.get("form");
        List<Map<String, Object>> pages = (List<Map<String, Object>>) form.get("pages");
        List<Object> pageFields = (List<Object>) pages.getFirst().get("pageFields");

        Map<String, Object> listEntityField = EntityFieldJSONBuilder.getNewListOfEntityVariable(variableName, entityMetadata, isRequired);
        if (listEntityField != null) {
            pageFields.add(listEntityField);
            LOGGER.debug("List of Entity field '{}' added successfully", variableName);
        } else {
            LOGGER.error("EntityFieldJSONBuilder.getNewListOfEntityVariable() returned null for '{}'", variableName);
        }
    }

    /**
     * Creates a MultiField with Entity subfield(s) and adds it to the step's form page fields.
     *
     * <p>This method creates a MultiField with NamedField entries. Entity subfields get the full
     * entityTypeDomain structure while non-Entity subfields use standard field types.</p>
     *
     * <p>Example query: "ask for multifield with student entity subfield"</p>
     *
     * @param variableName    The display name/label for the MultiField
     * @param processedFields List of processed field metadata containing name, dataType, and entityMetadata
     * @param isRequired      Whether the field is required
     * @see EntityFieldJSONBuilder#getNewMultiFieldWithEntityVariable
     */
    @SuppressWarnings("unchecked")
    public void createMultiFieldWithEntityVariable(String variableName, List<Map<String, Object>> processedFields, boolean isRequired) {
        LOGGER.debug("Creating MultiField with Entity variable: name='{}', fields count={}", variableName, processedFields.size());

        Map<String, Object> form = (Map<String, Object>) attributes.get("form");
        List<Map<String, Object>> pages = (List<Map<String, Object>>) form.get("pages");
        List<Object> pageFields = (List<Object>) pages.getFirst().get("pageFields");

        Map<String, Object> multiFieldEntity = EntityFieldJSONBuilder.getNewMultiFieldWithEntityVariable(variableName, processedFields, isRequired);
        if (multiFieldEntity != null) {
            pageFields.add(multiFieldEntity);
            LOGGER.debug("MultiField with Entity '{}' added successfully", variableName);
        } else {
            LOGGER.error("EntityFieldJSONBuilder.getNewMultiFieldWithEntityVariable() returned null for '{}'", variableName);
        }
    }

    @SuppressWarnings("unchecked")
    public void addRoles(List<String> roleIds) {
        List<Map<String, Object>> targetAudience = (List<Map<String, Object>>) attributes.get("targetAudience");
        if (targetAudience == null) {
            targetAudience = List.of(Map.of("roles", roleIds, "sendToConversationTimeline", true));
            attributes.put("targetAudience", targetAudience);
        } else {
            Map<String, Object> audience = targetAudience.getFirst();
            audience.put("roles", roleIds);
            audience.put("sendToConversationTimeline", true);
        }
    }

    @SuppressWarnings("unchecked")
    public void addPeopleVars(String peopleVar) {
        List<Map<String, Object>> targetAudience = (List<Map<String, Object>>) attributes.get("targetAudience");
        if (targetAudience == null) {
            Map<String, Object> audience = new HashMap<>();
            audience.put("peopleVars", Map.of(peopleVar, "com.krista.entity.system.Account"));
            audience.put("sendToConversationTimeline", true);
            targetAudience = List.of(audience);
            attributes.put("targetAudience", targetAudience);
        } else {
            Map<String, Object> audience = targetAudience.getFirst();
            Map<String, Object> peopleVars = (Map<String, Object>) audience.get("peopleVars");
            HashMap<String, Object> newAudience = new HashMap<>(audience);
            if (peopleVars == null) {
                newAudience.put("peopleVars", Map.of(peopleVar, "com.krista.entity.system.Account"));
            } else {
                HashMap<String, Object> newPeopleVars = new HashMap<>(peopleVars);
                newPeopleVars.put(peopleVar, "com.krista.entity.system.Account");
                newAudience.put("peopleVars", newPeopleVars);
            }
            newAudience.put("sendToConversationTimeline", true);
            attributes.put("targetAudience", List.of(newAudience));
        }
    }

    public void addLOOPVariable(String listVariable, List<AIContextVariable> contextVariables) {
        List<String> fieldNames = new LinkedList<>(Arrays.asList(listVariable.split("\\.")));
        attributes.put("collection", Constants.GSON.fromJson(COLLECTION.replaceAll("<<VARS_EXPRESSION>>", getSubVarsExpression(fieldNames, contextVariables, listVariable)), Map.class));
        attributes.put("currentIterationElement", "current.current " + fieldNames.getLast());
    }

    /**
     * Constructs a variable expression string with chained .get() calls for dot notation.
     * Handles Entity/MultiField subfields by splitting on dots.
     *
     * <p>Examples:</p>
     * <ul>
     *   <li>"Student" → vars.inScope("current").get("Student")</li>
     *   <li>"Student.name" → vars.inScope("current").get("Student").get("name")</li>
     *   <li>"Student.address.city" → vars.inScope("current").get("Student").get("address").get("city")</li>
     * </ul>
     *
     * @param variableName The variable name, possibly with dot notation for subfields
     * @return A formatted variable expression string with chained .get() calls
     */
    private static String getVarsExpression(String variableName) {
        List<String> fieldNames = new LinkedList<>(Arrays.asList(variableName.split("\\.")));
        StringBuilder expression = new StringBuilder("vars.inScope(\\\\\"current\\\\\")");
        fieldNames.forEach(field -> expression.append(".get(\\\\\"").append(field).append("\\\\\")"));
        return expression.toString();
    }

    @SuppressWarnings("unchecked")
    public void addCron(String cron) {
        List<Map<String, Object>> schedules = (List<Map<String, Object>>) attributes.get("schedules");
        schedules.getFirst().put("cron", cron);
    }

    /**
     * Converts a value object to a JSON string representation.
     * Handles String, List, Map, and other complex types.
     */
    private String convertValueToString(Object valueObj) {
        if (valueObj == null) {
            return null;
        }

        if (valueObj instanceof String) {
            return (String) valueObj;
        }

        // For List, Map, or other complex types, convert to JSON string
        try {
            return Constants.GSON.toJson(valueObj);
        } catch (Exception e) {
            LOGGER.warn("Failed to convert value to JSON string: {}", e.getMessage());
            return valueObj.toString();
        }
    }

    @SuppressWarnings("unchecked")
    public void setRequestInputExpressions(List<AIContextVariable> contextVariables, List<Map<String, Object>> inputs, Map<String, Object> optionsSettings) {
        if (inputs == null || inputs.isEmpty()) {
            return;
        }
        String zone = optionsSettings != null ? (String) optionsSettings.get("KristaTimeZone") : null;
        ZoneId zoneId = (zone != null && !zone.isBlank()) ? ZoneId.of(zone) : ZoneId.systemDefault();

        Map<String, Object> requestInputExpressions = (Map<String, Object>) attributes.get("requestInputExpressions");
        for (Map<String, Object> input : inputs) {
            Object valueObj = input.get("value");
            if (valueObj == null) continue;

            // Convert value to String (handle both String and complex types like List, Map)
            String value = convertValueToString(valueObj);
            if (value == null || value.isBlank()) continue;

            String valueType = (String) input.getOrDefault("valueType", "Text");
            valueType = valueType.substring(valueType.lastIndexOf('.') + 1);

            String matchedInput = (String) input.get("matchedInput");
            if (matchedInput == null || matchedInput.isBlank()) continue;

            if ("Variable".equals(input.get("type"))) {
                String resolvedValue = value;
                if (!isContextVariablePresent(contextVariables, value)) {
                    // Deep search: LLM may use leaf name instead of full dot-notation path
                    // e.g., "Agent Name" instead of "Opportunity.Agent Name"
                    String resolvedPath = findVariableInSubFields(contextVariables, value);
                    if (resolvedPath != null) {
                        LOGGER.info("Variable '{}' not found at top level, resolved to subfield path '{}'", value, resolvedPath);
                        resolvedValue = resolvedPath;
                    } else {
                        LOGGER.warn("Variable '{}' not found in context variables (top level or subfields), skipping for matchedInput '{}'", value, matchedInput);
                    }
                }
                if (isContextVariablePresent(contextVariables, resolvedValue)) {
                    List<String> fieldNames = new LinkedList<>(Arrays.asList(resolvedValue.split("\\.")));
                    String varsExpression = getSubVarsExpression(fieldNames, contextVariables, resolvedValue);
                    String yieldValue = YIELD_MAP.getOrDefault(valueType, "Text");
                    requestInputExpressions.put(matchedInput, Constants.GSON.fromJson(VARIABLE_INPUT.replaceAll("<<VARS_EXPRESSION>>", varsExpression)
                            .replaceAll("<<YIELD_VALUE>>", yieldValue), Map.class));
                }
            } else {
                // Format the expression value based on field type (same logic as ManageInfo)
                String expression = formatConstantExpression(value, valueType, zoneId);
                String language = getLanguageForFieldType(valueType);
                String yieldValue = YIELD_MAP.getOrDefault(valueType, "Text");

                // Build the expression map directly instead of using string replacement
                // to avoid JSON escaping issues with special characters in expression
                Map<String, Object> expressionMap = new HashMap<>();
                expressionMap.put("type", "Expression");
                expressionMap.put("expression", expression);
                expressionMap.put("yieldValue", yieldValue);
                expressionMap.put("language", language);
                expressionMap.put("consumedVariables", new ArrayList<>());

                requestInputExpressions.put(matchedInput, expressionMap);
            }
        }
        attributes.put("requestInputExpressions", requestInputExpressions);
    }

    /**
     * Deep searches for a variable name within subAIContextVariables of all top-level context variables.
     * Returns the full dot-notation path (e.g., "Opportunity.Agent Name") if found, null otherwise.
     */
    private static String findVariableInSubFields(List<AIContextVariable> contextVariables, String variableName) {
        if (contextVariables == null || variableName == null) return null;
        for (AIContextVariable var : contextVariables) {
            if (var.getSubAIContextVariables() != null) {
                for (AIContextVariable subVar : var.getSubAIContextVariables()) {
                    if (subVar.getName().equalsIgnoreCase(variableName)) {
                        return var.getName() + "." + subVar.getName();
                    }
                }
            }
        }
        return null;
    }

    /**
     * Determines the language type for a field type.
     * Text-based types use RichText, others use Constant.
     */
    private String getLanguageForFieldType(String fieldType) {
        return switch (fieldType.toLowerCase()) {
            case "text", "paragraph", "richtext", "label" -> "RichText";
            default -> "Constant";
        };
    }

    /**
     * Formats a constant expression value based on field type.
     * Applies the same formatting logic as ManageInfo's ExpressionFormatUtils.
     * Date/DateTime/Time values are converted to epoch milliseconds.
     */
    @SuppressWarnings("unchecked")
    private String formatConstantExpression(String value, String fieldType, ZoneId zoneId) {
        if (value == null || value.isBlank()) {
            return "";
        }

        String trimmedValue = value.trim();

        // Text-based types: use value as-is (RichText language handles it)
        if (fieldType.equalsIgnoreCase("Text") ||
                fieldType.equalsIgnoreCase("Paragraph") ||
                fieldType.equalsIgnoreCase("RichText") ||
                fieldType.equalsIgnoreCase("Label")) {
            return trimmedValue;
        }

        // Phone: expect format ({countryCode:X,nationalNumber:Y}) from LLM
        if (fieldType.equalsIgnoreCase("Phone")) {
            if (trimmedValue.startsWith("({") && trimmedValue.endsWith("})")) {
                return trimmedValue; // Already in correct format
            }
            // Fallback: extract digits
            String digits = trimmedValue.replaceAll("[^0-9]", "");
            return digits.isEmpty() ? "({countryCode:0,nationalNumber:0})" : "({countryCode:0,nationalNumber:" + digits + "})";
        }

        // List types: format as ([\"a\",\"b\",\"c\"])
        if (fieldType.equalsIgnoreCase("List")) {
            if (trimmedValue.startsWith("[") && trimmedValue.endsWith("]")) {
                return "(" + trimmedValue + ")";
            }
            // Comma-separated values
            if (trimmedValue.contains(",")) {
                String[] values = trimmedValue.split(",\\s*");
                StringBuilder sb = new StringBuilder("([");
                for (int i = 0; i < values.length; i++) {
                    if (i > 0) sb.append(",");
                    sb.append("\"").append(values[i].trim()).append("\"");
                }
                sb.append("])");
                return sb.toString();
            }
            // Single value
            return "([\"" + trimmedValue + "\"])";
        }

        // PickList/Checkboxes: format as ["option1","option2"]
        if (fieldType.equalsIgnoreCase("PickList") || fieldType.equalsIgnoreCase("Checkboxes")) {
            if (trimmedValue.startsWith("[") && trimmedValue.endsWith("]")) {
                return trimmedValue; // Already in array format
            }
            // Comma-separated values
            if (trimmedValue.contains(",")) {
                String[] values = trimmedValue.split(",\\s*");
                StringBuilder sb = new StringBuilder("[");
                for (int i = 0; i < values.length; i++) {
                    if (i > 0) sb.append(",");
                    sb.append("\"").append(values[i].trim()).append("\"");
                }
                sb.append("]");
                return sb.toString();
            }
            // Single value
            return "[\"" + trimmedValue + "\"]";
        }

        // MultiField, Entity: expect JSON object format from LLM
        if (fieldType.equalsIgnoreCase("MultiField") || fieldType.equalsIgnoreCase("Entity")) {
            // LLM should provide JSON object like {"field1":"value1","field2":123}
            // Return as-is if it's already a JSON object
            if (trimmedValue.startsWith("{") && trimmedValue.endsWith("}")) {
                return trimmedValue;
            }
            // Fallback: return empty object
            return "{}";
        }

        // Date/DateTime/Time: convert dd-MM-yyyy HH:mm:ss string to epoch milliseconds
        if (DateConversionUtils.isDateTimeField(fieldType)) {
            Long epoch = DateConversionUtils.convertWithZone(trimmedValue, zoneId);
            if (epoch != null) {
                return String.valueOf(epoch);
            }
            LOGGER.warn("Failed to convert date '{}' to epoch for field type '{}', using raw value", trimmedValue, fieldType);
            return trimmedValue;
        }

        // DateRange, DateTimeRange: LLM provides JSON object with dd-MM-yyyy HH:mm:ss strings
        // Convert from/to date strings to epoch milliseconds: ({from:epoch,to:epoch})
        if (fieldType.equalsIgnoreCase("DateRange") || fieldType.equalsIgnoreCase("DateTimeRange")) {
            if (trimmedValue.startsWith("{") && trimmedValue.endsWith("}")) {
                Map<String, Object> rangeMap = Constants.GSON.fromJson(trimmedValue, Map.class);
                String fromStr = rangeMap.get("from") != null ? rangeMap.get("from").toString() : null;
                String toStr = rangeMap.get("to") != null ? rangeMap.get("to").toString() : null;
                if (fromStr != null && toStr != null) {
                    Long fromEpoch = DateConversionUtils.convertWithZone(fromStr, zoneId);
                    Long toEpoch = DateConversionUtils.convertWithZone(toStr, zoneId);
                    if (fromEpoch != null && toEpoch != null) {
                        return "({from:" + fromEpoch + ",to:" + toEpoch + "})";
                    }
                }
            }
            // Already in correct ({from:...,to:...}) format
            if (trimmedValue.startsWith("({") && trimmedValue.endsWith("})")) {
                return trimmedValue;
            }
            // Fallback: return empty object
            return "({})";
        }

        // Field types that need quotes when using Constant language
        if (ManageInfoUtils.needsQuotesForConstant(fieldType)) {
            // Don't add quotes if already quoted
            if (trimmedValue.startsWith("\"") && trimmedValue.endsWith("\"")) {
                return trimmedValue;
            }
            return "\"" + trimmedValue + "\"";
        }

        // Numeric types, Switch, etc.: use value as-is
        return trimmedValue;
    }

    public void setRequest(Map<String, Object> request) {
        attributes.put("request", request);
    }

    public void setEntityRequest(Map<String, Object> entityRequest) {
        attributes.put("entityRequest", entityRequest);
    }

    public void removeRequest() {
        attributes.remove("request");
    }

    public void clearRequestInputExpressions() {
        attributes.put("requestInputExpressions", new HashMap<>());
    }

    public void setInvokerId(String invokerId) {
        attributes.put("extensionInvoker", invokerId);
    }

    public void addScheduleType(String scheduleType) {
        attributes.put("scheduleType", scheduleType);
    }

    public void setPaths(List<String> paths) {
        // Use LinkedHashMap to preserve the order of paths from LLM response
        // This is critical for Make A Decision steps where the last path is the default/else case
        LinkedHashMap<String, Object> pathMap = new LinkedHashMap<>();
        paths.forEach(path -> pathMap.put(path, "CS_DUMMY_STEP_ID"));
        branchingGroups.put("paths", pathMap);
    }

    public void setConditionType(String conditionType) {
        attributes.put("conditionType", conditionType);
    }

    public void setSwitchTypeCondition(String variableName) {
        if (variableName == null) {
            attributes.put(CONDITION, "");
        }
        String expression = EXPRESSION_SWITCH.replaceAll(EXPRESSION_KEY, getVarsExpression(variableName));
        attributes.put(CONDITION, Constants.GSON.fromJson(expression, Map.class));
    }

    public void setDataPresentCondition(List<String> pathBasedOnValuePresent) {
        List<Map<String, Object>> data = new ArrayList<>();
        pathBasedOnValuePresent.forEach(value -> data.add(getConditionalBranch(value)));
        attributes.put("dataPresentConditions", data);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> getConditionalBranch(String variableName) {
        String condition = CONDITION_BRANCH.replaceAll("<<VARIABLE_NAME>>", variableName).replaceAll(EXPRESSION_KEY, getVarsExpression(variableName));
        return Constants.GSON.fromJson(condition, Map.class);
    }

    @SuppressWarnings("unchecked")
    public void setCondition(Map<String, Object> expression) {
        Map<String, Object> mp = new HashMap<>();
        try {
            mp = Constants.GSON.fromJson(EXPRESSION, Map.class);
            if (expression == null) {
                mp.put("expression", "");
            } else {
                mp.put("expression", Constants.GSON.toJson(expression));
            }
        } catch (JsonSyntaxException e) {
            LOGGER.error("Failed to parse EXPRESSION as JSON: {}", e.getMessage(), e);
            mp.put("expression", "");
        }
        attributes.put(CONDITION, mp);
    }

    public void setLoopingType(String type) {
        attributes.put("loopingType", type);
    }

    public String getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public void setNewTitle(String newTitle) {
        this.title = newTitle;
    }

    public ConversationStep setTitle(String title) {
        return new ConversationStep(id, title, branch, nextStepId, type, attributes,
                branchingGroups, variables, requests, translations, manageInfoConfig);
    }

    public String getType() {
        return type;
    }

    public Map<String, Object> getAttributes() {
        return attributes;
    }

    public List<Object> getVariables() {
        return variables;
    }

    public void setSwitchConstant(String bool) {
        String expression = CONSTANT_EXPRESSION.replaceAll(EXPRESSION_KEY, bool);
        attributes.put(CONDITION, Constants.GSON.fromJson(expression, Map.class));
    }

    public void setMaxLoopCount(Object maxLoopCount) {
        int count = parseMaxLoopCount(maxLoopCount);
        attributes.put("maxLoopCount", Math.min(10000, Math.max(0, count)));
    }

    private int parseMaxLoopCount(Object maxLoopCount) {
        if (maxLoopCount instanceof Number number) {
            return number.intValue();
        } else if (maxLoopCount instanceof String str) {
            try {
                return Integer.parseInt(str);
            } catch (NumberFormatException e) {
                LOGGER.error("Invalid maxLoopCount value: {}", str);
            }
        }
        return 500;
    }


    @SuppressWarnings("unchecked")
    public void setSwitchVariable(String variableName) {
        Map<String, Object> mp = Constants.GSON.fromJson(VARIABLE_INPUT, Map.class);
        List<String> fieldNames = new LinkedList<>(Arrays.asList(variableName.split("\\.")));
        StringBuilder expression = new StringBuilder("vars.inScope(\"current\")");
        fieldNames.forEach(field -> expression.append(".get(\"").append(field).append("\")"));
        mp.put("expression", expression);
        mp.put("yieldValue", "Boolean");
        attributes.put(CONDITION, mp);
    }

    public List<String> getBranch() {
        return branch;
    }

    public Map<String, Object> getBranchingGroups() {
        return branchingGroups;
    }

    public void setInfoItems(List<Map<String, Object>> infoItems) {
        attributes.put("infoItems", infoItems);
    }

    /**
     * Sets the ManageInfoConfig for inline manage info operations.
     * Used by non-ManageInfo steps to perform preprocessing data operations.
     *
     * @param manageInfoConfig Map containing type, preProcessingItems, and postProcessingItems
     */
    public void setManageInfoConfig(Map<String, Object> manageInfoConfig) {
        this.manageInfoConfig = manageInfoConfig;
    }

    /**
     * Gets the ManageInfoConfig.
     *
     * @return ManageInfoConfig map or null if not set
     */
    public Map<String, Object> getManageInfoConfig() {
        return this.manageInfoConfig;
    }
}
