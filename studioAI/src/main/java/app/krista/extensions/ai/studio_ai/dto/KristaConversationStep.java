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
import java.util.Map;

public class KristaConversationStep {

    private final KristaId id;
    private final String title;
    private final KristaId nextStepId;
    private final KristaId type;
    private final Map<String, Object> attributes;
    private final List<Object> variables;
    private final Map<String, Object> manageInfoConfig;
    private final Map<String, Object> branchingGroups;

    public KristaConversationStep(KristaId id, String title, List<String> branch, KristaId nextStepId, KristaId type, Map<String, Object> attributes, Map<String, Object> branchingGroups, List<Object> variables, List<Object> requests, Map<String, Object> translations, Map<String, Object> manageInfoConfig) {
        this.id = id;
        this.title = title;
        this.nextStepId = nextStepId;
        this.type = type;
        this.attributes = attributes;
        this.variables = variables;
        this.manageInfoConfig = manageInfoConfig;
        this.branchingGroups = branchingGroups;
    }

    public KristaId getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public KristaId getType() {
        return type;
    }

    public Map<String, Object> getAttributes() {
        return attributes;
    }

    public List<Object> getVariables() {
        return variables;
    }

    public Map<String, Object> getManageInfoConfig() {
        return manageInfoConfig;
    }

    public KristaId getNextStepId() {
        return nextStepId;
    }

    public Map<String, Object> getBranchingGroups() {
        return branchingGroups;
    }

}
