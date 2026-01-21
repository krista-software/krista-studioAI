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

package app.krista.extensions.ai.studio_ai.step_title.steps;


import app.krista.extensions.ai.studio_ai.dto.ConversationDefinition;
import app.krista.extensions.ai.studio_ai.dto.ConversationStep;
import app.krista.extensions.ai.studio_ai.service.LLMService;
import app.krista.extensions.ai.studio_ai.step_title.RoleAndUserNameExtractor;

import java.util.Map;

public class AskAPersonTitleGenerator extends BaseStepTitleGenerator {


    public AskAPersonTitleGenerator(ConversationStep conversationStep, ConversationDefinition conversationDefinition,
                                    Map<String, Object> options, LLMService llmService) {
        super(conversationStep, conversationDefinition, options, llmService);
    }

    @Override
    public String generateStepTitle() {
        String titleFromLLM = getResponseFromLLM();
        String specificUser = new RoleAndUserNameExtractor(conversationStep, options).getRoleOrUser();
        if (specificUser != null && !specificUser.isBlank()) {
            return String.format("%s to %s", titleFromLLM, specificUser);
        }
        return titleFromLLM;
    }

    @Override
    protected String extractAttributes() {
        return getJsonPromptForStepsWithForm();
    }

}
