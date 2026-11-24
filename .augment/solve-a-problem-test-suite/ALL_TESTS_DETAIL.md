# All 132 Tests — What Each One Does

> Every test in the suite, organized by file and category, with its purpose and what it proves.

---

## 1. SolveAProblemTestSuite.java — 79 tests

The main test suite. Every test calls `service.solve()` end-to-end.

### Category 1: Arithmetic & Math (7 tests)
Deterministic math — LLM must produce exact answers.

| # | Test | What it does | Proves |
|---|------|-------------|--------|
| 1 | `math_simpleAddition` | 40 + 40 | Must equal 80 |
| 2 | `math_ageCalculation` | Born 01-01-1990, as of 17-07-2025 | Must equal 35 |
| 3 | `math_compoundInterest` | P=1000, r=5%, n=3 | Total between 1157-1159 |
| 4 | `math_percentageCalculation` | 15% of 200 | Must equal 30 |
| 5 | `math_unitConversion` | 100°C → Fahrenheit | Must equal 212 |
| 6 | `math_countItems` | Count 4 fruits in a list | Must equal 4 |
| 7 | `math_averageCalculation` | Avg of [10,20,30,40,50] | Must equal 30 |

### Category 2: Text Processing (6 tests)
LLM processes natural language.

| # | Test | What it does | Proves |
|---|------|-------------|--------|
| 8 | `text_summarization` | Summarize 5-sentence article into 2 sentences | Summary is non-empty and shorter than input |
| 9 | `text_translation` | Translate Computer/Phone/Book to French | Returns 3 non-empty translations |
| 10 | `text_extraction` | Extract names from "John met Jane. Bob attended." | Contains John, Jane, Bob |
| 11 | `text_classification` | Classify tickets as Bug/Feature/Question | Each ticket has a category field |
| 12 | `text_generation` | Write product descriptions for Laptop and Novel | Each product has a non-empty description |
| 13 | `text_sentimentAnalysis` | Classify 3 reviews | Correct sentiments assigned |

### Category 3: Data Operations (7 tests)
List manipulation.

| # | Test | What it does | Proves |
|---|------|-------------|--------|
| 14 | `data_listMergeNumbers` | Merge [1,2,3]+[3,4,5] no duplicates | Result is exactly [1,2,3,4,5] |
| 15 | `data_listMergePersons` | Merge person lists by name | 3 unique people, John appears once |
| 16 | `data_filterBySalary` | Employees with salary > 50000 | Alice, Carol, Eve present; Bob, Dave NOT |
| 17 | `data_filterWithZeroMatches` | Filter where NO items match (salary > 200000) | Empty list returned, no crash |
| 18 | `data_sortByPrice` | Sort products ascending | Mouse(29) < KB(79) < Laptop(999) |
| 19 | `data_deduplicateEmails` | Remove duplicate "a@x.com" | 3 unique emails |
| 20 | `data_formatConversion` | Structured address → single line | Contains street, city, state, zip |

### Category 4: Type Handling (9 tests)
Every input/output type flows through correctly.

| # | Test | What it does | Proves |
|---|------|-------------|--------|
| 21 | `type_dateRoundtrip` | Epoch in → formatted for LLM → epoch out | Future date 28-32 days after start |
| 22 | `type_dateRangeOutput` | LLM returns date strings for DateRange | Both from/to converted to epochs, both in 1990 |
| 23 | `type_multiFieldInput` | MultiField {name, age, email} | Profile mentions name AND age (28) |
| 24 | `type_entityInput` | Entity with "fields" wrapper | LLM sees unwrapped data, mentions Acme and technology |
| 25 | `type_listOfDates` | List of 3 date epochs | All formatted as strings in prompt; summary mentions 1990 |
| 26 | `type_multipleOutputTypes` | Number + Text + Date | Only Date converted to epoch; values correct |
| 27 | `type_nestedMultiField` | Person with name+age+city | Greeting mentions BOTH name AND city |
| 28 | `type_tableInput` | Table of student scores | Alice (95) is top; Bob/Carol NOT the answer |
| 29 | `type_dateConversionPartialFailure_reducesConfidence` | 1 valid + 1 invalid Date output | Confidence < 100 when not all dates convert |

### Category 5: Script Execution (10 tests)
GraalVM JavaScript execution.

| # | Test | What it does | Proves |
|---|------|-------------|--------|
| 29 | `script_largeDatasetExtraction` | Script extracts name+email from 50 users | 50 items in result, first/last correct |
| 30 | `script_currencyNormalization` | Script removes $/£ via regex | Prices are numbers, no symbols |
| 31 | `script_fieldRenaming` | Script renames fullName→name | New fields present, old gone |
| 32 | `script_stringCleaning` | Script trims leading/trailing dashes | Result = "Engineering", "Sales", "HR" |
| 33 | `script_mixedScriptAndDirect` | One output=script, other=direct | Script executed AND direct value preserved |
| 34 | `script_twoScriptsBothExecute` | 2 different scripts | Both executed independently |
| 35 | `script_noScriptsInResponse` | All direct data, no scripts | Response passed through unchanged |
| 36 | `script_scriptReturnsNull` | Script returns null | System handles gracefully |
| 37 | `script_missingTransformFunction` | Script doesn't define transform() | Fallback triggered |
| 38 | `script_quotedPropertyNames` | Output has `{'Full Name': ...}` | Quoted keys preserved |

### Category 6: Error & Edge Cases (10 tests)
Error handling — mock only.

| # | Test | What it does | Proves |
|---|------|-------------|--------|
| 39 | `error_invalidJsonInput` | inputVariables = "not json" | FAILURE with SYSTEM_ERROR |
| 40 | `error_invalidJsonExpected` | expectedOutputs = "{broken" | FAILURE with SYSTEM_ERROR |
| 41 | `error_tokenLimitQuery` | 500K char query | FAILURE with INPUT_ERROR |
| 42 | `error_tokenLimitInput` | 500K char input value | FAILURE with INPUT_ERROR |
| 43 | `error_llmReturnsNull` | Mock LLM returns null | FAILURE with SYSTEM_ERROR |
| 44 | `error_llmReturnsNonJson` | Mock LLM returns plain text | FAILURE with SYSTEM_ERROR |
| 45 | `error_llmThrowsException` | Mock LLM throws | FAILURE with SYSTEM_ERROR |
| 46 | `error_scriptWithEval` | Script contains eval() | Blocked, fallback triggered |
| 47 | `error_scriptWithFetch` | Script contains fetch() | Blocked, fallback triggered |
| 48 | `error_scriptTimeout` (@Tag slow) | Script has while(true){} | 30s timeout, fallback |

### Category 7: Factual & Boolean (4 tests)
Single correct answer.

| # | Test | What it does | Proves |
|---|------|-------------|--------|
| 49 | `factual_skyColor` | What color is the sky? | Answer is "Blue" |
| 50 | `factual_primeCheck` | Is 7 a prime number? | Answer is "true" |
| 51 | `factual_randomNumber` | Generate random 1-100 | Result in [1, 100] |
| 52 | `factual_emailValidation` | Validate 4 emails | user@x.com valid, not-an-email invalid |

### Category 8: Real-World Workflows (4 tests)
Complex multi-step scenarios.

| # | Test | What it does | Proves |
|---|------|-------------|--------|
| 53 | `workflow_employeeToContactConversion` | Employees + customers → unified contacts | 3 contacts with name, email, type |
| 54 | `workflow_dataEnrichment` | Add greeting + age bracket | Each person has greeting and bracket |
| 55 | `workflow_bmiCalculation` | BMI = weight/(height/100)² | Alice BMI ~22.5 |
| 56 | `workflow_conditionalLogic` | Rush if amount > 1000 else Standard | 4 orders, each has valid priority |

### Category 9: Output Type Formats (8 tests)
Types mentioned in system prompt.

| # | Test | What it does | Proves |
|---|------|-------------|--------|
| 57 | `outputType_currency` | Calculate average of prices | Currency returned as number ~436.67 |
| 58 | `outputType_percentage` | 75 of 100 active users | Returned as 0.75 (decimal) or 75 (whole) |
| 59 | `outputType_rating` | Rate glowing review 1-5 | Returns 4 or 5 |
| 60 | `outputType_phone` | Extract phone from "+1 555-123-4567" | `{countryCode: 1, nationalNumber: ...}` |
| 61 | `outputType_address` | Parse address string | Structured {street, city, state, postalCode} |
| 62 | `outputType_location` | Eiffel Tower coordinates | lat ~48.86, lng ~2.29 |
| 63 | `outputType_pickOne` | Cow says... (pick from 5 options) | Answer is "Moo" |
| 64 | `outputType_pickList` | Select fruits from mixed list | Apple+Banana+Orange, NOT Chair/Desk |

### Category 10: Edge Cases (11 tests)
Boundary conditions.

| # | Test | What it does | Proves |
|---|------|-------------|--------|
| 65 | `edge_emptyListAsValue` | Input list = [] | Count returns 0, no crash |
| 66 | `edge_nullInsideList` | [null, "x", null] | No NullPointerException |
| 67 | `edge_specialCharactersInText` | Emoji, Unicode, quotes, newlines | Preserved through pipeline |
| 68 | `edge_numericZero` | Input value 0 | No division-by-zero; LLM says zero |
| 69 | `edge_negativeNumber` | abs(-100) | Returns 100 |
| 70 | `edge_veryLargeNumber` | 1 trillion / 2 | Returns ~500 billion |
| 71 | `edge_verySmallDecimal` | 0.0001 × 2 | Returns small positive number |
| 72 | `edge_veryLongSingleString` | 40K char input | First 14 chars extracted |
| 73 | `edge_duplicateVariableNames` | Two inputs named "x" | Doesn't crash |
| 74 | `edge_unicodeInVariableName` | Variable named 価格 | No encoding errors |
| 75 | `edge_messageTemplateTagsExcludedFromPrompt` | Query wrapped in `<messageTemplate>` tags | Tags do not appear in the LLM prompt |

### Category 11: Cost Tracking (2 tests)

| # | Test | What it does | Proves |
|---|------|-------------|--------|
| 76 | `costTracking_realLlmCallShouldRecordTokens` | Real-mode LLM call | Input tokens > 0 after the call |
| 77 | `costTracking_stateCleanupAfterCall` | No stale state after mock call | `getCurrentStepType()` is null/empty after |

### Category 12: Concurrency (2 tests) — mock only

| # | Test | What it does | Proves |
|---|------|-------------|--------|
| 77 | `concurrent_twoParallelSolveCalls_differentQueries` | 2 parallel calls with different queries | Both get correct distinct answers |
| 78 | `concurrent_multipleParallelSolveCalls_sameQuery` | 5 parallel calls with same query | All 5 succeed, no corruption |

### Category 13: Script Real-Mode (2 tests) — real only

| # | Test | What it does | Proves |
|---|------|-------------|--------|
| 79 | `scriptReal_largeDatasetExtraction` | Real LLM generates script for 50 users | Script executes (if GraalVM works) |
| 80 | `scriptReal_currencyNormalization` | Real LLM generates currency-cleanup script | Regex auto-converted, executes |

### Category 14: Golden-File Style (3 tests)

| # | Test | What it does | Proves |
|---|------|-------------|--------|
| 81 | `golden_translation_mustContainCorrectFrenchWords` | Translate Dog, House, Water | Contains "chien", "maison", "eau" |
| 82 | `golden_classification_specificInputsGetSpecificCategories` | Classify Apple/Dog/Car | Food, Animal, Vehicle respectively |
| 83 | `golden_extraction_mustExtractKnownEntities` | Extract facts about Marie Curie | Finds "Marie Curie", "Pierre", 1867, 1903 |

---

## 2. LlmProviderParityTest.java — 10 tests

5 scenarios × 2 providers (Claude + OpenAI).

| # | Test | What it does |
|---|------|-------------|
| 84 | `parity_mathAddition[Claude]` | 40+40=80 via Claude |
| 85 | `parity_mathAddition[OpenAI]` | 40+40=80 via OpenAI |
| 86 | `parity_compoundInterest[Claude]` | Interest calc via Claude |
| 87 | `parity_compoundInterest[OpenAI]` | Interest calc via OpenAI |
| 88 | `parity_listMerge[Claude]` | List merge via Claude |
| 89 | `parity_listMerge[OpenAI]` | List merge via OpenAI |
| 90 | `parity_dateRoundtrip[Claude]` | Date roundtrip via Claude |
| 91 | `parity_dateRoundtrip[OpenAI]` | Date roundtrip via OpenAI |
| 92 | `parity_sentimentAnalysis[Claude]` | Sentiment via Claude |
| 93 | `parity_sentimentAnalysis[OpenAI]` | Sentiment via OpenAI |

**Proves:** Both providers produce correct results for core scenarios.

---

## 3. FlakeCheckTest.java — 9 tests (3 tests × 3 repeats)

Detects LLM non-determinism by running key tests multiple times.

| # | Test | Runs | What it proves |
|---|------|------|----------------|
| 97-99 | `flake_sentimentAnalysis` | 3× | LLM consistently classifies "Amazing" as Positive, "Terrible" as Negative |
| 100-102 | `flake_simpleMath` | 3× | LLM consistently computes 40+40=80 |
| 103-105 | `flake_filtering` | 3× | LLM consistently returns correct 3 high earners |

**Proves:** LLM is reliable for these scenarios. If any iteration fails → investigate whether assertion is too strict or LLM is genuinely flaky.

---

## 4. PerformanceBaselineTest.java — 3 tests

Timing assertions to catch performance regressions.

| # | Test | What it does | Proves |
|---|------|-------------|--------|
| 106 | `performance_mockMode_simpleQueryUnderOneSecond` | Mock: simple query < 1s | No mock-mode slowdown |
| 107 | `performance_mockMode_largeInputUnderThreeSeconds` | Mock: 40K char input < 3s | Input processing doesn't explode |
| 108 | `performance_realMode_simpleQueryUnderFifteenSeconds` | Real: simple query < 15s | Real-mode latency is acceptable |

**Proves:** Code changes don't introduce 2x+ performance regressions.

---

## 5. CatalogLayerIntegrationTest.java — 2 tests

Tests the catalog request entry point directly (not via `service.solve()`).

| # | Test | What it does | Proves |
|---|------|-------------|--------|
| 109 | `catalogLayer_solveAProblemEntryPoint_returnsValidResponse` | Call `StudioGenerativeAIArea.solveAProblem()` directly with 40+40 | Catalog annotations, DI wiring, validateLLMConfiguration all work |
| 110 | `catalogLayer_invalidInput_returnsFailureResponse` | Call with malformed JSON | Catalog layer returns FAILURE (not exception) |

**Proves:** The `@CatalogRequest` entry point works — annotations, field declarations, exception handling are correct.

---

## 6. unit/InputValidationTest.java — 10 tests

Unit-level tests for input validation at the catalog request entry point.

| # | Test | What it does | Mode |
|---|------|-------------|------|
| 111 | `validQueryWithVariables` | Normal query with variable refs | Both |
| 112 | `emptyQuery` | Empty string query | Both |
| 113 | `nullQuery` | null query | Both |
| 114 | `queryWithMessageTemplateTags` | Query wrapped in `<messageTemplate>` | Both |
| 115 | `nullInputAndExpectedOutputs` | Both null | Both |
| 116 | `invalidJsonInputVariables` | "this is not json" | Mock only |
| 117 | `invalidJsonExpectedOutputs` | "{broken json" | Mock only |
| 118 | `tokenLimitExceeded_LargeQuery` | 500K char query | Mock only |
| 119 | `tokenLimitExceeded_LargeInputVariable` | 500K char input value | Mock only |
| 120 | `tokenLimitExceeded_LargeExpectedOutput` | 5000 expected outputs | Mock only |

**Proves:** Entry point handles every input edge case correctly without crashing.

---

## 7. unit/LlmResponseHandlingTest.java — 7 tests

All mock-only — force the LLM mock to return broken responses.

| # | Test | What it does | Proves |
|---|------|-------------|--------|
| 121 | `llmReturnsNull` | Mock returns null | FAILURE, no crash |
| 122 | `llmReturnsEmptyString` | Mock returns "" | FAILURE, no crash |
| 123 | `llmReturnsPlainText` | Mock returns "I can't help" | FAILURE (invalid JSON) |
| 124 | `llmReturnsValidJsonWithExtraWhitespace` | Valid JSON wrapped in whitespace | Parses correctly |
| 125 | `llmThrowsRuntimeException` | Mock throws exception | FAILURE with SYSTEM_ERROR |
| 126 | `llmResponseMissingOutputVariables` | JSON without outputVariables key | SUCCESS (valid JSON) |
| 127 | `llmResponseOutputVariablesNotArray` | outputVariables is a string | SUCCESS (script processor skips) |

**Proves:** Every possible bad LLM response is handled gracefully.

---

## 8. unit/ScriptFallbackAndSecurityTest.java — 7 tests

All mock-only — test script security and fallback mechanism.

| # | Test | What it does | Proves |
|---|------|-------------|--------|
| 128 | `fallback_OriginalFails_SimplerSucceeds` | 1st script errors, 2nd works | `fallbackUsed: SIMPLER_SCRIPT` |
| 129 | `fallback_BothFail` | Both scripts error | Response has error fields, no crash |
| 130 | `noFallbackNeeded_OriginalSucceeds` | Working script | No fallback fields in response |
| 131 | `blockedEvalPattern` | Script with eval() | Validation rejects, fallback triggered |
| 132 | `blockedFetchPattern` | Script with fetch() | Validation rejects, fallback triggered |
| 133 | `blockedRequirePattern` | Script with require() | Validation rejects, fallback triggered |
| 134 | `scriptExceedsSizeLimit` | Script > 100KB | Validation rejects, fallback triggered |

**Proves:** Script security validation works; fallback mechanism works.

---

## 9. unit/FileProcessingTest.java — 5 tests

All mock-only — test file/image handling.

| # | Test | What it does | Proves |
|---|------|-------------|--------|
| 135 | `validPngImage` | 10x10 PNG with valid metadata | Image API called, SUCCESS |
| 136 | `validJpegImage` | 10x10 JPEG with valid metadata | Image API called, SUCCESS |
| 137 | `unsupportedFileType` | .txt file | Text API called, image API not called |
| 138 | `missingMediaId` | PNG with null mediaId | File ignored with "Missing mediaId" reason |
| 139 | `maxImagesLimitExceeded` | 11 PNG files | First 10 accepted, 11th rejected |

**Proves:** File processing handles all supported and unsupported cases correctly.

---

## Summary

| Source | Tests |
|--------|-------|
| SolveAProblemTestSuite | 79 |
| LlmProviderParityTest | 10 (5 × 2 providers) |
| FlakeCheckTest | 9 (3 × 3 repeats) |
| PerformanceBaselineTest | 3 |
| CatalogLayerIntegrationTest | 2 |
| unit/InputValidationTest | 10 |
| unit/LlmResponseHandlingTest | 7 |
| unit/ScriptFallbackAndSecurityTest | 7 |
| unit/FileProcessingTest | 5 |
| **TOTAL** | **132** |

Run `gradle solveAProblemTest` → runs all 132 tests and prints a summary table.
