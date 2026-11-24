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

package app.krista.extensions.ai.studio_ai.step_title;

import app.krista.extensions.ai.studio_ai.constants.Constants;
import app.krista.extensions.ai.studio_ai.dto.ConversationStep;
import app.krista.extensions.ai.studio_ai.utils.InfoItemProcessor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Utility class to detect and extract inline manage info operations from conversation steps.
 * Supports 5 step types: Ask A Person, Inform A Person, Loop, Make A Decision, Ask A System.
 */
public class InlineManageInfoDetector {

    private static final Logger LOGGER = LoggerFactory.getLogger(InlineManageInfoDetector.class);

    /**
     * Detects inline manage info operations in the given conversation step.
     * Checks both manageInfoConfig.preProcessingItems (for inline manage info)
     * and attributes.infoItems (for Manage Information steps).
     *
     * @param conversationStep The conversation step to analyze
     * @return List of user-friendly operation descriptions (e.g., "Creates: name", "Updates: age")
     */
    @SuppressWarnings("unchecked")
    public static List<String> detectInlineManageInfo(ConversationStep conversationStep) {
        List<String> operations = new ArrayList<>();

        if (conversationStep == null) {
            LOGGER.debug("ConversationStep is null");
            return operations;
        }

        LOGGER.debug("=== INLINE MANAGE INFO DETECTOR ===");
        LOGGER.debug("Step type: {}", conversationStep.getType());
        LOGGER.debug("Step title: {}", conversationStep.getTitle());

        // First check manageInfoConfig.preProcessingItems (for inline manage info in Ask A Person, Inform A Person, etc.)
        Map<String, Object> manageInfoConfig = conversationStep.getManageInfoConfig();
        if (manageInfoConfig != null) {
            LOGGER.debug("Found manageInfoConfig with keys: {}", manageInfoConfig.keySet());

            List<Map<String, Object>> preProcessingItems = (List<Map<String, Object>>) manageInfoConfig.get("preProcessingItems");
            if (preProcessingItems != null && !preProcessingItems.isEmpty()) {
                LOGGER.debug("Found {} preProcessingItems", preProcessingItems.size());
                extractOperations(preProcessingItems, operations);
            } else {
                LOGGER.debug("No preProcessingItems found in manageInfoConfig");
            }
        } else {
            LOGGER.debug("No manageInfoConfig found");
        }

        // Also check attributes.infoItems (for Manage Information steps)
        if (conversationStep.getAttributes() != null) {
            Map<String, Object> attributes = conversationStep.getAttributes();
            if (attributes.containsKey(Constants.INFO_ITEMS)) {
                List<Map<String, Object>> infoItems = (List<Map<String, Object>>) attributes.get(Constants.INFO_ITEMS);
                if (infoItems != null && !infoItems.isEmpty()) {
                    LOGGER.debug("Found {} infoItems in attributes", infoItems.size());
                    extractOperations(infoItems, operations);
                }
            }
        }

        LOGGER.debug("Total operations detected: {}", operations.size());
        LOGGER.debug("Operations: {}", operations);
        LOGGER.debug("=== END INLINE MANAGE INFO DETECTOR ===");

        return operations;
    }

    /**
     * Extracts operations from a list of infoItems.
     *
     * @param infoItems List of infoItems to process
     * @param operations List to add extracted operations to
     */
    private static void extractOperations(List<Map<String, Object>> infoItems, List<String> operations) {
        for (Map<String, Object> infoItem : infoItems) {
            try {
                InfoItemProcessor.processInfoItem(infoItem, processedField -> {
                    String operationType = processedField.getOperationType();
                    String fieldName = processedField.getFieldName();

                    if (operationType != null && fieldName != null) {
                        // Format: "Creates: fieldName" or "Updates: fieldName" or "Deletes: fieldName"
                        String operation = operationType + ": " + fieldName;
                        operations.add(operation);
                        LOGGER.debug("Extracted operation: {}", operation);
                    }
                });
            } catch (Exception e) {
                LOGGER.warn("Failed to process inline manage info item: {}", e.getMessage());
            }
        }
    }

    /**
     * Checks if the given step type supports inline manage info.
     * 7 step types support inline manage info:
     * - Ask A Person (CST_1040)
     * - Inform A Person (CST_1030)
     * - Loop (CST_1100)
     * - Make A Decision (CST_1070)
     * - Ask A System (CST_1050)
     * - Call Another Conversation (CST_1075)
     * - Ask Krista AI (CST_1120)
     *
     * Note: CST_1075 and CST_1120 don't have step builders (no step generation support),
     * but they DO support inline manage info for description generation purposes.
     *
     * @param stepType The step type to check
     * @return true if the step type supports inline manage info, false otherwise
     */
    public static boolean supportsInlineManageInfo(String stepType) {
        if (stepType == null) {
            return false;
        }

        return stepType.equals("CST_1040") || // Ask A Person
                stepType.equals("CST_1030") || // Inform A Person
                stepType.equals("CST_1100") || // Loop
                stepType.equals("CST_1070") || // Make A Decision
                stepType.equals("CST_1050") || // Ask A System
                stepType.equals("CST_1075") || // Call Another Conversation
                stepType.equals("CST_1120");   // Ask Krista AI
    }
}

