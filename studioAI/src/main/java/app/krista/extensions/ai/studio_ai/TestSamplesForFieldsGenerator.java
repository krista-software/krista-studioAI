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

import app.krista.extensions.ai.studio_ai.constants.Constants;
import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import app.krista.extensions.ai.studio_ai.prompts.PromptBuilderImpl;
import app.krista.extensions.ai.studio_ai.prompts.TestSamplesForFieldsPrompt;
import app.krista.extensions.ai.studio_ai.service.LLMService;
import com.fasterxml.jackson.core.type.TypeReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class TestSamplesForFieldsGenerator {
    private static final Logger LOGGER = LoggerFactory.getLogger(TestSamplesForFieldsGenerator.class);
    public static final Double temperature = 1.0;
    public static final Double top_k = 50.0;
    public static final Double top_p = 0.90;
    public static final int max_token = 2048;
    private final LLMService llmService;

    public TestSamplesForFieldsGenerator(LLMService llmService) {
        this.llmService = llmService;
    }

    /**
     * Generates test samples for the provided context variables and total count.
     *
     * @param contextVariables JSON string containing variables with names and types
     * @return JSON string with testSamples
     */
    public String generate(String contextVariables) {
        LOGGER.info("Generating test samples for context variables {}", contextVariables);
        List<AIContextVariable> variables = new ArrayList<>();
        if (contextVariables != null && !"null".equals(contextVariables.trim())) {
            try {
                variables = Constants.LENIENT_OBJECT_MAPPER.readValue(contextVariables, new TypeReference<>() {
                });
            } catch (Exception e) {
                LOGGER.error("Error parsing variables: {}", e.getMessage(), e);
                return null;
            }
        }
        try {
            // Build prompt and query LLM
            String prompt = new PromptBuilderImpl(TestSamplesForFieldsPrompt.get(variables)).build();
            String llmResponse = llmService.getAnswerFromLLMForSolveAProblem(List.of(prompt), "Provide only the JSON object", temperature, null,top_k, max_token);
            Map<String, Object> response = Constants.LENIENT_OBJECT_MAPPER.readValue(llmResponse, new TypeReference<>() {
            });
            if (response.containsKey("testSamples")) {
                return Constants.LENIENT_OBJECT_MAPPER.writeValueAsString(response);
            }

            LOGGER.warn("Invalid LLM response, missing 'testSamples': {}", llmResponse);
        } catch (Exception e) {
            LOGGER.error("Error generating samples: {}", e.getMessage(), e);
        }

        return "{}";
    }
}