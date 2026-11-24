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
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Cross-provider parity tests. Each scenario is run against Claude and OpenAI.
 *
 * <p>Five representative scenarios:</p>
 * <ol>
 *   <li>Title-only generation</li>
 *   <li>Description-only generation</li>
 *   <li>Title + description (the most common combination)</li>
 *   <li>Icon-only (DALL-E always — provider here is the title/description provider for parity reasons)</li>
 *   <li>All three (title + description + icon)</li>
 * </ol>
 *
 * <p>5 scenarios × 2 providers = 10 runs.</p>
 */
@Tag("agent-content")
@DisplayName("LLM Provider Parity")
class LlmProviderParityTest extends BaseAgentContentTest {

    @ParameterizedTest(name = "parity_titleOnly [{0}]")
    @ValueSource(strings = {"Claude", "OpenAI"})
    void parity_titleOnly(String provider) {

        reinitializeWithProvider(provider);
        String type = TestDataBuilder.contentGenerationType(true, false, false);
        String convs = TestDataBuilder.singleConversation("Sales", "Sales pipeline tracking");
        String opts = TestDataBuilder.options("Sales", "Sales operations");

        ExtensionResponse response = generateContentForTopic(type, convs, opts);

        ResponseValidator.assertHasTitle(response);
    }

    @ParameterizedTest(name = "parity_descriptionOnly [{0}]")
    @ValueSource(strings = {"Claude", "OpenAI"})
    void parity_descriptionOnly(String provider) {

        reinitializeWithProvider(provider);
        String type = TestDataBuilder.contentGenerationType(false, true, false);
        String convs = TestDataBuilder.singleConversation("Sales", "Sales pipeline tracking");
        String opts = TestDataBuilder.options("Sales", "Sales operations");

        ExtensionResponse response = generateContentForTopic(type, convs, opts);

        ResponseValidator.assertHasDescription(response);
    }

    @ParameterizedTest(name = "parity_titleAndDescription [{0}]")
    @ValueSource(strings = {"Claude", "OpenAI"})
    void parity_titleAndDescription(String provider) {

        reinitializeWithProvider(provider);
        String type = TestDataBuilder.contentGenerationType(true, true, false);
        String convs = TestDataBuilder.singleConversation("Support", "Customer support automation");
        String opts = TestDataBuilder.options("Support", "Customer support");

        ExtensionResponse response = generateContentForTopic(type, convs, opts);

        ResponseValidator.assertHasTitle(response);
        ResponseValidator.assertHasDescription(response);
    }

    @ParameterizedTest(name = "parity_iconOnly [{0}]")
    @ValueSource(strings = {"Claude", "OpenAI"})
    void parity_iconOnly(String provider) {

        reinitializeWithProvider(provider);
        String type = TestDataBuilder.contentGenerationType(false, false, true);
        String convs = TestDataBuilder.singleConversation("Inventory", "Inventory management");
        String opts = TestDataBuilder.options("Inventory", "Inventory and warehousing");

        ExtensionResponse response = generateContentForTopic(type, convs, opts);

        ResponseValidator.assertHasIconUrl(response);
    }

    @ParameterizedTest(name = "parity_allThree [{0}]")
    @ValueSource(strings = {"Claude", "OpenAI"})
    void parity_allThree(String provider) {

        reinitializeWithProvider(provider);
        String type = TestDataBuilder.contentGenerationType(true, true, true);
        String convs = TestDataBuilder.singleConversation("Marketing", "Marketing campaign management");
        String opts = TestDataBuilder.options("Marketing", "Marketing operations");

        ExtensionResponse response = generateContentForTopic(type, convs, opts);

        ResponseValidator.assertHasTitle(response);
        ResponseValidator.assertHasDescription(response);
        ResponseValidator.assertHasIconUrl(response);
    }
}
