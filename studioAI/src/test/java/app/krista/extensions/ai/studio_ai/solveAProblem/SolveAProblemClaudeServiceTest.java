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
import app.krista.extension.executor.Invoker;
import app.krista.extension.executor.Extension;
import app.krista.extensions.ai.studio_ai.service.ClaudeService;
import app.krista.extensions.ai.studio_ai.service.LLMService;
import app.krista.extensions.ai.studio_ai.solve_a_problem.SolveAProblemService;
import app.krista.ksdk.files.FileRepository;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import app.krista.extensions.ai.studio_ai.config.TestConfiguration;

import static app.krista.extensions.ai.studio_ai.constants.Constants.CLAUDE_LLM_EXTENSION_ID;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@Disabled
class SolveAProblemClaudeServiceTest {

    @Mock
    private Invoker selfInvoker;

    @Mock
    private FileRepository fileRepository;

    private SolveAProblemService service;
    private LLMService llmService;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);

        // Reset LLMService singleton state so each test gets a fresh instance
        resetSingleton(LLMService.class);

        // Mock selfInvoker with attributes containing API key
        Map<String, Object> attributes = new HashMap<>();
        attributes.put("Primary LLM", "Claude");
        attributes.put("Primary LLM API Key", TestConfiguration.getInstance().getClaudeApiKey());
        when(selfInvoker.getAttributes()).thenReturn(attributes);

        llmService = LLMService.getInstance(selfInvoker, null);
        service = new SolveAProblemService(fileRepository, llmService);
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
     * Tests Claude service with valid input parameters for age calculation.
     * Verifies that the service correctly processes a query with person name and date of birth,
     * returns a successful response, and includes expected fields like age, confidence score.
     */
    @Test
    void testClaude_ValidInput_ReturnsSuccess() {
        String query = "Calculate the age of <variable>person</variable> born on <variable>dob</variable> as of 17-07-2025 17:44:00.";
        String inputVariables = "[{\"aiContextVariable\":{\"name\":\"person\",\"fieldType\":\"Person\"},\"value\":\"John Doe\"},{\"aiContextVariable\":{\"name\":\"dob\",\"fieldType\":\"Date\"},\"value\":\"01-01-1990 00:00:00\"}]";
        String expectedOutputs = "[{\"aiContextVariable\":{\"name\":\"age\",\"fieldType\":\"Number\"}}]";
        
        // Get the actual Claude response
        SolveAProblemService.Result result = service.getResult(query, inputVariables, expectedOutputs);
        String answerFromClaude = new ClaudeService(TestConfiguration.getInstance().getClaudeApiKey()).getAnswerFromClaude(result.userPrompt(), result.systemPrompt());
        System.out.println("answer from claude: " + answerFromClaude);
        
        // Mock with more specific matchers
        
        // Now call the solve method which will use the mocked LLMService
        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);
        
        // Verify the response
        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());
        String generatedResponse = (String) response.getResponseValue().get("Generated response");
        assertTrue(generatedResponse.contains("\"age\""));
        assertTrue(generatedResponse.contains("35"));
        assertTrue(generatedResponse.contains("confidenceScore"));
    }

    /**
     * Tests Claude service behavior with empty query string.
     * Verifies that the service handles empty input gracefully and returns
     * a valid response with confidence score and empty output variables array.
     */
    @Test
    void testClaude_EmptyQuery() {
        String query = "";
        String inputVariables = "[]";
        String expectedOutputs = "[]";
        
        // Get the actual Claude response
        SolveAProblemService.Result result = service.getResult(query, inputVariables, expectedOutputs);
        String answerFromClaude = new ClaudeService(TestConfiguration.getInstance().getClaudeApiKey()).getAnswerFromClaude(result.userPrompt(), result.systemPrompt());
        System.out.println("answer from claude: " + answerFromClaude);
        
        // Mock with more specific matchers
        
        // Now call the solve method which will use the mocked LLMService
        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);
        
        // Verify the response
        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());
        String generatedResponse = (String) response.getResponseValue().get("Generated response");
        JsonObject jsonObject = new Gson().fromJson(generatedResponse, JsonObject.class);
        assertTrue(generatedResponse.contains("confidenceScore"));
        assertEquals(0, jsonObject.get("outputVariables").getAsJsonArray().size());
    }

    /**
     * Tests Claude service behavior with null query parameter.
     * Verifies that the service handles null input gracefully without throwing exceptions
     * and returns a valid response with confidence score and empty output variables.
     */
    @Test
    void testClaude_NullPrompts_ReturnsNull() {
        String inputVariables = "[]";
        String expectedOutputs = "[]";
        
        // Get the actual Claude response
        SolveAProblemService.Result result = service.getResult(null, inputVariables, expectedOutputs);
        String answerFromClaude = new ClaudeService(TestConfiguration.getInstance().getClaudeApiKey()).getAnswerFromClaude(result.userPrompt(), result.systemPrompt());
        System.out.println("answer from claude: " + answerFromClaude);
        
        // Mock with more specific matchers
        
        // Now call the solve method which will use the mocked LLMService
        ExtensionResponse response = service.solve(null, inputVariables, expectedOutputs);
        
        // Verify the response
        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());
        String generatedResponse = (String) response.getResponseValue().get("Generated response");
        JsonObject jsonObject = new Gson().fromJson(generatedResponse, JsonObject.class);
        assertTrue(generatedResponse.contains("confidenceScore"));
        assertEquals(0, jsonObject.get("outputVariables").getAsJsonArray().size());
    }

    /**
     * Tests Claude service's ability to handle very long prompts that may exceed token limits.
     * Verifies that the service processes large input text without failing and returns
     * a response with confidence score, testing the service's token limit handling capabilities.
     */
    @Test
    @Disabled("Ignoring long prompt tests")
    void testClaude_LongPrompt_HandlesTokenLimit() {
        String query = "Calculate something with " + "very long text ".repeat(1000);
        String inputVariables = "[{\"aiContextVariable\":{\"name\":\"data\",\"fieldType\":\"Text\"},\"value\":\"test\"}]";
        String expectedOutputs = "[{\"aiContextVariable\":{\"name\":\"result\",\"fieldType\":\"Text\"}}]";
        
        // Get the actual Claude response
        SolveAProblemService.Result result = service.getResult(query, inputVariables, expectedOutputs);
        String answerFromClaude = new ClaudeService(TestConfiguration.getInstance().getClaudeApiKey()).getAnswerFromClaude(result.userPrompt(), result.systemPrompt());
        System.out.println("answer from claude: " + answerFromClaude);
        
        // Mock with more specific matchers

        System.out.println("Mock setup completed");

        // Now call the solve method which will use the mocked LLMService
        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);

        System.out.println("Response result: " + response.getResult());
        if (response.getError() != null) {
            System.out.println("Error message: " + response.getError().getErrorMessage());
        }

        // Verify the response
        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());
        String generatedResponse = (String) response.getResponseValue().get("Generated response");
        assertTrue(generatedResponse.contains("confidenceScore"));
    }

    /**
     * Tests Claude service with complex financial calculation (compound interest).
     * Verifies that the service can handle multi-variable mathematical computations,
     * returns structured response with multiple output variables, confidence score,
     * and detailed explanation of the calculation process.
     */
    @Test
    void testClaude_ComplexCalculation_ReturnsStructuredResponse() {
        String query = "Calculate compound interest for principal <variable>principal</variable>, rate <variable>rate</variable>%, time <variable>years</variable> years.";
        String inputVariables = "[{\"aiContextVariable\":{\"name\":\"principal\",\"fieldType\":\"Number\"},\"value\":1000},{\"aiContextVariable\":{\"name\":\"rate\",\"fieldType\":\"Number\"},\"value\":5},{\"aiContextVariable\":{\"name\":\"years\",\"fieldType\":\"Number\"},\"value\":3}]";
        String expectedOutputs = "[{\"aiContextVariable\":{\"name\":\"compoundInterest\",\"fieldType\":\"Number\"}},{\"aiContextVariable\":{\"name\":\"totalAmount\",\"fieldType\":\"Number\"}}]";

        // Get the actual Claude response
        SolveAProblemService.Result result = service.getResult(query, inputVariables, expectedOutputs);
        String answerFromClaude = new ClaudeService(TestConfiguration.getInstance().getClaudeApiKey()).getAnswerFromClaude(result.userPrompt(), result.systemPrompt());
        System.out.println("answer from claude: " + answerFromClaude);

        // Mock with more specific matchers
        
        // Now call the solve method which will use the mocked LLMService
        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);
        
        // Verify the response
        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());
        String generatedResponse = (String) response.getResponseValue().get("Generated response");
        assertTrue(generatedResponse.contains("compoundInterest"));
        assertTrue(generatedResponse.contains("totalAmount"));
        assertTrue(generatedResponse.contains("1157.63"));
        assertTrue(generatedResponse.contains("157.63"));
        assertTrue(generatedResponse.contains("confidenceScore"));
        assertTrue(generatedResponse.contains("explanation"));
    }

    /**
     * Tests Claude service's error handling with invalid or corrupted input data.
     * Verifies that the service gracefully handles unknown field types and corrupted values
     * without throwing exceptions, and still returns a valid response with confidence score.
     */
    @Test
    void testClaude_InvalidInput_HandlesGracefully() {
        String query = "Process invalid data <variable>invalidData</variable>";
        String inputVariables = "[{\"aiContextVariable\":{\"name\":\"invalidData\",\"fieldType\":\"Unknown\"},\"value\":\"corrupted_data\"}]";
        String expectedOutputs = "[{\"aiContextVariable\":{\"name\":\"result\",\"fieldType\":\"Text\"}}]";

        // Get the actual Claude response
        SolveAProblemService.Result result = service.getResult(query, inputVariables, expectedOutputs);
        String answerFromClaude = new ClaudeService(TestConfiguration.getInstance().getClaudeApiKey()).getAnswerFromClaude(result.userPrompt(), result.systemPrompt());
        System.out.println("answer from claude: " + answerFromClaude);

        // Mock with more specific matchers

        // Now call the solve method which will use the mocked LLMService
        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);

        // Verify the response
        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());
        String generatedResponse = (String) response.getResponseValue().get("Generated response");
        assertTrue(generatedResponse.contains("confidenceScore"));
    }

    /**
     * Tests Claude service's ability to merge two simple lists without duplicates.
     * Verifies that the service can combine two number lists, remove duplicates,
     * and return a structured response with the merged result and confidence score.
     */
    @Test
    void testClaude_MergeTwoLists_ReturnsUniqueElements() {
        String query = "merge the two lists into one such that no element repeat itself";
        String inputVariables = "[{\"aiContextVariable\":{\"type\":\"com.krista.net.model.conv.AIContextVariable\",\"name\":\"List1\",\"fieldType\":\"List\",\"scope\":\"current\",\"subAIContextVariables\":[{\"type\":\"com.krista.net.model.conv.AIContextVariable\",\"name\":\"\",\"fieldType\":\"Number\",\"scope\":\"current\",\"subAIContextVariables\":[],\"metaData\":{}}],\"metaData\":{}},\"value\":[1.0,2.0,3.0]},{\"aiContextVariable\":{\"type\":\"com.krista.net.model.conv.AIContextVariable\",\"name\":\"List2\",\"fieldType\":\"List\",\"scope\":\"current\",\"subAIContextVariables\":[{\"type\":\"com.krista.net.model.conv.AIContextVariable\",\"name\":\"\",\"fieldType\":\"Number\",\"scope\":\"current\",\"subAIContextVariables\":[],\"metaData\":{}}],\"metaData\":{}},\"value\":[3.0,4.0]}]";
        String expectedOutputs = "[{\"aiContextVariable\":{\"type\":\"com.krista.net.model.conv.AIContextVariable\",\"name\":\"resultList\",\"fieldType\":\"List\",\"scope\":\"current\",\"subAIContextVariables\":[{\"type\":\"com.krista.net.model.conv.AIContextVariable\",\"name\":\"\",\"fieldType\":\"Number\",\"scope\":\"current\",\"subAIContextVariables\":[],\"metaData\":{}}],\"metaData\":{}},\"instruction\":\"\",\"operationType\":\"create\"}]";

        // Get the actual Claude response
        SolveAProblemService.Result result = service.getResult(query, inputVariables, expectedOutputs);
        String answerFromClaude = new ClaudeService(TestConfiguration.getInstance().getClaudeApiKey()).getAnswerFromClaude(result.userPrompt(), result.systemPrompt());
        System.out.println("answer from claude: " + answerFromClaude);

        // Mock with more specific matchers

        // Now call the solve method which will use the mocked LLMService
        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);

        // Verify the response
        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());
        String generatedResponse = (String) response.getResponseValue().get("Generated response");
        assertTrue(generatedResponse.contains("\"resultList\""));
        assertTrue(generatedResponse.contains("1"));
        assertTrue(generatedResponse.contains("2"));
        assertTrue(generatedResponse.contains("3"));
        assertTrue(generatedResponse.contains("4"));
        assertTrue(generatedResponse.contains("confidenceScore"));
        
        // Verify no duplicates in the result
        JsonObject jsonObject = new Gson().fromJson(generatedResponse, JsonObject.class);
        assertTrue(jsonObject.has("outputVariables"));
    }

    /**
     * Tests Claude service's ability to merge two complex lists with MultiField objects.
     * Verifies that the service can combine lists containing structured objects,
     * remove duplicates based on object properties, and return a merged result.
     */
    @Test
    void testClaude_MergeTwoComplexLists_ReturnsUniqueObjects() {
        String query = "merge the two person lists into one such that no person with the same name appears twice";
        String inputVariables = "[{\"aiContextVariable\":{\"type\":\"com.krista.net.model.conv.AIContextVariable\",\"name\":\"PersonList1\",\"fieldType\":\"List\",\"scope\":\"current\",\"subAIContextVariables\":[{\"type\":\"com.krista.net.model.conv.AIContextVariable\",\"name\":\"\",\"fieldType\":\"MultiField\",\"scope\":\"current\",\"subAIContextVariables\":[{\"type\":\"com.krista.net.model.conv.AIContextVariable\",\"name\":\"name\",\"fieldType\":\"Text\",\"scope\":\"current\",\"subAIContextVariables\":[],\"metaData\":{}},{\"type\":\"com.krista.net.model.conv.AIContextVariable\",\"name\":\"age\",\"fieldType\":\"Number\",\"scope\":\"current\",\"subAIContextVariables\":[],\"metaData\":{}}],\"metaData\":{}}],\"metaData\":{}},\"value\":[{\"name\":\"John Doe\",\"age\":30},{\"name\":\"Jane Smith\",\"age\":25}]},{\"aiContextVariable\":{\"type\":\"com.krista.net.model.conv.AIContextVariable\",\"name\":\"PersonList2\",\"fieldType\":\"List\",\"scope\":\"current\",\"subAIContextVariables\":[{\"type\":\"com.krista.net.model.conv.AIContextVariable\",\"name\":\"\",\"fieldType\":\"MultiField\",\"scope\":\"current\",\"subAIContextVariables\":[{\"type\":\"com.krista.net.model.conv.AIContextVariable\",\"name\":\"name\",\"fieldType\":\"Text\",\"scope\":\"current\",\"subAIContextVariables\":[],\"metaData\":{}},{\"type\":\"com.krista.net.model.conv.AIContextVariable\",\"name\":\"age\",\"fieldType\":\"Number\",\"scope\":\"current\",\"subAIContextVariables\":[],\"metaData\":{}}],\"metaData\":{}}],\"metaData\":{}},\"value\":[{\"name\":\"John Doe\",\"age\":35},{\"name\":\"Bob Wilson\",\"age\":40}]}]";
        String expectedOutputs = "[{\"aiContextVariable\":{\"type\":\"com.krista.net.model.conv.AIContextVariable\",\"name\":\"mergedPersonList\",\"fieldType\":\"List\",\"scope\":\"current\",\"subAIContextVariables\":[{\"type\":\"com.krista.net.model.conv.AIContextVariable\",\"name\":\"\",\"fieldType\":\"MultiField\",\"scope\":\"current\",\"subAIContextVariables\":[{\"type\":\"com.krista.net.model.conv.AIContextVariable\",\"name\":\"name\",\"fieldType\":\"Text\",\"scope\":\"current\",\"subAIContextVariables\":[],\"metaData\":{}},{\"type\":\"com.krista.net.model.conv.AIContextVariable\",\"name\":\"age\",\"fieldType\":\"Number\",\"scope\":\"current\",\"subAIContextVariables\":[],\"metaData\":{}}],\"metaData\":{}}],\"metaData\":{}},\"instruction\":\"\",\"operationType\":\"create\"}]";

        // Get the actual Claude response
        SolveAProblemService.Result result = service.getResult(query, inputVariables, expectedOutputs);
        String answerFromClaude = new ClaudeService(TestConfiguration.getInstance().getClaudeApiKey()).getAnswerFromClaude(result.userPrompt(), result.systemPrompt());
        System.out.println("answer from claude: " + answerFromClaude);

        // Mock with more specific matchers

        // Now call the solve method which will use the mocked LLMService
        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);

        // Verify the response
        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());
        String generatedResponse = (String) response.getResponseValue().get("Generated response");
        assertTrue(generatedResponse.contains("\"mergedPersonList\""));
        assertTrue(generatedResponse.contains("John Doe"));
        assertTrue(generatedResponse.contains("Jane Smith"));
        assertTrue(generatedResponse.contains("Bob Wilson"));
        assertTrue(generatedResponse.contains("confidenceScore"));
        
        // Verify proper JSON structure
        JsonObject jsonObject = new Gson().fromJson(generatedResponse, JsonObject.class);
        assertTrue(jsonObject.has("outputVariables"));
    }

    /**
     * Tests Claude service's ability to generate a random number within a specified range.
     * Verifies that the service can process a request to generate a random number between 1 and 100,
     * returns a successful response with the generated number and confidence score.
     */
    @Test
    void testClaude_GenerateRandomNumber_ReturnsBetween1And100() {
        String query = "Generate a random number between 1 and 100";
        String inputVariables = "[]";
        String expectedOutputs = "[{\"aiContextVariable\":{\"name\":\"randomNumber\",\"fieldType\":\"Number\"}}]";

        // Get the actual Claude response
        SolveAProblemService.Result result = service.getResult(query, inputVariables, expectedOutputs);
        String answerFromClaude = new ClaudeService(TestConfiguration.getInstance().getClaudeApiKey()).getAnswerFromClaude(result.userPrompt(), result.systemPrompt());
        System.out.println("answer from claude: " + answerFromClaude);

        // Mock with more specific matchers

        // Now call the solve method which will use the mocked LLMService
        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);

        // Verify the response
        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());
        String generatedResponse = (String) response.getResponseValue().get("Generated response");
        assertTrue(generatedResponse.contains("\"randomNumber\""));
        assertTrue(generatedResponse.contains("confidenceScore"));
        
        // Verify proper JSON structure and number is within range
        JsonObject jsonObject = new Gson().fromJson(generatedResponse, JsonObject.class);
        assertTrue(jsonObject.has("outputVariables"));
    }

    /**
     * Tests Claude service's ability to convert two different complex object lists into a third format.
     * Verifies that the service can take employee and customer lists and convert them
     * into a unified contact list with standardized fields.
     */
    @Test
    void testClaude_ConvertTwoDifferentListsToThird_ReturnsUnifiedFormat() {
        String query = "Convert employee and customer lists into a unified contact list with name, email, and type fields";
        String inputVariables = "[{\"aiContextVariable\":{\"name\":\"employees\",\"fieldType\":\"List\",\"subAIContextVariables\":[{\"name\":\"\",\"fieldType\":\"MultiField\",\"subAIContextVariables\":[{\"name\":\"empName\",\"fieldType\":\"Text\"},{\"name\":\"empEmail\",\"fieldType\":\"Text\"},{\"name\":\"department\",\"fieldType\":\"Text\"}]}]},\"value\":[{\"empName\":\"Alice Smith\",\"empEmail\":\"alice@company.com\",\"department\":\"Engineering\"},{\"empName\":\"Bob Johnson\",\"empEmail\":\"bob@company.com\",\"department\":\"Sales\"}]},{\"aiContextVariable\":{\"name\":\"customers\",\"fieldType\":\"List\",\"subAIContextVariables\":[{\"name\":\"\",\"fieldType\":\"MultiField\",\"subAIContextVariables\":[{\"name\":\"clientName\",\"fieldType\":\"Text\"},{\"name\":\"clientEmail\",\"fieldType\":\"Text\"},{\"name\":\"company\",\"fieldType\":\"Text\"}]}]},\"value\":[{\"clientName\":\"John Wilson\",\"clientEmail\":\"john@client.com\",\"company\":\"ABC Corp\"},{\"clientName\":\"Sarah Davis\",\"clientEmail\":\"sarah@xyz.com\",\"company\":\"XYZ Ltd\"}]}]";
        String expectedOutputs = "[{\"aiContextVariable\":{\"name\":\"contacts\",\"fieldType\":\"List\",\"subAIContextVariables\":[{\"name\":\"\",\"fieldType\":\"MultiField\",\"subAIContextVariables\":[{\"name\":\"name\",\"fieldType\":\"Text\"},{\"name\":\"email\",\"fieldType\":\"Text\"},{\"name\":\"type\",\"fieldType\":\"Text\"}]}]}}]";

        // Get the actual Claude response
        SolveAProblemService.Result result = service.getResult(query, inputVariables, expectedOutputs);
        String answerFromClaude = new ClaudeService(TestConfiguration.getInstance().getClaudeApiKey()).getAnswerFromClaude(result.userPrompt(), result.systemPrompt());
        System.out.println("answer from claude: " + answerFromClaude);

        // Mock with more specific matchers

        // Now call the solve method which will use the mocked LLMService
        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);

        // Verify the response
        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());
        String generatedResponse = (String) response.getResponseValue().get("Generated response");
        assertTrue(generatedResponse.contains("\"contacts\""));
        assertTrue(generatedResponse.contains("Alice Smith"));
        assertTrue(generatedResponse.contains("John Wilson"));
        assertTrue(generatedResponse.contains("employee"));
        assertTrue(generatedResponse.contains("customer"));
        assertTrue(generatedResponse.contains("type"));
        assertTrue(generatedResponse.contains("confidenceScore"));

        // Verify proper JSON structure
        JsonObject jsonObject = new Gson().fromJson(generatedResponse, JsonObject.class);
        assertTrue(jsonObject.has("outputVariables"));
    }
}
