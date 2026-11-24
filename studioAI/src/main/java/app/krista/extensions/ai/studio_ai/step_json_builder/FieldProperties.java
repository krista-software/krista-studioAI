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

package app.krista.extensions.ai.studio_ai.step_json_builder;

import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;

import java.util.List;
import java.util.Map;

/**
 * DTO class to hold optional field properties from LLM response.
 * Used to pass additional field configuration to FieldJSONBuilder.
 *
 * <p>All properties are optional - null values are ignored during field JSON generation.</p>
 */
public class FieldProperties {

    private final Object defaultValue;
    private final String defaultValueType;
    private final List<String> synonyms;
    private final String tooltip;
    private final String visualWidth;
    private final String displayLabel;
    private final Boolean allowContextLookup;
    private final Map<String, Object> attributes;
    private final transient List<AIContextVariable> contextVariables;

    private FieldProperties(Builder builder) {

        this.defaultValue = builder.defaultValue;
        this.defaultValueType = builder.defaultValueType;
        this.synonyms = builder.synonyms;
        this.tooltip = builder.tooltip;
        this.visualWidth = builder.visualWidth;
        this.displayLabel = builder.displayLabel;
        this.allowContextLookup = builder.allowContextLookup;
        this.attributes = builder.attributes;
        this.contextVariables = builder.contextVariables;
    }

    public Object getDefaultValue() {

        return defaultValue;
    }

    public String getDefaultValueType() {

        return defaultValueType;
    }

    public boolean isContextVariable() {

        return "CONTEXT_VARIABLE".equalsIgnoreCase(defaultValueType);
    }

    public List<AIContextVariable> getContextVariables() {

        return contextVariables;
    }

    public List<String> getSynonyms() {
        return synonyms;
    }

    public String getTooltip() {
        return tooltip;
    }

    public String getVisualWidth() {
        return visualWidth;
    }

    public String getDisplayLabel() {
        return displayLabel;
    }

    public Boolean getAllowContextLookup() {
        return allowContextLookup;
    }

    public Map<String, Object> getAttributes() {
        return attributes;
    }

    public boolean hasAttributes() {
        return attributes != null && !attributes.isEmpty();
    }

    public boolean hasAnyProperty() {

        return defaultValue != null || defaultValueType != null || synonyms != null || tooltip != null
                || visualWidth != null || displayLabel != null || allowContextLookup != null || hasAttributes();
    }

    /**
     * Creates a FieldProperties with only defaultValue (backward compatibility).
     */
    public static FieldProperties withDefaultValue(Object defaultValue) {
        return new Builder().defaultValue(defaultValue).build();
    }

    /**
     * Creates an empty FieldProperties (no optional properties set).
     */
    public static FieldProperties empty() {
        return new Builder().build();
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {

        private Object defaultValue;
        private String defaultValueType;
        private List<String> synonyms;
        private String tooltip;
        private String visualWidth;
        private String displayLabel;
        private Boolean allowContextLookup;
        private Map<String, Object> attributes;
        private List<AIContextVariable> contextVariables;

        public Builder defaultValue(Object defaultValue) {

            this.defaultValue = defaultValue;
            return this;
        }

        public Builder defaultValueType(Object defaultValueType) {

            if (defaultValueType instanceof String s) {

                this.defaultValueType = s;
            }
            return this;
        }

        public Builder contextVariables(List<AIContextVariable> contextVariables) {

            this.contextVariables = contextVariables;
            return this;
        }

        @SuppressWarnings("unchecked")
        public Builder synonyms(Object synonyms) {
            if (synonyms instanceof List) {
                this.synonyms = (List<String>) synonyms;
            }
            return this;
        }

        public Builder tooltip(String tooltip) {
            this.tooltip = tooltip;
            return this;
        }

        public Builder visualWidth(String visualWidth) {
            // Validate visual width values
            if (visualWidth != null && isValidVisualWidth(visualWidth)) {
                this.visualWidth = visualWidth.toUpperCase();
            }
            return this;
        }

        public Builder displayLabel(String displayLabel) {
            this.displayLabel = displayLabel;
            return this;
        }

        public Builder allowContextLookup(Object allowContextLookup) {
            if (allowContextLookup instanceof Boolean) {
                this.allowContextLookup = (Boolean) allowContextLookup;
            } else if (allowContextLookup instanceof String) {
                this.allowContextLookup = Boolean.parseBoolean((String) allowContextLookup);
            }
            return this;
        }

        public Builder attributes(Map<String, Object> attributes) {
            this.attributes = attributes;
            return this;
        }

        private boolean isValidVisualWidth(String width) {
            String upper = width.toUpperCase();
            return "S".equals(upper) || "M".equals(upper) || "L".equals(upper) || "XL".equals(upper);
        }

        public FieldProperties build() {
            return new FieldProperties(this);
        }
    }
}

