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
import java.util.Map;

/**
 * Configuration for inline ManageInfo step.
 * Used when a variable needs to be created/updated before the main step.
 */
public class InlineManageInfoConfig {

    @SerializedName("needed")
    private boolean needed; // Whether inline ManageInfo is needed

    @SerializedName("query")
    private String query; // Query for the inline ManageInfo step

    @SerializedName("operationType")
    private String operationType; // "FIELD_CONTEXT" or "AI_ASSIST"

    @SerializedName("estimatedConfig")
    private Map<String, Object> estimatedConfig; // Estimated configuration for the inline step

    @SerializedName("attributes")
    private AttributesConfig attributes; // Field types used in CREATE operations (filters Phase 2 attribute schema)

    // Getters and Setters
    public boolean isNeeded() {
        return needed;
    }

    public void setNeeded(boolean needed) {
        this.needed = needed;
    }

    public String getQuery() {
        return query;
    }

    public void setQuery(String query) {
        this.query = query;
    }

    public String getOperationType() {
        return operationType;
    }

    public void setOperationType(String operationType) {
        this.operationType = operationType;
    }

    public Map<String, Object> getEstimatedConfig() {
        return estimatedConfig;
    }

    public void setEstimatedConfig(Map<String, Object> estimatedConfig) {
        this.estimatedConfig = estimatedConfig;
    }

    public AttributesConfig getAttributes() {
        return attributes;
    }

    public void setAttributes(AttributesConfig attributes) {
        this.attributes = attributes;
    }
}

