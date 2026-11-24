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
import app.krista.extensions.ai.studio_ai.service.LLMService;
import app.krista.extensions.ai.studio_ai.utils.StepUtils;
import app.krista.ksdk.entities.Entities;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.Constants.TITLE;
import static app.krista.extensions.ai.studio_ai.utils.StepUtils.findVariableByName;

public class InformAPersonStepBuilder implements StepJSONBuilder {

    private final String stepJSON;
    private static final String MESSAGE_KEY = "message";
    private static final String VARIABLES_KEY = "variables";
    private static final String ROLES_KEY = "roles";
    private static final Logger LOGGER = LoggerFactory.getLogger(InformAPersonStepBuilder.class);

    public InformAPersonStepBuilder(String stepJSON) {
        this.stepJSON = stepJSON;
    }

    @SuppressWarnings("unchecked")
    @Override
    public String get(Map<String, Object> context, List<AIContextVariable> contextVariables, Map<String, Object> options, String query, LLMService llmService, Entities registry) {
        Gson gson = new GsonBuilder()
                .registerTypeAdapter(ConversationStep.class, new ConversationStepDeserializer())
                .disableHtmlEscaping()
                .create();
        ConversationStep conversationStep = gson.fromJson(stepJSON, ConversationStep.class);

        try {
            handleMessage(context, conversationStep, contextVariables);
            handleVariables(context, contextVariables, conversationStep);
            handleRoles(context, options, conversationStep);
            String title = (String) context.get(TITLE);
            conversationStep.setNewTitle(title);

            LOGGER.info("Successfully built step: {}", conversationStep.getTitle());
            return gson.toJson(conversationStep);

        } catch (Exception e) {
            LOGGER.error("Failed to build step: {}", e.getMessage(), e);
            return gson.toJson(conversationStep); // Return the step in its current state if an exception occurs
        }
    }

    private void handleMessage(Map<String, Object> context, ConversationStep conversationStep, List<AIContextVariable> contextVariables) {
        String message = (String) context.get(MESSAGE_KEY);
        message = StepUtils.processMessage(message, contextVariables);
        message = wrapInMessageTemplate(message);
        LOGGER.info("Setting message: {}", message);
        conversationStep.setMessage(message);
    }

    private String wrapInMessageTemplate(String message) {
        if (message != null && !message.contains("<messageTemplate>")) {
            return "<messageTemplate><p align=\"left\">" + message + "</p></messageTemplate>";
        }
        return message;
    }

    @SuppressWarnings("unchecked")
    private void handleVariables(Map<String, Object> context, List<AIContextVariable> contextVariables, ConversationStep conversationStep) {
        List<String> variableNames = (List<String>) context.get(VARIABLES_KEY);
        if (variableNames != null) {
            LOGGER.info("Processing variables for Inform A Person Step: {}", variableNames);
            for (String variableName : variableNames) {
                AIContextVariable variable = getVariable(contextVariables, variableName);
                if (variable != null) {
                    // Use new method that builds complete field structures for List and MultiField
                    conversationStep.addCompleteVariable(variableName, variable, contextVariables);
                    LOGGER.info("Added variable: {} with type: {}", variableName, variable.getFieldType());
                } else {
                    LOGGER.warn("Variable not found: {}", variableName);
                }
            }
        } else {
            LOGGER.warn("No variables found in context.");
        }
    }

    @SuppressWarnings("unchecked")
    private void handleRoles(Map<String, Object> context, Map<String, Object> options, ConversationStep conversationStep) {
        List<String> roles = (List<String>) context.get(ROLES_KEY);
        Map<String, String> rolesMap = (Map<String, String>) options.get(ROLES_KEY);
        List<String> roleIds = new ArrayList<>();

        if (roles != null) {
            LOGGER.info("Processing roles: {}", roles);
            for (String role : roles) {
                String roleId = rolesMap.get(role);
                if (roleId != null && roleId.startsWith("defnRole_")) {
                    roleIds.add(roleId);
                } else {
                    LOGGER.warn("Role not found or invalid: {}", role);
                }
            }
            conversationStep.addRoles(roleIds);

            if (roles.isEmpty() || roles.contains("env.active user")) {
                conversationStep.addPeopleVars("env.active user");
                LOGGER.info("Added people var: env.active user");
            }

            if (roles.contains("env.conversation initiator")) {
                conversationStep.addPeopleVars("env.conversation initiator");
                LOGGER.info("Added people var: env.conversation initiator");
            }
        } else {
            LOGGER.warn("No roles found in context.");
        }
    }

    private AIContextVariable getVariable(List<AIContextVariable> variables, String variableName) {
        if (variables == null || variableName == null || variableName.isBlank()) {
            return null;
        }
        List<String> fieldNames = Arrays.asList(variableName.split("\\."));
        AIContextVariable parentVariable = findVariableByName(variables, fieldNames.getFirst());

        for (int i = 1; parentVariable != null && i < fieldNames.size(); i++) {
            String currentField = fieldNames.get(i);
            List<AIContextVariable> subVariables = parentVariable.getSubAIContextVariables();
            if (subVariables == null) {
                return null;
            }
            parentVariable = parentVariable.getSubAIContextVariables().stream()
                    .filter(subField -> subField.getName().equalsIgnoreCase(currentField))
                    .findFirst()
                    .orElse(null);
        }
        return parentVariable;
    }
}
