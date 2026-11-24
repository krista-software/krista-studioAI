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

package app.krista.extensions.ai.studio_ai.service;

import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import app.krista.extensions.ai.studio_ai.prompts.*;

import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.StepType.*;

public class PromptProviderFactory {

    public static PromptBuilder get(String stepType, List<AIContextVariable> contextVariables, Map<String, Object> options, String query) {
        if (PERSON_MAKES_A_REQUEST.equalsName(stepType)) {
            return new PromptBuilderImpl(PersonMakesARequestPrompt.get(contextVariables, options, query));
        } else if (INFORM_A_PERSON.equalsName(stepType)) {
            return new PromptBuilderImpl(InformAPersonPrompt.get(contextVariables, options, query));
        } else if (ASK_A_PERSON.equalsName(stepType)) {
            return new PromptBuilderImpl(AskAPersonPrompt.get(contextVariables, options, query));
        } else if (ASK_A_SYSTEM.equalsName(stepType)) {
            return new PromptBuilderImpl(AskASystemPrompt.get(contextVariables, options, query));
        } else if (SYSTEM_TRIGGER.equalsName(stepType)) {
            return new PromptBuilderImpl(SystemTriggerPrompt.get(contextVariables, options, query));
        } else if (MAKE_A_DECISION.equalsName(stepType)) {
            return new PromptBuilderImpl(MakeADecisionPrompt.get(contextVariables, options, query));
        } else if (LOOP.equalsName(stepType)) {
            return new PromptBuilderImpl(LoopPrompt.get(contextVariables, options, query));
        } else if (MANAGE_INFORMATION.equalsName(stepType)) {
            return new PromptBuilderImpl(ManageInfoRouterPrompt.get(contextVariables, query, options));
        } else if (CALL_ANOTHER_CONVERSATION.equalsName(stepType)) {
            return new PromptBuilderImpl(CallAnotherConvPrompt.get(contextVariables, options, query));
        }

        throw new IllegalArgumentException("Unsupported step type: " + stepType);
    }
}
