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
 * Generation prompt for Call Another Conversation (CST_1075) step generation.
 * This is PHASE 2 (Generation) - produces the final step JSON from confirmed analysis.
 *
 * <p>Takes the validated query and context from Phase 1 and instructs the LLM to produce:</p>
 * <ul>
 *   <li>conversationName, channelName, channelId</li>
 *   <li>beginASeparateConversation (true/false)</li>
 *   <li>skipStepIfValuesAvailable (true/false)</li>
 *   <li>inputVariableMapping with value descriptors (inline mode only)</li>
 *   <li>outputVariableMapping (inline mode only)</li>
 *   <li>title</li>
 * </ul>
 *
 * <p>Includes child input variable structure (as AIContextVariable) so the LLM
 * can generate correctly typed constant values for complex types (Entity, MultiField, List, etc.).</p>
 */
public class CallAnotherConvPrompt {

    private static final String PROMPT_RESOURCE = "prompts/call_another_conv.txt";
    private static final String CHILD_INPUT_VARIABLES = "<<CHILD_INPUT_VARIABLES>>";

    private final String base;

    private static CallAnotherConvPrompt INSTANCE;

    private CallAnotherConvPrompt(String base) {

        this.base = base;
    }

    /**
     * Generates the generation prompt for Call Another Conversation step.
     * Replaces placeholders with context variables, child input variable structure, and the confirmed query.
     *
     * @param contextVariables list of available context variables in the conversation
     * @param options          options map containing conversation metadata from Phase 1
     *                         (including "childInputAIContextVariables" for input field structure)
     * @param query            the confirmed query from Phase 1 analysis
     * @return the complete generation prompt string
     */
    @SuppressWarnings("unchecked")
    public static String get(List<AIContextVariable> contextVariables, Map<String, Object> options, String query) {

        // Build child input variables string from optionsSettings
        String childInputVarsStr = "[]";
        if (options != null) {

            Object childInputObj = options.get("childInputAIContextVariables");
            if (childInputObj instanceof List<?> childInputList && !childInputList.isEmpty()) {

                childInputVarsStr = childInputList.toString();
            }
        }

        String prompt;

        if (INSTANCE != null) {

            prompt = INSTANCE.base
                    .replace(CONTEXT_VARIABLES, contextVariables.toString())
                    .replace(CHILD_INPUT_VARIABLES, childInputVarsStr)
                    .replace(QUERY, query);
        } else {

            String base = ResourceLoader.getResourceFileAsString(PROMPT_RESOURCE);
            INSTANCE = new CallAnotherConvPrompt(base);
            assert base != null;

            prompt = base
                    .replace(CONTEXT_VARIABLES, contextVariables.toString())
                    .replace(CHILD_INPUT_VARIABLES, childInputVarsStr)
                    .replace(QUERY, query);
        }

        return prompt;
    }
}
