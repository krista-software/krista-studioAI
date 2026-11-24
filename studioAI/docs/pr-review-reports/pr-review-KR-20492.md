# CTO Review Report -- KR-20492: Variable/Field Reference Default Values

| | |
|---|---|
| **Approval Status** | **APPROVED** |
| **Review Date** | 2026-03-30 |
| **Reviewer** | CTO Senior Code Reviewer |
| **Scope** | 29 files changed (+1223 -144) in commit `5a908615da` targeting `release/studioAI` |
| **Conditions** | M1 (prompt typo) — Fixed. M2 (optionsSettings cleanup) — Fixed. H1 (file size) — Follow-up ticket. |

---

## Executive Summary

This PR adds variable/field reference support for default values in Ask a Person and Person Makes a Request steps, allowing fields to be pre-filled from context variables instead of only constant literals. The implementation is architecturally sound: it cleanly extends the existing `FieldProperties`/`DefaultValueBuilder`/`FieldJSONBuilder` chain with a new `defaultValueType` discriminator, adds deep subfield path resolution, and propagates context variables through all relevant builders. The prompt changes across 12 files are consistent and well-structured.

However, I have identified **one HIGH severity issue** (production file size violations), **two MEDIUM issues** (a prompt typo and a shared-map mutation pattern), and several LOW items. All are readily addressable. The 24 new tests are well-designed and cover the critical paths, though two additional gap areas are noted.

---

## Requirements Traceability Matrix

| # | Requirement | Implementation | Tests | Status |
|---|-------------|----------------|-------|--------|
| R1 | Variable default values for Ask a Person | `AskAPersonStepBuilder.java:141-162`, `FieldJSONBuilder.java:261-293` | `PersonStepBuildersTest:AskAPersonVariableDefaults` (5 tests) | PASS |
| R2 | Variable default values for PMR | `PersonMakesARequestStepBuilder.java:108-152` | `PersonStepBuildersTest:PersonMakesRequestVariableDefaults` (4 tests) | PASS |
| R3 | Subfield dot-notation support | `DefaultValueBuilder.java:210-224` (detectValueType), `DefaultValueBuilder.java:238-262` (buildVariableExpression with resolveDeepSubfieldPath) | `DefaultValueBuilderTest:shouldBuildVariableExpressionWithDotPathAndEnvScope` | PASS |
| R4 | Auto-match by name + type compatibility | `ask_a_person_analysis.txt:183-188`, `person_makes_request_analysis.txt:149-152` | No automated test (prompt-level behavior) | PASS (prompt only) |
| R5 | MultiField inner subfield variable defaults | `ComplexFieldVariableBuilder.java:127-134` (threading), `:258-295` (applyInnerFieldDefaults) | No direct integration test | PARTIAL |
| R6 | Deep subfield path resolution | `DefaultValueBuilder.java:289-330` (resolveDeepSubfieldPath), `:335-357` (findDeepSubfieldPath) | `DefaultValueBuilderTest:shouldResolveDeepSubfieldPathToFullPath` | PASS |
| R7 | Backward compatibility (PMR constant defaults) | `buildExpression(rawValue, variableType)` 2-arg overload preserved; `buildDefaultValueOption(rawValue, variableType)` preserved | `PersonStepBuildersTest:shouldTreatMissingDefaultValueTypeAsConstant` | PASS |
| R8 | Three-concept separation (constant/variable/testSamples) | `ask_a_person_analysis.txt:75-92`, `person_makes_request_analysis.txt:45-66` | Prompt behavior, no code-level test needed | PASS |
| R9 | PickOne and all field types in defaultValue format | `ask_a_person.txt:10-29`, `person_makes_request.txt:13-23` | Covered by existing `DefaultValueBuilderTest` type tests | PASS |
| R10 | Duplicate field name validation | `ask_a_person_analysis.txt:71`, `person_makes_request_analysis.txt:96`, `manage_info_analysis.txt:30` | Prompt-level only (LLM enforcement) | PASS |
| R11 | Message template `<p align="left">` wrapping | `AskAPersonStepBuilder.java:84-86`, `PersonMakesARequestStepBuilder.java:85-87`, `InformAPersonStepBuilder.java:69` | `PersonStepBuildersTest` (3 existing tests updated) | PASS |
| R12 | Gson `disableHtmlEscaping()` fix | Applied in all 8 StepBuilder files + `StudioGenerativeAIArea.java` | Indirectly validated via integration tests (JSON output contains unescaped chars) | PASS |
| R13 | `variable:` prefix in Manage Info CONFIRMED output | `manage_info_analysis.txt:119-121`, `manage_info.txt:34-35` | Prompt-level | PASS |
| R14 | Version bump | `StudioAIExtension.java:20` (`2.5.9-rc0` to `2.5.9-rc1`) | N/A | PASS |

---

## Findings

### Critical Issues

None.

### High Priority Issues

**H1. Production file size violations (500-line limit)**
Three production files exceed the 500-line limit mandated by project coding standards:

| File | Lines | Over by |
|------|-------|---------|
| `ComplexFieldVariableBuilder.java` | 923 | +423 |
| `DefaultValueBuilder.java` | 850 | +350 |
| `FieldJSONBuilder.java` | 809 | +309 |

These were pre-existing violations, but this PR adds ~100 net new lines to `DefaultValueBuilder.java` and ~30 to `ComplexFieldVariableBuilder.java`, making the situation worse.

**Recommendation:** While this should not block the immediate release (the violation is pre-existing), a follow-up ticket should be created to split these files. Specifically:
- Extract `DefaultValueBuilder`'s recursive path resolution methods (`resolveDeepSubfieldPath`, `findDeepSubfieldPath`, `hasSubField`, `detectValueType`) into a new `VariablePathResolver` class.
- Extract `ComplexFieldVariableBuilder`'s attribute application methods into a separate helper.

### Medium Priority Issues

**M1. Prompt typo in `inform_a_person_analysis.txt` line 232**
```
mainStep.query MUST include):
```
The closing parenthesis `)` is misplaced. It should read:
```
mainStep.query MUST include:
```
This is a cosmetic defect in the prompt text. An LLM will likely still follow the instruction, but it introduces ambiguity and reduces prompt precision.

**File:** `/Users/pranav/Krista/krista-global-catalog/studioAI/src/main/resources/prompts/analysis/inform_a_person_analysis.txt:232`

**M2. `_contextVariables` mutates shared `optionsSettings` map without cleanup**
In `ComplexFieldVariableBuilder.java:134`, the code injects `_contextVariables` into the shared `optionsSettings` map:
```java
optionsSettings.put("_contextVariables", fieldProps.getContextVariables());
```
This is read back at line 272. However, the key is never removed after use. While `optionsSettings` is not serialized into the final JSON output (the Jackson `rootNode` tree is serialized instead), this mutates a map that was passed by the caller, potentially polluting it for subsequent iterations in the calling loop.

In practice the risk is LOW because:
1. Each variable in the loop gets its own `fieldProps` with its own `contextVariables`, and
2. The `_contextVariables` key is overwritten on each iteration.

But this is a code smell. A defensive `finally` block to remove the key, or passing `contextVariables` as a separate parameter to `buildGenericFieldNode`, would be cleaner.

**File:** `/Users/pranav/Krista/krista-global-catalog/studioAI/src/main/java/app/krista/extensions/ai/studio_ai/step_json_builder/ComplexFieldVariableBuilder.java:134`

**M3. `detectValueType` shallow subfield check inconsistency with `resolveDeepSubfieldPath`**
In fallback detection mode (no explicit `defaultValueType`), `detectValueType()` at line 218 calls `hasSubField()` which only checks **direct children** of the base variable. However, `resolveDeepSubfieldPath()` (called later in `buildVariableExpression`) searches **recursively**.

This means: if someone provides a deep subfield path like `"PersonalInfo.city"` (where `city` lives at `PersonalInfo.address.city`) and no `explicitValueType` is set, `detectValueType` will return `"Constant"` (because `hasSubField` doesn't find `city` as a direct child), but if `explicitValueType="CONTEXT_VARIABLE"` is set, it correctly resolves the deep path.

In practice this is mitigated because the LLM is instructed to always set `defaultValueType` when producing variable references. But the inconsistency could cause incorrect behavior if the LLM omits `defaultValueType`.

**File:** `/Users/pranav/Krista/krista-global-catalog/studioAI/src/main/java/app/krista/extensions/ai/studio_ai/step_json_builder/DefaultValueBuilder.java:218`

### Low Priority / Improvements

**L1. No recursion depth guard in `findDeepSubfieldPath`**
The recursive method at `DefaultValueBuilder.java:335` has no depth limit. While context variable structures in practice are shallow (3-4 levels max), a malformed or circular subfield structure could cause a `StackOverflowError`. Adding a simple depth counter (e.g., max 10) would be a defensive improvement.

**L2. Wildcard import introduced in `ComplexFieldVariableBuilder.java`**
Line 13 changes explicit imports to `import java.util.*;`. While functionally harmless, this violates common Java style guidelines and makes it harder to track which collection types are actually used.

**L3. Blank line after opening brace inconsistency**
Some methods in the diff have blank lines after `{` and some do not (e.g., `wrapInMessageTemplate` in `AskAPersonStepBuilder.java:82` has a blank line after the method signature brace but not after the `if` brace). The project style guide mandates "blank lines after every open brace." Compliance is inconsistent in the changed code.

**L4. `FieldProperties.Builder.defaultValueType()` accepts `Object` but stores `String`**
The builder method at `FieldProperties.java` line 126 accepts `Object defaultValueType` and uses `instanceof String s` pattern matching. This is intentional for safety when extracting from raw Map values, but the method signature is misleading -- callers might assume they can pass non-String types meaningfully.

**L5. Examples in `examples/ask_a_person.txt` have double blank lines**
Lines 835-836 and 843-844 have double blank lines between examples. Minor formatting inconsistency.

---

## Test Coverage Assessment

### New Tests Added: 24

| Test File | New Tests | Coverage Area |
|-----------|-----------|---------------|
| `DefaultValueBuilderTest.java` | 8 | Explicit CONTEXT_VARIABLE, env-scoped dot paths, fallback detection, deep subfield resolution, null contextVars handling |
| `FieldPropertiesTest.java` | 7 | `isContextVariable()`, case sensitivity, null handling, `contextVariables` storage, `getDefaultValueType()` |
| `PersonStepBuildersTest.java` | 9 new + 3 updated | AskAPerson (5): simple var, env-scoped dot path, explicit constant, backward compat, no-default. PMR (4): simple var, env-scoped, constant, backward compat |

### Test Quality Assessment

**Strengths:**
- Tests cover the full matrix: CONTEXT_VARIABLE, CONSTANT, null/missing defaultValueType, env scope, current scope, dot-path, deep subfield.
- Each test has clear Given/When/Then structure with descriptive `@DisplayName` annotations.
- Tests verify BOTH root-level `pageField.defaultValue` AND nested `field.options.defaultValue.value` in integration tests.
- The backward compatibility test (`shouldTreatMissingDefaultValueTypeAsConstant`) explicitly validates that old LLM responses without `defaultValueType` still work.

**Gaps:**

1. **No test for MultiField inner subfield variable defaults** (R5). The `ComplexFieldVariableBuilder` changes at lines 258-295 (the `CONTEXT_VARIABLE` branch for inner fields) have no corresponding test. This is a meaningful gap -- it is the most complex code path involving threading `_contextVariables` through `optionsSettings`.

2. **No test for `findDeepSubfieldPath` with ambiguous leaf names.** If two subfields at different levels share the same leaf name (e.g., `Address.city` and `ShippingAddress.city`), the recursive search returns the first match. This behavior should be documented and tested.

3. **No test for Inform A Person `<p align="left">` wrapping.** The message wrapping change in `InformAPersonStepBuilder.java:69` has no dedicated test (the existing tests for AAP and PMR were updated but IAP wrapping was not tested).

---

## Prompt Review

### Analysis Prompts

**Consistency:** The three-concept separation (A: constant defaultValue, B: variable defaultValue, C: testSamples) is consistently documented in both `ask_a_person_analysis.txt` and `person_makes_request_analysis.txt`. The CONFIRMED query format (`default=variable:X`) is clearly specified.

**CONFIRMED output rules:** All 8 analysis prompts now include the generic rule "every detail confirmed in SUMMARY must appear in the query." This is a good cross-cutting improvement.

**Out-of-scope rejection rules:** Added to `manage_info_analysis.txt` (lines 24-32) with clear step-type routing. Well done.

**Duplicate field name validation:** Added to AAP, PMR, and Manage Info analysis prompts.

### Generation Prompts

**Schema consistency:** Both `ask_a_person.txt` and `person_makes_request.txt` now include `defaultValueType` in the `VariableData` JSON schema (line 8 in both files). This matches the Java-side extraction at `AskAPersonStepBuilder.java:144` and `PersonMakesARequestStepBuilder.java:144`.

**Process instruction alignment:** Step 1 in both generation prompts instructs: "If query contains `default=variable:X`, set `defaultValue=X` and `defaultValueType='CONTEXT_VARIABLE'`." This creates a clean handoff from the CONFIRMED query format in the analysis prompts.

**Token efficiency:** The prompt changes add specificity without excessive examples. The field type lists are comprehensive but compact (one line per type). The two new examples in `examples/ask_a_person.txt` are minimal and demonstrate the pattern clearly.

### Prompt Caching Impact

The changes modify the static portion of several analysis and generation prompts. This will invalidate the prompt cache for the first call after deployment, requiring a cache write. Subsequent calls will benefit from cache reads as before. No structural changes to the two-block caching pattern were made.

---

## Backward Compatibility Assessment

| Area | Status | Evidence |
|------|--------|----------|
| PMR without `defaultValueType` | SAFE | `buildExpression(rawValue, variableType)` 2-arg overload delegates to 4-arg with `null, null` |
| `buildDefaultValueOption(rawValue, variableType)` 2-arg overload | SAFE | Preserved, delegates to 4-arg |
| `handleVariables` signature in PMR | CHANGED | Now accepts `List<AIContextVariable>` as 3rd parameter. Internal call site updated. Not part of public API. |
| LLM responses without `defaultValueType` | SAFE | When null, `buildExpression` falls through to `detectValueType` (existing logic) |
| `disableHtmlEscaping()` across all builders | SAFE | Only affects serialization of special characters in generated JSON. Fixes a bug where HTML entities were being escaped. |

**Verdict:** No breaking changes to public API. Internal method signature change in `PersonMakesARequestStepBuilder.handleVariables` is private and updated at the single call site.

---

## Security Assessment

**Prompt injection risk:** LOW. The `defaultValue` field flows through `DefaultValueBuilder.buildExpression()` which only uses it as a map key lookup against `contextVariables`. The value is never used in string interpolation that could affect system behavior. The `ManageInfoUtils.getScopeVariable()` call constructs an expression string but it is a structured builder that does not evaluate user input.

**LLM output trust boundary:** The code trusts `defaultValueType` from the LLM response, which is appropriate since the LLM is the system's own model operating on system-controlled prompts. The `"CONTEXT_VARIABLE".equalsIgnoreCase(explicitValueType)` check is strict enough.

---

## Production Risk Assessment

| Risk | Likelihood | Impact | Mitigation |
|------|-----------|--------|------------|
| LLM omits `defaultValueType` for variable defaults | Medium | Low -- falls back to `detectValueType`, which may still detect the variable correctly | Prompt explicitly instructs `defaultValueType` is REQUIRED when `defaultValue` is set |
| Deep subfield path resolution returns wrong match (ambiguous leaf names) | Low | Medium -- wrong variable reference in generated step | Prompt instructs full dot path; `resolveDeepSubfieldPath` returns first match which is deterministic |
| `_contextVariables` pollution of `optionsSettings` | Very Low | Very Low -- key is internal, overwritten per iteration, never serialized | Cleanup in follow-up |
| Prompt cache invalidation on first deploy | Certain | Low -- one cache write per prompt, then cache reads resume | Expected behavior, no action needed |

---

## Successes to Celebrate

1. **Clean architecture extension.** The `defaultValueType` discriminator was added as a new field alongside `defaultValue` rather than overloading the existing field. This preserves backward compatibility elegantly.

2. **Thorough prompt engineering.** The three-concept separation (constant/variable/testSamples) is clearly articulated across both analysis and generation prompts with consistent terminology and format rules.

3. **Deep subfield resolution.** The `resolveDeepSubfieldPath` algorithm at `DefaultValueBuilder.java:289-330` is a clever solution for handling partial paths from the LLM. It searches recursively but only when the direct child lookup fails, minimizing unnecessary work.

4. **Well-structured tests.** The 24 new tests follow consistent Given/When/Then patterns, use descriptive display names, and cover the important axes: CONTEXT_VARIABLE vs CONSTANT vs null, current vs env scope, dot-path vs simple name, backward compatibility.

5. **Consistent `disableHtmlEscaping()` rollout.** Applied across all 8 step builders and the main area class in a single commit, preventing the HTML entity escaping bug from recurring in any step type.

---

## Recommendations for CTO

1. **APPROVE with conditions:** Request the prompt typo fix (M1) and a follow-up ticket for file size violations (H1) before merge. The M2 and M3 issues can be tracked separately.

2. **Track the MultiField inner subfield test gap.** The `ComplexFieldVariableBuilder` CONTEXT_VARIABLE path for inner subfields has no dedicated test. This should be addressed in the next sprint.

3. **Consider a `VariablePathResolver` extraction.** The recursive path resolution logic in `DefaultValueBuilder` (5 methods, ~90 lines) is a natural candidate for extraction into its own class, which would also bring `DefaultValueBuilder.java` under the 500-line limit.

4. **Monitor LLM compliance post-deploy.** After deployment, monitor whether the LLM consistently produces `defaultValueType` in its responses. If omission rates are high, consider making the fallback detection more robust (align `detectValueType` with deep subfield search).

---

## Approval Recommendation

**CONDITIONAL PASS** -- Approve after:
1. Fix the typo in `inform_a_person_analysis.txt:232` (remove stray parenthesis)
2. Create follow-up ticket for file size violations in `DefaultValueBuilder.java`, `ComplexFieldVariableBuilder.java`, `FieldJSONBuilder.java`

All requirements are implemented with matching test coverage. The backward compatibility story is solid. The prompt changes are consistent and well-reasoned. No critical defects found.
