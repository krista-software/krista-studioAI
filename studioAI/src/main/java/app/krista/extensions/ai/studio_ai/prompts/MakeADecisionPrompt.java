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

public class MakeADecisionPrompt {
    private final String base;
    private final String examples;

    private static MakeADecisionPrompt INSTANCE;

    private MakeADecisionPrompt(String base, String examples) {
        this.base = base;
        this.examples = examples;
    }

    public static String get(List<AIContextVariable> contextVariables, Map<String, Object> optionsSettings, String query) {
        String prompt;
        if (INSTANCE != null) {
            prompt = INSTANCE.base.replace(CONTEXT_VARIABLES, contextVariables.toString()).replace(QUERY, query);
        } else {
            String base = ResourceLoader.getResourceFileAsString("prompts/make_a_decision.txt");
            String examples = ResourceLoader.getResourceFileAsString("examples/make_a_decision.txt");
            INSTANCE = new MakeADecisionPrompt(base, examples);
            prompt = INSTANCE.base.replace(CONTEXT_VARIABLES, contextVariables.toString()).replace(QUERY, query);
        }

        return prompt + INSTANCE.examples;
    }
}
