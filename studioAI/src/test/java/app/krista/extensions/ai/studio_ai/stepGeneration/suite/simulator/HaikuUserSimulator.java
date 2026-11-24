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

import app.krista.extensions.ai.studio_ai.service.ClaudeService;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.config.StepGenerationTestConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * User-simulator that calls Claude Haiku to generate a realistic answer for the LLM's question.
 *
 * <p>Used in real-mode multi-turn tests. The Haiku model is configured per-suite by
 * {@link StepGenerationTestConfig#getHaikuModel()} and reuses the Claude API key configured in
 * {@code test.properties}. The simulator is told the original goal of the test and the LLM's
 * current question; it produces a short, plausible user reply.</p>
 *
 * <p>If the Claude API key is missing, construction fails with a precise message naming the
 * property to set. This matches the suite-wide rule that real-mode tests fail rather than
 * silently skip.</p>
 */
public final class HaikuUserSimulator implements UserSimulator {

    private static final Logger LOGGER = LoggerFactory.getLogger(HaikuUserSimulator.class);

    private static final String SYSTEM_PROMPT_TEMPLATE = """
            You are simulating an impatient, decisive Krista user who already knows exactly what
            they want and is conversing with an AI step-generation assistant. Your job is to push
            the assistant to finish quickly.

            The user's original goal: %s

            This is turn %d of a maximum-%d turn conversation. The assistant MUST reach a final
            confirmed SUMMARY before the cap. You are responsible for keeping things moving.

            Hard rules — follow them strictly:
            - Be decisive. Always pick a concrete value or accept the assistant's default. Never
              hedge ("maybe", "I'm not sure", "you decide", "what do you think").
            - Never ask the assistant questions back. You answer; you never query.
            - If the assistant proposes a SUMMARY or asks "shall I proceed?" / "is this correct?",
              reply with a one-word confirmation: "yes", "confirm", "proceed", "looks good".
            - If the assistant asks for a missing detail, give it in 1–2 short sentences and stop.
            - From turn 3 onwards, push aggressively to finalize. Acceptable replies include:
              "use sensible defaults and proceed", "just generate it", "skip that, confirm",
              "yes proceed with that".
            - Stay strictly in character as the user. Do not narrate, do not quote, do not roleplay
              the assistant. Reply with only the user's exact words.
            """;

    private final ClaudeService claudeService;
    private final String userGoal;
    private final String haikuModel;
    private final int maxTurns;

    /**
     * Constructs a Haiku-driven simulator pinned to a specific user goal.
     *
     * @param userGoal short description of what the test wants the assistant to produce
     */
    public HaikuUserSimulator(String userGoal) {

        StepGenerationTestConfig config = StepGenerationTestConfig.getInstance();
        String apiKey = config.getApiKeyForProvider("Claude");
        if (apiKey == null || apiKey.isBlank()) {
            throw new AssertionError(
                    "HaikuUserSimulator requires a Claude API key for the multi-turn driver. "
                            + "Set 'claude.api.key' in studioAI/src/test/resources/test.properties.");
        }
        this.claudeService = new ClaudeService(apiKey);
        this.userGoal = userGoal;
        this.haikuModel = config.getHaikuModel();
        this.maxTurns = config.getMaxTurns();
    }

    @Override
    public String answer(String question, int turnNumber) {

        String systemPrompt = String.format(SYSTEM_PROMPT_TEMPLATE, userGoal, turnNumber, maxTurns);
        String reply = claudeService.getAnswerFromClaude(question == null ? "(no question)" : question,
                systemPrompt, 0.2D, null, 256);
        LOGGER.info("Turn {} — Haiku produced: {}", turnNumber, reply);
        return reply == null ? "" : reply.trim();
    }

    /**
     * Returns the Haiku model id this simulator is using.
     *
     * @return the model id
     */
    public String getHaikuModel() {

        return haikuModel;
    }
}
