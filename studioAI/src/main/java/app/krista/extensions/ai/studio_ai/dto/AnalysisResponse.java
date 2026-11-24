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

package app.krista.extensions.ai.studio_ai.dto;

import com.google.gson.annotations.SerializedName;
import java.util.List;

/**
 * Response from the analysis phase (Phase 1).
 * Can be one of three types: QUESTION (USER), QUESTION (SYSTEM), or SUMMARY.
 */
public class AnalysisResponse {
    
    @SerializedName("status")
    private String status; // "QUESTION" or "SUMMARY"
    
    @SerializedName("questionType")
    private String questionType; // "USER" or "SYSTEM" (only when status is QUESTION)
    
    @SerializedName("question")
    private String question; // Question to ask user (only when questionType is USER)
    
    @SerializedName("systemDataNeeded")
    private String systemDataNeeded; // Type of system data needed (e.g., "ENTITY_METADATA")
    
    @SerializedName("possibleNames")
    private String[] possibleNames; // Possible entity names for fuzzy search
    
    @SerializedName("context")
    private String context; // Context for system data request

    // Fields for ENTITY_FULL_DEFINITION request (supports multiple entities)
    @SerializedName("entities")
    private List<EntityIdentifier> entities; // List of entities to enrich (each contains only entityId)

    @SerializedName("requestId")
    private String requestId;

    @SerializedName("confirmationMessage")
    private String confirmationMessage; // Message to show user for confirmation
    
    @SerializedName("inlineManageInfo")
    private InlineManageInfoConfig inlineManageInfo; // Inline ManageInfo configuration
    
    @SerializedName("mainStep")
    private MainStepConfig mainStep; // Main step configuration

    // Getters and Setters
    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getQuestionType() {
        return questionType;
    }

    public void setQuestionType(String questionType) {
        this.questionType = questionType;
    }

    public String getQuestion() {
        return question;
    }

    public void setQuestion(String question) {
        this.question = question;
    }

    public String getSystemDataNeeded() {
        return systemDataNeeded;
    }

    public void setSystemDataNeeded(String systemDataNeeded) {
        this.systemDataNeeded = systemDataNeeded;
    }

    public String[] getPossibleNames() {
        return possibleNames;
    }

    public void setPossibleNames(String[] possibleNames) {
        this.possibleNames = possibleNames;
    }

    public String getContext() {
        return context;
    }

    public void setContext(String context) {
        this.context = context;
    }

    public List<EntityIdentifier> getEntities() {
        return entities;
    }

    public void setEntities(List<EntityIdentifier> entities) {
        this.entities = entities;
    }

    public String getRequestId() {
        return requestId;
    }

    public void setRequestId(String requestId) {
        this.requestId = requestId;
    }

    public String getConfirmationMessage() {
        return confirmationMessage;
    }

    public void setConfirmationMessage(String confirmationMessage) {
        this.confirmationMessage = confirmationMessage;
    }

    public InlineManageInfoConfig getInlineManageInfo() {
        return inlineManageInfo;
    }

    public void setInlineManageInfo(InlineManageInfoConfig inlineManageInfo) {
        this.inlineManageInfo = inlineManageInfo;
    }

    public MainStepConfig getMainStep() {
        return mainStep;
    }

    public void setMainStep(MainStepConfig mainStep) {
        this.mainStep = mainStep;
    }
}

