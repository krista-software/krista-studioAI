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
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import java.util.Map;

@Disabled
class StepTitleGenerationTest {

    final LLMService llmService = LLMService.getInstance();

    public StepTitleGenerationTest() {
    }


    @Test
    void InformAPersonTest() {
        String step = ConstantForTest.INFORM_A_PERSON;
        String conversationStep = ConstantForTest.CONVERSATION_STEP;
        String options = "{\"stepName\":\"Inform a Person\",\"roles\":{\"Krista Client User\":\"defnRole_22057420-5c40-421c-9f00-13b483b4159f\",\"Krista Developer\":\"defnRole_4aa21e01-9f6e-4a3b-b118-8ec8f2f31c3a\",\"env.active user\":\"com.krista.fields.entity.system.Account\",\"Krista Author\":\"defnRole_d81d9706-3228-4139-903b-7561c23a043a\",\"env.conversation initiator\":\"com.krista.fields.entity.system.Account\",\"Krista Admin\":\"defnRole_6e69d85a-362c-4ad7-8035-c52962dbbdca\"},\"stepDescription\":\"Inform a Person or Group\"}";
        String generatedTitle = stepTitleGenerateTest(step, conversationStep, options, llmService);

        Assertions.assertNotNull(generatedTitle);
        System.out.println("Ask a person generated title: " + generatedTitle);
    }

    @Test
    void PersonMakeARequestTest() {
        String step = ConstantForTest.PERSON_MAKE_A_REQUEST;
        String conversationStep = ConstantForTest.CONVERSATION_STEP;
        String options = "{\"stepName\":\"Person Make a Request\",\"roles\":{\"Krista Client User\":\"defnRole_22057420-5c40-421c-9f00-13b483b4159f\",\"Krista Developer\":\"defnRole_4aa21e01-9f6e-4a3b-b118-8ec8f2f31c3a\",\"env.active user\":\"com.krista.fields.entity.system.Account\",\"Krista Author\":\"defnRole_d81d9706-3228-4139-903b-7561c23a043a\",\"env.conversation initiator\":\"com.krista.fields.entity.system.Account\",\"Krista Admin\":\"defnRole_6e69d85a-362c-4ad7-8035-c52962dbbdca\"},\"stepDescription\":\"Obtain input from a Person or Group\"}";
        String generatedTitle = stepTitleGenerateTest(step, conversationStep, options, llmService);

        Assertions.assertNotNull(generatedTitle);
        System.out.println("Person make a request generated title: " + generatedTitle);
    }

    @Test
    void AskAPersonTitleGeneratorTest() {
        String step = ConstantForTest.ASK_A_PERSON_WITH_PEOPLE;
        String conversationStep = ConstantForTest.CONVERSATION_STEP;
        String options = "{\"stepName\":\"Ask a Person\",\"roles\":{\"Krista Client User\":\"defnRole_22057420-5c40-421c-9f00-13b483b4159f\",\"Krista Developer\":\"defnRole_4aa21e01-9f6e-4a3b-b118-8ec8f2f31c3a\",\"env.active user\":\"com.krista.fields.entity.system.Account\",\"Krista Author\":\"defnRole_d81d9706-3228-4139-903b-7561c23a043a\",\"env.conversation initiator\":\"com.krista.fields.entity.system.Account\",\"Krista Admin\":\"defnRole_6e69d85a-362c-4ad7-8035-c52962dbbdca\"},\"stepDescription\":\"Obtain input from a Person or Group\",\"people\":{\"pulkit\":\"wsContact_46ae994e-1409-4dd9-81f8-2e1c38ce7c08\"}}";
        String generatedTitle = stepTitleGenerateTest(step, conversationStep, options, llmService);

        Assertions.assertNotNull(generatedTitle);
        System.out.println("Ask a person title generator generated title: " + generatedTitle);
    }

    @Test
    void AskASystemTitleGeneratorTest() {
        String step = ConstantForTest.ASK_A_SYSTEM;
        String conversationStep = ConstantForTest.CONVERSATION_STEP;
        String options = "{\"stepName\":\"Ask a System\",\"stepDescription\":\"Obtain input from a Person or Group\"}";
        String generatedTitle = stepTitleGenerateTest(step, conversationStep, options, llmService);

        Assertions.assertNotNull(generatedTitle);
        System.out.println("Ask a system title generator generated title: " + generatedTitle);
    }

    @Test
    void SystemTriggerTitleGeneratorTest() {
        String step = ConstantForTest.SYSTEM_TRIGGER;
        String conversationStep = ConstantForTest.CONVERSATION_STEP;
        String options = "{\"stepName\":\"System Trigger\",\"stepDescription\":\"Obtain input from a Person or Group\"}";
        String generatedTitle = stepTitleGenerateTest(step, conversationStep, options, llmService);

        Assertions.assertNotNull(generatedTitle);
        System.out.println("System trigger title generator generated title: " + generatedTitle);
    }

    @Test
    void ManageInfoTitleGeneratorTest() {
        String step = ConstantForTest.MANAGE_INFO2;
        String conversationStep = ConstantForTest.CONVERSATION_STEP;
        String options = "{\"stepName\":\"Manage Information\",\"stepDescription\":\"Obtain input from a Person or Group\"}";
        String generatedTitle = stepTitleGenerateTest(step, conversationStep, options, llmService);

        Assertions.assertNotNull(generatedTitle);
        System.out.println("Manage information title generator generated title: " + generatedTitle);
    }

    @Test
    void EndConversationTitleGeneratorTest() {
        String step = ConstantForTest.END_OF_CONVERSATION_MAIN;
        String conversationStep = ConstantForTest.CONVERSATION_STEP;
        String options = "{\"stepName\":\"End Conversation\",\"stepDescription\":\"Obtain input from a Person or Group\"}";
        String generatedTitle = stepTitleGenerateTest(step, conversationStep, options, llmService);

        Assertions.assertNotNull(generatedTitle);
        System.out.println("End conversation title generator generated title: " + generatedTitle);
    }

    @Test
    void CallAnotherConversationTitleGeneratorTest() {
        String step = ConstantForTest.CALL_ANOTHER_CONVERSATION;
        String conversationStep = ConstantForTest.CONVERSATION_STEP;
        String options = "{\"stepName\":\"Call Another Conversation\",\"stepDescription\":\"Obtain input from a Person or Group\"}";
        String generatedTitle = stepTitleGenerateTest(step, conversationStep, options, llmService);

        Assertions.assertNotNull(generatedTitle);
        System.out.println("Call another conversation title generator generated title: " + generatedTitle);
    }

    @Test
    void ResponseReceivedTitleGeneratorTest() {
        String step = ConstantForTest.RESPONSE_RECEIVED;
        String conversationStep = ConstantForTest.CONVERSATION_STEP;
        String options = "{\"stepName\":\"Response Received\",\"stepDescription\":\"Obtain input from a Person or Group\"}";
        String generatedTitle = stepTitleGenerateTest(step, conversationStep, options, llmService);

        Assertions.assertNotNull(generatedTitle);
        System.out.println("Response received title generator generated title: " + generatedTitle);
    }

    @Test
    void ResponseReceiveWithGenericEntitiesTitleGeneratorTest() {
        String step = ConstantForTest.RESPONSE_RECEIVED_GENERIC_ENTITIES;
        String conversationStep = ConstantForTest.CONVERSATION_STEP;
        String options = "{\"stepName\":\"Response Received\",\"stepDescription\":\"Obtain input from a Person or Group\"}";
        String generatedTitle = stepTitleGenerateTest(step, conversationStep, options, llmService);

        Assertions.assertNotNull(generatedTitle);
        System.out.println("Response received with generic entities title generator generated title: " + generatedTitle);
    }

    @Test
    void MakeADecisionWithConditionsTitleGeneratorTest() {
        String step = ConstantForTest.MAKE_A_DECISION_WITH_CONDITION;
        String conversationStep = ConstantForTest.CONVERSATION_STEP;
        String options = "{\"stepName\":\"Make a Decision with Conditions\",\"stepDescription\":\"Obtain input from a Person or Group\"}";
        String generatedTitle = stepTitleGenerateTest(step, conversationStep, options, llmService);
        Assertions.assertNotNull(generatedTitle);
        System.out.println("Make a decision with conditions title generator generated title: " + generatedTitle);
    }

    @Test
    void MakeADecisionWithSwitchCaseTitleGeneratorTest() {
        String step = ConstantForTest.MAKE_A_DECISION_WITH_SWITCH_CASE;
        String conversationStep = ConstantForTest.CONVERSATION_STEP;
        String options = "{\"stepName\":\"Make a Decision with Switch Case\",\"stepDescription\":\"Obtain input from a Person or Group\"}";
        String generatedTitle = stepTitleGenerateTest(step, conversationStep, options, llmService);
        Assertions.assertNotNull(generatedTitle);
        System.out.println("Make a decision with switch case title generator generated title: " + generatedTitle);
    }

    @Test
    void MakeADecisionWithDecisionTableTitleGeneratorTest() {
        String step = ConstantForTest.MAKE_A_DECISION_WITH_DECISION_TABLE;
        String conversationStep = ConstantForTest.CONVERSATION_STEP;
        String options = "{\"stepName\":\"Make a Decision with Decision Table\",\"stepDescription\":\"Obtain input from a Person or Group\"}";
        String generatedTitle = stepTitleGenerateTest(step, conversationStep, options, llmService);
        Assertions.assertNotNull(generatedTitle);
        System.out.println("Make a decision with decision table title generator generated title: " + generatedTitle);
    }

    @Test
    void MakeADecisionWithIfDataPresentTitleGeneratorTest() {
        String step = ConstantForTest.MAKE_A_DECISION_WITH_DATA_PRESENT;
        String conversationStep = ConstantForTest.CONVERSATION_STEP;
        String options = "{\"stepName\":\"Make a Decision with If Data Present\",\"stepDescription\":\"Obtain input from a Person or Group\"}";
        String generatedTitle = stepTitleGenerateTest(step, conversationStep, options, llmService);
        Assertions.assertNotNull(generatedTitle);
        System.out.println("Make a decision with if data present title generator generated title: " + generatedTitle);
    }

    @Test
    void RepeatStepsInLoopTitleGeneratorTest() {
        String step = ConstantForTest.REPEAT_LOOP_COLLECTION;
        String conversationStep = ConstantForTest.CONVERSATION_STEP;
        String options = "{\"stepName\":\"Repeat Steps in Loop\",\"stepDescription\":\"Obtain input from a Person or Group\"}";
        String generatedTitle = stepTitleGenerateTest(step, conversationStep, options, llmService);
        Assertions.assertNotNull(generatedTitle);
        System.out.println("Repeat steps in loop title generator generated title: " + generatedTitle);
    }

    @Test
    void RepeatStepsInLoopConditionTitleGeneratorTest() {
        String step = ConstantForTest.REPEAT_LOOP_CONDITION;
        String conversationStep = ConstantForTest.CONVERSATION_STEP;
        String options = "{\"stepName\":\"Repeat Steps in Loop\",\"stepDescription\":\"Obtain input from a Person or Group\"}";
        String generatedTitle = stepTitleGenerateTest(step, conversationStep, options, llmService);
        Assertions.assertNotNull(generatedTitle);
        System.out.println("Repeat steps in loop condition title generator generated title: " + generatedTitle);
    }

    @SuppressWarnings("unchecked")
    private String stepTitleGenerateTest(String stepJSON, String conversationStep, String options, LLMService llmService) {
        Gson gson = new GsonBuilder()
                .registerTypeAdapter(ConversationDefinition.class, new ConversationDefinitionDeserializer())
                .create();

        // get options
        Map<String, Object> optionsSettings = gson.fromJson(options, Map.class);

        ConversationStep step = gson.fromJson(stepJSON, ConversationStep.class);
        ConversationDefinition conversationDef = gson.fromJson(conversationStep, ConversationDefinition.class);

        BaseStepTitleGenerator titleGenerator =
                StepTitleGeneratorFactory.getStepTitleGenerator(step, conversationDef, optionsSettings, null, null);
        return titleGenerator.generateStepTitle();

    }

}
