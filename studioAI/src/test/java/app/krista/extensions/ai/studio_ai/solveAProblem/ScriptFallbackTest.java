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

package app.krista.extensions.ai.studio_ai.solveAProblem;

import app.krista.extension.executor.ExtensionResponse;
import app.krista.extensions.ai.studio_ai.service.LLMService;
import app.krista.extensions.ai.studio_ai.solve_a_problem.SolveAProblemService;
import app.krista.ksdk.files.FileRepository;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.*;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

import app.krista.extensions.ai.studio_ai.config.TestConfiguration;
/**
 * Test cases for script execution fallback mechanism.
 * Tests the scenario where original script fails and simpler script is regenerated.
 */
@Disabled
class ScriptFallbackTest {

    @Mock
    private FileRepository fileRepository;

    @Mock
    private LLMService llmService;

    private SolveAProblemService service;
    private Gson gson;
    private long testStartTime;

    @BeforeEach
    void setUp(TestInfo testInfo) {
        MockitoAnnotations.openMocks(this);
        service = new SolveAProblemService(fileRepository, llmService);
        gson = new Gson();
        testStartTime = System.currentTimeMillis();
        System.out.println("\n========================================");
        System.out.println("Starting test: " + testInfo.getDisplayName());
        System.out.println("========================================");
    }

    @AfterEach
    void tearDown(TestInfo testInfo) {
        long testDuration = System.currentTimeMillis() - testStartTime;
        System.out.println("========================================");
        System.out.println("Test completed: " + testInfo.getDisplayName());
        System.out.println("Total test duration: " + testDuration + "ms");
        System.out.println("========================================\n");
    }

    @Test
    void testFallback_SimplerScriptSucceeds() {
        System.out.println("📊 Test: Original script fails with regex error, simpler script succeeds");

        String query = "Extract names from users";
        String inputVariables = "[{\"aiContextVariable\":{\"name\":\"users\",\"fieldType\":\"List\"},\"value\":[{\"name\":\"Alice\"},{\"name\":\"Bob\"}]}]";
        String expectedOutputs = "[{\"aiContextVariable\":{\"name\":\"names\",\"fieldType\":\"List\"}}]";

        // First LLM response: Bad script (will fail - tries to access non-existent property)
        String llmResponseWithBadScript = """
                {
                  "outputVariables": [
                    {
                      "name": "names",
                      "responseType": "script",
                      "scriptLanguage": "javascript",
                      "script": "function transform(inputJson) { const data = JSON.parse(inputJson); return data.users.map(u => u.nonExistentField.toUpperCase()); }"
                    }
                  ],
                  "confidenceScore": 95
                }""";

        // Second LLM response: Simple script (will succeed)
        String llmResponseWithSimpleScript = """
                {
                  "outputVariables": [
                    {
                      "name": "names",
                      "responseType": "script",
                      "scriptLanguage": "javascript",
                      "script": "function transform(inputJson) { const data = JSON.parse(inputJson); return data.users.map(u => u.name); }"
                    }
                  ],
                  "confidenceScore": 95
                }""";

        when(llmService.getAnswerFromLLMForSolveAProblem(anyList(), anyString(), anyDouble(), any(), anyDouble(), anyInt()))
                .thenReturn(llmResponseWithBadScript)
                .thenReturn(llmResponseWithSimpleScript);

        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);

        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());
        String generatedResponse = (String) response.getResponseValue().get("Generated response");
        assertNotNull(generatedResponse);

        JsonObject jsonResponse = gson.fromJson(generatedResponse, JsonObject.class);
        assertTrue(jsonResponse.has("outputVariables"));

        JsonObject namesVar = jsonResponse.getAsJsonArray("outputVariables").get(0).getAsJsonObject();
        assertEquals("names", namesVar.get("name").getAsString());
        assertTrue(namesVar.has("value"));
        assertTrue(namesVar.has("fallbackUsed"));
        assertEquals("SIMPLER_SCRIPT", namesVar.get("fallbackUsed").getAsString());

        @SuppressWarnings("unchecked")
        List<String> names = gson.fromJson(namesVar.get("value"), List.class);
        assertEquals(2, names.size());
        assertTrue(names.contains("Alice"));
        assertTrue(names.contains("Bob"));

        System.out.println("✅ Test passed - Fallback to simpler script worked!");
    }

    @Test
    void testFallback_BothScriptsFail() {
        System.out.println("📊 Test: Both original and simpler script fail");

        String query = "Extract data from users";
        String inputVariables = "[{\"aiContextVariable\":{\"name\":\"users\",\"fieldType\":\"List\"},\"value\":[{\"name\":\"John\"}]}]";
        String expectedOutputs = "[{\"aiContextVariable\":{\"name\":\"result\",\"fieldType\":\"List\"}}]";

        // First LLM response: Bad script
        String llmResponseWithBadScript = """
                {
                  "outputVariables": [
                    {
                      "name": "result",
                      "responseType": "script",
                      "scriptLanguage": "javascript",
                      "script": "function transform(inputJson) { const data = JSON.parse(inputJson); return data.users.map(u => u.nonExistentField.toUpperCase()); }"
                    }
                  ],
                  "confidenceScore": 95
                }""";

        // Second LLM response: Another bad script
        String llmResponseWithBadFallbackScript = """
                {
                  "outputVariables": [
                    {
                      "name": "result",
                      "responseType": "script",
                      "scriptLanguage": "javascript",
                      "script": "function transform(inputJson) { const data = JSON.parse(inputJson); return data.users.map(u => u.anotherNonExistentField.toLowerCase()); }"
                    }
                  ],
                  "confidenceScore": 95
                }""";

        when(llmService.getAnswerFromLLMForSolveAProblem(anyList(), anyString(), anyDouble(), any(), anyDouble(), anyInt()))
                .thenReturn(llmResponseWithBadScript)
                .thenReturn(llmResponseWithBadFallbackScript);

        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);

        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());
        String generatedResponse = (String) response.getResponseValue().get("Generated response");
        assertNotNull(generatedResponse);

        JsonObject jsonResponse = gson.fromJson(generatedResponse, JsonObject.class);
        assertTrue(jsonResponse.has("outputVariables"));

        JsonObject resultVar = jsonResponse.getAsJsonArray("outputVariables").get(0).getAsJsonObject();
        assertEquals("result", resultVar.get("name").getAsString());

        // Should have error fields
        assertTrue(resultVar.has("scriptExecutionError"));
        assertTrue(resultVar.has("fallbackError"));
        assertTrue(resultVar.has("status"));
        assertEquals("FAILED", resultVar.get("status").getAsString());

        System.out.println("✅ Test passed - Both scripts failed as expected, errors recorded");
    }

    @Test
    void testFallback_OriginalScriptSucceeds_NoFallback() {
        System.out.println("📊 Test: Original script succeeds, no fallback needed");

        String query = "Extract names from users";
        String inputVariables = "[{\"aiContextVariable\":{\"name\":\"users\",\"fieldType\":\"List\"},\"value\":[{\"name\":\"Alice\"},{\"name\":\"Bob\"}]}]";
        String expectedOutputs = "[{\"aiContextVariable\":{\"name\":\"names\",\"fieldType\":\"List\"}}]";

        // LLM response with working script
        String llmResponse = """
                {
                  "outputVariables": [
                    {
                      "name": "names",
                      "responseType": "script",
                      "scriptLanguage": "javascript",
                      "script": "function transform(inputJson) { const data = JSON.parse(inputJson); return data.users.map(u => u.name); }"
                    }
                  ],
                  "confidenceScore": 95
                }""";

        when(llmService.getAnswerFromLLMForSolveAProblem(anyList(), anyString(), anyDouble(), any(), anyDouble(), anyInt()))
                .thenReturn(llmResponse);

        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);

        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());
        String generatedResponse = (String) response.getResponseValue().get("Generated response");
        assertNotNull(generatedResponse);

        JsonObject jsonResponse = gson.fromJson(generatedResponse, JsonObject.class);
        JsonObject namesVar = jsonResponse.getAsJsonArray("outputVariables").get(0).getAsJsonObject();

        assertEquals("names", namesVar.get("name").getAsString());
        assertTrue(namesVar.has("value"));

        // Should NOT have fallback fields
        assertFalse(namesVar.has("fallbackUsed"));
        assertFalse(namesVar.has("originalError"));
        assertFalse(namesVar.has("scriptExecutionError"));

        @SuppressWarnings("unchecked")
        List<String> names = gson.fromJson(namesVar.get("value"), List.class);
        assertEquals(2, names.size());
        assertTrue(names.contains("Alice"));
        assertTrue(names.contains("Bob"));

        System.out.println("✅ Test passed - Original script succeeded, no fallback triggered");
    }
}

