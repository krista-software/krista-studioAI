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

import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import app.krista.extensions.ai.studio_ai.dto.ExpectedOutput;
import app.krista.extensions.ai.studio_ai.dto.InputVariable;
import app.krista.extensions.ai.studio_ai.utils.InputProcessor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.MockitoAnnotations;

import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Disabled
class InputProcessorTest {

    @InjectMocks
    private InputProcessor processor;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    void testBuildInputVariableMap_SimpleText() {
        AIContextVariable contextVar = new AIContextVariable("name", "Text");
        InputVariable input = new InputVariable(contextVar, "John Doe");
        Map<String, Object> result = processor.buildInputVariableMap(List.of(input), 100);

        assertEquals(Map.of("name", "John Doe"), result);
    }

    @Test
    void testBuildInputVariableMap_DateType() {
        AIContextVariable contextVar = new AIContextVariable("dob", "Date");
        InputVariable input = new InputVariable(contextVar, "01-01-1990 00:00:00");
        Map<String, Object> result = processor.buildInputVariableMap(List.of(input), 100);

        assertEquals(Map.of("dob", "01-01-1990 00:00:00"), result);
    }

    @Test
    void testBuildInputVariableMap_ListType() {
        AIContextVariable subVar = new AIContextVariable("item", "Text");
        AIContextVariable contextVar = new AIContextVariable("names", "List", List.of(subVar));
        InputVariable input = new InputVariable(contextVar, List.of("Alice", "Bob"));
        Map<String, Object> result = processor.buildInputVariableMap(List.of(input), 100);

        assertEquals(Map.of("names", List.of("Alice", "Bob")), result);
    }

    @Test
    void testConvertLlmOutputDatesToEpochs_SimpleDate() {
        String llmResponse = "{\"outputVariables\":[{\"name\":\"dob\",\"type\":\"Date\",\"value\":\"01-01-1990 00:00:00\"}],\"confidenceScore\":100}";
        ExpectedOutput output = new ExpectedOutput(new AIContextVariable("dob", "Date"), null);
        String result = processor.convertLlmOutputDatesToEpochs(llmResponse, List.of(output), ZoneId.of("UTC"));

        assertTrue(result.contains("\"value\":631152000000")); // Epoch for 01-01-1990 00:00:00 UTC
    }

    @Test
    void testConvertLlmOutputDatesToEpochs_DateRange() {
        String llmResponse = "{\"outputVariables\":[{\"name\":\"range\",\"type\":\"DateRange\",\"value\":{\"from\":\"01-01-1990 00:00:00\",\"to\":\"02-01-1990 00:00:00\"}}],\"confidenceScore\":100}";
        ExpectedOutput output = new ExpectedOutput(new AIContextVariable("range", "DateRange"), null);
        String result = processor.convertLlmOutputDatesToEpochs(llmResponse, List.of(output), ZoneId.of("UTC"));

        assertTrue(result.contains("\"from\":631152000000"));
        assertTrue(result.contains("\"to\":631238400000"));
    }

    @Test
    void testConvertLlmOutputDatesToEpochs_InvalidDate() {
        String llmResponse = "{\"outputVariables\":[{\"name\":\"dob\",\"type\":\"Date\",\"value\":\"invalid\"}],\"confidenceScore\":100}";
        ExpectedOutput output = new ExpectedOutput(new AIContextVariable("dob", "Date"), null);
        String result = processor.convertLlmOutputDatesToEpochs(llmResponse, List.of(output), ZoneId.of("UTC"));

        assertTrue(result.contains("\"value\":\"invalid\""));
    }

    // NEW TEST CASE: Test MultiField type
    @Test
    void testBuildInputVariableMap_MultiFieldType() {
        AIContextVariable subVar1 = new AIContextVariable("firstName", "Text");
        AIContextVariable subVar2 = new AIContextVariable("age", "Number");
        AIContextVariable contextVar = new AIContextVariable("person", "MultiField", List.of(subVar1, subVar2));
        InputVariable input = new InputVariable(contextVar, Map.of("firstName", "John", "age", 30));
        Map<String, Object> result = processor.buildInputVariableMap(List.of(input), 100);

        assertEquals(Map.of("person", Map.of("firstName", "John", "age", 30)), result);
    }

    @Test
    void testBuildInputVariableMap_EmptyInputList() {
        Map<String, Object> result = processor.buildInputVariableMap(List.of(), 100);
        assertTrue(result.isEmpty(), "Result should be empty for empty input list");
    }

    @Test
    void testConvertLlmOutputDatesToEpochs_MalformedResponse() {
        String llmResponse = "invalid json";
        ExpectedOutput output = new ExpectedOutput(new AIContextVariable("dob", "Date"), null);
        String result = processor.convertLlmOutputDatesToEpochs(llmResponse, List.of(output), ZoneId.of("UTC"));

        assertEquals(llmResponse, result, "Malformed response should be returned unchanged");
    }

    @Test
    void testBuildInputVariableMap_EntityType() {
        AIContextVariable subVar = new AIContextVariable("name", "Text");
        AIContextVariable contextVar = new AIContextVariable("company", "Entity", List.of(subVar));
        InputVariable input = new InputVariable(contextVar, Map.of("name", "Acme Corp"));
        Map<String, Object> result = processor.buildInputVariableMap(List.of(input), 100);

        assertEquals(Map.of("company", Map.of("name", "Acme Corp")), result);
    }
}
