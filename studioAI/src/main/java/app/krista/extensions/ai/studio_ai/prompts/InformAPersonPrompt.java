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

public class InformAPersonPrompt {
    private final String base;
    private final String examples;

    private static InformAPersonPrompt INSTANCE;

    private InformAPersonPrompt(String base, String examples) {
        this.base = base;
        this.examples = examples;
    }

    @SuppressWarnings("unchecked")
    public static String get(List<AIContextVariable> contextVariables, Map<String, Object> options, String query) {
        // Extract estimatedConfig if available (from Phase 1)
        Map<String, Object> estimatedConfig = null;
        if (options != null) {
            Object estimatedConfigObj = options.get("estimatedConfig");
            if (estimatedConfigObj instanceof Map) {
                estimatedConfig = (Map<String, Object>) estimatedConfigObj;
            }
        }

        String prompt;
        if (INSTANCE != null) {
            prompt = INSTANCE.base.replace(CONTEXT_VARIABLES, contextVariables.toString()).replace(CONTEXT_ROLES,
                    getRoles((Map<String, String>) options.get("roles")))
                    .replace(QUERY, query);
        } else {
            String base = ResourceLoader.getResourceFileAsString("prompts/inform_a_person.txt");
            String examples = ResourceLoader.getResourceFileAsString("examples/inform_a_person.txt");
            INSTANCE = new InformAPersonPrompt(base, examples);
            prompt = INSTANCE.base.replace(CONTEXT_VARIABLES, contextVariables.toString()).replace(CONTEXT_ROLES,
                    getRoles((Map<String, String>) options.get("roles")))
                    .replace(QUERY, query);
        }

        // Add entity field definitions if available (from Phase 1 entity enrichment for inline ManageInfo)
        // This is similar to ManageInfoPrompt and AskAPersonPrompt - provides complete entity structure for Phase 2 generation
        if (options != null) {
            Boolean hasEntityReference = (Boolean) options.get("hasEntityReference");
            String entityMetadataSummary = (String) options.get("entityMetadataSummary");

            if (Boolean.TRUE.equals(hasEntityReference)) {
                prompt += "\n\nENTITY CONTEXT (for inline ManageInfo):\n";
                prompt += "The query involves entity operations in inline ManageInfo. Entity field definitions are provided below.\n";
                prompt += "Use the EXACT entity names and field structures from the metadata.\n";
            }

            if (entityMetadataSummary != null && !entityMetadataSummary.isEmpty()) {
                prompt += "\n\nIDENTIFIED ENTITY METADATA (with field definitions for inline ManageInfo):\n";
                prompt += entityMetadataSummary + "\n";
                prompt += "\nCRITICAL: Use the EXACT entity names from the metadata above.\n";
                prompt += "The entity structure and field definitions are already defined - use them as-is in inline ManageInfo.\n";
            }
        }

        // Add estimated config if available (from Phase 1)
        // REFERENCE ONLY: Use for context/clarification, but query/summary take priority
        if (estimatedConfig != null && !estimatedConfig.isEmpty()) {
            prompt += "\n\n**ESTIMATED CONFIGURATION (from Phase 1) - FOR REFERENCE ONLY:**\n";
            prompt += "The following configuration was determined in Phase 1 analysis:\n";
            prompt += "```json\n" + new com.google.gson.Gson().toJson(estimatedConfig) + "\n```\n";
            prompt += "**IMPORTANT:**\n";
            prompt += "- This estimatedConfig is for REFERENCE/CONTEXT only\n";
            prompt += "- PRIORITY: Use query and summary above as the PRIMARY source of truth\n";
            prompt += "- If query/summary conflicts with estimatedConfig, follow query/summary\n";
            prompt += "- Use estimatedConfig for clarification when query/summary is unclear\n";
        }

        return prompt + INSTANCE.examples;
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
