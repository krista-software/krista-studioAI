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

import app.krista.extension.executor.ExtensionResponse;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collections;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Convenience helper that wraps a Solve A Problem extension call with timing,
 * cost tracking, and a single {@link SolveAProblemTelemetryEmitter} event.
 *
 * <p>This helper is dedicated to the Solve A Problem catalog request. It creates a
 * short-lived ephemeral {@link LLMCostTracker} job so that the underlying
 * {@code ClaudeService} / {@code OpenAiService} token-recording path is active during
 * the call. After the call completes the ephemeral job is harvested for its report and
 * cleaned up.
 *
 * <p>Telemetry is fully separated from step generation: events emitted here flow only
 * into the {@code solve-a-problem} log and {@code total-solve-a-problem-requests}
 * counter; they never reach the step-generation streams.
 *
 * <p>Usage pattern:
 * <pre>{@code
 * SolveAProblemTelemetryContext ctx = SolveAProblemTelemetryContext.builder()
 *         .identity(self, workspace)
 *         .fromRequest(query, inputVariables, expectedOutputs, metadataJson)
 *         .build();
 *
 * ExtensionResponse response = SolveAProblemTelemetryHelper.timed(
 *         ctx,
 *         () -> service.solve(query, inputVariables, expectedOutputs));
 * }</pre>
 *
 * <p>This class is stateless and thread-safe; all public methods are static.
 */
public final class SolveAProblemTelemetryHelper {

    private static final Logger LOGGER = LoggerFactory.getLogger(SolveAProblemTelemetryHelper.class);

    private static final String STATUS_SUCCESS = "SUCCESS";
    private static final String STATUS_FAILED = "FAILED";
    private static final String STATUS_INPUT_ERROR = "INPUT_ERROR";
    private static final String UNKNOWN_PATH = "UNKNOWN";

    private SolveAProblemTelemetryHelper() {
    }

    /**
     * Executes the supplied Solve A Problem operation, tracks token / cost usage via
     * {@link LLMCostTracker}, and emits a single {@link SolveAProblemEvent} to SigNoz
     * once the call completes (success or failure).
     *
     * @param ctx      pre-built telemetry context capturing identity + request snapshot + metadata
     * @param supplier the operation that performs the actual solve and returns the outcome
     * @return the {@link ExtensionResponse} produced by {@code supplier}, or an error response
     *         constructed from the caught exception (the exception itself is re-thrown after
     *         telemetry is emitted, so callers can still propagate it normally)
     */
    public static ExtensionResponse timed(SolveAProblemTelemetryContext ctx,
                                          Supplier<SolveAProblemOutcome> supplier) {

        String tempJobId = "solve-a-problem-" + UUID.randomUUID();
        beginTracking(tempJobId, ctx);

        long startMs = System.currentTimeMillis();
        OutcomeCapture capture = new OutcomeCapture();

        try {
            SolveAProblemOutcome outcome = supplier.get();
            capture.recordOutcome(outcome);
        } catch (Exception e) {
            capture.recordException(e);
            LOGGER.warn("[TELEMETRY] Solve A Problem failed for eventId={}: {}", ctx.eventId(), e.getMessage());
        } finally {
            LLMCostTracker.clearCurrentJob();
        }

        long durationMs = System.currentTimeMillis() - startMs;
        Map<String, Object> report = harvestReport(tempJobId);

        emit(ctx, capture, durationMs, report);

        if (capture.exception() != null) {
            throwUnchecked(capture.exception());
        }
        return capture.response();
    }

    // ---------------------------------------------------------------------------
    // Tracker lifecycle helpers
    // ---------------------------------------------------------------------------

    private static void beginTracking(String tempJobId, SolveAProblemTelemetryContext ctx) {

        try {
            LLMCostTracker.startTracking(tempJobId, ctx.processingType());
            LLMCostTracker.setCurrentJob(tempJobId);
            LLMCostTracker.setCallType(LLMCallType.SOLVE_A_PROBLEM);
            LLMCostTracker.setWorkspaceContext(tempJobId, ctx.workspaceId(), ctx.workspaceName());
            LLMCostTracker.setJobMetadata(tempJobId, ctx.conversationId(), ctx.conversationName());
        } catch (Exception e) {
            LOGGER.warn("[TELEMETRY] LLMCostTracker setup failed for solve-a-problem job {}: {}", tempJobId, e.getMessage());
        }
    }

    private static Map<String, Object> harvestReport(String tempJobId) {

        try {
            Map<String, Object> report = LLMCostTracker.generateReport(tempJobId);
            LLMCostTracker.cleanup(tempJobId);
            return report;
        } catch (Exception e) {
            LOGGER.warn("[TELEMETRY] Failed to generate cost report for solve-a-problem job {}: {}", tempJobId, e.getMessage());
            LLMCostTracker.cleanup(tempJobId);
            return Collections.emptyMap();
        }
    }

    // ---------------------------------------------------------------------------
    // Event construction
    // ---------------------------------------------------------------------------

    private static void emit(SolveAProblemTelemetryContext ctx, OutcomeCapture capture,
                             long durationMs, Map<String, Object> report) {

        long outputTokens = extractLong(report, "totalOutputTokens");
        // Capture the full raw LLM response for eval reuse (no size cap): outputVariables,
        // confidenceScore, and explanation. For script responses this includes the script itself.
        String capturedOutput = normalizeOutput(capture.rawOutput());

        SolveAProblemEvent event = SolveAProblemEvent.builder()
                .eventId(ctx.eventId())
                .workspaceId(ctx.workspaceId())
                .workspaceName(ctx.workspaceName())
                .invokerId(ctx.invokerId())
                .invokerName(ctx.invokerName())
                .activeUser(ctx.activeUser())
                .processingType(ctx.processingType())
                .executionPath(capture.executionPath())
                .provider(extractProvider(report))
                .model(extractModel(report))
                .aiAssist(ctx.aiAssist())
                .confidenceScore(capture.confidenceScore())
                .status(capture.status())
                .explanation(resolveExplanation(capture))
                .totalDurationMs(durationMs)
                .totalCalls(extractLong(report, "totalCalls"))
                .totalInputTokens(extractLong(report, "totalInputTokens"))
                .totalOutputTokens(outputTokens)
                .totalCacheWriteTokens(extractLong(report, "totalCacheWriteTokens"))
                .totalCacheReadTokens(extractLong(report, "totalCacheReadTokens"))
                .inputCost(extractCost(report, "inputCost"))
                .outputCost(extractCost(report, "outputCost"))
                .cacheWriteCost(extractCost(report, "cacheWriteCost"))
                .cacheReadCost(extractCost(report, "cacheReadCost"))
                .totalCost(extractCost(report, "totalCost"))
                .breakdown(extractBreakdown(report))
                .conversationId(ctx.conversationId())
                .conversationName(ctx.conversationName())
                .stepId(ctx.stepId())
                .stepName(ctx.stepName())
                .output(capturedOutput)
                .input(ctx.input())
                .inputTruncated(ctx.inputTruncated())
                .build();

        SolveAProblemTelemetryEmitter.emit(event);
    }

    // ---------------------------------------------------------------------------
    // Report extraction helpers
    // ---------------------------------------------------------------------------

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

    @SuppressWarnings("unchecked")
    private static double extractCost(Map<String, Object> report, String costKey) {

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

    private static String extractProvider(Map<String, Object> report) {

        if (report == null) {
            return null;
        }
        Object val = report.get("provider");
        if (val instanceof String s && !s.isBlank() && !"UNKNOWN".equals(s)) {
            return s;
        }
        return null;
    }

    /**
     * Reads the model that handled the call from the cost report. Returns {@code null} when no LLM
     * call was recorded, so the attribute is omitted rather than emitted as an empty string.
     */
    private static String extractModel(Map<String, Object> report) {

        if (report == null) {
            return null;
        }
        Object val = report.get("model");
        if (val instanceof String s && !s.isBlank() && !"UNKNOWN".equals(s)) {
            return s;
        }
        return null;
    }

    /**
     * Returns the raw LLM response verbatim for eval capture — {@code outputVariables},
     * {@code confidenceScore}, and {@code explanation} together. Returns {@code null} when the
     * response is absent, which is the case on paths that fail before the LLM replies.
     */
    private static String normalizeOutput(String rawOutput) {

        if (rawOutput == null || rawOutput.isBlank()) {
            return null;
        }
        return rawOutput.strip();
    }

    /**
     * Resolves the {@code explanation} attribute: on success the model's own explanation field,
     * on failure the captured error message. Falls back to the error message when the response
     * carries no parseable explanation, so the attribute is never silently empty on a failure.
     */
    private static String resolveExplanation(OutcomeCapture capture) {

        if (!STATUS_SUCCESS.equals(capture.status())) {
            return capture.explanation();
        }
        String modelExplanation = extractJsonString(capture.rawOutput(), "explanation");
        return modelExplanation != null ? modelExplanation : capture.explanation();
    }

    /**
     * Reads a single top-level string field out of the raw LLM response JSON.
     * Returns {@code null} if the input is null/blank, unparseable, or the field is not a scalar.
     */
    private static String extractJsonString(String rawOutput, String field) {

        if (rawOutput == null || rawOutput.isBlank()) {
            return null;
        }
        try {
            JsonObject obj = new Gson().fromJson(rawOutput, JsonObject.class);
            JsonElement value = obj != null ? obj.get(field) : null;
            return value != null && value.isJsonPrimitive() ? value.getAsString() : null;
        } catch (Exception e) {
            LOGGER.debug("[TELEMETRY] Could not extract '{}' from LLM response: {}", field, e.getMessage());
            return null;
        }
    }

    private static String extractBreakdown(Map<String, Object> report) {

        if (report == null) {
            return null;
        }
        Object breakdown = report.get("breakdown");
        if (breakdown == null) {
            return null;
        }
        try {
            return new Gson().toJson(breakdown);
        } catch (Exception e) {
            LOGGER.debug("[TELEMETRY] Could not serialise breakdown: {}", e.getMessage());
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private static <T extends Throwable> void throwUnchecked(Throwable t) throws T {

        throw (T) t;
    }

    /**
     * Mutable accumulator that captures the supplier's outcome (or any exception thrown)
     * so that the surrounding {@code timed()} method can build a single event after the
     * try/finally completes.
     */
    private static final class OutcomeCapture {

        private ExtensionResponse response;
        private String executionPath = UNKNOWN_PATH;
        private double confidenceScore;
        private String status = STATUS_SUCCESS;
        private String explanation = "";
        private String rawOutput;
        private String technicalError;
        private Exception exception;

        void recordOutcome(SolveAProblemOutcome outcome) {

            if (outcome == null) {
                this.status = STATUS_FAILED;
                this.explanation = "Outcome was null";
                return;
            }
            this.response = outcome.response();
            this.executionPath = outcome.executionPath() != null ? outcome.executionPath() : UNKNOWN_PATH;
            this.confidenceScore = outcome.confidenceScore();
            this.rawOutput = outcome.rawOutput();
            this.technicalError = outcome.technicalError();
            applyResponseStatus(outcome.response());
        }

        void recordException(Exception e) {

            this.exception = e;
            this.status = STATUS_FAILED;
            this.explanation = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
        }

        private void applyResponseStatus(ExtensionResponse response) {

            if (response == null) {
                this.status = STATUS_FAILED;
                this.explanation = "Extension response was null";
                return;
            }
            ExtensionResponse.Result result = response.getResult();
            if (result == ExtensionResponse.Result.FAILURE) {
                this.status = mapFailureStatus(response);
                // Prefer the root cause: the response message is deliberately generic for users
                this.explanation = technicalError != null && !technicalError.isBlank()
                        ? technicalError
                        : extractErrorMessage(response);
            }
        }

        private String mapFailureStatus(ExtensionResponse response) {

            if (response.getError() != null
                    && response.getError().getExceptionType() == ExtensionResponse.Error.ExceptionType.INPUT_ERROR) {
                return STATUS_INPUT_ERROR;
            }
            return STATUS_FAILED;
        }

        private String extractErrorMessage(ExtensionResponse response) {

            if (response.getError() != null && response.getError().getErrorMessage() != null) {
                return response.getError().getErrorMessage();
            }
            return "";
        }

        ExtensionResponse response() {

            return response;
        }

        String executionPath() {

            return executionPath;
        }

        double confidenceScore() {

            return confidenceScore;
        }

        String status() {

            return status;
        }

        String explanation() {

            return explanation;
        }

        String rawOutput() {

            return rawOutput;
        }

        Exception exception() {

            return exception;
        }
    }
}
