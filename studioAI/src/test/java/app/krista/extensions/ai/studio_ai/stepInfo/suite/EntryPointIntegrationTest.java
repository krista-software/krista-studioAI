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

package app.krista.extensions.ai.studio_ai.stepInfo.suite;

import app.krista.extension.executor.ExtensionResponse;
import app.krista.extensions.ai.studio_ai.catalog.StudioGenerativeAIArea;
import app.krista.extensions.ai.studio_ai.stepInfo.suite.base.BaseStepInfoTest;
import app.krista.extensions.ai.studio_ai.stepInfo.suite.base.ResponseValidator;
import app.krista.extensions.ai.studio_ai.stepInfo.suite.base.TestDataBuilder;
import app.krista.extensions.ai.studio_ai.stepTitle.ConstantForTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests that exercise the catalog request through the actual public method
 * on {@link StudioGenerativeAIArea} — the real entry point that the platform invokes.
 *
 * <p>Where the rest of the suite tests via the {@code generateStepInfo} convenience helper
 * on {@link BaseStepInfoTest}, these tests use reflection to call the @CatalogRequest-annotated
 * method directly. This catches wiring problems the helper might mask (constructor side effects,
 * annotation-driven plumbing, response object integrity).</p>
 */
@Tag("step-info")
@DisplayName("Entry Point Integration")
class EntryPointIntegrationTest extends BaseStepInfoTest {

    @Test
    @DisplayName("entryPoint_directInvocation_returnsSuccess")
    void entryPoint_directInvocation_returnsSuccess() throws Exception {

        String stepJson = ConstantForTest.INFORM_A_PERSON;
        String convDef = TestDataBuilder.conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = TestDataBuilder.options("Inform a Person", "Notify users");

        Method entry = StudioGenerativeAIArea.class.getMethod("generateStepInfo",
                String.class, String.class, String.class, Object.class, String.class);
        Object result = entry.invoke(area, convDef, stepId, opts, TestDataBuilder.bothTypes(), "");

        assertTrue(result instanceof ExtensionResponse, "Result must be an ExtensionResponse");
        ResponseValidator.assertHasTitleAndDescription((ExtensionResponse) result);
    }

    @Test
    @DisplayName("entryPoint_methodSignatureMatchesCatalogContract")
    void entryPoint_methodSignatureMatchesCatalogContract() throws Exception {

        // The @CatalogRequest annotation has CLASS retention so it is not visible to runtime
        // reflection. Instead, the regression guard here is the method's exact signature: if
        // someone renames the method or changes its parameter types, the catalog routing breaks.
        Method entry = StudioGenerativeAIArea.class.getMethod("generateStepInfo",
                String.class, String.class, String.class, Object.class, String.class);

        assertNotNull(entry, "generateStepInfo(String,String,String,Object,String) must remain present");
        assertEquals(ExtensionResponse.class, entry.getReturnType(),
                "generateStepInfo must return ExtensionResponse");
        assertEquals(5, entry.getParameterCount(), "generateStepInfo must take exactly 5 parameters");
    }

    @Test
    @DisplayName("entryPoint_returnsExtensionResponseInstance")
    void entryPoint_returnsExtensionResponseInstance() {

        String stepJson = ConstantForTest.PERSON_MAKE_A_REQUEST;
        String convDef = TestDataBuilder.conversationDefinitionFor(stepJson);
        String stepId = TestDataBuilder.extractStepId(stepJson);
        String opts = TestDataBuilder.options("Person", "desc");

        ExtensionResponse response = generateBoth(convDef, stepId, opts);

        assertNotNull(response, "Response must never be null");
        assertNotNull(response.getResult(), "Response.getResult() must never be null");
    }
}
