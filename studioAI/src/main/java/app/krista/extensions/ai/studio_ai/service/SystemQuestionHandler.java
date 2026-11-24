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
import app.krista.extensions.ai.studio_ai.dto.AnalysisResponse;
import app.krista.extensions.ai.studio_ai.dto.ConversationMessage;
import com.google.gson.Gson;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

/**
 * Handles system question loop logic during analysis phase.
 * Extracted from StepJSONService to reduce file size.
 */
public class SystemQuestionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(SystemQuestionHandler.class);
    private final Gson gson;
    private final LLMService llmService;
    private final SystemDataProvider systemDataProvider;
    private final String stepType;
    private final app.krista.ksdk.workspace.ConversationProvider conversationProvider;

    public SystemQuestionHandler(Gson gson, LLMService llmService, SystemDataProvider systemDataProvider,
                                 String stepType, app.krista.ksdk.workspace.ConversationProvider conversationProvider) {

        this.gson = gson;
        this.llmService = llmService;
        this.systemDataProvider = systemDataProvider;
        this.stepType = stepType;
        this.conversationProvider = conversationProvider;
    }

    /**
     * Handles the system question loop, processing SYSTEM questions until a final response is received.
     *
     * @param initialResponse Initial analysis response
     * @param conversationMessages Conversation messages list (will be modified)
     * @param analysisPrompt Analysis prompt for rebuilding
     * @param contextVariables Context variables
     * @param optionsSettings Options settings (will be modified with system data)
     * @param query User query
     * @param registry Registry
     * @return Final analysis response (USER/SUMMARY/CONFIRMED)
     */
    @SuppressWarnings("unchecked")
    public AnalysisResponse handleSystemQuestionLoop(
            AnalysisResponse initialResponse,
            List<ConversationMessage> conversationMessages,
            String analysisPrompt,
            String dynamicContext,
            List<app.krista.extensions.ai.studio_ai.dto.AIContextVariable> contextVariables,
            Map<String, Object> optionsSettings,
            String query,
            app.krista.ksdk.entities.Entities registry) {

        AnalysisResponse response = initialResponse;
        String lastTransaction = null; // Format: "SYSTEM:ENTITY_METADATA" or "SYSTEM:ENTITY_FULL_DEFINITION"
        String llmType = llmService.getPrimaryLLMType();

        while (AnalysisResponseHandler.isSystemQuestion(response)) {
            String currentSystemCallType = response.getSystemDataNeeded();
            String currentTransaction = "SYSTEM:" + currentSystemCallType;

            LOGGER.info("Handling SYSTEM question internally: {}, lastTransaction={}",
                    currentTransaction, lastTransaction);

            String systemData;

            // Infinite loop detection: Block consecutive duplicate SYSTEM calls
            if (currentTransaction.equals(lastTransaction)) {
                LOGGER.error("INFINITE LOOP DETECTED: Consecutive duplicate system call: {}", currentTransaction);
                systemData = "[]";
                conversationMessages.add(ConversationMessage.user("SYSTEM PROVIDED DATA: " + systemData + " [LOOP DETECTED - No data found]"));
                lastTransaction = null;
                LOGGER.debug("Skipping handleSystemQuestion - using empty data to break loop");
            } else {
                // Normal flow: Get system data
                systemData = AnalysisResponseHandler.handleSystemQuestion(response, systemDataProvider, optionsSettings, stepType, conversationProvider);
                LOGGER.info("Retrieved system data, length: {}", systemData.length());

                // Create a compact summary of system data for conversation messages
                String systemDataSummary = SystemDataSummaryBuilder.createSummary(response.getSystemDataNeeded(), systemData);
                conversationMessages.add(ConversationMessage.user("SYSTEM PROVIDED DATA: " + systemDataSummary));
                LOGGER.debug("Added SYSTEM data to conversation messages. Total messages: {}", conversationMessages.size());
            }

            // Process and merge system data into optionsSettings
            boolean dataUpdated = processSystemData(response, systemData, optionsSettings, registry);

            // Rebuild analysis prompt and dynamic context if data was updated (e.g., enriched entities)
            if (dataUpdated) {
                app.krista.extensions.ai.studio_ai.prompts.PromptBuilder updatedBuilder = rebuildAnalysisPromptBuilder(contextVariables, optionsSettings, query, registry);
                analysisPrompt = updatedBuilder.build();
                dynamicContext = updatedBuilder.getDynamicContext();
            }

            // Truncate conversation if needed before follow-up call
            String totalSystemPrompt = dynamicContext != null ? analysisPrompt + "\n" + dynamicContext : analysisPrompt;
            conversationMessages = ConversationTruncator.truncateIfNeeded(totalSystemPrompt, conversationMessages, llmType);

            // Call LLM again with updated analysis prompt and conversation
            // Tag this follow-up call as a system-question loop call for cost tracking
            LLMCostTracker.setCallType(LLMCallType.SYSTEM_QUESTION);
            LOGGER.info("Calling LLM again with {} conversation messages (including SYSTEM Q&A)", conversationMessages.size());
            String followUpResponse = llmService.getAnswerFromLLMWithConversation(analysisPrompt, dynamicContext, conversationMessages);
            LOGGER.info("Received follow-up LLM response after providing system data, length: {}", followUpResponse != null ? followUpResponse.length() : 0);
            LOGGER.info("LLM analysis response: {}", followUpResponse);

            // Add the assistant's follow-up response to conversation history
            conversationMessages.add(ConversationMessage.assistant(followUpResponse));

            // Parse the follow-up response
            try {
                response = AnalysisResponseHandler.parse(followUpResponse);
                LOGGER.info("Follow-up response status: {}", response.getStatus());
                lastTransaction = currentTransaction;
                LOGGER.debug("Updated lastTransaction after successful processing: {}", lastTransaction);
            } catch (IllegalArgumentException e) {
                LOGGER.error("Failed to parse follow-up response: {}", e.getMessage());
                throw new RuntimeException("Invalid follow-up response from LLM: " + e.getMessage(), e);
            }
        }

        LOGGER.info("Returning analysis response with status: {}", response.getStatus());
        return response;
    }

    /**
     * Processes system data and merges it into optionsSettings.
     * Returns true if data was updated (requiring prompt rebuild).
     */
    @SuppressWarnings("unchecked")
    private boolean processSystemData(AnalysisResponse response, String systemData,
                                       Map<String, Object> optionsSettings,
                                       app.krista.ksdk.entities.Entities registry) {
        boolean dataUpdated = false;

        // Handle ENTITY_METADATA
        if ("ENTITY_METADATA".equals(response.getSystemDataNeeded()) && systemData != null && !systemData.equals("[]")) {
            dataUpdated = EntityDataMerger.mergeEntityMetadata(gson, systemData, optionsSettings);
        }

        // Handle ENTITY_FULL_DEFINITION
        if ("ENTITY_FULL_DEFINITION".equals(response.getSystemDataNeeded()) && systemData != null && !systemData.equals("[]")) {
            dataUpdated = EntityDataMerger.mergeEntityFullDefinition(gson, systemData, optionsSettings, registry);
        }

        // Handle AVAILABLE_REQUESTS
        if ("AVAILABLE_REQUESTS".equals(response.getSystemDataNeeded()) && systemData != null && !systemData.equals("{}")) {
            dataUpdated = RequestDataMerger.mergeAvailableRequests(gson, systemData, optionsSettings);
        }

        // Handle REQUEST_FULL_DEFINITION
        if ("REQUEST_FULL_DEFINITION".equals(response.getSystemDataNeeded()) && systemData != null && !systemData.equals("{}")) {
            dataUpdated = RequestDataMerger.mergeRequestFullDefinitions(gson, systemData, optionsSettings);
        }

        // AVAILABLE_CONVERSATIONS: no merge needed — conversations are pre-loaded at session start

        return dataUpdated;
    }

    /**
     * Rebuilds analysis prompt builder with updated data (returns both static prompt and dynamic context).
     */
    private app.krista.extensions.ai.studio_ai.prompts.PromptBuilder rebuildAnalysisPromptBuilder(
            List<app.krista.extensions.ai.studio_ai.dto.AIContextVariable> contextVariables,
            Map<String, Object> optionsSettings, String query,
            app.krista.ksdk.entities.Entities registry) {
        LOGGER.info("Entities or requests were updated - rebuilding analysis prompt with updated data");
        try {
            app.krista.extensions.ai.studio_ai.prompts.PromptBuilder updatedPromptBuilder =
                    AnalysisPromptProviderFactory.get(stepType, contextVariables, optionsSettings, query, registry);
            LOGGER.info("Analysis prompt rebuilt with updated entities/requests");
            return updatedPromptBuilder;
        } catch (Exception e) {
            LOGGER.error("Failed to rebuild analysis prompt: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to rebuild analysis prompt", e);
        }
    }
}

