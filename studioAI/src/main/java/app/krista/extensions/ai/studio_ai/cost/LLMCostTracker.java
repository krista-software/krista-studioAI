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

import app.krista.extensions.ai.studio_ai.constants.StepType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Central, thread-safe tracker for LLM token consumption and estimated cost across step-generation jobs.
 *
 * <h2>Design</h2>
 * <ul>
 *   <li>Static singleton: a {@link ConcurrentHashMap} keyed by {@code jobId} holds one
 *       {@link JobCostContext} per active job.</li>
 *   <li>Thread-locals propagate the current job, call-type, step-type, call start-time, and call
 *       index so that the Claude/OpenAI service classes can record telemetry without any additional
 *       method-signature changes.</li>
 *   <li>All mutations to a job's call list are {@code synchronized} on the {@link JobCostContext}
 *       instance, keeping per-job writes safe across concurrent threads.</li>
 * </ul>
 *
 * <h2>Usage pattern</h2>
 * <pre>
 *   LLMCostTracker.startTracking(jobId, stepType);
 *   LLMCostTracker.setCurrentJob(jobId);
 *   LLMCostTracker.setCallType(LLMCallType.ANALYSIS);
 *   // ... invoke LLM ...
 *   // LLM service calls LLMCostTracker.recordCall(record) internally
 *   LLMCostTracker.clearCurrentJob();
 *
 *   Map&lt;String, Object&gt; report = LLMCostTracker.generateReport(jobId);
 *   LLMCostTracker.cleanup(jobId);
 * </pre>
 */
public final class LLMCostTracker {

    private static final Logger LOGGER = LoggerFactory.getLogger(LLMCostTracker.class);

    // -----------------------------------------------------------------------
    // Pricing constants (USD per million tokens)
    // -----------------------------------------------------------------------

    private static final double CLAUDE_INPUT_PER_M = 3.00;
    private static final double CLAUDE_OUTPUT_PER_M = 15.00;
    private static final double CLAUDE_CACHE_WRITE_PER_M = 3.75;
    private static final double CLAUDE_CACHE_READ_PER_M = 0.30;

    // OpenAI rates vary per model (gpt-5.4 vs -mini vs -nano), so they are resolved from
    // OpenAiPricing using the model reported by the API rather than hardcoded here.

    // -----------------------------------------------------------------------
    // Global job registry
    // -----------------------------------------------------------------------

    private static final ConcurrentHashMap<String, JobCostContext> JOB_REGISTRY = new ConcurrentHashMap<>();

    // -----------------------------------------------------------------------
    // Thread-locals for automatic context propagation into LLM service classes
    // -----------------------------------------------------------------------

    private static final ThreadLocal<String> CURRENT_JOB_ID = new ThreadLocal<>();
    private static final ThreadLocal<LLMCallType> CURRENT_CALL_TYPE = new ThreadLocal<>();
    private static final ThreadLocal<String> CURRENT_STEP_TYPE = new ThreadLocal<>();
    private static final ThreadLocal<Long> CURRENT_CALL_START_MS = new ThreadLocal<>();
    private static final ThreadLocal<Integer> LAST_INPUT_TOKENS = new ThreadLocal<>();
    private static final ThreadLocal<Integer> LAST_OUTPUT_TOKENS = new ThreadLocal<>();
    private static final ThreadLocal<Integer> LAST_CACHE_WRITE_TOKENS = new ThreadLocal<>();
    private static final ThreadLocal<Integer> LAST_CACHE_READ_TOKENS = new ThreadLocal<>();

    // Private constructor — no instances.
    private LLMCostTracker() {
    }

    // -----------------------------------------------------------------------
    // Job lifecycle methods
    // -----------------------------------------------------------------------

    /**
     * Creates a new {@link JobCostContext} for the given job and registers it.
     * Safe to call multiple times for the same jobId; subsequent calls are no-ops.
     *
     * @param jobId    unique job identifier
     * @param stepType the step type being generated (e.g. {@code "CST_1040"})
     */
    public static void startTracking(String jobId, String stepType) {
        if (jobId == null || jobId.isBlank()) {
            LOGGER.warn("[COST] startTracking called with null/blank jobId — ignoring");
            return;
        }
        JOB_REGISTRY.computeIfAbsent(jobId, id -> {
            LOGGER.info("[COST] Starting cost tracking for job: {}, stepType: {}", id, stepType);
            return new JobCostContext(id, stepType);
        });
    }

    /**
     * Sets the current thread's active job.
     * Must be called before any LLM call is made so that {@link #recordCall} can find the right context.
     *
     * @param jobId the job identifier previously passed to {@link #startTracking}
     */
    public static void setCurrentJob(String jobId) {
        CURRENT_JOB_ID.set(jobId);
    }

    /**
     * Clears the current thread's active job, call-type, step-type, and call start-time.
     * Always call this in a {@code finally} block after an LLM invocation.
     */
    public static void clearCurrentJob() {
        CURRENT_JOB_ID.remove();
        CURRENT_CALL_TYPE.remove();
        CURRENT_STEP_TYPE.remove();
        CURRENT_CALL_START_MS.remove();
        LAST_INPUT_TOKENS.remove();
        LAST_OUTPUT_TOKENS.remove();
        LAST_CACHE_WRITE_TOKENS.remove();
        LAST_CACHE_READ_TOKENS.remove();
    }

    /**
     * Sets the call type that will be attached to the next recorded call for this thread.
     *
     * @param callType the semantic call type
     */
    public static void setCallType(LLMCallType callType) {
        CURRENT_CALL_TYPE.set(callType);
    }

    /**
     * Returns the current thread's call type, defaulting to {@link LLMCallType#OTHER} if unset.
     *
     * @return current call type
     */
    public static LLMCallType getCurrentCallType() {
        LLMCallType type = CURRENT_CALL_TYPE.get();
        return type != null ? type : LLMCallType.OTHER;
    }

    /** Returns new (non-cached) input tokens from the most recently completed LLM call on this thread. */
    public static int getLastInputTokens() {
        Integer v = LAST_INPUT_TOKENS.get();
        return v != null ? v : 0;
    }

    /** Returns output tokens from the most recently completed LLM call on this thread. */
    public static int getLastOutputTokens() {
        Integer v = LAST_OUTPUT_TOKENS.get();
        return v != null ? v : 0;
    }

    /** Returns cache write tokens from the most recently completed LLM call on this thread. */
    public static int getLastCacheWriteTokens() {
        Integer v = LAST_CACHE_WRITE_TOKENS.get();
        return v != null ? v : 0;
    }

    /** Returns cache read tokens from the most recently completed LLM call on this thread. */
    public static int getLastCacheReadTokens() {
        Integer v = LAST_CACHE_READ_TOKENS.get();
        return v != null ? v : 0;
    }

    /** Returns the original user query for the current thread's active job. */
    public static String getOriginalQuery() {
        String jobId = CURRENT_JOB_ID.get();
        if (jobId == null) return null;
        JobCostContext ctx = JOB_REGISTRY.get(jobId);
        return ctx != null ? ctx.originalQuery : null;
    }

    /**
     * Returns the current thread's step type, or an empty string if unset.
     *
     * @return current step type
     */
    public static String getCurrentStepType() {
        String stepType = CURRENT_STEP_TYPE.get();
        if (stepType != null) {
            return stepType;
        }
        // Fall back to the context stored in the job registry for this thread's job
        String jobId = CURRENT_JOB_ID.get();
        if (jobId != null) {
            JobCostContext ctx = JOB_REGISTRY.get(jobId);
            if (ctx != null) {
                return ctx.stepType;
            }
        }
        return "";
    }

    /**
     * Records the wall-clock start time for the current LLM call.
     * Call this immediately before dispatching the HTTP request to the LLM provider.
     */
    public static void markCallStart() {
        CURRENT_CALL_START_MS.set(System.currentTimeMillis());
    }

    /**
     * Records the provider and model this thread is about to call, before the request is sent.
     *
     * <p>Calls that fail never reach {@link #recordCall}, so without this the job would have no
     * provider or model at all and the failure could not be attributed to a vendor. The values are
     * used only as a fallback in {@link #generateReport} when no successful call was recorded.
     *
     * @param provider "OPENAI" or "CLAUDE"
     * @param model    the model name about to be requested
     */
    public static void recordAttempt(String provider, String model) {

        String jobId = CURRENT_JOB_ID.get();
        if (jobId == null) {
            return;
        }
        JobCostContext ctx = JOB_REGISTRY.get(jobId);
        if (ctx != null) {
            ctx.attemptedProvider = provider;
            ctx.attemptedModel = model;
        }
    }

    /**
     * Returns the elapsed time in milliseconds since {@link #markCallStart()} was called on this thread.
     * Returns {@code 0} if no start time has been recorded.
     *
     * @return call duration in milliseconds
     */
    public static long getCurrentCallDuration() {
        Long start = CURRENT_CALL_START_MS.get();
        if (start == null) {
            return 0L;
        }
        return System.currentTimeMillis() - start;
    }

    /**
     * Atomically retrieves the next call index for the current thread's active job and increments it.
     * Returns {@code 0} if no active job is set.
     *
     * @return the call index to assign to the record being built
     */
    public static int getAndIncrementCallIndex() {
        String jobId = CURRENT_JOB_ID.get();
        if (jobId == null) {
            return 0;
        }
        JobCostContext ctx = JOB_REGISTRY.get(jobId);
        if (ctx == null) {
            return 0;
        }
        return ctx.callIndexCounter.getAndIncrement();
    }

    // -----------------------------------------------------------------------
    // Job metadata
    // -----------------------------------------------------------------------

    /**
     * Stores conversation metadata for the given job.
     * These values are included in the cost report for downstream analytics correlation.
     * Workspace and topic metadata are added by the platform.
     *
     * @param jobId            the job identifier
     * @param conversationId   the conversation ID from {@code ConversationDefinition.id}
     * @param conversationName the conversation title from {@code ConversationDefinition.getTitle()}
     */
    public static void setJobMetadata(String jobId, String conversationId, String conversationName) {

        if (jobId == null) {
            return;
        }
        JobCostContext ctx = JOB_REGISTRY.get(jobId);
        if (ctx == null) {
            LOGGER.warn("[COST] setJobMetadata called for unknown jobId: {}", jobId);
            return;
        }
        if (conversationId != null) {
            ctx.conversationId = conversationId;
        }
        if (conversationName != null) {
            ctx.conversationName = conversationName;
        }
    }

    // -----------------------------------------------------------------------
    // Workspace context
    // -----------------------------------------------------------------------

    /**
     * Stores workspace metadata for the given job. Must be called at job creation time
     * when the workspace context is available on the calling thread.
     *
     * @param jobId         the job identifier
     * @param workspaceId   the workspace ID; may be {@code null}
     * @param workspaceName the workspace name; may be {@code null}
     */
    public static void setWorkspaceContext(String jobId, String workspaceId, String workspaceName) {

        if (jobId == null) {
            return;
        }
        JobCostContext ctx = JOB_REGISTRY.get(jobId);
        if (ctx == null) {
            LOGGER.warn("[COST] setWorkspaceContext called for unknown jobId: {}", jobId);
            return;
        }
        if (workspaceId != null) {
            ctx.workspaceId = workspaceId;
        }
        if (workspaceName != null) {
            ctx.workspaceName = workspaceName;
        }
        LOGGER.info("[COST] Workspace context set for job {}: id={}, name={}", jobId, workspaceId, workspaceName);
    }

    // -----------------------------------------------------------------------
    // Query context
    // -----------------------------------------------------------------------

    /**
     * Stores the user's original query and the LLM-confirmed query for cost-complexity correlation.
     *
     * @param jobId          the job identifier
     * @param originalQuery  the user's raw natural-language request
     * @param confirmedQuery the refined query produced by Phase 1 analysis (from mainStep.query)
     */
    public static void setQueryContext(String jobId, String originalQuery, String confirmedQuery) {

        if (jobId == null) {
            return;
        }
        JobCostContext ctx = JOB_REGISTRY.get(jobId);
        if (ctx == null) {
            LOGGER.warn("[COST] setQueryContext called for unknown jobId: {}", jobId);
            return;
        }
        if (originalQuery != null) {
            ctx.originalQuery = originalQuery;
        }
        if (confirmedQuery != null) {
            ctx.confirmedQuery = confirmedQuery;
        }
    }

    // -----------------------------------------------------------------------
    // Recording
    // -----------------------------------------------------------------------

    /**
     * Records a completed LLM call into the context for the thread's current job.
     * If no current job is set, or the job context cannot be found, the record is dropped with a warning.
     *
     * @param record the completed call record
     */
    public static void recordCall(LLMCallRecord record) {
        if (record == null) {
            return;
        }
        String jobId = CURRENT_JOB_ID.get();
        if (jobId == null) {
            LOGGER.debug("[COST] recordCall invoked with no active job on this thread — record dropped (type={})", record.callType());
            return;
        }
        JobCostContext ctx = JOB_REGISTRY.get(jobId);
        if (ctx == null) {
            LOGGER.warn("[COST] No context found for jobId '{}' — record dropped (type={})", jobId, record.callType());
            return;
        }
        ctx.addRecord(record);
        LAST_INPUT_TOKENS.set(record.inputTokens());
        LAST_OUTPUT_TOKENS.set(record.outputTokens());
        LAST_CACHE_WRITE_TOKENS.set(record.cacheWriteTokens());
        LAST_CACHE_READ_TOKENS.set(record.cacheReadTokens());
        LOGGER.debug("[COST] Recorded {} call for job {}: input={} output={} cacheWrite={} cacheRead={} durationMs={}",
                record.callType(), jobId, record.inputTokens(), record.outputTokens(),
                record.cacheWriteTokens(), record.cacheReadTokens(), record.durationMs());
    }

    // -----------------------------------------------------------------------
    // Reporting
    // -----------------------------------------------------------------------

    /**
     * Generates a comprehensive cost report for the specified job.
     *
     * <p>The returned map contains:
     * <ul>
     *   <li>{@code jobId}, {@code stepType}, {@code stepTypeName}, {@code provider}</li>
     *   <li>{@code originalQuery}, {@code confirmedQuery}</li>
     *   <li>{@code totalCalls}, {@code totalInputTokens}, {@code totalOutputTokens},
     *       {@code totalCacheWriteTokens}, {@code totalCacheReadTokens}</li>
     *   <li>{@code totalDurationMs}</li>
     *   <li>{@code estimatedCost} — nested map with {@code inputCost}, {@code outputCost},
     *       {@code cacheWriteCost}, {@code cacheReadCost}, {@code totalCost} (all USD doubles)</li>
     *   <li>{@code breakdown} — map grouping aggregated metrics by {@link LLMCallType} name</li>
     * </ul>
     *
     * @param jobId the job identifier
     * @return the report map, or an empty map if the job is not found
     */
    public static Map<String, Object> generateReport(String jobId) {
        if (jobId == null) {
            return Collections.emptyMap();
        }
        JobCostContext ctx = JOB_REGISTRY.get(jobId);
        if (ctx == null) {
            LOGGER.warn("[COST] generateReport called for unknown jobId: {}", jobId);
            return Collections.emptyMap();
        }

        List<LLMCallRecord> snapshot = ctx.getRecordsSnapshot();

        // Aggregate totals
        int totalCalls = snapshot.size();
        long totalInputTokens = 0;
        long totalOutputTokens = 0;
        long totalCacheWrite = 0;
        long totalCacheRead = 0;
        long totalDurationMs = 0;
        String provider = "UNKNOWN";
        String model = null;

        // Per-callType breakdown accumulators
        Map<String, long[]> breakdownAccum = new LinkedHashMap<>();
        // long[]: [callCount, inputTokens, outputTokens, cacheWrite, cacheRead]

        for (LLMCallRecord rec : snapshot) {
            totalInputTokens += rec.inputTokens();
            totalOutputTokens += rec.outputTokens();
            totalCacheWrite += rec.cacheWriteTokens();
            totalCacheRead += rec.cacheReadTokens();
            totalDurationMs += rec.durationMs();
            if (!"UNKNOWN".equals(rec.provider())) {
                provider = rec.provider();
                model = rec.model();
            }

            String key = rec.callType() != null ? rec.callType().name() : "OTHER";
            long[] accum = breakdownAccum.computeIfAbsent(key, k -> new long[5]);
            accum[0] += 1;
            accum[1] += rec.inputTokens();
            accum[2] += rec.outputTokens();
            accum[3] += rec.cacheWriteTokens();
            accum[4] += rec.cacheReadTokens();
        }

        // No successful call recorded (e.g. the API rejected the request, or both primary and
        // fallback failed). Fall back to what was attempted so the failure is still attributable
        // to a vendor and model; totalCalls stays 0, which is how consumers tell the cases apart.
        if ("UNKNOWN".equals(provider) && ctx.attemptedProvider != null) {
            provider = ctx.attemptedProvider;
            model = ctx.attemptedModel;
        }

        // Estimated cost calculation
        boolean isClaude = "CLAUDE".equalsIgnoreCase(provider);
        double inputCost = 0;
        double outputCost = 0;
        double cacheWriteCost = 0;
        double cacheReadCost = 0;

        if (isClaude) {
            inputCost = (totalInputTokens / 1_000_000.0) * CLAUDE_INPUT_PER_M;
            outputCost = (totalOutputTokens / 1_000_000.0) * CLAUDE_OUTPUT_PER_M;
            cacheWriteCost = (totalCacheWrite / 1_000_000.0) * CLAUDE_CACHE_WRITE_PER_M;
            cacheReadCost = (totalCacheRead / 1_000_000.0) * CLAUDE_CACHE_READ_PER_M;
        } else {
            // OpenAI: prompt_tokens already includes cached tokens, so non-cached = input - cacheRead.
            // Rates depend on the model (gpt-5.4 vs -mini vs -nano); cache writes are not billed.
            OpenAiPricing.Rate rate = OpenAiPricing.forModel(model);
            long nonCachedInput = Math.max(0, totalInputTokens - totalCacheRead);
            inputCost = (nonCachedInput / 1_000_000.0) * rate.input();
            outputCost = (totalOutputTokens / 1_000_000.0) * rate.output();
            cacheReadCost = (totalCacheRead / 1_000_000.0) * rate.cachedInput();
        }
        double totalCost = inputCost + outputCost + cacheWriteCost + cacheReadCost;

        Map<String, Double> estimatedCost = new LinkedHashMap<>();
        estimatedCost.put("inputCost", round6(inputCost));
        estimatedCost.put("outputCost", round6(outputCost));
        estimatedCost.put("cacheWriteCost", round6(cacheWriteCost));
        estimatedCost.put("cacheReadCost", round6(cacheReadCost));
        estimatedCost.put("totalCost", round6(totalCost));

        // Per-callType breakdown with per-type cost
        Map<String, Object> breakdown = new LinkedHashMap<>();
        for (Map.Entry<String, long[]> entry : breakdownAccum.entrySet()) {
            long[] a = entry.getValue();
            double typeCost;
            if (isClaude) {
                typeCost = (a[1] / 1_000_000.0) * CLAUDE_INPUT_PER_M
                        + (a[2] / 1_000_000.0) * CLAUDE_OUTPUT_PER_M
                        + (a[3] / 1_000_000.0) * CLAUDE_CACHE_WRITE_PER_M
                        + (a[4] / 1_000_000.0) * CLAUDE_CACHE_READ_PER_M;
            } else {
                OpenAiPricing.Rate rate = OpenAiPricing.forModel(model);
                long nonCached = Math.max(0, a[1] - a[4]);
                typeCost = (nonCached / 1_000_000.0) * rate.input()
                        + (a[2] / 1_000_000.0) * rate.output()
                        + (a[4] / 1_000_000.0) * rate.cachedInput();
            }
            Map<String, Object> typeMap = new LinkedHashMap<>();
            typeMap.put("calls", (int) a[0]);
            typeMap.put("inputTokens", a[1]);
            typeMap.put("outputTokens", a[2]);
            typeMap.put("cacheWriteTokens", a[3]);
            typeMap.put("cacheReadTokens", a[4]);
            typeMap.put("cost", round6(typeCost));
            breakdown.put(entry.getKey(), typeMap);
        }

        // Resolve step type name from ID (e.g. "CST_1040" → "Ask A Person")
        String stepTypeName = resolveStepTypeName(ctx.stepType);

        // Assemble final report
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("jobId", jobId);
        report.put("stepType", ctx.stepType);
        report.put("stepTypeName", stepTypeName);
        report.put("provider", provider);
        report.put("model", model);
        report.put("workspaceId", ctx.workspaceId);
        report.put("workspaceName", ctx.workspaceName);
        report.put("conversationId", ctx.conversationId);
        report.put("conversationName", ctx.conversationName);
        report.put("originalQuery", ctx.originalQuery);
        report.put("confirmedQuery", ctx.confirmedQuery);
        report.put("totalCalls", totalCalls);
        report.put("totalInputTokens", totalInputTokens);
        report.put("totalOutputTokens", totalOutputTokens);
        report.put("totalCacheWriteTokens", totalCacheWrite);
        report.put("totalCacheReadTokens", totalCacheRead);
        report.put("totalDurationMs", totalDurationMs);
        report.put("estimatedCost", estimatedCost);
        report.put("breakdown", breakdown);

        LOGGER.info("[COST] Report generated for job {}: calls={} inputTokens={} outputTokens={} totalCost=${}",
                jobId, totalCalls, totalInputTokens, totalOutputTokens, round6(totalCost));

        ctx.reportGenerated = true;
        return report;
    }

    /**
     * Removes the job context for the given job from memory.
     * Should be called after {@link #generateReport} when the caller has finished with the data.
     *
     * @param jobId the job identifier to remove
     */
    public static void cleanup(String jobId) {
        if (jobId == null) {
            return;
        }
        JobCostContext removed = JOB_REGISTRY.remove(jobId);
        if (removed != null) {
            LOGGER.debug("[COST] Cleaned up cost context for job: {}", jobId);
        }
    }

    /**
     * Removes all job contexts whose start time is older than {@code maxAgeMs} milliseconds.
     * Intended for periodic maintenance to prevent unbounded memory growth if callers forget to
     * call {@link #cleanup}.
     *
     * @param maxAgeMs maximum allowed age in milliseconds; jobs older than this are removed
     */
    public static void cleanupStale(long maxAgeMs) {
        long now = System.currentTimeMillis();
        int removed = 0;
        for (Map.Entry<String, JobCostContext> entry : JOB_REGISTRY.entrySet()) {
            if ((now - entry.getValue().startTime) > maxAgeMs) {
                JOB_REGISTRY.remove(entry.getKey());
                removed++;
                LOGGER.debug("[COST] Stale cost context removed for job: {}", entry.getKey());
            }
        }
        if (removed > 0) {
            LOGGER.info("[COST] Stale cleanup removed {} cost context(s)", removed);
        }
    }

    private static double round6(double value) {
        return Math.round(value * 1_000_000.0) / 1_000_000.0;
    }

    /**
     * Resolves a step type ID (e.g. "CST_1040") to its human-readable name (e.g. "Ask A Person").
     * Falls back to the raw ID if no match is found.
     */
    private static String resolveStepTypeName(String stepTypeId) {

        if (stepTypeId == null || stepTypeId.isBlank()) {
            return "Unknown";
        }
        StepType matched = StepType.fromString(stepTypeId);
        if (matched == null) {
            return stepTypeId;
        }
        // Convert enum name to readable form: ASK_A_PERSON → "Ask A Person"
        String[] words = matched.name().split("_");
        StringBuilder sb = new StringBuilder();
        for (String word : words) {
            if (!sb.isEmpty()) {
                sb.append(' ');
            }
            sb.append(word.charAt(0)).append(word.substring(1).toLowerCase());
        }
        return sb.toString();
    }

    /**
     * Holds all recorded LLM calls for a single job, along with job-level metadata.
     * Thread-safety: the call list is protected by synchronized access; the other fields
     * are effectively immutable after construction.
     */
    static final class JobCostContext {

        final String jobId;
        final String stepType;
        final long startTime;

        /** Workspace ID captured at job creation time. Null if unavailable. */
        volatile String workspaceId;

        /** Workspace name captured at job creation time. Null if unavailable. */
        volatile String workspaceName;

        /** Conversation ID sourced from {@code ConversationDefinition.id}. Null if unavailable. */
        volatile String conversationId;

        /** Conversation title sourced from {@code ConversationDefinition.getTitle()}. Null if unavailable. */
        volatile String conversationName;

        /** Provider of the most recent call attempt, set before the request leaves. */
        volatile String attemptedProvider;

        /** Model of the most recent call attempt, set before the request leaves. */
        volatile String attemptedModel;

        /** The user's original natural-language query that started this job. */
        volatile String originalQuery = "";

        /** The refined/confirmed query produced by Phase 1 analysis (from mainStep.query). */
        volatile String confirmedQuery = "";

        /** Sequential index generator; each call retrieves-and-increments atomically. */
        final AtomicInteger callIndexCounter = new AtomicInteger(0);

        /** Signals that generateReport has been called; used for optional deferred cleanup. */
        volatile boolean reportGenerated = false;

        private final List<LLMCallRecord> calls = new ArrayList<>();

        JobCostContext(String jobId, String stepType) {
            this.jobId = jobId;
            this.stepType = stepType != null ? stepType : "";
            this.startTime = System.currentTimeMillis();
        }

        synchronized void addRecord(LLMCallRecord record) {
            calls.add(record);
        }

        synchronized List<LLMCallRecord> getRecordsSnapshot() {
            return new ArrayList<>(calls);
        }
    }
}
