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

/**
 * Test class for LlmConstants.
 * Pins the default Claude model id so a future typo or accidental revert fails the build
 * instead of silently shipping the wrong model to every Claude-routed catalog request.
 */
class LlmConstantsTest {

    @Test
    void testDefaultModel_IsCurrentClaudeSonnet() {
        assertEquals("claude-sonnet-5-5", LlmConstants.DEFAULT_MODEL);
    }
}
