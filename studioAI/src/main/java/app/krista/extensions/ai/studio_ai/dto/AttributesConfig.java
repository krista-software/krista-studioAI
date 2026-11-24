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
 * Attributes configuration returned by Phase 1 analysis.
 * Tells Phase 2 which field types are used in CREATE operations so only
 * the relevant portion of the field attribute schema is injected into the prompt.
 */
public class AttributesConfig {

    @SerializedName("isNeeded")
    private boolean isNeeded;

    @SerializedName("fieldTypes")
    private List<String> fieldTypes;

    public boolean isNeeded() {
        return isNeeded;
    }

    public void setNeeded(boolean isNeeded) {
        this.isNeeded = isNeeded;
    }

    public List<String> getFieldTypes() {
        return fieldTypes;
    }

    public void setFieldTypes(List<String> fieldTypes) {
        this.fieldTypes = fieldTypes;
    }
}
