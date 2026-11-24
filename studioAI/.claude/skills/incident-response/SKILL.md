---
name: incident-response
description: |
  Structured incident response for production issues. Follows a triage → diagnose → fix → verify → postmortem
  workflow. Prioritizes restoring service first, then root-cause analysis. Covers LLM provider outages,
  cost spikes, quality degradation, and infrastructure failures.
user-invocable: true
disable-model-invocation: false
argument-hint: <incident description or "postmortem" for post-incident review>
---

# Skill: Incident Response

## Purpose

When production is broken, every second counts. This skill provides a structured incident response workflow that prioritizes **restoring service first**, then **understanding why**, then **preventing recurrence**.

## Incident Categories for StudioAI

### Category 1: LLM Provider Outage
**Symptoms**: All step generation failing, HTTP 5xx from Claude/OpenAI
**Immediate**: Verify fallback provider is working. If primary=Claude and it's down, confirm OpenAI fallback activates.
**Check**: LLMService fallback logic — does it catch the right exception type?

### Category 2: Cost Spike
**Symptoms**: Token usage 2x+ normal, SigNoz alerts firing
**Immediate**: Check if a prompt change deployed recently (git log). Check if ReAct loops are running unbounded.
**Check**: LLMCostTracker reports for call counts and token distribution.

### Category 3: Quality Degradation
**Symptoms**: Users reporting wrong field types, missing fields, broken JSON
**Immediate**: Check if model version changed. Check if prompt files were modified. Check if entity data provider is returning garbage.
**Check**: Run 5 test generations and compare output quality to baseline.

### Category 4: Performance Degradation
**Symptoms**: Step generation taking 30s+ instead of normal 8-12s
**Immediate**: Check LLM provider latency (is it their slowdown?). Check if conversation history is unbounded (truncation broken?).
**Check**: Duration metrics in SigNoz telemetry.

### Category 5: Data/State Corruption
**Symptoms**: Async jobs stuck in wrong state, conversation history garbled
**Immediate**: Check DataGrid cluster health. Check if async job cleanup is running.
**Check**: AIAsyncJob state transitions, DataGrid connectivity.

---

## Response Workflow

### Phase 1: TRIAGE (0-5 minutes)
1. Identify the category
2. Assess blast radius (all users? one step type? one workspace?)
3. Check if fallback/safe-default is working
4. Communicate status

### Phase 2: STABILIZE (5-30 minutes)
1. If provider outage → verify failover
2. If cost spike → identify and revert recent changes
3. If quality issue → revert last prompt deployment
4. If performance → check for runaway loops

### Phase 3: DIAGNOSE (30 min - 2 hours)
1. Use /debug-investigator for root cause analysis
2. Collect evidence (logs, metrics, error messages)
3. Identify exact cause

### Phase 4: FIX & VERIFY
1. Apply minimal fix
2. Verify with test cases
3. Monitor for 30 minutes post-fix

### Phase 5: POSTMORTEM
```markdown
# Incident Postmortem

**Date:** [date]
**Duration:** [start to resolution]
**Impact:** [who was affected, how many]
**Severity:** [P1/P2/P3]

## Timeline
[Minute-by-minute from detection to resolution]

## Root Cause
[Exact cause]

## What Went Well
[Detection, response, communication]

## What Went Wrong
[Gaps in monitoring, slow response, missing fallbacks]

## Action Items
1. [Prevent recurrence]
2. [Improve detection]
3. [Improve recovery]
```

## Invocation

```
/incident-response Step generation failing for all users since 10:30am
/incident-response postmortem
```
