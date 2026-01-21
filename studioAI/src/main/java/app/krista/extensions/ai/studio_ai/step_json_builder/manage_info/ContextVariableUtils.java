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

package app.krista.extensions.ai.studio_ai.step_json_builder.manage_info;

import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * Utility class for context variable path operations.
 * Handles finding context variables by path and detecting entity subfields.
 */
public class ContextVariableUtils {
    private static final Logger LOGGER = LoggerFactory.getLogger(ContextVariableUtils.class);

    private ContextVariableUtils() {
        // Utility class - prevent instantiation
    }

    /**
     * Finds a context variable by its path (e.g., "studentDetails.student").
     * Navigates through nested subAIContextVariables.
     *
     * @param path             The full path to the variable
     * @param contextVariables List of context variables to search
     * @return The AIContextVariable if found, null otherwise
     */
    public static AIContextVariable findContextVariableByPath(String path, List<AIContextVariable> contextVariables) {
        if (contextVariables == null || path == null) {
            return null;
        }

        String[] segments = path.split("\\.");
        AIContextVariable current = null;

        for (AIContextVariable var : contextVariables) {
            if (var != null && var.getName() != null && var.getName().equalsIgnoreCase(segments[0])) {
                current = var;
                break;
            }
        }

        if (current == null || segments.length == 1) {
            return current;
        }

        // Navigate through nested subfields
        for (int i = 1; i < segments.length; i++) {
            List<AIContextVariable> subVars = current.getSubAIContextVariables();
            if (subVars == null) {
                return null;
            }

            AIContextVariable found = null;
            for (AIContextVariable subVar : subVars) {
                if (subVar != null && subVar.getName() != null && subVar.getName().equalsIgnoreCase(segments[i])) {
                    found = subVar;
                    break;
                }
            }

            if (found == null) {
                return null;
            }
            current = found;
        }

        return current;
    }

    /**
     * Finds a direct subfield by name in a parent context variable.
     * This is a simple, non-recursive search for immediate children only.
     *
     * @param parent    The parent context variable
     * @param fieldName The name of the subfield to find
     * @return The subfield if found, null otherwise
     */
    public static AIContextVariable findSubfield(AIContextVariable parent, String fieldName) {
        if (parent == null || fieldName == null) {
            return null;
        }

        List<AIContextVariable> subVars = parent.getSubAIContextVariables();
        if (subVars == null || subVars.isEmpty()) {
            return null;
        }

        for (AIContextVariable subVar : subVars) {
            if (subVar != null && subVar.getName() != null && fieldName.equalsIgnoreCase(subVar.getName())) {
                return subVar;
            }
        }

        return null;
    }

    /**
     * Auto-detects if a field name is actually a subfield of an Entity or MultiField.
     * For example, if LLM returns "Hobies" but it's actually "StudentEntity.Hobies",
     * this method will detect and return the full path.
     * <p>
     * This is useful as a fallback when the LLM doesn't return the full path.
     *
     * @param fieldName        The field name to search for (e.g., "Hobies")
     * @param contextVariables List of context variables
     * @return The full path if found as subfield (e.g., "StudentEntity.Hobies"), null otherwise
     */
    public static String detectSubfieldFullPath(String fieldName, List<AIContextVariable> contextVariables) {
        if (fieldName == null || contextVariables == null) {
            return null;
        }

        // First check if it exists as a top-level variable
        for (AIContextVariable var : contextVariables) {
            if (fieldName.equalsIgnoreCase(var.getName())) {
                // Found as top-level variable, no need to search in nested structures
                return null;
            }
        }

        // Not found as top-level, search in Entity/MultiField subfields
        for (AIContextVariable var : contextVariables) {
            String parentType = var.getFieldType();
            if ("EntityReference".equalsIgnoreCase(parentType) ||
                    "Entity".equalsIgnoreCase(parentType) ||
                    "MultiField".equalsIgnoreCase(parentType)) {

                // This is a complex type, check its subfields
                AIContextVariable subField = findSubfield(var, fieldName);
                if (subField != null) {
                    // Found as subfield of this parent
                    String fullPath = var.getName() + "." + fieldName;
                    LOGGER.info("Auto-detected '{}' as subfield of '{}' (type: {}) → full path: '{}'",
                            fieldName, var.getName(), parentType, fullPath);
                    return fullPath;
                }
            }
        }

        // Not found in any complex type
        return null;
    }
}

