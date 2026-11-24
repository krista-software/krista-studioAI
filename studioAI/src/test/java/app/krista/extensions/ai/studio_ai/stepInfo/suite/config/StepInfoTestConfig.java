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

package app.krista.extensions.ai.studio_ai.stepInfo.suite.config;

import app.krista.extensions.ai.studio_ai.config.TestConfiguration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.util.Properties;

/**
 * Configuration for the Generate Step Info test suite.
 *
 * <p>Reads {@code test.llm.mode} and {@code test.llm.provider} from {@code test.properties}.
 * The same property keys are shared with other StudioAI suites (solveAProblem, agentContent,
 * conversationContent) so flipping mode in one place affects them all.</p>
 *
 * <p>Modes:</p>
 * <ul>
 *   <li><b>mock</b> (default): {@code LLMService} is mocked. Free, fast, deterministic.</li>
 *   <li><b>real</b>: {@code LLMService} makes actual API calls. Costs money, slower.</li>
 * </ul>
 *
 * <p>API keys are resolved by {@link TestConfiguration} (test.properties first, env-var fallback).</p>
 */
public final class StepInfoTestConfig {

    private static final Logger LOGGER = LoggerFactory.getLogger(StepInfoTestConfig.class);

    private static final String PROPERTIES_FILE = "test.properties";
    private static final String MODE_KEY = "test.llm.mode";
    private static final String PROVIDER_KEY = "test.llm.provider";

    private static volatile StepInfoTestConfig INSTANCE;

    private final String mode;
    private final String provider;

    private StepInfoTestConfig() {

        Properties props = loadProperties();
        this.mode = props.getProperty(MODE_KEY, "mock").trim().toLowerCase();
        this.provider = props.getProperty(PROVIDER_KEY, "Claude").trim();
        LOGGER.info("StepInfoTestConfig initialized — mode: {}, provider: {}", mode, provider);
    }

    /**
     * Returns the singleton instance, creating it on first call.
     *
     * @return the shared StepInfoTestConfig instance
     */
    public static StepInfoTestConfig getInstance() {

        if (INSTANCE == null) {
            synchronized (StepInfoTestConfig.class) {
                if (INSTANCE == null) {
                    INSTANCE = new StepInfoTestConfig();
                }
            }
        }
        return INSTANCE;
    }

    /**
     * Returns {@code true} when tests should use a mocked LLM (default).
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
     * Returns the API key for the configured provider.
     *
     * @return API key string for the configured provider, or {@code null} if unavailable
     */
    public String getApiKey() {

        return getApiKeyForProvider(provider);
    }

    /**
     * Returns the API key for a specific provider, regardless of the configured default.
     * Used by parameterized tests that switch providers mid-suite.
     *
     * @param targetProvider "Claude" or "OpenAI"
     * @return API key string for the requested provider, or {@code null} if unavailable
     */
    public String getApiKeyForProvider(String targetProvider) {

        TestConfiguration testConfig = TestConfiguration.getInstance();
        if ("Claude".equalsIgnoreCase(targetProvider)) {
            return testConfig.getClaudeApiKey();
        }
        return testConfig.getOpenAiApiKey();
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
}
