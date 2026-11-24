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

package app.krista.extensions.ai.studio_ai.dto;

import java.util.ArrayList;
import java.util.List;

/**
 * Holds the extracted input and output variables for a child conversation.
 *
 * <p>Produced by {@code ChildConversationVariableExtractor} from a {@code ConversationDetail}.
 * Used during Call Another Conversation (CST_1075) analysis to let the LLM validate
 * user-provided variable mappings and show available variables on request.</p>
 *
 * <p>Input variables come from the child conversation's starter step (CST_1010 form fields).
 * Output variables come from all variable-producing steps and inline ManageInfo operations.</p>
 */
public class ChildConversationVariables {

    private final String conversationName;
    private final List<ChildVariable> inputs;
    private final List<ChildVariable> outputs;

    /**
     * Creates a new instance with the given conversation name and variable lists.
     *
     * @param conversationName the child conversation name
     * @param inputs           input variables (from CST_1010 form fields)
     * @param outputs          output variables (from all variable-producing steps)
     */
    public ChildConversationVariables(String conversationName,
                                       List<ChildVariable> inputs,
                                       List<ChildVariable> outputs) {

        this.conversationName = conversationName;
        this.inputs = inputs != null ? inputs : new ArrayList<>();
        this.outputs = outputs != null ? outputs : new ArrayList<>();
    }

    /**
     * Returns the child conversation name.
     *
     * @return conversation name, never null
     */
    public String getConversationName() {

        return conversationName;
    }

    /**
     * Returns the input variables (parameters the child conversation accepts).
     *
     * @return input variable list, never null
     */
    public List<ChildVariable> getInputs() {

        return inputs;
    }

    /**
     * Returns the output variables (values the child conversation produces).
     *
     * @return output variable list, never null
     */
    public List<ChildVariable> getOutputs() {

        return outputs;
    }

    /**
     * Returns {@code true} if the child conversation has any input variables.
     *
     * @return true if inputs are present
     */
    public boolean hasInputs() {

        return !inputs.isEmpty();
    }

    /**
     * Returns {@code true} if the child conversation has any output variables.
     *
     * @return true if outputs are present
     */
    public boolean hasOutputs() {

        return !outputs.isEmpty();
    }
}
