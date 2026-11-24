# Generate Step Info — Test Suite

**88 tests** covering the `Generate Step Info` catalog request end-to-end.

## How to run

From terminal, in the `studioAI/` directory:

```sh
gradle stepInfoTest
```

That's it — runs all 88 tests in mock mode in ~3 seconds. Output prints a per-class summary table.

## Switching to real mode (calls Claude/OpenAI APIs)

Edit `studioAI/src/test/resources/test.properties`:

```properties
test.llm.mode=real        # change from "mock" to "real"
test.llm.provider=Claude  # or OpenAI
```

Then run the same command:

```sh
gradle stepInfoTest
```

Real mode takes ~7 minutes (each test makes a real LLM call). **Switch back to `mock` after** to avoid burning API budget on subsequent runs.

## What it tests

- All 12 step types: SystemTrigger, PersonRequest, InformPerson, AskPerson, AskSystem, ResponseReceived, MakeDecision (4 sub-types), Loop (2 sub-types), CallAnotherConversation, EndConversation, AskKristaAi (4 prediction types), ManageInformation
- Title-only / Description-only / both / duplicate dedup / case-insensitive matching
- Path filter: valid path, invalid path, step without path support, loop tasks, empty/null/whitespace
- Invoker mapping injection from `conversationDependency.invokers`
- Edge cases: unicode, empty inputs, very long inputs
- Deterministic generators (CallAnotherConversation, EndOfConversation) verified to NOT call the LLM
- Input validation: malformed JSON, unknown step IDs, bad type casts
- LLM response handling: null, exception, empty, long output
- Cross-provider parity (Claude vs OpenAI, 5 scenarios each)
- Flake check: 3 high-variance scenarios run 3× each
- Performance baselines (mock-only)
- Prompt-content assertions: 6 tests verify the LLM actually receives the step's distinguishing data (form field labels, prediction type, loop type, operation type) — catches prompt-builder regressions in mock mode, no-ops in real mode
