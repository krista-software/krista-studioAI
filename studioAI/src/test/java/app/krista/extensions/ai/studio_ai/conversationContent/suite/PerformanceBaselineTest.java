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
import app.krista.extensions.ai.studio_ai.stepTitle.ConstantForTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Performance baselines for the {@code generateContentForConversation} pipeline (mock-only).
 *
 * <p>Captures the cost of conversation deserialization, the step-graph traversal in
 * {@code ConversationContextExtractor}, prompt construction, and telemetry overhead.</p>
 */
@Tag("conversation-content")
@DisplayName("Performance Baseline")
class PerformanceBaselineTest extends BaseConversationContentTest {

    private static final long SINGLE_STEP_THRESHOLD_MS = 1_500L;

    private static final long MULTI_STEP_THRESHOLD_MS = 3_000L;

    private static final long ALL_THREE_THRESHOLD_MS = 3_500L;

    @Test
    @DisplayName("performance_singleStepConversation_underThreshold")
    void performance_singleStepConversation_underThreshold() {

        if (!isMockMode()) return;
        String type = TestDataBuilder.contentGenerationType(true, true, false);
        String convs = TestDataBuilder.defaultSingleStepConversation();
        String opts = TestDataBuilder.options("Sales", "Sales");

        long start = System.currentTimeMillis();
        ExtensionResponse response = generateContentForConversation(type, convs, opts);
        long duration = System.currentTimeMillis() - start;

        ResponseValidator.assertHasTitle(response);
        ResponseValidator.assertHasDescription(response);
        assertTrue(duration < SINGLE_STEP_THRESHOLD_MS,
                "Expected single-step generation under " + SINGLE_STEP_THRESHOLD_MS + "ms, took " + duration + "ms");
    }

    @Test
    @DisplayName("performance_multiStepConversation_underThreshold")
    void performance_multiStepConversation_underThreshold() {

        if (!isMockMode()) return;
        String type = TestDataBuilder.contentGenerationType(true, true, false);
        String convs = TestDataBuilder.conversationWithSteps(List.of(
                ConstantForTest.PERSON_MAKE_A_REQUEST,
                ConstantForTest.MAKE_A_DECISION_WITH_CONDITION,
                ConstantForTest.INFORM_A_PERSON,
                ConstantForTest.MANAGE_INFO,
                ConstantForTest.END_OF_CONVERSATION_MAIN));
        String opts = TestDataBuilder.options("MultiStep", "Multi-step");

        long start = System.currentTimeMillis();
        ExtensionResponse response = generateContentForConversation(type, convs, opts);
        long duration = System.currentTimeMillis() - start;

        ResponseValidator.assertHasTitle(response);
        ResponseValidator.assertHasDescription(response);
        assertTrue(duration < MULTI_STEP_THRESHOLD_MS,
                "Expected multi-step generation under " + MULTI_STEP_THRESHOLD_MS + "ms, took " + duration + "ms");
    }

    @Test
    @DisplayName("performance_allThree_underThreshold")
    void performance_allThree_underThreshold() {

        if (!isMockMode()) return;
        String type = TestDataBuilder.contentGenerationType(true, true, true);
        String convs = TestDataBuilder.defaultSingleStepConversation();
        String opts = TestDataBuilder.options("Marketing", "Marketing");

        long start = System.currentTimeMillis();
        ExtensionResponse response = generateContentForConversation(type, convs, opts);
        long duration = System.currentTimeMillis() - start;

        ResponseValidator.assertHasTitle(response);
        ResponseValidator.assertHasDescription(response);
        ResponseValidator.assertHasIconUrl(response);
        assertTrue(duration < ALL_THREE_THRESHOLD_MS,
                "Expected all-three generation under " + ALL_THREE_THRESHOLD_MS + "ms, took " + duration + "ms");
    }
}
