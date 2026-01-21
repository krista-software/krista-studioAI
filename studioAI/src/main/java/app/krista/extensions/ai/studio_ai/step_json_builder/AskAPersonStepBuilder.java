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
import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.Constants.TITLE;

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
                .create();
        ConversationStep step = gson.fromJson(stepJSON, ConversationStep.class);
        try {
            populateMessage(context, step, contextVariables);
            populateVariables(context, step);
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
        step.setMessage(message);
        LOGGER.info("Message set: {}", message);
    }

    @SuppressWarnings("unchecked")
    private void populateVariables(Map<String, Object> context, ConversationStep step) {
        List<Map<String, String>> variableNames = (List<Map<String, String>>) context.get(VARIABLES_KEY);
        if (variableNames != null) {
            for (Map<String, String> variable : variableNames) {
                String name = variable.get("name");
                String dataType = variable.get("dataType");
                Object options = variable.get("options");
                Object isRequiredObj = variable.getOrDefault("isRequired", "true");
                boolean isRequired = Boolean.parseBoolean(isRequiredObj.toString().trim());

                if (name != null && dataType != null) {
                    step.createVariable(name, dataType, options, isRequired);
                    LOGGER.info("Added variable: {} of type: {}", name, dataType);
                } else {
                    LOGGER.warn("Invalid variable encountered: name or dataType is null");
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