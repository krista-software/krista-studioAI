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

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Type;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Handles merging of available requests into optionsSettings.
 * Extracted from StepJSONService to reduce file size.
 */
public class RequestDataMerger {

    private static final Logger LOGGER = LoggerFactory.getLogger(RequestDataMerger.class);

    /**
     * Merges AVAILABLE_REQUESTS into optionsSettings.requests.
     * Returns true if data was updated.
     */
    @SuppressWarnings("unchecked")
    public static boolean mergeAvailableRequests(Gson gson, String systemData, Map<String, Object> optionsSettings) {
        try {
            // Parse the search results (Map<String, Map<String, Object>>)
            Type requestMapType = new TypeToken<Map<String, Map<String, Object>>>() {
            }.getType();
            Map<String, Map<String, Object>> newRequests = gson.fromJson(systemData, requestMapType);

            if (newRequests != null && !newRequests.isEmpty()) {
                // Get existing requests from optionsSettings
                Object existingObj = optionsSettings.get("requests");
                Map<String, Map<String, Object>> existingRequests = new LinkedHashMap<>();
                if (existingObj instanceof Map) {
                    existingRequests = (Map<String, Map<String, Object>>) existingObj;
                }

                // Merge: Add new requests to existing ones
                // Use LinkedHashMap to preserve insertion order
                Map<String, Map<String, Object>> mergedRequests = new LinkedHashMap<>(existingRequests);
                int addedCount = 0;
                for (Map.Entry<String, Map<String, Object>> entry : newRequests.entrySet()) {
                    if (!mergedRequests.containsKey(entry.getKey())) {
                        mergedRequests.put(entry.getKey(), entry.getValue());
                        addedCount++;
                    } else {
                        LOGGER.debug("Request '{}' already exists in optionsSettings.requests, skipping",
                                entry.getValue().get("requestName"));
                    }
                }

                // Update optionsSettings with merged requests
                optionsSettings.put("requests", mergedRequests);
                LOGGER.info("Merged requests: {} existing + {} new = {} total requests",
                        existingRequests.size(), addedCount, mergedRequests.size());
                return true;
            }
            return false;
        } catch (Exception e) {
            LOGGER.warn("Failed to parse request data for storage: {}", e.getMessage());
            return false;
        }
    }

    /**
     * Merge enriched request definitions into {@code optionsSettings.enrichedRequests},
     * keyed by requestId. Returns true when any entry was added or updated.
     */
    @SuppressWarnings("unchecked")
    public static boolean mergeRequestFullDefinitions(Gson gson, String systemData,
                                                       Map<String, Object> optionsSettings) {
        try {
            Type definitionMapType = new TypeToken<Map<String, Map<String, Object>>>() {
            }.getType();
            Map<String, Map<String, Object>> newDefinitions = gson.fromJson(systemData, definitionMapType);
            if (newDefinitions == null || newDefinitions.isEmpty()) {
                return false;
            }

            Object existingObj = optionsSettings.get("enrichedRequests");
            Map<String, Map<String, Object>> existing = new LinkedHashMap<>();
            if (existingObj instanceof Map) {
                existing = (Map<String, Map<String, Object>>) existingObj;
            }

            Map<String, Map<String, Object>> merged = new LinkedHashMap<>(existing);
            int addedCount = 0;
            for (Map.Entry<String, Map<String, Object>> entry : newDefinitions.entrySet()) {
                merged.put(entry.getKey(), entry.getValue());
                if (!existing.containsKey(entry.getKey())) {
                    addedCount++;
                }
            }
            optionsSettings.put("enrichedRequests", merged);
            LOGGER.info("Merged enriched requests: {} existing + {} new = {} total",
                    existing.size(), addedCount, merged.size());
            return true;
        } catch (Exception e) {
            LOGGER.warn("Failed to parse REQUEST_FULL_DEFINITION data: {}", e.getMessage());
            return false;
        }
    }
}

