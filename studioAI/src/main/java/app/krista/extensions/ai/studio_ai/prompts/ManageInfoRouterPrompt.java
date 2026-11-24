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

import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.PromptConstants.CONTEXT_VARIABLES;
import static app.krista.extensions.ai.studio_ai.constants.PromptConstants.QUERY;

/**
 * Prompt loader for ManageInfo Router.
 * Determines which operation type(s) to use: FIELD_CONTEXT or AI_ASSIST
 */
public class ManageInfoRouterPrompt {

    private final String base;
    private final String examples;

    private static ManageInfoRouterPrompt INSTANCE;

    private ManageInfoRouterPrompt(String base, String examples) {
        this.base = base;
        this.examples = examples;
    }

    /**
     * Get the complete router prompt with context variables and query
     * Thread-safe singleton initialization using double-checked locking
     *
     * @param contextVariables List of available context variables
     * @param query User query to route
     * @return Complete prompt string
     */
    public static String get(List<AIContextVariable> contextVariables, String query) {
        return get(contextVariables, query, null);
    }

    /**
     * Get the complete router prompt with context variables, query, and optional settings
     * Thread-safe singleton initialization using double-checked locking
     *
     * @param contextVariables List of available context variables
     * @param query User query to route
     * @param optionsSettings Optional settings
     * @return Complete prompt string
     */
    public static String get(List<AIContextVariable> contextVariables, String query, Map<String, Object> optionsSettings) {
        if (INSTANCE == null) {
            synchronized (ManageInfoRouterPrompt.class) {
                if (INSTANCE == null) {
                    String base = ResourceLoader.getResourceFileAsString("prompts/manage_info_router.txt");
                    String examples = ResourceLoader.getResourceFileAsString("examples/manage_info_router.txt");
                    INSTANCE = new ManageInfoRouterPrompt(base, examples);
                }
            }
        }

        String prompt = INSTANCE.base
                .replace(CONTEXT_VARIABLES, formatContextVariables(contextVariables))
                .replace(QUERY, query);

        return prompt + INSTANCE.examples;
    }

    /**
     * Format context variables as JSON string for prompt
     *
     * @param contextVariables List of context variables
     * @return Formatted JSON string
     */
    private static String formatContextVariables(List<AIContextVariable> contextVariables) {
        if (contextVariables == null || contextVariables.isEmpty()) {
            return "[]";
        }
        return contextVariables.toString();
    }
}

