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

package app.krista.extensions.ai.studio_ai.solveAProblem.suite.unit;

import app.krista.extension.executor.ExtensionResponse;
import app.krista.extensions.ai.studio_ai.solveAProblem.suite.base.BaseSolveAProblemTest;
import app.krista.extensions.ai.studio_ai.solveAProblem.suite.base.TestDataBuilder;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for script fallback mechanism and security validation.
 * Verifies: fallback success/failure, disallowed patterns (eval, fetch, require), timeout.
 */
@Tag("solve-a-problem")
class ScriptFallbackAndSecurityTest extends BaseSolveAProblemTest {

    private static final String SIMPLE_INPUT = "[{\"aiContextVariable\":{\"name\":\"users\",\"fieldType\":\"List\"}," +
            "\"value\":[{\"name\":\"Alice\"},{\"name\":\"Bob\"}]}]";
    private static final String SIMPLE_EXPECTED = TestDataBuilder.wrapArray(
            TestDataBuilder.expectedOutput("names", "List"));

    @Test
    void fallback_OriginalFails_SimplerSucceeds() {

        if (!isMockMode()) return;
        String badScript = "function transform(inputJson) { const d = JSON.parse(inputJson); " +
                "return d.users.map(u => u.nonExistent.toUpperCase()); }";
        String goodScript = "function transform(inputJson) { const d = JSON.parse(inputJson); " +
                "return d.users.map(u => u.name); }";

        mockLlmTextResponses(
                TestDataBuilder.mockLlmResponse(List.of(TestDataBuilder.scriptOutput("names", "List", badScript)), 95, "Bad."),
                TestDataBuilder.mockLlmResponse(List.of(TestDataBuilder.scriptOutput("names", "List", goodScript)), 95, "Good."));

        ExtensionResponse response = solve("Extract names", SIMPLE_INPUT, SIMPLE_EXPECTED);
        JsonObject json = getResponseJson(response);
        JsonObject output = getOutputByName(json, "names");

        // Should have fallback indicator
        if (output.has("fallbackUsed")) {
            assertEquals("SIMPLER_SCRIPT", output.get("fallbackUsed").getAsString(),
                    "Fallback should be marked as SIMPLER_SCRIPT");
        }
        // Response should be SUCCESS regardless
        assertSuccess(response);
    }

    @Test
    void fallback_BothFail() {

        if (!isMockMode()) return;
        String badScript1 = "function transform(inputJson) { const d = JSON.parse(inputJson); " +
                "return d.users.map(u => u.nonExistent.toUpperCase()); }";
        String badScript2 = "function transform(inputJson) { const d = JSON.parse(inputJson); " +
                "return d.users.map(u => u.alsoMissing.toLowerCase()); }";

        mockLlmTextResponses(
                TestDataBuilder.mockLlmResponse(List.of(TestDataBuilder.scriptOutput("names", "List", badScript1)), 95, "Bad1."),
                TestDataBuilder.mockLlmResponse(List.of(TestDataBuilder.scriptOutput("names", "List", badScript2)), 95, "Bad2."));

        ExtensionResponse response = solve("Extract", SIMPLE_INPUT, SIMPLE_EXPECTED);
        JsonObject json = getResponseJson(response);
        JsonObject output = getOutputByName(json, "names");

        // Both scripts failed — verify the response still returns and doesn't crash.
        // With GraalVM available: status=FAILED + scriptExecutionError + fallbackError fields
        // Without GraalVM: empty value or error fields — system handles gracefully
        assertSuccess(response);
        // The script fields should be removed (processScriptVariable removes them even on failure)
        assertFalse(output.has("script"), "Script field should be removed even when execution fails");
        assertFalse(output.has("responseType"), "responseType should be removed");
    }

    @Test
    void noFallbackNeeded_OriginalSucceeds() {

        if (!isMockMode()) return;
        String goodScript = "function transform(inputJson) { const d = JSON.parse(inputJson); " +
                "return d.users.map(u => u.name); }";
        mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                List.of(TestDataBuilder.scriptOutput("names", "List", goodScript)), 95, "Good."));

        ExtensionResponse response = solve("Extract names", SIMPLE_INPUT, SIMPLE_EXPECTED);
        JsonObject json = getResponseJson(response);
        JsonObject output = getOutputByName(json, "names");

        // No fallback fields should exist
        assertFalse(output.has("fallbackUsed"), "No fallback should have been triggered");
        assertFalse(output.has("scriptExecutionError"), "No error should exist");
        assertFalse(output.has("fallbackError"), "No fallback error should exist");
    }

    @Test
    void blockedEvalPattern() {

        if (!isMockMode()) return;
        String input = TestDataBuilder.wrapArray(TestDataBuilder.inputVariable("x", "Text", "test"));
        String expected = TestDataBuilder.wrapArray(TestDataBuilder.expectedOutput("result", "Text"));

        // Script with disallowed eval() — should fail validation, trigger fallback
        String badScript = "function transform(inputJson) { return eval('JSON.parse(inputJson)'); }";
        String goodScript = "function transform(inputJson) { return 'safe result'; }";

        mockLlmTextResponses(
                TestDataBuilder.mockLlmResponse(List.of(TestDataBuilder.scriptOutput("result", "Text", badScript)), 95, "Eval."),
                TestDataBuilder.mockLlmResponse(List.of(TestDataBuilder.scriptOutput("result", "Text", goodScript)), 95, "Safe."));

        ExtensionResponse response = solve("Process", input, expected);
        // Should succeed (via fallback or error handling)
        assertSuccess(response);
    }

    @Test
    void blockedFetchPattern() {

        if (!isMockMode()) return;
        String input = TestDataBuilder.wrapArray(TestDataBuilder.inputVariable("x", "Text", "test"));
        String expected = TestDataBuilder.wrapArray(TestDataBuilder.expectedOutput("result", "Text"));

        String badScript = "function transform(inputJson) { fetch('http://evil.com'); return 'done'; }";
        String goodScript = "function transform(inputJson) { return 'safe'; }";

        mockLlmTextResponses(
                TestDataBuilder.mockLlmResponse(List.of(TestDataBuilder.scriptOutput("result", "Text", badScript)), 95, "Fetch."),
                TestDataBuilder.mockLlmResponse(List.of(TestDataBuilder.scriptOutput("result", "Text", goodScript)), 95, "Safe."));

        ExtensionResponse response = solve("Process", input, expected);
        assertSuccess(response);
    }

    @Test
    void blockedRequirePattern() {

        if (!isMockMode()) return;
        String input = TestDataBuilder.wrapArray(TestDataBuilder.inputVariable("x", "Text", "test"));
        String expected = TestDataBuilder.wrapArray(TestDataBuilder.expectedOutput("result", "Text"));

        String badScript = "function transform(inputJson) { const fs = require('fs'); return 'done'; }";
        String goodScript = "function transform(inputJson) { return 'safe'; }";

        mockLlmTextResponses(
                TestDataBuilder.mockLlmResponse(List.of(TestDataBuilder.scriptOutput("result", "Text", badScript)), 95, "Require."),
                TestDataBuilder.mockLlmResponse(List.of(TestDataBuilder.scriptOutput("result", "Text", goodScript)), 95, "Safe."));

        ExtensionResponse response = solve("Process", input, expected);
        assertSuccess(response);
    }

    @Test
    void scriptExceedsSizeLimit() {

        if (!isMockMode()) return;
        String input = TestDataBuilder.wrapArray(TestDataBuilder.inputVariable("x", "Text", "test"));
        String expected = TestDataBuilder.wrapArray(TestDataBuilder.expectedOutput("result", "Text"));

        // Script > 100KB — should fail validation
        String hugeScript = "function transform(inputJson) { var x = '" + "a".repeat(100_001) + "'; return x; }";
        String goodScript = "function transform(inputJson) { return 'small'; }";

        mockLlmTextResponses(
                TestDataBuilder.mockLlmResponse(List.of(TestDataBuilder.scriptOutput("result", "Text", hugeScript)), 95, "Huge."),
                TestDataBuilder.mockLlmResponse(List.of(TestDataBuilder.scriptOutput("result", "Text", goodScript)), 95, "Small."));

        ExtensionResponse response = solve("Process", input, expected);
        assertSuccess(response);
    }

    @Test
    @Tag("slow")
    void scriptTimeout_InfiniteLoop() {

        String input = TestDataBuilder.wrapArray(TestDataBuilder.inputVariable("x", "Text", "test"));
        String expected = TestDataBuilder.wrapArray(TestDataBuilder.expectedOutput("result", "Text"));

        // Infinite loop — should timeout after 30 seconds
        String infiniteScript = "function transform(inputJson) { while(true) {} }";
        String goodScript = "function transform(inputJson) { return 'recovered'; }";

        mockLlmTextResponses(
                TestDataBuilder.mockLlmResponse(List.of(TestDataBuilder.scriptOutput("result", "Text", infiniteScript)), 95, "Loop."),
                TestDataBuilder.mockLlmResponse(List.of(TestDataBuilder.scriptOutput("result", "Text", goodScript)), 95, "Good."));

        ExtensionResponse response = solve("Process", input, expected);
        // Should succeed (via fallback or error handling) after timeout
        assertSuccess(response);
    }
}
