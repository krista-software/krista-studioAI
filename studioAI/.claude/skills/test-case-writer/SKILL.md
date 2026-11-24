---
name: test-case-writer
description: |
  Writes comprehensive, production-grade test cases using industry-standard techniques (test pyramid,
  equivalence partitioning, boundary analysis, property-based testing) for any Java system, and
  specifically for studioAI: real LLM API calls (never mocked), configurable provider selection
  (Claude or OpenAI), and full JavaDoc on every test method. Use after implementing new features,
  when expanding test coverage, or when LLM behavior needs validation.
user-invocable: true
disable-model-invocation: false
argument-hint: <class name, feature name, or "coverage-report" for gap analysis>
---

# Skill: Test Case Writer

## Purpose

Writes production-grade test cases for any Java system, with specialized support for AI systems that require real LLM API calls. Every test involving LLM features makes **real API calls** — never mocked. Tests are configurable to run against Claude or OpenAI. Every test method has complete JavaDoc.

---

## Generic / Industry Best Practices

### The Test Pyramid

The test pyramid defines the right balance of test types for a healthy test suite:

```
           /\
          /  \
         / E2E\        Few (5-10%)
        /      \       Slow, expensive, high confidence
       /────────\
      /Integration\    Some (20-30%)
     /  Tests     \    Medium speed, test component interactions
    /──────────────\
   /   Unit Tests   \  Many (60-70%)
  /                  \ Fast, cheap, test individual behaviors
 /────────────────────\
```

**Unit tests:** Test a single class or function in isolation. Fast (<100ms). No external dependencies. Cover all logic branches.

**Integration tests:** Test interactions between components. Use real dependencies where possible (test containers, real databases). Slower (1-30s). Cover the contracts between components.

**End-to-end tests:** Test the full system from the user's perspective. Slowest (10-120s). Cover the happy path and critical failure paths.

**Contract tests:** Verify that a component honors its contracts with consumers. Fast when pre-recorded, slower when using real providers. Cover interface boundaries.

For AI systems like studioAI, the pyramid shifts: integration tests with real LLM calls are the most valuable layer because mocking the LLM removes the entire point of the test.

### Test Design Techniques

#### Equivalence Partitioning
Divide inputs into classes where the system behaves the same way. Test one representative from each class rather than testing every possible value.

```
Input: age (integer)
Partitions:
  - Negative: invalid input (test: -1)
  - Zero: boundary (test: 0)
  - Under 18: juvenile partition (test: 12)
  - 18-65: adult partition (test: 30)
  - Over 65: senior partition (test: 70)
  - Non-integer: invalid type (test: "abc")

Don't test every age from 0-150. Test one from each partition.
```

#### Boundary Value Analysis
Bugs cluster at boundaries. Test the values at and adjacent to partition boundaries.

```
For a field with maxLength=100:
  Test: length 99 (just under)
  Test: length 100 (at boundary — should pass)
  Test: length 101 (just over — should fail)
  Test: length 0 (empty)
  Test: length 1 (minimum valid)
```

#### Decision Tables
For logic with multiple conditions and combinations, enumerate all combinations systematically.

```
Condition A | Condition B | Expected Output
    True    |    True     |    X
    True    |    False    |    Y
    False   |    True     |    Z
    False   |    False    |    W
```

Useful for prompts with complex decision rules — verify each branch is covered.

#### State Transition Testing
For stateful systems, test transitions between states. Draw the state machine, then test each valid transition and each invalid transition.

```
States: PENDING → IN_PROGRESS → COMPLETE | FAILED
Valid transitions:
  PENDING → IN_PROGRESS (start job)
  IN_PROGRESS → COMPLETE (success)
  IN_PROGRESS → FAILED (error)
Invalid transitions (should be rejected):
  PENDING → COMPLETE (can't complete without starting)
  COMPLETE → IN_PROGRESS (can't restart a finished job)
```

#### Pairwise (Combinatorial) Testing
When there are many independent variables, testing all combinations is impossible. Pairwise testing covers all pairs of variable values — statistically catches 70-90% of bugs while testing only ~N² combinations instead of exponential.

Use tools: PICT (Microsoft), AllPairs, or JUnit 5 parameterized tests with curated parameter sets.

### Test Naming Conventions

Choose a convention and apply it consistently across all test classes:

```
Convention 1: method_scenario_expectedBehavior (used in studioAI)
  analysisResponse_simpleQuery_returnsSummary()
  truncator_twentyTurns_preservesTurnOne()

Convention 2: should_expectedBehavior_when_scenario
  should_returnSummary_when_queryIsSimple()
  should_preserveTurnOne_when_historyExceedsBudget()

Convention 3: given_when_then (BDD style)
  givenSimpleQuery_whenAnalyzed_thenReturnsSummary()
  givenLongHistory_whenTruncated_thenTurnOnePreserved()

Use @DisplayName for human-readable test names in JUnit 5:
  @DisplayName("Simple single-field query returns SUMMARY without clarification")
```

### Arrange-Act-Assert / Given-When-Then

Structure every test in three sections:

```java
@Test
void fieldTypeIdentification_emailQuery_returnsEmailType() {

    // Arrange (or: Given)
    String query = "ask for their email address";
    String systemPrompt = analysisPromptProvider.buildStaticPrompt();
    String dynamicContext = analysisPromptProvider.buildDynamicContext(emptyEntityData);

    // Act (or: When)
    String response = llmService.getAnswerFromLLMWithConversation(
        systemPrompt, dynamicContext, List.of(ConversationMessage.user(query)));
    AnalysisResponse parsed = AnalysisResponseHandler.parse(response);

    // Assert (or: Then)
    assertEquals("SUMMARY", parsed.getStatus(),
        "Email address query should produce SUMMARY, got: " + parsed.getStatus());
    assertEquals("Email", parsed.getMainStep().getFields().get(0).getType(),
        "Field type should be Email for email address query");
}
```

### Test Data Management Strategies

```
Strategy 1: Inline data (simplest)
  Hardcode test data directly in the test method.
  Good for: Simple cases, unique scenarios.
  Bad for: Many tests with similar data, data reuse.

Strategy 2: Test data builders
  Create builder classes that produce test data with sensible defaults.
  TestConversation.builder().withTurns(5).withEntityData("Customer").build()
  Good for: Complex objects, many tests, easy to vary one aspect.

Strategy 3: Parameterized tests
  @ParameterizedTest + @CsvSource / @MethodSource for multiple input/output pairs.
  Good for: Testing one behavior across many inputs (field type identification, etc.).

Strategy 4: Test fixtures
  Pre-recorded real LLM responses stored as JSON files.
  Good for: Deterministic tests of the parsing layer (without calling the LLM).
  Bad for: Testing the LLM itself (use real calls).

Strategy 5: Test containers (databases, services)
  Spin up real dependencies in Docker.
  Good for: Integration tests against real Infinispan, real Artemis.
  Never mock these — use real instances.
```

### Flaky Test Prevention

Flaky tests (tests that sometimes pass and sometimes fail) destroy trust in the test suite.

```
Common causes and fixes:

  Cause: LLM non-determinism (temperature > 0)
  Fix: Test structural properties, not exact text. Assert status == "SUMMARY",
       not that the exact confirmationMessage is "I will create...".

  Cause: Time-dependent tests (sleep(), fixed timestamps)
  Fix: Use Clock injection, mock the clock, or use relative time assertions.

  Cause: Order-dependent tests (shared mutable state)
  Fix: Use @BeforeEach to reset state. Never share mutable state between tests.

  Cause: Race conditions in async tests
  Fix: Use Awaitility or CompletableFuture.get(timeout) instead of Thread.sleep().

  Cause: External API failures
  Fix: Use Assumptions.assumeTrue() to skip rather than fail when APIs are down.

  Cause: Test environment differences (port conflicts, path issues)
  Fix: Use random ports, relative paths, environment-independent configuration.
```

### Property-Based Testing

Instead of example-based tests (specific inputs → specific outputs), property-based tests verify that a property holds for all inputs in a defined domain.

```java
// Example-based (traditional):
@Test
void concatenate_twoStrings_producesCorrectResult() {
    assertEquals("hello world", concat("hello ", "world"));
}

// Property-based:
@Property
void concatenate_lengthPropertyHolds(@ForAll String a, @ForAll String b) {
    assertEquals(a.length() + b.length(), concat(a, b).length());
}
```

Java property-based testing libraries: jqwik (best for JUnit 5), QuickTheories.

**For AI systems:** Use property-based thinking without a library — generate diverse inputs and verify structural properties (valid JSON, required fields present, no invented entity names).

### Mutation Testing

Mutation testing verifies test quality by introducing bugs and checking that tests catch them.

```
Process:
  1. Take passing source code
  2. Introduce a small "mutation" (change + to -, flip a boolean, change > to >=)
  3. Run the test suite
  4. If tests still pass → "mutant survived" → tests don't catch this bug
  5. If tests fail → "mutant killed" → tests are effective

Mutation score = killed mutants / total mutants

Target: > 80% mutation score for critical business logic

Java tool: PIT (pitest.org) — integrates with Gradle
```

### Integration Test Patterns

#### Testcontainers
Spin up real Docker containers for dependencies. No mocks, no in-memory fakes.

```java
@Testcontainers
class InfinispanIntegrationTest {

    @Container
    static InfinispanContainer infinispan = new InfinispanContainer("infinispan/server:15.0");

    @Test
    void asyncJob_roundTrip_survivesDataGridStorage() {
        // Test with real Infinispan, not a mock
    }
}
```

#### Service Virtualization
For external APIs you can't control (LLM providers in non-LLM tests), use recorded responses:

```java
// Record real responses once, replay deterministically
@Test
void responseParser_realClaudeResponse_parsesCorrectly() {
    String recordedResponse = Files.readString(
        Path.of("src/testFunctional/resources/recorded/ask_a_person_summary_response.json"));
    AnalysisResponse parsed = AnalysisResponseHandler.parse(recordedResponse);
    assertEquals("SUMMARY", parsed.getStatus());
}
```

This tests the parser layer without LLM calls. Use real LLM calls for prompt quality tests.

---

## StudioAI-Specific Content

### Core Principles

#### REAL LLM Calls — No Mocking

```
FORBIDDEN:
  when(llmService.getAnswerFromLLM(any(), any())).thenReturn("{...}");
  Mockito.mock(ClaudeService.class);
  // Any form of mocking LLM responses

REQUIRED:
  // Real call to the actual LLM API
  String response = llmService.getAnswerFromLLM(List.of(systemPrompt), userQuery);
  assertNotNull(response, "LLM should return a non-null response");
  // Parse and validate the actual response
```

**Why no mocks?** Mocked LLM responses pass today and fail tomorrow when the model behaves differently. Real calls validate that the prompt + model + parser chain works end-to-end.

### Configurable Provider Selection

Every LLM test class must support running against either Claude or OpenAI via environment variables:

```java
/**
 * Base configuration for LLM integration tests.
 * <p>
 * Provider is selected via environment variable {@code LLM_TEST_PROVIDER}:
 * <ul>
 *   <li>{@code CLAUDE} — Uses Anthropic Claude (default)</li>
 *   <li>{@code OPENAI} — Uses OpenAI GPT</li>
 * </ul>
 * <p>
 * Required environment variables:
 * <ul>
 *   <li>{@code ANTHROPIC_API_KEY} — Required when provider is CLAUDE</li>
 *   <li>{@code OPENAI_API_KEY} — Required when provider is OPENAI</li>
 * </ul>
 */
@BeforeAll
static void setupProvider() {

    String provider = System.getenv("LLM_TEST_PROVIDER");
    if (provider == null || provider.isBlank()) {
        provider = "CLAUDE"; // default
    }

    String apiKey;
    if ("OPENAI".equalsIgnoreCase(provider)) {
        apiKey = System.getenv("OPENAI_API_KEY");
        Assumptions.assumeTrue(apiKey != null && !apiKey.isBlank(),
            "Skipping OpenAI tests — OPENAI_API_KEY not set");
    }
    else {
        apiKey = System.getenv("ANTHROPIC_API_KEY");
        Assumptions.assumeTrue(apiKey != null && !apiKey.isBlank(),
            "Skipping Claude tests — ANTHROPIC_API_KEY not set");
    }

    // Initialize LLMService with the selected provider
    llmService = createLLMService(provider, apiKey);
}
```

**Running tests:**
```bash
# Default: runs against Claude
ANTHROPIC_API_KEY=sk-ant-... ./gradlew testFunctional

# Against OpenAI
LLM_TEST_PROVIDER=OPENAI OPENAI_API_KEY=sk-... ./gradlew testFunctional

# Against both (CI pipeline)
ANTHROPIC_API_KEY=sk-ant-... OPENAI_API_KEY=sk-... LLM_TEST_PROVIDER=CLAUDE ./gradlew testFunctional
ANTHROPIC_API_KEY=sk-ant-... OPENAI_API_KEY=sk-... LLM_TEST_PROVIDER=OPENAI ./gradlew testFunctional
```

### Full JavaDoc on Every Test Method

Every test method MUST have JavaDoc that explains:
- **What** is being tested (the behavior under test)
- **Why** this test exists (what bug or requirement it validates)
- **Setup** conditions (what state is needed)
- **Expected** outcome (what a passing test proves)

```java
/**
 * Verifies that the analysis prompt for Ask A Person correctly identifies
 * a simple single-field request and returns a SUMMARY status with the
 * expected field configuration.
 * <p>
 * This test validates the happy path of Phase 1 analysis where no
 * clarification is needed. The LLM should recognize "ask for their name"
 * as a single Text field and produce a SUMMARY response without asking
 * any USER or SYSTEM questions.
 * <p>
 * <b>Setup:</b> Clean LLMService instance with no conversation history.
 * <br>
 * <b>Expected:</b> AnalysisResponse with status=SUMMARY, mainStep containing
 * one field of type Text.
 *
 * @see AnalysisResponseHandler#parse(String)
 * @see StepJSONService#analyzeStepGeneration
 */
@Test
@DisplayName("Simple single-field request produces SUMMARY without clarification")
void simpleRequest_returnsSummary_withSingleTextField() {
    // ...
}
```

---

### Test Categories

#### Category 1: LLM Response Validation Tests

Test that prompts produce valid, parseable responses.

```java
/**
 * Verifies that the LLM response for Ask A Person analysis is valid JSON
 * that can be parsed by {@link AnalysisResponseHandler}.
 */
@Test
@DisplayName("Analysis response is valid parseable JSON")
void analysisResponse_isValidJson() {

    String response = llmService.getAnswerFromLLMWithConversation(
        analysisPrompt, dynamicContext, List.of(userMessage));

    assertNotNull(response, "LLM must return a response");
    assertTrue(response.trim().startsWith("{"),
        "Response must be JSON, got: " + response.substring(0, Math.min(50, response.length())));

    AnalysisResponse parsed = AnalysisResponseHandler.parse(response);
    assertNotNull(parsed.getStatus(), "Parsed response must have a status field");
}
```

#### Category 2: Prompt Quality Tests

Test that prompts produce correct, high-quality output across diverse inputs.

```java
@ParameterizedTest
@CsvSource({
    "'ask for their full name',          Text",
    "'ask for their email address',      Email",
    "'ask for their date of birth',      Date",
    "'ask for the order quantity',        Number",
    "'ask for their phone number',       Phone"
})
@DisplayName("Correctly identifies field types from natural language")
void fieldTypeIdentification(String query, String expectedType) {
    // ...
}
```

#### Category 3: Prompt Caching Tests

Verify that Anthropic prompt caching works correctly.

```java
/**
 * Verifies that Anthropic prompt caching is active by making two
 * consecutive calls with the same static system prompt and checking
 * that the second call has cache_read_input_tokens > 0.
 */
@Test
@DisplayName("Prompt caching produces cache reads on second call")
@EnabledIf("isClaudeProvider")
void promptCaching_produceCacheReadsOnSecondCall() {
    // First call — cache write
    // Second call — cache read
    // Assert cache_read_input_tokens > 0 on second call
}
```

#### Category 4: ReAct Loop Tests

Test the SystemQuestionHandler agentic loop behavior.

```java
/**
 * Verifies that the infinite loop guard in SystemQuestionHandler
 * correctly blocks consecutive duplicate SYSTEM requests.
 */
@Test
@DisplayName("Infinite loop guard blocks consecutive duplicate SYSTEM requests")
void infiniteLoopGuard_blocksDuplicateSystemRequests() {
    // ...
}
```

#### Category 5: Cost Tracking Tests

Verify token accounting is accurate.

```java
/**
 * Verifies that LLMCostTracker correctly records token counts for a
 * complete step generation job including analysis, system questions,
 * and generation calls.
 */
@Test
@DisplayName("Cost report captures all token types and call counts accurately")
void costReport_capturesAllTokenTypes() {
    // ...
}
```

#### Category 6: Conversation Management Tests

Test truncation, history preservation, and context management.

```java
/**
 * Verifies that ConversationTruncator always preserves the first
 * message (Turn 1 — the original user request) even when truncating
 * a long conversation history to fit within the token budget.
 */
@Test
@DisplayName("Truncation always preserves Turn 1 (original request)")
void truncation_preservesTurnOne_evenWithLongHistory() {
    // ...
}
```

#### Category 7: Step Builder Tests

Validate step JSON output structure.

```java
/**
 * Verifies that AskAPersonStepBuilder produces valid step JSON from
 * a known LLM response, with all field types correctly mapped and
 * all attributes validated by FieldAttributeValidator.
 */
@Test
@DisplayName("Step builder produces valid JSON with correct field types")
void stepBuilder_producesValidJson_withCorrectFieldTypes() {
    // ...
}
```

---

### Test File Structure

```
src/testFunctional/java/app/krista/extensions/ai/studio_ai/
├── llm/
│   ├── LlmResponseValidationTest.java      // Category 1: JSON parsing
│   ├── PromptQualityTest.java              // Category 2: Output quality
│   └── PromptCachingTest.java              // Category 3: Cache behavior
├── agentic/
│   ├── ReactLoopTest.java                  // Category 4: ReAct loop
│   └── InfiniteLoopGuardTest.java          // Category 4: Loop termination
├── cost/
│   ├── CostTrackingIntegrationTest.java    // Category 5: Token accounting
│   └── CostReportAccuracyTest.java         // Category 5: Report validation
├── conversation/
│   ├── ConversationTruncationTest.java     // Category 6: Truncation
│   └── ConversationHistoryTest.java        // Category 6: History management
└── builder/
    ├── AskAPersonBuilderTest.java          // Category 7: Step builders
    ├── MakeADecisionBuilderTest.java       // Category 7: Step builders
    └── LoopBuilderTest.java               // Category 7: Step builders
```

---

### Test Writing Standards

#### JavaDoc Requirements (Non-Negotiable)

Every test method MUST have:

| JavaDoc Element | Required | Purpose |
|----------------|----------|---------|
| **First sentence** | Yes | What behavior is being tested |
| **Paragraph explaining why** | Yes | What bug/requirement this validates |
| **{@code Setup:}** | Yes | Pre-conditions and test data |
| **{@code Expected:}** | Yes | What a passing test proves |
| **{@code @see}** | When relevant | Link to the class/method under test |
| **{@code @param}** | For parameterized tests | Explain each parameter |

#### Test Method Naming Convention

```
[methodUnderTest]_[scenario]_[expectedBehavior]

Examples:
  analysisResponse_simpleQuery_returnsSummary()
  reactLoop_entityNotFound_terminatesWithEmptyData()
  costTracker_concurrentJobs_noThreadLocalLeakage()
  truncator_twentyTurnHistory_preservesTurnOne()
```

#### Assertions Style

```java
// GOOD: Meaningful assertion messages
assertEquals("SUMMARY", response.getStatus(),
    "Simple single-field request should produce SUMMARY, not " + response.getStatus());

// BAD: No message — failure gives zero context
assertEquals("SUMMARY", response.getStatus());
```

#### Test Class JavaDoc

Every test class must have class-level JavaDoc:

```java
/**
 * Integration tests for the Ask A Person analysis prompt.
 * <p>
 * These tests make real LLM API calls to validate that the analysis prompt
 * correctly identifies field types, asks appropriate clarifying questions,
 * and produces valid AnalysisResponse JSON.
 * <p>
 * Provider selection is controlled by {@code LLM_TEST_PROVIDER} environment
 * variable. Defaults to Claude. Set to "OPENAI" to test against GPT.
 * <p>
 * Required environment variables:
 * <ul>
 *   <li>{@code ANTHROPIC_API_KEY} — for Claude tests</li>
 *   <li>{@code OPENAI_API_KEY} — for OpenAI tests</li>
 * </ul>
 *
 * @see AnalysisResponseHandler
 * @see StepJSONService#analyzeStepGeneration
 */
class AskAPersonAnalysisTest {
```

---

### Test Execution & CI Integration

#### Local Development
```bash
# Run all functional tests against Claude (default)
ANTHROPIC_API_KEY=sk-ant-... ./gradlew testFunctional

# Run a specific test class
ANTHROPIC_API_KEY=sk-ant-... ./gradlew testFunctional --tests "*PromptQualityTest"

# Run against OpenAI
LLM_TEST_PROVIDER=OPENAI OPENAI_API_KEY=sk-... ./gradlew testFunctional
```

#### CI Pipeline (test against both providers)
```yaml
- name: Test against Claude
  env:
    ANTHROPIC_API_KEY: ${{ secrets.ANTHROPIC_API_KEY }}
    LLM_TEST_PROVIDER: CLAUDE
  run: ./gradlew testFunctional

- name: Test against OpenAI
  env:
    OPENAI_API_KEY: ${{ secrets.OPENAI_API_KEY }}
    LLM_TEST_PROVIDER: OPENAI
  run: ./gradlew testFunctional
```

#### Graceful Skip When Keys Missing

Tests MUST skip gracefully (not fail) when API keys are not set:
```java
Assumptions.assumeTrue(apiKey != null && !apiKey.isBlank(),
    "Skipping — API key not configured. Set ANTHROPIC_API_KEY or OPENAI_API_KEY");
```

---

## Relationship to Other Skills

| Skill | Relationship |
|-------|-------------|
| **`/test-case-writer`** (this) | Writes the tests |
| **`/relentless-fixer`** | Runs tests and fixes failures until 100% pass |
| **`/pre-merge-checklist`** | Verifies test coverage before merge |
| **`test-architect` agent** | Designs test strategy and infrastructure |

## Invocation

```
/test-case-writer ClaudeService — write tests for the Claude LLM integration
/test-case-writer BiDirectionalStepGenerationHandler — test the full Phase 1/Phase 2 flow
/test-case-writer coverage-report — identify untested code paths and write missing tests
/test-case-writer SystemQuestionHandler — test the ReAct loop with real LLM calls
```

## Completion Criteria

The skill is complete when:
1. All test methods have complete JavaDoc (what, why, setup, expected)
2. All test classes have class-level JavaDoc with provider configuration
3. LLM tests make REAL API calls — zero mocks
4. Tests are configurable via LLM_TEST_PROVIDER env variable
5. Tests skip gracefully when API keys are missing
6. Tests are organized in the correct source set (testFunctional)
7. All tests pass when run (`./gradlew testFunctional`)
8. Test method names follow the convention: `method_scenario_expected`
