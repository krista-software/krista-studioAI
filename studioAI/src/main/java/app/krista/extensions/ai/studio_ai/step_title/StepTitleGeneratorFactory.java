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

package app.krista.extensions.ai.studio_ai.step_title;

import app.krista.extensions.ai.studio_ai.constants.StepType;
import app.krista.extensions.ai.studio_ai.dto.ConversationDefinition;
import app.krista.extensions.ai.studio_ai.dto.ConversationStep;
import app.krista.extensions.ai.studio_ai.service.LLMService;
import app.krista.extensions.ai.studio_ai.step_title.steps.*;

import java.util.Map;
import java.util.Objects;

public class StepTitleGeneratorFactory {

    private StepTitleGeneratorFactory() {
    }

    public static BaseStepTitleGenerator getStepTitleGenerator(ConversationStep step, ConversationDefinition conversationDefinition, Map<String, Object> options, LLMService llmService) {
        return switch (Objects.requireNonNull(StepType.fromString(step.getType()))) {
            case PERSON_MAKES_A_REQUEST ->
                    new PersonMakeARequestTitleGenerator(step, conversationDefinition, options, llmService);
            case SYSTEM_TRIGGER -> new SystemTriggerTitleGenerator(step, conversationDefinition, options, llmService);
            case INFORM_A_PERSON -> new InformAPersonTitleGenerator(step, conversationDefinition, options, llmService);
            case ASK_A_PERSON -> new AskAPersonTitleGenerator(step, conversationDefinition, options, llmService);
            case ASK_A_SYSTEM -> new AskASystemTitleGenerator(step, conversationDefinition, options, llmService);
            case RESPONSE_RECEIVED ->
                    new ResponseReceivedTitleGenerator(step, conversationDefinition, options, llmService);
            case MAKE_A_DECISION -> new MakeADecisionTitleGenerator(step, conversationDefinition, options, llmService);
            case CALL_ANOTHER_CONVERSATION ->
                    new CallAnotherConversationTitleGenerator(step, conversationDefinition, options, llmService);
            case END_CONVERSATION ->
                    new EndOfConversationTitleGenerator(step, conversationDefinition, options, llmService);
            case LOOP -> new RepeatStepsInLoopTitleGenerator(step, conversationDefinition, options, llmService);
            case ASK_KRISTA_AI -> new AskKristaAiTitleGenerator(step, conversationDefinition, options, llmService);
            case MANAGE_INFORMATION ->
                    new ManageInformationTitleGenerator(step, conversationDefinition, options, llmService);
        };
    }

}
