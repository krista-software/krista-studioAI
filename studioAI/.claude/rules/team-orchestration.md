---
description: >
  Core team orchestration rule. Routes work to the correct specialist agent
  based on task type. Enforces quality gates and testing standards.
  Always active for all team members.
---

# Team Orchestration Guide

## Agent Routing

When working on tasks, use the appropriate specialist agent:

| Task Type | Agent | When |
|-----------|-------|------|
| Backend code, features, bug fixes | **elite-engineer** | Any Java/backend implementation work |
| Frontend/UI components | **ui-ux-fullstack-savant** | Angular, UI, BFF, styling work |
| Architecture & design review | **cto-reviewer** | Specs, architecture plans, design decisions |
| Code review against requirements | **cto-code-reviewer** | Post-implementation review, PR review |
| System design & specifications | **system-architect** | New system design, feature breakdown |
| Test creation & infrastructure | **test-architect** | Writing tests, test infrastructure |
| Documentation | **docs-writer** | User guides, API docs, READMEs |

## How to Invoke Agents

Tell Augment which agent to use naturally:
- "Use the **elite-engineer** agent to implement the retry mechanism"
- "Have the **cto-reviewer** agent review this architecture"
- "Use the **test-architect** agent to create integration tests for this handler"

Or let Augment auto-select based on context — the agent descriptions guide selection.

## Quality Gates (Non-Negotiable)

### Testing Standards
- **E2E and integration tests are the default** — not unit tests for getters/setters
- **Use real dependencies** (test containers, real databases) — mocks are a last resort
- **Tests MUST be run** after creation — unexecuted tests don't count
- **Tests MUST pass** before claiming completion

### Before Claiming Any Task Complete
1. All requirements addressed
2. Edge cases handled
3. Error handling is comprehensive
4. Tests written, run, and passing
5. Code follows project conventions

### Review Workflow
For significant changes, use this sequence:
1. **elite-engineer** (or **ui-ux-fullstack-savant**) → implements
2. **test-architect** → writes and runs tests
3. **cto-code-reviewer** → reviews against requirements

## Technology Stack Constraints

- **Java 21** — use virtual threads, records, sealed classes, pattern matching
- **No Spring, Quarkus, or similar** — use krista-infra frameworks only
- **Apache Artemis** via `app.krista.infra.esb` — for messaging
- **Infinispan 15** via `app.krista.infra.dataGrid` — for caching/data grid
- **Gradle with Groovy** — build system
- **JUnit 5** — testing (no mocks; use test containers from dev-labs)
- **SLF4J** — logging

## Code Style

- Blank lines after every open brace `{`
- Closing brace `}` on its own line always
- Small, focused methods with single responsibilities
- Prefer composition over inheritance
- Never swallow exceptions silently

## File & Method Size Limits (Enforced)

These limits apply to **production code** (`src/main/java`). Test files are exempt.

| Rule | Limit | Consequence |
|------|-------|-------------|
| **Max file size** | **500 lines** | New files > 500 lines will be rejected. Existing files pushed over 500 must be split. |
| **Max method size** | **30 lines** | Methods > 30 lines must be extracted into smaller focused methods. |
| **Max parameters** | **5 per method** | Use records or builder pattern to group. |
| **Max nesting** | **3 levels** | Use early returns or extract helpers. |

**Test files exception:** Test classes (`src/test*/**`) are exempt from file size limits — test methods are self-contained and co-location aids readability.

---

## StudioAI-Specific Routing Rules

The general routing table above applies to all work. For tasks specific to this AI application, use the more detailed routing below.

### Task-Type Routing Matrix

| Task | Lead Agent | Secondary Agent | Notes |
|---|---|---|---|
| Prompt engineering (modifying `.txt` / `PromptBuilder` files) | **elite-engineer** | **test-architect** (verify output quality with real calls) | Never treat as a docs change — prompts affect correctness and cost |
| New step type (end to end) | **system-architect** (design) | **elite-engineer** (implement) then **test-architect** (test) | Requires design spec before implementation; 5-component checklist |
| LLM provider change (model version, new provider) | **elite-engineer** | **cto-reviewer** (cost and architecture review) | Token counts and caching semantics may change |
| AI pattern change (ReAct loop, HITL, routing logic) | **system-architect** (design first) | **elite-engineer** (implement) | Never implement agentic pattern changes without a prior spec |
| Cost optimisation (reduce tokens, improve cache hit rate) | **elite-engineer** | **cto-reviewer** (validate the approach) | Measure before and after with real API calls |
| Prompt optimisation (quality, reliability, format) | **elite-engineer** | **test-architect** (verify output quality) | Must include before/after token counts in PR |
| New LLM call added anywhere | **elite-engineer** | **cto-code-reviewer** (verify full cost-tracking lifecycle) | Every call needs `setCallType`, `clearCurrentJob` in finally |
| Conversation management changes (truncation, history) | **elite-engineer** | **test-architect** (truncation boundary tests) | — |
| Cost report or telemetry changes | **elite-engineer** | **cto-code-reviewer** | `LlmMetricsTelemetryEmitter` and `LLMCostTracker` must stay in sync |
| AI architecture documentation | **docs-writer** | — | Must use the standard AI glossary terms |

### Mandatory Sequences (Non-Negotiable)

**Adding a new step type:**
1. **system-architect** produces a spec that covers all five components (analysis prompt, generation prompt, builder, title generator, factory registration)
2. **cto-reviewer** approves the spec (especially token budget and caching strategy)
3. **elite-engineer** implements
4. **test-architect** writes and runs tests including real API calls for the analysis and generation prompts
5. **cto-code-reviewer** verifies cost tracking lifecycle and prompt/DTO schema alignment

**Changing the Phase 1 / Phase 2 async flow:**
1. **system-architect** produces a spec describing the new conversation state that must survive DataGrid round-trip
2. **elite-engineer** implements
3. **test-architect** verifies the async job state transitions (PENDING → IN_PROGRESS → COMPLETE / FAILED)

**Modifying the ReAct loop in SystemQuestionHandler:**
1. **system-architect** must confirm the termination condition is still provably finite
2. **elite-engineer** implements, preserving the consecutive-duplicate guard
3. **test-architect** writes a test that exercises the loop guard (simulated duplicate system calls)

### Quality Gates Specific to StudioAI

These apply in addition to the standard quality gates above:

- No LLM call without `LLMCallType` assignment and `clearCurrentJob()` in a `finally` block
- No agentic loop without a termination guard (consecutive-duplicate or equivalent)
- No prompt change without before/after token counts logged and reviewed
- No new step type without all five components implemented and registered
- No Phase 1 / Phase 2 changes without async job state-transition tests passing
- Static system prompt block must never contain dynamic (per-call) data
