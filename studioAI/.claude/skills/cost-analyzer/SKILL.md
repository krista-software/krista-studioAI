---
name: cost-analyzer
description: |
  Analyzes costs for API-dependent systems using FinOps principles, then applies LLM-specific
  analysis for studioAI: token usage, cost distribution, caching effectiveness, and actionable
  cost reduction recommendations. Applies universally to any API-driven system and specifically
  to LLMCostTracker reports in studioAI. Use when costs are too high, before/after major changes,
  or for regular cost audits.
user-invocable: true
disable-model-invocation: false
argument-hint: <"full-audit", "compare", step type, or specific feature>
---

# Skill: Cost Analyzer

## Purpose

This skill provides deep cost analysis — identifying where money is spent, where it's wasted, and how to reduce it without sacrificing quality. It applies both universal FinOps practices and studioAI-specific LLM cost analysis.

---

## Generic / Industry Best Practices

### FinOps Fundamentals for API-Dependent Systems

FinOps (Financial Operations) applied to API-driven software means treating every API call as a cost unit and managing it like infrastructure spend.

#### Unit Economics
The foundational metric: **cost per unit of business value delivered**.

```
For any API-dependent system, define your unit:
  - Cost per request served
  - Cost per user per month
  - Cost per transaction processed
  - Cost per AI-generated output

Then decompose it:
  Unit cost = (API call volume × price per call) + (infrastructure cost per call)
                ÷ successful outputs delivered
```

Track unit cost over time. Rising unit cost signals inefficiency even when total cost is flat (volume may be decreasing). Falling unit cost signals improving efficiency.

#### Marginal Cost Analysis
For any optimization decision, ask: what is the marginal cost of the next unit?

```
Marginal cost = change in total cost / change in output volume

Example:
  Current: 1,000 calls/day × $0.06 = $60/day
  After caching: 1,000 calls/day × $0.02 = $20/day
  Marginal cost reduced by 67% — every additional call is now 67% cheaper
```

#### Amortized Cost Analysis
Some costs are one-time (cache writes, index builds, warmup). Amortize them over the expected benefit period.

```
Cache write cost: $3.75/M tokens (one-time per session)
Cache read cost:  $0.30/M tokens (recurring per turn)
Break-even at:    3 turns (the cache write pays for itself after 3 reads)
Amortized cost over 10-turn conversation: (~$0.30/M × 10) / 10 = $0.30/M effective
```

### Industry Optimization Patterns

#### Batching
Combine multiple small requests into fewer large ones where the API supports it. Reduces per-request overhead and often qualifies for bulk pricing.

```
Anti-pattern: 100 individual small API calls
Better: 10 batched API calls with 10 items each
Best: 1 bulk call if the API supports it
```

#### Caching
Cache responses for identical or near-identical inputs. The most reliable way to reduce API costs.

```
Caching tiers:
  L1 — In-memory cache (microseconds, lost on restart)
  L2 — Distributed cache (milliseconds, survives restart, shared across instances)
  L3 — Provider-side cache (milliseconds, managed by provider, automatic for some)

Cache key design:
  - Exact match: cache if input hash matches exactly
  - Semantic match: cache if input is semantically equivalent (harder, use with care)
  - Prefix match: cache if a stable prefix matches (provider-side caching for LLMs)
```

#### Tiered Services
Route requests to different service tiers based on complexity and SLA requirements.

```
Tier routing matrix:
  Simple / low-stakes → cheap, fast model / tier
  Complex / high-stakes → expensive, accurate model / tier
  Real-time / interactive → optimize for latency over cost
  Batch / background → optimize for cost over latency

Example savings: 80% of requests are simple → route to 10x cheaper tier → 72% total cost reduction
```

#### Model Routing
For LLM systems specifically: use the minimum capable model for each task.

```
Decision matrix:
  Classification tasks → small model (Haiku, GPT-4o-mini)
  Generation with strict format → medium model (Sonnet, GPT-4o)
  Complex reasoning → large model (Opus, o1)
  High-volume batch → cheapest model that meets quality bar
```

### ROI Calculation Framework

Before investing engineering time in an optimization, calculate the ROI:

```
ROI = (Annual savings - Engineering cost) / Engineering cost × 100%

Example:
  Optimization: compress analysis prompt (saves 800 tokens/call)
  Engineering time: 2 days (1 engineer × $500/day = $1,000)
  Calls per day: 2,000
  Savings per call: 800 tokens × $3/M = $0.0024
  Daily savings: 2,000 × $0.0024 = $4.80
  Annual savings: $4.80 × 365 = $1,752
  ROI: ($1,752 - $1,000) / $1,000 = 75%
  Payback period: $1,000 / $4.80 = 208 days

Minimum ROI threshold for optimization work: 200% (< 6 month payback)
```

### Generic Pricing Comparison Methodology

When evaluating providers or model versions:

```
1. Define your workload profile:
   - Input token distribution (P50, P95, P99)
   - Output token distribution
   - Cache hit rate (if applicable)
   - Calls per day

2. Calculate total cost for each option:
   Total cost = (input_tokens × input_price)
              + (output_tokens × output_price)
              + (cache_write_tokens × cache_write_price)
              + (cache_read_tokens × cache_read_price)

3. Add quality adjustment:
   If Option B achieves 95% of Option A's quality at 50% of the cost,
   the effective cost per quality-unit is 50% / 95% = 53% → still 47% cheaper

4. Add latency adjustment:
   If the cheaper option adds 2s to every P95 response and your SLA is tight,
   factor in the customer impact cost
```

### Cost Attribution and Chargeback Models

In multi-tenant or multi-team systems, attribute costs to the right owner:

```
Attribution dimensions:
  - By tenant / workspace
  - By feature / use case
  - By step type / workflow
  - By user cohort (power users vs casual users)

Chargeback models:
  1. Direct attribution: tenant X used Y tokens → charge X for Y × price
  2. Usage-proportional: allocate shared costs proportionally to usage
  3. Flat rate with overage: include N tokens/month, charge for excess

Implementation:
  - Tag every API call with tenant, feature, and step type
  - Aggregate in your cost tracking system
  - Expose per-tenant dashboards so tenants can self-optimize
```

---

## StudioAI-Specific Content

### Core Philosophy

```
EVERY TOKEN HAS A PRICE. EVERY WASTED TOKEN IS WASTED MONEY.

At scale:
  1,000 users × 10 jobs/day × $0.06/job = $600/day = $219,000/year
  A 30% optimization = $65,700/year saved

Token optimization is not premature — it's essential.
```

---

### Analysis Framework

#### 1. Cost Breakdown by Call Type

Map every dollar to a purpose:

| Call Type | Purpose | Typical % of Total Cost |
|-----------|---------|------------------------|
| ANALYSIS | Phase 1 — understanding the request | 30-40% |
| SYSTEM_QUESTION | ReAct loop — fetching entity data | 15-25% |
| STEP_GENERATION | Phase 2 — producing configuration | 25-35% |
| OTHER | Title generation, ManageInfo routing | 5-15% |

**Action**: If SYSTEM_QUESTION exceeds 25%, entity metadata injection is inefficient. If ANALYSIS exceeds 40%, the analysis prompt is bloated.

#### 2. Cache Effectiveness Analysis

```
Cache Hit Rate = cache_read_tokens / (cache_read_tokens + regular_input_tokens) × 100

Target: > 80% on multi-turn conversations

If below 80%:
  - Dynamic data may have leaked into the static block
  - System prompt may be changing between turns (it shouldn't)
  - Entity data merge may be rebuilding the static block unnecessarily
```

**Pricing impact of caching:**

| Tokens | Without Cache | With Cache (read) | Savings |
|--------|-------------|-------------------|---------|
| 1,000 | $0.003 | $0.0003 | 90% |
| 5,000 | $0.015 | $0.0015 | 90% |
| 10,000 | $0.030 | $0.0030 | 90% |

#### 3. Token Distribution Analysis

For each call, break down where tokens go:

```
Total input tokens: 8,500
├── Static system prompt (cached after turn 1): 4,200 (49%)
├── Dynamic context (entities, variables): 1,800 (21%)
├── Conversation history: 2,100 (25%)
└── Current user message: 400 (5%)

Total output tokens: 650
├── JSON response body: 580 (89%)
└── Overhead (whitespace, field names): 70 (11%)
```

**Action**: If conversation history > 30% of input, truncation may be too lenient. If dynamic context > 30%, entity data may include unnecessary fields.

#### 4. Per-Step-Type Cost Profile

Build a cost profile for each step type:

```markdown
## Step Type: Ask A Person (CST_1040)

| Metric | Average | P50 | P95 | Max |
|--------|---------|-----|-----|-----|
| Total LLM calls | 3.2 | 3 | 5 | 8 |
| Total input tokens | 18,500 | 16,000 | 28,000 | 42,000 |
| Total output tokens | 2,100 | 1,800 | 3,500 | 5,200 |
| Cache read tokens | 9,800 | 8,400 | 14,000 | 21,000 |
| Total cost | $0.062 | $0.054 | $0.095 | $0.14 |
| Duration | 8.2s | 7.5s | 14s | 22s |
```

#### 5. Cost Reduction Opportunities

Rank opportunities by annual savings:

```markdown
## Cost Reduction Opportunities

| # | Opportunity | Tokens Saved/Call | Annual Savings* | Effort |
|---|-----------|-------------------|-----------------|--------|
| 1 | Compress analysis prompt examples | 800 | $17,500 | Low |
| 2 | Fix caching split (move entity data to dynamic) | 1,200 cache misses | $26,000 | Medium |
| 3 | Use cheaper model for title generation | 2,000 | $14,000 | Low |
| 4 | Reduce field type docs for simple step types | 600 | $13,000 | Low |
| 5 | Improve conversation compression ratio | 500 | $11,000 | Medium |

* Estimated at 1,000 jobs/day
```

#### 6. Model Routing Analysis

Identify calls that could use a cheaper model:

| Task | Current Model | Current Cost | Suggested Model | Projected Cost | Savings |
|------|--------------|-------------|----------------|---------------|---------|
| Title generation | Claude Sonnet ($3/$15/M) | $0.002 | Claude Haiku ($0.25/$1.25/M) | $0.0002 | 90% |
| Icon prompt | GPT-4.1 ($2/$8/M) | $0.001 | GPT-4o-mini ($0.15/$0.60/M) | $0.0001 | 90% |
| Simple analysis | Claude Sonnet | $0.012 | Claude Haiku | $0.001 | 92% |

---

### Output Format

```markdown
# StudioAI Cost Analysis Report

**Date:** [date]
**Period analyzed:** [timeframe or snapshot]
**Total estimated monthly cost:** $X,XXX

## Executive Summary
[2-3 sentences: where money goes, biggest waste, top recommendation]

## Cost Distribution
[Pie chart or table by call type]

## Cache Effectiveness
[Hit rate, missed opportunities, recommendations]

## Per-Step-Type Profiles
[Table for each step type]

## Top 5 Reduction Opportunities
[Ranked by annual savings with effort estimates]

## Model Routing Recommendations
[Which calls should use cheaper models]

## Action Items
1. [Highest impact, lowest effort first]
2. ...
```

---

## Invocation

```
/cost-analyzer full-audit
```
Complete cost analysis across all step types and call types.

```
/cost-analyzer ask_a_person
```
Deep dive into Ask A Person step type costs.

```
/cost-analyzer compare
```
Before/after comparison (run after prompt optimization to measure impact).
