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

package app.krista.extensions.ai.studio_ai.prompts;

import app.krista.extensions.ai.studio_ai.constants.ResourceLoader;
import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.PromptConstants.CONTEXT_REQUESTS;
import static app.krista.extensions.ai.studio_ai.constants.PromptConstants.QUERY;

public class SystemTriggerPrompt {
    private final String base;
    private final String examples;

    private static SystemTriggerPrompt INSTANCE;

    private SystemTriggerPrompt(String base, String examples) {
        this.base = base;
        this.examples = examples;
    }

    public static String get(List<AIContextVariable> contextVariables, Map<String, Object> options, String query) {
        if (INSTANCE != null) {
            return getFinalPrompt(options, query, INSTANCE.base);
        }
        String base = ResourceLoader.getResourceFileAsString("prompts/system_trigger.txt");
        String examples = ResourceLoader.getResourceFileAsString("examples/system_trigger.txt");
        INSTANCE = new SystemTriggerPrompt(base, examples);
        assert base != null;
        return getFinalPrompt(options, query, base);
    }

    @SuppressWarnings("unchecked")
    @NotNull
    private static String getFinalPrompt(Map<String, Object> options, String query, String base) {
        return base.replace(CONTEXT_REQUESTS, getRequests((Map<String, Map<String, Object>>) options.get("requests"))).
                replace(QUERY, query) + INSTANCE.examples;
    }

    @SuppressWarnings("unchecked")
    private static String getRequests(Map<String, Map<String, Object>> requests) {
        if (requests == null) {
            return "[]";
        }
        StringBuilder requestsString = new StringBuilder("[");
        requests.values().forEach(request -> {
            String requestJson = "{" + "\"" + "name" + "\": \"" + request.get("requestName") + "\", \"inputParams\": " +
                    getInputParams((Map<String, Map<String, String>>) request.get("inputs")) + ", \"extensionName\": " +
                    "\"" + request.get("extensionName") + "\"},\n";
            requestsString.append(requestJson);
        });
        requestsString.append("]");
        return requestsString.toString();
    }

    public static String getInputParams(Map<String, Map<String, String>> params) {
        if (params.isEmpty()) {
            return "[]";
        }
        StringBuilder rolesString = new StringBuilder("[");
        params.values().forEach(param -> {
            String paramEntry = "{" + "\"" + "name" + "\": " + "\"" + param.get("name") + "\", \"" +
                    "type" + "\": " + "\"" + param.get("type") + "\"" + "}";
            rolesString.append(paramEntry);
        });
        rolesString.append("]");
        return rolesString.toString();
    }
}
