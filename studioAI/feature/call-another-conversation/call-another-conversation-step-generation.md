# Call Another Conversation — Step Generation (CST_1075)

> **Permanent reference** for the "Call Another Conversation" step-generation feature in the
> StudioAI extension. Written so that an LLM or a new developer with **zero prior context** can
> read only this file and understand, use, and continue working on the feature.

---

## ⚠️ Read this first — confirm the code is present

This doc is **branch-agnostic**: work on the feature wherever your current branch has it. Identify the
feature by the presence of its files/classes, **not** by a branch name (the original feature branch is
likely merged forward and stale by the time you read this).

**Presence check:** `git grep -l "CallAnotherConvStepBuilder" -- 'studioAI/**'`. The feature is present
when these exist: `step_json_builder/CallAnotherConv{Step,Expression}Builder.java`,
`prompts/CallAnotherConv{Analysis,}Prompt.java`, resources `prompts/call_another_conv.txt` +
`prompts/analysis/call_another_conv_analysis.txt`, and `CALL_ANOTHER_CONVERSATION` registered in
`PromptProviderFactory`, `AnalysisPromptProviderFactory`, and `StepJSONBuilderProvider`.

**If those are absent**, you're on a branch from *before* the feature merged. A tell-tale sign is an
`InlineManageInfoDetector` comment claiming CST_1075 has *"no step builders (no step generation
support)"* — that is true only on pre-merge branches and is **outdated** once the feature is present.
To locate the code without guessing a branch:

```
git log --all --oneline -- studioAI/.../step_json_builder/CallAnotherConvStepBuilder.java
git branch -a --contains c8fc352e65    # c8fc352e65 = the commit that introduced the feature
```

**Provenance (history, not an instruction to switch):** introduced by commit `c8fc352e65`
("call another conversation step generation", 2026-04-09, 31 files / +4460 lines), originally on
`feature/KR-20485` (which merged in `feature/KR-20624`).

**On line numbers:** the file:line references below are **indicative, as of commit `c8fc352e65`**, and
will drift across merges/refactors. The stable anchors are the **class + method names**; grep those.

All Java paths are relative to:
`studioAI/src/main/java/app/krista/extensions/ai/studio_ai/`
Prompt resources are under `studioAI/src/main/resources/prompts/`.

---

## 1. Overview

### What it is
"Call Another Conversation" is a Krista conversation **step type**, identified by the code
**`CST_1075`**. It lets one conversation invoke **another conversation** as a sub-step — either
inline (the child runs within the current flow, exchanging variables) or as a separate independent
thread.

This feature adds **AI step generation** for that step type: a user types a plain-English request
(e.g. *"Call the Credit Check conversation and pass current.customer.ssn to its ssn input"*) and
StudioAI generates the fully-formed step JSON, including the resolved target conversation, channel,
and properly typed input/output variable mappings.

### The problem it solves
Manually authoring a Call Another Conversation step requires the builder to know the exact target
conversation name, its topic/channel id, and the precise input/output variable names and field
types of the **child** conversation — none of which are visible in the current conversation's
context. This feature automates that: it discovers available conversations, inspects the child's
inputs/outputs on demand, validates the user's mappings against the real schema, and emits correct,
type-safe JSON — **without hallucinating** conversation names or variable structures.

### Where it fits in StudioAI
StudioAI generates conversation steps through a generic **two-phase, bi-directional** pipeline
(Phase 1 = Analysis/clarification, Phase 2 = JSON generation) that is shared by all AI-generated
step types (Ask A Person `CST_1040`, Ask A System `CST_1050`, Inform A Person `CST_1030`, Make A
Decision `CST_1070`, Loop `CST_1100`, Manage Information `CST_1130`, Person Makes A Request
`CST_1010`, System Trigger, …). CST_1075 is **one more step type plugged into that pipeline** via
the standard five-component pattern (analysis prompt, generation prompt, step builder, title
generator, factory registration). What makes it special is the extra machinery it needs to inspect
*other* conversations — pre-loading conversations, fuzzy name matching, and child-variable
extraction.

---

## 2. Feature Flow — End to End

The feature is asynchronous: the caller submits a job, then polls for the result. A "system
question loop" lets the LLM request data (like a child conversation's variables) mid-analysis.

### 2.1 ASCII flow diagram

```
                        ┌──────────────────────────────────────────────┐
 USER (Studio UI)       │ Catalog request: GenerateStepJSONJob          │
   "Call Credit Check,  │  stepType = "CST_1075"                        │
    map ssn input"      └───────────────────────┬──────────────────────┘
                                                 │
                       StudioGenerativeAIArea.generateStepJSONJob()  [catalog/]
                                                 │  (MAIN THREAD)
        ┌────────────────────────────────────────┼─────────────────────────────────┐
        │ 1. jobId = "step_gen_" + UUID                                              │
        │ 2. asyncDbService.put(jobId, PENDING)                                      │
        │ 3. LLMCostTracker.startTracking(jobId, stepType)                           │
        │ 4. IF stepType == CST_1075:                                                │
        │       preloaded = conversationProvider.getConversations(LIVE, TEST)        │
        │       (bypasses role filtering — must run on main thread)                  │
        │ 5. submit async task → executorService                                    │
        └────────────────────────────────────────┬─────────────────────────────────┘
                                                 │  returns { "Job Id": jobId }
                                                 ▼  (ASYNC THREAD)
       BiDirectionalStepGenerationHandler.executeAnalysisPhase(... preloaded)
        ┌────────────────────────────────────────┼─────────────────────────────────┐
        │ a. optionsSettings["conversations"] = toConversationMaps(preloaded)        │
        │ b. For each preloaded conv: fetch detail, extract child vars,              │
        │      optionsSettings["childVariablesByConvName"] = {name → formattedText}  │
        │      (so the LLM sees child inputs/outputs WITHOUT a round-trip)           │
        │ c. new StepJSONService(... conversationProvider)                           │
        │ d. LLMCostTracker.setCallType(ANALYSIS)                                    │
        └────────────────────────────────────────┬─────────────────────────────────┘
                                                 ▼
                      StepJSONService.analyzeStepGeneration()  ===== PHASE 1 =====
                        - AnalysisPromptProviderFactory.get(CST_1075)
                            → CallAnotherConvAnalysisPrompt + <available_conversations> block
                        - llmService.getAnswerFromLLMWithConversation(...)
                        - SystemQuestionHandler.handleSystemQuestionLoop(...)
                                                 │
                    ┌────────────────────────────┴───────────────────────────┐
                    ▼                                                          │
        LLM returns one of:                                                    │
          QUESTION(USER)  ─────────► job = AWAITING_INPUT ──► user answers ────┘ (re-run Phase 1
          QUESTION(SYSTEM) ───────► handled IN-LOOP (no user):                    via continueAnalysis
              CHILD_CONVERSATION_VARIABLES  ─► fetch child detail, extract vars     WithUserResponse)
              AVAILABLE_CONVERSATIONS[_BY_TOPIC] ─► ConversationMatcher.filter
              ENTITY_METADATA / ENTITY_FULL_DEFINITION ─► entity enrichment
              (loop feeds data back to LLM, repeats until non-SYSTEM)
          SUMMARY ────────────────► job = AWAITING_INPUT (await "yes") ───────┐
          CONFIRMED ──────────────► proceed to Phase 2                        │ user confirms → CONFIRMED
                                                 │ ◄───────────────────────────┘
                                                 ▼
                  StepJSONService.generateStepJSONFromAnalysis()  ===== PHASE 2 =====
                        - (optional) inline ManageInfo processed first
                        - PromptProviderFactory.get(CST_1075)
                            → CallAnotherConvPrompt (+ <<CHILD_INPUT_VARIABLES>>)
                        - LLMCostTracker.setCallType(STEP_GENERATION)
                        - llmService.getAnswerFromLLM(...)  → raw JSON
                        - StepJSONBuilderProvider.get(CST_1075) → CallAnotherConvStepBuilder
                            → resolves channelId, builds Expression objects, sets title
                                                 │
                                                 ▼
                        asyncDbService.put(jobId, COMPLETE, finalStepJSON)
                                                 │
   USER POLLS ─► StudioGenerativeAIArea.getJobResult(jobId) ─► { status, result/question, llmMetrics }
```

### 2.2 Step-by-step

1. **Entry point.** `StudioGenerativeAIArea.generateStepJSONJob(...)`
   (`catalog/StudioGenerativeAIArea.java:327`) is a catalog request taking six string fields:
   `Query`, `Conversation Definition`, `Step JSON`, `Step Type`, `Options`, `Previous Step ID`.
   It validates LLM configuration, creates a job id `"step_gen_" + UUID`, stores a `PENDING` job,
   and captures workspace context.

2. **Pre-load (CST_1075 only).** Because the async worker thread cannot do role-bypassing workspace
   access, the entry point pre-loads conversations on the **main thread**
   (`StudioGenerativeAIArea.java:380-385`): `conversationProvider.getConversations(Set.of(LIVE, TEST))`.
   DRAFT conversations are never loaded.

3. **Async submission.** A `BiDirectionalStepGenerationHandler` is created with the
   `ConversationProvider` and the work is submitted to `executorService`
   (`StudioGenerativeAIArea.java:387-398`). The request returns immediately with `{ "Job Id": jobId }`.

4. **Analysis setup.** `BiDirectionalStepGenerationHandler.executeAnalysisPhase(...)`
   (`service/BiDirectionalStepGenerationHandler.java:53`):
   - Converts the pre-loaded `ConversationSummary` list into maps via
     `SystemDataProvider.toConversationMaps(...)` and stores them under
     `optionsSettings["conversations"]` (line 71-76).
   - **Pre-fetches each conversation's child variables** (line 82-108): for every pre-loaded
     conversation it calls `conversationProvider.getConversationDetail(id)`, runs
     `ChildConversationVariableExtractor.extract(...)`, formats with
     `ChildVariablePromptFormatter.format(...)`, and stores the result under
     `optionsSettings["childVariablesByConvName"]` (a `Map<conversationName, formattedSummary>`).
     This lets the analysis LLM see each conversation's inputs/outputs **inline in the prompt**,
     usually avoiding an extra round-trip.
   - Creates `StepJSONService` passing the `ConversationProvider` through the constructor chain
     (line 142-144). The provider is a CDI proxy and **cannot be Gson-serialized**, so it is never
     placed in `optionsSettings` — it travels as a constructor argument
     (handler → `StepJSONService` → `SystemQuestionHandler` → `AnalysisResponseHandler`).

5. **Phase 1 — Analysis.** `StepJSONService.analyzeStepGeneration(...)`
   (`service/StepJSONService.java:161`):
   - `AnalysisPromptProviderFactory.get("CST_1075", ...)` builds the analysis prompt
     (`CallAnotherConvAnalysisPrompt`) plus a dynamic context that includes the
     `<available_conversations>` block (see §6).
   - Calls the LLM, then drives `SystemQuestionHandler.handleSystemQuestionLoop(...)`.

6. **System-question loop.** `SystemQuestionHandler.handleSystemQuestionLoop(...)`
   (`service/SystemQuestionHandler.java:49`): while the LLM keeps returning `QUESTION` with
   `questionType=SYSTEM`, it fetches the requested data via
   `AnalysisResponseHandler.handleSystemQuestion(...)`, appends a compact summary to the
   conversation, rebuilds the prompt if data changed, and re-calls the LLM. It has an
   **infinite-loop guard**: two consecutive identical SYSTEM calls return `[]` with a
   `[LOOP DETECTED]` marker to break the loop (line 73-78). For CST_1075 the relevant SYSTEM data
   types are `CHILD_CONVERSATION_VARIABLES`, `AVAILABLE_CONVERSATIONS`,
   `AVAILABLE_CONVERSATIONS_BY_TOPIC` (plus the shared entity types).

7. **Phase-1 outcomes** (`BiDirectionalStepGenerationHandler.processAnalysisResponseAndUpdateJob`):
   - `QUESTION(USER)` → job set to `AWAITING_INPUT`; the question is returned to the user. When the
     user answers (`getJobResult` submit path → `continueAnalysisWithUserResponse`,
     `BiDirectionalStepGenerationHandler.java:183`), Phase 1 re-runs with the answer appended.
   - `SUMMARY` → job set to `AWAITING_INPUT` showing a confirmation message ending in "Proceed?".
   - `CONFIRMED` → proceed to Phase 2.

8. **Phase 2 — Generation.** `StepJSONService.generateStepJSONFromAnalysis(...)`
   (`service/StepJSONService.java:319`):
   - If inline ManageInfo is needed, it is processed first (shared mechanism, not CST_1075-specific).
   - `PromptProviderFactory.get("CST_1075", ...)` → `CallAnotherConvPrompt` (line 483). The prompt
     embeds `<<CHILD_INPUT_VARIABLES>>` from `optionsSettings["childInputAIContextVariables"]`
     (populated during a `CHILD_CONVERSATION_VARIABLES` fetch — see §6).
   - `LLMCostTracker.setCallType(STEP_GENERATION)`; the LLM returns raw JSON.
   - `StepJSONBuilderProvider.get("CST_1075", stepJSON)` → `CallAnotherConvStepBuilder` (line 501),
     which post-processes the LLM JSON into the final step (channelId resolution, Expression
     objects, title).

9. **Completion & polling.** The final JSON is stored via `asyncDbService.put(jobId, COMPLETE, json)`.
   The UI polls `StudioGenerativeAIArea.getJobResult(jobId)` which returns status (`PENDING` /
   `AWAITING_INPUT` / `COMPLETE` / `FAILED`), the generated JSON or question, and `llmMetrics`
   (cost report). On any analysis error, a fallback returns the template `stepJSON` if present,
   else a `FAILED` status (`BiDirectionalStepGenerationHandler.java:164-176`).

---

## 3. JSON Generation

There are **two LLM calls** with two different prompts. Phase 1 produces a **confirmed natural-language
query** (the single source of truth). Phase 2 turns that into **step JSON**, then the builder
finalizes it.

### 3.1 Phase-1 input (what the LLM sees)
- The user's natural-language request (turn-numbered conversation history).
- `<<CONTEXT_VARIABLES>>` — the **parent** conversation's available variables.
- `<available_conversations>` — pre-loaded LIVE/TEST conversations grouped by topic, **with the
  pre-fetched child inputs/outputs inlined under each** (built by
  `AnalysisPromptProviderFactory.buildConversationsSummary`, see §6). IDs are intentionally omitted
  here to save tokens; Phase 2 resolves IDs from names.
- `<available_entities>` / `<enriched_entities>` — only loaded when the query mentions entities
  (token optimization).

The analysis prompt file is **`prompts/analysis/call_another_conv_analysis.txt`**. It instructs the
LLM to: identify the target conversation (forgiving fuzzy match, never invent names), determine
execution mode (inline default; separate only if the user says "separate/standalone/independent"),
collect input/output variable mappings **on demand**, detect inline ManageInfo, and emit
`QUESTION` / `SUMMARY` / `CONFIRMED`.

### 3.2 Phase-1 output — the CONFIRMED query
On confirmation the LLM emits JSON like:

```json
{
  "status": "CONFIRMED",
  "inlineManageInfo": { "needed": false },
  "mainStep": {
    "query": "call conversation 'Incident Management' in topic 'IT Support' (topicId: topic_456). beginASeparateConversation: false. skipStepIfValuesAvailable: false. inputVariableMapping: ticketId (Text) = current.ticketId (Variable), priority (PickOne, options: Low|Medium|High|Critical) = High (Constant), address (MultiField{street: Text, city: Text, zip: Number}) = {\"street\":\"123 Main\",\"city\":\"NYC\",\"zip\":10001} (Constant). outputVariableMapping: resolution → current.resolution. title: Call Incident Management",
    "attributes": { "isNeeded": false, "fieldTypes": [] }
  }
}
```

**Rule:** the CONFIRMED `mainStep.query` must carry **every** detail Phase 2 needs (conversation
name, topic name + topicId, mode, skip flag, the FULL nested structure of every input mapping, every
output mapping, title). Phase 2 does not see the user's raw turns — only this query.

### 3.3 Phase-2 input (what the generation LLM sees)
- `<<CONTEXT_VARIABLES>>` — parent variables.
- `<<CHILD_INPUT_VARIABLES>>` — the child conversation's input field structure as
  `AIContextVariable`s (from `optionsSettings["childInputAIContextVariables"]`, populated by a
  `CHILD_CONVERSATION_VARIABLES` fetch). Used so the LLM can generate correctly typed values for
  complex fields. Empty `[]` if no fetch happened.
- `<<QUERY>>` — the confirmed Phase-1 query.

The generation prompt file is **`prompts/call_another_conv.txt`**.

### 3.4 Phase-2 output — raw LLM JSON
The Phase-2 LLM returns a flat JSON object (the "context" the builder consumes):

```json
{
  "conversationName": "Credit Check",
  "channelName": "Compliance",
  "channelId": "topic_456",
  "beginASeparateConversation": false,
  "skipStepIfValuesAvailable": false,
  "inputVariableMapping": {
    "ssn":      { "value": "current.customer.ssn", "valueType": "CONTEXT_VARIABLE", "fieldType": "Text" },
    "priority": { "value": "High", "valueType": "CONSTANT", "fieldType": "PickOne", "options": ["Low","Medium","High","Critical"] },
    "amount":   { "value": "current.subtotal * 1.18", "valueType": "FORMULA", "fieldType": "Number" }
  },
  "outputVariableMapping": { "current.resolution": "current.ticketResolution" },
  "title": "Credit Check"
}
```

For **separate mode** (`beginASeparateConversation: true`), the LLM omits `inputVariableMapping` and
sets `outputVariableMapping` to `{}`.

### 3.5 Final step JSON (after `CallAnotherConvStepBuilder`)
The builder parses the template `stepJSON`, then writes into its `attributes`. Critically it
**replaces each `inputVariableMapping` value with a fully-formed `Expression` object** (via
`CallAnotherConvExpressionBuilder`) and **re-resolves `channelId`** from the pre-loaded conversation
list (matching the conversation name → `topicId`). Example resulting `attributes`:

```json
"attributes": {
  "skipStepIfValuesAvailable": false,
  "conversationName": "Credit Check",
  "channelName": "Compliance",
  "channelId": "topic_456",
  "beginASeparateConversation": false,
  "inputVariableMapping": {
    "ssn": {
      "type": "Expression",
      "expression": "current.customer.ssn",        
      "yieldValue": "Text",
      "language": "Variable",
      "consumedVariables": ["current.customer.ssn"]
    },
    "priority": {
      "type": "Expression",
      "expression": "\"High\"",                    
      "yieldValue": "Text",
      "language": "Constant",
      "consumedVariables": []
    },
    "amount": {
      "type": "Expression",
      "expression": "current.subtotal * 1.18",
      "yieldValue": "Double",
      "language": "JavaScript",
      "consumedVariables": []
    }
  },
  "outputVariableMapping": { "current.resolution": "current.ticketResolution" }
}
```

### 3.6 Generation rules (from `call_another_conv.txt`)
- **Top-level fields:** `conversationName` (exact, case-sensitive), `channelName`, `channelId`
  (from confirmed query), `beginASeparateConversation`, `skipStepIfValuesAvailable` (default
  `false`), `title` (< 10 words, format "Call <Name>"), and (inline only)
  `inputVariableMapping` / `outputVariableMapping`.
- **Value types** for each input entry: `CONSTANT` (literal), `CONTEXT_VARIABLE` (a parent variable
  reference), `FORMULA` (a JavaScript expression). The builder turns these into Expression
  `language` = `Constant` / `Variable` / `JavaScript`.
- **Per-field-type constant formats** (the LLM must follow these literal forms):
  Text/Email/Street/etc → string; Number/Currency/Unit → number; Percentage → decimal (`0.10` = 10%);
  Switch → boolean; Date → `dd-MM-yyyy`; DateTime → `dd-MM-yyyy HH:mm:ss`; Time → `HH:mm:ss`;
  DateRange → `{"from":"dd-MM-yyyy","to":"dd-MM-yyyy"}`; Phone → `({countryCode:N,nationalNumber:N})`;
  PickOne → exact option string; PickList/Checkboxes → array; **Address** → structured object with
  all 6 sub-fields (`street, street2, city, state, country, postalCode`; never a plain string);
  List/MultiField/Entity → see below.
- **List rules:** simple inner type → flat array (`["a","b"]`); complex inner type → array of objects
  whose keys match the inner type's sub-fields exactly. Never key-value for simple lists; never a
  plain string for a List.
- **Nested rules:** recurse for every sub-field; keys must match `subAIContextVariables[].name`
  exactly (no invented names); List inner sub-field has empty name `""`.
- **Output mapping:** `{ "current.<childOutput>": "current.<nameInParent>" }`. **Never** invent
  output mappings — use only what the confirmed query lists.
- **Zero-hallucination:** complex sub-field names/types come **only** from
  `CHILD_CONVERSATION_VARIABLES`; entity fields only from `<available_entities>` +
  `ENTITY_FULL_DEFINITION`. If structure is unknown, fetch it before asking or confirming.

---

## 4. Code Reference

### 4.1 Files (path → responsibility)

| File (under `studio_ai/`) | Responsibility |
|---|---|
| `constants/StepType.java` | Declares `CALL_ANOTHER_CONVERSATION("CST_1075")` and `equalsName(...)`. |
| `prompts/CallAnotherConvAnalysisPrompt.java` | Loads/parameterizes the **Phase 1** prompt text. |
| `prompts/CallAnotherConvPrompt.java` | Loads/parameterizes the **Phase 2** prompt text; injects `<<CHILD_INPUT_VARIABLES>>`. |
| `resources/prompts/analysis/call_another_conv_analysis.txt` | The Phase 1 analysis prompt (rules, flow, response formats). |
| `resources/prompts/call_another_conv.txt` | The Phase 2 generation prompt (JSON shape + field rules). |
| `step_json_builder/CallAnotherConvStepBuilder.java` | Builds final step JSON from Phase-2 LLM output. |
| `step_json_builder/CallAnotherConvExpressionBuilder.java` | Builds typed `Expression` objects for `inputVariableMapping`. |
| `dto/ChildConversationVariables.java` | Immutable holder of a child conversation's inputs+outputs. |
| `dto/ChildVariable.java` | One child variable (recursive: sub-fields, options, entityId). |
| `service/ChildConversationVariableExtractor.java` | Walks a child `ConversationDetail`'s steps → inputs/outputs. |
| `service/ChildVariableNestingResolver.java` | Resolves nested types (List/MultiField/EntityRef/DateRange) into `ChildVariable`. |
| `service/ChildVariablePromptFormatter.java` | Formats `ChildConversationVariables` into compact LLM text. |
| `service/ChildInputAIContextBuilder.java` | Builds `AIContextVariable`s from child CST_1010 form fields (for Phase 2). |
| `service/AIContextEntityEnricher.java` | Resolves `EntityReference` sub-fields by looking up/enriching entity metadata. |
| `service/ConversationMatcher.java` | Six-tier fuzzy conversation/topic name matcher (**the one in use**). |
| `service/ConversationSearchHelper.java` | Alternative scored matcher — **currently has no callers (dead code)**. |
| `service/AnalysisResponseHandler.java` | Routes SYSTEM data requests (adds the 3 conversation handlers). |
| `service/SystemQuestionHandler.java` | The SYSTEM-question loop + infinite-loop guard; carries the `ConversationProvider`. |
| `service/SystemDataProvider.java` | `toConversationMaps(...)` converts `ConversationSummary` → maps. |
| `service/SystemDataSummaryBuilder.java` | Compact summaries of SYSTEM data for cost/log (adds conversation cases). |
| `service/BiDirectionalStepGenerationHandler.java` | Orchestrates Phase 1/2; pre-stores conversations + child vars. |
| `service/StepJSONService.java` | Generic Phase-1/Phase-2 engine; wires CST_1075 via the factories. |
| `catalog/StudioGenerativeAIArea.java` | Catalog entry points; pre-loads conversations for CST_1075. |
| `step_title/steps/CallAnotherConversationTitleGenerator.java` | Deterministic step **title/description** (separate from generation). |
| `step_title/InlineManageInfoDetector.java` | Marks CST_1075 as supporting inline manage-info for descriptions. |

### 4.2 Key classes & methods

**`CallAnotherConvAnalysisPrompt`** — `get(List<AIContextVariable>)` (`:47`) loads
`call_another_conv_analysis.txt` (cached singleton) and substitutes `<<CONTEXT_VARIABLES>>` and the
user-question char limit.

**`CallAnotherConvPrompt`** — `get(contextVariables, options, query)` (`:53`) loads
`call_another_conv.txt`, substitutes `<<CONTEXT_VARIABLES>>`, `<<QUERY>>`, and `<<CHILD_INPUT_VARIABLES>>`
(from `options["childInputAIContextVariables"]`, default `[]`).

**`CallAnotherConvStepBuilder`** (`StepJSONBuilder`) — `get(context, contextVariables,
optionsSettings, query, llmService, registry)` (`:72`):
- `setConversationAttributes(...)` (`:104`) writes name/channel/mode/skip and **resolves channelId**
  via `resolveChannelId(...)` (`:131`) by matching the conversation name (case-insensitive) in
  `optionsSettings["conversations"]` → `topicId`; falls back to the LLM-provided value with a warning.
- `setVariableMappings(...)` (`:159`): separate mode → clears input mapping, empty output mapping;
  inline → `validateMappingKeysAgainstChildVariables(...)` (`:231`, non-fatal warning) then
  `CallAnotherConvExpressionBuilder.buildInputVariableMapping(...)`.
- `setTitle(...)` (`:200`) calls `ConversationStep.setNewTitle(...)`.

**`CallAnotherConvExpressionBuilder`** (utility) —
`buildInputVariableMapping(llmInputMapping, contextVariables, optionsSettings)` (`:68`) → per entry
`buildExpressionFromParam(...)` (`:108`) routes by `valueType`:
- `buildConstantExpression(...)` (`:159`) → `formatConstantValue(...)` (`:192`): simple types delegate
  to `AskASystemEntityExpressionBuilder.formatValueForFieldType`; `List` → `ExpressionFormatUtils`;
  `DateRange/DateTimeRange` → `DateRangeParser` epoch conversion; `Entity/MultiField/Address` wrapped
  in `( ... )` so the JS engine parses them as object literals; `RichText` constants are converted to
  `Constant` language and quoted.
- `buildVariableExpression(...)` (`:288`) strips a `current.` prefix and resolves the scope path via
  `ManageInfoUtils`, tracking `consumedVariables`.
- `buildFormulaExpression(...)` (`:325`) passes the JS through, carrying any `consumedVariables`.
- `resolveYieldValue(...)` (`:375`) uses `KristaFieldTypeMap.YIELD_MAP`, falling back to
  `AskASystemEntityExpressionBuilder`.
- Every Expression has `type=Expression`, `expression`, `yieldValue`, `language`, `consumedVariables`.

**`ChildConversationVariableExtractor.extract(ConversationDetail)`** (`:54`) walks each step and
dispatches by type (`extractByStepType`, `:98`): CST_1010 form fields → **inputs + outputs**; CST_1040
→ outputs; CST_1050 `request.outputParameters` or `entityRequest.field` → outputs; CST_1060
`responseOutputMapping` → outputs; CST_1075 `outputVariableMapping` keys → outputs (does **not**
recurse into the grandchild); CST_1130 `infoItems` (Add only) → outputs; plus any
`manageInfoConfig.{pre,post}ProcessingItems` (Add only). Dedupe by name (`addIfAbsent`, `:474`).
`safeString(...)` (`:497`) unwraps KSDK `{logicalName: "..."}` field-type maps.

**`ChildVariableNestingResolver.resolve(name, fieldType, attributes)`** (`:47`) recursively builds a
`ChildVariable`, dispatching on the simple type: `List` (inner at `attributes.field`), `MultiField`
(`attributes.fields[]`), `EntityReference/Entity` (encodes type as `EntityRef(<name>)` + stores
`entityId`), `DateRange/DateTimeRange` (built-in `from`/`to`). Depth-guarded at
`MAX_NESTING_DEPTH = 20`.

**`ChildVariablePromptFormatter.format(...)`** (`:55`) produces compact text like
`Inputs: address (MultiField: street/Text, city/City), ...`. Recurses to `MAX_FORMAT_DEPTH = 5`;
caps options at `MAX_OPTIONS_DISPLAY = 10` with "… and N more".

**`ChildInputAIContextBuilder.buildFromConversationDetail(...)`** (`:49`) reads the child's CST_1010
form fields and builds `AIContextVariable`s mirroring the frontend's `VariableState` shape (List inner
name `""`, MultiField sub-fields, PickOne options in metaData, EntityReference deferred to enrichment).
Depth-guarded at `MAX_DEPTH = 20`. `buildAIContextVariable(...)` (`:160`) is also reused by the enricher.

**`AIContextEntityEnricher.resolveEntitySubFields(variables, optionsSettings, systemDataProvider)`**
(`:40`) replaces each `EntityReference` `AIContextVariable` with one whose sub-fields are the entity's
fields. Looks up `workspaceEntitiesMetaData`; if absent, searches + enriches via `SystemDataProvider`
and merges back (`mergeEnrichedFieldsProperties`, `:264`). Recurses into nested structures.

**`ConversationMatcher`** — `filter(query, conversations)` (`:74`): Tier 1 exact match returns
immediately; Tiers 2–6 (starts-with, contains, word-exact, word-prefix ≥5 chars, fuzzy OSA) are
unioned (dedup by name, order preserved). `filterByTopic(...)` (`:307`) is a **separate** entry point
that returns all conversations of any matched topic. `editDistance(...)` (`:439`) is OSA
(Damerau-Levenshtein with adjacent transposition); thresholds: ≤3 chars → 0, ≤6 → 1, 7+ → 2.

**`AnalysisResponseHandler.handleSystemQuestion(response, systemDataProvider, optionsSettings,
stepType, conversationProvider)`** (`:438`) dispatches the SYSTEM data request. The CST_1075 cases:
- `handleAvailableConversationsRequest(...)` (`:741`) → `ConversationMatcher.filter` over the cached
  list.
- `handleAvailableConversationsByTopicRequest(...)` (`:767`) → `ConversationMatcher.filterByTopic`.
- `handleChildConversationVariablesRequest(...)` (`:793`) → `resolveConversationId(...)` (`:857`) →
  `conversationProvider.getConversationDetail(id)` → builds `childInputAIContextVariables`
  (`ChildInputAIContextBuilder` + `AIContextEntityEnricher`) **and** `childConversationVariables`
  (`ChildConversationVariableExtractor`), caches both in `optionsSettings`, and returns the formatted
  variable text. On any failure it returns a graceful "proceed without variable validation" message.

**`CallAnotherConversationTitleGenerator`** (`step_title/steps/`, present on all branches) — generates
the **step title/description** for an already-built step (used by `GenerateStepTitle` /
`GenerateStepInfo`), independent of generation. `generateStepTitle()` returns
`"Call Another Conversation: " + conversationName` (deterministic, no LLM); `extractDescriptionInformation()`
adds execution mode and inline manage-info ops for the LLM-generated description.

### 4.3 How they connect
`StudioGenerativeAIArea` (pre-load) → `BiDirectionalStepGenerationHandler` (store conversations +
pre-fetched child vars) → `StepJSONService` (Phase 1 prompt via `AnalysisPromptProviderFactory`,
Phase 2 prompt via `PromptProviderFactory`, builder via `StepJSONBuilderProvider`) →
`SystemQuestionHandler` loop → `AnalysisResponseHandler` SYSTEM handlers → (`ConversationMatcher`,
`ChildConversationVariableExtractor` + `ChildVariableNestingResolver`, `ChildInputAIContextBuilder` +
`AIContextEntityEnricher`, `ChildVariablePromptFormatter`) → Phase 2 `CallAnotherConvStepBuilder` +
`CallAnotherConvExpressionBuilder`.

---

## 5. How to Use This Feature

### 5.1 As an end user (Studio UI)
Open the conversation builder, add a "Call Another Conversation" step, and use the AI assist to
describe what you want in plain English (e.g. *"Call the Credit Check conversation from the
Compliance topic and map current.customer.ssn to its ssn input"*). Answer any clarifying questions,
review the summary, and confirm. The step is filled in automatically.

### 5.2 As a developer (triggering the catalog request)
Step generation is driven by the **`GenerateStepJSONJob`** catalog request, then polled with
**`GetJobResult`**. Submit with:

| Field | Value |
|---|---|
| `Query` | the user's natural-language request |
| `Conversation Definition` | the full current conversation JSON (context) |
| `Step JSON` | a blank/template step JSON (see fixture below) |
| `Step Type` | **`CST_1075`** |
| `Options` | JSON map: `ContextVariable`, `workspaceEntitiesMetaData`, `roles`, `workspaceName`, etc. (the platform also injects pre-loaded conversations) |
| `Previous Step ID` | id of the previous step (for context extraction) |

A minimal blank `Step JSON` for CST_1075 (from
`src/test/resources/fixtures/stepGeneration/blank_CST_1075.json`):

```json
{
  "id": "CS_...",
  "title": "Call Another Conversation",
  "branch": ["main"],
  "type": "CST_1075",
  "branchingGroups": {},
  "variables": [],
  "attributes": { "skipStepIfValuesAvailable": false },
  "translations": { "type": "com.krista.model.translation.MultiTranslationMap", "translations": {} },
  "manageInfoConfig": { "type": "com.krista.net.model.conv.ManageInfoConfig", "preProcessingItems": [], "postProcessingItems": [] }
}
```

The response is `{ "Job Id": "step_gen_..." }`. Poll `GetJobResult(jobId)`:
- `PENDING` → keep polling.
- `AWAITING_INPUT` → show the returned question/summary to the user; submit their answer to continue.
- `COMPLETE` → the `result` field holds the final step JSON; `llmMetrics` holds the cost report.
- `FAILED` → the `result` field holds an error message.

### 5.3 Setup / configuration required
- A valid LLM configuration (validated at entry; otherwise an INPUT_ERROR is returned).
- A `ConversationProvider` must be injected into `StudioGenerativeAIArea` /
  `BiDirectionalStepGenerationHandler` (used to list conversations and fetch details). This is a
  platform-provided CDI bean.
- No feature flag gates CST_1075 — registering it in the three factories (`PromptProviderFactory`,
  `AnalysisPromptProviderFactory`, `StepJSONBuilderProvider`) is what enables it.

---

## 6. Dependencies & Integrations

### 6.1 Factory registrations (the wiring that "turns it on")
- `service/PromptProviderFactory.java:30-31` → `CallAnotherConvPrompt` (Phase 2).
- `service/AnalysisPromptProviderFactory.java:112-116` → `CallAnotherConvAnalysisPrompt` (Phase 1) and
  appends `buildConversationsSummary(...)` to the dynamic context.
- `step_json_builder/StepJSONBuilderProvider.java:26-27` → `CallAnotherConvStepBuilder`.

`AnalysisPromptProviderFactory.buildConversationsSummary(...)` (`:206`) renders the
`<available_conversations>` block from `optionsSettings["conversations"]`, grouped by topic, and
**inlines the pre-fetched child inputs/outputs** from `optionsSettings["childVariablesByConvName"]`
under each conversation. IDs are omitted to save tokens.

### 6.2 The three new SYSTEM data types
Registered in `AnalysisResponseHandler` (constants `:46-47` and the
`CHILD_CONVERSATION_VARIABLES` constant) and summarized in `SystemDataSummaryBuilder`
(`AVAILABLE_CONVERSATIONS` → `createConversationSummary` `:150`; `CHILD_CONVERSATION_VARIABLES`
→ pass-through). `SystemQuestionHandler` carries the `ConversationProvider` so these can be served
inside the loop.

### 6.3 `optionsSettings` keys this feature reads/writes
- `conversations` (written by the handler) — pre-loaded conversation maps
  (`conversationId, conversationName, mode, topicId, topicName`).
- `childVariablesByConvName` (written) — `Map<name, formattedChildVarText>` for the prompt.
- `childConversationVariables` (written during a fetch) — `ChildConversationVariables` for builder
  validation.
- `childInputAIContextVariables` (written during a fetch) — `AIContextVariable`s for Phase-2 value
  generation (`<<CHILD_INPUT_VARIABLES>>`).
- `workspaceEntitiesMetaData` (read/written) — entity enrichment cache.

### 6.4 Internal StudioAI dependencies (reused, not new)
- `AskASystemEntityExpressionBuilder`, `ExpressionFormatUtils`, `ManageInfoUtils`, `DateRangeParser`,
  `KristaFieldTypeMap` (in `step_json_builder/manage_info/` + constants) — for type-correct Expression
  formatting, shared with the ManageInfo / Ask A System builders.
- `VariableExtractor` — `extractSimpleFieldType`, `isComplexFieldType`.
- `ConversationStepDeserializer`, `dto/ConversationStep` — JSON (de)serialization of the step.
- `LLMCostTracker` — `startTracking`, `setCallType(ANALYSIS | SYSTEM_QUESTION | STEP_GENERATION)`,
  `setQueryContext`, cost report.
- `AsyncDbService` — job state for polling.

### 6.5 External dependencies
- **KSDK** `app.krista.ksdk.workspace.ConversationProvider`, `ConversationSummary`,
  `ConversationDetail`, `StepDetail`, `Conversation.Mode` — to list conversations and read child
  conversation step definitions.
- **Gson** — JSON parsing/serialization throughout.

### 6.6 What depends on this feature
Nothing else consumes CST_1075 step generation directly. The generated step JSON is consumed by the
Krista conversation runtime (outside StudioAI). The title generator
(`CallAnotherConversationTitleGenerator`) is independently used by the `GenerateStepTitle` /
`GenerateStepInfo` requests.

---

## 7. Edge Cases & Limitations

- **Separate mode discards mappings.** `beginASeparateConversation=true` → no
  `inputVariableMapping`, empty `outputVariableMapping`, no inline ManageInfo
  (`CallAnotherConvStepBuilder.setVariableMappings` `:164`; prompt SEPARATE MODE section).
- **Child-input validation is non-fatal.** Unknown parameter names log a WARNING but do not fail the
  build (`validateMappingKeysAgainstChildVariables` `:231`). The analysis prompt is the primary guard
  against bad names.
- **channelId fallback.** If the conversation name isn't found in the pre-loaded list, the builder
  keeps the LLM-provided `channelId` and logs a warning (`resolveChannelId` returns null →
  `setConversationAttributes` `:118-121`).
- **Recursion depth guards.** Nesting is capped: `ChildVariableNestingResolver` and
  `ChildInputAIContextBuilder` at **20**; `ChildVariablePromptFormatter` at **5** (then it stops
  expanding and shows just the type name).
- **DRAFT conversations are excluded.** Only LIVE/TEST are pre-loaded
  (`StudioGenerativeAIArea.java:382-383`).
- **No grandchild recursion.** When extracting a child's variables, a nested CST_1075 inside the
  child only contributes its `outputVariableMapping` keys — the grandchild's own variables are not
  expanded (`extractCallAnotherConvOutputMapping` `:348`).
- **EntityReference encoding.** Entity types are carried as the string `EntityRef(<entityName>)` with
  a separate `entityId`, so the identity survives formatting
  (`ChildVariableNestingResolver.resolveEntityReference` `:215`).
- **Address must be structured.** A plain string for Address/Entity/MultiField is rejected in
  analysis; constant Address requires all 6 sub-fields (`street2` may be `""`).
- **Infinite-loop guard.** Two consecutive identical SYSTEM requests return `[]` with
  `[LOOP DETECTED]` to break the loop (`SystemQuestionHandler.java:73-78`).
- **Async fallback.** If Phase 1 throws, the job returns the template `stepJSON` (if non-empty) as a
  `COMPLETE` fallback, else `FAILED` (`BiDirectionalStepGenerationHandler.java:167-175`).
- **KSDK field-type maps.** Field types sometimes arrive wrapped as `{logicalName: "com.krista.fields.X"}`;
  `safeString(...)` unwraps these (`ChildConversationVariableExtractor.java:497`).

---

## 8. Tests

> ⚠️ **Do not run these casually.** Real-mode tests make **real LLM API calls that cost money.**
> They are dual-mode: a mock mode (scripted Phase-1/Phase-2 responses) and a real mode (the
> production LLM + a `HaikuUserSimulator` driving the conversation). Run intentionally, with the
> right gradle task/tags and credentials in place.

### 8.1 Dedicated CST_1075 tests
- **`stepGeneration/suite/perStep/CallAnotherConversationTest.java`** (Section 1.9) — the broadest
  coverage. Scenarios: inline no-mappings; separate mode; input mapping as Variable / Constant PickOne
  / Formula; output mapping; both mappings; MultiField from child variables; Entity rejects plain
  string; Address requires 6 sub-fields; type-mismatch rejection; skip-fetch when no mapping needed;
  `AVAILABLE_CONVERSATIONS` lookup; `AVAILABLE_CONVERSATIONS_BY_TOPIC` lookup; conversation in a
  different topic asks; inline ManageInfo before the call; `skipStepIfValuesAvailable=true`; wrong-step
  rejections (parameterized); club-questions-into-one. Each seeds the workspace with the referenced
  conversations via `TestDataBuilder.options().withConversationNamed(...)`.
- **`stepGeneration/suite/phase2/CallAnotherConversationPhase2ShapeTest.java`** (Section 2.9) —
  verifies the Phase-2 output **shape**: all required attribute keys present; `conversationName`
  round-trips; `channelId` round-trips (mock-only); separate mode reflected; LLM title preserved
  (mock-only).
- **`stepGeneration/suite/ProviderParityTest.java:137-142`** — CST_1075 included in cross-provider
  parity (asserts generated JSON contains `conversationName`, `channelName`, …).
- **`stepGeneration/suite/unit/ConversationContextTest.java:116`** and
  `unit/CrossStepReferenceTest.java:90` — CST_1075 included in shared unit coverage.

### 8.2 Fixtures & harness
- `src/test/resources/fixtures/stepGeneration/blank_CST_1075.json` — the blank step template.
- `stepGeneration/suite/fixtures/StepFixtures.java` — `blankStepJson("CST_1075")` and CST_1075 in the
  supported-types list.
- `stepGeneration/suite/base/TestDataBuilder.java` — `withConversationNamed(...)` helper to seed
  workspace conversations for real-mode CST_1075.
- Simulators: `ScriptedUserSimulator` (mock), `HaikuUserSimulator` (real).

### 8.3 Title-generation tests (separate concern)
- `stepTitle/StepTitleGeneratorUnitTest.java:268` — `testCallAnotherConversationTitleGenerator_ReturnsGeneratedTitle`.
- `stepTitle/StepTitleGenerationTest.java:104` and `stepInfo/suite/StepInfoTestSuite.java:288,747` —
  title/description generation (deterministic, no LLM for the title itself).
- `stepTitle/ConstantForTest.java:18` — `CALL_ANOTHER_CONVERSATION` sample step JSON.

### 8.4 What is and is not covered
- **Covered:** Phase-2 JSON shape; the major mapping value-types (Constant/Variable/Formula);
  complex-type handling (PickOne, MultiField, Entity, Address); separate vs inline; skip flag;
  wrong-step rejection; question-clubbing; conversation lookup/topic lookup paths; provider parity.
- **Thinner / mock-driven:** the `AVAILABLE_CONVERSATIONS` / `_BY_TOPIC` SYSTEM paths are exercised
  by *mocking* a Phase-1 response that references them (`CallAnotherConversationTest.availableConversations*`)
  — they confirm the handler/flow, not that the production prompt actually emits those requests (see §9).
- **Not unit-tested in isolation:** `ConversationMatcher.editDistance` tiers, the depth guards, and
  `CallAnotherConvExpressionBuilder` type formatting are validated indirectly through the suite rather
  than by dedicated micro-tests.

---

## 9. Open Questions / Future Considerations

1. **`AVAILABLE_CONVERSATIONS` / `AVAILABLE_CONVERSATIONS_BY_TOPIC` — wired but prompt-orphaned.**
   The handlers exist and are reachable (`AnalysisResponseHandler.handleAvailableConversations*`, served
   via `ConversationMatcher`), and `SystemQuestionHandler`/`SystemDataSummaryBuilder` support them.
   **But** as written, `call_another_conv_analysis.txt` **pre-injects** the full
   `<available_conversations>` list and lists only `CHILD_CONVERSATION_VARIABLES` (and the entity
   types) in its SYSTEM "response type formats" — it does **not** instruct the LLM to emit
   `AVAILABLE_CONVERSATIONS`. So in production these two handlers are likely a **defensive/legacy**
   path (carried over from `feature/KR-20624`, which had a larger prompt). *Action:* confirm whether
   the production LLM ever emits them; if not, decide to either re-document them in the prompt or
   remove the handlers. **UNCLEAR until verified against live logs.**

2. **Pre-injection vs `childInputAIContextVariables`.** Phase 1 pre-injects each conversation's child
   variables as text (`childVariablesByConvName`) so the LLM can classify inputs without a fetch.
   However, **Phase 2's `<<CHILD_INPUT_VARIABLES>>` is populated only by an actual
   `CHILD_CONVERSATION_VARIABLES` fetch** (`childInputAIContextVariables`). If the LLM, satisfied by
   the inlined text, skips the fetch, then Phase 2 generates complex-type CONSTANT values **without**
   the enriched `AIContextVariable` structure (the prompt's `<<CHILD_INPUT_VARIABLES>>` would be `[]`).
   The analysis prompt still mandates fetching before producing complex values, so this matters mainly
   for complex-type constant inputs. *Worth verifying* that complex-type inline mappings reliably
   trigger the fetch.

3. **Stale JavaDoc.** `CallAnotherConvAnalysisPrompt`'s class JavaDoc says it works by *"Requesting
   AVAILABLE_CONVERSATIONS system data to find target conversation"*, which contradicts the actual
   pre-injection approach. Update the JavaDoc.

4. **`ConversationSearchHelper` is dead code.** It has **no callers** anywhere in `src` —
   `ConversationMatcher` is the matcher actually used. Either delete `ConversationSearchHelper` or
   document why it's retained.

5. **Stub-branch comment is misleading.** On branches without the feature,
   `InlineManageInfoDetector.java:114` says CST_1075 has "no step generation support." Once the
   feature merges to the release branch, that comment should be corrected/removed.

6. **Grandchild depth.** Child-variable extraction deliberately does not expand a nested CST_1075's
   target conversation. If deep transitive input/output inspection is ever needed, this is the place
   to extend.

---

### Provenance
Everything above was read directly from source as introduced by commit `c8fc352e65` (originally on
`feature/KR-20485`). File:line references are **indicative as of that commit** and drift over time —
anchor on class/method names and re-verify against the code in your current branch.
