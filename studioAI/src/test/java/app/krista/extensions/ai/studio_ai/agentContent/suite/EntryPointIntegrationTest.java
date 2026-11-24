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

package app.krista.extensions.ai.studio_ai.agentContent.suite;

import app.krista.extension.executor.ExtensionResponse;
import app.krista.extensions.ai.studio_ai.agentContent.suite.base.BaseAgentContentTest;
import app.krista.extensions.ai.studio_ai.agentContent.suite.base.ResponseValidator;
import app.krista.extensions.ai.studio_ai.agentContent.suite.base.TestDataBuilder;
import app.krista.extensions.ai.studio_ai.catalog.StudioGenerativeAIArea;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests that exercise the catalog request through the actual public method on
 * {@link StudioGenerativeAIArea} via reflection — the same path the platform invokes.
 */
@Tag("agent-content")
@DisplayName("Entry Point Integration")
class EntryPointIntegrationTest extends BaseAgentContentTest {

    @Test
    @DisplayName("entryPoint_directInvocation_returnsSuccess")
    void entryPoint_directInvocation_returnsSuccess() throws Exception {

        String type = TestDataBuilder.contentGenerationType(true, true, false);
        String convs = TestDataBuilder.singleConversation("Sales", "Sales pipeline");
        String opts = TestDataBuilder.options("Sales", "Sales operations");

        Method entry = StudioGenerativeAIArea.class.getMethod("generateContentForTopic",
                String.class, String.class, String.class);
        Object result = entry.invoke(area, type, convs, opts);

        assertTrue(result instanceof ExtensionResponse, "Result must be an ExtensionResponse");
        ResponseValidator.assertHasTitle((ExtensionResponse) result);
        ResponseValidator.assertHasDescription((ExtensionResponse) result);
    }

    @Test
    @DisplayName("entryPoint_methodSignatureMatchesCatalogContract")
    void entryPoint_methodSignatureMatchesCatalogContract() throws Exception {

        // The @CatalogRequest annotation has CLASS retention so it is not visible to runtime
        // reflection. Instead, the regression guard here is the method's exact signature: if
        // someone renames the method or changes its parameter types, the catalog routing breaks.
        Method entry = StudioGenerativeAIArea.class.getMethod("generateContentForTopic",
                String.class, String.class, String.class);

        assertNotNull(entry, "generateContentForTopic(String,String,String) must remain present");
        assertEquals(ExtensionResponse.class, entry.getReturnType(),
                "generateContentForTopic must return ExtensionResponse");
        assertEquals(3, entry.getParameterCount(), "generateContentForTopic must take exactly 3 parameters");
    }

    @Test
    @DisplayName("entryPoint_returnsExtensionResponseInstance")
    void entryPoint_returnsExtensionResponseInstance() {

        String type = TestDataBuilder.contentGenerationType(true, false, false);
        String convs = TestDataBuilder.singleConversation("Sales", "Sales");
        String opts = TestDataBuilder.options("Sales", "Sales");

        ExtensionResponse response = generateContentForTopic(type, convs, opts);

        assertNotNull(response, "Response must never be null");
        assertNotNull(response.getResult(), "Response.getResult() must never be null");
    }
}
