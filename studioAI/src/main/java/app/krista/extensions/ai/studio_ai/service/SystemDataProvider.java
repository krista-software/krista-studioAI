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

import app.krista.extension.executor.Invoker;
import app.krista.extension.request.CatalogRequest;
import app.krista.ksdk.entities.Entities;
import app.krista.ksdk.workspace.CatalogRequestEntityService;
import app.krista.ksdk.workspace.EntityMetaData;
import app.krista.ksdk.workspace.Workspace;
import app.krista.model.entity.EntityType;
import com.kristasoft.common.holders.ThreadLocalProxy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Provides system data for the analysis phase of bi-directional step generation.
 * Handles fetching entity metadata and catalog request information using CatalogRequestEntityService.
 */
public class SystemDataProvider {

    private static final Logger LOGGER = LoggerFactory.getLogger(SystemDataProvider.class);
    private static final int DEFAULT_SEARCH_LIMIT = 10;
    private static final long TIMEOUT_SECONDS = 60;

    /**
     * Shared static executor service for all SystemDataProvider instances.
     * Prevents thread leaks from creating multiple executor services.
     * Thread names use a stable incrementing index (e.g., SystemDataProvider-Shared-1..N)
     * for easier log correlation and debugging.
     */
    private static final AtomicInteger THREAD_COUNTER = new AtomicInteger(1);
    private static final ExecutorService SHARED_EXECUTOR = Executors.newFixedThreadPool(
            10, // Fixed pool size for concurrent operations
            r -> {
                Thread thread = new Thread(r);
                thread.setDaemon(true);
                thread.setName("SystemDataProvider-Shared-" + THREAD_COUNTER.getAndIncrement());
                return thread;
            }
    );

    private final CatalogRequestEntityService catalogRequestEntityService;
    private final Invoker invoker;
    private final Entities entitiesRegistry;
    private final Workspace workspace;

    /**
     * Creates a new SystemDataProvider instance with the specified services.
     * Uses shared static executor service to prevent thread leaks.
     *
     * @param catalogRequestEntityService the catalog request entity service
     * @param invoker                     the invoker reference
     * @param entitiesRegistry            the entities registry for KSDK calls
     * @param workspace                   the workspace for conversation access
     */
    public SystemDataProvider(CatalogRequestEntityService catalogRequestEntityService,
                              Invoker invoker,
                              Entities entitiesRegistry,
                              Workspace workspace) {

        this.catalogRequestEntityService = catalogRequestEntityService;
        this.invoker = invoker;
        this.entitiesRegistry = entitiesRegistry;
        this.workspace = workspace;
    }

    /**
     * Shuts down the shared executor service.
     * Should be called during application shutdown.
     */
    public static void shutdownSharedExecutor() {
        if (!SHARED_EXECUTOR.isShutdown()) {
            LOGGER.info("Shutting down shared SystemDataProvider executor");
            SHARED_EXECUTOR.shutdown();
            try {
                if (!SHARED_EXECUTOR.awaitTermination(5, TimeUnit.SECONDS)) {
                    SHARED_EXECUTOR.shutdownNow();
                }
            } catch (InterruptedException e) {
                SHARED_EXECUTOR.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
    }

    /**
     * Executes a callable with timeout while preserving all thread-local contexts.
     * Uses ThreadLocalProxy to capture and restore all thread contexts (MDC, InvokerContext, AuthorizationContext, etc.)
     * in the executor thread.
     *
     * Uses shared static executor service for all timeout operations.
     *
     * @param callable      The callable to execute
     * @param operationName Name of the operation for logging
     * @param <T>           Return type
     * @return Result from the callable
     * @throws Exception if execution fails or times out
     */
    private <T> T executeWithTimeout(Callable<T> callable, String operationName) throws Exception {
        final Map<Class<?>, Object> currentContexts = ThreadLocalProxy.getAll();
        Future<T> future = SHARED_EXECUTOR.submit(() -> {
            try {
                if (currentContexts != null) {
                    ThreadLocalProxy.setAll(currentContexts);
                }
                return callable.call();
            } finally {
                ThreadLocalProxy.removeAll();
            }
        });

        try {
            return future.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (TimeoutException e) {
            future.cancel(true);
            LOGGER.error("{} timed out after {} seconds", operationName, TIMEOUT_SECONDS);
            throw new RuntimeException(String.format("%s timed out after %d seconds", operationName, TIMEOUT_SECONDS), e);
        } catch (ExecutionException e) {
            future.cancel(true);
            handleExecutionException(e, operationName);
            return null; // Never reached, but required for compilation
        } catch (InterruptedException e) {
            future.cancel(true);
            Thread.currentThread().interrupt();
            LOGGER.error("{} was interrupted", operationName);
            throw new RuntimeException(String.format("%s was interrupted", operationName), e);
        }
    }

    /**
     * Handles ExecutionException by unwrapping and re-throwing the cause.
     *
     * @param e             The ExecutionException
     * @param operationName Name of the operation for logging
     * @throws Exception the unwrapped exception
     */
    private void handleExecutionException(ExecutionException e, String operationName) throws Exception {
        Throwable cause = e.getCause();
        String errorMessage = cause != null ? cause.getMessage() : "Unknown error";
        LOGGER.error("{} failed with exception: {}", operationName, errorMessage);

        if (cause instanceof Exception) {
            throw (Exception) cause;
        } else if (cause instanceof Error) {
            throw (Error) cause;
        } else {
            throw new RuntimeException(String.format("%s failed with unexpected throwable", operationName), cause);
        }
    }

    /**
     * Searches for relevant entities based on the search query.
     * Uses CatalogRequestEntityService to perform semantic search across workspace entities.
     *
     * @param searchQuery     Natural language query describing what entities to find
     * @param optionsSettings Options containing additional context (optional)
     * @return List of matching entities with their metadata, or empty list if none found
     */
    public List<Map<String, Object>> searchEntities(String searchQuery, Map<String, Object> optionsSettings) {
        return searchEntities(searchQuery, DEFAULT_SEARCH_LIMIT, optionsSettings);
    }

    /**
     * Searches for relevant entities based on the search query with custom limit.
     * Uses CatalogRequestEntityService to perform semantic search across workspace entities.
     *
     * @param searchQuery     Natural language query describing what entities to find
     * @param limit           Maximum number of entities to return
     * @param optionsSettings Options containing additional context (optional)
     * @return List of matching entities with their metadata, or empty list if none found
     */
    public List<Map<String, Object>> searchEntities(String searchQuery, int limit, Map<String, Object> optionsSettings) {

        if (searchQuery == null || searchQuery.trim().isEmpty()) {
            LOGGER.warn("Search query is null or empty, returning empty list");
            return Collections.emptyList();
        }

        try {
            // Get workspaceId from invoker
            String workspaceId = invoker.getWorkspaceId();
            if (workspaceId == null || workspaceId.isEmpty()) {
                LOGGER.error("WorkspaceId not found in invoker, cannot search entities");
                return Collections.emptyList();
            }

            LOGGER.info("Searching entities with query: '{}' (workspaceId: {}, limit: {})",
                    searchQuery, workspaceId, limit);

            // Validate catalogRequestEntityService is available
            if (catalogRequestEntityService == null) {
                LOGGER.warn("CatalogRequestEntityService is null. Cannot search entities. Returning empty list.");
                return Collections.emptyList();
            }

            // Call CatalogRequestEntityService to search entities with timeout
            LOGGER.info("Calling catalogRequestEntityService.searchRelevantEntities() with {} second timeout - START", TIMEOUT_SECONDS);
            long startTime = System.currentTimeMillis();

            try {
                // Execute with timeout and thread context propagation
                List<Map<String, Object>> entities = executeWithTimeout(
                        () -> catalogRequestEntityService.searchRelevantEntities(searchQuery, limit),
                        "catalogRequestEntityService.searchRelevantEntities()"
                );

                long endTime = System.currentTimeMillis();
                long duration = endTime - startTime;
                LOGGER.info("catalogRequestEntityService.searchRelevantEntities() completed in {} ms", duration);

                if (entities == null || entities.isEmpty()) {
                    LOGGER.info("No entities found for query: '{}' (took {} ms)", searchQuery, duration);
                    return Collections.emptyList();
                }

                LOGGER.info("Found {} entities for query: '{}' (took {} ms)", entities.size(), searchQuery, duration);
                return entities;

            } catch (Exception e) {
                long duration = System.currentTimeMillis() - startTime;
                LOGGER.warn("Entity search FAILED after {} ms for query '{}': {} - {}. Returning empty list.",
                        duration, searchQuery, e.getClass().getSimpleName(), e.getMessage());
                LOGGER.debug("Full stack trace for entity search failure:", e);
                return Collections.emptyList();
            }

        } catch (Exception e) {
            LOGGER.error("Error searching entities for query '{}': {}", searchQuery, e.getMessage(), e);
            return Collections.emptyList();
        }
    }

    /**
     * Searches for relevant catalog requests based on the search query.
     * Uses CatalogRequestEntityService to perform semantic search across workspace requests.
     * Returns the same Map format used in Ask A System and System Trigger prompts.
     *
     * @param searchQuery     Natural language query describing what requests to find
     * @param stepType        Step type (e.g., "CST_1020" for System Trigger, null for all types)
     * @param optionsSettings Options containing additional context (optional)
     * @return Map of matching requests with their metadata (same format as optionsSettings.requests), or empty map if none found
     */
    public Map<String, Map<String, Object>> searchRequests(String searchQuery, String stepType, Map<String, Object> optionsSettings) {

        if (searchQuery == null || searchQuery.trim().isEmpty()) {
            LOGGER.warn("Search query is null or empty, returning empty map");
            return Collections.emptyMap();
        }

        try {
            // Get workspaceId from invoker
            String workspaceId = invoker.getWorkspaceId();
            if (workspaceId == null || workspaceId.isEmpty()) {
                LOGGER.error("WorkspaceId not found in invoker, cannot search requests");
                return Collections.emptyMap();
            }

            // System Trigger uses WAIT_FOR_EVENT requests only; Ask A System uses
            // QUERY_SYSTEM + CHANGE_SYSTEM (triggers excluded). Mirrors FnAIGenStepJSON.
            List<CatalogRequest.Type> requestTypes = "CST_1020".equals(stepType)
                    ? List.of(CatalogRequest.Type.WAIT_FOR_EVENT)
                    : List.of(CatalogRequest.Type.QUERY_SYSTEM, CatalogRequest.Type.CHANGE_SYSTEM);

            LOGGER.info("Searching requests with query: '{}', stepType: '{}', requestTypes: '{}' (workspaceId: {})",
                    searchQuery, stepType, requestTypes, workspaceId);

            // Validate catalogRequestEntityService is available
            if (catalogRequestEntityService == null) {
                LOGGER.warn("CatalogRequestEntityService is null. Cannot search requests. Returning empty map.");
                return Collections.emptyMap();
            }
            // Call CatalogRequestEntityService to generate request map with timeout
            LOGGER.info("Calling catalogRequestEntityService.generateRequestMap() with {} second timeout - START", TIMEOUT_SECONDS);
            long startTime = System.currentTimeMillis();

            try {
                final List<CatalogRequest.Type> finalRequestTypes = requestTypes;
                Map<String, Map<String, Object>> requestMap = executeWithTimeout(
                        () -> catalogRequestEntityService.generateRequestMap(searchQuery, finalRequestTypes),
                        "catalogRequestEntityService.generateRequestMap()"
                );

                long endTime = System.currentTimeMillis();
                long duration = endTime - startTime;
                LOGGER.info("catalogRequestEntityService.generateRequestMap() completed in {} ms", duration);

                if (requestMap == null || requestMap.isEmpty()) {
                    LOGGER.info("No requests found for query: '{}' with stepType: '{}', requestTypes: '{}' (took {} ms)",
                            searchQuery, stepType, requestTypes, duration);
                    return Collections.emptyMap();
                }

                LOGGER.info("Found {} requests for query: '{}' with stepType: '{}', requestTypes: '{}' (took {} ms)",
                        requestMap.size(), searchQuery, stepType, requestTypes, duration);
                return requestMap;

            } catch (Exception e) {
                long duration = System.currentTimeMillis() - startTime;
                LOGGER.warn("Request search FAILED after {} ms for query '{}' with stepType '{}', requestTypes '{}': {} - {}. Returning empty map.",
                        duration, searchQuery, stepType, requestTypes, e.getClass().getSimpleName(), e.getMessage());
                LOGGER.debug("Full stack trace for request search failure:", e);
                return Collections.emptyMap();
            }

        } catch (Exception e) {
            LOGGER.error("Error searching requests for query '{}' with stepType '{}': {}", searchQuery, stepType, e.getMessage(), e);
            return Collections.emptyMap();
        }
    }


    /**
     * Gets entity metadata (invokers, catalogs) for a specific entity using CatalogRequestEntityService.
     * Returns EntityMetaData containing:
     * - supportedCatalogs: catalogs where entity definition is available (definition source)
     * - supportedInvokers: invokers where entity definition is available (definition source)
     * - storeInvokers: invokers that can be used as store source
     *
     * @param entityType  The entity type (same as used for getEntityDefinition)
     * @return EntityMetaData containing invokers and catalogs, or null if not found
     */
    public EntityMetaData getEntityMetaData(EntityType entityType) {
        if (catalogRequestEntityService == null) {
            LOGGER.warn("CatalogRequestEntityService is null. Cannot get entity metadata.");
            return null;
        }

        // Call CatalogRequestEntityService to get entity metadata with timeout
        LOGGER.info("Calling catalogRequestEntityService.getEntityMetaData() for entity: {} (id: {}) with {} second timeout - START",
                entityType.getEntityName(), entityType.getEntityId(), TIMEOUT_SECONDS);
        long startTime = System.currentTimeMillis();

        try {
            // Execute with timeout and thread context propagation
            EntityMetaData entityMetaData = executeWithTimeout(
                    () -> catalogRequestEntityService.getEntityMetaData(entityType),
                    "catalogRequestEntityService.getEntityMetaData()"
            );

            long endTime = System.currentTimeMillis();
            long duration = endTime - startTime;

            if (entityMetaData == null) {
                LOGGER.info("No metadata found for entity: {} (id: {}) (took {} ms)",
                        entityType.getEntityName(), entityType.getEntityId(), duration);
                return null;
            }

            LOGGER.info("Successfully retrieved metadata for entity: {} (took {} ms)",
                    entityType.getEntityName(), duration);
            return entityMetaData;

        } catch (Exception e) {
            long endTime = System.currentTimeMillis();
            long duration = endTime - startTime;
            LOGGER.info("Error getting entity metadata for entity '{}' after {} ms: {}",
                    entityType.getEntityName(), duration, e.getMessage(), e);
            return null;
        }
    }

    /**
     * Enriches multiple entities with full field definitions AND metadata (invokers, catalogs).
     * This is Step 2 of the entity handling flow - called after LLM identifies which entities to use.
     *
     * Calls:
     * 1. entitiesRegistry.getEntityDefinition() - to get field definitions
     * 2. catalogRequestEntityService.getEntityMetaData() - to get invokers and catalogs
     *
     * @param identifiedEntities List of entities to enrich (each with entityName, ecosystemName, domainName, catalogId/invokerId)
     * @param optionsSettings    Options containing workspaceEntitiesMetaData
     * @return List of enriched entities with full field definitions AND metadata, or empty list if none found
     */
    public List<Map<String, String>> enrichEntitiesWithFullDefinitions(List<Map<String, String>> identifiedEntities, Map<String, Object> optionsSettings) {

        if (identifiedEntities == null || identifiedEntities.isEmpty()) {
            LOGGER.warn("No entities provided for enrichment");
            return new ArrayList<>();
        }

        LOGGER.info("Enriching {} entities with full field definitions and metadata", identifiedEntities.size());

        // Use EntityService to enrich entities with field definitions AND metadata
        // Pass 'this' (SystemDataProvider) so EntityService can call getEntityMetaData()
        EntityService entityService = new EntityService(entitiesRegistry);
        List<Map<String, String>> enrichedEntities = entityService.enrichEntitiesWithDefinitions(
                identifiedEntities, optionsSettings, this);

        if (enrichedEntities == null || enrichedEntities.isEmpty()) {
            LOGGER.warn("Failed to enrich entities");
            return new ArrayList<>();
        }

        LOGGER.info("Successfully enriched {} entities using EntityService", enrichedEntities.size());
        return enrichedEntities;
    }

    /**
     * Resolve full input parameter schemas for the given request IDs from the
     * {@code "requests"} map in options. Returns a map keyed by requestId, each value
     * carrying {@code name} and {@code inputParams}. Missing ids surface as
     * {@code {"error": ...}} entries.
     */
    @SuppressWarnings("unchecked")
    public Map<String, Map<String, Object>> enrichRequestsWithFullDefinitions(
            List<String> requestIds, Map<String, Object> optionsSettings) {

        Map<String, Map<String, Object>> result = new LinkedHashMap<>();
        if (requestIds == null || requestIds.isEmpty()) {
            return result;
        }

        Map<String, Map<String, Object>> requests = (optionsSettings == null) ? null
                : (Map<String, Map<String, Object>>) optionsSettings.get("requests");
        if (requests == null || requests.isEmpty()) {
            for (String id : requestIds) {
                result.put(id, Map.of("error", "no requests loaded in optionsSettings"));
            }
            return result;
        }

        for (String requestId : requestIds) {
            if (requestId == null || requestId.isEmpty()) {
                continue;
            }
            Map<String, Object> matched = null;
            // Match either "<requestId>_<invokerId>" (extension-supplied request) or
            // "<requestId>" alone (domain-level custom request with no invoker binding).
            String prefix = requestId + "_";
            for (Map.Entry<String, Map<String, Object>> entry : requests.entrySet()) {
                String key = entry.getKey();
                if (key != null && (key.equals(requestId) || key.startsWith(prefix))) {
                    matched = entry.getValue();
                    break;
                }
            }
            if (matched == null) {
                result.put(requestId, Map.of("error", "request id not in available_requests"));
                continue;
            }
            Map<String, Map<String, String>> inputs =
                    (Map<String, Map<String, String>>) matched.get("inputs");
            Map<String, Object> requestPojo = (Map<String, Object>) matched.get("request");
            String inputParamsJson = app.krista.extensions.ai.studio_ai.utils.RequestInputParamsFormatter
                    .formatInputParams(inputs, requestPojo, entitiesRegistry);

            // Parse the formatter output back into a structure so the outer map serializes
            // it as a JSON array rather than an escaped string.
            Object inputParamsValue = inputParamsJson;
            try {
                inputParamsValue = app.krista.extensions.ai.studio_ai.constants.Constants.OBJECT_MAPPER
                        .readValue(inputParamsJson, Object.class);
            } catch (Exception e) {
                LOGGER.warn("Failed to parse inputParams JSON for {}: {}", requestId, e.getMessage());
            }

            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("name", matched.get("requestName"));
            entry.put("inputParams", inputParamsValue);
            result.put(requestId, entry);
        }
        return result;
    }

    /**
     * Converts a list of {@link app.krista.ksdk.workspace.ConversationSummary} to metadata maps
     * for storage in optionsSettings. Logs results grouped by topic.
     *
     * @param conversations pre-loaded conversations from ConversationProvider
     * @return list of conversation metadata maps (conversationId, conversationName, description, topicId, topicName, mode)
     */
    public static List<Map<String, Object>> toConversationMaps(
            List<app.krista.ksdk.workspace.ConversationSummary> conversations) {

        if (conversations == null || conversations.isEmpty()) {

            LOGGER.info("No conversations provided. Returning empty list.");
            return Collections.emptyList();
        }

        // Group by topic for logging
        Map<String, List<app.krista.ksdk.workspace.ConversationSummary>> byTopic = new LinkedHashMap<>();
        for (app.krista.ksdk.workspace.ConversationSummary conv : conversations) {

            String topicName = conv.getTopicName() != null ? conv.getTopicName() : "No Topic";
            byTopic.computeIfAbsent(topicName, k -> new ArrayList<>()).add(conv);
        }

        List<Map<String, Object>> results = new ArrayList<>();

        for (Map.Entry<String, List<app.krista.ksdk.workspace.ConversationSummary>> entry : byTopic.entrySet()) {

            StringBuilder convNames = new StringBuilder();

            for (app.krista.ksdk.workspace.ConversationSummary conv : entry.getValue()) {

                Map<String, Object> map = new LinkedHashMap<>();
                map.put("conversationId", conv.getConversationId());
                map.put("conversationName", conv.getConversationName());
                map.put("description", conv.getDescription());
                map.put("mode", conv.getMode() != null ? conv.getMode().name() : null);
                map.put("topicId", conv.getTopicId());
                map.put("topicName", conv.getTopicName());
                results.add(map);

                if (!convNames.isEmpty()) convNames.append(", ");
                convNames.append(conv.getConversationName()).append(" (").append(conv.getMode()).append(")");
            }

            LOGGER.info("  Topic '{}': {} conversations — [{}]",
                    entry.getKey(), entry.getValue().size(), convNames);
        }

        LOGGER.info("Pre-loaded {} conversations from {} topics", results.size(), byTopic.size());
        return results;
    }
}

