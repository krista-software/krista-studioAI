---
name: pre-merge-checklist
description: |
  Comprehensive pre-merge/pre-PR validation that ensures code is production-ready. Runs through
  a structured checklist covering code quality, test coverage, security, performance, AI-specific
  concerns (prompt integrity, cost tracking, caching), documentation, and deployment readiness.
  Use before creating a PR or merging to main.
user-invocable: true
disable-model-invocation: false
argument-hint: <branch name, or omit for current branch>
---

# Skill: Pre-Merge Checklist

## Purpose

The last line of defense before code reaches production. This skill runs a comprehensive checklist that catches issues that individual reviews miss. It's designed to be run on the current branch before creating a PR.

## The Checklist

### 1. Code Quality
- [ ] No TODO/FIXME/HACK comments in new code
- [ ] No hardcoded values that should be configurable (via LlmConstants or Configuration)
- [ ] No swallowed exceptions (empty catch blocks)
- [ ] Proper logging at appropriate levels (ERROR/WARN/INFO/DEBUG)
- [ ] Code style: blank lines after `{`, closing `}` on own line
- [ ] Small, focused methods (no method > 50 lines)
- [ ] No code duplication introduced

### 2. Test Coverage
- [ ] New code has corresponding tests
- [ ] Tests make real API calls where applicable (not mocked)
- [ ] Tests cover happy path AND error paths
- [ ] Tests actually run and pass (`./gradlew test`)
- [ ] Edge cases covered (null input, empty collections, max values)

### 3. AI-Specific Checks (StudioAI)
- [ ] Every new LLM call has `setCallType()` before and `clearCurrentJob()` in finally
- [ ] Prompt changes don't break JSON output parsing
- [ ] Static prompt content in cached block; dynamic in uncached block
- [ ] Before/after token counts documented for prompt changes
- [ ] ReAct loop changes preserve termination guard
- [ ] Conversation history changes preserve Turn 1 (anchor message)
- [ ] New step types have all 5 components (analysis prompt, generation prompt, builder, title generator, factory registration)

### 4. Security
- [ ] No API keys, passwords, or secrets in code or logs
- [ ] User input sanitized before prompt embedding
- [ ] No new external HTTP calls without timeout configuration
- [ ] Error messages don't expose internal details to users

### 5. Performance
- [ ] No blocking I/O on non-virtual threads
- [ ] No unbounded collections that grow with input size
- [ ] Thread-locals cleaned up in finally blocks
- [ ] Large strings (prompts, responses) not unnecessarily duplicated

### 6. Documentation
- [ ] Public API changes documented
- [ ] Non-obvious logic has inline comments
- [ ] Prompt changes include the "why" in commit message

### 7. Deployment Readiness
- [ ] No breaking changes to existing behavior (or migration path documented)
- [ ] Feature flags if needed for gradual rollout
- [ ] Telemetry attributes stay backward-compatible (LlmMetricsTelemetryEmitter)
- [ ] DataGrid schema changes are backward-compatible (async jobs survive restart)

---

## Output

```markdown
# Pre-Merge Report

**Branch:** [branch name]
**Files changed:** [count]
**Status:** READY / NEEDS FIXES

## Checklist Results
[Each item: PASS / FAIL / N/A with details for failures]

## Blocking Issues
[Must fix before merge]

## Warnings
[Should fix but not blocking]

## Approved
[Checklist items that passed cleanly]
```

## Invocation

```
/pre-merge-checklist
/pre-merge-checklist feature/KR-20387
```
