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

public class LlmConstants {

    public static final String DEFAULT_MODEL = "claude-sonnet-4-5-20250929";
    public static final int DEFAULT_MAX_TOKENS = 4096;
    public static final String DEFAULT_API_URL = "https://api.anthropic.com/v1/messages";
    public static final Double temperature = 0.7;
    public static final Double top_p = 0.95;
    public static final Double top_k = 10.0;
    public static final int DEFAULT_TIMEOUT_SECONDS = 60;
    public static final String GPT_4 = "gpt-4.1";

}
