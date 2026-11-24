# Generate Step Info

## Overview

The **Generate Step Info** catalog request generates descriptive, human-readable titles and descriptions for conversation steps based on the step's content, type, and context within the conversation. This request analyzes the step configuration and conversation definition to create meaningful titles and descriptions that clearly communicate the step's purpose.

This is useful when you have a step with all the logic defined but need a clear, professional title or description, or when you want to improve existing step metadata for better readability in the conversation graph view.

## Request Details

| Property | Value |
|----------|-------|
| **Catalog Request Name** | Generate Step Info |
| **Area** | Studio Generative AI |
| **Type** | CHANGE_SYSTEM |
| **Retry Support** | Yes |

## Input Parameters

| Parameter | Type | Required | Description | Example |
|-----------|------|----------|-------------|---------|
| **Conversation Definition** | Text (JSON) | Yes | Complete conversation definition containing all steps and variables | `{"conversationId": "...", "steps": [...]}` |
| **Step ID** | Text | Yes | The ID of the step for which to generate info | `"step_001"` |
| **Options** | Text (JSON) | Yes | Configuration options and settings | `{"temperature": 0.7, ...}` |
| **Type** | Checkboxes | Yes | What to generate: select one or both of "Title" and "Description" | `["Title", "Description"]` |
| **Path** | Text | Yes | Path context for step info generation (can be empty string) | `""` |

## Output Parameters

| Parameter | Type | Description | Example |
|-----------|------|-------------|---------|
| **Generated Step Title** | Text | Descriptive title for the conversation step (when "Title" is selected) | "Collect User Email Address" |
| **Generated Step Description** | Text | Descriptive summary of what the step does (when "Description" is selected) | "This step asks the user to provide their email address and validates the format" |
| **path** | Text | The path that was processed | `""` |

## Validation Rules

| Rule | Description | Error Type | Error Message |
|------|-------------|------------|---------------|
| **Primary LLM Required** | Primary LLM must be configured | INPUT_ERROR | "Primary LLM is not configured. Please configure Primary LLM and API Key in the StudioAI extension setup page." |
| **Conversation Definition Required** | Conversation Definition must be valid JSON | SYSTEM_ERROR | "conversationDefinition must not be null or empty" |
| **Step ID Required** | Step ID must be provided | SYSTEM_ERROR | "Step ID must not be null or empty" |
| **Options Required** | Options must be valid JSON | SYSTEM_ERROR | "options must not be null or empty" |
| **Type Required** | At least one type (Title or Description) must be selected | SYSTEM_ERROR | "Type must not be null or empty" |

## Error Handling

### INPUT_ERROR
**Cause**: Primary LLM not configured

**Resolution**:
- Ensure Primary LLM is configured with a valid API key in extension setup
- Test LLM connection in extension diagnostics

**Example Error**:
```json
{
  "result": "ERROR",
  "error": {
    "exceptionType": "INPUT_ERROR",
    "message": "Primary LLM is not configured. Please configure Primary LLM and API Key in the StudioAI extension setup page."
  }
}
```

### SYSTEM_ERROR
**Cause**: Invalid input parameters, LLM service failure, or unexpected error during generation

**Resolution**:
- Verify all input parameters are valid JSON
- Check LLM service connectivity
- Review extension logs for detailed error information
- Ensure the step ID exists in the conversation definition

## Usage Examples

### Example 1: Generate Both Title and Description

**Input**:
```json
{
  "Conversation Definition": "{\"conversationId\": \"conv_123\", \"steps\": [...]}",
  "Step ID": "step_001",
  "Options": "{}",
  "Type": ["Title", "Description"],
  "Path": ""
}
```

**Output**:
```json
{
  "result": "SUCCESS",
  "outputs": {
    "Generated Step Title": "Collect User Email Address",
    "Generated Step Description": "This step prompts the user to enter their email address and validates the format before proceeding.",
    "path": ""
  }
}
```

### Example 2: Generate Title Only

**Input**:
```json
{
  "Conversation Definition": "{\"conversationId\": \"conv_456\", \"variables\": [{\"name\": \"userCity\", \"type\": \"Text\"}]}",
  "Step ID": "step_002",
  "Options": "{}",
  "Type": ["Title"],
  "Path": ""
}
```

**Output**:
```json
{
  "result": "SUCCESS",
  "outputs": {
    "Generated Step Title": "Retrieve Current Weather Data",
    "path": ""
  }
}
```

### Example 3: Generate Description Only

**Input**:
```json
{
  "Conversation Definition": "{\"conversationId\": \"conv_789\", \"variables\": [{\"name\": \"orderNumber\", \"type\": \"Text\"}]}",
  "Step ID": "step_003",
  "Options": "{}",
  "Type": ["Description"],
  "Path": ""
}
```

**Output**:
```json
{
  "result": "SUCCESS",
  "outputs": {
    "Generated Step Description": "Displays a confirmation message to the user indicating that their order has been successfully placed, including the order number for reference.",
    "path": ""
  }
}
```

## Business Rules

1. **Selective Generation**: You can choose to generate only a title, only a description, or both by selecting the appropriate checkboxes in the Type parameter
2. **Step Type Specific**: Generation logic varies based on step type (AskForInformation, CallAPI, StatusInform, Decision, etc.)
3. **Context Aware**: Considers conversation definition and available variables when generating info
4. **Concise Titles**: Titles are typically 2-6 words, clearly describing the step's purpose
5. **Descriptive Summaries**: Descriptions provide a brief summary of what the step does and its purpose in the conversation flow
6. **Action-Oriented**: Titles typically start with action verbs (Collect, Retrieve, Confirm, Verify, etc.)
7. **LLM-Powered**: Uses the configured Primary LLM to generate contextually appropriate content

## Limitations

- **LLM Dependency**: Quality depends on the configured Primary LLM's capabilities
- **No Output Validation**: Generated titles and descriptions are not validated for length or format
- **Single Result**: Only one title/description is generated per request (no alternatives provided)
- **Synchronous Only**: No asynchronous version available

## Best Practices

1. **Provide Complete Context**: Include full conversation definition for better context-aware results
2. **Use Consistent Options**: Use the same Options settings across related steps for consistency
3. **Review Generated Content**: Always review and potentially refine generated titles and descriptions
4. **Generate Both Together**: When you need both title and description, select both checkboxes in a single request for consistency
5. **Validate Step ID**: Ensure the Step ID exists in the conversation definition before requesting

## Common Use Cases

1. **Step Creation**: Generate titles and descriptions for newly created steps
2. **Graph View Enhancement**: Add descriptions to steps for the conversation graph view
3. **Bulk Generation**: Generate info for multiple steps in a conversation
4. **Consistency**: Ensure consistent title and description style across all steps
5. **Documentation**: Generate step descriptions to document conversation flow

## Related Catalog Requests

- [Generate Step JSON](pages/GenerateStepJSON.md) - Generate complete step JSON (includes title generation)
- [Generate Step JSON Job](pages/GenerateStepJSONJob.md) - Asynchronous step generation
- [Generate Content for Conversation](pages/GenerateContentForConversation.md) - Generate conversation-level content

## Technical Implementation

### Service Class
- **Class**: `StudioGenerativeAIArea`
- **Method**: `generateStepInfo()`
- **Location**: `app.krista.extensions.ai.studio_ai.catalog.StudioGenerativeAIArea`

### Key Components
1. **StepInfoService**: Service that handles step info generation logic
2. **LLMService**: Handles communication with the Primary LLM
3. **ConversationContextExtractor**: Extracts context from conversation definition

### Processing Flow
1. Validate Primary LLM is configured
2. Parse Options JSON to extract settings
3. Locate step by Step ID in the Conversation Definition
4. Determine what to generate based on Type selections (Title, Description, or both)
5. Generate content using the Primary LLM
6. Return generated title and/or description

## Troubleshooting

### Issue: Generic or unclear titles generated

**Cause**: Insufficient context or vague step definition

**Resolution**:
- Provide more detailed conversation definition with clear variable names
- Ensure the step has complete configuration before generating info
- Try regenerating for a different result

### Issue: "Primary LLM is not configured" error

**Cause**: Primary LLM not configured

**Resolution**:
- Navigate to extension setup page
- Configure Primary LLM with a valid API key
- Test connection in diagnostics tab
- Retry generation

### Issue: Empty title or description returned

**Cause**: Step ID not found in conversation definition or step has minimal configuration

**Resolution**:
- Verify the Step ID exists in the conversation definition
- Ensure the step has sufficient configuration for meaningful title/description generation
- Check that the conversation definition JSON is well-formed

## See Also

- [Generate Step JSON](pages/GenerateStepJSON.md) - Generate complete step JSON with title
- [Generate Content for Conversation](pages/GenerateContentForConversation.md) - Generate conversation titles
- [Extension Configuration](pages/ExtensionConfiguration.md) - Configure Primary LLM
- [Home](../README.md) - Extension overview and documentation index
