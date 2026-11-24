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

package app.krista.extensions.ai.studio_ai.regression;

import app.krista.extensions.ai.studio_ai.config.TestConfiguration;
import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import app.krista.extensions.ai.studio_ai.dto.ConversationMessage;
import app.krista.extensions.ai.studio_ai.service.ClaudeService;
import app.krista.extensions.ai.studio_ai.service.OpenAiService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Assumptions;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Base class for all prompt-regression tests.
 *
 * <p>Provides:</p>
 * <ul>
 *   <li>LLM service initialisation from {@link TestConfiguration}</li>
 *   <li>Provider-agnostic invocation helpers for single-turn and multi-turn calls</li>
 *   <li>JSON cleaning (strips markdown code fences that some models emit)</li>
 *   <li>Graceful skip when API keys are absent so the build stays green on
 *       machines without credentials</li>
 * </ul>
 *
 * <p>Sub-classes select their provider at construction time by setting
 * {@link #useOpenAi}. The default is {@code false} (Claude), matching the
 * production primary LLM. Set to {@code true} in test classes that specifically
 * exercise the OpenAI path.</p>
 *
 * <h3>Key conventions enforced here</h3>
 * <ul>
 *   <li>All LLM responses are returned as raw strings; sub-classes parse them.</li>
 *   <li>JSON clean-up always runs so tests are not fragile against markdown wrapping.</li>
 *   <li>{@link #assumeApiKeyAvailable()} must be called in every {@code @BeforeAll}
 *       that needs a real API call; it performs a JUnit 5 assumption so the test is
 *       skipped (not failed) when credentials are missing.</li>
 * </ul>
 */
public abstract class RegressionTestBase {

    protected static final Logger LOGGER = LoggerFactory.getLogger(RegressionTestBase.class);
    protected static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    protected static final TestConfiguration CONFIG = TestConfiguration.getInstance();

    /**
     * When {@code false} (default), tests use Claude.
     * When {@code true}, tests use OpenAI.
     * Sub-classes may override this constant.
     */
    protected static final boolean USE_OPENAI = false;

    // Services are populated lazily in initServices(); declared protected so
    // sub-classes can access them directly when needed.
    protected static ClaudeService claudeService;
    protected static OpenAiService openAiService;

    // -----------------------------------------------------------------------
    // Initialisation helpers
    // -----------------------------------------------------------------------

    /**
     * Asserts that the required API key is present; skips the test suite gracefully
     * (via JUnit 5 assumption) when credentials are not configured.
     *
     * <p>Call this in a {@code @BeforeAll} method of every test class that makes
     * real API calls:</p>
     * <pre>{@code
     * @BeforeAll
     * static void setUpSuite() {
     *     assumeApiKeyAvailable();
     *     if (USE_OPENAI) {
     *         openAiService = new OpenAiService(CONFIG.getOpenAiApiKey());
     *     } else {
     *         claudeService = new ClaudeService(CONFIG.getClaudeApiKey());
     *     }
     * }
     * }</pre>
     */
    protected static void assumeApiKeyAvailable() {
        if (USE_OPENAI) {
            Assumptions.assumeTrue(
                    CONFIG.hasOpenAiKey(),
                    "OPENAI_API_KEY not set — skipping OpenAI regression tests"
            );
        } else {
            Assumptions.assumeTrue(
                    CONFIG.hasClaudeKey(),
                    "ANTHROPIC_API_KEY not set — skipping Claude regression tests"
            );
        }
    }

    /**
     * Initialises the appropriate LLM service based on the {@link #USE_OPENAI} flag.
     * Safe to call multiple times; subsequent calls are no-ops if the service is
     * already initialised.
     */
    protected static void initServices() {
        assumeApiKeyAvailable();
        if (USE_OPENAI && openAiService == null) {
            openAiService = new OpenAiService(CONFIG.getOpenAiApiKey());
            LOGGER.info("Regression suite using OpenAI");
        } else if (!USE_OPENAI && claudeService == null) {
            claudeService = new ClaudeService(CONFIG.getClaudeApiKey());
            LOGGER.info("Regression suite using Claude");
        }
    }

    // -----------------------------------------------------------------------
    // Single-turn LLM invocation
    // -----------------------------------------------------------------------

    /**
     * Calls the configured LLM with a user prompt and an optional system prompt.
     * Strips markdown code fences from the response automatically.
     *
     * @param userPrompt   the user message / query
     * @param systemPrompt the system context, or {@code null} for none
     * @return cleaned LLM response string
     */
    protected static String callLlm(String userPrompt, String systemPrompt) {
        String raw;
        if (USE_OPENAI) {
            raw = openAiService.getAnswerFromOpenAi(userPrompt, systemPrompt);
        } else {
            raw = claudeService.getAnswerFromClaude(userPrompt, systemPrompt);
        }
        return cleanJson(raw);
    }

    // -----------------------------------------------------------------------
    // Multi-turn LLM invocation (conversation)
    // -----------------------------------------------------------------------

    /**
     * Calls the configured LLM with a multi-turn conversation history.
     * Used to simulate Phase 1 analysis across multiple question/answer turns.
     *
     * @param systemPrompt the static system prompt
     * @param messages     the ordered conversation history
     * @return cleaned LLM response string
     */
    protected static String callLlmConversation(String systemPrompt, List<ConversationMessage> messages) {
        String raw;
        if (USE_OPENAI) {
            raw = openAiService.getAnswerFromOpenAiWithConversation(
                    systemPrompt, messages, null, null, null, null);
        } else {
            raw = claudeService.getAnswerFromClaudeWithConversation(
                    systemPrompt, messages, null, null, null);
        }
        return cleanJson(raw);
    }

    // -----------------------------------------------------------------------
    // JSON parsing
    // -----------------------------------------------------------------------

    /**
     * Parses a JSON string into a {@link JsonNode}.
     * Throws {@link AssertionError} with a descriptive message if parsing fails,
     * so failures are reported as test failures rather than cryptic exceptions.
     *
     * @param json the raw JSON string (may contain markdown fences)
     * @param contextLabel a short description used in the error message
     * @return parsed JsonNode
     */
    protected static JsonNode parseJson(String json, String contextLabel) {
        String cleaned = cleanJson(json);
        try {
            return OBJECT_MAPPER.readTree(cleaned);
        } catch (Exception e) {
            throw new AssertionError(
                    contextLabel + ": LLM response is not valid JSON.\nRaw: " + json
                            + "\nCleaned: " + cleaned,
                    e
            );
        }
    }

    // -----------------------------------------------------------------------
    // Context-variable builders
    // -----------------------------------------------------------------------

    /**
     * Creates a single {@link AIContextVariable} with no metadata and no sub-variables.
     *
     * @param name      variable name as shown in the workflow
     * @param fieldType e.g. "Text", "Number", "Date"
     * @return a new AIContextVariable
     */
    protected static AIContextVariable var(String name, String fieldType) {
        return new AIContextVariable(name, fieldType, "current", new HashMap<>(), new ArrayList<>());
    }

    /**
     * Creates a single {@link AIContextVariable} with metadata and no sub-variables.
     *
     * @param name      variable name
     * @param fieldType e.g. "Text"
     * @param metadata  key-value metadata map
     * @return a new AIContextVariable
     */
    protected static AIContextVariable varWithMeta(String name, String fieldType, Map<String, Object> metadata) {
        return new AIContextVariable(name, fieldType, "current", metadata, new ArrayList<>());
    }

    /**
     * Creates an entity-type {@link AIContextVariable} with sub-fields.
     *
     * @param name      entity variable name
     * @param subFields the fields that belong to this entity
     * @return a new AIContextVariable with fieldType "Entity"
     */
    protected static AIContextVariable entityVar(String name, List<AIContextVariable> subFields) {
        return new AIContextVariable(name, "Entity", "current", new HashMap<>(), subFields);
    }

    // -----------------------------------------------------------------------
    // Options builders
    // -----------------------------------------------------------------------

    /**
     * Builds an options map containing roles only — the minimal options required
     * by step types that support role-based messaging.
     *
     * @param roleNames one or more role names (e.g. "Customer", "Agent")
     * @return options map with a {@code "roles"} key
     */
    protected static Map<String, Object> rolesOptions(String... roleNames) {
        Map<String, String> roles = new HashMap<>();
        for (String role : roleNames) {
            roles.put(role, role);
        }
        Map<String, Object> options = new HashMap<>();
        options.put("roles", roles);
        return options;
    }

    /**
     * Builds an options map for a request-based step type (Ask A System, System Trigger).
     * The map contains an empty {@code "requests"} entry as a placeholder.
     *
     * @return options map with an empty {@code "requests"} key
     */
    protected static Map<String, Object> requestsOptions() {
        Map<String, Object> options = new HashMap<>();
        options.put("requests", new HashMap<>());
        return options;
    }

    // -----------------------------------------------------------------------
    // JSON string cleaning
    // -----------------------------------------------------------------------

    /**
     * Strips markdown code fences ({@code ```json ... ```}) from an LLM response.
     * Some models emit these even when instructed to produce raw JSON.
     *
     * @param raw the raw LLM response
     * @return the cleaned string with fences removed
     */
    protected static String cleanJson(String raw) {
        if (raw == null) {
            return "";
        }
        String cleaned = raw.trim();
        if (cleaned.startsWith("```json")) {
            cleaned = cleaned.substring(7).trim();
        } else if (cleaned.startsWith("```")) {
            cleaned = cleaned.substring(3).trim();
        }
        if (cleaned.endsWith("```")) {
            cleaned = cleaned.substring(0, cleaned.length() - 3).trim();
        }
        return cleaned;
    }
}
