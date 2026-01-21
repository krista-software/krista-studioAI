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

package app.krista.extensions.ai.studio_ai.step_json_builder;

import app.krista.extension.executor.Extension;
import app.krista.extension.executor.Invoker;
import app.krista.extensions.ai.studio_ai.config.TestConfiguration;
import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import app.krista.extensions.ai.studio_ai.service.ClaudeService;
import app.krista.extensions.ai.studio_ai.service.LLMService;
import app.krista.extensions.ai.studio_ai.service.ManageInfoOrchestrator;
import app.krista.extensions.ai.studio_ai.service.OpenAiService;
import app.krista.ksdk.files.FileRepository;
import com.google.gson.Gson;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.*;
import java.util.concurrent.CompletableFuture;

import static app.krista.extensions.ai.studio_ai.constants.Constants.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.when;


/**
 * Integration tests for ManageInfoAIAssistBuilder with actual LLM calls
 * <p>
 * Configuration:
 * - Set USE_OPENAI = true to use OpenAI (requires API key in test.properties)
 * - Set USE_OPENAI = false to use Claude (requires API key in test.properties)
 * - Remove @Disabled annotation to run tests
 * <p>
 * IMPORTANT: Tests make actual LLM API calls which have cost. Only run when needed.
 */
@Disabled
class ManageInfoAIAssistBuilderTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(ManageInfoAIAssistBuilderTest.class);
    private static final Gson GSON = new Gson();

    // ========================================================================
    // CONFIGURATION: Choose LLM Service
    // ========================================================================
    private static final boolean USE_OPENAI = true;
    private static final TestConfiguration config = TestConfiguration.getInstance();  // Set to true to use OpenAI, false for Claude

    @Mock
    private Invoker selfInvoker;

    @Mock
    private Extension extension;

    @Mock
    private FileRepository fileRepository;

    private OpenAiService openAiService;
    private ClaudeService claudeService;
    private LLMService llmService;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);

        // Initialize LLM services
        if (USE_OPENAI) {
            openAiService = new OpenAiService(config.getOpenAiApiKey());
            LOGGER.info("Using OpenAI service");
        } else {
            claudeService = new ClaudeService(config.getClaudeApiKey());
            LOGGER.info("Using Claude service");
        }

        // Reset LLMService singleton state so each test gets a fresh instance
        resetSingleton(LLMService.class);

        // Mock the extension chain
        when(selfInvoker.getExtension()).thenReturn(extension);
        if (USE_OPENAI) {
            when(extension.getExtensionId()).thenReturn(KRISTA_LLM_EXTENSION_ID);
        } else {
            when(extension.getExtensionId()).thenReturn(CLAUDE_LLM_EXTENSION_ID);
        }

        // Mock selfInvoker with attributes containing API key
        Map<String, Object> attributes = new HashMap<>();
        if (USE_OPENAI) {
            attributes.put("Primary LLM", "OpenAI");
            attributes.put("Primary LLM API Key", config.getOpenAiApiKey());
        } else {
            attributes.put("Primary LLM", "Claude");
            attributes.put("Primary LLM API Key", config.getClaudeApiKey());
        }
        org.mockito.Mockito.when(selfInvoker.getAttributes()).thenReturn(attributes);

        llmService = LLMService.getInstance(selfInvoker, null);
        LOGGER.info("=".repeat(100));
    }

    /**
     * Resets singleton instance using reflection to ensure clean state between tests
     */
    private static void resetSingleton(Class<?> clazz) {
        try {
            Field[] fields = clazz.getDeclaredFields();
            for (Field f : fields) {
                if (!Modifier.isStatic(f.getModifiers())) continue;
                if (!f.getType().equals(clazz)) continue;

                f.setAccessible(true);
                f.set(null, null);
                return;
            }
            // fallback to common name "instance"
            try {
                Field instanceField = clazz.getDeclaredField("instance");
                instanceField.setAccessible(true);
                instanceField.set(null, null);
            } catch (NoSuchFieldException ignored) { /* ignore */ }
        } catch (Throwable t) {
            // don't fail test setup if we can't reset - print warning for debugging
            System.out.println("Warning: could not reset singleton for " + clazz.getName() + ": " + t);
        }
    }

    /**
     * Tests AI Assist with simple field creation (area calculation).
     * Verifies that the orchestrator routes to AI_ASSIST and creates proper InfoItem structure.
     */
    @Test
    void testAIAssist_CreateSimpleField_AreaCalculation() {
        LOGGER.info("TEST: AI Assist - Create Simple Field (Area Calculation)");
        String query = "Calculate area of rectangle using length and width";

        AIContextVariable length = new AIContextVariable("length", "Number", "current", new HashMap<>(), new ArrayList<>());
        AIContextVariable width = new AIContextVariable("width", "Number", "current", new HashMap<>(), new ArrayList<>());
        List<AIContextVariable> contextVariables = Arrays.asList(length, width);

        // Get actual LLM response for Router
        String routerPrompt = buildRouterPrompt(contextVariables, query);
        String routerResponse = USE_OPENAI
                ? openAiService.getAnswerFromOpenAi(query, routerPrompt)
                : claudeService.getAnswerFromClaude(query, routerPrompt);
        LOGGER.info("Router response: {}", routerResponse);

        // Get actual LLM response for AI Assist
        String aiAssistPrompt = buildAIAssistPrompt(contextVariables, query);
        String aiAssistResponse = USE_OPENAI
                ? openAiService.getAnswerFromOpenAi(query, aiAssistPrompt)
                : claudeService.getAnswerFromClaude(query, aiAssistPrompt);
        LOGGER.info("AI Assist response: {}", aiAssistResponse);

        // Mock the AI Assist response (Router response is passed directly)
        when(selfInvoker.handleCatalogRequestV2(any(), anyBoolean(), any(Map.class)))
                .thenReturn(CompletableFuture.completedFuture(aiAssistResponse));

        // Execute orchestrator with Router response
        String routerResponseText = (String) routerResponse;
        List<Map<String, Object>> infoItems = ManageInfoOrchestrator.execute(
                contextVariables, query, llmService, routerResponseText, new ArrayList<>(), null);

        // Verify results
        assertNotNull(infoItems);
        assertFalse(infoItems.isEmpty());

        Map<String, Object> firstItem = infoItems.get(0);
        assertEquals("AI_Assist", firstItem.get("infoType"));
        assertNotNull(firstItem.get("aiAssist"));

        Map<String, Object> aiAssist = (Map<String, Object>) firstItem.get("aiAssist");
        assertNotNull(aiAssist.get("problemStatement"));
        assertNotNull(aiAssist.get("predictionFieldList"));

        LOGGER.info("Generated InfoItem: {}", GSON.toJson(firstItem));
    }

    /**
     * Tests AI Assist with update operation (price with discount).
     * Verifies that the orchestrator handles update operations correctly.
     */
    @Test
    void testAIAssist_UpdateOperation_PriceWithDiscount() {
        LOGGER.info("TEST: AI Assist - Update Operation (Price with Discount)");
        String query = "Update product price with 10% discount";

        AIContextVariable discount = new AIContextVariable("discount", "Percentage", "current", new HashMap<>(), new ArrayList<>());
        AIContextVariable price = new AIContextVariable("Price", "Currency", "current", new HashMap<>(), new ArrayList<>());
        AIContextVariable product = new AIContextVariable("Product", "MultiField", "current", new HashMap<>(), Collections.singletonList(price));
        List<AIContextVariable> contextVariables = Arrays.asList(discount, product);

        // Get actual LLM responses
        String routerPrompt = buildRouterPrompt(contextVariables, query);
        String routerResponse = USE_OPENAI
                ? openAiService.getAnswerFromOpenAi(query, routerPrompt)
                : claudeService.getAnswerFromClaude(query, routerPrompt);
        LOGGER.info("Router response: {}", routerResponse);

        String aiAssistPrompt = buildAIAssistPrompt(contextVariables, query);
        String aiAssistResponse = USE_OPENAI
                ? openAiService.getAnswerFromOpenAi(query, aiAssistPrompt)
                : claudeService.getAnswerFromClaude(query, aiAssistPrompt);
        LOGGER.info("AI Assist response: {}", aiAssistResponse);

        // Mock the AI Assist response (Router response is passed directly)
        when(selfInvoker.handleCatalogRequestV2(any(), anyBoolean(), any(Map.class)))
                .thenReturn(CompletableFuture.completedFuture(aiAssistResponse));

        // Execute orchestrator with Router response
        String routerResponseText = (String) routerResponse;
        List<Map<String, Object>> infoItems = ManageInfoOrchestrator.execute(
                contextVariables, query, llmService, routerResponseText, new ArrayList<>(), null);

        // Verify results
        assertNotNull(infoItems);
        assertFalse(infoItems.isEmpty());

        Map<String, Object> firstItem = infoItems.get(0);
        assertEquals(AI_ASSIST, firstItem.get(INFO_TYPE));

        Map<String, Object> aiAssist = (Map<String, Object>) firstItem.get("aiAssist");
        assertNotNull(aiAssist);
        assertNotNull(aiAssist.get("inputVariablesTypeMap"));

        LOGGER.info("Generated InfoItem: {}", GSON.toJson(firstItem));
    }

    /**
     * Tests AI Assist with list of multifield (products with name and price).
     * Verifies that nested structures are properly created.
     */
    @Test
    void testAIAssist_ListOfMultiField_Products() {
        LOGGER.info("TEST: AI Assist - List of MultiField (Products)");
        String query = "Create a list of products where each product has name and price";

        List<AIContextVariable> contextVariables = Collections.emptyList();

        // Get actual LLM responses
        String routerPrompt = buildRouterPrompt(contextVariables, query);
        String routerResponse = USE_OPENAI
                ? openAiService.getAnswerFromOpenAi(query, routerPrompt)
                : claudeService.getAnswerFromClaude(query, routerPrompt);
        LOGGER.info("Router response: {}", routerResponse);

        String aiAssistPrompt = buildAIAssistPrompt(contextVariables, query);
        String aiAssistResponse = USE_OPENAI
                ? openAiService.getAnswerFromOpenAi(query, aiAssistPrompt)
                : claudeService.getAnswerFromClaude(query, aiAssistPrompt);
        LOGGER.info("AI Assist response: {}", aiAssistResponse);

        // Mock the AI Assist response (Router response is passed directly)
        when(selfInvoker.handleCatalogRequestV2(any(), anyBoolean(), any(Map.class)))
                .thenReturn(CompletableFuture.completedFuture(aiAssistResponse));

        // Execute orchestrator with Router response
        String routerResponseText = (String) routerResponse;
        List<Map<String, Object>> infoItems = ManageInfoOrchestrator.execute(
                contextVariables, query, llmService, routerResponseText, new ArrayList<>(), null);

        // Verify results
        assertNotNull(infoItems);
        assertFalse(infoItems.isEmpty());

        Map<String, Object> firstItem = infoItems.get(0);
        assertNotNull(firstItem.get(INFO_TYPE));

        LOGGER.info("Generated InfoItem: {}", GSON.toJson(firstItem));
    }

    /**
     * Tests 3-level nesting: List → MultiField → List (simple type)
     */
    @Test
    void testAIAssist_3LevelNesting_CoursesWithStudentNames() {
        LOGGER.info("TEST: AI Assist - 3-Level Nesting (Courses with Student Names)");
        String query = "Create a list of courses where each course has courseName and a list of studentNames";

        List<AIContextVariable> contextVariables = Collections.emptyList();

        // Get actual LLM responses
        String routerPrompt = buildRouterPrompt(contextVariables, query);
        String routerResponse = USE_OPENAI
                ? openAiService.getAnswerFromOpenAi(query, routerPrompt)
                : claudeService.getAnswerFromClaude(query, routerPrompt);
        LOGGER.info("Router response: {}", routerResponse);

        String aiAssistPrompt = buildAIAssistPrompt(contextVariables, query);
        String aiAssistResponse = USE_OPENAI
                ? openAiService.getAnswerFromOpenAi(query, aiAssistPrompt)
                : claudeService.getAnswerFromClaude(query, aiAssistPrompt);
        LOGGER.info("AI Assist response: {}", aiAssistResponse);

        // Mock the AI Assist response (Router response is passed directly)
        when(selfInvoker.handleCatalogRequestV2(any(), anyBoolean(), any(Map.class)))
                .thenReturn(CompletableFuture.completedFuture(aiAssistResponse));

        // Execute orchestrator with Router response
        List<Map<String, Object>> infoItems = ManageInfoOrchestrator.execute(
                contextVariables, query, llmService, routerResponse, new ArrayList<>(), null);

        // Verify results
        assertNotNull(infoItems);
        assertFalse(infoItems.isEmpty());

        LOGGER.info("Generated InfoItems: {}", GSON.toJson(infoItems));
    }

    /**
     * Tests 4-level nesting: List → MultiField → List → MultiField
     */
    @Test
    void testAIAssist_4LevelNesting_BuildingsWithFloors() {
        LOGGER.info("TEST: AI Assist - 4-Level Nesting (Buildings with Floors)");
        String query = "Create a list of buildings where each building has buildingName and a list of floors, and each floor has floorNumber and roomCount";

        List<AIContextVariable> contextVariables = Collections.emptyList();

        // Get actual LLM responses
        String routerPrompt = buildRouterPrompt(contextVariables, query);
        String routerResponse = USE_OPENAI
                ? openAiService.getAnswerFromOpenAi(query, routerPrompt)
                : claudeService.getAnswerFromClaude(query, routerPrompt);
        LOGGER.info("Router response: {}", routerResponse);

        String aiAssistPrompt = buildAIAssistPrompt(contextVariables, query);
        String aiAssistResponse = USE_OPENAI
                ? openAiService.getAnswerFromOpenAi(query, aiAssistPrompt)
                : claudeService.getAnswerFromClaude(query, aiAssistPrompt);
        LOGGER.info("AI Assist response: {}", aiAssistResponse);

        // Mock the AI Assist response (Router response is passed directly)
        when(selfInvoker.handleCatalogRequestV2(any(), anyBoolean(), any(Map.class)))
                .thenReturn(CompletableFuture.completedFuture(aiAssistResponse));

        // Execute orchestrator with Router response
        String routerResponseText = (String) routerResponse;
        List<Map<String, Object>> infoItems = ManageInfoOrchestrator.execute(
                contextVariables, query, llmService, routerResponseText, new ArrayList<>(), null);

        // Verify results
        assertNotNull(infoItems);
        assertFalse(infoItems.isEmpty());

        LOGGER.info("Generated InfoItems: {}", GSON.toJson(infoItems));
    }

    /**
     * Tests 5-level nesting: Technician schedule with tasks and certifications
     */
    @Test
    void testAIAssist_5LevelNesting_TechnicianSchedule() {
        LOGGER.info("TEST: AI Assist - 5-Level Nesting (Technician Schedule)");
        String query = "Create a technician schedule where each technician has technicianID and assigned tasks, and each task has taskID and a list of required certifications";

        List<AIContextVariable> contextVariables = Collections.emptyList();

        // Get actual LLM responses
        String routerPrompt = buildRouterPrompt(contextVariables, query);
        String routerResponse = USE_OPENAI
                ? openAiService.getAnswerFromOpenAi(query, routerPrompt)
                : claudeService.getAnswerFromClaude(query, routerPrompt);
        LOGGER.info("Router response: {}", routerResponse);

        String aiAssistPrompt = buildAIAssistPrompt(contextVariables, query);
        String aiAssistResponse = USE_OPENAI
                ? openAiService.getAnswerFromOpenAi(query, aiAssistPrompt)
                : claudeService.getAnswerFromClaude(query, aiAssistPrompt);
        LOGGER.info("AI Assist response: {}", aiAssistResponse);

        // Mock the AI Assist response (Router response is passed directly)
        when(selfInvoker.handleCatalogRequestV2(any(), anyBoolean(), any(Map.class)))
                .thenReturn(CompletableFuture.completedFuture(aiAssistResponse));

        // Execute orchestrator with Router response
        String routerResponseText = (String) routerResponse;
        List<Map<String, Object>> infoItems = ManageInfoOrchestrator.execute(
                contextVariables, query, llmService, routerResponseText, new ArrayList<>(), null);

        // Verify results
        assertNotNull(infoItems);
        assertFalse(infoItems.isEmpty());

        LOGGER.info("Generated InfoItems: {}", GSON.toJson(infoItems));
    }

    // Helper methods to build prompts
    private String buildRouterPrompt(List<AIContextVariable> contextVariables, String query) {
        try {
            return app.krista.extensions.ai.studio_ai.prompts.ManageInfoRouterPrompt.get(contextVariables, query);
        } catch (Exception e) {
            System.err.println("Error building router prompt: " + e.getMessage());
            return "";
        }
    }

    private String buildAIAssistPrompt(List<AIContextVariable> contextVariables, String query) {
        try {
            return app.krista.extensions.ai.studio_ai.prompts.ManageInfoAIAssistPrompt.get(contextVariables, query, null);
        } catch (Exception e) {
            System.err.println("Error building AI Assist prompt: " + e.getMessage());
            return "";
        }
    }
}

