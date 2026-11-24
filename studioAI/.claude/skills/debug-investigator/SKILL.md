---
name: debug-investigator
description: |
  Deep investigation tool for complex bugs, production incidents, and mysterious failures.
  Follows a structured root-cause analysis methodology. Reads logs, traces code paths,
  reproduces issues, and identifies the exact root cause before proposing fixes. Never guesses —
  always proves.
user-invocable: true
disable-model-invocation: false
argument-hint: <error message, log snippet, symptom description, or ticket reference>
---

# Skill: Debug Investigator

## Purpose

When something is broken and nobody knows why, this skill performs structured root-cause analysis. It follows the evidence, never guesses, and proves the root cause before proposing a fix.

## Methodology: The 5-Phase Investigation

### Phase 1: Gather Evidence
- Read the error message/log/symptom exactly as reported
- Identify the affected code path (which service, which method, which phase)
- Check recent changes (git log) that might have introduced the issue
- Reproduce the issue if possible

### Phase 2: Form Hypotheses
- Based on evidence, form 2-3 possible root causes
- Rank by likelihood
- For each, identify what evidence would confirm or eliminate it

### Phase 3: Test Hypotheses
- For each hypothesis, trace the exact code path
- Read the relevant source files
- Look for the specific condition that would cause the observed behavior
- Use grep/search to find similar patterns elsewhere

### Phase 4: Prove Root Cause
- Identify the EXACT line/condition that causes the bug
- Explain the chain of events from trigger to symptom
- Verify no other explanation fits the evidence

### Phase 5: Prescribe Fix
- Propose the minimal fix that addresses the root cause
- Identify regression risks
- Suggest test cases that would catch this in the future

## StudioAI-Specific Investigation Patterns

### LLM Response Failures
```
Symptom: "LLM returned null response"
Check: ClaudeService/OpenAiService HTTP response code
Check: Token limit exceeded? (input + max_tokens > model limit)
Check: Rate limiting? (429 response)
Check: API key valid? Timeout?
```

### JSON Parse Failures
```
Symptom: "Failed to parse analysis response"
Check: Did LLM wrap JSON in markdown (```json```)?
Check: Did LLM return incomplete JSON (token limit hit mid-response)?
Check: Did prompt change break the expected schema?
Check: Is cleanJsonFormatting() handling the response format?
```

### Infinite ReAct Loop
```
Symptom: Job never completes, high token usage
Check: Is lastTransaction guard working?
Check: Is the entity/request actually available in the workspace?
Check: Is the LLM requesting data that the system can't provide?
```

### Cost Tracking Leaks
```
Symptom: Missing cost data, or costs attributed to wrong job
Check: Is clearCurrentJob() in a finally block?
Check: Is cleanup(jobId) called after generateReport?
Check: Are thread-locals being shared across virtual thread continuations?
```

### Conversation History Corruption
```
Symptom: AI "forgets" earlier context, or repeats questions
Check: Is ConversationTruncator dropping Turn 1?
Check: Is conversation history serializing correctly through DataGrid?
Check: Are message roles correct (user vs assistant)?
```

---

## Output Format

```markdown
# Investigation Report: [symptom]

## Evidence Collected
[What was observed, logs, error messages]

## Hypotheses
1. [Most likely] — [what would confirm]
2. [Alternative] — [what would confirm]

## Root Cause
[Exact cause with file:line reference]

## Chain of Events
1. [Trigger]
2. [Intermediate step]
3. [Failure point]
4. [Observed symptom]

## Recommended Fix
[Minimal change with rationale]

## Regression Test
[Test case that would catch this in the future]
```

## Invocation

```
/debug-investigator LLM returned null response for step generation
/debug-investigator Job abc-123 stuck in IN_PROGRESS for 5 minutes
/debug-investigator Phase 1 analysis returning QUESTION instead of SUMMARY after user confirmed
```
