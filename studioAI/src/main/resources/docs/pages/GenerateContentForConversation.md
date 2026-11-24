# Generate Content for Conversation

## Overview

The **Generate Content for Conversation** catalog request uses generative AI to automatically create professional titles, descriptions, and icons for individual conversations. This request can generate all three content types together or any combination individually, helping you quickly create polished, consistent conversation metadata.

The request leverages the configured Text-Centric LLM for title and description generation, and optionally uses the Multi-Media LLM for icon generation if image generation is requested and supported.

## Request Details

| Property | Value |
|----------|-------|
| **Catalog Request Name** | Generate Content for Conversation |
| **Area** | Studio Generative AI |
| **Type** | CHANGE_SYSTEM |
| **Retry Support** | Yes |

## Input Parameters

| Parameter | Type | Required | Description | Example |
|-----------|------|----------|-------------|---------|
| **Content Generation Type** | Text (JSON) | Yes | Specifies which content types to generate (title, description, icon) | `{"title": true, "description": true, "icon": false}` |
| **Conversations** | Text (JSON) | Yes | Conversation definition including steps and variables | `{"conversationId": "...", "steps": [...], "variables": [...]}` |
| **Options** | Text (JSON) | Yes | Configuration options and settings | `{"temperature": 0.7, ...}` |

## Output Parameters

| Parameter | Type | Description | Example |
|-----------|------|-------------|---------|
| **Generated Title** | Text | AI-generated title for the conversation | "Customer Complaint Resolution" |
| **Generated Description** | Text | AI-generated description for the conversation | "Efficiently handle and resolve customer complaints with automated workflows" |
| **Generated Icon URL** | Text | URL of AI-generated icon image | "https://storage.example.com/icons/conv_123.png" |

**Note**: Only requested content types will be populated in the output. For example, if only title is requested, description and icon will be null or "none".

## Validation Rules

| Rule | Description | Error Type | Error Message |
|------|-------------|------------|---------------|
| **Text-Centric LLM Required** | Text-Centric LLM dependency must be configured | INPUT_ERROR | "Required LLM dependency is missing. Please configure the Text-Centric LLM in the 'Studio AI' extension setup page and verify the connection in the Diagnostics tab" |
| **Content Generation Type Required** | Content Generation Type must be valid JSON | SYSTEM_ERROR | "Invalid Content Generation Type format" |
| **Conversations Required** | Conversations must be valid JSON | SYSTEM_ERROR | "Invalid Conversations format" |
| **Options Required** | Options must be valid JSON | SYSTEM_ERROR | "Invalid Options format" |
| **Image Generation Support** | If icon-only requested, Multi-Media LLM must support image generation | SYSTEM_ERROR | "Image generation is not available. Please configure a Multi-Media LLM that supports image generation in the extension setup page, then test the connection in the Diagnostics tab" |
| **At Least One Content Type** | At least one of title, description, or icon must be requested | SYSTEM_ERROR | "No content generation type specified" |

## Error Handling

### INPUT_ERROR
**Cause**: Text-Centric LLM not configured

**Resolution**:
- Navigate to extension setup page
- Configure Text-Centric LLM dependency
- Test connection in diagnostics tab
- Retry content generation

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

### SYSTEM_ERROR - Image Generation Not Supported
**Cause**: Icon generation requested but Multi-Media LLM doesn't support image generation

**Resolution**:
- Navigate to extension setup page
- Configure a Multi-Media LLM that supports image generation (such as DALL-E or Stable Diffusion)
- Test the Multi-Media LLM connection in the Diagnostics tab
- Alternatively, request only title and description (set icon to false in Content Generation Type)

**Example Error**:
```json
{
  "result": "ERROR",
  "error": {
    "exceptionType": "SYSTEM_ERROR",
    "message": "Image generation is not available. Please configure a Multi-Media LLM that supports image generation in the extension setup page, then test the connection in the Diagnostics tab"
  }
}
```

### SYSTEM_ERROR - No Content Generated
**Cause**: LLM failed to generate any requested content

**Resolution**:
- Check LLM service connectivity
- Verify input data is meaningful and complete
- Review extension logs for detailed error information
- Retry with different options or input data

**Example Error**:
```json
{
  "result": "ERROR",
  "error": {
    "exceptionType": "SYSTEM_ERROR",
    "message": "No content generated"
  }
}
```

### SYSTEM_ERROR - General Failure
**Cause**: Unexpected error during content generation

**Resolution**:
- Review extension logs for detailed stack trace
- Verify all input parameters are valid JSON
- Check LLM service availability
- Ensure conversation definition is well-formed

## Usage Examples

### Example 1: Generate Title and Description Only

**Input**:
```json
{
  "Content Generation Type": "{\"title\": true, \"description\": true, \"icon\": false}",
  "Conversations": "{\"conversationId\": \"conv_123\", \"steps\": [{\"stepType\": \"AskForInformation\", \"title\": \"Collect Email\"}, {\"stepType\": \"CallAPI\", \"title\": \"Verify Email\"}], \"variables\": [{\"name\": \"userEmail\", \"type\": \"Email\"}]}",
  "Options": "{\"temperature\": 0.7}"
}
```

**Output**:
```json
{
  "result": "SUCCESS",
  "outputs": {
    "Generated Title": "Email Collection and Verification",
    "Generated Description": "Collect user email addresses and verify them through automated validation",
    "Generated Icon URL": "none"
  }
}
```

### Example 2: Generate All Content (Title, Description, Icon)

**Input**:
```json
{
  "Content Generation Type": "{\"title\": true, \"description\": true, \"icon\": true}",
  "Conversations": "{\"conversationId\": \"conv_456\", \"steps\": [{\"stepType\": \"AskForInformation\", \"title\": \"Get Order Details\"}, {\"stepType\": \"CallAPI\", \"title\": \"Process Payment\"}, {\"stepType\": \"StatusInform\", \"title\": \"Confirm Order\"}]}",
  "Options": "{\"temperature\": 0.5}"
}
```

**Output**:
```json
{
  "result": "SUCCESS",
  "outputs": {
    "Generated Title": "Order Processing Workflow",
    "Generated Description": "Complete order processing from details collection through payment and confirmation",
    "Generated Icon URL": "https://storage.krista.ai/generated/icon_xyz789.png"
  }
}
```

### Example 3: Generate Icon Only

**Input**:
```json
{
  "Content Generation Type": "{\"title\": false, \"description\": false, \"icon\": true}",
  "Conversations": "{\"conversationId\": \"conv_789\", \"steps\": [{\"stepType\": \"StatusInform\", \"title\": \"Welcome Message\"}]}",
  "Options": "{}"
}
```

**Output**:
```json
{
  "result": "SUCCESS",
  "outputs": {
    "Generated Title": "none",
    "Generated Description": null,
    "Generated Icon URL": "https://storage.krista.ai/generated/icon_abc123.png"
  }
}
```

## Business Rules

1. **Selective Generation**: Only requested content types are generated (title, description, icon can be toggled independently)
2. **Context-Aware**: AI analyzes conversation steps, variables, and flow to generate relevant content
3. **Professional Tone**: Generated content uses professional, business-appropriate language
4. **Concise Titles**: Titles are typically 2-6 words
5. **Descriptive Descriptions**: Descriptions are 1-2 sentences explaining the conversation's purpose
6. **Icon Relevance**: Generated icons visually represent the conversation's function
7. **Fallback Values**: If content not generated, returns "none" for title or null for description/icon
8. **Image Generation Validation**: If only icon is requested, validates Multi-Media LLM supports image generation before proceeding

## Limitations

- **LLM Dependency**: Quality depends on configured Text-Centric and Multi-Media LLM capabilities
- **No Content Validation**: Generated content is not validated for appropriateness or accuracy
- **Single Generation**: Only one variant generated per request (no alternatives)
- **Icon Format**: Icon format and size depend on Multi-Media LLM capabilities
- **No Customization**: Cannot specify style, tone, or length preferences
- **Synchronous Only**: No asynchronous version available
- **Complex Conversations**: Very complex conversations may result in generic descriptions

## Best Practices

1. **Provide Complete Context**: Include all steps and variables in conversation definition for better results
2. **Request What You Need**: Only request content types you actually need to reduce processing time
3. **Use Consistent Options**: Use same temperature and settings across related conversations for consistency
4. **Review Generated Content**: Always review and potentially refine generated content before publishing
5. **Test Image Generation**: Verify Multi-Media LLM supports image generation before requesting icons
6. **Batch Generation**: Generate content for multiple conversations in sequence for consistent style
7. **Lower Temperature for Consistency**: Use temperature 0.3-0.5 for more predictable, consistent results
8. **Meaningful Step Titles**: Ensure step titles are descriptive to help AI understand conversation flow

## Common Use Cases

1. **New Conversation Creation**: Generate complete metadata for newly created conversations
2. **Conversation Rebranding**: Refresh titles, descriptions, and icons for existing conversations
3. **Bulk Conversation Setup**: Generate content for multiple conversations during initial system setup
4. **Consistency Improvement**: Standardize conversation metadata across the platform
5. **Localization Preparation**: Generate base content that can be translated to other languages
6. **Documentation**: Create clear descriptions for conversation documentation

## Related Catalog Requests

- [Generate Content for Agent](pages/GenerateContentForAgent.md) - Generate content for agents/topics
- [Generate Image](pages/GenerateImage.md) - Generate standalone images
- [Generate Step Info](pages/GenerateStepInfo.md) - Generate titles and descriptions for conversation steps
- [Generate Step JSON](pages/GenerateStepJSON.md) - Generate complete step definitions

## Technical Implementation

### Service Class
- **Class**: `StudioGenerativeAIArea`
- **Method**: `generateContentForConversation()`
- **Location**: `app.krista.extensions.ai.step_builder.catalog.StudioGenerativeAIArea`

### Key Components
1. **ConversationContentService**: Orchestrates conversation content generation
2. **ConversationContentGenerator**: Generates title, description, and icon for conversations
3. **LLMService**: Handles communication with Text-Centric and Multi-Media LLMs
4. **Image Generation Validator**: Validates Multi-Media LLM supports image generation

### Processing Flow
1. Validate Text-Centric LLM is configured
2. Parse Content Generation Type, Conversations, and Options JSON
3. Get LLMService instance
4. Validate image generation support if icon requested
5. Call ConversationContentService.generateConversationContent()
6. ConversationContentGenerator creates prompts based on requested content types
7. Analyze conversation steps and variables to understand flow
8. Send prompts to appropriate LLMs (Text-Centric for title/description, Multi-Media for icon)
9. Parse LLM responses
10. Validate at least one content type was generated
11. Return generated content

### Content Generation Logic
- **Title**: Generated from conversation steps and overall flow
- **Description**: Generated from conversation purpose, steps, and variables
- **Icon**: Generated from conversation title and description using image generation LLM

## Troubleshooting

### Issue: "No content generated" error

**Cause**: LLM failed to generate any requested content

**Resolution**:
- Verify LLM service is accessible
- Check that conversation definition is meaningful (not empty)
- Review extension logs for LLM errors
- Ensure Content Generation Type has at least one true value
- Retry with different input data

### Issue: Icon generation fails but title/description succeed

**Cause**: Multi-Media LLM not configured or doesn't support image generation

**Resolution**:
- Configure Multi-Media LLM in extension setup
- Verify Multi-Media LLM supports image generation
- Test Multi-Media LLM connection in diagnostics
- Or set icon to false in Content Generation Type

### Issue: Generated content is generic or irrelevant

**Cause**: Insufficient context in conversation definition

**Resolution**:
- Provide more detailed step titles and descriptions
- Include all relevant variables in conversation definition
- Ensure steps are in logical order
- Use lower temperature (0.3-0.5) for more focused results
- Add more steps to provide better context

### Issue: "Image generation is not available" error

**Cause**: Icon requested but Multi-Media LLM doesn't support image generation or is not configured

**Resolution**:
- Navigate to extension setup page
- Configure a Multi-Media LLM that supports image generation (such as DALL-E, Stable Diffusion, or Midjourney)
- Verify the GENERATE_IMAGE catalog request exists in the Multi-Media LLM's capabilities
- Test the Multi-Media LLM connection in the Diagnostics tab
- Alternatively, request only title and description (set icon to false in Content Generation Type)

### Issue: Title or description too long/short

**Cause**: LLM generated content doesn't match expected length

**Resolution**:
- Regenerate content (may get different result)
- Manually adjust generated content
- Try different temperature settings
- Provide more specific context in conversation definition

## See Also

- [Generate Content for Agent](pages/GenerateContentForAgent.md) - Generate agent-level content
- [Generate Image](pages/GenerateImage.md) - Generate standalone images
- [Generate Step Info](pages/GenerateStepInfo.md) - Generate step titles and descriptions
- [Extension Configuration](pages/ExtensionConfiguration.md) - Configure LLM dependencies
- [Home](../README.md) - Extension overview and documentation index

