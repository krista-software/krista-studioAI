# CTO Code Review Report — KR-20405

**PR:** feature/KR-20405 → release/studioAI
**Reviewer:** CTO Senior Code Reviewer
**Date:** 2026-03-26
**Verdict:** APPROVED

---

## Verification Matrix

| # | Check | File | Verdict |
|---|-------|------|---------|
| 1 | Entity LLM call has `clearCurrentJob()` in finally | StepJSONService.java:437-442 | PASS |
| 2 | Request call path (operationType=null) skips entity block | StepJSONService.java:428 | PASS |
| 3 | Inline ManageInfo processed BEFORE entity routing | StepJSONService.java:364 vs 428 | PASS |
| 4 | `findEnrichedEntity` null → returns original stepJSON | AskASystemEntityBuilder.java:60-64 | PASS |
| 5 | Null/empty LLM output → returns original stepJSON | AskASystemEntityBuilder.java:52-55 | PASS |
| 6 | Prompt placeholder substitution matches PromptConstants | AskASystemEntityPrompt.java:60-63 | PASS |
| 7 | Prompt output keys align with builder input keys | Prompt L37-40 ↔ Builder L57,271,458,503 | PASS |
| 8 | Date/DateTime/Time → epoch conversion | ExpressionBuilder:544-546 via ExpressionFormatUtils | PASS |
| 9 | List → `(["..."])` with yieldValue `?[]` | ExpressionBuilder:356-374 | PASS |
| 10 | MultiField → parent + dot-notation subfields | ExpressionBuilder:317-354 | PASS |
| 11 | Phone → `({countryCode:X,nationalNumber:Y})` | ExpressionBuilder:548 | PASS |
| 12 | `estimatedConfig` removed from MainStepConfig | MainStepConfig.java | PASS |
| 13 | ConversationStep entity methods (set/remove/clear) | ConversationStep.java:582-590 | PASS |
| 14 | Searchable flag extraction via reflection | EntityFieldEnricher.java:170-187 | PASS |
| 15 | `[searchable]` tag in entity metadata summary | EntityService.java:306-309 | PASS |

---

## Findings

| # | Severity | Issue | Scope |
|---|----------|-------|-------|
| 1 | MEDIUM | Request call path (StepJSONService:476) missing `clearCurrentJob()` in finally | Pre-existing, not introduced by this PR |
| 2 | LOW | `AskASystemEntityPrompt` singleton without synchronization | Pre-existing pattern (same as `AskASystemPrompt`) |

No issues introduced by this PR. Both findings are pre-existing.

---

## APPROVED

All 15 checks pass. Entity routing has proper cost tracking. Fail-safe paths return original stepJSON (no broken JSON). Prompt/builder keys aligned. Field formatting delegates to tested ExpressionFormatUtils. Request call and inline ManageInfo paths verified untouched. No regressions.
