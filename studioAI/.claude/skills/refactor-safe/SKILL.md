---
name: refactor-safe
description: |
  Safe refactoring with guaranteed behavior preservation. Analyzes existing behavior, writes
  characterization tests if needed, performs the refactoring, and verifies nothing changed.
  Use when code needs restructuring but you cannot afford regressions.
user-invocable: true
disable-model-invocation: false
argument-hint: <file path, class name, or description of what to refactor>
---

# Skill: Safe Refactor

## Purpose

Refactoring is essential but dangerous. This skill ensures that behavior is **preserved exactly** through any refactoring by following a disciplined process: understand → characterize → refactor → verify.

## The Safe Refactoring Process

### Phase 1: Understand Current Behavior
1. Read the code to be refactored completely
2. Identify all callers (who depends on this code?)
3. Identify all side effects (logging, telemetry, state changes, external calls)
4. Document the current behavior contract

### Phase 2: Characterize (Write Tests First)
1. If tests don't exist, write **characterization tests** that capture current behavior
2. Tests must cover: happy path, error paths, edge cases, side effects
3. Run tests — they MUST pass against the current code before any changes
4. These tests become your safety net

### Phase 3: Refactor Incrementally
1. Make ONE change at a time
2. Run tests after each change
3. If tests fail → revert the last change and investigate
4. Never make multiple changes between test runs
5. Common safe refactorings:
   - Extract method (break up large methods)
   - Extract class (split responsibilities)
   - Rename for clarity
   - Replace conditional with polymorphism
   - Introduce records for data carriers

### Phase 4: Verify Completely
1. Run ALL tests (not just the ones you wrote)
2. Verify no behavioral changes (same inputs produce same outputs)
3. Verify no performance regressions
4. Check that logging and telemetry still work

### StudioAI-Specific Refactoring Concerns
- **Prompt changes during refactoring**: Even moving a prompt string can change whitespace, affecting token counts and caching. Verify token counts before/after.
- **Cost tracking thread-locals**: If refactoring LLM call paths, ensure the setCallType/clearCurrentJob lifecycle is preserved.
- **Conversation serialization**: If touching ConversationMessage or ConversationTurn, verify DataGrid round-trip still works.
- **AnalysisResponseHandler parsing**: If refactoring response handling, verify all 4 status types (USER, SYSTEM, SUMMARY, CONFIRMED) still parse correctly.

---

## Output

```markdown
# Refactoring Report: [what was refactored]

## Before
[Current structure, pain points, why refactoring is needed]

## Characterization Tests Written
[List of tests that capture current behavior]

## Changes Made
[Step-by-step list of refactoring operations]

## After
[New structure, improvements achieved]

## Verification
- [ ] All pre-existing tests pass
- [ ] All characterization tests pass
- [ ] No behavioral changes
- [ ] No performance regressions
```

## Invocation

```
/refactor-safe StepJSONService.java — too many responsibilities, need to split
/refactor-safe ClaudeService — extract common HTTP handling
```
