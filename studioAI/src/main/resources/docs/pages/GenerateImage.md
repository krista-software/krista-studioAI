# Generate Image

## Overview

The **Generate Image** catalog request uses generative AI to create custom images based on text descriptions. This request leverages the configured Multi-Media LLM (such as DALL-E, Stable Diffusion, or similar image generation models) to transform textual prompts into visual content.

This is useful for creating icons, illustrations, diagrams, or any visual content needed for conversations, agents, or documentation.

## Request Details

| Property | Value |
|----------|-------|
| **Catalog Request Name** | Generate Image |
| **Area** | Studio Generative AI |
| **Type** | CHANGE_SYSTEM |
| **Retry Support** | Yes |

## Input Parameters

| Parameter | Type | Required | Description | Example |
|-----------|------|----------|-------------|---------|
| **Content** | Text | Yes | Text description of the image to generate | "A modern blue icon representing customer support with a headset" |
| **Options** | Map (Key: Text, Value: Text) | No | Additional configuration options for image generation | `{"size": "1024x1024", "style": "vivid"}` |

## Output Parameters

| Parameter | Type | Description | Example |
|-----------|------|-------------|---------|
| **Generated Image URL** | Text | URL of the generated image | "https://storage.krista.ai/generated/image_abc123.png" |

## Validation Rules

| Rule | Description | Error Type | Error Message |
|------|-------------|------------|---------------|
| **Multi-Media LLM Required** | Multi-Media LLM dependency must be configured | INPUT_ERROR | "Required LLM dependency is missing. Please configure the Text-Centric LLM in the 'Studio AI' extension setup page and verify the connection in the Diagnostics tab" |
| **Image Generation Support** | Multi-Media LLM must support image generation | SYSTEM_ERROR | "Image generation is not available. Please configure a Multi-Media LLM that supports image generation in the extension setup page, then test the connection in the Diagnostics tab" |
| **LLM Connection** | Multi-Media LLM must be accessible | SYSTEM_ERROR | "[Extension Name] > [LLM Name] connection test failed: [error details]. Check the Diagnostics tab for details" |
| **Content Required** | Content parameter must not be null or empty | SYSTEM_ERROR | "Content must not be null or empty" |

## Error Handling

### INPUT_ERROR
**Cause**: Multi-Media LLM not configured

**Resolution**:
- Navigate to extension setup page
- Configure Multi-Media LLM dependency
- Select an LLM that supports image generation (e.g., DALL-E, Stable Diffusion)
- Test connection in diagnostics tab
- Retry image generation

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
**Cause**: Configured Multi-Media LLM doesn't support image generation

**Resolution**:
- Navigate to extension setup page
- Configure a different Multi-Media LLM that supports image generation (such as DALL-E or Stable Diffusion)
- Verify the LLM has the "Generate Image" catalog request capability
- Test the connection in the Diagnostics tab
- Check LLM extension documentation for image generation capabilities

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

### SYSTEM_ERROR - Connection Failure
**Cause**: Multi-Media LLM connection test failed

**Resolution**:
- Test Multi-Media LLM connection in extension diagnostics
- Verify LLM service is running and accessible
- Check network connectivity
- Review LLM extension configuration and credentials

**Example Error**:
```json
{
  "result": "ERROR",
  "error": {
    "exceptionType": "SYSTEM_ERROR",
    "message": "Studio AI > DALL-E LLM : Connection timeout"
  }
}
```

### RuntimeException - Generation Failure
**Cause**: Unexpected error during image generation

**Resolution**:
- Review extension logs for detailed error information
- Verify content description is appropriate and not violating content policies
- Check LLM service status
- Retry with different content description

**Example Error**:
```
RuntimeException: Failed to generate image
```

## Usage Examples

### Example 1: Generate Icon for Customer Support

**Input**:
```json
{
  "Content": "A modern blue icon representing customer support with a headset and chat bubble",
  "Options": {
    "size": "512x512",
    "style": "minimalist"
  }
}
```

**Output**:
```json
{
  "result": "SUCCESS",
  "outputs": {
    "Generated Image URL": "https://storage.krista.ai/generated/image_cs_icon_123.png"
  }
}
```

### Example 2: Generate Illustration for Sales Dashboard

**Input**:
```json
{
  "Content": "A professional illustration showing sales growth with upward trending charts and graphs in corporate colors",
  "Options": {
    "size": "1024x1024",
    "quality": "high"
  }
}
```

**Output**:
```json
{
  "result": "SUCCESS",
  "outputs": {
    "Generated Image URL": "https://storage.krista.ai/generated/image_sales_dashboard_456.png"
  }
}
```

### Example 3: Generate Simple Icon Without Options

**Input**:
```json
{
  "Content": "A green checkmark icon on transparent background",
  "Options": null
}
```

**Output**:
```json
{
  "result": "SUCCESS",
  "outputs": {
    "Generated Image URL": "https://storage.krista.ai/generated/image_checkmark_789.png"
  }
}
```

### Example 4: Generate Diagram

**Input**:
```json
{
  "Content": "A simple flowchart diagram showing a three-step approval process with decision points",
  "Options": {
    "size": "1024x768",
    "style": "technical"
  }
}
```

**Output**:
```json
{
  "result": "SUCCESS",
  "outputs": {
    "Generated Image URL": "https://storage.krista.ai/generated/image_flowchart_012.png"
  }
}
```

## Business Rules

1. **Multi-Media LLM Required**: Must have a Multi-Media LLM configured that supports image generation
2. **Connection Pre-Check**: LLM connection is tested before attempting image generation
3. **Content Policy**: Generated images must comply with the LLM provider's content policies
4. **URL Return**: Returns a URL to the generated image (not the image data itself)
5. **Options Pass-Through**: Options are passed directly to the underlying LLM (format depends on LLM)
6. **Synchronous Execution**: Image generation is synchronous and may take 10-30 seconds

## Limitations

- **LLM Dependency**: Image quality and style depend on the configured Multi-Media LLM's capabilities
- **Content Policies**: Subject to LLM provider's content policies (e.g., no violent, adult, or copyrighted content)
- **Generation Time**: May take 10-30 seconds depending on LLM and image complexity
- **No Editing**: Cannot edit or refine generated images (must regenerate)
- **Options Vary**: Available options depend on the specific Multi-Media LLM configured
- **No Format Control**: Image format (PNG, JPEG, etc.) depends on LLM
- **No Size Guarantee**: Requested size may not be honored by all LLMs
- **No Batch Generation**: Can only generate one image per request

## Best Practices

1. **Be Specific**: Provide detailed, specific descriptions for better results
2. **Include Style**: Specify desired style (minimalist, realistic, cartoon, etc.)
3. **Specify Colors**: Mention specific colors if important
4. **Test LLM First**: Verify Multi-Media LLM supports image generation before using in production
5. **Handle Errors**: Implement proper error handling for content policy violations
6. **Cache Results**: Store generated image URLs to avoid regenerating the same image
7. **Review Content**: Review generated images before using in production
8. **Use Appropriate Options**: Consult Multi-Media LLM documentation for supported options

## Common Use Cases

1. **Icon Generation**: Create custom icons for agents, conversations, or steps
2. **Illustration Creation**: Generate illustrations for documentation or UI
3. **Diagram Generation**: Create simple diagrams or flowcharts
4. **Branding**: Generate visual elements for branding and theming
5. **Placeholder Images**: Create placeholder images for development
6. **Visual Content**: Generate visual content for presentations or reports

## Related Catalog Requests

- [Generate Content for Agent](pages/GenerateContentForAgent.md) - Generate agent content including icons
- [Generate Content for Conversation](pages/GenerateContentForConversation.md) - Generate conversation content including icons

## Technical Implementation

### Service Class
- **Class**: `StudioGenerativeAIArea`
- **Method**: `generateImage()`
- **Location**: `app.krista.extensions.ai.step_builder.catalog.StudioGenerativeAIArea`

### Key Components
1. **LLMService**: Handles communication with Multi-Media LLM
2. **Image Generation Validator**: Validates Multi-Media LLM supports image generation
3. **Connection Tester**: Tests LLM connection before generation

### Processing Flow
1. Validate Multi-Media LLM is configured (hasMultiMediaBindingFailure check)
2. Validate Multi-Media LLM supports image generation (validateImageGenerationSupport)
   - Check if GENERATE_IMAGE catalog request exists in Multi-Media LLM
   - Test Multi-Media LLM connection
3. Get LLMService instance
4. Call LLMService.generateImageFromLLM(content)
5. LLM service sends content to Multi-Media LLM's Generate Image catalog request
6. Receive image URL from LLM
7. Return image URL in response

### Error Handling Flow
```
Multi-Media LLM not configured → INPUT_ERROR
Image generation not supported → SYSTEM_ERROR (ConfigurationException)
Connection test failed → SYSTEM_ERROR (ConfigurationException)
Generation failed → RuntimeException
```

## Troubleshooting

### Issue: "Image generation is not available" error

**Cause**: Multi-Media LLM doesn't support image generation or is not configured

**Resolution**:
- Navigate to extension setup page
- Configure a Multi-Media LLM that supports image generation (such as DALL-E, Stable Diffusion, or Midjourney)
- Verify the selected LLM has "Generate Image" capability in its catalog requests
- Test the connection in the Diagnostics tab to ensure it's working properly
- If already configured, try selecting a different Multi-Media LLM with image generation support

### Issue: "Connection timeout" or connection errors

**Cause**: Cannot connect to Multi-Media LLM service

**Resolution**:
- Test Multi-Media LLM connection in extension diagnostics
- Verify LLM service is running
- Check network connectivity
- Review LLM extension configuration
- Verify API keys or credentials are correct

### Issue: "Failed to generate image" RuntimeException

**Cause**: Unexpected error during image generation

**Resolution**:
- Review extension logs for detailed error message
- Check if content violates LLM content policies
- Verify LLM service is functioning normally
- Try with simpler content description
- Check LLM service status page

### Issue: Generated image doesn't match description

**Cause**: Content description is ambiguous or LLM misunderstood

**Resolution**:
- Make description more specific and detailed
- Include style, colors, and composition details
- Try different phrasing
- Regenerate multiple times and select best result
- Consider using different Multi-Media LLM

### Issue: Image generation takes too long

**Cause**: LLM is slow to respond or complex image requested

**Resolution**:
- This is expected behavior (10-30 seconds is normal)
- Simplify the content description
- Check LLM service performance
- Consider using a faster Multi-Media LLM
- Implement timeout handling in your application

## See Also

- [Generate Content for Agent](pages/GenerateContentForAgent.md) - Generate complete agent content
- [Generate Content for Conversation](pages/GenerateContentForConversation.md) - Generate complete conversation content
- [Extension Configuration](pages/ExtensionConfiguration.md) - Configure Multi-Media LLM dependency
- [Home](../README.md) - Extension overview and documentation index

