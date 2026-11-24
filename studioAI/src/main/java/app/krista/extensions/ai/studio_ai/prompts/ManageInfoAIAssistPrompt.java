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

import static app.krista.extensions.ai.studio_ai.constants.Constants.ENTITY_METADATA_SUMMARY;
import static app.krista.extensions.ai.studio_ai.constants.PromptConstants.CONTEXT_VARIABLES;
import static app.krista.extensions.ai.studio_ai.constants.PromptConstants.QUERY;
import static app.krista.extensions.ai.studio_ai.step_json_builder.AttributeRegistry.resolveAttributeDocumentation;

/**
 * Prompt loader for ManageInfo AI Assist operations.
 * Handles AI-powered problem solving with automatic formula generation.
 */
public class ManageInfoAIAssistPrompt {

    private final String base;
    private final String examples;
    private static final String FIELD_ATTRIBUTE_SCHEMA = "<<FIELD_ATTRIBUTE_SCHEMA>>";

    private static ManageInfoAIAssistPrompt INSTANCE;

    private ManageInfoAIAssistPrompt(String base, String examples) {
        this.base = base;
        this.examples = examples;
    }

    /**
     * Get the complete AI Assist prompt with context variables, query, and optional entity metadata
     * Thread-safe singleton initialization using double-checked locking
     *
     * @param contextVariables List of available context variables
     * @param query User query for AI problem solving
     * @param optionsSettings Optional settings containing entity metadata summary
     * @return Complete prompt string
     */
    public static String get(List<AIContextVariable> contextVariables, String query, Map<String, Object> optionsSettings) {
        // Get dynamic attribute documentation from registry (filtered by field types if Phase 1 provided them)
        String attributeDocs = resolveAttributeDocumentation(optionsSettings);

        if (INSTANCE == null) {
            synchronized (ManageInfoAIAssistPrompt.class) {
                if (INSTANCE == null) {
                    String base = ResourceLoader.getResourceFileAsString("prompts/manage_info_ai_assist.txt");
                    String examples = ResourceLoader.getResourceFileAsString("examples/manage_info_ai_assist.txt");
                    INSTANCE = new ManageInfoAIAssistPrompt(base, examples);
                }
            }
        }

        String prompt = INSTANCE.base
                .replace(CONTEXT_VARIABLES, formatContextVariables(contextVariables))
                .replace(FIELD_ATTRIBUTE_SCHEMA, attributeDocs)
                .replace(QUERY, query);

        // Add entity metadata if available
        String entityMetadataSummary = null;

        if (optionsSettings != null) {
            // Extract entity metadata summary
            entityMetadataSummary = (String) optionsSettings.get(ENTITY_METADATA_SUMMARY);
        }

        // Add entity metadata if available (similar to Field Operations mode)
        if (entityMetadataSummary != null && !entityMetadataSummary.isEmpty()) {
            prompt += "\n\nIDENTIFIED ENTITY METADATA:\n" + entityMetadataSummary + "\n";
            prompt += "\nCRITICAL - ENTITY NAME VALIDATION AND MATCHING:\n" +
                    "- You MUST ONLY use entity names that are listed in the IDENTIFIED ENTITY METADATA section above.\n" +
                    "- FLEXIBLE MATCHING: When matching entity names from the query to the IDENTIFIED ENTITY METADATA list, you should:\n" +
                    "  * Allow minor spelling mistakes/typos (e.g., \"Studnet\" → \"Student\", \"Cusotmer\" → \"Customer\", \"Employe\" → \"Employee\")\n" +
                    "  * Allow short forms/abbreviations (e.g., \"Cust\" → \"Customer\", \"Emp\" → \"Employee\", \"Proj\" → \"Project\")\n" +
                    "  * Match case-insensitively (e.g., \"student\" → \"Student\", \"CUSTOMER\" → \"Customer\", \"employee\" → \"Employee\")\n" +
                    "  * Allow partial matches if unambiguous (e.g., if only \"Customer\" exists, \"Cust\" matches \"Customer\")\n" +
                    "- EXACT OUTPUT: The OUTPUT entityName must use the EXACT name from the IDENTIFIED ENTITY METADATA list (preserve exact spelling and case)\n" +
                    "- If the query mentions an entity name that CANNOT be reasonably matched to any entity in the list, DO NOT create an Entity/EntityReference field.\n" +
                    "- NEVER invent or create new entity names that are not in the IDENTIFIED ENTITY METADATA.\n\n" +
                    "EXAMPLES:\n" +
                    "- List shows \"Customer\", query says \"Cust\" → output entityName: \"Customer\" ✓\n" +
                    "- List shows \"Student\", query says \"Studnet\" (typo) → output entityName: \"Student\" ✓\n" +
                    "- List shows \"Employee\", query says \"emp\" → output entityName: \"Employee\" ✓\n" +
                    "- List shows \"Ticket Project\", query says \"Proj\" → output entityName: \"Ticket Project\" ✓\n" +
                    "- List shows \"Student\", \"Teacher\", query says \"Professor\" → DO NOT use Entity (no reasonable match) ✗\n" +
                    "- List shows \"Customer\", \"Contact\", query says \"Cust\" → output entityName: \"Customer\" (matches Customer, not Contact) ✓\n";
        }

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

