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

package app.krista.extensions.ai.studio_ai.prompts;

import app.krista.extensions.ai.studio_ai.config.TestConfiguration;
import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import app.krista.extensions.ai.studio_ai.service.ClaudeService;
import app.krista.extensions.ai.studio_ai.service.OpenAiService;
import app.krista.extensions.ai.studio_ai.service.PromptProviderFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.Constants.GSON;
import static app.krista.extensions.ai.studio_ai.constants.StepType.LOOP;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Test cases for RepeatStepInLoopPrompt.
 * <p>
 * These tests make actual LLM API calls to verify prompt generation.
 * Configure which LLM to use by setting USE_OPENAI flag.
 * <p>
 * NOTE: These tests are DISABLED by default - they make actual LLM API calls.
 * Remove @Disabled annotation to run them manually.
 */
@Disabled
class RepeatStepInLoopPromptTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(RepeatStepInLoopPromptTest.class);
    private static final TestConfiguration config = TestConfiguration.getInstance();

    // Configure which LLM to use: true for OpenAI, false for Claude
    private static final boolean USE_OPENAI = true;

    private OpenAiService openAiService;
    private ClaudeService claudeService;

    @BeforeEach
    void setUp() {
        if (USE_OPENAI) {
            String apiKey = config.getOpenAiApiKey();
            if (apiKey == null || apiKey.trim().isEmpty()) {
                throw new IllegalStateException("OpenAI API key not configured in test.properties");
            }
            openAiService = new OpenAiService(apiKey);
            LOGGER.info("Using OpenAI for tests");
        } else {
            String apiKey = config.getClaudeApiKey();
            if (apiKey == null || apiKey.trim().isEmpty()) {
                throw new IllegalStateException("Claude API key not configured in test.properties");
            }
            claudeService = new ClaudeService(apiKey);
            LOGGER.info("Using Claude for tests");
        }
    }

    @SuppressWarnings("unchecked")
    @Test
    void testLoopPrompt() {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Customer", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Years as customer", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Annual spend", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Number of devices", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Mails", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("The Request Type", "Text", "current", Map.of(), new ArrayList<>()));


        String query = "Iterate over mails";

        String answer = getResponseFromChatGPT(query, variables, new HashMap<>());


        // Convert JSON string to Object
        Map<String, Object> map = GSON.fromJson(answer, Map.class);

        assertNotNull(map.get("listVariable"));
        assertEquals("Mails", map.get("listVariable"));

    }

    @SuppressWarnings("unchecked")
    @Test
    void testLoopPrompt2() {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Input File", "File", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Data", "List", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Sheet", "Text", "current", Map.of(), new ArrayList<>()));

        String query = "list over data";

        String answer = getResponseFromChatGPT(query, variables, new HashMap<>());

        // Convert JSON string to Object
        Map<String, Object> map = GSON.fromJson(answer, Map.class);

        assertNotNull(map.get("listVariable"));
        assertEquals("Data", map.get("listVariable"));
    }

    @SuppressWarnings("unchecked")
    @Test
    void testLoopPrompt3() {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Subject", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Body", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Email Entities", "List", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Note", "Text", "current", Map.of(), new ArrayList<>()));

        String query = "List over entities";

        String answer = getResponseFromChatGPT(query, variables, new HashMap<>());

        // Convert JSON string to Object
        Map<String, Object> map = GSON.fromJson(answer, Map.class);

        assertNotNull(map.get("listVariable"));
        assertEquals("Email Entities", map.get("listVariable"));
    }

    @SuppressWarnings("unchecked")
    @Test
    void testLoopPrompt4() {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("N", "Number", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Articles", "List", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Incriminator", "Number", "current", Map.of(), new ArrayList<>()));

        String query = "Check if Incriminator is less than N";

        String answer = getResponseFromChatGPT(query, variables, new HashMap<>());

        // Convert JSON string to Object
        Map<String, Object> map = GSON.fromJson(answer, Map.class);

        assertNotNull(map.get("condition"));
        assertEquals("Incriminator < N", map.get("condition"));
    }

    @SuppressWarnings("unchecked")
    @Test
    void testLoopPrompt5() {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Products", "List", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Category", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Price", "Number", "current", Map.of(), new ArrayList<>()));

        String query = "Iterate over products";

        String answer = getResponseFromChatGPT(query, variables, new HashMap<>());
        Map<String, Object> map = GSON.fromJson(answer, Map.class);

        assertNotNull(map.get("listVariable"));
        assertEquals("Products", map.get("listVariable"));
    }

    @SuppressWarnings("unchecked")
    @Test
    void testLoopPrompt6() {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Orders", "List", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Customer Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Total Amount", "Number", "current", Map.of(), new ArrayList<>()));

        String query = "Loop through orders";

        String answer = getResponseFromChatGPT(query, variables, new HashMap<>());
        Map<String, Object> map = GSON.fromJson(answer, Map.class);

        assertNotNull(map.get("listVariable"));
        assertEquals("Orders", map.get("listVariable"));
    }

    @SuppressWarnings("unchecked")
    @Test
    void testLoopPrompt7() {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Employees", "List", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Department", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Salary", "Number", "current", Map.of(), new ArrayList<>()));

        String query = "For each employee";

        String answer = getResponseFromChatGPT(query, variables, new HashMap<>());
        Map<String, Object> map = GSON.fromJson(answer, Map.class);

        assertNotNull(map.get("listVariable"));
        assertEquals("Employees", map.get("listVariable"));
    }

    @SuppressWarnings("unchecked")
    @Test
    void testLoopPrompt8() {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Transactions", "List", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Transaction ID", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Amount", "Number", "current", Map.of(), new ArrayList<>()));

        String query = "Process each transaction";

        String answer = getResponseFromChatGPT(query, variables, new HashMap<>());
        Map<String, Object> map = GSON.fromJson(answer, Map.class);

        assertNotNull(map.get("listVariable"));
        assertEquals("Transactions", map.get("listVariable"));
    }

    @SuppressWarnings("unchecked")
    @Test
    void testLoopPrompt9() {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Students", "List", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Student Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Grade", "Number", "current", Map.of(), new ArrayList<>()));

        String query = "Go through students";

        String answer = getResponseFromChatGPT(query, variables, new HashMap<>());
        Map<String, Object> map = GSON.fromJson(answer, Map.class);

        assertNotNull(map.get("listVariable"));
        assertEquals("Students", map.get("listVariable"));
    }

    @SuppressWarnings("unchecked")
    @Test
    void testLoopPrompt10() {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Invoices", "List", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Invoice Number", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Due Date", "Date", "current", Map.of(), new ArrayList<>()));

        String query = "Iterate through invoices";

        String answer = getResponseFromChatGPT(query, variables, new HashMap<>());
        Map<String, Object> map = GSON.fromJson(answer, Map.class);

        assertNotNull(map.get("listVariable"));
        assertEquals("Invoices", map.get("listVariable"));
    }

    @SuppressWarnings("unchecked")
    @Test
    void testLoopPrompt11() {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Tasks", "List", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Task Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Priority", "Number", "current", Map.of(), new ArrayList<>()));

        String query = "Loop over tasks";

        String answer = getResponseFromChatGPT(query, variables, new HashMap<>());
        Map<String, Object> map = GSON.fromJson(answer, Map.class);

        assertNotNull(map.get("listVariable"));
        assertEquals("Tasks", map.get("listVariable"));
    }

    @SuppressWarnings("unchecked")
    @Test
    void testLoopPrompt12() {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Tickets", "List", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Ticket ID", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Status", "Text", "current", Map.of(), new ArrayList<>()));

        String query = "Process all tickets";

        String answer = getResponseFromChatGPT(query, variables, new HashMap<>());
        Map<String, Object> map = GSON.fromJson(answer, Map.class);

        assertNotNull(map.get("listVariable"));
        assertEquals("Tickets", map.get("listVariable"));
    }

    @SuppressWarnings("unchecked")
    @Test
    void testLoopPrompt13() {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Appointments", "List", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Patient Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Appointment Time", "DateTime", "current", Map.of(), new ArrayList<>()));

        String query = "Iterate over appointments";

        String answer = getResponseFromChatGPT(query, variables, new HashMap<>());
        Map<String, Object> map = GSON.fromJson(answer, Map.class);

        assertNotNull(map.get("listVariable"));
        assertEquals("Appointments", map.get("listVariable"));
    }

    @SuppressWarnings("unchecked")
    @Test
    void testLoopPrompt14() {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Notifications", "List", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Message", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Timestamp", "DateTime", "current", Map.of(), new ArrayList<>()));

        String query = "Process each notification";

        String answer = getResponseFromChatGPT(query, variables, new HashMap<>());
        Map<String, Object> map = GSON.fromJson(answer, Map.class);

        assertNotNull(map.get("listVariable"));
        assertEquals("Notifications", map.get("listVariable"));
    }

    @SuppressWarnings("unchecked")
    @Test
    void testLoopPrompt15() {
        List<AIContextVariable> variables = List.of(
                new AIContextVariable("Reports", "List", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Report Name", "Text", "current", Map.of(), new ArrayList<>()),
                new AIContextVariable("Generated Date", "Date", "current", Map.of(), new ArrayList<>()));

        String query = "Go through all reports";

        String answer = getResponseFromChatGPT(query, variables, new HashMap<>());
        Map<String, Object> map = GSON.fromJson(answer, Map.class);

        assertNotNull(map.get("listVariable"));
        assertEquals("Reports", map.get("listVariable"));
    }

    /**
     * Helper method to get response from LLM (OpenAI or Claude based on configuration)
     */
    String getResponseFromChatGPT(String query, List<AIContextVariable> variables, Map<String, Object> options) {
        PromptBuilder promptBuilder = PromptProviderFactory.get(LOOP.toString(), variables, options, query);
        assert promptBuilder != null;
        String prompt = promptBuilder.build();

        LOGGER.info("Generated prompt: {}", prompt);

        String response;
        if (USE_OPENAI) {
            response = openAiService.getAnswerFromOpenAi(prompt, null);
        } else {
            response = claudeService.getAnswerFromClaude(prompt, null, null, null, null);
        }

        LOGGER.info("LLM raw response: {}", response);
        return response;
    }

}