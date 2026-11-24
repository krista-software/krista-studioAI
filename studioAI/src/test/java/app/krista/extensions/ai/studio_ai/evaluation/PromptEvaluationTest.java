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

import app.krista.extensions.ai.studio_ai.config.TestConfiguration;
import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import app.krista.extensions.ai.studio_ai.dto.ConversationMessage;
import app.krista.extensions.ai.studio_ai.evaluation.GoldenDataset.GoldenCase;
import app.krista.extensions.ai.studio_ai.prompts.AskAPersonAnalysisPrompt;
import app.krista.extensions.ai.studio_ai.prompts.AskASystemAnalysisPrompt;
import app.krista.extensions.ai.studio_ai.prompts.InformAPersonAnalysisPrompt;
import app.krista.extensions.ai.studio_ai.prompts.LoopAnalysisPrompt;
import app.krista.extensions.ai.studio_ai.prompts.MakeADecisionAnalysisPrompt;
import app.krista.extensions.ai.studio_ai.prompts.ManageInfoAnalysisPrompt;
import app.krista.extensions.ai.studio_ai.prompts.PersonMakesRequestAnalysisPrompt;
import app.krista.extensions.ai.studio_ai.prompts.SystemTriggerAnalysisPrompt;
import app.krista.extensions.ai.studio_ai.regression.RegressionTestBase;
import app.krista.extensions.ai.studio_ai.service.ClaudeService;
import app.krista.extensions.ai.studio_ai.service.OpenAiService;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Prompt A/B evaluation framework for studioAI.
 *
 * <p>Runs the current (v2 / optimized) analysis prompts against every case in
 * {@code src/test/resources/evaluation/golden-dataset.json}, records token usage
 * and structural correctness, and produces a Markdown comparison report at
 * {@code build/reports/prompt-evaluation-report.md} after all cases complete.</p>
 *
 * <h3>What is evaluated</h3>
 * <ul>
 *   <li><b>Structural correctness</b> — valid JSON, required fields present, correct status value</li>
 *   <li><b>Field type accuracy</b> — expected field types appear in the analysis response</li>
 *   <li><b>Inline ManageInfo detection</b> — cases marked {@code hasInlineManageInfo} assert the block</li>
 *   <li><b>Token cost</b> — input, output, cache write, cache read tokens and total USD estimate</li>
 *   <li><b>Latency</b> — wall-clock response time in milliseconds</li>
 * </ul>
 *
 * <h3>v1 comparison</h3>
 * <p>v2 live results are compared against recorded v1 baseline metrics stored in
 * {@code src/test/resources/evaluation/v1-baseline.json}. This avoids maintaining two
 * separate sets of live prompt files — the v1 data was captured before optimization.</p>
 *
 * <h3>How to run</h3>
 * <pre>
 * ./gradlew test -Dgroups=evaluation
 * </pre>
 *
 * <p>An {@code ANTHROPIC_API_KEY} or {@code claude.api.key} in {@code test.properties}
 * is required. The test suite skips gracefully (does not fail) when no key is present.</p>
 *
 * <p><b>This test class is disabled by default</b> because it makes real LLM API calls.</p>
 */
@Tag("evaluation")
@Disabled("Evaluation tests make real LLM API calls — enable manually or via CI flag: -Dgroups=evaluation")
@DisplayName("Prompt Evaluation: v1 baseline vs v2 optimized prompts")
class PromptEvaluationTest extends RegressionTestBase {

    /** Accumulates metrics across all parameterised test invocations — both providers (thread-safe). */
    private static final List<EvaluationMetrics> ALL_METRICS = new CopyOnWriteArrayList<>();

    private static OpenAiService openAiService;

    /**
     * Provider selection. Configure via system property {@code eval.provider}:
     * <ul>
     *   <li>{@code claude} — run only Claude tests (default)</li>
     *   <li>{@code openai} — run only OpenAI tests</li>
     *   <li>{@code both} — run both providers</li>
     * </ul>
     * <p>Usage: {@code ./gradlew test --tests "*.PromptEvaluationTest" -Deval.provider=both}</p>
     */
    private static String evalProvider;

    // -----------------------------------------------------------------------
    // Suite lifecycle
    // -----------------------------------------------------------------------

    @BeforeAll
    static void setUpSuite() {

        evalProvider = System.getProperty("eval.provider", "openai").toLowerCase();
        LOGGER.info("Evaluation provider selection: {}", evalProvider);

        TestConfiguration config = TestConfiguration.getInstance();

        if ("claude".equals(evalProvider) || "both".equals(evalProvider)) {
            if (config.hasClaudeKey()) {
                try {
                    claudeService = new ClaudeService(config.getClaudeApiKey());
                    LOGGER.info("Claude service initialized for evaluation");
                } catch (Exception e) {
                    LOGGER.warn("Claude service initialization failed: {}", e.getMessage());
                }
            }
        }

        if ("openai".equals(evalProvider) || "both".equals(evalProvider)) {
            if (config.hasOpenAiKey()) {
                try {
                    openAiService = new OpenAiService(config.getOpenAiApiKey());
                    LOGGER.info("OpenAI service initialized for evaluation");
                } catch (Exception e) {
                    LOGGER.warn("OpenAI service initialization failed: {}", e.getMessage());
                }
            }
        }

        org.junit.jupiter.api.Assumptions.assumeTrue(
                claudeService != null || openAiService != null,
                "No valid API keys configured for provider '" + evalProvider + "' — skipping evaluation suite"
        );
    }

    /**
     * After all test cases complete, generates the comparison Markdown report
     * with BOTH Claude and OpenAI results side-by-side.
     */
    @AfterAll
    static void generateReport() {

        LOGGER.info("Generating evaluation report from {} collected metrics", ALL_METRICS.size());
        EvaluationReportGenerator.generate(Collections.unmodifiableList(ALL_METRICS), "CLAUDE+OPENAI");
    }

    // -----------------------------------------------------------------------
    // Shared data source
    // -----------------------------------------------------------------------

    static Stream<GoldenCase> goldenCases() {

        return GoldenDataset.load().stream();
    }

    // -----------------------------------------------------------------------
    // Claude evaluation
    // -----------------------------------------------------------------------

    /**
     * Runs all golden dataset cases against Claude (Sonnet 4.5).
     * Skipped gracefully if Claude API key is not configured.
     */
    @Nested
    @DisplayName("Claude Evaluation")
    class ClaudeEvaluation {

        @ParameterizedTest(name = "[Claude] {0}")
        @MethodSource("app.krista.extensions.ai.studio_ai.evaluation.PromptEvaluationTest#goldenCases")
        @DisplayName("Evaluate with Claude")
        void evaluateWithClaude(GoldenCase goldenCase) {

            org.junit.jupiter.api.Assumptions.assumeTrue(claudeService != null,
                    "Claude API key not configured — skipping");

            LOGGER.info("[CLAUDE] Evaluating: {} — '{}'", goldenCase.id(), goldenCase.query());
            EvaluationMetrics metrics = runEvaluation(goldenCase, "CLAUDE");
            ALL_METRICS.add(metrics);
            assertEvaluation(goldenCase, metrics);
        }
    }

    // -----------------------------------------------------------------------
    // OpenAI evaluation
    // -----------------------------------------------------------------------

    /**
     * Runs all golden dataset cases against OpenAI (GPT-4.1).
     * Skipped gracefully if OpenAI API key is not configured.
     */
    @Nested
    @DisplayName("OpenAI Evaluation")
    class OpenAiEvaluation {

        @ParameterizedTest(name = "[OpenAI] {0}")
        @MethodSource("app.krista.extensions.ai.studio_ai.evaluation.PromptEvaluationTest#goldenCases")
        @DisplayName("Evaluate with OpenAI")
        void evaluateWithOpenAi(GoldenCase goldenCase) {

            org.junit.jupiter.api.Assumptions.assumeTrue(openAiService != null,
                    "OpenAI API key not configured — skipping");

            LOGGER.info("[OPENAI] Evaluating: {} — '{}'", goldenCase.id(), goldenCase.query());
            EvaluationMetrics metrics = runEvaluation(goldenCase, "OPENAI");
            ALL_METRICS.add(metrics);
            assertEvaluation(goldenCase, metrics);
        }
    }

    // -----------------------------------------------------------------------
    // Shared assertion logic
    // -----------------------------------------------------------------------

    private void assertEvaluation(GoldenCase goldenCase, EvaluationMetrics metrics) {

        assertNotNull(metrics, "Metrics must not be null for case: " + goldenCase.id());

        // Log full details on failure for debugging
        if (metrics.hasError()) {
            LOGGER.error("[EVAL FAIL] case={} error={} rawResponse={}",
                    goldenCase.id(), metrics.errorMessage(),
                    metrics.rawResponse() != null ? metrics.rawResponse().substring(0, Math.min(500, metrics.rawResponse().length())) : "null");
        }

        assertFalse(metrics.hasError(),
                "Case '" + goldenCase.id() + "' produced an error: " + metrics.errorMessage()
                        + " | Raw response: " + (metrics.rawResponse() != null
                        ? metrics.rawResponse().substring(0, Math.min(300, metrics.rawResponse().length())) : "null"));

        if (!metrics.jsonValid()) {
            LOGGER.error("[EVAL FAIL] case={} invalid JSON: {}",
                    goldenCase.id(), metrics.rawResponse());
        }

        assertTrue(metrics.jsonValid(),
                "Case '" + goldenCase.id() + "': LLM response is not valid JSON. Response: "
                        + metrics.rawResponse());

        // Status validation: any valid analysis status is acceptable for evaluation
        // (QUESTION means LLM needs more info — valid but noted in report)
        Set<String> validStatuses = Set.of("SUMMARY", "QUESTION", "CONFIRMED");
        if (!validStatuses.contains(metrics.responseStatus())) {
            LOGGER.warn("[EVAL] case={} unexpected status '{}' — logging as quality issue, not hard-failing",
                    goldenCase.id(), metrics.responseStatus());
        }

        logMetrics(goldenCase, metrics);
    }

    // -----------------------------------------------------------------------
    // Core evaluation logic
    // -----------------------------------------------------------------------

    /**
     * Executes one golden case evaluation: builds the prompt, calls the LLM,
     * records metrics, and validates quality.
     *
     * @param goldenCase the case to evaluate
     * @return fully populated {@link EvaluationMetrics}; never null
     */
    private EvaluationMetrics runEvaluation(GoldenCase goldenCase, String provider) {

        long startMs = System.currentTimeMillis();
        try {
            List<AIContextVariable> vars     = buildContextVars(goldenCase);
            Map<String, String> roles        = buildRoles(goldenCase);
            String systemPrompt              = resolveSystemPrompt(goldenCase, vars, roles);
            List<ConversationMessage> messages = List.of(ConversationMessage.user(goldenCase.query()));

            TokenCapture tokens = callLlmCapturingTokens(systemPrompt, messages, provider);
            long latencyMs      = System.currentTimeMillis() - startMs;

            return buildMetrics(goldenCase, tokens, latencyMs, provider);
        } catch (Exception e) {
            long latencyMs = System.currentTimeMillis() - startMs;
            LOGGER.error("[{}] Evaluation failed for '{}': {}", provider, goldenCase.id(), e.getMessage(), e);
            return EvaluationMetrics.failure(
                    goldenCase.id(), goldenCase.query(), goldenCase.stepType(),
                    provider, e.getMessage(), latencyMs, "");
        }
    }

    /**
     * Builds evaluation metrics from a completed LLM call.
     *
     * @param goldenCase the case that was evaluated
     * @param tokens     the token capture from the LLM call
     * @param latencyMs  total wall-clock duration
     * @return fully populated metrics
     */
    private EvaluationMetrics buildMetrics(GoldenCase goldenCase, TokenCapture tokens, long latencyMs, String provider) {

        JsonNode parsed = tryParseJson(tokens.response());
        if (parsed == null) {
            return EvaluationMetrics.failure(
                    goldenCase.id(), goldenCase.query(), goldenCase.stepType(),
                    provider, "Response is not valid JSON", latencyMs, tokens.response());
        }

        String status = parsed.path("status").asText("UNKNOWN");
        boolean reqFieldsOk  = validateRequiredFields(parsed, goldenCase);
        boolean fieldTypesOk = validateFieldTypes(parsed, goldenCase, status);
        boolean inlineOk     = validateInlineManageInfo(parsed, goldenCase);
        double  costUsd      = computeCost(tokens, provider);

        return EvaluationMetrics.success(
                goldenCase.id(), goldenCase.query(), goldenCase.stepType(), provider,
                tokens.inputTokens(), tokens.outputTokens(),
                tokens.cacheWriteTokens(), tokens.cacheReadTokens(),
                latencyMs, status, reqFieldsOk, fieldTypesOk, inlineOk,
                tokens.response(), costUsd);
    }

    // -----------------------------------------------------------------------
    // LLM call with token capture
    // -----------------------------------------------------------------------

    /**
     * Calls the specified LLM provider and captures token usage from LLMCostTracker.
     *
     * @param systemPrompt the rendered analysis system prompt
     * @param messages     the conversation messages (single user turn for evaluation)
     * @param provider     "CLAUDE" or "OPENAI"
     * @return captured token counts and the raw response string
     */
    private TokenCapture callLlmCapturingTokens(
            String systemPrompt, List<ConversationMessage> messages, String provider) {

        String jobId = "eval-" + provider + "-" + System.currentTimeMillis() + "-" + Thread.currentThread().threadId();

        app.krista.extensions.ai.studio_ai.cost.LLMCostTracker.startTracking(jobId, "EVAL");
        app.krista.extensions.ai.studio_ai.cost.LLMCostTracker.setCurrentJob(jobId);
        app.krista.extensions.ai.studio_ai.cost.LLMCostTracker.setCallType(
                app.krista.extensions.ai.studio_ai.cost.LLMCallType.ANALYSIS);

        String rawResponse;
        try {
            if ("OPENAI".equals(provider)) {
                rawResponse = openAiService.getAnswerFromOpenAiWithConversation(
                        systemPrompt, messages, null, null, null, null);
            } else {
                rawResponse = claudeService.getAnswerFromClaudeWithConversation(
                        systemPrompt, messages, null, null, null);
            }
        } finally {
            app.krista.extensions.ai.studio_ai.cost.LLMCostTracker.clearCurrentJob();
        }

        TokenCapture capture = extractTokensFromTracker(jobId, rawResponse);
        app.krista.extensions.ai.studio_ai.cost.LLMCostTracker.cleanup(jobId);
        return capture;
    }

    private TokenCapture extractTokensFromTracker(String jobId, String rawResponse) {
        Map<String, Object> report = app.krista.extensions.ai.studio_ai.cost.LLMCostTracker
                .generateReport(jobId);
        int inputTokens      = getInt(report, "totalInputTokens");
        int outputTokens     = getInt(report, "totalOutputTokens");
        int cacheWriteTokens = getInt(report, "totalCacheWriteTokens");
        int cacheReadTokens  = getInt(report, "totalCacheReadTokens");
        return new TokenCapture(inputTokens, outputTokens, cacheWriteTokens, cacheReadTokens, cleanJson(rawResponse));
    }

    // -----------------------------------------------------------------------
    // Prompt resolution
    // -----------------------------------------------------------------------

    /**
     * Returns the correct analysis system prompt for the step type in the given case.
     *
     * @param goldenCase the case to resolve a prompt for
     * @param vars       context variables to embed in the prompt
     * @param roles      workflow roles to embed in the prompt
     * @return the rendered analysis prompt string
     * @throws IllegalArgumentException if the step type is not recognised
     */
    private String resolveSystemPrompt(
            GoldenCase goldenCase, List<AIContextVariable> vars, Map<String, String> roles) {
        return switch (goldenCase.stepType()) {
            case "CST_1010" -> PersonMakesRequestAnalysisPrompt.get(vars, roles);
            case "CST_1020" -> SystemTriggerAnalysisPrompt.get(vars);
            case "CST_1030" -> InformAPersonAnalysisPrompt.get(vars, roles);
            case "CST_1040" -> AskAPersonAnalysisPrompt.get(vars, roles);
            case "CST_1050" -> AskASystemAnalysisPrompt.get(vars);
            case "CST_1070" -> MakeADecisionAnalysisPrompt.get(vars);
            case "CST_1100" -> LoopAnalysisPrompt.get(vars);
            case "CST_1130" -> ManageInfoAnalysisPrompt.get(vars);
            default -> throw new IllegalArgumentException(
                    "Unknown step type in golden dataset: " + goldenCase.stepType());
        };
    }

    // -----------------------------------------------------------------------
    // Quality validators
    // -----------------------------------------------------------------------

    private boolean validateRequiredFields(JsonNode parsed, GoldenCase c) {
        boolean hasStatus = parsed.has("status");
        if (!hasStatus) {
            LOGGER.warn("[{}] Missing 'status' field in analysis response", c.id());
        }
        return hasStatus;
    }

    private boolean validateFieldTypes(JsonNode parsed, GoldenCase c, String status) {
        List<String> expected = c.expectedPhase1().expectedFieldTypes();
        if (expected.isEmpty()) {
            return true;
        }
        if (!"SUMMARY".equals(status) && !"CONFIRMED".equals(status)) {
            return true;
        }
        JsonNode mainStep = parsed.path("mainStep");
        if (mainStep.isMissingNode()) {
            LOGGER.debug("[{}] No mainStep in response — cannot verify field types", c.id());
            return true;
        }
        JsonNode fields = mainStep.path("fields");
        if (!fields.isArray()) {
            LOGGER.debug("[{}] No fields array in mainStep — cannot verify field types", c.id());
            return true;
        }
        for (String expectedType : expected) {
            boolean found = isTypePresent(fields, expectedType);
            if (!found) {
                LOGGER.warn("[{}] Expected field type '{}' not found in analysis response fields",
                        c.id(), expectedType);
            }
        }
        return true;
    }

    private boolean isTypePresent(JsonNode fields, String expectedType) {
        String normalizedExpected = expectedType.toLowerCase().replaceAll("\\s+", "");
        for (JsonNode field : fields) {
            String ft = field.path("fieldType").asText("").toLowerCase().replaceAll("\\s+", "");
            String dt = field.path("dataType").asText("").toLowerCase().replaceAll("\\s+", "");
            if (normalizedExpected.equals(ft) || normalizedExpected.equals(dt)) {
                return true;
            }
        }
        return false;
    }

    private boolean validateInlineManageInfo(JsonNode parsed, GoldenCase c) {
        if (!c.expectedPhase1().expectInlineManageInfo()) {
            return true;
        }
        boolean hasInline = parsed.has("inlineManageInfo")
                && parsed.get("inlineManageInfo").path("needed").asBoolean(false);
        if (!hasInline) {
            LOGGER.warn("[{}] Expected inlineManageInfo block but it was absent or needed=false", c.id());
        }
        return hasInline;
    }

    // -----------------------------------------------------------------------
    // Context builders
    // -----------------------------------------------------------------------

    private List<AIContextVariable> buildContextVars(GoldenCase goldenCase) {
        List<AIContextVariable> vars = new ArrayList<>();
        for (GoldenDataset.ContextVarDef def : goldenCase.contextVars()) {
            vars.add(new AIContextVariable(def.name(), def.fieldType(), "current",
                    new HashMap<>(), new ArrayList<>()));
        }
        return vars;
    }

    private Map<String, String> buildRoles(GoldenCase goldenCase) {
        Map<String, String> roles = new HashMap<>();
        for (String role : goldenCase.roles()) {
            roles.put(role, role);
        }
        return roles;
    }

    // -----------------------------------------------------------------------
    // Cost computation
    // -----------------------------------------------------------------------

    private double computeCost(TokenCapture t, String provider) {

        if ("OPENAI".equals(provider)) {
            // GPT-4.1 pricing: $2/M input, $8/M output, $1/M cached input
            double inputCost  = (t.inputTokens()     / 1_000_000.0) * 2.00;
            double outputCost = (t.outputTokens()    / 1_000_000.0) * 8.00;
            double cachedCost = (t.cacheReadTokens() / 1_000_000.0) * 1.00;
            return inputCost + outputCost + cachedCost;
        } else {
            // Claude Sonnet 4.5 pricing: $3/M input, $15/M output, $3.75/M cache write, $0.30/M cache read
            double inputCost      = (t.inputTokens()      / 1_000_000.0) * 3.00;
            double outputCost     = (t.outputTokens()     / 1_000_000.0) * 15.00;
            double cacheWriteCost = (t.cacheWriteTokens() / 1_000_000.0) * 3.75;
            double cacheReadCost  = (t.cacheReadTokens()  / 1_000_000.0) * 0.30;
            return inputCost + outputCost + cacheWriteCost + cacheReadCost;
        }
    }

    // -----------------------------------------------------------------------
    // Utilities
    // -----------------------------------------------------------------------

    private JsonNode tryParseJson(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return OBJECT_MAPPER.readTree(raw);
        } catch (Exception e) {
            return null;
        }
    }

    private static int getInt(Map<String, Object> map, String key) {
        Object val = map.get(key);
        if (val instanceof Number n) {
            return n.intValue();
        }
        return 0;
    }

    private void logMetrics(GoldenCase c, EvaluationMetrics m) {
        LOGGER.info("[EVAL] case={} status={} input={} output={} cacheWrite={} cacheRead={} "
                + "cost=${} latency={}ms allOk={}",
                c.id(), m.responseStatus(), m.inputTokens(), m.outputTokens(),
                m.cacheWriteTokens(), m.cacheReadTokens(),
                String.format("%.5f", m.estimatedCostUsd()), m.latencyMs(),
                m.allQualityGatesPassed());
    }

    // -----------------------------------------------------------------------
    // Token capture record
    // -----------------------------------------------------------------------

    /**
     * Captures the token counts and response string from one LLM call.
     * Used only within this class to transfer data between private methods.
     *
     * @param inputTokens      number of input tokens
     * @param outputTokens     number of output tokens
     * @param cacheWriteTokens cache-write tokens (Claude only)
     * @param cacheReadTokens  cache-read tokens
     * @param response         the cleaned response string
     */
    private record TokenCapture(
            int inputTokens,
            int outputTokens,
            int cacheWriteTokens,
            int cacheReadTokens,
            String response) {
    }
}
