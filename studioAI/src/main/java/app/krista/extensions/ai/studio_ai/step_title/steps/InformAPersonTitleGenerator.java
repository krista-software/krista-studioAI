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
import app.krista.extensions.ai.studio_ai.step_title.RoleAndUserNameExtractor;

import java.util.List;
import java.util.Map;

public class InformAPersonTitleGenerator extends BaseStepTitleGenerator {


    public InformAPersonTitleGenerator(ConversationStep conversationStep, ConversationDefinition conversationDefinition, Map<String, Object> options, LLMService llmService, String pathFilter) {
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
    public String extractAttributes() {
        return getJsonPromptForStepsWithForm();
    }

    @Override
    public String generateStepDescription() {
        return getResponseFromLLMForDescription();
    }

    /**
     * Extracts structured description information for Inform A Person step.
     * Uses utility classes to extract fields, audience, message, and inline manage info.
     *
     * @return Structured data string for LLM prompt
     */
    @Override
    protected String extractDescriptionInformation() {
        StringBuilder info = new StringBuilder();
        info.append("Step Type: Inform A Person\n");

        String title = getTitle();
        if (!title.isEmpty()) {
            info.append("Title: ").append(title).append("\n");
        }

        // Extract target audience
        String targetUser = new RoleAndUserNameExtractor(conversationStep, options).getRoleOrUser();
        if (targetUser != null && !targetUser.isBlank()) {
            info.append("Audience: ").append(targetUser).append("\n");
        }

        // Extract fields being shown
        List<String> fields = FieldLabelExtractor.extractAllFieldLabels(conversationStep);
        if (!fields.isEmpty()) {
            info.append("Showing fields: ").append(String.join(", ", fields)).append("\n");
        }

        // Extract message
        String message = extractMessage();
        if (!message.isEmpty()) {
            info.append("Message: ").append(message).append("\n");
        }

        // Extract inline manage info operations
        List<String> inlineOps = InlineManageInfoDetector.detectInlineManageInfo(conversationStep);
        if (!inlineOps.isEmpty()) {
            info.append("Also performs: ").append(String.join(", ", inlineOps)).append("\n");
        }

        return info.toString();
    }

    /**
     * Extracts message from messageTemplate attribute.
     *
     * @return Message text (cleaned of HTML tags)
     */
    @SuppressWarnings("unchecked")
    private String extractMessage() {
        if (!hasAttribute("messageTemplate")) {
            return "";
        }

        Map<String, Object> messageTemplate = getAttributeValue("messageTemplate");
        if (messageTemplate == null || !messageTemplate.containsKey("message")) {
            return "";
        }

        String message = extractStringFromObject(messageTemplate.get("message"));
        if (message == null || message.trim().isEmpty()) {
            return "";
        }

        // Clean HTML tags
        return message.replaceAll("<[^>]*>", "").trim();
    }

}
