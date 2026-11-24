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

import app.krista.extensions.ai.studio_ai.constants.Constants;
import app.krista.extensions.ai.studio_ai.cost.LLMCallType;
import app.krista.extensions.ai.studio_ai.cost.LLMCostTracker;
import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import app.krista.extensions.ai.studio_ai.dto.AnalysisResponse;
import app.krista.extensions.ai.studio_ai.dto.ConversationDefinition;
import app.krista.extensions.ai.studio_ai.dto.ConversationTurn;
import app.krista.extensions.ai.studio_ai.utils.AIAsyncJob;
import app.krista.extensions.ai.studio_ai.utils.AsyncJobStatus;
import app.krista.extensions.ai.studio_ai.utils.StepUtils;
import app.krista.ksdk.entities.Entities;
import com.google.gson.Gson;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Handles bi-directional step generation with user confirmation.
 * Manages Phase 1 (Analysis) and Phase 2 (Generation) workflows.
 * Keeps endpoint methods in StudioGenerativeAIArea simple and clean.
 */
public class BiDirectionalStepGenerationHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(BiDirectionalStepGenerationHandler.class);

    private final Gson gson;
    private final LLMService llmService;
    private final Entities registry;
    private final SystemDataProvider systemDataProvider;
    private final app.krista.ksdk.workspace.ConversationProvider conversationProvider;

    public BiDirectionalStepGenerationHandler(Gson gson, LLMService llmService, Entities registry,
                                              SystemDataProvider systemDataProvider,
                                              app.krista.ksdk.workspace.ConversationProvider conversationProvider) {

        this.gson = gson;
        this.llmService = llmService;
        this.registry = registry;
        this.systemDataProvider = systemDataProvider;
        this.conversationProvider = conversationProvider;
    }

    /**
     * Executes Phase 1 (Analysis) for a new step generation request.
     * Analyzes the query, asks questions if needed, and generates confirmation summary.
     */
    @SuppressWarnings("unchecked")
    public void executeAnalysisPhase(String jobId, String query, String conversationDefinition, String stepJSON,
                                     String stepType, String options, String previousStepID,
                                     AsyncDbService asyncDbService,
                                     List<app.krista.ksdk.workspace.ConversationSummary> preloadedConversations) {

        LOGGER.info("Starting Phase 1 (Analysis) for job: {}", jobId);

        // Begin cost tracking for the entire job lifecycle
        LLMCostTracker.startTracking(jobId, stepType);
        LLMCostTracker.setQueryContext(jobId, query, null);

        try {
            // Extract context variables and options
            ConversationDefinition conversationDef = gson.fromJson(conversationDefinition, ConversationDefinition.class);
            Map<String, Object> optionsSettings = gson.fromJson(options, Map.class);

            // Store pre-loaded conversations for Call Another Conversation step type
            // Conversations fetched on main thread via ConversationProvider (bypasses role filtering)
            if (preloadedConversations != null && !preloadedConversations.isEmpty()) {
                List<Map<String, Object>> conversationMaps = SystemDataProvider.toConversationMaps(preloadedConversations);
                optionsSettings.put("conversations", conversationMaps);
                // conversationProvider NOT stored in optionsSettings — it's a CDI proxy that can't be serialized by Gson.
                // Passed through constructor chain: handler → StepJSONService → SystemQuestionHandler → AnalysisResponseHandler.
                LOGGER.info("Stored {} pre-loaded conversations into optionsSettings for CST_1075", conversationMaps.size());

                // Pre-fetch each pre-loaded conversation's input/output variables so the analysis
                // LLM can classify child-input references in the user query without an extra SYSTEM
                // round-trip. Stored as Map<conversationName, formattedSummary> in optionsSettings
                // and rendered by AnalysisPromptProviderFactory.buildConversationsSummary().
                if (conversationProvider != null) {
                    Map<String, String> childVarsByConvName = new java.util.HashMap<>();
                    for (Map<String, Object> conv : conversationMaps) {
                        String convName = conv.get("conversationName") != null
                                ? conv.get("conversationName").toString() : null;
                        String convIdValue = conv.get("conversationId") != null
                                ? conv.get("conversationId").toString() : null;
                        if (convName == null || convIdValue == null) {
                            continue;
                        }
                        try {
                            app.krista.ksdk.workspace.ConversationDetail detail =
                                    conversationProvider.getConversationDetail(convIdValue);
                            app.krista.extensions.ai.studio_ai.dto.ChildConversationVariables vars =
                                    ChildConversationVariableExtractor.extract(detail);
                            childVarsByConvName.put(convName, ChildVariablePromptFormatter.format(vars));
                            LOGGER.info("Pre-fetched child variables for '{}': {} inputs, {} outputs",
                                    convName, vars.getInputs().size(), vars.getOutputs().size());
                        } catch (Exception e) {
                            LOGGER.warn("Failed to pre-fetch variables for conversation '{}': {}",
                                    convName, e.getMessage());
                        }
                    }
                    if (!childVarsByConvName.isEmpty()) {
                        optionsSettings.put("childVariablesByConvName", childVarsByConvName);
                    }
                }
            }

            // Set job metadata for cost tracking (conversation context)
            // Workspace id/name and topic name will be added by the platform
            String convId = null;
            String convName = null;
            try {
                if (conversationDef != null) {
                    convId = conversationDef.getId() != null ? conversationDef.getId().id() : null;
                    convName = conversationDef.getTitle();
                }
            } catch (Exception e) {
                LOGGER.debug("Could not extract conversation metadata for cost tracking: {}", e.getMessage());
            }
            LLMCostTracker.setJobMetadata(jobId, convId, convName);

            // Get context variables from optionsSettings (same logic as StepJSONService)
            List<AIContextVariable> contextVariables;
            Object contextVariable = optionsSettings.get("ContextVariable");
            if (contextVariable != null && !"null".equals(contextVariable.toString().trim())) {
                try {
                    contextVariables = Constants.LENIENT_OBJECT_MAPPER.readValue(contextVariable.toString(), new com.fasterxml.jackson.core.type.TypeReference<>() {
                    });
                } catch (Exception e) {
                    LOGGER.error("Error parsing ContextVariable, using extracted context instead: {}", e.getMessage(), e);
                    contextVariables = StepUtils.buildContextVariables(
                            new ConversationContextExtractor(conversationDef).extract(previousStepID));
                }
            } else {
                contextVariables = StepUtils.buildContextVariables(
                        new ConversationContextExtractor(conversationDef).extract(previousStepID));
            }

            // Create StepJSONService
            StepJSONService stepJSONService = new StepJSONService(gson, llmService, query, conversationDefinition,
                    stepJSON, stepType, options, previousStepID, registry, systemDataProvider, conversationProvider);

            // Associate this thread with the job for cost tracking and set Phase 1 call type
            LLMCostTracker.setCurrentJob(jobId);
            LLMCostTracker.setCallType(LLMCallType.ANALYSIS);

            // Run Phase 1 analysis
            AnalysisResponse analysisResponse;
            try {
                analysisResponse = stepJSONService.analyzeStepGeneration(
                        contextVariables, optionsSettings, null);
            } finally {
                LLMCostTracker.clearCurrentJob();
            }

            // Process analysis response
            processAnalysisResponseAndUpdateJob(jobId, analysisResponse, query, stepType, contextVariables, optionsSettings,
                    conversationDefinition, stepJSON, previousStepID, new ArrayList<>(),
                    stepJSONService, asyncDbService);

        } catch (Exception cause) {
            LOGGER.error("Error in Phase 1 (Analysis) for job {}: {}", jobId, cause.getMessage(), cause);

            // Use the default stepJSON passed as parameter as fallback
            if (stepJSON != null && !stepJSON.trim().isEmpty()) {
                LOGGER.error("Analysis failed, returning default stepJSON as fallback for job: {}", jobId);
                asyncDbService.put(jobId, new AIAsyncJob(AsyncJobStatus.COMPLETE, stepJSON));
            } else {
                LOGGER.error("Analysis failed and no fallback stepJSON available for job: {}", jobId);
                asyncDbService.put(jobId, new AIAsyncJob(AsyncJobStatus.FAILED,
                        "We couldn't analyze your request. Please rephrase your description and try again."));
            }
        }
    }

    /**
     * Re-executes Phase 1 (Analysis) with user's answer to a question or confirmation.
     * Continues the conversation until user confirms or provides all required information.
     */
    public void continueAnalysisWithUserResponse(String jobId, String answer, AIAsyncJob currentJob,
                                                 AsyncDbService asyncDbService) {

        LOGGER.info("Continuing Phase 1 (Analysis) with user response for job: {}", jobId);

        try {
            // Retrieve original parameters
            String originalQuery = currentJob.getOriginalQuery();
            String stepType = currentJob.getStepType();
            List<AIContextVariable> contextVariables = currentJob.getContextVariables();
            Map<String, Object> optionsSettings = currentJob.getOptionsSettings();

            // If user answered a disambiguation list with a number, resolve the correct entityId
            // from the stored mapping (Java-side, not LLM) and store it for handleEntityFullDefinitionRequest
            String selectedEntityId = AnalysisResponseHandler.resolveSelectedEntityId(answer, optionsSettings);
            if (selectedEntityId != null) {
                optionsSettings.put("disambiguatedEntityId", selectedEntityId);
            }

            String conversationDefinition = currentJob.getConversationDefinition();
            String stepJSON = currentJob.getStepJSON();
            String previousStepID = currentJob.getPreviousStepID();

            // Add assistant's previous response to conversation history.
            // Compress it before storing so the DataGrid holds the compact form from the start.
            List<ConversationTurn> conversationHistory = new ArrayList<>(currentJob.getConversationHistory());

            AnalysisResponse previousAnalysisResponse = currentJob.getAnalysisResponse();
            String rawAssistantMessage;
            if (previousAnalysisResponse != null) {
                // Full analysis response JSON gives the LLM complete context
                rawAssistantMessage = gson.toJson(previousAnalysisResponse);
            } else {
                // Fallback to formatted response if analysisResponse is not available
                rawAssistantMessage = currentJob.getResponse();
            }
            // Compress before storing — DataGrid holds the compact form, not the raw JSON
            String assistantMessage = ConversationTruncator.compressAssistantResponse(rawAssistantMessage);
            conversationHistory.add(new ConversationTurn("assistant", assistantMessage));

            // Add user's answer to conversation history so it is preserved for future turns.
            // StepJSONService adds it as the current query for the LLM call; we persist it here
            // so subsequent turns can reference the user's exact words.
            conversationHistory.add(new ConversationTurn("user", answer));
            LOGGER.info("Added user response to conversation history (Turn {})", conversationHistory.size());

            // Create StepJSONService - use current answer as query (not originalQuery).
            // The originalQuery is only used for the first turn; subsequent turns use the user's latest response.
            StepJSONService stepJSONService = new StepJSONService(gson, llmService, answer, conversationDefinition,
                    stepJSON, stepType, gson.toJson(optionsSettings), previousStepID, registry, systemDataProvider, conversationProvider);

            // Associate this thread with the job for cost tracking and set continuation call type
            LLMCostTracker.setCurrentJob(jobId);
            LLMCostTracker.setCallType(LLMCallType.ANALYSIS);

            // Re-run Phase 1 analysis — LLM decides if user confirmed or wants changes.
            // Pass ConversationTurn list directly; no fragile string serialization.
            AnalysisResponse analysisResponse;
            try {
                analysisResponse = stepJSONService.analyzeStepGeneration(
                        contextVariables, optionsSettings, conversationHistory);
            } finally {
                LLMCostTracker.clearCurrentJob();
            }

            // Process analysis response - will route to Phase 2 if status is CONFIRMED
            // Use current answer (not originalQuery) so Phase 2 has the correct query context
            processAnalysisResponseAndUpdateJob(jobId, analysisResponse, answer, stepType, contextVariables, optionsSettings,
                    conversationDefinition, stepJSON, previousStepID, conversationHistory,
                    stepJSONService, asyncDbService);

        } catch (Exception cause) {
            LOGGER.error("Error continuing Phase 1 for job {}: {}", jobId, cause.getMessage(), cause);

            // Try to retrieve the default stepJSON from the current job
            String fallbackStepJSON = (currentJob != null && currentJob.getStepJSON() != null)
                    ? currentJob.getStepJSON()
                    : null;

            if (fallbackStepJSON != null) {
                LOGGER.warn("Analysis continuation failed, returning default stepJSON as fallback for job: {}", jobId);
                asyncDbService.put(jobId, new AIAsyncJob(AsyncJobStatus.COMPLETE, fallbackStepJSON));
            } else {
                LOGGER.error("Analysis continuation failed and no fallback stepJSON available for job: {}", jobId);
                asyncDbService.put(jobId, new AIAsyncJob(AsyncJobStatus.FAILED,
                        "We couldn't continue processing your response. Please start a new request and try again."));
            }
        }
    }

    /**
     * Processes the analysis response from LLM and updates job status.
     * Routes to appropriate action based on response type (QUESTION/SUMMARY/CONFIRMED).
     */
    private void processAnalysisResponseAndUpdateJob(String jobId, AnalysisResponse analysisResponse,
                                                     String query, String stepType,
                                                     List<AIContextVariable> contextVariables,
                                                     Map<String, Object> optionsSettings,
                                                     String conversationDefinition, String stepJSON, String previousStepID,
                                                     List<ConversationTurn> conversationHistory,
                                                     StepJSONService stepJSONService,
                                                     AsyncDbService asyncDbService) {

        // FIX: If this is the FIRST turn (empty conversation history), add the original user query
        // This ensures the original query is preserved for subsequent turns
        if (conversationHistory.isEmpty()) {
            conversationHistory = new ArrayList<>(conversationHistory); // Make mutable copy
            conversationHistory.add(new ConversationTurn("user", query));
            LOGGER.info("Added original user query to conversation history (Turn 1)");
        }

        if (AnalysisResponseHandler.isUserQuestion(analysisResponse)) {
            // User question - store and wait for answer
            String question = AnalysisResponseHandler.handleUserQuestion(analysisResponse);

            // If this is a disambiguation list, Java rebuilds it with ALL matching entities
            // (LLM is unreliable — sometimes skips entities, inconsistent count)
            question = AnalysisResponseHandler.ensureCompleteDisambiguationList(question, optionsSettings);

            // Parse and store the number→entityId mapping for Java-side resolution
            AnalysisResponseHandler.storeEntityDisambiguationMap(question, optionsSettings);

            AIAsyncJob awaitingJob = new AIAsyncJob(AsyncJobStatus.AWAITING_INPUT, question, jobId, "ANALYSIS",
                    analysisResponse, query, stepType, contextVariables, optionsSettings, conversationHistory,
                    conversationDefinition, stepJSON, previousStepID);
            asyncDbService.put(jobId, awaitingJob);

        } else if (AnalysisResponseHandler.isSystemQuestion(analysisResponse)) {
            // SYSTEM questions are handled internally by StepJSONService.analyzeStepGeneration()
            // This code path should never be reached - log error if it happens
            LOGGER.error("UNEXPECTED: Analysis returned SYSTEM question - this should be handled internally by StepJSONService!");
            LOGGER.error("System data needed: {}", analysisResponse.getSystemDataNeeded());
            asyncDbService.put(jobId, new AIAsyncJob(AsyncJobStatus.FAILED,
                    "An internal processing error occurred. Please try generating the step again."));

        } else if (AnalysisResponseHandler.isSummary(analysisResponse)) {
            // Summary - store and wait for confirmation
            // Entity definitions already fetched via SYSTEM QUESTION flow
            String confirmationMessage = AnalysisResponseHandler.handleSummary(analysisResponse);
            AIAsyncJob awaitingJob = new AIAsyncJob(AsyncJobStatus.AWAITING_INPUT, confirmationMessage, jobId, "ANALYSIS",
                    analysisResponse, query, stepType, contextVariables, optionsSettings, conversationHistory,
                    conversationDefinition, stepJSON, previousStepID);
            asyncDbService.put(jobId, awaitingJob);

        } else if (AnalysisResponseHandler.isConfirmed(analysisResponse)) {
            // Confirmed - proceed to Phase 2 (Generation)
            // Entity definitions already fetched via SYSTEM QUESTION flow
            LOGGER.info("User confirmed, proceeding to Phase 2 (Generation) for job: {}", jobId);

            String confirmedQuery = (analysisResponse.getMainStep() != null)
                    ? analysisResponse.getMainStep().getQuery() : "";
            LLMCostTracker.setQueryContext(jobId, null, confirmedQuery);

            try {
                LOGGER.info("[PHASE-2] Starting step generation from analysis for job: {}", jobId);
                LLMCostTracker.setCurrentJob(jobId);
                LLMCostTracker.setCallType(LLMCallType.STEP_GENERATION);
                String generatedStep;
                try {
                    generatedStep = stepJSONService.generateStepJSONFromAnalysis(analysisResponse, contextVariables, optionsSettings);
                } finally {
                    LLMCostTracker.clearCurrentJob();
                }
                LOGGER.info("[PHASE-2] Step generation completed successfully for job: {}, result length: {} chars",
                        jobId, generatedStep != null ? generatedStep.length() : 0);

                // Log final step JSON for debugging
                LOGGER.info("[PHASE-2] ========== FINAL STEP JSON for job: {} ==========", jobId);
                LOGGER.info("[PHASE-2] {}", generatedStep);
                LOGGER.info("[PHASE-2] ========== END FINAL STEP JSON ==========");

                LOGGER.info("[PHASE-2] Updating job status to COMPLETE for job: {}", jobId);
                asyncDbService.put(jobId, new AIAsyncJob(AsyncJobStatus.COMPLETE, generatedStep));
                LOGGER.info("[PHASE-2] ✓ Job status updated to COMPLETE and saved to database for job: {}", jobId);

            } catch (Exception e) {
                LOGGER.error("Error in Phase 2 (Generation) for job {}: {}", jobId, e.getMessage(), e);

                // Fallback to default stepJSON if generation fails
                if (stepJSON != null && !stepJSON.trim().isEmpty()) {
                    LOGGER.warn("Generation failed, returning default stepJSON as fallback for job: {}", jobId);
                    asyncDbService.put(jobId, new AIAsyncJob(AsyncJobStatus.COMPLETE, stepJSON));
                    LOGGER.info("✓ Fallback stepJSON saved with COMPLETE status for job: {}", jobId);
                } else {
                    LOGGER.error("Generation failed and no fallback stepJSON available for job: {}", jobId);
                    asyncDbService.put(jobId, new AIAsyncJob(AsyncJobStatus.FAILED,
                            "Step generation failed after confirmation. Please try again with a new request."));
                    LOGGER.info("✓ Job status updated to FAILED for job: {}", jobId);
                }
            }

        } else {
            LOGGER.error("Unexpected analysis response status: {}", analysisResponse.getStatus());
            asyncDbService.put(jobId, new AIAsyncJob(AsyncJobStatus.FAILED,
                    "We received an unexpected response while analyzing your request. Please try again."));
        }
    }
}
