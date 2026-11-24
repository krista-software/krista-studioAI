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
 * Step builder for "Person Makes A Request" step (CST_1010).
 *
 * <p>This step begins a conversation and creates fields for user input.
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
public class PersonMakesARequestStepBuilder implements StepJSONBuilder {

    private final String stepJSON;
    private static final String MESSAGE_KEY = "message";
    private static final String VARIABLES_KEY = "variables";
    private static final String PATHS = "paths";
    private static final Logger LOGGER = LoggerFactory.getLogger(PersonMakesARequestStepBuilder.class);

    public PersonMakesARequestStepBuilder(String stepJSON) {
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
            handleMessage(context, step, contextVariables);
            // Pass options (optionsSettings) and contextVariables to handleVariables for entity metadata and variable default support
            handleVariables(context, step, contextVariables, options, registry);
            handlePaths(context, step);
            String title = (String) context.get(TITLE);
            step.setNewTitle(title);

            LOGGER.info("Successfully built step: {}", step.getTitle());
            return gson.toJson(step);

        } catch (Exception e) {
            LOGGER.error("Error occurred while building ConversationStep for query: {}. Error: {}", query, e.getMessage(), e);
            return gson.toJson(step); // Return the step in its current state if an error occurs
        }
    }

    private void handleMessage(Map<String, Object> context, ConversationStep step, List<AIContextVariable> contextVariables) {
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
     *   <li>All Lists (including List of Entity) → {@link ComplexFieldVariableBuilder#buildListVariable}</li>
     *   <li>All MultiFields (including with Entity subfields) → {@link ComplexFieldVariableBuilder#buildMultiFieldVariable}</li>
     *   <li>Regular fields: all other types → {@link ConversationStep#createVariable}</li>
     * </ol>
     *
     * @param context         LLM response context containing variables
     * @param step            ConversationStep to add variables to
     * @param optionsSettings Options settings containing entity metadata
     * @param registry        Entities registry for KSDK operations
     */
    @SuppressWarnings("unchecked")
    private void handleVariables(Map<String, Object> context, ConversationStep step,
                                  List<AIContextVariable> contextVariables,
                                  Map<String, Object> optionsSettings, Entities registry) {
        List<Map<String, Object>> variableNames = (List<Map<String, Object>>) context.get(VARIABLES_KEY);
        if (variableNames != null) {
            LOGGER.info("Processing {} variables", variableNames.size());

            // Create EntityService for entity metadata lookup
            EntityService entityService = new EntityService(registry);

            for (Map<String, Object> variable : variableNames) {
                String varName = (String) variable.get("name");
                String varType = (String) variable.get("dataType");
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
                @SuppressWarnings("unchecked")
                Map<String, Object> rawAttributes = variable.get("attributes") instanceof Map
                    ? (Map<String, Object>) variable.get("attributes")
                    : null;
                Map<String, Object> validatedAttributes = FieldAttributeValidator.validate(varType, rawAttributes);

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
                        varName, variable.get("defaultValue"), tooltip, visualWidth, displayLabel, variable.get("synonyms"),
                        validatedAttributes != null ? validatedAttributes.size() : 0);

                if (varName == null || varType == null) {
                    LOGGER.warn("Invalid variable found: name or dataType is null.");
                    continue;
                }

                // Priority 1: Simple Entity
                if (EntityVariableHelper.isEntityType(varType)) {
                    int countBefore = ComplexFieldPropertyApplicator.getPageFieldCount(step);
                    EntityVariableHelper.handleEntityVariable(step, varName, options, isRequired, optionsSettings, entityService);
                    ComplexFieldPropertyApplicator.applyFieldPropertiesToLastAdded(step, fieldProps, countBefore);
                }
                // Priority 2: All Lists (including List of Entity) — full inner-field attribute support
                else if (EntityVariableHelper.isListType(varType)) {
                    LOGGER.info("Detected List variable: {}", varName);
                    try {
                        Map<String, Object> fieldMap = ComplexFieldVariableBuilder.buildListVariable(varName, options, isRequired, fieldProps, optionsSettings, entityService);
                        ComplexFieldVariableBuilder.addComplexField(step, fieldMap);
                        LOGGER.info("Added List variable: {} with fieldProps: {}", varName, fieldProps.hasAnyProperty());
                    } catch (Exception e) {
                        LOGGER.warn("ComplexFieldVariableBuilder.buildListVariable failed for '{}', falling back to createVariable: {}", varName, e.getMessage());
                        step.createVariable(varName, varType, options, isRequired, fieldProps);
                    }
                }
                // Priority 3: All MultiFields (including with Entity subfields) — full inner-field attribute support
                else if (EntityVariableHelper.isMultiFieldType(varType)) {
                    LOGGER.info("Detected MultiField variable: {}", varName);
                    try {
                        Map<String, Object> fieldMap = ComplexFieldVariableBuilder.buildMultiFieldVariable(varName, options, isRequired, fieldProps, optionsSettings, entityService);
                        ComplexFieldVariableBuilder.addComplexField(step, fieldMap);
                        LOGGER.info("Added MultiField variable: {} with fieldProps: {}", varName, fieldProps.hasAnyProperty());
                    } catch (Exception e) {
                        LOGGER.warn("ComplexFieldVariableBuilder.buildMultiFieldVariable failed for '{}', falling back to createVariable: {}", varName, e.getMessage());
                        step.createVariable(varName, varType, options, isRequired, fieldProps);
                    }
                }
                // Priority 4: Regular variable handling with optional field properties
                else {
                    step.createVariable(varName, varType, options, isRequired, fieldProps);
                    LOGGER.info("Added variable: {} of type: {} with fieldProps: {}", varName, varType, fieldProps.hasAnyProperty());
                }
            }
        } else {
            LOGGER.warn("No variables found in the context for key: {}", VARIABLES_KEY);
        }
    }

    @SuppressWarnings("unchecked")
    private void handlePaths(Map<String, Object> context, ConversationStep step) {
        List<Object> contextPaths = (List<Object>) context.get(PATHS);
        if (contextPaths != null) {
            List<String> paths = new ArrayList<>();
            for (Object path : contextPaths) {
                paths.add(String.valueOf(path));
            }
            step.setPaths(paths);
            LOGGER.info("Paths set: {}", paths);
        } else {
            LOGGER.warn("No paths found in the context for key: {}", PATHS);
        }
    }

}
