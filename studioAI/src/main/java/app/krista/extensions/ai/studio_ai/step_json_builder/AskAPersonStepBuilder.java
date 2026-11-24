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

import app.krista.extensions.ai.studio_ai.deserializers.ConversationStepDeserializer;
import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import app.krista.extensions.ai.studio_ai.dto.ConversationStep;
import app.krista.extensions.ai.studio_ai.service.EntityService;
import app.krista.extensions.ai.studio_ai.service.LLMService;
import app.krista.extensions.ai.studio_ai.utils.StepUtils;
import app.krista.ksdk.entities.Entities;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.Constants.TITLE;

/**
 * Step builder for "Ask A Person" step (CST_1040).
 *
 * <p>This step asks a person for input and creates fields for user response.
 * Supports both regular field types (Text, Number, etc.) and Entity fields.</p>
 *
 * <p><b>Variable Routing:</b></p>
 * <ol>
 *   <li>Simple Entity → {@link EntityVariableHelper#handleEntityVariable}</li>
 *   <li>All Lists (including List of Entity) → {@link ComplexFieldVariableBuilder#buildListVariable}</li>
 *   <li>All MultiFields (including with Entity subfields) → {@link ComplexFieldVariableBuilder#buildMultiFieldVariable}</li>
 *   <li>Regular fields → {@link ConversationStep#createVariable}</li>
 * </ol>
 *
 * @see EntityVariableHelper
 * @see ComplexFieldVariableBuilder
 */
public class AskAPersonStepBuilder implements StepJSONBuilder {

    private final String stepJSON;
    private static final String MESSAGE_KEY = "message";
    private static final String VARIABLES_KEY = "variables";
    private static final String ROLES_KEY = "roles";
    private static final String PATHS = "paths";
    private static final Logger LOGGER = LoggerFactory.getLogger(AskAPersonStepBuilder.class);

    public AskAPersonStepBuilder(String stepJSON) {
        this.stepJSON = stepJSON;
    }

    @SuppressWarnings("unchecked")
    @Override
    public String get(Map<String, Object> context, List<AIContextVariable> contextVariables, Map<String, Object> options, String query, LLMService llmService, Entities registry) {
        Gson gson = new GsonBuilder()
                .registerTypeAdapter(ConversationStep.class, new ConversationStepDeserializer())
                .disableHtmlEscaping()
                .create();
        ConversationStep step = gson.fromJson(stepJSON, ConversationStep.class);
        try {
            populateMessage(context, step, contextVariables);
            populateVariables(context, step, contextVariables, options, registry);
            populateRoles(context, options, step);
            populatePeopleVars(context, step);
            populatePaths(context, step);
            String title = (String) context.get(TITLE);
            step.setNewTitle(title);
            return gson.toJson(step);
        } catch (Exception cause) {
            LOGGER.error("Error while processing ConversationStep: {}", cause);
            return gson.toJson(step);
        }
    }

    private void populateMessage(Map<String, Object> context, ConversationStep step, List<AIContextVariable> contextVariables) {
        String message = (String) context.get(MESSAGE_KEY);
        message = StepUtils.processMessage(message, contextVariables);
        message = wrapInMessageTemplate(message);
        step.setMessage(message);
        LOGGER.info("Message set: {}", message);
    }

    private String wrapInMessageTemplate(String message) {

        if (message != null && !message.contains("<messageTemplate>")) {

            return "<messageTemplate><p align=\"left\">" + message + "</p></messageTemplate>";
        }
        return message;
    }

    /**
     * Handles variable creation for the step, including special handling for Entity fields.
     *
     * <p>Variable handling priority:</p>
     * <ol>
     *   <li>Simple Entity: dataType "Entity" → {@link EntityVariableHelper#handleEntityVariable}</li>
     *   <li>List of Entity: dataType "List" with innerType "Entity" → {@link EntityVariableHelper#handleListOfEntityVariable}</li>
     *   <li>MultiField with Entity: dataType "MultiField" with Entity subfield(s) → {@link EntityVariableHelper#handleMultiFieldWithEntityVariable}</li>
     *   <li>List (non-Entity): dataType "List" with non-Entity inner type → {@link ComplexFieldVariableBuilder#buildListVariable}</li>
     *   <li>MultiField (non-Entity): dataType "MultiField" with no Entity subfields → {@link ComplexFieldVariableBuilder#buildMultiFieldVariable}</li>
     *   <li>Regular fields: all other types → {@link ConversationStep#createVariable}</li>
     * </ol>
     *
     * @param context          LLM response context containing variables
     * @param step             ConversationStep to add variables to
     * @param contextVariables List of context variables (for Variable-type default values)
     * @param optionsSettings  Options settings containing entity metadata
     * @param registry         Entities registry for KSDK operations
     */
    @SuppressWarnings("unchecked")
    private void populateVariables(Map<String, Object> context, ConversationStep step,
                                   List<AIContextVariable> contextVariables,
                                   Map<String, Object> optionsSettings, Entities registry) {
        List<Map<String, Object>> variableNames = (List<Map<String, Object>>) context.get(VARIABLES_KEY);
        if (variableNames != null) {
            LOGGER.info("Processing {} variables", variableNames.size());

            // Create EntityService for entity metadata lookup
            EntityService entityService = new EntityService(registry);

            for (Map<String, Object> variable : variableNames) {
                String name = (String) variable.get("name");
                String dataType = (String) variable.get("dataType");
                Object options = variable.get("options");
                Object isRequiredObj = variable.getOrDefault("isRequired", "true");
                boolean isRequired = Boolean.parseBoolean(isRequiredObj.toString().trim());

                // Extract optional field properties safely
                Object tooltipObj = variable.get("tooltip");
                Object visualWidthObj = variable.get("visualWidth");
                Object displayLabelObj = variable.get("displayLabel");
                String tooltip = tooltipObj instanceof String ? (String) tooltipObj : null;
                String visualWidth = visualWidthObj instanceof String ? (String) visualWidthObj : null;
                String displayLabel = displayLabelObj instanceof String ? (String) displayLabelObj : null;

                // Extract and validate attributes with null safety
                Map<String, Object> rawAttributes = variable.get("attributes") instanceof Map
                        ? (Map<String, Object>) variable.get("attributes")
                        : null;
                Map<String, Object> validatedAttributes = FieldAttributeValidator.validate(dataType, rawAttributes);

                FieldProperties fieldProps = FieldProperties.builder()
                        .defaultValue(variable.get("defaultValue"))
                        .defaultValueType(variable.get("defaultValueType"))
                        .synonyms(variable.get("synonyms"))
                        .tooltip(tooltip)
                        .visualWidth(visualWidth)
                        .displayLabel(displayLabel)
                        .allowContextLookup(variable.get("allowContextLookup"))
                        .attributes(validatedAttributes)
                        .contextVariables(contextVariables)
                        .build();

                LOGGER.info("Extracted fieldProps for {}: defaultValue={}, tooltip={}, visualWidth={}, displayLabel={}, synonyms={}, attributes={}",
                        name, variable.get("defaultValue"), tooltip, visualWidth, displayLabel, variable.get("synonyms"),
                        validatedAttributes != null ? validatedAttributes.size() : 0);

                if (name == null || dataType == null) {
                    LOGGER.warn("Invalid variable encountered: name or dataType is null");
                    continue;
                }

                // Priority 1: Simple Entity
                if (EntityVariableHelper.isEntityType(dataType)) {
                    int countBefore = ComplexFieldPropertyApplicator.getPageFieldCount(step);
                    EntityVariableHelper.handleEntityVariable(step, name, options, isRequired, optionsSettings, entityService);
                    ComplexFieldPropertyApplicator.applyFieldPropertiesToLastAdded(step, fieldProps, countBefore);
                }
                // Priority 2: All Lists (including List of Entity) — full inner-field attribute support
                else if (EntityVariableHelper.isListType(dataType)) {
                    LOGGER.info("Detected List variable: {}", name);
                    try {
                        Map<String, Object> fieldMap = ComplexFieldVariableBuilder.buildListVariable(name, options, isRequired, fieldProps, optionsSettings, entityService);
                        ComplexFieldVariableBuilder.addComplexField(step, fieldMap);
                        LOGGER.info("Added List variable: {} with fieldProps: {}", name, fieldProps.hasAnyProperty());
                    } catch (Exception e) {
                        LOGGER.warn("ComplexFieldVariableBuilder.buildListVariable failed for '{}', falling back to createVariable: {}", name, e.getMessage());
                        step.createVariable(name, dataType, options, isRequired, fieldProps);
                    }
                }
                // Priority 3: All MultiFields (including with Entity subfields) — full inner-field attribute support
                else if (EntityVariableHelper.isMultiFieldType(dataType)) {
                    LOGGER.info("Detected MultiField variable: {}", name);
                    try {
                        Map<String, Object> fieldMap = ComplexFieldVariableBuilder.buildMultiFieldVariable(name, options, isRequired, fieldProps, optionsSettings, entityService);
                        ComplexFieldVariableBuilder.addComplexField(step, fieldMap);
                        LOGGER.info("Added MultiField variable: {} with fieldProps: {}", name, fieldProps.hasAnyProperty());
                    } catch (Exception e) {
                        LOGGER.warn("ComplexFieldVariableBuilder.buildMultiFieldVariable failed for '{}', falling back to createVariable: {}", name, e.getMessage());
                        step.createVariable(name, dataType, options, isRequired, fieldProps);
                    }
                }
                // Priority 4: Regular variable handling with optional field properties
                else {
                    step.createVariable(name, dataType, options, isRequired, fieldProps);
                    LOGGER.info("Added variable: {} of type: {} with fieldProps: {}", name, dataType, fieldProps.hasAnyProperty());
                }
            }
        } else {
            LOGGER.warn("No variables found in context for Ask a Person: {}", VARIABLES_KEY);
        }
    }

    @SuppressWarnings("unchecked")
    private void populateRoles(Map<String, Object> context, Map<String, Object> options, ConversationStep step) {
        List<String> roles = (List<String>) context.get(ROLES_KEY);
        Map<String, String> rolesMap = (Map<String, String>) options.get(ROLES_KEY);

        if (roles != null && rolesMap != null) {
            List<String> roleIds = new ArrayList<>();
            for (String role : roles) {
                String roleId = rolesMap.get(role);
                if (roleId != null && !roleId.isBlank() && roleId.startsWith("defnRole_")) {
                    roleIds.add(roleId);
                } else {
                    LOGGER.warn("Role ID is null or does not start with 'defnRole_' for role: {}", role);
                }
            }
            if (!roleIds.isEmpty()) {
                step.addRoles(roleIds);
            }
        } else {
            LOGGER.warn("No roles or rolesMap found in context for roles: {}", roles);
        }
    }

    @SuppressWarnings("unchecked")
    private void populatePeopleVars(Map<String, Object> context, ConversationStep step) {
        List<String> roles = (List<String>) context.get(ROLES_KEY);

        if (roles != null) {
            if (roles.isEmpty() || roles.contains("env.active user")) {
                step.addPeopleVars("env.active user");
            }
            if (roles.contains("env.conversation initiator")) {
                step.addPeopleVars("env.conversation initiator");
            }
        } else {
            LOGGER.info("No roles found for peopleVars");
        }
    }

    @SuppressWarnings("unchecked")
    private void populatePaths(Map<String, Object> context, ConversationStep step) {
        List<Object> contextPaths = (List<Object>) context.get(PATHS);
        if (contextPaths != null) {
            List<String> paths = new ArrayList<>();
            for (Object path : contextPaths) {
                paths.add(String.valueOf(path));
            }
            step.setPaths(paths);
            LOGGER.info("Paths set: {}", paths);
        } else {
            LOGGER.warn("No paths found in context for key: {}", PATHS);
        }
    }

}