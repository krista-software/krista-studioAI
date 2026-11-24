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

package app.krista.extensions.ai.studio_ai.stepGeneration.suite.unit;

import app.krista.extension.executor.ExtensionResponse;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.BaseStepGenerationTest;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.ResponseValidator;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.TestDataBuilder;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.fixtures.StepFixtures;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.simulator.ScriptedUserSimulator;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Section 10 — Cross-step references (10 tests).
 *
 * <p>Variable references that resolve from a prior step in the conversation.</p>
 */
@Tag("step-generation")
class CrossStepReferenceTest extends BaseStepGenerationTest {

    private String emptyConv() { return TestDataBuilder.conversation().build(); }
    private String defaultOpts() { return TestDataBuilder.options().build(); }

    @Test
    void askAPersonDefaultReferencesPriorVar() {

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("ask user for FollowUp"));
        mockPhase2Responses(phase2FormResponse(
                "{\"name\":\"FollowUp\",\"dataType\":\"Text\",\"isRequired\":true,\"defaultValue\":\"current.priorAnswer\",\"defaultValueType\":\"CONTEXT_VARIABLE\"}"));
        ExtensionResponse r = generateStepJSONJob("Ask user for FollowUp with default current.priorAnswer",
                emptyConv(), StepFixtures.blankStepJson("CST_1040"), "CST_1040", defaultOpts(), "");
        Map<String, Object> result = drainJob(ResponseValidator.extractJobId(r), new ScriptedUserSimulator("yes"));
        String generated = ResponseValidator.extractGeneratedResult(result);
        assertTrue(generated.contains("priorAnswer"));
    }

    @Test
    void decisionComparesPriorVar() {

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("if current.priorAnswer > 0 then A else B"));
        mockPhase2Responses(
                "{\"condition\":\"current.priorAnswer > 0\",\"title\":\"Make a decision based on priorAnswer\"}",
                "{\"condition\":\"current.priorAnswer > 0\",\"title\":\"Make a decision based on priorAnswer\"}",
                "{\"condition\":\"current.priorAnswer > 0\",\"title\":\"Make a decision based on priorAnswer\"}",
                "{\"condition\":\"current.priorAnswer > 0\",\"title\":\"Make a decision based on priorAnswer\"}",
                "{\"condition\":\"current.priorAnswer > 0\",\"title\":\"Make a decision based on priorAnswer\"}");
        ExtensionResponse r = generateStepJSONJob("If current.priorAnswer > 0 then A else B",
                emptyConv(), StepFixtures.blankStepJson("CST_1070"), "CST_1070", defaultOpts(), "");
        drainJob(ResponseValidator.extractJobId(r), new ScriptedUserSimulator("yes"));
    }

    @Test
    void askASystemFilterByPriorVar() {

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("search Order by customerId=current.priorAnswer"));
        mockPhase2Responses("{\"operationType\":\"entitySearch\",\"entityName\":\"Order\","
                + "\"filters\":[{\"field\":\"customerId\",\"operator\":\"equals\",\"value\":\"current.priorAnswer\",\"valueType\":\"Variable\"}],"
                + "\"orderBy\":[],\"maxNumberOfResults\":50,\"title\":\"Search Orders\"}");
        ExtensionResponse r = generateStepJSONJob("Search Order by customerId equals current.priorAnswer",
                emptyConv(), StepFixtures.blankStepJson("CST_1050"), "CST_1050",
                TestDataBuilder.options().withEntityNamed("Order").build(), "");
        drainJob(ResponseValidator.extractJobId(r), new ScriptedUserSimulator("yes"));
    }

    @Test
    void loopIteratesPriorList() {

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("iterate current.priorList"));
        String stub = "{\"listVariable\":\"current.priorList\",\"title\":\"Iterate priorList\"}";
        mockPhase2Responses(stub, stub, stub, stub, stub);
        ExtensionResponse r = generateStepJSONJob("Iterate over current.priorList",
                emptyConv(), StepFixtures.blankStepJson("CST_1100"), "CST_1100", defaultOpts(), "");
        drainJob(ResponseValidator.extractJobId(r), new ScriptedUserSimulator("yes"));
    }

    @Test
    void callAnotherConvMapsPriorVar() {

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("call Conv with input=current.priorVar"));
        String stub = "{\"conversationName\":\"Conv\",\"channelName\":\"T\",\"channelId\":\"id\","
                + "\"beginASeparateConversation\":false,\"skipStepIfValuesAvailable\":false,"
                + "\"inputVariableMapping\":{\"x\":{\"value\":\"current.priorVar\",\"valueType\":\"CONTEXT_VARIABLE\"}},"
                + "\"outputVariableMapping\":{},\"title\":\"Call Conv\"}";
        mockPhase2Responses(stub, stub, stub);
        ExtensionResponse r = generateStepJSONJob("Call Conv with input current.priorVar",
                emptyConv(), StepFixtures.blankStepJson("CST_1075"), "CST_1075", defaultOpts(), "");
        drainJob(ResponseValidator.extractJobId(r), new ScriptedUserSimulator("yes"));
    }

    @Test
    void informAPersonTemplateUsesPriorVar() {

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("inform user with current.priorMsg"));
        mockPhase2Responses("{\"variables\":[],\"message\":\"Message: <<krista variable>>current.priorMsg<</krista variable>>\","
                + "\"roles\":[],\"title\":\"Inform User\"}");
        ExtensionResponse r = generateStepJSONJob("Inform user about current.priorMsg",
                emptyConv(), StepFixtures.blankStepJson("CST_1030"), "CST_1030", defaultOpts(), "");
        drainJob(ResponseValidator.extractJobId(r), new ScriptedUserSimulator("yes"));
    }

    @Test
    void idFormatCompliantInStepJson() {

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse("{\"name\":\"x\",\"dataType\":\"Text\"}"));
        ExtensionResponse r = generateStepJSONJob("q", emptyConv(),
                StepFixtures.blankStepJson("CST_1040"), "CST_1040", defaultOpts(), "");
        Map<String, Object> result = drainJob(ResponseValidator.extractJobId(r), new ScriptedUserSimulator("yes"));
        String generated = ResponseValidator.extractGeneratedResult(result);
        assertTrue(generated.contains("\"id\":\"CS_") || generated.contains("\"id\" : \"CS_"),
                "Step id must follow CS_<uuid> format");
    }

    @Test
    void fieldPathCorrectnessForSubfields() {

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("inform with customer.name"));
        mockPhase2Responses("{\"variables\":[],\"message\":\"<<krista variable>>customer.name<</krista variable>>\","
                + "\"roles\":[],\"title\":\"Show Customer Name\"}");
        ExtensionResponse r = generateStepJSONJob("Show customer name",
                emptyConv(), StepFixtures.blankStepJson("CST_1030"), "CST_1030", defaultOpts(), "");
        Map<String, Object> result = drainJob(ResponseValidator.extractJobId(r), new ScriptedUserSimulator("yes"));
        String generated = ResponseValidator.extractGeneratedResult(result);
        assertTrue(generated.contains("customer.name"), "Subfield reference must use dotted path");
    }

    @Test
    void variableNameMatchesContextCase() {

        // The variable referenced in Phase 2 stub stays case-exact in the generated step JSON.
        mockPhase1Responses(summaryResponse("F"), confirmedResponse("ask user for X with default current.PriorAnswer"));
        mockPhase2Responses(phase2FormResponse(
                "{\"name\":\"X\",\"dataType\":\"Text\",\"isRequired\":true,\"defaultValue\":\"current.PriorAnswer\",\"defaultValueType\":\"CONTEXT_VARIABLE\"}"));
        ExtensionResponse r = generateStepJSONJob("Ask X with default current.PriorAnswer",
                emptyConv(), StepFixtures.blankStepJson("CST_1040"), "CST_1040", defaultOpts(), "");
        Map<String, Object> result = drainJob(ResponseValidator.extractJobId(r), new ScriptedUserSimulator("yes"));
        String generated = ResponseValidator.extractGeneratedResult(result);
        assertTrue(generated.contains("PriorAnswer"), "Variable name must preserve case from context");
    }

    @Test
    void badReferenceCorrectableViaFollowUp() {

        // First Phase 1 asks because variable doesn't exist; user clarifies; SUMMARY emitted.
        mockPhase1Responses(
                userQuestionResponse("current.nonExistent not in context — supply a value?"),
                summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse("{\"name\":\"x\",\"dataType\":\"Text\"}"));
        ExtensionResponse r = generateStepJSONJob("Ask user for x with default current.nonExistent",
                emptyConv(), StepFixtures.blankStepJson("CST_1040"), "CST_1040", defaultOpts(), "");
        drainJob(ResponseValidator.extractJobId(r), new ScriptedUserSimulator("use empty", "yes"));
    }
}
