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

public final class ConversationDefinition {

    public static final class GenerationMeta {

        private final KristaId generatedBy;
        private final String generatedByArticleId;
        private final KristaId createdBy;
        private final String creatorName;
        private final long creationTimestamp;
        private final KristaId updatedBy;
        private final String updaterName;
        private final String generatedFromChannel;
        private final KristaId prevConversationId;
        private final String creationLanguage;

        public GenerationMeta(KristaId generatedBy,
                              String generatedByArticleId,
                              KristaId createdBy,
                              String creatorName,
                              long creationTimestamp,
                              KristaId updatedBy,
                              String updaterName,
                              long updationTimestamp,
                              String generatedFromChannel,
                              KristaId prevConversationId,
                              String creationLanguage) {
            this.generatedBy = generatedBy;
            this.generatedByArticleId = generatedByArticleId;
            this.createdBy = createdBy;
            this.creatorName = creatorName;
            this.creationTimestamp = creationTimestamp;
            this.updatedBy = updatedBy;
            this.updaterName = updaterName;
            this.generatedFromChannel = generatedFromChannel;
            this.prevConversationId = prevConversationId;
            this.creationLanguage = creationLanguage;
        }

        public KristaId getGeneratedBy() {
            return generatedBy;
        }

        public KristaId getCreatedBy() {
            return createdBy;
        }

        public String getCreatorName() {
            return creatorName;
        }

        public long getCreationTimestamp() {
            return creationTimestamp;
        }

        public KristaId getUpdatedBy() {
            return updatedBy;
        }

        public String getUpdaterName() {
            return updaterName;
        }

        public String getGeneratedFromChannel() {
            return generatedFromChannel;
        }

        public KristaId getPrevConversationId() {
            return prevConversationId;
        }

        public String getGeneratedByArticleId() {
            return generatedByArticleId;
        }

        public String getCreationLanguage() {
            return creationLanguage;
        }

    }

    private final KristaId id;
    private final GenerationMeta generationMeta;
    private final String title;
    private final String description;
    private final KristaId beforeStepId;
    private final KristaId mainStepId;
    private final KristaId errorStepId;
    private final KristaId afterStepId;
    private final List<KristaConversationStep> steps;
    private final List<String> approvedLanguages; // TODO should be a HashSet rather than a list


    public ConversationDefinition(KristaId id,
                                  GenerationMeta generationMeta,
                                  String title,
                                  String description,
                                  KristaId beforeStepId,
                                  KristaId mainStepId,
                                  KristaId errorStepId,
                                  KristaId afterStepId,
                                  List<KristaConversationStep> steps,
                                  List<String> approvedLanguages) {
        this.id = id;
        this.generationMeta = generationMeta;
        this.title = title;
        this.description = description;
        this.beforeStepId = beforeStepId;
        this.mainStepId = mainStepId;
        this.errorStepId = errorStepId;
        this.afterStepId = afterStepId;
        this.steps = steps;
        this.approvedLanguages = approvedLanguages;
    }

    public KristaId getId() {
        return id;
    }

    public GenerationMeta getGenerationMeta() {
        return generationMeta;
    }

    public String getTitle() {
        return title;
    }

    public List<KristaConversationStep> getSteps() {
        return steps;
    }
}
