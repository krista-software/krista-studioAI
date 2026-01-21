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
 * Configuration manager for test environment settings.
 * Handles loading of sensitive data like API keys from properties files.
 */
public class TestConfiguration {
    
    private static final Logger LOGGER = LoggerFactory.getLogger(TestConfiguration.class);
    private static final String TEST_PROPERTIES_FILE = "test.properties";
    private static TestConfiguration instance;
    private final Properties properties;
    
    private TestConfiguration() {
        this.properties = loadProperties();
    }
    
    /**
     * Get singleton instance of TestConfiguration
     */
    public static synchronized TestConfiguration getInstance() {
        if (instance == null) {
            instance = new TestConfiguration();
        }
        return instance;
    }
    
    /**
     * Load properties from test.properties file with fallback to environment variables
     */
    private Properties loadProperties() {
        Properties props = new Properties();
        
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(TEST_PROPERTIES_FILE)) {
            if (input == null) {
                LOGGER.warn("Properties file '{}' not found in classpath. Using environment variables as fallback.", TEST_PROPERTIES_FILE);
                return loadFromEnvironment();
            }
            
            props.load(input);
            LOGGER.info("Successfully loaded configuration from {}", TEST_PROPERTIES_FILE);
            
            // Validate required properties
            validateRequiredProperties(props);
            
        } catch (IOException e) {
            LOGGER.error("Error loading properties file: {}", e.getMessage());
            LOGGER.info("Falling back to environment variables");
            return loadFromEnvironment();
        }
        
        return props;
    }
    
    /**
     * Fallback to environment variables if properties file is not available
     */
    private Properties loadFromEnvironment() {
        Properties envProps = new Properties();
        
        // OpenAI configuration
        setPropertyFromEnv(envProps, "openai.api.key", "OPENAI_API_KEY");

        // Claude configuration
        setPropertyFromEnv(envProps, "claude.api.key", "CLAUDE_API_KEY");

        return envProps;
    }
    
    /**
     * Set property from environment variable with optional default value
     */
    private void setPropertyFromEnv(Properties props, String propKey, String envKey, String defaultValue) {
        String value = System.getenv(envKey);
        if (value != null && !value.trim().isEmpty()) {
            props.setProperty(propKey, value);
        } else if (defaultValue != null) {
            props.setProperty(propKey, defaultValue);
        }
    }
    
    private void setPropertyFromEnv(Properties props, String propKey, String envKey) {
        setPropertyFromEnv(props, propKey, envKey, null);
    }
    
    /**
     * Validate that required properties are present
     */
    private void validateRequiredProperties(Properties props) {
        String[] requiredKeys = {"openai.api.key"};
        
        for (String key : requiredKeys) {
            String value = props.getProperty(key);
            if (value == null || value.trim().isEmpty() || value.equals("your-openai-api-key-here")) {
                LOGGER.warn("Required property '{}' is missing or has placeholder value", key);
            }
        }
    }
    
    /**
     * Get string property with fallback to environment variable
     */
    public String getProperty(String key) {
        String value = properties.getProperty(key);
        if (value == null || value.trim().isEmpty()) {
            LOGGER.debug("Property '{}' not found or empty", key);
            return null;
        }
        return value.trim();
    }
    
    /**
     * Get string property with default value
     */
    public String getProperty(String key, String defaultValue) {
        String value = getProperty(key);
        return value != null ? value : defaultValue;
    }
    
    /**
     * Get double property with default value
     */
    public Double getDoubleProperty(String key, Double defaultValue) {
        String value = getProperty(key);
        if (value == null) {
            return defaultValue;
        }
        
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException e) {
            LOGGER.warn("Invalid number format for property '{}': {}. Using default value: {}", key, value, defaultValue);
            return defaultValue;
        }
    }
    
    /**
     * Get integer property with default value
     */
    public Integer getIntProperty(String key, Integer defaultValue) {
        String value = getProperty(key);
        if (value == null) {
            return defaultValue;
        }
        
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            LOGGER.warn("Invalid number format for property '{}': {}. Using default value: {}", key, value, defaultValue);
            return defaultValue;
        }
    }
    
    // OpenAI specific getters
    public String getOpenAiApiKey() {
        return getProperty("openai.api.key");
    }

    // Claude specific getters
    public String getClaudeApiKey() {
        return getProperty("claude.api.key");
    }
    
}