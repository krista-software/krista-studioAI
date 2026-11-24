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

import static app.krista.extensions.ai.studio_ai.constants.PromptConstants.*;

/**
 * Analysis prompt for System Trigger step generation.
 * This is PHASE 1 (Analysis) - validates requirements and generates summary for user confirmation.
 * Does NOT generate step JSON yet.
 *
 * NOTE: Dynamic data (requests, query) is now separated into dynamic context
 * (built by AnalysisPromptProviderFactory) for prompt caching optimization.
 */
public class SystemTriggerAnalysisPrompt {
    private final String base;

    private static SystemTriggerAnalysisPrompt INSTANCE;

    private SystemTriggerAnalysisPrompt(String base) {
        this.base = base;
    }

    public static String get(List<AIContextVariable> contextVariables) {
        String contextVariablesStr = contextVariables == null ? "[]" : contextVariables.toString();
        if (INSTANCE != null) {
            return INSTANCE.base
                    .replace(CONTEXT_VARIABLES, contextVariablesStr)
                    .replace(USER_QUESTION_CHAR_LIMIT, String.valueOf(MAX_USER_QUESTION_CHARS));
        }

        String base = ResourceLoader.getResourceFileAsString("prompts/analysis/system_trigger_analysis.txt");
        INSTANCE = new SystemTriggerAnalysisPrompt(base);
        assert base != null;

        return base
                .replace(CONTEXT_VARIABLES, contextVariablesStr)
                .replace(USER_QUESTION_CHAR_LIMIT, String.valueOf(MAX_USER_QUESTION_CHARS));
    }
}
