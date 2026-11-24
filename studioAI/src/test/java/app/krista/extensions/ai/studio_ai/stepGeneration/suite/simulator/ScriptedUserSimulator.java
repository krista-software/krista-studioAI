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

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;

/**
 * User-simulator that returns pre-decided answers in order, one per turn.
 *
 * <p>Used in mock mode and in deterministic real-mode tests. Each test creates a fresh simulator
 * with the answers it expects to give, in order. If the catalog method asks for more turns than
 * the simulator has answers for, the simulator fails the test with a precise diagnostic.</p>
 *
 * <p>Multi-line answers are supported — pass each turn's full reply as one element.</p>
 */
public final class ScriptedUserSimulator implements UserSimulator {

    private static final Logger LOGGER = LoggerFactory.getLogger(ScriptedUserSimulator.class);

    private final Deque<String> answers;
    private final int totalScripted;

    /**
     * Constructs a simulator with the given answers, consumed in order.
     *
     * @param scriptedAnswers ordered answers to return on successive turns
     */
    public ScriptedUserSimulator(String... scriptedAnswers) {

        this.answers = new ArrayDeque<>(Arrays.asList(scriptedAnswers));
        this.totalScripted = scriptedAnswers.length;
    }

    @Override
    public String answer(String question, int turnNumber) {

        if (answers.isEmpty()) {
            throw new AssertionError(
                    "ScriptedUserSimulator ran out of answers on turn " + turnNumber + ". "
                            + "Scripted total: " + totalScripted + ". Last question: "
                            + (question == null ? "(null)" : question));
        }
        String reply = answers.removeFirst();
        LOGGER.info("Turn {}/{} — answering with: {}", turnNumber, totalScripted, reply);
        return reply;
    }

    /**
     * Returns whether all scripted answers have been consumed. A test that completes a job with
     * leftover answers is over-scripted and should be tightened.
     *
     * @return true when no answers remain
     */
    public boolean isExhausted() {

        return answers.isEmpty();
    }
}
