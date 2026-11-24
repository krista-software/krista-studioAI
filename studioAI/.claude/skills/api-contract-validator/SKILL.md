---
name: api-contract-validator
description: |
  Validates API contracts between components using industry-standard contract testing practices
  (consumer-driven contracts, schema evolution, breaking change detection) as well as studioAI-specific
  contracts: prompt schemas vs DTO parsers, LLM request format vs provider API specs, step builder
  output vs Krista runtime expectations. Catches contract drift that causes silent failures.
  Use after schema changes, prompt updates, DTO modifications, or API version upgrades.
user-invocable: true
disable-model-invocation: false
argument-hint: <"all", "prompts", "llm-api", "step-builders", or specific component>
---

# Skill: API Contract Validator

## Purpose

Contract drift is the #1 cause of silent failures in distributed and AI systems. A prompt says "return field X" but the parser expects "fieldX". Service A sends `customerId` but Service B expects `customer_id`. These mismatches cause silent data loss, mysterious 400s, and bugs that only surface in production. This skill catches them before they ship.

---

## Generic / Industry Best Practices

### Consumer-Driven Contract Testing

The gold standard for service-to-service contracts. The **consumer** defines what it needs from the **provider**, and the provider must satisfy those consumer contracts.

```
Consumer-Driven Contract Flow:

  Consumer A ──defines──► Contract (pact file) ──verified against──► Provider B
                                │
                                └── "I need GET /orders/{id} to return:
                                    { orderId: string, status: string, total: number }"

  Provider B runs consumer A's contract as a test suite.
  If provider B changes the response shape, the contract test fails.
  Contract test failure blocks the provider's deployment.
```

**Pact pattern applied to any service boundary:**
1. Consumer writes a pact: "when I send X, I expect Y"
2. Pact is stored in a contract broker (file or service)
3. Provider's CI runs the consumer's pact as a test
4. Provider cannot deploy if a consumer's pact fails

**Applied to studioAI:** The prompt is the consumer. The LLM is the provider. The DTO parser is also a consumer. Apply consumer-driven thinking: the consumers define what they need, and contract validation ensures the provider (LLM response, API) satisfies those needs.

### Schema Evolution: Backward and Forward Compatibility

When schemas change, they must maintain compatibility to avoid breaking consumers.

#### Backward Compatibility (most important)
New schema can be read by old code:
- Adding optional fields: safe (old code ignores unknown fields)
- Removing required fields: unsafe (old code expects them)
- Changing field types: unsafe (old code deserializes incorrectly)
- Renaming fields: unsafe (old code looks up the old name)

#### Forward Compatibility
Old schema can be read by new code:
- New code must handle missing optional fields gracefully
- New code must have defaults for fields that old producers don't send

#### Postel's Law (Robustness Principle)
"Be conservative in what you send, liberal in what you accept."

```
Producer side:
  - Only send fields the consumer has agreed to consume
  - Use the minimum required fields; avoid sending extras that confuse consumers

Consumer side:
  - Tolerate missing optional fields (use defaults)
  - Tolerate additional unknown fields (ignore them)
  - Never hard-fail on missing optional data
```

### OpenAPI / AsyncAPI / JSON Schema Validation

The industry standard for documenting and validating contracts:

#### OpenAPI (REST)
```yaml
# Contract for the step generation endpoint
paths:
  /api/studio-ai/generate:
    post:
      requestBody:
        required: true
        content:
          application/json:
            schema:
              $ref: '#/components/schemas/GenerationRequest'
      responses:
        '200':
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/GenerationResponse'
```
Validate every request and response against the OpenAPI spec as part of CI.

#### JSON Schema for LLM Outputs
Define the expected LLM output shape as a JSON Schema and validate every response:
```json
{
  "$schema": "http://json-schema.org/draft-07/schema",
  "type": "object",
  "required": ["status"],
  "properties": {
    "status": { "type": "string", "enum": ["QUESTION", "SUMMARY", "CONFIRMED"] },
    "question": { "type": "string" },
    "systemDataNeeded": {
      "type": "string",
      "enum": ["ENTITY_METADATA", "ENTITY_FULL_DEFINITION", "AVAILABLE_REQUESTS"]
    }
  }
}
```

### Generic Contract Boundaries

Every significant integration point in a system has a contract:

| Boundary | Contract Type | Validation Method |
|----------|--------------|-------------------|
| API ↔ Client | OpenAPI schema | Schema validation in request/response interceptors |
| Service ↔ Service | Pact / consumer-driven | Pact tests in CI |
| Schema ↔ Parser | JSON Schema | Schema validation before deserialization |
| Event ↔ Consumer | AsyncAPI schema | Broker-level schema validation |
| Prompt ↔ LLM Response | JSON Schema | Validate every LLM response before parsing |
| DB Schema ↔ ORM | Migration scripts | Schema diff in CI |
| Config ↔ Application | Config schema | Validate on startup |

### Breaking Change Detection Methodology

Before any schema change, classify it:

```
Change Classification:

  SAFE (backward compatible):
    + Add optional field
    + Widen a type (int → long, string → anyOf[string, null])
    + Add a new enum value (consumers that use default/unknown handling are safe)
    + Add a new optional endpoint

  UNSAFE (breaking):
    - Remove a field
    - Rename a field
    - Narrow a type (anyOf[string, null] → string removes nullable)
    - Remove an enum value
    - Change required/optional status of a field
    - Change HTTP method or URL path
    - Add a new required request parameter

Detection tools:
  - openapi-diff: diffs two OpenAPI specs and flags breaking changes
  - json-schema-diff: diffs JSON schemas
  - Custom: parse both schemas and compare field sets, types, required lists
```

### Contract Testing in CI/CD Pipelines

```
CI Pipeline Contract Gate:

  Build → Unit Tests → Contract Tests → Integration Tests → Deploy

  Contract Tests:
    1. Extract all contracts (schemas from code, pact files)
    2. Validate all consumers against current provider schemas
    3. Validate all providers against all consumer pacts
    4. Fail the build if any contract is violated
    5. Alert on schema changes (even compatible ones, for review)

  Never deploy if contract tests fail.
  Never skip contract tests to unblock a deploy — fix the contract instead.
```

### Versioning Strategies

When breaking changes are unavoidable, version the contract:

| Strategy | Example | When to Use |
|----------|---------|-------------|
| URL versioning | `/api/v2/generate` | Public APIs, simple to implement |
| Header versioning | `Accept: application/vnd.api+json;version=2` | More RESTful, less visible |
| Content negotiation | `Content-Type: application/vnd.krista.v2+json` | Full HTTP compliance |
| Query parameter | `/api/generate?version=2` | Easy to test, caching-unfriendly |

**Migration pattern:**
1. Deploy v2 alongside v1 (both live)
2. Migrate consumers to v2 one by one
3. Once all consumers are on v2, deprecate v1
4. Remove v1 after a defined sunset period

---

## StudioAI-Specific Content

Contract drift is the #1 cause of silent failures in AI systems. A prompt says "return field X" but the parser expects "fieldX". The LLM happily returns the wrong format, the parser silently drops the field, and nobody notices until users complain. This skill catches these mismatches.

### Contract Boundaries to Validate

#### 1. Prompt Schema ↔ DTO Parser
For every prompt that demands structured JSON output:
- Extract the JSON schema from the prompt text
- Compare against the DTO class that parses the response (AnalysisResponse, etc.)
- Flag any field that exists in the prompt schema but not in the DTO (or vice versa)
- Flag type mismatches (prompt says "array", DTO expects "string")

#### 2. LLM Request ↔ Provider API
- Validate Claude request format against Anthropic API docs
- Validate OpenAI request format against OpenAI API docs
- Check for deprecated fields, missing required fields
- Verify the anthropic-beta header includes required features

#### 3. Step Builder Output ↔ Krista Runtime
- Validate that generated step JSON matches expected structure
- Check field names, types, required fields
- Verify that entity references point to real entities
- Check formula expressions against known function names

#### 4. Cost Tracker ↔ Telemetry Emitter
- Every field in LLMCostTracker.generateReport() must be consumed by LlmMetricsTelemetryEmitter
- No orphan fields (tracked but not emitted, or emitted but not tracked)

---

### Output

```markdown
# Contract Validation Report

## Prompt ↔ DTO Contracts
| Prompt File | DTO Class | Status | Issues |
|------------|-----------|--------|--------|
| ask_a_person_analysis.txt | AnalysisResponse | PASS/FAIL | [details] |

## LLM API Contracts
| Provider | API Version | Status | Issues |
|----------|------------|--------|--------|

## Step Builder Contracts
| Builder | Output Schema | Status | Issues |
|---------|-------------|--------|--------|

## Telemetry Contracts
| Tracker Field | Emitter Field | Status |
|--------------|--------------|--------|
```

## Invocation

```
/api-contract-validator all
/api-contract-validator prompts
```
