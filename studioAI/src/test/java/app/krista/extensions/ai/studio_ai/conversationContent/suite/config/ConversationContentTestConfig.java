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

package app.krista.extensions.ai.studio_ai.conversationContent.suite.config;

import app.krista.extensions.ai.studio_ai.config.TestConfiguration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.util.Properties;

/**
 * Configuration for the Generate Content for Conversation test suite.
 *
 * <p>Reads {@code test.llm.mode} and {@code test.llm.provider} from {@code test.properties}.
 * Same property keys as every other StudioAI suite — flipping mode in one place affects them all.</p>
 */
public final class ConversationContentTestConfig {

    private static final Logger LOGGER = LoggerFactory.getLogger(ConversationContentTestConfig.class);

    private static final String PROPERTIES_FILE = "test.properties";
    private static final String MODE_KEY = "test.llm.mode";
    private static final String PROVIDER_KEY = "test.llm.provider";

    private static volatile ConversationContentTestConfig INSTANCE;

    private final String mode;
    private final String provider;

    private ConversationContentTestConfig() {

        Properties props = loadProperties();
        this.mode = props.getProperty(MODE_KEY, "mock").trim().toLowerCase();
        this.provider = props.getProperty(PROVIDER_KEY, "Claude").trim();
        LOGGER.info("ConversationContentTestConfig initialized — mode: {}, provider: {}", mode, provider);
    }

    /**
     * Returns the singleton instance, creating it on first call.
     *
     * @return the shared ConversationContentTestConfig instance
     */
    public static ConversationContentTestConfig getInstance() {

        if (INSTANCE == null) {
            synchronized (ConversationContentTestConfig.class) {
                if (INSTANCE == null) {
                    INSTANCE = new ConversationContentTestConfig();
                }
            }
        }
        return INSTANCE;
    }

    /**
     * @return whether tests should mock the LLM service
     */
    public boolean isMockMode() {

        return "mock".equals(mode);
    }

    /**
     * @return the configured LLM provider name ("Claude" or "OpenAI")
     */
    public String getLlmProvider() {

        return provider;
    }

    /**
     * @return API key for the configured provider, or {@code null} if not present
     */
    public String getApiKey() {

        return getApiKeyForProvider(provider);
    }

    /**
     * @param targetProvider "Claude" or "OpenAI"
     * @return API key for the requested provider, or {@code null}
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
