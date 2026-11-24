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

package app.krista.extensions.ai.studio_ai.conversationContent.suite;

import app.krista.extension.executor.ExtensionResponse;
import app.krista.extensions.ai.studio_ai.conversationContent.suite.base.BaseConversationContentTest;
import app.krista.extensions.ai.studio_ai.conversationContent.suite.base.ResponseValidator;
import app.krista.extensions.ai.studio_ai.conversationContent.suite.base.TestDataBuilder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Cross-provider parity tests. 5 scenarios × Claude/OpenAI = 10 runs.
 */
@Tag("conversation-content")
@DisplayName("LLM Provider Parity")
class LlmProviderParityTest extends BaseConversationContentTest {

    @ParameterizedTest(name = "parity_titleOnly [{0}]")
    @ValueSource(strings = {"Claude", "OpenAI"})
    void parity_titleOnly(String provider) {

        reinitializeWithProvider(provider);
        String type = TestDataBuilder.contentGenerationType(true, false, false);
        String convs = TestDataBuilder.defaultSingleStepConversation();
        String opts = TestDataBuilder.options("Sales", "Sales pipeline");

        ExtensionResponse response = generateContentForConversation(type, convs, opts);

        ResponseValidator.assertHasTitle(response);
    }

    @ParameterizedTest(name = "parity_descriptionOnly [{0}]")
    @ValueSource(strings = {"Claude", "OpenAI"})
    void parity_descriptionOnly(String provider) {

        reinitializeWithProvider(provider);
        String type = TestDataBuilder.contentGenerationType(false, true, false);
        String convs = TestDataBuilder.defaultSingleStepConversation();
        String opts = TestDataBuilder.options("Sales", "Sales pipeline");

        ExtensionResponse response = generateContentForConversation(type, convs, opts);

        ResponseValidator.assertHasDescription(response);
    }

    @ParameterizedTest(name = "parity_titleAndDescription [{0}]")
    @ValueSource(strings = {"Claude", "OpenAI"})
    void parity_titleAndDescription(String provider) {

        reinitializeWithProvider(provider);
        String type = TestDataBuilder.contentGenerationType(true, true, false);
        String convs = TestDataBuilder.defaultSingleStepConversation();
        String opts = TestDataBuilder.options("Support", "Customer support");

        ExtensionResponse response = generateContentForConversation(type, convs, opts);

        ResponseValidator.assertHasTitle(response);
        ResponseValidator.assertHasDescription(response);
    }

    @ParameterizedTest(name = "parity_iconOnly [{0}]")
    @ValueSource(strings = {"Claude", "OpenAI"})
    void parity_iconOnly(String provider) {

        reinitializeWithProvider(provider);
        String type = TestDataBuilder.contentGenerationType(false, false, true);
        String convs = TestDataBuilder.defaultSingleStepConversation();
        String opts = TestDataBuilder.options("Inventory", "Inventory management");

        ExtensionResponse response = generateContentForConversation(type, convs, opts);

        ResponseValidator.assertHasIconUrl(response);
    }

    @ParameterizedTest(name = "parity_allThree [{0}]")
    @ValueSource(strings = {"Claude", "OpenAI"})
    void parity_allThree(String provider) {

        reinitializeWithProvider(provider);
        String type = TestDataBuilder.contentGenerationType(true, true, true);
        String convs = TestDataBuilder.defaultSingleStepConversation();
        String opts = TestDataBuilder.options("Marketing", "Marketing campaigns");

        ExtensionResponse response = generateContentForConversation(type, convs, opts);

        ResponseValidator.assertHasTitle(response);
        ResponseValidator.assertHasDescription(response);
        ResponseValidator.assertHasIconUrl(response);
    }
}
