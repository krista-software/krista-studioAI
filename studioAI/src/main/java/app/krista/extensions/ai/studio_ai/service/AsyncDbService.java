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

import app.krista.extensions.ai.studio_ai.utils.AIAsyncJob;
import app.krista.extensions.util.KeyValueStore;
import com.google.gson.reflect.TypeToken;

import java.util.HashMap;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.Constants.GSON;

public class AsyncDbService {

    private static final String AI_STEP_JOBS_DB = "ai_step_jobs_db";
    private static AsyncDbService INSTANCE;
    private final KeyValueStore store;
    private final Map<String, AIAsyncJob> db;

    private AsyncDbService(KeyValueStore store) {
        this.store = store;
        this.db = loadDatabase();
    }

    /**
     * Gets or creates the singleton instance of AsyncDbService.
     * This method is thread-safe and ensures only one instance exists.
     *
     * @param store the KeyValueStore for persisting async job data
     * @return the singleton AsyncDbService instance
     */
    public static synchronized AsyncDbService getInstance(KeyValueStore store) {
        if (INSTANCE == null) {
            INSTANCE = new AsyncDbService(store);
        }
        return INSTANCE;
    }

    /**
     * Loads the async job database from the KeyValueStore.
     * If no database exists, returns an empty map.
     *
     * @return a map of job IDs to AIAsyncJob objects
     */
    private Map<String, AIAsyncJob> loadDatabase() {
        if (store.contains(AI_STEP_JOBS_DB)) {
            String dbAsString = (String) store.get(AI_STEP_JOBS_DB);
            return GSON.fromJson(dbAsString, new TypeToken<Map<String, AIAsyncJob>>() {
            }.getType());
        }
        return new HashMap<>();
    }

    /**
     * Stores or updates an async job in the database and persists to KeyValueStore.
     * This method is thread-safe.
     *
     * @param jobId the unique identifier for the job
     * @param job the AIAsyncJob object containing job status and result
     */
    public synchronized void put(String jobId, AIAsyncJob job) {
        db.put(jobId, job);
        save();
    }

    /**
     * Retrieves an async job from the database by its ID.
     *
     * @param taskId the unique identifier for the job
     * @return the AIAsyncJob object, or null if not found
     */
    public AIAsyncJob get(String taskId) {
        return db.getOrDefault(taskId, null);
    }

    /**
     * Removes an async job from the database and persists the change.
     *
     * @param taskId the unique identifier for the job to remove
     */
    public void remove(String taskId) {
        db.remove(taskId);
        save();
    }

    /**
     * Checks if an async job exists in the database.
     *
     * @param taskId the unique identifier for the job
     * @return true if the job exists, false otherwise
     */
    public boolean present(String taskId) {
        return db.containsKey(taskId);
    }

    /**
     * Persists the current state of the async job database to KeyValueStore.
     * This method is thread-safe.
     */
    public synchronized void save() {
        store.put(AI_STEP_JOBS_DB, GSON.toJson(db));
    }

    /**
     * Removes async jobs older than 30 minutes (1,800,000 milliseconds) from the database.
     * This prevents unbounded growth of the job database.
     * This method is thread-safe.
     */
    public synchronized void cleanUp() {
        if (db == null || db.isEmpty()) {
            return;
        }
        db.entrySet().removeIf(entry ->
                entry.getValue().getUpdatedTimeStamp() == null ||
                        System.currentTimeMillis() - entry.getValue().getUpdatedTimeStamp() > 1800000);
        save();
    }

}
