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

import app.krista.extensions.ai.studio_ai.constants.ResourceLoader;
import com.google.gson.Gson;

import java.util.List;
import java.util.Map;

/**
 * Prompt loader for Entity Identification.
 * Identifies which entities are mentioned in the user query.
 */
public class EntityIdentificationPrompt {

    private static final String ENTITY_DATA_PLACEHOLDER = "<<ENTITY_DATA>>";
    private static final String QUERY_PLACEHOLDER = "<<QUERY>>";
    private static final Gson GSON = new Gson();

    private final String base;

    private static EntityIdentificationPrompt INSTANCE;

    private EntityIdentificationPrompt(String base) {
        this.base = base;
    }

    /**
     * Get the complete entity identification prompt with entity data and query.
     * Thread-safe singleton initialization using double-checked locking.
     *
     * @param fullEntityData List of entity metadata with invoker information
     * @param query User query to analyze
     * @return Complete prompt string
     */
    public static String get(List<Map<String, Object>> fullEntityData, String query) {
        if (INSTANCE == null) {
            synchronized (EntityIdentificationPrompt.class) {
                if (INSTANCE == null) {
                    String base = ResourceLoader.getResourceFileAsString("prompts/entity_identification.txt");
                    INSTANCE = new EntityIdentificationPrompt(base);
                }
            }
        }

        // Convert entity data to JSON string for the prompt
        String entityDataJson = GSON.toJson(fullEntityData);

        return INSTANCE.base
                .replace(ENTITY_DATA_PLACEHOLDER, entityDataJson)
                .replace(QUERY_PLACEHOLDER, query);
    }
}

