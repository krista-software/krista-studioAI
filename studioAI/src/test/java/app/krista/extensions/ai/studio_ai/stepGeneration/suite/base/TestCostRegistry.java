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

package app.krista.extensions.ai.studio_ai.stepGeneration.suite.base;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Collects per-test cost and timing records during a suite run.
 * Written to by {@link BaseStepGenerationTest} after each test; read by
 * {@link app.krista.extensions.ai.studio_ai.stepGeneration.suite.StepGenerationCostReporter}
 * when the plan finishes.
 */
public final class TestCostRegistry {

    public record TestRecord(String testName, long wallMs, Map<String, Object> costReport) {

        public long llmDurationMs() {

            Object v = costReport.get("totalDurationMs");
            return v instanceof Number n ? n.longValue() : 0L;
        }

        public long inputTokens() {

            Object v = costReport.get("totalInputTokens");
            return v instanceof Number n ? n.longValue() : 0L;
        }

        public long outputTokens() {

            Object v = costReport.get("totalOutputTokens");
            return v instanceof Number n ? n.longValue() : 0L;
        }

        @SuppressWarnings("unchecked")
        public double totalCost() {

            Object ec = costReport.get("estimatedCost");
            if (ec instanceof Map<?, ?> m) {
                Object tc = ((Map<String, Object>) m).get("totalCost");
                return tc instanceof Number n ? n.doubleValue() : 0.0;
            }
            return 0.0;
        }
    }

    private static final List<TestRecord> RECORDS = Collections.synchronizedList(new ArrayList<>());

    private TestCostRegistry() {

    }

    public static void record(String testName, long wallMs, Map<String, Object> costReport) {

        RECORDS.add(new TestRecord(testName, wallMs, costReport));
    }

    public static List<TestRecord> getRecords() {

        return Collections.unmodifiableList(new ArrayList<>(RECORDS));
    }

    public static void clear() {

        RECORDS.clear();
    }
}
