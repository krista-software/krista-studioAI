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

package app.krista.extensions.ai.studio_ai.step_title.steps;


import app.krista.extensions.ai.studio_ai.dto.ConversationDefinition;
import app.krista.extensions.ai.studio_ai.dto.ConversationStep;
import app.krista.extensions.ai.studio_ai.service.LLMService;
import app.krista.extensions.ai.studio_ai.step_title.FieldLabelExtractor;
import app.krista.extensions.ai.studio_ai.step_title.InlineManageInfoDetector;
import app.krista.extensions.ai.studio_ai.step_title.PathDataExtractor;
import app.krista.extensions.ai.studio_ai.step_title.RoleAndUserNameExtractor;
import app.krista.extensions.ai.studio_ai.step_title.StepDescriptionContext;

import java.util.List;
import java.util.Map;

public class AskAPersonTitleGenerator extends BaseStepTitleGenerator {


    public AskAPersonTitleGenerator(ConversationStep conversationStep, ConversationDefinition conversationDefinition,
                                    Map<String, Object> options, LLMService llmService, String pathFilter) {
        super(conversationStep, conversationDefinition, options, llmService, pathFilter);
    }

    @Override
    public String generateStepTitle() {
        String titleFromLLM = getResponseFromLLM();
        String specificUser = new RoleAndUserNameExtractor(conversationStep, options).getRoleOrUser();
        if (specificUser != null && !specificUser.isBlank()) {
            return String.format("%s to %s", titleFromLLM, specificUser);
        }
        return titleFromLLM;
    }

    @Override
    protected String extractAttributes() {
        return getJsonPromptForStepsWithForm();
    }

    @Override
    public String generateStepDescription() {
        return getResponseFromLLMForDescription();
    }

    /**
     * Extracts structured description information for Ask A Person step.
     * Uses utility classes to extract fields, audience, paths, and inline manage info.
     *
     * @return Structured data string for LLM prompt
     */
    @Override
    protected String extractDescriptionInformation() {
        StringBuilder info = new StringBuilder();

        // If pathFilter is provided, only show path-specific or sidebar-specific details
        if (pathFilter != null && !pathFilter.isEmpty()) {
            // Try path first
            String pathSummary = PathDataExtractor.extractSinglePathSummary(
                    conversationStep, conversationDefinition, pathFilter, options);
            if (!pathSummary.isEmpty()) {
                info.append(pathSummary);
            } else {
                // Try sidebar
                String sidebarSummary = PathDataExtractor.extractSingleSidebarSummary(
                        conversationStep, conversationDefinition, pathFilter, options);
                if (!sidebarSummary.isEmpty()) {
                    info.append(sidebarSummary);
                } else {
                    info.append("No actions.");
                }
            }
            return info.toString();
        }

        // Full step description - extract structured data
        info.append("Step Type: Ask A Person\n");

        String title = getTitle();
        if (!title.isEmpty()) {
            info.append("Title: ").append(title).append("\n");
        }

        // Extract target audience
        String targetUser = new RoleAndUserNameExtractor(conversationStep, options).getRoleOrUser();
        if (targetUser != null && !targetUser.isBlank()) {
            info.append("Audience: ").append(targetUser).append("\n");
        }

        // Extract fields being asked
        List<String> fields = FieldLabelExtractor.extractAllFieldLabels(conversationStep);
        if (!fields.isEmpty()) {
            info.append("Asking for: ").append(String.join(", ", fields)).append("\n");
        }

        // Extract inline manage info operations
        List<String> inlineOps = InlineManageInfoDetector.detectInlineManageInfo(conversationStep);
        if (!inlineOps.isEmpty()) {
            info.append("Also performs: ").append(String.join(", ", inlineOps)).append("\n");
        }

        // Extract path information
        List<StepDescriptionContext.PathContext> paths = PathDataExtractor.extractPathContexts(
                conversationStep, conversationDefinition, null, options);
        if (!paths.isEmpty()) {
            info.append("\nUser can choose from ").append(paths.size()).append(" path(s) at runtime:\n");
            for (StepDescriptionContext.PathContext path : paths) {
                info.append("- Path '").append(path.getPathName()).append("': ");
                info.append(path.getSummary()).append("\n");
            }
        }

        // Extract sidebar information
        List<StepDescriptionContext.PathContext> sidebars = PathDataExtractor.extractSidebarContexts(
                conversationStep, conversationDefinition, null, options);
        if (!sidebars.isEmpty()) {
            info.append("\nUser can also trigger ").append(sidebars.size()).append(" sidebar(s) that can be executed repeatedly:\n");
            for (StepDescriptionContext.PathContext sidebar : sidebars) {
                info.append("- Sidebar '").append(sidebar.getPathName()).append("': ");
                info.append(sidebar.getSummary()).append("\n");
            }
        }

        return info.toString();
    }

}
