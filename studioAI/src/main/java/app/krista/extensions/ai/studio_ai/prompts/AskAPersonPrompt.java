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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.PromptConstants.*;
import static app.krista.extensions.ai.studio_ai.step_json_builder.AttributeRegistry.resolveAttributeDocumentation;

public class AskAPersonPrompt {
    private static final Logger LOGGER = LoggerFactory.getLogger(AskAPersonPrompt.class);
    private final String base;
    private final String examples;
    private static final String FIELD_ATTRIBUTE_SCHEMA = "<<FIELD_ATTRIBUTE_SCHEMA>>";

    private static AskAPersonPrompt INSTANCE;

    private AskAPersonPrompt(String base, String examples) {
        this.base = base;
        this.examples = examples;
    }

    /**
     * Generates Ask A Person prompt with optional entity metadata.
     * If identifiedEntities are provided, adds entity metadata section to help LLM use exact entity names.
     *
     * @param contextVariables List of context variables
     * @param options Options map containing roles and optionally identifiedEntities
     * @param query User query
     * @return Complete prompt string
     */
    @SuppressWarnings("unchecked")
    public static String get(List<AIContextVariable> contextVariables, Map<String, Object> options, String query) {
        LOGGER.info("AskAPersonPrompt.get() called with query: '{}'", query);

        // Get dynamic attribute documentation from registry (filtered by field types if Phase 1 provided them)
        LOGGER.info("Getting AttributeRegistry instance...");
        String attributeDocs = resolveAttributeDocumentation(options);
        LOGGER.info("AttributeRegistry documentation generated, length: {} ", attributeDocs);

        String prompt;
        if (INSTANCE != null) {
            LOGGER.info("Using cached INSTANCE to build prompt");
            prompt = INSTANCE.base
                    .replace(CONTEXT_VARIABLES, contextVariables.toString())
                    .replace(CONTEXT_ROLES, getRoles((Map<String, String>) options.get("roles")))
                    .replace(FIELD_ATTRIBUTE_SCHEMA, attributeDocs)
                    .replace(QUERY, query);
        } else {
            LOGGER.info("Loading prompt templates from resources...");
            String base = ResourceLoader.getResourceFileAsString("prompts/ask_a_person.txt");
            String examples = ResourceLoader.getResourceFileAsString("examples/ask_a_person.txt");
            LOGGER.info("Prompt templates loaded successfully");
            INSTANCE = new AskAPersonPrompt(base, examples);
            assert base != null;
            LOGGER.info("Building final prompt...");
            prompt = base
                    .replace(CONTEXT_VARIABLES, contextVariables.toString())
                    .replace(CONTEXT_ROLES, getRoles((Map<String, String>) options.get("roles")))
                    .replace(FIELD_ATTRIBUTE_SCHEMA, attributeDocs)
                    .replace(QUERY, query);
        }


        // Add entity field definitions if available (from Phase 1 entity enrichment)
        // This is similar to ManageInfoPrompt - provides complete entity structure for Phase 2 generation
        if (options != null) {
            Boolean hasEntityReference = (Boolean) options.get("hasEntityReference");
            String entityMetadataSummary = (String) options.get("entityMetadataSummary");

            if (Boolean.TRUE.equals(hasEntityReference)) {
                LOGGER.info("Adding ENTITY CONTEXT section to Ask A Person prompt");
                prompt += "\n\nENTITY CONTEXT:\n";
                prompt += "The query involves entity operations. Entity field definitions are provided below.\n";
                prompt += "Use the EXACT entity names and field structures from the metadata.\n";
            }

            if (entityMetadataSummary != null && !entityMetadataSummary.isEmpty()) {
                LOGGER.info("Adding IDENTIFIED ENTITY METADATA section to Ask A Person prompt (length: {} chars)", entityMetadataSummary.length());
                prompt += "\n\nIDENTIFIED ENTITY METADATA (with field definitions):\n";
                prompt += entityMetadataSummary + "\n";
                prompt += "\nCRITICAL: Use the EXACT entity names from the metadata above in the entityName field.\n";
                prompt += "The entity structure and field definitions are already defined - use them as-is.\n";
            }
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

    /**
     * Builds entity metadata section for the prompt.
     * Provides LLM with exact entity names to use in entityName field.
     */
    private static String buildEntityMetadataSection(List<Map<String, String>> identifiedEntities) {
        if (identifiedEntities == null || identifiedEntities.isEmpty()) {
            return "";
        }

        StringBuilder metadata = new StringBuilder("\n\nIDENTIFIED ENTITY METADATA:\n");
        metadata.append("The following entities were identified in your query. Use these EXACT names in the entityName field:\n\n");

        for (Map<String, String> entity : identifiedEntities) {
            String entityName = entity.get("entityName");
            String catalogType = entity.get("catalogType");
            String ecosystemName = entity.get("ecosystemName");
            String domainName = entity.get("domainName");

            metadata.append("- Entity Name: \"").append(entityName).append("\"\n");
            metadata.append("  Catalog: ").append(catalogType).append("\n");
            metadata.append("  Location: ").append(ecosystemName).append(" → ").append(domainName).append("\n\n");
        }

        metadata.append("IMPORTANT: When creating Entity variables, use the EXACT entity names listed above in the entityName field.\n");

        return metadata.toString();
    }
}