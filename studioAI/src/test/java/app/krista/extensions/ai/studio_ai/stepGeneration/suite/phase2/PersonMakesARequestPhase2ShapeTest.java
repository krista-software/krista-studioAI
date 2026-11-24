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
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Section 2.2 — Person Makes a Request ({@code CST_1010}) Phase 2 shape verification.
 *
 * <p>Starter step — entry point. Each test pins one observable contract unique to the starter
 * shape (no roles, paths populated, entity-source preservation, defaultValue exclusions for
 * File/Entity, kvistavariable transform).</p>
 */
@Tag("step-generation")
@Tag("real-mode")
class PersonMakesARequestPhase2ShapeTest extends BaseStepGenerationTest {

    private static final String STEP_TYPE = "CST_1010";

    private static String starterPhase2(String variablesJsonArray, String pathsJsonArray, String title) {

        return "{\"variables\":[" + variablesJsonArray + "],"
                + "\"message\":\"\","
                + "\"paths\":[" + pathsJsonArray + "],"
                + "\"title\":" + jsonString(title) + "}";
    }

    @Test
    void starterShapeOmitsRolesKey() {

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("start"));
        mockPhase2Responses(starterPhase2(
                "{\"name\":\"x\",\"dataType\":\"Text\"}", "\"Submit\",\"Cancel\"", "Starter"));

        Map<String, Object> result = runShape("Start with x and paths Submit, Cancel");
        String generated = ResponseValidator.extractGeneratedResult(result);
        JsonObject root = StepJsonAssertions.on(generated).hasType(STEP_TYPE).raw();
        JsonObject form = root.getAsJsonObject("attributes").getAsJsonObject("form");
        assertFalse(form.has("roles") && form.get("roles").isJsonArray()
                        && form.getAsJsonArray("roles").size() > 0,
                "Starter form must not carry a non-empty roles[] array");
    }

    @Test
    void pathsPopulatedInGeneratedJson() {

        // Mock-only: asserts that the builder round-trips the specific path names from the mock
        // Phase 2 stub. In real mode the real LLM generates its own path names.
        Assumptions.assumeTrue(isMockMode(),
                "Asserts on builder round-trip of mock Phase 2 stub values — mock-only.");

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("start"));
        mockPhase2Responses(starterPhase2(
                "{\"name\":\"x\",\"dataType\":\"Text\"}",
                "\"PathA\",\"PathB\",\"PathC\"", "Starter With Paths"));

        Map<String, Object> result = runShape("Start with three paths");
        String generated = ResponseValidator.extractGeneratedResult(result);
        assertTrue(generated.contains("PathA"), "PathA must be present");
        assertTrue(generated.contains("PathB"), "PathB must be present");
        assertTrue(generated.contains("PathC"), "PathC must be present");
    }

    @Test
    void entitySourceCatalogIdPreserved() {

        // Mock-only: asserts the builder round-trips catalogId from a Phase 2 stub. In real mode
        // mockPhase2Responses is a no-op — the real LLM may not even produce an Entity-typed
        // starter field, so there's no catalogId to round-trip. This test exercises BUILDER
        // behavior, not LLM behavior, so it's correctly mock-only.
        Assumptions.assumeTrue(isMockMode(),
                "Asserts builder round-trip using a mock Phase 2 stub — mock-only by design.");
        mockPhase1Responses(summaryResponse("F"), confirmedResponse("start"));
        mockPhase2Responses(starterPhase2(
                "{\"name\":\"Customer\",\"dataType\":\"Entity\",\"isRequired\":true,"
                + "\"options\":{\"entityName\":\"Customer\","
                + "\"entityId\":\"localDomainEntity_test_customer_0001\","
                + "\"catalogId\":\"cat_test_crm_0001\"}}", "", "Starter With Entity"));

        Map<String, Object> result = runShapeWithOptions("Start with Customer entity",
                TestDataBuilder.options().withEntityNamedAndFields("Customer", "name:Text", "email:Email", "status:Text").build());

        // Value-agnostic round-trip check: an Entity starter field must carry a non-empty
        // catalogId (whatever value Phase 2 produced — stub in mock mode, real LLM in real mode).
        // Catches a regression where the builder drops the entity source identifier altogether,
        // independent of the specific stub value.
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
        org.junit.jupiter.api.Assertions.assertNotNull(entityField,
                "Entity starter field must exist in generated step JSON");
        JsonObject options = entityField.getAsJsonObject("options");
        org.junit.jupiter.api.Assertions.assertNotNull(options,
                "Entity field must carry an 'options' object with its source identifiers");
        String catalogId = options.has("catalogId") && !options.get("catalogId").isJsonNull()
                ? options.get("catalogId").getAsString() : "";
        assertTrue(!catalogId.isBlank(),
                "Entity source catalogId must round-trip into the step JSON (got: '" + catalogId + "')");
    }

    @Test
    void fileFieldOmitsDefaultValue() {

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("start"));
        mockPhase2Responses(starterPhase2(
                "{\"name\":\"Attachment\",\"dataType\":\"File\",\"isRequired\":true}", "", "Upload Starter"));

        Map<String, Object> result = runShape("Start with file upload");
        JsonArray pageFields = pageFieldsOf(result);
        assertTrue(pageFields.size() >= 1, "At least one page field expected");
        JsonObject field = pageFields.get(0).getAsJsonObject().getAsJsonObject("field");
        assertFalse(field.has("defaultValue"),
                "File field on starter must NOT carry defaultValue");
    }

    @Test
    void messageKristaVariableTagsTransformedNotLeftRaw() {

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("start"));
        mockPhase2Responses("{\"variables\":[{\"name\":\"customerName\",\"dataType\":\"Text\"}],"
                + "\"message\":\"Hello <<krista variable>>customerName<</krista variable>>\","
                + "\"paths\":[],\"title\":\"Greeting Starter\"}");

        Map<String, Object> result = runShape("Greeting starter mentioning customerName");
        String generated = ResponseValidator.extractGeneratedResult(result);
        // The structural contract (no raw tags) holds in both modes.
        assertFalse(generated.contains("<<krista variable>>"),
                "Raw <<krista variable>> tags must be transformed, not left in the message");
        // Mock mode: assert the specific variable name from the scripted Phase 2 stub.
        // Real mode: skip — the real LLM may use a different variable name.
        if (isMockMode()) {
            assertTrue(generated.contains("customerName"),
                    "customerName reference must survive (either as field name or inline reference)");
        }
    }

    private Map<String, Object> runShape(String query) {

        return runShapeWithOptions(query, TestDataBuilder.options().build());
    }

    private Map<String, Object> runShapeWithOptions(String query, String options) {

        ExtensionResponse r = generateStepJSONJob(query, TestDataBuilder.conversation().build(),
                StepFixtures.blankStepJson(STEP_TYPE), STEP_TYPE, options, "");
        String jobId = ResponseValidator.extractJobId(r);
        app.krista.extensions.ai.studio_ai.stepGeneration.suite.simulator.UserSimulator chosen
                = isMockMode() ? new ScriptedUserSimulator("yes")
                : new app.krista.extensions.ai.studio_ai.stepGeneration.suite.simulator.HaikuUserSimulator(query);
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
