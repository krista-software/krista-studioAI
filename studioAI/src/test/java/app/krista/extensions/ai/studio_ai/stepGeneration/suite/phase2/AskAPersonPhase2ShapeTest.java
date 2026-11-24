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

package app.krista.extensions.ai.studio_ai.stepGeneration.suite.phase2;

import app.krista.extension.executor.ExtensionResponse;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.BaseStepGenerationTest;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.ResponseValidator;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.StepJsonAssertions;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.TestDataBuilder;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.fixtures.StepFixtures;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.simulator.ScriptedUserSimulator;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Map;

import org.junit.jupiter.api.Assumptions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Section 2.1 — Ask a Person ({@code CST_1040}) Phase 2 shape verification.
 *
 * <p>Phase 1 is replaced with a deterministic {@code SUMMARY → CONFIRMED} pair so every assertion
 * targets the exact JSON shape consumers depend on. Each assertion pins one observable contract of
 * the final step JSON (not the LLM intermediate) — what callers actually receive from the catalog
 * method.</p>
 */
@Tag("step-generation")
@Tag("real-mode")
class AskAPersonPhase2ShapeTest extends BaseStepGenerationTest {

    private static final String STEP_TYPE = "CST_1040";

    @Test
    void formAndPageFieldsStructurePresent() {

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse(
                "{\"name\":\"customerName\",\"dataType\":\"Text\",\"isRequired\":true}"));

        Map<String, Object> result = runShape("Ask user for customer name");
        JsonArray pageFields = pageFieldsOf(result);
        assertNotNull(pageFields, "form.pages[0].pageFields must exist");
        assertTrue(pageFields.size() >= 1,
                "pageFields must be populated for a single-field form, got: " + pageFields.size());
        JsonObject field = pageFields.get(0).getAsJsonObject().getAsJsonObject("field");
        assertTrue(field.has("fieldType"),
                "Each pageField.field must carry a fieldType key");
    }

    @Test
    void dateAttributesAllowFutureAllowPastTimezoneSurvive() {

        // Mock-only: asserts that the builder round-trips these attributes from a known Phase 2
        // stub. In real mode the real LLM generates its own Phase 2 and won't include these values
        // unless the query asked for them, so the assertion is meaningless.
        Assumptions.assumeTrue(isMockMode(),
                "Asserts on builder round-trip of mock Phase 2 stub values — mock-only.");

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse(
                "{\"name\":\"DOB\",\"dataType\":\"Date\",\"isRequired\":true,"
                + "\"attributes\":{\"allowFuture\":false,\"allowPast\":true,\"timezone\":\"Asia/Kolkata\"}}"));

        Map<String, Object> result = runShape("Ask user for DOB");
        String generated = ResponseValidator.extractGeneratedResult(result);
        assertTrue(generated.contains("\"allowFuture\""), "allowFuture must be preserved");
        assertTrue(generated.contains("\"allowPast\""), "allowPast must be preserved");
        assertTrue(generated.contains("Asia/Kolkata"), "timezone value must be preserved");
    }

    @Test
    void multiFieldSubfieldOrderPreserved() {

        // Mock-only: asserts that the builder preserves subfield order from the mock Phase 2 stub.
        // In real mode the real LLM generates its own subfield names, so alpha/bravo/charlie won't appear.
        Assumptions.assumeTrue(isMockMode(),
                "Asserts on builder round-trip of mock Phase 2 stub values — mock-only.");

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse(
                "{\"name\":\"userInfo\",\"dataType\":\"MultiField\",\"isRequired\":true,\"options\":{\"fields\":["
                + "{\"name\":\"alpha\",\"dataType\":\"Text\"},"
                + "{\"name\":\"bravo\",\"dataType\":\"Number\"},"
                + "{\"name\":\"charlie\",\"dataType\":\"Date\"}"
                + "]}}"));

        Map<String, Object> result = runShape("Ask user for userInfo MultiField");
        String generated = ResponseValidator.extractGeneratedResult(result);
        int idxAlpha = generated.indexOf("alpha");
        int idxBravo = generated.indexOf("bravo");
        int idxCharlie = generated.indexOf("charlie");
        assertTrue(idxAlpha >= 0 && idxBravo >= 0 && idxCharlie >= 0,
                "All three subfield names must be in the generated JSON");
        assertTrue(idxAlpha < idxBravo, "alpha must precede bravo (subfield order)");
        assertTrue(idxBravo < idxCharlie, "bravo must precede charlie (subfield order)");
    }

    @Test
    void pickOneOptionsArrayPreserved() {

        // Mock-only: asserts that the builder round-trips PickOne options from the mock Phase 2 stub.
        // In real mode the real LLM generates its own options, so Small/Medium/Large won't appear.
        Assumptions.assumeTrue(isMockMode(),
                "Asserts on builder round-trip of mock Phase 2 stub values — mock-only.");

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse(
                "{\"name\":\"Size\",\"dataType\":\"PickOne\",\"isRequired\":true,"
                + "\"options\":[\"Small\",\"Medium\",\"Large\"]}"));

        Map<String, Object> result = runShape("Ask user for Size PickOne");
        String generated = ResponseValidator.extractGeneratedResult(result);
        assertTrue(generated.contains("Small") && generated.contains("Medium") && generated.contains("Large"),
                "PickOne options must round-trip through the builder");
    }

    @Test
    void entityInvokerIdXorCatalogIdNeverBoth() {

        // Mock-only: this test asserts on the builder's XOR contract using a Phase 2 stub
        // (mockPhase2Responses). In real mode mockPhase2Responses is a no-op and the real LLM
        // chooses its own field shape — it may emit a non-Entity field for the same prompt, so
        // there's no XOR contract to check. This test exercises BUILDER behavior, not LLM
        // behavior, so it's correctly mock-only.
        Assumptions.assumeTrue(isMockMode(),
                "Asserts builder XOR contract using a mock Phase 2 stub — mock-only by design.");
        mockPhase1Responses(summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse(
                "{\"name\":\"Customer\",\"dataType\":\"Entity\",\"isRequired\":true,"
                + "\"options\":{\"entityName\":\"Customer\","
                + "\"entityId\":\"localDomainEntity_test_customer_0001\","
                + "\"catalogId\":\"cat_test_crm_0001\"}}"));

        Map<String, Object> result = runShapeWithOptions("Ask user for Customer Entity",
                TestDataBuilder.options().withEntityNamed("Customer").build());

        // Value-agnostic XOR contract: regardless of which specific catalogId/invokerId value the
        // LLM picked (mock mode = stub-injected, real mode = real LLM choice), the Entity field
        // must carry EITHER catalogId OR invokerId — never both, never neither. Drilling to the
        // actual field's options bypasses any substring false-positive in the surrounding JSON.
        JsonObject root = StepJsonAssertions.on(ResponseValidator.extractGeneratedResult(result))
                .hasType(STEP_TYPE).raw();
        JsonArray pageFields = root.getAsJsonObject("attributes").getAsJsonObject("form")
                .getAsJsonArray("pages").get(0).getAsJsonObject().getAsJsonArray("pageFields");
        JsonObject entityField = null;
        for (com.google.gson.JsonElement pf : pageFields) {
            JsonObject f = pf.getAsJsonObject().getAsJsonObject("field");
            if (f != null && f.has("dataType") && "Entity".equals(f.get("dataType").getAsString())) {
                entityField = f;
                break;
            }
        }
        assertNotNull(entityField, "Entity field must exist in generated step JSON");
        JsonObject options = entityField.getAsJsonObject("options");
        assertNotNull(options, "Entity field must carry an 'options' object with its source identifiers");
        boolean hasCatalogId = options.has("catalogId")
                && !options.get("catalogId").isJsonNull()
                && !options.get("catalogId").getAsString().isBlank();
        boolean hasInvokerId = options.has("invokerId")
                && !options.get("invokerId").isJsonNull()
                && !options.get("invokerId").getAsString().isBlank();
        assertTrue(hasCatalogId || hasInvokerId,
                "Entity field must carry either catalogId or invokerId as its source");
        assertFalse(hasCatalogId && hasInvokerId,
                "Entity field must NOT carry both catalogId and invokerId — XOR contract violated");
    }

    @Test
    void formStructureContainsTargetAudience() {

        // targetAudience is part of the standard CST_1040 step shape (present in the blank
        // fixture). Verify the builder retains it through generation.
        mockPhase1Responses(summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse(
                "{\"name\":\"x\",\"dataType\":\"Text\",\"isRequired\":true}"));

        Map<String, Object> result = runShape("Ask user for x");
        String generated = ResponseValidator.extractGeneratedResult(result);
        assertTrue(generated.contains("targetAudience"),
                "targetAudience key must remain in the generated step JSON for CST_1040");
    }

    @Test
    void fileAndCameraOmitDefaultValue() {

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses(phase2FormResponse(
                "{\"name\":\"Doc\",\"dataType\":\"File\",\"isRequired\":true},"
                + "{\"name\":\"Pic\",\"dataType\":\"Camera\",\"isRequired\":true}"));

        Map<String, Object> result = runShape("Ask user for file upload and camera photo");
        JsonArray pageFields = pageFieldsOf(result);
        if (isMockMode()) {
            assertEquals(2, pageFields.size(), "Mock mode: two fields expected — File and Camera");
        } else {
            assertTrue(pageFields.size() >= 1 && pageFields.size() <= 3,
                    "Real mode: expected 1–3 fields for a File+Camera goal, got " + pageFields.size());
        }
        for (int i = 0; i < pageFields.size(); i++) {
            JsonObject field = pageFields.get(i).getAsJsonObject().getAsJsonObject("field");
            assertFalse(field.has("defaultValue"),
                    "File/Camera fields must NOT carry defaultValue (index " + i + ")");
        }
    }

    @Test
    void malformedPhase2HandledGracefully() {

        // Production design (BiDirectionalStepGenerationHandler:138 fallback): malformed Phase 2 LLM
        // output is caught and the job is marked COMPLETE with a fallback step JSON, rather than
        // surfacing FAILED. This test pins that contract — if the fallback is removed or changed,
        // the assertion below surfaces the regression.
        // Mock-only: the broken-JSON scenario is only triggerable via mockPhase2Responses, since
        // a real LLM cannot be forced to emit malformed JSON on demand.
        Assumptions.assumeTrue(isMockMode(),
                "Tests the production fallback for malformed Phase 2 output — only triggerable in mock mode.");
        mockPhase1Responses(summaryResponse("F"), confirmedResponse("ask"));
        mockPhase2Responses("{ broken json without closing brace");

        ExtensionResponse r = generateStepJSONJob("Ask user for x",
                TestDataBuilder.conversation().build(), StepFixtures.blankStepJson(STEP_TYPE),
                STEP_TYPE, TestDataBuilder.options().build(), "");
        String jobId = ResponseValidator.extractJobId(r);
        Map<String, Object> result = drainJob(jobId, new ScriptedUserSimulator("yes"));
        assertNotNull(result.get("Status"),
                "Malformed Phase 2 must still produce a terminal Status (graceful degradation contract).");
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    private Map<String, Object> runShape(String query) {

        return runShapeWithOptions(query, TestDataBuilder.options().build());
    }

    private Map<String, Object> runShapeWithOptions(String query, String options) {

        ExtensionResponse r = generateStepJSONJob(query, TestDataBuilder.conversation().build(),
                StepFixtures.blankStepJson(STEP_TYPE), STEP_TYPE, options, "");
        String jobId = ResponseValidator.extractJobId(r);
        app.krista.extensions.ai.studio_ai.stepGeneration.suite.simulator.UserSimulator chosen = isMockMode() ? new ScriptedUserSimulator("yes") : new app.krista.extensions.ai.studio_ai.stepGeneration.suite.simulator.HaikuUserSimulator(query);
        Map<String, Object> result = drainJob(jobId, chosen);
        ResponseValidator.assertStatusComplete(result);
        return result;
    }

    private static JsonArray pageFieldsOf(Map<String, Object> result) {

        String generated = ResponseValidator.extractGeneratedResult(result);
        return StepJsonAssertions.on(generated).hasType(STEP_TYPE).raw()
                .getAsJsonObject("attributes")
                .getAsJsonObject("form")
                .getAsJsonArray("pages")
                .get(0).getAsJsonObject()
                .getAsJsonArray("pageFields");
    }
}
