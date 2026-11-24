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

import app.krista.extensions.ai.studio_ai.constants.Constants;
import app.krista.extensions.ai.studio_ai.cost.LLMCallRecord;
import app.krista.extensions.ai.studio_ai.cost.LLMCallType;
import app.krista.extensions.ai.studio_ai.cost.LLMCostTracker;
import app.krista.extensions.ai.studio_ai.dto.ConversationMessage;
import app.krista.extensions.ai.studio_ai.utils.ImageUtils;
import app.krista.extensions.ai.studio_ai.utils.LLMRetryHelper;
import app.krista.extensions.ai.studio_ai.utils.LLMValidationUtils;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import okhttp3.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import static app.krista.extensions.ai.studio_ai.service.LlmConstants.*;

/**
 * Service class for interacting with the Claude (Anthropic) API.
 * Provides methods for text-based queries and multi-modal queries with images.
 * Supports customizable parameters like temperature, top_k, and max_tokens.
 */
public class ClaudeService {

    public static final Logger LOGGER = LoggerFactory.getLogger(ClaudeService.class);

    /**
     * ThreadLocal to store current query context for token usage logging.
     * This avoids changing method signatures while providing query context in logs.
     */
    private static final ThreadLocal<String> CURRENT_QUERY_CONTEXT = new ThreadLocal<>();

    /**
     * ThreadLocal to capture the wall-clock start time immediately before an HTTP call is
     * dispatched to the Claude API.  Read by {@link #logTokenUsage} to compute call duration
     * without altering any method signatures.
     */
    private static final ThreadLocal<Long> CALL_START_MS = new ThreadLocal<>();

    private static final int MAX_QUERY_LOG_LENGTH = 60;

    /**
     * Anthropic API version header value
     */
    private static final String ANTHROPIC_VERSION = "2023-06-01";

    /**
     * Anthropic beta features header value for PDF support and prompt caching.
     * prompt-caching-2024-07-31 enables explicit cache_control blocks on system prompts.
     */
    private static final String ANTHROPIC_BETA = "pdfs-2024-09-25,prompt-caching-2024-07-31";

    /**
     * Shared HTTP client for connection pooling and resource efficiency
     */
    private static final OkHttpClient HTTP_CLIENT = new OkHttpClient.Builder()
            .connectTimeout(DEFAULT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(DEFAULT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(DEFAULT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .build();

    /**
     * The API key for authenticating with Claude API
     */
    private final String apiKey;

    /**
     * Constructor that accepts an API key directly.
     * Used in both production and testing.
     *
     * @param apiKey the Claude API key
     * @throws IllegalStateException if API key is null or empty
     */
    public ClaudeService(String apiKey) {
        validateConfiguration(apiKey);
        this.apiKey = apiKey.trim();
    }

    /**
     * Validates that required configuration is present.
     * Ensures the API key is not null or empty.
     *
     * @param apiKey the Claude API key to validate
     * @throws IllegalStateException if API key is null or empty
     */
    private void validateConfiguration(String apiKey) {
        LLMValidationUtils.validateApiKey(apiKey, "Claude");
    }


    /**
     * Sends a query to Claude with default settings (ASK_LLM request).
     * Uses default temperature, top_p, top_k, and max_tokens from LlmConstants.
     *
     * @param userPrompt   the user's question or query
     * @param systemPrompt the system context or instructions
     * @return the LLM's response as a string
     * @throws RuntimeException if the API call fails
     */
    public String getAnswerFromClaude(String userPrompt, String systemPrompt) {
        return getAnswerFromClaude(userPrompt, systemPrompt, null, null, null);
    }

    /**
     * Sends a query to Claude with custom settings (ASK_LLM_2 request).
     * Allows control over temperature, top_p, top_k, and max_tokens.
     * If any parameter is null, uses the default value from LlmConstants.
     *
     * @param userPrompt   the user's question or query
     * @param systemPrompt the system context or instructions
     * @param temperature  controls randomness (0.0 = deterministic, 1.0 = creative), null uses default
     * @param topK         limits vocabulary selection to top K tokens, null uses default
     * @param maxTokens    maximum tokens in response, null uses default
     * @return the LLM's response as a string
     * @throws RuntimeException if the API call fails
     */
    public String getAnswerFromClaude(String userPrompt, String systemPrompt, Double temperature, Double topK, Integer maxTokens) {
        setQueryContext(userPrompt);
        try {
            // Use provided values or defaults
            Double finalTemperature = temperature != null ? temperature : LlmConstants.temperature;
            Double finalTopK = topK != null ? topK : LlmConstants.top_k;
            Integer finalMaxTokens = maxTokens != null ? maxTokens : DEFAULT_MAX_TOKENS;

            String requestBody = createCustomSettingsRequestBody(userPrompt, systemPrompt, finalTemperature, finalTopK, finalMaxTokens);
            Request request = buildRequest(requestBody);

            String llmResponse = LLMRetryHelper.executeWithRetry(() -> {
                CALL_START_MS.set(System.currentTimeMillis());
                LLMCostTracker.markCallStart();
                // Recorded before the call so a rejected request is still attributable
                LLMCostTracker.recordAttempt("CLAUDE", DEFAULT_MODEL);
                try (Response response = HTTP_CLIENT.newCall(request).execute()) {
                    return handleResponse(response);
                }
            }, "getAnswerFromClaude");

            if (llmResponse.trim().isEmpty()) {
                throw new RuntimeException("Claude API returned empty response. Please check your API key and try again.");
            }

            return llmResponse;
        } catch (IOException cause) {
            LOGGER.error("Claude API request failed", cause);
            throw new RuntimeException("Claude API call failed: " + cause.getMessage());
        } finally {
            clearQueryContext();
        }
    }

    /**
     * Sends a multi-turn conversation to Claude with custom settings.
     * Uses the native conversation format that Claude API expects.
     *
     * @param systemPrompt the system context or instructions
     * @param messages     list of conversation messages (user and assistant exchanges)
     * @param temperature  controls randomness (0.0 = deterministic, 1.0 = creative), null uses default
     * @param topK         limits vocabulary selection to top K tokens, null uses default
     * @param maxTokens    maximum tokens in response, null uses default
     * @return the LLM's response as a string
     * @throws RuntimeException if the API call fails
     */
    public String getAnswerFromClaudeWithConversation(String systemPrompt, List<ConversationMessage> messages,
                                                      Double temperature, Double topK, Integer maxTokens) {
        return getAnswerFromClaudeWithConversation(systemPrompt, null, messages, temperature, topK, maxTokens);
    }

    public String getAnswerFromClaudeWithConversation(String systemPrompt, String dynamicContext,
                                                      List<ConversationMessage> messages,
                                                      Double temperature, Double topK, Integer maxTokens) {
        try {
            // Use provided values or defaults
            Double finalTemperature = temperature != null ? temperature : LlmConstants.temperature;
            Double finalTopK = topK != null ? topK : LlmConstants.top_k;
            Integer finalMaxTokens = maxTokens != null ? maxTokens : DEFAULT_MAX_TOKENS;

            String requestBody = createConversationRequestBody(systemPrompt, dynamicContext, messages, finalTemperature, finalTopK, finalMaxTokens);
            Request request = buildRequest(requestBody);

            LOGGER.debug("Sending {} messages to Claude", messages != null ? messages.size() : 0);

            String llmResponse = LLMRetryHelper.executeWithRetry(() -> {
                CALL_START_MS.set(System.currentTimeMillis());
                LLMCostTracker.markCallStart();
                // Recorded before the call so a rejected request is still attributable
                LLMCostTracker.recordAttempt("CLAUDE", DEFAULT_MODEL);
                try (Response response = HTTP_CLIENT.newCall(request).execute()) {
                    return handleResponse(response);
                }
            }, "getAnswerFromClaudeWithConversation");

            if (llmResponse.trim().isEmpty()) {
                throw new RuntimeException("Claude API returned empty response. Please check your API key and try again.");
            }

            return llmResponse;
        } catch (IOException cause) {
            LOGGER.error("Claude API request failed", cause);
            throw new RuntimeException("Claude API call failed: " + cause.getMessage());
        } finally {
            clearQueryContext();
        }
    }

    /**
     * Sends a multi-modal query to Claude with both images and text context.
     * Requires Claude 3 or compatible model that supports vision capabilities.
     *
     * @param base64Images list of maps containing base64-encoded images with metadata
     *                     Each map should have "File Name" and "Base 64 Encoded Image String" keys
     * @param context      list of context strings to provide background information
     * @param question     the question to ask about the images
     * @param temperature  controls randomness (0.0 = deterministic, 1.0 = creative), null uses default
     * @param topP         nucleus sampling parameter, null uses default
     * @param topK         limits vocabulary selection to top K tokens, null uses default
     * @param maxTokens    maximum tokens in response
     * @return the LLM's response as a string
     * @throws RuntimeException if the API call fails
     */
    public String getAnswerFromImages(List<Map<String, String>> base64Images, List<String> context, String question, Double temperature, Double topP, Double topK, Integer maxTokens) {

        // Convert List<Map<String, String>> to List<Map<String, Object>> for compatibility
        @SuppressWarnings("unchecked") List<Map<String, Object>> imageList = (List<Map<String, Object>>) (List<?>) base64Images;

        // Use provided values or defaults
        Double finalTemperature = temperature != null ? temperature : LlmConstants.temperature;
        Double finalTopK = topK != null ? topK : LlmConstants.top_k;
        Double finalMaxTokens = maxTokens != null ? maxTokens.doubleValue() : (double) DEFAULT_MAX_TOKENS;

        // Combine context and question
        String contextString = context != null && !context.isEmpty() ? String.join("\n", context) : "";
        String fullQuery = question != null ? question : "Analyze these images";

        // Call the existing queryWithImages method
        return queryWithImages(imageList, fullQuery, contextString, finalTemperature, finalTopK, finalMaxTokens);
    }


    /**
     * Handles the HTTP response from Claude API.
     * Extracts the response text on success or throws appropriate exceptions on failure.
     *
     * @param response the HTTP response from Claude API
     * @return the extracted response text
     * @throws IOException if the request fails or returns an error status code
     */
    private String handleResponse(Response response) throws IOException {
        if (response.isSuccessful() && response.body() != null) {
            String responseBody = response.body().string();
            return extractResponseText(responseBody);
        } else {
            LOGGER.error("Request failed: Status Code {}", response.code());
            ResponseBody responseBody = response.body();
            String errorBody = responseBody != null ? responseBody.string() : "No response body";
            switch (response.code()) {
                case 400:
                    String specificError = parseClaudeError(errorBody);
                    LOGGER.error("errorBody:{} ", errorBody);
                    LOGGER.error("Bad Request (400): {}", specificError);

                    if (errorBody.contains("invalid_request_error")) {
                        if (errorBody.contains("too_many_tokens") || errorBody.contains("token") || errorBody.contains("maximum")) {
                            throw new IOException("Input token limit exceeded: " + specificError);
                        } else if (errorBody.contains("invalid_image") || errorBody.contains("base64") || errorBody.contains("image")) {
                            throw new IOException("Invalid base64 data");
                        } else {
                            throw new IOException("Invalid request: " + specificError);
                        }
                    } else {
                        throw new IOException("Bad Request: " + errorBody);
                    }
                case 401:
                    LOGGER.error("Unauthorized (401): Check API key");
                    throw new IOException("Unauthorized: Invalid API key");
                case 429:
                    LOGGER.error("Rate Limited (429): {}", errorBody);
                    throw new IOException("Rate limited: " + errorBody);
                default:
                    LOGGER.error("Request failed: Status Code {} - {}", response.code(), errorBody);
                    throw new IOException("Request failed with status " + response.code() + ": " + errorBody);
            }
        }
    }

    /**
     * Parses error messages from Claude API error responses.
     * Attempts to extract structured error messages from JSON error body.
     *
     * @param errorBody the error response body from Claude API
     * @return the parsed error message or the original error body if parsing fails
     */
    private String parseClaudeError(String errorBody) {
        try {
            JsonNode errorJson = Constants.OBJECT_MAPPER.readTree(errorBody);
            if (errorJson.has("error") && errorJson.get("error").has("message")) {
                return errorJson.get("error").get("message").asText();
            }
            if (errorJson.has("message")) {
                return errorJson.get("message").asText();
            }
            return errorBody;

        } catch (JsonProcessingException e) {
            LOGGER.debug("Could not parse error JSON from: {}", errorBody);
            return errorBody;
        }
    }

    /**
     * Extracts the text content from Claude API response body.
     * Parses the JSON response and retrieves text from all text-type content blocks.
     * Handles variations in Claude response schema including empty content, non-text blocks, and multiple text blocks.
     *
     * @param responseBody the JSON response body from Claude API
     * @return the extracted text content (concatenated if multiple text blocks), empty string if no text found
     * @throws RuntimeException if JSON parsing fails
     */
    private String extractResponseText(String responseBody) {
        try {
            JsonNode responseJson = Constants.OBJECT_MAPPER.readTree(responseBody);
            logTokenUsage(responseJson);
            JsonNode contentNode = responseJson.get("content");

            if (contentNode == null || !contentNode.isArray() || contentNode.isEmpty()) {
                LOGGER.warn("Claude response has no content array: {}", responseBody);
                return "";
            }

            // Iterate through content blocks to find text
            StringBuilder textBuilder = new StringBuilder();
            for (JsonNode block : contentNode) {
                if (block.has("type") && "text".equals(block.get("type").asText()) && block.has("text")) {
                    if (!textBuilder.isEmpty()) {
                        textBuilder.append("\n");
                    }
                    textBuilder.append(block.get("text").asText());
                }
            }

            if (textBuilder.isEmpty()) {
                LOGGER.warn("No text content found in Claude response: {}", responseBody);
            }

            return textBuilder.toString();
        } catch (JsonProcessingException cause) {
            LOGGER.error("Failed to parse response", cause);
            throw new RuntimeException("Failed to parse JSON response", cause);
        }
    }

    /**
     * Builds an HTTP request for the Claude API.
     * Includes necessary headers for authentication and API version.
     *
     * @param requestBody the JSON request body
     * @return the configured HTTP request
     */
    private Request buildRequest(String requestBody) {
        return new Request.Builder().url(DEFAULT_API_URL).addHeader("x-api-key", apiKey).addHeader("Content-Type", "application/json").addHeader("anthropic-version", ANTHROPIC_VERSION).addHeader("anthropic-beta", ANTHROPIC_BETA).post(RequestBody.create(requestBody, MediaType.parse("application/json"))).build();
    }

    /**
     * Creates a JSON request body for Claude API with custom settings.
     * Includes model, max_tokens, temperature, top_k, system prompt, and user message.
     *
     * @param userPrompt   the user's question or query
     * @param systemPrompt the system context or instructions
     * @param temperature  controls randomness (0.0 = deterministic, 1.0 = creative)
     * @param topK         limits vocabulary selection to top K tokens
     * @param maxTokens    maximum tokens in response
     * @return the JSON request body as a string
     * @throws RuntimeException if JSON serialization fails
     */
    private String createCustomSettingsRequestBody(String userPrompt, String systemPrompt, Double temperature, Double topK, Integer maxTokens) {

        ObjectNode rootNode = Constants.OBJECT_MAPPER.createObjectNode();
        rootNode.put("model", DEFAULT_MODEL);
        rootNode.put("max_tokens", maxTokens);
        rootNode.put("temperature", temperature);
        rootNode.put("top_k", topK.intValue());

        if (systemPrompt != null && !systemPrompt.isBlank()
                && LLMCostTracker.getCurrentCallType() == LLMCallType.SOLVE_A_PROBLEM) {
            ArrayNode systemArray = rootNode.putArray("system");
            ObjectNode staticBlock = Constants.OBJECT_MAPPER.createObjectNode();
            staticBlock.put("type", "text");
            staticBlock.put("text", systemPrompt);
            staticBlock.putObject("cache_control").put("type", "ephemeral");
            systemArray.add(staticBlock);
        } else {
            rootNode.put("system", systemPrompt != null ? systemPrompt : "");
        }

        // Create messages array with user prompt
        ArrayNode messagesArray = rootNode.putArray("messages");
        ObjectNode messageObject = Constants.OBJECT_MAPPER.createObjectNode();
        messageObject.put("role", "user");
        messageObject.put("content", userPrompt != null ? userPrompt : "");
        messagesArray.add(messageObject);

        try {
            return Constants.OBJECT_MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(rootNode);
        } catch (JsonProcessingException cause) {
            LOGGER.error("Failed to create custom settings request body:{}", cause.getMessage());
            throw new RuntimeException("Failed to create custom settings request body", cause);
        }
    }

    /**
     * Creates a JSON request body for Claude API with multi-turn conversation.
     * Includes model, max_tokens, temperature, top_k, system prompt, and conversation messages.
     *
     * @param systemPrompt the system context or instructions
     * @param messages     list of conversation messages (user and assistant exchanges)
     * @param temperature  controls randomness (0.0 = deterministic, 1.0 = creative)
     * @param topK         limits vocabulary selection to top K tokens
     * @param maxTokens    maximum tokens in response
     * @return the JSON request body as a string
     * @throws RuntimeException if JSON serialization fails
     */
    private String createConversationRequestBody(String systemPrompt, String dynamicContext,
                                                 List<ConversationMessage> messages,
                                                 Double temperature, Double topK, Integer maxTokens) {
        ObjectNode rootNode = Constants.OBJECT_MAPPER.createObjectNode();
        rootNode.put("model", DEFAULT_MODEL);
        rootNode.put("max_tokens", maxTokens);
        rootNode.put("temperature", temperature);
        rootNode.put("top_k", topK.intValue());

        // System prompt as array: static block (cached) + optional dynamic block (not cached)
        if (systemPrompt != null && !systemPrompt.isBlank()) {
            ArrayNode systemArray = rootNode.putArray("system");

            // Block 1: Static instructions (cached across conversation turns)
            ObjectNode staticBlock = Constants.OBJECT_MAPPER.createObjectNode();
            staticBlock.put("type", "text");
            staticBlock.put("text", systemPrompt);
            ObjectNode cacheControl = staticBlock.putObject("cache_control");
            cacheControl.put("type", "ephemeral");
            systemArray.add(staticBlock);

            // Block 2: Dynamic context (entities, requests) - NOT cached, changes between turns
            if (dynamicContext != null && !dynamicContext.isBlank()) {
                ObjectNode dynamicBlock = Constants.OBJECT_MAPPER.createObjectNode();
                dynamicBlock.put("type", "text");
                dynamicBlock.put("text", dynamicContext);
                systemArray.add(dynamicBlock);
            }
        }

        // Create messages array from conversation messages
        ArrayNode messagesArray = rootNode.putArray("messages");
        if (messages != null && !messages.isEmpty()) {
            for (ConversationMessage msg : messages) {
                ObjectNode messageObject = Constants.OBJECT_MAPPER.createObjectNode();
                messageObject.put("role", msg.getRole());
                messageObject.put("content", msg.getContent() != null ? msg.getContent() : "");
                messagesArray.add(messageObject);
            }
        }

        try {
            return Constants.OBJECT_MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(rootNode);
        } catch (JsonProcessingException cause) {
            LOGGER.error("Failed to create conversation request body: {}", cause.getMessage());
            throw new RuntimeException("Failed to create conversation request body", cause);
        }
    }

    /**
     * Queries Claude API with images and text.
     * Constructs a multi-modal request with images, context, and a question.
     *
     * @param base64Images list of maps containing base64-encoded images with metadata
     * @param question     the question to ask about the images
     * @param context      additional context information
     * @param temperature  controls randomness (0.0 = deterministic, 1.0 = creative)
     * @param topK         limits vocabulary selection to top K tokens
     * @param maxTokens    maximum tokens in response
     * @return the LLM's response as a string
     * @throws RuntimeException if the API call fails
     */
    public String queryWithImages(List<Map<String, Object>> base64Images, String question, String context, Double temperature, Double topK, Double maxTokens) {
        setQueryContext(question);
        try {
            ObjectNode rootNode = Constants.OBJECT_MAPPER.createObjectNode();
            rootNode.put("model", DEFAULT_MODEL);
            rootNode.put("max_tokens", DEFAULT_MAX_TOKENS);

            // Set max_tokens - use provided value or default
            int maxTokensValue = (maxTokens != null && maxTokens > 0) ? maxTokens.intValue() : DEFAULT_MAX_TOKENS;
            LOGGER.info("Setting max_tokens to {}", maxTokensValue);
            rootNode.put("max_tokens", maxTokensValue);

            // Set temperature if provided (Claude accepts 0.0 to 1.0)
            if (temperature != null && temperature >= 0.0 && temperature <= 1.0) {
                LOGGER.info("Setting temperature to {}", temperature);
                rootNode.put("temperature", temperature);
            }

            // Set top_k if provided (Claude accepts positive integers)
            if (topK != null && topK > 0) {
                LOGGER.info("Setting top_k to {}", topK);
                rootNode.put("top_k", topK.intValue());
            }

            ArrayNode messagesArray = rootNode.putArray("messages");
            ObjectNode userMessage = Constants.OBJECT_MAPPER.createObjectNode();
            userMessage.put("role", "user");
            ArrayNode contentArray = userMessage.putArray("content");

            // Add context if present
            if (context != null && !context.isBlank()) {
                contentArray.add(createTextNode("Context:\n" + context.trim()));
            }

            //  Add each image
            int index = 1;
            for (Map<String, Object> imageEntry : base64Images) {
                String fileName = (String) imageEntry.get("File Name");
                String base64 = (String) imageEntry.get("Base 64 Encoded Image String");

                contentArray.add(createTextNode("Image " + index + ": " + fileName));
                contentArray.add(createImageNode(base64));

                index++;
            }

            // Add user question
            contentArray.add(createTextNode(question));
            messagesArray.add(userMessage);

            String requestBody = Constants.OBJECT_MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(rootNode);
            Request request = buildRequest(requestBody);

            return LLMRetryHelper.executeWithRetry(() -> {
                CALL_START_MS.set(System.currentTimeMillis());
                LLMCostTracker.markCallStart();
                // Recorded before the call so a rejected request is still attributable
                LLMCostTracker.recordAttempt("CLAUDE", DEFAULT_MODEL);
                try (Response response = HTTP_CLIENT.newCall(request).execute()) {
                    return handleResponse(response);
                }
            }, "queryWithImages");
        } catch (Exception cause) {
            LOGGER.error("Failed to query Claude with images", cause);
            throw new RuntimeException("Failed to query Claude with images: " + cause.getMessage());
        } finally {
            clearQueryContext();
        }
    }

    /**
     * Strips the data URI prefix from a base64-encoded image string.
     * Delegates to ImageUtils for the actual stripping logic.
     *
     * @param base64WithPrefix the base64 string with optional data URI prefix
     * @return the base64 string without the prefix
     */
    public static String stripBase64Prefix(String base64WithPrefix) {
        return ImageUtils.stripBase64Prefix(base64WithPrefix);
    }

    /**
     * Creates a JSON node representing an image for Claude API.
     * Strips base64 prefix, detects MIME type, and constructs the image node structure.
     *
     * @param base64Data the base64-encoded image data
     * @return the JSON object node representing the image
     */
    private ObjectNode createImageNode(String base64Data) {
        String cleanBase64 = stripBase64Prefix(base64Data);
        String mediaType = getClaudeCompatibleMimeType(cleanBase64);

        ObjectNode imageNode = Constants.OBJECT_MAPPER.createObjectNode();
        imageNode.put("type", "image");

        ObjectNode source = imageNode.putObject("source");
        source.put("type", "base64");
        source.put("media_type", mediaType);
        source.put("data", cleanBase64);
        return imageNode;
    }

    /**
     * Creates a JSON node representing text content for Claude API.
     *
     * @param text the text content
     * @return the JSON object node representing the text
     */
    private ObjectNode createTextNode(String text) {
        ObjectNode node = Constants.OBJECT_MAPPER.createObjectNode();
        node.put("type", "text");
        node.put("text", text);
        return node;
    }


    /**
     * Detects the MIME type of a base64-encoded image.
     * Convenience method that delegates to ImageUtils.
     *
     * @param base64Data the base64-encoded image data
     * @return the detected MIME type (e.g., "image/jpeg", "image/png")
     */
    private String detectMimeType(String base64Data) {
        return ImageUtils.detectMimeType(base64Data);
    }

    /**
     * Validates if a MIME type is supported by Claude API.
     * Claude supports JPEG, PNG, GIF, and WebP image formats.
     *
     * @param mimeType the MIME type to validate
     * @return true if the MIME type is supported, false otherwise
     */
    private boolean isSupportedByClaudeAPI(String mimeType) {
        return Set.of("image/jpeg", "image/png", "image/gif", "image/webp").contains(mimeType);
    }

    /**
     * Gets a Claude-compatible MIME type for an image.
     * Detects the MIME type and returns it if supported, otherwise defaults to "image/jpeg".
     *
     * @param base64Data the base64-encoded image data
     * @return a Claude-compatible MIME type
     */
    private String getClaudeCompatibleMimeType(String base64Data) {
        String detected = detectMimeType(base64Data);
        return isSupportedByClaudeAPI(detected) ? detected : "image/jpeg";
    }

    /**
     * Logs token usage from Claude API response and records the call with {@link LLMCostTracker}.
     * Safely handles null or missing usage data to prevent any disruption to existing functionality.
     *
     * @param responseJson the parsed JSON response from Claude API
     */
    private void logTokenUsage(JsonNode responseJson) {
        try {
            JsonNode usageNode = responseJson.get("usage");
            if (usageNode != null) {
                Integer inputTokens = usageNode.has("input_tokens") ? usageNode.get("input_tokens").asInt() : null;
                Integer outputTokens = usageNode.has("output_tokens") ? usageNode.get("output_tokens").asInt() : null;
                Integer totalTokens = (inputTokens != null && outputTokens != null) ? inputTokens + outputTokens : null;
                Integer cacheCreationTokens = usageNode.has("cache_creation_input_tokens") ? usageNode.get("cache_creation_input_tokens").asInt() : null;
                Integer cacheReadTokens = usageNode.has("cache_read_input_tokens") ? usageNode.get("cache_read_input_tokens").asInt() : null;
                String queryPreview = getQueryPreview();
                LOGGER.info("[CLAUDE] Query: \"{}\" | Input: {}, Output: {}, Total: {}, Cache Write: {}, Cache Read: {}",
                        queryPreview, inputTokens, outputTokens, totalTokens, cacheCreationTokens, cacheReadTokens);

                // Compute call duration from thread-local start time
                long durationMs = 0L;
                Long callStart = CALL_START_MS.get();
                if (callStart != null) {
                    durationMs = System.currentTimeMillis() - callStart;
                    CALL_START_MS.remove();
                }

                LLMCostTracker.recordCall(new LLMCallRecord(
                        LLMCostTracker.getCurrentCallType(),
                        "CLAUDE",
                        DEFAULT_MODEL,
                        inputTokens != null ? inputTokens : 0,
                        outputTokens != null ? outputTokens : 0,
                        cacheCreationTokens != null ? cacheCreationTokens : 0,
                        cacheReadTokens != null ? cacheReadTokens : 0,
                        durationMs,
                        System.currentTimeMillis(),
                        LLMCostTracker.getCurrentStepType(),
                        LLMCostTracker.getAndIncrementCallIndex()
                ));
            }
        } catch (Exception e) {
            LOGGER.debug("Could not log Claude token usage: {}", e.getMessage());
        }
    }

    /**
     * Sets the current query context for token usage logging.
     *
     * @param query the user query to store
     */
    private void setQueryContext(String query) {
        try {
            CURRENT_QUERY_CONTEXT.set(query);
        } catch (Exception e) {
            LOGGER.debug("Could not set query context: {}", e.getMessage());
        }
    }

    /**
     * Clears the current query context after use.
     */
    private void clearQueryContext() {
        try {
            CURRENT_QUERY_CONTEXT.remove();
        } catch (Exception e) {
            LOGGER.debug("Could not clear query context: {}", e.getMessage());
        }
    }

    /**
     * Gets a truncated preview of the current query for logging.
     *
     * @return truncated query string or "N/A" if not available
     */
    private String getQueryPreview() {
        try {
            String query = CURRENT_QUERY_CONTEXT.get();
            if (query == null || query.isBlank()) {
                return "N/A";
            }
            String cleaned = query.replaceAll("[\\r\\n]+", " ").trim();
            if (cleaned.length() <= MAX_QUERY_LOG_LENGTH) {
                return cleaned;
            }
            return cleaned.substring(0, MAX_QUERY_LOG_LENGTH) + "...";
        } catch (Exception e) {
            return "N/A";
        }
    }
}
