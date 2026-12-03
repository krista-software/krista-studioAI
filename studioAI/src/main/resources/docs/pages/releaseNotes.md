# Release Notes

## Krista StudioAI Extension

## Version 2.6.3 - Current Release

**Release Date**: Dec 2026

### Version Information

| Component                  | Version      |
|----------------------------|--------------|
| Extension Version          | 2.6.3        |
| Krista Service APIs (Java) | 1.0.127      |
| Global Catalog Version     | GC.2026.12.1 |

### What's New

- Studio AI's Claude calls now use the current Claude Sonnet 5 model (`claude-sonnet-5`), replacing the retired `claude-sonnet-4-6`, so Solve a Problem and every other Claude-backed request keep working ahead of Anthropic's deprecation.

## Version 2.6.2 - Previous Release

**Release Date**: Aug 2026

### Version Information

| Component                  | Version     |
|----------------------------|-------------|
| Extension Version          | 2.6.2       |
| Krista Service APIs (Java) | 1.0.127     |
| Global Catalog Version     | GC.2026.8.2 |

### What's New

- Improve solve a problem caching for OpenAI.

## Version 2.6.1 - Previous Release

**Release Date**: July 2026

### Version Information

| Component                  | Version     |
|----------------------------|-------------|
| Extension Version          | 2.6.1       |
| Krista Service APIs (Java) | 1.0.127     |
| Global Catalog Version     | GC.2026.7.2 |

### What's New

- Enhanced Solve a Problem output reliability with stricter JSON formatting and token-budget handling, and fixed standalone step title generation.


## Version 2.6.0 

**Release Date**: July 2026

### Version Information

| Component                  | Version     |
|----------------------------|-------------|
| Extension Version          | 2.6.0       |
| Krista Service APIs (Java) | 1.0.127     |
| Global Catalog Version     | GC.2026.7.2 |

### What's New

- Added step generation support for the "Call Another Conversation" step (CST_1075). A plain-English query now generates the fully-formed step, resolving input/output variable mappings.


## Version 2.5.91

**Release Date**: May 2026

### Version Information

| Component                  | Version     |
|----------------------------|-------------|
| Extension Version          | 2.5.91      |
| Krista Service APIs (Java) | 1.0.123     |
| Global Catalog Version     | GC.2026.2.4 |

### What's New

- Image generation for conversation, topic, and agent icons has migrated from the deprecated `dall-e-3` model to OpenAI's `gpt-image-2` reasoning image model at `quality=low`. The new API returns base64-encoded payloads (`b64_json`); the extension now decodes either `b64_json` or `url` response shapes, so the upgrade is backward compatible with any caller still pinned to DALL-E.
- Supported image sizes have been updated to match `gpt-image-2`'s API surface (`1024x1024`, `1024x1536`, `1536x1024`). The legacy DALL-E sizes (`256x256`, `512x512`) are no longer accepted by the upstream API; final icon output is still 256×256 after the in-process downscale.

### Known Issues

1. KR-20873: Icon generation fails intermittently
2. KR-20337: Ask System Step Generation Not Working Properly When Adding a Request

---

## Version 2.5.9 - Previous Release

**Release Date**: March 2026

### Version Information

| Component                  | Version     |
|----------------------------|-------------|
| Extension Version          | 2.5.9       |
| Krista Service APIs (Java) | 1.0.123     |
| Global Catalog Version     | GC.2026.2.4 |

### What's New

- Every LLM API call is now tracked with full token breakdown (input, output, cache write, cache read) and cost attribution by call type (ANALYSIS, SYSTEM_QUESTION, STEP_GENERATION, CONTENT_GENERATION). A structured cost report (`llmMetrics`) is attached to each step generation job result, providing per-job cost visibility with provider-specific pricing applied automatically. Background cleanup removes stale job contexts every 60 minutes to prevent memory leaks.
- System prompts are now split into a static block (cached) and a dynamic block (per-turn). The static block is marked with Anthropic's `cache_control` for prompt caching, reducing repeated static prompt costs by 90% — cache reads cost $0.30/M tokens vs $3.00/M for regular input. Dynamic context (entities, system data) is placed in a separate uncached block to maximize cache hit rates.
- All prompts have been rewritten for token efficiency, achieving an overall ~56% line reduction (~12,700 lines to ~5,600 lines). Analysis prompts are 50-54% smaller, and generation prompts are 79-99% smaller. Techniques include removing redundant examples, condensing context variables, converting function definitions to runtime lookups, and adding runtime placeholders. Prompt quality is validated against a golden dataset evaluation framework.
- A smart conversation truncator prevents context-limit failures in long multi-turn conversations. Assistant responses are compressed by 80-90% (extracting only the key information from QUESTION, SUMMARY, and CONFIRMED responses). The first conversation turn is always preserved to maintain original user intent. Truncation is applied before every LLM call, including retries.
- LLM calls now automatically retry once on transient failures — HTTP 429 (rate limit), 5xx (server errors), and timeouts — with exponential backoff starting at 2000ms. Non-transient failures fail immediately without retry.
- Per-job telemetry is emitted to SigNoz on step generation completion or failure, and per-call telemetry is emitted for content generation (titles, descriptions, icons). Metrics include status, workspace context, token counts, cost breakdown, and duration. All telemetry is fire-and-forget to ensure it never blocks the main request flow.
- **Solve a Problem** now automatically handles large list/table inputs that previously failed with `INPUT_ERROR`. The system iteratively reduces large lists to fit the context window, sends the reduced data to the LLM to generate a JavaScript script, then executes the script on the full dataset locally. If the script fails, the system retries with error context and then with a different data sample. Small inputs are unaffected — existing workflows work exactly as before.
- Large input handling has known limitations: rare data patterns not in the sample may be missed by generated scripts, AI judgment tasks (sentiment, categorization) are not supported for large datasets, and large non-list variables (e.g., a single large text blob) still require manual splitting. See [Solve a Problem documentation](pages/SolveAProblem.md) for details.
- Truncated LLM responses are now detected and return a clear error message: "The AI response was cut off because the output was too large" instead of a generic parse failure.
- Improved date handling: LLM scripts are now instructed to output dates in DD-MM-YYYY format, and DateUtils now supports ISO (YYYY-MM-DD) and US (MM/DD/YYYY) formats as fallback for reliable epoch conversion.

### Known Issues

1. KR-20337: Ask System Step Generation Not Working Properly When Adding a Request

---

## Version 2.5.8

**Release Date**: February 2026

### Version Information

| Component                  | Version     |
|----------------------------|-------------|
| Extension Version          | 2.5.8       |
| Krista Service APIs (Java) | 1.0.123     |
| Global Catalog Version     | GC.2026.2.4 |

### What's New

#### 1. Bi-Directional Step Generation

Step generation now uses a two-phase approach — an **Analysis phase** followed by a **Generation phase**. In the Analysis phase, the system engages in a multi-turn conversation with the user to validate requirements, ask clarifying questions when information is missing, and automatically resolve system data such as entity metadata and available API requests. Once all requirements are confirmed, the Generation phase produces the final step JSON using the validated analysis. This replaces the previous one-shot generation model, resulting in higher-quality step configurations across all 8 step types.

#### 2. Field Attributes Support

Step generation now supports field-level attributes such as `minValue`, `maxValue`, `minLength`, `maxLength`, `testSamples`, `timezone`, and more. Users can specify validation and formatting constraints in natural language (e.g., "ask for age between 0 and 120"), and the generated step JSON will include the correct attribute configuration for each field type.

#### 3. Complex Fields Support

Added comprehensive support for generating complex field types — **List**, **MultiField** — including deeply nested combinations(3 levels) (e.g., List of MultiField with text and number).

#### 4. Step Descriptions in Graph View

user can now generate a description for a step that appear in the conversation graph view, giving users a clear at-a-glance summary of what each step does without needing to open it.

### Breaking Changes

**None**

### Known Issues

1. KR-20157: Step generation inline manage info: Unable to populate values for whole entity update action
2. KR-20337: Ask System Step Generation Not Working Properly When Adding a Request
---

## Version 2.5.6

- **Krista Service APIs Java** : 1.0.115
- **Global Catalog Version** :  GC.2025.11.1

### NOTE: Setup Action Required After Upgrade

This release introduces new setup configuration fields. Upgrading the extension resets the setup configuration. Users must add the setup key again to ensure the extension functions correctly.

### Resolved Bugs

N. A.

### Known Issue

1. KR-20157: Step generation inline manage info:Unable to populate values for whole entity update action

