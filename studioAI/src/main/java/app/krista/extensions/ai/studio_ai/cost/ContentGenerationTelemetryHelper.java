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

import app.krista.extensions.ai.studio_ai.service.ImageGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Convenience helper that wraps individual content-generation calls with timing,
 * cost tracking, and fires a {@link ContentGenerationTelemetryEmitter telemetry event}
 * after each one.
 *
 * <p>Each call creates a short-lived ephemeral {@link LLMCostTracker} job so that the
 * underlying {@code ClaudeService} / {@code OpenAiService} token-recording path is active.
 * After the LLM call completes the ephemeral job is harvested for its report and cleaned up.
 *
 * <p>Usage pattern:
 * <pre>{@code
 * String title = ContentGenerationTelemetryHelper.timed(
 *         "CONVERSATION_TITLE",
 *         ctx,
 *         promptLength,
 *         generator::generateConversationTitle);
 * }</pre>
 *
 * <p>This class is stateless and thread-safe; all public methods are static.
 */
public final class ContentGenerationTelemetryHelper {

    private static final Logger LOGGER = LoggerFactory.getLogger(ContentGenerationTelemetryHelper.class);


    private ContentGenerationTelemetryHelper() {
    }

    /**
     * Executes a text-generation supplier, times it, captures real token counts via
     * {@link LLMCostTracker}, and fires a telemetry event.
     *
     * @param contentType   telemetry content-type label (e.g. {@code "CONVERSATION_TITLE"})
     * @param ctx           workspace / invoker identity captured at the entry point
     * @param inputChars    character length of the prompt / context passed to the LLM
     * @param generation    supplier that performs the LLM call and returns the output string
     * @return the value produced by {@code generation}, or {@code null} if an exception is thrown
     *         (the exception is re-thrown after telemetry is emitted)
     */
    public static String timed(String contentType,
                                ContentGenerationContext ctx,
                                int inputChars,
                                Supplier<String> generation) {

        String tempJobId = "content-gen-" + UUID.randomUUID();
        beginTracking(tempJobId, contentType);

        long startMs = System.currentTimeMillis();
        String output = null;
        String errorMessage = null;
        Exception caughtException = null;

        try {
            output = generation.get();
        } catch (Exception e) {
            errorMessage = rootCauseMessage(e);
            caughtException = e;
            LOGGER.warn("[TELEMETRY] Content generation failed for contentType={}: {}", contentType, e.getMessage());
        } finally {
            LLMCostTracker.clearCurrentJob();
        }

        long durationMs = System.currentTimeMillis() - startMs;
        Map<String, Object> report = harvestReport(tempJobId);
        emitTextEvent(contentType, ctx, inputChars, output, durationMs, errorMessage, report);

        if (caughtException != null) {
            throwUnchecked(caughtException);
        }
        return output;
    }

    /**
     * Executes an image-generation supplier, times it, and fires a telemetry event.
     * Image calls do not go through the LLM service token-recording path, so token
     * counts are always 0. The provider label and {@code imageCost} come from
     * {@link ImageGenerator#modelName()} / {@link ImageGenerator#imageCostUsd()},
     * so a model change is reflected automatically.
     *
     * <p>A short-lived ephemeral tracker job is still created and cleaned up to keep the
     * lifecycle pattern consistent, even though it will record no calls.
     *
     * @param contentType   telemetry content-type label (e.g. {@code "CONVERSATION_ICON"})
     * @param ctx           workspace / invoker identity captured at the entry point
     * @param inputChars    character length of the image prompt sent to DALL-E
     * @param generation    supplier that performs the DALL-E call and returns the media ID
     * @return the media ID produced by {@code generation}
     */
    public static String timedIcon(String contentType,
                                   ContentGenerationContext ctx,
                                   int inputChars,
                                   Supplier<String> generation) {

        String tempJobId = "content-gen-" + UUID.randomUUID();
        beginTracking(tempJobId, contentType);

        long startMs = System.currentTimeMillis();
        String mediaId = null;
        String errorMessage = null;
        Exception caughtException = null;

        try {
            mediaId = generation.get();
        } catch (Exception e) {
            errorMessage = rootCauseMessage(e);
            caughtException = e;
            LOGGER.warn("[TELEMETRY] Icon generation failed for contentType={}: {}", contentType, e.getMessage());
        } finally {
            LLMCostTracker.clearCurrentJob();
        }

        long durationMs = System.currentTimeMillis() - startMs;
        harvestReport(tempJobId);  // no-op for DALL-E; cleans up the ephemeral context
        emitIconEvent(contentType, ctx, inputChars, durationMs, errorMessage);

        if (caughtException != null) {
            throwUnchecked(caughtException);
        }
        return mediaId;
    }

    // ---------------------------------------------------------------------------
    // Tracker lifecycle helpers
    // ---------------------------------------------------------------------------

    /**
     * Initialises an ephemeral cost-tracking job and activates it on the current thread.
     * Must be matched by a {@link LLMCostTracker#clearCurrentJob()} call in a {@code finally} block.
     */
    private static void beginTracking(String tempJobId, String contentType) {
        try {
            LLMCostTracker.startTracking(tempJobId, contentType);
            LLMCostTracker.setCurrentJob(tempJobId);
            LLMCostTracker.setCallType(LLMCallType.CONTENT_GENERATION);
        } catch (Exception e) {
            LOGGER.warn("[TELEMETRY] LLMCostTracker setup failed for job {}: {}", tempJobId, e.getMessage());
        }
    }

    /**
     * Generates and returns the cost report for the ephemeral job, then cleans up its registry entry.
     * Returns an empty map if anything goes wrong — callers treat this as fire-and-forget.
     */
    private static Map<String, Object> harvestReport(String tempJobId) {
        try {
            Map<String, Object> report = LLMCostTracker.generateReport(tempJobId);
            LLMCostTracker.cleanup(tempJobId);
            return report;
        } catch (Exception e) {
            LOGGER.warn("[TELEMETRY] Failed to generate cost report for job {}: {}", tempJobId, e.getMessage());
            LLMCostTracker.cleanup(tempJobId);
            return Collections.emptyMap();
        }
    }

    // ---------------------------------------------------------------------------
    // Event emitters
    // ---------------------------------------------------------------------------

    private static void emitTextEvent(String contentType, ContentGenerationContext ctx,
                                       int inputChars, String output,
                                       long durationMs, String errorMessage,
                                       Map<String, Object> report) {

        double inputCost      = extractCostDouble(report, "inputCost");
        double outputCost     = extractCostDouble(report, "outputCost");
        double cacheWriteCost = extractCostDouble(report, "cacheWriteCost");
        double cacheReadCost  = extractCostDouble(report, "cacheReadCost");
        double totalCost      = extractCostDouble(report, "totalCost");

        ContentGenerationEvent event = ContentGenerationEvent.builder()
                .contentType(contentType)
                .workspaceId(ctx != null ? ctx.workspaceId() : null)
                .workspaceName(ctx != null ? ctx.workspaceName() : null)
                .invokerId(ctx != null ? ctx.invokerId() : null)
                .invokerName(ctx != null ? ctx.invokerName() : null)
                .provider(extractProvider(report, ctx))
                .status(errorMessage == null ? "COMPLETE" : "FAILED")
                .errorMessage(errorMessage)
                .durationMs(durationMs)
                .inputTokens(extractLong(report, "totalInputTokens"))
                .outputTokens(extractLong(report, "totalOutputTokens"))
                .cacheReadTokens(extractLong(report, "totalCacheReadTokens"))
                .cacheWriteTokens(extractLong(report, "totalCacheWriteTokens"))
                .inputCost(inputCost + cacheWriteCost)
                .outputCost(outputCost)
                .imageCost(0)
                .totalCost(totalCost)
                .inputCharacters(inputChars)
                .outputCharacters(output != null ? output.length() : 0)
                .eventTime(System.currentTimeMillis())
                .build();

        ContentGenerationTelemetryEmitter.emit(event);
    }

    private static void emitIconEvent(String contentType, ContentGenerationContext ctx,
                                       int inputChars, long durationMs, String errorMessage) {

        ContentGenerationEvent event = ContentGenerationEvent.builder()
                .contentType(contentType)
                .workspaceId(ctx != null ? ctx.workspaceId() : null)
                .workspaceName(ctx != null ? ctx.workspaceName() : null)
                .invokerId(ctx != null ? ctx.invokerId() : null)
                .invokerName(ctx != null ? ctx.invokerName() : null)
                .provider(ImageGenerator.modelName().toUpperCase(Locale.ROOT))
                .status(errorMessage == null ? "COMPLETE" : "FAILED")
                .errorMessage(errorMessage)
                .durationMs(durationMs)
                .inputTokens(0)
                .outputTokens(0)
                .cacheReadTokens(0)
                .cacheWriteTokens(0)
                .inputCost(0)
                .outputCost(0)
                .imageCost(errorMessage == null ? ImageGenerator.imageCostUsd() : 0)
                .inputCharacters(inputChars)
                .outputCharacters(0)
                .eventTime(System.currentTimeMillis())
                .build();

        ContentGenerationTelemetryEmitter.emit(event);
    }

    // ---------------------------------------------------------------------------
    // Report extraction helpers
    // ---------------------------------------------------------------------------

    /**
     * Safely extracts a {@code long} value from the report map.
     * Returns 0 if the key is absent or the value cannot be cast.
     */
    private static long extractLong(Map<String, Object> report, String key) {
        if (report == null) {
            return 0L;
        }
        Object val = report.get(key);
        if (val instanceof Number n) {
            return n.longValue();
        }
        return 0L;
    }

    /**
     * Safely extracts a {@code double} cost value from the nested {@code estimatedCost} map
     * inside the report. Returns 0.0 if absent or unparseable.
     */
    @SuppressWarnings("unchecked")
    private static double extractCostDouble(Map<String, Object> report, String costKey) {
        if (report == null) {
            return 0.0;
        }
        Object costSection = report.get("estimatedCost");
        if (!(costSection instanceof Map)) {
            return 0.0;
        }
        Object val = ((Map<String, Object>) costSection).get(costKey);
        if (val instanceof Number n) {
            return n.doubleValue();
        }
        return 0.0;
    }

    /**
     * Resolves the provider string from the report if available, falling back to
     * {@link ContentGenerationContext#provider()} for cases where the tracker captured nothing.
     */
    private static String extractProvider(Map<String, Object> report, ContentGenerationContext ctx) {
        if (report != null) {
            Object val = report.get("provider");
            if (val instanceof String s && !s.isBlank() && !"UNKNOWN".equals(s)) {
                return s;
            }
        }
        return ctx != null ? ctx.provider() : null;
    }

    // ---------------------------------------------------------------------------
    // Exception re-throw helper
    // ---------------------------------------------------------------------------

    /**
     * Re-throws any exception as unchecked, bypassing the compiler's checked-exception rules.
     * This preserves the original exception type (including checked exceptions) without wrapping.
     */
    @SuppressWarnings("unchecked")
    private static <T extends Throwable> void throwUnchecked(Throwable t) throws T {
        throw (T) t;
    }

    /**
     * Returns the deepest root-cause message for telemetry, so the failure-reason attribute
     * reflects the actual error (e.g. rate limit, timeout, auth) rather than the generic
     * user-facing message ("Unable to process your request...") that {@code LLMService}
     * wraps it in. Falls back to the exception's simple class name when no message is present.
     */
    private static String rootCauseMessage(Throwable t) {

        if (t == null) {
            return null;
        }
        Throwable cause = t;
        while (cause.getCause() != null && cause.getCause() != cause) {
            cause = cause.getCause();
        }
        return cause.getMessage() != null ? cause.getMessage() : cause.getClass().getSimpleName();
    }
}
