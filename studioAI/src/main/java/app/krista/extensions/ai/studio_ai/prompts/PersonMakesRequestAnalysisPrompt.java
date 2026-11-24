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
import app.krista.extensions.ai.studio_ai.step_json_builder.AttributeRegistry;

import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.PromptConstants.*;

/**
 * Analysis prompt for Person Makes A Request step generation.
 * This is PHASE 1 (Analysis) - validates requirements and generates summary for user confirmation.
 * Does NOT generate step JSON yet.
 *
 * NOTE: Dynamic data (entities, query) is now separated into dynamic context
 * (built by AnalysisPromptProviderFactory) for prompt caching optimization.
 */
public class PersonMakesRequestAnalysisPrompt {
    private static final String FIELD_ATTRIBUTES = "<<FIELD_ATTRIBUTES>>";
    private final String base;

    private static PersonMakesRequestAnalysisPrompt INSTANCE;

    private PersonMakesRequestAnalysisPrompt(String base) {
        this.base = base;
    }

    public static String get(List<AIContextVariable> contextVariables, Map<String, String> contextRoles) {
        String fieldAttributes = AttributeRegistry.getInstance().generateCompressedDocumentation();

        if (INSTANCE != null) {
            return INSTANCE.base
                    .replace(CONTEXT_VARIABLES, contextVariables.toString())
                    .replace(CONTEXT_ROLES, getRoles(contextRoles))
                    .replace(FIELD_ATTRIBUTES, fieldAttributes)
                    .replace(USER_QUESTION_CHAR_LIMIT, String.valueOf(MAX_USER_QUESTION_CHARS));
        }

        String base = ResourceLoader.getResourceFileAsString("prompts/analysis/person_makes_request_analysis.txt");
        INSTANCE = new PersonMakesRequestAnalysisPrompt(base);
        assert base != null;

        return base
                .replace(CONTEXT_VARIABLES, contextVariables.toString())
                .replace(CONTEXT_ROLES, getRoles(contextRoles))
                .replace(FIELD_ATTRIBUTES, fieldAttributes)
                .replace(USER_QUESTION_CHAR_LIMIT, String.valueOf(MAX_USER_QUESTION_CHARS));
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
