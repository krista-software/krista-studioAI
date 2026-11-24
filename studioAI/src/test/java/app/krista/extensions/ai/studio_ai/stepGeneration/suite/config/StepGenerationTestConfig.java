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

package app.krista.extensions.ai.studio_ai.stepGeneration.suite.config;

import app.krista.extensions.ai.studio_ai.config.TestConfiguration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.util.Properties;

/**
 * Configuration for the Step Generation test suite.
 *
 * <p>Reads {@code test.llm.mode} and {@code test.llm.provider} from {@code test.properties}.
 * The same property keys are shared with the other StudioAI suites (solveAProblem, stepInfo,
 * agentContent, conversationContent) so flipping the mode in one place affects them all.</p>
 *
 * <p>Modes:</p>
 * <ul>
 *   <li><b>mock</b> (default): {@code LLMService} is stubbed; tests are deterministic and free.</li>
 *   <li><b>real</b>: {@code LLMService} makes actual API calls to the configured provider.</li>
 * </ul>
 *
 * <p>The Step Generation suite also exposes a Haiku model id for the user-simulator that drives
 * multi-turn flows in real mode. Haiku reuses the Claude API key from {@code test.properties}.</p>
 *
 * <p>API keys are resolved by {@link TestConfiguration} (test.properties first, env-var fallback).
 * If the configured provider's key is absent in real mode, {@link #requireApiKey()} fails the
 * test with a precise message naming the missing property and the file to set it in.</p>
 */
public final class StepGenerationTestConfig {

    private static final Logger LOGGER = LoggerFactory.getLogger(StepGenerationTestConfig.class);

    private static final String PROPERTIES_FILE = "test.properties";
    private static final String MODE_KEY = "test.llm.mode";
    private static final String PROVIDER_KEY = "test.llm.provider";
    private static final String HAIKU_MODEL_KEY = "test.llm.haiku.model";
    private static final String MAX_TURNS_KEY = "test.stepGeneration.maxTurns";

    private static final String DEFAULT_MODE = "mock";
    private static final String DEFAULT_PROVIDER = "Claude";
    private static final String DEFAULT_HAIKU_MODEL = "claude-haiku-4-5-20251001";
    private static final int DEFAULT_MAX_TURNS = 5;

    private static volatile StepGenerationTestConfig INSTANCE;

    private final String mode;
    private final String provider;
    private final String haikuModel;
    private final int maxTurns;

    private StepGenerationTestConfig() {

        Properties props = loadProperties();
        this.mode = props.getProperty(MODE_KEY, DEFAULT_MODE).trim().toLowerCase();
        this.provider = props.getProperty(PROVIDER_KEY, DEFAULT_PROVIDER).trim();
        this.haikuModel = props.getProperty(HAIKU_MODEL_KEY, DEFAULT_HAIKU_MODEL).trim();
        this.maxTurns = parseInt(props.getProperty(MAX_TURNS_KEY), DEFAULT_MAX_TURNS);
        LOGGER.info("StepGenerationTestConfig initialized — mode: {}, provider: {}, haikuModel: {}, maxTurns: {}",
                mode, provider, haikuModel, maxTurns);
    }

    /**
     * Returns the singleton instance, creating it on first call.
     *
     * @return the shared configuration
     */
    public static StepGenerationTestConfig getInstance() {

        if (INSTANCE == null) {
            synchronized (StepGenerationTestConfig.class) {
                if (INSTANCE == null) {
                    INSTANCE = new StepGenerationTestConfig();
                }
            }
        }
        return INSTANCE;
    }

    /**
     * Returns {@code true} when tests should use a stubbed LLM (default).
     *
     * @return whether the suite is running in mock mode
     */
    public boolean isMockMode() {

        return "mock".equals(mode);
    }

    /**
     * Returns the configured LLM provider name.
     *
     * @return "Claude" or "OpenAI"
     */
    public String getLlmProvider() {

        return provider;
    }

    /**
     * Returns the Haiku model identifier used by the real-mode user-simulator.
     *
     * @return the Haiku model id
     */
    public String getHaikuModel() {

        return haikuModel;
    }

    /**
     * Returns the maximum number of bidirectional turns the suite tolerates before failing the
     * test with a "max-turn cap reached" diagnostic.
     *
     * @return the configured max-turn cap
     */
    public int getMaxTurns() {

        return maxTurns;
    }

    /**
     * Returns the API key for the configured provider, or {@code null} when absent.
     *
     * @return the resolved API key, or {@code null}
     */
    public String getApiKey() {

        return getApiKeyForProvider(provider);
    }

    /**
     * Returns the API key for a specific provider, regardless of the configured default.
     *
     * @param targetProvider "Claude" or "OpenAI"
     * @return the API key, or {@code null}
     */
    public String getApiKeyForProvider(String targetProvider) {

        TestConfiguration testConfig = TestConfiguration.getInstance();
        if ("Claude".equalsIgnoreCase(targetProvider)) {
            return testConfig.getClaudeApiKey();
        }
        return testConfig.getOpenAiApiKey();
    }

    /**
     * Verifies that an API key is available for the configured provider in real mode. Fails the
     * test with a precise message when the key is absent. Does nothing in mock mode.
     *
     * @throws AssertionError when running in real mode without an API key
     */
    public void requireApiKey() {

        if (isMockMode()) {
            return;
        }
        String key = getApiKey();
        if (key == null || key.isBlank()) {
            String propertyKey = "Claude".equalsIgnoreCase(provider) ? "claude.api.key" : "openai.api.key";
            String message = String.format(
                    "Step Generation tests are running in REAL mode but no API key is configured for provider '%s'. "
                            + "Set property '%s' in studioAI/src/test/resources/test.properties "
                            + "(format: %s=sk-...) or export the matching environment variable. "
                            + "To run tests without spending on real LLM calls, set 'test.llm.mode=mock' in the same file.",
                    provider, propertyKey, propertyKey);
            throw new AssertionError(message);
        }
    }

    private Properties loadProperties() {

        Properties props = new Properties();
        try (InputStream is = Thread.currentThread()
                .getContextClassLoader()
                .getResourceAsStream(PROPERTIES_FILE)) {
            if (is != null) {
                props.load(is);
            }
        } catch (Exception e) {
            LOGGER.warn("Could not load {}: {}", PROPERTIES_FILE, e.getMessage());
        }
        return props;
    }

    private static int parseInt(String value, int fallback) {

        if (value == null || value.isBlank()) {
            return fallback;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
