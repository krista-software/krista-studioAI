# Generate Content for Conversation — Per-Test Reference

One row per runnable test. Counts include `@ParameterizedTest` / `@RepeatedTest` expansion.

Tests marked **(prompt-content)** also assert that the prompt sent to the mocked LLM contains specific input data (conversation name, current description, extractor output markers). These assertions catch prompt-builder regressions in mock mode and no-op in real mode.

## ConversationContentTestSuite (29 tests)

### All 8 flag combinations

| Test | What it proves |
|---|---|
| `flags_allFalse_returnsEmptyMap` | Catalog returns SUCCESS with empty map. (The intended FAILURE path is unreachable due to a buggy `==` comparison in `StudioGenerativeAIArea.java:622` — flagged for separate fix.) |
| `flags_titleOnly_generatesOnlyTitle` | Only Title key in response |
| `flags_descriptionOnly_generatesOnlyDescription` | Only Description key in response |
| `flags_iconOnly_generatesOnlyIcon` | Only Icon URL key in response |
| `flags_titleAndDescription_generatesBoth` **(prompt-content)** | Asserts prompt contains `HRWorkflow`, `HR onboarding workflow`, and `Person Make A Request` → conversation name + description + starter step extractor all reach LLM |
| `flags_titleAndIcon_generatesBoth` | Title + Icon, no Description |
| `flags_descriptionAndIcon_generatesBoth` | Description + Icon, no Title |
| `flags_allTrue_generatesAllThree` | All three keys present |

### ConversationContextExtractor coverage

| Test | What it proves |
|---|---|
| `extractor_personMakesARequest_isStarter` **(prompt-content)** | Asserts prompt contains `Person Make A Request` → PersonMakesARequestExtractor runs and contributes to the LLM context |
| `extractor_systemTrigger_isStarter` | SystemTrigger works as the starting step |
| `extractor_informAPerson_inChain` | InformAPerson step present in conversation steps array (see note below on chain traversal) |
| `extractor_askAPerson_inChain` | AskAPerson step present in conversation steps array |
| `extractor_askASystem_inChain` | AskASystem step present in conversation steps array |
| `extractor_makeADecision_inChain` | MakeADecision step present in conversation steps array |
| `extractor_loop_inChain` | Loop step present in conversation steps array |
| `extractor_endConversation_inChain` | EndConversation step present in conversation steps array |
| `extractor_manageInformation_inChain` | ManageInformation step present in conversation steps array |
| `extractor_askKristaAi_inChain` | AskKristaAI step present in conversation steps array |
| `extractor_chainAcrossMultipleSteps` **(prompt-content)** | Asserts prompt contains `Person Make A Request`. (Other steps in the chain are present in the conversation envelope but `ConversationContextExtractor` traversal stops at the starter because the fixture `nextStepId` values don't match — see `TestDataBuilder.conversationWithSteps`.) |

> **Honest note on the `extractor_*_inChain` tests:** Each fixture's `nextStepId` points to a hardcoded ID that doesn't match the next fixture in the test chain. As a result, `ConversationContextExtractor` traversal stops at the first step. These tests verify the catalog returns valid output when the named step type is *present* in the steps array, but they do not actually exercise the named extractor. Relinking the chain to fix this exposed additional fixture shape mismatches (e.g. `targetAudience.people` String→Map cast) that would each need their own transformer.

### validateImageGenerationSupport branches

| Test | What it proves |
|---|---|
| `imageGenSupport_iconOnlyWithoutOpenAi_returnsConfigurationError` | Icon-only + no OpenAI → strict failure |
| `imageGenSupport_mixedWithoutOpenAi_iconDisabledRestStillGenerated` | Mixed + no OpenAI → icon silently disabled |

### Default-name fallback

| Test | What it proves |
|---|---|
| `conversationName_default_iconPromptUsesGeneratedTitle` | `^Conversation\d+$` → fallback path with extra LLM call |
| `conversationName_custom_iconPromptUsesNameDirectly` | Custom name → no fallback, exactly 1 image call |

### Edge cases

| Test | What it proves |
|---|---|
| `edge_unicodeConversationName_generatesSuccessfully` | CJK + Spanish characters work |
| `edge_emptyConversationName_generatesSuccessfully` | Empty conversationName doesn't crash |
| `edge_extraOptionsKeys_areTolerated` | Unknown option keys are ignored |
| `edge_responseValueIsAlwaysAMap` | Response value is always a Map instance |
| `postProcessing_titleStripsNewlinesAndQuotes` | Title is stripped of `[\n'"]` |
| `postProcessing_descriptionStripsNewlinesAndQuotes` | Description is stripped of `[\n'"]` |

## EntryPointIntegrationTest (3 tests)

| Test | What it proves |
|---|---|
| `entryPoint_directInvocation_returnsSuccess` | Reflective invocation through the catalog method works |
| `entryPoint_methodSignatureMatchesCatalogContract` | Method signature regression guard (return type, parameter count). Note: `@CatalogRequest` itself has CLASS retention so it isn't visible at runtime — the signature check is the meaningful regression net. |
| `entryPoint_returnsExtensionResponseInstance` | Response type and `getResult()` are non-null |

## PerformanceBaselineTest (3 tests, mock-only)

| Test | Threshold | What it proves |
|---|---|---|
| `performance_singleStepConversation_underThreshold` | 1.5 s | Single-step generation cost |
| `performance_multiStepConversation_underThreshold` | 3 s | Five-step traversal + extraction cost |
| `performance_allThree_underThreshold` | 3.5 s | Three-aspect generation cost |

## InputValidationTest (8 tests, unit/)

| Test | What it proves |
|---|---|
| `validation_malformedContentGenerationTypeJson_failsWithSystemError` | Bad type-JSON → SYSTEM_ERROR |
| `validation_malformedConversationsJson_failsWithSystemError` | Bad conversations-JSON → SYSTEM_ERROR |
| `validation_malformedOptionsJson_failsWithSystemError` | Bad options-JSON → SYSTEM_ERROR |
| `validation_conversationWithoutStarterStep_failsWithSystemError` | No PersonRequest/SystemTrigger first step → extractor throws |
| `validation_emptyStepsArray_failsWithSystemError` | Empty steps[] → SYSTEM_ERROR |
| `validation_missingConversationNameKey_failsWithSystemError` | Missing conversationName → NPE → SYSTEM_ERROR |
| `validation_missingTitleFlagKey_failsWithSystemError` | Missing `title` flag → SYSTEM_ERROR |
| `validation_titleFlagAsString_failsWithSystemError` | `title` flag as string → ClassCastException → SYSTEM_ERROR |

## LlmResponseHandlingTest (7 tests, unit/, mock-only)

| Test | What it proves |
|---|---|
| `textLlmThrowsRuntimeException_responseIsFailureWithSystemError` | Text LLM throws → SYSTEM_ERROR |
| `imageLlmThrowsRuntimeException_responseIsFailureWithSystemError` | DALL-E throws → SYSTEM_ERROR |
| `textLlmReturnsNull_failsWithSystemError` | Null description → NPE → SYSTEM_ERROR |
| `textLlmReturnsEmptyString_titleHandlesGracefully` | Empty title → SUCCESS |
| `textLlmReturnsLongString_isPropagatedAfterStripping` | 2 KB output flows through |
| `imageLlmReturnsBlankMediaId_isPropagated` | Blank media ID → SUCCESS |
| `textLlmReturnsControlCharacters_arePropagated` | Tab/CR characters propagate |

## LlmProviderParityTest (5 methods × 2 providers = 10 runs)

| Method | Per-provider expansion |
|---|---|
| `parity_titleOnly` | Claude, OpenAI |
| `parity_descriptionOnly` | Claude, OpenAI |
| `parity_titleAndDescription` | Claude, OpenAI |
| `parity_iconOnly` | Claude, OpenAI |
| `parity_allThree` | Claude, OpenAI |

## FlakeCheckTest (3 methods × 3 reps = 9 runs)

| Method | What it proves |
|---|---|
| `flake_titleAndDescription` | Common production path is stable |
| `flake_multiStepConversation` | 4-step traversal is stable |
| `flake_allThree` | Full pipeline is stable |

## Summary

| Class | Tests |
|---|---|
| ConversationContentTestSuite | 29 |
| EntryPointIntegrationTest | 3 |
| PerformanceBaselineTest | 3 |
| InputValidationTest | 8 |
| LlmResponseHandlingTest | 7 |
| LlmProviderParityTest (5 × 2) | 10 |
| FlakeCheckTest (3 × 3) | 9 |
| **Total** | **69** |
