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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.Constants.TITLE;

public class SystemTriggerStepBuilder implements StepJSONBuilder {

    private static final String MATCHED_REQUEST = "matchedRequest";
    private static final String INPUT_PARAMS = "inputParams";
    private static final String MATCHED_EXTENSION = "matchedExtension";

    private static final String TIME = "time";
    private static final String TIME_BASED_REPETITION = "timeBasedRepetition";
    private static final String MONTHS = "months";
    private static final String DAYS = "days";

    private static final Map<String, String> MONTHS_MAP = getMonthsMap();
    private static final Map<String, String> WEEKDAYS_MAP = Map.of("Sun", "1", "Mon", "2", "Tue", "3",
            "Wed", "4", "Thu", "5", "Fri", "6", "Sat", "7");
    public static final String MINUTES = "<<MINUTES>>";
    public static final String HOUR = "<<HOUR>>";
    private static final Logger LOGGER = LoggerFactory.getLogger(SystemTriggerStepBuilder.class);


    private final String stepJSON;

    public SystemTriggerStepBuilder(String stepJSON) {
        this.stepJSON = stepJSON;
    }


    @SuppressWarnings("unchecked")
    @Override
    public String get(Map<String, Object> context, List<AIContextVariable> contextVariables, Map<String, Object> optionsSettings, String query, LLMService llmService, Entities registry) {
        Gson gson = new GsonBuilder()
                .registerTypeAdapter(ConversationStep.class, new ConversationStepDeserializer())
                .disableHtmlEscaping()
                .create();
        ConversationStep step = gson.fromJson(stepJSON, ConversationStep.class);

        String cron = "0 <<MINUTES>> <<HOUR>> ? <<MONTHS>> <<WEEKDAYS>> *";
        try {
            String matchedRequest = (String) context.get(MATCHED_REQUEST);
            if (matchedRequest != null) {
                // handle system trigger
                String matchedExtension = (String) context.get(MATCHED_EXTENSION);
                if ("null".equalsIgnoreCase(matchedExtension)) {
                    matchedExtension = "";
                }
                List<Map<String, Object>> inputs = (List<Map<String, Object>>) context.get(INPUT_PARAMS);
                step.setRequestInputExpressions(contextVariables, inputs, optionsSettings);
                Map<String, Object> request = findRequest(matchedRequest, (Map<String, Object>) optionsSettings.get("requests"), matchedExtension);
                if (request == null) {
                    return gson.toJson(step);
                }
                step.addScheduleType("SystemEvent");
                step.setRequest((Map<String, Object>) request.get("request"));
                String invokerId = (String) request.get("invokerId");
                if (invokerId != null && !invokerId.isEmpty()) {
                    step.setInvokerId(invokerId);
                }
            }

            // handle schedule trigger
            String time = (String) context.get(TIME);
            if (time != null) {
                List<String> timeData = List.of(time.split("-"));

                boolean timeBasedRepetition = (boolean) context.get(TIME_BASED_REPETITION);

                if (timeBasedRepetition) {
                    if (Integer.parseInt(timeData.get(1)) != 0) {
                        cron = cron.replace(MINUTES, timeData.get(2));
                        cron = cron.replace(HOUR, "0/" + timeData.get(1));
                    } else {
                        cron = cron.replace(MINUTES, "0/" + timeData.get(2));
                        cron = cron.replace(HOUR, "*");
                    }
                } else {
                    cron = cron.replace(MINUTES, timeData.get(2));
                    cron = cron.replace(HOUR, timeData.get(1));
                }

                List<String> months = (List<String>) context.get(MONTHS);
                cron = cron.replace("<<MONTHS>>", connectString(months, MONTHS_MAP));

                List<String> days = (List<String>) context.get(DAYS);
                cron = cron.replace("<<WEEKDAYS>>", connectString(days, WEEKDAYS_MAP));

                step.addCron(cron);
            }
            String title = (String) context.get(TITLE);
            step.setNewTitle(title);

            return gson.toJson(step);

        } catch (Exception cause) {
            LOGGER.error(cause.getMessage(), cause);
        }
        step.addCron("0 10 10 ? * * *");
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

    private String connectString(List<String> input, Map<String, String> map) {

        if (input.isEmpty()) {
            return "*";
        }

        List<String> numbers = new ArrayList<>();

        input.forEach(inp -> numbers.add(map.get(inp)));

        return String.join(",", numbers);

    }

    private static Map<String, String> getMonthsMap() {
        Map<String, String> monthMap = new HashMap<>();

        monthMap.put("Jan", "1");
        monthMap.put("Feb", "2");
        monthMap.put("Mar", "3");
        monthMap.put("Apr", "4");
        monthMap.put("May", "5");
        monthMap.put("Jun", "6");
        monthMap.put("Jul", "7");
        monthMap.put("Aug", "8");
        monthMap.put("Sep", "9");
        monthMap.put("Oct", "10");
        monthMap.put("Nov", "11");
        monthMap.put("Dec", "12");

        return monthMap;
    }
}
