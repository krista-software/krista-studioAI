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

import static app.krista.extensions.ai.studio_ai.constants.PromptConstants.*;

public class AskASystemPrompt {

    private final String base;
    private final String examples;

    private static AskASystemPrompt INSTANCE;

    private AskASystemPrompt(String base, String examples) {
        this.base = base;
        this.examples = examples;
    }

    @SuppressWarnings("unchecked")
    public static String get(List<AIContextVariable> contextVariables, Map<String, Object> options, String query) {
        if (INSTANCE != null) {
            return getFinalPrompt(contextVariables, options, query, INSTANCE.base);
        }
        String base = ResourceLoader.getResourceFileAsString("prompts/ask_a_system.txt");
        String examples = ResourceLoader.getResourceFileAsString("examples/ask_a_system.txt");
        INSTANCE = new AskASystemPrompt(base, examples);
        assert base != null;
        return getFinalPrompt(contextVariables, options, query, base);
    }

    @SuppressWarnings("unchecked")
    @NotNull
    private static String getFinalPrompt(List<AIContextVariable> contextVariables, Map<String, Object> options, String query, String base) {
        return base.replace(CONTEXT_VARIABLES, contextVariables.toString())
                .replace(CONTEXT_REQUESTS, getRequests((Map<String, Map<String, Object>>) options.get("requests")))
                .replace(QUERY, query) + INSTANCE.examples;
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

    private static String getInputParams(Map<String, Map<String, String>> params) {
        return SystemTriggerPrompt.getInputParams(params);
    }
}
