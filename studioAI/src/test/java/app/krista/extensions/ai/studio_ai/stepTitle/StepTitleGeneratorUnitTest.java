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

package app.krista.extensions.ai.studio_ai.stepTitle;

import app.krista.extensions.ai.studio_ai.ConversationDefinitionDeserializer;
import app.krista.extensions.ai.studio_ai.dto.ConversationDefinition;
import app.krista.extensions.ai.studio_ai.dto.ConversationStep;
import app.krista.extensions.ai.studio_ai.service.LLMService;
import app.krista.extensions.ai.studio_ai.step_title.StepTitleGeneratorFactory;
import app.krista.extensions.ai.studio_ai.step_title.steps.BaseStepTitleGenerator;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * Unit tests for Step Title Generators with mocked LLM service.
 * Tests all step types: SYSTEM_TRIGGER, PERSON_MAKES_A_REQUEST, INFORM_A_PERSON,
 * ASK_A_PERSON, ASK_A_SYSTEM, MAKE_A_DECISION, LOOP, RESPONSE_RECEIVED,
 * CALL_ANOTHER_CONVERSATION, END_CONVERSATION, ASK_KRISTA_AI, MANAGE_INFORMATION
 */
@Disabled
class StepTitleGeneratorUnitTest {

    @Mock
    private LLMService llmService;

    private Gson gson;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        gson = new GsonBuilder()
                .registerTypeAdapter(ConversationDefinition.class, new ConversationDefinitionDeserializer())
                .create();
    }

    // ==================== INFORM_A_PERSON Tests ====================

    @Test
    @SuppressWarnings("unchecked")
    void testInformAPersonTitleGenerator_ReturnsGeneratedTitle() {
        when(llmService.getAnswerFromLLM(any(List.class), anyString())).thenReturn("Notify user about order status");

        String generatedTitle = generateTitle(ConstantForTest.INFORM_A_PERSON,
                "{\"stepName\":\"Inform a Person\",\"stepDescription\":\"Inform a Person or Group\"}");

        assertNotNull(generatedTitle);
        assertTrue(generatedTitle.contains("Notify user about order status"));
    }

    // ==================== PERSON_MAKES_A_REQUEST Tests ====================

    @Test
    @SuppressWarnings("unchecked")
    void testPersonMakeARequestTitleGenerator_ReturnsGeneratedTitle() {
        when(llmService.getAnswerFromLLM(any(List.class), anyString())).thenReturn("Request customer details");

        String generatedTitle = generateTitle(ConstantForTest.PERSON_MAKE_A_REQUEST,
                "{\"stepName\":\"Person Make a Request\",\"stepDescription\":\"Obtain input from a Person or Group\"}");

        assertNotNull(generatedTitle);
        assertEquals("Request customer details", generatedTitle);
    }

    // ==================== ASK_A_PERSON Tests ====================

    @Test
    @SuppressWarnings("unchecked")
    void testAskAPersonTitleGenerator_WithPeople_ReturnsGeneratedTitle() {
        when(llmService.getAnswerFromLLM(any(List.class), anyString())).thenReturn("Ask for approval");

        String generatedTitle = generateTitle(ConstantForTest.ASK_A_PERSON_WITH_PEOPLE,
                "{\"stepName\":\"Ask a Person\",\"stepDescription\":\"Obtain input from a Person or Group\",\"people\":{\"pulkit\":\"wsContact_46ae994e-1409-4dd9-81f8-2e1c38ce7c08\"}}");

        assertNotNull(generatedTitle);
        assertTrue(generatedTitle.contains("Ask for approval"));
    }

    // ==================== ASK_A_SYSTEM Tests ====================

    @Test
    @SuppressWarnings("unchecked")
    void testAskASystemTitleGenerator_ReturnsGeneratedTitle() {
        when(llmService.getAnswerFromLLM(any(List.class), anyString())).thenReturn("Query ERP for inventory");

        String generatedTitle = generateTitle(ConstantForTest.ASK_A_SYSTEM,
                "{\"stepName\":\"Ask a System\",\"stepDescription\":\"Obtain input from a System\"}");

        assertNotNull(generatedTitle);
        assertEquals("Query ERP for inventory", generatedTitle);
    }

    // ==================== SYSTEM_TRIGGER Tests ====================

    @Test
    @SuppressWarnings("unchecked")
    void testSystemTriggerTitleGenerator_ReturnsGeneratedTitle() {
        when(llmService.getAnswerFromLLM(any(List.class), anyString())).thenReturn("Trigger on schedule");

        String generatedTitle = generateTitle(ConstantForTest.SYSTEM_TRIGGER,
                "{\"stepName\":\"System Trigger\",\"stepDescription\":\"System Trigger\"}");

        assertNotNull(generatedTitle);
        assertEquals("Trigger on schedule", generatedTitle);
    }

    @Test
    @SuppressWarnings("unchecked")
    void testSystemTriggerEventTitleGenerator_ReturnsGeneratedTitle() {
        when(llmService.getAnswerFromLLM(any(List.class), anyString())).thenReturn("Trigger on OrderReceived event");

        String generatedTitle = generateTitle(ConstantForTest.SYSTEM_TRIGGER_EVENT,
                "{\"stepName\":\"System Trigger\",\"stepDescription\":\"Trigger conversation from system event\"}");

        assertNotNull(generatedTitle);
        assertEquals("Trigger on OrderReceived event", generatedTitle);
    }

    // ==================== MANAGE_INFORMATION Tests ====================

    @Test
    @SuppressWarnings("unchecked")
    void testManageInfoTitleGenerator_ReturnsGeneratedTitle() {
        when(llmService.getAnswerFromLLM(any(List.class), anyString())).thenReturn("Set customer status");

        String generatedTitle = generateTitle(ConstantForTest.MANAGE_INFO2,
                "{\"stepName\":\"Manage Information\",\"stepDescription\":\"Manage Information\"}");

        assertNotNull(generatedTitle);
        assertEquals("Set customer status", generatedTitle);
    }

    @Test
    @SuppressWarnings("unchecked")
    void testManageInfoWithAiAssistTitleGenerator_ReturnsGeneratedTitle() {
        when(llmService.getAnswerFromLLM(any(List.class), anyString())).thenReturn("Extract document information using AI");

        String generatedTitle = generateTitle(ConstantForTest.MANAGE_INFO_WITH_AI_ASSIST,
                "{\"stepName\":\"Manage Information\",\"stepDescription\":\"Manage data with AI assistance\"}");

        assertNotNull(generatedTitle);
        assertEquals("Extract document information using AI", generatedTitle);
    }

    @Test
    @SuppressWarnings("unchecked")
    void testManageInfoMultipleOperationsTitleGenerator_ReturnsGeneratedTitle() {
        when(llmService.getAnswerFromLLM(any(List.class), anyString())).thenReturn("Add, Set, and Clear employee data");

        String generatedTitle = generateTitle(ConstantForTest.MANAGE_INFO_MULTIPLE_OPERATIONS,
                "{\"stepName\":\"Manage Information\",\"stepDescription\":\"Manage data with multiple operations\"}");

        assertNotNull(generatedTitle);
        assertEquals("Add, Set, and Clear employee data", generatedTitle);
    }

    // ==================== RESPONSE_RECEIVED Tests ====================

    @Test
    @SuppressWarnings("unchecked")
    void testResponseReceivedTitleGenerator_ReturnsGeneratedTitle() {
        when(llmService.getAnswerFromLLM(any(List.class), anyString())).thenReturn("Process API response");

        String generatedTitle = generateTitle(ConstantForTest.RESPONSE_RECEIVED,
                "{\"stepName\":\"Response Received\",\"stepDescription\":\"Response Received\"}");

        assertNotNull(generatedTitle);
        assertEquals("Process API response", generatedTitle);
    }

    @Test
    @SuppressWarnings("unchecked")
    void testResponseReceivedWithGenericEntitiesTitleGenerator_ReturnsGeneratedTitle() {
        when(llmService.getAnswerFromLLM(any(List.class), anyString())).thenReturn("Process generic entity response");

        String generatedTitle = generateTitle(ConstantForTest.RESPONSE_RECEIVED_GENERIC_ENTITIES,
                "{\"stepName\":\"Response Received\",\"stepDescription\":\"Response Received\"}");

        assertNotNull(generatedTitle);
        assertEquals("Process generic entity response", generatedTitle);
    }

    // ==================== MAKE_A_DECISION Tests ====================

    @Test
    @SuppressWarnings("unchecked")
    void testMakeADecisionWithConditionsTitleGenerator_ReturnsGeneratedTitle() {
        when(llmService.getAnswerFromLLM(any(List.class), anyString())).thenReturn("Check if condition is met");

        String generatedTitle = generateTitle(ConstantForTest.MAKE_A_DECISION_WITH_CONDITION,
                "{\"stepName\":\"Make a Decision\",\"stepDescription\":\"Make a Decision\"}");

        assertNotNull(generatedTitle);
    }

    @Test
    @SuppressWarnings("unchecked")
    void testMakeADecisionWithSwitchCaseTitleGenerator_ReturnsGeneratedTitle() {
        when(llmService.getAnswerFromLLM(any(List.class), anyString())).thenReturn("Switch on status value");

        String generatedTitle = generateTitle(ConstantForTest.MAKE_A_DECISION_WITH_SWITCH_CASE,
                "{\"stepName\":\"Make a Decision\",\"stepDescription\":\"Make a Decision\"}");

        assertNotNull(generatedTitle);
    }

    @Test
    @SuppressWarnings("unchecked")
    void testMakeADecisionWithDecisionTableTitleGenerator_ReturnsGeneratedTitle() {
        when(llmService.getAnswerFromLLM(any(List.class), anyString())).thenReturn("Evaluate decision table");

        String generatedTitle = generateTitle(ConstantForTest.MAKE_A_DECISION_WITH_DECISION_TABLE,
                "{\"stepName\":\"Make a Decision\",\"stepDescription\":\"Make a Decision\"}");

        assertNotNull(generatedTitle);
    }

    @Test
    @SuppressWarnings("unchecked")
    void testMakeADecisionWithDataPresentTitleGenerator_ReturnsGeneratedTitle() {
        when(llmService.getAnswerFromLLM(any(List.class), anyString())).thenReturn("Check if data is present");

        String generatedTitle = generateTitle(ConstantForTest.MAKE_A_DECISION_WITH_DATA_PRESENT,
                "{\"stepName\":\"Make a Decision\",\"stepDescription\":\"Make a Decision\"}");

        assertNotNull(generatedTitle);
    }

    // ==================== END_CONVERSATION Tests ====================
    // Note: EndOfConversationTitleGenerator doesn't use LLM - it generates title based on branch info

    @Test
    void testEndConversationTitleGenerator_ReturnsGeneratedTitle() {
        // EndOfConversationTitleGenerator generates title based on branch info, not LLM
        String generatedTitle = generateTitle(ConstantForTest.END_OF_CONVERSATION_MAIN,
                "{\"stepName\":\"End Conversation\",\"stepDescription\":\"End Conversation\"}");

        assertNotNull(generatedTitle);
        // Title is "End " + last branch name (which is "If true" in the test data)
        assertTrue(generatedTitle.startsWith("End "));
    }

    @Test
    void testEndConversationTerminateTitleGenerator_ReturnsGeneratedTitle() {
        // EndOfConversationTitleGenerator generates title based on branch info, not LLM
        String generatedTitle = generateTitle(ConstantForTest.END_CONVERSATION_TERMINATE,
                "{\"stepName\":\"End Conversation\",\"stepDescription\":\"End the conversation with termination\"}");

        assertNotNull(generatedTitle);
        // Title is "End " + conversation title or last branch name
        assertTrue(generatedTitle.startsWith("End "));
    }

    // ==================== CALL_ANOTHER_CONVERSATION Tests ====================
    // Note: CallAnotherConversationTitleGenerator doesn't use LLM - it uses conversation name attribute

    @Test
    void testCallAnotherConversationTitleGenerator_ReturnsGeneratedTitle() {
        // CallAnotherConversationTitleGenerator generates title based on conversationName attribute
        String generatedTitle = generateTitle(ConstantForTest.CALL_ANOTHER_CONVERSATION,
                "{\"stepName\":\"Call Another Conversation\",\"stepDescription\":\"Call Another Conversation\"}");

        assertNotNull(generatedTitle);
        // Title is "Call Another Conversation: " + conversation name
        assertTrue(generatedTitle.contains("Call Another Conversation"));
    }

    // ==================== LOOP Tests ====================
    // Note: RepeatStepsInLoopTitleGenerator has its own logic for collection and condition types

    @Test
    void testRepeatStepsInLoopCollectionTitleGenerator_ReturnsGeneratedTitle() {
        // RepeatStepsInLoopTitleGenerator generates title based on collection expression
        String generatedTitle = generateTitle(ConstantForTest.REPEAT_LOOP_COLLECTION,
                "{\"stepName\":\"Repeat Steps in Loop\",\"stepDescription\":\"Repeat Steps in Loop\"}");

        assertNotNull(generatedTitle);
        // Title is "Iterate over on each item in " + extracted value
        assertTrue(generatedTitle.contains("Iterate over"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void testRepeatStepsInLoopConditionTitleGenerator_ReturnsGeneratedTitle() {
        when(llmService.getAnswerFromLLM(any(List.class), anyString())).thenReturn("count is greater than 12");

        String generatedTitle = generateTitle(ConstantForTest.REPEAT_LOOP_CONDITION,
                "{\"stepName\":\"Repeat Steps in Loop\",\"stepDescription\":\"Repeat Steps in Loop\"}");

        assertNotNull(generatedTitle);
        // Title is "Repeat paths until " + condition description
        assertTrue(generatedTitle.contains("Repeat paths until"));
    }

    // ==================== ASK_KRISTA_AI Tests ====================

    @Test
    @SuppressWarnings("unchecked")
    void testAskKristaAiPickOneTitleGenerator_ReturnsGeneratedTitle() {
        when(llmService.getAnswerFromLLM(any(List.class), anyString())).thenReturn("Classify sentiment as Positive, Negative, or Neutral");

        String generatedTitle = generateTitle(ConstantForTest.ASK_KRISTA_AI_PICK_ONE,
                "{\"stepName\":\"Ask Krista AI\",\"stepDescription\":\"Use AI to make predictions\"}");

        assertNotNull(generatedTitle);
        assertEquals("Classify sentiment as Positive, Negative, or Neutral", generatedTitle);
    }

    @Test
    @SuppressWarnings("unchecked")
    void testAskKristaAiNumberTitleGenerator_ReturnsGeneratedTitle() {
        when(llmService.getAnswerFromLLM(any(List.class), anyString())).thenReturn("Predict price value");

        String generatedTitle = generateTitle(ConstantForTest.ASK_KRISTA_AI_NUMBER,
                "{\"stepName\":\"Ask Krista AI\",\"stepDescription\":\"Use AI to make predictions\"}");

        assertNotNull(generatedTitle);
        assertEquals("Predict price value", generatedTitle);
    }

    @Test
    @SuppressWarnings("unchecked")
    void testAskKristaAiAnomalyTitleGenerator_ReturnsGeneratedTitle() {
        when(llmService.getAnswerFromLLM(any(List.class), anyString())).thenReturn("Detect fraud anomalies");

        String generatedTitle = generateTitle(ConstantForTest.ASK_KRISTA_AI_ANOMALY,
                "{\"stepName\":\"Ask Krista AI\",\"stepDescription\":\"Use AI to make predictions\"}");

        assertNotNull(generatedTitle);
        assertEquals("Detect fraud anomalies", generatedTitle);
    }

    @Test
    @SuppressWarnings("unchecked")
    void testAskKristaAiSolveAProblemTitleGenerator_ReturnsGeneratedTitle() {
        when(llmService.getAnswerFromLLM(any(List.class), anyString())).thenReturn("Analyze customer complaint and determine response");

        String generatedTitle = generateTitle(ConstantForTest.ASK_KRISTA_AI_SOLVE_A_PROBLEM,
                "{\"stepName\":\"Ask Krista AI\",\"stepDescription\":\"Use AI to solve complex problems\"}");

        assertNotNull(generatedTitle);
        assertEquals("Analyze customer complaint and determine response", generatedTitle);
    }

    // ==================== Helper Methods ====================

    @SuppressWarnings("unchecked")
    private String generateTitle(String stepJSON, String options) {
        Map<String, Object> optionsSettings = gson.fromJson(options, Map.class);
        ConversationStep step = gson.fromJson(stepJSON, ConversationStep.class);
        ConversationDefinition conversationDef = gson.fromJson(ConstantForTest.CONVERSATION_STEP, ConversationDefinition.class);

        BaseStepTitleGenerator titleGenerator =
                StepTitleGeneratorFactory.getStepTitleGenerator(step, conversationDef, optionsSettings, llmService, null);
        return titleGenerator.generateStepTitle();
    }
}

