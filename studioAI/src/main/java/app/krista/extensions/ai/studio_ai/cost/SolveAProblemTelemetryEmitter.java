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

import app.krista.extensions.ai.studio_ai.service.TelemetryService;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.common.AttributesBuilder;
import io.opentelemetry.api.logs.Severity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Utility class that emits Solve A Problem telemetry to SigNoz.
 *
 * <p>This emitter is dedicated to the Solve A Problem catalog request and is intentionally
 * kept separate from {@code StepGenerationTelemetryEmitter} (step generation) and
 * {@code ContentGenerationTelemetryEmitter} (titles / descriptions / icons). The log name
 * and counter name below ensure the events land in their own SigNoz stream.
 *
 * <p>Emission is always fire-and-forget: any exception is caught and logged so that
 * telemetry failures can never propagate back into the main request flow.
 *
 * <p>This class is stateless and thread-safe; all public methods are static.
 */
public final class SolveAProblemTelemetryEmitter {

    private static final Logger LOGGER = LoggerFactory.getLogger(SolveAProblemTelemetryEmitter.class);

    private static final String LOG_NAME = "solve-a-problem-response";
    private static final String COUNTER_NAME = "total-solve-a-problem-llm-requests";
    private static final String COUNTER_DESCRIPTION = "Total Solve A Problem LLM requests with cost tracking";
    private static final String COUNTER_UNIT = "1";
    private static final String LOG_BODY = "Solve A Problem response";

    private SolveAProblemTelemetryEmitter() {
    }

    /**
     * Emits a log record and a counter to SigNoz for the given Solve A Problem event.
     *
     * <p>A {@code null} event is silently ignored. Any emission error is caught and logged —
     * it will never propagate to the caller.
     *
     * @param event the Solve A Problem event to emit; {@code null} is silently ignored
     */
    public static void emit(SolveAProblemEvent event) {

        try {
            if (event == null) {
                LOGGER.debug("[TELEMETRY] SolveAProblemEvent is null, skipping emission");
                return;
            }

            Attributes attributes = buildAttributes(event);

            LOGGER.info("[TELEMETRY] solve-a-problem: eventId={}, processingType={}, executionPath={}, status={}, durationMs={}",
                    event.eventId(), event.processingType(), event.executionPath(), event.status(), event.totalDurationMs());
            LOGGER.info("solve-a-problem-response: SigNoz Attributes: {}", attributes);

            TelemetryService telemetry = TelemetryService.getInstance();

            telemetry.recordLog(LOG_NAME, Severity.INFO, LOG_BODY, attributes);

            telemetry.recordCounter(COUNTER_NAME, COUNTER_DESCRIPTION, COUNTER_UNIT, 1, attributes);

            LOGGER.info("[TELEMETRY] ✓ SolveAProblemEvent emitted to SigNoz for eventId: {}, processingType: {}, status: {}",
                    event.eventId(), event.processingType(), event.status());

        } catch (Throwable e) {
            // Catch Throwable (not just Exception) to handle NoClassDefFoundError when
            // TelemetryAccess is not on the runtime classpath. Telemetry must never crash the main flow.
            LOGGER.error("[TELEMETRY] ✗ Failed to emit SolveAProblemEvent to SigNoz: eventId={}, error={}",
                    event != null ? event.eventId() : "unknown", e.getMessage(), e);
        }
    }

    private static Attributes buildAttributes(SolveAProblemEvent event) {

        AttributesBuilder builder = Attributes.builder();

        putStringIfPresent(builder, "eventId", event.eventId());
        putStringIfPresent(builder, "workspaceId", event.workspaceId());
        putStringIfPresent(builder, "workspaceName", event.workspaceName());
        putStringIfPresent(builder, "invokerId", event.invokerId());
        putStringIfPresent(builder, "invokerName", event.invokerName());
        putStringIfPresent(builder, "activeUser", event.activeUser());
        putStringIfPresent(builder, "processingType", event.processingType());
        putStringIfPresent(builder, "executionPath", event.executionPath());
        putStringIfPresent(builder, "provider", event.provider());
        putStringIfPresent(builder, "model", event.model());
        putStringIfPresent(builder, "aiAssist", event.aiAssist());
        putStringIfPresent(builder, "status", event.status());
        putStringIfPresent(builder, "explanation", event.explanation());
        putStringIfPresent(builder, "breakdown", event.breakdown());
        putStringIfPresent(builder, "conversationId", event.conversationId());
        putStringIfPresent(builder, "conversationName", event.conversationName());
        putStringIfPresent(builder, "stepId", event.stepId());
        putStringIfPresent(builder, "stepName", event.stepName());
        putStringIfPresent(builder, "output", event.output());
        putStringIfPresent(builder, "input", event.input());
        builder.put("inputTruncated", event.inputTruncated());

        builder.put("confidenceScore", event.confidenceScore());
        builder.put("eventTime", event.eventTime());
        builder.put("totalDurationMs", event.totalDurationMs());
        builder.put("totalCalls", event.totalCalls());
        builder.put("totalInputTokens", event.totalInputTokens());
        builder.put("totalOutputTokens", event.totalOutputTokens());
        builder.put("totalCacheWriteTokens", event.totalCacheWriteTokens());
        builder.put("totalCacheReadTokens", event.totalCacheReadTokens());
        builder.put("inputCost", event.inputCost());
        builder.put("outputCost", event.outputCost());
        builder.put("cacheWriteCost", event.cacheWriteCost());
        builder.put("cacheReadCost", event.cacheReadCost());
        builder.put("totalCost", event.totalCost());

        return builder.build();
    }

    private static void putStringIfPresent(AttributesBuilder builder, String key, String value) {

        if (value != null && !value.isBlank()) {
            builder.put(key, value);
        }
    }
}
