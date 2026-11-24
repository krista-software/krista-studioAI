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
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.TestDataBuilder;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.fixtures.StepFixtures;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.simulator.ScriptedUserSimulator;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Section 2.5 — Manage Information ({@code CST_1130}) Phase 2 shape verification.
 *
 * <p>ManageInfo delegates to {@code ManageInfoOrchestrator}; the step JSON's heart is the
 * {@code manageInfoConfig} structure carrying {@code preProcessingItems} and
 * {@code postProcessingItems}.</p>
 */
@Tag("step-generation")
@Tag("real-mode")
class ManageInformationPhase2ShapeTest extends BaseStepGenerationTest {

    private static final String STEP_TYPE = "CST_1130";

    private static String manageInfoPhase2(String infoItemsJson) {

        return "{\"infoItems\":[" + infoItemsJson + "]}";
    }

    @Test
    void manageInfoConfigCarriesPreAndPostProcessingArrays() {

        // Both arrays must be present so downstream consumers can append without NPEs.
        mockPhase1Responses(summaryResponse("F"), confirmedResponse("manage info"));
        mockPhase2Responses(manageInfoPhase2(
                "{\"infoType\":\"FIELD\",\"operationType\":\"ADD\","
                + "\"variableName\":\"y\",\"fieldType\":\"Text\","
                + "\"fieldValue\":\"v\",\"fieldValueType\":\"CONSTANT\"}"));

        Map<String, Object> result = runShape("Add y=v");
        String generated = ResponseValidator.extractGeneratedResult(result);
        assertTrue(generated.contains("preProcessingItems"),
                "manageInfoConfig must carry preProcessingItems array");
        assertTrue(generated.contains("postProcessingItems"),
                "manageInfoConfig must carry postProcessingItems array");
    }

    @Test
    void manageInfoConfigTypeFieldPresent() {

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("manage info"));
        mockPhase2Responses(manageInfoPhase2(
                "{\"infoType\":\"FIELD\",\"operationType\":\"ADD\","
                + "\"variableName\":\"z\",\"fieldType\":\"Text\","
                + "\"fieldValue\":\"v\",\"fieldValueType\":\"CONSTANT\"}"));

        Map<String, Object> result = runShape("Add z=v");
        String generated = ResponseValidator.extractGeneratedResult(result);
        assertTrue(generated.contains("com.krista.net.model.conv.ManageInfoConfig"),
                "manageInfoConfig must carry its model FQN type discriminator");
    }

    @Test
    void idFollowsCsUuidPattern() {

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("manage info"));
        mockPhase2Responses(manageInfoPhase2(
                "{\"infoType\":\"FIELD\",\"operationType\":\"ADD\","
                + "\"variableName\":\"c\",\"fieldType\":\"Text\","
                + "\"fieldValue\":\"v\",\"fieldValueType\":\"CONSTANT\"}"));

        Map<String, Object> result = runShape("Add c=v");
        String generated = ResponseValidator.extractGeneratedResult(result);
        assertTrue(generated.contains("\"id\":\"CS_") || generated.contains("\"id\" : \"CS_"),
                "Step id must follow the CS_<uuid> pattern");
    }

    @Test
    void branchingGroupsKeyPresent() {

        mockPhase1Responses(summaryResponse("F"), confirmedResponse("manage info"));
        mockPhase2Responses(manageInfoPhase2(
                "{\"infoType\":\"FIELD\",\"operationType\":\"DELETE\",\"variableName\":\"old\"}"));

        Map<String, Object> result = runShape("Delete old");
        String generated = ResponseValidator.extractGeneratedResult(result);
        assertTrue(generated.contains("branchingGroups"),
                "branchingGroups key required by downstream consumers");
    }

    private Map<String, Object> runShape(String query) {

        // Seed Customer + Order entities so real-mode tests that reference entity fields have
        // schema data to work with.
        String options = TestDataBuilder.options()
                .withEntityNamedFieldsAndInvoker("Customer", "NetSuite",
                        "INV_test_netsuite_0001",
                        "name:Text", "email:Email", "status:Text")
                .withEntityNamedFieldsAndInvoker("Order", "NetSuite",
                        "INV_test_netsuite_0001",
                        "status:Text", "totalAmount:Number")
                .withCurrentVariable("orderStatus", "Text")
                .withCurrentVariable("cancellationReason", "Text")
                .withCurrentVariable("subtotal", "Currency")
                .withCurrentVariable("orders", "Text")
                .withCurrentVariable("cart", "Text")
                .build();
        ExtensionResponse r = generateStepJSONJob(query, TestDataBuilder.conversation().build(),
                StepFixtures.blankStepJson(STEP_TYPE), STEP_TYPE,
                options, "");
        String jobId = ResponseValidator.extractJobId(r);
        app.krista.extensions.ai.studio_ai.stepGeneration.suite.simulator.UserSimulator chosen
                = isMockMode() ? new ScriptedUserSimulator("yes")
                : new app.krista.extensions.ai.studio_ai.stepGeneration.suite.simulator.HaikuUserSimulator(query);
        Map<String, Object> result = drainJob(jobId, chosen);
        ResponseValidator.assertStatusComplete(result);
        return result;
    }
}
