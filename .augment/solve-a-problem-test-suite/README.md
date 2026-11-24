# Solve a Problem — Test Suite

**Status:** Production-ready — 132 tests covering the full Solve a Problem pipeline end-to-end.

---

## What it tests

End-to-end tests for the **Solve a Problem** catalog request of the StudioAI extension. Every test calls the same entry point a production user would — `service.solve(query, inputVariables, expectedOutputs)` — and verifies the full pipeline: input parsing → type formatting → prompt building → LLM call → script execution → response validation → final output.

---

## How to run

### First-time setup (once per clone)
`test.properties` is gitignored (contains API keys). Copy the template and fill in your keys:
```bash
cd studioAI/src/test/resources
cp test.properties.template test.properties
# then edit test.properties and paste your OpenAI + Claude keys
```
For mock mode the keys can stay as the placeholder values.

### Run the suite
```bash
cd studioAI
gradle solveAProblemTest
```

Runs all 132 tests with a mocked LLM. Completes in ~17 seconds. Free.

### To run against real Claude/OpenAI
Edit `studioAI/src/test/resources/test.properties`:
```properties
test.llm.mode=real          # switch from mock to real
test.llm.provider=Claude    # or OpenAI
```
Then run the same gradle command. Takes ~5.5 minutes, uses ~95 API calls per run.

**Switch back to `mock` afterwards** so daily builds stay free.

---

## Runtime

| Mode | Tests | Time |
|------|-------|------|
| Mock | 132 | ~17 s |
| Real (Claude) | 132 | ~5.5 min |

---

## What's covered

| Area | Tests |
|------|-------|
| Math & deterministic calculations | 7 |
| Text processing (summarize, translate, classify, extract, generate) | 6 |
| Data operations (merge, filter, sort, dedupe, format) | 7 |
| Type handling (Date, DateRange, MultiField, Entity, Table, List) | 9 |
| Output types (Currency, Phone, Address, Location, PickOne, etc.) | 8 |
| Script execution (GraalVM JavaScript) | 10 |
| Error & edge cases (invalid input, LLM failure, security) | 21 |
| Factual & real-world workflows | 8 |
| Concurrency (parallel solve() calls) | 2 |
| Provider parity (Claude + OpenAI) | 10 |
| Flake detection (key tests repeated 3×) | 9 |
| Performance baselines | 3 |
| Catalog-layer integration | 2 |
| Golden-file keyword matching | 3 |
| Cost tracking | 2 |
| File processing (PNG, JPEG, unsupported types) | 5 |
| Input validation at entry point | 10 |
| LLM response handling (null, non-JSON, exceptions) | 7 |
| Script security (eval, fetch, require blocked) + fallback | 7 |
| **Total** | **132** |

---

## File structure

```
studioAI/src/test/java/.../solveAProblem/suite/
├── SolveAProblemTestSuite.java         (79 tests — main suite)
├── LlmProviderParityTest.java          (10 — Claude + OpenAI)
├── FlakeCheckTest.java                 (9  — 3 repeated 3×)
├── PerformanceBaselineTest.java        (3  — timing assertions)
├── CatalogLayerIntegrationTest.java    (2  — entry-point test)
├── base/                               (shared setup + helpers)
├── config/                             (mock/real switch)
└── unit/                               (29 tests — error/edge cases)
```

One command, 9 files, 132 tests. Adding more is simple — tag the new class with `@Tag("solve-a-problem")` and it's picked up automatically.

---

## Sample terminal output

```
========================================================================================
SOLVE A PROBLEM TEST SUITE RESULTS
========================================================================================
Class                                              Tests   Pass   Fail  Time(s)
----------------------------------------------------------------------------------------
CatalogLayerIntegrationTest                            2      2      0     7.10
FlakeCheckTest                                         9      9      0     0.22
LlmProviderParityTest                                 10     10      0     0.19
PerformanceBaselineTest                                3      3      0     0.03
SolveAProblemTestSuite                                79     79      0     0.65
unit.FileProcessingTest                                5      5      0     0.20
unit.InputValidationTest                              10     10      0     0.32
unit.LlmResponseHandlingTest                           7      7      0     0.05
unit.ScriptFallbackAndSecurityTest                     7      7      0     0.08
----------------------------------------------------------------------------------------
TOTAL                                                132    132      0    10.55
========================================================================================
✓ ALL TESTS PASSED (132/132)
```

Detailed HTML report at `studioAI/build/reports/tests/solveAProblemTest/index.html`.

---

## Key design decisions

- **Dual mode (mock + real).** Mock for daily builds; real before releases. Same test code works in both.
- **Strict assertions in real mode.** "Wrong answer" fails the test — e.g., "40+40=79" is a bug, not LLM variability.
- **Both providers tested.** Claude and OpenAI both verified via parameterized tests.
- **Auto-discovery.** `@Tag("solve-a-problem")` filters project tests. New files with this tag are picked up automatically.

---

## Workflow

| When | Run |
|------|-----|
| Every PR / daily build | `gradle solveAProblemTest` (mock mode) |
| Before every release | Flip to real mode + same command |
| Investigating LLM flakiness | `gradle solveAProblemFlakeCheck` |
