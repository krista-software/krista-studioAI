# Generate Step JSON

## Overview

The **Generate Step JSON** catalog request transforms plain language descriptions into fully structured conversation step JSON. This is the core functionality of the Studio AI Extension, enabling developers to describe what they want a conversation step to do in natural language, and have the AI generate the complete step configuration including variables, logic, and structure.

This request uses the configured Text-Centric LLM to understand the intent of your description and generate appropriate step JSON based on the conversation context, step type, and available variables.

## Request Details

| Property | Value |
|----------|-------|
| **Catalog Request Name** | Generate Step JSON |
| **Area** | Studio Generative AI |
| **Type** | CHANGE_SYSTEM |
| **Retry Support** | Yes |

## Input Parameters

| Parameter | Type | Required | Description | Example |
|-----------|------|----------|-------------|---------|
| **Query** | Text | Yes | Plain language description of what the step should do | "Ask the user for their email address and validate it" |
| **Conversation Definition** | Text (JSON) | Yes | Complete conversation definition containing all steps and variables | `{"conversationId": "...", "steps": [...]}` |
| **Step JSON** | Text (JSON) | Yes | Initial step JSON template to be enhanced | `{"stepId": "...", "stepType": "..."}` |
| **Step Type** | Text | Yes | Type of conversation step to generate | "AskForInformation", "CallAPI", "StatusInform", etc. |
| **Options** | Text (JSON) | Yes | Configuration options including context variables and settings | `{"ContextVariable": "[...]", ...}` |
| **Previous Step ID** | Text | Yes | ID of the step that precedes this one in the conversation flow | "step_123" |

## Output Parameters

| Parameter | Type | Description | Example |
|-----------|------|-------------|---------|
| **Generated Step JSON** | Text (JSON) | Complete conversation step JSON with all fields populated | `{"stepId": "...", "title": "...", "stepType": "...", ...}` |

## Validation Rules

| Rule | Description | Error Type | Error Message |
|------|-------------|------------|---------------|
| **Text-Centric LLM Required** | Text-Centric LLM dependency must be configured | INPUT_ERROR | "Text-Centric LLM is not configured. Please add a Text-Centric LLM dependency in the extension setup page" |
| **Query Required** | Query parameter must not be null or empty | INPUT_ERROR | "Query must not be null or empty" |
| **Conversation Definition Required** | Conversation Definition must be valid JSON | INPUT_ERROR | "conversationDefinition must not be null or empty" |
| **Step JSON Required** | Step JSON must be valid JSON | INPUT_ERROR | "conversationStepJson must not be null or empty" |
| **Options Required** | Options must be valid JSON | INPUT_ERROR | "options must not be null or empty" |
| **Step Type Required** | Step Type must be specified | INPUT_ERROR | "stepType must not be null or empty" |
| **Valid Step Type** | Step Type must be supported | SYSTEM_ERROR | "Invalid step type: [stepType]" |

## Error Handling

### INPUT_ERROR
**Cause**: Missing or invalid input parameters, or Text-Centric LLM not configured

**Resolution**:
- Verify all required parameters are provided
- Ensure Text-Centric LLM dependency is configured in extension setup
- Validate JSON format for Conversation Definition, Step JSON, and Options parameters
- Check that Step Type is a valid conversation step type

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
**Cause**: LLM service failure, invalid step type, or unexpected error during generation

**Resolution**:
- Check LLM service connectivity and configuration
- Verify step type is supported
- Review logs for detailed error information
- Ensure conversation definition is well-formed

**Fallback Behavior**: On error, the original Step JSON is returned unchanged

**Example Error**:
```json
{
  "result": "SUCCESS",
  "outputs": {
    "Generated Step JSON": "{original step JSON returned}"
  }
}
```

## Usage Examples

### Example 1: Generate Ask For Information Step

**Input**:
```json
{
  "Query": "Ask the user for their email address",
  "Conversation Definition": "{\"conversationId\": \"conv_123\", \"steps\": [...]}",
  "Step JSON": "{\"stepId\": \"step_001\", \"stepType\": \"AskForInformation\"}",
  "Step Type": "AskForInformation",
  "Options": "{\"ContextVariable\": \"[]\"}",
  "Previous Step ID": "step_000"
}
```

**Output**:
```json
{
  "result": "SUCCESS",
  "outputs": {
    "Generated Step JSON": "{\"stepId\": \"step_001\", \"stepType\": \"AskForInformation\", \"title\": \"Collect Email Address\", \"variable\": \"userEmail\", \"variableType\": \"Email\", \"prompt\": \"Please provide your email address\", \"validation\": {\"required\": true, \"format\": \"email\"}}"
  }
}
```

### Example 2: Generate Call API Step

**Input**:
```json
{
  "Query": "Call the weather API to get current temperature for the user's city",
  "Conversation Definition": "{\"conversationId\": \"conv_456\", \"variables\": [{\"name\": \"userCity\", \"type\": \"Text\"}]}",
  "Step JSON": "{\"stepId\": \"step_002\", \"stepType\": \"CallAPI\"}",
  "Step Type": "CallAPI",
  "Options": "{\"ContextVariable\": \"[{\\\"name\\\": \\\"userCity\\\", \\\"type\\\": \\\"Text\\\"}]\"}",
  "Previous Step ID": "step_001"
}
```

**Output**:
```json
{
  "result": "SUCCESS",
  "outputs": {
    "Generated Step JSON": "{\"stepId\": \"step_002\", \"stepType\": \"CallAPI\", \"title\": \"Get Weather Data\", \"apiEndpoint\": \"https://api.weather.com/current\", \"method\": \"GET\", \"parameters\": {\"city\": \"{{userCity}}\"}, \"responseMapping\": {\"temperature\": \"currentTemp\"}}"
  }
}
```

### Example 3: Generate Status Inform Step

**Input**:
```json
{
  "Query": "Inform the user that their order has been successfully placed",
  "Conversation Definition": "{\"conversationId\": \"conv_789\", \"variables\": [{\"name\": \"orderNumber\", \"type\": \"Text\"}]}",
  "Step JSON": "{\"stepId\": \"step_003\", \"stepType\": \"StatusInform\"}",
  "Step Type": "StatusInform",
  "Options": "{\"ContextVariable\": \"[{\\\"name\\\": \\\"orderNumber\\\", \\\"type\\\": \\\"Text\\\"}]\"}",
  "Previous Step ID": "step_002"
}
```

**Output**:
```json
{
  "result": "SUCCESS",
  "outputs": {
    "Generated Step JSON": "{\"stepId\": \"step_003\", \"stepType\": \"StatusInform\", \"title\": \"Order Confirmation\", \"message\": \"Your order {{orderNumber}} has been successfully placed!\", \"icon\": \"success\"}"
  }
}
```

## Business Rules

1. **Bi-Directional Generation**: Step generation uses a two-phase approach (Analysis → Generation) with multi-turn conversation to validate requirements before producing final JSON
2. **Context Awareness**: The AI considers all variables and steps in the conversation definition to generate contextually appropriate step JSON
3. **Step Type Specific**: Generated JSON structure varies based on the step type (AskForInformation, CallAPI, StatusInform, etc.)
4. **Variable Extraction**: If ContextVariable is not provided in Options, the extension automatically extracts context from previous steps
5. **Title Generation**: If the generated step JSON doesn't include a title, the extension automatically generates one
6. **Synchronous Execution**: This request executes synchronously and may take several seconds for complex steps
7. **Fallback on Error**: If generation fails, the original Step JSON is returned to prevent data loss

## Limitations

- **Execution Time**: Complex step generation may take 10-30 seconds depending on LLM response time
- **LLM Dependency**: Quality of generated JSON depends on the configured Text-Centric LLM's capabilities
- **Step Type Support**: Only supports step types recognized by the PromptProviderFactory
- **No Validation**: Generated JSON is not validated against conversation schema before returning
- **Context Size**: Very large conversation definitions may exceed LLM context limits

## Best Practices

1. **Be Specific**: Provide clear, detailed descriptions in the Query parameter
2. **Include Context**: Ensure ContextVariable in Options includes all relevant variables
3. **Use Previous Step ID**: Correctly specify Previous Step ID to maintain conversation flow
4. **Validate Output**: Always validate generated JSON before using in production
5. **Use Async for Complex Steps**: For complex steps, consider using [Generate Step JSON Job](pages/GenerateStepJSONJob.md) instead
6. **Provide Examples**: Include examples in your query for better results (e.g., "Ask for email like john@example.com")
7. **Review and Refine**: Generated steps may need manual refinement for production use

## Common Use Cases

1. **Rapid Prototyping**: Quickly generate conversation steps during development
2. **Template Generation**: Create step templates that can be customized later
3. **Learning Tool**: Understand how different step types should be structured
4. **Bulk Step Creation**: Generate multiple steps with similar patterns
5. **Migration**: Convert legacy conversation flows to new formats

## Related Catalog Requests

- [Generate Step JSON Job](pages/GenerateStepJSONJob.md) - Asynchronous version for long-running operations
- [Get Job Result](pages/GetJobResult.md) - Retrieve results from asynchronous jobs
- [Generate Step Info](pages/GenerateStepInfo.md) - Generate titles and descriptions for existing steps
- [Solve A Problem](pages/SolveAProblem.md) - Generate outputs based on problem statements

## Technical Implementation

### Service Class
- **Class**: `StepJSONService`
- **Method**: `generateStepJSON()`
- **Location**: `app.krista.extensions.ai.step_builder.service.StepJSONService`

### Key Components
1. **ConversationContextExtractor**: Extracts context variables from conversation definition
2. **PromptProviderFactory**: Provides step-type-specific prompts for the LLM
3. **StepJSONBuilder**: Builds final step JSON from LLM response
4. **LLMService**: Handles communication with Text-Centric LLM

### Processing Flow
Step generation uses a bi-directional (two-phase) approach:

1. Parse input parameters (Conversation Definition, Options, Step JSON)
2. Extract or use provided context variables
3. Generate analysis prompt using step-type-specific PromptProvider
4. Send analysis prompt to Text-Centric LLM — the LLM validates requirements, identifies missing information, and may request system data (entity metadata, available requests)
5. Multi-turn conversation continues until all details are confirmed by the user
6. Analysis produces a validated summary with operation details
7. Generate step-type-specific generation prompt using the validated analysis summary
8. Send generation prompt to Text-Centric LLM via LLMService
9. Parse LLM response and build final step JSON using StepJSONBuilder
10. Generate title if missing
11. Return generated step JSON

## Troubleshooting

### Issue: Generated JSON is incomplete or incorrect

**Cause**: Query is too vague or LLM misunderstood the intent

**Resolution**:
- Make query more specific and detailed
- Include examples in the query
- Verify ContextVariable includes all necessary variables
- Try rephrasing the query
- Check LLM configuration and model capabilities

### Issue: Request returns original Step JSON unchanged

**Cause**: Error occurred during generation (check logs for details)

**Resolution**:
- Verify Text-Centric LLM is configured and accessible
- Check LLM service logs for errors
- Ensure conversation definition is valid JSON
- Verify step type is supported
- Test LLM connection in extension diagnostics

### Issue: Request takes too long to complete

**Cause**: LLM is slow to respond or query is complex

**Resolution**:
- Use [Generate Step JSON Job](pages/GenerateStepJSONJob.md) for asynchronous execution
- Simplify the query
- Check LLM service performance
- Consider using a faster LLM model

### Issue: "Invalid step type" error

**Cause**: Specified step type is not supported

**Resolution**:
- Verify step type matches supported types (AskForInformation, CallAPI, StatusInform, etc.)
- Check for typos in step type name
- Review conversation definition for valid step types
- Consult Krista documentation for supported step types

## See Also

- [Extension Configuration](pages/ExtensionConfiguration.md) - Configure Text-Centric LLM dependency
- [Generate Step JSON Job](pages/GenerateStepJSONJob.md) - Asynchronous step generation
- [Generate Step Info](pages/GenerateStepInfo.md) - Generate titles and descriptions for steps
- [Home](../README.md) - Extension overview and documentation index

