# Generate Step Info — Per-Test Reference

One row per runnable test. Counts include `@ParameterizedTest` / `@RepeatedTest` expansion.

Tests marked **(prompt-content)** also assert that the prompt sent to the mocked LLM contains specific step-derived data (form field labels, prediction types, etc.). These assertions catch prompt-builder regressions in mock mode and no-op in real mode.

## StepInfoTestSuite (47 tests)

### All 12 step types — happy path

| Test | What it does | What it proves |
|---|---|---|
| `stepType_systemTrigger_titleAndDescription` | Generates title + description for a Time-scheduled SystemTrigger | SystemTriggerTitleGenerator dispatch + LLM call |
| `stepType_systemTriggerEvent_titleAndDescription` | Same for an event-based trigger | scheduleType=SystemEvent path |
| `stepType_personMakeARequest_titleAndDescription` **(prompt-content)** | Form-based request from a person; asserts prompt contains `Name`, `Mobile Number` | PersonMakeARequestTitleGenerator + form fields reach LLM |
| `stepType_informAPerson_titleAndDescription` **(prompt-content)** | Inform-a-person; asserts prompt contains `Number of Passengers`, `Departure Date` | InformAPersonTitleGenerator + form fields reach LLM |
| `stepType_askAPersonWithRoles_titleAndDescription` **(prompt-content)** | Ask-a-person; asserts prompt contains `Departure City`, `Arrival City` | AskAPersonTitleGenerator + form fields reach LLM |
| `stepType_askAPersonWithPeopleVar_titleAndDescription` | Ask-a-person with people variables | AskAPersonTitleGenerator peopleVar branch |
| `stepType_askASystem_titleAndDescription` | Ask-a-system with extension request | AskASystemTitleGenerator + invoker name extraction |
| `stepType_responseReceived_titleAndDescription` | Standard response handling | ResponseReceivedTitleGenerator with responseOutputMapping |
| `stepType_responseReceivedWithGenericEntities_titleAndDescription` | Response with generic entity mapping | genericEntitiesMapping branch |
| `stepType_makeADecisionGeneric_titleAndDescription` | MakeADecision base case | MakeADecisionTitleGenerator dispatch |
| `stepType_makeADecisionWithCondition_titleAndDescription` | If/else condition variant | conditionType=IF_ELSE branch |
| `stepType_makeADecisionWithSwitchCase_titleAndDescription` | Switch case variant | conditionType=SWITCH_CASE branch |
| `stepType_makeADecisionWithDataPresent_titleAndDescription` | Data-presence variant | conditionType=DATA_PRESENT branch |
| `stepType_makeADecisionWithDecisionTable_titleAndDescription` | Decision table variant | conditionType=DECISION_TABLE branch |
| `stepType_repeatLoopCollection_titleAndDescription` **(prompt-content)** | Loop over a collection; asserts prompt contains `collection` | RepeatStepsInLoopTitleGenerator collection branch + loop type reaches LLM |
| `stepType_repeatLoopCondition_titleAndDescription` | Loop while condition | RepeatStepsInLoopTitleGenerator condition branch |
| `stepType_callAnotherConversation_titleIsDeterministic` | Call another conversation | CallAnotherConversationTitleGenerator deterministic title |
| `stepType_endOfConversationMain_titleIsDeterministic` | End-of-main path | EndOfConversationTitleGenerator main-branch title |
| `stepType_endOfConversationTerminate_titleIsDeterministic` | Terminate path | EndOfConversationTitleGenerator terminate variant |
| `stepType_manageInformation_titleAndDescription` **(prompt-content)** | Standard Manage Info; asserts prompt contains `Add` | ManageInformationTitleGenerator + operation type reaches LLM |
| `stepType_manageInformationMultipleOps_titleAndDescription` | Multiple field operations | ManageInformationTitleGenerator multi-op handling |
| `stepType_manageInformationWithAiAssist_titleAndDescription` | AI-assisted manage info | ManageInformationTitleGenerator AI-assist branch |
| `stepType_askKristaAiPickOne_titleAndDescription` **(prompt-content)** | Krista AI classification; asserts prompt contains `PICK_ONE`, `Sentiment Analysis` | AskKristaAiTitleGenerator + prediction type/name reach LLM |
| `stepType_askKristaAiNumber_titleAndDescription` | Krista AI regression | predictionType=NUMBER branch |
| `stepType_askKristaAiAnomaly_titleAndDescription` | Krista AI anomaly detection | predictionType=ANOMALY branch |
| `stepType_askKristaAiSolveAProblem_titleAndDescription` | Krista AI solve-a-problem | predictionType=SOLVE_A_PROBLEM with aiAssistField extraction |

### Type combinations

| Test | What it does | What it proves |
|---|---|---|
| `typeCombo_titleOnly_returnsTitleAndOmitsDescription` | Requests only `Title` | Description key is absent in response |
| `typeCombo_descriptionOnly_returnsDescriptionAndOmitsTitle` | Requests only `Description` | Title key is absent in response |
| `typeCombo_duplicateTypesAreDeduplicated` | Sends `[Title, Description, Title, Description]` | LinkedHashSet deduplication path |
| `typeCombo_caseInsensitive_lowercaseTitle` | Sends `[title, DESCRIPTION]` | equalsIgnoreCase matching in the for-loop |

### Path filter

| Test | What it does | What it proves |
|---|---|---|
| `pathFilter_validPath_descriptionFocusesOnPath` | Generates description for an existing path on a Decision step | Path key is propagated, generation proceeds |
| `pathFilter_invalidPath_returnsSuccessWithErrorInDescription` | Path that doesn't exist on the step | SUCCESS response with error embedded in `Generated Step Description` |
| `pathFilter_stepWithoutPathSupport_returnsSuccessWithError` | Path filter on a step type without paths | "doesn't support paths" error in description |
| `pathFilter_loopTaskPath_validatedAgainstTasks` | Path filter on a Loop step (uses tasks not paths) | branchingGroups.tasks check path |
| `pathFilter_emptyString_treatedAsNoFilter` | Empty path string | Path key is `""`, full-step description |
| `pathFilter_nullPath_treatedAsNoFilter` | Null path | Same as empty |
| `pathFilter_whitespacePath_treatedAsNoFilter` | Whitespace-only path | Trimmed to empty, treated as no filter |

### Invoker mapping

| Test | What it does | What it proves |
|---|---|---|
| `invokerMapping_injectedFromConversationDependency` | Conversation has a populated `conversationDependency.invokers` block | Mapping is parsed and merged into options.invoker |
| `invokerMapping_emptyInvokersBlock_handledGracefully` | Empty invokers map | No crash, generation completes |
| `invokerMapping_missingDependencyBlock_doesNotBreak` | No `conversationDependency` at all | Graceful skip, generation completes |

### Edge cases

| Test | What it does | What it proves |
|---|---|---|
| `edge_unicodeStepName_generatesSuccessfully` | Step name in CJK + Spanish | Multi-byte handling through the pipeline |
| `edge_emptyStepName_generatesSuccessfully` | Blank `stepName` option | BaseStepTitleGenerator.getTitle() default-empty fallback |
| `edge_emptyStepDescription_generatesSuccessfully` | Blank `stepDescription` option | BaseStepTitleGenerator.getDescription() default-empty fallback |
| `edge_optionsWithExtraKeys_areTolerated` | Options has workspaceName/timezone/roles | Unknown keys don't break parsing |
| `edge_responseValueIsAlwaysAMap` | Inspects response shape | response.getResponseValue() returns Map |

### Deterministic-title verifications (mock-only)

| Test | What it does | What it proves |
|---|---|---|
| `deterministic_callAnotherConversation_titleSkipsLlm` | Title-only request on CallAnotherConversation | Generator builds title from attribute; verify LLM never called |
| `deterministic_endOfConversation_titleSkipsLlm` | Title-only request on EndOfConversation | Generator builds title from branch list; verify LLM never called |

## EntryPointIntegrationTest (3 tests)

| Test | What it proves |
|---|---|
| `entryPoint_directInvocation_returnsSuccess` | Reflectively invokes the catalog method on the catalog area; wiring works end-to-end |
| `entryPoint_methodSignatureMatchesCatalogContract` | Method signature regression guard (return type, parameter count). Note: `@CatalogRequest` itself has CLASS retention so it isn't visible at runtime — the signature check is the meaningful regression net. |
| `entryPoint_returnsExtensionResponseInstance` | Return type is ExtensionResponse and Result is non-null |

## PerformanceBaselineTest (3 tests, mock-only)

| Test | Threshold | What it proves |
|---|---|---|
| `performance_smallStep_personMakeARequest_underThreshold` | 2 s | Simple form-based step generation cost |
| `performance_mediumStep_makeADecisionSwitchCase_underThreshold` | 3 s | Medium-complexity attribute extraction cost |
| `performance_largeStep_askKristaAiSolveAProblem_underThreshold` | 4 s | Heaviest attribute tree (SolveAProblem) cost |

## InputValidationTest (9 tests, unit/)

| Test | What it proves |
|---|---|
| `validation_unknownStepId_failsWithSystemError` | stepId not present in the steps array → SYSTEM_ERROR |
| `validation_malformedConversationDefinitionJson_failsWithSystemError` | Invalid conversation JSON → SYSTEM_ERROR |
| `validation_malformedOptionsJson_failsWithSystemError` | Invalid options JSON → SYSTEM_ERROR |
| `validation_emptyStepsArray_failsWithSystemError` | Empty steps[] → SYSTEM_ERROR |
| `validation_emptyTypeList_returnsOnlyPathKey` | `[]` types → response contains only the path key |
| `validation_unknownTypeValue_isIgnored` | Types like `"Banana"` → silently ignored |
| `validation_typeListMixedKnownAndUnknown_processesKnown` | `[Title, Banana]` → only Title generated |
| `validation_typeAsRawString_failsWithSystemError` | `type` parameter is a raw String (not a List) → ClassCastException → SYSTEM_ERROR |
| `validation_optionsAsEmptyJson_acceptedWithDefaults` | `{}` options → uses empty defaults, generation proceeds |

> A previous `validation_unknownStepType_failsWithSystemError` test was removed because the only path to test it triggers a production bug at `StudioGenerativeAIArea.java:231` where `Map.of(cause.getMessage())` NPEs when the original exception's message is null. That bug needs to be fixed in a separate PR before this test can be re-added.

## LlmResponseHandlingTest (7 tests, unit/, mock-only)

| Test | What it proves |
|---|---|
| `llmReturnsNull_titleIsNull_descriptionIsNull` | LLM null → SUCCESS response with null fields |
| `llmThrowsRuntimeException_responseIsFailureWithSystemError` | LLM throws → catalog returns SYSTEM_ERROR |
| `llmReturnsEmptyString_titleAndDescriptionAreEmpty` | Empty LLM output → empty fields, no crash |
| `llmReturnsLongString_isPropagatedAsIs` | 2 KB LLM output → propagated unchanged |
| `llmReturnsJsonMarkdown_isPropagatedToCaller` | LLM wraps in ```json blocks → catalog does not strip (LLMService does that elsewhere) |
| `llmThrowsIllegalStateException_responseIsFailureWithSystemError` | IllegalStateException variant → SYSTEM_ERROR |
| `llmReturnsControlCharacters_isPropagated` | Bell, tab, CR in title → propagated as-is |

## LlmProviderParityTest (5 methods × 2 providers = 10 runs)

| Method | Per-provider expansion | What it proves |
|---|---|---|
| `parity_personMakeARequest` | Claude, OpenAI | Form-based step generates correctly on both providers |
| `parity_makeADecisionSwitchCase` | Claude, OpenAI | Decision sub-type dispatch works on both |
| `parity_repeatLoopCollection` | Claude, OpenAI | Loop step generates correctly on both |
| `parity_askKristaAiPickOne` | Claude, OpenAI | AI-prediction step works on both |
| `parity_manageInformation` | Claude, OpenAI | Multi-op manage-info works on both |

## FlakeCheckTest (3 methods × 3 reps = 9 runs)

| Method | What it proves |
|---|---|
| `flake_informAPerson` | Form-with-roles step is stable across repetitions |
| `flake_makeADecisionSwitchCase` | Sub-type dispatch is stable |
| `flake_askKristaAiSolveAProblem` | Deeply nested attribute extraction is stable |

## Summary

| Class | Tests |
|---|---|
| StepInfoTestSuite | 47 |
| EntryPointIntegrationTest | 3 |
| PerformanceBaselineTest | 3 |
| InputValidationTest | 9 |
| LlmResponseHandlingTest | 7 |
| LlmProviderParityTest (5 × 2) | 10 |
| FlakeCheckTest (3 × 3) | 9 |
| **Total** | **88** |
