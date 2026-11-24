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

package app.krista.extensions.ai.studio_ai.cost;

/**
 * Enumerates the distinct LLM call types that occur during the StudioAI step-generation pipeline.
 *
 * <ul>
 *   <li>{@link #ANALYSIS} — Phase 1 calls that analyze intent and confirm with the user</li>
 *   <li>{@link #SYSTEM_QUESTION} — Phase 1 calls inside the system question loop (entity lookups)</li>
 *   <li>{@link #STEP_GENERATION} — Phase 2 calls that produce the final step JSON</li>
 *   <li>{@link #CONTENT_GENERATION} — standalone calls for titles, descriptions, and icons</li>
 *   <li>{@link #SOLVE_A_PROBLEM} — standalone calls invoked by the Solve A Problem catalog request</li>
 *   <li>{@link #OTHER} — any call that does not fit a named category</li>
 * </ul>
 */
public enum LLMCallType {

    /** Phase 1 analysis calls — initial analysis and user continuation responses. */
    ANALYSIS,

    /** Phase 1 system question loop calls — entity metadata and full definition lookups. */
    SYSTEM_QUESTION,

    /** Phase 2 step generation calls — main generation, inline ManageInfo, formulas, functions. */
    STEP_GENERATION,

    /**
     * Standalone content-generation calls for conversation titles, descriptions, and icon prompts.
     * These calls run outside any step-generation job and use a short-lived ephemeral job context.
     */
    CONTENT_GENERATION,

    /**
     * Standalone solve-a-problem calls invoked by the Solve A Problem catalog request.
     * These calls run outside any step-generation job and use a short-lived ephemeral job context.
     */
    SOLVE_A_PROBLEM,

    /** Any LLM call that does not map to a more specific type. */
    OTHER
}
