# StudioAI Step Generation — Test Suite

End-to-end test suite for the AI-driven step generation feature
(`StudioGenerativeAIArea.generateStepJSONJob`).

## What this suite tests

The Step Generation feature lets a Krista user describe a step in natural language and have the
AI generate the runtime step JSON. The suite catches regressions in:

- LLM analysis (Phase 1) — clarification questions, summaries, confirmation
- LLM generation (Phase 2) — step-type-specific JSON shape
- Builders — transformation of LLM intermediate into the final runtime step JSON
- Async orchestration — job state machine (`PENDING → AWAITING_INPUT → COMPLETE/FAILED`)
- Multi-turn conversation history
- Concurrency / parallel jobs
- Provider parity (Claude vs OpenAI)
- Error handling / sanitization
- Performance baselines

## Run modes

Modes are controlled by `studioAI/src/test/resources/test.properties`:

| Setting | Meaning |
|---|---|
| `test.llm.mode=mock` | LLM responses stubbed; tests deterministic, fast, free. Default. |
| `test.llm.mode=real` | LLM calls hit the real provider. Costs API tokens. Validates true behaviour. |
| `test.llm.provider=Claude` | Use Claude (default) — needs `claude.api.key`. |
| `test.llm.provider=OpenAI` | Use OpenAI — needs `openai.api.key`. |

API keys: place in `test.properties` (gitignored). Suite tooling never reads them.

## Test counts

| Mode | Tests that run |
|---|---|
| Mock (default) | 437 actively assert, 24 skip (real-mode tagged) |
| Real (the 24 real-mode tagged tests only) | 24 |
| Real (every dual-mode test against the real LLM) | up to ~320 |

The 130 mock-only tests verify orchestration / state-machine / input validation / error handling
— code paths that don't exercise LLM behaviour. They're correctly mock-only.

## Commands

All commands run from `studioAI/`.

### Default (mock mode — every commit)

```bash
gradle stepGenerationTest
```
Runs 437 mock tests + 24 skipped real-mode tagged tests. Typical wall-clock: 10–20 seconds.
Real-mode tagged tests skip via `Assumptions`.

### Real-mode tagged tests only (Sections 7, 11, 12)

```bash
# Step 1: in test.properties set:
#   test.llm.mode=real
#   test.llm.provider=Claude       (or OpenAI)
# Step 2:
gradle stepGenerationTestFull \
  --tests "app.krista.extensions.ai.studio_ai.stepGeneration.suite.MultiTurnCrossCuttingTest" \
  --tests "app.krista.extensions.ai.studio_ai.stepGeneration.suite.ProviderParityTest" \
  --tests "app.krista.extensions.ai.studio_ai.stepGeneration.suite.FlakeCheckTest"
```
Runs ~19 real-mode tests (5 multi-turn + 5 single-provider parity + 9 flake-check). Typical
wall-clock: 5–15 minutes. Cost: a few dollars per provider.

### Full real-mode (every dual-mode test against the real LLM)

```bash
# test.properties: test.llm.mode=real + matching api.key
gradle stepGenerationTestFull
```
Runs ALL 357 tagged tests with the real LLM driving dual-mode tests. The 130 mock-only tests
still use scripted responses (their `Assumptions.assumeTrue(isMockMode())` makes them skip when
they would assert on scripted question text). Typical wall-clock: 30–90 minutes. Cost: $10–30
per provider depending on prompt size and turn counts.

> **WARNING:** Running full real mode is expensive. Use for nightly / release validation only,
> never routine development. Always flip `test.llm.mode=mock` back when done.

### Single class

```bash
gradle stepGenerationTest --tests "app.krista.extensions.ai.studio_ai.stepGeneration.suite.perStep.AskAPersonTest"
```

### Single test

```bash
gradle stepGenerationTest --tests "app.krista.extensions.ai.studio_ai.stepGeneration.suite.perStep.AskAPersonTest.compoundFormFieldsBasicTypes"
```

### Verbose (see each test as it fires)

Add `--info` to any command above.

## Where to read results

After every run, the gradle task prints a per-class summary table to the terminal:

```
========================================================================================
STEP GENERATION TEST SUITE RESULTS
========================================================================================
Class                                               Tests   Pass   Fail  Time(s)
----------------------------------------------------------------------------------------
perStep.AskAPersonTest                                 31     30      1     3.16
...
TOTAL                                                 357    436      1     8.39
========================================================================================
1 TEST(S) FAILED — see build/reports/tests/stepGenerationTest/index.html
```

Full HTML report (per-test status, stack traces, captured output) at:

```
studioAI/build/reports/tests/stepGenerationTest/index.html
```

## Production defects surfaced by the suite

See `FINDINGS.md` next to this README. **Failing tests in that file are intentional** — they
assert the correct contract and the failure surfaces a real production defect. Per the bug-blind
discipline, **never soften an assertion to make a failing test green**; the test loses its value
once it does.

## Suite organisation

```
suite/
├── README.md                       (this file)
├── FINDINGS.md                     (production defects surfaced)
├── base/                           (BaseStepGenerationTest, Scenario, DualModeAssertions, ...)
├── config/                         (StepGenerationTestConfig — reads test.properties)
├── fixtures/                       (blank step JSONs, request/entity fixtures)
├── simulator/                      (ScriptedUserSimulator, HaikuUserSimulator)
├── perStep/                        (per-step-type tests — 9 files, dual-mode)
├── phase2/                         (Phase 2 shape verification — 9 files, dual-mode)
├── unit/                           (orchestration / async / error / validation — mock-only)
├── MultiTurnCrossCuttingTest.java  (Section 7 — real-mode stress)
├── ProviderParityTest.java         (Section 11 — Claude vs OpenAI parity, real-mode)
├── FlakeCheckTest.java             (Section 12 — flake detection, real-mode @RepeatedTest)
└── PerformanceBaselineTest.java    (Section 13 — timing baselines, mock-only)
```

## The dual-mode pattern

Tests in `perStep/` and `phase2/` are dual-mode. The same test method runs in both modes via the
`runJob` / `runShape` helpers: mock mode applies scripted Phase 1/Phase 2 stubs, real mode swaps
in `HaikuUserSimulator` against the same goal. Assertions are mode-aware — mock mode strict
(exact counts / positions), real mode bounded (counts within ±tolerance, required types present
at any position).

## Mock-only tests

Tests that assert on exact `AWAITING_INPUT` question text or scripted multi-turn sequences the
real LLM cannot reproduce are gated with `Assumptions.assumeTrue(isMockMode())` and documented
inline.
