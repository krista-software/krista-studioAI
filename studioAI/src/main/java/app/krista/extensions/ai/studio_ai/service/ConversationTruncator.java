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

package app.krista.extensions.ai.studio_ai.service;

import app.krista.extensions.ai.studio_ai.dto.ConversationMessage;
import app.krista.extensions.ai.studio_ai.utils.TokenCounter;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/**
 * Handles conversation truncation to stay within token limits.
 * Extracted from StepJSONService to reduce file size.
 */
public class ConversationTruncator {

    private static final Logger LOGGER = LoggerFactory.getLogger(ConversationTruncator.class);

    /**
     * Truncates conversation messages if they exceed token limits using SMART TRUNCATION + COMPRESSION.
     *
     * Smart Truncation Strategy:
     * 1. COMPRESS assistant JSON responses to summaries (80-90% token savings)
     * 2. ALWAYS preserves Turn 1 (first user query + assistant response) - ensures LLM never forgets original request
     * 3. Preserves as many RECENT messages as possible (working backwards from current turn)
     * 4. Adds truncation indicator if middle messages were removed
     *
     * Example:
     * Before: [Turn 1] [Turn 2] [Turn 3] [Turn 4] [Turn 5] [Turn 6] [Turn 7] [Turn 8]
     * After:  [Turn 1] [... 5 earlier turns truncated ...] [Turn 7] [Turn 8]
     *
     * @param systemPrompt         System prompt to include in token count
     * @param conversationMessages List of conversation messages
     * @param llmType              LLM type for token counting
     * @return Truncated list of conversation messages (or original if within limit)
     */
    public static List<ConversationMessage> truncateIfNeeded(
            String systemPrompt,
            List<ConversationMessage> conversationMessages,
            String llmType) {

        // Log original conversation before compression
        LOGGER.info("=== ORIGINAL CONVERSATION (Before Compression) ===");
        logConversationMessages(conversationMessages, "ORIGINAL");

        // STEP 0: Compress assistant JSON responses to summaries (saves 80-90% tokens)
        conversationMessages = compressAssistantResponses(conversationMessages);

        // Log compressed conversation
        LOGGER.info("=== COMPRESSED CONVERSATION (After Compression) ===");
        logConversationMessages(conversationMessages, "COMPRESSED");

        // Get safe context limit (already 50% of actual limit, which leaves room for output)
        int contextLimit = TokenCounter.getContextLimit(llmType);

        LOGGER.debug("Token limit (50% of actual): {}", contextLimit);

        // Count system prompt tokens
        int systemPromptTokens = TokenCounter.estimateTokens(systemPrompt, llmType);
        LOGGER.debug("System prompt tokens: {}", systemPromptTokens);

        // Count all conversation message tokens
        int totalMessageTokens = 0;
        List<Integer> messageTokenCounts = new ArrayList<>();
        for (ConversationMessage message : conversationMessages) {
            String messageContent = message.getRole() + ": " + message.getContent();
            int tokens = TokenCounter.estimateTokens(messageContent, llmType);
            messageTokenCounts.add(tokens);
            totalMessageTokens += tokens;
        }

        int totalTokens = systemPromptTokens + totalMessageTokens;
        LOGGER.info("Total tokens - System: {}, Messages: {}, Total: {}, Limit: {}",
                systemPromptTokens, totalMessageTokens, totalTokens, contextLimit);

        // If within limit, return as-is
        if (totalTokens <= contextLimit) {
            LOGGER.debug("Conversation within token limit, no truncation needed");
            return conversationMessages;
        }

        // Need to truncate - SMART TRUNCATION: preserve Turn 1 + recent messages
        LOGGER.warn("Conversation exceeds token limit ({} > {}), using smart truncation",
                totalTokens, contextLimit);

        List<ConversationMessage> truncatedMessages = new ArrayList<>();
        int tokensUsed = 0;

        // STEP 1: ALWAYS preserve Turn 1 (first 2 messages: user query + assistant response)
        // This ensures LLM never forgets the original request
        int turn1Count = Math.min(2, conversationMessages.size());
        for (int i = 0; i < turn1Count; i++) {
            truncatedMessages.add(conversationMessages.get(i));
            tokensUsed += messageTokenCounts.get(i);
        }
        LOGGER.info("Preserved Turn 1: {} messages ({} tokens)", turn1Count, tokensUsed);

        // STEP 2: Calculate how many recent messages we can keep
        int availableTokens = contextLimit - tokensUsed;
        List<ConversationMessage> recentMessages = new ArrayList<>();
        int recentTokens = 0;

        // Count backwards from the end (most recent messages)
        for (int i = conversationMessages.size() - 1; i >= turn1Count; i--) {
            int msgTokens = messageTokenCounts.get(i);
            if (recentTokens + msgTokens <= availableTokens) {
                recentMessages.add(0, conversationMessages.get(i)); // Add at beginning to maintain order
                recentTokens += msgTokens;
            } else {
                break; // Can't fit any more messages
            }
        }

        // STEP 3: Add truncation indicator if middle messages were removed
        int middleMessagesRemoved = conversationMessages.size() - turn1Count - recentMessages.size();
        if (middleMessagesRemoved > 0) {
            String indicatorMsg = String.format("[... %d earlier turns truncated to fit token limit ...]",
                    middleMessagesRemoved);
            ConversationMessage indicator = new ConversationMessage("system", indicatorMsg);
            truncatedMessages.add(indicator);
            LOGGER.info("Added truncation indicator: {} middle messages removed", middleMessagesRemoved);
        }

        // STEP 4: Add recent messages
        truncatedMessages.addAll(recentMessages);
        tokensUsed += recentTokens;

        LOGGER.info("Smart truncation complete: Turn 1 ({} msgs) + Recent ({} msgs) = {} total messages, {} tokens",
                turn1Count, recentMessages.size(), truncatedMessages.size(), tokensUsed);
        LOGGER.info("Removed {} middle messages to fit within token limit", middleMessagesRemoved);

        // Log final conversation being sent to LLM
        LOGGER.info("=== FINAL CONVERSATION (Sent to LLM) ===");
        logConversationMessages(truncatedMessages, "FINAL");

        return truncatedMessages;
    }

    /**
     * Logs conversation messages for debugging.
     *
     * @param messages List of conversation messages
     * @param label Label for the log (e.g., "ORIGINAL", "COMPRESSED", "FINAL")
     */
    private static void logConversationMessages(List<ConversationMessage> messages, String label) {
        for (int i = 0; i < messages.size(); i++) {
            ConversationMessage msg = messages.get(i);
            String content = msg.getContent();

            // Truncate very long messages for readability
            String displayContent = content.length() > 200
                    ? content.substring(0, 200) + "... [" + (content.length() - 200) + " more chars]"
                    : content;

            LOGGER.info("[{}] Message {}: {} - {}",
                    label, i + 1, msg.getRole().toUpperCase(), displayContent);
        }
        LOGGER.info("[{}] Total messages: {}", label, messages.size());
    }

    /**
     * Compresses assistant JSON responses to save tokens (80-90% reduction).
     *
     * Compression Strategy:
     * - QUESTION status: Extract question text only (remove JSON structure)
     * - SUMMARY status: Extract confirmation message only (remove JSON structure)
     * - CONFIRMED status: Extract brief summary (remove full config)
     * - Fallback: Return original if parsing fails
     *
     * Example:
     * Before: {"status":"QUESTION","questionType":"USER","question":"Do you want to create variables?"}
     * After:  Asked: Do you want to create variables?
     *
     * Token savings: ~200-400 tokens per assistant response
     *
     * @param conversationMessages List of conversation messages to compress
     * @return List of messages with compressed assistant responses
     */
    public static List<ConversationMessage> compressAssistantResponses(List<ConversationMessage> conversationMessages) {
        List<ConversationMessage> compressedMessages = new ArrayList<>();
        int totalTokensSaved = 0;
        int assistantMessageCount = 0;

        for (ConversationMessage message : conversationMessages) {
            if (message.getRole().equals("assistant")) {
                assistantMessageCount++;
                String originalContent = message.getContent();
                String compressedContent = compressAssistantResponse(originalContent);

                // Calculate tokens saved (rough estimate: 1 token ≈ 4 chars)
                int originalTokens = originalContent.length() / 4;
                int compressedTokens = compressedContent.length() / 4;
                int tokensSaved = originalTokens - compressedTokens;
                totalTokensSaved += tokensSaved;

                compressedMessages.add(new ConversationMessage("assistant", compressedContent));

                if (tokensSaved > 0) {
                    double savingsPercent = (tokensSaved * 100.0) / originalTokens;
                    LOGGER.info("  Assistant message #{}: {} chars → {} chars (saved {} chars / ~{} tokens, {}% reduction)",
                            assistantMessageCount, originalContent.length(), compressedContent.length(),
                            originalContent.length() - compressedContent.length(), tokensSaved,
                            String.format("%.1f", savingsPercent));
                } else {
                    LOGGER.debug("  Assistant message #{}: No compression (not JSON or already compressed)",
                            assistantMessageCount);
                }
            } else {
                // Keep user and system messages as-is
                compressedMessages.add(message);
            }
        }

        if (totalTokensSaved > 0) {
            LOGGER.info("✅ Response compression complete: saved ~{} tokens across {} assistant messages",
                    totalTokensSaved, assistantMessageCount);
        } else {
            LOGGER.info("No compression applied (no assistant JSON responses found)");
        }

        return compressedMessages;
    }

    /**
     * Compresses a single assistant JSON response to a brief summary.
     * Package-visible so callers can compress a message before storing it to
     * the DataGrid, keeping storage size small from the start.
     *
     * @param jsonResponse The assistant's JSON response
     * @return Compressed summary string
     */
    public static String compressAssistantResponse(String jsonResponse) {
        try {
            // Extract Turn number prefix if present
            String turnPrefix = "";
            String jsonContent = jsonResponse;
            if (jsonResponse.startsWith("[Turn ")) {
                int endBracket = jsonResponse.indexOf("]");
                if (endBracket > 0) {
                    turnPrefix = jsonResponse.substring(0, endBracket + 2); // Include space after ]
                    jsonContent = jsonResponse.substring(endBracket + 2);
                }
            }

            // Try to parse as JSON
            JsonObject json = JsonParser.parseString(jsonContent).getAsJsonObject();
            String status = json.has("status") ? json.get("status").getAsString() : "";

            String compressed;
            switch (status) {
                case "QUESTION":
                    // Extract question text only
                    String question = json.has("question") ? json.get("question").getAsString() : "";
                    String questionType = json.has("questionType") ? json.get("questionType").getAsString() : "";

                    if (questionType.equals("SYSTEM")) {
                        String systemDataNeeded = json.has("systemDataNeeded") ? json.get("systemDataNeeded").getAsString() : "";
                        compressed = "Requested: " + systemDataNeeded;
                    } else {
                        // Truncate long questions to save tokens
                        if (question.length() > 150) {
                            question = question.substring(0, 150) + "...";
                        }
                        compressed = "Asked: " + question;
                    }
                    break;

                case "SUMMARY":
                    // Extract confirmation message — keep FULL text to preserve Variable/Constant assignments
                    // (e.g., "Rows={{rows}} (Variable, List)") which CONFIRMED needs to maintain mappings
                    String confirmationMessage = json.has("confirmationMessage")
                            ? json.get("confirmationMessage").getAsString()
                            : "";
                    compressed = "Proposed: " + confirmationMessage;
                    break;

                case "CONFIRMED":
                    // Just indicate confirmation
                    compressed = "Confirmed and generated configuration";
                    break;

                default:
                    // Unknown status, keep original
                    return jsonResponse;
            }

            return turnPrefix + compressed;

        } catch (Exception e) {
            // If parsing fails, return original (fallback for safety)
            LOGGER.debug("Failed to compress assistant response, using original: {}", e.getMessage());
            return jsonResponse;
        }
    }
}

