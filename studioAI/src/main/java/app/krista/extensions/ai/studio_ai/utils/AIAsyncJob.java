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

package app.krista.extensions.ai.studio_ai.utils;

import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import app.krista.extensions.ai.studio_ai.dto.AnalysisResponse;
import app.krista.extensions.ai.studio_ai.dto.ConversationTurn;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Represents an asynchronous job for step generation.
 * Supports both simple async jobs and bi-directional conversation tracking.
 */
public class AIAsyncJob {
    private final AsyncJobStatus status;
    private final Long updatedTimeStamp;
    private final String response;

    // Bi-directional conversation tracking fields (optional)
    private final String conversationId;
    private final String phase; // "ANALYSIS" or "GENERATION"
    private final AnalysisResponse analysisResponse;
    private final String originalQuery;
    private final String stepType;
    private final List<AIContextVariable> contextVariables;
    private final Map<String, Object> optionsSettings;
    private final List<ConversationTurn> conversationHistory;
    private final String conversationDefinition;
    private final String stepJSON;
    private final String previousStepID;

    /**
     * Constructor for simple async jobs (backward compatible).
     */
    public AIAsyncJob(AsyncJobStatus status, String response) {
        this.status = status;
        this.updatedTimeStamp = System.currentTimeMillis();
        this.response = response;
        this.conversationId = null;
        this.phase = null;
        this.analysisResponse = null;
        this.originalQuery = null;
        this.stepType = null;
        this.contextVariables = null;
        this.optionsSettings = null;
        this.conversationHistory = null;
        this.conversationDefinition = null;
        this.stepJSON = null;
        this.previousStepID = null;
    }

    /**
     * Constructor for bi-directional conversation tracking.
     */
    public AIAsyncJob(AsyncJobStatus status, String response, String conversationId, String phase,
                      AnalysisResponse analysisResponse, String originalQuery, String stepType,
                      List<AIContextVariable> contextVariables, Map<String, Object> optionsSettings,
                      List<ConversationTurn> conversationHistory, String conversationDefinition,
                      String stepJSON, String previousStepID) {
        this.status = status;
        this.updatedTimeStamp = System.currentTimeMillis();
        this.response = response;
        this.conversationId = conversationId;
        this.phase = phase;
        this.analysisResponse = analysisResponse;
        this.originalQuery = originalQuery;
        this.stepType = stepType;
        this.contextVariables = contextVariables;
        this.optionsSettings = optionsSettings;
        this.conversationHistory = conversationHistory != null ? conversationHistory : new ArrayList<>();
        this.conversationDefinition = conversationDefinition;
        this.stepJSON = stepJSON;
        this.previousStepID = previousStepID;
    }

    // Getters
    public AsyncJobStatus getStatus() {
        return status;
    }

    public String getResponse() {
        return response;
    }

    public Long getUpdatedTimeStamp() {
        return updatedTimeStamp;
    }

    public String getConversationId() {
        return conversationId;
    }

    public String getPhase() {
        return phase;
    }

    public AnalysisResponse getAnalysisResponse() {
        return analysisResponse;
    }

    public String getOriginalQuery() {
        return originalQuery;
    }

    public String getStepType() {
        return stepType;
    }

    public List<AIContextVariable> getContextVariables() {
        return contextVariables;
    }

    public Map<String, Object> getOptionsSettings() {
        return optionsSettings;
    }

    public List<ConversationTurn> getConversationHistory() {
        return conversationHistory;
    }

    public String getConversationDefinition() {
        return conversationDefinition;
    }

    public String getStepJSON() {
        return stepJSON;
    }

    public String getPreviousStepID() {
        return previousStepID;
    }

    /**
     * Checks if this job is tracking a bi-directional conversation.
     */
    public boolean isBiDirectional() {
        return conversationId != null;
    }
}
