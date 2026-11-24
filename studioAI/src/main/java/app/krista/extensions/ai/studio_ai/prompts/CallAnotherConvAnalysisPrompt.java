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
 * Analysis prompt for Call Another Conversation (CST_1075) step generation.
 * This is PHASE 1 (Analysis) - validates requirements and generates summary for user confirmation.
 * Does NOT generate step JSON yet.
 *
 * <p>Guides the LLM through:</p>
 * <ul>
 *   <li>Detecting user intent (inline vs separate conversation)</li>
 *   <li>Requesting AVAILABLE_CONVERSATIONS system data to find target conversation</li>
 *   <li>Collecting input/output variable mappings for inline mode</li>
 *   <li>Confirming skipStepIfValuesAvailable preference</li>
 *   <li>Generating SUMMARY for user confirmation</li>
 * </ul>
 *
 * <p>Dynamic data (available conversations) is separated into dynamic context
 * (built by AnalysisPromptProviderFactory) for prompt caching optimization.</p>
 */
public class CallAnotherConvAnalysisPrompt {

    private static final String PROMPT_RESOURCE = "prompts/analysis/call_another_conv_analysis.txt";

    private final String base;

    private static CallAnotherConvAnalysisPrompt INSTANCE;

    private CallAnotherConvAnalysisPrompt(String base) {

        this.base = base;
    }

    /**
     * Generates the analysis prompt for Call Another Conversation step.
     * Replaces placeholders with actual context variables and character limits.
     *
     * @param contextVariables list of available context variables in the conversation
     * @return the complete analysis prompt string
     */
    public static String get(List<AIContextVariable> contextVariables) {

        if (INSTANCE != null) {

            return INSTANCE.base
                    .replace(CONTEXT_VARIABLES, contextVariables.toString())
                    .replace(USER_QUESTION_CHAR_LIMIT, String.valueOf(MAX_USER_QUESTION_CHARS));
        }

        String base = ResourceLoader.getResourceFileAsString(PROMPT_RESOURCE);
        INSTANCE = new CallAnotherConvAnalysisPrompt(base);
        assert base != null;

        return base
                .replace(CONTEXT_VARIABLES, contextVariables.toString())
                .replace(USER_QUESTION_CHAR_LIMIT, String.valueOf(MAX_USER_QUESTION_CHARS));
    }
}
