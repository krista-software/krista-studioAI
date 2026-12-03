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

package app.krista.extensions.ai.studio_ai;

import app.krista.extension.executor.Invoker;
import app.krista.extension.impl.anno.*;
import app.krista.extension.request.ExecutionMode;
import app.krista.extensions.ai.studio_ai.service.ClaudeService;
import app.krista.extensions.ai.studio_ai.service.OpenAiService;
import app.krista.extensions.ai.studio_ai.utils.FieldAttributesCache;
import app.krista.model.field.spi.FieldMetadataProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.inject.Inject;
import javax.inject.Named;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.Constants.*;

@Java(version = Java.Version.JAVA_21)
@Extension(version = "2.6.3", name = "Studio AI", supportingModes = ExecutionMode.LIVE)
@StaticResource(path = "docs", file = "docs")
@Field.PickOne(value = PRIMARY_LLM, values = {CLAUDE, OPENAI}, order = 1)
@Field.Text(value = PRIMARY_LLM_API_KEY, isSecured = true, order = 2)
@Field.PickOne(value = FALLBACK_LLM, values = {CLAUDE, OPENAI}, order = 3, required = false)
@Field.Text(value = FALLBACK_LLM_API_KEY, isSecured = true, order = 4, required = false)
public class StudioAIExtension {
 
    private static final Logger LOGGER = LoggerFactory.getLogger(StudioAIExtension.class);
    private static final String TEST_QUERY = "Hello";
    private static final String TEST_SYSTEM_PROMPT = "You are a helpful assistant.";

    private final Invoker self;
    private final FieldMetadataProvider fieldMetadataProvider;

    @Inject
    public StudioAIExtension(@Named("self") Invoker self, FieldMetadataProvider fieldMetadataProvider) {
        this.self = self;
        this.fieldMetadataProvider = fieldMetadataProvider;
    }

    /**
     * Called when the invoker is loaded.
     * Initializes the field attributes cache to avoid repeated calls to FieldMetadataProvider.
     */
    @InvokerRequest(InvokerRequest.Type.INVOKER_LOADED)
    public void onInvokerLoaded() {
        LOGGER.info("Invoker loaded - initializing field attributes cache...");
        FieldAttributesCache.initialize(fieldMetadataProvider);
        LOGGER.info("Field attributes cache initialization complete");
    }

    /**
     * Provides custom tabs for the extension UI.
     * Adds a Documentation tab that points to the static documentation resources.
     *
     * @return a map containing tab names and their corresponding paths
     */
    @InvokerRequest(InvokerRequest.Type.CUSTOM_TABS)
    public Map<String, String> customTabs() {
        return Map.of("Documentation", "static/docs");
    }

    /**
     * Validates attributes when they are being set in the extension configuration.
     * Makes actual API calls to verify the API keys are valid.
     *
     * @param newAttributes the new attributes to validate
     * @throws IllegalArgumentException if Primary LLM is not configured properly or API key is invalid
     */
    @InvokerRequest(InvokerRequest.Type.VALIDATE_ATTRIBUTES)
    public void validateAttributes(Map<String, Object> newAttributes) {
        LOGGER.info("Validating LLM configuration attributes...");
        validateAndTestLLMConfiguration(newAttributes);
        LOGGER.info("LLM configuration validation passed successfully");
    }

    /**
     * Tests the LLM configuration by validating that Primary LLM is configured with an API key.
     * Primary LLM is required. Fallback LLM is optional.
     * Makes actual API calls to verify the API keys are valid.
     *
     * @throws IllegalArgumentException if Primary LLM is not configured properly or API key is invalid
     */
    @InvokerRequest(InvokerRequest.Type.TEST_CONNECTION)
    public void testConnection() {
        LOGGER.info("Testing LLM configuration...");

        if (self == null || self.getAttributes() == null) {
            throw new IllegalArgumentException("StudioAI extension is not properly initialized. Please configure the extension.");
        }

        validateAndTestLLMConfiguration(self.getAttributes());
        LOGGER.info("LLM configuration test passed successfully");
    }

    /**
     * Validates and tests LLM configuration by making actual API calls.
     * Primary LLM is required. Fallback LLM is optional.
     *
     * @param attributes the attributes map containing LLM configuration
     * @throws IllegalArgumentException if Primary LLM is not configured properly or API key is invalid
     */
    private void validateAndTestLLMConfiguration(Map<String, Object> attributes) {
        if (attributes == null) {
            throw new IllegalArgumentException("Attributes cannot be null. Please configure the extension.");
        }

        // Validate and test Primary LLM (required)
        validateAndTestPrimaryLLM(attributes);

        // Validate and test Fallback LLM (optional)
        validateAndTestFallbackLLM(attributes);
    }

    /**
     * Validates and tests Primary LLM configuration.
     * Primary LLM is required and must be configured with an API key.
     *
     * @param attributes the attributes map containing LLM configuration
     * @throws IllegalArgumentException if Primary LLM is not configured properly or API key is invalid
     */
    private void validateAndTestPrimaryLLM(Map<String, Object> attributes) {
        String primaryLLM = getAttributeAsString(attributes, PRIMARY_LLM);
        String primaryApiKey = getAttributeAsString(attributes, PRIMARY_LLM_API_KEY);

        if (primaryLLM == null || primaryApiKey == null) {
            throw new IllegalArgumentException(
                    "Primary LLM is not configured. Please configure Primary LLM and Primary LLM API Key in the extension setup page."
            );
        }

        LOGGER.info("Primary LLM configured: {}", primaryLLM);
        testLLMApiKey(primaryLLM, primaryApiKey, "Primary");
    }

    /**
     * Validates and tests Fallback LLM configuration if present.
     * Fallback LLM is optional but if configured, both LLM type and API key must be provided.
     *
     * @param attributes the attributes map containing LLM configuration
     * @throws IllegalArgumentException if Fallback LLM API key is invalid
     */
    private void validateAndTestFallbackLLM(Map<String, Object> attributes) {
        String fallbackLLM = getAttributeAsString(attributes, FALLBACK_LLM);
        String fallbackApiKey = getAttributeAsString(attributes, FALLBACK_LLM_API_KEY);

        boolean hasFallbackLLM = fallbackLLM != null;
        boolean hasFallbackApiKey = fallbackApiKey != null;

        if (hasFallbackLLM && hasFallbackApiKey) {
            LOGGER.info("Fallback LLM configured: {}", fallbackLLM);
            testLLMApiKey(fallbackLLM, fallbackApiKey, "Fallback");
        }
    }

    /**
     * Gets an attribute value as a trimmed string, or null if not present or empty.
     *
     * @param attributes the attributes map
     * @param key        the attribute key
     * @return the trimmed string value, or null if not present or empty
     */
    private String getAttributeAsString(Map<String, Object> attributes, String key) {
        Object value = attributes.get(key);
        if (value == null) {
            return null;
        }
        String stringValue = value.toString().trim();
        return stringValue.isEmpty() ? null : stringValue;
    }

    /**
     * Tests an LLM API key by making an actual API call.
     *
     * @param llmType  the LLM type (OpenAI or Claude)
     * @param apiKey   the API key to test
     * @param llmLabel the label for logging (Primary or Fallback)
     * @throws IllegalArgumentException if the API call fails
     */
    private void testLLMApiKey(String llmType, String apiKey, String llmLabel) {
        try {
            String response = callLLMService(llmType, apiKey, llmLabel);

            if (response == null || response.trim().isEmpty()) {
                throw new IllegalArgumentException(
                        llmLabel + " LLM API test failed: No response received from " + llmType
                );
            }

            LOGGER.info("{} LLM API key validated successfully", llmLabel);
        } catch (RuntimeException e) {
            LOGGER.error("{} LLM API test failed: {}", llmLabel, e.getMessage());
            throw new IllegalArgumentException(
                    llmLabel + " LLM API test failed: " + e.getMessage()
            );
        }
    }

    /**
     * Calls the appropriate LLM service based on the LLM type.
     *
     * @param llmType  the LLM type (OpenAI or Claude)
     * @param apiKey   the API key to use
     * @param llmLabel the label for error messages (Primary or Fallback)
     * @return the response from the LLM
     * @throws IllegalArgumentException if the LLM type is not supported
     */
    private String callLLMService(String llmType, String apiKey, String llmLabel) {
        if (OPENAI.equals(llmType)) {
            OpenAiService openAiService = new OpenAiService(apiKey);
            return openAiService.getAnswerFromOpenAi(TEST_QUERY, TEST_SYSTEM_PROMPT);
        } else if (CLAUDE.equals(llmType)) {
            ClaudeService claudeService = new ClaudeService(apiKey);
            return claudeService.getAnswerFromClaude(TEST_QUERY, TEST_SYSTEM_PROMPT);
        } else {
            throw new IllegalArgumentException(
                    "Unsupported " + llmLabel + " LLM: " + llmType + ". Supported values are: " + OPENAI + ", " + CLAUDE
            );
        }
    }
}
