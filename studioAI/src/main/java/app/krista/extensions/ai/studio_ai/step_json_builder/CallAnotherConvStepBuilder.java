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
import app.krista.ksdk.entities.Entities;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Step JSON builder for Call Another Conversation (CST_1075) step type.
 * Implements {@link StepJSONBuilder} to construct the final step JSON from LLM output.
 *
 * <p>Handles two modes:</p>
 * <ul>
 *   <li><b>Inline</b> (beginASeparateConversation=false): includes inputVariableMapping
 *       with Expression objects and outputVariableMapping</li>
 *   <li><b>Separate</b> (beginASeparateConversation=true): no variable mappings</li>
 * </ul>
 *
 * <p>Expression objects for inputVariableMapping are built using
 * {@link CallAnotherConvExpressionBuilder} which delegates to existing
 * utility classes (ExpressionFormatUtils, KristaFieldTypeMap, ManageInfoUtils).</p>
 */
public class CallAnotherConvStepBuilder implements StepJSONBuilder {

    private static final Logger LOGGER = LoggerFactory.getLogger(CallAnotherConvStepBuilder.class);

    private static final String CONVERSATION_NAME = "conversationName";
    private static final String CHANNEL_NAME = "channelName";
    private static final String CHANNEL_ID = "channelId";
    private static final String BEGIN_A_SEPARATE_CONVERSATION = "beginASeparateConversation";
    private static final String SKIP_STEP_IF_VALUES_AVAILABLE = "skipStepIfValuesAvailable";
    private static final String INPUT_VARIABLE_MAPPING = "inputVariableMapping";
    private static final String OUTPUT_VARIABLE_MAPPING = "outputVariableMapping";
    private static final String TITLE = "title";

    private final String stepJSON;
    private final Gson gson;

    /**
     * Creates a new builder with the template step JSON.
     *
     * @param stepJSON the template step JSON to populate with LLM output
     */
    public CallAnotherConvStepBuilder(String stepJSON) {

        this.stepJSON = stepJSON;
        this.gson = new GsonBuilder()
                .registerTypeAdapter(ConversationStep.class, new ConversationStepDeserializer())
                .create();
    }

    /**
     * Builds the final Call Another Conversation step JSON from LLM output.
     *
     * @param context          parsed LLM response containing conversation config
     * @param contextVariables available context variables for variable resolution
     * @param optionsSettings  system data including conversation metadata
     * @param query            the confirmed query from Phase 1
     * @param llmService       LLM service (unused for this step type)
     * @param registry         entities registry (unused for this step type)
     * @return the final step JSON string
     */
    @Override
    @SuppressWarnings("unchecked")
    public String get(Map<String, Object> context, List<AIContextVariable> contextVariables,
                      Map<String, Object> optionsSettings, String query,
                      LLMService llmService, Entities registry) {

        LOGGER.info("Building Call Another Conversation step JSON");

        ConversationStep step = gson.fromJson(stepJSON, ConversationStep.class);
        Map<String, Object> attributes = step.getAttributes();

        if (attributes == null) {

            attributes = new LinkedHashMap<>();
        }

        setConversationAttributes(context, attributes, optionsSettings);
        setVariableMappings(context, attributes, contextVariables, optionsSettings);
        setTitle(context, step);

        String result = gson.toJson(step);
        LOGGER.info("Call Another Conversation step JSON built successfully");
        return result;
    }

    /**
     * Sets core conversation attributes: conversationName, channelName, channelId,
     * beginASeparateConversation, and skipStepIfValuesAvailable.
     *
     * @param context    the LLM output map
     * @param attributes the step attributes map to populate
     */
    @SuppressWarnings("unchecked")
    private void setConversationAttributes(Map<String, Object> context, Map<String, Object> attributes,
                                           Map<String, Object> optionsSettings) {

        String convName = getStringValue(context, CONVERSATION_NAME);
        attributes.put(CONVERSATION_NAME, convName);
        attributes.put(CHANNEL_NAME, getStringValue(context, CHANNEL_NAME));
        attributes.put(BEGIN_A_SEPARATE_CONVERSATION, getBooleanValue(context, BEGIN_A_SEPARATE_CONVERSATION));
        attributes.put(SKIP_STEP_IF_VALUES_AVAILABLE, getBooleanValue(context, SKIP_STEP_IF_VALUES_AVAILABLE));

        String resolvedChannelId = resolveChannelId(convName, optionsSettings);
        if (resolvedChannelId != null) {
            attributes.put(CHANNEL_ID, resolvedChannelId);
            LOGGER.info("Resolved channelId '{}' for conversation '{}'", resolvedChannelId, convName);
        } else {
            attributes.put(CHANNEL_ID, getStringValue(context, CHANNEL_ID));
            LOGGER.warn("Could not resolve channelId for conversation '{}' — using LLM-provided value", convName);
        }

        LOGGER.info("Set conversation attributes: conversation='{}', channel='{}', separate={}, skip={}",
                attributes.get(CONVERSATION_NAME), attributes.get(CHANNEL_NAME),
                attributes.get(BEGIN_A_SEPARATE_CONVERSATION), attributes.get(SKIP_STEP_IF_VALUES_AVAILABLE));
    }

    /**
     * Looks up the real topicId (channelId) from pre-loaded conversations by matching conversation name.
     */
    @SuppressWarnings("unchecked")
    private String resolveChannelId(String convName, Map<String, Object> optionsSettings) {

        Object cached = optionsSettings.get("conversations");
        if (!(cached instanceof List<?> list) || list.isEmpty() || convName == null || convName.isBlank()) {
            return null;
        }

        for (Object item : list) {
            if (!(item instanceof Map<?, ?> conv)) continue;
            String name = (String) ((Map<String, Object>) conv).get("conversationName");
            if (convName.equalsIgnoreCase(name)) {
                return (String) ((Map<String, Object>) conv).get("topicId");
            }
        }

        return null;
    }

    /**
     * Sets inputVariableMapping and outputVariableMapping on the step attributes.
     * For separate mode, ensures no input mapping and empty output mapping.
     *
     * @param context          the LLM output map
     * @param attributes       the step attributes map to populate
     * @param contextVariables available context variables for expression building
     * @param optionsSettings  system data for expression building
     */
    @SuppressWarnings("unchecked")
    private void setVariableMappings(Map<String, Object> context, Map<String, Object> attributes,
                                     List<AIContextVariable> contextVariables,
                                     Map<String, Object> optionsSettings) {

        boolean isSeparate = getBooleanValue(context, BEGIN_A_SEPARATE_CONVERSATION);

        if (isSeparate) {

            attributes.put(OUTPUT_VARIABLE_MAPPING, new LinkedHashMap<>());
            LOGGER.info("Separate mode — no variable mappings");
            return;
        }

        Object inputMapping = context.get(INPUT_VARIABLE_MAPPING);
        if (inputMapping instanceof Map<?, ?> inputMap) {

            validateMappingKeysAgainstChildVariables((Map<String, Object>) inputMap, optionsSettings, "input");
            Map<String, Object> builtMapping = CallAnotherConvExpressionBuilder
                    .buildInputVariableMapping((Map<String, Object>) inputMap, contextVariables, optionsSettings);
            attributes.put(INPUT_VARIABLE_MAPPING, builtMapping);
            LOGGER.info("Built inputVariableMapping with {} entries", builtMapping.size());
        }

        Object outputMapping = context.get(OUTPUT_VARIABLE_MAPPING);
        if (outputMapping instanceof Map<?, ?>) {

            attributes.put(OUTPUT_VARIABLE_MAPPING, outputMapping);
            LOGGER.info("Set outputVariableMapping with {} entries", ((Map<?, ?>) outputMapping).size());
        } else {

            attributes.put(OUTPUT_VARIABLE_MAPPING, new LinkedHashMap<>());
        }
    }

    /**
     * Sets the step title from LLM output.
     *
     * @param context the LLM output map
     * @param step    the conversation step to set title on
     */
    private void setTitle(Map<String, Object> context, ConversationStep step) {

        String title = getStringValue(context, TITLE);
        if (title != null && !title.isEmpty()) {

            step.setNewTitle(title);
            LOGGER.info("Set step title: '{}'", title);
        }
    }

    /**
     * Safely extracts a string value from a map.
     *
     * @param map the source map
     * @param key the key to look up
     * @return the string value, or empty string if not found
     */
    private String getStringValue(Map<String, Object> map, String key) {

        Object value = map.get(key);
        return value != null ? value.toString() : "";
    }

    /**
     * Validates that mapping parameter names exist in the pre-loaded child conversation variables.
     * Logs a WARNING for unrecognized names but does not fail — the LLM may have valid reasons.
     *
     * @param mapping         the LLM-provided mapping (paramName → expression details)
     * @param optionsSettings contains "childConversationVariables" if fetched during analysis
     * @param direction       "input" or "output" for logging context
     */
    private void validateMappingKeysAgainstChildVariables(Map<String, Object> mapping,
                                                          Map<String, Object> optionsSettings,
                                                          String direction) {

        Object childVarsObj = optionsSettings.get("childConversationVariables");
        if (!(childVarsObj instanceof app.krista.extensions.ai.studio_ai.dto.ChildConversationVariables childVars)) {

            return;
        }

        var expectedVars = "input".equals(direction) ? childVars.getInputs() : childVars.getOutputs();
        if (expectedVars == null || expectedVars.isEmpty()) {

            return;
        }

        for (String paramName : mapping.keySet()) {

            boolean found = expectedVars.stream()
                    .anyMatch(v -> v.getName().equalsIgnoreCase(paramName));

            if (!found) {

                LOGGER.warn("Mapping {} parameter '{}' not found in child conversation's {} variables",
                        direction, paramName, direction);
            }
        }
    }

    /**
     * Safely extracts a boolean value from a map.
     *
     * @param map the source map
     * @param key the key to look up
     * @return the boolean value, or false if not found
     */
    private boolean getBooleanValue(Map<String, Object> map, String key) {

        Object value = map.get(key);
        if (value instanceof Boolean boolValue) {

            return boolValue;
        }
        return Boolean.parseBoolean(String.valueOf(value));
    }
}
