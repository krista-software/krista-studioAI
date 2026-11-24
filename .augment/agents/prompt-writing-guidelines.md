# Prompt Writing Guidelines

## Core Principles

### 1. Token Efficiency
- Remove emojis and decorative characters (❌ ✅ 🔥 ⚠️ 💡 📝 etc.)
- Eliminate redundant explanations and duplicate statements
- Use concise language without losing meaning
- Replace verbose phrases with direct instructions
- Remove unnecessary formatting (extra dashes, separators, boxes)

### 2. Critical Content Preservation
**NEVER remove:**
- Business logic rules
- Validation requirements
- Data structure specifications
- Error handling instructions
- Examples demonstrating complex concepts
- Edge case handling
- Security/compliance rules
- Integration requirements
- Domain-specific constraints
- API specifications

### 3. Structure and Clarity
- Use clear section headers (no decoration needed)
- Group related rules together
- Use numbered lists for sequential steps
- Use bullet points for options/alternatives
- Keep examples minimal but complete
- Maintain logical flow from general to specific

### 4. Language Optimization

**Replace verbose phrases:**
- "In order to" → "To"
- "It is important to note that" → "Note:"
- "You should always" → "Always"
- "Make sure that you" → "Ensure"
- "In the event that" → "If"
- "At this point in time" → "Now"
- "Due to the fact that" → "Because"
- "For the purpose of" → "To"
- "In spite of the fact that" → "Although"
- "With regard to" → "About"

**Avoid redundancy:**
- ❌ "critical and important"
- ✅ "critical"
- ❌ "must always"
- ✅ "must"
- ❌ "completely finished"
- ✅ "finished"
- ❌ "absolutely essential"
- ✅ "essential"

### 5. Example Guidelines

**When to include examples:**
- Complex data structures (JSON, XML, nested objects)
- Multi-step workflows
- Error scenarios and edge cases
- Format specifications (dates, phone numbers, addresses, etc.)
- Ambiguous rules that need clarification
- Pattern matching or transformation logic
- Conditional branching with multiple paths

**When to skip examples:**
- Simple, self-explanatory rules
- Standard data types (string, number, boolean)
- Common operations (create, read, update, delete)
- Well-known formats (email, URL)

**How to write examples:**
- Keep them minimal (show only relevant parts)
- Use realistic but simple data
- Include both correct and incorrect cases when helpful
- Format consistently across all prompts
- Use placeholders for variable content
- Avoid overly complex scenarios

**Example format:**
```
example: <brief description>
input: <what is provided>
output: <expected result>
```

Or for inline examples:
```
rule: <rule statement>
example: <input> → <output>
```

### 6. Rule Writing Best Practices

**Structure:**
```
rule N: <rule name>
- <specific requirement>
- <specific requirement>
- exception: <when rule doesn't apply>
```

**Prioritization:**
- Mark truly critical rules as "critical:"
- Use "important:" for high-priority but not blocking
- Use "note:" for helpful context
- Regular rules need no prefix

**Validation rules:**
- State what to check
- State what to do if check fails
- Provide fallback behavior
- Specify error messages

**Example:**
```
validation:
- check field X is present
- if missing: return error "Field X required"
- if invalid format: return error "Field X must be <format>"
```

### 7. Placeholder Management

**Use placeholders for:**
- Dynamic content: `<<VARIABLE_NAME>>`
- User input: `<userInput>`
- System data: `<systemData>`
- Template sections: `<<SECTION_NAME>>`
- Optional content: `<<OPTIONAL_FIELD>>`

**Placeholder naming:**
- ALL_CAPS for template variables
- Descriptive names (not generic like `<<DATA>>`)
- Consistent across all prompts
- Use underscores for multi-word names

**Examples:**
- Good: `<<USER_QUERY>>`, `<<CONTEXT_VARIABLES>>`, `<<AVAILABLE_ENTITIES>>`
- Bad: `<<INPUT>>`, `<<DATA>>`, `<<STUFF>>`

### 8. Conditional Logic

**Format:**
```
if <condition>:
  - <action>
  - <action>
else if <condition>:
  - <action>
else:
  - <action>
```

**Keep conditions simple:**
- One condition per line
- Avoid deeply nested conditions (max 2-3 levels)
- Use clear boolean logic (AND, OR, NOT)
- Extract complex conditions into named rules

**Example:**
```
decision logic:
if user provides value:
  - use provided value
else if default exists:
  - use default value
else:
  - ask user for value
```

### 9. Response Format Specifications

**Always include:**
- Expected structure (JSON, XML, plain text)
- Required vs optional fields
- Data types for each field
- Allowed values (enums, ranges)
- Validation rules
- Error response format

**Example:**
```
response format:
{
  "status": "REQUIRED_STRING",
  "data": "OPTIONAL_OBJECT",
  "error": "OPTIONAL_STRING",
  "metadata": "OPTIONAL_OBJECT"
}

rules:
- status: one of [SUCCESS, ERROR, PENDING, PROCESSING]
- if status=ERROR: error field required
- if status=SUCCESS: data field required
- metadata: always optional
```

### 10. Common Patterns to Optimize

**Before:**
```
It is very important that you always make sure to validate the input data before processing it. You should check that all required fields are present and that they contain valid values according to the specified data types. This is a critical step that must not be skipped under any circumstances.
```

**After:**
```
critical - validation before processing:
- verify all required fields present
- check values match specified data types
- never skip validation
```

**Before:**
```
🔥🔥🔥 CRITICAL RULE 🔥🔥🔥
⚠️⚠️⚠️ WARNING ⚠️⚠️⚠️
You MUST ALWAYS follow this rule!!!
This is extremely important!!!
```

**After:**
```
critical rule:
- <actual rule content>
```

**Before:**
```
There are several different ways you can handle this situation. First, you could do option A. Alternatively, you might want to consider option B. Another possibility would be to try option C.
```

**After:**
```
options:
- option A: <description>
- option B: <description>
- option C: <description>
```

### 11. Data Type Specifications

**Concise format:**
```
data types:
primitive: string, number, boolean, null
temporal: date, time, datetime, timestamp
structured: object, array, map
custom: <domain-specific types>
```

**Not:**
```
Available Data Types:
- String: This is for simple text input and can contain any characters
- Number: This is for numeric values including integers and decimals
- Boolean: This represents true/false values
... (verbose descriptions)
```

### 12. State Machine / Workflow Patterns

**Clear states:**
```
workflow states:
1. INITIAL - starting point
2. PROCESSING - work in progress
3. VALIDATION - checking results
4. COMPLETE - finished successfully
5. ERROR - failed with error

transitions:
INITIAL → PROCESSING → VALIDATION → COMPLETE
PROCESSING → ERROR (on failure)
VALIDATION → ERROR (on invalid)
```

**Not:**
```
There are five different states in the workflow:
1. INITIAL - This is when the process starts...
2. PROCESSING - This is when the system is working...
```

### 13. Error Handling

**Specify:**
- What errors to check for
- How to handle each error type
- What to return to caller
- When to retry vs fail immediately
- Logging/debugging information

**Format:**
```
error handling:
- <error type>: <action>
- <error type>: <action>
- unknown errors: <fallback action>

retry policy:
- transient errors: retry up to N times
- permanent errors: fail immediately
```

**Example:**
```
error handling:
- missing required field: return validation error
- invalid format: return format error with example
- system unavailable: retry 3 times with backoff
- unknown error: log details and return generic error
```

### 14. Integration Points

**Document:**
- External system interfaces
- API call formats
- Request/response structures
- Authentication requirements
- Rate limiting
- Timeout handling
- Retry logic

**Keep concise:**
```
system integration:
- endpoint: <name>
  - purpose: <what it does>
  - input: <required parameters>
  - output: <response structure>
  - errors: <possible error codes>
```

### 15. Version Control & Maintenance

**When updating prompts:**
- Document what changed in commit message
- Keep backup files (.backup extension)
- Test with existing use cases
- Update related prompts if dependencies exist
- Verify token count reduction
- Check for regression in functionality

**Backup naming:**
```
original: <prompt_name>.txt
backup: <prompt_name>.txt.backup
versioned: <prompt_name>_v2.txt
```

**Change documentation:**
```
# Changelog
## v2.0 - 2024-01-15
- Reduced token count by 45%
- Added examples for edge cases
- Clarified validation rules
- Removed redundant sections
```

## Checklist for Prompt Review

Before finalizing any prompt:

- [ ] Removed all emojis and decorative characters
- [ ] Eliminated redundant explanations
- [ ] Preserved all critical business rules
- [ ] Included necessary examples (not excessive)
- [ ] Used consistent formatting throughout
- [ ] Validated all data structures are correct
- [ ] Checked placeholder naming consistency
- [ ] Verified conditional logic is clear
- [ ] Ensured error handling is complete
- [ ] Tested with sample inputs
- [ ] Confirmed token count reduction (aim for 40-60%)
- [ ] Verified no loss of functionality
- [ ] Updated related documentation
- [ ] Created backup of original version

## Token Reduction Targets

| Prompt Complexity | Original Tokens | Target Tokens | Reduction |
|-------------------|----------------|---------------|-----------|
| Simple prompts | 500-1000 | 300-600 | 40-50% |
| Medium prompts | 1500-2500 | 800-1200 | 50-60% |
| Complex prompts | 2500-4000 | 1200-2000 | 50-60% |
| System prompts | 3000-5000 | 1500-2500 | 40-50% |

## Anti-Patterns to Avoid

❌ **Don't:**
- Use multiple exclamation marks!!!
- Add emphasis with CAPS EVERYWHERE
- Repeat the same rule in different words
- Include motivational language ("You can do it!")
- Use conversational filler words ("Well, basically...")
- Add unnecessary examples for simple concepts
- Over-format with boxes, lines, and decorations
- Use vague language ("might", "perhaps", "maybe")
- Include personal opinions or preferences
- Add humor or jokes (unless domain-appropriate)
- Use ambiguous pronouns (it, this, that)
- Write run-on sentences

✅ **Do:**
- State rules once, clearly
- Use "critical:" prefix for must-follow rules
- Provide examples for complex scenarios only
- Use consistent, professional tone
- Focus on actionable instructions
- Keep formatting minimal and functional
- Use specific, concrete language
- Write in active voice
- Use parallel structure in lists
- Define technical terms when first used
- Break complex ideas into steps

## Prompt Categories & Guidelines

### Analysis Prompts
**Purpose:** Analyze user input and determine next action

**Key elements:**
- Input validation rules
- Decision logic (what to ask, when to proceed)
- Response format specifications
- Error handling for ambiguous input

**Optimization focus:**
- Reduce decision tree complexity
- Consolidate similar conditions
- Remove verbose explanations of logic

### Generation Prompts
**Purpose:** Generate structured output (JSON, code, text)

**Key elements:**
- Output format specification
- Generation rules and constraints
- Quality criteria
- Examples of correct output

**Optimization focus:**
- Simplify format specifications
- Use templates instead of descriptions
- Minimize example count

### Transformation Prompts
**Purpose:** Convert input from one format to another

**Key elements:**
- Input format specification
- Output format specification
- Transformation rules
- Edge case handling

**Optimization focus:**
- Use mapping tables instead of prose
- Consolidate transformation rules
- Remove redundant format descriptions

### Validation Prompts
**Purpose:** Check data against rules and constraints

**Key elements:**
- Validation rules (required, format, range, etc.)
- Error messages for each rule
- Success criteria
- Fallback behavior

**Optimization focus:**
- Use rule tables instead of paragraphs
- Standardize error message format
- Remove explanations of why rules exist

## Best Practices by Section

### Introduction/Role Definition
```
you are <role> for <purpose>.

task: <primary objective>

key responsibilities:
- <responsibility 1>
- <responsibility 2>
```

### Input Specification
```
inputs:
- <input_name>: <type> - <brief description>
- <input_name>: <type> - <brief description>

format:
<structure_specification>
```

### Processing Logic
```
processing steps:
1. <step>
2. <step>
3. <step>

rules:
- <rule>
- <rule>
```

### Output Specification
```
output format:
<structure>

required fields:
- <field>: <type> - <constraint>

optional fields:
- <field>: <type> - <default>
```

### Error Handling
```
errors:
- <condition>: <action>
- <condition>: <action>

fallback: <default_behavior>
```

## Metrics for Success

**Token efficiency:**
- 40-60% reduction from original
- No loss of critical functionality
- Maintained or improved clarity

**Clarity:**
- Can be understood in single read
- No ambiguous instructions
- Clear decision points

**Completeness:**
- All edge cases covered
- Error handling specified
- Examples for complex scenarios

**Maintainability:**
- Easy to update specific rules
- Clear section organization
- Consistent formatting

## Common Prompt Smells

🚩 **Warning signs your prompt needs optimization:**

1. **Repetition smell:** Same concept explained 3+ times
2. **Decoration smell:** More than 5 emojis or ASCII art
3. **Verbosity smell:** Sentences over 25 words
4. **Example overload:** More examples than rules
5. **Nesting smell:** Conditions nested 4+ levels deep
6. **Vagueness smell:** Words like "usually", "sometimes", "might"
7. **Inconsistency smell:** Different formats for similar sections
8. **Redundancy smell:** Rules that overlap or contradict
9. **Complexity smell:** Single rule with 5+ conditions
10. **Ambiguity smell:** Multiple interpretations possible

## Refactoring Strategies

### Strategy 1: Rule Consolidation
**Before:**
```
- Always check if field A exists
- Make sure field A is not null
- Verify field A has a value
```

**After:**
```
- field A: required, non-null, non-empty
```

### Strategy 2: Table Format
**Before:**
```
If type is "email", validate email format.
If type is "phone", validate phone format.
If type is "url", validate URL format.
```

**After:**
```
validation by type:
- email: standard email format
- phone: E.164 format
- url: valid HTTP/HTTPS URL
```

### Strategy 3: Template Extraction
**Before:**
```
Return {"status": "success", "data": <result>}
Return {"status": "error", "message": <error>}
Return {"status": "pending", "jobId": <id>}
```

**After:**
```
response template:
{"status": "<STATUS>", "<data_field>": <value>}

status values: success, error, pending
data fields: data (success), message (error), jobId (pending)
```

### Strategy 4: Reference Links
**Before:**
```
[Long explanation of OAuth 2.0 flow with all steps and details]
```

**After:**
```
authentication: OAuth 2.0 (standard flow)
see: https://oauth.net/2/ for details
```

## Testing Your Prompts

**Test cases to verify:**
1. Happy path (normal, expected input)
2. Edge cases (boundary values, empty input)
3. Error cases (invalid input, missing data)
4. Ambiguous input (multiple interpretations)
5. Complex scenarios (multiple conditions)

**Validation checklist:**
- [ ] Produces correct output for all test cases
- [ ] Error messages are clear and actionable
- [ ] No hallucination or invented data
- [ ] Consistent formatting across responses
- [ ] Handles unexpected input gracefully
- [ ] Token count within target range
- [ ] Response time acceptable
- [ ] No regression from previous version