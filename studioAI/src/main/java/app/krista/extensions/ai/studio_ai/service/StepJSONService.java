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

import app.krista.extensions.ai.studio_ai.cost.LLMCallType;
import app.krista.extensions.ai.studio_ai.cost.LLMCostTracker;
import app.krista.extensions.ai.studio_ai.dto.*;
import app.krista.extensions.ai.studio_ai.prompts.AskASystemEntityPrompt;
import app.krista.extensions.ai.studio_ai.prompts.PromptBuilder;
import app.krista.extensions.ai.studio_ai.step_json_builder.AskASystemEntityBuilder;
import app.krista.extensions.ai.studio_ai.step_json_builder.StepJSONBuilder;
import app.krista.extensions.ai.studio_ai.step_json_builder.StepJSONBuilderProvider;
import app.krista.ksdk.entities.Entities;
import com.google.gson.Gson;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import app.krista.extensions.ai.studio_ai.dto.ConversationTurn;
import app.krista.extensions.ai.studio_ai.utils.LenientJsonParser;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Service class for generating Step JSON using ChatGPT.
 */
@SuppressWarnings("unchecked")
public class StepJSONService {

    private static final Logger LOGGER = LoggerFactory.getLogger(StepJSONService.class);
    private final Gson gson;
    private final LLMService llmService;
    private final String query;
    private final String conversationDefinition;
    private final String stepJSON;
    private final String stepType;
    private final String options;
    private final String previousStepID;
    private final Entities registry;
    private final SystemDataProvider systemDataProvider;
    private final app.krista.ksdk.workspace.ConversationProvider conversationProvider;

    // Cache for inline manage info config to avoid reprocessing
    private Map<String, Object> cachedManageInfoConfig;

    public StepJSONService(Gson gson, LLMService llmService, String query, String conversationDefinition,
                           String stepJSON, String stepType, String options, String previousStepID, Entities registry,
                           SystemDataProvider systemDataProvider,
                           app.krista.ksdk.workspace.ConversationProvider conversationProvider) {

        this.gson = gson;
        this.llmService = llmService;
        this.query = query;
        this.conversationDefinition = conversationDefinition;
        this.stepJSON = stepJSON;
        this.stepType = stepType;
        this.options = options;
        this.previousStepID = previousStepID;
        this.registry = registry;
        this.systemDataProvider = systemDataProvider;
        this.conversationProvider = conversationProvider;
    }

    /**
     * Enriches context variables with newly created variables from inline manage info.
     * Processes the inline manage info query to extract variable names and types,
     * then adds them as synthetic AIContextVariable objects to the context.
     * This allows the main step builder to see and use these variables.
     *
     * @param contextVariables Current context variables
     * @param inlineDetection  Inline manage info detection result
     * @param optionsSettings  Options settings
     * @return Enriched list of context variables including inline-created variables
     */
    private List<AIContextVariable> enrichContextWithInlineVariables(
            List<AIContextVariable> contextVariables,
            InlineManageInfoService.DetectionResult inlineDetection,
            Map<String, Object> optionsSettings) {

        try {
            LOGGER.info("[INLINE-ENRICH] Starting context enrichment for query: '{}'", inlineDetection.manageInfoQuery);
            LOGGER.info("[INLINE-ENRICH] Current context has {} variables", contextVariables.size());

            // Create a new mutable list to avoid modifying the original
            List<AIContextVariable> enrichedVariables = new ArrayList<>(contextVariables);

            // Process inline manage info to get infoItems
            LOGGER.info("[INLINE-ENRICH] Processing inline manage info query...");
            InlineManageInfoService inlineService = new InlineManageInfoService(llmService, contextVariables, optionsSettings);
            Map<String, Object> manageInfoConfig = inlineService.processManageInfoQuery(inlineDetection.manageInfoQuery);

            // Extract processed infoItems
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> processedInfoItems =
                    (List<Map<String, Object>>) manageInfoConfig.get("preProcessingItems");

            if (processedInfoItems != null && !processedInfoItems.isEmpty()) {
                LOGGER.info("[INLINE-ENRICH] Generated {} infoItems, extracting variables...", processedInfoItems.size());

                // Cache ManageInfoConfig for all operations, not just those that create new variables
                // UPDATE/DELETE operations don't create variables but still need to be executed
                cachedManageInfoConfig = manageInfoConfig;
                LOGGER.info("[INLINE-ENRICH] Cached manageInfoConfig with {} infoItems", processedInfoItems.size());

                // Extract variable info from infoItems
                List<AIContextVariable> newVariables =
                        InlineManageInfoService.extractVariableInfoFromInfoItems(processedInfoItems);

                if (!newVariables.isEmpty()) {
                    // Add new variables to context
                    enrichedVariables.addAll(newVariables);

                    LOGGER.info("[INLINE-ENRICH] ✓ Successfully added {} new variables to context: {}",
                            newVariables.size(),
                            newVariables.stream().map(v -> v.getName() + "(" + v.getFieldType() + ")").toList());
                } else {
                    LOGGER.info("[INLINE-ENRICH] No new variables to add (UPDATE/DELETE operations don't create variables)");
                }
            } else {
                LOGGER.warn("[INLINE-ENRICH] ✗ No infoItems generated from inline manage info query");
            }

            LOGGER.info("[INLINE-ENRICH] Context enrichment complete: {} total variables (added {})",
                    enrichedVariables.size(), enrichedVariables.size() - contextVariables.size());

            // Log all variable names for debugging
            if (!enrichedVariables.isEmpty()) {
                StringBuilder varNames = new StringBuilder();
                for (AIContextVariable var : enrichedVariables) {
                    if (varNames.length() > 0) varNames.append(", ");
                    varNames.append(var.getName()).append(" (").append(var.getFieldType()).append(")");
                }
                LOGGER.info("[INLINE-ENRICH] Final context variables: {}", varNames.toString());
            }

            return enrichedVariables;

        } catch (Exception e) {
            LOGGER.error("[INLINE-ENRICH] ✗ Error enriching context (using original context): {}",
                    e.getMessage(), e);
            return contextVariables;
        }
    }

    // ========================================
    // BI-DIRECTIONAL STEP GENERATION (PHASE 1)
    // ========================================

    /**
     * Phase 1: Analyzes user query and validates requirements before step generation.
     * This is the first phase of bi-directional step generation.
     *
     * @param contextVariables    List of available context variables
     * @param optionsSettings     Options containing system data (entities, etc.)
     * @param conversationHistory Previous conversation turns ({@code null} on the first call)
     * @return AnalysisResponse containing status and data (QUESTION/SUMMARY/CONFIRMED)
     * @throws IllegalArgumentException if step type doesn't support analysis yet
     */
    public AnalysisResponse analyzeStepGeneration(
            List<AIContextVariable> contextVariables,
            Map<String, Object> optionsSettings,
            List<ConversationTurn> conversationHistory) {

        LOGGER.info("Conversation history size: {}", conversationHistory != null ? conversationHistory.size() : 0);

        // Log context variables for debugging (truncated to avoid large log lines in production)
        LOGGER.debug("Phase 1 (Analysis) - Context variables: {}", contextVariables);
        // Get analysis prompt from factory (this is the system prompt, used for ALL calls)
        PromptBuilder analysisPromptBuilder;
        try {
            analysisPromptBuilder = AnalysisPromptProviderFactory.get(stepType, contextVariables, optionsSettings, query, registry);
        } catch (IllegalArgumentException e) {
            LOGGER.error("Analysis not yet supported for step type: {}", stepType);
            throw e;
        }

        String analysisPrompt = analysisPromptBuilder.build();
        String dynamicContext = analysisPromptBuilder.getDynamicContext();
        LOGGER.debug("Analysis prompt generated, length: {}", analysisPrompt.length());
        if (dynamicContext != null) {
            LOGGER.info("Dynamic context generated, length: {}", dynamicContext.length());
        }

        List<ConversationMessage> conversationMessages = new ArrayList<>();

        // Add existing conversation history (from previous user interactions).
        // Turn numbering is added here — at send-time — so stored ConversationTurn.message
        // values remain clean and prefix accumulation cannot occur across rounds.
        int messageNumber = 1;
        boolean queryAlreadyInHistory = false;
        if (conversationHistory != null && !conversationHistory.isEmpty()) {
            LOGGER.info("=== Building Conversation Messages with Turn Numbers ===");
            for (int i = 0; i < conversationHistory.size(); i++) {
                ConversationTurn turn = conversationHistory.get(i);
                String role = turn.getRole().toLowerCase();
                String message = turn.getMessage();

                // Check if this is the last entry and already carries the current query
                if (i == conversationHistory.size() - 1 && role.equals("user") && message.equals(query)) {
                    queryAlreadyInHistory = true;
                }

                // Add turn number prefix to help LLM distinguish recency (send-time only)
                String numberedMessage = "[Turn " + messageNumber + "] " + message;
                conversationMessages.add(new ConversationMessage(role, numberedMessage));
                LOGGER.info("Turn {}: {} - {}", messageNumber, role.toUpperCase(),
                        message.length() > 100 ? message.substring(0, 100) + "..." : message);
                messageNumber++;
            }
        }

        // Add current user query with message number (only if not already in history)
        if (!queryAlreadyInHistory) {
            String numberedQuery = "[Turn " + messageNumber + "] " + query;
            conversationMessages.add(ConversationMessage.user(numberedQuery));
            LOGGER.info("Turn {}: USER - Current Query: {}", messageNumber, query.length() > 100 ? query.substring(0, 100) + "..." : query);
        } else {
            LOGGER.info("Current query already in conversation history as Turn {}, skipping duplicate", messageNumber - 1);
        }
        LOGGER.info("=== Total conversation messages: {} ===", conversationMessages.size());

        // Truncate conversation if needed to fit within token limits
        // Include dynamic context in total system size for accurate truncation
        String llmType = llmService.getPrimaryLLMType();
        String totalSystemPrompt = dynamicContext != null ? analysisPrompt + "\n" + dynamicContext : analysisPrompt;
        conversationMessages = ConversationTruncator.truncateIfNeeded(totalSystemPrompt, conversationMessages, llmType);

        // Call LLM with multi-turn conversation format (dynamic context in separate cached block)
        LOGGER.info("Calling LLM for analysis with {} conversation messages", conversationMessages.size());
        String llmResponse = llmService.getAnswerFromLLMWithConversation(analysisPrompt, dynamicContext, conversationMessages);
        if (llmResponse == null || llmResponse.trim().isEmpty()) {
            LOGGER.error("LLM returned null or empty response for analysis");
            throw new RuntimeException("Failed to get analysis response from LLM");
        }

        LOGGER.info("Received LLM analysis response, length: {}", llmResponse.length());
        LOGGER.info("LLM analysis response: {}", llmResponse);

        // Add the assistant's response to conversation history
        conversationMessages.add(ConversationMessage.assistant(llmResponse));

        // Parse response — if not valid JSON, make a fallback LLM call to fix it
        AnalysisResponse response;
        try {
            response = AnalysisResponseHandler.parse(llmResponse);
        } catch (IllegalArgumentException e) {
            LOGGER.warn("LLM returned non-JSON response, attempting fallback retry: {}", e.getMessage());
            response = retryWithJsonCorrection(conversationMessages, analysisPrompt, dynamicContext);
        }

        // Handle response based on status
        String status = response.getStatus();
        LOGGER.info("Analysis response status: {}", status);

        // Handle SYSTEM questions using SystemQuestionHandler
        if (AnalysisResponseHandler.isSystemQuestion(response)) {
            SystemQuestionHandler systemQuestionHandler = new SystemQuestionHandler(
                    gson, llmService, systemDataProvider, stepType, conversationProvider);
            response = systemQuestionHandler.handleSystemQuestionLoop(response, conversationMessages, analysisPrompt, dynamicContext, contextVariables, optionsSettings, query, registry);
        }

        // Return the final response (USER question, SUMMARY, or CONFIRMED)
        LOGGER.info("Returning analysis response with status: {}", response.getStatus());
        return response;
    }

    /** Retries the LLM call with the full prompt and conversation, adding a correction nudge. */
    private AnalysisResponse retryWithJsonCorrection(List<ConversationMessage> conversationMessages,
                                                     String analysisPrompt, String dynamicContext) {

        // Extract the bad response and remove it from conversation history
        String badResponse = conversationMessages.remove(conversationMessages.size() - 1).getContent();

        // Add a user message with the incorrect response, asking the LLM to fix it
        conversationMessages.add(ConversationMessage.user(
                "Your response was not valid JSON. Here is what you returned:\n\n" + badResponse
                + "\n\nConvert the above into valid JSON starting with { and ending with }. "
                + "No text before or after. Follow the response types defined in your instructions."));

        // Truncate conversation before retry to stay within token limits
        String llmType = llmService.getPrimaryLLMType();
        String totalSystemPrompt = dynamicContext != null ? analysisPrompt + "\n" + dynamicContext : analysisPrompt;
        conversationMessages = new java.util.ArrayList<>(
                ConversationTruncator.truncateIfNeeded(totalSystemPrompt, conversationMessages, llmType));

        String correctedResponse = llmService.getAnswerFromLLMWithConversation(
                analysisPrompt, dynamicContext, conversationMessages);
        if (correctedResponse == null || correctedResponse.trim().isEmpty()) {
            throw new RuntimeException("Fallback JSON correction call returned empty response");
        }
        LOGGER.info("Fallback JSON correction response received, length: {}", correctedResponse.length());

        // Replace the nudge with the corrected assistant response in conversation history
        conversationMessages.set(conversationMessages.size() - 1, ConversationMessage.assistant(correctedResponse));

        try {
            return AnalysisResponseHandler.parse(correctedResponse);
        } catch (IllegalArgumentException e) {
            LOGGER.error("Fallback retry also failed to produce valid JSON: {}", e.getMessage());
            throw new RuntimeException("LLM failed to return valid JSON after retry: " + e.getMessage(), e);
        }
    }

    // ========================================
    // BI-DIRECTIONAL STEP GENERATION (PHASE 2)
    // ========================================

    /**
     * Phase 2: Generates step JSON using stored analysis from Phase 1.
     * This method uses the validated information from the analysis phase.
     *
     * @param analysisResponse The analysis response from Phase 1 containing inline detection and main step config
     * @param contextVariables List of available context variables
     * @param optionsSettings  Options containing system data
     * @return Generated step JSON
     */
    public String generateStepJSONFromAnalysis(AnalysisResponse analysisResponse,
                                               List<AIContextVariable> contextVariables,
                                               Map<String, Object> optionsSettings) {

        LOGGER.info("Starting Phase 2 (Generation) using stored analysis for step type: {}", stepType);

        if (analysisResponse == null) {
            throw new IllegalArgumentException("Analysis response cannot be null for Phase 2");
        }

        String status = analysisResponse.getStatus();
        if (!AnalysisResponseHandler.isConfirmed(analysisResponse)) {
            throw new IllegalArgumentException("Can only generate step from CONFIRMED status, got: " + status);
        }

        // Extract inline and main step configuration from analysis
        InlineManageInfoConfig inlineConfig = analysisResponse.getInlineManageInfo();
        MainStepConfig mainStepConfig = analysisResponse.getMainStep();

        if (mainStepConfig == null) {
            throw new IllegalArgumentException("Main step configuration is missing from analysis response");
        }

        String mainStepQuery = mainStepConfig.getQuery();
        boolean isMainStepEmpty = (mainStepQuery == null || mainStepQuery.trim().isEmpty());

        if (isMainStepEmpty) {
            LOGGER.info("Main step query is EMPTY - main step will do nothing (inline ManageInfo handles everything)");
        } else {
            LOGGER.info("Using main step query from analysis: '{}'", mainStepQuery);
        }

        // CRITICAL: Create a copy of optionsSettings to avoid ConcurrentModificationException
        // The original optionsSettings may be in use by async job serialization
        Map<String, Object> optionsSettingsCopy = new HashMap<>(optionsSettings);

        // estimatedConfig removed from MainStepConfig — entity operations use Phase 2 LLM,
        // other step types (Inform A Person) may still receive it via optionsSettings from other sources

        // Use the copy for all subsequent operations
        optionsSettings = optionsSettingsCopy;

        // CRITICAL: Process inline ManageInfo FIRST if needed
        // This ensures variables created by inline are available to main step
        List<AIContextVariable> updatedContextVariables = contextVariables;

        // Safety: if inlineConfig has a non-empty query, treat as needed even if LLM set needed=false
        boolean inlineNeeded = inlineConfig != null &&
                (inlineConfig.isNeeded() ||
                 (inlineConfig.getQuery() != null && !inlineConfig.getQuery().trim().isEmpty()));

        if (inlineNeeded) {
            if (!inlineConfig.isNeeded()) {
                LOGGER.warn("[INLINE] LLM returned needed=false but query is present ('{}'), overriding to needed=true",
                        inlineConfig.getQuery());
            }
            LOGGER.info("[INLINE] Processing inline ManageInfo BEFORE main step generation");
            LOGGER.info("[INLINE] Inline query: '{}'", inlineConfig.getQuery());

            // Set attribute field types for inline ManageInfo Phase 2 prompt
            applyAttributeFieldTypes(optionsSettings, inlineConfig.getAttributes(), "[INLINE]");

            // Create detection result from analysis config
            InlineManageInfoService.DetectionResult inlineDetection =
                    new InlineManageInfoService.DetectionResult(
                            true,
                            inlineConfig.getQuery(),
                            mainStepQuery,
                            "From analysis phase"
                    );

            // Tag subsequent LLM calls as inline router calls before driving the inline pipeline
            LLMCostTracker.setCallType(LLMCallType.STEP_GENERATION);
            // Use existing enrichment method (processes inline + extracts variables + caches config)
            updatedContextVariables = enrichContextWithInlineVariables(contextVariables, inlineDetection, optionsSettings);
            LOGGER.info("[INLINE] ✓ Context enriched with inline-created variables");

        }

        // Set attribute field types for main step Phase 2 prompt (overwrites inline value if any)
        applyAttributeFieldTypes(optionsSettings, mainStepConfig.getAttributes(), "[MAIN]");

        // Log context variables for debugging (count at INFO, full list at DEBUG to avoid large log lines)
        LOGGER.info("Phase 2 - Context has {} variables", updatedContextVariables != null ? updatedContextVariables.size() : 0);
        if (updatedContextVariables != null && !updatedContextVariables.isEmpty()) {
            StringBuilder varNames = new StringBuilder();
            for (AIContextVariable var : updatedContextVariables) {
                if (!varNames.isEmpty()) varNames.append(", ");
                varNames.append(var.getName()).append(" (").append(var.getFieldType()).append(")");
            }
            LOGGER.debug("Phase 2 - Context variables: {}", varNames);
        }

        LOGGER.info("Phase 2 - optionsSettings keys: {}", optionsSettings.keySet());
        LOGGER.info("Phase 2 - hasEntityReference: {}", optionsSettings.get("hasEntityReference"));
        String summary = (String) optionsSettings.get("entityMetadataSummary");
        if (summary != null) {
            LOGGER.info("Phase 2 - entityMetadataSummary length: {} chars", summary.length());
            // Truncate large summary to avoid excessive log volume in production
            LOGGER.debug("Phase 2 - entityMetadataSummary: {}", summary.length() > 500 ? summary.substring(0, 500) + "...[truncated]" : summary);
        } else {
            LOGGER.warn("Phase 2 - entityMetadataSummary is NULL!");
        }
        Object workspaceEntities = optionsSettings.get("workspaceEntitiesMetaData");
        if (workspaceEntities instanceof List) {
            LOGGER.info("Phase 2 - workspaceEntitiesMetaData count: {}", ((List<?>) workspaceEntities).size());
        } else {
            LOGGER.warn("Phase 2 - workspaceEntitiesMetaData is NULL or not a List!");
        }

        String stepJsonResult;

        // Entity operations: call Phase 2 LLM to resolve field values/filters, then build JSON
        String operationType = mainStepConfig.getOperationType();
        if ("entityCreate".equals(operationType) || "entitySearch".equals(operationType)) {
            LOGGER.info("[ENTITY-OP] Detected entity operation: {} — calling Phase 2 LLM for generation", operationType);

            // Build entity prompt with enriched data + query + context variables
            String entityPrompt = AskASystemEntityPrompt.get(updatedContextVariables, optionsSettings, mainStepQuery);
            LOGGER.info("[ENTITY-OP] Entity prompt built, length: {} characters", entityPrompt != null ? entityPrompt.length() : 0);

            // Call LLM for entity generation — with proper cost tracking cleanup
            String entityLlmResponse;
            LLMCostTracker.setCallType(LLMCallType.STEP_GENERATION);
            try {
                entityLlmResponse = llmService.getAnswerFromLLM(List.of(entityPrompt), mainStepQuery);
            } finally {
                LLMCostTracker.clearCurrentJob();
            }
            LOGGER.info("[ENTITY-OP] LLM entity generation response, length: {} characters", entityLlmResponse != null ? entityLlmResponse.length() : 0);
            LOGGER.info("LLM entity generation response: {}", entityLlmResponse);

            if (entityLlmResponse == null || entityLlmResponse.trim().isEmpty()) {
                LOGGER.error("[ENTITY-OP] LLM returned null or empty response for entity generation");
                return stepJSON;
            }

            // Extract entityId and invokerId from the CONFIRMED query
            // These are the single source of truth from Phase 1 user selections
            String entityIdFromQuery = extractEntityIdFromQuery(mainStepQuery);
            String invokerIdFromQuery = extractInvokerIdFromQuery(mainStepQuery);
            LOGGER.info("[ENTITY-OP] Extracted from CONFIRMED query: entityId='{}', invokerId='{}'",
                    entityIdFromQuery, invokerIdFromQuery);

            // Parse LLM response — lenient to survive duplicate-key LLM output
            Map<String, Object> llmOutput = LenientJsonParser.parseLenientJsonToMap(entityLlmResponse);
            stepJsonResult = AskASystemEntityBuilder.buildFromLLMOutput(
                    stepJSON, operationType, llmOutput,
                    updatedContextVariables, optionsSettings, entityIdFromQuery, invokerIdFromQuery);
            LOGGER.info("[ENTITY-OP] Entity step JSON built, length: {} characters", stepJsonResult != null ? stepJsonResult.length() : 0);
        }
        // CRITICAL: If main step query is empty, skip LLM call and use empty step JSON
        // This happens when user selects option 2 (Manage Information path) - inline ManageInfo handles everything
        else if (isMainStepEmpty) {
            LOGGER.info("[EMPTY-STEP] Main step query is empty - skipping LLM call, using minimal empty step JSON");
            LOGGER.info("[EMPTY-STEP] Inline ManageInfo will handle all operations");

            // Use the existing stepJSON template as-is (it's already a minimal empty step)
            stepJsonResult = stepJSON;
            LOGGER.info("[EMPTY-STEP] Using template step JSON, length: {} characters", stepJsonResult != null ? stepJsonResult.length() : 0);
        } else {
            // Normal flow: Call LLM to generate step
            LOGGER.info("Building prompt for step type: {}", stepType);
            LOGGER.info("UpdatedContextVariables : {} ", updatedContextVariables);
            PromptBuilder promptBuilder = PromptProviderFactory.get(stepType, updatedContextVariables, optionsSettings, mainStepQuery);
            String prompt = promptBuilder.build();
            LOGGER.info("Prompt built successfully, length: {} characters", prompt != null ? prompt.length() : 0);

            // Get LLM response — tag as STEP_GENERATION for cost tracking
            LLMCostTracker.setCallType(LLMCallType.STEP_GENERATION);
            LOGGER.info("Calling LLM for Phase 2 generation with query: '{}'", mainStepQuery);
            assert prompt != null;
            String answer = llmService.getAnswerFromLLM(List.of(prompt), mainStepQuery);
            LOGGER.info("LLM response received, length: {} characters", answer != null ? answer.length() : 0);
            LOGGER.info("LLM generation response: {}", answer);
            if (answer == null) {
                LOGGER.error("LLM returned null response for step generation");
                return null;
            }

            // Build final Step JSON
            LOGGER.info("Building final step JSON for step type: {}", stepType);
            StepJSONBuilder stepJSONBuilder = StepJSONBuilderProvider.get(stepType, stepJSON);
            if (stepJSONBuilder == null) {
                LOGGER.error("No step JSON builder found for step type: {}", stepType);
                return null;
            }

            LOGGER.info("Parsing LLM response and building step JSON");
            stepJsonResult = stepJSONBuilder.get(LenientJsonParser.parseLenientJsonToMap(answer), updatedContextVariables, optionsSettings,
                    mainStepQuery, llmService, registry);
            LOGGER.info("Step JSON built successfully, length: {} characters", stepJsonResult != null ? stepJsonResult.length() : 0);
        }

        // Apply inline ManageInfo config to the generated step (if it was processed)
        // Use cached config from enrichContextWithInlineVariables
        if (inlineNeeded && cachedManageInfoConfig != null && stepJsonResult != null) {
            LOGGER.info("[INLINE] Attaching cached inline ManageInfo config to generated step");
            try {
                ConversationStep conversationStep = gson.fromJson(stepJsonResult, ConversationStep.class);
                conversationStep.setManageInfoConfig(cachedManageInfoConfig);
                stepJsonResult = gson.toJson(conversationStep);
                LOGGER.info("[INLINE] ✓ Inline ManageInfo config attached successfully");
            } catch (Exception e) {
                LOGGER.error("[INLINE] Error attaching inline config: {}", e.getMessage(), e);
            }
        }

        LOGGER.info("Phase 2 (Generation) completed successfully");
        return stepJsonResult;
    }

    /**
     * Sets "attributeFieldTypes" in optionsSettings based on an AttributesConfig from Phase 1.
     * <ul>
     *   <li>isNeeded=false → empty list (signals Phase 2 prompts to skip attribute schema)</li>
     *   <li>isNeeded=true + non-empty fieldTypes → filtered list (Phase 2 receives only those types)</li>
     *   <li>null AttributesConfig or isNeeded=true + empty fieldTypes → key removed (full schema fallback)</li>
     * </ul>
     */
    /**
     * Extracts entityId from a CONFIRMED query string.
     * The query contains the entityId in parentheses, e.g., "create Student entity (localDomainEntity_xxx-yyy) with fields..."
     */
    private static String extractEntityIdFromQuery(String query) {

        if (query == null || query.isEmpty()) return null;
        Matcher matcher = Pattern.compile("\\((localDomainEntity_[a-f0-9-]+)\\)").matcher(query);
        return matcher.find() ? matcher.group(1) : null;
    }

    /**
     * Extracts invokerId from a CONFIRMED query string.
     * The query contains the invokerId at the end, e.g., "... extension KME_Local (INV_xxx-yyy)"
     */
    private static String extractInvokerIdFromQuery(String query) {

        if (query == null || query.isEmpty()) return null;
        Matcher matcher = Pattern.compile("\\((INV_[a-f0-9-]+)\\)").matcher(query);
        return matcher.find() ? matcher.group(1) : null;
    }

    private void applyAttributeFieldTypes(Map<String, Object> optionsSettings,
                                           AttributesConfig attrs,
                                           String logPrefix) {
        if (attrs == null) {
            optionsSettings.remove("attributeFieldTypes");
            LOGGER.debug("{} No attributes config - using full attribute schema", logPrefix);
            return;
        }
        if (!attrs.isNeeded()) {
            optionsSettings.put("attributeFieldTypes", Collections.emptyList());
            LOGGER.info("{} Attributes not needed - attribute schema will be skipped in Phase 2", logPrefix);
        } else if (attrs.getFieldTypes() != null && !attrs.getFieldTypes().isEmpty()) {
            optionsSettings.put("attributeFieldTypes", attrs.getFieldTypes());
            LOGGER.info("{} Using filtered attribute schema for field types: {}", logPrefix, attrs.getFieldTypes());
        } else {
            optionsSettings.remove("attributeFieldTypes");
            LOGGER.debug("{} Attributes needed but no fieldTypes specified - using full attribute schema", logPrefix);
        }
    }


}

