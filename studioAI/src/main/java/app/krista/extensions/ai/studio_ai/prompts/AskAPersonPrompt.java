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

import static app.krista.extensions.ai.studio_ai.constants.PromptConstants.*;

public class AskAPersonPrompt {
    private final String base;
    private final String examples;

    private static AskAPersonPrompt INSTANCE;

    private AskAPersonPrompt(String base, String examples) {
        this.base = base;
        this.examples = examples;
    }

    @SuppressWarnings("unchecked")
    public static String get(List<AIContextVariable> contextVariables, Map<String, Object> options, String query) {
        if (INSTANCE != null) {
            return INSTANCE.base.replace(CONTEXT_VARIABLES, contextVariables.toString()).replace(CONTEXT_ROLES,
                            getRoles((Map<String, String>) options.get("roles"))).replace(QUERY, query) + INSTANCE.examples;
        }
        String base = ResourceLoader.getResourceFileAsString("prompts/ask_a_person.txt");
        String examples = ResourceLoader.getResourceFileAsString("examples/ask_a_person.txt");
        INSTANCE = new AskAPersonPrompt(base, examples);
        assert base != null;
        return base.replace(CONTEXT_VARIABLES, contextVariables.toString()).replace(CONTEXT_ROLES,
                                    getRoles((Map<String, String>) options.get("roles"))).replace(QUERY, query) + INSTANCE.examples;
    }

    private static String getRoles(Map<String, String> roles) {
        if (roles == null || roles.isEmpty()) {
            return "[]";
        }
        StringBuilder rolesString = new StringBuilder("[");
        roles.keySet().forEach(role -> rolesString.append("\"").append(role).append("\", "));
        rolesString.append("]");
        return rolesString.toString();
    }
}