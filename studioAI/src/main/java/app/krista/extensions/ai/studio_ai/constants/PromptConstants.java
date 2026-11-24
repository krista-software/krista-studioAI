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

public class PromptConstants {
    // Placeholder constants for prompt templates
    public static final String CONTEXT_VARIABLES = "<<CONTEXT_VARIABLES>>";
    public static final String AVAILABLE_ENTITIES = "<<AVAILABLE_ENTITIES>>";
    public static final String ENRICHED_ENTITIES = "<<ENRICHED_ENTITIES>>";
    public static final String AVAILABLE_REQUESTS = "<<AVAILABLE_REQUESTS>>";
    public static final String QUERY = "<<QUERY>>";
    public static final String DATE = "<<DATE>>";
    public static final String CONTEXT_ROLES = "<<CONTEXT_ROLES>>";
    public static final String CONTEXT_REQUESTS = "<<CONTEXT_REQUESTS>>";
    public static final String EXPECTED_OUTPUTS = "<<EXPECTED_OUTPUTS>>";
    public static final String USER_QUESTION_CHAR_LIMIT = "<<USER_QUESTION_CHAR_LIMIT>>";

    // Configuration constants
    /**
     * Maximum character limit for USER questions in analysis prompts.
     * This limit ensures questions are concise and fit within LLM context windows.
     * Can be adjusted based on requirements.
     */
    public static final int MAX_USER_QUESTION_CHARS = 8000;
}
