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

package app.krista.extensions.ai.studio_ai.conversation_content;

import app.krista.extensions.ai.studio_ai.constants.StepType;
import app.krista.extensions.ai.studio_ai.conversation_content.extractors.*;
import com.google.gson.Gson;

import java.util.HashMap;
import java.util.Map;

/**
 * Factory for creating appropriate step information extractors
 */
public class StepExtractorFactory {
    private final Map<String, StepInformationExtractor> extractors = new HashMap<>();

    public StepExtractorFactory(Gson gson, Map<String, Object> options) {
        // Initialize all extractors
        extractors.put(StepType.MANAGE_INFORMATION.toString(),
                new ManageInformationExtractor(gson, options));
        extractors.put(StepType.MAKE_A_DECISION.toString(),
                new MakeADecisionExtractor(gson, options));
        extractors.put(StepType.ASK_A_SYSTEM.toString(),
                new AskASystemExtractor(gson, options));
        extractors.put(StepType.SYSTEM_TRIGGER.toString(),
                new SystemTriggerExtractor(gson, options));
        extractors.put(StepType.ASK_A_PERSON.toString(),
                new AskAPersonExtractor(gson, options));
        extractors.put(StepType.PERSON_MAKES_A_REQUEST.toString(),
                new PersonMakesRequestExtractor(gson, options));
        extractors.put(StepType.LOOP.toString(),
                new LoopExtractor(gson, options));
        extractors.put(StepType.INFORM_A_PERSON.toString(),
                new InformAPersonExtractor(gson, options));
        extractors.put(StepType.ASK_KRISTA_AI.toString(),
                new AskKristaAIExtractor(gson, options));
        extractors.put(StepType.END_CONVERSATION.toString(),
                new EndConversationExtractor(gson, options));
    }

    /**
     * Get the appropriate extractor for a step type
     * @param stepTypeId The step type ID
     * @return The appropriate extractor
     */
    public StepInformationExtractor getExtractorForStepType(String stepTypeId) {
        return extractors.get(stepTypeId);
    }
}