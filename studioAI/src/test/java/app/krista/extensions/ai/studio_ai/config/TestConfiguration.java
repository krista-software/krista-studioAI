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

package app.krista.extensions.ai.studio_ai.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * Test configuration singleton that reads API keys and settings from {@code test.properties}.
 *
 * <p>The file is expected at {@code src/test/resources/test.properties} with the following keys:</p>
 * <pre>
 * openai.api.key=sk-...
 * claude.api.key=sk-ant-...
 * </pre>
 *
 * <p>Priority: {@code test.properties} first (local dev), then environment variables (CI fallback):</p>
 * <ul>
 *   <li>{@code openai.api.key} in test.properties → used first; {@code OPENAI_API_KEY} env var → CI fallback</li>
 *   <li>{@code claude.api.key} in test.properties → used first; {@code ANTHROPIC_API_KEY} env var → CI fallback</li>
 * </ul>
 *
 * <p>Usage in tests:</p>
 * <pre>{@code
 * private static final TestConfiguration config = TestConfiguration.getInstance();
 * ClaudeService service = new ClaudeService(config.getClaudeApiKey());
 * }</pre>
 */
public final class TestConfiguration {

    private static final Logger LOGGER = LoggerFactory.getLogger(TestConfiguration.class);
    private static final String PROPERTIES_FILE = "test.properties";

    private static volatile TestConfiguration INSTANCE;

    private final String openAiApiKey;
    private final String claudeApiKey;

    private TestConfiguration() {
        Properties props = loadProperties();
        this.openAiApiKey = resolveKey(props, "openai.api.key", "OPENAI_API_KEY");
        this.claudeApiKey = resolveKey(props, "claude.api.key", "ANTHROPIC_API_KEY");
        logKeyStatus();
    }

    /**
     * Returns the singleton instance, creating it on first call.
     * Thread-safe via double-checked locking.
     *
     * @return the shared TestConfiguration instance
     */
    public static TestConfiguration getInstance() {
        if (INSTANCE == null) {
            synchronized (TestConfiguration.class) {
                if (INSTANCE == null) {
                    INSTANCE = new TestConfiguration();
                }
            }
        }
        return INSTANCE;
    }

    /**
     * Returns the OpenAI API key, or {@code null} if not configured.
     *
     * @return the OpenAI API key string, may be null
     */
    public String getOpenAiApiKey() {
        return openAiApiKey;
    }

    /**
     * Returns the Claude (Anthropic) API key, or {@code null} if not configured.
     *
     * @return the Claude API key string, may be null
     */
    public String getClaudeApiKey() {
        return claudeApiKey;
    }

    /**
     * Returns {@code true} if the OpenAI key is present and non-blank.
     *
     * @return whether the OpenAI key is available for use
     */
    public boolean hasOpenAiKey() {
        return openAiApiKey != null && !openAiApiKey.isBlank();
    }

    /**
     * Returns {@code true} if the Claude key is present and non-blank.
     *
     * @return whether the Claude key is available for use
     */
    public boolean hasClaudeKey() {
        return claudeApiKey != null && !claudeApiKey.isBlank();
    }

    // -----------------------------------------------------------------------
    // Private helpers
    // -----------------------------------------------------------------------

    private Properties loadProperties() {
        Properties props = new Properties();
        try (InputStream is = Thread.currentThread()
                .getContextClassLoader()
                .getResourceAsStream(PROPERTIES_FILE)) {
            if (is != null) {
                props.load(is);
                LOGGER.info("Loaded {}", PROPERTIES_FILE);
            } else {
                LOGGER.warn("{} not found on classpath — falling back to environment variables only", PROPERTIES_FILE);
            }
        } catch (IOException e) {
            LOGGER.warn("Failed to read {}: {} — falling back to environment variables only", PROPERTIES_FILE, e.getMessage());
        }
        return props;
    }

    /**
     * Resolves a configuration value, preferring test.properties (local dev)
     * and falling back to environment variable (CI pipelines).
     *
     * @param props   loaded properties
     * @param propKey property file key
     * @param envKey  environment variable name
     * @return resolved value or null
     */
    private String resolveKey(Properties props, String propKey, String envKey) {

        // Prefer test.properties (local dev)
        String propVal = props.getProperty(propKey);
        if (propVal != null && !propVal.isBlank()) {
            LOGGER.debug("Using {} from test.properties", propKey);
            return propVal.trim();
        }
        // Fall back to environment variable (CI)
        String envVal = System.getenv(envKey);
        if (envVal != null && !envVal.isBlank()) {
            LOGGER.debug("Using {} from environment variable", envKey);
            return envVal.trim();
        }
        return null;
    }

    private void logKeyStatus() {
        LOGGER.info("TestConfiguration initialized — OpenAI key: {}, Claude key: {}",
                openAiApiKey != null ? "present" : "MISSING",
                claudeApiKey != null ? "present" : "MISSING");
    }
}
