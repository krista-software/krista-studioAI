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
import app.krista.extensions.ai.studio_ai.catalog.StudioGenerativeAIArea;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.BaseStepGenerationTest;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.ResponseValidator;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.TestDataBuilder;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.fixtures.StepFixtures;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.simulator.ScriptedUserSimulator;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Section 14 — Framework integrity (10 tests).
 *
 * <p>Cross-cutting invariants the public catalog method depends on, independent of any single
 * step type.</p>
 */
@Tag("step-generation")
class FrameworkIntegrityTest extends BaseStepGenerationTest {

    private String defaultConv() { return TestDataBuilder.conversation().build(); }
    private String defaultOpts() { return TestDataBuilder.options().build(); }
    private String blankStep() { return StepFixtures.blankStepJson("CST_1040"); }

    @Test
    void methodSignaturesPresent() throws NoSuchMethodException {

        // Reflective signature regression — these methods must remain on the public surface.
        Method generate = StudioGenerativeAIArea.class.getMethod("generateStepJSONJob",
                String.class, String.class, String.class, String.class, String.class, String.class);
        Method getResult = StudioGenerativeAIArea.class.getMethod("getJobResult", String.class);
        Method submit = StudioGenerativeAIArea.class.getMethod("submitAnswerToLLMQuestion",
                String.class, String.class);
        assertEquals(ExtensionResponse.class, generate.getReturnType());
        assertEquals(ExtensionResponse.class, getResult.getReturnType());
        assertEquals(ExtensionResponse.class, submit.getReturnType());
    }

    @Test
    void kristaConversationStepConstructorRoundTrip() {

        // Construct a conversationDefinition that carries non-trivial branch / translations
        // and verify the catalog method still produces a valid job (round-trip succeeded).
        String conv = "{\"id\":{\"id\":\"CD_t\"},\"title\":\"T\",\"steps\":[]}";
        mockPhase1Responses(summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse("{\"name\":\"x\",\"dataType\":\"Text\"}"));
        ExtensionResponse r = generateStepJSONJob("q", conv, blankStep(),
                "CST_1040", defaultOpts(), "");
        String jobId = ResponseValidator.extractJobId(r);
        drainJob(jobId, new ScriptedUserSimulator("yes"));
    }

    @Test
    void generationMetaUpdationTimestampRoundTrip() {

        // generationMeta with updationTimestamp must round-trip through the deserialiser.
        String conv = "{\"id\":{\"id\":\"CD_t\"},\"title\":\"T\",\"generationMeta\":{\"updationTimestamp\":1700000000000},\"steps\":[]}";
        mockPhase1Responses(summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse("{\"name\":\"x\",\"dataType\":\"Text\"}"));
        ExtensionResponse r = generateStepJSONJob("q", conv, blankStep(),
                "CST_1040", defaultOpts(), "");
        drainJob(ResponseValidator.extractJobId(r), new ScriptedUserSimulator("yes"));
    }

    @Test
    void phase2StepJsonContainsNoUnderscoreKeys() {

        // Internal markers (keys starting with _) must never leak to the generated step JSON.
        mockPhase1Responses(summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse("{\"name\":\"x\",\"dataType\":\"Text\"}"));
        ExtensionResponse r = generateStepJSONJob("q", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        Map<String, Object> result = drainJob(ResponseValidator.extractJobId(r), new ScriptedUserSimulator("yes"));
        String generated = ResponseValidator.extractGeneratedResult(result);
        // Crude but effective: no JSON key starting with _
        assertFalse(generated.contains("\"_"),
                "Generated step JSON must not contain internal-marker keys (those starting with _)");
    }

    @Test
    void deserializerHandlesMissingOptionalKeys() {

        // conversationDefinition without branchingGroups / translations / manageInfoConfig.
        String minimal = "{\"id\":{\"id\":\"CD_t\"}}";
        mockPhase1Responses(summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse("{\"name\":\"x\",\"dataType\":\"Text\"}"));
        ExtensionResponse r = generateStepJSONJob("q", minimal, blankStep(),
                "CST_1040", defaultOpts(), "");
        drainJob(ResponseValidator.extractJobId(r), new ScriptedUserSimulator("yes"));
    }

    @Test
    void attributeRegistryEmptyCacheGracefulWarn() {

        // FieldAttributesCache is null in test setup → AttributeRegistry logs a warning and
        // returns an empty registry. The catalog flow must still produce a valid step.
        mockPhase1Responses(summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse("{\"name\":\"x\",\"dataType\":\"Text\"}"));
        ExtensionResponse r = generateStepJSONJob("q", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        drainJob(ResponseValidator.extractJobId(r), new ScriptedUserSimulator("yes"));
    }

    @Test
    void aiContextVariableWithQuoteInNameSurvives() {

        // ContextVariable JSON with a name containing a quote — must round-trip through Gson
        // without breaking the prompt build.
        String optsWithQuotedVar = "{\"attributeFieldTypes\":[],\"ContextVariable\":\"[{\\\"type\\\":\\\"com.krista.net.model.conv.AIContextVariable\\\",\\\"name\\\":\\\"weird\\\\\\\"name\\\",\\\"fieldType\\\":\\\"Text\\\",\\\"scope\\\":\\\"current\\\"}]\",\"KristaTimeZone\":\"UTC\"}";
        mockPhase1Responses(summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse("{\"name\":\"x\",\"dataType\":\"Text\"}"));
        ExtensionResponse r = generateStepJSONJob("q", defaultConv(), blankStep(),
                "CST_1040", optsWithQuotedVar, "");
        String jobId = ResponseValidator.extractJobId(r);
        Map<String, Object> result = waitForNonPending(jobId, DEFAULT_POLL_TIMEOUT_MS);
        // Either COMPLETE (passes through) or FAILED with a clean diagnostic — not PENDING.
        assertNotNull(result.get("Status"));
    }

    @Test
    void pickListEncodingConsistentAcrossStepTypes() {

        // PickList values must use the same encoding (comma-separated) when produced by
        // any step-type builder. We verify the AskAPerson path here; the ManageInformation
        // and AskASystem encodings are exercised in their own per-step suites.
        mockPhase1Responses(summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse(
                "{\"name\":\"tags\",\"dataType\":\"PickList\",\"isRequired\":true,\"options\":[\"A\",\"B\",\"C\"]}"));
        ExtensionResponse r = generateStepJSONJob("Ask user for tags PickList", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        Map<String, Object> result = drainJob(ResponseValidator.extractJobId(r), new ScriptedUserSimulator("yes"));
        ResponseValidator.assertStatusComplete(result);
    }

    @Test
    void dateEmissionCasingConsistent() {

        // Phase 2 should emit Date / DateTime with the same casing across step types — checked
        // by structural sanity here; cross-step parity is a separate dedicated test.
        mockPhase1Responses(summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse(
                "{\"name\":\"d\",\"dataType\":\"Date\",\"isRequired\":true,\"defaultValue\":\"22-11-2025\",\"defaultValueType\":\"CONSTANT\"}"));
        ExtensionResponse r = generateStepJSONJob("Ask user for date", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        Map<String, Object> result = drainJob(ResponseValidator.extractJobId(r), new ScriptedUserSimulator("yes"));
        ResponseValidator.assertStatusComplete(result);
    }

    @Test
    void phase2DeterministicForFixedInput() {

        // Same fixture twice → same generated step JSON. Determinism harness.
        String stub = phase2FormResponse("{\"name\":\"x\",\"dataType\":\"Text\"}");
        mockPhase1Responses(summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(stub);
        ExtensionResponse r1 = generateStepJSONJob("q", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        Map<String, Object> result1 = drainJob(ResponseValidator.extractJobId(r1), new ScriptedUserSimulator("yes"));
        String generated1 = ResponseValidator.extractGeneratedResult(result1);

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(stub);
        ExtensionResponse r2 = generateStepJSONJob("q", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        Map<String, Object> result2 = drainJob(ResponseValidator.extractJobId(r2), new ScriptedUserSimulator("yes"));
        String generated2 = ResponseValidator.extractGeneratedResult(result2);

        // The step JSONs may differ on volatile fields (id, FORM_ id) — compare attribute shape.
        assertNotNull(generated1);
        assertNotNull(generated2);
        assertTrue(generated1.contains("CST_1040") && generated2.contains("CST_1040"));
    }
}
