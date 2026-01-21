# Generate Step Title

## Overview

The **Generate Step Title** catalog request generates descriptive, human-readable titles for conversation steps based on the step's content, type, and context within the conversation. This request analyzes the step JSON and conversation definition to create meaningful titles that clearly communicate the step's purpose.

This is useful when you have a step with all the logic defined but need a clear, professional title, or when you want to improve existing step titles for better readability.

## Request Details

| Property | Value |
|----------|-------|
| **Catalog Request Name** | Generate Step Title |
| **Area** | Studio Generative AI |
| **Type** | CHANGE_SYSTEM |
| **Retry Support** | Yes |

## Input Parameters

| Parameter | Type | Required | Description | Example |
|-----------|------|----------|-------------|---------|
| **Conversation Definition** | Text (JSON) | Yes | Complete conversation definition containing all steps and variables | `{"conversationId": "...", "steps": [...]}` |
| **Step JSON** | Text (JSON) | Yes | The conversation step for which to generate a title | `{"stepId": "...", "stepType": "AskForInformation", ...}` |
| **Options** | Text (JSON) | Yes | Configuration options and settings | `{"temperature": 0.7, ...}` |

## Output Parameters

| Parameter | Type | Description | Example |
|-----------|------|-------------|---------|
| **Generated Step Title** | Text | Descriptive title for the conversation step | "Collect User Email Address" |

## Validation Rules

| Rule | Description | Error Type | Error Message |
|------|-------------|------------|---------------|
| **Text-Centric LLM Required** | Text-Centric LLM dependency must be configured | INPUT_ERROR | "Text-Centric LLM is not configured. Please add a Text-Centric LLM dependency in the extension setup page" |
| **Conversation Definition Required** | Conversation Definition must be valid JSON | SYSTEM_ERROR | "conversationDefinition must not be null or empty" |
| **Step JSON Required** | Step JSON must be valid JSON | SYSTEM_ERROR | "conversationStepJson must not be null or empty" |
| **Options Required** | Options must be valid JSON | SYSTEM_ERROR | "options must not be null or empty" |
| **Valid Step Type** | Step must have a recognized step type | SYSTEM_ERROR | "Invalid step type or step structure" |

## Error Handling

### INPUT_ERROR
**Cause**: Text-Centric LLM not configured

**Resolution**:
- Ensure Text-Centric LLM dependency is configured in extension setup
- Test LLM connection in extension diagnostics

**Example Error**:
```json
{
  "result": "ERROR",
  "error": {
    "exceptionType": "INPUT_ERROR",
    "message": "Text-Centric LLM is not configured. Please add a Text-Centric LLM dependency in the extension setup page"
  }
}
```

### SYSTEM_ERROR
**Cause**: Invalid input parameters, LLM service failure, or unexpected error during title generation

**Resolution**:
- Verify all input parameters are valid JSON
- Check LLM service connectivity
- Review extension logs for detailed error information
- Ensure step JSON has valid structure with stepType field

**Example Error**:
```json
{
  "result": "ERROR",
  "error": {
    "exceptionType": "SYSTEM_ERROR",
    "message": "Error generating Step Title: [detailed error message]"
  }
}
```

## Usage Examples

### Example 1: Generate Title for Ask For Information Step

**Input**:
```json
{
  "Conversation Definition": "{\"conversationId\": \"conv_123\", \"steps\": [...]}",
  "Step JSON": "{\"stepId\": \"step_001\", \"stepType\": \"AskForInformation\", \"variable\": \"userEmail\", \"variableType\": \"Email\", \"prompt\": \"Please provide your email address\"}",
  "Options": "{\"temperature\": 0.7}"
}
```

**Output**:
```json
{
  "result": "SUCCESS",
  "outputs": {
    "Generated Step Title": "Collect User Email Address"
  }
}
```

### Example 2: Generate Title for Call API Step

**Input**:
```json
{
  "Conversation Definition": "{\"conversationId\": \"conv_456\", \"variables\": [{\"name\": \"userCity\", \"type\": \"Text\"}]}",
  "Step JSON": "{\"stepId\": \"step_002\", \"stepType\": \"CallAPI\", \"apiEndpoint\": \"https://api.weather.com/current\", \"method\": \"GET\", \"parameters\": {\"city\": \"{{userCity}}\"}}",
  "Options": "{}"
}
```

**Output**:
```json
{
  "result": "SUCCESS",
  "outputs": {
    "Generated Step Title": "Retrieve Current Weather Data"
  }
}
```

### Example 3: Generate Title for Status Inform Step

**Input**:
```json
{
  "Conversation Definition": "{\"conversationId\": \"conv_789\", \"variables\": [{\"name\": \"orderNumber\", \"type\": \"Text\"}]}",
  "Step JSON": "{\"stepId\": \"step_003\", \"stepType\": \"StatusInform\", \"message\": \"Your order {{orderNumber}} has been successfully placed!\"}",
  "Options": "{\"temperature\": 0.5}"
}
```

**Output**:
```json
{
  "result": "SUCCESS",
  "outputs": {
    "Generated Step Title": "Confirm Order Placement"
  }
}
```

### Example 4: Generate Title for Decision Step

**Input**:
```json
{
  "Conversation Definition": "{\"conversationId\": \"conv_101\", \"variables\": [{\"name\": \"userAge\", \"type\": \"Number\"}]}",
  "Step JSON": "{\"stepId\": \"step_004\", \"stepType\": \"Decision\", \"condition\": \"{{userAge}} >= 18\", \"trueBranch\": \"step_005\", \"falseBranch\": \"step_006\"}",
  "Options": "{}"
}
```

**Output**:
```json
{
  "result": "SUCCESS",
  "outputs": {
    "Generated Step Title": "Verify User Age Eligibility"
  }
}
```

## Business Rules

1. **Step Type Specific**: Title generation logic varies based on step type (AskForInformation, CallAPI, StatusInform, Decision, etc.)
2. **Context Aware**: Considers conversation definition and available variables when generating titles
3. **Concise and Descriptive**: Titles are typically 2-6 words, clearly describing the step's purpose
4. **Professional Tone**: Titles use professional language suitable for business applications
5. **Action-Oriented**: Titles typically start with action verbs (Collect, Retrieve, Confirm, Verify, etc.)
6. **LLM-Powered**: Uses Text-Centric LLM to generate contextually appropriate titles

## Limitations

- **LLM Dependency**: Quality of titles depends on the configured Text-Centric LLM's capabilities
- **No Title Validation**: Generated titles are not validated for length or format
- **Single Title**: Only one title is generated per request (no alternatives provided)
- **No Customization**: Cannot specify title style, length, or tone preferences
- **Synchronous Only**: No asynchronous version available

## Best Practices

1. **Provide Complete Context**: Include full conversation definition for better context-aware titles
2. **Use Consistent Options**: Use the same Options settings across related steps for consistency
3. **Review Generated Titles**: Always review and potentially refine generated titles
4. **Batch Generation**: Generate titles for multiple steps in sequence for consistency
5. **Temperature Setting**: Use lower temperature (0.3-0.5) for more consistent, predictable titles
6. **Validate Step JSON**: Ensure step JSON is well-formed before requesting title generation

## Common Use Cases

1. **Step Creation**: Generate titles for newly created steps
2. **Title Improvement**: Replace generic or unclear titles with AI-generated ones
3. **Bulk Title Generation**: Generate titles for multiple steps in a conversation
4. **Consistency**: Ensure consistent title style across all steps in a conversation
5. **Localization Preparation**: Generate base titles that can be translated to other languages

## Related Catalog Requests

- [Generate Step JSON](pages/GenerateStepJSON.md) - Generate complete step JSON (includes title generation)
- [Generate Step JSON Job](pages/GenerateStepJSONJob.md) - Asynchronous step generation
- [Generate Content for Conversation](pages/GenerateContentForConversation.md) - Generate conversation-level content

## Technical Implementation

### Service Class
- **Class**: `StudioGenerativeAIArea`
- **Method**: `generateStepTitle()`
- **Location**: `app.krista.extensions.ai.step_builder.catalog.StudioGenerativeAIArea`

### Key Components
1. **StepTitleGeneratorFactory**: Creates step-type-specific title generators
2. **BaseStepTitleGenerator**: Abstract base class for title generation
3. **Step-Specific Generators**: Specialized generators for each step type
4. **LLMService**: Handles communication with Text-Centric LLM

### Processing Flow
1. Validate Text-Centric LLM is configured
2. Parse Options JSON to extract settings
3. Parse Step JSON to extract step details
4. Parse Conversation Definition to extract context
5. Get LLMService instance
6. Use StepTitleGeneratorFactory to create appropriate title generator based on step type
7. Call generateStepTitle() on the generator
8. Return generated title

### Supported Step Types
- AskForInformation
- CallAPI
- StatusInform
- Decision
- Loop
- SubConversation
- And more (see StepTitleGeneratorFactory for complete list)

## Troubleshooting

### Issue: Generic or unclear titles generated

**Cause**: Insufficient context or vague step definition

**Resolution**:
- Provide more detailed step JSON with clear variable names and descriptions
- Include complete conversation definition with all context
- Use lower temperature setting for more predictable results
- Try regenerating with different Options settings

### Issue: "Text-Centric LLM is not configured" error

**Cause**: Text-Centric LLM dependency not configured

**Resolution**:
- Navigate to extension setup page
- Configure Text-Centric LLM dependency
- Test connection in diagnostics tab
- Retry title generation

### Issue: Titles are too long or too short

**Cause**: LLM generated title doesn't match expected length

**Resolution**:
- Regenerate title (may get different result)
- Manually adjust generated title
- Consider using different LLM model with better instruction following
- Provide feedback to improve future generations

### Issue: "Invalid step type or step structure" error

**Cause**: Step JSON is malformed or missing required fields

**Resolution**:
- Verify step JSON is valid JSON
- Ensure step JSON includes "stepType" field
- Check that stepType value is recognized
- Review step JSON structure against Krista step schema

## See Also

- [Generate Step JSON](pages/GenerateStepJSON.md) - Generate complete step JSON with title
- [Generate Content for Conversation](pages/GenerateContentForConversation.md) - Generate conversation titles
- [Extension Configuration](pages/ExtensionConfiguration.md) - Configure Text-Centric LLM
- [Home](../README.md) - Extension overview and documentation index

