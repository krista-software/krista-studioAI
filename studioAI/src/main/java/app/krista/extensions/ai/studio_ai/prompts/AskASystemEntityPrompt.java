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

/**
 * Builds the Phase 2 prompt for Ask A System entity operations (create and search).
 * Substitutes enriched entity data, context variables, and the confirmed query into the template.
 */
public class AskASystemEntityPrompt {

    private static final Logger LOGGER = LoggerFactory.getLogger(AskASystemEntityPrompt.class);

    private final String base;

    private static AskASystemEntityPrompt INSTANCE;

    private AskASystemEntityPrompt(String base) {

        this.base = base;
    }

    /**
     * Builds the Phase 2 entity prompt with enriched entity data, context variables, and query.
     *
     * @param contextVariables Available context variables for Variable resolution
     * @param optionsSettings  Options containing enriched entity metadata
     * @param query            Confirmed query from Phase 1 (mainStep.query)
     * @return Complete prompt string ready for LLM call
     */
    public static String get(List<AIContextVariable> contextVariables,
                             Map<String, Object> optionsSettings,
                             String query) {

        if (INSTANCE == null) {
            String base = ResourceLoader.getResourceFileAsString("prompts/ask_a_system_entity.txt");
            INSTANCE = new AskASystemEntityPrompt(base);
        }

        return buildPrompt(contextVariables, optionsSettings, query, INSTANCE.base);
    }

    private static String buildPrompt(List<AIContextVariable> contextVariables,
                                      Map<String, Object> optionsSettings,
                                      String query,
                                      String base) {

        String enrichedEntity = getEnrichedEntitySummary(optionsSettings);
        LOGGER.info("[ENTITY-PROMPT] Building Phase 2 entity prompt: query='{}', enrichedEntity length={}",
                query != null && query.length() > 100 ? query.substring(0, 100) + "..." : query,
                enrichedEntity.length());

        return base
                .replace(ENRICHED_ENTITIES, enrichedEntity)
                .replace(CONTEXT_VARIABLES, contextVariables != null ? contextVariables.toString() : "")
                .replace(QUERY, query != null ? query : "");
    }

    /**
     * Extracts the entity metadata summary from optionsSettings.
     * This is the human-readable summary built by EntityService.buildEntityMetadataSummary()
     * during Phase 1 enrichment — contains entity name, fields with types, searchable flags,
     * definition sources, and store sources.
     */
    private static String getEnrichedEntitySummary(Map<String, Object> optionsSettings) {

        if (optionsSettings == null) return "";

        String summary = (String) optionsSettings.get("entityMetadataSummary");
        if (summary != null && !summary.isEmpty()) {
            return summary;
        }

        LOGGER.warn("[ENTITY-PROMPT] entityMetadataSummary is null or empty — Phase 2 LLM will have no entity field data");
        return "";
    }
}
