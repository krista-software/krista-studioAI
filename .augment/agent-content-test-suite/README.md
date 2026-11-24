# Generate Content for Agent — Test Suite

**64 tests** covering the `Generate Content for Agent` catalog request end-to-end (title / description / icon generation for agents).

## How to run

From terminal, in the `studioAI/` directory:

```sh
gradle agentContentTest
```

That's it — runs all 64 tests in mock mode in ~2 seconds. Output prints a per-class summary table.

## Switching to real mode (calls Claude/OpenAI APIs + DALL-E)

Edit `studioAI/src/test/resources/test.properties`:

```properties
test.llm.mode=real        # change from "mock" to "real"
test.llm.provider=Claude  # or OpenAI
```

Then run the same command:

```sh
gradle agentContentTest
```

Real mode takes ~7 minutes (each test makes real LLM calls; icon tests also hit DALL-E which is slower). **Switch back to `mock` after** to avoid burning API budget.

## What it tests

- All 8 boolean combinations of (title, description, icon) flags
- TopicContentGenerator branches: default name vs custom name; with/without topic description
- Image generation gating: icon-only without OpenAI fails strictly; mixed without OpenAI silently downgrades icon
- Conversation context flattening (single + multiple conversations)
- Edge cases: unicode, empty inputs, very long inputs, extra option keys
- Output post-processing: titles and descriptions stripped of newlines and quotes
- Input validation: malformed JSON, missing keys, wrong types
- LLM error handling: text/image exceptions, null/empty/long responses
- Cross-provider parity (Claude vs OpenAI)
- Flake check: 3 high-variance scenarios run 3× each
- Performance baselines (mock-only)
- Prompt-content assertions: 4 tests verify the LLM actually receives the conversation context, topic name/description, and "Topic Description" label — catches prompt-builder regressions in mock mode, no-ops in real mode
