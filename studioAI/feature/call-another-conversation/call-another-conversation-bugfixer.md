# Call Another Conversation (CST_1075) — Bug-Fix Playbook

> A practical, root-cause-first guide for diagnosing and fixing bugs in the **Call Another
> Conversation** step-generation feature. Read alongside the feature reference:
> [`call-another-conversation-step-generation.md`](./call-another-conversation-step-generation.md).
>
> **Modeled on** the in-repo `.augment/agents/bidirectional-step-generation.md` knowledge-base style
> (Error Handling → References) plus the `relentless-fixer` skill's root-cause ethos.

---

## How this guide stays valid (read once)

This is a **living document about a moving feature.** To keep it useful across merges and refactors:

- **It is branch-agnostic.** Fix the feature *wherever your current branch has it.* Do not check out
  a specific feature branch — by the time you read this, the feature has likely merged forward and the
  original feature branch is stale or gone. See §0.1 for how to confirm the code is present and how to
  locate it if it isn't.
- **Anchors are class + method names and log-message strings**, because those survive line-number
  drift. Any line numbers here are **approximate, as of the introducing commit** — grep the method or
  log string instead of trusting the number.
- **§5 "watch-areas" are point-in-time observations** (e.g. "X is dead code", "the prompt doesn't
  request Y"). Re-verify them against the live code before relying on them; a later change may have
  flipped them.
- When you fix a bug, **update the matching symptom in §3** so the next person benefits.

---

## 0. Non-negotiable rules (read before touching anything)

### 0.1 Confirm the feature code is present — by *files*, not by *branch*
This feature is identified by the presence of these (not by any branch name):

- `step_json_builder/CallAnotherConvStepBuilder.java` and `CallAnotherConvExpressionBuilder.java`
- `prompts/CallAnotherConvPrompt.java` and `prompts/CallAnotherConvAnalysisPrompt.java`
- resources `prompts/call_another_conv.txt` and `prompts/analysis/call_another_conv_analysis.txt`
- `CALL_ANOTHER_CONVERSATION` registered in `PromptProviderFactory`, `AnalysisPromptProviderFactory`,
  and `StepJSONBuilderProvider`

Quick check: `git grep -l "CallAnotherConvStepBuilder" -- 'studioAI/**'`.

If those are **absent**, you're on a branch from *before* the feature merged (a tell-tale sign: an
`InlineManageInfoDetector` comment claiming CST_1075 has "no step generation support" — true only on
pre-merge branches). Don't hardcode a branch to switch to. Locate the code by its immutable history:

```
git log --all --oneline -- studioAI/.../step_json_builder/CallAnotherConvStepBuilder.java
git branch -a --contains c8fc352e65     # c8fc352e65 = the commit that introduced the feature
```

Then move to a branch that contains it (your team's current release/integration line), not the
long-dead original feature branch.

### 0.2 Fix the root cause, not the symptom
Trace the full path (Phase 1 → SYSTEM loop → Phase 2 → builder) before editing. Patch **every** place
with the same defect, not just the reported case.

### 0.3 Never soften a correct test
Do not disable tests, comment out assertions, or weaken a correct assertion to get green. A failing
test with a correct assertion = a production defect; let it fail, log it, fix the system.

### 0.4 Don't run real-mode tests casually — they cost real LLM money
Reproduce in **mock mode** first (scripted Phase-1/Phase-2 responses). Run real-mode only deliberately.
- **`test.properties` is the single source of truth for mode and provider.** Do not add
  command-line overrides, env-var shims, or any workaround. If the file says `real`, real wins; if
  it says `mock`, mock wins. Confirm with the operator before any test run; never assume.
- **jstack is the canary, not the log.** The `StepGenerationTestConfig initialized — mode: ...`
  SLF4J line does **not** reach gradle's stdout (it goes to the test process's captured stdio).
  Within the first 30–60 s of any test run, snapshot the test worker:
  `jstack <pid> | grep -E '^"OkHttp|api\.anthropic|api\.openai|ClaudeService|OpenAiService'` —
  if those threads appear when you expected mock, kill immediately (cost incident in progress);
  when they appear in an *intended* real-mode run, that's just confirmation it's actually running.

### 0.5 Compile both main and test; stage new files
`gradle compileJava compileTestJava` after every change — a changed constructor signature (e.g. a new
hop in the `ConversationProvider` chain) breaks test files; fix the compile errors. `git add` any new
file immediately. Don't commit/push unless asked.

### 0.6 Editing a prompt file = mandatory guidelines + minimal tokens
Before changing ANY prompt file (a `*.txt` under `resources/prompts/**` or a `*Prompt.java`), you
**MUST** read and follow `.augment/agents/prompt-writing-guidelines.md`. Non-negotiable.
- **Keep prompts as short and simple as possible.** Every token in a system/analysis/generation prompt
  is re-sent on **every** LLM call, so lengthy or redundant prompt text directly raises input-token
  **cost** on each request (and can dilute the rules the model actually follows).
- **Prefer tightening or relocating an existing rule over adding new text.** When a fix needs a new
  rule, compress elsewhere so net length stays flat or shrinks. Put must-follow rules at the decision
  point (e.g. the pre-SUMMARY gate), not only at the top.
- No decoration, no repetition, no run-on sentences; `critical:` prefix for must-follow rules;
  examples only for genuinely complex cases. Rely on git for history — do not create `.backup` files.
- Most "the AI did the wrong thing" bugs are **prompt** bugs, not Java bugs (see §2).

---

## 1. First-response triage (5 questions)

Before reading code, pin down **where** the bug is:

1. **Which phase failed?** Get the `getJobResult` payload. `AWAITING_INPUT` with a bad question →
   Phase 1 (analysis prompt / SYSTEM loop). `COMPLETE` with wrong JSON → Phase 2 (generation prompt or
   builder). `FAILED` → an exception (check logs / the fallback in
   `BiDirectionalStepGenerationHandler.executeAnalysisPhase`'s catch block).
2. **Content bug or shape bug?** Wrong values/decisions ⇒ prompt. Missing/garbled keys, malformed
   `Expression` objects, wrong `channelId` ⇒ Java builder.
3. **Inline or separate mode?** Separate mode skips all mappings — many "mapping" bugs only apply inline.
4. **Simple or complex field types?** Complex types (List/MultiField/Entity/Address/DateRange) exercise
   the child-variable + Expression machinery; simple types don't.
5. **Did the LLM fetch `CHILD_CONVERSATION_VARIABLES`?** Grep the logs (§6). Whether it fetched changes
   what data Phase 2 had.

---

## 2. Diagnostic map — where each thing happens (by class + method)

Line numbers are intentionally omitted here — grep the method name. All Java is under
`studioAI/src/main/java/app/krista/extensions/ai/studio_ai/`.

| Concern | Class | Method / anchor |
|---|---|---|
| Pre-load conversations (main thread) | `catalog/StudioGenerativeAIArea` | `generateStepJSONJob` (the `CALL_ANOTHER_CONVERSATION` pre-load block) |
| Store conversations + pre-fetch child vars | `service/BiDirectionalStepGenerationHandler` | `executeAnalysisPhase` (the `preloadedConversations` block) |
| Phase 1 prompt + `<available_conversations>` | `service/AnalysisPromptProviderFactory` | `get` (CALL_ANOTHER_CONVERSATION case) + `buildConversationsSummary` |
| Phase 1 analysis prompt text (rules/flow) | `resources/prompts/analysis/call_another_conv_analysis.txt` | — |
| SYSTEM-question loop + loop guard | `service/SystemQuestionHandler` | `handleSystemQuestionLoop` (consecutive-duplicate guard) |
| SYSTEM data dispatch + conversation handlers | `service/AnalysisResponseHandler` | `handleSystemQuestion`; `handleAvailableConversationsRequest`; `handleAvailableConversationsByTopicRequest`; `handleChildConversationVariablesRequest`; `resolveConversationId` |
| Conversation name/topic matching | `service/ConversationMatcher` | `filter`; `filterByTopic`; `editDistance` |
| Child variable extraction | `service/ChildConversationVariableExtractor` | `extract`; `extractByStepType` |
| Nested type resolution | `service/ChildVariableNestingResolver` | `resolve` |
| Child vars → LLM text | `service/ChildVariablePromptFormatter` | `format` |
| Child inputs → AIContextVariable (Phase 2) | `service/ChildInputAIContextBuilder` | `buildFromConversationDetail`; `buildAIContextVariable` |
| Entity sub-field enrichment | `service/AIContextEntityEnricher` | `resolveEntitySubFields`; `lookupEntityFields` |
| Phase 2 prompt + `<<CHILD_INPUT_VARIABLES>>` | `prompts/CallAnotherConvPrompt` / `resources/prompts/call_another_conv.txt` | `get` |
| Phase 2 builder (final JSON) | `step_json_builder/CallAnotherConvStepBuilder` | `get`; `setConversationAttributes`; `resolveChannelId`; `setVariableMappings` |
| Expression building (typed values) | `step_json_builder/CallAnotherConvExpressionBuilder` | `buildInputVariableMapping`; `buildExpressionFromParam`; `formatConstantValue` |

---

## 3. Symptom → Root Cause → Where to look → Fix

> **Symptom** (what you observe) → **Likely cause** → **Where to look** (class.method / log string) →
> **Fix**. Confirm the cause in logs/code before editing.

### 3.1 Wrong / hallucinated target conversation
- **Symptom:** Generated `conversationName` doesn't exist, or the wrong one was picked.
- **Likely cause:** Analysis-prompt matching, not Java. `<available_conversations>` is the only allowed
  source of identity; the prompt's forgiving-match guidance over- or under-matched.
- **Where to look:** `call_another_conv_analysis.txt` (INPUT matching + "step 1 — identify target");
  `AnalysisPromptProviderFactory.buildConversationsSummary` (is the block populated?).
- **Fix:** Tune the prompt (follow `prompt-writing-guidelines.md`); don't relax a Java matcher the
  prompt may not even call. Confirm the conversation is actually pre-loaded (LIVE/TEST only).

### 3.2 "Conversation not found" although it exists
- **Symptom:** LLM can't find a conversation that is in the workspace.
- **Likely cause:** (a) it's a DRAFT (never pre-loaded); (b) pre-load returned empty; (c) the block
  wasn't injected.
- **Where to look:** logs `"Pre-loaded {} conversations for CST_1075"` and
  `"Stored {} pre-loaded conversations..."`. Count 0 ⇒ problem is in
  `conversationProvider.getConversations(LIVE, TEST)`, not the AI.
- **Fix:** Confirm `conversationProvider` is injected and returns the conversation in LIVE/TEST. DRAFT
  support would require changing the mode set in `StudioGenerativeAIArea.generateStepJSONJob`.

### 3.3 `channelId` wrong, empty, or "could not resolve" warning
- **Symptom:** `attributes.channelId` missing/wrong; log `"Could not resolve channelId for conversation
  '...' — using LLM-provided value"`.
- **Likely cause:** `resolveChannelId` couldn't match the LLM's `conversationName` (case-insensitive)
  against `optionsSettings["conversations"]` — usually a name mismatch (Phase-2 LLM altered
  casing/whitespace) or the conversation wasn't pre-loaded.
- **Where to look:** `CallAnotherConvStepBuilder.resolveChannelId` / `setConversationAttributes`.
- **Fix:** Ensure the Phase-2 prompt demands the exact `conversationName`. Don't remove the LLM-value
  fallback — it's the safety net.

### 3.4 Phase 2 generates empty/garbled values for complex inputs
- **Symptom:** A MultiField/Entity/List/Address input mapping is empty, has invented keys, or the LLM
  "guessed" sub-fields.
- **Likely cause:** `<<CHILD_INPUT_VARIABLES>>` was empty in Phase 2 because the LLM **never fetched**
  `CHILD_CONVERSATION_VARIABLES` (the pre-injected text summary populates `childVariablesByConvName`
  but **not** `childInputAIContextVariables`). See watch-area §5.2.
- **Where to look:** log `"Built {} childInputAIContextVariables for Phase 2"` — if absent, no fetch
  happened. `CallAnotherConvPrompt.get` (the `[]` default); `ChildInputAIContextBuilder` /
  `AIContextEntityEnricher`.
- **Fix:** Strengthen the analysis prompt's "fetch BEFORE asking/confirming for complex fields" rule so
  the fetch reliably fires. Never fabricate sub-fields in Java.

### 3.5 Malformed `Expression` object in `inputVariableMapping`
- **Symptom:** Runtime rejects the expression; wrong `language`/`yieldValue`; Entity/MultiField/Address
  throws a JS parse error; Date/Phone isn't an epoch/structured value.
- **Likely cause:** a formatting branch in `CallAnotherConvExpressionBuilder`:
  - Entity/MultiField/Address **must** be wrapped in `( ... )` (else JS parses `{...}` as a block) —
    `formatConstantValue`.
  - Date/DateTime/Time/Phone/PickOne/PickList go through
    `AskASystemEntityExpressionBuilder.formatValueForFieldType`; a bad `fieldType` from the LLM skips it.
  - `yieldValue` resolves via `KristaFieldTypeMap.YIELD_MAP` then a fallback (`resolveYieldValue`);
    unknown type defaults to `"Text"`.
  - RichText constants are quoted + switched to `Constant` language.
- **Where to look:** log `"Built expression for input parameter '...': language=..., yieldValue=...,
  expression='...'"` — prints exactly what was produced.
- **Fix:** Correct the specific branch; add the type to `KristaFieldTypeMap.YIELD_MAP` if it's a yield
  bug. Reuse the shared ManageInfo/AskASystem utilities — don't hand-roll formatting.

### 3.6 `outputVariableMapping` invented or dropped
- **Symptom:** Output mappings appear that the user never asked for, or a requested one is missing.
- **Likely cause:** Prompt. Both prompts say "NEVER invent output mappings; use ONLY the confirmed
  query." The builder passes the map through (`setVariableMappings`).
- **Where to look:** the CONFIRMED Phase-1 query + the "OUTPUT VARIABLE MAPPING" sections of both prompts.
- **Fix:** Prompt fix. The Java side is a pass-through — keep it that way.

### 3.7 Separate mode still carries mappings
- **Symptom:** `beginASeparateConversation=true` but `inputVariableMapping` is present.
- **Where to look:** `CallAnotherConvStepBuilder.setVariableMappings` (separate ⇒ clear input, empty
  output, early return). Confirm `getBooleanValue` parsed the flag (`"true"` string vs boolean).
- **Fix:** Ensure the flag is read correctly; the builder already enforces no-mappings for separate mode.

### 3.8 Infinite loop / repeated SYSTEM calls / stuck analysis
- **Symptom:** Analysis spins; logs repeat the same `SYSTEM:<TYPE>`; or `[LOOP DETECTED]` appears.
- **Likely cause:** the LLM re-requests the same data because it came back empty/unhelpful.
- **Where to look:** `SystemQuestionHandler.handleSystemQuestionLoop` — the guard blocks two
  **consecutive identical** calls by returning `[]` + `[LOOP DETECTED]`. It does **not** catch
  A-B-A-B alternation.
- **Fix:** Find *why* the data was empty (e.g. `resolveConversationId` returned null → child fetch
  failed) and fix that. Only touch the guard if the loop isn't consecutive-duplicate.

### 3.9 Entity sub-fields not resolved in a child input
- **Symptom:** an `EntityReference` child input has no sub-fields in Phase 2, so values can't be typed.
- **Where to look:** `AIContextEntityEnricher.lookupEntityFields` (cache miss → search → enrich →
  merge); `findEntity` (matches by entityId then name); requires `SystemDataProvider` non-null.
- **Fix:** Confirm the entity exists/searchable and `systemDataProvider` is passed through; check
  `mergeEnrichedFieldsProperties` re-merged fields under the right entity name.

### 3.10 NullPointerException / "ConversationProvider not available"
- **Symptom:** NPE in the analysis flow, or log `"ConversationProvider not available — cannot fetch
  conversation detail"`.
- **Likely cause:** the `ConversationProvider` (a CDI proxy) wasn't threaded through the constructor
  chain. It is **deliberately not** in `optionsSettings` (can't be Gson-serialized).
- **Where to look:** the chain `StudioGenerativeAIArea` → `BiDirectionalStepGenerationHandler` →
  `StepJSONService` → `SystemQuestionHandler` → `AnalysisResponseHandler.handleSystemQuestion(...)`.
- **Fix:** if you add a hop, pass the provider explicitly — never via `optionsSettings`.

### 3.11 Job stuck `PENDING` or returns `FAILED`
- **Symptom:** `getJobResult` never reaches `COMPLETE`.
- **Likely cause:** an exception on the async worker thread, or threadlocal/workspace context not
  propagated.
- **Where to look:** `StudioGenerativeAIArea.generateStepJSONJob` async submit
  (`ThreadLocalProxy.setAll/removeAll`); `BiDirectionalStepGenerationHandler.executeAnalysisPhase`
  catch block (falls back to the template `stepJSON` as COMPLETE, else FAILED). Find the logged trace.
- **Fix:** address the underlying exception. ⚠️ The fallback can mask a real failure as `COMPLETE`
  (returning the blank template) — inspect logs even when status is COMPLETE if output looks blank.

### 3.12 Title wrong / too long
- **Symptom:** step title isn't "Call <Name>" or exceeds the limit.
- **Likely cause:** Phase-2 prompt (title rule). The builder just round-trips `context.title` via
  `setNewTitle`. Note: this is **separate** from `CallAnotherConversationTitleGenerator` (that serves
  the GenerateStepTitle request, not generation).
- **Fix:** prompt fix in `call_another_conv.txt` ("title: concise, < 10 words").

### 3.14 Generated step JSON contains a `language: JavaScript` / FORMULA Expression (observed 2026-05-28)
- **Symptom:** user input mapping like `"set age to 32*2 as formula"` results in
  `"Age":{"type":"Expression","expression":"32*2","yieldValue":"Double","language":"JavaScript",...}`.
  Per product spec, CST_1075 `inputVariableMapping` accepts **only** CONSTANT or CONTEXT_VARIABLE —
  FORMULA / JavaScript / scripts are unsupported.
- **Likely cause:** the FORMULA path was previously wired across every layer
  (Phase-1 detection rule, Phase-2 grammar enum, Java builder dispatch). If you see this again, one
  of those re-introduced it.
- **Where to look:** Phase-1 prompt `call_another_conv_analysis.txt` — the "value type detection"
  block must NOT contain a `→ FORMULA` rule; it should map formula intent to a USER clarification.
  Phase-2 prompt `call_another_conv.txt` — `valueType` enum must be `"CONSTANT|CONTEXT_VARIABLE"`
  (no FORMULA). Java `CallAnotherConvExpressionBuilder` — no `buildFormulaExpression`, no
  `LANGUAGE_JAVASCRIPT` / `VALUE_TYPE_FORMULA` constants.
- **Fix:** make all three layers consistent. If only the prompt was changed but the builder still
  emits JavaScript Expressions for some other valueType string, fix the builder's fall-through
  (the safe default is CONSTANT, not JavaScript).

### 3.13 Inline entity create: placeholder fields / dropped value / wrong id (observed 2026-05-27)
- **Symptom:** user asks to call a conversation AND create an entity record with a field value (e.g.
  "call X and create test entity name 'BMW'"). The SUMMARY shows `with fields: [fields to be specified]`,
  puts the entity **name** where the entityId belongs, uses ecosystem/domain as the "definition source",
  and **drops the user's field value** (`name='BMW'`).
- **Likely cause:** the analysis LLM produced a SUMMARY on its first response **without** fetching
  `ENTITY_FULL_DEFINITION` for the matched entity, so it had no fields and fabricated/placeholdered the
  entity portion. Confirm in logs: a single `ANALYSIS` call straight to SUMMARY, **no** `SYSTEM` question
  for `ENTITY_FULL_DEFINITION`, while `<available_entities>` already contained the entity + its entityId.
- **Where to look:** `call_another_conv_analysis.txt` — the "fetch ENTITY_FULL_DEFINITION before SUMMARY"
  rule must be enforced at the **pre-SUMMARY validation checklist** (the decision point), not only at the
  top of the prompt. Compare the mature `analysis/manage_info_analysis.txt`, which centers entity
  enrichment and captures literal field values (`= 'literal'`).
- **Fix:** prompt-only (per §0.6 — read prompt-writing-guidelines.md, keep it short): (1) add a hard gate
  to the validation checklist so a SUMMARY is impossible while an inline entity op lacks its
  `ENTITY_FULL_DEFINITION`, and forbid placeholders / name-as-id / ecosystem-as-defSource; (2) give the
  entity CREATE grammar a literal-value slot (`fieldName (Type) = 'value'`), mirroring ManageInfo, so a
  user-provided value is carried into the CONFIRMED query (Phase 2 reads only that query). Verify the
  inline-ManageInfo Phase-2 path applies entity field values (`manage_info.txt` Entity ADD supports
  `fieldValue`).

---

## 4. Cost / telemetry attribution
- **Symptom:** wrong call-type attribution or missing metrics in `llmMetrics`.
- **Where to look:** call types are set per phase — `ANALYSIS`
  (`BiDirectionalStepGenerationHandler.executeAnalysisPhase`), `SYSTEM_QUESTION`
  (`SystemQuestionHandler.handleSystemQuestionLoop`), `STEP_GENERATION`
  (`StepJSONService.generateStepJSONFromAnalysis`). `LLMCostTracker.setCurrentJob` must be paired with
  `clearCurrentJob()` in a `finally`.
- **Fix:** any new LLM call must set a `LLMCallType` and clear the job in `finally`.

---

## 5. Known watch-areas — *re-verify before relying*

These were true when written; a later change may have flipped them. Each line tells you how to confirm.

### 5.1 `AVAILABLE_CONVERSATIONS` / `_BY_TOPIC`: wired but (currently) prompt-orphaned
The handlers (`AnalysisResponseHandler.handleAvailableConversations*`, via `ConversationMatcher`)
work, but the analysis prompt **pre-injects** conversations and (as written) doesn't instruct the LLM
to request them — so "conversation matching" bugs are usually in the prompt's use of the pre-injected
block, not in `ConversationMatcher`. **Verify:** read `call_another_conv_analysis.txt` — if it now
lists `AVAILABLE_CONVERSATIONS` as a SYSTEM request, this has changed and `ConversationMatcher`
becomes live.

### 5.2 Pre-injected child vars vs `childInputAIContextVariables`
Pre-fetch populates `childVariablesByConvName` (Phase-1 text only). Phase-2's `<<CHILD_INPUT_VARIABLES>>`
needs `childInputAIContextVariables`, populated **only** by an actual `CHILD_CONVERSATION_VARIABLES`
fetch. Prime suspect for §3.4. **Verify:** the `"Built {} childInputAIContextVariables"` log fired.

### 5.3 `ConversationSearchHelper` appears to be dead code
As of writing it has **no callers** — the live matcher is `ConversationMatcher`. **Verify:**
`git grep -n "ConversationSearchHelper" -- 'studioAI/**'` before editing it; if you're changing it to
fix matching, you're likely in the wrong file.

---

## 6. Log grep cheat-sheet (fastest way to localize)

Log message strings are stable anchors — grep these:

```
# Pre-load + storage
"Pre-loaded {} conversations for CST_1075"            # StudioGenerativeAIArea
"Stored {} pre-loaded conversations"                  # BiDirectionalStepGenerationHandler
"Pre-fetched child variables for '...'"               # per-conversation child-var pre-fetch

# Phase 1 / SYSTEM loop
"Handling SYSTEM question internally:"                # which SYSTEM data was requested
"INFINITE LOOP DETECTED"                              # consecutive-duplicate guard fired
"Built {} childInputAIContextVariables for Phase 2"   # the child fetch ran (key for §3.4)

# Phase 2 / builder
"Building Call Another Conversation step JSON"
"Resolved channelId '...'"  /  "Could not resolve channelId"
"Built inputVariableMapping with {} entries"
"Built expression for input parameter '...': language=..., yieldValue=..."
"Mapping input parameter '...' not found in child conversation's input variables"   # non-fatal
```

---

## 7. Reproduce & verify (no money wasted)

- **Reproduce in mock mode** with the existing harness: scripted `mockPhase1Responses(...)` +
  `mockPhase2Responses(...)` with `ScriptedUserSimulator`. Ready patterns (every mapping type, separate
  mode, type rejection, topic lookup, inline ManageInfo, …) live in
  `stepGeneration/suite/perStep/CallAnotherConversationTest`.
- **Shape regressions:** `stepGeneration/suite/phase2/CallAnotherConversationPhase2ShapeTest`.
- **Add a failing test that reproduces the bug first**, fix the root cause, then confirm it passes in
  mock mode. Use real mode only to validate prompt-behavior fixes, deliberately.
- **Compile gate:** `gradle compileJava compileTestJava` (catches signature-break regressions).

---

## 8. References

**Key classes** (under `studioAI/src/main/java/app/krista/extensions/ai/studio_ai/`):
`catalog/StudioGenerativeAIArea`, `service/BiDirectionalStepGenerationHandler`, `service/StepJSONService`,
`service/SystemQuestionHandler`, `service/AnalysisResponseHandler`, `service/AnalysisPromptProviderFactory`,
`service/PromptProviderFactory`, `service/ConversationMatcher`, `service/ChildConversationVariableExtractor`,
`service/ChildVariableNestingResolver`, `service/ChildVariablePromptFormatter`,
`service/ChildInputAIContextBuilder`, `service/AIContextEntityEnricher`, `service/SystemDataProvider`,
`service/SystemDataSummaryBuilder`, `step_json_builder/StepJSONBuilderProvider`,
`step_json_builder/CallAnotherConvStepBuilder`, `step_json_builder/CallAnotherConvExpressionBuilder`,
`prompts/CallAnotherConv{Analysis,}Prompt`.

**Prompts:** `resources/prompts/call_another_conv.txt`,
`resources/prompts/analysis/call_another_conv_analysis.txt`.

**Tests:** `src/test/.../stepGeneration/suite/perStep/CallAnotherConversationTest`,
`.../phase2/CallAnotherConversationPhase2ShapeTest`, `.../ProviderParityTest`;
fixture `src/test/resources/fixtures/stepGeneration/blank_CST_1075.json`.

**Companions:** [feature reference](./call-another-conversation-step-generation.md);
`.augment/agents/bidirectional-step-generation.md` (subsystem knowledge base);
`.augment/agents/prompt-writing-guidelines.md` (read before any prompt edit);
`studioAI/.claude/skills/relentless-fixer/SKILL.md` (root-cause fixing methodology).

---

**History (for locating code, not for switching to):** introduced by commit `c8fc352e65`. Use
`git branch -a --contains c8fc352e65` to find branches that have it. Line numbers in companion docs are
indicative as of that commit — anchor on class/method names and log strings.
