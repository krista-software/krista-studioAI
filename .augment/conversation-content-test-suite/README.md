# Generate Content for Conversation — Test Suite

**69 tests** covering the `Generate Content for Conversation` catalog request end-to-end (title / description / icon generation for conversations).

## How to run

From terminal, in the `studioAI/` directory:

```sh
gradle conversationContentTest
```

That's it — runs all 69 tests in mock mode in ~3 seconds. Output prints a per-class summary table.

## Switching to real mode (calls Claude/OpenAI APIs + DALL-E)

Edit `studioAI/src/test/resources/test.properties`:

```properties
test.llm.mode=real        # change from "mock" to "real"
test.llm.provider=Claude  # or OpenAI
```

Then run the same command:

```sh
gradle conversationContentTest
```

Real mode takes ~7 minutes (each test makes real LLM calls; icon tests also hit DALL-E). **Switch back to `mock` after** to avoid burning API budget.

## What it tests

- All 8 boolean combinations of (title, description, icon) flags
- ConversationContextExtractor traversal across all step extractor types: PersonRequest, SystemTrigger, InformPerson, AskPerson, AskSystem, MakeDecision, Loop, EndConversation, ManageInformation, AskKristaAi
- Multi-step conversation chain (PersonRequest → AskPerson → MakeDecision → InformPerson → End)
- Image generation gating: icon-only without OpenAI fails strictly; mixed silently downgrades icon
- Default conversation name fallback (`^Conversation\d+$` triggers extra LLM call before icon)
- Edge cases: unicode, empty inputs, extra option keys
- Output post-processing: titles and descriptions stripped of newlines and quotes
- Input validation: malformed JSON, missing starter step, missing keys
- LLM error handling: text/image exceptions, null/empty/long responses
- Cross-provider parity (Claude vs OpenAI)
- Flake check: 3 high-variance scenarios run 3× each
- Performance baselines (mock-only)
- Prompt-content assertions: 3 tests verify the LLM actually receives the conversation name/description and the starter step's extractor output — catches prompt-builder regressions in mock mode, no-ops in real mode
