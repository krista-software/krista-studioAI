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

import app.krista.extensions.ai.studio_ai.config.TestConfiguration;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests for OpenAiService and ClaudeService with custom parameters.
 * These tests verify that both services correctly handle ASK_LLM and ASK_LLM_2 requests
 * with default and custom temperature, top_p, top_k, and max_tokens settings.
 */
@Disabled("Enable only when you have valid API keys configured in test.properties")
class LLMServiceIntegrationTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(LLMServiceIntegrationTest.class);
    private static final TestConfiguration config = TestConfiguration.getInstance();
    private static final String OPENAI_API_KEY = config.getOpenAiApiKey();
    private static final String CLAUDE_API_KEY = config.getClaudeApiKey();

    /**
     * Test OpenAI service with default parameters (ASK_LLM request).
     * This simulates the basic catalog request without custom settings.
     */
    @Test
    void testOpenAi_DefaultParameters() {
        OpenAiService openAiService = new OpenAiService(OPENAI_API_KEY);

        String systemPrompt = "You are a helpful assistant that provides concise answers.";
        String userPrompt = "What is 2 + 2?";

        String response = openAiService.getAnswerFromOpenAi(userPrompt, systemPrompt);

        assertNotNull(response, "Response should not be null");
        assertFalse(response.trim().isEmpty(), "Response should not be empty");

        LOGGER.info("OpenAI Default Response: {}", response);
        assertTrue(response.contains("4"), "Answer should contain '4'");
    }

    /**
     * Test OpenAI service with custom parameters (ASK_LLM_2 request).
     * This simulates the advanced catalog request with temperature, top_p, top_k, and max_tokens.
     */
    @Test
    void testOpenAi_CustomParameters() {
        OpenAiService openAiService = new OpenAiService(OPENAI_API_KEY);

        String systemPrompt = "You are a helpful assistant that provides concise answers.";
        String userPrompt = "What is 2 + 2?";

        // Custom parameters
        Double temperature = 0.5;  // More deterministic
        Double topP = 0.9;
        Double topK = 5.0;  // Ignored by OpenAI but accepted
        Integer maxTokens = 100;

        String response = openAiService.getAnswerFromOpenAi(
                userPrompt, systemPrompt, temperature, topP, topK, maxTokens
        );

        assertNotNull(response, "Response should not be null");
        assertFalse(response.trim().isEmpty(), "Response should not be empty");

        LOGGER.info("OpenAI Custom Response: {}", response);
        assertTrue(response.contains("4"), "Answer should contain '4'");
    }

    /**
     * Test OpenAI service with partial custom parameters (some null).
     * Null parameters should use defaults from LlmConstants.
     */
    @Test
    void testOpenAi_PartialCustomParameters() {
        OpenAiService openAiService = new OpenAiService(OPENAI_API_KEY);

        String systemPrompt = "You are a helpful assistant.";
        String userPrompt = "Say 'Hello'";

        // Only set temperature, others will use defaults
        String response = openAiService.getAnswerFromOpenAi(
                userPrompt, systemPrompt, 0.3, null, null, null
        );

        assertNotNull(response, "Response should not be null");
        assertFalse(response.trim().isEmpty(), "Response should not be empty");

        LOGGER.info("OpenAI Partial Custom Response: {}", response);
        assertTrue(response.toLowerCase().contains("hello"), "Answer should contain 'hello'");
    }

    /**
     * Test Claude service with default parameters (ASK_LLM request).
     */
    @Test
    void testClaude_DefaultParameters() {
        ClaudeService claudeService = new ClaudeService(CLAUDE_API_KEY);

        String systemPrompt = "You are a helpful assistant that provides concise answers.";
        String userPrompt = "What is 2 + 2?";

        String answer = claudeService.getAnswerFromClaude(userPrompt, systemPrompt);

        assertNotNull(answer, "Response should not be null");
        assertFalse(answer.trim().isEmpty(), "Response should not be empty");
        assertFalse(answer.trim().isEmpty(), "Response should not be empty");

        LOGGER.info("Claude Default Response: {}", answer);
        assertTrue(answer.contains("4"), "Answer should contain '4'");
    }

    /**
     * Test Claude service with custom parameters (ASK_LLM_2 request).
     */
    @Test
    void testClaude_CustomParameters() {
        ClaudeService claudeService = new ClaudeService(CLAUDE_API_KEY);

        String systemPrompt = "You are a helpful assistant that provides concise answers.";
        String userPrompt = "What is 2 + 2?";

        // Custom parameters
        Double temperature = 0.5;
        Double topP = 0.9;
        Double topK = 5.0;
        Integer maxTokens = 100;

        String answer = claudeService.getAnswerFromClaude(
                userPrompt, systemPrompt, temperature, topK, maxTokens
        );

        assertNotNull(answer, "Response should not be null");
        assertFalse(answer.trim().isEmpty(), "Response should not be empty");
        assertFalse(answer.trim().isEmpty(), "Response should not be empty");

        LOGGER.info("Claude Custom Response: {}", answer);
        assertTrue(answer.contains("4"), "Answer should contain '4'");
    }

    /**
     * Test Claude service with partial custom parameters.
     */
    @Test
    void testClaude_PartialCustomParameters() {
        ClaudeService claudeService = new ClaudeService(CLAUDE_API_KEY);

        String systemPrompt = "You are a helpful assistant.";
        String userPrompt = "Say 'Hello'";

        // Only set temperature and maxTokens, others will use defaults
        String response = claudeService.getAnswerFromClaude(
                userPrompt, systemPrompt, 0.3, null, 50
        );

        assertNotNull(response, "Response should not be null");
        assertFalse(response.trim().isEmpty(), "Response should not be empty");

        LOGGER.info("Claude Partial Custom Response: {}", response);
        assertTrue(response.toLowerCase().contains("hello"), "Answer should contain 'hello'");
    }

    /**
     * Test that both services produce consistent output format.
     */
    @Test
    void testBothServices_ConsistentOutputFormat() {
        OpenAiService openAiService = new OpenAiService(OPENAI_API_KEY);
        ClaudeService claudeService = new ClaudeService(CLAUDE_API_KEY);

        String systemPrompt = "You are a helpful assistant.";
        String userPrompt = "What is the capital of France?";

        String openAiResponse = openAiService.getAnswerFromOpenAi(userPrompt, systemPrompt);
        String claudeResponse = claudeService.getAnswerFromClaude(userPrompt, systemPrompt);

        // Both should have valid responses
        assertNotNull(openAiResponse);
        assertFalse(openAiResponse.trim().isEmpty());
        assertNotNull(claudeResponse);
        assertFalse(claudeResponse.trim().isEmpty());

        LOGGER.info("OpenAI Answer: {}", openAiResponse);
        LOGGER.info("Claude Answer: {}", claudeResponse);

        // Both should mention Paris
        assertTrue(openAiResponse.toLowerCase().contains("paris"));
        assertTrue(claudeResponse.toLowerCase().contains("paris"));
    }

    /**
     * Test extreme parameter values to ensure proper handling.
     */
    @Test
    void testOpenAi_ExtremeParameters() {
        OpenAiService openAiService = new OpenAiService(OPENAI_API_KEY);

        String systemPrompt = "You are a helpful assistant.";
        String userPrompt = "Say 'OK'";

        // Very low temperature (deterministic)
        String response1 = openAiService.getAnswerFromOpenAi(
                userPrompt, systemPrompt, 0.0, null, null, null
        );
        assertNotNull(response1);

        // Very high temperature (creative)
        String response2 = openAiService.getAnswerFromOpenAi(
                userPrompt, systemPrompt, 1.0, null, null, null
        );
        assertNotNull(response2);

        // Very low max tokens
        String response3 = openAiService.getAnswerFromOpenAi(
                userPrompt, systemPrompt, null, null, null, 10
        );
        assertNotNull(response3);

        LOGGER.info("All extreme parameter tests passed");
    }

    /**
     * Test extreme parameter values for Claude.
     */
    @Test
    void testClaude_ExtremeParameters() {
        ClaudeService claudeService = new ClaudeService(CLAUDE_API_KEY);

        String systemPrompt = "You are a helpful assistant.";
        String userPrompt = "Say 'OK'";

        // Very low temperature (deterministic)
        String response1 = claudeService.getAnswerFromClaude(
                userPrompt, systemPrompt, 0.0, null, null
        );
        assertNotNull(response1);

        // Very high temperature (creative)
        String response2 = claudeService.getAnswerFromClaude(
                userPrompt, systemPrompt, 1.0, null, null
        );
        assertNotNull(response2);

        // Very low max tokens
        String response3 = claudeService.getAnswerFromClaude(
                userPrompt, systemPrompt, null, null, 10
        );
        assertNotNull(response3);

        LOGGER.info("All extreme parameter tests passed for Claude");
    }
}

