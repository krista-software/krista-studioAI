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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import app.krista.extensions.ai.studio_ai.config.TestConfiguration;
@Disabled
class SolveAProblemServiceTest {

    @Mock
    private LLMService llmService;

    @InjectMocks
    private SolveAProblemService service;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    void testSolve_ValidInput_ReturnsSuccess() {
        String query = "Calculate the age of <variable>person</variable> born on <variable>dob</variable> as of 17-07-2025 17:44:00.";
        String inputVariables = "[{\"aiContextVariable\":{\"name\":\"person\",\"fieldType\":\"Person\"},\"value\":\"John Doe\"},{\"aiContextVariable\":{\"name\":\"dob\",\"fieldType\":\"Date\"},\"value\":\"01-01-1990 00:00:00\"}]";
        String expectedOutputs = "[{\"aiContextVariable\":{\"name\":\"age\",\"fieldType\":\"Number\"}}]";
        String llmResponse = "{\"outputVariables\":[{\"name\":\"age\",\"type\":\"Number\",\"value\":35.0}],\"confidenceScore\":100,\"explanation\":\"Age calculated based on DOB and today (17-07-2025 17:44:00 UTC).\"}";

        when(llmService.getAnswerFromLLM(any(), any())).thenReturn(llmResponse);

        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);

        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());
        Map<String, Object> resultMap = response.getResponseValue();
        String generatedResponse = (String) resultMap.get("Generated response");
        assertTrue(generatedResponse.contains("\"age\""));
        assertTrue(generatedResponse.contains("35.0"));
        assertTrue(generatedResponse.contains("\"confidenceScore\":100"));
    }

    @Test
    void testSolve_EmptyQuery_ReturnsEmptyOutput() {
        String query = "";
        String inputVariables = "[]";
        String expectedOutputs = "[]";
        String llmResponse = "{\"outputVariables\":[],\"confidenceScore\":0.0,\"explanation\":\"No problem statement provided.\",\"suggestion\":\"Provide a valid problem statement.\"}";

        when(llmService.getAnswerFromLLM(any(), any())).thenReturn(llmResponse);

        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);

        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());
        Map<String, Object> resultMap = response.getResponseValue();
        String generatedResponse = (String) resultMap.get("Generated response");
        assertTrue(generatedResponse.contains("\"outputVariables\":[]"));
        assertTrue(generatedResponse.contains("\"confidenceScore\":0.0"));
    }

    @Test
    void testSolve_InvalidJsonInput_ReturnsError() {
        String query = "Test query";
        String inputVariables = "invalid json";
        String expectedOutputs = "[]";

        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);

        assertEquals(ExtensionResponse.Result.FAILURE, response.getResult());
        assertEquals(ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR, response.getError().getExceptionType());
    }

    @Test
    void testSolve_FileInput_IgnoredUnsupportedFile() {
        String query = "Process image <variable>image</variable>.";
        String inputVariables = "[{\"aiContextVariable\":{\"name\":\"image\",\"fieldType\":\"File\"},\"value\":{\"fileName\":\"test.txt\",\"extension\":\"txt\",\"mediaId\":\"123\",\"length\":100}}]";
        String expectedOutputs = "[{\"aiContextVariable\":{\"name\":\"result\",\"fieldType\":\"Text\"}}]";
        String llmResponse = "{\"outputVariables\":[{\"name\":\"result\",\"type\":\"Text\",\"value\":\"No valid image processed\"}],\"confidenceScore\":70,\"explanation\":\"File test.txt ignored due to unsupported type: txt.\"}";

        when(llmService.getAnswerFromLLM(any(), any())).thenReturn(llmResponse);

        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);

        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());
        Map<String, Object> resultMap = response.getResponseValue();
        String generatedResponse = (String) resultMap.get("Generated response");
        assertTrue(generatedResponse.contains("\"confidenceScore\":70"));
        assertTrue(generatedResponse.contains("ignored"));
    }

    @Test
    void testSolve_LargeInput_ExceedsTokenLimit() {
        String query = "A".repeat(240_000);
        String inputVariables = "[]";
        String expectedOutputs = "[]";

        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);

        assertEquals(ExtensionResponse.Result.FAILURE, response.getResult());
        assertTrue(response.getError().getErrorMessage().contains("Input too large"));
        assertEquals(ExtensionResponse.Error.ExceptionType.INPUT_ERROR, response.getError().getExceptionType());
    }

    @Test
    void testSolve_ComplexQueryWithMultiField() {
        String query = "Create a profile for <variable>person</variable> as of 18-07-2025 06:22:00.";
        String inputVariables = "[{\"aiContextVariable\":{\"name\":\"person\",\"fieldType\":\"MultiField\",\"subAIContextVariables\":[{\"name\":\"name\",\"fieldType\":\"Text\"},{\"name\":\"age\",\"fieldType\":\"Number\"}]},\"value\":{\"name\":\"John Doe\",\"age\":35}}]";
        String expectedOutputs = "[{\"aiContextVariable\":{\"name\":\"profile\",\"fieldType\":\"Text\"}}]";
        String llmResponse = "{\"outputVariables\":[{\"name\":\"profile\",\"type\":\"Text\",\"value\":\"Name: John Doe, Age: 35\"}],\"confidenceScore\":95,\"explanation\":\"Profile created based on input.\"}";

        when(llmService.getAnswerFromLLM(any(), any())).thenReturn(llmResponse);

        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);

        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());
        Map<String, Object> resultMap = response.getResponseValue();
        String generatedResponse = (String) resultMap.get("Generated response");
        assertTrue(generatedResponse.contains("\"profile\""));
        assertTrue(generatedResponse.contains("John Doe"));
        assertTrue(generatedResponse.contains("\"confidenceScore\":95"));
    }

    @Test
    void testSolve_MissingExpectedOutput() {
        String query = "Calculate the age of <variable>person</variable> born on <variable>dob</variable> as of 18-07-2025 06:22:00.";
        String inputVariables = "[{\"aiContextVariable\":{\"name\":\"person\",\"fieldType\":\"Person\"},\"value\":\"John Doe\"},{\"aiContextVariable\":{\"name\":\"dob\",\"fieldType\":\"Date\"},\"value\":\"01-01-1990 00:00:00\"}]";
        String expectedOutputs = "[]";
        String llmResponse = "{\"outputVariables\":[],\"confidenceScore\":90,\"explanation\":\"No output generated due to missing expected output specification.\"}";

        when(llmService.getAnswerFromLLM(any(), any())).thenReturn(llmResponse);

        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);

        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());
        Map<String, Object> resultMap = response.getResponseValue();
        String generatedResponse = (String) resultMap.get("Generated response");
        assertTrue(generatedResponse.contains("\"outputVariables\":[]"));
        assertTrue(generatedResponse.contains("\"confidenceScore\":0.0"));
    }

    @Test
    void testSolve_MultipleFileInputs() {
        String query = "Analyze images <variable>images</variable>.";
        String inputVariables = "[{\"aiContextVariable\":{\"name\":\"images\",\"fieldType\":\"List\",\"subAIContextVariables\":[{\"name\":\"item\",\"fieldType\":\"File\"}]},\"value\":[{\"fileName\":\"test1.png\",\"extension\":\"png\",\"mediaId\":\"123\",\"length\":1000},{\"fileName\":\"test2.txt\",\"extension\":\"txt\",\"mediaId\":\"124\",\"length\":1000}]}]";
        String expectedOutputs = "[{\"aiContextVariable\":{\"name\":\"analysis\",\"fieldType\":\"Text\"}}]";
        String llmResponse = "{\"outputVariables\":[{\"name\":\"analysis\",\"type\":\"Text\",\"value\":\"Analyzed 1 valid image, 1 ignored\"}],\"confidenceScore\":70,\"explanation\":\"Processed test1.png, ignored test2.txt due to unsupported type.\"}";

        when(llmService.getAnswerFromLLM(any(), any())).thenReturn(llmResponse);

        ExtensionResponse response = service.solve(query, inputVariables, expectedOutputs);

        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult());
        Map<String, Object> resultMap = response.getResponseValue();
        String generatedResponse = (String) resultMap.get("Generated response");
        assertTrue(generatedResponse.contains("\"analysis\""));
        assertTrue(generatedResponse.contains("ignored"));
        assertTrue(generatedResponse.contains("\"confidenceScore\":70"));
    }
}