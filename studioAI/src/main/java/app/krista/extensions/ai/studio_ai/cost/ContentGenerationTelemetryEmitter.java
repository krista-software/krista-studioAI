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
 * Utility class that emits per-call content-generation telemetry to SigNoz.
 *
 * <p>Each individual LLM call during content generation (title, description, or icon) should
 * produce exactly one telemetry event via {@link #emit(ContentGenerationEvent)}.
 *
 * <p>Emission is always fire-and-forget: any exception is caught and logged so that
 * telemetry failures can never propagate back into the main request flow.
 *
 * <p>This class is stateless and thread-safe; all public methods are static.
 */
public final class ContentGenerationTelemetryEmitter {

    private static final Logger LOGGER = LoggerFactory.getLogger(ContentGenerationTelemetryEmitter.class);

    private static final String LOG_NAME = "content-generation-response";
    private static final String COUNTER_NAME = "total-content-generation-llm-requests";
    private static final String COUNTER_DESCRIPTION = "Total content generation LLM requests";
    private static final String COUNTER_UNIT = "1";
    private static final String LOG_BODY = "Content generation LLM call";

    private ContentGenerationTelemetryEmitter() {
    }

    /**
     * Emits a log record and a counter to SigNoz for the given content generation event.
     *
     * <p>A {@code null} event is silently ignored. Any emission error is caught and logged —
     * it will never propagate to the caller.
     *
     * @param event the content generation event to emit; {@code null} is silently ignored
     */
    public static void emit(ContentGenerationEvent event) {

        try {
            if (event == null) {
                LOGGER.debug("[TELEMETRY] ContentGenerationEvent is null, skipping emission");
                return;
            }

            AttributesBuilder builder = Attributes.builder();

            putStringIfPresent(builder, "contentType", event.contentType());
            putStringIfPresent(builder, "workspaceId", event.workspaceId());
            putStringIfPresent(builder, "workspaceName", event.workspaceName());
            putStringIfPresent(builder, "invokerId", event.invokerId());
            putStringIfPresent(builder, "invokerName", event.invokerName());
            putStringIfPresent(builder, "provider", event.provider());
            putStringIfPresent(builder, "status", event.status());
            putStringIfPresent(builder, "errorMessage", event.errorMessage());

            builder.put("durationMs", event.durationMs());
            builder.put("inputTokens", event.inputTokens());
            builder.put("outputTokens", event.outputTokens());
            builder.put("cacheReadTokens", event.cacheReadTokens());
            builder.put("cacheWriteTokens", event.cacheWriteTokens());
            builder.put("inputCost", event.inputCost());
            builder.put("outputCost", event.outputCost());
            builder.put("imageCost", event.imageCost());
            builder.put("totalCost", event.totalCost());
            builder.put("inputCharacters", event.inputCharacters());
            builder.put("outputCharacters", event.outputCharacters());
            builder.put("eventTime", event.eventTime());

            Attributes attributes = builder.build();
            LOGGER.info("[TELEMETRY] content-generation: contentType={}, status={}, durationMs={}, provider={}",
                    event.contentType(), event.status(), event.durationMs(), event.provider());

            TelemetryService telemetry = TelemetryService.getInstance();

            telemetry.recordLog(LOG_NAME, Severity.INFO, LOG_BODY, attributes);

            telemetry.recordCounter(COUNTER_NAME, COUNTER_DESCRIPTION, COUNTER_UNIT, 1, attributes);

            LOGGER.info("[TELEMETRY] ✓ ContentGenerationEvent emitted to SigNoz: contentType={}, status={}",
                    event.contentType(), event.status());

        } catch (Throwable e) {
            // Catch Throwable (not just Exception) to handle NoClassDefFoundError when
            // TelemetryAccess is not on the runtime classpath. Telemetry must never crash the main flow.
            LOGGER.error("[TELEMETRY] ✗ Failed to emit ContentGenerationEvent to SigNoz: contentType={}, error={}",
                    event != null ? event.contentType() : "unknown", e.getMessage(), e);
        }
    }

    // ---------------------------------------------------------------------------
    // Private helpers
    // ---------------------------------------------------------------------------

    private static void putStringIfPresent(AttributesBuilder builder, String key, String value) {
        if (value != null && !value.isBlank()) {
            builder.put(key, value);
        }
    }
}
