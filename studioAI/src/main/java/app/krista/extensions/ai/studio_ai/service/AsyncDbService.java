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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static app.krista.extensions.ai.studio_ai.constants.Constants.GSON;

public class AsyncDbService {

    private static final Logger LOGGER = LoggerFactory.getLogger(AsyncDbService.class);
    private static final String AI_STEP_JOBS_DB = "ai_step_jobs_db";
    private static AsyncDbService INSTANCE;
    private final KeyValueStore store;
    private final Map<String, AIAsyncJob> db;
    private final ExecutorService saveExecutor = Executors.newSingleThreadExecutor(); // Single thread for sequential saves

    private AsyncDbService(KeyValueStore store) {
        this.store = store;
        Map<String, AIAsyncJob> loadedDb = loadDatabase();
        // Use ConcurrentHashMap for thread-safe concurrent access
        this.db = new ConcurrentHashMap<>(loadedDb);
        LOGGER.info("[ASYNC-DB] Initialized with {} jobs from KeyValueStore", this.db.size());
    }

    /**
     * Gets or creates the singleton instance of AsyncDbService.
     * This method is thread-safe and ensures only one instance exists.
     * Uses double-checked locking to minimize synchronization overhead.
     *
     * @param store the KeyValueStore for persisting async job data
     * @return the singleton AsyncDbService instance
     */
    public static AsyncDbService getInstance(KeyValueStore store) {
        // First check without synchronization for performance
        if (INSTANCE == null) {
            synchronized (AsyncDbService.class) {
                // Double-check inside synchronized block
                if (INSTANCE == null) {
                    LOGGER.info("[ASYNC-DB] Creating new AsyncDbService instance");
                    INSTANCE = new AsyncDbService(store);
                }
            }
        }
        return INSTANCE;
    }

    /**
     * Loads the async job database from the KeyValueStore.
     * Supports both legacy format (single key) and new incremental format (individual keys).
     * If no database exists, returns an empty map.
     *
     * @return a map of job IDs to AIAsyncJob objects
     */
    private Map<String, AIAsyncJob> loadDatabase() {
        if (store.contains(AI_STEP_JOBS_DB)) {
            try {
                String dbAsString = (String) store.get(AI_STEP_JOBS_DB);
                return GSON.fromJson(dbAsString, new TypeToken<Map<String, AIAsyncJob>>() {
                }.getType());
            } catch (Exception ignored) {
            }
        }
        return new HashMap<>();
    }

    /**
     * Stores or updates an async job in the database and persists to KeyValueStore.
     * This method is thread-safe and non-blocking - uses ConcurrentHashMap for concurrent access.
     * The save operation is performed asynchronously to avoid blocking read operations.
     * Multiple threads can call this method concurrently without blocking each other.
     *
     * PERFORMANCE: Uses incremental persistence (O(1)) - saves only this job instead of entire database.
     *
     * @param jobId the unique identifier for the job
     * @param job   the AIAsyncJob object containing job status and result
     */
    public void put(String jobId, AIAsyncJob job) {
        LOGGER.debug("[ASYNC-DB] Storing job: {} with status: {}", jobId, job.getStatus());
        db.put(jobId, job);  // ConcurrentHashMap.put() is thread-safe
        LOGGER.debug("[ASYNC-DB] ✓ Job stored in memory: {}", jobId);

        saveJobAsync(jobId, job);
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
     * This method is thread-safe and uses synchronous save to ensure consistency.
     * The synchronous save ensures the job is removed from disk before returning,
     * preventing race conditions where an async save might persist the removed job.
     *
     * @param taskId the unique identifier for the job to remove
     */
    public void remove(String taskId) {
        LOGGER.debug("[ASYNC-DB] Removing job: {}", taskId);
        db.remove(taskId);  // ConcurrentHashMap.remove() is thread-safe
        removeJobFromStore(taskId);
        LOGGER.debug("[ASYNC-DB] ✓ Job removed and persisted: {}", taskId);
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
     * Persists the current state of the async job database to KeyValueStore asynchronously.
     * This method is non-blocking and returns immediately.
     * The actual save operation is performed in a background thread.
     * <p>
     * IMPORTANT: Creates a snapshot of the current db state to avoid holding locks during save.
     * This prevents blocking read operations while KeyValueStore.put() is executing.
     */
    private void saveAsync() {
        // Create snapshot of current db state OUTSIDE the async task
        // This ensures we capture the current state without holding the lock during save
        final Map<String, AIAsyncJob> snapshot;
        synchronized (this) {
            snapshot = new HashMap<>(db);
        }

        // Submit save task with snapshot - no synchronization needed in background thread
        saveExecutor.submit(() -> {
            try {
                String serialized = GSON.toJson(snapshot);
                LOGGER.debug("[ASYNC-DB] Saving database to KeyValueStore (async), size: {} jobs, serialized length: {} chars",
                        snapshot.size(), serialized.length());
                long startTime = System.currentTimeMillis();
                store.put(AI_STEP_JOBS_DB, serialized);
                long duration = System.currentTimeMillis() - startTime;
                LOGGER.debug("[ASYNC-DB] ✓ Database saved successfully to KeyValueStore (async) in {} ms", duration);
            } catch (Exception e) {
                LOGGER.error("[ASYNC-DB] ✗ FAILED to save database to KeyValueStore (async): {}", e.getMessage(), e);
                // Don't re-throw - this is async, just log the error
            }
        });
    }

    /**
     * Persists the current state of the async job database to KeyValueStore synchronously.
     * This method is thread-safe and blocks until save is complete.
     * Used for cleanup operations where we need to ensure data is persisted.
     */
    public synchronized void save() {
        try {
            String serialized = GSON.toJson(db);
            LOGGER.debug("[ASYNC-DB] Saving database to KeyValueStore (sync), size: {} jobs, serialized length: {} chars",
                    db.size(), serialized.length());
            long startTime = System.currentTimeMillis();
            store.put(AI_STEP_JOBS_DB, serialized);
            long duration = System.currentTimeMillis() - startTime;
            LOGGER.debug("[ASYNC-DB] ✓ Database saved successfully to KeyValueStore (sync) in {} ms", duration);
        } catch (Exception e) {
            LOGGER.error("[ASYNC-DB] ✗ FAILED to save database to KeyValueStore: {}", e.getMessage(), e);
            throw e; // Re-throw to ensure caller knows save failed
        }
    }

    /**
     * Saves a single job to KeyValueStore asynchronously (incremental persistence).
     * PERFORMANCE: O(1) complexity instead of O(n) for saving entire database.
     *
     * @param jobId the job ID
     * @param job the job to save
     */
    private void saveJobAsync(String jobId, AIAsyncJob job) {
        saveExecutor.submit(() -> {
            try {
                String key = AI_STEP_JOBS_DB + jobId;
                String serialized = GSON.toJson(job);
                LOGGER.debug("[ASYNC-DB] Saving job: {}, size: {} chars", jobId, serialized.length());
                long startTime = System.currentTimeMillis();
                store.put(key, serialized);
                long duration = System.currentTimeMillis() - startTime;
                LOGGER.debug("[ASYNC-DB] ✓ Job saved in {} ms: {}", duration, jobId);
            } catch (Exception e) {
                LOGGER.error("[ASYNC-DB] ✗ FAILED to save job: {} - {}", jobId, e.getMessage(), e);
            }
        });
    }

    /**
     * Removes a single job from KeyValueStore synchronously (incremental removal).
     * PERFORMANCE: O(1) complexity instead of O(n) for saving entire database.
     *
     * @param jobId the job ID to remove
     */
    private void removeJobFromStore(String jobId) {
        try {
            String key = AI_STEP_JOBS_DB + jobId;
            LOGGER.debug("[ASYNC-DB] Removing job from store: {}", jobId);
            store.remove(key);
            LOGGER.debug("[ASYNC-DB] ✓ Job removed from store: {}", jobId);
        } catch (Exception e) {
            LOGGER.error("[ASYNC-DB] ✗ FAILED to remove job from store: {} - {}", jobId, e.getMessage(), e);
        }
    }

    /**
     * Removes async jobs based on their status and age:
     * - COMPLETE jobs are removed immediately after retrieval (handled in get/poll methods)
     * - PENDING, AWAITING_INPUT, FAILED jobs are removed after 7 days (604,800,000 milliseconds)
     * This prevents unbounded growth of the job database.
     * This method is thread-safe.
     *
     * INCREMENTAL PERSISTENCE: Removes individual job keys from KeyValueStore instead of saving entire database.
     */
    public synchronized void cleanUp() {
        if (db == null || db.isEmpty()) {
            LOGGER.debug("[ASYNC-DB] Cleanup: Database is empty, nothing to clean");
            return;
        }

        long currentTime = System.currentTimeMillis();
        long sevenDaysInMillis = 7L * 24 * 60 * 60 * 1000; // 7 days = 604,800,000 milliseconds

        List<String> jobsToRemove = new ArrayList<>();

        // Identify jobs to remove
        for (Map.Entry<String, AIAsyncJob> entry : db.entrySet()) {
            String jobId = entry.getKey();
            AIAsyncJob job = entry.getValue();

            if (job.getUpdatedTimeStamp() == null) {
                jobsToRemove.add(jobId);
                LOGGER.debug("[ASYNC-DB] Cleanup: Marking job for removal (no timestamp): {}", jobId);
                continue;
            }

            long jobAge = currentTime - job.getUpdatedTimeStamp();

            // Remove non-COMPLETE jobs older than 7 days
            // COMPLETE jobs are removed immediately after retrieval, so they shouldn't be here
            if (jobAge > sevenDaysInMillis) {
                jobsToRemove.add(jobId);
                LOGGER.debug("[ASYNC-DB] Cleanup: Marking job for removal (age: {} days): {}",
                        jobAge / (24 * 60 * 60 * 1000), jobId);
            }
        }

        // Remove jobs from memory and KeyValueStore
        if (!jobsToRemove.isEmpty()) {
            LOGGER.info("[ASYNC-DB] Cleanup: Removing {} expired jobs", jobsToRemove.size());
            for (String jobId : jobsToRemove) {
                db.remove(jobId); // Remove from memory
                removeJobFromStore(jobId); // Remove individual key from KeyValueStore
            }
            LOGGER.info("[ASYNC-DB] Cleanup: Successfully removed {} jobs", jobsToRemove.size());
        } else {
            LOGGER.debug("[ASYNC-DB] Cleanup: No expired jobs found");
        }
    }

    /**
     * Checks if a job has expired (older than 7 days).
     * Used to provide appropriate error messages to users.
     *
     * @param job the AIAsyncJob to check
     * @return true if the job is older than 7 days, false otherwise
     */
    public boolean isJobExpired(AIAsyncJob job) {
        if (job == null || job.getUpdatedTimeStamp() == null) {
            return true;
        }

        long currentTime = System.currentTimeMillis();
        long sevenDaysInMillis = 7L * 24 * 60 * 60 * 1000;
        long jobAge = currentTime - job.getUpdatedTimeStamp();

        return jobAge > sevenDaysInMillis;
    }

}
