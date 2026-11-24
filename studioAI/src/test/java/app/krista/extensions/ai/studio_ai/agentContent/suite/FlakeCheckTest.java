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
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Tag;

/**
 * Repeatedly executes the highest-variance scenarios to catch flake.
 *
 * <p>Each method repeats 3× → 9 runs total. Tagged with both {@code agent-content} (so the
 * regular suite picks it up) and {@code agent-content-flake} (so the flake-only gradle task
 * can isolate it).</p>
 */
@Tag("agent-content")
@Tag("agent-content-flake")
@DisplayName("Flake Check")
class FlakeCheckTest extends BaseAgentContentTest {

    @RepeatedTest(value = 3, name = "flake_titleAndDescription [{currentRepetition}/{totalRepetitions}]")
    void flake_titleAndDescription() {

        String type = TestDataBuilder.contentGenerationType(true, true, false);
        String convs = TestDataBuilder.singleConversation("OrderMgmt", "End-to-end order management");
        String opts = TestDataBuilder.options("OrderMgmt", "Order management");

        ExtensionResponse response = generateContentForTopic(type, convs, opts);

        ResponseValidator.assertHasTitle(response);
        ResponseValidator.assertHasDescription(response);
    }

    @RepeatedTest(value = 3, name = "flake_iconWithDefaultName [{currentRepetition}/{totalRepetitions}]")
    void flake_iconWithDefaultName() {

        // Default name pattern triggers the fallback path with multiple LLM calls.
        String type = TestDataBuilder.contentGenerationType(false, false, true);
        String convs = TestDataBuilder.singleConversation("Conv1", "First conversation");
        String opts = TestDataBuilder.options("Topic5", "Some description");

        ExtensionResponse response = generateContentForTopic(type, convs, opts);

        ResponseValidator.assertHasIconUrl(response);
    }

    @RepeatedTest(value = 3, name = "flake_allThree [{currentRepetition}/{totalRepetitions}]")
    void flake_allThree() {

        String type = TestDataBuilder.contentGenerationType(true, true, true);
        String convs = TestDataBuilder.singleConversation("Reporting", "Generates and distributes reports");
        String opts = TestDataBuilder.options("Reporting", "Operational reporting");

        ExtensionResponse response = generateContentForTopic(type, convs, opts);

        ResponseValidator.assertHasTitle(response);
        ResponseValidator.assertHasDescription(response);
        ResponseValidator.assertHasIconUrl(response);
    }
}
