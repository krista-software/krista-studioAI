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

package app.krista.extensions.ai.studio_ai.stepGeneration.suite;

import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.TestCostRegistry;
import app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.TestCostRegistry.TestRecord;
import org.junit.platform.launcher.TestExecutionListener;
import org.junit.platform.launcher.TestPlan;

import java.util.List;

/**
 * JUnit platform listener that prints a cost and timing summary after the full suite run.
 * Registered via META-INF/services/org.junit.platform.launcher.TestExecutionListener.
 *
 * <p>In mock mode all cost figures are $0.000000 (no real LLM calls). In real mode each row
 * shows wall time, LLM call time, token counts, and estimated cost pulled from
 * {@link app.krista.extensions.ai.studio_ai.cost.LLMCostTracker#generateReport}.</p>
 */
public class StepGenerationCostReporter implements TestExecutionListener {

    private static final String SEP =
            "%-70s  %7s  %8s  %8s  %9s  %10s%n";
    private static final String ROW =
            "%-70s  %5.1fs  %6dms  %8d  %9d  $%9.6f%n";
    private static final String DIVIDER =
            "----------------------------------------------------------------------" +
            "---------------------------------------------%n";

    @Override
    public void testPlanExecutionStarted(TestPlan testPlan) {

        TestCostRegistry.clear();
    }

    @Override
    public void testPlanExecutionFinished(TestPlan testPlan) {

        List<TestRecord> records = TestCostRegistry.getRecords();
        if (records.isEmpty()) {
            return;
        }

        long totalWallMs = 0;
        long totalLlmMs = 0;
        long totalIn = 0;
        long totalOut = 0;
        double totalCost = 0.0;

        StringBuilder sb = new StringBuilder();
        sb.append(String.format("%n"));
        sb.append(String.format(
                "=== Step Generation Suite — Cost & Timing Report ===========================%n"));
        sb.append(String.format(SEP,
                "Test", "Wall", "LLM-ms", "In-tok", "Out-tok", "Cost"));
        sb.append(String.format(DIVIDER));

        for (TestRecord r : records) {
            sb.append(String.format(ROW,
                    truncate(r.testName(), 70),
                    r.wallMs() / 1000.0,
                    r.llmDurationMs(),
                    r.inputTokens(),
                    r.outputTokens(),
                    r.totalCost()));
            totalWallMs += r.wallMs();
            totalLlmMs += r.llmDurationMs();
            totalIn += r.inputTokens();
            totalOut += r.outputTokens();
            totalCost += r.totalCost();
        }

        sb.append(String.format(DIVIDER));
        sb.append(String.format(ROW,
                "TOTAL (" + records.size() + " tests)",
                totalWallMs / 1000.0,
                totalLlmMs,
                totalIn,
                totalOut,
                totalCost));
        sb.append(String.format("%n"));

        System.out.print(sb);
    }

    private static String truncate(String s, int max) {

        return s.length() <= max ? s : "..." + s.substring(s.length() - (max - 3));
    }
}
