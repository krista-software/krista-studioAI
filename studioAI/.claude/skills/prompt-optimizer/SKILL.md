---
name: prompt-optimizer
description: |
  Analyzes and optimizes LLM prompts for token efficiency, output quality, caching effectiveness,
  and cost reduction. Applies universal prompt optimization principles applicable to any LLM provider
  or system, as well as studioAI-specific techniques. Reads actual prompt files, measures token counts,
  identifies bloat, tests with real API calls, and produces before/after comparisons. Use when prompts
  are too expensive, producing unreliable output, or when adding new prompts.
user-invocable: true
disable-model-invocation: false
argument-hint: <prompt file path, step type, or "all" for full audit>
---

# Skill: Prompt Optimizer

## Purpose

This skill systematically analyzes, measures, and optimizes LLM prompts for **token efficiency**, **output quality**, **caching effectiveness**, and **cost reduction**. Every optimization is validated with real API calls — not guesswork.

It applies universal optimization principles that work across any LLM provider, and studioAI-specific techniques that leverage the caching architecture.

---

## Generic / Industry Best Practices

### Universal Prompt Optimization Principles

These principles apply regardless of which LLM provider you use (Anthropic, OpenAI, Google, Mistral, etc.):

```
A GREAT PROMPT IS:
  1. As short as possible — every token costs money on every provider
  2. As precise as necessary — vague prompts produce vague output
  3. Cache-friendly — separate static from dynamic content
  4. Reliable — produces valid structured output consistently
  5. Measurable — you can prove it's better with numbers
  6. Provider-portable — works across models without major rewrites
```

### Token Reduction Techniques (Provider-Agnostic)

#### Remove Redundancy
- Find instructions that say the same thing multiple ways and keep the most precise version
- Common example: "Return ONLY JSON" + "Do not return anything other than JSON" + "Your response must be valid JSON" — say it once
- Saves 30-100 tokens per redundant instruction cluster

#### Compress Examples
- Replace verbose multi-line examples with compact single-line versions
- Keep only the minimum examples needed for the model to understand the format
- Rule of thumb: 2-3 examples are enough; 10+ is wasteful
- Savings: 200-1,500 tokens depending on example verbosity

#### Positive Framing
- Replace "Do NOT wrap in markdown" with "Start your response with `{` and end with `}`"
- Replace "Never return null" with "Always return a valid JSON object"
- LLMs follow positive instructions more reliably than negative constraints

#### Structured References Instead of Inline Data
- Instead of embedding full documentation inline, reference a compressed summary
- Instead of repeating field type rules in every prompt, use a shared reference block
- Instead of full worked examples, use compact inline sketches

#### Adaptive Content
- For simple queries, use shorter prompt variants (skip advanced sections)
- For complex queries, include full instructions
- Use conditional sections: "If [entity referenced], also include field X"

#### Token Budget Allocation
- Reserve ~70% of context window for input (system + history + dynamic context)
- Reserve ~30% for output (max_tokens)
- If prompt exceeds 70% budget, compress examples and remove optional sections

### Generic Caching Strategies

Caching reduces cost regardless of provider. The principle is the same everywhere:

| Provider | Caching Mechanism | Cache Token Price vs Regular |
|----------|------------------|------------------------------|
| **Anthropic Claude** | Explicit `cache_control: ephemeral` blocks | ~10% of regular input cost |
| **OpenAI** | Server-side automatic caching (>= 1024 tokens) | ~50% of regular input cost |
| **Google Gemini** | Context caching API | ~25% of regular input cost |
| **AWS Bedrock** | Prompt caching per model | Varies by model |

**Universal caching rule:** Content that is identical across multiple calls belongs in the cached portion. Content that varies per call belongs in the uncached portion.

**Designing for cacheability:**
1. Put stable instructions, examples, schemas, and role definitions in the static/cached block
2. Put user data, entity names, variables, and conversation context in the dynamic/uncached block
3. Never mix dynamic data into the static block — this invalidates the cache on every call
4. The static block should be as large as possible (more content = more savings per cache hit)

### Evaluation Methodologies

#### Automated Evaluation
- Run a fixed input set against the before and after prompts
- Measure: parse success rate, schema compliance, field accuracy, response time
- Use regression suites: save golden test cases, run automatically on every prompt change

#### A/B Testing
- Run both prompt versions against identical inputs simultaneously
- Measure quality metrics side-by-side before committing to the change
- Keep sample size >= 10 per variant for statistical significance

#### Regression Suites
- Maintain a curated set of diverse test inputs (simple, complex, ambiguous, edge cases)
- Every prompt change must pass the regression suite before shipping
- When a new failure mode is discovered, add it to the regression suite immediately

#### LLM-as-Judge
- For subjective quality metrics, use a second LLM call to rate response quality (1-5)
- Define the rubric clearly: what does "good" mean for this specific prompt?
- Use a different model as judge to reduce bias

### Model-Agnostic Optimization Patterns

| Pattern | Description | When to Use |
|---------|-------------|-------------|
| **Prefix caching** | Keep the cached prefix identical across calls | Any multi-turn conversation |
| **Schema injection** | Embed exact output schema rather than describing it in prose | Any structured output prompt |
| **Instruction consolidation** | Merge overlapping instructions into one clear rule | When prompt has grown organically |
| **Example pruning** | Remove examples after the first 2-3 that add no new information | When prompt has many examples |
| **Section headers** | Use clear headers (ROLE, TASK, OUTPUT FORMAT) to help the model parse the prompt | Complex multi-section prompts |
| **Early return instruction** | Tell the model to stop generating once the JSON object closes | Prevents padding/explanation |

---

## StudioAI-Specific Content

### Core Philosophy

```
At scale:
  1,000 users × 10 jobs/day × $0.06/job = $600/day = $219,000/year
  A 30% optimization = $65,700/year saved

Token optimization is not premature — it's essential.
```

### Phase 1: Audit — Measure Current State

For each prompt (or all prompts if "all" is specified):

1. **Read the prompt file** from `src/main/resources/prompts/` or `prompts/analysis/`
2. **Estimate token count** (1 token ≈ 4 characters for English text)
3. **Identify the caching split** — what's in the static block (cached) vs dynamic block (not cached)
4. **Calculate cost per call** using actual pricing:
   - Claude input: $3.00/M tokens
   - Claude cache write: $3.75/M tokens (first call)
   - Claude cache read: $0.30/M tokens (subsequent calls)
   - Claude output: $15.00/M tokens
   - OpenAI input: $2.00/M tokens
   - OpenAI output: $8.00/M tokens
5. **Flag issues**:
   - Redundant instructions (same thing said multiple ways)
   - Verbose examples that could be compressed
   - Dynamic data in the static block (breaks caching)
   - Static data in the dynamic block (misses caching opportunity)
   - Unused placeholders
   - Instructions that contradict each other
   - Output format instructions that don't match the DTO/parser

**Output: Audit Report**

```markdown
## Prompt Audit: [prompt file]

| Metric | Value |
|--------|-------|
| Total tokens (estimated) | X,XXX |
| Static block tokens | X,XXX |
| Dynamic block tokens | X,XXX |
| Cost per first call (cache write) | $0.XXXX |
| Cost per subsequent call (cache read) | $0.XXXX |
| Cost for 5-turn conversation | $0.XXXX |

### Issues Found
1. [BLOAT] Lines 45-67: Redundant field type examples — same info repeated 3 times
2. [CACHE-MISS] Entity metadata in static block — should be in dynamic block
3. [QUALITY] No explicit instruction to avoid markdown wrapping — causes parse failures
4. [UNUSED] Placeholder <<CONTEXT_ROLES>> present but never populated for this step type
```

---

### Phase 2: Optimize — Apply Techniques

Apply these optimization techniques in priority order:

#### Technique 1: Remove Redundancy
- Find instructions that say the same thing in different ways
- Keep the most precise version, remove the rest
- Common offender: "Return ONLY JSON" + "Do not return anything other than JSON" + "Your response must be valid JSON"

#### Technique 2: Compress Examples
- Replace verbose multi-line examples with compact single-line versions
- Keep only the minimum examples needed for the AI to understand the format
- Rule of thumb: 2-3 examples are enough; 10+ is wasteful

#### Technique 3: Fix Caching Split
- **Move to static block (cached)**: Role definition, output format rules, field type specs, formula references
- **Move to dynamic block (not cached)**: Entity names/fields, context variables, conversation-specific data, user queries
- **Savings**: Cache reads cost 10x less than regular input ($0.30 vs $3.00 per million)

#### Technique 4: Tighten Output Format
- Replace prose descriptions of JSON format with a single JSON schema example
- Add "Start your response with `{` and end with `}`" — prevents markdown wrapping
- Remove "Do NOT..." rules and replace with "ALWAYS..." rules (positive framing is more reliable)

#### Technique 5: Use Structured References Instead of Inline Data
- Instead of embedding full function docs inline, reference a compressed function list
- Instead of repeating field type rules in every prompt, use a shared compressed reference

#### Technique 6: Adaptive Content
- For simple queries, send shorter prompts (skip advanced sections)
- For complex queries (multi-entity, compound operations), include full instructions
- The Solve-a-Problem feature already does this with DATA SIZE GUIDANCE — extend this pattern

#### Technique 7: Token Budget Allocation
- Reserve 70% of context window for input (system prompt + history + dynamic context)
- Reserve 30% for output (max_tokens)
- If prompt exceeds 70% budget, compress examples and remove optional sections

---

### Phase 3: Validate — Test with Real API Calls

**CRITICAL: Never deploy a prompt change without real validation.**

For each optimized prompt:

1. **Run with 5 diverse test inputs** covering:
   - Simple request (1-2 fields)
   - Complex request (5+ fields, multiple entities)
   - Ambiguous request (needs clarification)
   - Request with entity references
   - Request with compound operations (main step + inline ManageInfo)

2. **Compare before/after on every dimension:**

```markdown
## Validation Results: [prompt file]

| Metric | Before | After | Change |
|--------|--------|-------|--------|
| Token count (static block) | 4,200 | 3,100 | -26% |
| Token count (dynamic block) | 800 | 850 | +6% |
| Cost per 5-turn conversation | $0.076 | $0.048 | -37% |
| JSON parse success rate (5 runs) | 5/5 | 5/5 | same |
| Field type accuracy (5 runs) | 4/5 | 5/5 | +20% |
| Cache hit rate (turns 2-5) | 85% | 95% | +10% |
| Average response time | 3.2s | 2.8s | -12% |
```

3. **Reject if quality drops** — cost savings are worthless if output quality degrades

---

### Phase 4: Document — Record Changes

For every optimized prompt, produce:

```markdown
## Prompt Change: [file]

**Technique applied:** [which optimization technique]
**Tokens saved:** X,XXX per call
**Annual cost impact:** $XXX (estimated at Y calls/day)
**Quality impact:** [improved / maintained / trade-off explained]

**What changed:**
- Removed 3 redundant JSON format instructions (saved ~200 tokens)
- Moved entity metadata to dynamic block (improved cache hit rate from 85% to 95%)
- Compressed field type examples from 15 to 5 (saved ~800 tokens)
- Added explicit "Start with {" instruction (eliminated markdown wrapping)
```

---

## Prompt Engineering Best Practices Reference

### The Caching Architecture (Anthropic-Specific)

```
System prompt structure for ClaudeService.createConversationRequestBody():

Block 1 — STATIC (cache_control: ephemeral)
├── Role definition ("You are an expert at...")
├── Output format rules (JSON schema)
├── Field type specifications
├── Formula/function references
├── Decision rules and business logic
└── Examples (compressed)

Block 2 — DYNAMIC (no cache_control)
├── Entity metadata (fetched via ReAct loop)
├── Available requests/integrations
├── Context variables from conversation
├── User-specific data
└── Turn-specific instructions
```

**Rule**: If content changes between conversation turns → dynamic block. If content is the same across all turns → static block (cached).

### Token Estimation Quick Reference

| Content Type | Approximate Tokens |
|-------------|-------------------|
| 1 line of JSON schema | 15-25 tokens |
| 1 field type example | 30-50 tokens |
| 1 complete worked example | 100-300 tokens |
| Full entity metadata (10 fields) | 200-400 tokens |
| Full function reference (all functions) | 500-1,000 tokens |
| Typical analysis prompt (static) | 3,000-6,000 tokens |
| Typical generation prompt | 2,000-4,000 tokens |

### Cost Quick Reference

| Scenario | Claude Cost | OpenAI Cost |
|----------|-----------|-------------|
| 1 analysis call (4K input, 500 output) | $0.020 | $0.012 |
| 1 cached analysis call (4K cached, 500 output) | $0.009 | $0.006 |
| 5-turn conversation (with caching) | $0.048 | $0.030 |
| 5-turn conversation (without caching) | $0.075 | $0.052 |
| 1 step generation call | $0.022 | $0.014 |
| Full job (analysis + 2 system Q + generation) | $0.060 | $0.038 |

### Anti-Patterns to Avoid

| Anti-Pattern | Why It's Bad | Fix |
|-------------|-------------|-----|
| Repeating "Return JSON only" 3 times | Wastes ~50 tokens per call, doesn't help | Say it once, clearly |
| 15 field type examples when 3 suffice | Wastes ~600 tokens per call | Keep 3 diverse examples |
| Entity names in static block | Breaks cache on every new entity | Move to dynamic block |
| Full formula docs in every prompt | ~1000 wasted tokens when formulas aren't needed | Include only when step type uses formulas |
| No markdown-wrapping prevention | 5-10% of responses wrapped in ```json``` | Add "Start with {, end with }" |
| Negative rules ("do NOT...") | LLMs follow positive instructions more reliably | Rephrase as "ALWAYS..." |
| Uncompressed conversation history | Old JSON responses waste 80-90% of tokens | Compress via ConversationTruncator |

---

## Invocation

```
/prompt-optimizer all
```
Full audit of every prompt file with optimization recommendations.

```
/prompt-optimizer src/main/resources/prompts/analysis/ask_a_person_analysis.txt
```
Deep optimization of a specific prompt with before/after validation.

```
/prompt-optimizer ask_a_system
```
Optimize all prompts related to the Ask A System step type (analysis + generation).

## Completion Criteria

The skill is complete when:
1. Every targeted prompt has been audited with token counts
2. Optimizations applied and validated with real API calls
3. No quality regression in output (JSON parse rate, field accuracy)
4. Before/after comparison documented with exact numbers
5. Cache hit rate maintained or improved
6. Changes are ready to commit with clear change descriptions
