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

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * Regression test for LlmConstants.DEFAULT_MODEL.
 * Pins the extension to the current Claude Sonnet model and guards against
 * reverting to the retired Sonnet 4.6 build or an unverified model id.
 */
class LlmConstantsTest {

    @Test
    void defaultModel_isCurrentSonnet5() {
        assertEquals("claude-sonnet-5", LlmConstants.DEFAULT_MODEL);
    }

    @Test
    void defaultModel_isNotRetiredOrUnverifiedId() {
        assertNotEquals("claude-sonnet-4-6", LlmConstants.DEFAULT_MODEL,
                "claude-sonnet-4-6 is retired by Anthropic and must not be reintroduced");
        assertNotEquals("claude-sonnet-5-5", LlmConstants.DEFAULT_MODEL,
                "claude-sonnet-5-5 was the unverified id from the original change request; it does not match Anthropic's published naming");
    }
}
