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

import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.Constants.TITLE;

public class AskASystemStepBuilder implements StepJSONBuilder {

    private final String stepJSON;

    public AskASystemStepBuilder(String stepJSON) {
        this.stepJSON = stepJSON;
    }

    private static final String MATCHED_REQUEST = "matchedRequest";
    private static final String INPUT_PARAMS = "inputParams";
    private static final Logger LOGGER = LoggerFactory.getLogger(AskASystemStepBuilder.class);
    private static final String MATCHED_EXTENSION = "matchedExtension";

    @SuppressWarnings("unchecked")
    @Override
    public String get(Map<String, Object> context, List<AIContextVariable> contextVariables, Map<String, Object> optionsSettings, String query, LLMService llmService, Entities registry) {
        Gson gson = new GsonBuilder()
                .registerTypeAdapter(ConversationStep.class, new ConversationStepDeserializer())
                .disableHtmlEscaping()
                .create();
        ConversationStep step = gson.fromJson(stepJSON, ConversationStep.class);
        try {
            String requestName = (String) context.get(MATCHED_REQUEST);
            String matchedExtension = (String) context.get(MATCHED_EXTENSION);
            if ("null".equalsIgnoreCase(matchedExtension)) {
                matchedExtension = "";
            }
            List<Map<String, Object>> inputs = (List<Map<String, Object>>) context.get(INPUT_PARAMS);
            step.setRequestInputExpressions(contextVariables, inputs, optionsSettings);
            Map<String, Object> request = findRequest(requestName, (Map<String, Object>) optionsSettings.get("requests"), matchedExtension);

            if (request != null) {
                // Log the request object BEFORE normalization to see the structure
                Map<String, Object> requestObj = (Map<String, Object>) request.get("request");
                LOGGER.info("========== REQUEST OBJECT BEFORE NORMALIZATION ==========");
                LOGGER.info("Request source: {}", request.containsKey("source") ? request.get("source") : "optionsSettings");
                LOGGER.info("Request object keys: {}", requestObj != null ? requestObj.keySet() : "null");
                if (requestObj != null && requestObj.containsKey("inputParameters")) {
                    Object inputParams = requestObj.get("inputParameters");
                    LOGGER.info("inputParameters type: {}", inputParams != null ? inputParams.getClass().getName() : "null");
                    if (inputParams instanceof java.util.List) {
                        java.util.List<?> paramsList = (java.util.List<?>) inputParams;
                        if (!paramsList.isEmpty()) {
                            Object firstParam = paramsList.get(0);
                            LOGGER.info("First parameter: {}", gson.toJson(firstParam));
                        }
                    }
                }
                LOGGER.info("========== END REQUEST OBJECT BEFORE NORMALIZATION ==========");

                // Normalize the request object to simplified format before setting it
                Map<String, Object> normalizedRequest = normalizeRequestObject(requestObj);
                step.setRequest(normalizedRequest);
                String invokerId = (String) request.get("invokerId");
                if (invokerId != null && !invokerId.isEmpty()) {
                    step.setInvokerId(invokerId);
                    LOGGER.info("Set request and invokerId from matched request.");
                } else {
                    LOGGER.info("Set request without invokerId (no extension binding).");
                }
            } else {
                LOGGER.error("No matching request found for request name: {}", requestName);
            }
            String title = (String) context.get(TITLE);
            step.setNewTitle(title);
        } catch (Exception cause) {
            LOGGER.error("Error processing ConversationStep: {}", cause.getMessage(), cause);
        }
        return gson.toJson(step);
    }

    /**
     * Locate the request entry for a given name+extension. When the name or extension
     * carries a trailing {@code (id)} annotation, prefer the direct id-keyed lookup.
     * Falls back to name+extension matching when no annotation is present.
     */
    @SuppressWarnings("unchecked")
    private Map<String, Object> findRequest(String requestName, Map<String, Object> requests, String matchedExtension) {
        if (requests == null || requestName == null) {
            return null;
        }
        String requestId = extractAnnotatedId(requestName);
        String invokerId = extractAnnotatedId(matchedExtension);
        String cleanName = stripAnnotatedId(requestName);
        String cleanExt = stripAnnotatedId(matchedExtension);
        if (cleanExt == null) {
            cleanExt = "";
        }

        if (requestId != null) {
            Object direct = (invokerId != null) ? requests.get(requestId + "_" + invokerId)
                    : requests.get(requestId);
            if (direct instanceof Map) {
                return (Map<String, Object>) direct;
            }
        }

        for (Object entry : requests.values()) {
            Map<String, Object> map = (Map<String, Object>) entry;
            Object candidateExt = map.get("extensionName");
            String candidateExtStr = candidateExt == null ? "" : candidateExt.toString();
            if (cleanName.equals(map.get("requestName")) && cleanExt.equals(candidateExtStr)) {
                return map;
            }
        }
        LOGGER.error("Request not found with name: {}", requestName);
        return null;
    }

    private static String extractAnnotatedId(String value) {
        if (value == null) {
            return null;
        }
        int open = value.lastIndexOf('(');
        int close = value.lastIndexOf(')');
        if (open >= 0 && close > open) {
            String inner = value.substring(open + 1, close).trim();
            return inner.isEmpty() ? null : inner;
        }
        return null;
    }

    private static String stripAnnotatedId(String value) {
        if (value == null) {
            return null;
        }
        int open = value.lastIndexOf('(');
        if (open <= 0) {
            return value;
        }
        return value.substring(0, open).trim();
    }

    /**
     * Normalizes the request object from platform format to simplified JSON format.
     * Converts nested ID objects like {"id":"..."} to plain strings,
     * and ensures parameters have the correct structure with "type" field.
     */
    @SuppressWarnings("unchecked")
    private Map<String, Object> normalizeRequestObject(Map<String, Object> request) {
        if (request == null) {
            return null;
        }

        Map<String, Object> normalized = new java.util.HashMap<>(request);

        // Normalize ID fields: convert {"id":"..."} to plain string
        normalized.put("localId", extractId(request.get("localId")));
        normalized.put("domainId", extractId(request.get("domainId")));
        normalized.put("localAreaId", extractId(request.get("localAreaId")));
        normalized.put("workspaceId", extractId(request.get("workspaceId")));

        // Normalize input parameters
        if (request.get("inputParameters") instanceof List) {
            List<Map<String, Object>> inputParams = (List<Map<String, Object>>) request.get("inputParameters");
            normalized.put("inputParameters", normalizeParameters(inputParams));
        }

        // Normalize output parameters
        if (request.get("outputParameters") instanceof List) {
            List<Map<String, Object>> outputParams = (List<Map<String, Object>>) request.get("outputParameters");
            normalized.put("outputParameters", normalizeParameters(outputParams));
        }

        return normalized;
    }

    /**
     * Extracts the ID string from either a plain string or an object with "id" field.
     */
    @SuppressWarnings("unchecked")
    private String extractId(Object idObj) {
        if (idObj == null) {
            return null;
        }
        if (idObj instanceof String) {
            return (String) idObj;
        }
        if (idObj instanceof Map) {
            Map<String, Object> idMap = (Map<String, Object>) idObj;
            Object id = idMap.get("id");
            return id != null ? id.toString() : null;
        }
        return idObj.toString();
    }

    /**
     * Normalizes parameter list to ensure correct structure with "type" field.
     */
    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> normalizeParameters(List<Map<String, Object>> parameters) {
        if (parameters == null) {
            return null;
        }

        List<Map<String, Object>> normalized = new java.util.ArrayList<>();
        for (Map<String, Object> param : parameters) {
            Map<String, Object> normalizedParam = new java.util.HashMap<>(param);

            // Ensure "type" field exists (should be "com.krista.net.model.catalog.Parameter")
            if (!normalizedParam.containsKey("type")) {
                normalizedParam.put("type", "com.krista.net.model.catalog.Parameter");
            }

            // Normalize valueType: convert {"logicalName":"..."} to plain string
            Object valueType = param.get("valueType");
            if (valueType instanceof Map) {
                Map<String, Object> valueTypeMap = (Map<String, Object>) valueType;
                Object logicalName = valueTypeMap.get("logicalName");
                if (logicalName != null) {
                    normalizedParam.put("valueType", logicalName.toString());
                }
            }

            // Normalize field object if present
            if (param.get("field") instanceof Map) {
                Map<String, Object> field = (Map<String, Object>) param.get("field");
                normalizedParam.put("field", normalizeField(field));
            }

            normalized.add(normalizedParam);
        }

        return normalized;
    }

    /**
     * Normalizes field object structure recursively.
     */
    @SuppressWarnings("unchecked")
    private Map<String, Object> normalizeField(Map<String, Object> field) {
        if (field == null) {
            return null;
        }

        Map<String, Object> normalized = new java.util.HashMap<>(field);

        // Ensure "type" field exists
        if (!normalized.containsKey("type")) {
            normalized.put("type", "Field");
        }

        // Normalize fieldType: convert {"logicalName":"..."} to plain string
        Object fieldType = field.get("fieldType");
        if (fieldType instanceof Map) {
            Map<String, Object> fieldTypeMap = (Map<String, Object>) fieldType;
            Object logicalName = fieldTypeMap.get("logicalName");
            if (logicalName != null) {
                normalized.put("fieldType", logicalName.toString());
            }
        }

        // Normalize attributes if present (can contain nested field objects)
        if (field.get("attributes") instanceof Map) {
            Map<String, Object> attributes = (Map<String, Object>) field.get("attributes");
            Map<String, Object> normalizedAttributes = new java.util.HashMap<>();
            for (Map.Entry<String, Object> entry : attributes.entrySet()) {
                Object value = entry.getValue();
                // Recursively normalize nested field objects in attributes
                if (value instanceof Map && ((Map<?, ?>) value).containsKey("fieldType")) {
                    normalizedAttributes.put(entry.getKey(), normalizeField((Map<String, Object>) value));
                } else {
                    normalizedAttributes.put(entry.getKey(), value);
                }
            }
            normalized.put("attributes", normalizedAttributes);
        }

        // Normalize options if present
        if (field.get("options") instanceof Map) {
            Map<String, Object> options = (Map<String, Object>) field.get("options");
            normalized.put("options", normalizeOptions(options));
        }

        // Normalize translations if present
        if (field.get("translations") instanceof Map) {
            Map<String, Object> translations = (Map<String, Object>) field.get("translations");
            normalized.put("translations", normalizeTranslations(translations));
        }

        return normalized;
    }

    /**
     * Normalizes options structure recursively.
     */
    @SuppressWarnings("unchecked")
    private Map<String, Object> normalizeOptions(Map<String, Object> options) {
        if (options == null) {
            return null;
        }

        Map<String, Object> normalized = new java.util.HashMap<>();
        for (Map.Entry<String, Object> entry : options.entrySet()) {
            Object value = entry.getValue();
            if (value instanceof Map) {
                Map<String, Object> optionMap = (Map<String, Object>) value;
                Map<String, Object> normalizedOption = new java.util.HashMap<>(optionMap);

                // Normalize fieldType if present
                Object fieldType = optionMap.get("fieldType");
                if (fieldType instanceof Map) {
                    Map<String, Object> fieldTypeMap = (Map<String, Object>) fieldType;
                    Object logicalName = fieldTypeMap.get("logicalName");
                    if (logicalName != null) {
                        normalizedOption.put("fieldType", logicalName.toString());
                    }
                }

                // Recursively normalize nested field objects (e.g., in attributes)
                if (optionMap.get("field") instanceof Map) {
                    Map<String, Object> nestedField = (Map<String, Object>) optionMap.get("field");
                    normalizedOption.put("field", normalizeField(nestedField));
                }

                normalized.put(entry.getKey(), normalizedOption);
            } else {
                normalized.put(entry.getKey(), value);
            }
        }
        return normalized;
    }

    /**
     * Normalizes translations structure.
     */
    @SuppressWarnings("unchecked")
    private Map<String, Object> normalizeTranslations(Map<String, Object> translations) {
        if (translations == null) {
            return null;
        }

        Map<String, Object> normalized = new java.util.HashMap<>(translations);

        // Ensure "type" field exists
        if (!normalized.containsKey("type")) {
            normalized.put("type", "com.krista.model.translation.MultiTranslationMap");
        }

        // Ensure "translations" field exists and is a map
        if (!normalized.containsKey("translations")) {
            normalized.put("translations", new java.util.HashMap<>());
        }

        return normalized;
    }

}
