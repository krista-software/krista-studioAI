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

package app.krista.extensions.ai.studio_ai.cost;

import app.krista.extension.executor.Invoker;
import app.krista.extensions.ai.studio_ai.service.TelemetryService;
import app.krista.ksdk.workspace.Workspace;
import com.google.gson.Gson;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.common.AttributesBuilder;
import io.opentelemetry.api.logs.Severity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;

/**
 * Utility class that emits step-generation LLM cost-tracking telemetry to SigNoz.
 *
 * <p>This emitter is dedicated to the Phase-1 / Phase-2 step-generation pipeline. It is
 * intentionally kept separate from {@code ContentGenerationTelemetryEmitter} (titles,
 * descriptions, icons) and {@code SolveAProblemTelemetryEmitter} (Solve A Problem catalog
 * request) so that each flow lands in its own SigNoz log stream.
 *
 * <p>Emission is always fire-and-forget: any exception is caught and logged so that
 * telemetry failures can never propagate back into the main request flow.
 *
 * <p>This class is stateless and thread-safe; all public methods are static.
 */
public final class StepGenerationTelemetryEmitter {

    private static final Logger LOGGER = LoggerFactory.getLogger(StepGenerationTelemetryEmitter.class);

    private static final String LOG_NAME = "step-generation";
    private static final String COUNTER_NAME = "total-step-generation-llm-requests";
    private static final String COUNTER_DESCRIPTION = "Total step generation LLM requests with cost tracking";
    private static final String COUNTER_UNIT = "1";
    private static final String LOG_BODY = "Step generation LLM cost tracking";

    private StepGenerationTelemetryEmitter() {
    }

    /**
     * Emits a log record and a counter to SigNoz for the given LLM metrics report.
     *
     * @param llmMetrics the report map produced by {@link LLMCostTracker#generateReport(String)};
     *                   a {@code null} or empty map is silently ignored
     * @param status     the terminal job status, e.g. {@code "COMPLETE"} or {@code "FAILED"}
     * @param invoker    the extension invoker (for invoker id/name); may be {@code null}
     * @param workspace  the workspace (for workspace id/name); may be {@code null}
     */
    @SuppressWarnings("unchecked")
    public static void emit(Map<String, Object> llmMetrics, String status,
                            Invoker invoker, Workspace workspace) {

        try {
            if (llmMetrics == null || llmMetrics.isEmpty()) {
                LOGGER.debug("No llmMetrics to emit for status={}", status);
                return;
            }

            AttributesBuilder builder = Attributes.builder();

            builder.put("status", status);

            // Workspace context (captured from report — stored at job creation time)
            putString(builder, llmMetrics, "workspaceId");
            putString(builder, llmMetrics, "workspaceName");

            // Invoker context
            if (invoker != null) {
                try {
                    String invId = invoker.getInvokerId();
                    if (invId != null) {
                        builder.put("invokerId", invId);
                    }
                } catch (Exception e) {
                    LOGGER.debug("Could not get invokerId for telemetry: {}", e.getMessage());
                }
                try {
                    String invName = invoker.getInvokerName();
                    if (invName != null) {
                        builder.put("invokerName", invName);
                    }
                } catch (Exception e) {
                    LOGGER.debug("Could not get invokerName for telemetry: {}", e.getMessage());
                }
            }

            // String fields
            putString(builder, llmMetrics, "jobId");
            putString(builder, llmMetrics, "stepType");
            putString(builder, llmMetrics, "stepTypeName");
            putString(builder, llmMetrics, "provider");
            putString(builder, llmMetrics, "conversationId");
            putString(builder, llmMetrics, "conversationName");
            putString(builder, llmMetrics, "originalQuery");
            putString(builder, llmMetrics, "confirmedQuery");

            // Long (token / timing) fields
            putLong(builder, llmMetrics, "totalCalls");
            putLong(builder, llmMetrics, "totalInputTokens");
            putLong(builder, llmMetrics, "totalOutputTokens");
            putLong(builder, llmMetrics, "totalCacheWriteTokens");
            putLong(builder, llmMetrics, "totalCacheReadTokens");
            putLong(builder, llmMetrics, "totalDurationMs");

            // Cost fields nested under "estimatedCost"
            Object estimatedCostObj = llmMetrics.get("estimatedCost");
            if (estimatedCostObj instanceof Map<?, ?> rawCostMap) {
                Map<String, Object> estimatedCost = (Map<String, Object>) rawCostMap;
                putDouble(builder, estimatedCost, "inputCost");
                putDouble(builder, estimatedCost, "outputCost");
                putDouble(builder, estimatedCost, "cacheWriteCost");
                putDouble(builder, estimatedCost, "cacheReadCost");
                putDouble(builder, estimatedCost, "totalCost");
            }

            // Breakdown serialised as a JSON string for detailed analysis in SigNoz
            Object breakdown = llmMetrics.get("breakdown");
            if (breakdown != null) {
                builder.put("breakdown", new Gson().toJson(breakdown));
            }

            Attributes attributes = builder.build();
            LOGGER.info("step-generation-llm-cost: SigNoz Attributes: {}", attributes);

            TelemetryService telemetry = TelemetryService.getInstance();

            telemetry.recordLog(
                    LOG_NAME,
                    Severity.INFO,
                    LOG_BODY,
                    attributes);

            telemetry.recordCounter(
                    COUNTER_NAME,
                    COUNTER_DESCRIPTION,
                    COUNTER_UNIT,
                    1,
                    attributes);

            LOGGER.info("[TELEMETRY] ✓ llmMetrics emitted to SigNoz for job: {}, status: {}", llmMetrics.get("jobId"), status);

        } catch (Throwable e) {
            // Catch Throwable (not just Exception) to handle NoClassDefFoundError when
            // TelemetryAccess is not on the runtime classpath. Telemetry must never crash the main flow.
            LOGGER.error("[TELEMETRY] ✗ Failed to emit llmMetrics to SigNoz for job: {}, status: {}, error: {}",
                    llmMetrics != null ? llmMetrics.get("jobId") : "unknown", status, e);
        }
    }

    // ---------------------------------------------------------------------------
    // Private helpers — mirror the pattern in the platform reference implementation
    // ---------------------------------------------------------------------------

    private static void putString(AttributesBuilder builder, Map<String, Object> map, String key) {
        Object value = map.get(key);
        if (value != null) {
            builder.put(key, value.toString());
        }
    }

    private static void putLong(AttributesBuilder builder, Map<String, Object> map, String key) {
        Object value = map.get(key);
        if (value != null) {
            try {
                builder.put(key, ((Number) value).longValue());
            } catch (ClassCastException e) {
                builder.put(key, Long.parseLong(value.toString()));
            }
        }
    }

    private static void putDouble(AttributesBuilder builder, Map<String, Object> map, String key) {
        Object value = map.get(key);
        if (value != null) {
            try {
                builder.put(key, ((Number) value).doubleValue());
            } catch (ClassCastException e) {
                builder.put(key, Double.parseDouble(value.toString()));
            }
        }
    }
}
