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

package app.krista.extensions.ai.studio_ai.stepGeneration.suite.simulator;

/**
 * Strategy interface for the user side of a bidirectional Step Generation flow.
 *
 * <p>The base test calls {@link #answer(String, int)} every time the catalog method emits
 * {@code AWAITING_INPUT}. Two implementations live alongside this interface:</p>
 *
 * <ul>
 *   <li>{@link ScriptedUserSimulator} — pre-decided answers per turn, used in mock mode.</li>
 *   <li>{@link HaikuUserSimulator} — calls Claude Haiku to produce a realistic answer, used
 *       in real mode multi-turn flows.</li>
 * </ul>
 *
 * <p>Implementations should be stateless across tests; create a new instance per test method.</p>
 */
public interface UserSimulator {

    /**
     * Produces an answer to the LLM's question for the given turn.
     *
     * @param question the LLM's question text
     * @param turnNumber 1-based turn index (turn 1 is the user's initial query reply)
     * @return the user's answer text
     */
    String answer(String question, int turnNumber);
}
