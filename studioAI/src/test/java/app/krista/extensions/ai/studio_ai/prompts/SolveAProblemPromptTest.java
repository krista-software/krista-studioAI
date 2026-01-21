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
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Test cases for Solve a Problem prompt.
 * <p>
 * These tests verify that the LLM generates correct responses for various
 * Solve a Problem scenarios including:
 * - Script generation for large datasets
 * - Direct data for small datasets
 * - NO-REGEX string manipulation
 * - Aggregations and calculations
 * - Data transformations
 * - Fallback to direct data when script is not suitable
 * <p>
 * NOTE: These tests are DISABLED - they are not meant to run in CI/CD.
 * They were originally designed to make actual LLM API calls for manual testing.
 * The E2E integration tests (SolveAProblemE2EIntegrationTest) should be used instead.
 */
@Disabled
class SolveAProblemPromptTest {

    // Constants for dataset sizes
    // Based on thresholds: SMALL < 6000 chars, MEDIUM 6000-12000 chars, LARGE > 12000 chars
    // Each item ~50 chars, so: SMALL < 120 items, MEDIUM 120-240 items, LARGE > 240 items
    private static final int LARGE_DATASET_SIZE = 300;  // ~15,000 chars - Reliably triggers script generation
    private static final int MEDIUM_DATASET_SIZE = 150; // ~7,500 chars - May trigger script or direct data depending on output size
    private static final int SMALL_DATASET_SIZE = 3;    // ~150 chars - Always uses direct data

    private static final TestConfiguration config = TestConfiguration.getInstance();
    private static final String OPENAI_API_KEY = config.getOpenAiApiKey();
    private static final Logger LOGGER = LoggerFactory.getLogger(SolveAProblemPromptTest.class);

    @Mock
    private FileRepository fileRepository;

    @Mock
    private app.krista.extensions.ai.studio_ai.service.LLMService llmService;

    private SolveAProblemService service;
    private final Gson gson = new Gson();

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        // Mock the LLMService to return "openai" as the primary LLM type
        Mockito.when(llmService.getPrimaryLLMType()).thenReturn("openai");
        service = new SolveAProblemService(fileRepository, llmService);
    }

    // ========================================
    // Helper Methods for JSON Building
    // ========================================

    /**
     * Build a JSON array of objects with specified size and field generator
     */
    private String buildJsonArray(int size, Function<Integer, String> itemGenerator) {
        StringBuilder json = new StringBuilder("[");
        for (int i = 1; i <= size; i++) {
            if (i > 1) json.append(",");
            json.append(itemGenerator.apply(i));
        }
        json.append("]");
        return json.toString();
    }

    /**
     * Build input variables JSON for a list with multifield structure
     */
    private String buildListInputVariables(String variableName, String[] fieldNames, String[] fieldTypes, String valueJson) {
        StringBuilder subFields = new StringBuilder();
        for (int i = 0; i < fieldNames.length; i++) {
            if (i > 0) subFields.append(",");
            subFields.append(String.format("{\"name\":\"%s\",\"fieldType\":\"%s\"}", fieldNames[i], fieldTypes[i]));
        }

        return String.format(
                "[{\"aiContextVariable\":{\"name\":\"%s\",\"fieldType\":\"List\",\"subAIContextVariables\":[{\"name\":\"\",\"fieldType\":\"MultiField\",\"subAIContextVariables\":[%s]}]},\"value\":%s}]",
                variableName, subFields, valueJson
        );
    }

    /**
     * Build expected outputs JSON for a list with multifield structure
     */
    private String buildListOutputVariables(String variableName, String[] fieldNames, String[] fieldTypes) {
        StringBuilder subFields = new StringBuilder();
        for (int i = 0; i < fieldNames.length; i++) {
            if (i > 0) subFields.append(",");
            subFields.append(String.format("{\"name\":\"%s\",\"fieldType\":\"%s\"}", fieldNames[i], fieldTypes[i]));
        }

        return String.format(
                "[{\"aiContextVariable\":{\"name\":\"%s\",\"fieldType\":\"List\",\"subAIContextVariables\":[{\"name\":\"\",\"fieldType\":\"MultiField\",\"subAIContextVariables\":[%s]}]}}]",
                variableName, subFields
        );
    }

    /**
     * Build expected outputs JSON for a simple type (Number, Text, Boolean)
     */
    private String buildSimpleOutputVariable() {
        return String.format("[{\"aiContextVariable\":{\"name\":\"%s\",\"fieldType\":\"%s\"}}]", "averageAge", "Number");
    }

    // ========================================
    // Helper Methods for Assertions
    // ========================================

    /**
     * Assert that response uses script (for large datasets)
     */
    private void assertUsesScript(JsonObject outputVar) {
        assertTrue(outputVar.has("responseType"), "Should have responseType");
        assertEquals("script", outputVar.get("responseType").getAsString(), "Should use script for large dataset");
        assertTrue(outputVar.has("script"), "Should have script");
    }

    /**
     * Assert that response uses direct data (for small datasets or aggregations)
     */
    private void assertUsesDirectData(JsonObject outputVar, String message) {
        assertTrue(outputVar.has("value"), message);
        assertFalse(outputVar.has("script"), "Should NOT use script");
    }

    /**
     * Assert that script does NOT use regex
     */
    private void assertNoRegex(String script) {
        assertFalse(script.contains("new RegExp"), "Script should not use RegExp");
        assertFalse(script.contains("/.*@.*/"), "Script should not use regex patterns");
        assertFalse(script.contains("/["), "Script should not use regex character classes");
    }

    /**
     * Get the first output variable from LLM response
     */
    private JsonObject getFirstOutputVariable(String response) {
        JsonObject jsonObject = gson.fromJson(response, JsonObject.class);
        JsonArray outputVars = jsonObject.getAsJsonArray("outputVariables");
        return outputVars.get(0).getAsJsonObject();
    }


    // ========================================
    // Test Cases
    // ========================================

    /**
     * Test 1: Large dataset - should generate script
     * With MAX_TOKEN=4098, need 100+ items to reliably trigger script generation
     */
    @Test
    void testLargeDataset_ScriptGeneration() {
        String query = "Extract email addresses from users";

        String usersJson = buildJsonArray(LARGE_DATASET_SIZE, i ->
                String.format("{\"name\":\"User %d\",\"email\":\"user%d@example.com\"}", i, i)
        );

        String inputVariables = buildListInputVariables("users",
                new String[]{"name", "email"},
                new String[]{"Text", "Text"},
                usersJson
        );

        String expectedOutputs = "[{\"aiContextVariable\":{\"name\":\"emails\",\"fieldType\":\"List\",\"subAIContextVariables\":[{\"name\":\"\",\"fieldType\":\"Text\"}]}}]";

        String response = getResponseFromLLM(query, inputVariables, expectedOutputs);
        JsonObject emailsVar = getFirstOutputVariable(response);

        // Should use a script for large dataset (100 items)
        assertUsesScript(emailsVar);

        // Verify script doesn't use regex
        String script = emailsVar.get("script").getAsString();
        assertNoRegex(script);
    }

    /**
     * Test 2: Small dataset - should use direct data
     */
    @Test
    void testSmallDataset_DirectData() {
        String query = "Return list of users with name and age";

        String inputVariables = "[{\"aiContextVariable\":{\"name\":\"users\",\"fieldType\":\"List\",\"subAIContextVariables\":[{\"name\":\"\",\"fieldType\":\"MultiField\",\"subAIContextVariables\":[{\"name\":\"fullName\",\"fieldType\":\"Text\"},{\"name\":\"age\",\"fieldType\":\"Number\"}]}]}," +
                "\"value\":[" +
                "{\"fullName\":\"John Doe\",\"age\":30}," +
                "{\"fullName\":\"Jane Smith\",\"age\":25}," +
                "{\"fullName\":\"Bob Wilson\",\"age\":35}" +
                "]}]";

        String expectedOutputs = buildListOutputVariables("userList",
                new String[]{"fullName", "age"},
                new String[]{"Text", "Number"}
        );

        String response = getResponseFromLLM(query, inputVariables, expectedOutputs);
        JsonObject userListVar = getFirstOutputVariable(response);

        // Should use direct data for small dataset
        assertUsesDirectData(userListVar, "Should use direct data for small dataset");

        JsonArray users = userListVar.getAsJsonArray("value");
        assertEquals(SMALL_DATASET_SIZE, users.size(), "Should have 3 users");
    }

    /**
     * Test 3: NO-REGEX string manipulation - remove currency symbols
     */
    @Test
    void testNoRegex_RemoveCurrencySymbols() {
        String query = "Remove currency symbols from prices";

        String productsJson = buildJsonArray(MEDIUM_DATASET_SIZE, i ->
                String.format("{\"name\":\"Product %d\",\"price\":\"£%d.99\"}", i, i * 10)
        );

        String inputVariables = buildListInputVariables("products",
                new String[]{"name", "price"},
                new String[]{"Text", "Text"},
                productsJson
        );

        String expectedOutputs = buildListOutputVariables("cleanedProducts",
                new String[]{"name", "price"},
                new String[]{"Text", "Text"}
        );

        String response = getResponseFromLLM(query, inputVariables, expectedOutputs);
        JsonObject cleanedVar = getFirstOutputVariable(response);

        // Can use either script or direct data (depending on data size)
        if (cleanedVar.has("script")) {
            // If script is used, verify NO-REGEX approach
            String script = cleanedVar.get("script").getAsString();
            assertNoRegex(script);
            assertTrue(script.contains("split") || script.contains("replace"), "Should use split/replace");
        } else {
            // If direct data is used, verify the result is correct
            assertTrue(cleanedVar.has("value"), "Should have either script or value");
            JsonArray value = cleanedVar.getAsJsonArray("value");
            assertFalse(value.isEmpty(), "Should have results");
            // Verify currency symbols are removed
            JsonObject firstItem = value.get(0).getAsJsonObject();
            String price = firstItem.get("price").getAsString();
            assertFalse(price.contains("£"), "Currency symbols should be removed");
        }
    }

    /**
     * Test 4: NO-REGEX - remove HTML tags
     * With MAX_TOKEN=4098, need 100+ items to reliably trigger script generation
     */
    @Test
    void testNoRegex_RemoveHTMLTags() {
        String query = "Remove HTML tags from descriptions";

        String itemsJson = buildJsonArray(LARGE_DATASET_SIZE, i ->
                String.format("{\"name\":\"Item %d\",\"description\":\"<p>Description %d</p>\"}", i, i)
        );

        String inputVariables = buildListInputVariables("items",
                new String[]{"name", "description"},
                new String[]{"Text", "Text"},
                itemsJson
        );

        String expectedOutputs = buildListOutputVariables("cleanedItems",
                new String[]{"name", "description"},
                new String[]{"Text", "Text"}
        );

        String response = getResponseFromLLM(query, inputVariables, expectedOutputs);
        JsonObject cleanedVar = getFirstOutputVariable(response);

        // Should use script for 100 items
        assertTrue(cleanedVar.has("script"), "Should have script for large dataset");

        // Verify NO-REGEX approach (should use while loop with indexOf)
        String script = cleanedVar.get("script").getAsString();
        assertNoRegex(script);
        assertTrue(script.contains("indexOf") && script.contains("while"),
                "Should use while loop with indexOf for HTML tag removal");
    }

    /**
     * Test 5: NO-REGEX - split on multiple delimiters
     */
    @Test
    void testNoRegex_MultipleDelimiters() {
        String query = "Split text on commas, semicolons, and pipes";

        String itemsJson = buildJsonArray(MEDIUM_DATASET_SIZE, i ->
                String.format("{\"text\":\"item%d,value%d;data%d|info%d\"}", i, i, i, i)
        );

        String inputVariables = buildListInputVariables("items",
                new String[]{"text"},
                new String[]{"Text"},
                itemsJson
        );

        String expectedOutputs = "[{\"aiContextVariable\":{\"name\":\"splitItems\",\"fieldType\":\"List\",\"subAIContextVariables\":[{\"name\":\"\",\"fieldType\":\"List\",\"subAIContextVariables\":[{\"name\":\"\",\"fieldType\":\"Text\"}]}]}}]";

        String response = getResponseFromLLM(query, inputVariables, expectedOutputs);
        JsonObject splitVar = getFirstOutputVariable(response);

        // Can use either script or direct data (depending on data size)
        if (splitVar.has("script")) {
            // If script is used, verify NO-REGEX approach (should use nested split)
            String script = splitVar.get("script").getAsString();
            assertNoRegex(script);
            assertTrue(script.contains("split"), "Should use split method");
        } else {
            // If direct data is used, verify the result is correct
            assertTrue(splitVar.has("value"), "Should have either script or value");
            JsonArray value = splitVar.getAsJsonArray("value");
            assertFalse(value.isEmpty(), "Should have results");
            // Verify text is split correctly
            JsonArray firstItemArray = value.get(0).getAsJsonArray();
            assertTrue(firstItemArray.size() >= 4, "Should have split on multiple delimiters");
        }
    }

    /**
     * Test 6: Aggregation - should use direct data
     */
    @Test
    void testAggregation_DirectData() {
        String query = "Calculate the average age of all users";

        String usersJson = buildJsonArray(MEDIUM_DATASET_SIZE, i ->
                String.format("{\"name\":\"User %d\",\"age\":%d}", i, 20 + (i % 30))
        );

        String inputVariables = buildListInputVariables("users",
                new String[]{"name", "age"},
                new String[]{"Text", "Number"},
                usersJson
        );

        String expectedOutputs = buildSimpleOutputVariable();

        String response = getResponseFromLLM(query, inputVariables, expectedOutputs);
        JsonObject avgVar = getFirstOutputVariable(response);

        // Should use direct data for aggregation (single value output)
        assertUsesDirectData(avgVar, "Should use direct data for aggregation");
    }

    /**
     * Test 7: AI judgment - sentiment analysis (fallback to direct data)
     */
    @Test
    void testAIJudgment_SentimentAnalysis() {
        String query = "Analyze sentiment of customer reviews";

        String inputVariables = "[{\"aiContextVariable\":{\"name\":\"reviews\",\"fieldType\":\"List\",\"subAIContextVariables\":[{\"name\":\"\",\"fieldType\":\"MultiField\",\"subAIContextVariables\":[{\"name\":\"text\",\"fieldType\":\"Text\"}]}]}," +
                "\"value\":[" +
                "{\"text\":\"Great product!\"}," +
                "{\"text\":\"Terrible experience\"}," +
                "{\"text\":\"It's okay\"}" +
                "]}]";

        String expectedOutputs = "[{\"aiContextVariable\":{\"name\":\"sentiments\",\"fieldType\":\"List\",\"subAIContextVariables\":[{\"name\":\"\",\"fieldType\":\"Text\"}]}}]";

        String response = getResponseFromLLM(query, inputVariables, expectedOutputs);
        JsonObject sentimentsVar = getFirstOutputVariable(response);

        // Should use direct data (AI judgment cannot be scripted)
        assertUsesDirectData(sentimentsVar, "Should use direct data for AI judgment");
    }

    /**
     * Test 8: NO-REGEX - remove all digits
     */
    @Test
    void testNoRegex_RemoveDigits() {
        String query = "Remove all digits from product codes";

        String productsJson = buildJsonArray(MEDIUM_DATASET_SIZE, i ->
                String.format("{\"code\":\"PROD-%d-ITEM\"}", i)
        );

        String inputVariables = buildListInputVariables("products",
                new String[]{"code"},
                new String[]{"Text"},
                productsJson
        );

        String expectedOutputs = buildListOutputVariables("cleanedCodes",
                new String[]{"code"},
                new String[]{"Text"}
        );

        String response = getResponseFromLLM(query, inputVariables, expectedOutputs);
        JsonObject cleanedVar = getFirstOutputVariable(response);

        // Can use either script or direct data (depending on data size)
        if (cleanedVar.has("script")) {
            // If script is used, verify NO-REGEX approach (should use character loop)
            String script = cleanedVar.get("script").getAsString();
            assertNoRegex(script);
        } else {
            // If direct data is used, verify the result is correct
            assertTrue(cleanedVar.has("value"), "Should have either script or value");
            JsonArray value = cleanedVar.getAsJsonArray("value");
            assertFalse(value.isEmpty(), "Should have results");
            // Verify digits are removed
            JsonObject firstItem = value.get(0).getAsJsonObject();
            String code = firstItem.get("code").getAsString();
            assertFalse(code.matches(".*\\d.*"), "Digits should be removed");
        }
    }

    /**
     * Test 9: NO-REGEX - email validation
     * With MAX_TOKEN=4098, need 100+ items to reliably trigger script generation
     */
    @Test
    void testNoRegex_EmailValidation() {
        String query = "Validate email addresses and flag invalid ones";

        String contactsJson = buildJsonArray(LARGE_DATASET_SIZE, i -> {
            if (i % 3 == 0) {
                return String.format("{\"name\":\"User %d\",\"email\":\"invalid-email\"}", i);
            } else {
                return String.format("{\"name\":\"User %d\",\"email\":\"user%d@example.com\"}", i, i);
            }
        });

        String inputVariables = buildListInputVariables("contacts",
                new String[]{"name", "email"},
                new String[]{"Text", "Text"},
                contactsJson
        );

        String expectedOutputs = buildListOutputVariables("validatedContacts",
                new String[]{"name", "email", "isValid"},
                new String[]{"Text", "Text", "Boolean"}
        );

        String response = getResponseFromLLM(query, inputVariables, expectedOutputs);
        JsonObject validatedVar = getFirstOutputVariable(response);

        // Should use script for 100 items
        assertTrue(validatedVar.has("script"), "Should have script for large dataset");

        // Verify NO-REGEX approach (should use indexOf)
        String script = validatedVar.get("script").getAsString();
        assertNoRegex(script);
        assertTrue(script.contains("indexOf"), "Should use indexOf for email validation");
    }

    /**
     * Test 10: Complex calculation - compound interest
     * With MAX_TOKEN=4098, need 100+ items to reliably trigger script generation
     */
    @Test
    void testComplexCalculation_CompoundInterest() {
        String query = "Calculate compound interest for principal, rate, and time";

        String dataJson = buildJsonArray(LARGE_DATASET_SIZE, i ->
                String.format("{\"principal\":%d,\"rate\":%d,\"years\":%d}",
                        1000 * i, 5 + (i % 5), 1 + (i % 10))
        );

        String inputVariables = buildListInputVariables("investments",
                new String[]{"principal", "rate", "years"},
                new String[]{"Number", "Number", "Number"},
                dataJson
        );

        String expectedOutputs = buildListOutputVariables("results",
                new String[]{"principal", "rate", "years", "compoundInterest"},
                new String[]{"Number", "Number", "Number", "Number"}
        );

        String response = getResponseFromLLM(query, inputVariables, expectedOutputs);
        JsonObject resultsVar = getFirstOutputVariable(response);

        // Should use script for large dataset (100 items)
        assertTrue(resultsVar.has("script"), "Should have script for large dataset");

        // Verify script contains calculation logic
        String script = resultsVar.get("script").getAsString();
        assertTrue(script.contains("Math.pow") || script.contains("**"),
                "Should use Math.pow or ** for compound interest");
    }

    /**
     * Test 11: Merge lists - remove duplicates
     */
    @Test
    void testMergeLists_RemoveDuplicates() {
        String query = "Merge the two lists into one such that no element repeats itself";

        // Create two lists with some overlap (1-30 and 20-50)
        String list1Json = buildJsonArray(30, String::valueOf);
        String list2Json = buildJsonArray(31, i -> String.valueOf(i + 19)); // 20-50

        String inputVariables = String.format(
                "[{\"aiContextVariable\":{\"name\":\"List1\",\"fieldType\":\"List\",\"subAIContextVariables\":[{\"name\":\"\",\"fieldType\":\"Number\"}]},\"value\":%s}," +
                        "{\"aiContextVariable\":{\"name\":\"List2\",\"fieldType\":\"List\",\"subAIContextVariables\":[{\"name\":\"\",\"fieldType\":\"Number\"}]},\"value\":%s}]",
                list1Json, list2Json
        );

        String expectedOutputs = "[{\"aiContextVariable\":{\"name\":\"resultList\",\"fieldType\":\"List\",\"subAIContextVariables\":[{\"name\":\"\",\"fieldType\":\"Number\"}]}}]";

        String response = getResponseFromLLM(query, inputVariables, expectedOutputs);
        JsonObject resultVar = getFirstOutputVariable(response);

        // Can use either script or direct data (depending on data size)
        if (resultVar.has("script")) {
            // If script is used, verify script contains deduplication logic
            String script = resultVar.get("script").getAsString();
            assertTrue(script.contains("Set") || script.contains("indexOf") || script.contains("includes"),
                    "Should use Set or indexOf/includes for deduplication");
        } else {
            // If direct data is used, verify the result is correct
            assertTrue(resultVar.has("value"), "Should have either script or value");
            JsonArray value = resultVar.getAsJsonArray("value");
            assertEquals(50, value.size(), "Should have 50 unique elements (1-50)");
            // Verify no duplicates
            Set<Integer> uniqueValues = new HashSet<>();
            for (int i = 0; i < value.size(); i++) {
                int num = value.get(i).getAsInt();
                assertTrue(uniqueValues.add(num), "Should not have duplicates");
            }
        }
    }

    /**
     * Test 12: Filter data by condition
     * Filter operations should use direct data because output is smaller than input.
     */
    @Test
    void testFilterData_ByCondition() {
        String query = "Filter users where age is greater than 30";

        String usersJson = buildJsonArray(MEDIUM_DATASET_SIZE, i ->
                String.format("{\"name\":\"User %d\",\"age\":%d}", i, 20 + (i % 40))
        );

        String inputVariables = buildListInputVariables("users",
                new String[]{"name", "age"},
                new String[]{"Text", "Number"},
                usersJson
        );

        String expectedOutputs = buildListOutputVariables("filteredUsers",
                new String[]{"name", "age"},
                new String[]{"Text", "Number"}
        );

        String response = getResponseFromLLM(query, inputVariables, expectedOutputs);
        JsonObject filteredVar = getFirstOutputVariable(response);

        // Should use direct data for filter operation (output is smaller than input)
        assertUsesDirectData(filteredVar, "Should use direct data for filter operation (output smaller than input)");

        // Verify the result is correct
        JsonArray value = filteredVar.getAsJsonArray("value");
        assertFalse(value.isEmpty(), "Should have results");

        // Verify filtering is correct (age > 30)
        for (int i = 0; i < value.size(); i++) {
            JsonObject user = value.get(i).getAsJsonObject();
            int age = user.get("age").getAsInt();
            assertTrue(age > 30, "All users should have age > 30");
        }
    }

    /**
     * Test 13: Sort data by field
     */
    @Test
    void testSortData_ByField() {
        String query = "Sort employees by salary in descending order";

        String employeesJson = buildJsonArray(MEDIUM_DATASET_SIZE, i ->
                String.format("{\"name\":\"Employee %d\",\"salary\":%d}", i, 30000 + (i * 1000) % 50000)
        );

        String inputVariables = buildListInputVariables("employees",
                new String[]{"name", "salary"},
                new String[]{"Text", "Number"},
                employeesJson
        );

        String expectedOutputs = buildListOutputVariables("sortedEmployees",
                new String[]{"name", "salary"},
                new String[]{"Text", "Number"}
        );

        String response = getResponseFromLLM(query, inputVariables, expectedOutputs);
        JsonObject sortedVar = getFirstOutputVariable(response);

        // Can use either script or direct data
        if (sortedVar.has("script")) {
            String script = sortedVar.get("script").getAsString();
            assertTrue(script.contains("sort"), "Should use sort function");
        } else {
            assertTrue(sortedVar.has("value"), "Should have either script or value");
            JsonArray value = sortedVar.getAsJsonArray("value");
            assertFalse(value.isEmpty(), "Should have results");
        }
    }

    /**
     * Test 14: Group data by category
     */
    @Test
    void testGroupData_ByCategory() {
        String query = "Group products by category and count items in each category";

        String productsJson = buildJsonArray(MEDIUM_DATASET_SIZE, i ->
                String.format("{\"name\":\"Product %d\",\"category\":\"Category %d\"}", i, i % 5)
        );

        String inputVariables = buildListInputVariables("products",
                new String[]{"name", "category"},
                new String[]{"Text", "Text"},
                productsJson
        );

        String expectedOutputs = buildListOutputVariables("groupedProducts",
                new String[]{"category", "count"},
                new String[]{"Text", "Number"}
        );

        String response = getResponseFromLLM(query, inputVariables, expectedOutputs);
        JsonObject groupedVar = getFirstOutputVariable(response);

        // Can use either script or direct data
        if (groupedVar.has("script")) {
            String script = groupedVar.get("script").getAsString();
            assertTrue(script.contains("Map") || script.contains("reduce") || script.contains("forEach"),
                    "Should use Map or reduce/forEach for grouping");
        } else {
            assertTrue(groupedVar.has("value"), "Should have either script or value");
            JsonArray value = groupedVar.getAsJsonArray("value");
            assertFalse(value.isEmpty(), "Should have results");
        }
    }

    /**
     * Test 15: Calculate statistics (average, min, max)
     */
    @Test
    void testCalculateStatistics() {
        String query = "Calculate average, minimum, and maximum scores for each student";

        String scoresJson = buildJsonArray(MEDIUM_DATASET_SIZE, i ->
                String.format("{\"student\":\"Student %d\",\"score\":%d}", i % 10, 60 + (i % 40))
        );

        String inputVariables = buildListInputVariables("scores",
                new String[]{"student", "score"},
                new String[]{"Text", "Number"},
                scoresJson
        );

        String expectedOutputs = buildListOutputVariables("statistics",
                new String[]{"student", "average", "minimum", "maximum"},
                new String[]{"Text", "Number", "Number", "Number"}
        );

        String response = getResponseFromLLM(query, inputVariables, expectedOutputs);
        JsonObject statsVar = getFirstOutputVariable(response);

        // Can use either script or direct data
        if (statsVar.has("script")) {
            String script = statsVar.get("script").getAsString();
            assertTrue(script.contains("Math.min") || script.contains("Math.max"),
                    "Should use Math.min/max for statistics");
        } else {
            assertTrue(statsVar.has("value"), "Should have either script or value");
            JsonArray value = statsVar.getAsJsonArray("value");
            assertFalse(value.isEmpty(), "Should have results");
        }
    }

    /**
     * Helper method to get response from LLM
     */
    String getResponseFromLLM(String query, String inputVariables, String expectedOutputs) {
        // Use service.getResult() to build prompts (it handles JSON parsing internally)
        SolveAProblemService.Result result = service.getResult(query, inputVariables, expectedOutputs);

        String systemPrompt = result.systemPrompt();
        String userPrompt = result.userPrompt();

        OpenAiService openAiService = new OpenAiService(OPENAI_API_KEY);
        String llmResponse = openAiService.getAnswerFromOpenAi(userPrompt, systemPrompt);
        LOGGER.info("Generated response: {}", llmResponse);
        return llmResponse;
    }
}

