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

package app.krista.extensions.ai.studio_ai.constants;

import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.Constants.STEP_DESCRIPTION;
import static app.krista.extensions.ai.studio_ai.constants.Constants.STEP_NAME;

public class StepNameAndDescription {

    private StepNameAndDescription() {
    }

    /**
     * A map containing step types as keys and their corresponding names and descriptions as values.
     */
    public static final Map<String, Map<String,Object>> STEP_NAME_AND_DESCRIPTION = Map.ofEntries(
            addEntry(StepType.ASK_A_PERSON.toString(), "Ask a Person",
                    "You can specify multiple inputs one after the other. E.g., " +
                            "date range, text field, multi inputs, etc."),
            addEntry(StepType.MAKE_A_DECISION.toString(), "Make a Decision",
                    "You can perform system specific actions depending on the connectors configured"),
            addEntry(StepType.INFORM_A_PERSON.toString(), "Inform a Person",
                    "Use this when you need to tell people something without expecting them to reply"),
            addEntry(StepType.SYSTEM_TRIGGER.toString(), "System Trigger",
                    "You can perform system specific actions depending on the extension request configured"),
            addEntry(StepType.ASK_A_SYSTEM.toString(), "Ask a System",
                    "You can perform system specific actions depending on the extension request configured"),
            addEntry(StepType.LOOP.toString(), "Repeat Steps in a Loop",
                    "take steps for every item in a list or while a condition is fulfilled."),
            addEntry(StepType.RESPONSE_RECEIVED.toString(), "Response Received",
                    "Receive a response"),
            addEntry(StepType.CALL_ANOTHER_CONVERSATION.toString(),
                    "Call Another Conversation",
                            "System will execute another conversation"),
            addEntry(StepType.END_CONVERSATION.toString(),"End Conversation",
                            "This step ends a conversation"),
            addEntry(StepType.ASK_KRISTA_AI.toString(), "Ask Krista AI",
                    "Ask Krista predict the right choice, a value or identify anomalies" +
                            " based on machine learning data from your activity"),
            addEntry(StepType.MANAGE_INFORMATION.toString(), "Manage Information",
                    "Create new information, transfer info, and maintain lists"),
            addEntry(StepType.PERSON_MAKES_A_REQUEST.toString(), "Person Makes a Request",
                    "You can specify multiple inputs one after the other. E.g.," +
                            " date range, text field, multi inputs, etc.")
    );

    private static Map.Entry<String, Map<String, Object>> addEntry(String stepType, String stepName, String stepDescription) {
            return Map.entry(stepType, Map.ofEntries(
                    Map.entry(STEP_NAME, stepName),
                    Map.entry(STEP_DESCRIPTION, stepDescription)
            ));
    }
}
