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

import app.krista.extension.executor.Extension;
import app.krista.extension.executor.ExtensionResponse;
import app.krista.extension.executor.Invoker;
import app.krista.extensions.ai.studio_ai.service.LLMService;
import app.krista.extensions.ai.studio_ai.service.OpenAiService;
import app.krista.extensions.ai.studio_ai.solve_a_problem.SolveAProblemService;
import app.krista.ksdk.files.FileRepository;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import app.krista.extensions.ai.studio_ai.config.TestConfiguration;

import static app.krista.extensions.ai.studio_ai.constants.Constants.KRISTA_LLM_EXTENSION_ID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

/**
 * End-to-End Integration Tests for Solve a Problem Feature
 * <p>
 * These tests make ACTUAL API calls to OpenAI (not fully mocked):
 * 1. Sends real query to OpenAI API
 * 2. OpenAI generates script or direct data
 * 3. If script, executes it with GraalVM
 * 4. Verifies final results
 * <p>
 * Pattern (same as SolveAProblemOpenAiServiceTest):
 * - Call OpenAI API directly to get real response
 * - Mock the LLMService to return that real response
 * - Execute full flow including script execution
 * <p>
 * To run these tests:
 * 1. Remove @Disabled annotation
 * 2. Set API key: OPENAI_API_KEY=your-key or create test.properties file
 * 3. Run: ./gradlew test --tests SolveAProblemE2EIntegrationTest
 * <p>
 * Note: These tests will consume API credits!
 */
@Disabled
class SolveAProblemE2EIntegrationTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(SolveAProblemE2EIntegrationTest.class);

    @Mock
    private Invoker selfInvoker;

    @Mock
    private FileRepository fileRepository;

    private SolveAProblemService service;
    private LLMService llmService;
    private Gson gson;

    @BeforeEach
    void setUp() {
        LOGGER.info("Setting up E2E integration test...");

        MockitoAnnotations.openMocks(this);

        // Reset LLMService singleton state so each test gets a fresh instance
        resetSingleton();

        // Mock selfInvoker with attributes containing API key
        Map<String, Object> attributes = new HashMap<>();
        attributes.put("Primary LLM", "OpenAI");
        attributes.put("Primary LLM API Key", TestConfiguration.getInstance().getOpenAiApiKey());
        when(selfInvoker.getAttributes()).thenReturn(attributes);

        llmService = LLMService.getInstance(selfInvoker, null);
        service = new SolveAProblemService(fileRepository, llmService);
        gson = new Gson();

        LOGGER.info("E2E test setup complete - ready to make REAL OpenAI API calls");
    }

    private static void resetSingleton() {
        try {
            Field[] fields = LLMService.class.getDeclaredFields();
            for (Field f : fields) {
                if (!Modifier.isStatic(f.getModifiers())) continue;
                if (!f.getType().equals(LLMService.class)) continue;

                f.setAccessible(true);
                f.set(null, null);
                return;
            }
            // fallback to common name "instance"
            try {
                Field instanceField = LLMService.class.getDeclaredField("instance");
                instanceField.setAccessible(true);
                instanceField.set(null, null);
            } catch (NoSuchFieldException ignored) { /* ignore */ }
        } catch (Throwable t) {
            // don't fail test setup if we can't reset - print warning for debugging
            LOGGER.warn("Warning: could not reset singleton for {}: {}", LLMService.class.getName(), t.getMessage());
        }
    }

    /**
     * E2E Test 1: Simple transformation with LARGE dataset → Should generate SCRIPT
     * <p>
     * Flow:
     * 1. Send query to OpenAI: "Extract name and email from users"
     * 2. OpenAI generates JavaScript script
     * 3. GraalVM executes script with input data
     * 4. Verify transformed results
     */
    @Test
    void testE2E_LargeDataset_ScriptGeneration_EmailExtraction() {
        LOGGER.info("=== E2E Test 1: Large Dataset Script Generation ===");

        String query = "Extract name and email from users";

        // Create large dataset (50 users)
        StringBuilder usersJson = new StringBuilder("[");
        for (int i = 1; i <= 50; i++) {
            if (i > 1) usersJson.append(",");
            usersJson.append(String.format(
                    "{\"fullName\":\"User %d\",\"email\":\"user%d@example.com\",\"age\":%d}",
                    i, i, 20 + (i % 30)
            ));
        }
        usersJson.append("]");

        String inputVariables = String.format(
                "[{\"aiContextVariable\":{\"name\":\"users\",\"fieldType\":\"List\"},\"value\":%s}]",
                usersJson.toString()
        );

        String expectedOutputs = "[{\"aiContextVariable\":{\"name\":\"userList\",\"fieldType\":\"List\"," +
                "\"subAIContextVariables\":[{\"name\":\"\",\"fieldType\":\"MultiField\"," +
                "\"subAIContextVariables\":[{\"name\":\"name\",\"fieldType\":\"Text\"},{\"name\":\"email\",\"fieldType\":\"Text\"}]}]}}]";

        // Get the actual OpenAI response (REAL API CALL!)
        LOGGER.info("Making REAL OpenAI API call...");
        SolveAProblemService.Result result = service.getResult(query, inputVariables, expectedOutputs);
        String answerFromOpenAi = new OpenAiService(TestConfiguration.getInstance().getOpenAiApiKey()).getAnswerFromOpenAi(result.userPrompt(), result.systemPrompt());
        LOGGER.info("OpenAI response received: {}", answerFromOpenAi);

        // Mock with the real OpenAI response

        // Now call the solve method which will execute the script
        LOGGER.info("Executing script with GraalVM...");
        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);

        LOGGER.info("Response received: {}", response.getResult());
        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());

        String generatedResponse = (String) response.getResponseValue().get("Generated response");
        LOGGER.info("Generated response: {}", generatedResponse);

        // Verify response structure
        JsonObject jsonObject = gson.fromJson(generatedResponse, JsonObject.class);
        assertTrue(jsonObject.has("outputVariables"));
        assertTrue(jsonObject.has("confidenceScore"));

        JsonArray outputVars = jsonObject.getAsJsonArray("outputVariables");
        assertFalse(outputVars.isEmpty());

        JsonObject userListVar = outputVars.get(0).getAsJsonObject();
        assertEquals("userList", userListVar.get("name").getAsString());

        // Verify script was executed and replaced with actual data
        assertTrue(userListVar.has("value"), "Script should have been executed and replaced with value");
        assertFalse(userListVar.has("script"), "Script field should be removed after execution");

        JsonArray users = userListVar.getAsJsonArray("value");
        assertEquals(50, users.size(), "Should have 50 transformed users");

        // Verify first user has correct structure
        JsonObject firstUser = users.get(0).getAsJsonObject();
        assertTrue(firstUser.has("name") || firstUser.has("fullName"));
        assertTrue(firstUser.has("email"));

        LOGGER.info("✅ E2E Test 1 PASSED: Script generated, executed, and returned 50 users");
    }

    /**
     * E2E Test 2: Script with NO-REGEX pattern (currency cleaning)
     * <p>
     * Flow:
     * 1. Send query: "Remove currency symbols from prices"
     * 2. OpenAI generates script using split().join() (NO REGEX!)
     * 3. GraalVM executes script
     * 4. Verify cleaned prices
     */
    @Test
    void testE2E_NoRegex_CurrencyCleaning() {
        LOGGER.info("=== E2E Test 2: NO-REGEX Currency Cleaning ===");

        String query = "Remove currency symbols (£, $) from prices and convert to numbers";

        // Create dataset with currency symbols
        String inputVariables = "[{\"aiContextVariable\":{\"name\":\"products\",\"fieldType\":\"List\"}," +
                "\"value\":[" +
                "{\"name\":\"Laptop\",\"price\":\"£1,299.99\"}," +
                "{\"name\":\"Mouse\",\"price\":\"$29.99\"}," +
                "{\"name\":\"Keyboard\",\"price\":\"£79.50\"}" +
                "]}]";

        String expectedOutputs = "[{\"aiContextVariable\":{\"name\":\"cleanedProducts\",\"fieldType\":\"List\"," +
                "\"subAIContextVariables\":[{\"name\":\"\",\"fieldType\":\"MultiField\"," +
                "\"subAIContextVariables\":[{\"name\":\"name\",\"fieldType\":\"Text\"},{\"name\":\"price\",\"fieldType\":\"Text\"}]}]}}]";

        // Get the actual OpenAI response (REAL API CALL!)
        LOGGER.info("Making REAL OpenAI API call...");
        SolveAProblemService.Result result = service.getResult(query, inputVariables, expectedOutputs);
        String answerFromOpenAi = new OpenAiService(TestConfiguration.getInstance().getOpenAiApiKey()).getAnswerFromOpenAi(result.userPrompt(), result.systemPrompt());
        LOGGER.info("OpenAI response received: {}", answerFromOpenAi);

        // Mock with the real OpenAI response

        // Now call the solve method which will execute the script
        LOGGER.info("Executing script with GraalVM...");
        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);

        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());

        String generatedResponse = (String) response.getResponseValue().get("Generated response");
        LOGGER.info("Generated response: {}", generatedResponse);

        JsonObject jsonObject = gson.fromJson(generatedResponse, JsonObject.class);
        JsonArray outputVars = jsonObject.getAsJsonArray("outputVariables");
        JsonObject cleanedVar = outputVars.get(0).getAsJsonObject();

        // Verify script was executed
        assertTrue(cleanedVar.has("value"));
        JsonArray products = cleanedVar.getAsJsonArray("value");

        // Verify prices are cleaned (no currency symbols)
        for (int i = 0; i < products.size(); i++) {
            JsonObject product = products.get(i).getAsJsonObject();
            String price = product.get("price").getAsString();
            assertFalse(price.contains("£"), "Price should not contain £");
            assertFalse(price.contains("$"), "Price should not contain $");
            LOGGER.info("Cleaned price: {}", price);
        }

        LOGGER.info("✅ E2E Test 2 PASSED: NO-REGEX currency cleaning successful");
    }

    /**
     * E2E Test 3: AI Judgment task → Should use DIRECT DATA (not script)
     * <p>
     * Flow:
     * 1. Send query: "Categorize products by sentiment"
     * 2. OpenAI uses AI judgment (cannot use script)
     * 3. Returns direct data with sentiment analysis
     * 4. Verify sentiment categories
     */
    @Test
    void testE2E_AIJudgment_SentimentAnalysis() {
        LOGGER.info("=== E2E Test 3: AI Judgment - Sentiment Analysis ===");

        String query = "Categorize products by sentiment based on reviews (Positive, Negative, or Neutral)";

        String inputVariables = "[{\"aiContextVariable\":{\"name\":\"products\",\"fieldType\":\"List\"}," +
                "\"value\":[" +
                "{\"name\":\"Laptop Pro\",\"review\":\"Amazing product! Best purchase ever!\"}," +
                "{\"name\":\"Wireless Mouse\",\"review\":\"Terrible quality, broke after 2 days\"}," +
                "{\"name\":\"Keyboard\",\"review\":\"It's okay, nothing special\"}," +
                "{\"name\":\"Monitor\",\"review\":\"Excellent display, highly recommend!\"}" +
                "]}]";

        String expectedOutputs = "[{\"aiContextVariable\":{\"name\":\"categorizedProducts\",\"fieldType\":\"List\"," +
                "\"subAIContextVariables\":[{\"name\":\"\",\"fieldType\":\"MultiField\"," +
                "\"subAIContextVariables\":[{\"name\":\"name\",\"fieldType\":\"Text\"},{\"name\":\"review\",\"fieldType\":\"Text\"},{\"name\":\"sentiment\",\"fieldType\":\"Text\"}]}]}}]";

        // Get the actual OpenAI response (REAL API CALL!)
        LOGGER.info("Making REAL OpenAI API call...");
        SolveAProblemService.Result result = service.getResult(query, inputVariables, expectedOutputs);
        String answerFromOpenAi = new OpenAiService(TestConfiguration.getInstance().getOpenAiApiKey()).getAnswerFromOpenAi(result.userPrompt(), result.systemPrompt());
        LOGGER.info("OpenAI response received: {}", answerFromOpenAi);

        // Mock with the real OpenAI response

        // Now call the solve method (should use direct data, not script)
        LOGGER.info("Processing response (should use direct data)...");
        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);

        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());

        String generatedResponse = (String) response.getResponseValue().get("Generated response");
        LOGGER.info("Generated response: {}", generatedResponse);

        JsonObject jsonObject = gson.fromJson(generatedResponse, JsonObject.class);
        JsonArray outputVars = jsonObject.getAsJsonArray("outputVariables");
        JsonObject categorizedVar = outputVars.get(0).getAsJsonObject();

        // Verify direct data was used (not script)
        assertTrue(categorizedVar.has("value"), "Should use direct data for AI judgment");
        assertFalse(categorizedVar.has("script"), "Should NOT use script for sentiment analysis");

        JsonArray products = categorizedVar.getAsJsonArray("value");
        assertEquals(4, products.size());

        // Verify sentiment categories exist
        for (int i = 0; i < products.size(); i++) {
            JsonObject product = products.get(i).getAsJsonObject();
            assertTrue(product.has("sentiment") || product.has("category"));
            LOGGER.info("Product: {}, Sentiment: {}",
                    product.get("name").getAsString(),
                    product.has("sentiment") ? product.get("sentiment").getAsString() : product.get("category").getAsString()
            );
        }

        LOGGER.info("✅ E2E Test 3 PASSED: AI judgment used direct data (not script)");
    }

    /**
     * E2E Test 4: NO-REGEX edge case - Remove all digits from text
     * <p>
     * Flow:
     * 1. Send query: "Remove all digits from product codes"
     * 2. OpenAI generates script using character-by-character loop (NO REGEX!)
     * 3. GraalVM executes script
     * 4. Verify digits are removed
     */
    @Test
    void testE2E_NoRegex_RemoveDigits() {
        LOGGER.info("=== E2E Test 4: NO-REGEX Remove Digits ===");

        String query = "Remove all digits from product codes";

        String inputVariables = "[{\"aiContextVariable\":{\"name\":\"products\",\"fieldType\":\"List\"}," +
                "\"value\":[" +
                "{\"code\":\"PROD-123-ABC\"}," +
                "{\"code\":\"ITEM-456-XYZ\"}," +
                "{\"code\":\"SKU-789-DEF\"}" +
                "]}]";

        String expectedOutputs = "[{\"aiContextVariable\":{\"name\":\"cleanedProducts\",\"fieldType\":\"List\"," +
                "\"subAIContextVariables\":[{\"name\":\"\",\"fieldType\":\"MultiField\"," +
                "\"subAIContextVariables\":[{\"name\":\"code\",\"fieldType\":\"Text\"}]}]}}]";

        // Get the actual OpenAI response (REAL API CALL!)
        LOGGER.info("Making REAL OpenAI API call...");
        SolveAProblemService.Result result = service.getResult(query, inputVariables, expectedOutputs);
        String answerFromOpenAi = new OpenAiService(TestConfiguration.getInstance().getOpenAiApiKey()).getAnswerFromOpenAi(result.userPrompt(), result.systemPrompt());
        LOGGER.info("OpenAI response received: {}", answerFromOpenAi);

        // Mock with the real OpenAI response

        // Now call the solve method which will execute the script
        LOGGER.info("Executing script with GraalVM...");
        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);

        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());

        String generatedResponse = (String) response.getResponseValue().get("Generated response");
        LOGGER.info("Generated response: {}", generatedResponse);

        JsonObject jsonObject = gson.fromJson(generatedResponse, JsonObject.class);
        JsonArray outputVars = jsonObject.getAsJsonArray("outputVariables");
        JsonObject cleanedVar = outputVars.get(0).getAsJsonObject();

        // Verify script was executed
        assertTrue(cleanedVar.has("value"));
        JsonArray products = cleanedVar.getAsJsonArray("value");

        // Verify digits are removed
        for (int i = 0; i < products.size(); i++) {
            JsonObject product = products.get(i).getAsJsonObject();
            String code = product.get("code").getAsString();
            assertFalse(code.matches(".*\\d.*"), "Code should not contain any digits");
            LOGGER.info("Cleaned code: {}", code);
        }

        LOGGER.info("✅ E2E Test 4 PASSED: NO-REGEX digit removal successful");
    }

    /**
     * E2E Test 5: NO-REGEX edge case - Split on multiple delimiters
     * <p>
     * Flow:
     * 1. Send query: "Split text on commas, semicolons, and pipes"
     * 2. OpenAI generates script using nested splits (NO REGEX!)
     * 3. GraalVM executes script
     * 4. Verify text is split correctly
     */
    @Test
    void testE2E_NoRegex_MultipleDelimiters() {
        LOGGER.info("=== E2E Test 5: NO-REGEX Multiple Delimiters ===");

        String query = "Split text on commas, semicolons, and pipes into array of words";

        String inputVariables = "[{\"aiContextVariable\":{\"name\":\"data\",\"fieldType\":\"List\"}," +
                "\"value\":[" +
                "{\"text\":\"apple,banana;cherry|date\"}," +
                "{\"text\":\"red;green,blue|yellow\"}" +
                "]}]";

        String expectedOutputs = "[{\"aiContextVariable\":{\"name\":\"splitData\",\"fieldType\":\"List\"," +
                "\"subAIContextVariables\":[{\"name\":\"\",\"fieldType\":\"MultiField\"," +
                "\"subAIContextVariables\":[{\"name\":\"text\",\"fieldType\":\"Text\"},{\"name\":\"words\",\"fieldType\":\"List\",\"subAIContextVariables\":[{\"name\":\"\",\"fieldType\":\"Text\"}]}]}]}}]";

        // Get the actual OpenAI response (REAL API CALL!)
        LOGGER.info("Making REAL OpenAI API call...");
        SolveAProblemService.Result result = service.getResult(query, inputVariables, expectedOutputs);
        String answerFromOpenAi = new OpenAiService(TestConfiguration.getInstance().getOpenAiApiKey()).getAnswerFromOpenAi(result.userPrompt(), result.systemPrompt());
        LOGGER.info("OpenAI response received: {}", answerFromOpenAi);

        // Mock with the real OpenAI response

        // Now call the solve method which will execute the script
        LOGGER.info("Executing script with GraalVM...");
        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);

        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());

        String generatedResponse = (String) response.getResponseValue().get("Generated response");
        LOGGER.info("Generated response: {}", generatedResponse);

        JsonObject jsonObject = gson.fromJson(generatedResponse, JsonObject.class);
        JsonArray outputVars = jsonObject.getAsJsonArray("outputVariables");
        JsonObject splitVar = outputVars.get(0).getAsJsonObject();

        // Verify script was executed
        assertTrue(splitVar.has("value"));
        JsonArray data = splitVar.getAsJsonArray("value");

        // Verify text is split correctly
        assertTrue(data.size() > 0);
        LOGGER.info("Split data: {}", data);

        LOGGER.info("✅ E2E Test 5 PASSED: NO-REGEX multiple delimiter split successful");
    }

    /**
     * E2E Test 6: Extract email domains (NO-REGEX)
     * <p>
     * Flow:
     * 1. Send query: "Extract domain from email addresses"
     * 2. OpenAI generates script using split('@')[1] (NO REGEX!)
     * 3. GraalVM executes script
     * 4. Verify domains are extracted
     */
    @Test
    void testE2E_NoRegex_ExtractEmailDomains() {
        LOGGER.info("=== E2E Test 6: NO-REGEX Extract Email Domains ===");

        String query = "Extract domain names from email addresses";

        // Create large dataset (50 emails)
        StringBuilder emailsJson = new StringBuilder("[");
        for (int i = 1; i <= 50; i++) {
            if (i > 1) emailsJson.append(",");
            emailsJson.append(String.format(
                    "{\"email\":\"user%d@example%d.com\"}",
                    i, (i % 5) + 1
            ));
        }
        emailsJson.append("]");

        String inputVariables = String.format(
                "[{\"aiContextVariable\":{\"name\":\"emails\",\"fieldType\":\"List\"},\"value\":%s}]",
                emailsJson.toString()
        );

        String expectedOutputs = "[{\"aiContextVariable\":{\"name\":\"emailDomains\",\"fieldType\":\"List\"," +
                "\"subAIContextVariables\":[{\"name\":\"\",\"fieldType\":\"MultiField\"," +
                "\"subAIContextVariables\":[{\"name\":\"email\",\"fieldType\":\"Text\"},{\"name\":\"domain\",\"fieldType\":\"Text\"}]}]}}]";

        // Get the actual OpenAI response (REAL API CALL!)
        LOGGER.info("Making REAL OpenAI API call...");
        SolveAProblemService.Result result = service.getResult(query, inputVariables, expectedOutputs);
        String answerFromOpenAi = new OpenAiService(TestConfiguration.getInstance().getOpenAiApiKey()).getAnswerFromOpenAi(result.userPrompt(), result.systemPrompt());
        LOGGER.info("OpenAI response received: {}", answerFromOpenAi);

        // Mock with the real OpenAI response

        // Now call the solve method which will execute the script
        LOGGER.info("Executing script with GraalVM...");
        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);

        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());

        String generatedResponse = (String) response.getResponseValue().get("Generated response");
        LOGGER.info("Generated response: {}", generatedResponse);

        JsonObject jsonObject = gson.fromJson(generatedResponse, JsonObject.class);
        JsonArray outputVars = jsonObject.getAsJsonArray("outputVariables");
        JsonObject domainsVar = outputVars.get(0).getAsJsonObject();

        // Verify script was executed
        assertTrue(domainsVar.has("value"));
        JsonArray emails = domainsVar.getAsJsonArray("value");
        assertEquals(50, emails.size());

        // Verify domains are extracted
        JsonObject firstEmail = emails.get(0).getAsJsonObject();
        assertTrue(firstEmail.has("domain"));
        String domain = firstEmail.get("domain").getAsString();
        assertTrue(domain.contains("example"));
        LOGGER.info("Extracted domain: {}", domain);

        LOGGER.info("✅ E2E Test 6 PASSED: NO-REGEX email domain extraction successful");
    }

    /**
     * E2E Test 7: Remove HTML tags (NO-REGEX)
     * <p>
     * Flow:
     * 1. Send query: "Remove HTML tags from text"
     * 2. OpenAI generates script using indexOf/substring loop (NO REGEX!)
     * 3. GraalVM executes script
     * 4. Verify HTML tags are removed
     */
    @Test
    void testE2E_NoRegex_RemoveHTMLTags() {
        LOGGER.info("=== E2E Test 7: NO-REGEX Remove HTML Tags ===");

        String query = "Remove all HTML tags from email addresses";

        // Create large dataset (50 users)
        StringBuilder usersJson = new StringBuilder("[");
        for (int i = 1; i <= 50; i++) {
            if (i > 1) usersJson.append(",");
            usersJson.append(String.format(
                    "{\"fullName\":\"User %d\",\"Email\":\"<u>user%d@example.com</u>\"}",
                    i, i
            ));
        }
        usersJson.append("]");

        String inputVariables = String.format(
                "[{\"aiContextVariable\":{\"name\":\"users\",\"fieldType\":\"List\"},\"value\":%s}]",
                usersJson.toString()
        );

        String expectedOutputs = "[{\"aiContextVariable\":{\"name\":\"cleanedUsers\",\"fieldType\":\"List\"," +
                "\"subAIContextVariables\":[{\"name\":\"\",\"fieldType\":\"MultiField\"," +
                "\"subAIContextVariables\":[{\"name\":\"fullName\",\"fieldType\":\"Text\"},{\"name\":\"email\",\"fieldType\":\"Text\"}]}]}}]";

        // Get the actual OpenAI response (REAL API CALL!)
        LOGGER.info("Making REAL OpenAI API call...");
        SolveAProblemService.Result result = service.getResult(query, inputVariables, expectedOutputs);
        String answerFromOpenAi = new OpenAiService(TestConfiguration.getInstance().getOpenAiApiKey()).getAnswerFromOpenAi(result.userPrompt(), result.systemPrompt());
        LOGGER.info("OpenAI response received: {}", answerFromOpenAi);

        // Mock with the real OpenAI response

        // Now call the solve method which will execute the script
        LOGGER.info("Executing script with GraalVM...");
        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);

        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());

        String generatedResponse = (String) response.getResponseValue().get("Generated response");
        LOGGER.info("Generated response: {}", generatedResponse);

        JsonObject jsonObject = gson.fromJson(generatedResponse, JsonObject.class);
        JsonArray outputVars = jsonObject.getAsJsonArray("outputVariables");
        JsonObject cleanedVar = outputVars.get(0).getAsJsonObject();

        // Verify script was executed
        assertTrue(cleanedVar.has("value"));
        JsonArray users = cleanedVar.getAsJsonArray("value");
        assertEquals(50, users.size());

        // Verify HTML tags are removed
        JsonObject firstUser = users.get(0).getAsJsonObject();
        String email = firstUser.get("email").getAsString();
        assertFalse(email.contains("<"), "Email should not contain <");
        assertFalse(email.contains(">"), "Email should not contain >");
        LOGGER.info("Cleaned email: {}", email);

        LOGGER.info("✅ E2E Test 7 PASSED: NO-REGEX HTML tag removal successful");
    }

    /**
     * E2E Test 8: Trim and remove extra whitespace (NO-REGEX)
     * <p>
     * Flow:
     * 1. Send query: "Clean product names by removing extra spaces"
     * 2. OpenAI generates script using trim() and while loop (NO REGEX!)
     * 3. GraalVM executes script
     * 4. Verify extra spaces are removed
     */
    @Test
    void testE2E_NoRegex_TrimWhitespace() {
        LOGGER.info("=== E2E Test 8: NO-REGEX Trim Whitespace ===");

        String query = "Clean product names by removing extra spaces and trimming";

        // Create large dataset (50 products)
        StringBuilder productsJson = new StringBuilder("[");
        for (int i = 1; i <= 50; i++) {
            if (i > 1) productsJson.append(",");
            productsJson.append(String.format(
                    "{\"name\":\"  Product   %d  \"}",
                    i
            ));
        }
        productsJson.append("]");

        String inputVariables = String.format(
                "[{\"aiContextVariable\":{\"name\":\"products\",\"fieldType\":\"List\"},\"value\":%s}]",
                productsJson.toString()
        );

        String expectedOutputs = "[{\"aiContextVariable\":{\"name\":\"cleanedProducts\",\"fieldType\":\"List\"," +
                "\"subAIContextVariables\":[{\"name\":\"\",\"fieldType\":\"MultiField\"," +
                "\"subAIContextVariables\":[{\"name\":\"name\",\"fieldType\":\"Text\"}]}]}}]";

        // Get the actual OpenAI response (REAL API CALL!)
        LOGGER.info("Making REAL OpenAI API call...");
        SolveAProblemService.Result result = service.getResult(query, inputVariables, expectedOutputs);
        String answerFromOpenAi = new OpenAiService(TestConfiguration.getInstance().getOpenAiApiKey()).getAnswerFromOpenAi(result.userPrompt(), result.systemPrompt());
        LOGGER.info("OpenAI response received: {}", answerFromOpenAi);

        // Mock with the real OpenAI response

        // Now call the solve method which will execute the script
        LOGGER.info("Executing script with GraalVM...");
        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);

        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());

        String generatedResponse = (String) response.getResponseValue().get("Generated response");
        LOGGER.info("Generated response: {}", generatedResponse);

        JsonObject jsonObject = gson.fromJson(generatedResponse, JsonObject.class);
        JsonArray outputVars = jsonObject.getAsJsonArray("outputVariables");
        JsonObject cleanedVar = outputVars.get(0).getAsJsonObject();

        // Verify script was executed
        assertTrue(cleanedVar.has("value"));
        JsonArray products = cleanedVar.getAsJsonArray("value");
        assertEquals(50, products.size());

        // Verify whitespace is cleaned
        JsonObject firstProduct = products.get(0).getAsJsonObject();
        String name = firstProduct.get("name").getAsString();
        assertFalse(name.startsWith(" "), "Name should not start with space");
        assertFalse(name.endsWith(" "), "Name should not end with space");
        assertFalse(name.contains("  "), "Name should not contain double spaces");
        LOGGER.info("Cleaned name: '{}'", name);

        LOGGER.info("✅ E2E Test 8 PASSED: NO-REGEX whitespace cleaning successful");
    }

    /**
     * E2E Test 9: Basic email validation (NO-REGEX)
     * <p>
     * Flow:
     * 1. Send query: "Validate email addresses"
     * 2. OpenAI generates script using indexOf checks (NO REGEX!)
     * 3. GraalVM executes script
     * 4. Verify validation results
     */
    @Test
    void testE2E_NoRegex_EmailValidation() {
        LOGGER.info("=== E2E Test 9: NO-REGEX Email Validation ===");

        String query = "Validate email addresses and flag invalid ones";

        // Create dataset with valid and invalid emails
        StringBuilder contactsJson = new StringBuilder("[");
        for (int i = 1; i <= 50; i++) {
            if (i > 1) contactsJson.append(",");
            // Mix valid and invalid emails
            if (i % 3 == 0) {
                contactsJson.append(String.format("{\"name\":\"User %d\",\"email\":\"invalid-email\"}", i));
            } else if (i % 5 == 0) {
                contactsJson.append(String.format("{\"name\":\"User %d\",\"email\":\"user%d@\"}", i, i));
            } else {
                contactsJson.append(String.format("{\"name\":\"User %d\",\"email\":\"user%d@example.com\"}", i, i));
            }
        }
        contactsJson.append("]");

        String inputVariables = String.format(
                "[{\"aiContextVariable\":{\"name\":\"contacts\",\"fieldType\":\"List\"},\"value\":%s}]",
                contactsJson.toString()
        );

        String expectedOutputs = "[{\"aiContextVariable\":{\"name\":\"validatedContacts\",\"fieldType\":\"List\"," +
                "\"subAIContextVariables\":[{\"name\":\"\",\"fieldType\":\"MultiField\"," +
                "\"subAIContextVariables\":[{\"name\":\"name\",\"fieldType\":\"Text\"},{\"name\":\"email\",\"fieldType\":\"Text\"},{\"name\":\"isValid\",\"fieldType\":\"Boolean\"}]}]}}]";

        // Get the actual OpenAI response (REAL API CALL!)
        LOGGER.info("Making REAL OpenAI API call...");
        SolveAProblemService.Result result = service.getResult(query, inputVariables, expectedOutputs);
        String answerFromOpenAi = new OpenAiService(TestConfiguration.getInstance().getOpenAiApiKey()).getAnswerFromOpenAi(result.userPrompt(), result.systemPrompt());
        LOGGER.info("OpenAI response received: {}", answerFromOpenAi);

        // Mock with the real OpenAI response

        // Now call the solve method which will execute the script
        LOGGER.info("Executing script with GraalVM...");
        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);

        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());

        String generatedResponse = (String) response.getResponseValue().get("Generated response");
        LOGGER.info("Generated response: {}", generatedResponse);

        JsonObject jsonObject = gson.fromJson(generatedResponse, JsonObject.class);
        JsonArray outputVars = jsonObject.getAsJsonArray("outputVariables");
        JsonObject validatedVar = outputVars.get(0).getAsJsonObject();

        // Verify script was executed
        assertTrue(validatedVar.has("value"));
        JsonArray contacts = validatedVar.getAsJsonArray("value");
        assertEquals(50, contacts.size());

        // Verify validation flags exist
        JsonObject firstContact = contacts.get(0).getAsJsonObject();
        assertTrue(firstContact.has("isValid") || firstContact.has("valid"));
        LOGGER.info("First contact validation: {}", firstContact);

        LOGGER.info("✅ E2E Test 9 PASSED: NO-REGEX email validation successful");
    }

    /**
     * E2E Test 10: Small dataset - should use direct data (not script)
     * <p>
     * Flow:
     * 1. Send query with small dataset (< 20 items)
     * 2. OpenAI returns direct data (not script)
     * 3. Verify no script execution needed
     */
    @Test
    void testE2E_SmallDataset_DirectData() {
        LOGGER.info("=== E2E Test 10: Small Dataset - Direct Data ===");

        String query = "Return list of users with name and age";

        String inputVariables = "[{\"aiContextVariable\":{\"name\":\"users\",\"fieldType\":\"List\"}," +
                "\"value\":[" +
                "{\"fullName\":\"John Doe\",\"age\":30}," +
                "{\"fullName\":\"Jane Smith\",\"age\":25}," +
                "{\"fullName\":\"Bob Wilson\",\"age\":35}" +
                "]}]";

        String expectedOutputs = "[{\"aiContextVariable\":{\"name\":\"userList\",\"fieldType\":\"List\"," +
                "\"subAIContextVariables\":[{\"name\":\"\",\"fieldType\":\"MultiField\"," +
                "\"subAIContextVariables\":[{\"name\":\"name\",\"fieldType\":\"Text\"},{\"name\":\"age\",\"fieldType\":\"Number\"}]}]}}]";

        // Get the actual OpenAI response (REAL API CALL!)
        LOGGER.info("Making REAL OpenAI API call...");
        SolveAProblemService.Result result = service.getResult(query, inputVariables, expectedOutputs);
        String answerFromOpenAi = new OpenAiService(TestConfiguration.getInstance().getOpenAiApiKey()).getAnswerFromOpenAi(result.userPrompt(), result.systemPrompt());
        LOGGER.info("OpenAI response received: {}", answerFromOpenAi);

        // Mock with the real OpenAI response

        // Now call the solve method
        LOGGER.info("Processing response...");
        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);

        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());

        String generatedResponse = (String) response.getResponseValue().get("Generated response");
        LOGGER.info("Generated response: {}", generatedResponse);

        JsonObject jsonObject = gson.fromJson(generatedResponse, JsonObject.class);
        JsonArray outputVars = jsonObject.getAsJsonArray("outputVariables");
        JsonObject userListVar = outputVars.get(0).getAsJsonObject();

        // Verify direct data was used (not script)
        assertTrue(userListVar.has("value"), "Should use direct data for small dataset");
        assertFalse(userListVar.has("script"), "Should NOT use script for small dataset");

        JsonArray users = userListVar.getAsJsonArray("value");
        assertEquals(3, users.size());

        LOGGER.info("✅ E2E Test 10 PASSED: Small dataset used direct data (not script)");
    }

    /**
     * E2E Test 11: Split full names into first/middle/last
     * <p>
     * Flow:
     * 1. Send query: "Split full names into parts"
     * 2. OpenAI generates script using split(' ')
     * 3. GraalVM executes script
     * 4. Verify names are split correctly
     */
    @Test
    void testE2E_SplitFullNames() {
        LOGGER.info("=== E2E Test 11: Split Full Names ===");

        String query = "Split the full name into first, middle (if any), and last names";

        // Create large dataset (50 names)
        StringBuilder namesJson = new StringBuilder("[");
        for (int i = 1; i <= 50; i++) {
            if (i > 1) namesJson.append(",");
            if (i % 2 == 0) {
                namesJson.append(String.format("{\"fullName\":\"First%d Middle%d Last%d\"}", i, i, i));
            } else {
                namesJson.append(String.format("{\"fullName\":\"First%d Last%d\"}", i, i));
            }
        }
        namesJson.append("]");

        String inputVariables = String.format(
                "[{\"aiContextVariable\":{\"name\":\"people\",\"fieldType\":\"List\"},\"value\":%s}]",
                namesJson.toString()
        );

        String expectedOutputs = "[{\"aiContextVariable\":{\"name\":\"nameParts\",\"fieldType\":\"List\"," +
                "\"subAIContextVariables\":[{\"name\":\"\",\"fieldType\":\"MultiField\"," +
                "\"subAIContextVariables\":[{\"name\":\"firstName\",\"fieldType\":\"Text\"},{\"name\":\"middleName\",\"fieldType\":\"Text\"},{\"name\":\"lastName\",\"fieldType\":\"Text\"}]}]}}]";

        // Get the actual OpenAI response (REAL API CALL!)
        LOGGER.info("Making REAL OpenAI API call...");
        SolveAProblemService.Result result = service.getResult(query, inputVariables, expectedOutputs);
        String answerFromOpenAi = new OpenAiService(TestConfiguration.getInstance().getOpenAiApiKey()).getAnswerFromOpenAi(result.userPrompt(), result.systemPrompt());
        LOGGER.info("OpenAI response received: {}", answerFromOpenAi);

        // Mock with the real OpenAI response

        // Now call the solve method which will execute the script
        LOGGER.info("Executing script with GraalVM...");
        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);

        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());

        String generatedResponse = (String) response.getResponseValue().get("Generated response");
        LOGGER.info("Generated response: {}", generatedResponse);

        JsonObject jsonObject = gson.fromJson(generatedResponse, JsonObject.class);
        JsonArray outputVars = jsonObject.getAsJsonArray("outputVariables");
        JsonObject namesVar = outputVars.get(0).getAsJsonObject();

        // Verify script was executed
        assertTrue(namesVar.has("value"));
        JsonArray names = namesVar.getAsJsonArray("value");
        assertEquals(50, names.size());

        // Verify names are split
        JsonObject firstPerson = names.get(0).getAsJsonObject();
        assertTrue(firstPerson.has("firstName") || firstPerson.has("firstname"));
        assertTrue(firstPerson.has("lastName") || firstPerson.has("lastname"));
        LOGGER.info("Split name: {}", firstPerson);

        LOGGER.info("✅ E2E Test 11 PASSED: Full name splitting successful");
    }

    /**
     * E2E Test 12: Handle missing data gracefully
     * <p>
     * Flow:
     * 1. Send query with incomplete data
     * 2. OpenAI generates script that handles nulls
     * 3. GraalVM executes script
     * 4. Verify null handling
     */
    @Test
    void testE2E_HandleMissingData() {
        LOGGER.info("=== E2E Test 12: Handle Missing Data ===");

        String query = "Provide a list of all products with their name and price";

        // Create dataset with missing prices
        StringBuilder productsJson = new StringBuilder("[");
        for (int i = 1; i <= 50; i++) {
            if (i > 1) productsJson.append(",");
            if (i % 3 == 0) {
                productsJson.append(String.format("{\"name\":\"Product %d\"}", i));
            } else {
                productsJson.append(String.format("{\"name\":\"Product %d\",\"price\":%d}", i, i * 10));
            }
        }
        productsJson.append("]");

        String inputVariables = String.format(
                "[{\"aiContextVariable\":{\"name\":\"products\",\"fieldType\":\"List\"},\"value\":%s}]",
                productsJson.toString()
        );

        String expectedOutputs = "[{\"aiContextVariable\":{\"name\":\"productList\",\"fieldType\":\"List\"," +
                "\"subAIContextVariables\":[{\"name\":\"\",\"fieldType\":\"MultiField\"," +
                "\"subAIContextVariables\":[{\"name\":\"name\",\"fieldType\":\"Text\"},{\"name\":\"price\",\"fieldType\":\"Number\"}]}]}}]";

        // Get the actual OpenAI response (REAL API CALL!)
        LOGGER.info("Making REAL OpenAI API call...");
        SolveAProblemService.Result result = service.getResult(query, inputVariables, expectedOutputs);
        String answerFromOpenAi = new OpenAiService(TestConfiguration.getInstance().getOpenAiApiKey()).getAnswerFromOpenAi(result.userPrompt(), result.systemPrompt());
        LOGGER.info("OpenAI response received: {}", answerFromOpenAi);

        // Mock with the real OpenAI response

        // Now call the solve method which will execute the script
        LOGGER.info("Executing script with GraalVM...");
        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);

        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());

        String generatedResponse = (String) response.getResponseValue().get("Generated response");
        LOGGER.info("Generated response: {}", generatedResponse);

        JsonObject jsonObject = gson.fromJson(generatedResponse, JsonObject.class);
        JsonArray outputVars = jsonObject.getAsJsonArray("outputVariables");
        JsonObject productsVar = outputVars.get(0).getAsJsonObject();

        // Verify script was executed
        assertTrue(productsVar.has("value"));
        JsonArray products = productsVar.getAsJsonArray("value");
        assertEquals(50, products.size());

        // Verify missing data is handled (null or default value)
        LOGGER.info("First product: {}", products.get(0));

        LOGGER.info("✅ E2E Test 12 PASSED: Missing data handled gracefully");
    }

    /**
     * E2E Test 13: Calculate aggregations (should use direct data)
     * <p>
     * Flow:
     * 1. Send query: "Calculate average age"
     * 2. OpenAI returns direct data with calculated value
     * 3. Verify aggregation result
     */
    @Test
    void testE2E_Aggregation_DirectData() {
        LOGGER.info("=== E2E Test 13: Aggregation - Direct Data ===");

        String query = "Calculate the average age of all users";

        // Create large dataset (50 users)
        StringBuilder usersJson = new StringBuilder("[");
        for (int i = 1; i <= 50; i++) {
            if (i > 1) usersJson.append(",");
            usersJson.append(String.format("{\"name\":\"User %d\",\"age\":%d}", i, 20 + (i % 30)));
        }
        usersJson.append("]");

        String inputVariables = String.format(
                "[{\"aiContextVariable\":{\"name\":\"users\",\"fieldType\":\"List\"},\"value\":%s}]",
                usersJson.toString()
        );

        String expectedOutputs = "[{\"aiContextVariable\":{\"name\":\"averageAge\",\"fieldType\":\"Number\"}}]";

        // Get the actual OpenAI response (REAL API CALL!)
        LOGGER.info("Making REAL OpenAI API call...");
        SolveAProblemService.Result result = service.getResult(query, inputVariables, expectedOutputs);
        String answerFromOpenAi = new OpenAiService(TestConfiguration.getInstance().getOpenAiApiKey()).getAnswerFromOpenAi(result.userPrompt(), result.systemPrompt());
        LOGGER.info("OpenAI response received: {}", answerFromOpenAi);

        // Mock with the real OpenAI response

        // Now call the solve method
        LOGGER.info("Processing response...");
        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);

        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());

        String generatedResponse = (String) response.getResponseValue().get("Generated response");
        LOGGER.info("Generated response: {}", generatedResponse);

        JsonObject jsonObject = gson.fromJson(generatedResponse, JsonObject.class);
        JsonArray outputVars = jsonObject.getAsJsonArray("outputVariables");
        JsonObject avgVar = outputVars.get(0).getAsJsonObject();

        // Verify direct data was used (aggregation returns single value)
        assertTrue(avgVar.has("value"), "Should use direct data for aggregation");
        assertFalse(avgVar.has("script"), "Should NOT use script for aggregation");

        LOGGER.info("Average age: {}", avgVar.get("value"));

        LOGGER.info("✅ E2E Test 13 PASSED: Aggregation used direct data");
    }

    /**
     * E2E Test 14: Complex calculation with multiple variables
     * <p>
     * Flow:
     * 1. Send query: "Calculate compound interest"
     * 2. OpenAI generates script with formula
     * 3. GraalVM executes script
     * 4. Verify calculation results
     */
    @Test
    void testE2E_ComplexCalculation_CompoundInterest() {
        LOGGER.info("=== E2E Test 14: Complex Calculation - Compound Interest ===");

        String query = "Calculate compound interest for principal, rate, and time";

        // Create large dataset (50 calculations)
        StringBuilder dataJson = new StringBuilder("[");
        for (int i = 1; i <= 50; i++) {
            if (i > 1) dataJson.append(",");
            dataJson.append(String.format(
                    "{\"principal\":%d,\"rate\":%d,\"years\":%d}",
                    1000 * i, 5 + (i % 5), 1 + (i % 10)
            ));
        }
        dataJson.append("]");

        String inputVariables = String.format(
                "[{\"aiContextVariable\":{\"name\":\"investments\",\"fieldType\":\"List\"},\"value\":%s}]",
                dataJson.toString()
        );

        String expectedOutputs = "[{\"aiContextVariable\":{\"name\":\"results\",\"fieldType\":\"List\"," +
                "\"subAIContextVariables\":[{\"name\":\"\",\"fieldType\":\"MultiField\"," +
                "\"subAIContextVariables\":[{\"name\":\"principal\",\"fieldType\":\"Number\"},{\"name\":\"rate\",\"fieldType\":\"Number\"},{\"name\":\"years\",\"fieldType\":\"Number\"},{\"name\":\"compoundInterest\",\"fieldType\":\"Number\"}]}]}}]";

        // Get the actual OpenAI response (REAL API CALL!)
        LOGGER.info("Making REAL OpenAI API call...");
        SolveAProblemService.Result result = service.getResult(query, inputVariables, expectedOutputs);
        String answerFromOpenAi = new OpenAiService(TestConfiguration.getInstance().getOpenAiApiKey()).getAnswerFromOpenAi(result.userPrompt(), result.systemPrompt());
        LOGGER.info("OpenAI response received: {}", answerFromOpenAi);

        // Mock with the real OpenAI response

        // Now call the solve method which will execute the script
        LOGGER.info("Executing script with GraalVM...");
        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);

        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());

        String generatedResponse = (String) response.getResponseValue().get("Generated response");
        LOGGER.info("Generated response: {}", generatedResponse);

        JsonObject jsonObject = gson.fromJson(generatedResponse, JsonObject.class);
        JsonArray outputVars = jsonObject.getAsJsonArray("outputVariables");
        JsonObject resultsVar = outputVars.get(0).getAsJsonObject();

        // Verify script was executed
        assertTrue(resultsVar.has("value"));
        JsonArray results = resultsVar.getAsJsonArray("value");
        assertEquals(50, results.size());

        LOGGER.info("First calculation result: {}", results.get(0));

        LOGGER.info("✅ E2E Test 14 PASSED: Complex calculation successful");
    }

    /**
     * E2E Test 15: Merge two lists without duplicates
     * <p>
     * Flow:
     * 1. Send query: "Merge two lists removing duplicates"
     * 2. OpenAI generates script with deduplication logic
     * 3. GraalVM executes script
     * 4. Verify no duplicates
     */
    @Test
    void testE2E_MergeLists_RemoveDuplicates() {
        LOGGER.info("=== E2E Test 15: Merge Lists - Remove Duplicates ===");

        String query = "Merge the two lists into one such that no element repeats itself";

        // Create two lists with some overlap
        StringBuilder list1Json = new StringBuilder("[");
        for (int i = 1; i <= 30; i++) {
            if (i > 1) list1Json.append(",");
            list1Json.append(i);
        }
        list1Json.append("]");

        StringBuilder list2Json = new StringBuilder("[");
        for (int i = 20; i <= 50; i++) {
            if (i > 20) list2Json.append(",");
            list2Json.append(i);
        }
        list2Json.append("]");

        String inputVariables = String.format(
                "[{\"aiContextVariable\":{\"name\":\"List1\",\"fieldType\":\"List\"},\"value\":%s}," +
                        "{\"aiContextVariable\":{\"name\":\"List2\",\"fieldType\":\"List\"},\"value\":%s}]",
                list1Json.toString(), list2Json.toString()
        );

        String expectedOutputs = "[{\"aiContextVariable\":{\"name\":\"resultList\",\"fieldType\":\"List\"," +
                "\"subAIContextVariables\":[{\"name\":\"\",\"fieldType\":\"Number\"}]}}]";

        // Get the actual OpenAI response (REAL API CALL!)
        LOGGER.info("Making REAL OpenAI API call...");
        SolveAProblemService.Result result = service.getResult(query, inputVariables, expectedOutputs);
        String answerFromOpenAi = new OpenAiService(TestConfiguration.getInstance().getOpenAiApiKey()).getAnswerFromOpenAi(result.userPrompt(), result.systemPrompt());
        LOGGER.info("OpenAI response received: {}", answerFromOpenAi);

        // Mock with the real OpenAI response

        // Now call the solve method which will execute the script
        LOGGER.info("Executing script with GraalVM...");
        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);

        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());

        String generatedResponse = (String) response.getResponseValue().get("Generated response");
        LOGGER.info("Generated response: {}", generatedResponse);

        JsonObject jsonObject = gson.fromJson(generatedResponse, JsonObject.class);
        JsonArray outputVars = jsonObject.getAsJsonArray("outputVariables");
        JsonObject resultVar = outputVars.get(0).getAsJsonObject();

        // Verify script was executed
        assertTrue(resultVar.has("value"));
        JsonArray mergedList = resultVar.getAsJsonArray("value");

        // Should have 50 unique elements (1-50)
        assertEquals(50, mergedList.size());

        LOGGER.info("Merged list size: {}", mergedList.size());

        LOGGER.info("✅ E2E Test 15 PASSED: List merge with deduplication successful");
    }

    /**
     * E2E Test 16: Convert two different lists to unified format
     * <p>
     * Flow:
     * 1. Send query: "Convert employees and customers to unified contacts"
     * 2. OpenAI generates script to transform both lists
     * 3. GraalVM executes script
     * 4. Verify unified format
     */
    @Test
    void testE2E_ConvertMultipleLists_UnifiedFormat() {
        LOGGER.info("=== E2E Test 16: Convert Multiple Lists - Unified Format ===");

        String query = "Convert employee and customer lists into a unified contact list with name, email, and type fields";

        // Create employees list (25 items)
        StringBuilder employeesJson = new StringBuilder("[");
        for (int i = 1; i <= 25; i++) {
            if (i > 1) employeesJson.append(",");
            employeesJson.append(String.format(
                    "{\"empName\":\"Employee %d\",\"empEmail\":\"emp%d@company.com\",\"department\":\"Dept%d\"}",
                    i, i, (i % 5) + 1
            ));
        }
        employeesJson.append("]");

        // Create customers list (25 items)
        StringBuilder customersJson = new StringBuilder("[");
        for (int i = 1; i <= 25; i++) {
            if (i > 1) customersJson.append(",");
            customersJson.append(String.format(
                    "{\"clientName\":\"Customer %d\",\"clientEmail\":\"customer%d@client.com\",\"company\":\"Company%d\"}",
                    i, i, (i % 3) + 1
            ));
        }
        customersJson.append("]");

        String inputVariables = String.format(
                "[{\"aiContextVariable\":{\"name\":\"employees\",\"fieldType\":\"List\"},\"value\":%s}," +
                        "{\"aiContextVariable\":{\"name\":\"customers\",\"fieldType\":\"List\"},\"value\":%s}]",
                employeesJson.toString(), customersJson.toString()
        );

        String expectedOutputs = "[{\"aiContextVariable\":{\"name\":\"contacts\",\"fieldType\":\"List\"," +
                "\"subAIContextVariables\":[{\"name\":\"\",\"fieldType\":\"MultiField\"," +
                "\"subAIContextVariables\":[{\"name\":\"name\",\"fieldType\":\"Text\"},{\"name\":\"email\",\"fieldType\":\"Text\"},{\"name\":\"type\",\"fieldType\":\"Text\"}]}]}}]";

        // Get the actual OpenAI response (REAL API CALL!)
        LOGGER.info("Making REAL OpenAI API call...");
        SolveAProblemService.Result result = service.getResult(query, inputVariables, expectedOutputs);
        String answerFromOpenAi = new OpenAiService(TestConfiguration.getInstance().getOpenAiApiKey()).getAnswerFromOpenAi(result.userPrompt(), result.systemPrompt());
        LOGGER.info("OpenAI response received: {}", answerFromOpenAi);

        // Mock with the real OpenAI response

        // Now call the solve method which will execute the script
        LOGGER.info("Executing script with GraalVM...");
        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);

        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());

        String generatedResponse = (String) response.getResponseValue().get("Generated response");
        LOGGER.info("Generated response: {}", generatedResponse);

        JsonObject jsonObject = gson.fromJson(generatedResponse, JsonObject.class);
        JsonArray outputVars = jsonObject.getAsJsonArray("outputVariables");
        JsonObject contactsVar = outputVars.get(0).getAsJsonObject();

        // Verify script was executed
        assertTrue(contactsVar.has("value"));
        JsonArray contacts = contactsVar.getAsJsonArray("value");

        // Should have 50 contacts (25 employees + 25 customers)
        assertEquals(50, contacts.size());

        // Verify unified format
        JsonObject firstContact = contacts.get(0).getAsJsonObject();
        assertTrue(firstContact.has("name"));
        assertTrue(firstContact.has("email"));
        assertTrue(firstContact.has("type"));
        LOGGER.info("First contact: {}", firstContact);

        LOGGER.info("✅ E2E Test 16 PASSED: Multiple lists converted to unified format");
    }

    /**
     * E2E Test 17: Generate random numbers (should use direct data)
     * <p>
     * Flow:
     * 1. Send query: "Generate random number"
     * 2. OpenAI returns direct data with random value
     * 3. Verify random number is generated
     */
    @Test
    void testE2E_GenerateRandomNumber_DirectData() {
        LOGGER.info("=== E2E Test 17: Generate Random Number - Direct Data ===");

        String query = "Generate a random number between 1 and 100";

        String inputVariables = "[]";
        String expectedOutputs = "[{\"aiContextVariable\":{\"name\":\"randomNumber\",\"fieldType\":\"Number\"}}]";

        // Get the actual OpenAI response (REAL API CALL!)
        LOGGER.info("Making REAL OpenAI API call...");
        SolveAProblemService.Result result = service.getResult(query, inputVariables, expectedOutputs);
        String answerFromOpenAi = new OpenAiService(TestConfiguration.getInstance().getOpenAiApiKey()).getAnswerFromOpenAi(result.userPrompt(), result.systemPrompt());
        LOGGER.info("OpenAI response received: {}", answerFromOpenAi);

        // Mock with the real OpenAI response

        // Now call the solve method
        LOGGER.info("Processing response...");
        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);

        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());

        String generatedResponse = (String) response.getResponseValue().get("Generated response");
        LOGGER.info("Generated response: {}", generatedResponse);

        JsonObject jsonObject = gson.fromJson(generatedResponse, JsonObject.class);
        JsonArray outputVars = jsonObject.getAsJsonArray("outputVariables");
        JsonObject randomVar = outputVars.get(0).getAsJsonObject();

        // Verify direct data was used
        assertTrue(randomVar.has("value"), "Should use direct data for random generation");
        assertFalse(randomVar.has("script"), "Should NOT use script for random generation");

        LOGGER.info("Random number: {}", randomVar.get("value"));

        LOGGER.info("✅ E2E Test 17 PASSED: Random number generated with direct data");
    }

    /**
     * E2E Test 18: Filter data based on condition
     * <p>
     * Flow:
     * 1. Send query: "Filter users by age > 30"
     * 2. OpenAI generates script with filter logic
     * 3. GraalVM executes script
     * 4. Verify filtering works
     */
    @Test
    void testE2E_FilterData_ByCondition() {
        LOGGER.info("=== E2E Test 18: Filter Data By Condition ===");

        String query = "Filter users where age is greater than 30";

        // Create large dataset (50 users)
        StringBuilder usersJson = new StringBuilder("[");
        for (int i = 1; i <= 50; i++) {
            if (i > 1) usersJson.append(",");
            usersJson.append(String.format(
                    "{\"name\":\"User %d\",\"age\":%d}",
                    i, 20 + (i % 40)
            ));
        }
        usersJson.append("]");

        String inputVariables = String.format(
                "[{\"aiContextVariable\":{\"name\":\"users\",\"fieldType\":\"List\"},\"value\":%s}]",
                usersJson.toString()
        );

        String expectedOutputs = "[{\"aiContextVariable\":{\"name\":\"filteredUsers\",\"fieldType\":\"List\"," +
                "\"subAIContextVariables\":[{\"name\":\"\",\"fieldType\":\"MultiField\"," +
                "\"subAIContextVariables\":[{\"name\":\"name\",\"fieldType\":\"Text\"},{\"name\":\"age\",\"fieldType\":\"Number\"}]}]}}]";

        // Get the actual OpenAI response (REAL API CALL!)
        LOGGER.info("Making REAL OpenAI API call...");
        SolveAProblemService.Result result = service.getResult(query, inputVariables, expectedOutputs);
        String answerFromOpenAi = new OpenAiService(TestConfiguration.getInstance().getOpenAiApiKey()).getAnswerFromOpenAi(result.userPrompt(), result.systemPrompt());
        LOGGER.info("OpenAI response received: {}", answerFromOpenAi);

        // Mock with the real OpenAI response

        // Now call the solve method which will execute the script
        LOGGER.info("Executing script with GraalVM...");
        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);

        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());

        String generatedResponse = (String) response.getResponseValue().get("Generated response");
        LOGGER.info("Generated response: {}", generatedResponse);

        JsonObject jsonObject = gson.fromJson(generatedResponse, JsonObject.class);
        JsonArray outputVars = jsonObject.getAsJsonArray("outputVariables");
        JsonObject filteredVar = outputVars.get(0).getAsJsonObject();

        // Verify script was executed
        assertTrue(filteredVar.has("value"));
        JsonArray filtered = filteredVar.getAsJsonArray("value");

        // Verify all filtered users have age > 30
        for (int i = 0; i < filtered.size(); i++) {
            JsonObject user = filtered.get(i).getAsJsonObject();
            int age = user.get("age").getAsInt();
            assertTrue(age > 30, "All filtered users should have age > 30");
        }

        LOGGER.info("Filtered {} users out of 50", filtered.size());

        LOGGER.info("✅ E2E Test 18 PASSED: Data filtering successful");
    }

    /**
     * E2E Test 19: Sort data by field
     * <p>
     * Flow:
     * 1. Send query: "Sort users by age"
     * 2. OpenAI generates script with sort logic
     * 3. GraalVM executes script
     * 4. Verify sorting works
     */
    @Test
    void testE2E_SortData_ByField() {
        LOGGER.info("=== E2E Test 19: Sort Data By Field ===");

        String query = "Sort users by age in ascending order";

        // Create large dataset (50 users) with random ages
        StringBuilder usersJson = new StringBuilder("[");
        for (int i = 1; i <= 50; i++) {
            if (i > 1) usersJson.append(",");
            usersJson.append(String.format(
                    "{\"name\":\"User %d\",\"age\":%d}",
                    i, 20 + ((i * 6) % 40)  // Random-ish ages
            ));
        }
        usersJson.append("]");

        String inputVariables = String.format(
                "[{\"aiContextVariable\":{\"name\":\"users\",\"fieldType\":\"List\"},\"value\":%s}]",
                usersJson.toString()
        );

        String expectedOutputs = "[{\"aiContextVariable\":{\"name\":\"sortedUsers\",\"fieldType\":\"List\"," +
                "\"subAIContextVariables\":[{\"name\":\"\",\"fieldType\":\"MultiField\"," +
                "\"subAIContextVariables\":[{\"name\":\"name\",\"fieldType\":\"Text\"},{\"name\":\"age\",\"fieldType\":\"Number\"}]}]}}]";

        // Get the actual OpenAI response (REAL API CALL!)
        LOGGER.info("Making REAL OpenAI API call...");
        SolveAProblemService.Result result = service.getResult(query, inputVariables, expectedOutputs);
        String answerFromOpenAi = new OpenAiService(TestConfiguration.getInstance().getOpenAiApiKey()).getAnswerFromOpenAi(result.userPrompt(), result.systemPrompt());
        LOGGER.info("OpenAI response received: {}", answerFromOpenAi);

        // Mock with the real OpenAI response

        // Now call the solve method which will execute the script
        LOGGER.info("Executing script with GraalVM...");
        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);

        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());

        String generatedResponse = (String) response.getResponseValue().get("Generated response");
        LOGGER.info("Generated response: {}", generatedResponse);

        JsonObject jsonObject = gson.fromJson(generatedResponse, JsonObject.class);
        JsonArray outputVars = jsonObject.getAsJsonArray("outputVariables");
        JsonObject sortedVar = outputVars.get(0).getAsJsonObject();

        // Verify script was executed
        assertTrue(sortedVar.has("value"));
        JsonArray sorted = sortedVar.getAsJsonArray("value");
        assertEquals(50, sorted.size());

        // Verify sorting (check first few are in order)
        int prevAge = 0;
        for (int i = 0; i < Math.min(10, sorted.size()); i++) {
            JsonObject user = sorted.get(i).getAsJsonObject();
            int age = user.get("age").getAsInt();
            assertTrue(age >= prevAge, "Users should be sorted by age");
            prevAge = age;
        }

        LOGGER.info("First user age: {}, Last user age: {}",
                sorted.get(0).getAsJsonObject().get("age"),
                sorted.get(sorted.size() - 1).getAsJsonObject().get("age"));

        LOGGER.info("✅ E2E Test 19 PASSED: Data sorting successful");
    }

    /**
     * E2E Test 20: Complex text transformation with multiple operations
     * <p>
     * Flow:
     * 1. Send query: "Clean and format product codes"
     * 2. OpenAI generates script with multiple transformations
     * 3. GraalVM executes script
     * 4. Verify all transformations applied
     */
    @Test
    void testE2E_ComplexTransformation_MultipleOperations() {
        LOGGER.info("=== E2E Test 20: Complex Transformation - Multiple Operations ===");

        String query = "Clean product codes by removing spaces, converting to uppercase, and replacing dashes with underscores";

        // Create large dataset (50 products)
        StringBuilder productsJson = new StringBuilder("[");
        for (int i = 1; i <= 50; i++) {
            if (i > 1) productsJson.append(",");
            productsJson.append(String.format(
                    "{\"code\":\" prod-%d-item \"}",
                    i
            ));
        }
        productsJson.append("]");

        String inputVariables = String.format(
                "[{\"aiContextVariable\":{\"name\":\"products\",\"fieldType\":\"List\"},\"value\":%s}]",
                productsJson.toString()
        );

        String expectedOutputs = "[{\"aiContextVariable\":{\"name\":\"cleanedProducts\",\"fieldType\":\"List\"," +
                "\"subAIContextVariables\":[{\"name\":\"\",\"fieldType\":\"MultiField\"," +
                "\"subAIContextVariables\":[{\"name\":\"code\",\"fieldType\":\"Text\"}]}]}}]";

        // Get the actual OpenAI response (REAL API CALL!)
        LOGGER.info("Making REAL OpenAI API call...");
        SolveAProblemService.Result result = service.getResult(query, inputVariables, expectedOutputs);
        String answerFromOpenAi = new OpenAiService(TestConfiguration.getInstance().getOpenAiApiKey()).getAnswerFromOpenAi(result.userPrompt(), result.systemPrompt());
        LOGGER.info("OpenAI response received: {}", answerFromOpenAi);

        // Mock with the real OpenAI response

        // Now call the solve method which will execute the script
        LOGGER.info("Executing script with GraalVM...");
        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);

        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());

        String generatedResponse = (String) response.getResponseValue().get("Generated response");
        LOGGER.info("Generated response: {}", generatedResponse);

        JsonObject jsonObject = gson.fromJson(generatedResponse, JsonObject.class);
        JsonArray outputVars = jsonObject.getAsJsonArray("outputVariables");
        JsonObject cleanedVar = outputVars.get(0).getAsJsonObject();

        // Verify script was executed
        assertTrue(cleanedVar.has("value"));
        JsonArray products = cleanedVar.getAsJsonArray("value");
        assertEquals(50, products.size());

        // Verify transformations applied
        JsonObject firstProduct = products.get(0).getAsJsonObject();
        String code = firstProduct.get("code").getAsString();
        assertFalse(code.startsWith(" "), "Should not start with space");
        assertFalse(code.endsWith(" "), "Should not end with space");
        assertTrue(code.equals(code.toUpperCase()), "Should be uppercase");
        assertFalse(code.contains("-"), "Should not contain dashes");
        LOGGER.info("Cleaned code: '{}'", code);

        LOGGER.info("✅ E2E Test 20 PASSED: Complex transformation with multiple operations successful");
    }
}

