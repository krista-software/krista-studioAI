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

package app.krista.extensions.ai.studio_ai.prompts;

public interface PromptBuilder {

    String build();

    /**
     * Returns dynamic context data (entities, requests) that changes between conversation turns.
     * This is placed in a separate system block WITHOUT cache_control, so the static prompt
     * (from build()) can be cached across turns.
     *
     * @return dynamic context string, or null if no dynamic context
     */
    default String getDynamicContext() { return null; }
}
