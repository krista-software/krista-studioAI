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

import app.krista.extensions.ai.studio_ai.cost.LLMCallRecord;
import app.krista.extensions.ai.studio_ai.cost.LLMCostTracker;
import app.krista.extensions.ai.studio_ai.dto.ConversationMessage;
import app.krista.extensions.ai.studio_ai.utils.ImageUtils;
import app.krista.extensions.ai.studio_ai.utils.LLMRetryHelper;
import app.krista.extensions.ai.studio_ai.utils.LLMValidationUtils;
import com.google.gson.*;
import okhttp3.*;
import org.apache.commons.lang3.builder.ReflectionToStringBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static app.krista.extensions.ai.studio_ai.service.LlmConstants.DEFAULT_MAX_TOKENS;
import static app.krista.extensions.ai.studio_ai.service.LlmConstants.GPT_5;

public class OpenAiService {

    private static final Logger LOGGER = LoggerFactory.getLogger(OpenAiService.class);
    private static final String V1_CHAT_URL = "https://api.openai.com/v1/chat/completions";

    /**
     * ThreadLocal to store current query context for token usage logging.
     * This avoids changing method signatures while providing query context in logs.
     */
    private static final ThreadLocal<String> CURRENT_QUERY_CONTEXT = new ThreadLocal<>();

    /**
     * ThreadLocal to capture the wall-clock start time immediately before an HTTP call is
     * dispatched to the OpenAI API.  Read by {@link #logTokenUsage} to compute call duration
     * without altering any method signatures.
     */
    private static final ThreadLocal<Long> CALL_START_MS = new ThreadLocal<>();

    private static final int MAX_QUERY_LOG_LENGTH = 60;

    /**
     * Shared HTTP client for connection pooling and resource efficiency
     */
    private static final OkHttpClient HTTP_CLIENT = new OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build();

    private final String apiKey;

    /**
     * Constructor that accepts an API key directly.
     * Used in both production and testing.
     *
     * @param apiKey the OpenAI API key
     * @throws IllegalStateException if API key is null or empty
     */
    public OpenAiService(String apiKey) {
        validateConfiguration(apiKey);
        this.apiKey = apiKey.trim();
    }

    /**
     * Validate that required configuration is present
     */
    private void validateConfiguration(String apiKey) {
        LLMValidationUtils.validateApiKey(apiKey, "OpenAI");
    }

    public static class ChatGPTResponse {
        public String id;
        public String object;
        public long created;
        public String model;
        public List<Choice> choices;
        public Usage usage;

        /**
         * Token usage statistics from OpenAI API response.
         */
        public static class Usage {
            public Integer prompt_tokens;
            public Integer completion_tokens;
            public Integer total_tokens;
            public PromptTokensDetails prompt_tokens_details;

            public static class PromptTokensDetails {
                public Integer cached_tokens;
                public Integer audio_tokens;
            }

            public Integer getPromptTokens() {
                return prompt_tokens;
            }

            public Integer getCompletionTokens() {
                return completion_tokens;
            }

            public Integer getTotalTokens() {
                return total_tokens;
            }

            public Integer getCachedTokens() {
                return (prompt_tokens_details != null && prompt_tokens_details.cached_tokens != null)
                        ? prompt_tokens_details.cached_tokens : 0;
            }
        }

        public Usage getUsage() {
            return usage;
        }

        public static class Choice {
            public static class Message {
                public String role;
                public String content;

                public String getRole() {
                    return role;
                }

                public String getContent() {
                    return content;
                }

                @Override
                public String toString() {
                    return ReflectionToStringBuilder.toString(this);
                }
            }

            public Message message;
            public String finish_reason;
            public int index;

            public Message getMessage() {
                return message;
            }

            public String getFinishReason() {
                return finish_reason;
            }

            public int getIndex() {
                return index;
            }

            @Override
            public String toString() {
                return ReflectionToStringBuilder.toString(this);
            }
        }

        public String getId() {
            return id;
        }

        public String getObject() {
            return object;
        }

        public long getCreated() {
            return created;
        }

        public String getModel() {
            return model;
        }

        public List<Choice> getChoices() {
            return choices;
        }

        public String getAnswer() {
            if (choices != null && !choices.isEmpty()) {
                return choices.getFirst().getMessage().getContent();
            }
            return "N/A";
        }

        @Override
        public String toString() {
            return ReflectionToStringBuilder.toString(this);
        }
    }

    /**
     * Sends a query to OpenAI with default settings (ASK_LLM request).
     * Uses default temperature, top_p, top_k, and max_tokens from LlmConstants.
     *
     * @param userPrompt   the user's question or query
     * @param systemPrompt the system context or instructions
     * @return the LLM's response as a string
     * @throws RuntimeException if the API call fails
     */
    public String getAnswerFromOpenAi(String userPrompt, String systemPrompt) {
        return getAnswerFromOpenAi(userPrompt, systemPrompt, null, null, null, null);
    }

    /**
     * Sends a query to OpenAI with custom settings (ASK_LLM_2 request).
     * Allows control over temperature, top_p, top_k, and max_tokens.
     * If any parameter is null, uses the default value from LlmConstants.
     *
     * @param userPrompt   the user's question or query
     * @param systemPrompt the system context or instructions
     * @param temperature  controls randomness (0.0 = deterministic, 1.0 = creative), null uses default
     * @param topP         nucleus sampling parameter, null uses default
     * @param topK         limits vocabulary selection (ignored by OpenAI API), null uses default
     * @param maxTokens    maximum tokens in response, null uses default
     * @return the LLM's response as a string
     * @throws RuntimeException if the API call fails
     */
    public String getAnswerFromOpenAi(String userPrompt, String systemPrompt,
                                      Double temperature, Double topP, Double topK, Integer maxTokens) {
        setQueryContext(userPrompt);
        try {
            JsonObject finalPrompt = new JsonObject();
            JsonArray messages = new JsonArray();

            // Add system prompt if provided
            if (systemPrompt != null && !systemPrompt.isBlank()) {
                JsonObject systemMessage = new JsonObject();
                systemMessage.addProperty("role", "system");
                systemMessage.addProperty("content", systemPrompt);
                messages.add(systemMessage);
            }

            // Add user prompt
            JsonObject userMessage = new JsonObject();
            userMessage.addProperty("role", "user");
            userMessage.addProperty("content", userPrompt != null ? userPrompt : "");
            messages.add(userMessage);

            finalPrompt.add("messages", messages);

            // Use provided values or defaults
            Double finalTemperature = temperature != null ? temperature : LlmConstants.temperature;
            Double finalTopP = topP != null ? topP : LlmConstants.top_p;
            Double finalTopK = topK != null ? topK : LlmConstants.top_k;
            Double finalMaxTokens = maxTokens != null ? maxTokens.doubleValue() : (double) DEFAULT_MAX_TOKENS;

            String llmResponse = queryModelWithSettings(finalPrompt.toString(), finalTemperature,
                    finalTopK, finalTopP, finalMaxTokens, false);

            if (llmResponse == null || llmResponse.trim().isEmpty()) {
                throw new RuntimeException("OpenAI API returned empty response. Please check your API key and try again.");
            }

            return llmResponse;
        } finally {
            clearQueryContext();
        }
    }


    /**
     * Sends a multi-turn conversation to OpenAI with custom settings.
     * Uses the native conversation format that OpenAI API expects.
     *
     * @param systemPrompt the system context or instructions
     * @param messages     list of conversation messages (user and assistant exchanges)
     * @param temperature  controls randomness (0.0 = deterministic, 1.0 = creative), null uses default
     * @param topP         nucleus sampling parameter, null uses default
     * @param topK         limits vocabulary selection (ignored by OpenAI API), null uses default
     * @param maxTokens    maximum tokens in response, null uses default
     * @return the LLM's response as a string
     * @throws RuntimeException if the API call fails
     */
    public String getAnswerFromOpenAiWithConversation(String systemPrompt, List<ConversationMessage> messages,
                                                      Double temperature, Double topP, Double topK, Integer maxTokens) {
        JsonObject finalPrompt = new JsonObject();
        JsonArray messagesArray = new JsonArray();

        // Add system prompt if provided
        if (systemPrompt != null && !systemPrompt.isBlank()) {
            JsonObject systemMessage = new JsonObject();
            systemMessage.addProperty("role", "system");
            systemMessage.addProperty("content", systemPrompt);
            messagesArray.add(systemMessage);
        }

        // Add conversation messages
        if (messages != null && !messages.isEmpty()) {
            for (ConversationMessage msg : messages) {
                JsonObject message = new JsonObject();
                message.addProperty("role", msg.getRole());
                message.addProperty("content", msg.getContent() != null ? msg.getContent() : "");
                messagesArray.add(message);
            }
        }

        finalPrompt.add("messages", messagesArray);

        // Use provided values or defaults
        Double finalTemperature = temperature != null ? temperature : LlmConstants.temperature;
        Double finalTopP = topP != null ? topP : LlmConstants.top_p;
        Double finalTopK = topK != null ? topK : LlmConstants.top_k;
        Double finalMaxTokens = maxTokens != null ? maxTokens.doubleValue() : (double) DEFAULT_MAX_TOKENS;

        LOGGER.debug("Sending {} messages to OpenAI (system + {} conversation messages)",
                messagesArray.size(), messages != null ? messages.size() : 0);

        String llmResponse = queryModelWithSettings(finalPrompt.toString(), finalTemperature,
                finalTopK, finalTopP, finalMaxTokens, false);

        if (llmResponse == null || llmResponse.trim().isEmpty()) {
            throw new RuntimeException("OpenAI API returned empty response. Please check your API key and try again.");
        }

        return llmResponse;
    }

    /**
     * Sends a multi-modal query to OpenAI with both images and text context.
     * Requires GPT-4 Vision or compatible model that supports vision capabilities.
     *
     * @param base64Images list of maps containing base64-encoded images with metadata
     *                     Each map should have "File Name" and "Base 64 Encoded Image String" keys
     * @param context      list of context strings to provide background information
     * @param question     the question to ask about the images
     * @param temperature  controls randomness (0.0 = deterministic, 1.0 = creative), null uses default
     * @param topP         nucleus sampling parameter, null uses default
     * @param topK         limits vocabulary selection (ignored by OpenAI API), null uses default
     * @param maxTokens    maximum tokens in response
     * @return the LLM's response as a string
     * @throws RuntimeException if the API call fails
     */
    @SuppressWarnings("unchecked")
    public String getAnswerFromImages(List<Map<String, String>> base64Images, List<String> context,
                                      String question, Double temperature, Double topP, Double topK, Integer maxTokens) {
        setQueryContext(question);
        try {
            List<Map<String, Object>> imageList = (List<Map<String, Object>>) (List<?>) base64Images;

            // Combine context and question
            String contextString = context != null && !context.isEmpty() ? String.join("\n", context) : "";
            String fullQuery = question != null ? question : "Analyze these images";

            // Use provided values or defaults
            Double finalTemperature = temperature != null ? temperature : LlmConstants.temperature;
            Double finalTopP = topP != null ? topP : LlmConstants.top_p;
            Double finalTopK = topK != null ? topK : LlmConstants.top_k;
            Double finalMaxTokens = maxTokens != null ? maxTokens.doubleValue() : (double) DEFAULT_MAX_TOKENS;

            return constructPromptAndQueryModelForImageMap(fullQuery, contextString, imageList, finalTemperature, finalTopK, finalTopP, finalMaxTokens);
        } finally {
            clearQueryContext();
        }
    }


    public String queryModelWithSettings(String prompt, Double temperature, Double topK, Double topP,
                                         Double maxTokens, boolean withImage) {
        try {
            ChatGPTResponse response = executeWithSettings(prompt, apiKey, temperature, topK, topP, maxTokens, withImage);
            if (response == null) {
                throw new RuntimeException("OpenAI API returned null response.");
            }
            return response.getAnswer();
        } catch (IOException ioe) {
            LOGGER.error("OpenAI API request failed", ioe);
            throw new RuntimeException("OpenAI API call failed: " + ioe.getMessage(), ioe);
        } catch (IllegalArgumentException iae) {
            LOGGER.error("OpenAI API error", iae);
            throw new RuntimeException("OpenAI API error: " + iae.getMessage());
        }
    }

    public ChatGPTResponse executeWithSettings(String rawDocumentJson, String apiKey,
                                               Double temperature, Double topK, Double topP, Double maxTokens,
                                               boolean withImage) throws IOException {

        rawDocumentJson = addModelParametersWithSettings(rawDocumentJson, temperature,
                topK, topP, maxTokens, withImage);

        MediaType mediaType = MediaType.parse("application/json; charset=utf-8");
        RequestBody body = RequestBody.create(rawDocumentJson, mediaType);
        Request request = new Request.Builder()
                .url(V1_CHAT_URL)
                .addHeader("Authorization", "Bearer " + apiKey)
                .addHeader("Content-Type", "application/json; charset=utf-8")
                .addHeader("Accept", "application/json; charset=utf-8")
                .post(body)
                .build();

        return LLMRetryHelper.executeWithRetry(() -> {

            CALL_START_MS.set(System.currentTimeMillis());
            LLMCostTracker.markCallStart();
            // Recorded before the call so a rejected request is still attributable to a model
            LLMCostTracker.recordAttempt("OPENAI", getModelName(withImage));
            try (Response response = HTTP_CLIENT.newCall(request).execute()) {

                ResponseBody responseBody = response.body();
                String responseJson = responseBody == null ? null : responseBody.string();

                if (response.code() == 429) {
                    throw new IOException("Rate limit exceeded, we'll slow down right here and try again.");
                }

                if (response.code() >= 500) {
                    throw new IOException("OpenAI server error (HTTP " + response.code() + "): " + parseOpenAIError(responseJson, response.code()));
                }

                if (response.code() != 200) {
                    String errorMessage = parseOpenAIError(responseJson, response.code());
                    throw new IllegalArgumentException(errorMessage);
                }

                ChatGPTResponse chat = new Gson().fromJson(responseJson, ChatGPTResponse.class);
                logTokenUsage(chat);
                if (chat.getChoices() == null || chat.getChoices().isEmpty()) {
                    return null;
                }
                if (chat.getChoices().size() > 1) {
                    LOGGER.info("We received > 1 choice but only replying with the first");
                }
                return chat;
            }
        }, "OpenAI API call");
    }

    private String addModelParametersWithSettings(String rawDocumentJson,
                                                  Double temperature, Double topK, Double topP,
                                                  Double maxTokens, boolean withImage) {
        try {
            JsonObject json = new Gson().fromJson(rawDocumentJson, JsonObject.class);
            String model = getModelName(withImage);
            json.addProperty("model", model);
            // GPT-5 reasoning models only accept the default temperature (1.0) and reject top_p;
            // send these only for models that support them (e.g. the gpt-4o-mini vision path).
            if (!isGpt5Model(model)) {
                json.addProperty("temperature", temperature);
                json.addProperty("top_p", topP);
            }
            // GPT-5 and other current models reject 'max_tokens'; 'max_completion_tokens' is the
            // replacement and is also accepted by gpt-4o-mini, so it works for every model we use.
            json.addProperty("max_completion_tokens", maxTokens.intValue());
            // Routing hint for prompt caching: requests sharing a key are steered to the same
            // backend, which is where this prompt family's cached prefix lives. Best-effort only.
            json.addProperty("prompt_cache_key", promptCacheKey());
            // Note: OpenAI API doesn't support top_k parameter, so we ignore it
            // but keep the parameter for compatibility with other LLM providers
            return json.toString();
        } catch (JsonSyntaxException cause) {
            LOGGER.error("Failed to parse JSON prompt", cause);
            throw new IllegalArgumentException("Input prompt was not in the correct format!");
        }
    }

    /**
     * Builds the prompt-cache routing key for the current call, derived from the active
     * {@code LLMCallType} so each prompt family gets its own stable label — for example
     * {@code studioai-solve_a_problem}. Falls back to the {@code OTHER} bucket when no call type
     * has been set, which keeps the key stable rather than absent.
     *
     * @return a stable cache key for this prompt family, never {@code null}
     */
    private String promptCacheKey() {

        return "studioai-" + LLMCostTracker.getCurrentCallType().name().toLowerCase(Locale.ROOT);
    }

    private String getModelName(boolean withImage) {
        if (withImage) {
            return "gpt-4o-mini"; // vision-capable small model
        }
        return GPT_5;
    }

    private boolean isGpt5Model(String model) {
        return model != null && model.startsWith("gpt-5");
    }


    private String getFinalQuery(String query, String context) {
        StringBuilder sb = new StringBuilder();
        sb.append("Please answer the following query asked by the user: ");
        sb.append(query);
        if (context != null && !context.isBlank()) {
            sb.append("\n \n");
            sb.append("Use the following context to answer the above query:");
            sb.append(context);
        }
        return sb.toString();

    }

    public String constructPromptAndQueryModelForImageMap(String query, String context, List<Map<String, Object>> base64ImagesByFilename, Double temperature, Double topK, Double topP, Double maxTokens) {
        JsonObject finalPrompt = new JsonObject();
        JsonArray messages = new JsonArray();
        JsonObject baseMessage = new JsonObject();
        baseMessage.addProperty("role", "user");
        JsonArray contentArray = new JsonArray();
        // Add combined query and context first
        JsonObject queryText = new JsonObject();
        queryText.addProperty("type", "text");
        queryText.addProperty("text", getFinalQuery(query, context));
        contentArray.add(queryText);

        // Add image name and image itself
        for (Map<String, Object> imageEntry : base64ImagesByFilename) {
            String fileName = (String) imageEntry.get("File Name");
            String base64 = (String) imageEntry.get("Base 64 Encoded Image String");
            base64 = stripBase64Prefix(base64);
            String mimeType = detectMimeType(base64);
            if (mimeType == null) {
                throw new IllegalArgumentException("Unsupported or invalid image: " + fileName);
            }

            // Add filename
            JsonObject fileLabel = new JsonObject();
            fileLabel.addProperty("type", "text");
            fileLabel.addProperty("text", "Image: " + fileName);
            contentArray.add(fileLabel);

            // Add image
            JsonObject imageObj = new JsonObject();
            imageObj.addProperty("type", "image_url");

            JsonObject imageUrl = new JsonObject();
            imageUrl.addProperty("url", "data:" + mimeType + ";base64," + base64);

            imageObj.add("image_url", imageUrl);
            contentArray.add(imageObj);
        }

        baseMessage.add("content", contentArray);
        messages.add(baseMessage);
        finalPrompt.add("messages", messages);
        return queryModelWithSettings(finalPrompt.toString(), temperature, topK, topP, maxTokens, false);
    }

    public String stripBase64Prefix(String base64WithPrefix) {
        return ImageUtils.stripBase64Prefix(base64WithPrefix);
    }


    private String detectMimeType(String base64) {
        return ImageUtils.detectMimeType(base64);
    }

    /**
     * Parses error message from OpenAI API response with defensive handling.
     * Falls back to raw response body if structured parsing fails.
     *
     * @param responseJson the raw response body
     * @param statusCode   the HTTP status code
     * @return a descriptive error message
     */
    private String parseOpenAIError(String responseJson, int statusCode) {
        if (responseJson == null || responseJson.isBlank()) {
            LOGGER.warn("OpenAI API error (HTTP {}): No response body", statusCode);
            return "OpenAI API error (HTTP " + statusCode + "): No response body";
        }

        LOGGER.debug("Parsing OpenAI error response (HTTP {}): {}", statusCode, responseJson);

        try {
            JsonObject root = new Gson().fromJson(responseJson, JsonObject.class);
            if (root != null && root.has("error")) {
                JsonElement errorElement = root.get("error");
                if (errorElement.isJsonObject()) {
                    JsonObject errorObj = errorElement.getAsJsonObject();
                    if (errorObj.has("message") && !errorObj.get("message").isJsonNull()) {
                        String message = errorObj.get("message").getAsString();
                        LOGGER.warn("OpenAI API error (HTTP {}): {}", statusCode, message);
                        return message;
                    }
                    // Fallback to code if message is missing
                    if (errorObj.has("code") && !errorObj.get("code").isJsonNull()) {
                        String code = errorObj.get("code").getAsString();
                        LOGGER.warn("OpenAI API error (HTTP {}): code={}", statusCode, code);
                        return "OpenAI error code: " + code;
                    }
                }
            }
            // Fallback: check for top-level message
            if (root != null && root.has("message")) {
                String message = root.get("message").getAsString();
                LOGGER.warn("OpenAI API error (HTTP {}): {}", statusCode, message);
                return message;
            }
        } catch (Exception e) {
            LOGGER.debug("Failed to parse OpenAI error response as JSON: {}", e.getMessage());
        }

        // Final fallback: return truncated raw response
        String truncated = responseJson.length() > 200 ? responseJson.substring(0, 200) + "..." : responseJson;
        LOGGER.warn("OpenAI API error (HTTP {}): Unparseable response: {}", statusCode, truncated);
        return "OpenAI API error (HTTP " + statusCode + "): " + truncated;
    }

    /**
     * Logs token usage from OpenAI API response and records the call with {@link LLMCostTracker}.
     * Safely handles null values to prevent any disruption to existing functionality.
     *
     * @param chat the ChatGPT response containing usage information
     */
    private void logTokenUsage(ChatGPTResponse chat) {
        try {
            if (chat != null && chat.getUsage() != null) {
                ChatGPTResponse.Usage usage = chat.getUsage();
                String queryPreview = getQueryPreview();
                int cached = usage.getCachedTokens();
                LOGGER.info("[OPENAI] Query: \"{}\" | Input: {}, Output: {}, Total: {} (cached: {}, cache savings: {}%)",
                        queryPreview, usage.getPromptTokens(), usage.getCompletionTokens(), usage.getTotalTokens(),
                        cached, usage.getPromptTokens() > 0 ? (cached * 100 / usage.getPromptTokens()) : 0);

                // Compute call duration from thread-local start time
                long durationMs = 0L;
                Long callStart = CALL_START_MS.get();
                if (callStart != null) {
                    durationMs = System.currentTimeMillis() - callStart;
                    CALL_START_MS.remove();
                }

                // OpenAI does not have a separate cache-write token concept; cacheWrite = 0
                LLMCostTracker.recordCall(new LLMCallRecord(
                        LLMCostTracker.getCurrentCallType(),
                        "OPENAI",
                        chat.getModel() != null ? chat.getModel() : LlmConstants.GPT_5,
                        usage.getPromptTokens() != null ? usage.getPromptTokens() : 0,
                        usage.getCompletionTokens() != null ? usage.getCompletionTokens() : 0,
                        0,
                        cached,
                        durationMs,
                        System.currentTimeMillis(),
                        LLMCostTracker.getCurrentStepType(),
                        LLMCostTracker.getAndIncrementCallIndex()
                ));
            }
        } catch (Exception e) {
            LOGGER.debug("Could not log OpenAI token usage: {}", e.getMessage());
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
