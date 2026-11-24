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

package app.krista.extensions.ai.studio_ai.evaluation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Generates a Markdown comparison report from v2 (current) evaluation results
 * alongside recorded v1 baseline metrics.
 *
 * <p>The report is written to {@code build/reports/prompt-evaluation-report.md}
 * and is safe to regenerate on each evaluation run — the file is always overwritten.</p>
 *
 * <h3>Report structure</h3>
 * <ol>
 *   <li>Run metadata (date, provider, model)</li>
 *   <li>Aggregate summary table comparing v1 and v2 across all shared cases</li>
 *   <li>Per-query results table with v1/v2 cost, status, and quality flags</li>
 *   <li>Detailed v2 results table with full token breakdown</li>
 *   <li>Failure log for any v2 cases that produced errors</li>
 * </ol>
 *
 * <p>This class has no mutable state — all methods are static utility methods.
 * Call {@link #generate(List, String)} from a {@code @AfterAll} JUnit 5 hook.</p>
 */
public final class EvaluationReportGenerator {

    private static final Logger LOGGER = LoggerFactory.getLogger(EvaluationReportGenerator.class);
    private static final String V1_BASELINE_RESOURCE = "evaluation/v1-baseline.json";
    private static final String REPORT_OUTPUT_PATH   = "build/reports/prompt-evaluation-report.md";

    private EvaluationReportGenerator() {
        // utility class
    }

    // -----------------------------------------------------------------------
    // Public entry point
    // -----------------------------------------------------------------------

    /**
     * Generates and writes the evaluation report.
     *
     * <p>Reads the v1 baseline from the classpath resource and compares it against
     * the provided v2 results. Both sets are aligned by case ID. Cases present
     * in v2 but not in the baseline are shown as "N/A" in the v1 columns.</p>
     *
     * @param v2Results  all {@link EvaluationMetrics} collected during the evaluation run
     * @param providerName  the LLM provider used (e.g. {@code "CLAUDE"})
     */
    public static void generate(List<EvaluationMetrics> v2Results, String providerName) {
        Map<String, V1Baseline> baselineMap = loadBaseline(providerName);
        String markdown = buildMarkdown(v2Results, baselineMap, providerName);
        writeReport(markdown);
    }

    // -----------------------------------------------------------------------
    // Markdown builders
    // -----------------------------------------------------------------------

    private static String buildMarkdown(
            List<EvaluationMetrics> v2Results,
            Map<String, V1Baseline> baseline,
            String provider) {
        StringBuilder sb = new StringBuilder();

        appendHeader(sb, provider);
        appendSummaryTable(sb, v2Results, baseline, provider);
        appendPerQueryTable(sb, v2Results, baseline);
        appendDetailedV2Table(sb, v2Results);
        appendFailureLog(sb, v2Results);
        appendFooter(sb);

        return sb.toString();
    }

    private static void appendHeader(StringBuilder sb, String provider) {
        sb.append("# Prompt Evaluation Report: v1 vs v2\n\n");
        sb.append("**Generated:** ").append(LocalDate.now()).append("\n");
        sb.append("**Provider:** ").append(provider).append("\n");
        sb.append("**Status:** v2 = current optimized prompts | v1 = pre-optimization baseline\n\n");
        sb.append("> v1 data sourced from recorded production telemetry (pre-optimization run).\n");
        sb.append("> v2 data sourced from live API calls executed during this evaluation run.\n\n");
    }

    private static void appendSummaryTable(
            StringBuilder sb,
            List<EvaluationMetrics> v2Results,
            Map<String, V1Baseline> baseline,
            String provider) {
        sb.append("## Summary\n\n");

        AggregateSummary v2 = computeV2Summary(v2Results);
        V1AggregateSummary v1 = loadV1AggregateSummary(provider);

        sb.append("| Metric | v1 | v2 | Change |\n");
        sb.append("|--------|----|----|--------|\n");
        appendSummaryRow(sb, "Avg input tokens",  v1.avgInputTokens,  v2.avgInputTokens,  false);
        appendSummaryRow(sb, "Avg output tokens", v1.avgOutputTokens, v2.avgOutputTokens, true);
        appendSummaryRow(sb, "Avg total tokens",  v1.avgTotalTokens,  v2.avgTotalTokens,  false);
        appendCostRow(sb, "Avg cost/query (USD)", v1.avgCostUsd, v2.avgCostUsd);
        appendSummaryRow(sb, "Avg latency (ms)",  v1.avgLatencyMs,    v2.avgLatencyMs,    false);
        appendQualityRow(sb, "JSON valid rate",   v1.jsonValidRate,   v2.jsonValidRate);
        sb.append("\n");
    }

    private static void appendSummaryRow(
            StringBuilder sb, String metric,
            double v1Val, double v2Val, boolean higherIsBetter) {
        String v1Str = formatNumber(v1Val);
        String v2Str = formatNumber(v2Val);
        String change = computePercentChange(v1Val, v2Val, higherIsBetter);
        sb.append("| ").append(metric).append(" | ").append(v1Str)
          .append(" | ").append(v2Str).append(" | ").append(change).append(" |\n");
    }

    private static void appendCostRow(StringBuilder sb, String metric, double v1, double v2) {
        sb.append("| ").append(metric)
          .append(" | $").append(String.format("%.5f", v1))
          .append(" | $").append(String.format("%.5f", v2))
          .append(" | ").append(computePercentChange(v1, v2, false)).append(" |\n");
    }

    private static void appendQualityRow(StringBuilder sb, String metric, double v1, double v2) {
        sb.append("| ").append(metric)
          .append(" | ").append(String.format("%.0f%%", v1 * 100))
          .append(" | ").append(String.format("%.0f%%", v2 * 100))
          .append(" | ").append(computePercentChange(v1, v2, true)).append(" |\n");
    }

    private static void appendPerQueryTable(
            StringBuilder sb,
            List<EvaluationMetrics> v2Results,
            Map<String, V1Baseline> baseline) {
        sb.append("## Per-Query Results\n\n");
        sb.append("| Query | v1 Cost | v2 Cost | v1 Status | v2 Status | v1 OK | v2 OK |\n");
        sb.append("|-------|---------|---------|-----------|-----------|-------|-------|\n");

        for (EvaluationMetrics m : v2Results) {
            V1Baseline b = baseline.get(m.caseId());
            String v1Cost   = b != null ? "$" + String.format("%.5f", b.estimatedCostUsd()) : "N/A";
            String v2Cost   = "$" + String.format("%.5f", m.estimatedCostUsd());
            String v1Status = b != null ? b.status() : "N/A";
            String v2Status = m.responseStatus();
            String v1Ok     = b != null ? (b.jsonValid() ? "pass" : "FAIL") : "N/A";
            String v2Ok     = m.allQualityGatesPassed() ? "pass" : "FAIL";

            sb.append("| ").append(truncate(m.query(), 40))
              .append(" | ").append(v1Cost)
              .append(" | ").append(v2Cost)
              .append(" | ").append(v1Status)
              .append(" | ").append(v2Status)
              .append(" | ").append(v1Ok)
              .append(" | ").append(v2Ok)
              .append(" |\n");
        }
        sb.append("\n");
    }

    private static void appendDetailedV2Table(StringBuilder sb, List<EvaluationMetrics> v2Results) {
        sb.append("## Detailed v2 Token Breakdown\n\n");
        sb.append("| Case ID | Input | Output | Cache Write | Cache Read | Total | Latency (ms) | Cost (USD) |\n");
        sb.append("|---------|-------|--------|-------------|------------|-------|--------------|------------|\n");

        for (EvaluationMetrics m : v2Results) {
            sb.append("| ").append(m.caseId())
              .append(" | ").append(m.inputTokens())
              .append(" | ").append(m.outputTokens())
              .append(" | ").append(m.cacheWriteTokens())
              .append(" | ").append(m.cacheReadTokens())
              .append(" | ").append(m.totalTokens())
              .append(" | ").append(m.latencyMs())
              .append(" | $").append(String.format("%.5f", m.estimatedCostUsd()))
              .append(" |\n");
        }
        sb.append("\n");
    }

    private static void appendFailureLog(StringBuilder sb, List<EvaluationMetrics> v2Results) {
        List<EvaluationMetrics> failures = v2Results.stream()
                .filter(EvaluationMetrics::hasError)
                .collect(Collectors.toList());

        sb.append("## Failures\n\n");
        if (failures.isEmpty()) {
            sb.append("No failures — all cases completed successfully.\n\n");
            return;
        }

        for (EvaluationMetrics f : failures) {
            sb.append("### ").append(f.caseId()).append("\n");
            sb.append("- **Query:** ").append(f.query()).append("\n");
            sb.append("- **Error:** ").append(f.errorMessage()).append("\n");
            if (f.rawResponse() != null && !f.rawResponse().isBlank()) {
                sb.append("- **Raw response (first 200 chars):** `")
                  .append(truncate(f.rawResponse(), 200)).append("`\n");
            }
            sb.append("\n");
        }
    }

    private static void appendFooter(StringBuilder sb) {
        sb.append("---\n");
        sb.append("_Report generated by `EvaluationReportGenerator` — studioAI prompt evaluation framework._\n");
    }

    // -----------------------------------------------------------------------
    // Aggregate computation
    // -----------------------------------------------------------------------

    private static AggregateSummary computeV2Summary(List<EvaluationMetrics> results) {
        if (results.isEmpty()) {
            return new AggregateSummary(0, 0, 0, 0.0, 0, 1.0);
        }
        List<EvaluationMetrics> successful = results.stream()
                .filter(m -> !m.hasError())
                .collect(Collectors.toList());
        if (successful.isEmpty()) {
            return new AggregateSummary(0, 0, 0, 0.0, 0, 0.0);
        }

        double avgInput   = successful.stream().mapToInt(EvaluationMetrics::inputTokens).average().orElse(0);
        double avgOutput  = successful.stream().mapToInt(EvaluationMetrics::outputTokens).average().orElse(0);
        double avgTotal   = successful.stream().mapToInt(EvaluationMetrics::totalTokens).average().orElse(0);
        double avgCost    = successful.stream().mapToDouble(EvaluationMetrics::estimatedCostUsd).average().orElse(0);
        double avgLatency = successful.stream().mapToLong(EvaluationMetrics::latencyMs).average().orElse(0);
        double jsonRate   = results.stream().mapToInt(m -> m.jsonValid() ? 1 : 0).average().orElse(0);

        return new AggregateSummary(avgInput, avgOutput, avgTotal, avgCost, avgLatency, jsonRate);
    }

    private record AggregateSummary(
            double avgInputTokens, double avgOutputTokens, double avgTotalTokens,
            double avgCostUsd, double avgLatencyMs, double jsonValidRate) {
    }

    // -----------------------------------------------------------------------
    // Baseline loading
    // -----------------------------------------------------------------------

    private static Map<String, V1Baseline> loadBaseline(String provider) {
        try (InputStream is = Thread.currentThread()
                .getContextClassLoader()
                .getResourceAsStream(V1_BASELINE_RESOURCE)) {
            if (is == null) {
                LOGGER.warn("v1-baseline.json not found — comparison columns will show N/A");
                return Map.of();
            }
            JsonNode root = new ObjectMapper().readTree(is);
            return buildBaselineMap(root, provider);
        } catch (IOException e) {
            LOGGER.error("Failed to read v1 baseline: {}", e.getMessage());
            return Map.of();
        }
    }

    private static Map<String, V1Baseline> buildBaselineMap(JsonNode root, String provider) {
        JsonNode entries = root.path("entries");
        if (!entries.isArray()) {
            return Map.of();
        }
        java.util.Map<String, V1Baseline> map = new java.util.LinkedHashMap<>();
        for (JsonNode entry : entries) {
            String entryProvider = entry.path("provider").asText("");
            if (!provider.equalsIgnoreCase(entryProvider)) {
                continue;
            }
            String id = entry.path("id").asText(null);
            if (id == null) {
                continue;
            }
            map.put(id, new V1Baseline(
                    entry.path("estimatedCostUsd").asDouble(0),
                    entry.path("inputTokens").asInt(0),
                    entry.path("outputTokens").asInt(0),
                    entry.path("status").asText("UNKNOWN"),
                    entry.path("jsonValid").asBoolean(false),
                    entry.path("latencyMs").asLong(0)
            ));
        }
        return java.util.Collections.unmodifiableMap(map);
    }

    private static V1AggregateSummary loadV1AggregateSummary(String provider) {
        try (InputStream is = Thread.currentThread()
                .getContextClassLoader()
                .getResourceAsStream(V1_BASELINE_RESOURCE)) {
            if (is == null) {
                return new V1AggregateSummary(0, 0, 0, 0, 0, 0);
            }
            JsonNode root = new ObjectMapper().readTree(is);
            JsonNode agg  = root.path("aggregateSummary");
            return new V1AggregateSummary(
                    agg.path("avgInputTokens").asDouble(0),
                    agg.path("avgOutputTokens").asDouble(0),
                    agg.path("avgInputTokens").asDouble(0) + agg.path("avgOutputTokens").asDouble(0),
                    agg.path("avgCostUsd").asDouble(0),
                    agg.path("avgLatencyMs").asDouble(0),
                    agg.path("jsonValidRate").asDouble(1)
            );
        } catch (IOException e) {
            LOGGER.warn("Could not load v1 aggregate summary: {}", e.getMessage());
            return new V1AggregateSummary(0, 0, 0, 0, 0, 0);
        }
    }

    private record V1AggregateSummary(
            double avgInputTokens, double avgOutputTokens, double avgTotalTokens,
            double avgCostUsd, double avgLatencyMs, double jsonValidRate) {
    }

    private record V1Baseline(
            double estimatedCostUsd,
            int inputTokens,
            int outputTokens,
            String status,
            boolean jsonValid,
            long latencyMs) {
    }

    // -----------------------------------------------------------------------
    // IO
    // -----------------------------------------------------------------------

    private static void writeReport(String markdown) {
        Path outputPath = Path.of(REPORT_OUTPUT_PATH);
        try {
            Files.createDirectories(outputPath.getParent());
            Files.writeString(outputPath, markdown);
            LOGGER.info("Evaluation report written to: {}", outputPath.toAbsolutePath());
        } catch (IOException e) {
            LOGGER.error("Failed to write evaluation report to {}: {}", REPORT_OUTPUT_PATH, e.getMessage());
        }
    }

    // -----------------------------------------------------------------------
    // Formatting helpers
    // -----------------------------------------------------------------------

    private static String formatNumber(double value) {
        if (value == 0) {
            return "N/A";
        }
        return String.format("%.0f", value);
    }

    private static String computePercentChange(double v1, double v2, boolean higherIsBetter) {
        if (v1 == 0) {
            return "N/A";
        }
        double pct = ((v2 - v1) / v1) * 100.0;
        String sign = pct > 0 ? "+" : "";
        String label = String.format("%s%.0f%%", sign, pct);
        if (pct == 0) {
            return "=";
        }
        boolean improved = higherIsBetter ? pct > 0 : pct < 0;
        return improved ? label + " (better)" : label + " (worse)";
    }

    private static String truncate(String s, int maxLen) {
        if (s == null) {
            return "";
        }
        if (s.length() <= maxLen) {
            return s;
        }
        return s.substring(0, maxLen - 3) + "...";
    }
}
