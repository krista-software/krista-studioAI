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

package app.krista.extensions.ai.studio_ai.service;

import app.krista.extensions.ai.studio_ai.dto.AnalysisResponse;
import com.google.gson.Gson;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Comprehensive tests for AnalysisResponseHandler.
 * Tests parsing, validation, and handling of analysis responses from LLM.
 * <p>
 * These tests verify the utility methods that detect response types and extract data.
 */
@Disabled
class AnalysisResponseHandlerTest {

    private Gson gson;

    @BeforeEach
    void setUp() {
        gson = new Gson();
    }

    /**
     * Test parsing valid USER QUESTION response.
     * Verifies that parse method correctly converts JSON to AnalysisResponse DTO.
     */
    @Test
    void test_parse_UserQuestion() throws Exception {
        // Arrange
        String llmResponse = "{\n" +
                "  \"status\": \"QUESTION\",\n" +
                "  \"questionType\": \"USER\",\n" +
                "  \"question\": \"What field should I ask for?\"\n" +
                "}";

        // Act
        AnalysisResponse response = AnalysisResponseHandler.parse(llmResponse);

        // Assert
        assertNotNull(response);
        assertEquals("QUESTION", response.getStatus());
        assertEquals("USER", response.getQuestionType());
        assertEquals("What field should I ask for?", response.getQuestion());
    }

    /**
     * Test parsing valid SYSTEM QUESTION response with AVAILABLE_REQUESTS.
     * Verifies that parse method correctly extracts system data needed.
     */
    @Test
    void test_parse_SystemQuestion_AvailableRequests() throws Exception {
        // Arrange
        String llmResponse = "{\n" +
                "  \"status\": \"QUESTION\",\n" +
                "  \"questionType\": \"SYSTEM\",\n" +
                "  \"systemDataNeeded\": \"AVAILABLE_REQUESTS\"\n" +
                "}";

        // Act
        AnalysisResponse response = AnalysisResponseHandler.parse(llmResponse);

        // Assert
        assertNotNull(response);
        assertEquals("QUESTION", response.getStatus());
        assertEquals("SYSTEM", response.getQuestionType());
        assertEquals("AVAILABLE_REQUESTS", response.getSystemDataNeeded());
    }

    /**
     * Test parsing valid SYSTEM QUESTION response with ENTITY_FULL_DEFINITION.
     * Verifies that parse method correctly extracts entity identifiers.
     */
    @Test
    void test_parse_SystemQuestion_EntityFullDefinition() throws Exception {
        // Arrange
        String llmResponse = "{\n" +
                "  \"status\": \"QUESTION\",\n" +
                "  \"questionType\": \"SYSTEM\",\n" +
                "  \"systemDataNeeded\": \"ENTITY_FULL_DEFINITION\",\n" +
                "  \"entities\": [\n" +
                "    {\"entityName\": \"Customer\", \"invokerId\": \"invoker-001\"}\n" +
                "  ]\n" +
                "}";

        // Act
        AnalysisResponse response = AnalysisResponseHandler.parse(llmResponse);

        // Assert
        assertNotNull(response);
        assertEquals("QUESTION", response.getStatus());
        assertEquals("SYSTEM", response.getQuestionType());
        assertEquals("ENTITY_FULL_DEFINITION", response.getSystemDataNeeded());
        assertNotNull(response.getEntities());
        assertEquals(1, response.getEntities().size());
        assertEquals("Customer", response.getEntities().get(0).getEntityName());
        assertEquals("invoker-001", response.getEntities().get(0).getInvokerId());
    }

    /**
     * Test parsing valid SUMMARY response.
     * Verifies that parse method correctly extracts confirmation message and main step.
     */
    @Test
    void test_parse_Summary() throws Exception {
        // Arrange
        String llmResponse = "{\n" +
                "  \"status\": \"SUMMARY\",\n" +
                "  \"confirmationMessage\": \"I will ask for email address. Please confirm.\",\n" +
                "  \"mainStep\": {\n" +
                "    \"stepName\": \"Ask A Person\",\n" +
                "    \"fieldToAsk\": \"emailAddress\"\n" +
                "  }\n" +
                "}";

        // Act
        AnalysisResponse response = AnalysisResponseHandler.parse(llmResponse);

        // Assert
        assertNotNull(response);
        assertEquals("SUMMARY", response.getStatus());
        assertEquals("I will ask for email address. Please confirm.", response.getConfirmationMessage());
        assertNotNull(response.getMainStep());
    }

    /**
     * Test parsing valid CONFIRMED response.
     * Verifies that parse method correctly identifies confirmed status.
     */
    @Test
    void test_parse_Confirmed() throws Exception {
        // Arrange
        String llmResponse = "{\n" +
                "  \"status\": \"CONFIRMED\",\n" +
                "  \"mainStep\": {\n" +
                "    \"stepName\": \"Ask A Person\",\n" +
                "    \"fieldToAsk\": \"emailAddress\"\n" +
                "  }\n" +
                "}";

        // Act
        AnalysisResponse response = AnalysisResponseHandler.parse(llmResponse);

        // Assert
        assertNotNull(response);
        assertEquals("CONFIRMED", response.getStatus());
        assertNotNull(response.getMainStep());
    }

    /**
     * Test parsing invalid JSON.
     * Verifies that parse method handles malformed JSON gracefully.
     */
    @Test
    void test_parse_InvalidJSON() {
        // Arrange
        String invalidJson = "{invalid json}";

        // Act & Assert
        assertThrows(Exception.class, () -> {
            AnalysisResponseHandler.parse(invalidJson);
        });
    }

    /**
     * Test isUserQuestion method with USER QUESTION response.
     * Verifies that method correctly identifies USER questions.
     */
    @Test
    void test_isUserQuestion_True() {
        // Arrange
        AnalysisResponse response = new AnalysisResponse();
        response.setStatus("QUESTION");
        response.setQuestionType("USER");
        response.setQuestion("What field?");

        // Act
        boolean result = AnalysisResponseHandler.isUserQuestion(response);

        // Assert
        assertTrue(result);
    }

    /**
     * Test isUserQuestion method with SYSTEM QUESTION response.
     * Verifies that method returns false for SYSTEM questions.
     */
    @Test
    void test_isUserQuestion_False_SystemQuestion() {
        // Arrange
        AnalysisResponse response = new AnalysisResponse();
        response.setStatus("QUESTION");
        response.setQuestionType("SYSTEM");
        response.setSystemDataNeeded("AVAILABLE_REQUESTS");

        // Act
        boolean result = AnalysisResponseHandler.isUserQuestion(response);

        // Assert
        assertFalse(result);
    }

    /**
     * Test isUserQuestion method with SUMMARY response.
     * Verifies that method returns false for non-question responses.
     */
    @Test
    void test_isUserQuestion_False_Summary() {
        // Arrange
        AnalysisResponse response = new AnalysisResponse();
        response.setStatus("SUMMARY");
        response.setConfirmationMessage("Confirm?");

        // Act
        boolean result = AnalysisResponseHandler.isUserQuestion(response);

        // Assert
        assertFalse(result);
    }

    /**
     * Test isSystemQuestion method with SYSTEM QUESTION response.
     * Verifies that method correctly identifies SYSTEM questions.
     */
    @Test
    void test_isSystemQuestion_True() {
        // Arrange
        AnalysisResponse response = new AnalysisResponse();
        response.setStatus("QUESTION");
        response.setQuestionType("SYSTEM");
        response.setSystemDataNeeded("AVAILABLE_REQUESTS");

        // Act
        boolean result = AnalysisResponseHandler.isSystemQuestion(response);

        // Assert
        assertTrue(result);
    }

    /**
     * Test isSystemQuestion method with USER QUESTION response.
     * Verifies that method returns false for USER questions.
     */
    @Test
    void test_isSystemQuestion_False_UserQuestion() {
        // Arrange
        AnalysisResponse response = new AnalysisResponse();
        response.setStatus("QUESTION");
        response.setQuestionType("USER");
        response.setQuestion("What field?");

        // Act
        boolean result = AnalysisResponseHandler.isSystemQuestion(response);

        // Assert
        assertFalse(result);
    }

    /**
     * Test isSummary method with SUMMARY response.
     * Verifies that method correctly identifies SUMMARY status.
     */
    @Test
    void test_isSummary_True() {
        // Arrange
        AnalysisResponse response = new AnalysisResponse();
        response.setStatus("SUMMARY");
        response.setConfirmationMessage("Please confirm");

        // Act
        boolean result = AnalysisResponseHandler.isSummary(response);

        // Assert
        assertTrue(result);
    }

    /**
     * Test isSummary method with QUESTION response.
     * Verifies that method returns false for non-summary responses.
     */
    @Test
    void test_isSummary_False() {
        // Arrange
        AnalysisResponse response = new AnalysisResponse();
        response.setStatus("QUESTION");
        response.setQuestionType("USER");

        // Act
        boolean result = AnalysisResponseHandler.isSummary(response);

        // Assert
        assertFalse(result);
    }

    /**
     * Test isConfirmed method with CONFIRMED response.
     * Verifies that method correctly identifies CONFIRMED status.
     */
    @Test
    void test_isConfirmed_True() {
        // Arrange
        AnalysisResponse response = new AnalysisResponse();
        response.setStatus("CONFIRMED");

        // Act
        boolean result = AnalysisResponseHandler.isConfirmed(response);

        // Assert
        assertTrue(result);
    }

    /**
     * Test isConfirmed method with SUMMARY response.
     * Verifies that method returns false for non-confirmed responses.
     */
    @Test
    void test_isConfirmed_False() {
        // Arrange
        AnalysisResponse response = new AnalysisResponse();
        response.setStatus("SUMMARY");

        // Act
        boolean result = AnalysisResponseHandler.isConfirmed(response);

        // Assert
        assertFalse(result);
    }

    /**
     * Test handleUserQuestion method.
     * Verifies that method correctly extracts question text.
     */
    @Test
    void test_handleUserQuestion() {
        // Arrange
        AnalysisResponse response = new AnalysisResponse();
        response.setStatus("QUESTION");
        response.setQuestionType("USER");
        response.setQuestion("What field should I ask for?");

        // Act
        String question = AnalysisResponseHandler.handleUserQuestion(response);

        // Assert
        assertNotNull(question);
        assertEquals("What field should I ask for?", question);
    }

    /**
     * Test handleSummary method.
     * Verifies that method correctly extracts confirmation message.
     */
    @Test
    void test_handleSummary() {
        // Arrange
        AnalysisResponse response = new AnalysisResponse();
        response.setStatus("SUMMARY");
        response.setConfirmationMessage("I will ask for email. Please confirm.");

        // Act
        String message = AnalysisResponseHandler.handleSummary(response);

        // Assert
        assertNotNull(message);
        assertEquals("I will ask for email. Please confirm.", message);
    }

    /**
     * Test response validation with null status.
     * Verifies that methods handle null values gracefully.
     */
    @Test
    void test_validation_NullStatus() {
        // Arrange
        AnalysisResponse response = new AnalysisResponse();
        response.setStatus(null);

        // Act & Assert
        assertFalse(AnalysisResponseHandler.isUserQuestion(response));
        assertFalse(AnalysisResponseHandler.isSystemQuestion(response));
        assertFalse(AnalysisResponseHandler.isSummary(response));
        assertFalse(AnalysisResponseHandler.isConfirmed(response));
    }

    /**
     * Test response validation with empty response.
     * Verifies that methods handle empty responses gracefully.
     */
    @Test
    void test_validation_EmptyResponse() {
        // Arrange
        AnalysisResponse response = new AnalysisResponse();

        // Act & Assert
        assertFalse(AnalysisResponseHandler.isUserQuestion(response));
        assertFalse(AnalysisResponseHandler.isSystemQuestion(response));
        assertFalse(AnalysisResponseHandler.isSummary(response));
        assertFalse(AnalysisResponseHandler.isConfirmed(response));
    }
}

