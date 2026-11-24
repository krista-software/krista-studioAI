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

package app.krista.extensions.ai.studio_ai.step_title;

import java.util.ArrayList;
import java.util.List;

/**
 * Data class to hold structured step information for generating user-friendly descriptions.
 * This class is used to extract and organize step data before sending to LLM for description generation.
 */
public class StepDescriptionContext {
    private String stepType;
    private String title;
    private String existingDescription;
    private List<String> fields;
    private String audience;
    private String message;
    private List<String> inlineManageInfoOps;
    private List<PathContext> paths;
    private List<PathContext> sidebars;
    private String extensionName;
    private String requestName;
    private String conditionType;
    private String condition;
    private String loopType;
    private String loopVariable;
    private String conversationName;
    private boolean isSeparateConversation;
    private String predictionType;
    private String predictionName;

    public StepDescriptionContext() {
        this.fields = new ArrayList<>();
        this.inlineManageInfoOps = new ArrayList<>();
        this.paths = new ArrayList<>();
        this.sidebars = new ArrayList<>();
    }

    // Getters and Setters
    public String getStepType() {
        return stepType;
    }

    public void setStepType(String stepType) {
        this.stepType = stepType;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getExistingDescription() {
        return existingDescription;
    }

    public void setExistingDescription(String existingDescription) {
        this.existingDescription = existingDescription;
    }

    public List<String> getFields() {
        return fields;
    }

    public void setFields(List<String> fields) {
        this.fields = fields;
    }

    public String getAudience() {
        return audience;
    }

    public void setAudience(String audience) {
        this.audience = audience;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public List<String> getInlineManageInfoOps() {
        return inlineManageInfoOps;
    }

    public void setInlineManageInfoOps(List<String> inlineManageInfoOps) {
        this.inlineManageInfoOps = inlineManageInfoOps;
    }

    public List<PathContext> getPaths() {
        return paths;
    }

    public void setPaths(List<PathContext> paths) {
        this.paths = paths;
    }

    public List<PathContext> getSidebars() {
        return sidebars;
    }

    public void setSidebars(List<PathContext> sidebars) {
        this.sidebars = sidebars;
    }

    public String getExtensionName() {
        return extensionName;
    }

    public void setExtensionName(String extensionName) {
        this.extensionName = extensionName;
    }

    public String getRequestName() {
        return requestName;
    }

    public void setRequestName(String requestName) {
        this.requestName = requestName;
    }

    public String getConditionType() {
        return conditionType;
    }

    public void setConditionType(String conditionType) {
        this.conditionType = conditionType;
    }

    public String getCondition() {
        return condition;
    }

    public void setCondition(String condition) {
        this.condition = condition;
    }

    public String getLoopType() {
        return loopType;
    }

    public void setLoopType(String loopType) {
        this.loopType = loopType;
    }

    public String getLoopVariable() {
        return loopVariable;
    }

    public void setLoopVariable(String loopVariable) {
        this.loopVariable = loopVariable;
    }

    public String getConversationName() {
        return conversationName;
    }

    public void setConversationName(String conversationName) {
        this.conversationName = conversationName;
    }

    public boolean isSeparateConversation() {
        return isSeparateConversation;
    }

    public void setSeparateConversation(boolean separateConversation) {
        isSeparateConversation = separateConversation;
    }

    public String getPredictionType() {
        return predictionType;
    }

    public void setPredictionType(String predictionType) {
        this.predictionType = predictionType;
    }

    public String getPredictionName() {
        return predictionName;
    }

    public void setPredictionName(String predictionName) {
        this.predictionName = predictionName;
    }

    /**
     * Nested class to hold path/sidebar context information.
     */
    public static class PathContext {
        private String pathName;
        private String summary;

        public PathContext(String pathName, String summary) {
            this.pathName = pathName;
            this.summary = summary;
        }

        public String getPathName() {
            return pathName;
        }

        public String getSummary() {
            return summary;
        }
    }
}

