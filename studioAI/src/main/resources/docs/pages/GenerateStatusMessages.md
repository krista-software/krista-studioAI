# Generate Status Messages

## Overview

The **Generate Status Messages** catalog request generates contextual status messages for Status Inform steps using AI. This request creates multiple unique, user-friendly status messages based on an initial message template, step type, and optional context information.

This is particularly useful when you need to provide varied, engaging status messages to users during different stages of a process, making the user experience more dynamic and informative.

## Request Details

| Property | Value |
|----------|-------|
| **Catalog Request Name** | Generate Status Messages |
| **Area** | Studio Generative AI |
| **Type** | CHANGE_SYSTEM |
| **Retry Support** | Yes |

## Input Parameters

| Parameter | Type | Required | Description | Example |
|-----------|------|----------|-------------|---------|
| **Status Message** | Text | Yes | Base status message to generate variations from (can include placeholders) | "Processing your order [[orderNumber]]" |
| **Step Type** | Text | Yes | Type of step where message will be used | "Status Inform", "Processing", "Loading" |
| **Context** | Text (JSON) | Yes | Additional context information including existing messages to avoid duplicates | `{"conversationAbout": "Order Processing", "Existing Messages": "[\"Order received\"]"}` |
| **Total Count** | Number | Yes | Number of unique status messages to generate | 5, 10, 15 |

### Placeholder Support

Status messages can include **placeholders** in the format `[[variableName]]`:
- Placeholders are preserved exactly as-is in generated messages
- All placeholders from the original message must appear in generated messages
- Placeholders represent dynamic values that will be replaced at runtime
- Example: `"Processing [[itemCount]] items"` → Generated: `"Currently processing [[itemCount]] items"`

## Output Parameters

| Parameter | Type | Description | Example |
|-----------|------|-------------|---------|
| **Generated Data** | Text (JSON Array) | Array of generated status message strings | `["Processing your request", "Working on your order", "Handling your submission"]` |

## Validation Rules

| Rule | Description | Error Type | Error Message |
|------|-------------|------------|---------------|
| **Text-Centric LLM Required** | Text-Centric LLM dependency must be configured | INPUT_ERROR | "Required LLM dependency is missing. Please configure the Text-Centric LLM in the 'Studio AI' extension setup page and verify the connection in the Diagnostics tab" |
| **Status Message Required** | Status Message must not be null or empty | SYSTEM_ERROR | "Status Message is required" |
| **Step Type Required** | Step Type must not be null or empty | SYSTEM_ERROR | "Step Type is required" |
| **Context Required** | Context must be valid JSON | SYSTEM_ERROR | "Invalid Context format" |
| **Total Count Required** | Total Count must be a positive number | SYSTEM_ERROR | "Total Count must be greater than 0" |
| **LLM Service Required** | LLM service must be available | SYSTEM_ERROR | "LLM service is not available. Please ensure the Text-Centric LLM is configured correctly in the extension setup page" |

## Error Handling

### INPUT_ERROR
**Cause**: Text-Centric LLM not configured

**Resolution**:
- Navigate to extension setup page
- Configure Text-Centric LLM dependency
- Test connection in diagnostics tab
- Retry status message generation

**Example Error**:
```json
{
  "result": "ERROR",
  "error": {
    "exceptionType": "INPUT_ERROR",
    "message": "Required LLM dependency is missing. Please configure the Text-Centric LLM in the 'Studio AI' extension setup page and verify the connection in the Diagnostics tab"
  }
}
```

### SYSTEM_ERROR
**Cause**: LLM service failure, invalid parameters, JSON parsing error, or unexpected error during generation

**Resolution**:
- Verify all input parameters are provided and valid
- Check Context is valid JSON
- Check LLM service connectivity
- Review extension logs for detailed error information
- Ensure existing messages in context are valid JSON array

**Fallback Behavior**: On error, returns empty array `[]`

**Example Error**:
```json
{
  "result": "ERROR",
  "error": {
    "exceptionType": "SYSTEM_ERROR",
    "message": "LLM service is not available. Please ensure the Text-Centric LLM is configured correctly in the extension setup page"
  },
  "outputs": {
    "Generated Data": "[]"
  }
}
```

## Usage Examples

### Example 1: Generate Order Processing Messages

**Input**:
```json
{
  "Status Message": "Processing your order",
  "Step Type": "Status Inform",
  "Context": "{\"conversationAbout\": \"E-commerce Order Processing\", \"Existing Messages\": \"[]\"}",
  "Total Count": 3
}
```

**Output**:
```json
{
  "result": "SUCCESS",
  "outputs": {
    "Generated Data": "[\"Processing your order\", \"Working on your order details\", \"Preparing your order for shipment\"]"
  }
}
```

### Example 2: Generate Messages with Placeholders

**Input**:
```json
{
  "Status Message": "Processing [[itemCount]] items from order [[orderNumber]]",
  "Step Type": "Processing",
  "Context": "{\"conversationAbout\": \"Order Fulfillment\", \"Existing Messages\": \"[]\"}",
  "Total Count": 4
}
```

**Output**:
```json
{
  "result": "SUCCESS",
  "outputs": {
    "Generated Data": "[\"Processing [[itemCount]] items from order [[orderNumber]]\", \"Currently handling [[itemCount]] items from order [[orderNumber]]\", \"Working on [[itemCount]] items in order [[orderNumber]]\", \"Preparing [[itemCount]] items for order [[orderNumber]]\"]"
  }
}
```

### Example 3: Generate Messages Avoiding Duplicates

**Input**:
```json
{
  "Status Message": "Loading data",
  "Step Type": "Loading",
  "Context": "{\"conversationAbout\": \"Data Loading\", \"Existing Messages\": \"[\\\"Loading data\\\", \\\"Please wait while we load your data\\\"]\"}",
  "Total Count": 3
}
```

**Output**:
```json
{
  "result": "SUCCESS",
  "outputs": {
    "Generated Data": "[\"Retrieving your information\", \"Fetching data from server\", \"Gathering your data\"]"
  }
}
```

### Example 4: Generate Customer Support Messages

**Input**:
```json
{
  "Status Message": "Connecting you to support",
  "Step Type": "Status Inform",
  "Context": "{\"conversationAbout\": \"Customer Support\", \"tone\": \"friendly\", \"Existing Messages\": \"[]\"}",
  "Total Count": 5
}
```

**Output**:
```json
{
  "result": "SUCCESS",
  "outputs": {
    "Generated Data": "[\"Connecting you to support\", \"Finding an available support agent\", \"Getting you help right away\", \"Routing you to our support team\", \"Setting up your support session\"]"
  }
}
```

## Business Rules

1. **Unique Messages**: Generated messages must be unique (no duplicates within result set)
2. **Duplicate Avoidance**: Messages in "Existing Messages" context are used only to avoid duplicates, not as style reference
3. **Placeholder Preservation**: All placeholders `[[...]]` from original message must be preserved exactly
4. **No Placeholder Addition**: If original message has no placeholders, generated messages must not add any
5. **Concise and Friendly**: Messages should be concise, user-friendly, and appropriate for UI display
6. **Context-Aware**: AI considers step type and context to generate appropriate messages
7. **JSON Response**: LLM returns data in JSON format with "samples" key
8. **Empty on Error**: Returns empty array if generation fails or LLM response is invalid

## Limitations

- **LLM Dependency**: Quality and style of generated messages depend on Text-Centric LLM capabilities
- **Placeholder Constraints**: Cannot modify or add placeholders; they must match original message exactly
- **No Format Validation**: Generated messages are not validated for length or specific format requirements
- **Context Parsing**: Context must be valid JSON; invalid JSON will cause errors
- **Duplicate Detection**: Relies on LLM to avoid duplicates; occasional duplicates may occur
- **No Localization**: Messages are generated in the language of the input message

## Best Practices

1. **Provide Clear Base Message**: Use a clear, well-written status message as the base
2. **Include Rich Context**: Add relevant context information for better, more specific results
3. **Use Existing Messages**: Include previously generated messages in context to avoid duplicates
4. **Use Descriptive Step Types**: Clear step types help AI understand the context
5. **Preserve Placeholders**: Ensure placeholders are in correct format `[[variableName]]`
6. **Request Appropriate Count**: Request slightly more messages than needed to account for potential duplicates
7. **Validate Generated Messages**: Always review generated messages before using in production
8. **Test with Placeholders**: Verify placeholder preservation when using dynamic values

## Common Use Cases

1. **Status Inform Steps**: Generate varied status messages for long-running processes
2. **Loading Screens**: Create engaging loading messages for better user experience
3. **Progress Indicators**: Generate messages for different stages of a multi-step process
4. **User Notifications**: Create varied notification messages for similar events
5. **Error Recovery**: Generate friendly messages during retry or recovery operations
6. **Onboarding Flows**: Create welcoming messages for user onboarding steps

## Related Catalog Requests

- [Generate Test Data](pages/GenerateTestData.md) - Generate test data for text variables
- [Generate Test Samples For Fields](pages/GenerateTestSamplesForFields.md) - Generate test data for multiple fields
- [Generate Content for Conversation](pages/GenerateContentForConversation.md) - Generate conversation titles and descriptions

## Technical Implementation

### Service Class
- **Class**: `StudioGenerativeAIArea`
- **Method**: `generateStatusMessages()`
- **Location**: `app.krista.extensions.ai.step_builder.catalog.StudioGenerativeAIArea`

### Key Components
1. **StatusMessageGenerator**: Generates status messages using LLM
2. **LLMService**: Handles communication with Text-Centric LLM
3. **Prompt Builder**: Constructs prompts with placeholder instructions

### Processing Flow
1. Validate Text-Centric LLM is configured
2. Get LLMService instance
3. Create StatusMessageGenerator instance
4. Call StatusMessageGenerator.generate() with parameters
5. StatusMessageGenerator builds prompt using getPrompt()
   - Detects placeholders in status message
   - Adds placeholder preservation instructions if placeholders exist
   - Adds no-placeholder-addition instructions if no placeholders
   - Parses context JSON into map
   - Constructs base message with step type and count
   - Appends context entries (excluding "Existing Messages")
   - Appends existing messages for duplicate avoidance
6. Send prompt to LLM via LLMService.getAnswerFromLLM()
7. Parse LLM response JSON
8. Extract "samples" array from response
9. Return samples as JSON array string
10. On error, throw ConfigurationException or return empty list

### Prompt Structure
```
[Placeholder Instructions - conditional based on presence of [[...]] in message]

Generate [totalCount] new and unique status messages based on the message '[statusMessage]' 
to be used in a user interface during an '[stepType]' step.
The messages should be concise, friendly, and must not duplicate any existing messages listed below.

**Note:** Use the existing messages ONLY to avoid duplicates. Do NOT use them as a reference 
for style, content, or variables.

The response must be a single JSON object formatted as follows: 
{ "samples": [list of unique strings] }. 
Do not include additional text, explanations, headings, or metadata.

[Context key1]: [Context value1]
[Context key2]: [Context value2]
...

Existing messages to avoid duplicating:
- [existing message 1]
- [existing message 2]
...
```

### Placeholder Instructions

**With Placeholders**:
```
**IMPORTANT – PRESERVE AND INCLUDE PLACEHOLDERS**
1. **Do NOT** modify, rename, remove, or fill in any placeholder tokens (e.g., `[[variable]]`).
   - A placeholder is the entire substring from `[[` to `]]`, including spaces.
   - Treat each `[[…]]` as an unbreakable unit.
2. **You MUST include every placeholder** from the original `statusMessage` in each generated message.
   - Samples missing any original `[[…]]` tokens will be rejected.
3. You may add new text _around_ the placeholders, but do not change the text inside them.
```

**Without Placeholders**:
```
**IMPORTANT – NO PLACEHOLDERS PRESENT**
1. The original `statusMessage` has no placeholders (no `[[ ]]`).
2. **Do NOT** add any placeholders (e.g., `[[variable]]`) to the generated messages.
3. Generate messages similar in style and tone to the `statusMessage`, but unique in content.
```

## Troubleshooting

### Issue: Empty array returned

**Cause**: LLM failed to generate messages or response format was invalid

**Resolution**:
- Check LLM service connectivity
- Verify Context is valid JSON
- Review extension logs for LLM errors
- Ensure status message and step type are meaningful
- Try with simpler context or different step type

### Issue: "LLM service is not available" error

**Cause**: LLM service is null or not properly initialized

**Resolution**:
- Navigate to extension setup page and verify Text-Centric LLM is configured
- Test the LLM connection in the Diagnostics tab
- Check that your LLM credentials are valid and not expired
- Verify network connectivity to the LLM service
- Review extension logs for initialization errors

### Issue: Generated messages contain duplicates

**Cause**: LLM occasionally generates duplicates despite instructions

**Resolution**:
- Include existing messages in context to avoid duplicates
- Request more messages than needed and filter duplicates in application
- Regenerate with different context
- Use more specific status message and step type

### Issue: Placeholders are modified or missing

**Cause**: LLM did not follow placeholder preservation instructions

**Resolution**:
- Verify placeholders are in correct format `[[variableName]]`
- Ensure no spaces between brackets and variable name
- Regenerate messages
- Review generated messages and filter out invalid ones

### Issue: "Failed to parse LLM response" error

**Cause**: LLM response is not valid JSON or missing "samples" field

**Resolution**:
- Check LLM service connectivity
- Review extension logs for raw LLM response
- Verify LLM is configured correctly
- Try regenerating with simpler inputs

## See Also

- [Generate Test Data](pages/GenerateTestData.md) - Generate test data for text variables
- [Generate Test Samples For Fields](pages/GenerateTestSamplesForFields.md) - Generate test data for multiple fields
- [Extension Configuration](pages/ExtensionConfiguration.md) - Configure Text-Centric LLM
- [Home](../README.md) - Extension overview and documentation index

