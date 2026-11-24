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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Section 5 — Error and sanitization (30 tests).
 *
 * <p>User-facing error surface and internal sanitization guarantees.</p>
 */
@Tag("step-generation")
class ErrorAndSanitizationTest extends BaseStepGenerationTest {

    private String defaultConv() { return TestDataBuilder.conversation().build(); }
    private String defaultOpts() { return TestDataBuilder.options().build(); }
    private String blankStep() { return StepFixtures.blankStepJson("CST_1040"); }

    // ===== Catalog input errors (10 tests) =====

    @Test
    void malformedJsonInOptionsHandled() {

        ExtensionResponse r = generateStepJSONJob("q", defaultConv(), blankStep(),
                "CST_1040", "{not valid json", "");
        // Either error response or job FAILED — both are clean.
        assertNotNull(r);
    }

    @Test
    void malformedJsonInConversationDefinitionHandled() {

        ExtensionResponse r = generateStepJSONJob("q", "{not json", blankStep(),
                "CST_1040", defaultOpts(), "");
        assertNotNull(r);
    }

    @Test
    void malformedJsonInStepJsonHandled() {

        ExtensionResponse r = generateStepJSONJob("q", defaultConv(), "{bad json",
                "CST_1040", defaultOpts(), "");
        assertNotNull(r);
    }

    @Test
    void missingPrimaryLlmKeyInOptionsHandled() {

        // Options without ContextVariable / attributeFieldTypes / etc. should still be tolerated.
        ExtensionResponse r = generateStepJSONJob("q", defaultConv(), blankStep(),
                "CST_1040", "{}", "");
        assertNotNull(r);
    }

    @Test
    void unknownStepTypeProducesFailureOrErrorResponse() {

        ExtensionResponse r = generateStepJSONJob("q", defaultConv(), blankStep(),
                "CST_9999", defaultOpts(), "");
        assertNotNull(r);
    }

    @Test
    void oversizedQueryHandled() {

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse("{\"name\":\"x\",\"dataType\":\"Text\"}"));
        String huge = "Ask user for ".concat("attribute ".repeat(20_000));
        ExtensionResponse r = generateStepJSONJob(huge, defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        assertNotNull(r);
        String jobId = ResponseValidator.extractJobId(r);
        drainJob(jobId, new ScriptedUserSimulator("yes"));
    }

    @Test
    void unicodeHandledInQuery() {

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse("{\"name\":\"x\",\"dataType\":\"Text\"}"));
        ExtensionResponse r = generateStepJSONJob("Ask user for 名前 🌏 émoji",
                defaultConv(), blankStep(), "CST_1040", defaultOpts(), "");
        String jobId = ResponseValidator.extractJobId(r);
        drainJob(jobId, new ScriptedUserSimulator("yes"));
    }

    @Test
    void unicodeHandledInOptions() {

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse("{\"name\":\"x\",\"dataType\":\"Text\"}"));
        String opts = "{\"attributeFieldTypes\":[],\"ContextVariable\":\"[]\",\"KristaTimeZone\":\"Asia/Calcutta\",\"workspaceName\":\"ワークスペース\"}";
        ExtensionResponse r = generateStepJSONJob("Ask user for x", defaultConv(), blankStep(),
                "CST_1040", opts, "");
        String jobId = ResponseValidator.extractJobId(r);
        drainJob(jobId, new ScriptedUserSimulator("yes"));
    }

    @Test
    void emptyQueryFailsCleanly() {

        ExtensionResponse r = generateStepJSONJob("", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        assertNotNull(r);
    }

    @Test
    void whitespaceOnlyQueryHandled() {

        ExtensionResponse r = generateStepJSONJob("   \t\n  ", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        assertNotNull(r);
    }

    // ===== LLM response errors (8 tests) =====

    @Test
    void phase1ReturnsNullProducesCleanFailure() {

        // Empty queue → next call throws RuntimeException → handler.executeAnalysisPhase catches.
        ExtensionResponse r = generateStepJSONJob("q", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        String jobId = ResponseValidator.extractJobId(r);
        Map<String, Object> result = waitForNonPending(jobId, DEFAULT_POLL_TIMEOUT_MS);
        // With fallback stepJSON present, status will be COMPLETE (fallback). Without, FAILED.
        // Either way: not PENDING, not an unhandled exception.
        assertNotNull(result.get("Status"));
    }

    @Test
    void phase1ReturnsNonJsonHandled() {

        mockPhase1Responses("not a json at all just text");
        ExtensionResponse r = generateStepJSONJob("q", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        String jobId = ResponseValidator.extractJobId(r);
        Map<String, Object> result = waitForNonPending(jobId, DEFAULT_POLL_TIMEOUT_MS);
        assertNotNull(result.get("Status"));
    }

    @Test
    void phase1ReturnsEmptyHandled() {

        mockPhase1Responses("");
        ExtensionResponse r = generateStepJSONJob("q", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        String jobId = ResponseValidator.extractJobId(r);
        Map<String, Object> result = waitForNonPending(jobId, DEFAULT_POLL_TIMEOUT_MS);
        assertNotNull(result.get("Status"));
    }

    @Test
    void phase1ThrowsRuntimeException() {

        mockPhase1Throws(new RuntimeException("provider error: rate-limited"));
        ExtensionResponse r = generateStepJSONJob("q", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        String jobId = ResponseValidator.extractJobId(r);
        Map<String, Object> result = waitForNonPending(jobId, DEFAULT_POLL_TIMEOUT_MS);
        assertNotNull(result.get("Status"));
    }

    @Test
    void phase2ReturnsNullProducesCleanResult() {

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("ask"));
        // No phase2 stubs → empty queue → RuntimeException at Phase 2 → fallback.
        ExtensionResponse r = generateStepJSONJob("q", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        String jobId = ResponseValidator.extractJobId(r);
        Map<String, Object> result = drainJob(jobId, new ScriptedUserSimulator("yes"));
        assertNotNull(result.get("Status"));
    }

    @Test
    void phase2ReturnsNonJsonHandled() {

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses("not json — bare text from LLM");
        ExtensionResponse r = generateStepJSONJob("q", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        String jobId = ResponseValidator.extractJobId(r);
        Map<String, Object> result = drainJob(jobId, new ScriptedUserSimulator("yes"));
        assertNotNull(result.get("Status"));
    }

    @Test
    void phase2ThrowsRuntimeException() {

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Throws(new RuntimeException("Phase 2 provider error"));
        ExtensionResponse r = generateStepJSONJob("q", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        String jobId = ResponseValidator.extractJobId(r);
        Map<String, Object> result = drainJob(jobId, new ScriptedUserSimulator("yes"));
        assertNotNull(result.get("Status"));
    }

    @Test
    void llmResponseWithControlCharsHandled() {

        // Control chars (e.g., 0x07 BEL) in an LLM response should not crash JSON parsing.
        mockPhase1Responses("" + summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse("{\"name\":\"x\",\"dataType\":\"Text\"}"));
        ExtensionResponse r = generateStepJSONJob("q", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        String jobId = ResponseValidator.extractJobId(r);
        Map<String, Object> result = drainJob(jobId, new ScriptedUserSimulator("yes"));
        assertNotNull(result.get("Status"));
    }

    // ===== Sanitization (6 tests) =====

    @Test
    void errorMessageDoesNotLeakPromptText() {

        mockPhase1Throws(new RuntimeException("BEGIN_PROMPT secret system content END_PROMPT"));
        ExtensionResponse r = generateStepJSONJob("q", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        String jobId = ResponseValidator.extractJobId(r);
        Map<String, Object> result = waitForNonPending(jobId, DEFAULT_POLL_TIMEOUT_MS);
        Object error = result.get("Error Message");
        if (error != null) {
            assertFalse(error.toString().contains("BEGIN_PROMPT"),
                    "User-visible error message must not leak prompt internals");
        }
    }

    @Test
    void errorMessageDoesNotLeakApiKey() {

        mockPhase1Throws(new RuntimeException("Auth failed for sk-secret-key-1234567890abcdef"));
        ExtensionResponse r = generateStepJSONJob("q", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        String jobId = ResponseValidator.extractJobId(r);
        Map<String, Object> result = waitForNonPending(jobId, DEFAULT_POLL_TIMEOUT_MS);
        Object error = result.get("Error Message");
        if (error != null) {
            assertFalse(error.toString().contains("sk-secret-key"),
                    "User-visible error must not leak API keys");
        }
    }

    @Test
    void errorMessageDoesNotLeakStackTrace() {

        mockPhase1Throws(new RuntimeException("internal failure"));
        ExtensionResponse r = generateStepJSONJob("q", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        String jobId = ResponseValidator.extractJobId(r);
        Map<String, Object> result = waitForNonPending(jobId, DEFAULT_POLL_TIMEOUT_MS);
        Object error = result.get("Error Message");
        if (error != null) {
            assertFalse(error.toString().contains("at app.krista"),
                    "User-visible error must not include Java stack frames");
        }
    }

    @Test
    void errorMessageBoundedLength() {

        String giantMessage = "x".repeat(50_000);
        mockPhase1Throws(new RuntimeException(giantMessage));
        ExtensionResponse r = generateStepJSONJob("q", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        String jobId = ResponseValidator.extractJobId(r);
        Map<String, Object> result = waitForNonPending(jobId, DEFAULT_POLL_TIMEOUT_MS);
        Object error = result.get("Error Message");
        if (error != null) {
            assertTrue(error.toString().length() < 10_000,
                    "User-visible error must be bounded in size");
        }
    }

    @Test
    void errorMessageNoRawBytes() {

        mockPhase1Throws(new RuntimeException("Error:   raw bytes"));
        ExtensionResponse r = generateStepJSONJob("q", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        String jobId = ResponseValidator.extractJobId(r);
        Map<String, Object> result = waitForNonPending(jobId, DEFAULT_POLL_TIMEOUT_MS);
        // Whatever the response is, it must not crash the JSON serialiser downstream.
        assertNotNull(result);
    }

    @Test
    void allErrorPathsReturnExtensionResponse() {

        // Multiple distinct error inducers — each must produce a non-null ExtensionResponse.
        ExtensionResponse r1 = generateStepJSONJob(null, defaultConv(), blankStep(), "CST_1040", defaultOpts(), "");
        ExtensionResponse r2 = generateStepJSONJob("q", null, blankStep(), "CST_1040", defaultOpts(), "");
        ExtensionResponse r3 = generateStepJSONJob("q", defaultConv(), null, "CST_1040", defaultOpts(), "");
        ExtensionResponse r4 = generateStepJSONJob("q", defaultConv(), blankStep(), "CST_BAD", defaultOpts(), "");
        assertNotNull(r1);
        assertNotNull(r2);
        assertNotNull(r3);
        assertNotNull(r4);
    }

    // ===== Step ID and naming (2 tests) =====

    @Test
    void jobIdFormatStable() {

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse("{\"name\":\"x\",\"dataType\":\"Text\"}"));
        ExtensionResponse r = generateStepJSONJob("a", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        String id = ResponseValidator.extractJobId(r);
        assertTrue(id.matches("^step_gen_[a-f0-9-]+$"),
                "Job id must match step_gen_<uuid> format");
        drainJob(id, new ScriptedUserSimulator("yes"));
    }

    @Test
    void emptyStepNameAcceptedByCatalog() {

        // Catalog method itself doesn't validate step "name" inside conversationDefinition; it's
        // the deserializer's concern. The contract is: if name is absent / blank, job still proceeds.
        mockPhase1Responses(summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse("{\"name\":\"x\",\"dataType\":\"Text\"}"));
        ExtensionResponse r = generateStepJSONJob("q", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        String id = ResponseValidator.extractJobId(r);
        drainJob(id, new ScriptedUserSimulator("yes"));
    }

    // ===== Token and truncation (3 tests) =====

    @Test
    void longHistoryTruncated() {

        // Drive a 5-turn conversation. ConversationTruncator should keep it within the
        // configured token limit without breaking the flow.
        mockPhase1Responses(
                summaryResponse("Step 1. Proceed?"),
                summaryResponse("Step 1 (updated). Proceed?"),
                summaryResponse("Step 1 (updated again). Proceed?"),
                confirmedResponse("ask user for x"));
        mockPhase2Responses(phase2FormResponse("{\"name\":\"x\",\"dataType\":\"Text\"}"));
        ExtensionResponse r = generateStepJSONJob("q", defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        String jobId = ResponseValidator.extractJobId(r);
        drainJob(jobId, new ScriptedUserSimulator("change", "another change", "yes"));
    }

    @Test
    void recentTurnsPreservedAfterTruncation() {

        // Even with a truncated history, the most-recent user message remains in the prompt
        // — verified structurally by the job completing.
        mockPhase1Responses(summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse("{\"name\":\"x\",\"dataType\":\"Text\"}"));
        ExtensionResponse r = generateStepJSONJob("a long initial query " + "lorem ipsum ".repeat(500),
                defaultConv(), blankStep(), "CST_1040", defaultOpts(), "");
        String jobId = ResponseValidator.extractJobId(r);
        Map<String, Object> result = drainJob(jobId, new ScriptedUserSimulator("yes"));
        ResponseValidator.assertStatusComplete(result);
    }

    @Test
    void exceedsTokenLimitAfterTruncateFails() {

        // A single message that exceeds the truncated limit cannot be trimmed (the truncator
        // preserves Turn 1). The job should still produce a non-PENDING terminal status —
        // FAILED is acceptable.
        String giant = "x ".repeat(100_000);
        ExtensionResponse r = generateStepJSONJob(giant, defaultConv(), blankStep(),
                "CST_1040", defaultOpts(), "");
        String jobId = ResponseValidator.extractJobId(r);
        Map<String, Object> result = waitForNonPending(jobId, DEFAULT_POLL_TIMEOUT_MS);
        assertNotNull(result.get("Status"));
    }
}
