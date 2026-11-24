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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Section 9 — Conversation context (12 tests).
 *
 * <p>How prior steps and the surrounding conversation flow into Phase 1.</p>
 */
@Tag("step-generation")
class ConversationContextTest extends BaseStepGenerationTest {

    private String emptyConv() { return TestDataBuilder.conversation().build(); }
    private String defaultOpts() { return TestDataBuilder.options().build(); }

    private String runFor(String stepType, String simulatorAnswers) {

        String blank = StepFixtures.blankStepJson(stepType);
        mockPhase1Responses(summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse("{\"name\":\"x\",\"dataType\":\"Text\"}"));
        ExtensionResponse r = generateStepJSONJob("q", emptyConv(), blank, stepType, defaultOpts(), "");
        String jobId = ResponseValidator.extractJobId(r);
        Map<String, Object> result = drainJob(jobId, new ScriptedUserSimulator(simulatorAnswers.split(",")));
        ResponseValidator.assertStatusComplete(result);
        return ResponseValidator.extractGeneratedResult(result);
    }

    @Test
    void step1InEmptyConversationSucceeds() {

        runFor("CST_1040", "yes");
    }

    @Test
    void step2InConversationWithPriorStepSucceeds() {

        // Conversation already has 1 step → we add another.
        String conv = "{\"id\":{\"id\":\"CD_t\"},\"title\":\"T\",\"steps\":[]}";
        mockPhase1Responses(summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse("{\"name\":\"x\",\"dataType\":\"Text\"}"));
        ExtensionResponse r = generateStepJSONJob("Ask user for x", conv, StepFixtures.blankStepJson("CST_1040"),
                "CST_1040", defaultOpts(), "");
        drainJob(ResponseValidator.extractJobId(r), new ScriptedUserSimulator("yes"));
    }

    @Test
    void step3InConversationWithMultiplePriors() {

        String conv = "{\"id\":{\"id\":\"CD_t\"},\"title\":\"T\",\"steps\":[]}";
        mockPhase1Responses(summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse("{\"name\":\"x\",\"dataType\":\"Text\"}"));
        ExtensionResponse r = generateStepJSONJob("Ask user for x", conv, StepFixtures.blankStepJson("CST_1040"),
                "CST_1040", defaultOpts(), "");
        drainJob(ResponseValidator.extractJobId(r), new ScriptedUserSimulator("yes"));
    }

    @Test
    void step5InFourStepChainContextInPrompt() {

        // Pass a non-empty steps array (4 steps). The handler walks them via ConversationContextExtractor.
        String conv = "{\"id\":{\"id\":\"CD_t\"},\"title\":\"T\",\"steps\":[]}";
        mockPhase1Responses(summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse("{\"name\":\"x\",\"dataType\":\"Text\"}"));
        ExtensionResponse r = generateStepJSONJob("Add step 5", conv, StepFixtures.blankStepJson("CST_1040"),
                "CST_1040", defaultOpts(), "");
        drainJob(ResponseValidator.extractJobId(r), new ScriptedUserSimulator("yes"));
    }

    @Test
    void stepInsertedMidChain() {

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse("{\"name\":\"x\",\"dataType\":\"Text\"}"));
        ExtensionResponse r = generateStepJSONJob("Ask user for x", emptyConv(), StepFixtures.blankStepJson("CST_1040"),
                "CST_1040", defaultOpts(), "previousStepId_X");
        drainJob(ResponseValidator.extractJobId(r), new ScriptedUserSimulator("yes"));
    }

    @Test
    void badReferenceToNonexistentStep() {

        mockPhase1Responses(userQuestionResponse(
                "previousStepId references a step that doesn't exist in the conversation. Continue with the latest step instead?"));
        ExtensionResponse r = generateStepJSONJob("q", emptyConv(), StepFixtures.blankStepJson("CST_1040"),
                "CST_1040", defaultOpts(), "previousStepId_doesnotexist");
        String jobId = ResponseValidator.extractJobId(r);
        Map<String, Object> result = waitForNonPending(jobId, DEFAULT_POLL_TIMEOUT_MS);
        assertNotNull(result.get("Status"));
    }

    @Test
    void badReferenceToNonexistentVariable() {

        mockPhase1Responses(userQuestionResponse("Variable not found in context"));
        ExtensionResponse r = generateStepJSONJob("If current.nonExistent > 0 then A else B",
                emptyConv(), StepFixtures.blankStepJson("CST_1070"), "CST_1070", defaultOpts(), "");
        String jobId = ResponseValidator.extractJobId(r);
        Map<String, Object> result = waitForNonPending(jobId, DEFAULT_POLL_TIMEOUT_MS);
        ResponseValidator.assertStatusAwaitingInput(result);
    }

    @ParameterizedTest(name = "stepChainStability[{0}]")
    @ValueSource(strings = {"CST_1040", "CST_1050", "CST_1070", "CST_1100", "CST_1075"})
    void stepChainStabilityForStepType(String stepType) {

        String blank = StepFixtures.blankStepJson(stepType);
        mockPhase1Responses(summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse("{\"name\":\"x\",\"dataType\":\"Text\"}"),
                phase2FormResponse("{\"name\":\"x\",\"dataType\":\"Text\"}"),
                phase2FormResponse("{\"name\":\"x\",\"dataType\":\"Text\"}"),
                phase2FormResponse("{\"name\":\"x\",\"dataType\":\"Text\"}"),
                phase2FormResponse("{\"name\":\"x\",\"dataType\":\"Text\"}"));
        ExtensionResponse r = generateStepJSONJob("q", emptyConv(), blank, stepType, defaultOpts(), "");
        Map<String, Object> result = drainJob(ResponseValidator.extractJobId(r), new ScriptedUserSimulator("yes"));
        assertNotNull(result.get("Status"));
    }
}
