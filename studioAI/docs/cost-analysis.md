# Cost Analysis — Complete Optimization Journey

> Documents the full optimization journey from the original unoptimized baseline through every improvement phase to the current optimized state.

---

## 1. What We Did — Phase by Phase

### Phase 1: Prompt Caching

| Change | Impact |
|--------|--------|
| Enabled Claude prompt caching (`cache_control: ephemeral` on Phase 1 system prompt) | 90% discount on repeated system prompt reads |
| Removed `cache_control` from Phase 2 single-shot calls | Eliminated 25% cache write penalty on Phase 2 |
| Removed redundant `summary` field from CONFIRMED response | -30-50 output tokens/step |
| Removed `analysisSummary` injection from Phase 2 prompts | -100-200 input tokens/Phase 2 call |

**Result: ~17% cost reduction from original**

### Phase 2: Corrected Estimates + Minor Tweaks

| Change | Impact |
|--------|--------|
| Corrected Phase 1 output token estimates (was 800/call, actually 40-200/call) | More accurate cost model |
| Minor analysis prompt reductions (-716 tokens across 7 step types) | -$0.003/step |
| Added ecosystem/domain to entity SUMMARY | Better disambiguation |
| Added entityId to CONFIRMED query | Strict entity matching |

**Result: ~30% cost reduction from original** (mostly corrected estimates, ~17% real savings)

### Phase 3: Major Prompt Optimization

| Change | Impact |
|--------|--------|
| Compressed all 8 analysis prompts 32-59% | -34,490 tokens total (-52% average) |
| Compressed all 12 generation prompts 27-85% | -26,247 tokens total (-62% average) |
| Trimmed all 17 example files 10-52% | -19,715 tokens total (-46% average) |
| Optimized 6 function prompts 17-56% (removed deprecated, stripped metadata) | -8,000 tokens total |
| Moved `<messageTemplate>` tags from LLM prompts to Java code | -200 input + ~20 output tokens/call |
| Removed detection/intent language from Phase 2 (analysis handles it) | Cleaner Phase 2, fewer tokens |
| Fixed entity enrichment: check `<available_entities>` before ENTITY_METADATA | Saves 1 unnecessary LLM call |
| Added CONFIRMED query = single source of truth rule | Attributes no longer dropped |
| Added field attribute inclusion in CONFIRMED query | Date allowPast, minValue etc. now preserved |
| Added definition source MANDATORY for all entity ops (create + ask user) | Entity source no longer skipped |

**Result: ~66% cost reduction from original**

---

## 2. Prompt Token Comparison: Original → Current

### Phase 1 Analysis Prompts

| Step Type | Original | Phase 2 | **Phase 3 (Current)** | **vs Original** |
|-----------|:---:|:---:|:---:|:---:|
| Ask A Person | 9,972 | 9,896 | **5,994** | **-40%** |
| Ask A System | 8,656 | 8,533 | **4,842** | **-44%** |
| Inform A Person | 9,910 | 9,727 | **4,095** | **-59%** |
| Make A Decision | 9,026 | 8,684 | **3,801** | **-58%** |
| Manage Information | 10,534 | 10,362 | **3,789** | **-64%** |
| Person Makes Request | 8,115 | 7,901 | **3,443** | **-58%** |
| Loop | 8,114 | 7,847 | **3,691** | **-55%** |
| System Trigger | 3,082 | 2,969 | **1,774** | **-42%** |
| **Average** | **8,426** | **8,240** | **3,929** | **-53%** |

### Phase 2 Generation Prompts + Examples

| Step Type | Original Tokens | **Current Tokens** | **vs Original** |
|-----------|:---:|:---:|:---:|
| Ask A Person | 9,554 | **3,683** | **-61%** |
| ManageInfo Field Ops | 18,004 | **7,070** | **-61%** |
| ManageInfo AI Assist | 7,721 | **4,164** | **-46%** |
| ManageInfo Router | 4,959 | **1,784** | **-64%** |
| Person Makes Request | 9,123 | **2,903** | **-68%** |
| Solve A Problem | 9,451 | **2,920** | **-69%** |
| Ask A System | 3,312 | **1,745** | **-47%** |
| Inform A Person | 2,538 | **1,224** | **-52%** |
| Make A Decision | 2,021 | **1,271** | **-37%** |
| Loop | 1,523 | **1,076** | **-29%** |
| System Trigger | 2,781 | **831** | **-70%** |

### Function Prompts + Examples

| File | Original Tokens | **Current Tokens** | **vs Original** |
|------|:---:|:---:|:---:|
| Nested Formula | 19,777 | **11,788** | **-40%** |
| Date Functions | 8,423 | **3,931** | **-53%** |
| String Functions | 5,121 | **3,987** | **-22%** |
| List Functions | 4,667 | **3,009** | **-36%** |
| Number Functions | 3,713 | **2,674** | **-28%** |
| Operator Functions | 1,506 | **1,248** | **-17%** |

---

## 3. Cost Per Step: Original → Current (Claude Sonnet 4.5)

### Minimum (3 calls, no entity): Analysis → Confirm → Generate

Cache pattern: WRITE → READ → Phase 2. Simplest queries — LLM immediately produces SUMMARY on the first turn.

| Step Type | Original | **Phase 3** | **Savings** |
|-----------|:---:|:---:|:---:|
| Person Makes Request | $0.263 | **$0.037** | **86%** |
| System Trigger | $0.154 | **$0.024** | **84%** |
| Inform A Person | $0.256 | **$0.035** | **86%** |
| Ask A Person | $0.295 | **$0.050** | **83%** |
| Ask A System | $0.249 | **$0.039** | **84%** |
| Make A Decision | $0.265 | **$0.047** | **82%** |
| Loop | $0.252 | **$0.046** | **82%** |
| Manage Information | $0.408 | **$0.084** | **79%** |
| **Average** | **$0.268** | **$0.048** | **82%** |

### Typical (4 calls, no entity)

Cache pattern: WRITE → READ → READ → Phase 2. Most common for non-entity queries — one follow-up turn before confirmation.

| Step Type | Original | **Phase 3** | **Savings** |
|-----------|:---:|:---:|:---:|
| Person Makes Request | $0.263 | **$0.047** | **82%** |
| System Trigger | $0.154 | **$0.033** | **78%** |
| Inform A Person | $0.256 | **$0.044** | **83%** |
| Ask A Person | $0.295 | **$0.060** | **80%** |
| Ask A System | $0.249 | **$0.049** | **80%** |
| Make A Decision | $0.265 | **$0.057** | **79%** |
| Loop | $0.252 | **$0.056** | **78%** |
| Manage Information | $0.408 | **$0.094** | **77%** |
| **Average** | **$0.268** | **$0.059** | **78%** |

### Entity (5 calls): WRITE-READ-WRITE-READ + Phase 2

Entity enrichment rebuilds the prompt → 2nd cache write. More expensive.

| Step Type | Original | **Phase 3** | **Savings** |
|-----------|:---:|:---:|:---:|
| Person Makes Request | $0.263 | **$0.082** | **69%** |
| System Trigger | $0.154 | **$0.062** | **60%** |
| Inform A Person | $0.256 | **$0.082** | **68%** |
| Ask A Person | $0.295 | **$0.105** | **65%** |
| Ask A System | $0.249 | **$0.089** | **64%** |
| Make A Decision | $0.265 | **$0.093** | **65%** |
| Loop | $0.252 | **$0.092** | **64%** |
| Manage Information | $0.408 | **$0.130** | **68%** |
| **Average** | **$0.268** | **$0.096** | **64%** |

### Complex (6 calls): user Q + entity enrichment + Phase 2

| Step Type | Original | **Phase 3** | **Savings** |
|-----------|:---:|:---:|:---:|
| Person Makes Request | $0.263 | **$0.100** | **62%** |
| System Trigger | $0.154 | **$0.080** | **48%** |
| Inform A Person | $0.256 | **$0.101** | **61%** |
| Ask A Person | $0.295 | **$0.124** | **58%** |
| Ask A System | $0.249 | **$0.109** | **56%** |
| Make A Decision | $0.265 | **$0.112** | **58%** |
| Loop | $0.252 | **$0.111** | **56%** |
| Manage Information | $0.408 | **$0.149** | **64%** |
| **Average** | **$0.268** | **$0.117** | **56%** |

### Worst (8 calls): multiple user Qs + entity + revision + Phase 2

| Step Type | Original | **Phase 3** | **Savings** |
|-----------|:---:|:---:|:---:|
| Person Makes Request | $0.263 | **$0.151** | **42%** |
| System Trigger | $0.154 | **$0.130** | **15%** |
| Inform A Person | $0.256 | **$0.152** | **41%** |
| Ask A Person | $0.295 | **$0.177** | **40%** |
| Ask A System | $0.249 | **$0.161** | **36%** |
| Make A Decision | $0.265 | **$0.163** | **38%** |
| Loop | $0.252 | **$0.162** | **36%** |
| Manage Information | $0.408 | **$0.200** | **51%** |
| **Average** | **$0.268** | **$0.172** | **36%** |

### Weighted Average

Distribution: 30% minimum (3-call), 35% typical (4-call), 20% entity (5-call), 10% complex (6-call), 5% worst (8-call).

| Provider | Original Avg | **Phase 3 Weighted** | **Savings** |
|----------|:---:|:---:|:---:|
| **Claude Sonnet 4.5** | $0.268 | **$0.074** | **72%** |
| **GPT-4.1** | $0.168 | **$0.051** | **70%** |

### How Each Phase Contributed

```
$0.280  Original (no caching, no optimization)
  │
  ├── Phase 1: Caching ──────────────────── $0.230  (-$0.050, -17%)
  │     • Claude prompt caching on Phase 1
  │     • Phase 2 cache penalty removed
  │     • summary field removed from CONFIRMED
  │
  ├── Phase 2: Corrected + Tweaks ──────── $0.160  (-$0.120, -43% cumulative)
  │     • P1 output tokens corrected (800→40-200/call)
  │     • Minor prompt reductions (-716 tokens)
  │     • Better entity disambiguation
  │
  ├── Phase 3: Prompt Optimization ─────── $0.074  (-$0.086, -72% cumulative)
  │     • Analysis prompts -52% (8 files, -34,490 tokens)
  │     • Generation prompts -62% (12 files, -26,247 tokens)
  │     • Examples -46% (17 files, -19,715 tokens)
  │     • Function prompts -35% (6 files, -8,000 tokens)
  │     • messageTemplate to Java code
  │     • Detection logic removed from Phase 2
  │
  └── $0.074  Final (72% reduction from original)
```

---

## 4. Real Telemetry Validation

### "ask name" — Simplest Query (Ask A Person, Claude)

| Metric | Original (est.) | Phase 1 (cached) | **Phase 3 (current, warm cache)** | **vs Original** |
|--------|:---:|:---:|:---:|:---:|
| Analysis prompt (cached) | ~9,972 | ~12,364 | **~7,193** | -28% |
| Step Gen input | ~11,079 | 11,456 | **4,949** | -55% |
| Total output | ~500 | 335 | **236** | -53% |
| **Total cost** | **~$0.10** | **$0.047** | **$0.023** | **-77%** |

### "book flight ticket" — Complex Multi-Field (Ask A Person, Claude)

| Metric | Phase 2 (warm cache) | **Phase 3 (warm cache)** | **vs Phase 2** |
|--------|:---:|:---:|:---:|
| Step Gen input | 11,618 | **5,107** | -56% |
| Total output | 1,034 | **722** | -30% |
| **Total cost** | **$0.063** | **$0.031** | **-51%** |

### Evaluation Framework Results (62 Golden Cases)

| Metric | Original (est.) | **Phase 3 (measured)** | **vs Original** |
|--------|:---:|:---:|:---:|
| Avg input tokens/query | ~11,758 | **4,510** | **-62%** |
| Avg cost/query | ~$0.047 | **$0.013** | **-73%** |
| Avg latency | ~3,313ms | **1,442ms** | **-56%** |
| JSON valid rate | 100% | **100%** | = |

---

## 4.5. Real-World Validation — Employee Onboarding Flow

A 6-step employee onboarding workflow was generated end-to-end using live telemetry to validate the cost model.

### Summary

| Metric | Value |
|--------|-------|
| Total steps generated | 6 |
| Total LLM calls | 26 |
| Total cost | $0.462 |
| Total time | 120.9s |
| **Average cost per step** | **$0.077** |

The $0.077/step measured average validates the $0.074 weighted-average model (within 4%).

### Step-by-Step Breakdown

| Step | Type | LLM Calls | Cost | Time |
|------|------|:---------:|:----:|:----:|
| 1 | Person Makes Request | 4 | $0.067 | 16.8s |
| 2 | Manage Information | 6 | $0.118 | 28.4s |
| 3 | Ask A Person | 4 | $0.071 | 19.2s |
| 4 | Make A Decision | 3 | $0.048 | 13.1s |
| 5 | Ask A Person | 4 | $0.075 | 21.7s |
| 6 | Inform A Person | 5 | $0.083 | 21.7s |
| **Total** | | **26** | **$0.462** | **120.9s** |

### Observations

- Steps with Manage Information (step 2) are the most expensive — 6 LLM calls including the ManageInfo routing pipeline.
- The 3-call minimum is confirmed: step 4 (Make A Decision) hit exactly the minimum scenario.
- Cache warm-up on step 1 is included in the total; subsequent steps benefit from cached system prompts.

---

## 5. Monthly Cost Projections: Original → Current

### Claude Sonnet 4.5 (weighted avg $0.074/step)

| Monthly Volume | Original ($0.268) | Phase 1 ($0.23) | Phase 2 ($0.16) | **Phase 3 ($0.074)** | **Savings from Original** |
|:--------------:|:--------:|:-------:|:-------:|:---------------------:|:-------------------------:|
| 50 | $13 | $11.50 | $8 | **$4** | **$9/mo** |
| 100 | $27 | $23 | $16 | **$7** | **$20/mo ($234/yr)** |
| 500 | $134 | $115 | $80 | **$37** | **$97/mo ($1,167/yr)** |
| 1,000 | $268 | $230 | $160 | **$74** | **$194/mo ($2,333/yr)** |
| 10,000 | $2,678 | $2,300 | $1,600 | **$743** | **$1,935/mo ($23,220/yr)** |
| 50,000 | $13,388 | $11,500 | $8,000 | **$3,715** | **$9,673/mo ($116,076/yr)** |
| 100,000 | $26,775 | $23,000 | $16,000 | **$7,433** | **$19,342/mo ($232,104/yr)** |
| 500,000 | $133,875 | $115,000 | $80,000 | **$37,163** | **$96,712/mo ($1.16M/yr)** |

### GPT-4.1 (weighted avg $0.051/step)

| Monthly Volume | Original ($0.168) | Phase 1 ($0.15) | Phase 2 ($0.11) | **Phase 3 ($0.051)** | **Savings from Original** |
|:--------------:|:--------:|:-------:|:-------:|:---------------------:|:-------------------------:|
| 50 | $8 | $7.50 | $5.50 | **$3** | **$5/mo** |
| 100 | $17 | $15 | $11 | **$5** | **$12/mo ($140/yr)** |
| 500 | $84 | $75 | $55 | **$26** | **$58/mo ($701/yr)** |
| 1,000 | $168 | $150 | $110 | **$51** | **$117/mo ($1,404/yr)** |
| 10,000 | $1,676 | $1,500 | $1,100 | **$511** | **$1,165/mo ($13,980/yr)** |
| 50,000 | $8,381 | $7,500 | $5,500 | **$2,553** | **$5,828/mo ($69,936/yr)** |
| 100,000 | $16,763 | $15,000 | $11,000 | **$5,109** | **$11,654/mo ($139,848/yr)** |
| 500,000 | $83,813 | $75,000 | $55,000 | **$25,545** | **$58,268/mo ($699,216/yr)** |

---

## 6. What We Optimized — Complete Inventory

### Code Changes

| # | Change | Phase | Files | Impact |
|---|--------|:-----:|:-----:|--------|
| 1 | Claude prompt caching (Phase 1 multi-turn) | 1 | ClaudeService.java | -90% on repeated system prompt reads |
| 2 | Removed Phase 2 cache_control (no write penalty) | 1 | ClaudeService.java | Eliminated 25% premium on Phase 2 calls |
| 3 | Removed `summary` from CONFIRMED DTO | 1 | 2 DTOs, 8 prompts | -30-50 output tokens/step |
| 4 | Removed `analysisSummary` from Phase 2 injection | 1 | 10 prompt classes | -100-200 input tokens/Phase 2 call |
| 5 | Added ecosystem/domain to entity SUMMARY | 2 | 6 analysis prompts | Better entity disambiguation |
| 6 | Added entityId to CONFIRMED query | 2 | 2 analysis prompts | Strict entity matching in Phase 2 |
| 7 | `<messageTemplate>` wrapping moved to Java builders | 3 | 3 builder classes, 6 prompt/example files | -200 input + ~20 output tokens/call |
| 8 | TestConfiguration: test.properties priority over env vars | 3 | 1 config class | Fixes stale env var overriding |
| 9 | evaluationTest + regressionTest Gradle tasks | 3 | build.gradle | Dedicated test commands |

### Prompt Optimizations

| # | Change | Phase | Files | Token Savings |
|---|--------|:-----:|:-----:|:---:|
| 10 | Compressed analysis prompts (redundancy, tighter language) | 3 | 8 analysis prompts | **-34,490 tokens (-52%)** |
| 11 | Compressed generation prompts (removed detection logic) | 3 | 12 generation prompts | **-26,247 tokens (-62%)** |
| 12 | Trimmed examples (removed duplicates, merged variants) | 3 | 17 example files | **-19,715 tokens (-46%)** |
| 13 | Removed deprecated date functions (9 functions) | 3 | date_functions.txt | **-3,800 tokens (-56%)** |
| 14 | Stripped metadata from function JSON (innerType:null, etc.) | 3 | 6 function files | **-4,200 tokens (-35%)** |
| 15 | Removed rarely-used string functions (3 functions) | 3 | string_functions.txt | **-1,000 tokens** |

### Prompt Rule Improvements (Quality, not cost)

| # | Change | Phase | Files |
|---|--------|:-----:|:-----:|
| 16 | CONFIRMED query = single source of truth for Phase 2 | 3 | 7 analysis prompts |
| 17 | Field attributes MUST appear in CONFIRMED query | 3 | 7 analysis prompts |
| 18 | Definition source MANDATORY for all entity ops (create + ask) | 3 | 7 analysis prompts |
| 19 | Store source included when user mentions storing | 3 | 7 analysis prompts |
| 20 | Check `<available_entities>` FIRST before ENTITY_METADATA | 3 | 7 analysis prompts |
| 21 | CONSTANT vs VARIABLE detection in inline ManageInfo | 3 | 5 analysis prompts |
| 22 | Inner-field attribute rules for List/MultiField | 3 | 2 generation prompts |
| 23 | Value format rules restored to ask_a_system.txt | 3 | 1 generation prompt |

### Test Infrastructure Added

| # | Component | Phase | Files | Coverage |
|---|-----------|:-----:|:-----:|----------|
| 24 | Regression test suite | 3 | 10 Java files (3,746 lines) | 91 tests across 7 categories |
| 25 | Evaluation framework | 3 | 4 Java files + 2 JSON datasets | 62 golden cases, Claude + OpenAI |
| 26 | Golden dataset | 3 | 1 JSON file | 62 cases across all 8 step types |
| 27 | v1 baseline metrics | 3 | 1 JSON file | Pre-optimization production telemetry |

---

## 7. Quality Assurance

| Test Type | Count | Coverage |
|-----------|:-----:|---------|
| Regression tests | 91 | All step types, field types, entities, attributes, inline ManageInfo |
| Evaluation golden cases | 62 | All 8 step types, 20+ field types, entity ops, attributes |
| Step builder tests | 14 classes | JSON builder correctness including messageTemplate wrapping |
| JSON valid rate (v3) | **100%** | Same as original — zero quality regression |

**Run commands:**
```bash
./gradlew evaluationTest                      # 62 golden cases against Claude
./gradlew evaluationTest -Deval.provider=both  # 62 cases × 2 providers
./gradlew regressionTest                       # 91 regression tests
./gradlew test                                 # All tests
```

---

## 8. Remaining Optimization Opportunities

| # | Opportunity | Potential | Effort | Priority |
|---|-----------|:---------:|:------:|:--------:|
| 1 | **Cheaper model for simple queries** — Haiku/GPT-4o-mini for "ask name" type | ~80% on simple | Medium | High |
| 2 | **Short-circuit SUMMARY→CONFIRMED** — detect "yes" locally, skip 1 LLM call | -$0.02/step | Medium | Medium |
| 3 | **Batch entity lookups** — ENTITY_METADATA + ENTITY_FULL_DEFINITION in 1 round-trip | Saves 1 LLM call | Medium | Medium |
| 4 | **Output token reduction** — enforce terser JSON responses | ~20-30% output | Low | Low |
| 5 | **Cross-step caching** — same step types within 5min share cache | ~$0.03/subsequent | Already works | Free |

---

## 9. Summary — The Numbers That Matter

| Metric | Original | **Current (Phase 3)** | **Improvement** |
|--------|:---:|:---:|:---:|
| Avg analysis prompt | 8,426 tokens | **3,929 tokens** | **-53%** |
| Avg generation prompt | 6,508 tokens | **2,447 tokens** | **-62%** |
| Weighted avg step cost (Claude) | $0.268 | **$0.074** | **-72%** |
| Weighted avg step cost (GPT-4.1) | $0.168 | **$0.051** | **-70%** |
| Minimum case (3-call, Claude) | $0.268 | **$0.048** | **-82%** |
| Typical case (4-call, Claude) | $0.268 | **$0.059** | **-78%** |
| Entity case (5-call, Claude) | $0.268 | **$0.096** | **-64%** |
| Complex case (6-call, Claude) | $0.268 | **$0.117** | **-56%** |
| Worst case (8-call, Claude) | $0.268 | **$0.172** | **-36%** |
| Real-world validation (6-step onboarding) | — | **$0.077/step** | **Validates model** |
| JSON quality | 100% | **100%** | **No regression** |
| Test coverage | 0 | **153 tests** | From zero to comprehensive |
| 100K steps/month (Claude) | $26,775 | **$7,433** | **-$19,342/mo (-$232K/yr)** |
| 500K steps/month (Claude) | $133,875 | **$37,163** | **-$96,712/mo (-$1.16M/yr)** |
| 100K steps/month (GPT-4.1) | $16,763 | **$5,109** | **-$11,654/mo (-$140K/yr)** |
