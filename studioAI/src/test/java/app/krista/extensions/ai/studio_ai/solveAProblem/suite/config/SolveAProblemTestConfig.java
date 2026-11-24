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

package app.krista.extensions.ai.studio_ai.solveAProblem.suite.config;

import app.krista.extensions.ai.studio_ai.config.TestConfiguration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.util.Properties;

/**
 * Configuration for the Solve a Problem test suite.
 * Reads test.llm.mode and test.llm.provider from test.properties.
 *
 * <p>Modes:</p>
 * <ul>
 *   <li><b>mock</b> (default): LLMService is mocked. Free, fast, deterministic.</li>
 *   <li><b>real</b>: LLMService makes actual API calls. Costs money, slower.</li>
 * </ul>
 */
public final class SolveAProblemTestConfig {

    private static final Logger LOGGER = LoggerFactory.getLogger(SolveAProblemTestConfig.class);

    private static final String PROPERTIES_FILE = "test.properties";
    private static final String MODE_KEY = "test.llm.mode";
    private static final String PROVIDER_KEY = "test.llm.provider";

    private static volatile SolveAProblemTestConfig INSTANCE;

    private final String mode;
    private final String provider;

    private SolveAProblemTestConfig() {

        Properties props = loadProperties();
        this.mode = props.getProperty(MODE_KEY, "mock").trim().toLowerCase();
        this.provider = props.getProperty(PROVIDER_KEY, "Claude").trim();
        LOGGER.info("SolveAProblemTestConfig initialized — mode: {}, provider: {}", mode, provider);
    }

    public static SolveAProblemTestConfig getInstance() {

        if (INSTANCE == null) {
            synchronized (SolveAProblemTestConfig.class) {
                if (INSTANCE == null) {
                    INSTANCE = new SolveAProblemTestConfig();
                }
            }
        }
        return INSTANCE;
    }

    /**
     * Returns true if tests should use mocked LLM (default).
     */
    public boolean isMockMode() {

        return "mock".equals(mode);
    }

    /**
     * Returns the LLM provider name: "Claude" or "OpenAI".
     */
    public String getLlmProvider() {

        return provider;
    }

    /**
     * Returns the API key for the configured provider.
     */
    public String getApiKey() {

        return getApiKeyForProvider(provider);
    }

    /**
     * Returns the API key for a specific provider, regardless of configured default.
     * Used by parameterized tests that need to switch providers mid-suite.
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
