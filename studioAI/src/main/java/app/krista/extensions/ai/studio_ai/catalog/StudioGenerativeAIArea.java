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

package app.krista.extensions.ai.studio_ai.catalog;

import app.krista.extension.executor.ExtensionResponse;
import app.krista.extension.executor.Invoker;
import app.krista.extension.impl.anno.*;
import app.krista.extensions.ai.studio_ai.ConversationDefinitionDeserializer;
import app.krista.extensions.ai.studio_ai.StatusMessageGenerator;
import app.krista.extensions.ai.studio_ai.TestDataGenerator;
import app.krista.extensions.ai.studio_ai.TestSamplesForFieldsGenerator;
import app.krista.extensions.ai.studio_ai.constants.Constants;
import app.krista.extensions.ai.studio_ai.cost.ContentGenerationContext;
import app.krista.extensions.ai.studio_ai.cost.ContentGenerationTelemetryHelper;
import app.krista.extensions.ai.studio_ai.cost.LLMCostTracker;
import app.krista.extensions.ai.studio_ai.cost.StepGenerationTelemetryEmitter;
import app.krista.extensions.ai.studio_ai.cost.SolveAProblemTelemetryContext;
import app.krista.extensions.ai.studio_ai.cost.SolveAProblemTelemetryHelper;
import app.krista.extensions.ai.studio_ai.dto.ConversationDefinition;
import app.krista.extensions.ai.studio_ai.dto.ConversationStep;
import app.krista.extensions.ai.studio_ai.dto.KristaConversationStep;
import app.krista.extensions.ai.studio_ai.exceptions.ConfigurationException;
import app.krista.extensions.ai.studio_ai.service.*;
import app.krista.extensions.ai.studio_ai.solve_a_problem.SolveAProblemService;
import app.krista.extensions.ai.studio_ai.step_json_builder.AttributeRegistry;
import app.krista.extensions.ai.studio_ai.step_title.StepTitleGeneratorFactory;
import app.krista.extensions.ai.studio_ai.step_title.steps.BaseStepTitleGenerator;
import app.krista.extensions.ai.studio_ai.utils.AIAsyncJob;
import app.krista.extensions.ai.studio_ai.utils.AsyncJobStatus;
import app.krista.extensions.util.KeyValueStore;
import app.krista.ksdk.entities.Entities;
import app.krista.ksdk.files.FileRepository;
import app.krista.ksdk.workspace.CatalogRequestEntityService;
import app.krista.ksdk.workspace.Workspace;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.kristasoft.common.holders.ThreadLocalProxy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.inject.Inject;
import javax.inject.Named;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import static app.krista.extensions.ai.studio_ai.constants.Constants.*;
import static app.krista.extensions.ai.studio_ai.utils.ExtensionUtils.createErrorResponse;


@SuppressWarnings("unchecked")
@Domain(id = "catEntryDomain_c3583afc-795e-47c2-9e3e-c5588668b2bc",
        name = "AI for Studio", ecosystemId = "catEntryEcosystem_2141418b-7dd8-4c04-865e-8763ba9aadcf",
        ecosystemName = "AI",
        ecosystemVersion = "04184575-ccb7-49ee-ba56-ba9d44339357")
public class StudioGenerativeAIArea {

    private static final Logger LOGGER = LoggerFactory.getLogger(StudioGenerativeAIArea.class);
    private final Gson gson = new GsonBuilder()
            .registerTypeAdapter(ConversationDefinition.class, new ConversationDefinitionDeserializer())
            .registerTypeAdapter(ConversationStep.class, new app.krista.extensions.ai.studio_ai.deserializers.ConversationStepDeserializer())
            .disableHtmlEscaping()
            .create();

    private final KeyValueStore keyValueStore;
    private final ExecutorService executorService = Executors.newFixedThreadPool(10);
    private final ScheduledExecutorService cleanupScheduler;
    private final Invoker self;
    private final FileRepository fileRepository;
    private final Entities registry;
    private final SystemDataProvider systemDataProvider;
    private final Workspace workspace;
    private final app.krista.ksdk.workspace.ConversationProvider conversationProvider;

    @Inject
    public StudioGenerativeAIArea(@Named("self") Invoker self,
                                  KeyValueStore keyValueStore, FileRepository fileRepository, Entities registry,
                                  CatalogRequestEntityService catalogRequestEntityService, Workspace workspace,
                                  app.krista.ksdk.workspace.ConversationProvider conversationProvider) {
        this.keyValueStore = keyValueStore;
        this.self = self;
        this.fileRepository = fileRepository;
        this.registry = registry;
        this.workspace = workspace;
        this.conversationProvider = conversationProvider;
        this.systemDataProvider = new SystemDataProvider(catalogRequestEntityService, self, registry, workspace);
        this.cleanupScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread thread = new Thread(r);
            thread.setDaemon(true);
            thread.setName("AsyncJob-Cleanup-Scheduler");
            return thread;
        });
        // Schedule cleanup every 60 minutes
        cleanupScheduler.scheduleAtFixedRate(() -> {
            try {
                LOGGER.info("[CLEANUP] Running scheduled async job cleanup");
                AsyncDbService.getInstance(keyValueStore).cleanUp();
                // Also purge cost contexts older than 2 hours to handle jobs that never polled COMPLETE
                LLMCostTracker.cleanupStale(2 * 60 * 60 * 1000L);
                LOGGER.info("[CLEANUP] Cleanup completed");
            } catch (Exception e) {
                LOGGER.error("[CLEANUP] Error during cleanup", e);
            }
        }, 1, 60, TimeUnit.MINUTES); // Initial delay: 1 min, then every 60 min

        LOGGER.info("StudioGenerativeAIArea initialized with background cleanup scheduler");
    }

    /**
     * Cleanup method called when extension area is destroyed.
     * Ensures proper shutdown of thread pools and resources.
     */
    @javax.annotation.PreDestroy
    public void shutdown() {
        LOGGER.info("Shutting down StudioGenerativeAIArea");

        // Shutdown cleanup scheduler
        if (cleanupScheduler != null && !cleanupScheduler.isShutdown()) {
            LOGGER.info("Shutting down cleanup scheduler");
            cleanupScheduler.shutdown();
            try {
                if (!cleanupScheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                    cleanupScheduler.shutdownNow();
                }
            } catch (InterruptedException e) {
                cleanupScheduler.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }

        // Shutdown SystemDataProvider executor
        SystemDataProvider.shutdownSharedExecutor();

        // Shutdown async job executor
        if (!executorService.isShutdown()) {
            LOGGER.info("Shutting down async job executor");
            executorService.shutdown();
            try {
                if (!executorService.awaitTermination(10, TimeUnit.SECONDS)) {
                    executorService.shutdownNow();
                }
            } catch (InterruptedException e) {
                executorService.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }

        LOGGER.info("StudioGenerativeAIArea shutdown complete");
    }

    @CatalogRequest(id = "localDomainRequest_b447b107-a12f-4096-b650-008c14a0c4c9",
            name = "Generate Step Info",
            description = "Generate conversation step information(title or description)",
            area = "Studio Generative AI",
            type = CatalogRequest.Type.CHANGE_SYSTEM)
    @Field.Text(name = "Generated Step Title", required = false, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {})
    @Field.Text(name = "Generated Step Description", required = false, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {})
    public ExtensionResponse generateStepInfo(
            @Field.Text(name = "Conversation Definition", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String conversationDefinition,
            @Field.Text(name = "Step ID", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String stepId,
            @Field.Text(name = "Options", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String options,
            @Field(name = "Type", type = "Checkboxes", required = true, attributes = {@Attribute(name = "options", value = "[\"Title\",\"Description\"]"), @Attribute(name = "visualWidth", value = "S")}, options = {}) Object type,
            @Field.Text(name = "Path", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String path) {
        try {
            LOGGER.info("Generating Step Info with types: {}", type);
            validateLLMConfiguration();

            // Cast type to List<String> and remove duplicates
            List<String> typeList = (List<String>) type;
            Set<String> uniqueTypes = new LinkedHashSet<>(typeList);

            Map<String, Object> optionsSettings = gson.fromJson(options, Map.class);
            ConversationDefinition conversationDef = gson.fromJson(conversationDefinition, ConversationDefinition.class);

            // Extract step from conversation definition using stepId
            KristaConversationStep kristaStep = conversationDef.getSteps().stream()
                    .filter(s -> s.getId().id().equals(stepId))
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Step ID not found in conversation definition: " + stepId));

            // Convert KristaConversationStep to ConversationStep via JSON serialization
            String stepJSON = gson.toJson(kristaStep);
            ConversationStep step = gson.fromJson(stepJSON, ConversationStep.class);
            LLMService llmService = LLMService.getInstance(self, fileRepository);

            // Extract invoker mapping from conversation definition and add to options
            // This is used to resolve extension names in path descriptions
            // If this fails, it won't break existing functionality
            addInvokerMappingToOptions(conversationDefinition, optionsSettings);

            // Validate path if provided
            String pathFilter = (path != null && !path.trim().isEmpty()) ? path.trim() : null;
            if (pathFilter != null) {
                String pathValidationError = validatePathExists(step, pathFilter);
                if (pathValidationError != null) {
                    Map<String, Object> errorResult = new HashMap<>();
                    errorResult.put("path", pathFilter);
                    errorResult.put("Generated Step Description", pathValidationError);
                    errorResult.put("Generated Step Title", "");
                    return new ExtensionResponse(ExtensionResponse.Result.SUCCESS, errorResult, null, null, null);
                }
            }

            BaseStepTitleGenerator generator = StepTitleGeneratorFactory.getStepTitleGenerator(step, conversationDef, optionsSettings, llmService, pathFilter);
            ContentGenerationContext ctx = ContentGenerationContext.from(self, workspace);

            // Generate requested types
            Map<String, Object> result = new HashMap<>();
            result.put("path", pathFilter != null ? pathFilter : "");

            for (String requestedType : uniqueTypes) {
                if ("Description".equalsIgnoreCase(requestedType)) {
                    String description = ContentGenerationTelemetryHelper.timed(
                            "STEP_DESCRIPTION",
                            ctx,
                            stepJSON.length(),
                            generator::generateStepDescription);
                    result.put("Generated Step Description", description);
                }
                if ("Title".equalsIgnoreCase(requestedType)) {
                    String title = ContentGenerationTelemetryHelper.timed(
                            "STEP_TITLE",
                            ctx,
                            stepJSON.length(),
                            generator::generateStepTitle);
                    result.put("Generated Step Title", title);
                }
            }

            return new ExtensionResponse(ExtensionResponse.Result.SUCCESS, result, null, null, null);
        } catch (Exception cause) {
            LOGGER.error("Error generating Step Info: {}", cause.getMessage(), cause);
            return createErrorResponse(cause.getMessage(), ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR, Arrays.toString(cause.getStackTrace()), Map.of(Constants.ERROR_MESSAGE, cause.getMessage()));
        }
    }

    @CatalogRequest(id = "localDomainRequest_f18df778-6d7c-4460-af40-0be7ff9af514",
            name = "Generate Content for Agent",
            description = "Using generative AI, it can generate the agent's title, description, and icon, or any of these individually.",
            area = "Studio Generative AI", type = CatalogRequest.Type.CHANGE_SYSTEM)
    @Field.Text(name = "Generated Title", required = false, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {})
    @Field.Text(name = "Generated Description", required = false, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {})
    @Field.Text(name = "Generated Icon URL", required = false, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {})
    public ExtensionResponse generateContentForTopic(
            @Field.Text(name = "Content Generation Type", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String contentGenerationType,
            @Field.Text(name = "Conversations", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String conversations,
            @Field.Text(name = "Options", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String options) {
        try {
            LOGGER.info("Generating Content for Topic");
            validateLLMConfiguration();

            Map<String, Object> optionsSettings = gson.fromJson(options, Map.class);
            Map<String, Object> contentGenerationTypeMap = gson.fromJson(contentGenerationType, Map.class);
            Map<String, Object> conversationsMap = gson.fromJson(conversations, Map.class);
            LLMService llmService = LLMService.getInstance(self, fileRepository);

            validateImageGenerationSupport(contentGenerationTypeMap);

            ContentGenerationContext ctx = ContentGenerationContext.from(self, workspace);
            Map<String, Object> topicContent = new TopicContentService().generateTopicContent(
                    contentGenerationTypeMap, conversationsMap, optionsSettings, llmService, ctx);
            if (topicContent.get("Generated Title") == "none" && topicContent.get("Generated Description") == null
                    && topicContent.get("Generated Icon URL") == null) {
                return createErrorResponse("No content generated", ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR, null, Map.of(Constants.ERROR_MESSAGE, "No content generated"));
            }
            return new ExtensionResponse(ExtensionResponse.Result.SUCCESS, topicContent, null, null, null);
        } catch (Exception cause) {
            LOGGER.error("Error generating Content for Topic: {}", cause);
            return createErrorResponse(cause.getMessage(), ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR, Arrays.toString(cause.getStackTrace()), Map.of(Constants.ERROR_MESSAGE, cause.getMessage()));

        }
    }

    @CatalogRequest(id = "localDomainRequest_2865352a-2cd3-4dff-bc8d-f319d2f3bd54",
            name = "Generate Test Data",
            description = "Generates test data for variables of type Text.",
            area = "Studio Generative AI",
            type = CatalogRequest.Type.CHANGE_SYSTEM)
    @Field.Text(name = "Generated Data", required = false, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {})
    public ExtensionResponse generateTestData(
            @Field.Text(name = "Field Type", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String fieldType,
            @Field.Text(name = "Field Name", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String fieldName,
            @Field.Text(name = "Context", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String context,
            @Field(name = "Total Count", type = "Number", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) Double totalCount) {
        try {
            validateLLMConfiguration();
            LLMService llmService = LLMService.getInstance(self, fileRepository);
            List<String> generated = new TestDataGenerator().generate(totalCount.intValue(), fieldType, fieldName, context, llmService);
            return new ExtensionResponse(ExtensionResponse.Result.SUCCESS, Map.of("Generated Data", GSON.toJson(generated)), null, null, null);
        } catch (Exception cause) {
            return createErrorResponse(cause.getMessage(), ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR, Arrays.toString(cause.getStackTrace()), Map.of("Generated Date", "[]"));

        }
    }

    @CatalogRequest(
            id = "localDomainRequest_e66cff12-6f25-4922-98a6-6b8a460d5ce0",
            name = "Generate Status Messages",
            description = "Generates status messages for Status Inform step",
            area = "Studio Generative AI",
            type = CatalogRequest.Type.CHANGE_SYSTEM)
    @Field.Text(name = "Generated Data", required = false, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {})
    public ExtensionResponse generateStatusMessages(
            @Field.Text(name = "Status Message", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String statusMessage,
            @Field.Text(name = "Step Type", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String stepType,
            @Field.Text(name = "Context", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String context,
            @Field(name = "Total Count", type = "Number", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) Double totalCount) {
        try {
            validateLLMConfiguration();
            LLMService llmService = LLMService.getInstance(self, fileRepository);
            List<String> generated = new StatusMessageGenerator().generate(totalCount.intValue(), stepType, statusMessage, context, llmService);
            return new ExtensionResponse(ExtensionResponse.Result.SUCCESS, Map.of("Generated Data", GSON.toJson(generated)), null, null, null);
        } catch (Exception cause) {
            return createErrorResponse(cause.getMessage(), ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR, Arrays.toString(cause.getStackTrace()), Map.of("Generated Data", "[]"));

        }
    }

    @CatalogRequest(
            id = "localDomainRequest_830c0255-06b7-4cc0-a549-765cbb46e291",
            name = "Generate Step JSON Job",
            description = "Create a Job to generate a step using AI",
            area = "Studio Generative AI",
            type = CatalogRequest.Type.CHANGE_SYSTEM)
    @Field.Text(name = "Job Id", required = false, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {})
    public ExtensionResponse generateStepJSONJob(
            @Field.Text(name = "Query", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String query,
            @Field.Text(name = "Conversation Definition", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String conversationDefinition,
            @Field.Text(name = "Step JSON", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String stepJSON,
            @Field.Text(name = "Step Type", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String stepType,
            @Field.Text(name = "Options", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String options,
            @Field.Text(name = "Previous Step ID", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String previousStepID) {
        try {
            validateLLMConfiguration();
        } catch (ConfigurationException e) {
            return createErrorResponse(e.getMessage(), ExtensionResponse.Error.ExceptionType.INPUT_ERROR, null, null);
        }
        LLMService llmService = LLMService.getInstance(self, fileRepository);
        final String jobId = "step_gen_" + UUID.randomUUID();
        AsyncDbService asyncDbService = AsyncDbService.getInstance(keyValueStore);

        // PERFORMANCE: Removed blocking cleanup - now runs in background scheduler every 60 minutes
        // asyncDbService.cleanUp(); // REMOVED

        // Initialize AttributeRegistry in main thread to ensure proper ThreadLocal context
        // This caches field type metadata before async execution
        LOGGER.info("Pre-initializing AttributeRegistry in main thread for job: {}", jobId);
        AttributeRegistry.getInstance();
        LOGGER.info("AttributeRegistry pre-initialized successfully");

        asyncDbService.put(jobId, new AIAsyncJob(AsyncJobStatus.PENDING, null));

        // Capture workspace context on the main thread where it's available
        // (async thread may not have workspace access)
        LLMCostTracker.startTracking(jobId, stepType);
        try {
            String wsId = workspace != null ? workspace.getWorkspaceId() : null;
            String wsName = workspace != null ? workspace.getWorkspaceName() : null;
            LLMCostTracker.setWorkspaceContext(jobId, wsId, wsName);
        } catch (Exception e) {
            LOGGER.info("[COST] Could not capture workspace context for job {}: {}", jobId, e.getMessage());
        }

        // Inject workspace name into options so disambiguation can use it
        String enrichedOptions = options;
        try {
            String wsName = workspace != null ? workspace.getWorkspaceName() : null;
            if (wsName != null && enrichedOptions != null && enrichedOptions.startsWith("{")) {
                JsonObject jsonObject = gson.fromJson(enrichedOptions, JsonObject.class);
                jsonObject.addProperty("workspaceName", wsName);
                enrichedOptions = gson.toJson(jsonObject);
            }
        } catch (Exception e) {
            LOGGER.debug("Could not inject workspace name into options: {}", e.getMessage());
        }

        // Pre-load workspace conversations on main thread for Call Another Conversation step type.
        // Uses ConversationProvider which bypasses role-based filtering.
        List<app.krista.ksdk.workspace.ConversationSummary> preloadedConversations = null;
        if (app.krista.extensions.ai.studio_ai.constants.StepType.CALL_ANOTHER_CONVERSATION.equalsName(stepType)) {
            preloadedConversations = conversationProvider.getConversations(
                    java.util.Set.of(app.krista.ksdk.workspace.Conversation.Mode.LIVE, app.krista.ksdk.workspace.Conversation.Mode.TEST));
            LOGGER.info("Pre-loaded {} conversations for CST_1075", preloadedConversations.size());
        }

        BiDirectionalStepGenerationHandler handler = new BiDirectionalStepGenerationHandler(gson, llmService, registry, systemDataProvider, conversationProvider);
        Map<Class<?>, Object> threadLocalAll = ThreadLocalProxy.getAll();
        String finalOptions = enrichedOptions;
        final List<app.krista.ksdk.workspace.ConversationSummary> conversations = preloadedConversations;
        executorService.submit(() -> {
            try {
                ThreadLocalProxy.setAll(threadLocalAll);
                handler.executeAnalysisPhase(jobId, query, conversationDefinition, stepJSON, stepType, finalOptions, previousStepID, asyncDbService, conversations);
            } finally {
                ThreadLocalProxy.removeAll();
            }
        });
        return new ExtensionResponse(ExtensionResponse.Result.SUCCESS, Map.of("Job Id", jobId), null, null, null);
    }

    @CatalogRequest(id = "localDomainRequest_8ec7d165-2971-4ae8-96f9-bcb31a381da9",
            name = "Get Job Result",
            description = "Get result from job ID",
            area = "Studio Generative AI",
            type = CatalogRequest.Type.QUERY_SYSTEM)
    @Field.Text(name = "Status", required = false, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {})
    @Field.Text(name = "Generated result", required = false, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {})
    @Field.Text(name = "Question", required = false, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {})
    @Field.Text(name = "Error Message", required = false, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {})
    public ExtensionResponse getJobResult(
            @Field.Text(name = "Job Id", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String jobId) {
        try {
            LOGGER.debug("[POLL] Polling job status for jobId: {}", jobId);
            validateLLMConfiguration();
            AsyncDbService asyncDbService = AsyncDbService.getInstance(keyValueStore);
            if (asyncDbService.present(jobId)) {
                AIAsyncJob job = asyncDbService.get(jobId);
                LOGGER.debug("[POLL] Job found: {}, status: {}", jobId, job.getStatus());

                // Check if job has expired (older than 7 days)
                if (asyncDbService.isJobExpired(job)) {
                    LOGGER.warn("[POLL] Job expired, preparing error response: {}", jobId);
                    // Create response BEFORE removing job to prevent data loss if response creation fails
                    ExtensionResponse response = createResponseWithQuestionAndError(AsyncJobStatus.FAILED.name(), null, null,
                            "Your step generation session has expired due to inactivity. Please start a new request.");
                    // Only remove job AFTER successful response creation
                    asyncDbService.remove(jobId);
                    LOGGER.info("[POLL] Expired job removed after error response preparation: {}", jobId);
                    return response;
                }

                AsyncJobStatus status = job.getStatus();
                LOGGER.info("[POLL] Returning status {} for job: {}", status, jobId);
                return switch (status) {
                    case COMPLETE -> {
                        LOGGER.info("[POLL] ✓ Job COMPLETE, preparing result for job: {}", jobId);
                        // Collect cost report before removing job context
                        Map<String, Object> completeCostReport = LLMCostTracker.generateReport(jobId);
                        LLMCostTracker.cleanup(jobId);
                        // Create response BEFORE removing job to prevent data loss if response creation fails
                        ExtensionResponse response = createResponseWithQuestionAndError(AsyncJobStatus.COMPLETE.name(), job.getResponse(), null, null);
                        // Attach cost report to the response data map when available
                        if (!completeCostReport.isEmpty()) {
                            try {
                                Map<String, Object> responseData = response.getResponseValue();
                                if (responseData != null) {
                                    responseData.put("llmMetrics", completeCostReport);
                                }
                            } catch (Exception costEx) {
                                LOGGER.debug("[POLL] Could not attach cost report to COMPLETE response: {}", costEx.getMessage());
                            }
                        }
                        // Only remove job AFTER successful response creation
                        asyncDbService.remove(jobId);
                        LOGGER.info("[POLL] Job removed after successful response preparation: {}", jobId);
                        // Emit telemetry AFTER response is fully built — never blocks step generation
                        StepGenerationTelemetryEmitter.emit(completeCostReport, "COMPLETE", self, workspace);
                        yield response;
                    }
                    case PENDING -> {
                        LOGGER.debug("[POLL] Job still PENDING: {}", jobId);
                        yield createResponseWithQuestionAndError(AsyncJobStatus.PENDING.name(), job.getResponse(), null, null);
                    }
                    case AWAITING_INPUT -> {
                        LOGGER.info("[POLL] Job AWAITING_INPUT: {}", jobId);
                        // Return as AWAITING_INPUT to client (backward compatible)
                        // Question field contains the confirmation message or user question
                        yield createResponseWithQuestionAndError(AsyncJobStatus.AWAITING_INPUT.name(), null, job.getResponse(), null);
                    }
                    case FAILED -> {
                        LOGGER.error("[POLL] Job FAILED, preparing error response: {}", jobId);
                        // Collect cost report even on failure so the platform knows what was spent
                        Map<String, Object> failedCostReport = LLMCostTracker.generateReport(jobId);
                        LLMCostTracker.cleanup(jobId);
                        // job.getResponse() contains the error message
                        String errorMessage = job.getResponse() != null
                                ? sanitizeErrorMessage(job.getResponse())
                                : "Something went wrong while generating the step. Please try again.";
                        // Create response BEFORE removing job to prevent data loss if response creation fails
                        ExtensionResponse response = createResponseWithQuestionAndError(AsyncJobStatus.FAILED.name(), null, null, errorMessage);
                        // Attach cost report to the response data map when available
                        if (!failedCostReport.isEmpty()) {
                            try {
                                Map<String, Object> responseData = response.getResponseValue();
                                if (responseData != null) {
                                    responseData.put("llmMetrics", failedCostReport);
                                }
                            } catch (Exception costEx) {
                                LOGGER.debug("[POLL] Could not attach cost report to FAILED response: {}", costEx.getMessage());
                            }
                        }
                        // Only remove job AFTER successful response creation
                        asyncDbService.remove(jobId);
                        LOGGER.info("[POLL] Failed job removed after error response preparation: {}", jobId);
                        // Emit telemetry AFTER response is fully built — never blocks step generation
                        StepGenerationTelemetryEmitter.emit(failedCostReport, "FAILED", self, workspace);
                        yield response;
                    }
                    default -> {
                        LOGGER.error("[POLL] Unknown job status, preparing error response: {}", jobId);
                        // Create response BEFORE removing job to prevent data loss if response creation fails
                        ExtensionResponse response = createResponseWithQuestionAndError(AsyncJobStatus.FAILED.name(), null, null,
                                "An unexpected error occurred. Please try generating the step again.");
                        // Clean up cost tracker context to prevent memory leaks
                        try {
                            LLMCostTracker.generateReport(jobId);
                        } catch (Exception costEx) {
                            LOGGER.debug("[POLL] Could not generate cost report for unknown-status job {}: {}", jobId, costEx.getMessage());
                        } finally {
                            LLMCostTracker.cleanup(jobId);
                        }
                        // Only remove job AFTER successful response creation
                        asyncDbService.remove(jobId);
                        LOGGER.info("[POLL] Job with unknown status removed after error response preparation: {}", jobId);
                        yield response;
                    }
                };
            }
            LOGGER.warn("[POLL] Job not found in database: {}", jobId);
            return createResponseWithQuestionAndError(AsyncJobStatus.FAILED.name(), null, null,
                    "This step generation session was not found. It may have expired or already completed. Please start a new request.");
        } catch (Exception exception) {
            LOGGER.error("[POLL] Error polling job status for {}: {}", jobId, exception.getMessage(), exception);
            return createResponseWithQuestionAndError(AsyncJobStatus.FAILED.name(), null, null,
                    "Unable to retrieve the step generation status. Please try again or start a new request.");
        }
    }

    @CatalogRequest(
            id = "localDomainRequest_c338dec4-2489-4afc-bf71-1738b4282d85",
            name = "Submit Answer to LLM Question",
            description = "Submit user's answer to a question or confirmation from the LLM during step generation",
            area = "Studio Generative AI",
            type = CatalogRequest.Type.CHANGE_SYSTEM)
    @Field.Text(name = "Status", required = false, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {})
    public ExtensionResponse submitAnswerToLLMQuestion(
            @Field.Text(name = "Job Id", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String jobId,
            @Field.Text(name = "Answer", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String answer) {
        try {
            validateLLMConfiguration();
            LOGGER.info("Submitting answer for job: {}", jobId);

            AsyncDbService asyncDbService = AsyncDbService.getInstance(keyValueStore);

            // Check if job exists
            if (!asyncDbService.present(jobId)) {
                return createErrorResponse("Your step generation session was not found. It may have expired. Please start a new request.",
                        ExtensionResponse.Error.ExceptionType.INPUT_ERROR, null, null);
            }

            AIAsyncJob currentJob = asyncDbService.get(jobId);

            // Check if job has expired (older than 7 days)
            if (asyncDbService.isJobExpired(currentJob)) {
                asyncDbService.remove(jobId);
                return createErrorResponse("Your step generation session has expired due to inactivity. Please start a new request.",
                        ExtensionResponse.Error.ExceptionType.INPUT_ERROR, null, null);
            }

            // Check if job is in correct state
            if (currentJob.getStatus() != AsyncJobStatus.AWAITING_INPUT) {
                return createErrorResponse("Your response could not be submitted because the step generation is not waiting for input. Please check the current status and try again.",
                        ExtensionResponse.Error.ExceptionType.INPUT_ERROR, null, null);
            }

            // Continue analysis with user's answer
            LOGGER.info("Continuing analysis with user response: {}", answer);

            // Set status back to PENDING while we process
            asyncDbService.put(jobId, new AIAsyncJob(AsyncJobStatus.PENDING, null));

            // Continue Phase 1 in background
            LLMService llmService = LLMService.getInstance(self, fileRepository);
            BiDirectionalStepGenerationHandler handler = new BiDirectionalStepGenerationHandler(gson, llmService, registry, systemDataProvider, conversationProvider);
            Map<Class<?>, Object> threadLocalAll = ThreadLocalProxy.getAll();
            executorService.submit(() -> {
                try {
                    ThreadLocalProxy.setAll(threadLocalAll);
                    handler.continueAnalysisWithUserResponse(jobId, answer, currentJob, asyncDbService);
                } finally {
                    ThreadLocalProxy.removeAll();
                }
            });

            Map<String, Object> response = new HashMap<>();
            response.put("Status", "SUCCESS");
            response.put("Job Id", jobId);
            return new ExtensionResponse(ExtensionResponse.Result.SUCCESS, response, null, null, null);

        } catch (Exception cause) {
            LOGGER.error("Error submitting answer: {}", cause.getMessage(), cause);
            return createErrorResponse(cause.getMessage(), ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR, Arrays.toString(cause.getStackTrace()), null);
        }
    }


    @CatalogRequest(
            id = "localDomainRequest_b970f60c-69c8-4c20-8d7d-4c7cfe3e6504",
            name = "Generate Content for Conversation",
            description = "Using Generative AI, it can generate a conversation's title, description, icon, or any of these individually.",
            area = "Studio Generative AI",
            type = CatalogRequest.Type.CHANGE_SYSTEM)
    @Field.Text(name = "Generated Title", required = false, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {})
    @Field.Text(name = "Generated Description", required = false, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {})
    @Field.Text(name = "Generated Icon URL", required = false, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {})
    public ExtensionResponse generateContentForConversation(
            @Field.Text(name = "Content Generation Type", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String contentGenerationType,
            @Field.Text(name = "Conversations", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String conversations,
            @Field.Text(name = "Options", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String options) {
        try {
            LOGGER.info("Generating Content for Conversation");
            validateLLMConfiguration();
            Map<String, Object> optionsSettings = gson.fromJson(options, Map.class);
            Map<String, Object> contentGenerationTypeMap = gson.fromJson(contentGenerationType, Map.class);
            LLMService llmService = LLMService.getInstance(self, fileRepository);

            validateImageGenerationSupport(contentGenerationTypeMap);

            ContentGenerationContext ctx = ContentGenerationContext.from(self, workspace);
            Map<String, Object> conversationContent = new ConversationContentService().generateConversationContent(
                    gson, contentGenerationTypeMap, conversations, optionsSettings, llmService, ctx);

            if ("none".equals(conversationContent.get("Generated Title")) && conversationContent.get("Generated Description") == null
                    && conversationContent.get("Generated Icon URL") == null) {
                return createErrorResponse("No content generated", ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR, null, Map.of(Constants.ERROR_MESSAGE, "No content generated"));
            }

            return new ExtensionResponse(ExtensionResponse.Result.SUCCESS, conversationContent, null, null, null);
        } catch (Exception cause) {
            LOGGER.error("Error generating conversation contents: {}", cause.getMessage(), cause);
            return createErrorResponse(cause.getMessage(), ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR, Arrays.toString(cause.getStackTrace()), Map.of(Constants.ERROR_MESSAGE, cause.getMessage()));
        }
    }

    @CatalogRequest(
            id = "localDomainRequest_38986b4e-90ca-4d47-960a-c717d338c45a",
            name = "Generate Image",
            description = "Using generative AI, it can generate the images.",
            area = "Studio Generative AI",
            type = CatalogRequest.Type.CHANGE_SYSTEM)
    @Field.Text(name = "Generated Image URL", required = false, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {})
    public ExtensionResponse generateImage(
            @Field.Text(name = "Content", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String content,
            @Field.Desc(name = "Options", type = "{ Key: Text, Value: Text }", required = false) Map<String, Object> options) {
        try {
            validateImageGenerationSupport();
            LLMService llmService = LLMService.getInstance(self, fileRepository);
            String imageUrl = llmService.generateImageFromLLM(content);
            return new ExtensionResponse(ExtensionResponse.Result.SUCCESS, Map.of("Generated Image URL", imageUrl), null, null, null);
        } catch (ConfigurationException cause) {
            return createErrorResponse(cause.getMessage(), ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR, Arrays.toString(cause.getStackTrace()), Map.of(Constants.ERROR_MESSAGE, cause.getMessage()));
        } catch (Exception cause) {
            throw new RuntimeException("Failed to generate image");
        }
    }

    @CatalogRequest(
            id = "localDomainRequest_b7bcf6b1-318e-47ce-9536-8f55a868a4d7",
            name = "Solve A Problem",
            description = "Generates meaningful output values based on a problem statement, input variables, and expected output definitions.",
            area = "Studio Generative AI",
            type = CatalogRequest.Type.QUERY_SYSTEM)
    @Field.Text(name = "Generated response", required = false, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {})
    public ExtensionResponse solveAProblem(
            @Field.Text(name = "Query", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String query,
            @Field.Text(name = "Input variables", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String inputVariables,
            @Field.Text(name = "Expected outputs", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String expectedOutputs,
            @Field.Text(name = "Metadata", required = false, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String metadata) {
        LOGGER.info("Solve a problem initiated with Query: {}, Input Variables: {}, Expected Outputs: {}", query, inputVariables, expectedOutputs);
        try {
            validateLLMConfiguration();
            LLMService llmService = LLMService.getInstance(self, fileRepository);
            SolveAProblemService service = new SolveAProblemService(fileRepository, llmService);

            SolveAProblemTelemetryContext ctx = SolveAProblemTelemetryContext.builder()
                    .identity(self, workspace)
                    .fromRequest(query, inputVariables, expectedOutputs, metadata)
                    .build();

            return SolveAProblemTelemetryHelper.timed(ctx,
                    () -> service.solveWithOutcome(query, inputVariables, expectedOutputs));
        } catch (Exception cause) {
            return createErrorResponse(cause.getMessage(), ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR, Arrays.toString(cause.getStackTrace()), Map.of("Generated Date", "[]"));
        }
    }


    @CatalogRequest(
            id = "localDomainRequest_278c4c00-e68b-40e8-92af-64e4ff685500",
            name = "Generate Test Samples For Fields",
            description = "Generates realistic test data samples for each specified field based on its type.",
            area = "Studio Generative AI",
            type = CatalogRequest.Type.QUERY_SYSTEM)
    @Field.Text(name = "Generated Test Samples", required = false, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {})
    public ExtensionResponse generateTestSamplesForFields(
            @Field.Text(name = "Field Variables", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String fieldVariables) {
        try {
            validateLLMConfiguration();
            LLMService llmService = LLMService.getInstance(self, fileRepository);
            String generated = new TestSamplesForFieldsGenerator(llmService).generate(fieldVariables);
            return new ExtensionResponse(ExtensionResponse.Result.SUCCESS, Map.of("Generated Test Samples", generated), null, null, null);
        } catch (Exception cause) {
            return createErrorResponse(cause.getMessage(), ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR, Arrays.toString(cause.getStackTrace()), Map.of("Generated Date", "[]"));
        }
    }


    /**
     * Creates a standardized extension response for async job status queries with question and error support.
     *
     * @param status   the current status of the job (e.g., "COMPLETE", "PENDING", "AWAITING_INPUT", "FAILED")
     * @param result   the generated result from the job, or null if not yet complete
     * @param question the question to ask the user (for AWAITING_INPUT status), or null
     * @param error    the error message (for FAILED status), or null
     * @return an ExtensionResponse containing the status, result, question, and error
     */
    private ExtensionResponse createResponseWithQuestionAndError(String status, String result, String question, String error) {
        Map<String, Object> response = new HashMap<>();
        response.put("Status", status);
        response.put("Generated result", result);
        response.put("Question", question);
        response.put("Error", error);
        return new ExtensionResponse(ExtensionResponse.Result.SUCCESS, response, null, null, null);
    }

    /**
     * Sanitizes error messages from internal processing to be user-friendly.
     * Strips technical details (stack traces, class names, exception types) and returns
     * a clean message. Falls back to a generic message if the original is too technical.
     */
    private String sanitizeErrorMessage(String rawMessage) {

        if (rawMessage == null || rawMessage.isEmpty()) {
            return "Something went wrong while generating the step. Please try again.";
        }

        // If message already looks user-friendly (no stack traces or class names), use it
        if (!rawMessage.contains("Exception") && !rawMessage.contains("at ") && !rawMessage.contains(".java:")) {
            return rawMessage;
        }

        // Extract meaningful part before technical details
        int exceptionIdx = rawMessage.indexOf("Exception:");
        if (exceptionIdx > 0) {
            String afterException = rawMessage.substring(exceptionIdx + "Exception:".length()).trim();
            // Take just the first line of the message
            int newlineIdx = afterException.indexOf('\n');
            if (newlineIdx > 0) {
                afterException = afterException.substring(0, newlineIdx).trim();
            }
            if (!afterException.isEmpty() && afterException.length() < 200) {
                return afterException;
            }
        }

        return "Something went wrong while generating the step. Please try again.";
    }

    /**
     * Validates that Primary LLM and API Key are configured.
     * Primary LLM is required. Fallback LLM is optional.
     *
     * @throws ConfigurationException if Primary LLM is not configured properly
     */
    private void validateLLMConfiguration() throws ConfigurationException {
        if (self == null || self.getAttributes() == null) {
            throw new ConfigurationException("StudioAI extension is not properly initialized. Please configure the extension.");
        }

        Map<String, Object> attributes = self.getAttributes();

        // Check Primary LLM configuration (required)
        Object primaryLLM = attributes.get(PRIMARY_LLM);
        Object primaryApiKey = attributes.get(PRIMARY_LLM_API_KEY);

        boolean hasPrimaryLLM = primaryLLM != null && !primaryLLM.toString().trim().isEmpty();
        boolean hasPrimaryApiKey = primaryApiKey != null && !primaryApiKey.toString().trim().isEmpty();

        // Primary LLM must be configured
        if (!hasPrimaryLLM || !hasPrimaryApiKey) {
            throw new ConfigurationException("Primary LLM is not configured. Please configure Primary LLM and API Key in the StudioAI extension setup page.");
        }
    }

    /**
     * Validates that image generation is supported (OpenAI is configured).
     * Image generation is only supported by OpenAI (DALL-E).
     * Checks Primary LLM first (required), then Fallback LLM (optional).
     *
     * @throws ConfigurationException if OpenAI is not configured for image generation
     */
    private void validateImageGenerationSupport() throws ConfigurationException {
        if (self == null || self.getAttributes() == null) {
            throw new ConfigurationException("StudioAI extension is not properly initialized. Please configure the extension.");
        }

        Map<String, Object> attributes = self.getAttributes();

        // Check if Primary LLM is OpenAI (required)
        Object primaryLLM = attributes.get(PRIMARY_LLM);
        Object primaryApiKey = attributes.get(PRIMARY_LLM_API_KEY);

        boolean isPrimaryOpenAI = primaryLLM != null && OPENAI.equals(primaryLLM.toString().trim());
        boolean hasPrimaryApiKey = primaryApiKey != null && !primaryApiKey.toString().trim().isEmpty();

        // If Primary is OpenAI with API key, image generation is supported
        if (isPrimaryOpenAI && hasPrimaryApiKey) {
            return;
        }

        // Check if Fallback LLM is OpenAI (optional)
        Object fallbackLLM = attributes.get(FALLBACK_LLM);
        Object fallbackApiKey = attributes.get(FALLBACK_LLM_API_KEY);

        boolean isFallbackOpenAI = fallbackLLM != null && OPENAI.equals(fallbackLLM.toString().trim());
        boolean hasFallbackApiKey = fallbackApiKey != null && !fallbackApiKey.toString().trim().isEmpty();

        // If Fallback is OpenAI with API key, image generation is supported
        if (isFallbackOpenAI && hasFallbackApiKey) {
            return;
        }

        // Neither Primary nor Fallback is OpenAI
        throw new ConfigurationException("Image generation requires OpenAI to be configured. Please set Primary LLM or Fallback LLM to 'OpenAI' with a valid API Key in the StudioAI extension setup page.");
    }

    /**
     * Validates image generation support for content generation.
     * If icon generation is requested along with other content types, disables icon generation
     * if OpenAI is not configured.
     *
     * @param contentGenerationTypeMap map indicating which content types to generate (title, description, icon)
     * @throws ConfigurationException if icon-only generation is requested but OpenAI is not configured
     */
    private void validateImageGenerationSupport(Map<String, Object> contentGenerationTypeMap) throws ConfigurationException {
        if ((boolean) contentGenerationTypeMap.get(Constants.ICON) && !(boolean) contentGenerationTypeMap.get(DESCRIPTION) && !(boolean) contentGenerationTypeMap.get(TITLE)) {
            // Icon-only generation - strict validation
            validateImageGenerationSupport();
        } else {
            // Icon with other content - disable icon if OpenAI not configured
            try {
                validateImageGenerationSupport();
            } catch (ConfigurationException e) {
                LOGGER.warn("Image generation not available, disabling icon generation: {}", e.getMessage());
                contentGenerationTypeMap.put(Constants.ICON, false);
            }
        }
    }

    /**
     * Validates if the specified path exists in the step's branching groups.
     *
     * @param step the conversation step
     * @param pathName the path name to validate
     * @return error message if path doesn't exist or step doesn't support paths, null if path exists
     */
    @SuppressWarnings("unchecked")
    private String validatePathExists(ConversationStep step, String pathName) {
        Map<String, Object> branchingGroups = step.getBranchingGroups();

        // Check if step supports paths at all
        if (branchingGroups == null || branchingGroups.isEmpty()) {
            return "This step type doesn't support paths";
        }

        boolean hasPathSupport = false;

        // Check in paths (for Decision, Ask Person, Person Request steps)
        if (branchingGroups.containsKey("paths") && branchingGroups.get("paths") instanceof Map) {
            hasPathSupport = true;
            Map<String, Object> paths = (Map<String, Object>) branchingGroups.get("paths");
            if (paths.containsKey(pathName)) {
                return null; // Path exists
            }
        }

        // Check in tasks (for Loop steps)
        if (branchingGroups.containsKey("tasks") && branchingGroups.get("tasks") instanceof Map) {
            hasPathSupport = true;
            Map<String, Object> tasks = (Map<String, Object>) branchingGroups.get("tasks");
            if (tasks.containsKey(pathName)) {
                return null; // Path exists
            }
        }

        // Check in subroutines (for Sidebar steps)
        if (branchingGroups.containsKey("subroutines") && branchingGroups.get("subroutines") instanceof Map) {
            hasPathSupport = true;
            Map<String, Object> subroutines = (Map<String, Object>) branchingGroups.get("subroutines");
            if (subroutines.containsKey(pathName)) {
                return null; // Sidebar exists
            }
        }

        // If step has branching groups but no paths/tasks/subroutines, it doesn't support paths
        if (!hasPathSupport) {
            return "This step type doesn't support paths";
        }

        // Path support exists but specified path not found
        return "Path '" + pathName + "' doesn't exist in the following step";
    }

    /**
     * Extracts invoker mapping from conversation definition JSON and adds it to options.
     * This mapping is used to resolve extension names in path descriptions.
     * <p>
     * The method is designed to fail gracefully - if extraction fails for any reason,
     * it logs a warning and continues without breaking existing functionality.
     *
     * @param conversationDefinition JSON string containing conversation definition with invokers
     * @param optionsSettings        Options map to which the invoker mapping will be added
     */
    @SuppressWarnings("unchecked")
    private void addInvokerMappingToOptions(String conversationDefinition, Map<String, Object> optionsSettings) {
        try {
            LOGGER.debug("Extracting invoker mapping from conversation definition");

            // Parse the raw JSON to access the invokers map
            Map<String, Object> convDefMap = gson.fromJson(conversationDefinition, Map.class);
            if (convDefMap == null) {
                LOGGER.warn("Conversation definition JSON is null, skipping invoker extraction");
                return;
            }

            // Navigate to conversationDependency.invokers
            Object convDependencyObj = convDefMap.get("conversationDependency");
            if (convDependencyObj == null) {
                LOGGER.debug("No conversationDependency found in conversation definition");
                return;
            }

            Map<String, Object> convDependency = (Map<String, Object>) convDependencyObj;
            Object invokersObj = convDependency.get("invokers");
            if (invokersObj == null) {
                LOGGER.debug("No invokers found in conversationDependency");
                return;
            }

            Map<String, Object> invokers = (Map<String, Object>) invokersObj;
            if (invokers.isEmpty()) {
                LOGGER.debug("Invokers map is empty");
                return;
            }

            // Build simplified invoker map: extensionName -> invokerId
            Map<String, String> invokerMap = new HashMap<>();
            for (Map.Entry<String, Object> entry : invokers.entrySet()) {
                try {
                    Map<String, Object> invokerData = (Map<String, Object>) entry.getValue();
                    // Values may be String or nested objects (LinkedTreeMap) — use String.valueOf for safety
                    Object extNameObj = invokerData.get("extensionName");
                    Object invokerIdObj = invokerData.get("invokerId");
                    String extensionName = extNameObj instanceof String ? (String) extNameObj : (extNameObj != null ? String.valueOf(extNameObj) : null);
                    String invokerId = invokerIdObj instanceof String ? (String) invokerIdObj : (invokerIdObj != null ? String.valueOf(invokerIdObj) : null);

                    if (extensionName != null && !extensionName.isEmpty() && invokerId != null && !invokerId.isEmpty()) {
                        invokerMap.put(extensionName, invokerId);
                        LOGGER.debug("Added invoker mapping: {} -> {}", extensionName, invokerId);
                    } else {
                        LOGGER.warn("Skipping invoker entry with missing extensionName or invokerId: {}", entry.getKey());
                    }
                } catch (Exception e) {
                    LOGGER.warn("Failed to process invoker entry {}: {}", entry.getKey(), e.getMessage());
                    // Continue processing other invokers
                }
            }

            if (!invokerMap.isEmpty()) {
                optionsSettings.put("invoker", invokerMap);
                LOGGER.info("Added {} invoker mappings to options", invokerMap.size());
            } else {
                LOGGER.warn("No valid invoker mappings found");
            }

        } catch (Exception e) {
            // Log the error but don't throw - this is a non-critical enhancement
            LOGGER.warn("Failed to extract invoker mapping from conversation definition: {}. Path descriptions will not include extension names.", e.getMessage());
            LOGGER.debug("Invoker extraction error details", e);
        }
    }
}
