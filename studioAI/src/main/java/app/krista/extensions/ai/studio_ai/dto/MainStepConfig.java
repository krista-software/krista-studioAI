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

/**
 * Configuration for the main step.
 * Contains the step name, query, operation type, and attributes.
 */
public class MainStepConfig {

    @SerializedName("stepName")
    private String stepName; // Name of the step (e.g., "Ask A Person")

    @SerializedName("query")
    private String query; // Query for the main step

    @SerializedName("operationType")
    private String operationType; // Operation type: null/absent = request call, "entityCreate", "entitySearch"

    @SerializedName("attributes")
    private AttributesConfig attributes; // Field types used in CREATE operations (filters Phase 2 attribute schema)

    // Getters and Setters
    public String getStepName() {
        return stepName;
    }

    public void setStepName(String stepName) {
        this.stepName = stepName;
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

    public AttributesConfig getAttributes() {
        return attributes;
    }

    public void setAttributes(AttributesConfig attributes) {
        this.attributes = attributes;
    }
}

