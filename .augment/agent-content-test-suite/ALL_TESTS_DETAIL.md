# Generate Content for Agent — Per-Test Reference

One row per runnable test. Counts include `@ParameterizedTest` / `@RepeatedTest` expansion.

Tests marked **(prompt-content)** also assert that the prompt sent to the mocked LLM contains specific input data (conversation context, topic description, etc.). These assertions catch prompt-builder regressions in mock mode and no-op in real mode.

## AgentContentTestSuite (24 tests)

### All 8 flag combinations

| Test | What it does | What it proves |
|---|---|---|
| `flags_allFalse_returnsEmptyMap` | Sends `(false,false,false)` | Catalog returns SUCCESS with empty map. (The intended FAILURE path is unreachable due to a buggy `==` comparison in `StudioGenerativeAIArea.java:263` — flagged for separate fix.) |
| `flags_titleOnly_generatesOnlyTitle` **(prompt-content)** | Sends `(true,false,false)`; asserts prompt contains `Sales Pipeline`, `Manages prospect-to-close pipeline` | Only title key in response; conversation context reaches LLM |
| `flags_descriptionOnly_generatesOnlyDescription` | Sends `(false,true,false)` | Only description key in response |
| `flags_iconOnly_generatesOnlyIcon` | Sends `(false,false,true)` | Only icon key in response |
| `flags_titleAndDescription_generatesBoth` **(prompt-content)** | Sends `(true,true,false)`; asserts prompt contains `HR Onboarding`, `Onboarding workflow for new hires` | Both title and description present, no icon; conversation context reaches both prompts |
| `flags_titleAndIcon_generatesBoth` | Sends `(true,false,true)` | Title and icon present, no description |
| `flags_descriptionAndIcon_generatesBoth` | Sends `(false,true,true)` | Description and icon present, no title |
| `flags_allTrue_generatesAllThree` | Sends `(true,true,true)` | All three keys present |

### TopicContentGenerator branches

| Test | What it proves |
|---|---|
| `topicName_default_iconPromptUsesGeneratedTitle` | `^Topic\d+$` name + topicDescription → fallback path with one extra text call before image call |
| `topicName_default_iconWithoutTopicDescription_generatesContextThenTitle` | Default name + blank description → 2 text calls (description, then title) before icon |
| `topicName_custom_iconPromptIncludesTopicNameDirectly` | Custom name → no fallback, exactly 1 image call, 0 text calls |
| `topicDescription_present_isAppendedToTitleContext` **(prompt-content)** | Asserts prompt contains the topic description text and the `Topic Description` label → topicDescription is actually appended |
| `topicDescription_blank_isOmittedFromTitleContext` | Blank topicDescription is not appended |

### validateImageGenerationSupport branches

| Test | What it proves |
|---|---|
| `imageGenSupport_iconOnlyWithoutOpenAi_returnsConfigurationError` | Icon-only + no OpenAI → strict failure |
| `imageGenSupport_mixedWithoutOpenAi_iconDisabledRestStillGenerated` | Mixed flags + no OpenAI → icon silently disabled, title/description still generated |

### Conversation-context flattening

| Test | What it proves |
|---|---|
| `conversationContext_singleConversation_generatesOk` | Single-entry conversations list works |
| `conversationContext_multipleConversations_generatesOk` **(prompt-content)** | Asserts prompt contains all 3 conversation names (`LeadIntake`, `OrderProcessing`, `InvoiceFollowup`) → multi-entry list flattens correctly |

### Edge cases

| Test | What it proves |
|---|---|
| `edge_unicodeTopicName_generatesSuccessfully` | CJK + Spanish characters work end-to-end |
| `edge_emptyTopicName_generatesSuccessfully` | Empty topicName doesn't crash |
| `edge_veryLongConversationDescriptions_generatesSuccessfully` | Long inputs don't break the pipeline |
| `edge_extraOptionsKeys_areTolerated` | Unknown option keys are ignored |
| `edge_responseValueIsAlwaysAMap` | Response value is always a Map instance |
| `postProcessing_titleStripsNewlinesAndQuotes` | Generator strips `[\n'"]` from titles |
| `postProcessing_descriptionStripsNewlinesAndQuotes` | Generator strips `[\n'"]` from descriptions |

## EntryPointIntegrationTest (3 tests)

| Test | What it proves |
|---|---|
| `entryPoint_directInvocation_returnsSuccess` | Reflective invocation through the catalog method works end-to-end |
| `entryPoint_methodSignatureMatchesCatalogContract` | Method signature regression guard (return type, parameter count). Note: `@CatalogRequest` itself has CLASS retention so it isn't visible at runtime — the signature check is the meaningful regression net. |
| `entryPoint_returnsExtensionResponseInstance` | Response type and `getResult()` are non-null |

## PerformanceBaselineTest (3 tests, mock-only)

| Test | Threshold | What it proves |
|---|---|---|
| `performance_titleOnly_underThreshold` | 1.5 s | Single-aspect generation is fast |
| `performance_titleAndDescription_underThreshold` | 2.5 s | Two-aspect generation cost |
| `performance_allThree_underThreshold` | 3.5 s | Three-aspect (incl. icon mock) cost |

## InputValidationTest (8 tests, unit/)

| Test | What it proves |
|---|---|
| `validation_malformedContentGenerationTypeJson_failsWithSystemError` | Bad type-JSON → SYSTEM_ERROR |
| `validation_malformedConversationsJson_failsWithSystemError` | Bad conversations-JSON → SYSTEM_ERROR |
| `validation_malformedOptionsJson_failsWithSystemError` | Bad options-JSON → SYSTEM_ERROR |
| `validation_missingTopicNameKey_failsBecauseToStringNullPointer` | `getTitleTopic` NPEs on missing topicName |
| `validation_missingConversationsKey_failsWithSystemError` | Missing `conversations` array → SYSTEM_ERROR |
| `validation_emptyConversationsList_stillGeneratesTitleFromOptions` | Empty `conversations` list still produces a usable empty context; SUCCESS with title from options |
| `validation_missingTitleFlagKey_failsWithSystemError` | Missing `title` flag key → SYSTEM_ERROR |
| `validation_titleFlagAsString_failsWithSystemError` | `title` flag as `"true"` string → ClassCastException → SYSTEM_ERROR |

## LlmResponseHandlingTest (7 tests, unit/, mock-only)

| Test | What it proves |
|---|---|
| `textLlmThrowsRuntimeException_responseIsFailureWithSystemError` | Text LLM throws → SYSTEM_ERROR |
| `imageLlmThrowsRuntimeException_responseIsFailureWithSystemError` | DALL-E throws → SYSTEM_ERROR |
| `textLlmReturnsNull_failsWithSystemError` | Null description → NPE → SYSTEM_ERROR |
| `textLlmReturnsEmptyString_titleHandlesGracefully` | Empty title → SUCCESS, no crash |
| `textLlmReturnsLongString_isPropagatedAfterStripping` | 2 KB output flows through |
| `imageLlmReturnsBlankMediaId_isPropagated` | Blank media ID → SUCCESS, key present with empty value |
| `textLlmReturnsControlCharacters_arePropagated` | Tab/CR characters propagate (not stripped) |

## LlmProviderParityTest (5 methods × 2 providers = 10 runs)

| Method | Per-provider expansion | What it proves |
|---|---|---|
| `parity_titleOnly` | Claude, OpenAI | Title-only generation works on both |
| `parity_descriptionOnly` | Claude, OpenAI | Description-only generation works on both |
| `parity_titleAndDescription` | Claude, OpenAI | Two-aspect generation works on both |
| `parity_iconOnly` | Claude, OpenAI | Icon-only DALL-E path works regardless of text provider |
| `parity_allThree` | Claude, OpenAI | Full three-aspect generation works on both |

## FlakeCheckTest (3 methods × 3 reps = 9 runs)

| Method | What it proves |
|---|---|
| `flake_titleAndDescription` | Most common production path is stable |
| `flake_iconWithDefaultName` | Default-name fallback path (multiple LLM calls) is stable |
| `flake_allThree` | Full pipeline is stable |

## Summary

| Class | Tests |
|---|---|
| AgentContentTestSuite | 24 |
| EntryPointIntegrationTest | 3 |
| PerformanceBaselineTest | 3 |
| InputValidationTest | 8 |
| LlmResponseHandlingTest | 7 |
| LlmProviderParityTest (5 × 2) | 10 |
| FlakeCheckTest (3 × 3) | 9 |
| **Total** | **64** |
