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

import java.util.List;

/**
 * DTO for Router decision response.
 * Contains list of operations to perform based on user query.
 */
public class RouterDecision {
    
    private List<Operation> operations;

    public RouterDecision() {
    }

    public RouterDecision(List<Operation> operations) {
        this.operations = operations;
    }

    public List<Operation> getOperations() {
        return operations;
    }

    public void setOperations(List<Operation> operations) {
        this.operations = operations;
    }

    /**
     * Check if router decision includes FIELD_CONTEXT operation
     *
     * @return true if FIELD_CONTEXT operation is present
     */
    public boolean hasFieldContextOperation() {
        if (operations == null) {
            return false;
        }
        return operations.stream()
                .anyMatch(op -> "FIELD_CONTEXT".equalsIgnoreCase(op.getType()));
    }

    /**
     * Check if router decision includes AI_ASSIST operation
     *
     * @return true if AI_ASSIST operation is present
     */
    public boolean hasAIAssistOperation() {
        if (operations == null) {
            return false;
        }
        return operations.stream()
                .anyMatch(op -> "AI_ASSIST".equalsIgnoreCase(op.getType()));
    }

    @Override
    public String toString() {
        return "RouterDecision{" +
                "operations=" + operations +
                '}';
    }
}

