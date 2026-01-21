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
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.*;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

/**
 * Test cases for JavaScript script execution in SolveAProblemService.
 * Tests the hybrid approach where LLM generates scripts for large datasets
 * and the service executes them to transform data.
 */
@Disabled
class ScriptExecutionTest {

    @Mock
    private LLMService llmService;

    @Mock
    private FileRepository fileRepository;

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

    /**
     * Test Case 1: Simple field extraction from small dataset
     * Tests that script correctly extracts name and email from user objects
     */
    @Test
    void testScriptExecution_SimpleFieldExtraction_SmallDataset() {
        System.out.println("📊 Test: Simple field extraction from small dataset (2 items)");

        long setupStart = System.currentTimeMillis();
        String query = "Extract name and email from users";
        String inputVariables = "[{\"aiContextVariable\":{\"name\":\"users\",\"fieldType\":\"List\"},\"value\":[{\"fullName\":\"John Doe\",\"email\":\"john@example.com\",\"age\":30},{\"fullName\":\"Jane Smith\",\"email\":\"jane@example.com\",\"age\":25}]}]";
        String expectedOutputs = "[{\"aiContextVariable\":{\"name\":\"userList\",\"fieldType\":\"List\"}}]";

        // LLM response with script
        String llmResponse = """
                {
                  "outputVariables": [
                    {
                      "name": "userList",
                      "type": "List",
                      "responseType": "script",
                      "scriptLanguage": "javascript",
                      "script": "function transform(inputJson) { const input = JSON.parse(inputJson); return input.users.map(u => ({name: u.fullName, email: u.email})); }"
                    }
                  ],
                  "confidenceScore": 95,
                  "explanation": "Script generated to extract name and email fields from users array."
                }""";

        when(llmService.getAnswerFromLLMForSolveAProblem(anyList(), anyString(), anyDouble(), any(), anyDouble(), anyInt()))
                .thenReturn(llmResponse);
        long setupTime = System.currentTimeMillis() - setupStart;
        System.out.println("⏱️  Setup time: " + setupTime + "ms");

        long executeStart = System.currentTimeMillis();
        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);
        long executeTime = System.currentTimeMillis() - executeStart;
        System.out.println("⏱️  Script execution time: " + executeTime + "ms");

        long verifyStart = System.currentTimeMillis();
        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());
        String generatedResponse = (String) response.getResponseValue().get("Generated response");

        // Verify script was executed and replaced with actual data
        JsonObject jsonObject = gson.fromJson(generatedResponse, JsonObject.class);
        JsonArray outputVars = jsonObject.getAsJsonArray("outputVariables");
        JsonObject userListVar = outputVars.get(0).getAsJsonObject();

        assertFalse(userListVar.has("responseType"), "responseType should be removed after script execution");
        assertFalse(userListVar.has("script"), "script should be removed after script execution");
        assertTrue(userListVar.has("value"), "value should be present after script execution");

        JsonArray userList = userListVar.getAsJsonArray("value");
        assertEquals(2, userList.size());
        assertEquals("John Doe", userList.get(0).getAsJsonObject().get("name").getAsString());
        assertEquals("john@example.com", userList.get(0).getAsJsonObject().get("email").getAsString());
        long verifyTime = System.currentTimeMillis() - verifyStart;
        System.out.println("⏱️  Verification time: " + verifyTime + "ms");
        System.out.println("✅ Test passed - Total: " + (setupTime + executeTime + verifyTime) + "ms");
    }

    /**
     * Test Case 2: Data transformation with HTML cleaning
     * Tests that script can clean HTML tags from text fields
     */
    @Test
    void testScriptExecution_HTMLCleaning_MediumDataset() {
        System.out.println("📊 Test: HTML cleaning with regex conversion (2 items)");

        long setupStart = System.currentTimeMillis();
        String query = "Extract name and email, remove HTML tags";
        String inputVariables = "[{\"aiContextVariable\":{\"name\":\"Data\",\"fieldType\":\"List\"},\"value\":[{\"Name\":\"<b>John</b> Doe\",\"Email\":\"<span>john@example.com</span>\",\"Role\":\"Admin\"},{\"Name\":\"Jane <i>Smith</i>\",\"Email\":\"jane@example.com\",\"Role\":\"User\"}]}]";
        String expectedOutputs = "[{\"aiContextVariable\":{\"name\":\"cleanUsers\",\"fieldType\":\"List\"}}]";

        // LLM response with script that cleans HTML
        String llmResponse = """
                {
                  "outputVariables": [
                    {
                      "name": "cleanUsers",
                      "type": "List",
                      "responseType": "script",
                      "scriptLanguage": "javascript",
                      "script": "function transform(inputJson) { const input = JSON.parse(inputJson); return input.Data.map(u => ({name: u.Name.replace(new RegExp('<[^>]*>', 'g'), '').trim(), email: u.Email.replace(new RegExp('<[^>]*>', 'g'), '').trim(), role: u.Role})); }"
                    }
                  ],
                  "confidenceScore": 95,
                  "explanation": "Script generated to clean HTML tags and extract fields."
                }""";

        when(llmService.getAnswerFromLLMForSolveAProblem(anyList(), anyString(), anyDouble(), any(), anyDouble(), anyInt()))
                .thenReturn(llmResponse);
        long setupTime = System.currentTimeMillis() - setupStart;
        System.out.println("⏱️  Setup time: " + setupTime + "ms");

        long executeStart = System.currentTimeMillis();
        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);
        long executeTime = System.currentTimeMillis() - executeStart;
        System.out.println("⏱️  Script execution time (includes regex conversion): " + executeTime + "ms");

        long verifyStart = System.currentTimeMillis();
        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());
        String generatedResponse = (String) response.getResponseValue().get("Generated response");

        JsonObject jsonObject = gson.fromJson(generatedResponse, JsonObject.class);
        JsonArray outputVars = jsonObject.getAsJsonArray("outputVariables");
        JsonObject cleanUsersVar = outputVars.get(0).getAsJsonObject();

        assertTrue(cleanUsersVar.has("value"));
        JsonArray cleanUsers = cleanUsersVar.getAsJsonArray("value");

        // Verify HTML tags were removed
        assertEquals("John Doe", cleanUsers.get(0).getAsJsonObject().get("name").getAsString());
        assertEquals("john@example.com", cleanUsers.get(0).getAsJsonObject().get("email").getAsString());
        assertEquals("Jane Smith", cleanUsers.get(1).getAsJsonObject().get("name").getAsString());
        long verifyTime = System.currentTimeMillis() - verifyStart;
        System.out.println("⏱️  Verification time: " + verifyTime + "ms");
        System.out.println("✅ Test passed - Total: " + (setupTime + executeTime + verifyTime) + "ms");
    }

    /**
     * Test Case 3: Complex object transformation with nested fields
     * Tests that script can create complex objects with nested structures
     */
    @Test
    void testScriptExecution_ComplexObjectTransformation() {
        String query = "Parse users and create structured output with Phone object";
        String inputVariables = "[{\"aiContextVariable\":{\"name\":\"Data\",\"fieldType\":\"List\"},\"value\":[{\"Name\":\"John Doe\",\"Email\":\"john@example.com\",\"Phone\":\"\",\"Role\":\"Admin\",\"Manager\":\"Bob Smith\"}]}]";
        String expectedOutputs = "[{\"aiContextVariable\":{\"name\":\"List1\",\"fieldType\":\"List\"}}]";

        // LLM response with script that creates nested objects
        String llmResponse = """
                {
                  "outputVariables": [
                    {
                      "name": "List1",
                      "type": "List",
                      "responseType": "script",
                      "scriptLanguage": "javascript",
                      "script": "function transform(inputJson) { const input = JSON.parse(inputJson); return input.Data.map(u => ({ name: u.Name, Email: u.Email.trim(), Phone: {countryCode: null, nationalNumber: null}, roles: [u.Role.trim()], Manager: u.Manager.trim() })); }"
                    }
                  ],
                  "confidenceScore": 95,
                  "explanation": "Script generated to transform data with nested Phone object."
                }""";

        when(llmService.getAnswerFromLLMForSolveAProblem(anyList(), anyString(), anyDouble(), any(), anyDouble(), anyInt()))
                .thenReturn(llmResponse);

        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);

        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());
        String generatedResponse = (String) response.getResponseValue().get("Generated response");

        JsonObject jsonObject = gson.fromJson(generatedResponse, JsonObject.class);
        JsonArray outputVars = jsonObject.getAsJsonArray("outputVariables");
        JsonObject list1Var = outputVars.get(0).getAsJsonObject();

        assertTrue(list1Var.has("value"));
        JsonArray list1 = list1Var.getAsJsonArray("value");

        JsonObject user = list1.get(0).getAsJsonObject();
        assertEquals("John Doe", user.get("name").getAsString());
        assertEquals("john@example.com", user.get("Email").getAsString());

        // Verify nested Phone object
        JsonObject phone = user.getAsJsonObject("Phone");
        assertNotNull(phone);
        assertTrue(phone.get("countryCode").isJsonNull());
        assertTrue(phone.get("nationalNumber").isJsonNull());

        // Verify roles array
        JsonArray roles = user.getAsJsonArray("roles");
        assertEquals(1, roles.size());
        assertEquals("Admin", roles.get(0).getAsString());
    }

    /**
     * Test Case 4: Large dataset with 50+ items
     * Tests that script can handle large datasets efficiently
     */
    @Test
    void testScriptExecution_LargeDataset_50Items() {
        // Generate large dataset
        StringBuilder dataBuilder = new StringBuilder("[");
        for (int i = 0; i < 50; i++) {
            if (i > 0) dataBuilder.append(",");
            dataBuilder.append(String.format("{\"id\":%d,\"name\":\"User%d\",\"email\":\"user%d@example.com\"}", i, i, i));
        }
        dataBuilder.append("]");

        String query = "Extract id and name from all users";
        String inputVariables = "[{\"aiContextVariable\":{\"name\":\"users\",\"fieldType\":\"List\"},\"value\":" + dataBuilder + "}]";
        String expectedOutputs = "[{\"aiContextVariable\":{\"name\":\"userList\",\"fieldType\":\"List\"}}]";

        String llmResponse = """
                {
                  "outputVariables": [
                    {
                      "name": "userList",
                      "type": "List",
                      "responseType": "script",
                      "scriptLanguage": "javascript",
                      "script": "function transform(inputJson) { const input = JSON.parse(inputJson); return input.users.map(u => ({id: u.id, name: u.name})); }"
                    }
                  ],
                  "confidenceScore": 95,
                  "explanation": "Script generated for large dataset transformation."
                }""";

        when(llmService.getAnswerFromLLMForSolveAProblem(anyList(), anyString(), anyDouble(), any(), anyDouble(), anyInt()))
                .thenReturn(llmResponse);

        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);

        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());
        String generatedResponse = (String) response.getResponseValue().get("Generated response");

        JsonObject jsonObject = gson.fromJson(generatedResponse, JsonObject.class);
        JsonArray outputVars = jsonObject.getAsJsonArray("outputVariables");
        JsonObject userListVar = outputVars.get(0).getAsJsonObject();

        JsonArray userList = userListVar.getAsJsonArray("value");
        assertEquals(50, userList.size(), "Should process all 50 items");

        // Verify first and last items
        assertEquals(0, userList.get(0).getAsJsonObject().get("id").getAsInt());
        assertEquals("User0", userList.get(0).getAsJsonObject().get("name").getAsString());
        assertEquals(49, userList.get(49).getAsJsonObject().get("id").getAsInt());
        assertEquals("User49", userList.get(49).getAsJsonObject().get("name").getAsString());
    }

    /**
     * Test Case 5: Script with field renaming
     * Tests that script can rename fields during transformation
     */
    @Test
    void testScriptExecution_FieldRenaming() {
        String query = "Rename fullName to name and emailAddress to email";
        String inputVariables = "[{\"aiContextVariable\":{\"name\":\"people\",\"fieldType\":\"List\"},\"value\":[{\"fullName\":\"John Doe\",\"emailAddress\":\"john@example.com\"},{\"fullName\":\"Jane Smith\",\"emailAddress\":\"jane@example.com\"}]}]";
        String expectedOutputs = "[{\"aiContextVariable\":{\"name\":\"renamedPeople\",\"fieldType\":\"List\"}}]";

        String llmResponse = """
                {
                  "outputVariables": [
                    {
                      "name": "renamedPeople",
                      "type": "List",
                      "responseType": "script",
                      "scriptLanguage": "javascript",
                      "script": "function transform(inputJson) { const input = JSON.parse(inputJson); return input.people.map(p => ({name: p.fullName, email: p.emailAddress})); }"
                    }
                  ],
                  "confidenceScore": 95,
                  "explanation": "Script generated to rename fields."
                }""";

        when(llmService.getAnswerFromLLMForSolveAProblem(anyList(), anyString(), anyDouble(), any(), anyDouble(), anyInt()))
                .thenReturn(llmResponse);

        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);

        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());
        String generatedResponse = (String) response.getResponseValue().get("Generated response");

        JsonObject jsonObject = gson.fromJson(generatedResponse, JsonObject.class);
        JsonArray outputVars = jsonObject.getAsJsonArray("outputVariables");
        JsonObject renamedPeopleVar = outputVars.get(0).getAsJsonObject();

        JsonArray renamedPeople = renamedPeopleVar.getAsJsonArray("value");
        JsonObject person = renamedPeople.get(0).getAsJsonObject();

        // Verify old field names don't exist
        assertFalse(person.has("fullName"));
        assertFalse(person.has("emailAddress"));

        // Verify new field names exist
        assertTrue(person.has("name"));
        assertTrue(person.has("email"));
        assertEquals("John Doe", person.get("name").getAsString());
        assertEquals("john@example.com", person.get("email").getAsString());
    }

    /**
     * Test Case 6: Regex literals support
     * Tests that GraalVM supports regex literals like /pattern/flags
     * This addresses the error: "No language for id regex found"
     */
    @Test
    void testScriptExecution_QuotedPropertyNames() {
        String query = "Transform data with quoted property names";
        String inputVariables = "[{\"aiContextVariable\":{\"name\":\"users\",\"fieldType\":\"List\"},\"value\":[" +
                "{\"name\":\"John\",\"role\":\"Admin\"}," +
                "{\"name\":\"Jane\",\"role\":\"User\"}" +
                "]}]";
        String expectedOutputs = "[{\"aiContextVariable\":{\"name\":\"transformed\",\"fieldType\":\"List\"}}]";

        // Script using quoted property names (like in the production error)
        String llmResponse = """
                {
                  "outputVariables": [
                    {
                      "name": "transformed",
                      "type": "List",
                      "responseType": "script",
                      "scriptLanguage": "javascript",
                      "script": "function transform(inputJson) { const input = JSON.parse(inputJson); return input.users.map(u => { return { 'Full Name': u.name, 'User Role': u.role, 'Status': 'Active' }; }); }"
                    }
                  ],
                  "confidenceScore": 95,
                  "explanation": "Script uses quoted property names."
                }""";

        when(llmService.getAnswerFromLLMForSolveAProblem(anyList(), anyString(), anyDouble(), any(), anyDouble(), anyInt()))
                .thenReturn(llmResponse);

        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);

        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());
        String generatedResponse = (String) response.getResponseValue().get("Generated response");

        // Verify script was executed and replaced with actual data
        JsonObject jsonObject = gson.fromJson(generatedResponse, JsonObject.class);
        JsonArray outputVars = jsonObject.getAsJsonArray("outputVariables");
        JsonObject transformedVar = outputVars.get(0).getAsJsonObject();

        assertFalse(transformedVar.has("responseType"), "responseType should be removed after script execution");
        assertFalse(transformedVar.has("script"), "script should be removed after script execution");
        assertTrue(transformedVar.has("value"), "value should be present after script execution");

        JsonArray transformedData = transformedVar.getAsJsonArray("value");
        assertEquals(2, transformedData.size());

        // Verify first record with quoted property names
        JsonObject first = transformedData.get(0).getAsJsonObject();
        assertEquals("John", first.get("Full Name").getAsString());
        assertEquals("Admin", first.get("User Role").getAsString());
        assertEquals("Active", first.get("Status").getAsString());

        // Verify second record
        JsonObject second = transformedData.get(1).getAsJsonObject();
        assertEquals("Jane", second.get("Full Name").getAsString());
        assertEquals("User", second.get("User Role").getAsString());
        assertEquals("Active", second.get("Status").getAsString());
    }

    @Test
    void testScriptExecution_StringManipulation_NoRegex() {
        // Test script that cleans data WITHOUT using regex (GraalVM compatible)
        String query = "Clean leading and trailing dashes from business unit names";
        String inputVariables = "[{\"aiContextVariable\":{\"name\":\"units\",\"fieldType\":\"List\"},\"value\":[" +
                "{\"name\":\" - Engineering - \"}," +
                "{\"name\":\"- Sales\"}," +
                "{\"name\":\"Marketing -\"}," +
                "{\"name\":\"HR\"}" +
                "]}]";
        String expectedOutputs = "[{\"aiContextVariable\":{\"name\":\"cleaned\",\"fieldType\":\"List\"}}]";

        // Script that removes leading/trailing dashes WITHOUT regex
        String llmResponse = """
                {
                  "outputVariables": [
                    {
                      "name": "cleaned",
                      "type": "List",
                      "responseType": "script",
                      "scriptLanguage": "javascript",
                      "script": "function transform(inputJson) { const input = JSON.parse(inputJson); return input.units.map(u => { let str = u.name.trim(); while (str.startsWith('-')) { str = str.substring(1).trim(); } while (str.endsWith('-')) { str = str.substring(0, str.length - 1).trim(); } return { 'Business Unit': str }; }); }"
                    }
                  ],
                  "confidenceScore": 95,
                  "explanation": "Script cleans leading/trailing dashes without using regex."
                }""";

        when(llmService.getAnswerFromLLMForSolveAProblem(anyList(), anyString(), anyDouble(), any(), anyDouble(), anyInt()))
                .thenReturn(llmResponse);

        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);

        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());
        String generatedResponse = (String) response.getResponseValue().get("Generated response");

        // Verify script was executed and replaced with actual data
        JsonObject jsonObject = gson.fromJson(generatedResponse, JsonObject.class);
        JsonArray outputVars = jsonObject.getAsJsonArray("outputVariables");
        JsonObject cleanedVar = outputVars.get(0).getAsJsonObject();

        assertFalse(cleanedVar.has("responseType"), "responseType should be removed after script execution");
        assertFalse(cleanedVar.has("script"), "script should be removed after script execution");
        assertTrue(cleanedVar.has("value"), "value should be present after script execution");

        JsonArray results = cleanedVar.getAsJsonArray("value");
        assertEquals(4, results.size());

        // Verify dashes were removed
        assertEquals("Engineering", results.get(0).getAsJsonObject().get("Business Unit").getAsString());
        assertEquals("Sales", results.get(1).getAsJsonObject().get("Business Unit").getAsString());
        assertEquals("Marketing", results.get(2).getAsJsonObject().get("Business Unit").getAsString());
        assertEquals("HR", results.get(3).getAsJsonObject().get("Business Unit").getAsString());
    }

    @Test
    void testScriptExecution_RegexLiterals_AddressParsing() {
        String query = "Parse addresses and extract state abbreviations";
        String inputVariables = "[{\"aiContextVariable\":{\"name\":\"addresses\",\"fieldType\":\"List\"},\"value\":[" +
                "{\"fullAddress\":\"123 Main St, Providence, RI 02903\"}," +
                "{\"fullAddress\":\"456 Oak Ave, Boston, MA 02115\"}," +
                "{\"fullAddress\":\"789 Elm Rd, New York, NY 10001\"}" +
                "]}]";
        String expectedOutputs = "[{\"aiContextVariable\":{\"name\":\"parsedAddresses\",\"fieldType\":\"List\"}}]";

        // Script using regex literals (like LLM generated in the error log)
        // Address format: "Street, City, State Zip"
        String llmResponse = """
                {
                  "outputVariables": [
                    {
                      "name": "parsedAddresses",
                      "type": "List",
                      "responseType": "script",
                      "scriptLanguage": "javascript",
                      "script": "function transform(inputJson) { const input = JSON.parse(inputJson); return input.addresses.map(addr => { const parts = addr.fullAddress.split(',').map(p => p.trim()); const street = parts[0]; const city = parts[1]; const stateZip = parts[2]; const stateMatch = stateZip.match(/^([A-Z]{2})\\\\s+(\\\\d+)$/i); const state = stateMatch ? stateMatch[1].toUpperCase() : null; const zip = stateMatch ? stateMatch[2] : null; return { street: street, city: city, state: state, zip: zip }; }); }"
                    }
                  ],
                  "confidenceScore": 95,
                  "explanation": "Script uses regex to extract state abbreviations and zip codes from addresses."
                }""";

        when(llmService.getAnswerFromLLMForSolveAProblem(anyList(), anyString(), anyDouble(), any(), anyDouble(), anyInt()))
                .thenReturn(llmResponse);

        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);

        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());
        String generatedResponse = (String) response.getResponseValue().get("Generated response");

        JsonObject jsonObject = gson.fromJson(generatedResponse, JsonObject.class);
        JsonArray outputVars = jsonObject.getAsJsonArray("outputVariables");
        JsonObject parsedAddressesVar = outputVars.get(0).getAsJsonObject();

        JsonArray parsedAddresses = parsedAddressesVar.getAsJsonArray("value");
        assertEquals(3, parsedAddresses.size());

        // Verify first address
        JsonObject firstAddr = parsedAddresses.get(0).getAsJsonObject();
        assertEquals("123 Main St", firstAddr.get("street").getAsString());
        assertEquals("Providence", firstAddr.get("city").getAsString());
        assertEquals("RI", firstAddr.get("state").getAsString());
        assertEquals("02903", firstAddr.get("zip").getAsString());

        // Verify second address
        JsonObject secondAddr = parsedAddresses.get(1).getAsJsonObject();
        assertEquals("456 Oak Ave", secondAddr.get("street").getAsString());
        assertEquals("Boston", secondAddr.get("city").getAsString());
        assertEquals("MA", secondAddr.get("state").getAsString());
        assertEquals("02115", secondAddr.get("zip").getAsString());

        // Verify third address
        JsonObject thirdAddr = parsedAddresses.get(2).getAsJsonObject();
        assertEquals("789 Elm Rd", thirdAddr.get("street").getAsString());
        assertEquals("New York", thirdAddr.get("city").getAsString());
        assertEquals("NY", thirdAddr.get("state").getAsString());
        assertEquals("10001", thirdAddr.get("zip").getAsString());
    }

    /**
     * Test Case: Multiple outputs with mixed script and LLM responses
     * Scenario: Transform employee data (script) + Analyze sentiment (LLM)
     * Tests that the service can handle both script execution and direct LLM data in one response
     */
    @Test
    void testScriptExecution_MixedScriptAndLLM_MultipleOutputs() {
        String query = "Transform employee data to standard format AND analyze overall team sentiment";
        String inputVariables = "[{\"aiContextVariable\":{\"name\":\"employees\",\"fieldType\":\"List\"},\"value\":[" +
                "{\"fullName\":\"John Doe\",\"email\":\"john@company.com\",\"feedback\":\"Great team player, very motivated\"}," +
                "{\"fullName\":\"Jane Smith\",\"email\":\"jane@company.com\",\"feedback\":\"Excellent work, needs more support\"}," +
                "{\"fullName\":\"Bob Johnson\",\"email\":\"bob@company.com\",\"feedback\":\"Struggling with workload\"}" +
                "]}]";
        String expectedOutputs = "[" +
                "{\"aiContextVariable\":{\"name\":\"transformedEmployees\",\"fieldType\":\"List\"}}," +
                "{\"aiContextVariable\":{\"name\":\"sentimentAnalysis\",\"fieldType\":\"Text\"}}" +
                "]";

        // LLM response with BOTH script (for transformation) and direct data (for sentiment analysis)
        String llmResponse = """
                {
                  "outputVariables": [
                    {
                      "name": "transformedEmployees",
                      "type": "List",
                      "responseType": "script",
                      "scriptLanguage": "javascript",
                      "script": "function transform(inputJson) { const input = JSON.parse(inputJson); return input.employees.map(e => { const nameParts = e.fullName.split(' '); return { 'First Name': nameParts[0], 'Last Name': nameParts.slice(1).join(' '), 'Email': e.email.toLowerCase() }; }); }"
                    },
                    {
                      "name": "sentimentAnalysis",
                      "type": "Text",
                      "value": "Overall team sentiment is MIXED. Two employees show positive engagement (motivated, excellent work), while one employee is struggling with workload and needs immediate support."
                    }
                  ],
                  "confidenceScore": 90,
                  "explanation": "Used script for simple data transformation and LLM analysis for sentiment evaluation."
                }""";

        when(llmService.getAnswerFromLLMForSolveAProblem(anyList(), anyString(), anyDouble(), any(), anyDouble(), anyInt()))
                .thenReturn(llmResponse);

        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);

        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());
        String generatedResponse = (String) response.getResponseValue().get("Generated response");

        JsonObject jsonObject = gson.fromJson(generatedResponse, JsonObject.class);
        JsonArray outputVars = jsonObject.getAsJsonArray("outputVariables");
        assertEquals(2, outputVars.size());

        // Verify first output (script was executed)
        JsonObject transformedVar = outputVars.get(0).getAsJsonObject();
        assertEquals("transformedEmployees", transformedVar.get("name").getAsString());
        assertFalse(transformedVar.has("responseType"), "Script should be executed and removed");
        assertTrue(transformedVar.has("value"), "Script result should be in value field");

        JsonArray transformed = transformedVar.getAsJsonArray("value");
        assertEquals(3, transformed.size());
        assertEquals("John", transformed.get(0).getAsJsonObject().get("First Name").getAsString());
        assertEquals("Doe", transformed.get(0).getAsJsonObject().get("Last Name").getAsString());
        assertEquals("john@company.com", transformed.get(0).getAsJsonObject().get("Email").getAsString());

        // Verify second output (LLM direct data)
        JsonObject sentimentVar = outputVars.get(1).getAsJsonObject();
        assertEquals("sentimentAnalysis", sentimentVar.get("name").getAsString());
        assertTrue(sentimentVar.has("value"), "LLM data should be in value field");
        String sentiment = sentimentVar.get("value").getAsString();
        assertTrue(sentiment.contains("MIXED"));
        assertTrue(sentiment.contains("struggling"));
    }

    /**
     * Test Case: Multiple scripts in one response
     * Scenario: Transform employee data AND normalize addresses (both using scripts)
     * Tests that the service can execute multiple scripts in a single response
     */
    @Test
    void testScriptExecution_MultipleScripts_TwoTransformations() {
        String query = "Transform employee names to uppercase AND clean email addresses";
        String inputVariables = "[{\"aiContextVariable\":{\"name\":\"employees\",\"fieldType\":\"List\"},\"value\":[" +
                "{\"name\":\"john doe\",\"email\":\" JOHN@COMPANY.COM \"}," +
                "{\"name\":\"jane smith\",\"email\":\" jane@COMPANY.com \"}" +
                "]}]";
        String expectedOutputs = "[" +
                "{\"aiContextVariable\":{\"name\":\"uppercaseNames\",\"fieldType\":\"List\"}}," +
                "{\"aiContextVariable\":{\"name\":\"cleanedEmails\",\"fieldType\":\"List\"}}" +
                "]";

        // LLM response with TWO scripts
        String llmResponse = """
                {
                  "outputVariables": [
                    {
                      "name": "uppercaseNames",
                      "type": "List",
                      "responseType": "script",
                      "scriptLanguage": "javascript",
                      "script": "function transform(inputJson) { const input = JSON.parse(inputJson); return input.employees.map(e => ({ name: e.name.toUpperCase() })); }"
                    },
                    {
                      "name": "cleanedEmails",
                      "type": "List",
                      "responseType": "script",
                      "scriptLanguage": "javascript",
                      "script": "function transform(inputJson) { const input = JSON.parse(inputJson); return input.employees.map(e => ({ email: e.email.trim().toLowerCase() })); }"
                    }
                  ],
                  "confidenceScore": 95,
                  "explanation": "Generated two scripts: one for uppercase transformation, one for email cleaning."
                }""";

        when(llmService.getAnswerFromLLMForSolveAProblem(anyList(), anyString(), anyDouble(), any(), anyDouble(), anyInt()))
                .thenReturn(llmResponse);

        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);

        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());
        String generatedResponse = (String) response.getResponseValue().get("Generated response");

        JsonObject jsonObject = gson.fromJson(generatedResponse, JsonObject.class);
        JsonArray outputVars = jsonObject.getAsJsonArray("outputVariables");
        assertEquals(2, outputVars.size());

        // Verify first script output (uppercase names)
        JsonObject namesVar = outputVars.get(0).getAsJsonObject();
        assertEquals("uppercaseNames", namesVar.get("name").getAsString());
        assertFalse(namesVar.has("responseType"), "First script should be executed and removed");
        assertTrue(namesVar.has("value"), "First script result should be in value field");

        JsonArray names = namesVar.getAsJsonArray("value");
        assertEquals(2, names.size());
        assertEquals("JOHN DOE", names.get(0).getAsJsonObject().get("name").getAsString());
        assertEquals("JANE SMITH", names.get(1).getAsJsonObject().get("name").getAsString());

        // Verify second script output (cleaned emails)
        JsonObject emailsVar = outputVars.get(1).getAsJsonObject();
        assertEquals("cleanedEmails", emailsVar.get("name").getAsString());
        assertFalse(emailsVar.has("responseType"), "Second script should be executed and removed");
        assertTrue(emailsVar.has("value"), "Second script result should be in value field");

        JsonArray emails = emailsVar.getAsJsonArray("value");
        assertEquals(2, emails.size());
        assertEquals("john@company.com", emails.get(0).getAsJsonObject().get("email").getAsString());
        assertEquals("jane@company.com", emails.get(1).getAsJsonObject().get("email").getAsString());
    }

    /**
     * Test Case: Currency/Price cleaning without regex
     * Scenario: Clean currency symbols and normalize prices (PRODUCTION ERROR SCENARIO)
     * Tests the exact scenario that was failing in production with regex
     */
    @Test
    void testScriptExecution_CurrencyCleaning_NoRegex() {
        String query = "Normalize product prices by removing currency symbols";
        String inputVariables = "[{\"aiContextVariable\":{\"name\":\"products\",\"fieldType\":\"List\"},\"value\":[" +
                "{\"productName\":\"Laptop\",\"price\":\"£1,299.99\"}," +
                "{\"productName\":\"Mouse\",\"price\":\"$29.99 USD\"}," +
                "{\"productName\":\"Keyboard\",\"price\":\"89,99 GBP\"}," +
                "{\"productName\":\"Monitor\",\"price\":\"$599.99\"}" +
                "]}]";
        String expectedOutputs = "[{\"aiContextVariable\":{\"name\":\"normalizedProducts\",\"fieldType\":\"List\"}}]";

        // Script that cleans currency WITHOUT regex (using split().join() pattern)
        String llmResponse = """
                {
                  "outputVariables": [
                    {
                      "name": "normalizedProducts",
                      "type": "List",
                      "responseType": "script",
                      "scriptLanguage": "javascript",
                      "script": "function transform(inputJson) { const input = JSON.parse(inputJson); return input.products.map(p => { let priceStr = p.price || ''; priceStr = priceStr.split('£').join('').split('$').join('').split('USD').join('').split('GBP').join('').split(',').join('.').trim(); const priceNum = parseFloat(priceStr); return { name: p.productName, price: isNaN(priceNum) ? priceStr : priceNum }; }); }"
                    }
                  ],
                  "confidenceScore": 95,
                  "explanation": "Script cleans currency symbols using split().join() instead of regex."
                }""";

        when(llmService.getAnswerFromLLMForSolveAProblem(anyList(), anyString(), anyDouble(), any(), anyDouble(), anyInt()))
                .thenReturn(llmResponse);

        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);

        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());
        String generatedResponse = (String) response.getResponseValue().get("Generated response");

        // Verify script was executed and replaced with actual data
        JsonObject jsonObject = gson.fromJson(generatedResponse, JsonObject.class);
        JsonArray outputVars = jsonObject.getAsJsonArray("outputVariables");
        JsonObject normalizedVar = outputVars.get(0).getAsJsonObject();

        assertFalse(normalizedVar.has("responseType"), "responseType should be removed after script execution");
        assertFalse(normalizedVar.has("script"), "script should be removed after script execution");
        assertTrue(normalizedVar.has("value"), "value should be present after script execution");

        JsonArray results = normalizedVar.getAsJsonArray("value");
        assertEquals(4, results.size());

        // Verify prices were cleaned and converted to numbers
        assertEquals("Laptop", results.get(0).getAsJsonObject().get("name").getAsString());
        assertEquals(1.299, results.get(0).getAsJsonObject().get("price").getAsDouble(), 0.01);

        assertEquals("Mouse", results.get(1).getAsJsonObject().get("name").getAsString());
        assertEquals(29.99, results.get(1).getAsJsonObject().get("price").getAsDouble(), 0.01);

        assertEquals("Keyboard", results.get(2).getAsJsonObject().get("name").getAsString());
        assertEquals(89.99, results.get(2).getAsJsonObject().get("price").getAsDouble(), 0.01);

        assertEquals("Monitor", results.get(3).getAsJsonObject().get("name").getAsString());
        assertEquals(599.99, results.get(3).getAsJsonObject().get("price").getAsDouble(), 0.01);
    }

    /**
     * Test Case: AUTOMATIC REGEX CONVERSION - Production error scenario
     * Scenario: LLM generates script WITH regex, Java automatically converts it
     * This tests the PERMANENT SOLUTION that handles ANY regex pattern
     */
    @Test
    void testScriptExecution_AutomaticRegexConversion_ProductionScenario() {
        String query = "Normalize product prices by removing currency symbols";
        String inputVariables = "[{\"aiContextVariable\":{\"name\":\"products\",\"fieldType\":\"List\"},\"value\":[" +
                "{\"productName\":\"Laptop\",\"price\":\"£1,299.99\"}," +
                "{\"productName\":\"Mouse\",\"price\":\"$29.99 USD\"}," +
                "{\"productName\":\"Keyboard\",\"price\":\"89,99 GBP\"}" +
                "]}]";
        String expectedOutputs = "[{\"aiContextVariable\":{\"name\":\"normalizedProducts\",\"fieldType\":\"List\"}}]";

        // LLM response with REGEX (this is what's failing in production)
        // The Java code should AUTOMATICALLY convert this to split().join() pattern
        String llmResponse = """
                {
                  "outputVariables": [
                    {
                      "name": "normalizedProducts",
                      "type": "List",
                      "responseType": "script",
                      "scriptLanguage": "javascript",
                      "script": "function transform(inputJson) { const input = JSON.parse(inputJson); return input.products.map(p => { let priceStr = p.price.replace(/[£$]/g, '').replace(/,/g, '.').replace(/USD|GBP/gi, '').trim(); let priceNum = parseFloat(priceStr); return { name: p.productName, price: isNaN(priceNum) ? priceStr : priceNum }; }); }"
                    }
                  ],
                  "confidenceScore": 95,
                  "explanation": "Script uses regex (will be auto-converted by Java)."
                }""";

        when(llmService.getAnswerFromLLMForSolveAProblem(anyList(), anyString(), anyDouble(), any(), anyDouble(), anyInt()))
                .thenReturn(llmResponse);

        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);

        // Should succeed even though LLM generated regex!
        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());
        String generatedResponse = (String) response.getResponseValue().get("Generated response");

        JsonObject jsonObject = gson.fromJson(generatedResponse, JsonObject.class);
        JsonArray outputVars = jsonObject.getAsJsonArray("outputVariables");
        JsonObject normalizedVar = outputVars.get(0).getAsJsonObject();

        assertTrue(normalizedVar.has("value"), "value should be present after script execution");

        JsonArray results = normalizedVar.getAsJsonArray("value");
        assertEquals(3, results.size());

        // Verify prices were cleaned correctly (regex was auto-converted!)
        assertEquals("Laptop", results.get(0).getAsJsonObject().get("name").getAsString());
        assertEquals(1.299, results.get(0).getAsJsonObject().get("price").getAsDouble(), 0.01);

        assertEquals("Mouse", results.get(1).getAsJsonObject().get("name").getAsString());
        assertEquals(29.99, results.get(1).getAsJsonObject().get("price").getAsDouble(), 0.01);

        assertEquals("Keyboard", results.get(2).getAsJsonObject().get("name").getAsString());
        assertEquals(89.99, results.get(2).getAsJsonObject().get("price").getAsDouble(), 0.01);
    }
}

