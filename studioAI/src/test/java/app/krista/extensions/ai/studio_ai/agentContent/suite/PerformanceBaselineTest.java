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
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Performance baselines for the {@code generateContentForTopic} pipeline.
 *
 * <p>Mock-mode only — real-mode timing is dominated by network round-trips. The thresholds
 * below capture the cost of JSON parsing, generator dispatch, prompt construction, and
 * telemetry overhead.</p>
 */
@Tag("agent-content")
@DisplayName("Performance Baseline")
class PerformanceBaselineTest extends BaseAgentContentTest {

    /** Threshold for a single-aspect generation (title-only). */
    private static final long SINGLE_ASPECT_THRESHOLD_MS = 1_500L;

    /** Threshold for a two-aspect generation (title + description). */
    private static final long TWO_ASPECT_THRESHOLD_MS = 2_500L;

    /** Threshold for the full three-aspect generation. */
    private static final long THREE_ASPECT_THRESHOLD_MS = 3_500L;

    @Test
    @DisplayName("performance_titleOnly_underThreshold")
    void performance_titleOnly_underThreshold() {

        if (!isMockMode()) return;
        String type = TestDataBuilder.contentGenerationType(true, false, false);
        String convs = TestDataBuilder.singleConversation("Sales", "Sales pipeline");
        String opts = TestDataBuilder.options("Sales", "Sales operations");

        long start = System.currentTimeMillis();
        ExtensionResponse response = generateContentForTopic(type, convs, opts);
        long duration = System.currentTimeMillis() - start;

        ResponseValidator.assertHasTitle(response);
        assertTrue(duration < SINGLE_ASPECT_THRESHOLD_MS,
                "Expected title-only generation under " + SINGLE_ASPECT_THRESHOLD_MS + "ms, took " + duration + "ms");
    }

    @Test
    @DisplayName("performance_titleAndDescription_underThreshold")
    void performance_titleAndDescription_underThreshold() {

        if (!isMockMode()) return;
        String type = TestDataBuilder.contentGenerationType(true, true, false);
        String convs = TestDataBuilder.singleConversation("Support", "Customer support");
        String opts = TestDataBuilder.options("Support", "Support operations");

        long start = System.currentTimeMillis();
        ExtensionResponse response = generateContentForTopic(type, convs, opts);
        long duration = System.currentTimeMillis() - start;

        ResponseValidator.assertHasTitle(response);
        ResponseValidator.assertHasDescription(response);
        assertTrue(duration < TWO_ASPECT_THRESHOLD_MS,
                "Expected title+description under " + TWO_ASPECT_THRESHOLD_MS + "ms, took " + duration + "ms");
    }

    @Test
    @DisplayName("performance_allThree_underThreshold")
    void performance_allThree_underThreshold() {

        if (!isMockMode()) return;
        String type = TestDataBuilder.contentGenerationType(true, true, true);
        String convs = TestDataBuilder.singleConversation("Marketing", "Marketing campaigns");
        String opts = TestDataBuilder.options("Marketing", "Marketing operations");

        long start = System.currentTimeMillis();
        ExtensionResponse response = generateContentForTopic(type, convs, opts);
        long duration = System.currentTimeMillis() - start;

        ResponseValidator.assertHasTitle(response);
        ResponseValidator.assertHasDescription(response);
        ResponseValidator.assertHasIconUrl(response);
        assertTrue(duration < THREE_ASPECT_THRESHOLD_MS,
                "Expected all-three under " + THREE_ASPECT_THRESHOLD_MS + "ms, took " + duration + "ms");
    }
}
