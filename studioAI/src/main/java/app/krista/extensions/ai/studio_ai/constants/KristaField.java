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

package app.krista.extensions.ai.studio_ai.constants;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonProcessingException;

import java.util.List;
import java.util.Map;

@JsonIgnoreProperties(ignoreUnknown = true)
public class KristaField {
    private final String fieldType;
    private final String defaultValue;
    private final Boolean required;
    private final List<String> nlpHints;
    private final Map<String, Object> attributes;
    private final Map<String, Object> options;

    public KristaField() {
        this.fieldType = null;
        this.defaultValue = null;
        this.required = null;
        this.nlpHints = null;
        this.attributes = null;
        this.options = null;
    }

    @JsonCreator
    public KristaField(
            @JsonProperty("fieldType") String fieldType,
            @JsonProperty("defaultValue") String defaultValue,
            @JsonProperty("required") Boolean required,
            @JsonProperty("nlpHints") List<String> nlpHints,
            @JsonProperty("attributes") Map<String, Object> attributes,
            @JsonProperty("options") Map<String, Object> options
    ) {
        this.fieldType = fieldType;
        this.defaultValue = defaultValue;
        this.required = required;
        this.nlpHints = nlpHints;
        this.attributes = attributes;
        this.options = options;
    }


    @Override
    public String toString() {
        try {
            return Constants.OBJECT_MAPPER.writeValueAsString(this);
        } catch (JsonProcessingException e) {
            return "{}"; // Fallback to empty JSON in case of error
        }
    }


    public String getFieldType() {
        return fieldType;
    }

    public String getDefaultValue() {
        return defaultValue;
    }

    public Boolean getRequired() {
        return required;
    }

    public List<String> getNlpHints() {
        return nlpHints;
    }

    public Map<String, Object> getAttributes() {
        return attributes;
    }

    public Map<String, Object> getOptions() {
        return options;
    }
}
