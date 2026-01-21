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

import app.krista.extension.executor.Invoker;
import app.krista.ksdk.files.FileRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.Constants.*;

public class LLMService {

    private static final Logger LOGGER = LoggerFactory.getLogger(LLMService.class);
    private static Invoker self;
    private static FileRepository fileRepository;
    private static LLMService llmServiceObj;


    /**
     * Gets or creates the singleton instance of LLMService with the specified invokers.
     * This method is thread-safe and ensures only one instance exists.
     *
     * @param invoker    the self invoker reference for the extension
     * @param repository the file repository for storing generated images
     * @return the singleton LLMService instance
     */
    public static synchronized LLMService getInstance(Invoker invoker, FileRepository repository) {
        if (llmServiceObj == null) {
            self = invoker;
            fileRepository = repository;
            llmServiceObj = new LLMService();
        }
        return llmServiceObj;
    }

    /**
     * Gets the existing singleton instance of LLMService.
     *
     * @return the singleton LLMService instance, or null if not yet initialized
     */
    public static LLMService getInstance() {
        return llmServiceObj;
    }

    /**
     * Gets the configured Primary LLM type (OpenAI or Claude).
     * Used for model-specific token counting and context limit validation.
     *
     * @return the Primary LLM type (OPENAI or CLAUDE), or null if not configured
     */
    public String getPrimaryLLMType() {
        if (self != null && self.getAttributes() != null) {
            Object primaryLlmObj = self.getAttributes().get(PRIMARY_LLM);
            if (primaryLlmObj != null) {
                return primaryLlmObj.toString();
            }
        }
        return null;
    }


    /**
     * Sends a query to the Text-Centric LLM with the provided context and retrieves the response.
     * Automatically strips markdown code block formatting from JSON responses.
     * Uses direct OpenAI/Claude API calls instead of catalog requests.
     *
     * @param context  list of context strings to provide background information to the LLM
     * @param question the question or query to ask the LLM
     * @return the LLM's response as a string, with JSON formatting cleaned if present, or null if context is empty
     * @throws RuntimeException if the LLM service returns no response or if the LLM request fails
     */
    public String getAnswerFromLLM(List<String> context, String question) {
        return getAnswerFromLLMDirect(context, question, null, null, null, null);
    }

    /**
     * Sends a query to the Text-Centric LLM with advanced parameters for the "Solve a Problem" feature.
     * Uses direct OpenAI/Claude API calls with custom temperature, top_p, top_k, and max_tokens parameters.
     *
     * @param context     list of context strings to provide background information
     * @param question    the problem statement or query
     * @param temperature controls randomness in responses (0.0 = deterministic, 1.0 = creative)
     * @param top_p       nucleus sampling parameter for response diversity
     * @param top_k       limits vocabulary selection to top K tokens
     * @param max_token   maximum number of tokens in the response
     * @return the LLM's response as a string, with JSON formatting cleaned if present, or null if context is empty
     * @throws RuntimeException if the LLM service returns no response or if the LLM request fails
     */
    public String getAnswerFromLLMForSolveAProblem(List<String> context, String question, Double temperature, Double top_p, Double top_k, Integer max_token) {
        return getAnswerFromLLMDirect(context, question, temperature, top_p, top_k, max_token);
    }

    /**
     * Calls OpenAiService or ClaudeService directly based on the configured extension.
     * Makes direct API calls to the LLM providers (OpenAI or Claude).
     *
     * @param context     list of context strings to provide background information
     * @param question    the question or query to ask the LLM
     * @param temperature controls randomness in responses (0.0 = deterministic, 1.0 = creative), null uses default
     * @param top_p       nucleus sampling parameter for response diversity, null uses default
     * @param top_k       limits vocabulary selection to top K tokens, null uses default
     * @param max_token   maximum number of tokens in the response, null uses default
     * @return the LLM's response as a string, with JSON formatting cleaned if present
     * @throws RuntimeException if the LLM provider is not supported or if the API call fails
     */
    public String getAnswerFromLLMDirect(List<String> context, String question, Double temperature, Double top_p, Double top_k, Integer max_token) {
        // Get Primary and Fallback LLM configuration from self invoker attributes
        String primaryLlm = null;
        String primaryApiKey = null;
        String fallbackLlm = null;
        String fallbackApiKey = null;

        if (self != null && self.getAttributes() != null) {
            Map<String, Object> attributes = self.getAttributes();

            // Get Primary LLM configuration
            Object primaryLlmObj = attributes.get(PRIMARY_LLM);
            if (primaryLlmObj != null) {
                primaryLlm = primaryLlmObj.toString();
            }

            Object primaryApiKeyObj = attributes.get(PRIMARY_LLM_API_KEY);
            if (primaryApiKeyObj != null && !primaryApiKeyObj.toString().trim().isEmpty()) {
                primaryApiKey = primaryApiKeyObj.toString().trim();
            }

            // Get Fallback LLM configuration
            Object fallbackLlmObj = attributes.get(FALLBACK_LLM);
            if (fallbackLlmObj != null) {
                fallbackLlm = fallbackLlmObj.toString();
            }

            Object fallbackApiKeyObj = attributes.get(FALLBACK_LLM_API_KEY);
            if (fallbackApiKeyObj != null && !fallbackApiKeyObj.toString().trim().isEmpty()) {
                fallbackApiKey = fallbackApiKeyObj.toString().trim();
            }
        }

        // Throw error if no API key is configured
        if (primaryApiKey == null || primaryApiKey.trim().isEmpty()) {
            throw new IllegalStateException("LLM API key is not configured. Please set Primary LLM API Key in the StudioAI extension setup page.");
        }

        String systemPrompt = context != null ? String.join(" ", context) : "";
        String userPrompt = question != null ? question : "";

        String answer = null;
        RuntimeException primaryException = null;

        // Try Primary LLM first if configured
        if (primaryApiKey != null && !primaryApiKey.trim().isEmpty()) {
            try {
                boolean useClaude = (primaryLlm != null && primaryLlm.equals(CLAUDE));

                if (useClaude) {
                    LOGGER.info("Trying Primary LLM: Claude");
                    ClaudeService claudeService = new ClaudeService(primaryApiKey);
                    answer = claudeService.getAnswerFromClaude(userPrompt, systemPrompt, temperature, top_k, max_token);
                } else {
                    LOGGER.info("Trying Primary LLM: OpenAI ");
                    OpenAiService openAiService = new OpenAiService(primaryApiKey);
                    answer = openAiService.getAnswerFromOpenAi(userPrompt, systemPrompt, temperature, top_p, top_k, max_token);
                }

                LOGGER.info("Primary LLM succeeded");
                // Primary succeeded, return the answer (don't try fallback)
                return cleanJsonFormatting(answer);
            } catch (RuntimeException e) {
                LOGGER.warn("Primary LLM failed: {}", e.getMessage(), e);
                primaryException = e;
                // Continue to try fallback
            }
        }

        // If Primary LLM failed or not configured, try Fallback LLM
        if (fallbackApiKey != null && !fallbackApiKey.trim().isEmpty()) {
            try {
                boolean useClaude = (fallbackLlm != null && fallbackLlm.equals(CLAUDE));

                LOGGER.info("Trying Fallback LLM: {}", useClaude ? "Claude" : "OpenAI");

                if (useClaude) {
                    ClaudeService claudeService = new ClaudeService(fallbackApiKey);
                    answer = claudeService.getAnswerFromClaude(userPrompt, systemPrompt, temperature, top_k, max_token);
                } else {
                    OpenAiService openAiService = new OpenAiService(fallbackApiKey);
                    answer = openAiService.getAnswerFromOpenAi(userPrompt, systemPrompt, temperature, top_p, top_k, max_token);
                }

                LOGGER.info("Fallback LLM succeeded");
                return cleanJsonFormatting(answer);
            } catch (RuntimeException e) {
                LOGGER.error("Fallback LLM also failed: {}", e.getMessage(), e);
                throw new RuntimeException("Unable to process your request at this time." + primaryException.getMessage());
            }
        }

        // If we get here, primary failed and no fallback is configured
        if (primaryException != null) {
            // Log the technical details
            LOGGER.error("LLM request failed (no fallback configured): {}", primaryException.getMessage(), primaryException);
            // Throw generic user-friendly message
            throw new RuntimeException("Unable to process your request at this time." + primaryException.getMessage());
        }

        // This should never happen due to the validation at the beginning
        throw new IllegalStateException("No LLM API key configured");

    }

    /**
     * Sends a multi-modal query to the Text-Centric LLM with both images and text context.
     * Requires an LLM that supports vision capabilities (e.g., GPT-4 Vision, Claude with vision).
     *
     * @param base64Images list of maps containing base64-encoded images with metadata
     * @param context      list of context strings to provide background information
     * @param question     the question to ask about the images
     * @param temperature  controls randomness in responses (0.0 = deterministic, 1.0 = creative)
     * @param top_p        nucleus sampling parameter for response diversity
     * @param top_k        limits vocabulary selection to top K tokens
     * @param max_token    maximum number of tokens in the response
     * @return the LLM's response as a string, with JSON formatting cleaned if present, or null if context is empty
     * @throws RuntimeException if the LLM service returns no response, if the LLM doesn't support image analysis,
     *                          if the LLM request fails, or if the thread is interrupted during execution
     */
    public String getAnswerFromImages(List<Map<String, String>> base64Images, List<String> context, String question, Double temperature, Double top_p, Double top_k, int max_token) {
        // Get Primary and Fallback LLM configuration from self invoker attributes
        String primaryLlm = null;
        String primaryApiKey = null;
        String fallbackLlm = null;
        String fallbackApiKey = null;

        if (self != null && self.getAttributes() != null) {
            Map<String, Object> attributes = self.getAttributes();

            // Get Primary LLM configuration
            Object primaryLlmObj = attributes.get(PRIMARY_LLM);
            if (primaryLlmObj != null) {
                primaryLlm = primaryLlmObj.toString();
            }

            Object primaryApiKeyObj = attributes.get(PRIMARY_LLM_API_KEY);
            if (primaryApiKeyObj != null && !primaryApiKeyObj.toString().trim().isEmpty()) {
                primaryApiKey = primaryApiKeyObj.toString().trim();
            }

            // Get Fallback LLM configuration
            Object fallbackLlmObj = attributes.get(FALLBACK_LLM);
            if (fallbackLlmObj != null) {
                fallbackLlm = fallbackLlmObj.toString();
            }

            Object fallbackApiKeyObj = attributes.get(FALLBACK_LLM_API_KEY);
            if (fallbackApiKeyObj != null && !fallbackApiKeyObj.toString().trim().isEmpty()) {
                fallbackApiKey = fallbackApiKeyObj.toString().trim();
            }
        }

        // Throw error if no API key is configured
        if ((primaryApiKey == null || primaryApiKey.trim().isEmpty()) &&
                (fallbackApiKey == null || fallbackApiKey.trim().isEmpty())) {
            throw new IllegalStateException("LLM API key is not configured. Please set Primary LLM API Key in the StudioAI extension setup page.");
        }

        String answer = null;
        RuntimeException primaryException = null;

        // Try Primary LLM first if configured
        if (primaryApiKey != null && !primaryApiKey.trim().isEmpty()) {
            try {
                boolean useClaude = (primaryLlm != null && primaryLlm.equals(CLAUDE));

                if (useClaude) {
                    LOGGER.info("Trying Primary LLM for image analysis: Claude");
                    ClaudeService claudeService = new ClaudeService(primaryApiKey);
                    answer = claudeService.getAnswerFromImages(base64Images, context, question, temperature, top_p, top_k, max_token);
                } else {
                    LOGGER.info("Trying Primary LLM for image analysis: OpenAI (Primary LLM: {})", primaryLlm != null ? primaryLlm : "not set, defaulting to OpenAI");
                    OpenAiService openAiService = new OpenAiService(primaryApiKey);
                    answer = openAiService.getAnswerFromImages(base64Images, context, question, temperature, top_p, top_k, max_token);
                }

                LOGGER.info("Primary LLM image analysis succeeded");
                // Primary succeeded, return the answer (don't try fallback)
                return cleanJsonFormatting(answer);
            } catch (RuntimeException e) {
                LOGGER.warn("Primary LLM image analysis failed: {}", e.getMessage(), e);
                primaryException = e;
                // Continue to try fallback
            }
        }

        // If Primary LLM failed or not configured, try Fallback LLM
        if (fallbackApiKey != null && !fallbackApiKey.trim().isEmpty()) {
            try {
                boolean useClaude = (fallbackLlm != null && fallbackLlm.equals(CLAUDE));

                LOGGER.info("Trying Fallback LLM for image analysis: {}", useClaude ? "Claude" : "OpenAI");

                if (useClaude) {
                    ClaudeService claudeService = new ClaudeService(fallbackApiKey);
                    answer = claudeService.getAnswerFromImages(base64Images, context, question, temperature, top_p, top_k, max_token);
                } else {
                    OpenAiService openAiService = new OpenAiService(fallbackApiKey);
                    answer = openAiService.getAnswerFromImages(base64Images, context, question, temperature, top_p, top_k, max_token);
                }

                LOGGER.info("Fallback LLM image analysis succeeded");
                return cleanJsonFormatting(answer);
            } catch (RuntimeException e) {
                LOGGER.error("Fallback LLM image analysis also failed: {}", e.getMessage(), e);
                throw new RuntimeException("Unable to process your request at this time." + e.getMessage());

            }
        }

        // If we get here, primary failed and no fallback is configured
        if (primaryException != null) {
            // Log the technical details
            LOGGER.error("LLM image analysis request failed (no fallback configured): {}", primaryException.getMessage(), primaryException);
            // Throw generic user-friendly message
            throw new RuntimeException("Unable to process your request at this time." + primaryException.getMessage());

        }

        // This should never happen due to the validation at the beginning
        throw new IllegalStateException("No LLM API key configured for image analysis");
    }

    /**
     * Generates an image using OpenAI's DALL-E based on the provided text prompt.
     * This method only supports OpenAI image generation (DALL-E 3).
     * <p>
     * The method will first try to use the Primary LLM if it's configured as OpenAI.
     * If Primary is not OpenAI or fails, it will fall back to the Fallback LLM if it's configured as OpenAI.
     * <p>
     * The generated image is:
     * 1. Created via OpenAI's image generation API (DALL-E 3)
     * 2. Downloaded from the returned URL
     * 3. Resized to 256x256 pixels
     * 4. Uploaded to the file repository
     * 5. Returns the media ID for the uploaded image
     *
     * @param prompt the text description of the image to generate
     * @return the media ID of the generated and uploaded image
     * @throws RuntimeException if image generation fails or if no valid OpenAI configuration is found
     */
    public String generateImageFromLLM(String prompt) {
        // Validate that we have the necessary dependencies
        if (self == null || self.getAttributes() == null) {
            throw new IllegalStateException("LLMService is not properly initialized. Please ensure the extension is configured correctly.");
        }

        if (fileRepository == null) {
            throw new IllegalStateException("FileRepository is not configured. Cannot store generated images.");
        }

        Map<String, Object> attributes = self.getAttributes();

        // Try Primary LLM first if it's OpenAI
        String primaryLlm = attributes.get(PRIMARY_LLM) != null ? attributes.get(PRIMARY_LLM).toString() : null;
        String primaryApiKey = attributes.get(PRIMARY_LLM_API_KEY) != null ?
                attributes.get(PRIMARY_LLM_API_KEY).toString().trim() : null;

        if (primaryLlm != null && primaryLlm.equalsIgnoreCase(OPENAI) && primaryApiKey != null && !primaryApiKey.isEmpty()) {
            try {
                LOGGER.info("Attempting image generation with Primary OpenAI LLM");
                return generateImageWithAPI(prompt, primaryApiKey);
            } catch (Exception e) {
                LOGGER.warn("Primary OpenAI LLM image generation failed: {}", e.getMessage());
                // Continue to fallback if primary fails
            }
        }

        // If primary is not OpenAI or failed, try Fallback LLM if it's OpenAI
        String fallbackLlm = attributes.get(FALLBACK_LLM) != null ? attributes.get(FALLBACK_LLM).toString() : null;
        String fallbackApiKey = attributes.get(FALLBACK_LLM_API_KEY) != null ?
                attributes.get(FALLBACK_LLM_API_KEY).toString().trim() : null;

        if (fallbackLlm != null && fallbackLlm.equalsIgnoreCase(OPENAI) && fallbackApiKey != null && !fallbackApiKey.isEmpty()) {
            try {
                LOGGER.info("Attempting image generation with Fallback OpenAI LLM");
                return generateImageWithAPI(prompt, fallbackApiKey);
            } catch (Exception e) {
                LOGGER.error("Fallback OpenAI LLM image generation failed: {}", e.getMessage(), e);
                throw new RuntimeException("Image generation failed with both Primary and Fallback LLMs. Please check your OpenAI API keys and try again.");
            }
        }

        // If we get here, no valid OpenAI configuration was found
        String errorMsg = "Image generation requires OpenAI configuration. " +
                "Please ensure either Primary or Fallback LLM is set to OpenAI with a valid API key.";
        LOGGER.error(errorMsg);
        throw new IllegalStateException(errorMsg);
    }

    /**
     * Helper method to generate an image using the specified OpenAI API key.
     *
     * @param prompt the text description of the image to generate
     * @param apiKey the OpenAI API key to use for the request
     * @return the media ID of the generated and uploaded image
     * @throws RuntimeException if image generation fails
     */
    private String generateImageWithAPI(String prompt, String apiKey) {
        try {
            ImageGenerator imageGenerator = ImageGenerator.getConnection(apiKey);
            LOGGER.info("Generating image with prompt: {}", prompt);
            String mediaId = imageGenerator.generateIcon(prompt, fileRepository);

            if (mediaId == null || mediaId.isEmpty()) {
                throw new RuntimeException("Image generation failed. The image may not have been generated successfully.");
            }

            LOGGER.info("Image generated successfully with media ID: {}", mediaId);
            return mediaId;
        } catch (Exception e) {
            LOGGER.error("Error in generateImageWithAPI: {}", e.getMessage(), e);
            throw new RuntimeException("Image generation failed: " + e.getMessage(), e);
        }
    }

    /**
     * Split a line of text in lines no longer than maxLength characters
     *
     * @param stringToSplit the line of text to split
     * @param maxLength     the maximum length of each resulting line of text
     * @return A List of strings representing the split text
     */
    public static List<String> splitString(String stringToSplit, int maxLength) {
        String text = stringToSplit;
        List<String> lines = new ArrayList<>();
        while (text.length() > maxLength) {
            int spaceAt = maxLength - 1;
            // find the last space before the maxLength
            for (int i = maxLength - 1; i > 0; i--) {
                if (Character.isWhitespace(text.charAt(i))) {
                    spaceAt = i;
                    break;
                }
            }
            lines.add(text.substring(0, spaceAt));
            text = text.substring(spaceAt + 1);
        }
        lines.add(text);
        return lines;
    }


    /**
     * Cleans up JSON markdown formatting from LLM responses.
     * Removes ```json and ``` markers that some LLMs add around JSON responses.
     *
     * @param answer the raw LLM response
     * @return the cleaned response with JSON formatting removed
     */
    private String cleanJsonFormatting(String answer) {
        LOGGER.info("LLM response: {}", answer);
        if (answer != null && answer.startsWith("```json")) {
            return answer.replaceAll("```json", "").replace("```", "");
        }
        return answer;
    }
}
